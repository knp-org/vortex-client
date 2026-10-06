package org.knp.vortex.ui.screens.library

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.liquidglass.icons.GlassIcons
import org.knp.vortex.data.remote.CardDto
import org.knp.vortex.data.repository.MediaRepository
import org.knp.vortex.data.repository.SettingsRepository
import org.knp.vortex.ui.components.MediaCard
import org.knp.vortex.utils.formatImageUrl
import javax.inject.Inject

data class BookLibraryUiState(
    val isLoading: Boolean = true,
    val cards: List<CardDto> = emptyList(),
    val error: String? = null,
    val serverUrl: String = "",
    val sortOrder: SortOrder = SortOrder.NAME_ASC
)

@HiltViewModel
class BookLibraryViewModel @Inject constructor(
    private val repository: MediaRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {
    var uiState by mutableStateOf(BookLibraryUiState(serverUrl = settingsRepository.getServerUrl()))
        private set
    private var loadJob: Job? = null

    fun load(libraryId: Long) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, error = null)
            val result = repository.getLibraryCards(libraryId)
            coroutineContext.ensureActive()
            result
                .onSuccess { uiState = uiState.copy(isLoading = false, cards = it) }
                .onFailure { uiState = uiState.copy(isLoading = false, error = it.message ?: "Unable to load books") }
        }
    }

    fun toggleSortOrder() {
        uiState = uiState.copy(sortOrder = if (uiState.sortOrder == SortOrder.NAME_ASC) SortOrder.NAME_DESC else SortOrder.NAME_ASC)
    }
}

/** Keep book and book_series cards distinct: their IDs belong to different tables. */
@Composable
fun BookLibraryScreen(
    libraryId: Long,
    libraryName: String,
    libraryType: String,
    onOpenSeries: (Long) -> Unit,
    onOpenBook: (Long) -> Unit,
    onBack: () -> Unit,
    viewModel: BookLibraryViewModel = hiltViewModel()
) {
    val uiState = viewModel.uiState
    LaunchedEffect(libraryId) { viewModel.load(libraryId) }
    val sorted = uiState.cards.sortedBy { it.title.orEmpty().lowercase() }
    val cards = if (uiState.sortOrder == SortOrder.NAME_ASC) sorted else sorted.reversed()

    LibraryScaffold(
        title = libraryDisplayTitle(libraryName, libraryType),
        onBack = onBack,
        actions = {
            GlassPlainIconButton(onClick = { viewModel.load(libraryId) }) {
                Icon(GlassIcons.Refresh, contentDescription = "Reload books", tint = Color.White)
            }
            GlassPlainIconButton(onClick = { viewModel.toggleSortOrder() }) {
                Icon(GlassIcons.SortAlpha, contentDescription = "Sort", tint = Color.White)
            }
        }
    ) {
        when {
            uiState.isLoading -> LibraryLoading()
            uiState.error != null -> LibraryError(uiState.error)
            cards.isEmpty() -> LibraryEmpty("No books found. Scan this library, then reload.")
            else -> PosterGrid {
                items(cards, key = { "${it.kind}:${it.id}" }) { card ->
                    MediaCard(
                        title = card.title,
                        posterUrl = formatImageUrl(card.poster_url, uiState.serverUrl)
                            ?: if (card.kind == "book") "${uiState.serverUrl.trimEnd('/')}/api/v1/media/${card.id}/thumbnail" else null,
                        year = card.year,
                        onClick = {
                            if (card.kind == "book_series") onOpenSeries(card.id)
                            else onOpenBook(card.id)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
