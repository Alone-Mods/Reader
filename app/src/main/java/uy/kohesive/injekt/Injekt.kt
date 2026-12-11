@file:JvmName("InjektKt")

package uy.kohesive.injekt

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import com.readerv1.app.core.network.SecureHttpClient
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import uy.kohesive.injekt.api.InjektScope
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

var Injekt: InjektScope = DefaultInjektScope()

object InjektRegistry {
    @Volatile
    var app: Application? = null

    val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        isLenient = true
    }

    val networkHelper: NetworkHelper by lazy { NetworkHelper() }

    fun init(application: Application) {
        app = application
    }
}

private class DefaultInjektScope : InjektScope {
    override fun getInstance(forType: Type): Any {
        val rawClass = when (forType) {
            is Class<*> -> forType
            is ParameterizedType -> forType.rawType as? Class<*>
            else -> null
        } ?: error("Unsupported Injekt type: $forType")

        return when {
            Application::class.java.isAssignableFrom(rawClass) ->
                InjektRegistry.app ?: error("Application not initialized in InjektRegistry")
            Context::class.java.isAssignableFrom(rawClass) ->
                InjektRegistry.app ?: error("Application not initialized in InjektRegistry")
            SharedPreferences::class.java.isAssignableFrom(rawClass) ->
                (InjektRegistry.app ?: error("Application not initialized"))
                    .getSharedPreferences("mihon_ext_prefs", Context.MODE_PRIVATE)
            rawClass == Json::class.java -> InjektRegistry.json
            rawClass == NetworkHelper::class.java -> InjektRegistry.networkHelper
            rawClass == OkHttpClient::class.java -> SecureHttpClient.client
            else -> error("No binding registered for ${rawClass.name}")
        }
    }
}
