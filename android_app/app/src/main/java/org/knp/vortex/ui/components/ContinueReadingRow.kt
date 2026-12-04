package org.knp.vortex.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.knp.liquidglass.components.GlassProgress
import org.knp.liquidglass.components.GlassSectionHeader
import org.knp.liquidglass.icons.GlassIcons
import org.knp.vortex.data.remote.ContinueItemDto
import org.knp.vortex.utils.formatImageUrl

/** Where the reader left off: percent for EPUB (has a CFI), page for PDF/CBZ. */
private fun ContinueItemDto.resumeLabel(): String? = when {
    location != null -> "$position% read"
    total_duration > 0 -> "Page ${position + 1} of $total_duration"
    position > 0 -> "Page ${position + 1}"
    else -> null
}

/**
 * "Continue Reading" rail: books this user is part-way through. Tapping one
 * resumes in the reader; the "⋮" menu marks it read or drops it from the row.
 */
@Composable
fun ContinueReadingRow(
    items: List<ContinueItemDto>,
    serverUrl: String,
    onRead: (Long) -> Unit,
    onMarkRead: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    horizontalPadding: Dp = 0.dp
) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader("Continue Reading")
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(items, key = { it.id }) { book ->
                Column(modifier = Modifier.width(120.dp)) {
                    Box {
                        MediaCard(
                            title = book.title,
                            posterUrl = formatImageUrl(book.poster_url, serverUrl)
                                ?: "${serverUrl.trimEnd('/')}/api/v1/media/${book.id}/thumbnail",
                            onClick = { onRead(book.id) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        CardActionsMenu(
                            actions = listOf(
                                CardAction("Mark as Read", GlassIcons.Check) { onMarkRead(book.id) },
                                CardAction("Remove from Row", GlassIcons.Close) { onRemove(book.id) }
                            ),
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                    }
                    if (book.total_duration > 0) {
                        GlassProgress(
                            progress = ((book.position + if (book.location == null) 1 else 0).toFloat() / book.total_duration).coerceIn(0f, 1f),
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        )
                    }
                    book.resumeLabel()?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
        }
    }
}
