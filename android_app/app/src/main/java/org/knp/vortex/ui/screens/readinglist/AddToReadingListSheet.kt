package org.knp.vortex.ui.screens.readinglist

import org.knp.liquidglass.components.GlassBottomSheet
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassDivider
import org.knp.liquidglass.components.GlassTextButton
import org.knp.liquidglass.components.GlassTextField
import org.knp.liquidglass.icons.GlassIcons
import org.knp.liquidglass.theme.LiquidGlassColors

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.knp.vortex.data.remote.ReadingListDto
import org.knp.vortex.data.repository.MediaRepository
import javax.inject.Inject

data class AddToReadingListUiState(
    val lists: List<ReadingListDto> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class AddToReadingListViewModel @Inject constructor(
    private val repository: MediaRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(AddToReadingListUiState())
    val uiState: StateFlow<AddToReadingListUiState> = _uiState.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            repository.getReadingLists()
                .onSuccess { _uiState.value = _uiState.value.copy(lists = it, isLoading = false) }
                .onFailure { _uiState.value = _uiState.value.copy(isLoading = false, error = it.message) }
        }
    }

    /** Appends every book in [itemIds] to [listId], in order; invokes [onDone] on success. */
    fun addToList(listId: Long, itemIds: List<Long>, onDone: () -> Unit) {
        viewModelScope.launch {
            if (addAll(listId, itemIds)) onDone()
        }
    }

    /** Creates a reading list, adds every book in [itemIds] to it, then invokes [onDone]. */
    fun createAndAdd(name: String, itemIds: List<Long>, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.createReadingList(name)
                .onSuccess { list -> if (addAll(list.id, itemIds)) onDone() }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
        }
    }

    private suspend fun addAll(listId: Long, itemIds: List<Long>): Boolean {
        for (itemId in itemIds) {
            val result = repository.addToReadingList(listId, itemId)
            if (result.isFailure) {
                _uiState.value = _uiState.value.copy(error = result.exceptionOrNull()?.message)
                return false
            }
        }
        return true
    }
}

/**
 * Bottom sheet that adds one or more book [itemIds] (chapters/volumes) to one of the user's reading
 * lists, or to a new list created on the spot.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToReadingListSheet(
    itemIds: List<Long>,
    onDismiss: () -> Unit,
    viewModel: AddToReadingListViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { viewModel.load() }

    GlassBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                if (itemIds.size > 1) "Add ${itemIds.size} chapters to reading list" else "Add to reading list",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            if (creating) {
                GlassTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = "Reading list name",
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    GlassTextButton(onClick = { creating = false; newName = "" }) {
                        Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                    }
                    Spacer(Modifier.width(8.dp))
                    GlassTextButton(
                        enabled = newName.isNotBlank(),
                        onClick = { viewModel.createAndAdd(newName.trim(), itemIds, onDismiss) }
                    ) {
                        Text("Create & add", color = if (newName.isNotBlank()) Color.White else Color.White.copy(alpha = 0.4f))
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { creating = true }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(GlassIcons.Plus, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(16.dp))
                    Text("Create new reading list", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                }
            }

            GlassDivider(color = Color.White.copy(alpha = 0.1f))

            state.error?.let {
                Text(it, color = Color.Red, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            }

            when {
                state.isLoading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    GlassCircularProgress(color = Color.White)
                }
                state.lists.isEmpty() -> Text(
                    "No reading lists yet.",
                    color = LiquidGlassColors.TextSecondary,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
                else -> LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(state.lists, key = { it.id }) { list ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.addToList(list.id, itemIds, onDismiss) }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(GlassIcons.BookmarkAdd, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(list.name, color = Color.White, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${list.item_count} items",
                                    color = Color.White.copy(alpha = 0.5f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
