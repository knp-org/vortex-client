package org.knp.vortex.data.repository

import android.content.Context
import android.net.Uri
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.knp.vortex.data.remote.API_VERSION
import org.knp.vortex.data.remote.AuthApi
import org.knp.vortex.data.remote.MetadataApi
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

/** The catalog entities whose metadata can be hand-edited, and where each lives. */
enum class EditKind(val wire: String) {
    MOVIE("movie"),
    EPISODE("episode"),
    MUSIC_VIDEO("music_video"),
    BOOK("book"),
    SERIES("series"),
    BOOK_SERIES("book_series"),
    SEASON("season");

    /** Path (relative to the server root) to read the editable detail. */
    fun detailPath(id: Long): String = when (this) {
        SERIES -> "$API_VERSION/series/$id/detail"
        BOOK_SERIES -> "$API_VERSION/book-series/$id/detail"
        SEASON -> "$API_VERSION/seasons/$id"
        else -> "$API_VERSION/media/$id"
    }.trimStart('/')

    /** Path to PUT a metadata patch to. */
    fun patchPath(id: Long): String = when (this) {
        SERIES -> "$API_VERSION/series/$id"
        BOOK_SERIES -> "$API_VERSION/book-series/$id"
        SEASON -> "$API_VERSION/seasons/$id"
        else -> "$API_VERSION/media/$id"
    }.trimStart('/')

    /** Only these carry a server-side `metadata_locked` flag. */
    val lockable: Boolean get() = this == MOVIE || this == EPISODE || this == BOOK || this == SERIES

    companion object {
        /** Map a detail `kind`/`media_type` (movie, episode, …) to an edit kind. */
        fun fromWire(value: String?): EditKind? = entries.firstOrNull { it.wire == value }
    }
}

/** A changed field in a sparse metadata patch: [Clear] sends JSON `null`. */
sealed interface PatchValue {
    data class Text(val value: String) : PatchValue
    data class Number(val value: Double) : PatchValue
    data class Integer(val value: Long) : PatchValue
    data class Items(val values: List<String>) : PatchValue
    data object Clear : PatchValue
}

/**
 * Manual metadata editing: who may edit, reading the editable detail, saving a
 * sparse patch and uploading custom artwork. Screens showing catalog details collect
 * [edits] to reload after a save made on the editor screen.
 */
@Singleton
class MetadataRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: MetadataApi,
    private val authApi: AuthApi,
    private val settings: SettingsRepository,
) {
    private val _edits = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Emits after every successful save. */
    val edits: SharedFlow<Unit> = _edits.asSharedFlow()

    /** Editing is admin-only server-side; the role is cached per token. */
    suspend fun canEdit(): Boolean {
        val cached = settings.getUserRole()
        if (cached != null) return cached == "admin"
        return runCatching { authApi.me().role }
            .getOrNull()
            ?.also { settings.setUserRole(it) } == "admin"
    }

    suspend fun load(kind: EditKind, id: Long): Result<JsonObject> =
        runCatching { api.getDetail(kind.detailPath(id)) }.mapError()

    suspend fun save(kind: EditKind, id: Long, patch: Map<String, PatchValue>, locked: Boolean?): Result<Unit> =
        runCatching {
            val body = JSONObject()
            for ((key, value) in patch) {
                body.put(key, when (value) {
                    is PatchValue.Text -> value.value
                    is PatchValue.Number -> value.value
                    is PatchValue.Integer -> value.value
                    is PatchValue.Items -> org.json.JSONArray(value.values)
                    PatchValue.Clear -> JSONObject.NULL
                })
            }
            if (locked != null && kind.lockable) body.put("metadata_locked", locked)
            api.patch(kind.patchPath(id), body.toString().toRequestBody(JSON))
            _edits.tryEmit(Unit)
            Unit
        }.mapError()

    /** Upload a picked image (content Uri); returns the URL to store in a `*_url` field. */
    suspend fun uploadArtwork(uri: Uri): Result<String> = runCatching {
        val (bytes, mime) = withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val data = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Couldn't read the selected image")
            data to (resolver.getType(uri) ?: "application/octet-stream")
        }
        api.uploadArtwork(bytes.toRequestBody(mime.toMediaTypeOrNull())).url
    }.mapError()

    /** Surface the server's `{message}` instead of a bare "HTTP 400". */
    private fun <T> Result<T>.mapError(): Result<T> = recoverCatching { e ->
        if (e is HttpException) {
            val message = e.response()?.errorBody()?.string()?.let { body ->
                runCatching { JSONObject(body).optString("message") }.getOrNull()
            }?.takeIf { it.isNotBlank() }
            throw IllegalStateException(message ?: "Request failed (HTTP ${e.code()})", e)
        }
        throw e
    }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}

/** Read a field from a detail object as display text (arrays → comma-joined). */
fun JsonObject.fieldText(key: String): String {
    val element: JsonElement = get(key) ?: return ""
    return when {
        element.isJsonNull -> ""
        element.isJsonArray -> element.asJsonArray.joinToString(", ") { it.asString }
        element.isJsonPrimitive -> element.asJsonPrimitive.let { p ->
            if (p.isNumber && p.asDouble % 1.0 == 0.0) p.asLong.toString() else p.asString
        }
        else -> ""
    }
}
