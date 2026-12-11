package com.readerv1.app.core.data

import android.content.Context
import android.net.Uri
import com.readerv1.app.core.local.LocalArchiveParser
import com.readerv1.app.core.source.SourceChapter
import com.readerv1.app.core.source.SourceManager
import com.readerv1.app.core.source.SourceManga
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class ReaderRepository(private val context: Context) {
    private val db = ReaderDatabase(context)

    private val _seriesList = MutableStateFlow<List<SeriesRecord>>(emptyList())
    val seriesList: StateFlow<List<SeriesRecord>> = _seriesList.asStateFlow()

    private val _history = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    private val _seriesProgress = MutableStateFlow<Map<Long, Float>>(emptyMap())
    val seriesProgress: StateFlow<Map<Long, Float>> = _seriesProgress.asStateFlow()

    private val _bookmarks = MutableStateFlow<List<BookmarkEntry>>(emptyList())
    val bookmarks: StateFlow<List<BookmarkEntry>> = _bookmarks.asStateFlow()

    private val _updates = MutableStateFlow<List<ChapterUpdateAlert>>(emptyList())
    val updates: StateFlow<List<ChapterUpdateAlert>> = _updates.asStateFlow()

    private val _fourthWallEnabled = MutableStateFlow(false)
    val fourthWallEnabled: StateFlow<Boolean> = _fourthWallEnabled.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _seriesList.value = db.getAllSeries()
        _seriesProgress.value = db.getSeriesProgressMap()
        _history.value = db.getHistory()
        _bookmarks.value = db.getBookmarks()
    }

    fun setFourthWallEnabled(enabled: Boolean) {
        _fourthWallEnabled.value = enabled
    }

    suspend fun importCbz(uri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val imported = LocalArchiveParser.parseCbzFile(context, uri)
            require(imported.chapters.firstOrNull()?.pageEntries?.isNotEmpty() == true) {
                "No readable image pages found in archive."
            }
            val id = db.upsertImportedSeries(imported)
            refresh()
            id
        }
    }

    suspend fun importFolder(treeUri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val imported = LocalArchiveParser.parseFolderTree(context, treeUri)
                ?: error("No chapters or image pages found in selected folder.")
            val id = db.upsertImportedSeries(imported)
            refresh()
            id
        }
    }

    suspend fun saveOnlineSeries(manga: SourceManga, chapters: List<SourceChapter>): Long =
        withContext(Dispatchers.IO) {
            val id = db.upsertOnlineSeries(manga, chapters)
            refresh()
            id
        }

    suspend fun getChapters(seriesId: Long): List<ChapterRecord> = withContext(Dispatchers.IO) {
        db.getChaptersForSeries(seriesId)
    }

    suspend fun updateSeriesSettings(series: SeriesRecord) = withContext(Dispatchers.IO) {
        db.updateSeriesReaderSettings(series)
        refresh()
    }

    suspend fun saveChapterProgress(
        seriesId: Long,
        chapterId: Long,
        chapterNumber: Float,
        pageIndex: Int,
        isRead: Boolean,
    ) = withContext(Dispatchers.IO) {
        db.updateChapterProgress(
            seriesId = seriesId,
            chapterId = chapterId,
            chapterNumber = chapterNumber,
            pageIndex = pageIndex,
            isRead = isRead,
            recordHistory = !_fourthWallEnabled.value,
        )
        _seriesProgress.value = db.getSeriesProgressMap()
        _history.value = db.getHistory()
    }

    suspend fun toggleChapterBookmark(chapterId: Long, bookmarked: Boolean) = withContext(Dispatchers.IO) {
        db.toggleChapterBookmark(chapterId, bookmarked)
    }

    suspend fun addBookmark(seriesId: Long, chapterId: Long, pageIndex: Int?) = withContext(Dispatchers.IO) {
        db.addBookmark(seriesId, chapterId, pageIndex)
        _bookmarks.value = db.getBookmarks()
    }

    suspend fun removeBookmark(bookmarkId: Long) = withContext(Dispatchers.IO) {
        db.removeBookmark(bookmarkId)
        _bookmarks.value = db.getBookmarks()
    }

    /**
     * Checks saved online series (especially WeebCentral) for newly published chapters.
     */
    suspend fun checkForUpdates(sourceManager: SourceManager): List<ChapterUpdateAlert> =
        withContext(Dispatchers.IO) {
            val allSeries = db.getAllSeries().filter { it.sourceUri.startsWith("online://") }
            val alerts = mutableListOf<ChapterUpdateAlert>()
            for (series in allSeries) {
                val rest = series.sourceUri.removePrefix("online://")
                val sourceId = rest.substringBefore('/')
                val mangaId = rest.substringAfter('/', "")
                val source = sourceManager.getSourceById(sourceId) ?: continue
                if (mangaId.isBlank()) continue

                val remoteChapters = runCatching {
                    source.getChapters(mangaId, series.memoJson.takeIf { it.isNotBlank() })
                }.getOrNull() ?: continue
                val existingUris = db.getChaptersForSeries(series.id).map { it.sourceUri }.toSet()
                val newOnes = remoteChapters.filter { ch ->
                    "online://$sourceId/chapter/${ch.id}" !in existingUris
                }
                if (newOnes.isNotEmpty()) {
                    val latestId = db.appendNewChapters(series.id, sourceId, newOnes)
                    alerts += ChapterUpdateAlert(
                        seriesId = series.id,
                        seriesTitle = series.title,
                        coverUri = series.coverUri,
                        sourceName = source.name,
                        newChapterCount = newOnes.size,
                        latestChapterTitle = newOnes.last().title,
                        latestChapterId = latestId,
                    )
                }
            }
            if (alerts.isNotEmpty()) {
                _updates.value = alerts
                _seriesProgress.value = db.getSeriesProgressMap()
            }
            alerts
        }

    suspend fun deleteSeries(seriesId: Long) = withContext(Dispatchers.IO) {
        db.deleteSeries(seriesId)
        refresh()
    }
}
