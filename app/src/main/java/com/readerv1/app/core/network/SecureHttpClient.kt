package com.readerv1.app.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object SecureHttpClient {
    private const val APP_USER_AGENT = "READERv1/0.1 (Android)"
    private const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val BROWSER_ACCEPT =
        "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8"
    private const val IMAGE_ACCEPT =
        "image/avif,image/webp,image/png,image/jpeg,*/*;q=0.8"

    private val registeredHostHeaders = ConcurrentHashMap<String, Headers>()

    fun registerHostHeaders(host: String, headers: Headers) {
        val key = host.trim().lowercase()
        if (key.isNotBlank()) {
            registeredHostHeaders[key] = headers
        }
    }

    fun registerImageReferer(imageUrl: String?, referer: String?) {
        if (imageUrl.isNullOrBlank() || referer.isNullOrBlank()) return
        val host = imageUrl.toHttpUrlOrNull()?.host?.lowercase() ?: return
        val existing = registeredHostHeaders[host]
        val builder = (existing?.newBuilder() ?: Headers.Builder())
        if (existing?.get("Referer") == null) {
            builder.set("Referer", referer)
            registeredHostHeaders[host] = builder.build()
        }
    }

    private fun applyDefaultHeaders(req: Request, defaultAccept: String): Request {
        val host = req.url.host.lowercase()
        val builder = req.newBuilder()

        registeredHostHeaders[host]?.let { extra ->
            for (i in 0 until extra.size) {
                val name = extra.name(i)
                if (req.header(name) == null && !name.equals("Accept", ignoreCase = true)) {
                    builder.header(name, extra.value(i))
                }
            }
        }

        // MangaDex edge returns a browser JS verification page to spoofed Chrome UAs without browser cookies,
        // whereas it serves direct images/JSON cleanly to honest reader User-Agents.
        if (host.contains("mangadex")) {
            builder.header("User-Agent", APP_USER_AGENT)
        } else if (req.header("User-Agent") == null) {
            builder.header("User-Agent", DEFAULT_USER_AGENT)
        }
        if (req.header("Accept") == null) {
            builder.header("Accept", defaultAccept)
        }
        if (req.header("Accept-Language") == null) {
            builder.header("Accept-Language", "en-US,en;q=0.9")
        }
        if (req.header("Referer") == null && registeredHostHeaders[host]?.get("Referer") == null) {
            inferReferer(host)?.let { builder.header("Referer", it) }
        }
        return builder.build()
    }

    private fun inferReferer(host: String): String? = when {
        host.contains("readdetectiveconan") || host.contains("mangapill") -> "https://mangapill.com/"
        host.contains("planeptune") ||
            host.contains("lastation") ||
            host.contains("lowee") ||
            host.contains("leanbox") ||
            host.contains("weebcentral") -> "https://weebcentral.com/"
        host.contains("mangadex") -> "https://mangadex.org/"
        host.contains("mangahere") || host.contains("mangatown") || host.contains("mfcdn") -> "https://www.mangatown.com/"
        host.contains("asura") -> "https://asurascans.com/"
        else -> null
    }

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .addInterceptor { chain ->
            chain.proceed(applyDefaultHeaders(chain.request(), BROWSER_ACCEPT))
        }
        .build()

    /**
     * Coil image client: uses image Accept headers, registered extension headers,
     * and upgrades legacy http:// image URLs to https:// first before falling back to http://.
     */
    val imageClient: OkHttpClient = client.newBuilder()
        .apply { interceptors().clear() }
        .addInterceptor { chain ->
            val prepared = applyDefaultHeaders(chain.request(), IMAGE_ACCEPT)
            if (prepared.url.isHttps) {
                chain.proceed(prepared)
            } else {
                val httpsReq = prepared.newBuilder()
                    .url(prepared.url.newBuilder().scheme("https").build())
                    .build()
                try {
                    val res = chain.proceed(httpsReq)
                    if (res.isSuccessful) {
                        res
                    } else {
                        res.close()
                        chain.proceed(prepared)
                    }
                } catch (_: IOException) {
                    chain.proceed(prepared)
                }
            }
        }
        .build()

    /**
     * Validates that a URL is HTTPS and does not target local/private network addresses (anti-SSRF).
     */
    fun validatePublicHttpsUrl(rawUrl: String, allowedHost: String? = null) {
        val parsed = rawUrl.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Invalid URL.")
        require(parsed.isHttps) { "Only HTTPS URLs are permitted." }

        val host = parsed.host.lowercase()
        require(host != "localhost" && !host.endsWith(".local") && !host.endsWith(".internal")) {
            "Local network hosts are blocked."
        }
        if (allowedHost != null) {
            require(host == allowedHost.lowercase() || host.endsWith(".${allowedHost.lowercase()}")) {
                "Host $host is outside extension allowlist."
            }
        }

        // Check resolved IPs if literal or resolvable
        val addresses = runCatching { InetAddress.getAllByName(host) }.getOrNull().orEmpty()
        for (addr in addresses) {
            require(
                !addr.isLoopbackAddress &&
                    !addr.isSiteLocalAddress &&
                    !addr.isLinkLocalAddress &&
                    !addr.isAnyLocalAddress
            ) {
                "Private or loopback IP targets are blocked."
            }
        }
    }

    suspend fun getString(
        url: String,
        allowedHost: String? = null,
        headers: Map<String, String> = emptyMap(),
    ): String = withContext(Dispatchers.IO) {
        validatePublicHttpsUrl(url, allowedHost)
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) READERv1/0.1")
            .header("Accept", "*/*")
        headers.forEach { (k, v) -> builder.header(k, v) }
        val request = builder.build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: ${response.message}")
                }
                response.body?.string() ?: throw IOException("Empty response body.")
            }
        } catch (e: SocketTimeoutException) {
            throw IOException("Request timed out.", e)
        } catch (e: UnknownHostException) {
            throw IOException("No internet connection...", e)
        }
    }

    suspend fun getBytes(url: String, allowedHost: String? = null): ByteArray = withContext(Dispatchers.IO) {
        validatePublicHttpsUrl(url, allowedHost)
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "READERv1/0.1 (Android)")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: ${response.message}")
                }
                response.body?.bytes() ?: throw IOException("Empty response body.")
            }
        } catch (e: SocketTimeoutException) {
            throw IOException("Request timed out.", e)
        } catch (e: UnknownHostException) {
            throw IOException("No internet connection...", e)
        }
    }
}
