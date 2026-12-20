package org.knp.vortex.ui.screens.gallery

import org.knp.vortex.data.remote.ImageDto

/** How an album's photos are ordered. Mirrors the web client's photo sort options. */
enum class PhotoSort(val label: String, private val comparator: Comparator<ImageDto>) {
    NAME_ASC("Name (A–Z)", byName),
    NAME_DESC("Name (Z–A)", byName.reversed()),
    MODIFIED_DESC("Last modified (newest)", byDate(desc = true) { it.modified_at }),
    MODIFIED_ASC("Last modified (oldest)", byDate(desc = false) { it.modified_at }),
    TAKEN_DESC("Date taken (newest)", byDate(desc = true) { it.taken_at }),
    TAKEN_ASC("Date taken (oldest)", byDate(desc = false) { it.taken_at }),
    ADDED_DESC("Date added (newest)", byDate(desc = true) { it.added_at }),
    ADDED_ASC("Date added (oldest)", byDate(desc = false) { it.added_at });

    fun sort(images: List<ImageDto>): List<ImageDto> = images.sortedWith(comparator)

    companion object {
        val DEFAULT = TAKEN_ASC

        fun fromName(name: String?): PhotoSort = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/** Natural-ish, case-insensitive title order ("img2" before "img10"). */
private val byName: Comparator<ImageDto> = Comparator { a, b ->
    naturalCompare(a.title.orEmpty(), b.title.orEmpty())
}

/**
 * Order by a date string; photos without that date always go last, ties by name.
 * The server's dates are fixed-width "YYYY?MM?DD HH:MM:SS" text, so text order is time order.
 */
private fun byDate(desc: Boolean, key: (ImageDto) -> String?): Comparator<ImageDto> = Comparator { a, b ->
    val x = key(a)?.takeIf { it.isNotBlank() }
    val y = key(b)?.takeIf { it.isNotBlank() }
    when {
        x == null && y == null -> byName.compare(a, b)
        x == null -> 1
        y == null -> -1
        else -> {
            val cmp = x.compareTo(y)
            (if (desc) -cmp else cmp).takeIf { it != 0 } ?: byName.compare(a, b)
        }
    }
}

private val DIGITS = Regex("\\d+|\\D+")

private fun naturalCompare(a: String, b: String): Int {
    val pa = DIGITS.findAll(a.lowercase()).map { it.value }.toList()
    val pb = DIGITS.findAll(b.lowercase()).map { it.value }.toList()
    for (i in 0 until minOf(pa.size, pb.size)) {
        val x = pa[i]
        val y = pb[i]
        val cmp = if (x[0].isDigit() && y[0].isDigit()) {
            val nx = x.trimStart('0')
            val ny = y.trimStart('0')
            if (nx.length != ny.length) nx.length - ny.length else nx.compareTo(ny)
        } else {
            x.compareTo(y)
        }
        if (cmp != 0) return cmp
    }
    return pa.size - pb.size
}
