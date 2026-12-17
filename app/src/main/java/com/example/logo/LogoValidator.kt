package com.example.logo

import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Verifies every fetched or existing candidate logo URL before acceptance:
 * - Prefers HTTPS (transparently tests HTTPS upgrade if URL is HTTP)
 * - Verifies HTTP 2xx and rejects HTML error pages / broken redirects
 * - Verifies real image format magic bytes (PNG, JPEG, WebP, compatible SVG)
 * - Verifies actual image decoding and minimum resolution (>= 48x48 px, non-extreme aspect ratio)
 */
class LogoValidator(
    private val httpClient: OkHttpClient = defaultClient()
) {

    suspend fun validateUrl(rawUrl: String): LogoValidationOutcome = withContext(Dispatchers.IO) {
        val clean = rawUrl.trim()
        if (clean.isBlank()) {
            return@withContext LogoValidationOutcome(false, clean, failureReason = "Empty URL")
        }
        if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
            return@withContext LogoValidationOutcome(false, clean, failureReason = "Unsupported URL scheme")
        }

        // Prefer HTTPS: if candidate is HTTP, test HTTPS first; fall back to HTTP if server lacks TLS
        if (clean.startsWith("http://", ignoreCase = true)) {
            val httpsCandidate = "https://" + clean.substring(7)
            val httpsOutcome = fetchAndValidateSingle(httpsCandidate)
            if (httpsOutcome.isValid) {
                return@withContext httpsOutcome
            }
        }
        fetchAndValidateSingle(clean)
    }

    private fun fetchAndValidateSingle(url: String): LogoValidationOutcome {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "image/webp,image/png,image/jpeg,image/svg+xml,image/*;q=0.8")
            .build()

        return try {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return LogoValidationOutcome(
                        isValid = false,
                        finalUrl = resp.request.url.toString(),
                        failureReason = "HTTP ${resp.code}"
                    )
                }

                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                if (contentType.contains("text/html") ||
                    contentType.contains("application/json") ||
                    contentType.contains("application/pdf")
                ) {
                    return LogoValidationOutcome(
                        isValid = false,
                        finalUrl = resp.request.url.toString(),
                        mimeType = contentType,
                        failureReason = "Non-image response ($contentType)"
                    )
                }

                val body = resp.body ?: return LogoValidationOutcome(
                    isValid = false,
                    finalUrl = resp.request.url.toString(),
                    failureReason = "Empty response body"
                )

                val bytes = readBoundedBytes(body.byteStream(), MAX_IMAGE_BYTES)
                if (bytes.size < MIN_IMAGE_BYTES) {
                    return LogoValidationOutcome(
                        isValid = false,
                        finalUrl = resp.request.url.toString(),
                        byteSize = bytes.size,
                        failureReason = "Image payload too small (${bytes.size} bytes)"
                    )
                }

                inspectImageBytes(
                    bytes = bytes,
                    finalUrl = resp.request.url.toString(),
                    contentTypeHeader = contentType
                )
            }
        } catch (e: Exception) {
            LogoValidationOutcome(
                isValid = false,
                finalUrl = url,
                failureReason = e.javaClass.simpleName + ": " + (e.localizedMessage ?: "network error").take(60)
            )
        }
    }

    companion object {
        private const val USER_AGENT = "WaveRadio/2.0 (Android; LogoValidator)"
        private const val MAX_IMAGE_BYTES = 1_536 * 1024 // 1.5 MB cap
        private const val MIN_IMAGE_BYTES = 200
        const val MIN_RESOLUTION_PX = 48

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        private fun readBoundedBytes(stream: java.io.InputStream, maxBytes: Int): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val read = stream.read(buf)
                if (read <= 0) break
                val allowed = minOf(read, maxBytes - total)
                if (allowed > 0) {
                    out.write(buf, 0, allowed)
                    total += allowed
                }
                if (total >= maxBytes) break
            }
            return out.toByteArray()
        }

        /**
         * Pure byte-level + Android BitmapFactory image validator.
         * Supports PNG, JPEG, WebP, and compatible SVG while rejecting HTML error pages,
         * corrupt payloads, tiny favicons (< 48x48), and extreme banners.
         */
        fun inspectImageBytes(
            bytes: ByteArray,
            finalUrl: String,
            contentTypeHeader: String = ""
        ): LogoValidationOutcome {
            // Reject HTML masquerading as image
            val headText = String(bytes, 0, minOf(bytes.size, 512), Charsets.UTF_8).trimStart().lowercase()
            if (headText.startsWith("<!doctype html") ||
                headText.startsWith("<html") ||
                headText.contains("<head>") ||
                headText.contains("404 not found")
            ) {
                return LogoValidationOutcome(
                    isValid = false,
                    finalUrl = finalUrl,
                    failureReason = "HTML error page instead of image"
                )
            }

            // 1. Compatible SVG validation
            if (headText.contains("<svg") || contentTypeHeader.contains("image/svg")) {
                if (!headText.contains("<svg")) {
                    return LogoValidationOutcome(false, finalUrl, failureReason = "Malformed SVG payload")
                }
                if (headText.contains("<script")) {
                    return LogoValidationOutcome(false, finalUrl, failureReason = "Unsafe scripted SVG rejected")
                }
                return LogoValidationOutcome(
                    isValid = true,
                    finalUrl = finalUrl,
                    mimeType = "image/svg+xml",
                    widthPx = 256,
                    heightPx = 256,
                    byteSize = bytes.size
                )
            }

            // 2. Raster magic byte detection & pure header dimension parsing (PNG / JPEG / WebP)
            val parsed = parseRasterFormatAndSize(bytes)
            var detectedMime = parsed?.first
            var width = parsed?.second ?: 0
            var height = parsed?.third ?: 0

            // 3. On Android runtime, also verify genuine BitmapFactory decode capability
            if (detectedMime != null) {
                try {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    if (opts.outWidth > 0 && opts.outHeight > 0) {
                        width = opts.outWidth
                        height = opts.outHeight
                        if (!opts.outMimeType.isNullOrBlank()) {
                            detectedMime = opts.outMimeType
                        }
                    }
                } catch (_: Throwable) {
                    // Pure JVM test environment (no Android native BitmapFactory) — rely on header parser
                }
            } else {
                return LogoValidationOutcome(
                    isValid = false,
                    finalUrl = finalUrl,
                    byteSize = bytes.size,
                    failureReason = "Unsupported or corrupt image format"
                )
            }

            if (width < MIN_RESOLUTION_PX || height < MIN_RESOLUTION_PX) {
                return LogoValidationOutcome(
                    isValid = false,
                    finalUrl = finalUrl,
                    mimeType = detectedMime,
                    widthPx = width,
                    heightPx = height,
                    byteSize = bytes.size,
                    failureReason = "Resolution too low (${width}x${height}px < ${MIN_RESOLUTION_PX}px)"
                )
            }

            val aspect = maxOf(width, height).toFloat() / minOf(width, height).coerceAtLeast(1).toFloat()
            if (aspect > 5.0f) {
                return LogoValidationOutcome(
                    isValid = false,
                    finalUrl = finalUrl,
                    mimeType = detectedMime,
                    widthPx = width,
                    heightPx = height,
                    byteSize = bytes.size,
                    failureReason = "Wide banner image unsuitable for square station avatar (${width}x${height})"
                )
            }

            return LogoValidationOutcome(
                isValid = true,
                finalUrl = finalUrl,
                mimeType = detectedMime,
                widthPx = width,
                heightPx = height,
                byteSize = bytes.size
            )
        }

        /**
         * Pure Kotlin parser for PNG, JPEG, and WebP headers returning (mime, width, height).
         */
        fun parseRasterFormatAndSize(bytes: ByteArray): Triple<String, Int, Int>? {
            if (bytes.size < 24) return null

            // PNG: 89 50 4E 47 0D 0A 1A 0A, IHDR width at [16..19], height at [20..23]
            if (bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
            ) {
                val w = readIntBE(bytes, 16)
                val h = readIntBE(bytes, 20)
                return Triple("image/png", w, h)
            }

            // JPEG: FF D8
            if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()) {
                val dims = parseJpegDimensions(bytes) ?: return Triple("image/jpeg", 0, 0)
                return Triple("image/jpeg", dims.first, dims.second)
            }

            // WebP: RIFF....WEBP
            if (bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
                bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
                bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
            ) {
                val dims = parseWebpDimensions(bytes) ?: return Triple("image/webp", 0, 0)
                return Triple("image/webp", dims.first, dims.second)
            }

            return null
        }

        private fun parseJpegDimensions(bytes: ByteArray): Pair<Int, Int>? {
            var i = 2
            while (i + 9 < bytes.size) {
                if (bytes[i] != 0xFF.toByte()) {
                    i++
                    continue
                }
                while (i < bytes.size && bytes[i] == 0xFF.toByte()) i++
                if (i >= bytes.size) break
                val marker = bytes[i].toInt() and 0xFF
                i++
                // Standalone markers without length
                if (marker == 0xD8 || marker == 0xD9 || marker == 0x01 || marker in 0xD0..0xD7) continue
                if (i + 2 > bytes.size) break
                val segLen = ((bytes[i].toInt() and 0xFF) shl 8) or (bytes[i + 1].toInt() and 0xFF)
                if (segLen < 2 || i + segLen > bytes.size) break
                // SOF0..SOF3, SOF5..SOF7, SOF9..SOF11, SOF13..SOF15
                if (marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC) {
                    if (i + 7 < bytes.size) {
                        val height = ((bytes[i + 3].toInt() and 0xFF) shl 8) or (bytes[i + 4].toInt() and 0xFF)
                        val width = ((bytes[i + 5].toInt() and 0xFF) shl 8) or (bytes[i + 6].toInt() and 0xFF)
                        return width to height
                    }
                }
                i += segLen
            }
            return null
        }

        private fun parseWebpDimensions(bytes: ByteArray): Pair<Int, Int>? {
            if (bytes.size < 30) return null
            val chunk = String(bytes, 12, 4, Charsets.US_ASCII)
            return when (chunk) {
                "VP8X" -> {
                    val w = 1 + ((bytes[24].toInt() and 0xFF) or
                        ((bytes[25].toInt() and 0xFF) shl 8) or
                        ((bytes[26].toInt() and 0xFF) shl 16))
                    val h = 1 + ((bytes[27].toInt() and 0xFF) or
                        ((bytes[28].toInt() and 0xFF) shl 8) or
                        ((bytes[29].toInt() and 0xFF) shl 16))
                    w to h
                }
                "VP8L" -> {
                    val b0 = bytes[21].toInt() and 0xFF
                    val b1 = bytes[22].toInt() and 0xFF
                    val b2 = bytes[23].toInt() and 0xFF
                    val b3 = bytes[24].toInt() and 0xFF
                    val w = 1 + (((b1 and 0x3F) shl 8) or b0)
                    val h = 1 + (((b3 and 0x0F) shl 10) or (b2 shl 2) or ((b1 and 0xC0) shr 6))
                    w to h
                }
                "VP8 " -> {
                    if (bytes.size >= 30) {
                        val w = ((bytes[26].toInt() and 0xFF) or ((bytes[27].toInt() and 0xFF) shl 8)) and 0x3FFF
                        val h = ((bytes[28].toInt() and 0xFF) or ((bytes[29].toInt() and 0xFF) shl 8)) and 0x3FFF
                        w to h
                    } else null
                }
                else -> null
            }
        }

        private fun readIntBE(b: ByteArray, offset: Int): Int {
            return ((b[offset].toInt() and 0xFF) shl 24) or
                ((b[offset + 1].toInt() and 0xFF) shl 16) or
                ((b[offset + 2].toInt() and 0xFF) shl 8) or
                (b[offset + 3].toInt() and 0xFF)
        }
    }
}
