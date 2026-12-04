package org.knp.vortex.data.player

import android.app.Application
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class VideoPlaybackHandoffTest {
    private val item = MediaItem.Builder().setMediaId("http://server/api/v1/stream/42")
        .setUri("http://server/api/v1/stream/42?token=test").setMimeType("video/mp4").build()

    @Test
    fun castingTransfersPositionAndPausesPhoneBeforeLoadingReceiver() {
        val local = FakePlayer(item, 42_000, true)
        val remote = FakePlayer()
        remote.beforeLoad = { assertFalse(local.playWhenReady) }
        val handoff = VideoPlaybackHandoff(local.player, remote.player)
        handoff.connect()
        assertSame(remote.player, handoff.player.value)
        assertEquals(item.mediaId, remote.item?.mediaId)
        assertEquals(item.localConfiguration?.uri, remote.item?.localConfiguration?.uri)
        assertEquals(42_000L, remote.position)
        assertTrue(remote.playWhenReady)
        assertEquals(1, remote.loads)
    }

    @Test
    fun pausedVideoStaysPausedOnReceiver() {
        val remote = FakePlayer()
        VideoPlaybackHandoff(FakePlayer(item, 10_000, false).player, remote.player).connect()
        assertFalse(remote.playWhenReady)
        assertFalse(VortexCastMediaItemConverter().toMediaQueueItem(requireNotNull(remote.item)).autoplay)
    }

    @Test
    fun rejoiningSameVideoKeepsReceiverPositionAndPauseState() {
        val local = FakePlayer(item, 10_000, true)
        val remote = FakePlayer(item, 80_000, false)
        val handoff = VideoPlaybackHandoff(local.player, remote.player)
        handoff.connect()
        assertEquals(0, remote.loads)
        assertEquals(80_000L, remote.position)
        assertFalse(remote.playWhenReady)
        handoff.disconnect(true)
        assertEquals(80_000L, local.position)
        assertFalse(local.playWhenReady)
    }

    @Test
    fun disconnectRestoresLastPositionEvenAfterCastClearsTimeline() {
        val local = FakePlayer(item, 10_000, true)
        val remote = FakePlayer()
        val handoff = VideoPlaybackHandoff(local.player, remote.player)
        handoff.connect()
        remote.position = 90_000
        handoff.checkpoint()
        remote.item = null
        remote.position = 0
        remote.duration = C.TIME_UNSET
        handoff.checkpoint()
        handoff.disconnect(true)
        assertSame(local.player, handoff.player.value)
        assertEquals(90_000L, local.position)
        assertTrue(local.playWhenReady)
    }

    @Test
    fun disconnectInBackgroundDoesNotStartPhonePlayback() {
        val local = FakePlayer(item, 10_000, true)
        val handoff = VideoPlaybackHandoff(local.player, FakePlayer().player)
        handoff.connect()
        handoff.disconnect(false)
        assertFalse(local.playWhenReady)
    }

    @Test
    fun differentServerOrEpisodeReplacesRemoteVideo() {
        val otherItem = item.buildUpon().setMediaId("http://other/api/v1/stream/42").build()
        val remote = FakePlayer(otherItem, 80_000, false)
        val handoff = VideoPlaybackHandoff(FakePlayer(item, 10_000, true).player, remote.player)
        handoff.connect()
        handoff.connect()
        assertEquals(1, remote.loads)
        assertEquals(item.mediaId, remote.item?.mediaId)
        assertEquals(10_000L, remote.position)
    }

    @Test
    fun missingCastServicesLeavesLocalPlaybackWorking() {
        val local = FakePlayer(item, 10_000, true)
        val handoff = VideoPlaybackHandoff(local.player, null)
        handoff.connect()
        handoff.disconnect(true)
        assertSame(local.player, handoff.player.value)
        assertTrue(local.playWhenReady)
    }

    @Test
    fun addressResolutionFailureDoesNotInterruptLocalVideo() {
        val local = FakePlayer(item, 10_000, true)
        val remote = FakePlayer()
        val handoff = VideoPlaybackHandoff(local.player, remote.player) {
            throw CastAddressException("Wi-Fi is unavailable")
        }
        assertThrows(CastAddressException::class.java) { handoff.connect() }
        assertSame(local.player, handoff.player.value)
        assertTrue(local.playWhenReady)
        assertEquals(0, remote.loads)
    }

    @Test
    fun staleReceiverUrlIsReplacedWhenPhoneNetworkAddressChanges() {
        val remote = FakePlayer(item, 80_000, true)
        val handoff = VideoPlaybackHandoff(FakePlayer(item, 10_000, true).player, remote.player) {
            it.buildUpon().setUri("http://192.168.29.74:3000/api/v1/stream/42?token=test").build()
        }
        handoff.connect()
        assertEquals(1, remote.loads)
        assertEquals(item.mediaId, remote.item?.mediaId)
        assertEquals("192.168.29.74", remote.item?.localConfiguration?.uri?.host)
    }

    private class FakePlayer(
        var item: MediaItem? = null,
        var position: Long = 0,
        var playWhenReady: Boolean = false,
    ) {
        var duration = 120_000L
        var loads = 0
        var beforeLoad: () -> Unit = {}
        val player = Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { proxy, method, args ->
            when (method.name) {
                "equals" -> proxy === args[0]
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "FakePlayer"
                "getCurrentMediaItem" -> item
                "getCurrentPosition" -> position
                "getDuration" -> duration
                "getPlayWhenReady" -> playWhenReady
                "getPlaybackState" -> if (item == null) Player.STATE_IDLE else Player.STATE_READY
                "setPlayWhenReady" -> { playWhenReady = args[0] as Boolean; null }
                "pause" -> { playWhenReady = false; null }
                "seekTo" -> { position = args[0] as Long; null }
                "prepare" -> null
                "setMediaItem" -> {
                    beforeLoad()
                    item = args[0] as MediaItem
                    position = args[1] as Long
                    loads++
                    null
                }
                else -> error("Unexpected player call: ${method.name}")
            }
        } as Player
    }
}
