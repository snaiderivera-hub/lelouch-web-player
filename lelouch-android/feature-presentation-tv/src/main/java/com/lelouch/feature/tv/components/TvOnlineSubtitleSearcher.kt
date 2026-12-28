package com.lelouch.feature.tv.components

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class TvOnlineSubtitleResult(
    val id: String,
    val url: String,
    val langCode: String,
    val langLabel: String,
    val releaseName: String
)

data class TvCinemetaMeta(
    val description: String?,
    val year: String?,
    val rating: Double?,
    val genre: String?,
    val director: String?,
    val cast: String?,
    val poster: String?,
    val background: String?
)

object TvOnlineSubtitleSearcher {

    private data class ParsedQuery(
        val cleanTitle: String,
        val season: Int?,
        val episode: Int?
    )

    fun cleanTitleForSearch(raw: String): String = parseTitle(raw).cleanTitle

    private fun parseTitle(raw: String): ParsedQuery {
        var text = raw.trim()
        val seMatch = Regex("(?i)\\b(?:S(\\d{1,2})\\s*E(\\d{1,3})|(\\d{1,2})x(\\d{1,3})|T(\\d{1,2})\\s*(?:Cap|Ep)\\.?\\s*(\\d{1,3}))\\b")
            .find(text)
        val season = seMatch?.let { (it.groupValues[1].ifEmpty { it.groupValues[3].ifEmpty { it.groupValues[5] } }).toIntOrNull() }
        val episode = seMatch?.let { (it.groupValues[2].ifEmpty { it.groupValues[4].ifEmpty { it.groupValues[6] } }).toIntOrNull() }
        if (seMatch != null) {
            text = text.substring(0, seMatch.range.first)
        }
        text = text
            .replace(Regex("^\\s*[|\\[(][^|\\])]{1,12}[|\\])]\\s*"), "")
            .replace(Regex("(?i)^\\s*(?:ES|LAT|LA|MX|US|EN|SUB|DUAL|4K|FHD|HD|VOD)\\s*[-:|]\\s*"), "")
            .replace(Regex("\\(\\d{4}\\)"), "")
            .replace(Regex("\\[[^\\]]*]"), "")
            .replace(Regex("(?i)\\b(4K|UHD|FHD|HD|1080p|720p|LATINO|CASTELLANO|SUBTITULADA|SUB|DUAL|CAM|HDR)\\b"), "")
            .replace(Regex("\\s+"), " ")
            .trim(' ', '-', ':', '|', '.')
        return ParsedQuery(
            cleanTitle = text.ifBlank { raw.trim() },
            season = season,
            episode = episode
        )
    }

    suspend fun search(rawQuery: String): Pair<String?, List<TvOnlineSubtitleResult>> = withContext(Dispatchers.IO) {
        val parsed = parseTitle(rawQuery)
        if (parsed.cleanTitle.length < 2) return@withContext null to emptyList()

        val encoded = URLEncoder.encode(parsed.cleanTitle, "UTF-8")
        val isSeries = parsed.season != null && parsed.episode != null
        val primaryType = if (isSeries) "series" else "movie"

        var resolvedName: String? = null
        var imdbId: String? = null
        var resolvedType = primaryType

        val firstMeta = fetchCinemetaFirst(primaryType, encoded)
            ?: fetchCinemetaFirst(if (primaryType == "movie") "series" else "movie", encoded)?.also {
                resolvedType = if (primaryType == "movie") "series" else "movie"
            }

        if (firstMeta != null) {
            imdbId = firstMeta.first
            resolvedName = firstMeta.second
        }
        if (imdbId.isNullOrBlank()) return@withContext null to emptyList()

        val subEndpoint = if (resolvedType == "series" && parsed.season != null && parsed.episode != null) {
            "https://opensubtitles-v3.strem.io/subtitles/series/$imdbId:${parsed.season}:${parsed.episode}.json"
        } else {
            "https://opensubtitles-v3.strem.io/subtitles/movie/$imdbId.json"
        }

        val jsonText = httpGetText(subEndpoint) ?: return@withContext resolvedName to emptyList()
        val subsArray = runCatching { JSONObject(jsonText).optJSONArray("subtitles") }.getOrNull()
            ?: return@withContext resolvedName to emptyList()

        val all = mutableListOf<TvOnlineSubtitleResult>()
        for (i in 0 until subsArray.length()) {
            val obj = subsArray.optJSONObject(i) ?: continue
            val url = obj.optString("url").trim()
            if (url.isBlank()) continue
            val rawLang = obj.optString("lang").lowercase().trim()
            val (priority, label, iso) = when {
                rawLang in listOf("spa", "es", "spl", "spn", "es-es", "es-mx", "es-419") ->
                    Triple(0, "🇪🇸 Español", "es")
                rawLang in listOf("eng", "en") ->
                    Triple(1, "🇺🇸 Inglés", "en")
                else -> continue
            }
            val fileName = obj.optString("subtitleFileName")
                .ifBlank { obj.optString("movieReleaseName") }
                .ifBlank { "Subtítulo #${i + 1}" }
                .removeSuffix(".srt")
            all += TvOnlineSubtitleResult(
                id = obj.optString("id").ifBlank { "$i" },
                url = url,
                langCode = "$priority:$iso",
                langLabel = label,
                releaseName = fileName
            )
        }

        val sorted = all
            .sortedBy { it.langCode.substringBefore(':').toIntOrNull() ?: 9 }
            .distinctBy { it.url }
            .take(12)
            .map { it.copy(langCode = it.langCode.substringAfter(':')) }

        resolvedName to sorted
    }

    suspend fun downloadToCache(context: Context, item: TvOnlineSubtitleResult): File? = withContext(Dispatchers.IO) {
        val text = httpGetText(item.url) ?: return@withContext null
        if (text.isBlank()) return@withContext null
        val outFile = File(context.cacheDir, "tv_online_sub_${System.currentTimeMillis()}.srt")
        outFile.writeText(text, Charsets.UTF_8)
        outFile
    }

    /** Respaldo gratuito de metadatos (IMDb/Cinemeta) cuando TMDB no devuelve ficha completa. */
    suspend fun fetchCinemetaMetadata(rawTitle: String, isSeries: Boolean): TvCinemetaMeta? = withContext(Dispatchers.IO) {
        val parsed = parseTitle(rawTitle)
        if (parsed.cleanTitle.length < 2) return@withContext null
        val encoded = URLEncoder.encode(parsed.cleanTitle, "UTF-8")
        val primaryType = if (isSeries) "series" else "movie"
        var resolvedType = primaryType
        val first = fetchCinemetaFirst(primaryType, encoded)
            ?: fetchCinemetaFirst(if (isSeries) "movie" else "series", encoded)?.also {
                resolvedType = if (isSeries) "movie" else "series"
            } ?: return@withContext null

        val metaJson = httpGetText("https://v3-cinemeta.strem.io/meta/$resolvedType/${first.first}.json")
            ?: return@withContext null
        val meta = runCatching { JSONObject(metaJson).optJSONObject("meta") }.getOrNull()
            ?: return@withContext null

        fun jsonArrayToJoined(key: String, max: Int = 6): String? {
            val arr = meta.optJSONArray(key) ?: return null
            val list = mutableListOf<String>()
            for (i in 0 until minOf(arr.length(), max)) {
                val v = arr.optString(i).trim()
                if (v.isNotBlank()) list += v
            }
            return list.takeIf { it.isNotEmpty() }?.joinToString(", ")
        }

        TvCinemetaMeta(
            description = meta.optString("description").trim().takeIf { it.isNotBlank() },
            year = meta.optString("releaseInfo").trim().take(4).takeIf { it.length == 4 },
            rating = meta.optString("imdbRating").toDoubleOrNull()?.takeIf { it > 0.0 },
            genre = jsonArrayToJoined("genres", 4),
            director = jsonArrayToJoined("director", 2),
            cast = jsonArrayToJoined("cast", 6),
            poster = meta.optString("poster").trim().takeIf { it.startsWith("http") },
            background = meta.optString("background").trim().takeIf { it.startsWith("http") }
        )
    }

    private fun fetchCinemetaFirst(type: String, encodedQuery: String): Pair<String, String>? {
        val url = "https://v3-cinemeta.strem.io/catalog/$type/top/search=$encodedQuery.json"
        val body = httpGetText(url) ?: return null
        val metas = runCatching { JSONObject(body).optJSONArray("metas") }.getOrNull() ?: return null
        if (metas.length() == 0) return null
        val first = metas.optJSONObject(0) ?: return null
        val imdb = first.optString("imdb_id").ifBlank { first.optString("id") }
        if (!imdb.startsWith("tt")) return null
        val name = first.optString("name").ifBlank { imdb }
        return imdb to name
    }

    private fun httpGetText(urlStr: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9000
            readTimeout = 12000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LelouchPlayerTV/1.0")
        }
        try {
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}
