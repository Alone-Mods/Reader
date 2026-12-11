package com.readerv1.app.core.source.mihon

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.readerv1.app.core.designsystem.ImageQuality
import com.readerv1.app.core.network.SecureHttpClient
import com.readerv1.app.core.source.MangaSource
import com.readerv1.app.core.source.SourceChapter
import com.readerv1.app.core.source.SourceManga
import dalvik.system.PathClassLoader
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceFactory
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class MihonSourceAdapter(
    private val delegate: CatalogueSource,
) : MangaSource {
    override val id: String = "mihon_${delegate.id}"
    override val name: String = delegate.name
    override val lang: String = delegate.lang
    override val isBuiltIn: Boolean = false

    private val mangaCache = ConcurrentHashMap<String, SManga>()
    private val chapterCache = ConcurrentHashMap<String, SChapter>()
    private val fetchedChaptersCache = ConcurrentHashMap<String, List<SourceChapter>>()
    private val updateMutex = Mutex()

    private val sourceReferer: String? by lazy {
        val httpSource = delegate as? HttpSource
        httpSource?.headers?.get("Referer")
            ?: httpSource?.baseUrl?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                ?.let { "${it.trimEnd('/')}/" }
    }

    private val usesUnifiedUpdate: Boolean by lazy {
        if (delegate !is HttpSource) return@lazy false
        var cls: Class<*>? = delegate::class.java
        while (cls != null && cls != HttpSource::class.java && cls != Any::class.java) {
            if (cls.declaredMethods.any { it.name == "getMangaUpdate" }) {
                return@lazy true
            }
            cls = cls.superclass
        }
        false
    }

    init {
        (delegate as? HttpSource)?.let { http ->
            http.baseUrl.toHttpUrlOrNull()?.host?.let { host ->
                runCatching { SecureHttpClient.registerHostHeaders(host, http.headers) }
            }
        }
    }

    override suspend fun popular(page: Int): List<SourceManga> = withContext(Dispatchers.IO) {
        val result = try {
            delegate.getPopularManga(page)
        } catch (_: UnsupportedOperationException) {
            delegate.getLatestUpdates(page)
        }
        result.mangas.map { sm ->
            mangaCache[sm.url] = sm
            sm.toSourceManga()
        }
    }

    override suspend fun search(query: String, page: Int): List<SourceManga> = withContext(Dispatchers.IO) {
        val result = delegate.getSearchManga(page, query, FilterList())
        result.mangas.map { sm ->
            mangaCache[sm.url] = sm
            sm.toSourceManga()
        }
    }

    override suspend fun getDetails(manga: SourceManga): SourceManga = withContext(Dispatchers.IO) {
        val smanga = mangaCache[manga.id] ?: SManga.create().apply {
            url = manga.id
            title = manga.title
            thumbnail_url = manga.coverUrl
            memo = parseMemo(manga.memoJson)
        }

        val details = if (usesUnifiedUpdate) {
            val httpSource = delegate as HttpSource
            val update = updateMutex.withLock {
                httpSource.getMangaUpdate(
                    manga = smanga,
                    chapters = emptyList(),
                    checkDetails = true,
                    checkChapters = true,
                )
            }
            fetchedChaptersCache[manga.id] = mapChapters(update.chapters)
            update.manga
        } else {
            runCatching { delegate.getMangaDetails(smanga) }.getOrNull() ?: return@withContext manga
        }

        mangaCache[manga.id] = details
        val statusText = when (details.status) {
            SManga.ONGOING -> "Ongoing"
            SManga.COMPLETED -> "Completed"
            SManga.PUBLISHING_FINISHED -> "Finished"
            SManga.CANCELLED -> "Cancelled"
            SManga.ON_HIATUS -> "On Hiatus"
            else -> manga.status
        }
        val resolvedCover = normalizeUrl(details.thumbnail_url)
            ?.also { SecureHttpClient.registerImageReferer(it, sourceReferer) }
            ?: manga.coverUrl
        manga.copy(
            title = details.title.ifBlank { manga.title },
            description = details.description.orEmpty().ifBlank { manga.description },
            author = details.author.orEmpty().ifBlank { manga.author },
            status = statusText,
            coverUrl = resolvedCover,
            genres = details.genre?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: manga.genres,
            memoJson = details.memo?.toString() ?: manga.memoJson,
        )
    }

    override suspend fun getChapters(mangaId: String): List<SourceChapter> =
        getChapters(mangaId, memoJson = null)

    override suspend fun getChapters(mangaId: String, memoJson: String?): List<SourceChapter> =
        withContext(Dispatchers.IO) {
            fetchedChaptersCache.remove(mangaId)?.let { return@withContext it }

            val smanga = mangaCache[mangaId] ?: SManga.create().apply {
                url = mangaId
                memo = parseMemo(memoJson)
            }

            if (usesUnifiedUpdate) {
                val httpSource = delegate as HttpSource
                val update = updateMutex.withLock {
                    httpSource.getMangaUpdate(
                        manga = smanga,
                        chapters = emptyList(),
                        checkDetails = false,
                        checkChapters = true,
                    )
                }
                mangaCache[mangaId] = update.manga
                return@withContext mapChapters(update.chapters)
            }

            mapChapters(delegate.getChapterList(smanga))
        }

    override suspend fun getPages(chapterId: String): List<String> =
        getPages(chapterId, ImageQuality.MAX, memoJson = null)

    override suspend fun getPages(chapterId: String, quality: ImageQuality): List<String> =
        getPages(chapterId, quality, memoJson = null)

    override suspend fun getPages(
        chapterId: String,
        quality: ImageQuality,
        memoJson: String?,
    ): List<String> = withContext(Dispatchers.IO) {
        val chap = chapterCache[chapterId] ?: SChapter.create().apply {
            url = chapterId
            memo = parseMemo(memoJson)
        }
        val httpSource = delegate as? HttpSource
        val pages = delegate.getPageList(chap)
        val sem = Semaphore(4)
        coroutineScope {
            pages.map { page ->
                async {
                    sem.withPermit {
                        val resolved = page.imageUrl ?: runCatching {
                            httpSource?.getImageUrl(page)
                        }.getOrNull()
                        val normalized = normalizeUrl(resolved)
                        if (normalized != null) {
                            if (page.imageUrl == null) page.imageUrl = normalized
                            runCatching {
                                val req = httpSource?.imageRequest(page)
                                val reqHost = (req?.url?.host ?: normalized.toHttpUrlOrNull()?.host)
                                if (req != null && reqHost != null) {
                                    SecureHttpClient.registerHostHeaders(reqHost, req.headers)
                                }
                            }
                            SecureHttpClient.registerImageReferer(normalized, sourceReferer)
                        }
                        normalized
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }

    private fun mapChapters(chapters: List<SChapter>): List<SourceChapter> {
        return chapters.mapIndexed { idx, ch ->
            chapterCache[ch.url] = ch
            SourceChapter(
                id = ch.url,
                title = ch.name,
                chapterNumber = if (ch.chapter_number >= 0f) ch.chapter_number else (chapters.size - idx).toFloat(),
                scanlator = ch.scanlator,
                memoJson = ch.memo?.toString(),
            )
        }.reversed()
    }

    private fun parseMemo(raw: String?): JsonObject? {
        if (raw.isNullOrBlank()) return null
        return runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull()
    }

    private fun normalizeUrl(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return when {
            trimmed.startsWith("//") -> "https:$trimmed"
            else -> trimmed
        }
    }

    private fun SManga.toSourceManga(): SourceManga {
        val normalizedCover = normalizeUrl(thumbnail_url)
        SecureHttpClient.registerImageReferer(normalizedCover, sourceReferer)
        return SourceManga(
            sourceId = id,
            sourceName = name,
            id = url,
            title = title,
            coverUrl = normalizedCover,
            description = description.orEmpty(),
            referer = sourceReferer,
            memoJson = memo?.toString(),
        )
    }
}

object MihonExtensionLoader {
    private const val METADATA_SOURCE_CLASS = "tachiyomi.extension.class"

    private fun extensionsDir(context: Context): File =
        File(context.filesDir, "extensions").apply { mkdirs() }

    private fun apkFileForPkg(context: Context, pkg: String): File {
        val safeName = pkg.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(extensionsDir(context), "$safeName.apk")
    }

    fun getInAppInstalledPackages(context: Context): Set<String> {
        return extensionsDir(context)
            .listFiles { f -> f.isFile && f.name.endsWith(".apk") }
            ?.map { it.name.removeSuffix(".apk") }
            ?.toSet()
            ?: emptySet()
    }

    suspend fun installInApp(context: Context, ext: MihonRemoteExtension): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = SecureHttpClient.getBytes(ext.apkUrl)
                val targetFile = apkFileForPkg(context, ext.pkg)
                if (targetFile.exists()) {
                    targetFile.setWritable(true)
                }
                targetFile.writeBytes(bytes)
                // Android 14+ requires dynamically loaded dex/apk files to be read-only
                targetFile.setReadOnly()

                val loaded = loadSourcesFromApkFile(context, targetFile)
                require(loaded.isNotEmpty()) {
                    targetFile.setWritable(true)
                    targetFile.delete()
                    "Extension '${ext.name}' uses unsupported Tachiyomi internals."
                }
            }
        }

    fun uninstallInApp(context: Context, pkg: String) {
        val file = apkFileForPkg(context, pkg)
        if (file.exists()) {
            file.setWritable(true)
            file.delete()
        }
    }

    fun loadInstalledExtensions(context: Context): List<MangaSource> {
        val loaded = mutableListOf<MangaSource>()
        val files = extensionsDir(context)
            .listFiles { f -> f.isFile && f.name.endsWith(".apk") }
            .orEmpty()

        for (file in files) {
            runCatching {
                file.setReadOnly()
                loaded += loadSourcesFromApkFile(context, file)
            }
        }
        return loaded
    }

    private fun loadSourcesFromApkFile(context: Context, apkFile: File): List<MangaSource> {
        val pm = context.packageManager
        val flags = PackageManager.GET_META_DATA or PackageManager.GET_CONFIGURATIONS
        val pkgInfo: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        } ?: return emptyList()

        val appInfo = pkgInfo.applicationInfo ?: return emptyList()
        val sourceClassNames = appInfo.metaData?.getString(METADATA_SOURCE_CLASS) ?: return emptyList()

        val classLoader = PathClassLoader(apkFile.absolutePath, context.classLoader)
        val result = mutableListOf<MangaSource>()

        sourceClassNames.split(";")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { rawName ->
                val fullName = if (rawName.startsWith(".")) pkgInfo.packageName + rawName else rawName
                val clazz = Class.forName(fullName, true, classLoader)
                val instance = try {
                    clazz.getDeclaredConstructor().newInstance()
                } catch (e: Throwable) {
                    val root = e.cause ?: e
                    throw IllegalStateException("${root::class.java.simpleName}: ${root.message}", root)
                }
                when (instance) {
                    is SourceFactory -> {
                        instance.createSources().filterIsInstance<CatalogueSource>().forEach { src ->
                            result += MihonSourceAdapter(src)
                        }
                    }
                    is CatalogueSource -> result += MihonSourceAdapter(instance)
                    is Source -> Unit
                }
            }
        return result
    }
}
