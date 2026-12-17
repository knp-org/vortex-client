package org.knp.vortex.data.player

import android.content.Context
import androidx.media3.cast.CastPlayer
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** App-scoped: releasing a CastPlayer on every episode change disconnects the receiver. */
@Singleton
class VortexCastManager @Inject constructor(
    @ApplicationContext private val context: Context,
    val mediaUrlResolver: CastMediaUrlResolver,
) {
    var castContext: CastContext? = null
        private set
    private var player: CastPlayer? = null
    private var connection: VideoCastConnection? = null

    fun bindConnection(create: () -> VideoCastConnection): VideoCastConnection {
        // Navigation transitions can briefly compose both the old and new episode.
        connection?.close()
        return create().also { connection = it }
    }

    fun unbindConnection(previous: VideoCastConnection?) {
        previous?.close()
        if (connection === previous) connection = null
    }

    /**
     * The shared Cast context without creating a player (photo casting needs only the
     * session). Main thread; null on devices without Google Play services.
     */
    fun ensureCastContext(): CastContext? {
        castContext?.let { return it }
        if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) !=
            ConnectionResult.SUCCESS) return null
        return try {
            CastContext.getSharedInstance(context).also { castContext = it }
        } catch (_: RuntimeException) {
            null
        }
    }

    // Call on the main thread. Cast is optional on devices without Google Play services.
    fun getPlayer(seekBackMs: Long, seekForwardMs: Long): CastPlayer? {
        player?.let { return it }
        if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) !=
            ConnectionResult.SUCCESS) return null
        return try {
            val framework = CastContext.getSharedInstance(context)
            CastPlayer(framework, VortexCastMediaItemConverter(), seekBackMs, seekForwardMs)
                .also { castContext = framework; player = it }
        } catch (_: RuntimeException) {
            null
        }
    }
}
