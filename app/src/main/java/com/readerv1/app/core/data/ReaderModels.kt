package com.readerv1.app.core.data

enum class ReaderMode(val label: String) {
    WEBTOON("Webtoon Strip"),
    PAGED_LTR("Paged (LTR)"),
    PAGED_RTL("Paged (RTL / Manga)"),
}

enum class ColorFilterMode(val label: String) {
    NONE("Original"),
    GRAYSCALE("Grayscale"),
    SEPIA("Warm Paper"),
    INVERT("Invert"),
}

data class SeriesRecord(
    val id: Long = 0L,
    val title: String,
    val sourceType: String,
    val sourceUri: String,
    val coverUri: String?,
    val description: String = "",
    val author: String = "",
    val status: String = "",
    val rating: String = "",
    val genres: String = "",
    val memoJson: String = "",
    val category: String = "Reading",
    val readerMode: ReaderMode = ReaderMode.WEBTOON,
    val webtoonPaddingDp: Int = 0,
    val webtoonGapDp: Int = 0,
    val brightnessDimmer: Float = 0f,
    val colorFilter: ColorFilterMode = ColorFilterMode.NONE,
    val keepScreenOn: Boolean = true,
    val addedAt: Long = System.currentTimeMillis(),
)

data class ChapterRecord(
    val id: Long = 0L,
    val seriesId: Long,
    val title: String,
    val chapterNumber: Float,
    val sourceUri: String,
    val isZipArchive: Boolean,
    val pageEntries: List<String>,
    val lastReadPage: Int = 0,
    val isRead: Boolean = false,
    val isBookmarked: Boolean = false,
    val memoJson: String = "",
)

data class HistoryEntry(
    val id: Long,
    val seriesId: Long,
    val seriesTitle: String,
    val coverUri: String?,
    val chapterId: Long,
    val chapterTitle: String,
    val readAt: Long,
)

data class BookmarkEntry(
    val id: Long,
    val seriesId: Long,
    val seriesTitle: String,
    val coverUri: String?,
    val chapterId: Long,
    val chapterTitle: String,
    val pageIndex: Int?, // null = whole chapter bookmark, >=0 = specific page bookmark
    val createdAt: Long,
)

data class ChapterUpdateAlert(
    val seriesId: Long,
    val seriesTitle: String,
    val coverUri: String?,
    val sourceName: String,
    val newChapterCount: Int,
    val latestChapterTitle: String,
    val latestChapterId: Long?,
)
