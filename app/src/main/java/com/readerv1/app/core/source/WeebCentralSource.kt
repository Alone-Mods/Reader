package com.readerv1.app.core.source

import com.readerv1.app.core.network.SecureHttpClient
import org.jsoup.Jsoup
import java.net.URLEncoder

class WeebCentralSource : MangaSource {
    override val id: String = "weebcentral"
    override val name: String = "WeebCentral"
    override val lang: String = "en"
    override val isBuiltIn: Boolean = true

    private val host = "weebcentral.com"
    private val baseUrl = "https://$host"

    override suspend fun popular(page: Int): List<SourceManga> {
        val offset = ((page - 1).coerceAtLeast(0)) * 20
        val url = "$baseUrl/search/data?sort=Popularity&order=Descending&display_mode=Full+Display&limit=20&offset=$offset"
        return parseSearchHtml(SecureHttpClient.getString(url, allowedHost = host))
    }

    override suspend fun search(query: String, page: Int): List<SourceManga> {
        if (query.isBlank()) return popular(page)
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val offset = ((page - 1).coerceAtLeast(0)) * 20
        val url = "$baseUrl/search/data?text=$encoded&display_mode=Full+Display&limit=20&offset=$offset"
        return parseSearchHtml(SecureHttpClient.getString(url, allowedHost = host))
    }

    override suspend fun getDetails(manga: SourceManga): SourceManga {
        val seriesId = manga.id.removePrefix("/series/").substringBefore('/')
        val html = SecureHttpClient.getString("$baseUrl/series/$seriesId", allowedHost = host)
        val doc = Jsoup.parse(html, baseUrl)

        val desc = doc.selectFirst("p.whitespace-pre-line, section p")?.text()?.trim().orEmpty()
        val status = doc.select("li").firstOrNull { it.text().contains("Status", ignoreCase = true) }
            ?.selectFirst("a, span:last-child")?.text()?.trim().orEmpty()
        val author = doc.select("a[href*='author=']").joinToString(", ") { it.text().trim() }
        val genres = doc.select("a[href*='included_tag=']").map { it.text().trim() }.distinct().take(8)

        return manga.copy(
            description = desc.ifBlank { manga.description },
            status = status.ifBlank { manga.status },
            author = author.ifBlank { manga.author },
            genres = if (genres.isNotEmpty()) genres else manga.genres,
        )
    }

    override suspend fun getChapters(mangaId: String): List<SourceChapter> {
        val seriesId = mangaId.removePrefix("/series/").substringBefore('/')
        val url = "$baseUrl/series/$seriesId/full-chapter-list"
        val html = SecureHttpClient.getString(
            url = url,
            allowedHost = host,
            headers = mapOf("HX-Request" to "true"),
        )
        val doc = Jsoup.parse(html, baseUrl)
        val links = doc.select("a[href*=/chapters/]")
        val chapters = links.mapIndexedNotNull { idx, el ->
            val href = el.attr("href")
            val chapId = href.substringAfter("/chapters/").substringBefore('?').trim('/')
            if (chapId.isBlank()) return@mapIndexedNotNull null
            val rawTitle = el.selectFirst("span.grow span")?.text()?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: el.text().trim()
            val cleanedTitle = rawTitle
                .substringBefore("Last Read")
                .replace(Regex("""\d{4}-\d{2}-\d{2}T\S*"""), "")
                .trim()
                .ifBlank { "Chapter ${links.size - idx}" }
            val num = Regex("""(\d+(?:\.\d+)?)""").find(cleanedTitle)?.value?.toFloatOrNull()
                ?: (links.size - idx).toFloat()
            SourceChapter(
                id = chapId,
                title = cleanedTitle,
                chapterNumber = num,
            )
        }
        return chapters.reversed()
    }

    override suspend fun getPages(chapterId: String): List<String> {
        val cleanId = chapterId.removePrefix("/chapters/").trim('/')
        val url = "$baseUrl/chapters/$cleanId/images?is_prev=False&current_page=1&reading_style=long_strip"
        val html = SecureHttpClient.getString(
            url = url,
            allowedHost = host,
            headers = mapOf("HX-Request" to "true"),
        )
        val doc = Jsoup.parse(html, baseUrl)
        return doc.select("img[src]")
            .mapNotNull { it.attr("src").takeIf { src -> src.startsWith("https://") } }
    }

    private fun parseSearchHtml(html: String): List<SourceManga> {
        val doc = Jsoup.parse(html, baseUrl)
        val seen = mutableSetOf<String>()
        val results = mutableListOf<SourceManga>()

        for (article in doc.select("article")) {
            val link = article.selectFirst("a[href*=/series/]") ?: continue
            val href = link.attr("href")
            val seriesId = href.substringAfter("/series/").substringBefore('/')
            if (seriesId.isBlank() || !seen.add(seriesId)) continue

            val img = article.selectFirst("img")
            val coverUrl = img?.attr("src")?.takeIf { it.startsWith("https://") }
            val title = article.select("a[href*=/series/]").lastOrNull()?.text()?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: img?.attr("alt")?.removeSuffix(" cover")?.trim()
                ?: "Untitled"

            results += SourceManga(
                sourceId = id,
                sourceName = name,
                id = seriesId,
                title = title,
                coverUrl = coverUrl,
            )
        }
        return results
    }
}
