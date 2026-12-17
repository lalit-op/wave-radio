package com.example.ui.mobile

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Precision
import com.example.data.Station
import com.example.ui.StationFallbackStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/**
 * Pure, JVM-testable artwork pixel color sampler & contrast-safe adaptive gradient helper.
 * Extracts a harmonious dominant color from downsampled artwork pixels without extra dependencies.
 */
object ArtworkColorSampler {

    /**
     * Computes a vibrant, well-balanced dominant seed color from ARGB pixels,
     * preferring saturated mid-tone pixels over pure black/white backgrounds.
     */
    fun extractDominantArgb(pixels: IntArray): Int? {
        if (pixels.isEmpty()) return null

        var weightedR = 0.0
        var weightedG = 0.0
        var weightedB = 0.0
        var totalWeight = 0.0

        var fallbackR = 0.0
        var fallbackG = 0.0
        var fallbackB = 0.0
        var fallbackCount = 0

        for (argb in pixels) {
            val alpha = (argb ushr 24) and 0xFF
            if (alpha < 128) continue

            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF

            val maxC = max(r, max(g, b)) / 255.0
            val minC = min(r, min(g, b)) / 255.0
            val delta = maxC - minC
            val lightness = (maxC + minC) / 2.0
            val saturation = if (delta == 0.0) 0.0 else delta / (1.0 - kotlin.math.abs(2.0 * lightness - 1.0))

            // Accumulate fallback non-extreme pixels in case artwork is monochrome
            if (lightness in 0.10..0.90) {
                fallbackR += r
                fallbackG += g
                fallbackB += b
                fallbackCount++
            }

            // Skip near-black, near-white, and flat gray pixels when searching for accent color
            if (lightness < 0.12 || lightness > 0.88 || saturation < 0.16) continue

            val midToneBoost = 1.0 - kotlin.math.abs(lightness - 0.5) * 1.1
            val weight = (0.35 + saturation * 2.2) * midToneBoost.coerceAtLeast(0.2)
            weightedR += r * weight
            weightedG += g * weight
            weightedB += b * weight
            totalWeight += weight
        }

        val (outR, outG, outB) = when {
            totalWeight > 0.0 -> Triple(
                (weightedR / totalWeight).toInt().coerceIn(0, 255),
                (weightedG / totalWeight).toInt().coerceIn(0, 255),
                (weightedB / totalWeight).toInt().coerceIn(0, 255)
            )
            fallbackCount > 0 -> Triple(
                (fallbackR / fallbackCount).toInt().coerceIn(0, 255),
                (fallbackG / fallbackCount).toInt().coerceIn(0, 255),
                (fallbackB / fallbackCount).toInt().coerceIn(0, 255)
            )
            else -> return null
        }

        return (0xFF shl 24) or (outR shl 16) or (outG shl 8) or outB
    }

    /**
     * Produces contrast-safe adaptive top & bottom background colors from an extracted seed color.
     */
    fun buildAdaptiveGradient(
        seedColor: Color,
        palette: MobileWavePalette
    ): Pair<Color, Color> {
        return if (palette.isDark) {
            val top = lerp(palette.background, seedColor, 0.30f)
            val bottom = lerp(palette.background, seedColor, 0.08f)
            top to bottom
        } else {
            val top = lerp(palette.background, seedColor, 0.16f)
            val bottom = lerp(palette.background, palette.surface, 0.65f)
            top to bottom
        }
    }

    fun formatSleepCountdown(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return when {
            hours > 0 -> String.format("%d:%02d:%02d", hours, mins, secs)
            else -> String.format("%02d:%02d", mins, secs)
        }
    }
}

private object ArtworkSeedCache {
    private val cache = LruCache<String, Color>(160)

    fun get(url: String): Color? = synchronized(cache) { cache.get(url) }
    fun put(url: String, color: Color) = synchronized(cache) { cache.put(url, color) }
}

/**
 * Resolves and caches a dominant seed color from the station's actual artwork bitmap via Coil's
 * shared memory/disk cache (zero duplicate network calls), falling back seamlessly to the station's
 * brand/category palette while loading or when artwork is absent.
 */
@Composable
fun rememberStationArtworkSeedColor(
    station: Station?,
    fallbackAccent: Color
): Color {
    val context = LocalContext.current
    val logoUrl = station?.logo?.trim()?.ifBlank { station.image.trim() }.orEmpty()

    val fallbackColor = remember(station?.id, station?.color, station?.category, fallbackAccent) {
        if (station == null) {
            fallbackAccent
        } else {
            val parsed = runCatching {
                val raw = station.color.trim()
                if (raw.startsWith("#") && (raw.length == 7 || raw.length == 9)) {
                    Color(android.graphics.Color.parseColor(raw))
                } else null
            }.getOrNull()
            parsed ?: StationFallbackStyle.gradientFor(station).lastOrNull() ?: fallbackAccent
        }
    }

    var resolvedColor by remember(logoUrl, fallbackColor) {
        mutableStateOf(
            if (logoUrl.isNotBlank()) ArtworkSeedCache.get(logoUrl) ?: fallbackColor else fallbackColor
        )
    }

    LaunchedEffect(logoUrl) {
        if (logoUrl.isBlank()) {
            resolvedColor = fallbackColor
            return@LaunchedEffect
        }
        ArtworkSeedCache.get(logoUrl)?.let { cached ->
            resolvedColor = cached
            return@LaunchedEffect
        }

        val extracted = withContext(Dispatchers.Default) {
            runCatching {
                val req = ImageRequest.Builder(context)
                    .data(logoUrl)
                    .size(32, 32)
                    .precision(Precision.INEXACT)
                    .allowHardware(false)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()
                val result = context.imageLoader.execute(req)
                val bitmap = (result as? SuccessResult)?.drawable?.let { dr ->
                    (dr as? BitmapDrawable)?.bitmap
                } ?: return@runCatching null

                val safeBitmap = if (bitmap.config == Bitmap.Config.ARGB_8888) {
                    bitmap
                } else {
                    bitmap.copy(Bitmap.Config.ARGB_8888, false)
                }
                val w = safeBitmap.width.coerceAtMost(32)
                val h = safeBitmap.height.coerceAtMost(32)
                if (w <= 0 || h <= 0) return@runCatching null
                val pixels = IntArray(w * h)
                safeBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                if (safeBitmap !== bitmap) safeBitmap.recycle()

                ArtworkColorSampler.extractDominantArgb(pixels)?.let { Color(it) }
            }.getOrNull()
        }

        if (extracted != null) {
            ArtworkSeedCache.put(logoUrl, extracted)
            resolvedColor = extracted
        }
    }

    return resolvedColor
}
