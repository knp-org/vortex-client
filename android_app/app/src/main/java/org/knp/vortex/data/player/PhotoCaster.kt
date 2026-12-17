package org.knp.vortex.data.player

import androidx.media3.common.MediaItem
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shows photos on a Cast receiver. The Default Media Receiver displays an image when
 * loaded with a photo `MediaInfo`, so no video player is involved: each [show] simply
 * replaces what's on the TV. Call everything on the main thread.
 */
@Singleton
class PhotoCaster @Inject constructor(
    private val castManager: VortexCastManager,
) {
    private val _connected = MutableStateFlow(false)
    /** True while a Cast session is connected. */
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private var listening = false
    private val listener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(session: CastSession, sessionId: String) { _connected.value = true }
        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) { _connected.value = true }
        override fun onSessionEnded(session: CastSession, error: Int) { _connected.value = false }
        override fun onSessionSuspended(session: CastSession, reason: Int) { _connected.value = false }
        override fun onSessionStarting(session: CastSession) {}
        override fun onSessionStartFailed(session: CastSession, error: Int) {}
        override fun onSessionEnding(session: CastSession) {}
        override fun onSessionResuming(session: CastSession, sessionId: String) {}
        override fun onSessionResumeFailed(session: CastSession, error: Int) {}
    }

    /** Whether Cast is usable on this device (Google Play services present). */
    fun isAvailable(): Boolean {
        val context = castManager.ensureCastContext() ?: return false
        if (!listening) {
            context.sessionManager.addSessionManagerListener(listener, CastSession::class.java)
            listening = true
        }
        _connected.value = context.sessionManager.currentCastSession?.isConnected == true
        return true
    }

    /**
     * Display [url] on the connected receiver. Throws [CastAddressException] when the
     * server is this phone's localhost and the TV can't reach it.
     */
    fun show(url: String, title: String?, mimeType: String = "image/jpeg") {
        val session = castManager.castContext?.sessionManager?.currentCastSession ?: return
        val client = session.remoteMediaClient ?: return
        // A receiver's localhost isn't this phone: reuse the video path's rewrite.
        val reachable = castManager.mediaUrlResolver
            .forReceiver(MediaItem.fromUri(url))
            .localConfiguration?.uri?.toString() ?: url
        val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_PHOTO).apply {
            title?.let { putString(MediaMetadata.KEY_TITLE, it) }
        }
        val info = MediaInfo.Builder(reachable)
            .setStreamType(MediaInfo.STREAM_TYPE_NONE)
            .setContentType(mimeType)
            .setMetadata(metadata)
            .build()
        client.load(MediaLoadRequestData.Builder().setMediaInfo(info).setAutoplay(true).build())
    }
}
