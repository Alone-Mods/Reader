package com.readerv1.app.core.source

import android.content.Context
import com.readerv1.app.core.network.SecureHttpClient
import com.readerv1.app.core.source.mihon.MihonRemoteExtension
import com.readerv1.app.core.source.mihon.MihonRepoParser
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class ExtensionDescriptor(
    val id: String,
    val name: String,
    val lang: String,
    val baseUrl: String,
    val searchPath: String,
    val popularPath: String,
    val chaptersPath: String,
    val pagesPath: String,
    val resultsKey: String = "data",
    val idKey: String = "id",
    val titleKey: String = "title",
    val coverKey: String = "cover",
    val chapterTitleKey: String = "title",
    val chapterNumberKey: String = "chapter",
    val pagesKey: String = "pages",
)

/**
 * Sandboxed declarative JSON extension source:
 * - Zero code execution (no eval/RCE)
 * - Strictly pinned to its declared HTTPS host (anti-SSRF)
 */
class DeclarativeJsonSource(
    private val spec: ExtensionDescriptor,
) : MangaSource {
    override val id: String = spec.id
    override val name: String = spec.name
    override val lang: String = spec.lang
    override val isBuiltIn: Boolean = false

    private val allowedHost: String = spec.baseUrl.toHttpUrlOrNull()?.host
        ?: throw IllegalArgumentException("Invalid extension baseUrl")

    override suspend fun popular(page: Int): List<SourceManga> {
        val url = "${spec.baseUrl.trimEnd('/')}${spec.popularPath.replace("{page}", page.toString())}"
        return parseList(SecureHttpClient.getString(url, allowedHost = allowedHost))
    }

    override suspend fun search(query: String, page: Int): List<SourceManga> {
        if (query.isBlank()) return popular(page)
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "${spec.baseUrl.trimEnd('/')}" + spec.searchPath
            .replace("{query}", encoded)
            .replace("{page}", page.toString())
        return parseList(SecureHttpClient.getString(url, allowedHost = allowedHost))
    }

    override suspend fun getChapters(mangaId: String): List<SourceChapter> {
        val url = "${spec.baseUrl.trimEnd('/')}${spec.chaptersPath.replace("{id}", mangaId)}"
        val root = JSONObject(SecureHttpClient.getString(url, allowedHost = allowedHost))
        val arr = root.optJSONArray(spec.resultsKey) ?: return emptyList()
        return List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            val num = obj.optString(spec.chapterNumberKey, "").toFloatOrNull() ?: (i + 1).toFloat()
            SourceChapter(
                id = obj.getString(spec.idKey),
                title = obj.optString(spec.chapterTitleKey, "Chapter $num"),
                chapterNumber = num,
            )
        }
    }

    override suspend fun getPages(chapterId: String): List<String> {
        val url = "${spec.baseUrl.trimEnd('/')}${spec.pagesPath.replace("{chapterId}", chapterId)}"
        val root = JSONObject(SecureHttpClient.getString(url, allowedHost = allowedHost))
        val arr = root.optJSONArray(spec.pagesKey) ?: return emptyList()
        return List(arr.length()) { i -> arr.getString(i) }
    }

    private fun parseList(rawJson: String): List<SourceManga> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray(spec.resultsKey) ?: return emptyList()
        return List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            SourceManga(
                sourceId = id,
                sourceName = name,
                id = obj.getString(spec.idKey),
                title = obj.optString(spec.titleKey, "Untitled"),
                coverUrl = obj.optString(spec.coverKey).takeIf { it.startsWith("https://") },
            )
        }
    }
}

class ExtensionRepositoryManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getRepoUrls(): List<String> {
        val raw = prefs.getString(KEY_REPOS, "[]") ?: "[]"
        val arr = JSONArray(raw)
        return List(arr.length()) { arr.getString(it) }
    }

    fun getInstalledSpecs(): List<ExtensionDescriptor> {
        val raw = prefs.getString(KEY_SPECS, "[]") ?: "[]"
        val arr = JSONArray(raw)
        return List(arr.length()) { idx ->
            val obj = arr.getJSONObject(idx)
            ExtensionDescriptor(
                id = obj.getString("id"),
                name = obj.getString("name"),
                lang = obj.optString("lang", "en"),
                baseUrl = obj.getString("baseUrl"),
                searchPath = obj.getString("searchPath"),
                popularPath = obj.getString("popularPath"),
                chaptersPath = obj.getString("chaptersPath"),
                pagesPath = obj.getString("pagesPath"),
                resultsKey = obj.optString("resultsKey", "data"),
                idKey = obj.optString("idKey", "id"),
                titleKey = obj.optString("titleKey", "title"),
                coverKey = obj.optString("coverKey", "cover"),
                chapterTitleKey = obj.optString("chapterTitleKey", "title"),
                chapterNumberKey = obj.optString("chapterNumberKey", "chapter"),
                pagesKey = obj.optString("pagesKey", "pages"),
            )
        }
    }

    fun getMihonRemoteExtensions(): List<MihonRemoteExtension> {
        val raw = prefs.getString(KEY_MIHON_EXTS, "[]") ?: "[]"
        val arr = JSONArray(raw)
        return List(arr.length()) { idx ->
            val obj = arr.getJSONObject(idx)
            MihonRemoteExtension(
                pkg = obj.getString("pkg"),
                name = obj.getString("name"),
                apk = obj.getString("apk"),
                lang = obj.optString("lang", "en"),
                version = obj.optString("version", ""),
                nsfw = obj.optBoolean("nsfw", false),
                repoBaseUrl = obj.getString("repoBaseUrl"),
                directApkUrl = obj.optString("directApkUrl").takeIf { it.isNotBlank() },
            )
        }
    }

    suspend fun addAndSyncRepo(repoUrl: String): Result<Int> = runCatching {
        val normalized = MihonRepoParser.normalizeRepoUrl(repoUrl)
        SecureHttpClient.validatePublicHttpsUrl(normalized)

        val repos = (getRepoUrls() + normalized).distinct()
        var addedCount = 0

        if (normalized.endsWith(".pb", ignoreCase = true)) {
            val bytes = SecureHttpClient.getBytes(normalized)
            val parsed = MihonRepoParser.parseIndexPb(bytes, normalized)
            require(parsed.isNotEmpty()) { "No extensions found in index.pb repository." }
            mergeMihonExtensions(parsed)
            addedCount = parsed.size
        } else {
            val body = SecureHttpClient.getString(normalized)
            val arr = JSONArray(body)
            val firstObj = if (arr.length() > 0) arr.getJSONObject(0) else null
            if (firstObj != null && firstObj.has("apk") && firstObj.has("pkg")) {
                val parsed = MihonRepoParser.parseIndexMinJson(body, normalized)
                mergeMihonExtensions(parsed)
                addedCount = parsed.size
            } else {
                val currentSpecs = getInstalledSpecs().associateBy { it.id }.toMutableMap()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val baseUrl = obj.getString("baseUrl")
                    SecureHttpClient.validatePublicHttpsUrl(baseUrl)
                    val spec = ExtensionDescriptor(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        lang = obj.optString("lang", "en"),
                        baseUrl = baseUrl,
                        searchPath = obj.getString("searchPath"),
                        popularPath = obj.getString("popularPath"),
                        chaptersPath = obj.getString("chaptersPath"),
                        pagesPath = obj.getString("pagesPath"),
                        resultsKey = obj.optString("resultsKey", "data"),
                        idKey = obj.optString("idKey", "id"),
                        titleKey = obj.optString("titleKey", "title"),
                        coverKey = obj.optString("coverKey", "cover"),
                        chapterTitleKey = obj.optString("chapterTitleKey", "title"),
                        chapterNumberKey = obj.optString("chapterNumberKey", "chapter"),
                        pagesKey = obj.optString("pagesKey", "pages"),
                    )
                    currentSpecs[spec.id] = spec
                    addedCount++
                }
                saveSpecs(currentSpecs.values.toList())
            }
        }

        saveRepos(repos)
        addedCount
    }

    private fun mergeMihonExtensions(incoming: List<MihonRemoteExtension>) {
        val merged = getMihonRemoteExtensions().associateBy { it.pkg }.toMutableMap()
        incoming.forEach { merged[it.pkg] = it }
        val arr = JSONArray()
        merged.values.forEach { ext ->
            arr.put(
                JSONObject().apply {
                    put("pkg", ext.pkg)
                    put("name", ext.name)
                    put("apk", ext.apk)
                    put("lang", ext.lang)
                    put("version", ext.version)
                    put("nsfw", ext.nsfw)
                    put("repoBaseUrl", ext.repoBaseUrl)
                    put("directApkUrl", ext.directApkUrl ?: "")
                }
            )
        }
        prefs.edit().putString(KEY_MIHON_EXTS, arr.toString()).apply()
    }

    fun removeRepo(repoUrl: String) {
        saveRepos(getRepoUrls().filterNot { it == repoUrl })
    }

    private fun saveRepos(repos: List<String>) {
        val arr = JSONArray()
        repos.forEach { arr.put(it) }
        prefs.edit().putString(KEY_REPOS, arr.toString()).apply()
    }

    private fun saveSpecs(specs: List<ExtensionDescriptor>) {
        val arr = JSONArray()
        specs.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("lang", s.lang)
                    put("baseUrl", s.baseUrl)
                    put("searchPath", s.searchPath)
                    put("popularPath", s.popularPath)
                    put("chaptersPath", s.chaptersPath)
                    put("pagesPath", s.pagesPath)
                    put("resultsKey", s.resultsKey)
                    put("idKey", s.idKey)
                    put("titleKey", s.titleKey)
                    put("coverKey", s.coverKey)
                    put("chapterTitleKey", s.chapterTitleKey)
                    put("chapterNumberKey", s.chapterNumberKey)
                    put("pagesKey", s.pagesKey)
                }
            )
        }
        prefs.edit().putString(KEY_SPECS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "readerv1_extensions"
        private const val KEY_REPOS = "repo_urls"
        private const val KEY_SPECS = "installed_specs"
        private const val KEY_MIHON_EXTS = "mihon_remote_exts"
    }
}
