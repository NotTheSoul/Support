# Polyfrost Support R8 / ProGuard keep rules (full-mode friendly)

# Retrofit service interfaces and HTTP method signatures
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepattributes AnnotationDefault
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn retrofit2.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**

# Moshi reflection / generated adapters
-keepclasseswithmembers class * {
    @com.squareup.moshi.* <methods>;
}
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class **JsonAdapter { *; }
-keepclassmembers class kotlin.Metadata {
    public <methods>;
}
-dontwarn kotlin.reflect.**

# Keep Kotlin value/data classes used by Retrofit/Moshi payloads
-keep class dev.soul.support.core.model.** { *; }
-keep class dev.soul.support.core.network.** { *; }

# Keep crash diagnostics readable
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
