package org.knp.vortex.data.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.media3.common.MediaItem
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.Inet4Address
import javax.inject.Inject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** A receiver's localhost is not the phone hosting a local Vortex server. */
class CastMediaUrlResolver @Inject constructor(@ApplicationContext private val context: Context) {
    fun forReceiver(item: MediaItem): MediaItem {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val address = connectivity.allNetworks.asSequence()
            .filter { connectivity.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
            .mapNotNull { connectivity.getLinkProperties(it) }
            .flatMap { it.linkAddresses.asSequence() }
            .map { it.address }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }
            ?.hostAddress
        return rewriteForReceiver(item, address)
    }

    companion object {
        internal fun rewriteForReceiver(item: MediaItem, wifiAddress: String?): MediaItem {
            val configuration = item.localConfiguration ?: return item
            val stream = configuration.uri.toString().toHttpUrlOrNull() ?: return item
            if (!isLocalHost(stream.host)) return item
            if (wifiAddress.isNullOrBlank()) {
                throw CastAddressException("Connect your phone and TV to the same Wi-Fi network to cast from the server on this phone.")
            }

            fun receiverUri(uri: Uri): Uri {
                val url = uri.toString().toHttpUrlOrNull() ?: return uri
                // Only rewrite resources belonging to this local server; preserve external artwork.
                if (url.scheme != stream.scheme || url.port != stream.port || !isLocalHost(url.host)) return uri
                return Uri.parse(url.newBuilder().host(wifiAddress).build().toString())
            }

            return item.buildUpon()
                .setUri(receiverUri(configuration.uri))
                .setSubtitleConfigurations(configuration.subtitleConfigurations.map { subtitle ->
                    subtitle.buildUpon().setUri(receiverUri(subtitle.uri)).build()
                })
                .setMediaMetadata(item.mediaMetadata.buildUpon().apply {
                    item.mediaMetadata.artworkUri?.let { setArtworkUri(receiverUri(it)) }
                }.build())
                // Retain mediaId: progress and session handoff identify the original library item.
                .build()
        }

        private fun isLocalHost(host: String): Boolean =
            host.trimEnd('.').equals("localhost", ignoreCase = true) ||
                host == "::1" || host == "::" || host == "0.0.0.0" ||
                host.matches(Regex("127\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}"))
    }
}

class CastAddressException(message: String) : IllegalStateException(message)
