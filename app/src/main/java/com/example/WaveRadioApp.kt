package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.StationRepository
import com.example.data.WaveCastDatabase
import com.example.playback.WavePlaybackCoordinator
import com.example.ui.AdaptivePerformanceCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Custom Application class optimized for ultra-fast cold & warm startups across all Android devices.
 * - Immediately pre-warms bundled/cached station loading on Dispatchers.IO during Application.onCreate()
 *   so essential data loads in parallel with Activity window creation and Compose startup.
 * - Shares a single StationRepository instance between MainActivity/MainViewModel
 *   and PlaybackService so background notification controls operate on the same live data.
 * - Configures adaptive, bounded Coil image loading and reacts cleanly to OS memory-pressure callbacks.
 */
class WaveRadioApp : Application(), ImageLoaderFactory, ComponentCallbacks2 {

    private val appInitScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var imageLoaderInitialized: Boolean = false

    val database: WaveCastDatabase by lazy {
        WaveCastDatabase.getDatabase(applicationContext)
    }

    val stationRepository: StationRepository by lazy {
        StationRepository(applicationContext, database.stationDao())
    }

    override fun onCreate() {
        StartupPerformanceTracker.markAppCreate()
        super.onCreate()
        AppSessionManager.init(this)
        WavePlaybackCoordinator.loadPreferences(this)
        AdaptivePerformanceCoordinator.loadPreference(this)
        // Begin off-main-thread Room + streaming stations.json load immediately in parallel with Activity launch
        appInitScope.launch {
            stationRepository
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        AdaptivePerformanceCoordinator.reportMemoryTrim(level)
        if (imageLoaderInitialized && (
                level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                    level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
                    level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
                )
        ) {
            runCatching {
                Coil.imageLoader(this).memoryCache?.clear()
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        AdaptivePerformanceCoordinator.reportMemoryTrim(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
        if (imageLoaderInitialized) {
            runCatching {
                Coil.imageLoader(this).memoryCache?.clear()
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        val snapshot = AdaptivePerformanceCoordinator.resolveAdaptiveSnapshot(this)
        val imageDispatcher = Dispatcher().apply {
            maxRequests = snapshot.coilMaxConcurrentRequests
            maxRequestsPerHost = if (snapshot.isLowRamDevice) 2 else 4
        }
        val imageHttpClient = OkHttpClient.Builder()
            .dispatcher(imageDispatcher)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "WaveRadio/2.0 (Android; Coil)")
                    .build()
                chain.proceed(req)
            }
            .build()

        imageLoaderInitialized = true
        return ImageLoader.Builder(this)
            .okHttpClient(imageHttpClient)
            .components {
                add(SvgDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(snapshot.coilMemoryCachePercent)
                    .strongReferencesEnabled(!snapshot.isLowRamDevice)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("station_logos_cache"))
                    .maxSizeBytes(snapshot.coilDiskCacheMaxBytes)
                    .build()
            }
            .allowRgb565(snapshot.allowRgb565Bitmaps)
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }
}
