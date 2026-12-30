package dev.soul.support.core.network

import android.content.Context
import coil.ImageLoader
import dev.soul.support.core.model.SessionEpoch
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.ConnectionPool
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Three strictly isolated HTTP clients:
 * 1. [firstPartyClient] — attaches Authorization: Bearer only to the exact active environment HTTPS host,
 *    never follows cross-origin redirects with credentials.
 * 2. [signedStorageClient] — zero auth headers/cookies for presigned test build PUTs and storage downloads.
 * 3. [publicClient] — clean client for public/identity endpoints.
 */
class NetworkClients(
    private val activeEnvironment: () -> BackendEnvironment,
    private val bearerTokenProvider: () -> Pair<String?, SessionEpoch>,
    private val onNetworkTelemetry: ((method: String, path: String, durationMs: Long, statusCode: Int, isError: Boolean) -> Unit)? = null,
) {
    private val sharedPool = ConnectionPool(5, 5, TimeUnit.MINUTES)

    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    val publicClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(sharedPool)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(false)
        .build()

    val signedStorageClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(sharedPool)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.MINUTES)
        .followRedirects(false)
        .followSslRedirects(false)
        .addInterceptor { chain ->
            // Guarantee zero credential headers ever reach signed storage targets.
            val req = chain.request().newBuilder()
                .removeHeader("Authorization")
                .removeHeader("Cookie")
                .removeHeader("Origin")
                .build()
            chain.proceed(req)
        }
        .build()

    val firstPartyClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(sharedPool)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .addInterceptor(FirstPartyAuthInterceptor(activeEnvironment, bearerTokenProvider))
        .addInterceptor { chain ->
            val req = chain.request()
            val startNs = System.nanoTime()
            try {
                val res = chain.proceed(req)
                val durationMs = (System.nanoTime() - startNs) / 1_000_000L
                onNetworkTelemetry?.invoke(req.method, req.url.encodedPath, durationMs, res.code, !res.isSuccessful)
                res
            } catch (e: Exception) {
                val durationMs = (System.nanoTime() - startNs) / 1_000_000L
                onNetworkTelemetry?.invoke(req.method, req.url.encodedPath, durationMs, -1, true)
                throw e
            }
        }
        .build()

    val sseClient: OkHttpClient = firstPartyClient.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS) // Streaming SSE connection
        .retryOnConnectionFailure(false)
        .build()

    fun createRetrofit(environment: BackendEnvironment): Retrofit = Retrofit.Builder()
        .baseUrl(environment.baseUrl)
        .client(firstPartyClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    fun createAuthorizedImageLoader(context: Context): ImageLoader = ImageLoader.Builder(context)
        .okHttpClient(firstPartyClient)
        .memoryCache {
            coil.memory.MemoryCache.Builder(context)
                .maxSizePercent(0.20)
                .build()
        }
        .diskCache {
            coil.disk.DiskCache.Builder()
                .directory(context.cacheDir.resolve("coil_auth_cache"))
                .maxSizeBytes(64L * 1024L * 1024L)
                .build()
        }
        .respectCacheHeaders(false)
        .allowRgb565(true)
        .build()

    /**
     * Unauthenticated ImageLoader for public third-party assets (e.g., Minecraft skin heads).
     * Never attaches staff Bearer tokens or cookies.
     */
    fun createPublicImageLoader(context: Context): ImageLoader = ImageLoader.Builder(context)
        .okHttpClient(publicClient)
        .memoryCache {
            coil.memory.MemoryCache.Builder(context)
                .maxSizePercent(0.15)
                .build()
        }
        .diskCache {
            coil.disk.DiskCache.Builder()
                .directory(context.cacheDir.resolve("coil_avatar_cache"))
                .maxSizeBytes(32L * 1024L * 1024L)
                .build()
        }
        .crossfade(false)
        .respectCacheHeaders(false)
        .allowRgb565(true)
        .build()

    private class FirstPartyAuthInterceptor(
        private val activeEnvironment: () -> BackendEnvironment,
        private val bearerTokenProvider: () -> Pair<String?, SessionEpoch>,
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val original = chain.request()
            val env = activeEnvironment()
            val isExactHost = original.url.isHttps && original.url.host.equals(env.host, ignoreCase = true)
            val builder = original.newBuilder()
                .header("Accept", original.header("Accept") ?: "application/json")
            if (isExactHost) {
                val (token, _) = bearerTokenProvider()
                if (!token.isNullOrBlank()) {
                    builder.header("Authorization", "Bearer $token")
                }
            } else {
                builder.removeHeader("Authorization")
                builder.removeHeader("Cookie")
            }
            return chain.proceed(builder.build())
        }
    }
}
