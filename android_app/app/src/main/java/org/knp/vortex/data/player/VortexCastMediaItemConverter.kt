package org.knp.vortex.data.player

import androidx.media3.cast.DefaultMediaItemConverter
import androidx.media3.cast.MediaItemConverter
import androidx.media3.common.MediaItem
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaQueueItem
import com.google.android.gms.cast.MediaTrack

internal data class CastPlaybackOptions(val playWhenReady: Boolean)

/** Media3's default converter omits sidecar subtitles. All Vortex subtitles are WebVTT. */
class VortexCastMediaItemConverter : MediaItemConverter {
    private val delegate = DefaultMediaItemConverter()

    override fun toMediaQueueItem(mediaItem: MediaItem): MediaQueueItem {
        val original = requireNotNull(delegate.toMediaQueueItem(mediaItem).media)
        val tracks = mediaItem.localConfiguration?.subtitleConfigurations.orEmpty()
            .mapIndexed { index, subtitle ->
                MediaTrack.Builder(index + 1L, MediaTrack.TYPE_TEXT)
                    .setSubtype(MediaTrack.SUBTYPE_SUBTITLES)
                    .setContentId(subtitle.uri.toString())
                    .setContentType(subtitle.mimeType ?: "text/vtt")
                    .setName(subtitle.label ?: subtitle.language ?: "Subtitles ${index + 1}")
                    .apply { subtitle.language?.let { setLanguage(it) } }
                    .build()
            }
        val mediaInfo = MediaInfo.Builder(original.contentId)
            .setContentUrl(requireNotNull(mediaItem.localConfiguration).uri.toString())
            .setContentType(original.contentType)
            .setStreamType(original.streamType)
            .setMetadata(original.metadata)
            .setCustomData(original.customData)
            .setMediaTracks(tracks)
            .build()
        val options = mediaItem.localConfiguration?.tag as? CastPlaybackOptions
        return MediaQueueItem.Builder(mediaInfo)
            .setAutoplay(options?.playWhenReady ?: true)
            .build()
    }

    override fun toMediaItem(mediaQueueItem: MediaQueueItem): MediaItem {
        // A resumed default-receiver session may have been created by another sender.
        return try {
            delegate.toMediaItem(mediaQueueItem)
        } catch (_: RuntimeException) {
            val media = requireNotNull(mediaQueueItem.media)
            MediaItem.Builder()
                .setMediaId(media.contentId)
                .setUri(media.contentUrl ?: media.contentId)
                .setMimeType(media.contentType)
                .build()
        }
    }
}
