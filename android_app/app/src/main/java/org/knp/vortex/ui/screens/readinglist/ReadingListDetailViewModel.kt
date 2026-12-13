package org.knp.vortex.ui.screens.readinglist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.knp.vortex.data.remote.ReadingListDetailDto
import org.knp.vortex.data.remote.ReadingListEntryDto
import org.knp.vortex.data.repository.MediaRepository
import org.knp.vortex.data.repository.SettingsRepository
import javax.inject.Inject

data class ReadingListDetailUiState(
    val list: ReadingListDetailDto? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    val serverUrl: String = ""
) {
    /** Where "Continue" lands: the first unfinished entry, else the first entry. */
    val resumeEntry: ReadingListEntryDto?
        get() = list?.items?.firstOrNull { !it.completed } ?: list?.items?.firstOrNull()

    val started: Boolean
        get() = list?.items?.any { it.completed || (it.position ?: 0) > 0 } == true
}

@HiltViewModel
class ReadingListDetailViewModel @Inject constructor(
    private val repository: MediaRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReadingListDetailUiState(serverUrl = settingsRepository.getServerUrl()))
    val uiState: StateFlow<ReadingListDetailUiState> = _uiState.asStateFlow()

    private var listId: Long = -1

    fun load(id: Long) {
        listId = id
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = _uiState.value.list == null, error = null)
            repository.getReadingListDetail(id)
                .onSuccess { _uiState.value = _uiState.value.copy(list = it, isLoading = false) }
                .onFailure { _uiState.value = _uiState.value.copy(isLoading = false, error = it.message) }
        }
    }

    fun removeItem(itemId: Long) {
        if (listId < 0) return
        viewModelScope.launch {
            repository.removeFromReadingList(listId, itemId)
                .onSuccess { load(listId) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
        }
    }

    /** Move the entry at [index] one step up (-1) or down (+1). */
    fun move(index: Int, delta: Int) {
        val list = _uiState.value.list ?: return
        val target = index + delta
        if (target !in list.items.indices) return
        val items = list.items.toMutableList().apply { add(target, removeAt(index)) }
        _uiState.value = _uiState.value.copy(list = list.copy(items = items))
        viewModelScope.launch {
            repository.reorderReadingList(listId, items.map { it.item_id })
            load(listId)
        }
    }

    fun delete(onDone: () -> Unit) {
        if (listId < 0) return
        viewModelScope.launch {
            repository.deleteReadingList(listId)
                .onSuccess { onDone() }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
        }
    }
}
