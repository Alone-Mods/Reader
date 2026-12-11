package com.readerv1.app.core.source

import com.readerv1.app.core.designsystem.ImageQuality
import com.readerv1.app.core.network.SecureHttpClient
import org.json.JSONObject
import java.net.URLEncoder

class MangaDexSource : MangaSource {
    override val id: String = "mangadex"
    override val name: String = "MangaDex"
    override val lang: String = "en"
    override val isBuiltIn: Boolean = true

    private val apiHost = "api.mangadex.org"
    private val baseUrl = "https://$apiHost"
    private val apiHeaders = mapOf(
        "Accept" to "application/json",
        "User-Agent" to "READERv1/0.1 (Android)",
    )

    private suspend fun getApiJson(url: String): JSONObject {
        val raw = SecureHttpClient.getString(url, allowedHost = apiHost, headers = apiHeaders)
        val trimmed = raw.trimStart()
        if (!trimmed.startsWith("{")) {
            throw java.io.IOException("MangaDex returned an unexpected HTML/non-JSON response.")
        }
        return JSONObject(trimmed)
    }

    override suspend fun popular(page: Int): List<SourceManga> {
        val offset = ((page - 1).coerceAtLeast(0)) * 20
        val url = "$baseUrl/manga?limit=20&offset=$offset&includes[]=cover_art" +
            "&order[followedCount]=desc&contentRating[]=safe&contentRating[]=suggestive" +
            "&hasAvailableChapters=true"
        return parseMangaList(getApiJson(url))
    }

    override suspend fun search(query: String, page: Int): List<SourceManga> {
        if (query.isBlank()) return popular(page)
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val offset = ((page - 1).coerceAtLeast(0)) * 20
        val url = "$baseUrl/manga?title=$encoded&limit=20&offset=$offset&includes[]=cover_art" +
            "&contentRating[]=safe&contentRating[]=suggestive&order[relevance]=desc"
        return parseMangaList(getApiJson(url))
    }

    override suspend fun getDetails(manga: SourceManga): SourceManga {
        val statsJson = runCatching {
            getApiJson("$baseUrl/statistics/manga/${manga.id}")
        }.getOrNull()
        val bayesian = statsJson
            ?.optJSONObject("statistics")
            ?.optJSONObject(manga.id)
            ?.optJSONObject("rating")
            ?.optDouble("bayesian", 0.0)
            ?.takeIf { it > 0.0 }
        val ratingStr = bayesian?.let { String.format(java.util.Locale.US, "%.1f ★", it) }.orEmpty()

        val detailJson = runCatching {
            getApiJson("$baseUrl/manga/${manga.id}?includes[]=author")
        }.getOrNull()
        val dataObj = detailJson?.optJSONObject("data")
        val attrs = dataObj?.optJSONObject("attributes")
        val tagsArr = attrs?.optJSONArray("tags")
        val genres = mutableListOf<String>()
        if (tagsArr != null) {
            for (i in 0 until tagsArr.length()) {
                val tagName = tagsArr.optJSONObject(i)
                    ?.optJSONObject("attributes")
                    ?.optJSONObject("name")
                    ?.optString("en")
                if (!tagName.isNullOrBlank()) genres += tagName
            }
        }
        val rels = dataObj?.optJSONArray("relationships")
        var author = ""
        if (rels != null) {
            for (i in 0 until rels.length()) {
                val rel = rels.optJSONObject(i)
                if (rel?.optString("type") == "author") {
                    author = rel.optJSONObject("attributes")?.optString("name").orEmpty()
                    break
                }
            }
        }

        return manga.copy(
            rating = ratingStr.ifBlank { manga.rating },
            author = author.ifBlank { manga.author },
            genres = if (genres.isNotEmpty()) genres.take(8) else manga.genres,
        )
    }

    override suspend fun getChapters(mangaId: String): List<SourceChapter> {
        val url = "$baseUrl/manga/$mangaId/feed?translatedLanguage[]=en&limit=100" +
            "&order[chapter]=asc&includes[]=scanlation_group&contentRating[]=safe&contentRating[]=suggestive"
        val json = getApiJson(url)
        val data = json.optJSONArray("data") ?: return emptyList()

        val chapters = mutableListOf<SourceChapter>()
        for (i in 0 until data.length()) {
            val item = data.getJSONObject(i)
            val attrs = item.getJSONObject("attributes")
            // Skip external-only chapters that have no hosted pages
            val pagesCount = attrs.optInt("pages", 0)
            if (pagesCount <= 0) continue

            val chapNumStr = attrs.optString("chapter", "")
            val chapNum = chapNumStr.toFloatOrNull() ?: (i + 1).toFloat()
            val chapTitle = attrs.optString("title", "").trim()
            val displayTitle = buildString {
                if (chapNumStr.isNotBlank()) append("Ch. $chapNumStr") else append("Chapter ${i + 1}")
                if (chapTitle.isNotBlank()) append(" — $chapTitle")
            }

            var scanlator: String? = null
            val rels = item.optJSONArray("relationships")
            if (rels != null) {
                for (r in 0 until rels.length()) {
                    val rel = rels.getJSONObject(r)
                    if (rel.optString("type") == "scanlation_group") {
                        scanlator = rel.optJSONObject("attributes")?.optString("name")
                        break
                    }
                }
            }

            chapters += SourceChapter(
                id = item.getString("id"),
                title = displayTitle,
                chapterNumber = chapNum,
                volume = attrs.optString("volume").takeIf { it.isNotBlank() && it != "null" },
                scanlator = scanlator,
            )
        }
        return chapters
    }

    override suspend fun getPages(chapterId: String): List<String> =
        getPages(chapterId, ImageQuality.MAX)

    override suspend fun getPages(chapterId: String, quality: ImageQuality): List<String> {
        val url = "$baseUrl/at-home/server/$chapterId"
        val json = getApiJson(url)
        val hostBase = json.getString("baseUrl")
        val chapterObj = json.getJSONObject("chapter")
        val hash = chapterObj.getString("hash")
        val folder = if (quality.useDataSaver) "data-saver" else "data"
        val files = chapterObj.optJSONArray(if (quality.useDataSaver) "dataSaver" else "data")
            ?: chapterObj.optJSONArray("data")
            ?: return emptyList()

        return List(files.length()) { idx ->
            "$hostBase/$folder/$hash/${files.getString(idx)}"
        }
    }

    private fun parseMangaList(json: JSONObject): List<SourceManga> {
        val data = json.optJSONArray("data") ?: return emptyList()
        val result = mutableListOf<SourceManga>()

        for (i in 0 until data.length()) {
            val item = data.getJSONObject(i)
            val id = item.getString("id")
            val attrs = item.getJSONObject("attributes")
            val titleObj = attrs.optJSONObject("title")
            val altTitles = attrs.optJSONArray("altTitles")
            var altEnTitle: String? = null
            if (altTitles != null) {
                for (a in 0 until altTitles.length()) {
                    val candidate = altTitles.optJSONObject(a)?.optString("en")?.takeIf { it.isNotBlank() }
                    if (candidate != null) {
                        altEnTitle = candidate
                        break
                    }
                }
            }
            val title = titleObj?.optString("en")?.takeIf { it.isNotBlank() }
                ?: altEnTitle
                ?: titleObj?.optString("ja-ro")?.takeIf { it.isNotBlank() }
                ?: titleObj?.optString("ko-ro")?.takeIf { it.isNotBlank() }
                ?: titleObj?.keys()?.asSequence()?.firstOrNull()?.let { titleObj.optString(it) }
                ?: "Untitled"

            val descObj = attrs.optJSONObject("description")
            val desc = descObj?.optString("en").orEmpty()

            var coverFile: String? = null
            val rels = item.optJSONArray("relationships")
            if (rels != null) {
                for (r in 0 until rels.length()) {
                    val rel = rels.getJSONObject(r)
                    if (rel.optString("type") == "cover_art") {
                        coverFile = rel.optJSONObject("attributes")?.optString("fileName")
                        break
                    }
                }
            }

            val coverUrl = coverFile?.let { "https://uploads.mangadex.org/covers/$id/$it.256.jpg" }

            result += SourceManga(
                sourceId = this.id,
                sourceName = this.name,
                id = id,
                title = title,
                coverUrl = coverUrl,
                description = desc,
                status = attrs.optString("status", ""),
                contentRating = attrs.optString("contentRating", ""),
            )
        }
        return result
    }
}
