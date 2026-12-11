package com.readerv1.app.core.source

import android.content.Context
import com.readerv1.app.core.source.mihon.MihonExtensionLoader
import com.readerv1.app.core.source.mihon.MihonRemoteExtension
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

data class SourceSearchGroup(
    val source: MangaSource,
    val results: List<SourceManga>,
    val error: String? = null,
)

class SourceManager(private val context: Context) {
    private val repoManager = ExtensionRepositoryManager(context)
    private val builtInSources: List<MangaSource> = listOf(
        MangaDexSource(),
        WeebCentralSource(),
        MangaPillSource(),
    )

    fun getAllSources(): List<MangaSource> {
        val custom = repoManager.getInstalledSpecs().mapNotNull { spec ->
            runCatching { DeclarativeJsonSource(spec) }.getOrNull()
        }
        val mihon = MihonExtensionLoader.loadInstalledExtensions(context)
        return builtInSources + custom + mihon
    }

    fun getMihonCatalog(): List<MihonRemoteExtension> = repoManager.getMihonRemoteExtensions()

    fun getSourceById(sourceId: String): MangaSource? {
        return getAllSources().firstOrNull { it.id == sourceId }
    }

    fun getRepoUrls(): List<String> = repoManager.getRepoUrls()

    suspend fun addRepoUrl(url: String): Result<Int> = repoManager.addAndSyncRepo(url)

    fun removeRepoUrl(url: String) = repoManager.removeRepo(url)

    /**
     * Concurrent global search across all enabled sources.
     */
    suspend fun globalSearch(query: String, page: Int = 1): List<SourceSearchGroup> = coroutineScope {
        val sources = getAllSources()
        sources.map { source ->
            async {
                try {
                    val items = if (query.isBlank()) source.popular(page) else source.search(query, page)
                    SourceSearchGroup(source = source, results = items)
                } catch (t: Throwable) {
                    SourceSearchGroup(
                        source = source,
                        results = emptyList(),
                        error = t.message ?: t::class.java.simpleName,
                    )
                }
            }
        }.awaitAll()
    }
}
