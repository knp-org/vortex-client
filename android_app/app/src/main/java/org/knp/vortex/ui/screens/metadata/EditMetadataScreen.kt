package org.knp.vortex.ui.screens.metadata

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import org.knp.liquidglass.components.GlassAlert
import org.knp.liquidglass.components.GlassAlertSeverity
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassImageField
import org.knp.liquidglass.components.GlassPrimaryButton
import org.knp.liquidglass.components.GlassSwitchRow
import org.knp.liquidglass.components.GlassTextField
import org.knp.vortex.ui.screens.library.LibraryScaffold
import org.knp.vortex.utils.formatImageUrl

/**
 * Hand-edit one catalog entry (movie, episode, series, season, book, book series,
 * music video). Image fields accept a URL or an upload from the photo picker.
 * Only changed fields are sent; saving can lock the entry against auto-refresh.
 */
@Composable
fun EditMetadataScreen(
    onBack: () -> Unit,
    viewModel: EditMetadataViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    // Which image field the photo picker result belongs to.
    var pickingKey by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val key = pickingKey
        pickingKey = null
        if (uri != null && key != null) viewModel.uploadImage(key, uri)
    }

    LaunchedEffect(state.saved) { if (state.saved) onBack() }

    LibraryScaffold(title = titleFor(state.kind), onBack = onBack) {
        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { GlassCircularProgress() }
            return@LibraryScaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            state.error?.let { message ->
                item { GlassAlert(message = message, severity = GlassAlertSeverity.Error) }
            }
            items(state.fields, key = { it.key }) { field ->
                val value = state.values[field.key].orEmpty()
                when (field.type) {
                    FieldType.IMAGE -> GlassImageField(
                        value = value,
                        onValueChange = { viewModel.setField(field.key, it) },
                        label = field.label,
                        aspectRatio = field.aspect.ratio,
                        uploading = state.uploadingKey == field.key,
                        enabled = !state.isBusy,
                        onUpload = {
                            pickingKey = field.key
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    ) {
                        AsyncImage(
                            model = formatImageUrl(value, state.serverUrl),
                            contentDescription = field.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    else -> GlassTextField(
                        value = value,
                        onValueChange = { viewModel.setField(field.key, it) },
                        label = field.label,
                        placeholder = field.placeholder,
                        enabled = !state.isBusy,
                        singleLine = field.type != FieldType.MULTILINE,
                        minLines = if (field.type == FieldType.MULTILINE) 4 else 1,
                        keyboardOptions = when (field.type) {
                            FieldType.INTEGER -> KeyboardOptions(keyboardType = KeyboardType.Number)
                            FieldType.DECIMAL -> KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            else -> KeyboardOptions.Default
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (state.kind.lockable) {
                item {
                    GlassSwitchRow(
                        checked = state.locked,
                        onCheckedChange = viewModel::setLocked,
                        label = "Lock metadata",
                        supportingText = "While locked, refreshes and rescans leave this entry alone. " +
                            "Identifying it still replaces the metadata and clears the lock.",
                        enabled = !state.isBusy,
                    )
                }
            }
            item {
                GlassPrimaryButton(
                    onClick = viewModel::save,
                    enabled = state.isDirty && !state.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (state.isSaving) "Saving…" else "Save Changes")
                }
            }
        }
    }
}
