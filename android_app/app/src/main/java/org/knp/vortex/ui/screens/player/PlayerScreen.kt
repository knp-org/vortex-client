package org.knp.vortex.ui.screens.player

import org.knp.liquidglass.icons.GlassIcons

import org.knp.liquidglass.components.GlassButton

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Icon
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.media3.common.Player
import androidx.media3.common.MediaMetadata
import org.knp.vortex.data.player.VortexCastManager
import org.knp.vortex.data.player.VideoPlaybackHandoff
import org.knp.vortex.data.player.VideoCastConnection
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.knp.vortex.data.repository.MediaRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import androidx.hilt.navigation.compose.hiltViewModel
import org.knp.vortex.utils.findActivity

// Note: In a real app, inject Repo via ViewModel. Using direct logic here for brevity if simple service.
// But better to use ViewModel. 

// Quick ViewModel for Player

import org.knp.vortex.data.repository.SettingsRepository
import okhttp3.Call
import okhttp3.OkHttpClient

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val repository: MediaRepository,
    private val settingsRepository: SettingsRepository,
    private val okHttpClient: OkHttpClient,
    val castManager: VortexCastManager
) : ViewModel() {
    
    val callFactory: Call.Factory get() = okHttpClient
    
    fun getServerUrl(): String = settingsRepository.getServerUrl()
    fun getToken(): String? = settingsRepository.getAuthToken()
    fun getProgress(id: Long, onResult: (Long) -> Unit) {
        viewModelScope.launch {
            repository.getProgress(id).onSuccess { 
                onResult(it.position) 
            }.onFailure {
                onResult(0L)
            }
        }
    }

    fun getPlayerSettings(onResult: (org.json.JSONObject?) -> Unit) {
        viewModelScope.launch {
            repository.getSettings().onSuccess { settingsList ->
                val pSettings = settingsList.find { it.key == "player_settings" }
                if (pSettings != null) {
                    try {
                        onResult(org.json.JSONObject(pSettings.value))
                    } catch (e: Exception) {
                        onResult(null)
                    }
                } else {
                    onResult(null)
                }
            }.onFailure {
                onResult(null)
            }
        }
    }

    fun getSubtitles(id: Long, onResult: (List<org.knp.vortex.data.remote.SubtitleTrackDto>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.getSubtitles(id).getOrDefault(emptyList()))
        }
    }

    fun saveProgress(id: Long, position: Long, total: Long) {
        if (position < 0 || total <= 0) return
        viewModelScope.launch {
             // Simple throttling could be added here
            repository.updateProgress(id, position, total)
        }
    }

    fun savePlayerProgress(id: Long, player: Player) {
        // The shared Cast player may already have moved to the next episode while
        // this screen is still finishing its navigation exit animation.
        if (player.currentMediaItem?.mediaId != "${getServerUrl().trimEnd('/')}/api/v1/stream/$id") return
        saveProgress(id, player.currentPosition / 1000, player.duration / 1000)
    }

    fun getTitle(id: Long, onResult: (String) -> Unit) {
        viewModelScope.launch {
            onResult(repository.getMediaDetails(id).getOrNull()?.title ?: "Vortex video")
        }
    }

    fun handleConnectionError() {
        settingsRepository.setAuthToken(null)
    }

    /**
     * Resolves the next episode for a TV-show episode so the player can offer a
     * "Next Episode" button near the end. Returns null for movies/books or the
     * last episode of a series. Tries the next episode in the current season,
     * then the first episode of the next non-empty season.
     */
    fun resolveNextEpisode(mediaId: Long, onResult: (NextEpisodeUi?) -> Unit) {
        viewModelScope.launch {
            val media = repository.getMediaDetails(mediaId).getOrNull()
            val seriesId = media?.series_id
            val season = media?.season_number
            val episode = media?.episode_number
            val isEpisode = media?.media_type == "episode" || (seriesId != null && episode != null)
            if (media == null || !isEpisode || seriesId == null || season == null || episode == null) {
                onResult(null); return@launch
            }

            fun toUi(e: org.knp.vortex.data.remote.EpisodeDto) =
                NextEpisodeUi(e.id, e.title ?: "Episode ${e.episode_number}")

            // 1. Next episode in the current season.
            val nextInSeason = repository.getSeasonEpisodes(seriesId, season).getOrNull()
                ?.sortedBy { it.episode_number }?.firstOrNull { it.episode_number > episode }
            if (nextInSeason != null) { onResult(toUi(nextInSeason)); return@launch }

            // 2. First episode of the next non-empty season.
            val nextSeason = repository.getSeriesDetail(seriesId).getOrNull()?.seasons
                ?.filter { it.season_number > season && it.episode_count > 0 }
                ?.minByOrNull { it.season_number }
            if (nextSeason == null) { onResult(null); return@launch }
            val first = repository.getSeasonEpisodes(seriesId, nextSeason.season_number).getOrNull()
                ?.sortedBy { it.episode_number }?.firstOrNull()
            onResult(if (first != null) toUi(first) else null)
        }
    }
}

/** The resolved next episode for the next-episode prompt. */
data class NextEpisodeUi(val id: Long, val title: String)

enum class ScalingMode(val displayName: String) {
    BEST_FIT("Best Fit"),
    FIT_TO_SCREEN("Fit to Screen"),
    FILL("Fill"),
    CENTER("Center")
}

// Need to pass VM via Hilt

@Composable
fun PlayerScreen(
    mediaId: Long,
    onBack: () -> Unit,
    onNextEpisode: (Long) -> Unit = {},
    viewModel: PlayerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("Vortex video") }
    var savedPosition by remember { mutableStateOf(0L) }
    var metadataLoaded by remember { mutableStateOf(false) }
    var subtitles by remember { mutableStateOf<List<org.knp.vortex.data.remote.SubtitleTrackDto>>(emptyList()) }
    var subtitlesLoaded by remember { mutableStateOf(false) }
    var progressLoaded by remember { mutableStateOf(false) }
    var scalingMode by remember { mutableStateOf(ScalingMode.BEST_FIT) }
    var playerSettingsLoaded by remember { mutableStateOf(false) }
    var skipForwardMs by remember { mutableStateOf(10000L) }
    var skipBackwardMs by remember { mutableStateOf(10000L) }
    var videoSize by remember { mutableStateOf<androidx.media3.common.VideoSize?>(null) }
    var showBrightnessIndicator by remember { mutableStateOf(false) }
    var brightnessLevel by remember { mutableStateOf(0f) }
    var showVolumeIndicator by remember { mutableStateOf(false) }
    var volumeLevel by remember { mutableStateOf(0f) }
    var nextEpisode by remember { mutableStateOf<NextEpisodeUi?>(null) }
    var creditsDismissed by remember { mutableStateOf(false) }
    var showNextEpisode by remember { mutableStateOf(false) }

    LaunchedEffect(brightnessLevel, showBrightnessIndicator) {
        if (showBrightnessIndicator) {
            delay(1500)
            showBrightnessIndicator = false
        }
    }

    LaunchedEffect(volumeLevel, showVolumeIndicator) {
        if (showVolumeIndicator) {
            delay(1500)
            showVolumeIndicator = false
        }
    }

    LaunchedEffect(mediaId) {
        creditsDismissed = false
        showNextEpisode = false
        nextEpisode = null
        viewModel.getTitle(mediaId) {
            title = it
            metadataLoaded = true
        }
        viewModel.resolveNextEpisode(mediaId) { nextEpisode = it }
        viewModel.getPlayerSettings { json ->
            if (json != null) {
                skipForwardMs = json.optInt("skipForwardTime", 10) * 1000L
                skipBackwardMs = json.optInt("skipBackwardTime", 10) * 1000L
            }
            playerSettingsLoaded = true
        }
        viewModel.getSubtitles(mediaId) { subs ->
            subtitles = subs
            subtitlesLoaded = true
        }
        viewModel.getProgress(mediaId) { pos ->
            savedPosition = pos
            progressLoaded = true
        }
    }

    if (!progressLoaded || !subtitlesLoaded || !playerSettingsLoaded || !metadataLoaded) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Text("Loading...", color = Color.White)
        }
        return
    }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    // The player (and its listener) is built once, but the next episode resolves
    // asynchronously afterwards and the navigation callback can be re-created on
    // recomposition — read both through state so end-of-playback uses the
    // current values rather than the ones that existed at construction.
    val currentOnNextEpisode by rememberUpdatedState(onNextEpisode)

    val exoPlayer = remember {
        val dataSourceFactory = androidx.media3.datasource.DefaultDataSource.Factory(
            context,
            androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(viewModel.callFactory)
        )
        
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(
                androidx.media3.exoplayer.source.DefaultMediaSourceFactory(dataSourceFactory)
            )
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setSeekForwardIncrementMs(skipForwardMs)
            .setSeekBackIncrementMs(skipBackwardMs)
            .build()
            .apply {
                // Dynamic Media URL from Settings
                val baseUrl = viewModel.getServerUrl().trimEnd('/')
                val token = viewModel.getToken()
                val tokenQuery = if (token != null) "?token=${android.net.Uri.encode(token)}" else ""
                val mediaUrl = "$baseUrl/api/v1/stream/$mediaId$tokenQuery"
                
                val mediaItemBuilder = MediaItem.Builder()
                    .setMediaId("$baseUrl/api/v1/stream/$mediaId")
                    .setUri(mediaUrl)
                    .setMimeType(androidx.media3.common.MimeTypes.VIDEO_MP4)
                    .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
                
                val subtitleConfigs = subtitles.map { sub ->
                    // The vortex-server backend converts all SRT files and embedded subtitles to WebVTT on the fly.
                    val mimeType = androidx.media3.common.MimeTypes.TEXT_VTT
                    val subUrl = "$baseUrl${sub.url}$tokenQuery"
                    MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(subUrl))
                        .setMimeType(mimeType)
                        .setLanguage(sub.language)
                        .setLabel(sub.label)
                        .setSelectionFlags(androidx.media3.common.C.SELECTION_FLAG_DEFAULT) 
                        .build()
                }
                
                if (subtitleConfigs.isNotEmpty()) {
                    mediaItemBuilder.setSubtitleConfigurations(subtitleConfigs)
                }

                setMediaItem(mediaItemBuilder.build())
                
                addListener(object : androidx.media3.common.Player.Listener {
                    override fun onVideoSizeChanged(newVideoSize: androidx.media3.common.VideoSize) {
                        videoSize = newVideoSize
                    }

                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        val cause = error.cause
                        val isNetworkError = cause is androidx.media3.datasource.HttpDataSource.HttpDataSourceException ||
                                error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                                error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                                error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS

                        if (isNetworkError) {
                            viewModel.handleConnectionError()
                        } else {
                            errorMessage = "Error: ${error.message}\nCode: ${error.errorCodeName}"
                        }
                    }
                })

                prepare()
                if (savedPosition > 0) seekTo(savedPosition * 1000)
                playWhenReady = true
        }
    }

    val castPlayer = remember { viewModel.castManager.getPlayer(skipBackwardMs, skipForwardMs) }
    val handoff = remember(exoPlayer, castPlayer) {
        VideoPlaybackHandoff(exoPlayer, castPlayer, viewModel.castManager.mediaUrlResolver::forReceiver)
    }
    val activePlayer by handoff.player.collectAsState()
    val isCasting = activePlayer === castPlayer
    val currentPlayer by rememberUpdatedState(activePlayer)
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentNextEpisode by rememberUpdatedState(nextEpisode)

    androidx.activity.compose.BackHandler {
        activePlayer.pause()
        viewModel.savePlayerProgress(mediaId, activePlayer)
        onBack()
    }

    DisposableEffect(handoff) {
        val connection = castPlayer?.let { remote ->
            viewModel.castManager.bindConnection {
                VideoCastConnection(
                    context = requireNotNull(viewModel.castManager.castContext),
                    castPlayer = remote,
                    handoff = handoff,
                    mediaId = requireNotNull(exoPlayer.currentMediaItem).mediaId,
                    canResumeLocal = { lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) },
                    onEnded = { durationMs ->
                        val duration = durationMs / 1000
                        viewModel.saveProgress(mediaId, duration, duration)
                        currentNextEpisode?.let { currentOnNextEpisode(it.id) }
                    },
                    onError = { errorMessage = it },
                )
            }
        }
        onDispose { viewModel.castManager.unbindConnection(connection) }
    }

    // PiP/media controls always target whichever player currently owns playback.
    val videoMediaSession = remember(exoPlayer) {
        MediaSession.Builder(context, exoPlayer).setId("vortex_video_$mediaId").build()
    }
    DisposableEffect(activePlayer) {
        videoMediaSession.player = activePlayer
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    val duration = activePlayer.duration / 1000
                    viewModel.saveProgress(mediaId, duration, duration)
                    currentNextEpisode?.let {
                        activePlayer.pause()
                        currentOnNextEpisode(it.id)
                    }
                }
            }
        }
        activePlayer.addListener(listener)
        onDispose { activePlayer.removeListener(listener) }
    }

    LaunchedEffect(activePlayer) {
        var seconds = 0
        while (true) {
            handoff.checkpoint()
            val dur = activePlayer.duration
            val pos = activePlayer.currentPosition
            showNextEpisode = nextEpisode != null && !creditsDismissed &&
                dur > 0 && pos > 0 && (dur - pos) in 1..45_000
            if (++seconds % 5 == 0 && activePlayer.isPlaying) {
                viewModel.savePlayerProgress(mediaId, activePlayer)
            }
            delay(1000)
        }
    }

    // Handle Auto-rotation & Full Screen Mode
    val activity = context.findActivity() as? org.knp.vortex.MainActivity
    val window = activity?.window

    // Lifecycle handling
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                // Don't pause if we're entering PiP — the user expects
                // the video to keep playing in the floating window.
                val inPip = activity?.isInPipMode?.value == true
                if (!inPip && !handoff.isCasting) {
                    currentPlayer.pause()
                }
                handoff.checkpoint()
                viewModel.savePlayerProgress(mediaId, currentPlayer)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            handoff.checkpoint()
            viewModel.savePlayerProgress(mediaId, currentPlayer)
            videoMediaSession.release()
            exoPlayer.release()
        }
    }
    
    val isInPipMode by activity?.isInPipMode?.collectAsState() ?: mutableStateOf(false)

    DisposableEffect(isCasting) {
        activity?.canEnterPip = !isCasting
        onDispose { activity?.canEnterPip = false }
    }

    DisposableEffect(Unit) {
        if (activity != null && window != null) {
            val controller = androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
            
            // Allow sensor-based auto rotate (portrait & landscape)
            activity.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR
            
            // Keep screen on
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            // Enter Immersive Fullscreen
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
            controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        onDispose {
            activity?.canEnterPip = false
            // Restore default configuration on exit
             if (activity != null && window != null) {
                 activity.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                 window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                 androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, true)
                 androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
             }
        }
    }

    val density = androidx.compose.ui.platform.LocalDensity.current
    var panOffset by remember { mutableStateOf(0f) }

    LaunchedEffect(scalingMode, videoSize) {
        panOffset = 0f
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        val containerWidthPx = with(density) { maxWidth.roundToPx() }
        val containerHeightPx = with(density) { maxHeight.roundToPx() }
        val isPortrait = containerHeightPx > containerWidthPx

        val (targetWidthPx, targetHeightPx) = if (videoSize != null && videoSize!!.width > 0 && videoSize!!.height > 0) {
            val videoWidth = videoSize!!.width
            val videoHeight = videoSize!!.height
            val videoAspectRatio = videoWidth.toFloat() / videoHeight.toFloat()
            val containerAspectRatio = containerWidthPx.toFloat() / containerHeightPx.toFloat()

            when (scalingMode) {
                ScalingMode.BEST_FIT -> {
                    if (videoAspectRatio > containerAspectRatio) {
                        Pair(containerWidthPx, (containerWidthPx / videoAspectRatio).toInt())
                    } else {
                        Pair((containerHeightPx * videoAspectRatio).toInt(), containerHeightPx)
                    }
                }
                ScalingMode.FIT_TO_SCREEN -> {
                    Pair(containerWidthPx, containerHeightPx)
                }
                ScalingMode.FILL -> {
                    if (videoAspectRatio > containerAspectRatio) {
                        Pair((containerHeightPx * videoAspectRatio).toInt(), containerHeightPx)
                    } else {
                        Pair(containerWidthPx, (containerWidthPx / videoAspectRatio).toInt())
                    }
                }
                ScalingMode.CENTER -> {
                    Pair(videoWidth, videoHeight)
                }
            }
        } else {
            Pair(containerWidthPx, containerHeightPx)
        }

        val isScrollable = isPortrait && (videoSize != null) && (targetWidthPx > containerWidthPx)
        val maxPan = if (isScrollable) (targetWidthPx - containerWidthPx) / 2f else 0f

        val dragModifier = if (isScrollable) {
            Modifier.pointerInput(maxPan) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    panOffset = (panOffset + dragAmount).coerceIn(-maxPan, maxPan)
                }
            }
        } else {
            Modifier
        }

        AndroidView(
            factory = {
                PlayerView(context).apply {
                    player = activePlayer
                    // Enable native subtitle button
                    setShowSubtitleButton(true)
                    // Enable native fullscreen button logic to cycle scaling modes
                    setFullscreenButtonClickListener {
                        scalingMode = when (scalingMode) {
                            ScalingMode.BEST_FIT -> ScalingMode.FILL
                            ScalingMode.FILL -> ScalingMode.CENTER
                            ScalingMode.CENTER -> ScalingMode.BEST_FIT
                            ScalingMode.FIT_TO_SCREEN -> ScalingMode.BEST_FIT
                        }
                    }
                    // Hide controller timeout to allow back button visibility if custom UI
                    controllerShowTimeoutMs = 3000
                    
                    val audioManager = context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
                    val gestureDetector = android.view.GestureDetector(context, object : android.view.GestureDetector.SimpleOnGestureListener() {
                        var startY = 0f
                        var startBrightness = 0f
                        var startVolume = 0
                        var isLeftEdge = false
                        var isScrolling = false
                        val maxVolume = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
                        
                        override fun onDown(e: android.view.MotionEvent): Boolean {
                            startY = e.y
                            isLeftEdge = e.x < width / 2
                            startBrightness = window?.attributes?.screenBrightness?.takeIf { it >= 0 } ?: 0.5f
                            startVolume = audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
                            isScrolling = false
                            return true
                        }
                        
                        override fun onDoubleTap(e: android.view.MotionEvent): Boolean {
                            if (e.x < width / 2) {
                                currentPlayer.seekBack()
                            } else {
                                currentPlayer.seekForward()
                            }
                            return true
                        }

                        override fun onScroll(e1: android.view.MotionEvent?, e2: android.view.MotionEvent, distanceX: Float, distanceY: Float): Boolean {
                            if (e1 == null || handoff.isCasting) return false
                            val deltaY = e1.y - e2.y
                            val deltaX = e1.x - e2.x
                            if (!isScrolling && kotlin.math.abs(deltaY) > kotlin.math.abs(deltaX) && kotlin.math.abs(deltaY) > 50) {
                                isScrolling = true
                            }
                            if (isScrolling) {
                                val dragFraction = deltaY / height
                                if (isLeftEdge) {
                                    val newBrightness = (startBrightness + dragFraction).coerceIn(0f, 1f)
                                    window?.let {
                                        val attributes = it.attributes
                                        attributes.screenBrightness = newBrightness
                                        it.attributes = attributes
                                    }
                                    brightnessLevel = newBrightness
                                    showBrightnessIndicator = true
                                    showVolumeIndicator = false
                                } else {
                                    val newVolume = (startVolume + (dragFraction * maxVolume).toInt()).coerceIn(0, maxVolume)
                                    audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, newVolume, 0)
                                    volumeLevel = newVolume.toFloat() / maxVolume.toFloat()
                                    showVolumeIndicator = true
                                    showBrightnessIndicator = false
                                }
                                return true
                            }
                            return false
                        }
                    })

                    setOnTouchListener { _, event ->
                        gestureDetector.onTouchEvent(event)
                        false
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .then(dragModifier),
            update = { playerView ->
                playerView.player = activePlayer
                // Always fill layout bounds
                playerView.resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL
                playerView.useController = !isInPipMode
                playerView.controllerShowTimeoutMs = if (isCasting) 0 else 3000
                
                val contentFrame = playerView.findViewById<android.view.View>(androidx.media3.ui.R.id.exo_content_frame)
                if (contentFrame != null) {
                    val lp = contentFrame.layoutParams as android.widget.FrameLayout.LayoutParams
                    lp.width = targetWidthPx
                    lp.height = targetHeightPx
                    lp.gravity = android.view.Gravity.CENTER
                    contentFrame.layoutParams = lp
                    contentFrame.translationX = panOffset
                }
            }
        )
    }
    
    // UI Overlays
    if (!isInPipMode) {
        Box(Modifier.fillMaxSize()) {
        // Next-episode prompt (TV shows only), shown near the end of playback.
        androidx.compose.animation.AnimatedVisibility(
            visible = showNextEpisode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomEnd).padding(32.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassButton(
                    onClick = {
                        creditsDismissed = true
                        showNextEpisode = false
                    }
                ) {
                    Text("Watch Credits")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                        .clickable {
                            activePlayer.pause()
                            nextEpisode?.let { onNextEpisode(it.id) }
                        }
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = GlassIcons.NextTrack,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Next Episode", color = Color.Black, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Top Controls
        androidx.compose.material3.IconButton(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp),
            onClick = { 
                activePlayer.pause()
                onBack() 
            }
        ) {
             androidx.compose.material3.Icon(
                 imageVector = GlassIcons.ArrowBack,
                 contentDescription = "Back",
                 tint = Color.White
             )
        }

        if (castPlayer != null) {
            AndroidView(
                factory = { viewContext ->
                    // Theme.MediaServer supplies AppCompat attributes to both the
                    // button and the chooser/controller fragments hosted by the activity.
                    androidx.mediarouter.app.MediaRouteButton(viewContext).apply {
                        contentDescription = "Cast to TV"
                        com.google.android.gms.cast.framework.CastButtonFactory.setUpMediaRouteButton(viewContext, this)
                    }
                },
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).size(48.dp),
            )
        }
        if (isCasting) {
            Text(
                text = "Casting to ${viewModel.castManager.castContext?.sessionManager?.currentCastSession?.castDevice?.friendlyName ?: "TV"}",
                color = Color.White,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 32.dp, start = 72.dp, end = 72.dp),
            )
            if (subtitles.isNotEmpty()) {
                GlassButton(
                    onClick = {
                        activity?.supportFragmentManager?.let { manager ->
                            if (manager.findFragmentByTag("cast_subtitles") == null) {
                                com.google.android.gms.cast.framework.media.TracksChooserDialogFragment.newInstance()
                                    .show(manager, "cast_subtitles")
                            }
                        }
                    },
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 80.dp),
                ) { Text("Subtitles") }
            }
        }

        if (errorMessage != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.8f))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = errorMessage!!,
                        color = Color.White,
                        style = androidx.compose.material3.MaterialTheme.typography.bodyLarge
                    )
                    GlassButton(onClick = { errorMessage = null }) { Text("Dismiss") }
                }
            }
        }
        
        // Indicators
        Box(modifier = Modifier.fillMaxSize()) {
            val safeBrightness = if (brightnessLevel.isNaN()) 0f else brightnessLevel.coerceIn(0f, 1f)
            val safeVolume = if (volumeLevel.isNaN()) 0f else volumeLevel.coerceIn(0f, 1f)

            AnimatedVisibility(
                visible = showBrightnessIndicator,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 32.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(16.dp)).padding(vertical = 16.dp, horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = GlassIcons.SettingsBrightness,
                        contentDescription = "Brightness",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(150.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.3f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(safeBrightness)
                                .align(Alignment.BottomCenter)
                                .background(Color.White)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showVolumeIndicator,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 32.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(16.dp)).padding(vertical = 16.dp, horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = if (safeVolume > 0) GlassIcons.VolumeHigh else GlassIcons.VolumeMute,
                        contentDescription = "Volume",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(150.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.3f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(safeVolume)
                                .align(Alignment.BottomCenter)
                                .background(Color.White)
                        )
                    }
                }
            }
        }
    }
    }
}
