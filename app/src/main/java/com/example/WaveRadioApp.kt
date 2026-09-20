package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache

/**
 * Custom Application class optimized for all Android smartphones.
 * Configures global memory-efficient image caching and SVG rendering support
 * to prevent OutOfMemory issues on entry-level / low-RAM devices while ensuring
 * instant rendering of station logos and user avatars.
 */
class WaveRadioApp : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        AppSessionManager.init(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(SvgDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    // Use up to 25% of available app memory for image caching
                    .maxSizePercent(0.25)
                    .strongReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("station_logos_cache"))
                    // 50 MB disk cache for station logos and album art
                    .maxSizeBytes(50L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }
}
