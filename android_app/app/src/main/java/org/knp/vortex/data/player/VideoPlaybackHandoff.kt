package org.knp.vortex.data.player

import androidx.media3.common.Player
import androidx.media3.common.MediaItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Keeps a last known remote position because Cast clears its timeline on disconnect. */
class VideoPlaybackHandoff(
    private val local: Player,
    private val remote: Player?,
    private val prepareRemoteItem: (MediaItem) -> MediaItem = { it },
) {
    private val _player = MutableStateFlow(local)
    val player = _player.asStateFlow()
    val isCasting: Boolean get() = remote != null && _player.value === remote
    private var remotePosition = 0L
    private var remotePlayWhenReady = false

    fun checkpoint() {
        if (isCasting && remote!!.currentMediaItem?.mediaId == local.currentMediaItem?.mediaId &&
            remote.duration > 0) {
            checkpoint(remote.currentPosition, remote.playWhenReady)
        }
    }

    fun checkpoint(position: Long, playWhenReady: Boolean) {
        if (!isCasting) return
        remotePosition = position.coerceAtLeast(0)
        remotePlayWhenReady = playWhenReady
    }

    fun connect() {
        if (remote == null || isCasting) return
        val item = local.currentMediaItem ?: return
        // Validate/resolve the receiver URL before interrupting local playback.
        val receiverItem = prepareRemoteItem(item)
        remotePosition = local.currentPosition.coerceAtLeast(0)
        remotePlayWhenReady = local.playWhenReady
        local.pause()
        _player.value = remote
        if (remote.currentMediaItem?.mediaId == item.mediaId &&
            remote.currentMediaItem?.localConfiguration?.uri == receiverItem.localConfiguration?.uri &&
            remote.playbackState != Player.STATE_IDLE) {
            // Rejoin this video's existing session without resetting its position or pause state.
            checkpoint()
        } else {
            // Include autoplay in LOAD itself: a subsequent PAUSE can arrive before
            // the receiver finishes loading and otherwise briefly start a paused video.
            val castItem = receiverItem.buildUpon().setTag(CastPlaybackOptions(remotePlayWhenReady)).build()
            remote.setMediaItem(castItem, remotePosition)
            remote.prepare()
            remote.playWhenReady = remotePlayWhenReady
        }
    }

    fun disconnect(resumeLocal: Boolean) {
        if (!isCasting) return
        // Use the checkpoint; the receiver's timeline may already be empty here.
        _player.value = local
        local.seekTo(remotePosition)
        local.playWhenReady = resumeLocal && remotePlayWhenReady
    }
}
