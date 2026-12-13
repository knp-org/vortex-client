package org.knp.vortex.ui.screens.readinglist

import org.knp.liquidglass.components.GlassBackground
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassDialog
import org.knp.liquidglass.components.GlassEmptyState
import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.liquidglass.components.GlassSurface
import org.knp.liquidglass.components.GlassTextField
import org.knp.liquidglass.icons.GlassIcons
import org.knp.liquidglass.theme.LiquidGlassColors
import org.knp.vortex.ui.components.AppHeader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

data class ReadingListsUiState(
    val lists: List<ReadingListDto> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class ReadingListsViewModel @Inject constructor(
    private val repository: MediaRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReadingListsUiState())
    val uiState: StateFlow<ReadingListsUiState> = _uiState.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = _uiState.value.lists.isEmpty(), error = null)
            repository.getReadingLists()
                .onSuccess { _uiState.value = _uiState.value.copy(lists = it, isLoading = false) }
                .onFailure { _uiState.value = _uiState.value.copy(isLoading = false, error = it.message) }
        }
    }

    fun create(name: String) {
        viewModelScope.launch {
            repository.createReadingList(name.trim())
                .onSuccess { load() }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
        }
    }
}

/** The user's reading lists, with a "New reading list" action. */
@Composable
fun ReadingListsScreen(
    onOpenList: (Long) -> Unit,
    onBack: () -> Unit,
    viewModel: ReadingListsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    // Reload on every visit so counts reflect items added elsewhere.
    LaunchedEffect(Unit) { viewModel.load() }

    if (showCreate) {
        GlassDialog(
            onDismissRequest = { showCreate = false; newName = "" },
            title = "New reading list",
            confirmText = "Create",
            onConfirm = {
                if (newName.isNotBlank()) viewModel.create(newName)
                showCreate = false
                newName = ""
            },
            dismissText = "Cancel"
        ) {
            GlassTextField(
                value = newName,
                onValueChange = { newName = it },
                label = "Name",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    GlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                AppHeader(title = "Reading Lists", onBack = onBack) {
                    GlassPlainIconButton(onClick = { showCreate = true }) {
                        Icon(GlassIcons.Plus, contentDescription = "New reading list", tint = Color.White)
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when {
                    state.isLoading -> GlassCircularProgress(color = Color.White, modifier = Modifier.align(Alignment.Center))
                    state.lists.isEmpty() -> GlassEmptyState(
                        title = "No reading lists yet",
                        description = state.error ?: "Line up chapters from any book and read them in order.",
                        icon = GlassIcons.Book,
                        actionText = "New reading list",
                        onAction = { showCreate = true },
                        modifier = Modifier.align(Alignment.Center)
                    )
                    else -> LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(state.lists, key = { it.id }) { list ->
                            GlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().clickable { onOpenList(list.id) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(GlassIcons.Book, contentDescription = null, tint = Color.White)
                                    Spacer(Modifier.width(16.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            list.name,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${list.item_count} ${if (list.item_count == 1L) "item" else "items"}",
                                            color = LiquidGlassColors.TextSecondary,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Icon(GlassIcons.ChevronRight, contentDescription = null, tint = LiquidGlassColors.TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
