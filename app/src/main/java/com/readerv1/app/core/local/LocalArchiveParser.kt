package com.readerv1.app.core.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import java.util.zip.ZipInputStream

data class ImportedChapter(
    val title: String,
    val chapterNumber: Float,
    val sourceUri: String,
    val isZipArchive: Boolean,
    val pageEntries: List<String>,
)

data class ImportedSeries(
    val title: String,
    val sourceUri: String,
    val coverUri: String?,
    val chapters: List<ImportedChapter>,
)

object LocalArchiveParser {
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "avif", "bmp")

    /**
     * Parses a single .cbz / .zip file selected via SAF into a 1-chapter series.
     */
    fun parseCbzFile(context: Context, uri: Uri): ImportedSeries {
        val displayName = queryDisplayName(context, uri)
            ?.substringBeforeLast('.')
            ?.ifBlank { "Local Archive" }
            ?: "Local Archive"

        val entries = listZipImageEntries(context, uri)
        val uriString = uri.toString()
        val coverRef = entries.firstOrNull()?.let { entry ->
            CbzPageRequest(archiveUri = uriString, entryName = entry).toKey()
        }

        return ImportedSeries(
            title = displayName,
            sourceUri = uriString,
            coverUri = coverRef,
            chapters = listOf(
                ImportedChapter(
                    title = displayName,
                    chapterNumber = 1f,
                    sourceUri = uriString,
                    isZipArchive = true,
                    pageEntries = entries,
                )
            ),
        )
    }

    /**
     * Parses a folder selected via SAF:
     * - If the folder contains .cbz files or subfolders of images, each becomes a chapter.
     * - If it directly contains images, the folder itself is imported as Chapter 1.
     */
    fun parseFolderTree(context: Context, treeUri: Uri): ImportedSeries? {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        val seriesTitle = root.name?.ifBlank { "Local Series" } ?: "Local Series"
        val children = root.listFiles().sortedWith(compareBy(naturalOrderComparator) { it.name.orEmpty() })

        val chapters = mutableListOf<ImportedChapter>()
        var chapterIndex = 1f

        for (child in children) {
            val name = child.name.orEmpty()
            if (child.isFile && name.lowercase().endsWith(".cbz")) {
                val entries = listZipImageEntries(context, child.uri)
                if (entries.isNotEmpty()) {
                    chapters += ImportedChapter(
                        title = name.substringBeforeLast('.'),
                        chapterNumber = extractChapterNumber(name, chapterIndex),
                        sourceUri = child.uri.toString(),
                        isZipArchive = true,
                        pageEntries = entries,
                    )
                    chapterIndex += 1f
                }
            } else if (child.isDirectory) {
                val imageUris = child.listFiles()
                    .filter { it.isFile && isImageFile(it.name.orEmpty()) }
                    .sortedWith(compareBy(naturalOrderComparator) { it.name.orEmpty() })
                    .map { it.uri.toString() }
                if (imageUris.isNotEmpty()) {
                    chapters += ImportedChapter(
                        title = name,
                        chapterNumber = extractChapterNumber(name, chapterIndex),
                        sourceUri = child.uri.toString(),
                        isZipArchive = false,
                        pageEntries = imageUris,
                    )
                    chapterIndex += 1f
                }
            }
        }

        if (chapters.isEmpty()) {
            val directImages = children
                .filter { it.isFile && isImageFile(it.name.orEmpty()) }
                .map { it.uri.toString() }
            if (directImages.isNotEmpty()) {
                chapters += ImportedChapter(
                    title = "Chapter 1",
                    chapterNumber = 1f,
                    sourceUri = treeUri.toString(),
                    isZipArchive = false,
                    pageEntries = directImages,
                )
            }
        }

        if (chapters.isEmpty()) return null

        val sortedChapters = chapters.sortedBy { it.chapterNumber }
        val firstChap = sortedChapters.first()
        val coverRef = if (firstChap.isZipArchive) {
            firstChap.pageEntries.firstOrNull()?.let {
                CbzPageRequest(firstChap.sourceUri, it).toKey()
            }
        } else {
            firstChap.pageEntries.firstOrNull()
        }

        return ImportedSeries(
            title = seriesTitle,
            sourceUri = treeUri.toString(),
            coverUri = coverRef,
            chapters = sortedChapters,
        )
    }

    fun listZipImageEntries(context: Context, uri: Uri): List<String> {
        val names = mutableListOf<String>()
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val entryName = entry.name
                    if (!entry.isDirectory &&
                        !entryName.contains("..") &&
                        !entryName.startsWith("/") &&
                        !entryName.startsWith("__MACOSX") &&
                        isImageFile(entryName)
                    ) {
                        names += entryName
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        return names.sortedWith(naturalOrderComparator)
    }

    private fun isImageFile(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in imageExtensions
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment
    }

    private fun extractChapterNumber(name: String, fallback: Float): Float {
        val match = Regex("""(\d+(?:\.\d+)?)""").find(name)
        return match?.value?.toFloatOrNull() ?: fallback
    }

    /**
     * Natural sort comparator so "page_2.jpg" comes before "page_10.jpg".
     */
    val naturalOrderComparator: Comparator<String> = Comparator { a, b ->
        val tokenRegex = Regex("""(\d+|\D+)""")
        val aTokens = tokenRegex.findAll(a.lowercase()).map { it.value }.toList()
        val bTokens = tokenRegex.findAll(b.lowercase()).map { it.value }.toList()
        val limit = minOf(aTokens.size, bTokens.size)
        for (i in 0 until limit) {
            val left = aTokens[i]
            val right = bTokens[i]
            val leftNum = left.toLongOrNull()
            val rightNum = right.toLongOrNull()
            val cmp = if (leftNum != null && rightNum != null) {
                leftNum.compareTo(rightNum)
            } else {
                left.compareTo(right)
            }
            if (cmp != 0) return@Comparator cmp
        }
        aTokens.size.compareTo(bTokens.size)
    }
}
