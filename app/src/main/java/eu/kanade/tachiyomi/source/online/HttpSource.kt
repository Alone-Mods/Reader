package eu.kanade.tachiyomi.source.online

import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.asObservableSuccess
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import rx.Observable
import java.security.MessageDigest

abstract class HttpSource : CatalogueSource {
    protected val network: NetworkHelper = NetworkHelper()
    open val client: OkHttpClient get() = network.client
    abstract val baseUrl: String
    open val versionId: Int = 1

    open val supportsRelatedMangas: Boolean = false
    open val disableRelatedMangas: Boolean = false
    open val disableRelatedMangasBySearch: Boolean = false

    override val id: Long by lazy {
        val key = "${name.lowercase()}/$lang/$versionId"
        val bytes = MessageDigest.getInstance("MD5").digest(key.toByteArray())
        (0..7).map { bytes[it].toLong() and 0xff shl 8 * (7 - it) }.reduce(Long::or) and Long.MAX_VALUE
    }

    open val headers: Headers by lazy { headersBuilder().build() }

    protected open fun headersBuilder(): Headers.Builder = Headers.Builder()
        .add("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
        .add("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
        .add("Accept-Language", "en-US,en;q=0.9")

    override fun fetchPopularManga(page: Int): Observable<MangasPage> {
        return client.newCall(popularMangaRequest(page))
            .asObservableSuccess()
            .map { popularMangaParse(it) }
    }

    override suspend fun getPopularManga(page: Int): MangasPage = withContext(Dispatchers.IO) {
        fetchPopularManga(page).toBlocking().first()
    }

    override fun fetchSearchManga(page: Int, query: String, filters: FilterList): Observable<MangasPage> {
        return client.newCall(searchMangaRequest(page, query, filters))
            .asObservableSuccess()
            .map { searchMangaParse(it) }
    }

    override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage =
        withContext(Dispatchers.IO) {
            fetchSearchManga(page, query, filters).toBlocking().first()
        }

    override fun fetchLatestUpdates(page: Int): Observable<MangasPage> {
        return client.newCall(latestUpdatesRequest(page))
            .asObservableSuccess()
            .map { latestUpdatesParse(it) }
    }

    override suspend fun getLatestUpdates(page: Int): MangasPage = withContext(Dispatchers.IO) {
        fetchLatestUpdates(page).toBlocking().first()
    }

    override fun fetchMangaDetails(manga: SManga): Observable<SManga> {
        return client.newCall(mangaDetailsRequest(manga))
            .asObservableSuccess()
            .map { mangaDetailsParse(it).apply { initialized = true } }
    }

    override suspend fun getMangaDetails(manga: SManga): SManga = withContext(Dispatchers.IO) {
        fetchMangaDetails(manga).toBlocking().first()
    }

    override fun fetchChapterList(manga: SManga): Observable<List<SChapter>> {
        return client.newCall(chapterListRequest(manga))
            .asObservableSuccess()
            .map { chapterListParse(it) }
    }

    override suspend fun getChapterList(manga: SManga): List<SChapter> = withContext(Dispatchers.IO) {
        fetchChapterList(manga).toBlocking().first()
    }

    override fun fetchPageList(chapter: SChapter): Observable<List<Page>> {
        return client.newCall(pageListRequest(chapter))
            .asObservableSuccess()
            .map { pageListParse(it) }
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> = withContext(Dispatchers.IO) {
        fetchPageList(chapter).toBlocking().first()
    }

    open fun fetchImageUrl(page: Page): Observable<String> {
        return client.newCall(imageUrlRequest(page))
            .asObservableSuccess()
            .map { imageUrlParse(it) }
    }

    open suspend fun getImageUrl(page: Page): String = withContext(Dispatchers.IO) {
        fetchImageUrl(page).toBlocking().first()
    }

    open suspend fun fetchRelatedMangaList(manga: SManga): List<SManga> = emptyList()

    open suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        checkDetails: Boolean = true,
        checkChapters: Boolean = true,
    ): SMangaUpdate = SMangaUpdate(manga, chapters)

    open fun getMangaUrl(manga: SManga): String = baseUrl + manga.url
    open fun getChapterUrl(chapter: SChapter): String = baseUrl + chapter.url
    open fun imageRequest(page: Page): Request = GET(page.imageUrl ?: page.url, headers)

    protected open fun popularMangaRequest(page: Int): Request = throw UnsupportedOperationException("${this::class.java.simpleName}: popularMangaRequest not implemented")
    protected open fun popularMangaParse(response: Response): MangasPage = throw UnsupportedOperationException("${this::class.java.simpleName}: popularMangaParse not implemented")
    protected open fun searchMangaRequest(page: Int, query: String, filters: FilterList): Request = throw UnsupportedOperationException("${this::class.java.simpleName}: searchMangaRequest not implemented")
    protected open fun searchMangaParse(response: Response): MangasPage = throw UnsupportedOperationException("${this::class.java.simpleName}: searchMangaParse not implemented")
    protected open fun latestUpdatesRequest(page: Int): Request = throw UnsupportedOperationException("${this::class.java.simpleName}: latestUpdatesRequest not implemented")
    protected open fun latestUpdatesParse(response: Response): MangasPage = throw UnsupportedOperationException("${this::class.java.simpleName}: latestUpdatesParse not implemented")
    protected open fun mangaDetailsRequest(manga: SManga): Request = GET(baseUrl + manga.url, headers)
    protected open fun mangaDetailsParse(response: Response): SManga = throw UnsupportedOperationException("${this::class.java.simpleName}: mangaDetailsParse not implemented")
    protected open fun chapterListRequest(manga: SManga): Request = GET(baseUrl + manga.url, headers)
    protected open fun chapterListParse(response: Response): List<SChapter> = throw UnsupportedOperationException("${this::class.java.simpleName}: chapterListParse not implemented")
    protected open fun pageListRequest(chapter: SChapter): Request = GET(baseUrl + chapter.url, headers)
    protected open fun pageListParse(response: Response): List<Page> = throw UnsupportedOperationException("${this::class.java.simpleName}: pageListParse not implemented")
    protected open fun imageUrlRequest(page: Page): Request = GET(page.url, headers)
    protected open fun imageUrlParse(response: Response): String = throw UnsupportedOperationException("${this::class.java.simpleName}: imageUrlParse not implemented")
}

abstract class ParsedHttpSource : HttpSource() {
    override fun popularMangaParse(response: Response): MangasPage {
        val doc = response.asJsoup()
        val mangas = doc.select(popularMangaSelector()).map { popularMangaFromElement(it) }
        val hasNext = popularMangaNextPageSelector()?.let { doc.select(it).first() != null } ?: false
        return MangasPage(mangas, hasNext)
    }

    override fun searchMangaParse(response: Response): MangasPage {
        val doc = response.asJsoup()
        val mangas = doc.select(searchMangaSelector()).map { searchMangaFromElement(it) }
        val hasNext = searchMangaNextPageSelector()?.let { doc.select(it).first() != null } ?: false
        return MangasPage(mangas, hasNext)
    }

    override fun latestUpdatesParse(response: Response): MangasPage {
        val doc = response.asJsoup()
        val mangas = doc.select(latestUpdatesSelector()).map { latestUpdatesFromElement(it) }
        val hasNext = latestUpdatesNextPageSelector()?.let { doc.select(it).first() != null } ?: false
        return MangasPage(mangas, hasNext)
    }

    override fun mangaDetailsParse(response: Response): SManga = mangaDetailsParse(response.asJsoup())
    override fun chapterListParse(response: Response): List<SChapter> =
        response.asJsoup().select(chapterListSelector()).map { chapterFromElement(it) }

    override fun pageListParse(response: Response): List<Page> = pageListParse(response.asJsoup())
    override fun imageUrlParse(response: Response): String = imageUrlParse(response.asJsoup())

    protected abstract fun popularMangaSelector(): String
    protected abstract fun popularMangaFromElement(element: Element): SManga
    protected abstract fun popularMangaNextPageSelector(): String?
    protected abstract fun searchMangaSelector(): String
    protected abstract fun searchMangaFromElement(element: Element): SManga
    protected abstract fun searchMangaNextPageSelector(): String?
    protected abstract fun latestUpdatesSelector(): String
    protected abstract fun latestUpdatesFromElement(element: Element): SManga
    protected abstract fun latestUpdatesNextPageSelector(): String?
    protected abstract fun mangaDetailsParse(document: Document): SManga
    protected abstract fun chapterListSelector(): String
    protected abstract fun chapterFromElement(element: Element): SChapter
    protected abstract fun pageListParse(document: Document): List<Page>
    protected abstract fun imageUrlParse(document: Document): String

    protected fun Response.asJsoup(): Document =
        Jsoup.parse(body?.string().orEmpty(), request.url.toString())
}
