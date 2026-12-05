package com.lelouch.core.network

import android.util.Base64
import com.lelouch.core.model.SourceConfig
import com.lelouch.core.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class LiveEpgNowNext(
    val currentTitle: String,
    val currentTimeRange: String,
    val remainingMinutes: Int,
    val progress: Float,
    val nextTitle: String?,
    val nextStartTime: String?
)

/**
 * On-demand Xtream Codes `get_short_epg` helper with 10-minute in-memory cache.
 * Never blocks live playback or zapping; returns null if EPG is unavailable.
 */
object XtreamEpgHelper {

    private const val CACHE_TTL_MS = 10 * 60 * 1000L
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private data class CacheEntry(
        val fetchedAtMs: Long,
        val data: LiveEpgNowNext?
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    suspend fun fetchNowNext(
        source: SourceConfig?,
        streamId: Int,
        nowMs: Long = System.currentTimeMillis()
    ): LiveEpgNowNext? {
        if (source == null || source.type != SourceType.XTREAM) return null
        if (source.serverUrl.isBlank() || source.username.isBlank()) return null

        val key = "${source.id}_$streamId"
        val cached = cache[key]
        if (cached != null && (nowMs - cached.fetchedAtMs) < CACHE_TTL_MS) {
            return cached.data
        }

        val result: LiveEpgNowNext? = withContext(Dispatchers.IO) {
            runCatching {
                val api = NetworkClient.createXtreamApiService(source.serverUrl)
                val body = api.getShortEpg(
                    username = source.username,
                    password = source.password,
                    streamId = streamId,
                    limit = 2
                )
                body.use { parseShortEpgJson(it.string(), nowMs) }
            }.getOrNull()
        }

        cache[key] = CacheEntry(fetchedAtMs = nowMs, data = result)
        return result
    }

    internal fun parseShortEpgJson(json: String, nowMs: Long = System.currentTimeMillis()): LiveEpgNowNext? {
        if (json.isBlank()) return null
        val root = runCatching { jsonParser.parseToJsonElement(json).jsonObject }.getOrNull() ?: return null
        val listings = runCatching { root["epg_listings"]?.jsonArray }.getOrNull() ?: return null
        if (listings.isEmpty()) return null

        val nowItem = runCatching { listings[0].jsonObject }.getOrNull() ?: return null
        val nowTitle = decodeMaybeBase64(nowItem.str("title")).trim()
        if (nowTitle.isEmpty()) return null

        val startMs = parseTimestampMs(nowItem, "start_timestamp")
        val stopMs = parseTimestampMs(nowItem, "stop_timestamp")

        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val timeRange = if (startMs > 0L && stopMs > startMs) {
            "${timeFormat.format(Date(startMs))} – ${timeFormat.format(Date(stopMs))}"
        } else {
            ""
        }

        val progress = if (startMs > 0L && stopMs > startMs) {
            ((nowMs - startMs).toFloat() / (stopMs - startMs).toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        val remainingMin = if (stopMs > nowMs) {
            ((stopMs - nowMs) / 60_000L).toInt().coerceAtLeast(1)
        } else {
            0
        }

        val nextItem = if (listings.size > 1) runCatching { listings[1].jsonObject }.getOrNull() else null
        val nextTitle = nextItem?.let { decodeMaybeBase64(it.str("title")).trim() }
            ?.takeIf { it.isNotEmpty() }
        val nextStartMs = nextItem?.let { parseTimestampMs(it, "start_timestamp") } ?: 0L
        val nextStartFormatted = if (nextStartMs > 0L) timeFormat.format(Date(nextStartMs)) else null

        return LiveEpgNowNext(
            currentTitle = nowTitle,
            currentTimeRange = timeRange,
            remainingMinutes = remainingMin,
            progress = progress,
            nextTitle = nextTitle,
            nextStartTime = nextStartFormatted
        )
    }

    private fun JsonObject.str(key: String): String =
        runCatching { this[key]?.jsonPrimitive?.contentOrNull }.getOrNull().orEmpty()

    private fun parseTimestampMs(obj: JsonObject, key: String): Long {
        val raw = obj.str(key).trim()
        val sec = raw.toLongOrNull() ?: return 0L
        return if (sec > 1_000_000_000_000L) sec else sec * 1000L
    }

    internal fun decodeMaybeBase64(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.length % 4 == 0 && trimmed.matches(Regex("^[A-Za-z0-9+/]+={0,2}$"))) {
            val decoded = runCatching {
                String(Base64.decode(trimmed, Base64.DEFAULT), Charsets.UTF_8)
            }.getOrNull()
            if (!decoded.isNullOrBlank() && decoded.none { it.isISOControl() && it != '\n' && it != '\t' }) {
                return decoded
            }
        }
        return trimmed
    }
}
