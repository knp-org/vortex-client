package org.knp.vortex.ui.screens.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import org.knp.liquidglass.components.GlassBadge
import org.knp.liquidglass.components.GlassProgress
import org.knp.vortex.ui.components.CardAction
import org.knp.vortex.ui.components.CardActionsMenu
import org.knp.vortex.ui.components.ContinueReadingRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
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
import org.knp.vortex.data.remote.ContinueItemDto
import org.knp.vortex.data.remote.ProgressStatusDto
import org.knp.vortex.data.repository.MediaRepository
import org.knp.vortex.data.repository.SettingsRepository
import org.knp.vortex.ui.components.MediaCard
import org.knp.vortex.utils.formatImageUrl
import javax.inject.Inject

data class BookLibraryUiState(
    val isLoading: Boolean = true,
    val cards: List<CardDto> = emptyList(),
    val continueReading: List<ContinueItemDto> = emptyList(),
    /** This user's read state per book item id; absent = unread. */
    val status: Map<Long, ProgressStatusDto> = emptyMap(),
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
            refreshReading(libraryId)
            result
                .onSuccess { uiState = uiState.copy(isLoading = false, cards = it) }
                .onFailure { uiState = uiState.copy(isLoading = false, error = it.message ?: "Unable to load books") }
        }
    }

    /** Re-fetch the Continue Reading row and the per-book read state. */
    private suspend fun refreshReading(libraryId: Long) {
        val reading = repository.getContinueReading(libraryId).getOrDefault(emptyList())
        val status = repository.getLibraryProgress(libraryId).getOrDefault(emptyList())
        uiState = uiState.copy(continueReading = reading, status = status.associateBy { it.item_id })
    }

    /** "Mark as Read": drops the book from Continue Reading and badges it Read. */
    fun markRead(libraryId: Long, bookId: Long) = viewModelScope.launch {
        repository.completeProgress(bookId).onSuccess { refreshReading(libraryId) }
    }

    /** "Mark as Unread" / "Remove from Row": forgets this user's progress. */
    fun clearProgress(libraryId: Long, bookId: Long) = viewModelScope.launch {
        repository.clearProgress(bookId).onSuccess { refreshReading(libraryId) }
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
    onReadBook: (Long) -> Unit,
    onOpenReadingLists: () -> Unit,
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
            GlassPlainIconButton(onClick = onOpenReadingLists) {
                Icon(GlassIcons.List, contentDescription = "Reading lists", tint = Color.White)
            }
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
                if (uiState.continueReading.isNotEmpty()) {
                    item(key = "continue-reading", span = { GridItemSpan(maxLineSpan) }) {
                        ContinueReadingRow(
                            items = uiState.continueReading,
                            serverUrl = uiState.serverUrl,
                            onRead = onReadBook,
                            onMarkRead = { viewModel.markRead(libraryId, it) },
                            onRemove = { viewModel.clearProgress(libraryId, it) }
                        )
                    }
                }
                items(cards, key = { "${it.kind}:${it.id}" }) { card ->
                    val status = if (card.kind == "book") uiState.status[card.id] else null
                    BookStatusCard(
                        isBook = card.kind == "book",
                        status = status,
                        onMarkRead = { viewModel.markRead(libraryId, card.id) },
                        onMarkUnread = { viewModel.clearProgress(libraryId, card.id) }
                    ) {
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
}

/**
 * Wraps a library card with the user's read state: a "Read" badge when finished,
 * a progress bar when part-way, and a "⋮" menu to mark it read / unread.
 * Book-series cards (`isBook = false`) pass through untouched.
 */
@Composable
private fun BookStatusCard(
    isBook: Boolean,
    status: ProgressStatusDto?,
    onMarkRead: () -> Unit,
    onMarkUnread: () -> Unit,
    card: @Composable () -> Unit
) {
    if (!isBook) { card(); return }
    val completed = status?.completed == true
    val started = status != null && status.position > 0
    Column {
        Box {
            card()
            if (completed) {
                GlassBadge(
                    text = "Read",
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                    contentColor = Color.White
                )
            }
            CardActionsMenu(
                actions = buildList {
                    if (!completed) add(CardAction("Mark as Read", GlassIcons.Check, onMarkRead))
                    if (completed || started) add(CardAction("Mark as Unread", GlassIcons.Close, onMarkUnread))
                },
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
        if (!completed && started && status!!.total_duration > 0) {
            GlassProgress(
                progress = ((status.position + 1).toFloat() / status.total_duration).coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            )
        }
    }
}
