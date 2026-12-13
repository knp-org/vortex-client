package org.knp.vortex.ui.screens.reader

import org.knp.liquidglass.components.GlassCircularProgress

import android.annotation.SuppressLint
import android.graphics.Color
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding

import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.knp.vortex.data.repository.MediaRepository
import org.knp.vortex.data.repository.SettingsRepository
import javax.inject.Inject

enum class ReaderFormat { PDF, WEB, CBZ }

enum class ReadingStyle { HORIZONTAL_LTR, HORIZONTAL_RTL, VERTICAL, WEBTOON }

@HiltViewModel
class ReaderViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val mediaRepository: MediaRepository,
) : ViewModel() {
    fun getServerUrl(): String = settingsRepository.getServerUrl()
    fun getAuthToken(): String? = settingsRepository.getAuthToken()

    private val _format = MutableStateFlow<ReaderFormat?>(null)
    val format: StateFlow<ReaderFormat?> = _format.asStateFlow()

    private val _title = MutableStateFlow<String?>(null)
    val title: StateFlow<String?> = _title.asStateFlow()

    private val _pageCount = MutableStateFlow(0)
    val pageCount: StateFlow<Int> = _pageCount.asStateFlow()

    /** Page this user left off on (CBZ), applied once when the pager is created. */
    private val _initialPage = MutableStateFlow(0)
    val initialPage: StateFlow<Int> = _initialPage.asStateFlow()

    /** Last page reported by the CBZ reader; saved as the resume point. */
    private var currentPage = 0
    val currentPageIndex: Int get() = currentPage
    private var lastSavedPage = -1

    private val _readingStyle = MutableStateFlow(ReadingStyle.HORIZONTAL_LTR)
    val readingStyle: StateFlow<ReadingStyle> = _readingStyle.asStateFlow()

    private val _nextChapterId = MutableStateFlow<Long?>(null)
    val nextChapterId: StateFlow<Long?> = _nextChapterId.asStateFlow()

    private val _seriesName = MutableStateFlow<String?>(null)
    val seriesName: StateFlow<String?> = _seriesName.asStateFlow()

    /** Set when reading from a reading list; "next" then follows the list, not the series. */
    private val _readingListName = MutableStateFlow<String?>(null)
    val readingListName: StateFlow<String?> = _readingListName.asStateFlow()

    fun updateReadingStyle(mediaId: Long, style: ReadingStyle) {
        _readingStyle.value = style
        val identifier = _seriesName.value ?: mediaId.toString()
        settingsRepository.setReadingStyle(identifier, style.name)
        viewModelScope.launch {
            // Keep the reader's place: re-send the current page with the new style
            // (sending 0 here used to wipe the "Continue Reading" resume point).
            mediaRepository.updateProgress(mediaId, currentPage.toLong(), _pageCount.value.toLong(), style.name)
        }
    }

    private var progressMediaId: Long? = null
    private var saveJob: Job? = null

    /**
     * Record the CBZ page being read (0-based) as this user's resume point. Saves
     * are debounced while paging and flushed when the reader closes.
     */
    fun onPageChanged(mediaId: Long, page: Int) {
        val count = _pageCount.value
        if (count <= 0 || page !in 0 until count) return
        currentPage = page
        progressMediaId = mediaId
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(1500)
            savePage()
        }
    }

    private suspend fun savePage() {
        val mediaId = progressMediaId ?: return
        val page = currentPage
        if (page == lastSavedPage) return
        lastSavedPage = page
        mediaRepository.updateProgress(mediaId, page.toLong(), _pageCount.value.toLong())
    }

    override fun onCleared() {
        // viewModelScope is already cancelled here; flush the last page on its own scope.
        if (progressMediaId != null && currentPage != lastSavedPage) {
            CoroutineScope(Dispatchers.IO + NonCancellable).launch { savePage() }
        }
        super.onCleared()
    }

    fun loadReadingStyle(mediaId: Long, seriesIdentifier: String?) {
        viewModelScope.launch {
            // Reading style is a per-series (book-level) choice: a locally saved
            // series-wide style wins over any per-chapter style the server may
            // have recorded before this behavior existed.
            if (seriesIdentifier != null) {
                val local = settingsRepository.getReadingStyleOrNull(seriesIdentifier)
                if (local != null) {
                    _readingStyle.value = try {
                        ReadingStyle.valueOf(local)
                    } catch (e: Exception) {
                        ReadingStyle.HORIZONTAL_LTR
                    }
                    return@launch
                }
            }
            // Fall back to the server-recorded style for this item
            mediaRepository.getProgress(mediaId)
                .onSuccess { progressDto ->
                    val serverStyle = progressDto.reading_style
                    if (!serverStyle.isNullOrEmpty()) {
                        val style = try {
                            ReadingStyle.valueOf(serverStyle)
                        } catch (e: Exception) {
                            ReadingStyle.HORIZONTAL_LTR
                        }
                        _readingStyle.value = style
                        val identifierToSave = seriesIdentifier ?: mediaId.toString()
                        settingsRepository.setReadingStyle(identifierToSave, style.name)
                        return@onSuccess
                    }
                    loadLocalReadingStyle(seriesIdentifier ?: mediaId.toString())
                }
                .onFailure {
                    loadLocalReadingStyle(seriesIdentifier ?: mediaId.toString())
                }
        }
    }

    private fun loadLocalReadingStyle(identifier: String) {
        val styleStr = settingsRepository.getReadingStyle(identifier)
        val style = try {
            ReadingStyle.valueOf(styleStr)
        } catch (e: Exception) {
            ReadingStyle.HORIZONTAL_LTR
        }
        _readingStyle.value = style
    }

    /** PDFs render natively; everything else (epub/cbz) falls back to the web reader. */
    fun resolveFormat(id: Long, readingListId: Long? = null) {
        if (_format.value != null) return
        if (readingListId != null) {
            viewModelScope.launch {
                mediaRepository.getReadingListDetail(readingListId).onSuccess { list ->
                    val idx = list.items.indexOfFirst { it.item_id == id }
                    if (idx >= 0) {
                        _readingListName.value = list.name
                        _nextChapterId.value = list.items.getOrNull(idx + 1)?.item_id
                    }
                }
            }
        }
        viewModelScope.launch {
            mediaRepository.getBookInfo(id)
                .onSuccess { info ->
                    _title.value = info.title
                    // Set the resume page before the page count: the CBZ pager is
                    // only created once pageCount > 0 and reads initialPage then.
                    val count = info.page_count?.toInt() ?: 0
                    val resume = info.position.toInt().coerceIn(0, (count - 1).coerceAtLeast(0))
                    _initialPage.value = resume
                    currentPage = resume
                    lastSavedPage = resume
                    _pageCount.value = count
                    _format.value = when (info.format.lowercase()) {
                        "pdf" -> ReaderFormat.PDF
                        "cbz" -> ReaderFormat.CBZ
                        else -> ReaderFormat.WEB
                    }
                }
                .onFailure {
                    // Fallback to web reader if API fails
                    _format.value = ReaderFormat.WEB
                }
            
            // Fetch media details to get series name
            mediaRepository.getMediaDetails(id).onSuccess { details ->
                val sName = details.series_name
                _seriesName.value = sName
                
                loadReadingStyle(id, sName)
                
                val currentEpisode = details.episode_number
                val seriesId = details.series_id
                if (readingListId != null) {
                    // Next comes from the reading list (loaded above).
                } else if (details.media_type == "book" && seriesId != null) {
                    // Book chapters: the server returns them in reading order, so the
                    // next chapter is simply the one after this item in the list.
                    mediaRepository.getBookSeriesChapters(seriesId).onSuccess { chapters ->
                        val idx = chapters.indexOfFirst { it.id == id }
                        _nextChapterId.value = if (idx >= 0) chapters.getOrNull(idx + 1)?.id else null
                    }
                } else if (seriesId != null && currentEpisode != null) {
                    mediaRepository.getSeasonEpisodes(seriesId, 1).onSuccess { chapters ->
                        // Find the chapter with the next highest episode number
                        val nextChapter = chapters
                            .filter { it.episode_number > currentEpisode }
                            .minByOrNull { it.episode_number }

                        _nextChapterId.value = nextChapter?.id
                    }
                }
            }.onFailure {
                loadReadingStyle(id, null)
            }
        }
    }
}

@Composable
fun ReaderScreen(
    mediaId: Long,
    onBack: () -> Unit,
    onNextChapter: (Long) -> Unit = {},
    readingListId: Long? = null,
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    val format by viewModel.format.collectAsState()
    val title by viewModel.title.collectAsState()

    LaunchedEffect(mediaId) { viewModel.resolveFormat(mediaId, readingListId) }

    when (format) {
        null -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black),
        ) {
            GlassCircularProgress(
                color = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        ReaderFormat.PDF -> PdfReaderScreen(mediaId = mediaId, title = title, onBack = onBack)
        ReaderFormat.CBZ -> CbzReaderScreen(mediaId = mediaId, viewModel = viewModel, onBack = onBack, onNextChapter = onNextChapter)
        ReaderFormat.WEB -> WebBookReader(mediaId = mediaId, readingListId = readingListId, viewModel = viewModel)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebBookReader(
    mediaId: Long,
    readingListId: Long?,
    viewModel: ReaderViewModel,
) {
    val serverUrl = viewModel.getServerUrl()
    val authToken = viewModel.getAuthToken()
    // The web reader handles reading-list next/previous itself via `?list=`.
    val readerUrl = "$serverUrl/reader/$mediaId" + (readingListId?.let { "?list=$it" } ?: "")

    // We append a timestamp to force the webview to reload and allow our injected localstorage to take effect
    var loadAttempt by remember { mutableStateOf(0) }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Black
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(androidx.compose.ui.graphics.Color.Black)
        ) {
            AndroidView(
                factory = { context ->
                    // Surface JS errors / network failures from the web reader so a
                    // blank screen can be diagnosed via `adb logcat -s ReaderWebView`
                    // (or chrome://inspect once contents debugging is on).
                    WebView.setWebContentsDebuggingEnabled(true)
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        setBackgroundColor(Color.BLACK)

                        // Log JS console output (errors, our injected logs, pdf.js/epub.js).
                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                                Log.d(
                                    "ReaderWebView",
                                    "[${msg.messageLevel()}] ${msg.message()} @${msg.sourceId()}:${msg.lineNumber()}",
                                )
                                return true
                            }
                        }
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW

                        webViewClient = object : WebViewClient() {
                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: WebResourceError,
                            ) {
                                super.onReceivedError(view, request, error)
                                Log.e(
                                    "ReaderWebView",
                                    "load error ${error.errorCode} ${error.description} for ${request.url}",
                                )
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                super.onPageFinished(view, url)

                                val js = """
                                    (function() {
                                        var currentToken = localStorage.getItem('auth_token');
                                        var isLogin = window.location.href.includes('/login');

                                        if (currentToken !== '$authToken') {
                                            localStorage.setItem('auth_token', '$authToken');
                                            localStorage.setItem('server_url', '$serverUrl');
                                        }

                                        if (isLogin) {
                                            window.location.replace('$readerUrl');
                                        } else if (currentToken !== '$authToken') {
                                            window.location.reload();
                                        }
                                    })();
                                """.trimIndent()

                                view.evaluateJavascript(js, null)
                            }
                        }
                    }
                },
                update = { webView ->
                    if (loadAttempt == 0) {
                        webView.loadUrl(readerUrl)
                        loadAttempt++
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
