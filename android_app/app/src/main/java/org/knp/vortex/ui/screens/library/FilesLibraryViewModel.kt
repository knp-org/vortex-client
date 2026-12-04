package org.knp.vortex.ui.screens.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.knp.vortex.data.remote.FileSystemEntryDto
import org.knp.vortex.data.remote.MediaInfoDto
import org.knp.vortex.data.repository.MediaRepository
import javax.inject.Inject

data class FilesLibraryUiState(
    val isLoading: Boolean = true,
    val entries: List<FileSystemEntryDto> = emptyList(),
    val currentPath: String = "",
    val error: String? = null,
    val serverUrl: String = "",
    val detailsEntry: FileSystemEntryDto? = null,
    val isExtractingDetails: Boolean = false,
    val mediaInfo: MediaInfoDto? = null,
    val detailsError: String? = null,
)

@HiltViewModel
class FilesLibraryViewModel @Inject constructor(
    private val repository: MediaRepository,
    private val settingsRepository: org.knp.vortex.data.repository.SettingsRepository
) : ViewModel() {
    var uiState by mutableStateOf(FilesLibraryUiState(serverUrl = settingsRepository.getServerUrl()))
        private set

    private var loaded = false
    private var detailsJob: Job? = null

    fun extractVideoDetails(entry: FileSystemEntryDto) {
        val id = entry.media_id ?: return
        if (entry.is_directory) return
        detailsJob?.cancel()
        uiState = uiState.copy(detailsEntry = entry, isExtractingDetails = true, mediaInfo = null, detailsError = null)
        detailsJob = viewModelScope.launch {
            try {
                val info = repository.getMediaInfo(id)
                uiState = uiState.copy(isExtractingDetails = false, mediaInfo = info)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isExtractingDetails = false,
                    detailsError = "Could not extract video details. Check the server connection and try again.",
                )
            }
        }
    }

    fun dismissVideoDetails() {
        detailsJob?.cancel()
        uiState = uiState.copy(detailsEntry = null, isExtractingDetails = false, mediaInfo = null, detailsError = null)
    }

    fun loadInitial(libId: Long) {
        if (loaded) return
        loaded = true
        browse(libId, "")
    }

    fun browse(libId: Long, path: String) {
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, error = null)
            repository.browseLibrary(libId, path)
                .onSuccess { uiState = uiState.copy(isLoading = false, entries = it, currentPath = path) }
                .onFailure { uiState = uiState.copy(isLoading = false, error = it.message) }
        }
    }

    fun goUp(libId: Long) {
        val current = uiState.currentPath
        if (current.isEmpty()) return
        val parts = current.split("/").filter { it.isNotEmpty() }
        val newPath = if (parts.size <= 1) "" else parts.dropLast(1).joinToString("/")
        browse(libId, newPath)
    }
}
