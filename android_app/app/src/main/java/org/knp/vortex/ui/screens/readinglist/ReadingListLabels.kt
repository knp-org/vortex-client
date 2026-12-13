package org.knp.vortex.ui.screens.readinglist

import org.knp.vortex.data.remote.ReadingListEntryDto

/** "Book One" / "Chapter 20 · Title" lines for a reading-list entry. */
internal fun ReadingListEntryDto.labels(): Pair<String, String?> {
    val chapter = chapter_number?.let { n ->
        "Chapter ${if (n % 1.0 == 0.0) n.toLong().toString() else "%.1f".format(n)}"
    }
    return if (!series_name.isNullOrBlank()) {
        series_name to listOfNotNull(chapter, title?.takeIf { it.isNotBlank() }).joinToString(" · ").ifBlank { null }
    } else {
        (title?.takeIf { it.isNotBlank() } ?: chapter ?: "Untitled") to (if (!title.isNullOrBlank()) chapter else null)
    }
}

/** Fraction read, or null when unstarted or finished. */
internal fun ReadingListEntryDto.progressFraction(): Float? {
    val pos = position ?: return null
    val count = total ?: return null
    if (completed || count <= 0) return null
    return ((pos + 1).toFloat() / count).coerceIn(0f, 1f)
}
