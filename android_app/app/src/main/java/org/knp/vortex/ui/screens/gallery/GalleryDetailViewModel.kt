package org.knp.vortex.ui.screens.gallery

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.util.Size
import android.view.WindowManager
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Precision
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.knp.vortex.data.player.CastAddressException
import org.knp.vortex.data.player.PhotoCaster
import org.knp.vortex.data.remote.GalleryDetailDto
import org.knp.vortex.data.remote.ImageDto
import org.knp.vortex.data.repository.MediaRepository
import org.knp.vortex.data.repository.SettingsRepository
import javax.inject.Inject

data class GalleryDetailUiState(
    val gallery: GalleryDetailDto? = null,
    /** The album's photos in [sort] order — what the grid and lightbox show. */
    val images: List<ImageDto> = emptyList(),
    val sort: PhotoSort = PhotoSort.DEFAULT,
    val isLoading: Boolean = true,
    val error: String? = null,
    val serverUrl: String = "",
    /** The photo open in the wallpaper cropper, or null when the cropper is closed. */
    val wallpaperImage: ImageDto? = null,
    /** Decoded photo for the cropper; null while it downloads. */
    val wallpaperBitmap: Bitmap? = null,
    /** True while the cropped wallpaper is being applied. */
    val settingWallpaper: Boolean = false,
    /** One-shot status line for the lightbox (wallpaper/cast results). */
    val message: String? = null,
)

/** Which screen(s) a photo is applied to as wallpaper. */
enum class WallpaperTarget(val label: String, val shortLabel: String, val flags: Int) {
    HOME("Home screen", "Home", WallpaperManager.FLAG_SYSTEM),
    LOCK("Lock screen", "Lock", WallpaperManager.FLAG_LOCK),
    BOTH("Home & lock screens", "Both", WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
}

@HiltViewModel
class GalleryDetailViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: MediaRepository,
    private val settingsRepository: SettingsRepository,
    val photoCaster: PhotoCaster,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        GalleryDetailUiState(
            serverUrl = settingsRepository.getServerUrl(),
            sort = PhotoSort.fromName(settingsRepository.getPhotoSort()),
        )
    )
    val uiState: StateFlow<GalleryDetailUiState> = _uiState.asStateFlow()

    private val galleryId: Long = savedStateHandle.get<Long>("galleryId") ?: 0L

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            repository.getGalleryDetail(galleryId)
                .onSuccess { g ->
                    _uiState.update { it.copy(isLoading = false, gallery = g, images = it.sort.sort(g.images)) }
                }
                .onFailure { _uiState.value = _uiState.value.copy(isLoading = false, error = it.message) }
        }
    }

    /** Reorder the album's photos and remember the choice for every album. */
    fun setSort(sort: PhotoSort) {
        settingsRepository.setPhotoSort(sort.name)
        _uiState.update { it.copy(sort = sort, images = sort.sort(it.gallery?.images.orEmpty())) }
    }

    /** Absolute URL for the full-size photo; the endpoint is protected, so carry the token. */
    fun fullImageUrl(image: ImageDto): String {
        val base = _uiState.value.serverUrl.trimEnd('/')
        val token = settingsRepository.getAuthToken()
        val tq = if (token != null) "?token=$token" else ""
        return "$base${image.url}$tq"
    }

    fun clearMessage() = _uiState.update { it.copy(message = null) }

    /**
     * The full screen size in pixels, status and navigation bars included: the
     * wallpaper fills all of it, so the cropper's frame has exactly this shape.
     */
    fun screenSize(): Size {
        val bounds = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        return Size(bounds.width(), bounds.height())
    }

    /** Open the wallpaper cropper on [image] and decode the photo for it. */
    fun openWallpaperCropper(image: ImageDto) {
        _uiState.update { it.copy(wallpaperImage = image, wallpaperBitmap = null, message = null) }
        viewModelScope.launch {
            val result = runCatching {
                val request = ImageRequest.Builder(context)
                    .data(fullImageUrl(image))
                    // Enough detail to zoom in, without letting a huge original exhaust memory.
                    .size(MAX_WALLPAPER_SOURCE_PX)
                    .precision(Precision.INEXACT) // never upscale a small photo
                    .allowHardware(false) // cropping needs readable pixels
                    .build()
                val drawable = (context.imageLoader.execute(request) as? SuccessResult)?.drawable
                    ?: error("Couldn't download the photo")
                drawable.toBitmap()
            }
            // The user may have closed the cropper or picked another photo meanwhile.
            if (_uiState.value.wallpaperImage?.id != image.id) return@launch
            result
                .onSuccess { bitmap -> _uiState.update { it.copy(wallpaperBitmap = bitmap) } }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(wallpaperImage = null, message = e.message ?: "Couldn't load the photo")
                    }
                }
        }
    }

    fun closeWallpaperCropper() {
        if (_uiState.value.settingWallpaper) return
        _uiState.update { it.copy(wallpaperImage = null, wallpaperBitmap = null) }
    }

    /**
     * Cut [crop] (in [GalleryDetailUiState.wallpaperBitmap] pixels) out of the photo,
     * scale it to the screen size and apply it as the wallpaper. The crop already has
     * the screen's aspect ratio, so the system shows it as framed, without cropping again.
     */
    fun applyWallpaper(crop: Rect, target: WallpaperTarget) {
        val source = _uiState.value.wallpaperBitmap ?: return
        if (_uiState.value.settingWallpaper) return
        _uiState.update { it.copy(settingWallpaper = true) }
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.Default + NonCancellable) {
                    val safe = Rect(crop).apply {
                        if (!intersect(0, 0, source.width, source.height)) error("Nothing to crop")
                    }
                    val screen = screenSize()
                    val cropped = Bitmap.createBitmap(source, safe.left, safe.top, safe.width(), safe.height())
                    val scaled = Bitmap.createScaledBitmap(cropped, screen.width, screen.height, true)
                    if (cropped !== source && cropped !== scaled) cropped.recycle()
                    withContext(Dispatchers.IO) {
                        WallpaperManager.getInstance(context).setBitmap(scaled, null, true, target.flags)
                    }
                }
            }
            _uiState.update {
                result.fold(
                    onSuccess = { _ ->
                        it.copy(
                            settingWallpaper = false,
                            wallpaperImage = null,
                            wallpaperBitmap = null,
                            message = "Wallpaper set (${target.label.lowercase()})",
                        )
                    },
                    onFailure = { e ->
                        it.copy(settingWallpaper = false, message = e.message ?: "Couldn't set wallpaper")
                    },
                )
            }
        }
    }

    /** Send a photo to the connected Cast device (no-op when not casting). */
    fun castPhoto(image: ImageDto) {
        try {
            photoCaster.show(fullImageUrl(image), image.title)
        } catch (e: CastAddressException) {
            _uiState.update { it.copy(message = e.message) }
        }
    }
}

/** Longest side the cropper decodes a photo at (about 50 MB for a 4:3 photo). */
private const val MAX_WALLPAPER_SOURCE_PX = 4096
