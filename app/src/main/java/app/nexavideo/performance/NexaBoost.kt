package app.nexavideo.performance

import android.app.ActivityManager
import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

private const val MIB = 1024 * 1024

/** Shared only by Coil. The YouTube API and the IFrame never use this client. */
fun imageLoader(context: Context): ImageLoader {
    val app = context.applicationContext
    val lowRam = app.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
    val heap = Runtime.getRuntime().maxMemory()
    val budget = minOf(heap / if (lowRam) 12 else 8, (if (lowRam) 12L else 24L) * MIB)
    return ImageLoader.Builder(app)
        .respectCacheHeaders(true)
        .memoryCache { MemoryCache.Builder(app).maxSizeBytes(budget.toInt()).build() }
        .diskCache {
            DiskCache.Builder()
                .directory(app.cacheDir.resolve("thumbnails"))
                .maxSizeBytes((if (lowRam) 24L else 48L) * MIB)
                .build()
        }
        .okHttpClient {
            val parallel = if (lowRam) 2 else 4
            OkHttpClient.Builder()
                .dispatcher(Dispatcher().apply {
                    maxRequests = parallel
                    maxRequestsPerHost = parallel
                })
                .followSslRedirects(false)
                .connectTimeout(6, TimeUnit.SECONDS)
                .callTimeout(15, TimeUnit.SECONDS)
                .build()
        }
        .bitmapFactoryMaxParallelism(if (lowRam) 1 else 2)
        .build()
}
