package org.knp.vortex.data.repository

import com.google.gson.Gson
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.knp.vortex.data.remote.CardDto
import org.knp.vortex.data.remote.MediaApi
import org.knp.vortex.data.remote.SrvMediaDetailDto

class BookSeriesCoverTest {
    private fun card(id: Long, kind: String = "book_series", poster: String? = null) =
        CardDto(id, kind, "Title", poster, null, null)

    private fun chapter(id: Long, seriesId: Long): SrvMediaDetailDto = Gson().fromJson(
        """{"id":$id,"book_series_id":$seriesId}""", SrvMediaDetailDto::class.java
    )

    private fun repository(
        cards: List<CardDto>,
        chapters: (Long) -> List<SrvMediaDetailDto>
    ): MediaRepository {
        val api = Proxy.newProxyInstance(
            MediaApi::class.java.classLoader, arrayOf(MediaApi::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getLibraryCards", "getLibraryMedia", "getRecentlyAdded" -> cards
                "getBookSeriesChapters" -> chapters(args[0] as Long)
                else -> error("Unexpected request: ${method.name}")
            }
        } as MediaApi
        return MediaRepository(api)
    }

    @Test
    fun coversUseMemberChapterIdsAcrossLibraryAndHome() = runBlocking {
        val repository = repository(listOf(card(10), card(20), card(10, "book"))) { seriesId ->
            when (seriesId) {
                // Even an unrelated entry in the response must never become the cover.
                10L -> listOf(chapter(10, 20), chapter(101, 10), chapter(102, 10))
                else -> listOf(chapter(201, 20))
            }
        }
        val expected = listOf("/api/v1/media/101/thumbnail", "/api/v1/media/201/thumbnail", null)
        assertEquals(expected, repository.getLibraryCards(1).getOrThrow().map { it.poster_url })
        assertEquals(expected, repository.getLibraryMedia(1).getOrThrow().map { it.poster_url })
        assertEquals(expected, repository.getRecentlyAdded().getOrThrow().map { it.poster_url })
    }

    @Test
    fun explicitPostersAndStandaloneBooksDoNotFetchSeriesChapters() = runBlocking {
        val cards = listOf(card(10, poster = "/api/v1/images/custom.jpg"), card(20, "book"))
        val repository = repository(cards) { error("Cover lookup should not run") }
        assertEquals(cards, repository.getLibraryCards(1).getOrThrow())
    }

    @Test
    fun emptyOrFailedSeriesKeepPlaceholderInsteadOfUnrelatedThumbnail() = runBlocking {
        val repository = repository(listOf(card(10), card(20), card(30))) { seriesId ->
            when (seriesId) {
                10L -> emptyList()
                20L -> throw java.io.IOException("Offline")
                else -> listOf(chapter(30, 999))
            }
        }
        val cards = repository.getLibraryCards(1).getOrThrow()
        assertEquals(3, cards.size)
        cards.forEach { assertNull(it.poster_url) }
    }
}
