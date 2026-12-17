package org.knp.vortex.data.remote

import com.google.gson.JsonObject
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Url

/**
 * Manual metadata editing. Detail shapes differ per entity (movie, episode, book,
 * series, book series, season), and an edit is a *sparse* patch where an explicit
 * JSON `null` clears a field — something Gson's default (null-dropping) serializer
 * can't express. So this API speaks raw JSON: the editor reads fields by name from a
 * [JsonObject] and sends a hand-built body.
 */
interface MetadataApi {
    /** Read the editable detail for a path such as `api/v1/series/3/detail`. */
    @GET
    suspend fun getDetail(@Url path: String): JsonObject

    /** Apply a sparse patch at a path such as `api/v1/media/12`. */
    @PUT
    suspend fun patch(@Url path: String, @Body body: RequestBody): JsonObject

    /** Upload artwork as the raw request body; returns the server URL to store. */
    @POST("$API_VERSION/artwork")
    suspend fun uploadArtwork(@Body body: RequestBody): UploadedArtworkDto
}

data class UploadedArtworkDto(val url: String)

/** `GET /auth/me` — only the role is used (admin gates metadata editing). */
data class MeDto(
    val id: Long?,
    val username: String?,
    val role: String?,
)
