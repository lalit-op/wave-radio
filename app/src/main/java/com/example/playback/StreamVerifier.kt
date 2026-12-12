package com.example.playback

import android.util.Log
import com.example.data.Station
import com.example.data.StreamStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

data class StreamProbeResult(
    val url: String,
    val status: StreamStatus,
    val note: String,
    val resolvedStreamUrl: String = url,
    val detectedFormat: String = "",
    val checkedAt: Long = System.currentTimeMillis()
)

data class StationHealthResult(
    val stationId: Int,
    val bestUrl: String,
    val updatedAlternates: List<String>,
    val status: StreamStatus,
    val note: String,
    val repaired: Boolean,
    val checkedAt: Long = System.currentTimeMillis()
)

/**
 * Real, bounded audio stream health checker & playlist (M3U / PLS / HLS) resolver.
 * Never trusts HTTP 200 alone and never relies exclusively on HEAD requests:
 * performs bounded GET reads inspecting headers, HLS manifests, PLS/M3U playlists,
 * audio MIME types, and binary audio frame signatures while rejecting HTML pages,
 * expired tokens, unsupported protocols, and timeouts.
 */
class StreamVerifier(
    private val httpClient: OkHttpClient = defaultClient()
) {
    private val concurrencyGate = Semaphore(permits = MAX_CONCURRENT_CHECKS)

    suspend fun probeUrl(url: String): StreamProbeResult = withContext(Dispatchers.IO) {
        val trimmed = url.trim()
        val now = System.currentTimeMillis()
        if (trimmed.isBlank()) {
            return@withContext StreamProbeResult(trimmed, StreamStatus.PLAYBACK_FAILED, "Empty URL", checkedAt = now)
        }

        val lower = trimmed.lowercase()
        if (lower.startsWith("rtmp://") || lower.startsWith("rtsp://") || lower.startsWith("mms://")) {
            return@withContext StreamProbeResult(
                url = trimmed,
                status = StreamStatus.UNSUPPORTED,
                note = "Unsupported streaming protocol",
                checkedAt = now
            )
        }
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return@withContext StreamProbeResult(
                url = trimmed,
                status = StreamStatus.UNSUPPORTED,
                note = "Non-HTTP stream URL",
                checkedAt = now
            )
        }

        concurrencyGate.withPermit {
            try {
                val request = Request.Builder()
                    .url(trimmed)
                    .get()
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) WaveRadio/2.0 ExoPlayer")
                    .header("Accept", "*/*")
                    .header("Icy-MetaData", "1")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val code = response.code
                    val contentType = (response.header("Content-Type") ?: "").lowercase()
                    val icyHeader = response.header("icy-name") ?: response.header("icy-br")

                    if (code == 401 || code == 403) {
                        return@withPermit StreamProbeResult(
                            url = trimmed,
                            status = StreamStatus.TEMPORARILY_UNAVAILABLE,
                            note = "Expired streaming token or forbidden (HTTP $code)",
                            checkedAt = now
                        )
                    }
                    if (code !in 200..299) {
                        return@withPermit StreamProbeResult(
                            url = trimmed,
                            status = StreamStatus.TEMPORARILY_UNAVAILABLE,
                            note = "Stream returned HTTP $code",
                            checkedAt = now
                        )
                    }

                    val body = response.body ?: return@withPermit StreamProbeResult(
                        url = trimmed,
                        status = StreamStatus.PLAYBACK_FAILED,
                        note = "Empty response body",
                        checkedAt = now
                    )

                    val buffer = ByteArray(4096)
                    val bytesRead = try {
                        body.byteStream().read(buffer)
                    } catch (_: IOException) {
                        -1
                    }
                    if (bytesRead <= 0) {
                        return@withPermit StreamProbeResult(
                            url = trimmed,
                            status = StreamStatus.PLAYBACK_FAILED,
                            note = "No audio bytes received",
                            checkedAt = now
                        )
                    }

                    val sampleText = String(buffer, 0, minOf(bytesRead, 2048), Charsets.UTF_8)
                    val trimmedHead = sampleText.trimStart().lowercase()

                    // Reject HTML pages masquerading as streams
                    if (contentType.contains("text/html") ||
                        trimmedHead.startsWith("<!doctype html") ||
                        trimmedHead.startsWith("<html") ||
                        trimmedHead.contains("<head>")
                    ) {
                        return@withPermit StreamProbeResult(
                            url = trimmed,
                            status = StreamStatus.PLAYBACK_FAILED,
                            note = "HTML webpage returned instead of audio",
                            checkedAt = now
                        )
                    }

                    // Validate HLS playlist (.m3u8)
                    val isHls = lower.contains(".m3u8") ||
                        contentType.contains("mpegurl") ||
                        contentType.contains("vnd.apple.mpegurl")
                    if (isHls) {
                        return@withPermit if (trimmedHead.contains("#extm3u") || trimmedHead.contains("#ext-x-")) {
                            StreamProbeResult(
                                url = trimmed,
                                status = StreamStatus.VERIFIED_WORKING,
                                note = "Valid HLS playlist verified",
                                detectedFormat = "HLS",
                                checkedAt = now
                            )
                        } else {
                            StreamProbeResult(
                                url = trimmed,
                                status = StreamStatus.PLAYBACK_FAILED,
                                note = "Invalid HLS manifest content",
                                checkedAt = now
                            )
                        }
                    }

                    // Resolve PLS playlist (.pls)
                    if (lower.endsWith(".pls") || contentType.contains("scpls") || trimmedHead.contains("[playlist]")) {
                        val extracted = extractUrlFromPls(sampleText)
                        return@withPermit if (extracted != null) {
                            StreamProbeResult(
                                url = trimmed,
                                status = StreamStatus.VERIFIED_WORKING,
                                note = "Valid PLS playlist resolved",
                                resolvedStreamUrl = extracted,
                                detectedFormat = "PLS",
                                checkedAt = now
                            )
                        } else {
                            StreamProbeResult(
                                url = trimmed,
                                status = StreamStatus.PLAYBACK_FAILED,
                                note = "PLS playlist contains no stream URL",
                                checkedAt = now
                            )
                        }
                    }

                    // Resolve plain M3U playlist (.m3u, non-HLS)
                    if (lower.endsWith(".m3u") || (trimmedHead.startsWith("#extm3u") && !trimmedHead.contains("#ext-x-"))) {
                        val extracted = extractUrlFromM3u(sampleText)
                        return@withPermit if (extracted != null) {
                            StreamProbeResult(
                                url = trimmed,
                                status = StreamStatus.VERIFIED_WORKING,
                                note = "Valid M3U playlist resolved",
                                resolvedStreamUrl = extracted,
                                detectedFormat = "M3U",
                                checkedAt = now
                            )
                        } else {
                            StreamProbeResult(
                                url = trimmed,
                                status = StreamStatus.PLAYBACK_FAILED,
                                note = "M3U playlist contains no stream URL",
                                checkedAt = now
                            )
                        }
                    }

                    // Check Shoutcast/Icecast headers, audio MIME types, or binary audio frame headers
                    val hasAudioMime = contentType.startsWith("audio/") ||
                        contentType.contains("application/ogg") ||
                        contentType.contains("application/octet-stream") ||
                        contentType.contains("aac") ||
                        contentType.contains("mpeg") ||
                        contentType.contains("opus")
                    val hasBinaryAudioSignature = hasAudioMagicBytes(buffer, bytesRead)

                    if (icyHeader != null || hasAudioMime || hasBinaryAudioSignature) {
                        val fmt = when {
                            contentType.contains("aac") -> "AAC"
                            contentType.contains("mpeg") || contentType.contains("mp3") -> "MP3"
                            contentType.contains("ogg") || contentType.contains("opus") -> "OGG"
                            else -> "AUDIO"
                        }
                        return@withPermit StreamProbeResult(
                            url = trimmed,
                            status = StreamStatus.VERIFIED_WORKING,
                            note = "Verified live audio ($fmt)",
                            detectedFormat = fmt,
                            checkedAt = now
                        )
                    }

                    // Reject JSON/XML error documents
                    if (trimmedHead.startsWith("{") || trimmedHead.startsWith("<?xml")) {
                        return@withPermit StreamProbeResult(
                            url = trimmed,
                            status = StreamStatus.PLAYBACK_FAILED,
                            note = "Non-audio API response received",
                            checkedAt = now
                        )
                    }

                    StreamProbeResult(
                        url = trimmed,
                        status = StreamStatus.UNSUPPORTED,
                        note = "Unsupported content-type: ${contentType.ifBlank { "unknown" }}",
                        checkedAt = now
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SocketTimeoutException) {
                StreamProbeResult(
                    url = trimmed,
                    status = StreamStatus.TEMPORARILY_UNAVAILABLE,
                    note = "Connection timeout",
                    checkedAt = now
                )
            } catch (_: UnknownHostException) {
                StreamProbeResult(
                    url = trimmed,
                    status = StreamStatus.TEMPORARILY_UNAVAILABLE,
                    note = "Network unreachable or DNS failure",
                    checkedAt = now
                )
            } catch (e: Exception) {
                Log.d(TAG, "Stream probe error for $trimmed: ${e.message}")
                StreamProbeResult(
                    url = trimmed,
                    status = StreamStatus.TEMPORARILY_UNAVAILABLE,
                    note = e.localizedMessage?.take(80) ?: "Connection failed",
                    checkedAt = now
                )
            }
        }
    }

    /**
     * Resolves .pls or .m3u playlist URLs into a direct playable stream URL for ExoPlayer.
     * Leaves direct audio streams and .m3u8 HLS URLs untouched.
     */
    suspend fun resolvePlayableUrl(url: String): String {
        val lower = url.trim().lowercase()
        if (!lower.endsWith(".pls") && !lower.endsWith(".m3u")) return url.trim()
        val probe = probeUrl(url)
        return probe.resolvedStreamUrl.ifBlank { url.trim() }
    }

    /**
     * Verifies a single station; if its primary URL fails, automatically probes its
     * alternative URLs and promotes the first verified working replacement.
     */
    suspend fun verifyStation(station: Station): StationHealthResult {
        val candidates = station.allCandidateUrls()
        if (candidates.isEmpty()) {
            return StationHealthResult(
                stationId = station.id,
                bestUrl = station.url,
                updatedAlternates = station.alternateUrls,
                status = StreamStatus.PLAYBACK_FAILED,
                note = "No stream URL available",
                repaired = false
            )
        }

        val primary = candidates.first()
        val primaryProbe = probeUrl(primary)
        if (primaryProbe.status == StreamStatus.VERIFIED_WORKING) {
            return StationHealthResult(
                stationId = station.id,
                bestUrl = primary,
                updatedAlternates = candidates.drop(1),
                status = StreamStatus.VERIFIED_WORKING,
                note = primaryProbe.note,
                repaired = false,
                checkedAt = primaryProbe.checkedAt
            )
        }

        // Primary failed -> test alternates
        for (alt in candidates.drop(1)) {
            val altProbe = probeUrl(alt)
            if (altProbe.status == StreamStatus.VERIFIED_WORKING) {
                val reorderedAlts = candidates.filterNot { it == alt }
                return StationHealthResult(
                    stationId = station.id,
                    bestUrl = alt,
                    updatedAlternates = reorderedAlts,
                    status = StreamStatus.VERIFIED_WORKING,
                    note = "Repaired with alternate • ${altProbe.note}",
                    repaired = true,
                    checkedAt = altProbe.checkedAt
                )
            }
        }

        return StationHealthResult(
            stationId = station.id,
            bestUrl = primary,
            updatedAlternates = candidates.drop(1),
            status = primaryProbe.status,
            note = primaryProbe.note,
            repaired = false,
            checkedAt = primaryProbe.checkedAt
        )
    }

    /**
     * Runs controlled batch verification with bounded concurrency and progress reporting.
     */
    suspend fun verifyBatch(
        stations: List<Station>,
        onResult: (StationHealthResult, completed: Int, total: Int) -> Unit
    ): List<StationHealthResult> = coroutineScope {
        val total = stations.size
        var completed = 0
        val lock = Any()
        stations.map { station ->
            async(Dispatchers.IO) {
                val result = verifyStation(station)
                val currentDone = synchronized(lock) {
                    completed++
                    completed
                }
                onResult(result, currentDone, total)
                result
            }
        }.awaitAll()
    }

    companion object {
        private const val TAG = "StreamVerifier"
        private const val MAX_CONCURRENT_CHECKS = 6

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        fun extractUrlFromPls(content: String): String? {
            return content.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.startsWith("File", ignoreCase = true) && it.contains("=") }
                ?.substringAfter("=")
                ?.trim()
                ?.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
        }

        fun extractUrlFromM3u(content: String): String? {
            return content.lineSequence()
                .map { it.trim() }
                .firstOrNull { line ->
                    line.isNotEmpty() && !line.startsWith("#") &&
                        (line.startsWith("http://", ignoreCase = true) || line.startsWith("https://", ignoreCase = true))
                }
        }

        private fun hasAudioMagicBytes(buf: ByteArray, len: Int): Boolean {
            if (len < 4) return false
            val b0 = buf[0].toInt() and 0xFF
            val b1 = buf[1].toInt() and 0xFF
            val b2 = buf[2].toInt() and 0xFF
            val b3 = buf[3].toInt() and 0xFF
            // ID3 tag ("ID3")
            if (b0 == 0x49 && b1 == 0x44 && b2 == 0x33) return true
            // OggS ("OggS")
            if (b0 == 0x4F && b1 == 0x67 && b2 == 0x67 && b3 == 0x53) return true
            // MP3 / AAC ADTS frame sync (0xFF 0xE0+)
            if (b0 == 0xFF && (b1 and 0xE0) == 0xE0) return true
            // FLAC ("fLaC")
            if (b0 == 0x66 && b1 == 0x4C && b2 == 0x61 && b3 == 0x43) return true
            return false
        }
    }
}
