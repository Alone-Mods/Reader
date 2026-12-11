package com.readerv1.app.core.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.readerv1.app.core.local.ImportedSeries
import com.readerv1.app.core.source.SourceChapter
import com.readerv1.app.core.source.SourceManga

class ReaderDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION,
) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE series (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                source_type TEXT NOT NULL,
                source_uri TEXT NOT NULL UNIQUE,
                cover_uri TEXT,
                description TEXT NOT NULL DEFAULT '',
                author TEXT NOT NULL DEFAULT '',
                status TEXT NOT NULL DEFAULT '',
                rating TEXT NOT NULL DEFAULT '',
                genres TEXT NOT NULL DEFAULT '',
                memo_json TEXT NOT NULL DEFAULT '',
                category TEXT NOT NULL DEFAULT 'Reading',
                reader_mode TEXT NOT NULL DEFAULT 'WEBTOON',
                webtoon_padding_dp INTEGER NOT NULL DEFAULT 0,
                webtoon_gap_dp INTEGER NOT NULL DEFAULT 0,
                brightness_dimmer REAL NOT NULL DEFAULT 0.0,
                color_filter TEXT NOT NULL DEFAULT 'NONE',
                keep_screen_on INTEGER NOT NULL DEFAULT 1,
                added_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE chapters (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                series_id INTEGER NOT NULL REFERENCES series(id) ON DELETE CASCADE,
                title TEXT NOT NULL,
                chapter_number REAL NOT NULL,
                source_uri TEXT NOT NULL,
                is_zip_archive INTEGER NOT NULL,
                page_entries TEXT NOT NULL,
                last_read_page INTEGER NOT NULL DEFAULT 0,
                is_read INTEGER NOT NULL DEFAULT 0,
                is_bookmarked INTEGER NOT NULL DEFAULT 0,
                memo_json TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                series_id INTEGER NOT NULL REFERENCES series(id) ON DELETE CASCADE,
                chapter_id INTEGER NOT NULL REFERENCES chapters(id) ON DELETE CASCADE,
                read_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        createBookmarksTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createBookmarksTable(db)
        }
        if (oldVersion < 3) {
            runCatching { db.execSQL("ALTER TABLE series ADD COLUMN description TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE series ADD COLUMN author TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE series ADD COLUMN status TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE series ADD COLUMN rating TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE series ADD COLUMN genres TEXT NOT NULL DEFAULT ''") }
            // Clean up legacy "Last Read 2024-..." suffixes in saved chapter titles
            db.rawQuery("SELECT id, title FROM chapters WHERE title LIKE '%Last Read%'", null).use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val cleaned = cleanChapterTitle(c.getString(1))
                    val cv = ContentValues().apply { put("title", cleaned) }
                    db.update("chapters", cv, "id = ?", arrayOf(id.toString()))
                }
            }
        }
        if (oldVersion < 4) {
            runCatching { db.execSQL("ALTER TABLE series ADD COLUMN memo_json TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE chapters ADD COLUMN memo_json TEXT NOT NULL DEFAULT ''") }
        }
    }

    private fun cleanChapterTitle(raw: String): String {
        return raw
            .replace(Regex("""\s*Last\s*Read.*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\d{4}-\d{2}-\d{2}T\S*"""), "")
            .trim()
    }

    private fun createBookmarksTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS bookmarks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                series_id INTEGER NOT NULL REFERENCES series(id) ON DELETE CASCADE,
                chapter_id INTEGER NOT NULL REFERENCES chapters(id) ON DELETE CASCADE,
                page_index INTEGER NOT NULL DEFAULT -1,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    fun upsertImportedSeries(imported: ImportedSeries): Long {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val existingId = findSeriesIdBySourceUri(db, imported.sourceUri)
            val seriesId = if (existingId != null) {
                existingId
            } else {
                val values = ContentValues().apply {
                    put("title", imported.title)
                    put("source_type", "LOCAL")
                    put("source_uri", imported.sourceUri)
                    put("cover_uri", imported.coverUri)
                    put("category", "Reading")
                    put("added_at", System.currentTimeMillis())
                }
                db.insertOrThrow("series", null, values)
            }

            if (existingId == null) {
                for (ch in imported.chapters) {
                    val chValues = ContentValues().apply {
                        put("series_id", seriesId)
                        put("title", ch.title)
                        put("chapter_number", ch.chapterNumber)
                        put("source_uri", ch.sourceUri)
                        put("is_zip_archive", if (ch.isZipArchive) 1 else 0)
                        put("page_entries", ch.pageEntries.joinToString(ENTRY_SEPARATOR))
                    }
                    db.insertOrThrow("chapters", null, chValues)
                }
            }

            db.setTransactionSuccessful()
            return seriesId
        } finally {
            db.endTransaction()
        }
    }

    fun upsertOnlineSeries(manga: SourceManga, chapters: List<SourceChapter>): Long {
        val sourceKey = "online://${manga.sourceId}/${manga.id}"
        val db = writableDatabase
        db.beginTransaction()
        try {
            val existingId = findSeriesIdBySourceUri(db, sourceKey)
            val seriesId = if (existingId != null) {
                val metaValues = ContentValues().apply {
                    if (manga.description.isNotBlank()) put("description", manga.description)
                    if (manga.author.isNotBlank()) put("author", manga.author)
                    if (manga.status.isNotBlank()) put("status", manga.status)
                    if (manga.rating.isNotBlank()) put("rating", manga.rating)
                    if (manga.genres.isNotEmpty()) put("genres", manga.genres.joinToString(", "))
                    if (!manga.memoJson.isNullOrBlank()) put("memo_json", manga.memoJson)
                }
                if (metaValues.size() > 0) {
                    db.update("series", metaValues, "id = ?", arrayOf(existingId.toString()))
                }
                existingId
            } else {
                val values = ContentValues().apply {
                    put("title", manga.title)
                    put("source_type", manga.sourceName.uppercase())
                    put("source_uri", sourceKey)
                    put("cover_uri", manga.coverUrl)
                    put("description", manga.description)
                    put("author", manga.author)
                    put("status", manga.status)
                    put("rating", manga.rating)
                    put("genres", manga.genres.joinToString(", "))
                    put("memo_json", manga.memoJson.orEmpty())
                    put("category", "Reading")
                    put("added_at", System.currentTimeMillis())
                }
                db.insertOrThrow("series", null, values)
            }

            if (existingId == null) {
                for (ch in chapters) {
                    val chValues = ContentValues().apply {
                        put("series_id", seriesId)
                        put("title", ch.title)
                        put("chapter_number", ch.chapterNumber)
                        put("source_uri", "online://${manga.sourceId}/chapter/${ch.id}")
                        put("is_zip_archive", 0)
                        put("page_entries", "")
                        put("memo_json", ch.memoJson.orEmpty())
                    }
                    db.insertOrThrow("chapters", null, chValues)
                }
            }
            db.setTransactionSuccessful()
            return seriesId
        } finally {
            db.endTransaction()
        }
    }

    private fun findSeriesIdBySourceUri(db: SQLiteDatabase, sourceUri: String): Long? {
        db.rawQuery(
            "SELECT id FROM series WHERE source_uri = ? LIMIT 1",
            arrayOf(sourceUri),
        ).use { c ->
            return if (c.moveToFirst()) c.getLong(0) else null
        }
    }

    fun getAllSeries(): List<SeriesRecord> {
        val result = mutableListOf<SeriesRecord>()
        readableDatabase.rawQuery(
            """
            SELECT id, title, source_type, source_uri, cover_uri,
                   description, author, status, rating, genres, memo_json, category,
                   reader_mode, webtoon_padding_dp, webtoon_gap_dp,
                   brightness_dimmer, color_filter, keep_screen_on, added_at
            FROM series
            ORDER BY added_at DESC
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                result += SeriesRecord(
                    id = c.getLong(0),
                    title = c.getString(1),
                    sourceType = c.getString(2),
                    sourceUri = c.getString(3),
                    coverUri = c.getString(4),
                    description = c.getString(5),
                    author = c.getString(6),
                    status = c.getString(7),
                    rating = c.getString(8),
                    genres = c.getString(9),
                    memoJson = c.getString(10),
                    category = c.getString(11),
                    readerMode = runCatching { ReaderMode.valueOf(c.getString(12)) }
                        .getOrDefault(ReaderMode.WEBTOON),
                    webtoonPaddingDp = c.getInt(13),
                    webtoonGapDp = c.getInt(14),
                    brightnessDimmer = c.getFloat(15),
                    colorFilter = runCatching { ColorFilterMode.valueOf(c.getString(16)) }
                        .getOrDefault(ColorFilterMode.NONE),
                    keepScreenOn = c.getInt(17) == 1,
                    addedAt = c.getLong(18),
                )
            }
        }
        return result
    }

    fun getChaptersForSeries(seriesId: Long): List<ChapterRecord> {
        val result = mutableListOf<ChapterRecord>()
        readableDatabase.rawQuery(
            """
            SELECT id, series_id, title, chapter_number, source_uri,
                   is_zip_archive, page_entries, last_read_page, is_read, is_bookmarked, memo_json
            FROM chapters
            WHERE series_id = ?
            ORDER BY chapter_number ASC
            """.trimIndent(),
            arrayOf(seriesId.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                val rawEntries = c.getString(6).orEmpty()
                val entries = if (rawEntries.isBlank()) emptyList() else rawEntries.split(ENTRY_SEPARATOR)
                result += ChapterRecord(
                    id = c.getLong(0),
                    seriesId = c.getLong(1),
                    title = c.getString(2),
                    chapterNumber = c.getFloat(3),
                    sourceUri = c.getString(4),
                    isZipArchive = c.getInt(5) == 1,
                    pageEntries = entries,
                    lastReadPage = c.getInt(7),
                    isRead = c.getInt(8) == 1,
                    isBookmarked = c.getInt(9) == 1,
                    memoJson = c.getString(10),
                )
            }
        }
        return result
    }

    fun updateSeriesReaderSettings(series: SeriesRecord) {
        val values = ContentValues().apply {
            put("category", series.category)
            put("reader_mode", series.readerMode.name)
            put("webtoon_padding_dp", series.webtoonPaddingDp)
            put("webtoon_gap_dp", series.webtoonGapDp)
            put("brightness_dimmer", series.brightnessDimmer)
            put("color_filter", series.colorFilter.name)
            put("keep_screen_on", if (series.keepScreenOn) 1 else 0)
        }
        writableDatabase.update("series", values, "id = ?", arrayOf(series.id.toString()))
    }

    fun updateChapterProgress(
        seriesId: Long,
        chapterId: Long,
        chapterNumber: Float,
        pageIndex: Int,
        isRead: Boolean,
        recordHistory: Boolean,
    ) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put("last_read_page", pageIndex)
                put("is_read", if (isRead) 1 else 0)
            }
            db.update("chapters", values, "id = ?", arrayOf(chapterId.toString()))

            // Automatically mark all previous chapters as read when reading from anywhere
            val prevValues = ContentValues().apply { put("is_read", 1) }
            db.update(
                "chapters",
                prevValues,
                "series_id = ? AND chapter_number < ?",
                arrayOf(seriesId.toString(), chapterNumber.toString()),
            )

            if (recordHistory) {
                db.delete("history", "series_id = ?", arrayOf(seriesId.toString()))
                val historyValues = ContentValues().apply {
                    put("series_id", seriesId)
                    put("chapter_id", chapterId)
                    put("read_at", System.currentTimeMillis())
                }
                db.insert("history", null, historyValues)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun toggleChapterBookmark(chapterId: Long, bookmarked: Boolean) {
        val values = ContentValues().apply {
            put("is_bookmarked", if (bookmarked) 1 else 0)
        }
        writableDatabase.update("chapters", values, "id = ?", arrayOf(chapterId.toString()))
        if (!bookmarked) {
            writableDatabase.delete(
                "bookmarks",
                "chapter_id = ? AND page_index = -1",
                arrayOf(chapterId.toString()),
            )
        }
    }

    fun getHistory(): List<HistoryEntry> {
        val result = mutableListOf<HistoryEntry>()
        readableDatabase.rawQuery(
            """
            SELECT h.id, s.id, s.title, s.cover_uri, c.id, c.title, h.read_at
            FROM history h
            INNER JOIN series s ON s.id = h.series_id
            INNER JOIN chapters c ON c.id = h.chapter_id
            ORDER BY h.read_at DESC
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                result += HistoryEntry(
                    id = c.getLong(0),
                    seriesId = c.getLong(1),
                    seriesTitle = c.getString(2),
                    coverUri = c.getString(3),
                    chapterId = c.getLong(4),
                    chapterTitle = c.getString(5),
                    readAt = c.getLong(6),
                )
            }
        }
        return result
    }

    fun getSeriesProgressMap(): Map<Long, Float> {
        val result = mutableMapOf<Long, Float>()
        readableDatabase.rawQuery(
            """
            SELECT series_id,
                   COUNT(*) AS total,
                   SUM(CASE WHEN is_read = 1 THEN 1 ELSE 0 END) AS read_count
            FROM chapters
            GROUP BY series_id
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val seriesId = c.getLong(0)
                val total = c.getInt(1)
                val readCount = c.getInt(2)
                result[seriesId] = if (total > 0) (readCount.toFloat() / total.toFloat()) else 0f
            }
        }
        return result
    }

    fun addBookmark(seriesId: Long, chapterId: Long, pageIndex: Int?) {
        val pageVal = pageIndex ?: -1
        val db = writableDatabase
        db.delete(
            "bookmarks",
            "series_id = ? AND chapter_id = ? AND page_index = ?",
            arrayOf(seriesId.toString(), chapterId.toString(), pageVal.toString()),
        )
        val values = ContentValues().apply {
            put("series_id", seriesId)
            put("chapter_id", chapterId)
            put("page_index", pageVal)
            put("created_at", System.currentTimeMillis())
        }
        db.insert("bookmarks", null, values)
        if (pageIndex == null) {
            toggleChapterBookmark(chapterId, true)
        }
    }

    fun removeBookmark(bookmarkId: Long) {
        writableDatabase.delete("bookmarks", "id = ?", arrayOf(bookmarkId.toString()))
    }

    fun getBookmarks(): List<BookmarkEntry> {
        val result = mutableListOf<BookmarkEntry>()
        readableDatabase.rawQuery(
            """
            SELECT b.id, s.id, s.title, s.cover_uri, c.id, c.title, b.page_index, b.created_at
            FROM bookmarks b
            INNER JOIN series s ON s.id = b.series_id
            INNER JOIN chapters c ON c.id = b.chapter_id
            ORDER BY b.created_at DESC
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val rawPage = c.getInt(6)
                result += BookmarkEntry(
                    id = c.getLong(0),
                    seriesId = c.getLong(1),
                    seriesTitle = c.getString(2),
                    coverUri = c.getString(3),
                    chapterId = c.getLong(4),
                    chapterTitle = c.getString(5),
                    pageIndex = if (rawPage >= 0) rawPage else null,
                    createdAt = c.getLong(7),
                )
            }
        }
        return result
    }

    fun appendNewChapters(seriesId: Long, sourceId: String, newChapters: List<SourceChapter>): Long? {
        val db = writableDatabase
        var lastInsertedId: Long? = null
        db.beginTransaction()
        try {
            for (ch in newChapters) {
                val chValues = ContentValues().apply {
                    put("series_id", seriesId)
                    put("title", ch.title)
                    put("chapter_number", ch.chapterNumber)
                    put("source_uri", "online://$sourceId/chapter/${ch.id}")
                    put("is_zip_archive", 0)
                    put("page_entries", "")
                    put("memo_json", ch.memoJson.orEmpty())
                }
                lastInsertedId = db.insertOrThrow("chapters", null, chValues)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return lastInsertedId
    }

    fun deleteSeries(seriesId: Long) {
        writableDatabase.delete("series", "id = ?", arrayOf(seriesId.toString()))
    }

    companion object {
        private const val DB_NAME = "readerv1.db"
        private const val DB_VERSION = 4
        private const val ENTRY_SEPARATOR = "\n"
    }
}
