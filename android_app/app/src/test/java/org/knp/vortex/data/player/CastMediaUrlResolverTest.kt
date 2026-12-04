package org.knp.vortex.data.player

import android.app.Application
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CastMediaUrlResolverTest {
    private fun item(url: String) = MediaItem.Builder()
        .setMediaId("library/42").setUri(url).setMimeType("video/mp4").build()

    @Test
    fun rewritesLocalVideoAndSubtitlesWithoutChangingTokenPortOrMediaIdentity() {
        val item = item("http://127.0.0.1:3000/api/v1/stream/42?token=signed-token").buildUpon()
            .setSubtitleConfigurations(listOf(
                MediaItem.SubtitleConfiguration.Builder(Uri.parse("http://localhost:3000/subtitles/42?token=signed-token&lang=en"))
                    .setMimeType("text/vtt").setLanguage("en").setLabel("English").build(),
            )).build()
        val remote = CastMediaUrlResolver.rewriteForReceiver(item, "192.168.29.74")
        assertEquals("http://192.168.29.74:3000/api/v1/stream/42?token=signed-token", remote.localConfiguration?.uri.toString())
        assertEquals("library/42", remote.mediaId)
        val subtitle = requireNotNull(remote.localConfiguration).subtitleConfigurations.single()
        assertEquals("http://192.168.29.74:3000/subtitles/42?token=signed-token&lang=en", subtitle.uri.toString())
        assertEquals("English", subtitle.label)
        assertEquals("text/vtt", subtitle.mimeType)
        assertEquals("http://127.0.0.1:3000/api/v1/stream/42?token=signed-token", item.localConfiguration?.uri.toString())
    }

    @Test
    fun supportsIpv6AndLoopbackAliases() {
        for (host in listOf("[::1]", "localhost", "127.0.0.2", "0.0.0.0")) {
            val remote = CastMediaUrlResolver.rewriteForReceiver(item("http://$host:3000/video"), "192.168.29.74")
            assertEquals("http://192.168.29.74:3000/video", remote.localConfiguration?.uri.toString())
        }
    }

    @Test
    fun leavesRemoteServersUnchangedEvenWithoutPhoneWifiAddress() {
        for (url in listOf("https://media.example.com/video?token=test", "http://192.168.29.10:3000/video")) {
            val item = item(url)
            assertSame(item, CastMediaUrlResolver.rewriteForReceiver(item, null))
        }
    }

    @Test
    fun onlyRewritesArtworkFromTheLocalServer() {
        val local = item("http://127.0.0.1:3000/video").buildUpon()
            .setMediaMetadata(MediaMetadata.Builder().setArtworkUri(Uri.parse("http://127.0.0.1:3000/poster?token=test")).build()).build()
        assertEquals("http://192.168.29.74:3000/poster?token=test",
            CastMediaUrlResolver.rewriteForReceiver(local, "192.168.29.74").mediaMetadata.artworkUri.toString())
        val external = local.buildUpon().setMediaMetadata(MediaMetadata.Builder()
            .setArtworkUri(Uri.parse("https://images.example.com/poster.jpg")).build()).build()
        assertEquals(external.mediaMetadata.artworkUri,
            CastMediaUrlResolver.rewriteForReceiver(external, "192.168.29.74").mediaMetadata.artworkUri)
    }

    @Test(expected = CastAddressException::class)
    fun refusesToSendLocalhostWhenNoWifiAddressIsAvailable() {
        CastMediaUrlResolver.rewriteForReceiver(item("http://127.0.0.1:3000/video"), null)
    }
}
