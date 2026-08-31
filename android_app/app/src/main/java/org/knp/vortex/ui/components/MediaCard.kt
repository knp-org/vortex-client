package org.knp.vortex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import org.knp.liquidglass.components.GlassMediaRatios
import org.knp.liquidglass.components.GlassMediaTile
import org.knp.liquidglass.icons.GlassIcons
import org.knp.liquidglass.modifiers.bounceClick
import org.knp.liquidglass.modifiers.shimmer
import org.knp.liquidglass.theme.LiquidGlassColors

/**
 * Poster/thumbnail tile for a library item. Pure glue: it adapts Coil image
 * loading (including video-frame extraction) onto the library's
 * [GlassMediaTile]; the glass treatment, scrim and typography are the
 * library's.
 *
 * Pass [aspectRatio] to switch between poster and landscape shapes — see
 * [GlassMediaRatios].
 */
@Composable
fun MediaCard(
    title: String?,
    posterUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    year: Long? = null,
    videoUrl: String? = null,
    aspectRatio: Float = GlassMediaRatios.Poster
) {
    val context = LocalContext.current
    val imageRequest = remember(posterUrl, videoUrl) {
        ImageRequest.Builder(context)
            .data(posterUrl ?: videoUrl)
            .crossfade(true)
            .allowHardware(false) // Better compatibility for video frames
            .size(512)
            .apply {
                if (posterUrl == null && videoUrl != null) {
                    // Extract a frame from one second in
                    setParameter("video_frame_micros", 1_000_000L)
                }
            }
            .build()
    }

    GlassMediaTile(
        modifier = modifier.bounceClick(),
        aspectRatio = aspectRatio,
        onClick = onClick,
        media = {
            if (posterUrl != null || videoUrl != null) {
                var isError by remember(imageRequest) { mutableStateOf(false) }
                var isLoading by remember(imageRequest) { mutableStateOf(true) }

                if (!isError) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = title,
                        modifier = Modifier
                            .fillMaxSize()
                            .shimmer(isActive = isLoading),
                        contentScale = ContentScale.Crop,
                        onSuccess = { isLoading = false },
                        onError = {
                            isError = true
                            isLoading = false
                        }
                    )
                } else {
                    MediaCardPlaceholder()
                }

                // Video thumbnails (no poster art) get a subtle play affordance
                if (posterUrl == null && videoUrl != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(LiquidGlassColors.Scrim.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = GlassIcons.Play,
                            contentDescription = null,
                            tint = LiquidGlassColors.TextMuted,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            } else {
                MediaCardPlaceholder()
            }
        },
        overlay = {
            Column {
                Text(
                    text = title ?: "Unknown",
                    style = MaterialTheme.typography.titleSmall,
                    color = LiquidGlassColors.TextPrimary,
                    maxLines = 1
                )
                if (year != null && year > 0) {
                    Text(
                        text = "$year",
                        style = MaterialTheme.typography.bodySmall,
                        color = LiquidGlassColors.TextSecondary
                    )
                }
            }
        }
    )
}

@Composable
private fun MediaCardPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LiquidGlassColors.GlassSubtle),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = GlassIcons.Play,
            contentDescription = null,
            tint = LiquidGlassColors.TextDisabled,
            modifier = Modifier.size(48.dp)
        )
    }
}
