package org.knp.vortex.data.remote

/** Technical file details returned by the server's on-demand media probe. */
data class MediaInfoDto(
    val container: String? = null,
    val size: Long? = null,
    val bit_rate: Long? = null,
    val duration: Double? = null,
    val video: VideoStreamInfoDto? = null,
    val audio: List<AudioStreamInfoDto>? = null,
)

data class VideoStreamInfoDto(
    val codec: String? = null,
    val profile: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val aspect_ratio: String? = null,
    val bit_rate: Long? = null,
    val frame_rate: String? = null,
    val bit_depth: Int? = null,
    val pixel_format: String? = null,
    val color_space: String? = null,
    val color_transfer: String? = null,
    val color_primaries: String? = null,
)

data class AudioStreamInfoDto(
    val codec: String? = null,
    val channels: Int? = null,
    val channel_layout: String? = null,
    val sample_rate: Int? = null,
    val bit_rate: Long? = null,
    val language: String? = null,
    val title: String? = null,
)
