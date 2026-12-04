package org.knp.vortex.ui.screens.library

import org.knp.vortex.data.remote.MediaInfoDto
import java.util.Locale

internal data class VideoDetailsSection(val title: String, val rows: List<Pair<String, String>>)

private fun bitrate(value: Long?): String = when {
    value == null || value <= 0 -> "Unknown"
    value >= 1_000_000 -> String.format(Locale.getDefault(), "%.2f Mbps", value / 1_000_000.0)
    else -> String.format(Locale.getDefault(), "%.0f kbps", value / 1_000.0)
}

private fun fileSize(bytes: Long?): String {
    if (bytes == null || bytes < 0) return "Unknown"
    val units = listOf("B", "KiB", "MiB", "GiB", "TiB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return String.format(Locale.getDefault(), "%.1f %s", value, units[unit])
}

private fun String?.orUnknown() = this?.takeIf { it.isNotBlank() } ?: "Unknown"

internal fun MediaInfoDto.detailSections(): List<VideoDetailsSection> = buildList {
    val seconds = duration?.takeIf { it.isFinite() && it >= 0 }?.toLong()
    add(VideoDetailsSection("General", listOf(
        "Container" to container.orUnknown(),
        "File size" to fileSize(this@detailSections.size),
        "Duration" to (seconds?.let { "${it / 3600}h ${(it % 3600) / 60}m ${it % 60}s" } ?: "Unknown"),
        "Overall bitrate" to bitrate(bit_rate),
    )))
    val stream = video
    add(VideoDetailsSection("Video", if (stream == null) listOf("Stream" to "No video stream found") else listOf(
        "Resolution" to (if ((stream.width ?: 0) > 0 && (stream.height ?: 0) > 0) "${stream.width} × ${stream.height}" else "Unknown"),
        "Codec" to stream.codec?.uppercase(Locale.ROOT).orUnknown(),
        "Profile" to stream.profile.orUnknown(),
        "Bitrate" to bitrate(stream.bit_rate),
        "Frame rate" to frameRate(stream.frame_rate),
        "Aspect ratio" to stream.aspect_ratio.orUnknown(),
        "Bit depth" to (stream.bit_depth?.let { "$it bit" } ?: "Unknown"),
        "Pixel format" to stream.pixel_format.orUnknown(),
        "Color space" to stream.color_space.orUnknown(),
        "Color transfer" to stream.color_transfer.orUnknown(),
        "Color primaries" to stream.color_primaries.orUnknown(),
    )))
    if (audio.isNullOrEmpty()) add(VideoDetailsSection("Audio", listOf("Stream" to "No audio streams found")))
    audio.orEmpty().forEachIndexed { index, track ->
        add(VideoDetailsSection("Audio ${index + 1}", listOf(
            "Title" to track.title.orUnknown(),
            "Codec" to track.codec?.uppercase(Locale.ROOT).orUnknown(),
            "Language" to track.language.orUnknown(),
            "Channels" to (track.channels?.toString() ?: "Unknown"),
            "Layout" to track.channel_layout.orUnknown(),
            "Sample rate" to (track.sample_rate?.let { "$it Hz" } ?: "Unknown"),
            "Bitrate" to bitrate(track.bit_rate),
        )))
    }
}

private fun frameRate(raw: String?): String {
    val parts = raw?.split('/') ?: return "Unknown"
    val numerator = parts.firstOrNull()?.toDoubleOrNull() ?: return "Unknown"
    val denominator = if (parts.size == 2) parts[1].toDoubleOrNull() ?: return "Unknown" else 1.0
    val fps = numerator / denominator
    return if (fps.isFinite() && fps > 0) String.format(Locale.getDefault(), "%.3f fps", fps) else "Unknown"
}
