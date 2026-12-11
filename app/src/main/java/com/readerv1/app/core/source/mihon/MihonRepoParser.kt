package com.readerv1.app.core.source.mihon

import org.json.JSONArray
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream

data class MihonRemoteExtension(
    val pkg: String,
    val name: String,
    val apk: String,
    val lang: String,
    val version: String,
    val nsfw: Boolean,
    val repoBaseUrl: String,
    val directApkUrl: String? = null,
) {
    val apkUrl: String get() = directApkUrl ?: "${repoBaseUrl.trimEnd('/')}/apk/$apk"
}

object MihonRepoParser {

    const val KEIYOUSHI_REPO_URL = "https://github.com/keiyoushi/extensions/raw/repo/index.pb"

    /**
     * Converts github.com/<owner>/<repo>/raw/<branch>/<file> to raw.githubusercontent.com
     */
    fun normalizeRepoUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        val ghRawRegex = Regex("""^https://github\.com/([^/]+)/([^/]+)/raw/([^/]+)/(.*)$""")
        val match = ghRawRegex.matchEntire(trimmed)
        return if (match != null) {
            val (owner, repo, branch, path) = match.destructured
            "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
        } else {
            trimmed
        }
    }

    fun parseIndexPb(rawBytes: ByteArray, repoUrl: String): List<MihonRemoteExtension> {
        val baseUrl = repoUrl.substringBeforeLast('/')
        val bytes = try {
            GZIPInputStream(ByteArrayInputStream(rawBytes)).use { it.readBytes() }
        } catch (_: Exception) {
            rawBytes
        }
        return decodeRepoProto(bytes, baseUrl)
    }

    fun parseIndexMinJson(rawJson: String, repoUrl: String): List<MihonRemoteExtension> {
        val baseUrl = repoUrl.substringBeforeLast('/')
        val arr = JSONArray(rawJson)
        val result = mutableListOf<MihonRemoteExtension>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            result += MihonRemoteExtension(
                pkg = obj.optString("pkg"),
                name = obj.optString("name"),
                apk = obj.optString("apk"),
                lang = obj.optString("lang", "en"),
                version = obj.optString("version", "1.0"),
                nsfw = obj.optInt("nsfw", 0) == 1,
                repoBaseUrl = baseUrl,
            )
        }
        return result.filter { it.pkg.isNotBlank() && it.apk.isNotBlank() }
    }

    /**
     * Decodes Keiyoushi/Mihon Repo index.pb:
     * Top-level Repo { ... ExtensionList extensions = 101; }
     * ExtensionList { repeated Extension items = 1; }
     */
    private fun decodeRepoProto(data: ByteArray, baseUrl: String): List<MihonRemoteExtension> {
        val extensions = mutableListOf<MihonRemoteExtension>()
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        while (buf.hasRemaining()) {
            val tag = readVarint(buf)
            val field = (tag ushr 3).toInt()
            val wireType = (tag and 0x7).toInt()
            if (field == 101 && wireType == 2) {
                val len = readVarint(buf).toInt()
                val slice = ByteArray(len)
                buf.get(slice)
                decodeExtensionList(slice, baseUrl, extensions)
            } else {
                skipField(buf, wireType)
            }
        }
        return extensions
    }

    private fun decodeExtensionList(
        data: ByteArray,
        baseUrl: String,
        out: MutableList<MihonRemoteExtension>,
    ) {
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        while (buf.hasRemaining()) {
            val tag = readVarint(buf)
            val field = (tag ushr 3).toInt()
            val wireType = (tag and 0x7).toInt()
            if (field == 1 && wireType == 2) {
                val len = readVarint(buf).toInt()
                val slice = ByteArray(len)
                buf.get(slice)
                decodeExtensionMessage(slice, baseUrl)?.let { out += it }
            } else {
                skipField(buf, wireType)
            }
        }
    }

    private fun decodeExtensionMessage(data: ByteArray, baseUrl: String): MihonRemoteExtension? {
        var name = ""
        var pkg = ""
        var directApkUrl: String? = null
        var version = ""
        var nsfw = false
        val langs = mutableSetOf<String>()

        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        while (buf.hasRemaining()) {
            val tag = readVarint(buf)
            val field = (tag ushr 3).toInt()
            val wireType = (tag and 0x7).toInt()
            when {
                field == 1 && wireType == 2 -> name = readString(buf)
                field == 2 && wireType == 2 -> pkg = readString(buf)
                field == 3 && wireType == 2 -> {
                    val artifactBytes = readBytes(buf)
                    directApkUrl = decodeFirstStringField(artifactBytes, targetField = 1)
                }
                field == 6 && wireType == 2 -> version = readString(buf)
                field == 8 && wireType == 2 -> {
                    val sourceBytes = readBytes(buf)
                    decodeFirstStringField(sourceBytes, targetField = 3)?.let { langs += it }
                }
                field == 9 && wireType == 0 -> nsfw = readVarint(buf) != 0L
                else -> skipField(buf, wireType)
            }
        }
        if (pkg.isBlank() || directApkUrl.isNullOrBlank()) return null

        val inferredLang = when {
            "en" in langs -> "en"
            langs.isNotEmpty() -> langs.first()
            else -> pkg.substringAfter("eu.kanade.tachiyomi.extension.", "")
                .substringBefore('.', "all")
        }
        val apkName = directApkUrl.substringAfterLast('/')

        return MihonRemoteExtension(
            pkg = pkg,
            name = name.ifBlank { pkg },
            apk = apkName,
            lang = inferredLang,
            version = version,
            nsfw = nsfw,
            repoBaseUrl = baseUrl,
            directApkUrl = directApkUrl,
        )
    }

    private fun decodeFirstStringField(data: ByteArray, targetField: Int): String? {
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        while (buf.hasRemaining()) {
            val tag = readVarint(buf)
            val field = (tag ushr 3).toInt()
            val wireType = (tag and 0x7).toInt()
            if (field == targetField && wireType == 2) {
                return readString(buf)
            } else {
                skipField(buf, wireType)
            }
        }
        return null
    }

    private fun readBytes(buf: ByteBuffer): ByteArray {
        val len = readVarint(buf).toInt()
        val bytes = ByteArray(len)
        buf.get(bytes)
        return bytes
    }

    private fun readString(buf: ByteBuffer): String = readBytes(buf).decodeToString()

    private fun readVarint(buf: ByteBuffer): Long {
        var result = 0L
        var shift = 0
        while (buf.hasRemaining()) {
            val b = buf.get().toInt() and 0xFF
            result = result or ((b.toLong() and 0x7F) shl shift)
            if ((b and 0x80) == 0) break
            shift += 7
        }
        return result
    }

    private fun skipField(buf: ByteBuffer, wireType: Int) {
        when (wireType) {
            0 -> readVarint(buf)
            1 -> buf.position(buf.position() + 8)
            2 -> {
                val len = readVarint(buf).toInt()
                buf.position(buf.position() + len)
            }
            5 -> buf.position(buf.position() + 4)
        }
    }
}
