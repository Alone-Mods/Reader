package com.readerv1.app.core.local

import android.content.Context
import android.net.Uri
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.disk.DiskCache
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.memory.MemoryCache
import coil.request.Options
import com.readerv1.app.core.network.SecureHttpClient
import okio.buffer
import okio.source
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Represents a single image page inside a .cbz (ZIP) archive.
 */
data class CbzPageRequest(
    val archiveUri: String,
    val entryName: String,
) {
    fun toKey(): String = "cbz::$archiveUri::$entryName"

    companion object {
        fun fromKeyOrNull(raw: String): CbzPageRequest? {
            if (!raw.startsWith("cbz::")) return null
            val rest = raw.removePrefix("cbz::")
            val sep = rest.indexOf("::")
            if (sep <= 0) return null
            return CbzPageRequest(
                archiveUri = rest.substring(0, sep),
                entryName = rest.substring(sep + 2),
            )
        }
    }
}

class CbzPageKeyer : Keyer<CbzPageRequest> {
    override fun key(data: CbzPageRequest, options: Options): String = data.toKey()
}

class CbzPageFetcher(
    private val context: Context,
    private val data: CbzPageRequest,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val uri = Uri.parse(data.archiveUri)
        val bytes = readZipEntryBytes(uri, data.entryName) ?: return null
        val source = ByteArrayInputStream(bytes).source().buffer()
        return SourceResult(
            source = ImageSource(source = source, context = context),
            mimeType = null,
            dataSource = DataSource.DISK,
        )
    }

    private fun readZipEntryBytes(uri: Uri, targetEntry: String): ByteArray? {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == targetEntry) {
                        return zip.readBytes()
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        return null
    }

    class Factory(private val context: Context) : Fetcher.Factory<CbzPageRequest> {
        override fun create(data: CbzPageRequest, options: Options, imageLoader: ImageLoader): Fetcher {
            return CbzPageFetcher(context.applicationContext, data)
        }
    }
}

object ReaderImageLoader {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        val appContext = context.applicationContext
        return instance ?: synchronized(this) {
            instance ?: ImageLoader.Builder(appContext)
                .okHttpClient { SecureHttpClient.imageClient }
                .memoryCache {
                    MemoryCache.Builder(appContext)
                        .maxSizePercent(0.25)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(File(appContext.cacheDir, "image_cache"))
                        .maxSizeBytes(250L * 1024L * 1024L)
                        .build()
                }
                .components {
                    add(CbzPageKeyer())
                    add(CbzPageFetcher.Factory(appContext))
                }
                .crossfade(false)
                .build()
                .also { instance = it }
        }
    }
}
