package org.knp.vortex.ui.screens.movie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.knp.vortex.data.remote.MediaItemDto
import org.knp.vortex.data.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MovieDetailUiState(
    val media: MediaItemDto? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val serverUrl: String = ""
)

@HiltViewModel
class MovieDetailViewModel @Inject constructor(
    private val repository: MediaRepository,
    private val settingsRepository: org.knp.vortex.data.repository.SettingsRepository,
    private val metadataRepository: org.knp.vortex.data.repository.MetadataRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MovieDetailUiState(serverUrl = settingsRepository.getServerUrl()))
    val uiState: StateFlow<MovieDetailUiState> = _uiState.asStateFlow()

    private val _canEditMetadata = MutableStateFlow(false)
    /** Metadata edits are admin-only server-side; hide the entry point for others. */
    val canEditMetadata: StateFlow<Boolean> = _canEditMetadata.asStateFlow()

    private var loadedId: Long? = null

    init {
        viewModelScope.launch { _canEditMetadata.value = metadataRepository.canEdit() }
        // Reload after a save on the metadata editor screen.
        viewModelScope.launch { metadataRepository.edits.collect { loadedId?.let { loadMedia(it) } } }
    }

    fun loadMedia(id: Long) {
        loadedId = id
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            repository.getMediaDetails(id)
                .onSuccess { media ->
                    _uiState.value = _uiState.value.copy(media = media, isLoading = false)
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = it.message)
                }
        }
    }

    fun refreshMetadata(id: Long) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            repository.refreshMetadata(id)
                .onSuccess { media ->
                     _uiState.value = _uiState.value.copy(media = media, isLoading = false)
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = it.message)
                }
        }
    }
}
