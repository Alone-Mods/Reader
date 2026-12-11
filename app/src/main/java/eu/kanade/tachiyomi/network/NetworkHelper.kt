package eu.kanade.tachiyomi.network

import com.readerv1.app.core.network.SecureHttpClient
import okhttp3.Headers
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import rx.Observable

class HttpException(val code: Int) : Exception("HTTP error $code")

class UncaughtExceptionInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        return chain.proceed(chain.request())
    }
}

class UserAgentInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val builder = req.newBuilder()
        var changed = false
        if (req.header("User-Agent") == null) {
            builder.header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
            )
            changed = true
        }
        if (req.header("Accept") == null) {
            builder.header(
                "Accept",
                "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
            )
            changed = true
        }
        if (req.header("Accept-Language") == null) {
            builder.header("Accept-Language", "en-US,en;q=0.9")
            changed = true
        }
        return chain.proceed(if (changed) builder.build() else req)
    }
}

class CloudflareInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.code in listOf(403, 503) && response.header("Server")?.contains("cloudflare", ignoreCase = true) == true) {
            // Do not bypass anti-bot/CAPTCHA gates; surface clearly to user
            return response
        }
        return response
    }
}

class NetworkHelper {
    val headers: Headers = Headers.Builder()
        .add(
            "User-Agent",
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        )
        .build()

    val client: OkHttpClient = SecureHttpClient.client.newBuilder()
        .addInterceptor(UncaughtExceptionInterceptor())
        .addInterceptor(UserAgentInterceptor())
        .addInterceptor(CloudflareInterceptor())
        .build()

    val defaultClient: OkHttpClient get() = client
    val nonCloudflareClient: OkHttpClient get() = client
    val cloudflareClient: OkHttpClient = client
}

fun GET(url: String, headers: Headers = Headers.Builder().build()): Request {
    return Request.Builder().url(url).headers(headers).get().build()
}

fun OkHttpClient.newCallWithProgress(request: Request, listener: Any? = null) = newCall(request)

fun okhttp3.Call.asObservableSuccess(): Observable<Response> {
    return Observable.fromCallable {
        val response = execute()
        if (!response.isSuccessful) {
            response.close()
            throw java.io.IOException("HTTP ${response.code}")
        }
        response
    }
}
