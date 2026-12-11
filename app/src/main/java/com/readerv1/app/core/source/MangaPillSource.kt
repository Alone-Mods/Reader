package com.readerv1.app.core.source

import com.readerv1.app.core.network.SecureHttpClient
import org.jsoup.Jsoup
import java.net.URLEncoder

class MangaPillSource : MangaSource {
    override val id: String = "mangapill"
    override val name: String = "MangaPill"
    override val lang: String = "en"
    override val isBuiltIn: Boolean = true

    private val host = "mangapill.com"
    private val baseUrl = "https://$host"

    override suspend fun popular(page: Int): List<SourceManga> {
        val url = "$baseUrl/mangas/new"
        return parseSearchHtml(SecureHttpClient.getString(url, allowedHost = host))
    }

    override suspend fun search(query: String, page: Int): List<SourceManga> {
        if (query.isBlank()) return popular(page)
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "$baseUrl/search?q=$encoded&page=${page.coerceAtLeast(1)}"
        return parseSearchHtml(SecureHttpClient.getString(url, allowedHost = host))
    }

    override suspend fun getDetails(manga: SourceManga): SourceManga {
        val path = if (manga.id.startsWith("/")) manga.id else "/${manga.id}"
        val html = SecureHttpClient.getString("$baseUrl$path", allowedHost = host)
        val doc = Jsoup.parse(html, baseUrl)
        val desc = doc.selectFirst("p.text-sm")?.text()?.trim().orEmpty()
        val genres = doc.select("a[href*='genre=']").map { it.text().trim() }.distinct().take(8)
        return manga.copy(
            description = desc.ifBlank { manga.description },
            genres = if (genres.isNotEmpty()) genres else manga.genres,
        )
    }

    override suspend fun getChapters(mangaId: String): List<SourceChapter> {
        val path = if (mangaId.startsWith("/")) mangaId else "/$mangaId"
        val html = SecureHttpClient.getString("$baseUrl$path", allowedHost = host)
        val doc = Jsoup.parse(html, baseUrl)
        val links = doc.select("a[href^=/chapters/]")
        val chapters = links.mapIndexedNotNull { idx, el ->
            val href = el.attr("href")
            if (href.isBlank()) return@mapIndexedNotNull null
            val title = el.text().trim().ifBlank { "Chapter ${links.size - idx}" }
            val num = Regex("""(\d+(?:\.\d+)?)""").find(title)?.value?.toFloatOrNull()
                ?: (links.size - idx).toFloat()
            SourceChapter(
                id = href,
                title = title,
                chapterNumber = num,
            )
        }
        return chapters.reversed()
    }

    override suspend fun getPages(chapterId: String): List<String> {
        val path = if (chapterId.startsWith("/")) chapterId else "/$chapterId"
        val html = SecureHttpClient.getString("$baseUrl$path", allowedHost = host)
        val doc = Jsoup.parse(html, baseUrl)
        return doc.select("img[data-src]")
            .mapNotNull { it.attr("data-src").takeIf { src -> src.startsWith("https://") } }
    }

    private fun parseSearchHtml(html: String): List<SourceManga> {
        val doc = Jsoup.parse(html, baseUrl)
        val byPath = linkedMapOf<String, SourceManga>()

        for (el in doc.select("a[href^=/manga/]")) {
            val href = el.attr("href")
            if (href.isBlank()) continue
            val img = el.selectFirst("img")
            val cover = img?.attr("data-src")?.takeIf { it.startsWith("https://") }
                ?: img?.attr("src")?.takeIf { it.startsWith("https://") }
            val textTitle = el.selectFirst("div.font-black, div.leading-tight")?.text()?.trim()
                ?: el.text().trim()

            val existing = byPath[href]
            if (existing == null) {
                byPath[href] = SourceManga(
                    sourceId = id,
                    sourceName = name,
                    id = href,
                    title = textTitle.ifBlank { img?.attr("alt").orEmpty() }.ifBlank { "Untitled" },
                    coverUrl = cover,
                )
            } else {
                byPath[href] = existing.copy(
                    title = if (existing.title == "Untitled" && textTitle.isNotBlank()) textTitle else existing.title,
                    coverUrl = existing.coverUrl ?: cover,
                )
            }
        }
        return byPath.values.take(24)
    }
}
