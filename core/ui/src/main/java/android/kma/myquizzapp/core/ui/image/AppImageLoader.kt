package android.kma.myquizzapp.core.ui.image

import android.content.Context
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

internal data class ImageCachePolicy(
    val memoryCachePercent: Double = 0.20,
    val diskCacheDirName: String = "image_cache",
    val diskCacheMaxBytes: Long = 50L * 1024L * 1024L,
    val respectCacheHeaders: Boolean = false,
    val crossfadeEnabled: Boolean = false,
    val connectTimeoutSeconds: Long = 15L,
    val readTimeoutSeconds: Long = 15L,
)

/**
 * Configures the process-wide Coil [ImageLoader] with bounded memory/disk caches and
 * a dedicated cookie-free OkHttp client for public image hosts.
 */
object AppImageLoader {
    internal val defaultPolicy = ImageCachePolicy()

    fun install(context: Context) {
        val appContext = context.applicationContext
        Coil.setImageLoader { create(appContext, defaultPolicy) }
    }

    internal fun create(
        context: Context,
        policy: ImageCachePolicy = defaultPolicy,
    ): ImageLoader {
        val cacheDir = File(context.cacheDir, policy.diskCacheDirName)
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder(context)
                    .maxSizePercent(policy.memoryCachePercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir)
                    .maxSizeBytes(policy.diskCacheMaxBytes)
                    .build()
            }
            .okHttpClient {
                OkHttpClient.Builder()
                    .connectTimeout(policy.connectTimeoutSeconds, TimeUnit.SECONDS)
                    .readTimeout(policy.readTimeoutSeconds, TimeUnit.SECONDS)
                    .build()
            }
            .respectCacheHeaders(policy.respectCacheHeaders)
            .crossfade(policy.crossfadeEnabled)
            .build()
    }
}
