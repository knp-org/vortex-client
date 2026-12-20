package org.knp.vortex.ui.screens.gallery

import org.knp.liquidglass.icons.GlassIcons

import org.knp.liquidglass.components.glassSurface

import org.knp.liquidglass.theme.LiquidGlassShapes

import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.liquidglass.components.GlassDropdownMenu
import org.knp.liquidglass.components.GlassDropdownMenuItem

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.knp.vortex.data.remote.ImageDto
import org.knp.vortex.ui.screens.library.LibraryEmpty
import org.knp.vortex.ui.screens.library.LibraryError
import org.knp.vortex.ui.screens.library.LibraryLoading
import org.knp.vortex.ui.screens.library.LibraryScaffold
import org.knp.vortex.ui.screens.library.serverPathUrl

/**
 * A photo album: square thumbnail grid; tapping a photo opens a full-screen lightbox
 * with swipe next/prev, pinch and double-tap zoom, and tap-to-toggle chrome. The top
 * bar starts a slideshow; the lightbox also casts photos and sets them as wallpaper.
 * Thumbnails use the public thumbnail endpoint; the full-size photo endpoint is behind
 * auth, so the lightbox appends the `?token=` query the server accepts.
 */
@Composable
fun GalleryDetailScreen(
    onBack: () -> Unit,
    viewModel: GalleryDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var lightboxIndex by remember { mutableStateOf<Int?>(null) }
    var slideshow by remember { mutableStateOf(false) }
    val castAvailable = remember { viewModel.photoCaster.isAvailable() }
    val castConnected by viewModel.photoCaster.connected.collectAsState()
    val hasPhotos = uiState.images.isNotEmpty()
    var sortMenuOpen by remember { mutableStateOf(false) }

    LibraryScaffold(
        title = uiState.gallery?.name ?: "Album",
        onBack = onBack,
        actions = {
            if (uiState.images.size > 1) {
                Box {
                    GlassPlainIconButton(onClick = { sortMenuOpen = true }) {
                        Icon(GlassIcons.Sort, contentDescription = "Sort photos", tint = Color.White)
                    }
                    GlassDropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        PhotoSort.entries.forEach { option ->
                            GlassDropdownMenuItem(
                                text = option.label,
                                selected = option == uiState.sort,
                                onClick = { sortMenuOpen = false; viewModel.setSort(option) }
                            )
                        }
                    }
                }
            }
            if (hasPhotos) {
                GlassPlainIconButton(onClick = { slideshow = true; lightboxIndex = 0 }) {
                    Icon(GlassIcons.Slideshow, contentDescription = "Slideshow", tint = Color.White)
                }
            }
        }
    ) {
        when {
            uiState.isLoading -> LibraryLoading()
            uiState.error != null -> LibraryError(uiState.error)
            !hasPhotos -> LibraryEmpty("This album has no photos yet.")
            else -> {
                val images = uiState.images
                uiState.gallery!!.description?.takeIf { it.isNotBlank() }?.let { desc ->
                    Text(
                        text = desc,
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 100.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(images) { index, image ->
                        AsyncImage(
                            model = serverPathUrl(image.thumb_url, uiState.serverUrl),
                            contentDescription = image.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .glassSurface(LiquidGlassShapes.Small)
                                .clickable { slideshow = false; lightboxIndex = index }
                        )
                    }
                }
            }
        }
    }

    lightboxIndex?.let { start ->
        val images = uiState.images
        if (images.isNotEmpty()) {
            PhotoLightbox(
                images = images,
                startIndex = start.coerceIn(0, images.lastIndex),
                fullUrl = { viewModel.fullImageUrl(it) },
                thumbUrl = { serverPathUrl(it.thumb_url, uiState.serverUrl) },
                onDismiss = { lightboxIndex = null },
                startSlideshow = slideshow,
                actions = LightboxActions(
                    castAvailable = castAvailable,
                    castConnected = castConnected,
                    onShowOnCast = viewModel::castPhoto,
                    onSetWallpaper = viewModel::openWallpaperCropper,
                    message = uiState.message,
                    onMessageShown = viewModel::clearMessage,
                ),
            )
        }
    }

    // Over the lightbox: frame, zoom and position the photo before applying it.
    if (uiState.wallpaperImage != null) {
        val screen = remember { viewModel.screenSize() }
        WallpaperCropper(
            bitmap = uiState.wallpaperBitmap,
            screen = screen,
            applying = uiState.settingWallpaper,
            message = uiState.message,
            onMessageShown = viewModel::clearMessage,
            onApply = viewModel::applyWallpaper,
            onDismiss = viewModel::closeWallpaperCropper,
        )
    }
}
