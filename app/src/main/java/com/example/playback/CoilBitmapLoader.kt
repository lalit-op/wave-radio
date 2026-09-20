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
 * BitmapLoader for AndroidX Media3 that loads live station logos and artwork
 * directly for the Android system media notification, lock screen, and system media controls.
 * Always delivers the real station-specific artwork/logo, falling back safely if unavailable.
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

    private fun decodeFallback(): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply {
                inSampleSize = 1
            }
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_notification_app_logo, options)
                ?: BitmapFactory.decodeResource(context.resources, R.drawable.ic_wave_app_logo, options)
                ?: BitmapFactory.decodeResource(context.resources, R.drawable.wave_radio_logo, options)
        } catch (e: Throwable) {
            null
        }
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        val request = ImageRequest.Builder(context)
            .data(uri)
            .allowHardware(false) // Media notification bitmaps MUST NOT be hardware bitmaps
            .size(512, 512)
            .target(
                onSuccess = { drawable ->
                    val raw = (drawable as? BitmapDrawable)?.bitmap
                        ?: drawable.toBitmap(512, 512, Bitmap.Config.ARGB_8888)
                    future.set(raw)
                },
                onError = {
                    val fallback = decodeFallback()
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
        metadata.artworkData?.let { data ->
            return decodeBitmap(data)
        }

        val uri = metadata.artworkUri
        if (uri != null) {
            return loadBitmap(uri)
        }

        val fallback = decodeFallback()
        return if (fallback != null) {
            Futures.immediateFuture(fallback)
        } else {
            null
        }
    }
}

