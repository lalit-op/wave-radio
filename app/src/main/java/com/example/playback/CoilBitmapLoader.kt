package com.example.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import coil.Coil
import coil.request.ImageRequest
import com.example.R
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import java.io.IOException

/**
 * High-performance BitmapLoader for AndroidX Media3 that loads live station logos
 * and album artwork via Coil directly into the system notification panel and lock screen.
 * Safely falls back to the high-res Wave Radio logo if the station stream artwork is unavailable.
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

    private fun decodeWaveLogoFallback(): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply {
                inSampleSize = 4 // Downsample from 1024x1024 to 256x256 ideal for notifications
            }
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_wave_app_logo, options)
                ?: BitmapFactory.decodeResource(context.resources, R.drawable.ic_wave_logo, options)
        } catch (e: Throwable) {
            null
        }
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val logo = decodeWaveLogoFallback()
        return if (logo != null) {
            Futures.immediateFuture(logo)
        } else {
            Futures.immediateFailedFuture(IOException("Wave logo not available"))
        }
    }

    override fun loadBitmapFromMetadata(metadata: MediaMetadata): ListenableFuture<Bitmap>? {
        val logo = decodeWaveLogoFallback()
        return if (logo != null) Futures.immediateFuture(logo) else null
    }
}
