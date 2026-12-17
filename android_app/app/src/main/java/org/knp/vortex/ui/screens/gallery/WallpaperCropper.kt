package org.knp.vortex.ui.screens.gallery

import android.graphics.Bitmap
import android.graphics.Rect
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt
import org.knp.liquidglass.components.GlassAlert
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.liquidglass.components.GlassPrimaryButton
import org.knp.liquidglass.components.GlassSegmentedControl
import org.knp.liquidglass.icons.GlassIcons

/** Furthest the user can zoom in, relative to the photo just filling the frame. */
private const val MAX_ZOOM = 8f

/**
 * Full-screen wallpaper cropper. A frame with the exact shape of the device screen sits
 * over the photo; pinch to zoom (around the fingers), drag to move, double-tap to reset.
 * The photo always covers the frame, so the wallpaper never gets empty bands. Choosing
 * Home / Lock / Both and confirming hands the framed region, in [bitmap] pixels, to
 * [onApply].
 *
 * [bitmap] is null while the photo downloads.
 */
@Composable
internal fun WallpaperCropper(
    bitmap: Bitmap?,
    screen: Size,
    applying: Boolean,
    message: String?,
    onMessageShown: () -> Unit,
    onApply: (Rect, WallpaperTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    var targetIndex by remember { mutableIntStateOf(WallpaperTarget.BOTH.ordinal) }
    // The framed region, kept up to date by the crop surface, read on confirm.
    var crop by remember { mutableIntStateOf(0) } // bumps when [cropRect] changes
    val cropRect = remember { Rect() }

    BackHandler(onBack = onDismiss)

    LaunchedEffect(message) {
        if (message != null) {
            kotlinx.coroutines.delay(3000)
            onMessageShown()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            // Swallow taps so nothing reaches the lightbox underneath.
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassPlainIconButton(onClick = onDismiss, enabled = !applying) {
                    Icon(GlassIcons.Close, contentDescription = "Cancel", tint = Color.White)
                }
                Text(
                    "Set wallpaper",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap == null) {
                    GlassCircularProgress(modifier = Modifier.size(36.dp), color = Color.White)
                } else {
                    CropSurface(
                        bitmap = bitmap,
                        screen = screen,
                        onCropChanged = { rect ->
                            cropRect.set(rect)
                            crop++
                        },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Pinch to zoom · drag to move · double-tap to reset",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall
                )
                GlassSegmentedControl(
                    options = WallpaperTarget.entries.map { it.shortLabel },
                    selectedIndex = targetIndex,
                    onSelected = { if (!applying) targetIndex = it },
                )
                GlassPrimaryButton(
                    onClick = { onApply(Rect(cropRect), WallpaperTarget.entries[targetIndex]) },
                    enabled = bitmap != null && !applying && crop > 0,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (applying) {
                        GlassCircularProgress(modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Setting wallpaper…")
                    } else {
                        Icon(GlassIcons.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Set wallpaper")
                    }
                }
            }
        }

        message?.let {
            GlassAlert(
                message = it,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 160.dp)
            )
        }
    }
}

/**
 * The photo under a screen-shaped frame. Geometry, all in surface pixels:
 * the photo is drawn at scale `s = cover * zoom` (cover = the scale at which it just
 * fills the frame) with its centre `offset` away from the frame's centre. [onCropChanged]
 * gets the framed region mapped back into bitmap pixels after every change.
 */
@Composable
private fun CropSurface(
    bitmap: Bitmap,
    screen: Size,
    onCropChanged: (Rect) -> Unit,
) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    var zoom by remember(bitmap) { mutableFloatStateOf(1f) }
    var offsetX by remember(bitmap) { mutableFloatStateOf(0f) }
    var offsetY by remember(bitmap) { mutableFloatStateOf(0f) }
    val margin = with(LocalDensity.current) { 24.dp.toPx() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val areaW = constraints.maxWidth.toFloat()
        val areaH = constraints.maxHeight.toFloat()
        // Largest screen-shaped frame that fits the area with a margin.
        val aspect = screen.width.toFloat() / screen.height
        val frame = run {
            val maxW = areaW - 2 * margin
            val maxH = areaH - 2 * margin
            if (maxW / maxH > aspect) ComposeSize(maxH * aspect, maxH) else ComposeSize(maxW, maxW / aspect)
        }
        val frameLeft = (areaW - frame.width) / 2
        val frameTop = (areaH - frame.height) / 2
        val cover = max(frame.width / bitmap.width, frame.height / bitmap.height)

        fun clamp() {
            val s = cover * zoom
            val maxX = (bitmap.width * s - frame.width) / 2
            val maxY = (bitmap.height * s - frame.height) / 2
            offsetX = offsetX.coerceIn(-maxX, maxX)
            offsetY = offsetY.coerceIn(-maxY, maxY)
        }

        // Report the framed region whenever the framing changes.
        LaunchedEffect(bitmap, zoom, offsetX, offsetY, frame) {
            val s = cover * zoom
            val left = bitmap.width / 2f + (-frame.width / 2 - offsetX) / s
            val top = bitmap.height / 2f + (-frame.height / 2 - offsetY) / s
            onCropChanged(
                Rect(
                    left.roundToInt(),
                    top.roundToInt(),
                    (left + frame.width / s).roundToInt(),
                    (top + frame.height / s).roundToInt(),
                )
            )
        }

        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(bitmap, frame) {
                    detectTapGestures(onDoubleTap = {
                        zoom = 1f; offsetX = 0f; offsetY = 0f
                    })
                }
                .pointerInput(bitmap, frame) {
                    detectTransformGestures { centroid, pan, gestureZoom, _ ->
                        val newZoom = (zoom * gestureZoom).coerceIn(1f, MAX_ZOOM)
                        val k = newZoom / zoom
                        // Zoom around the fingers: the point under them stays put.
                        val cx = centroid.x - (frameLeft + frame.width / 2)
                        val cy = centroid.y - (frameTop + frame.height / 2)
                        offsetX = cx + (offsetX - cx) * k + pan.x
                        offsetY = cy + (offsetY - cy) * k + pan.y
                        zoom = newZoom
                        clamp()
                    }
                }
        ) {
            val s = cover * zoom
            val drawW = bitmap.width * s
            val drawH = bitmap.height * s
            val centreX = frameLeft + frame.width / 2 + offsetX
            val centreY = frameTop + frame.height / 2 + offsetY
            drawImage(
                image = image,
                dstOffset = IntOffset((centreX - drawW / 2).roundToInt(), (centreY - drawH / 2).roundToInt()),
                dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt()),
                filterQuality = FilterQuality.High,
            )

            // Dim everything outside the frame.
            clipRect(frameLeft, frameTop, frameLeft + frame.width, frameTop + frame.height, ClipOp.Difference) {
                drawRect(Color.Black.copy(alpha = 0.65f))
            }

            // Frame outline plus faint rule-of-thirds guides.
            val guide = Color.White.copy(alpha = 0.25f)
            for (i in 1..2) {
                val x = frameLeft + frame.width * i / 3
                val y = frameTop + frame.height * i / 3
                drawLine(guide, Offset(x, frameTop), Offset(x, frameTop + frame.height), strokeWidth = 1.dp.toPx())
                drawLine(guide, Offset(frameLeft, y), Offset(frameLeft + frame.width, y), strokeWidth = 1.dp.toPx())
            }
            drawRect(
                color = Color.White,
                topLeft = Offset(frameLeft, frameTop),
                size = frame,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
    }
}
