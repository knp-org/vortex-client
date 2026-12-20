package org.knp.vortex.ui.screens.reader

import org.knp.liquidglass.icons.GlassIcons

import org.knp.liquidglass.components.GlassDropdownMenu
import org.knp.liquidglass.components.GlassDropdownMenuItem

import org.knp.liquidglass.components.GlassButton
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.liquidglass.components.GlassTopBar
import org.knp.liquidglass.theme.LiquidGlassColors

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CbzReaderScreen(
    mediaId: Long,
    viewModel: ReaderViewModel,
    onBack: () -> Unit,
    onNextChapter: (Long) -> Unit = {}
) {
    val pageCount by viewModel.pageCount.collectAsState()
    val readingStyle by viewModel.readingStyle.collectAsState()
    val nextChapterId by viewModel.nextChapterId.collectAsState()
    val readingListName by viewModel.readingListName.collectAsState()
    val serverUrl = viewModel.getServerUrl()
    
    var showControls by remember { mutableStateOf(false) }
    var showSettingsMenu by remember { mutableStateOf(false) }

    if (pageCount > 0) {
        val totalPages = if (nextChapterId != null) pageCount + 1 else pageCount
        val initialPage = remember { viewModel.initialPage.value }
        val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { totalPages })
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialPage)

        // Webtoon pages expand from one placeholder item into several strip items once
        // their size is known, so list indices and page numbers differ.
        val webtoonPages = remember { mutableStateMapOf<Int, WebtoonPageInfo>() }
        fun itemsInPage(page: Int) = webtoonPages[page]?.stripCount ?: 1
        fun webtoonIndexOf(page: Int) = (0 until page).sumOf { itemsInPage(it) }
        fun webtoonPageAt(index: Int): Int {
            var start = 0
            for (page in 0 until pageCount) {
                start += itemsInPage(page)
                if (index < start) return page
            }
            return pageCount
        }

        // Save the page being read so "Continue Reading" resumes here.
        // On a style switch, first move the newly shown view to the current page
        // so its (stale) position isn't saved over the real one.
        LaunchedEffect(pagerState, listState, readingStyle) {
            val page = viewModel.currentPageIndex
            val pages = if (readingStyle == ReadingStyle.WEBTOON) {
                if (webtoonPageAt(listState.firstVisibleItemIndex) != page) {
                    listState.scrollToItem(webtoonIndexOf(page))
                }
                snapshotFlow { webtoonPageAt(listState.firstVisibleItemIndex) }
            } else {
                if (pagerState.currentPage != page) pagerState.scrollToPage(page)
                snapshotFlow { pagerState.currentPage }
            }
            pages.distinctUntilChanged().collect { page -> viewModel.onPageChanged(mediaId, page) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { showControls = !showControls }
                    )
                }
        ) {
            when (readingStyle) {
                ReadingStyle.HORIZONTAL_LTR, ReadingStyle.HORIZONTAL_RTL -> {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        reverseLayout = readingStyle == ReadingStyle.HORIZONTAL_RTL,
                        key = { it }
                    ) { page ->
                        if (page < pageCount) {
                            PageImage(page, mediaId, serverUrl)
                        } else {
                            NextChapterScreen(nextChapterId, onNextChapter, readingListName)
                        }
                    }
                }
                ReadingStyle.VERTICAL -> {
                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        key = { it }
                    ) { page ->
                        if (page < pageCount) {
                            PageImage(page, mediaId, serverUrl)
                        } else {
                            NextChapterScreen(nextChapterId, onNextChapter, readingListName)
                        }
                    }
                }
                ReadingStyle.WEBTOON -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        for (page in 0 until pageCount) {
                            val url = "$serverUrl/api/v1/books/$mediaId/page/$page"
                            val info = webtoonPages[page]
                            if (info == null) {
                                item(key = "p$page") {
                                    WebtoonPagePlaceholder(url) { webtoonPages[page] = it }
                                }
                            } else {
                                // Strip 0 keeps the placeholder's key so the scroll
                                // position stays anchored when the page expands.
                                items(info.stripCount, key = { if (it == 0) "p$page" else "p$page-$it" }) { strip ->
                                    WebtoonStrip(
                                        url = url,
                                        info = info,
                                        index = strip,
                                        contentDescription = if (strip == 0) "Page ${page + 1}" else null
                                    )
                                }
                            }
                        }
                        // Always show an end-of-chapter panel in webtoon mode so the
                        // "Read Next Chapter" action is reliably reachable (and the
                        // reader gives clear "End of Series" feedback when there's none).
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(300.dp)
                                    .background(Color.Black),
                                contentAlignment = Alignment.Center
                            ) {
                                if (nextChapterId != null) {
                                    GlassButton(
                                        onClick = { onNextChapter(nextChapterId!!) },
                                        ) {
                                        Icon(GlassIcons.ArrowRight, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(nextLabel(readingListName))
                                    }
                                } else {
                                    Text(
                                        text = endLabel(readingListName),
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showControls) {
                val currentDisplayPage = if (readingStyle == ReadingStyle.WEBTOON) webtoonPageAt(listState.firstVisibleItemIndex) + 1 else pagerState.currentPage + 1
                val displayPageText = if (currentDisplayPage > pageCount) "End of Chapter" else "$currentDisplayPage / $pageCount"
                
                // Top Bar using Liquid Glass
                GlassTopBar(
                    title = displayPageText,
                    onBack = onBack,
                    containerColor = Color.Black.copy(alpha = 0.6f),
                    actions = {
                        Box {
                            GlassPlainIconButton(onClick = { showSettingsMenu = true }) {
                                Icon(GlassIcons.Settings, contentDescription = "Settings", tint = Color.White)
                            }
                            
                            GlassDropdownMenu(
                                expanded = showSettingsMenu,
                                onDismissRequest = { showSettingsMenu = false },
                            ) {
                                val styles = listOf(
                                    ReadingStyle.HORIZONTAL_LTR to "Left to Right",
                                    ReadingStyle.HORIZONTAL_RTL to "Right to Left",
                                    ReadingStyle.VERTICAL to "Vertical",
                                    ReadingStyle.WEBTOON to "Webtoon"
                                )
                                
                                styles.forEach { (style, label) ->
                                    GlassDropdownMenuItem(
                                        text = label,
                                        trailingIcon = if (readingStyle == style) {
                                            { Icon(GlassIcons.Check, tint = Color.White, contentDescription = null) }
                                        } else null,
                                        onClick = {
                                            viewModel.updateReadingStyle(mediaId, style)
                                            showSettingsMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                )
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            GlassCircularProgress(color = Color.White)
        }
    }
}

@Composable
fun PageImage(page: Int, mediaId: Long, serverUrl: String) {
    val imageUrl = "$serverUrl/api/v1/books/$mediaId/page/$page"
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(imageUrl)
            .crossfade(true)
            .build(),
        contentDescription = "Page ${page + 1}",
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Fit
    )
}

@Composable
fun NextChapterScreen(nextChapterId: Long?, onNextChapter: (Long) -> Unit, readingListName: String? = null) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (nextChapterId != null) {
            GlassButton(
                onClick = { onNextChapter(nextChapterId) },
                ) {
                Icon(GlassIcons.ArrowRight, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(nextLabel(readingListName))
            }
        } else {
            Text(
                text = endLabel(readingListName),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge
            )
        }
    }
}

private fun nextLabel(readingListName: String?) =
    if (readingListName != null) "Next in $readingListName" else "Read Next Chapter"

private fun endLabel(readingListName: String?) =
    if (readingListName != null) "End of $readingListName" else "End of Series"
