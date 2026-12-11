# Keep rules for READERv1 & dynamically loaded Mihon/Keiyoushi extensions
-repackageclasses 'com.readerv1.r8'
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Tachiyomi / Mihon extension contract & Injekt bindings
-keep class eu.kanade.tachiyomi.** { *; }
-keepclassmembers class eu.kanade.tachiyomi.** { *; }
-keep class uy.kohesive.injekt.** { *; }
-keepclassmembers class uy.kohesive.injekt.** { *; }

# Keep Kotlin stdlib, coroutines, and reflection delegates used at runtime by dynamic extensions
-keep class kotlin.** { *; }
-keepclassmembers class kotlin.** { *; }
-keep class kotlinx.coroutines.** { *; }
-keepclassmembers class kotlinx.coroutines.** { *; }

# Libraries relied upon at runtime by extension DEX files
-keep class okhttp3.** { *; }
-keep class okio.** { *; }
-keep class com.squareup.zstd.** { *; }
-keepclassmembers class com.squareup.zstd.** { *; }
-keep class org.brotli.** { *; }
-keep class org.jsoup.** { *; }
-keep class rx.** { *; }
-keep class kotlinx.serialization.** { *; }
-keep class com.google.gson.** { *; }
-keep class androidx.preference.** { *; }

# Keep JSON/Protobuf models inside READERv1
-keep class com.readerv1.app.core.source.** { *; }

-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.jspecify.annotations.**
