package org.knp.vortex.ui.screens.metadata

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonObject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.knp.vortex.data.repository.EditKind
import org.knp.vortex.data.repository.MetadataRepository
import org.knp.vortex.data.repository.PatchValue
import org.knp.vortex.data.repository.SettingsRepository
import org.knp.vortex.data.repository.fieldText
import javax.inject.Inject

data class EditMetadataUiState(
    val kind: EditKind = EditKind.MOVIE,
    val fields: List<EditableField> = emptyList(),
    val values: Map<String, String> = emptyMap(),
    val initial: Map<String, String> = emptyMap(),
    val locked: Boolean = true,
    val initialLocked: Boolean = true,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    /** Key of the image field currently uploading, if any. */
    val uploadingKey: String? = null,
    val error: String? = null,
    val saved: Boolean = false,
    val serverUrl: String = "",
) {
    val isDirty: Boolean
        get() = fields.any { values[it.key] != initial[it.key] } ||
            (kind.lockable && locked != initialLocked)
    val isBusy: Boolean get() = isSaving || uploadingKey != null
}

/**
 * Form state for the manual metadata editor. Values are held as strings; [save]
 * converts them back and sends only what changed (blank → explicit clear), so
 * untouched fields keep whatever the provider filled in.
 */
@HiltViewModel
class EditMetadataViewModel @Inject constructor(
    private val repository: MetadataRepository,
    settings: SettingsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val kind = EditKind.fromWire(savedStateHandle.get<String>("kind")) ?: EditKind.MOVIE
    private val id: Long = savedStateHandle.get<Long>("id") ?: 0L

    private val _uiState = MutableStateFlow(
        EditMetadataUiState(kind = kind, fields = fieldsFor(kind), serverUrl = settings.getServerUrl())
    )
    val uiState: StateFlow<EditMetadataUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.load(kind, id)
                .onSuccess { detail -> seed(detail) }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, error = e.message) } }
        }
    }

    private fun seed(detail: JsonObject) {
        val seeded = _uiState.value.fields.associate { field ->
            // Series/book-series/seasons carry their title as `name`.
            val text = detail.fieldText(field.key).ifEmpty {
                if (field.key == "title") detail.fieldText("name") else ""
            }
            field.key to text
        }
        // Start from the entry's current lock (absent → locked, like the web editor).
        val locked = detail.get("metadata_locked")?.takeUnless { it.isJsonNull }?.asBoolean ?: true
        _uiState.update {
            it.copy(values = seeded, initial = seeded, locked = locked, initialLocked = locked, isLoading = false)
        }
    }

    fun setField(key: String, value: String) {
        _uiState.update { it.copy(values = it.values + (key to value)) }
    }

    fun setLocked(locked: Boolean) = _uiState.update { it.copy(locked = locked) }

    fun dismissError() = _uiState.update { it.copy(error = null) }

    fun uploadImage(key: String, uri: Uri) {
        _uiState.update { it.copy(uploadingKey = key, error = null) }
        viewModelScope.launch {
            repository.uploadArtwork(uri)
                .onSuccess { url -> _uiState.update { it.copy(values = it.values + (key to url), uploadingKey = null) } }
                .onFailure { e -> _uiState.update { it.copy(uploadingKey = null, error = e.message ?: "Upload failed") } }
        }
    }

    fun save() {
        val state = _uiState.value
        val patch = buildPatch(state) ?: return
        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            repository.save(kind, id, patch, state.locked)
                .onSuccess { _uiState.update { it.copy(isSaving = false, saved = true) } }
                .onFailure { e -> _uiState.update { it.copy(isSaving = false, error = e.message ?: "Save failed") } }
        }
    }

    /** Changed fields only; null (with an error shown) if a number doesn't parse. */
    private fun buildPatch(state: EditMetadataUiState): Map<String, PatchValue>? {
        val patch = mutableMapOf<String, PatchValue>()
        for (field in state.fields) {
            val next = state.values[field.key].orEmpty().trim()
            if (next == state.initial[field.key].orEmpty().trim()) continue
            patch[field.key] = when {
                field.type == FieldType.LIST ->
                    PatchValue.Items(next.split(',').map { it.trim() }.filter { it.isNotEmpty() })
                next.isEmpty() -> PatchValue.Clear
                field.type == FieldType.INTEGER -> next.toLongOrNull()?.let { PatchValue.Integer(it) }
                    ?: return invalid(field)
                field.type == FieldType.DECIMAL -> next.toDoubleOrNull()?.let { PatchValue.Number(it) }
                    ?: return invalid(field)
                else -> PatchValue.Text(next)
            }
        }
        return patch
    }

    private fun invalid(field: EditableField): Map<String, PatchValue>? {
        _uiState.update { it.copy(error = "${field.label} must be a number") }
        return null
    }
}
