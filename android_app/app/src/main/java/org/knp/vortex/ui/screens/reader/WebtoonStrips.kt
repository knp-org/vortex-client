package org.knp.vortex.ui.screens.reader

import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.DecodeResult
import coil.decode.Decoder
import coil.decode.ImageSource
import coil.fetch.SourceResult
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.Options
import coil.request.SuccessResult
import coil.size.Dimension
import kotlinx.coroutines.runInterruptible
import org.knp.liquidglass.components.GlassCircularProgress
import java.io.File

/*
 * Webtoon pages are often 20–50k px tall. Decoded whole they exceed the GPU texture
 * limit and take 100+ MB each, so they never show. Instead each page is split into
 * strips that are separate LazyColumn items: only visible strips are decoded (via
 * BitmapRegionDecoder) and each is memory-cached as a normal small bitmap.
 */

/** Source size of a webtoon page, read from its header without decoding pixels. */
data class WebtoonPageInfo(val width: Int, val height: Int, val regionDecodable: Boolean) {
    private val stripSourceHeight
        get() = (width * STRIP_ASPECT).coerceIn(1, MAX_STRIP_SOURCE_HEIGHT)

    val stripCount: Int
        get() = if (regionDecodable) (height + stripSourceHeight - 1) / stripSourceHeight else 1

    fun stripRect(index: Int): Rect {
        if (stripCount == 1) return Rect(0, 0, width, height)
        val top = index * stripSourceHeight
        return Rect(0, top, width, minOf(top + stripSourceHeight, height))
    }

    private companion object {
        /** Strip height as a multiple of the page width (≈ two screens tall on a phone). */
        const val STRIP_ASPECT = 2
        /** Keeps strips from very wide pages well under the GPU texture limit. */
        const val MAX_STRIP_SOURCE_HEIGHT = 4096
        val REGION_MIME = setOf("image/jpeg", "image/png", "image/webp", "image/heif", "image/heic")
    }

    class Factory : Decoder.Factory {
        override fun create(result: SourceResult, options: Options, imageLoader: ImageLoader) =
            Decoder {
                runInterruptible {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(result.source.file().toFile().path, bounds)
                    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Unreadable page image" }
                    val info = WebtoonPageInfo(
                        bounds.outWidth,
                        bounds.outHeight,
                        bounds.outMimeType in REGION_MIME
                    )
                    DecodeResult(InfoDrawable(info), isSampled = false)
                }
            }
    }
}

/** Carries [WebtoonPageInfo] out of a Coil request; never drawn. */
private class InfoDrawable(val info: WebtoonPageInfo) : Drawable() {
    override fun draw(canvas: Canvas) = Unit
    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSPARENT
}

/** Decodes one horizontal [rect] of the page, downsampled to the target width. */
private class StripDecoder(
    private val source: ImageSource,
    private val options: Options,
    private val rect: Rect,
) : Decoder {
    override suspend fun decode() = runInterruptible {
        val decoder = RegionDecoders.get(source.file().toFile())
        val targetW = (options.size.width as? Dimension.Pixels)?.px ?: rect.width()
        var sample = 1
        while (rect.width() / (sample * 2) >= targetW) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = decoder.decodeRegion(rect, opts) ?: error("Strip decode failed")
        DecodeResult(BitmapDrawable(options.context.resources, bitmap), isSampled = sample > 1)
    }

    class Factory(private val rect: Rect) : Decoder.Factory {
        override fun create(result: SourceResult, options: Options, imageLoader: ImageLoader) =
            StripDecoder(result.source, options, rect)
    }
}

/**
 * Region decoders are costly to open (JPEG builds an index over the whole file), so
 * reuse them across a page's strips. BitmapRegionDecoder is internally synchronized.
 */
private object RegionDecoders {
    private val cache = LruCache<String, BitmapRegionDecoder>(4)

    @Synchronized
    fun get(file: File): BitmapRegionDecoder {
        val key = "${file.path}:${file.length()}:${file.lastModified()}"
        return cache.get(key) ?: BitmapRegionDecoder.newInstance(file.path).also { cache.put(key, it) }
    }
}

/** Screen-tall placeholder that loads the page's size, then reports it via [onInfo]. */
@Composable
fun WebtoonPagePlaceholder(url: String, onInfo: (WebtoonPageInfo) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(url) {
        val request = ImageRequest.Builder(context)
            .data(url)
            .decoderFactory(WebtoonPageInfo.Factory())
            .memoryCachePolicy(CachePolicy.DISABLED)
            .build()
        val info = ((context.imageLoader.execute(request) as? SuccessResult)
            ?.drawable as? InfoDrawable)?.info
        // On failure fall back to a single, plainly decoded item.
        onInfo(info ?: WebtoonPageInfo(1, 1, regionDecodable = false))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(LocalConfiguration.current.screenHeightDp.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCircularProgress(color = Color.White)
    }
}

/** One strip of a webtoon page, sized up front so the list never jumps. */
@Composable
fun WebtoonStrip(url: String, info: WebtoonPageInfo, index: Int, contentDescription: String?) {
    val rect = info.stripRect(index)
    val request = ImageRequest.Builder(LocalContext.current)
        .data(url)
        .apply {
            if (info.stripCount > 1) {
                decoderFactory(StripDecoder.Factory(rect))
                memoryCacheKey("$url#strip$index")
            }
        }
        .build()
    val sizeModifier = if (info.width > 1) {
        Modifier.aspectRatio(rect.width().toFloat() / rect.height())
    } else Modifier
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        modifier = Modifier.fillMaxWidth().then(sizeModifier),
        contentScale = ContentScale.FillWidth
    )
}
