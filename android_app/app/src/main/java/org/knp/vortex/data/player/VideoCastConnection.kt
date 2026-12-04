package org.knp.vortex.data.player

import android.os.Handler
import android.os.Looper
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.SessionAvailabilityListener
import com.google.android.gms.cast.MediaError
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.media.RemoteMediaClient

/** Screen-owned listeners; the manager retains the Cast player between episodes. */
class VideoCastConnection(
    private val context: CastContext,
    private val castPlayer: CastPlayer,
    private val handoff: VideoPlaybackHandoff,
    private val mediaId: String,
    private val canResumeLocal: () -> Boolean,
    private val onEnded: (Long) -> Unit,
    private val onError: (String) -> Unit,
) : SessionAvailabilityListener {
    private var client: RemoteMediaClient? = null
    private var finished = false
    private var closed = false
    private var reportedError = false
    private val handler = Handler(Looper.getMainLooper())
    private val connect = Runnable {
        if (castPlayer.isCastSessionAvailable) {
            try {
                handoff.connect()
            } catch (error: CastAddressException) {
                onError(requireNotNull(error.message))
                context.sessionManager.endCurrentSession(true)
            }
        }
    }
    private val callback = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() {
            if (!handoff.isCasting || client?.mediaInfo?.contentId != mediaId) return
            val status = client?.mediaStatus ?: return
            if (status.playerState == MediaStatus.PLAYER_STATE_PLAYING ||
                status.playerState == MediaStatus.PLAYER_STATE_PAUSED) {
                // Framework callbacks may run before CastPlayer refreshes its cached state.
                handoff.checkpoint(client!!.approximateStreamPosition,
                    status.playerState == MediaStatus.PLAYER_STATE_PLAYING)
            }
            if (status.playerState != MediaStatus.PLAYER_STATE_IDLE) {
                finished = false
            } else if (status.idleReason == MediaStatus.IDLE_REASON_FINISHED && !finished) {
                finished = true
                onEnded(client?.mediaInfo?.streamDuration ?: castPlayer.duration)
            } else if (status.idleReason == MediaStatus.IDLE_REASON_ERROR) {
                reportError()
            }
        }

        override fun onMediaError(error: MediaError) {
            reportError()
        }
    }

    init {
        castPlayer.setSessionAvailabilityListener(this)
        if (castPlayer.isCastSessionAvailable) onCastSessionAvailable()
    }

    override fun onCastSessionAvailable() {
        client?.unregisterCallback(callback)
        client = context.sessionManager.currentCastSession?.remoteMediaClient
        client?.registerCallback(callback)
        finished = false
        reportedError = false
        // CastPlayer notifies availability before refreshing its remote timeline.
        handler.removeCallbacks(connect)
        handler.post(connect)
    }

    override fun onCastSessionUnavailable() {
        handler.removeCallbacks(connect)
        client?.unregisterCallback(callback)
        client = null
        // A suspended receiver may still be playing. Avoid starting a second audio stream.
        val suspended = context.sessionManager.currentCastSession?.isSuspended == true
        handoff.disconnect(canResumeLocal() && !suspended)
    }

    private fun reportError() {
        if (closed || !handoff.isCasting || reportedError) return
        reportedError = true
        onError("Unable to play on the TV. Check that it can reach your Vortex server and supports this video's format.")
        context.sessionManager.endCurrentSession(true)
    }

    fun close() {
        if (closed) return
        closed = true
        handler.removeCallbacks(connect)
        castPlayer.setSessionAvailabilityListener(null)
        client?.unregisterCallback(callback)
        client = null
    }
}
