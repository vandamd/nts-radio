package com.vandam.nts.light

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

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

private const val API_URL = "https://www.nts.live/api/v2"

// Public key the NTS mobile app uses to read its Firestore metadata.
private const val FIRESTORE_QUERY_URL =
    "https://firestore.googleapis.com/v1/projects/nts-ios-app/databases/(default)/documents:runQuery" +
        "?key=AIzaSyA4Qp5AvHC8Rev72-10-_DY614w_bxUCJU"

// Mixtapes change titles every hour or two, so recent titles cover every alias.
private val LATEST_TITLES_QUERY = buildJsonObject {
    putJsonObject("structuredQuery") {
        putJsonArray("from") { addJsonObject { put("collectionId", "mixtape_titles") } }
        put("limit", 100)
        putJsonArray("orderBy") {
            addJsonObject {
                put("direction", "DESCENDING")
                putJsonObject("field") { put("fieldPath", "started_at") }
            }
        }
    }
}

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

class NtsApi {
    private val client = HttpClient(OkHttp) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(HttpTimeout) { requestTimeoutMillis = REQUEST_TIMEOUT_MS }
    }

    private fun HttpResponse.ensureSuccess() = apply {
        if (!status.isSuccess()) error("NTS returned ${status.value}")
    }

    suspend fun liveProgrammes(): Map<Int, Programme> {
        val cacheKey = System.currentTimeMillis() / 60_000
        val response: LiveResponse = client.get("$API_URL/live?cache=$cacheKey").ensureSuccess().body()
        return response.results.mapNotNull { channel ->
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
    suspend fun mixtapeTitles(): Map<String, String> {
        val results: List<QueryResult> = client.post(FIRESTORE_QUERY_URL) {
            contentType(ContentType.Application.Json)
            setBody(LATEST_TITLES_QUERY)
        }.ensureSuccess().body()
        val titles = mutableMapOf<String, String>()
        for (fields in results.mapNotNull { it.document?.fields }) {
            titles.putIfAbsent(fields.alias.stringValue, fields.title.stringValue)
        }
        return titles
    }

    /** Downloads a cover, decoded at roughly the size the playing screen draws it. */
    suspend fun cover(url: String, size: Int): ImageBitmap {
        val bytes = client.get(url).ensureSuccess().readRawBytes()
        return withContext(Dispatchers.Default) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= size) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                ?: error("Could not decode $url")
            bitmap.asImageBitmap()
        }
    }
}
