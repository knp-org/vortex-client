package org.knp.vortex.data.player

import android.app.Application
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaQueueItem
import com.google.android.gms.cast.MediaTrack
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class VortexCastMediaItemConverterTest {
    private val converter = VortexCastMediaItemConverter()

    @Test
    fun preservesAuthenticatedVideoAndSubtitleUrlsAndMediaIdentity() {
        val url = "http://192.168.1.2:8080/api/v1/stream/42?token=test"
        val subtitleUrl = "http://192.168.1.2:8080/api/v1/stream/42/subtitle/0?token=test"
        val item = MediaItem.Builder().setMediaId("server/42").setUri(url)
            .setMimeType("video/mp4")
            .setMediaMetadata(MediaMetadata.Builder().setTitle("Test movie").build())
            .setSubtitleConfigurations(listOf(
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitleUrl))
                    .setMimeType("text/vtt").setLanguage("en").setLabel("English").build(),
            )).build()
        val queueItem = converter.toMediaQueueItem(item)
        val media = requireNotNull(queueItem.media)
        assertEquals("server/42", media.contentId)
        assertEquals(url, media.contentUrl)
        assertEquals("video/mp4", media.contentType)
        assertEquals(MediaInfo.STREAM_TYPE_BUFFERED, media.streamType)
        assertEquals("Test movie", media.metadata?.getString(com.google.android.gms.cast.MediaMetadata.KEY_TITLE))
        val track = requireNotNull(media.mediaTracks).single()
        assertEquals(subtitleUrl, track.contentId)
        assertEquals(MediaTrack.TYPE_TEXT, track.type)
        assertEquals("en", track.language)
        val restored = converter.toMediaItem(queueItem)
        assertEquals(item.mediaId, restored.mediaId)
        assertEquals(item.localConfiguration?.uri, restored.localConfiguration?.uri)
    }

    @Test
    fun acceptsResumedQueueFromAnotherSenderWithoutVortexCustomData() {
        val queueItem = MediaQueueItem.Builder(
            MediaInfo.Builder("other-video").setContentUrl("https://example.com/video.mp4")
                .setContentType("video/mp4").setStreamType(MediaInfo.STREAM_TYPE_BUFFERED).build()
        ).build()
        val item = converter.toMediaItem(queueItem)
        assertEquals("other-video", item.mediaId)
        assertEquals("https://example.com/video.mp4", item.localConfiguration?.uri.toString())
    }
}
