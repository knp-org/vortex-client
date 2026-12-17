package org.knp.vortex.ui.screens.metadata

import org.knp.vortex.data.repository.EditKind

/** How a field is edited and how its text is sent back. */
enum class FieldType { TEXT, MULTILINE, INTEGER, DECIMAL, LIST, IMAGE }

/** Preview frame for [FieldType.IMAGE]: posters/covers are portrait, stills landscape. */
enum class ImageAspect(val ratio: Float) { PORTRAIT(2f / 3f), LANDSCAPE(16f / 9f) }

/** One form row. [key] is the wire name in the server's `MetadataPatch`. */
data class EditableField(
    val key: String,
    val label: String,
    val type: FieldType = FieldType.TEXT,
    val placeholder: String? = null,
    val aspect: ImageAspect = ImageAspect.PORTRAIT,
)

private val POSTER = EditableField("poster_url", "Poster", FieldType.IMAGE)
private val BACKDROP = EditableField("backdrop_url", "Backdrop", FieldType.IMAGE, aspect = ImageAspect.LANDSCAPE)
private const val CSV = "Comma-separated"

/**
 * The editable metadata per entity. Mirrors the web client's editor: only fields the
 * server stores for that type appear, so a save never silently drops input.
 */
fun fieldsFor(kind: EditKind): List<EditableField> = when (kind) {
    EditKind.MOVIE -> listOf(
        POSTER, BACKDROP,
        EditableField("title", "Title"),
        EditableField("original_title", "Original title"),
        EditableField("year", "Year", FieldType.INTEGER),
        EditableField("tagline", "Tagline"),
        EditableField("plot", "Plot", FieldType.MULTILINE),
        EditableField("runtime", "Runtime (min)", FieldType.INTEGER),
        EditableField("rating", "Rating", FieldType.DECIMAL, "0 – 10"),
        EditableField("age_rating", "Age rating", placeholder = "PG-13"),
        EditableField("studio", "Studio"),
        EditableField("creator", "Director(s)", placeholder = CSV),
        EditableField("origin_country", "Country"),
        EditableField("collection_name", "Collection"),
        EditableField("genres", "Genres", FieldType.LIST, CSV),
        EditableField("tags", "Tags", FieldType.LIST, CSV),
        EditableField("trailer_url", "Trailer URL"),
    )
    EditKind.SERIES -> listOf(
        POSTER, BACKDROP,
        EditableField("title", "Name"),
        EditableField("year", "Year", FieldType.INTEGER),
        EditableField("plot", "Plot", FieldType.MULTILINE),
        EditableField("rating", "Rating", FieldType.DECIMAL, "0 – 10"),
        EditableField("age_rating", "Age rating", placeholder = "TV-14"),
        EditableField("studio", "Network / Studio"),
        EditableField("creator", "Creator(s)", placeholder = CSV),
        EditableField("origin_country", "Country"),
        EditableField("collection_name", "Collection"),
        EditableField("genres", "Genres", FieldType.LIST, CSV),
        EditableField("tags", "Tags", FieldType.LIST, CSV),
        EditableField("trailer_url", "Trailer URL"),
    )
    EditKind.SEASON -> listOf(
        POSTER,
        EditableField("title", "Name"),
        EditableField("plot", "Overview", FieldType.MULTILINE),
    )
    EditKind.EPISODE -> listOf(
        EditableField("still_url", "Thumbnail", FieldType.IMAGE, aspect = ImageAspect.LANDSCAPE),
        EditableField("title", "Title"),
        EditableField("episode_number", "Episode #", FieldType.INTEGER),
        EditableField("plot", "Plot", FieldType.MULTILINE),
        EditableField("runtime", "Runtime (min)", FieldType.INTEGER),
        EditableField("air_date", "Air date", placeholder = "YYYY-MM-DD"),
    )
    EditKind.MUSIC_VIDEO -> listOf(
        POSTER,
        EditableField("title", "Title"),
        EditableField("year", "Year", FieldType.INTEGER),
        EditableField("plot", "Description", FieldType.MULTILINE),
        EditableField("runtime", "Runtime (min)", FieldType.INTEGER),
    )
    EditKind.BOOK -> listOf(
        POSTER.copy(label = "Cover"),
        EditableField("title", "Title"),
        EditableField("author", "Author(s)", placeholder = CSV),
        EditableField("year", "Year", FieldType.INTEGER),
        EditableField("plot", "Description", FieldType.MULTILINE),
        EditableField("publisher", "Publisher"),
        EditableField("published_date", "Published", placeholder = "YYYY-MM-DD"),
        EditableField("isbn", "ISBN"),
        EditableField("page_count", "Pages", FieldType.INTEGER),
        EditableField("language", "Language", placeholder = "en"),
        EditableField("genres", "Genres", FieldType.LIST, CSV),
        EditableField("tags", "Tags", FieldType.LIST, CSV),
    )
    EditKind.BOOK_SERIES -> listOf(
        POSTER.copy(label = "Cover"), BACKDROP,
        EditableField("title", "Name"),
        EditableField("author", "Author(s)", placeholder = CSV),
        EditableField("year", "Year", FieldType.INTEGER),
        EditableField("rating", "Rating", FieldType.DECIMAL, "0 – 10"),
        EditableField("plot", "Description", FieldType.MULTILINE),
    )
}

fun titleFor(kind: EditKind): String = when (kind) {
    EditKind.MOVIE -> "Edit Movie"
    EditKind.SERIES, EditKind.BOOK_SERIES -> "Edit Series"
    EditKind.SEASON -> "Edit Season"
    EditKind.EPISODE -> "Edit Episode"
    EditKind.MUSIC_VIDEO -> "Edit Music Video"
    EditKind.BOOK -> "Edit Book"
}
