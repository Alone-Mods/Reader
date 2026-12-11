package com.readerv1.app.core.source

import com.readerv1.app.core.designsystem.ImageQuality

data class SourceManga(
    val sourceId: String,
    val sourceName: String,
    val id: String,
    val title: String,
    val coverUrl: String?,
    val description: String = "",
    val author: String = "",
    val status: String = "",
    val rating: String = "",
    val genres: List<String> = emptyList(),
    val contentRating: String = "",
    val referer: String? = null,
    val memoJson: String? = null,
)

data class SourceChapter(
    val id: String,
    val title: String,
    val chapterNumber: Float,
    val volume: String? = null,
    val scanlator: String? = null,
    val memoJson: String? = null,
)

interface MangaSource {
    val id: String
    val name: String
    val lang: String
    val isBuiltIn: Boolean

    suspend fun popular(page: Int = 1): List<SourceManga>
    suspend fun search(query: String, page: Int = 1): List<SourceManga>
    suspend fun getDetails(manga: SourceManga): SourceManga = manga
    suspend fun getChapters(mangaId: String): List<SourceChapter>
    suspend fun getChapters(mangaId: String, memoJson: String?): List<SourceChapter> = getChapters(mangaId)
    suspend fun getPages(chapterId: String): List<String>
    suspend fun getPages(chapterId: String, quality: ImageQuality): List<String> = getPages(chapterId)
    suspend fun getPages(chapterId: String, quality: ImageQuality, memoJson: String?): List<String> =
        getPages(chapterId, quality)
}
