package org.knp.vortex.ui.screens.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.knp.liquidglass.components.GlassAlert
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassDropdownMenu
import org.knp.liquidglass.components.GlassDropdownMenuItem
import org.knp.liquidglass.components.GlassMenuDivider
import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.liquidglass.icons.GlassIcons
import org.knp.vortex.data.remote.ImageDto

/** Seconds each photo stays up during a slideshow. */
private val SLIDESHOW_INTERVALS = listOf(3, 5, 10, 20)

/** What the lightbox can do with a photo beyond viewing it. */
class LightboxActions(
    /** Cast is usable on this device (shows the Cast button). */
    val castAvailable: Boolean,
    /** A Cast session is connected: every settled photo is mirrored to the TV. */
    val castConnected: Boolean,
    val onShowOnCast: (ImageDto) -> Unit,
    val settingWallpaper: Boolean,
    val onSetWallpaper: (ImageDto, WallpaperTarget) -> Unit,
    /** One-shot status line; [onMessageShown] clears it. */
    val message: String?,
    val onMessageShown: () -> Unit,
)

/**
 * Full-screen lightbox: swipe (or chevron-tap) between photos, pinch or double-tap to
 * zoom, drag to pan while zoomed, single tap to show/hide the chrome. Back dismisses.
 * The top bar adds a slideshow toggle, a Cast button and a menu to set the photo as
 * wallpaper or change the slideshow speed.
 *
 * Zoom gestures are hand-rolled instead of `detectTransformGestures` because that
 * detector consumes single-finger drags even at 1x, which would block the pager's swipe:
 * here events are only consumed for multi-touch, or any touch while zoomed in.
 */
@Composable
internal fun PhotoLightbox(
    images: List<ImageDto>,
    startIndex: Int,
    fullUrl: (ImageDto) -> String,
    thumbUrl: (ImageDto) -> String?,
    onDismiss: () -> Unit,
    actions: LightboxActions,
    startSlideshow: Boolean = false,
) {
    val pagerState = rememberPagerState(initialPage = startIndex) { images.size }
    val scope = rememberCoroutineScope()
    var chromeVisible by remember { mutableStateOf(!startSlideshow) }
    var playing by remember { mutableStateOf(startSlideshow) }
    var intervalIndex by remember { mutableIntStateOf(1) }
    var menuOpen by remember { mutableStateOf(false) }

    BackHandler(onBack = onDismiss)

    // Slideshow: advance after each interval, wrapping to the first photo.
    LaunchedEffect(playing, pagerState.settledPage, intervalIndex) {
        if (!playing || images.size < 2) return@LaunchedEffect
        delay(SLIDESHOW_INTERVALS[intervalIndex] * 1000L)
        val next = (pagerState.settledPage + 1) % images.size
        if (next == 0) pagerState.scrollToPage(0) else pagerState.animateScrollToPage(next)
    }

    // Don't let the screen sleep mid-slideshow.
    val view = LocalView.current
    DisposableEffect(playing) {
        view.keepScreenOn = playing
        onDispose { view.keepScreenOn = false }
    }

    // Mirror the settled photo to the TV while casting (swipes and slideshow alike).
    LaunchedEffect(actions.castConnected, pagerState.settledPage) {
        if (actions.castConnected) images.getOrNull(pagerState.settledPage)?.let(actions.onShowOnCast)
    }

    LaunchedEffect(actions.message) {
        if (actions.message != null) {
            delay(3000)
            actions.onMessageShown()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1
        ) { page ->
            ZoomablePhoto(
                image = images[page],
                isSettled = pagerState.settledPage == page,
                fullUrl = fullUrl,
                thumbUrl = thumbUrl,
                onTap = { chromeVisible = !chromeVisible },
            )
        }

        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(Modifier.fillMaxSize()) {
                // Top bar: counter, slideshow, cast, more, close.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            append("${pagerState.currentPage + 1} / ${images.size}")
                            if (actions.castConnected) append("  ·  Casting")
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 12.dp).weight(1f)
                    )
                    if (actions.settingWallpaper) {
                        GlassCircularProgress(modifier = Modifier.padding(8.dp).size(20.dp), color = Color.White)
                    }
                    if (images.size > 1) {
                        GlassPlainIconButton(onClick = { playing = !playing }) {
                            Icon(
                                if (playing) GlassIcons.Pause else GlassIcons.Slideshow,
                                contentDescription = if (playing) "Pause slideshow" else "Start slideshow",
                                tint = Color.White
                            )
                        }
                    }
                    if (actions.castAvailable) {
                        AndroidView(
                            factory = { viewContext ->
                                androidx.mediarouter.app.MediaRouteButton(viewContext).apply {
                                    contentDescription = "Cast to TV"
                                    com.google.android.gms.cast.framework.CastButtonFactory
                                        .setUpMediaRouteButton(viewContext, this)
                                }
                            },
                            modifier = Modifier.size(48.dp),
                        )
                    }
                    Box {
                        GlassPlainIconButton(onClick = { menuOpen = true }) {
                            Icon(GlassIcons.MoreVertical, contentDescription = "More", tint = Color.White)
                        }
                        GlassDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            WallpaperTarget.entries.forEach { target ->
                                GlassDropdownMenuItem(
                                    text = "Set as wallpaper: ${target.label}",
                                    enabled = !actions.settingWallpaper,
                                    leadingIcon = { Icon(GlassIcons.Wallpaper, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        images.getOrNull(pagerState.currentPage)
                                            ?.let { actions.onSetWallpaper(it, target) }
                                    }
                                )
                            }
                            if (images.size > 1) {
                                GlassMenuDivider()
                                SLIDESHOW_INTERVALS.forEachIndexed { index, seconds ->
                                    GlassDropdownMenuItem(
                                        text = "Slideshow: every ${seconds}s",
                                        selected = index == intervalIndex,
                                        leadingIcon = { Icon(GlassIcons.Timer, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            intervalIndex = index
                                            playing = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                    GlassPlainIconButton(onClick = onDismiss) {
                        Icon(GlassIcons.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                // Prev/next chevrons for one-tap navigation.
                if (pagerState.currentPage > 0) {
                    GlassPlainIconButton(
                        onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                    ) {
                        Icon(GlassIcons.ChevronLeft, contentDescription = "Previous photo", tint = Color.White)
                    }
                }
                if (pagerState.currentPage < images.lastIndex) {
                    GlassPlainIconButton(
                        onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                    ) {
                        Icon(GlassIcons.ChevronRight, contentDescription = "Next photo", tint = Color.White)
                    }
                }

                // Bottom caption.
                images.getOrNull(pagerState.currentPage)?.let { image ->
                    val caption = listOfNotNull(
                        image.title,
                        image.taken_at?.take(10)
                    ).joinToString("  ·  ")
                    if (caption.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = caption,
                                color = Color.White.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        // Status (wallpaper set / cast problem) stays visible even with chrome hidden.
        actions.message?.let { message ->
            GlassAlert(
                message = message,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 72.dp)
            )
        }
    }
}

/** One pager page: thumbnail-then-full image with pinch/double-tap zoom and pan. */
@Composable
private fun ZoomablePhoto(
    image: ImageDto,
    isSettled: Boolean,
    fullUrl: (ImageDto) -> String,
    thumbUrl: (ImageDto) -> String?,
    onTap: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    // Reset zoom once the photo is swiped away so it reopens at 1x.
    LaunchedEffect(isSettled) {
        if (!isSettled) {
            scale = 1f; offsetX = 0f; offsetY = 0f
        }
    }

    fun clampOffsets(boxWidth: Int, boxHeight: Int) {
        val maxX = boxWidth * (scale - 1f) / 2f
        val maxY = boxHeight * (scale - 1f) / 2f
        offsetX = offsetX.coerceIn(-maxX, maxX)
        offsetY = offsetY.coerceIn(-maxY, maxY)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(image.id) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f; offsetX = 0f; offsetY = 0f
                        } else {
                            scale = 2.5f
                        }
                    }
                )
            }
            .pointerInput(image.id) {
                // Pinch-zoom + pan-while-zoomed. Consumes events only for
                // multi-touch or when zoomed, so 1x single-finger drags fall
                // through to the pager (easy swipe next/prev).
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.none { it.pressed }) break
                        val multiTouch = event.changes.size > 1
                        if (!multiTouch && scale <= 1f) continue

                        scale = (scale * event.calculateZoom()).coerceIn(1f, 6f)
                        if (scale > 1f) {
                            val pan = event.calculatePan()
                            offsetX += pan.x
                            offsetY += pan.y
                            clampOffsets(size.width, size.height)
                        } else {
                            offsetX = 0f; offsetY = 0f
                        }
                        event.changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val transform = Modifier
            .fillMaxSize()
            .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offsetX, translationY = offsetY)
        // Instant preview: the (usually cached) thumbnail sits behind the
        // full-resolution photo, which pops in over it once loaded.
        thumbUrl(image)?.let { thumb ->
            AsyncImage(model = thumb, contentDescription = null, contentScale = ContentScale.Fit, modifier = transform)
        }
        AsyncImage(model = fullUrl(image), contentDescription = image.title, contentScale = ContentScale.Fit, modifier = transform)
    }
}
