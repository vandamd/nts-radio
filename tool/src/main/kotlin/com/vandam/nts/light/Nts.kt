package com.vandam.nts.light

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.Cache
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

data class Programme(
    val title: String,
    val start: Instant,
    val end: Instant,
    val artworkUrl: String?,
)

@Serializable
private data class LiveResponse(val results: List<LiveChannel> = emptyList())

@Serializable
private data class LiveChannel(
    @SerialName("channel_name") val channelName: String,
    val now: Broadcast? = null,
)

@Serializable
private data class Broadcast(
    @SerialName("broadcast_title") val title: String,
    @SerialName("start_timestamp") val start: String,
    @SerialName("end_timestamp") val end: String,
    val embeds: Embeds? = null,
)

@Serializable
private data class Embeds(val details: Details? = null)

@Serializable
private data class Details(val media: Media? = null)

@Serializable
private data class Media(
    @SerialName("picture_medium_large") val mediumLarge: String? = null,
    @SerialName("picture_large") val large: String? = null,
)

@Serializable
private data class QueryResult(val document: TitleDocument? = null)

@Serializable
private data class TitleDocument(val fields: TitleFields)

@Serializable
private data class TitleFields(
    @SerialName("mixtape_alias") val alias: StringValue,
    val title: StringValue,
)

@Serializable
private data class StringValue(val stringValue: String)

// The playing screen waits for details, so a stalled request must not hold it back for long.
private const val REQUEST_TIMEOUT_MS = 8_000L

// Covers never change at their URLs, so later launches load them from disk.
private const val COVER_CACHE_BYTES = 10L * 1024 * 1024

// Covers are drawn at about half the screen width.
private const val COVER_SIZE_PX = 520

private const val API_URL = "https://www.nts.live/api/v2"

// Public key the NTS mobile app uses to read its Firestore metadata.
private const val FIRESTORE_QUERY_URL =
    "https://firestore.googleapis.com/v1/projects/nts-ios-app/databases/(default)/documents:runQuery" +
        "?key=AIzaSyA4Qp5AvHC8Rev72-10-_DY614w_bxUCJU"

// Mixtapes change titles every hour or two, so recent titles cover every alias.
private val LATEST_TITLES_QUERY = buildJsonObject {
    putJsonObject("structuredQuery") {
        putJsonObject("select") {
            putJsonArray("fields") {
                addJsonObject { put("fieldPath", "mixtape_alias") }
                addJsonObject { put("fieldPath", "title") }
            }
        }
        putJsonArray("from") { addJsonObject { put("collectionId", "mixtape_titles") } }
        put("limit", 100)
        putJsonArray("orderBy") {
            addJsonObject {
                put("direction", "DESCENDING")
                putJsonObject("field") { put("fieldPath", "started_at") }
            }
        }
    }
}.toString().toRequestBody("application/json".toMediaType())

private val json = Json { ignoreUnknownKeys = true }

private val NAMED_ENTITIES = mapOf("amp" to "&", "apos" to "'", "gt" to ">", "lt" to "<", "quot" to "\"")
private val ENTITY = Regex("&(amp|apos|gt|lt|quot|#(\\d+)|#x([\\da-f]+));", RegexOption.IGNORE_CASE)

private fun decodeHtmlEntities(value: String) = value.replace(ENTITY) { match ->
    val (name, decimal, hexadecimal) = match.destructured
    when {
        decimal.isNotEmpty() -> String(Character.toChars(decimal.toInt()))
        hexadecimal.isNotEmpty() -> String(Character.toChars(hexadecimal.toInt(16)))
        else -> NAMED_ENTITIES[name.lowercase()] ?: match.value
    }
}

/** Requests the body of a successful response, cancelling the call if the caller is cancelled. */
private suspend fun OkHttpClient.fetch(request: Request): ByteArray = suspendCancellableCoroutine { continuation ->
    val call = newCall(request)
    continuation.invokeOnCancellation { call.cancel() }
    call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)

        override fun onResponse(call: Call, response: Response) {
            val body = runCatching {
                response.use {
                    if (!it.isSuccessful) throw IOException("NTS returned ${it.code}")
                    it.body.bytes()
                }
            }
            continuation.resumeWith(body)
        }
    })
}

/** Decodes a cover at roughly the size the playing screen draws it. */
suspend fun decodeCover(bytes: ByteArray): ImageBitmap = withContext(Dispatchers.Default) {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    // The cover is cropped to a square, so its shorter side is the one that must stay large enough.
    val side = minOf(bounds.outWidth, bounds.outHeight)
    var sample = 1
    while (side / (sample * 2) >= COVER_SIZE_PX) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: throw IOException("Unreadable cover")
    bitmap.asImageBitmap()
}

/** Talks to NTS off the main thread, keeping its covers in [coverCache]. */
class NtsApi(private val coverCache: File) {
    private val client by lazy {
        OkHttpClient.Builder().callTimeout(REQUEST_TIMEOUT_MS, TimeUnit.MILLISECONDS).build()
    }
    private val coverClient by lazy { client.newBuilder().cache(Cache(coverCache, COVER_CACHE_BYTES)).build() }

    suspend fun liveProgrammes(): Map<Int, Programme> = withContext(Dispatchers.IO) {
        val cacheKey = System.currentTimeMillis() / 60_000
        val body = client.fetch(Request.Builder().url("$API_URL/live?cache=$cacheKey").build())
        val response = json.decodeFromString<LiveResponse>(body.decodeToString())
        response.results.mapNotNull { channel ->
            val number = channel.channelName.toIntOrNull()?.takeIf { it == 1 || it == 2 }
            val now = channel.now
            if (number == null || now == null) return@mapNotNull null
            val media = now.embeds?.details?.media
            number to Programme(
                title = decodeHtmlEntities(now.title),
                start = Instant.parse(now.start),
                end = Instant.parse(now.end),
                artworkUrl = media?.mediumLarge ?: media?.large,
            )
        }.toMap()
    }

    /** The current title of every mixtape, keyed by alias, from one query of the latest titles. */
    suspend fun mixtapeTitles(): Map<String, String> = withContext(Dispatchers.IO) {
        val body = client.fetch(Request.Builder().url(FIRESTORE_QUERY_URL).post(LATEST_TITLES_QUERY).build())
        val results = json.decodeFromString<List<QueryResult>>(body.decodeToString())
        val titles = mutableMapOf<String, String>()
        for (fields in results.mapNotNull { it.document?.fields }) {
            titles.putIfAbsent(fields.alias.stringValue, fields.title.stringValue)
        }
        titles
    }

    /** Downloads a cover's image file, or reads it from the disk cache. */
    suspend fun cover(url: String): ByteArray = withContext(Dispatchers.IO) {
        coverClient.fetch(Request.Builder().url(url).build())
    }
}
