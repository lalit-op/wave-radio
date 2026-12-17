package com.example.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import coil.Coil
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import com.example.ui.StationFallbackStyle
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * High-performance Media3 BitmapLoader backed by the shared WaveRadioApp Coil cache.
 * - Prefers memory & disk cached station logos for instant notification/lock-screen updates.
 * - Never returns hardware bitmaps (which crash RemoteViews / system notification shade).
 * - Generates a clean deterministic station initials fallback bitmap when no image is available.
 */
@OptIn(UnstableApi::class)
class CoilBitmapLoader(private val context: Context) : BitmapLoader {

    override fun supportsMimeType(mimeType: String): Boolean = true

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        return try {
            val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size)
            if (bitmap != null) {
                Futures.immediateFuture(bitmap)
            } else {
                Futures.immediateFailedFuture(IllegalArgumentException("Could not decode bitmap data"))
            }
        } catch (e: Exception) {
            Futures.immediateFailedFuture(e)
        }
    }

    private fun decodeAppLogoFallback(): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply { inSampleSize = 1 }
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_notification_app_logo, options)
                ?: BitmapFactory.decodeResource(context.resources, R.drawable.ic_wave_app_logo, options)
        } catch (_: Throwable) {
            null
        }
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        val request = ImageRequest.Builder(context)
            .data(uri)
            .allowHardware(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .size(512, 512)
            .target(
                onSuccess = { drawable ->
                    val raw = (drawable as? BitmapDrawable)?.bitmap
                        ?: drawable.toBitmap(512, 512, Bitmap.Config.ARGB_8888)
                    val safe = if (raw.config == Bitmap.Config.HARDWARE) {
                        raw.copy(Bitmap.Config.ARGB_8888, false)
                    } else {
                        raw
                    }
                    future.set(safe)
                },
                onError = {
                    val fallback = decodeAppLogoFallback()
                    if (fallback != null) {
                        future.set(fallback)
                    } else {
                        future.setException(IOException("Failed to load artwork from $uri"))
                    }
                }
            )
            .build()
        Coil.imageLoader(context).enqueue(request)
        return future
    }

    override fun loadBitmapFromMetadata(metadata: MediaMetadata): ListenableFuture<Bitmap>? {
        val prefs = WavePlaybackCoordinator.preferences.value
        if (!prefs.showNotificationArtwork) {
            val fallback = decodeAppLogoFallback()
            return if (fallback != null) Futures.immediateFuture(fallback) else null
        }

        metadata.artworkData?.let { data ->
            return decodeBitmap(data)
        }

        val uri = metadata.artworkUri
        if (uri != null && uri.toString().isNotBlank()) {
            return loadBitmap(uri)
        }

        val title = metadata.title?.toString().orEmpty()
        val category = metadata.genre?.toString()
            ?: metadata.subtitle?.toString()
            ?: "Radio"
        if (title.isNotBlank()) {
            return Futures.immediateFuture(generateStationFallbackBitmap(title, category))
        }

        val fallback = decodeAppLogoFallback()
        return if (fallback != null) Futures.immediateFuture(fallback) else null
    }

    companion object {
        /**
         * Renders a crisp 512x512 deterministic station-initials fallback bitmap matching
         * Wave Radio's in-app StationFallbackStyle palette so the notification panel never
         * displays blank containers or stale artwork from a previous station.
         */
        fun generateStationFallbackBitmap(stationName: String, category: String): Bitmap {
            val size = 512
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            val initials = StationFallbackStyle.extractInitials(stationName)
            val hash = kotlin.math.abs(stationName.lowercase().hashCode())
            val palettes = arrayOf(
                intArrayOf(Color.parseColor("#FF7A00"), Color.parseColor("#B5179E")),
                intArrayOf(Color.parseColor("#00B4D8"), Color.parseColor("#4361EE")),
                intArrayOf(Color.parseColor("#7209B7"), Color.parseColor("#F72585")),
                intArrayOf(Color.parseColor("#00C853"), Color.parseColor("#0097A7")),
                intArrayOf(Color.parseColor("#FF5722"), Color.parseColor("#C2185B")),
                intArrayOf(Color.parseColor("#3F51B5"), Color.parseColor("#00ACC1"))
            )
            val pair = palettes[hash % palettes.size]

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, size.toFloat(), size.toFloat(),
                    pair[0], pair[1],
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 48f, 48f, bgPaint)

            // Subtle dark vignette for high text legibility
            val veilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(65, 9, 9, 14)
            }
            canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 48f, 48f, veilPaint)

            // Centered station initials
            val initialsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 188f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val fm = initialsPaint.fontMetrics
            val textY = size * 0.48f - (fm.ascent + fm.descent) / 2f
            canvas.drawText(initials, size / 2f, textY, initialsPaint)

            // Subtle category tag pill at bottom (clearly generated, never posing as official logo)
            val tag = category.ifBlank { "RADIO" }.uppercase().take(16)
            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(225, 255, 255, 255)
                textSize = 32f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                letterSpacing = 0.08f
            }
            canvas.drawText(tag, size / 2f, size * 0.80f, tagPaint)

            return bmp
        }

        fun bitmapToPngBytes(bitmap: Bitmap): ByteArray {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
            return stream.toByteArray()
        }
    }
}
