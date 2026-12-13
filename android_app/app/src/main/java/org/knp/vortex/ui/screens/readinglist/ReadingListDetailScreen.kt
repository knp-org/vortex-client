package org.knp.vortex.ui.screens.readinglist

import org.knp.liquidglass.components.GlassBackground
import org.knp.liquidglass.components.GlassBadge
import org.knp.liquidglass.components.GlassButton
import org.knp.liquidglass.components.GlassCircularProgress
import org.knp.liquidglass.components.GlassDialog
import org.knp.liquidglass.components.GlassEmptyState
import org.knp.liquidglass.components.GlassPlainIconButton
import org.knp.liquidglass.components.GlassProgress
import org.knp.liquidglass.icons.GlassIcons
import org.knp.liquidglass.theme.LiquidGlassColors
import org.knp.vortex.ui.components.AppHeader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import org.knp.vortex.data.remote.ReadingListEntryDto
import org.knp.vortex.utils.formatImageUrl

/** One reading list: its entries in order, "Continue", reorder and remove. */
@Composable
fun ReadingListDetailScreen(
    listId: Long,
    onRead: (itemId: Long) -> Unit,
    onBack: () -> Unit,
    viewModel: ReadingListDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }

    // Reload on every visit so read state reflects what was just read.
    LaunchedEffect(listId) { viewModel.load(listId) }

    if (confirmDelete) {
        GlassDialog(
            onDismissRequest = { confirmDelete = false },
            title = "Delete reading list",
            text = "Delete \"${state.list?.name}\"? The books themselves are not affected.",
            confirmText = "Delete",
            onConfirm = { confirmDelete = false; viewModel.delete(onBack) },
            dismissText = "Cancel",
            destructive = true
        )
    }

    GlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                AppHeader(title = state.list?.name ?: "Reading List", onBack = onBack) {
                    GlassPlainIconButton(onClick = { confirmDelete = true }) {
                        Icon(GlassIcons.Trash, contentDescription = "Delete reading list", tint = Color.White)
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                val list = state.list
                when {
                    state.isLoading -> GlassCircularProgress(color = Color.White, modifier = Modifier.align(Alignment.Center))
                    list == null -> Text(state.error ?: "Error", color = Color.Red, modifier = Modifier.align(Alignment.Center))
                    else -> LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                                Text(
                                    "${list.items.size} ${if (list.items.size == 1) "item" else "items"} · ${list.items.count { it.completed }} read",
                                    color = LiquidGlassColors.TextSecondary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                state.resumeEntry?.let { entry ->
                                    Spacer(Modifier.height(12.dp))
                                    GlassButton(onClick = { onRead(entry.item_id) }, shape = RoundedCornerShape(24.dp)) {
                                        Icon(GlassIcons.Book, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (state.started) "Continue" else "Start Reading", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        if (list.items.isEmpty()) {
                            item {
                                GlassEmptyState(
                                    title = "This list is empty",
                                    description = "Open a book or a series chapter and choose \"Add to reading list\".",
                                    icon = GlassIcons.Book,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        itemsIndexed(list.items, key = { _, e -> e.item_id }) { index, entry ->
                            EntryRow(
                                entry = entry,
                                index = index,
                                count = list.items.size,
                                serverUrl = state.serverUrl,
                                onOpen = { onRead(entry.item_id) },
                                onMove = { delta -> viewModel.move(index, delta) },
                                onRemove = { viewModel.removeItem(entry.item_id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryRow(
    entry: ReadingListEntryDto,
    index: Int,
    count: Int,
    serverUrl: String,
    onOpen: () -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit
) {
    val (primary, secondary) = entry.labels()
    val progress = entry.progressFraction()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "${index + 1}",
            color = LiquidGlassColors.TextSecondary,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(24.dp)
        )
        Box(
            Modifier
                .size(width = 44.dp, height = 60.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(LiquidGlassColors.DarkGlass)
        ) {
            AsyncImage(
                model = formatImageUrl(entry.poster_url, serverUrl)
                    ?: "${serverUrl.trimEnd('/')}/api/v1/media/${entry.item_id}/thumbnail",
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(primary, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (secondary != null) {
                Text(
                    secondary,
                    color = LiquidGlassColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (entry.completed) {
                GlassBadge(text = "Read", contentColor = Color.White, modifier = Modifier.padding(top = 4.dp))
            } else if (progress != null) {
                GlassProgress(progress = progress, modifier = Modifier.padding(top = 6.dp).widthIn(max = 160.dp))
            }
        }
        GlassPlainIconButton(onClick = { onMove(-1) }, enabled = index > 0) {
            Icon(GlassIcons.ChevronUp, contentDescription = "Move up", tint = Color.White.copy(alpha = if (index > 0) 0.8f else 0.3f))
        }
        GlassPlainIconButton(onClick = { onMove(1) }, enabled = index < count - 1) {
            Icon(GlassIcons.ChevronDown, contentDescription = "Move down", tint = Color.White.copy(alpha = if (index < count - 1) 0.8f else 0.3f))
        }
        GlassPlainIconButton(onClick = onRemove) {
            Icon(GlassIcons.RemoveCircle, contentDescription = "Remove from reading list", tint = Color.White.copy(alpha = 0.6f))
        }
    }
}
