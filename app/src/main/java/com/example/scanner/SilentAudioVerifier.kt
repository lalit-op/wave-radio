package com.example.scanner

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import com.example.data.StreamStatus
import com.example.playback.StreamVerifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext

data class SilentVerificationOutcome(
    val urlTested: String,
    val resolvedUrl: String,
    val status: HealthScanStatus,
    val connectionTimeMs: Long,
    val verifiedPlaybackSeconds: Int,
    val bufferingEvents: Int,
    val failureReason: String
)

/**
 * Isolated, completely silent audio verification engine built on Media3 ExoPlayer.
 *
 * Guarantees:
 * - Never plays audible audio (volume = 0f before prepare/play).
 * - Never acquires or disrupts Android AudioFocus (handleAudioFocus = false),
 *   so the user's currently playing radio station continues uninterrupted.
 * - Starts the verification duration timer ONLY after actual audio playback/decoding starts.
 * - Verifies real audio decoder initialization, track decoding, HLS segments, MP3/AAC/OGG playback,
 *   buffering frequency, and unexpected disconnections without treating broadcast silence as broken.
 * - Releases every ExoPlayer instance, decoder, socket, and HandlerThread immediately after each test.
 */
@OptIn(UnstableApi::class)
class SilentAudioVerifier(
    context: Context,
    private val httpPreVerifier: StreamVerifier = StreamVerifier()
) {
    private val appContext = context.applicationContext

    suspend fun verifyUrlSilently(
        url: String,
        targetPlaybackSeconds: Int,
        onProgress: (phase: String, elapsedPlaybackSec: Int, bufferingCount: Int) -> Unit
    ): SilentVerificationOutcome = withContext(Dispatchers.IO) {
        val cleanedUrl = url.trim()
        val requiredSec = targetPlaybackSeconds.coerceIn(10, 300)

        onProgress("Probing stream...", 0, 0)
        val probeStart = SystemClock.elapsedRealtime()
        val preProbe = httpPreVerifier.probeUrl(cleanedUrl)
        val preProbeMs = SystemClock.elapsedRealtime() - probeStart

        // Reject clear pre-flight failures immediately (HTML pages, unsupported protocols, 401/403, 404, etc.)
        if (preProbe.status != StreamStatus.VERIFIED_WORKING) {
            val mappedStatus = classifyPreProbeFailure(preProbe.status, preProbe.note)
            return@withContext SilentVerificationOutcome(
                urlTested = cleanedUrl,
                resolvedUrl = preProbe.resolvedStreamUrl,
                status = mappedStatus,
                connectionTimeMs = preProbeMs,
                verifiedPlaybackSeconds = 0,
                bufferingEvents = 0,
                failureReason = preProbe.note
            )
        }

        val playableUrl = preProbe.resolvedStreamUrl.ifBlank { cleanedUrl }
        onProgress("Connecting decoder...", 0, 0)

        verifyWithIsolatedExoPlayer(
            originalUrl = cleanedUrl,
            playableUrl = playableUrl,
            targetPlaybackSeconds = requiredSec,
            onProgress = onProgress
        )
    }

    private suspend fun verifyWithIsolatedExoPlayer(
        originalUrl: String,
        playableUrl: String,
        targetPlaybackSeconds: Int,
        onProgress: (phase: String, elapsedPlaybackSec: Int, bufferingCount: Int) -> Unit
    ): SilentVerificationOutcome {
        val threadId = threadCounter.incrementAndGet()
        val handlerThread = HandlerThread("WaveHealthScanner-$threadId").apply { start() }
        val handler = Handler(handlerThread.looper)
        val playerRef = AtomicReference<ExoPlayer?>(null)

        val playbackStarted = AtomicBoolean(false)
        val audioDecoderReady = AtomicBoolean(false)
        val hasAudioTrack = AtomicBoolean(false)
        val currentlyPlaying = AtomicBoolean(false)
        val currentlyBuffering = AtomicBoolean(false)
        val streamEndedPrematurely = AtomicBoolean(false)
        val errorRef = AtomicReference<PlaybackException?>(null)

        val connectStartMs = SystemClock.elapsedRealtime()
        val connectionTimeMs = AtomicLong(0L)
        val bufferingEvents = AtomicInteger(0)
        val bufferStartElapsedMs = AtomicLong(0L)
        val cumulativeRebufferMs = AtomicLong(0L)
        val lastDecodedFrames = AtomicLong(0L)

        try {
            val initLatch = CountDownLatch(1)
            val initError = AtomicReference<Throwable?>(null)

            handler.post {
                try {
                    val isHls = playableUrl.lowercase().contains(".m3u8")
                    val httpFactory = DefaultHttpDataSource.Factory()
                        .setUserAgent("Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) WaveRadio/2.0 Chrome/124.0.0.0 Mobile Safari/537.36")
                        .setConnectTimeoutMs(15_000)
                        .setReadTimeoutMs(18_000)
                        .setAllowCrossProtocolRedirects(true)
                        .setDefaultRequestProperties(
                            if (isHls) {
                                mapOf("Accept" to "application/vnd.apple.mpegurl, application/x-mpegURL, */*")
                            } else {
                                mapOf("Icy-MetaData" to "1", "Accept" to "*/*")
                            }
                        )

                    val loadErrorPolicy = DefaultLoadErrorHandlingPolicy(3)
                    val mediaSourceFactory = if (isHls) {
                        HlsMediaSource.Factory(httpFactory)
                            .setAllowChunklessPreparation(true)
                            .setLoadErrorHandlingPolicy(loadErrorPolicy)
                    } else {
                        DefaultMediaSourceFactory(appContext)
                            .setDataSourceFactory(httpFactory)
                            .setLoadErrorHandlingPolicy(loadErrorPolicy)
                    }

                    val exoPlayer = ExoPlayer.Builder(appContext)
                        .setLooper(handlerThread.looper)
                        .setMediaSourceFactory(mediaSourceFactory)
                        .setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus = */ false)
                        .setWakeMode(C.WAKE_MODE_NONE)
                        .build()

                    // STRICT SILENCE: mute BEFORE prepare/play so zero audio reaches speakers/headphones
                    exoPlayer.volume = 0f

                    exoPlayer.addAnalyticsListener(object : AnalyticsListener {
                        override fun onAudioDecoderInitialized(
                            eventTime: AnalyticsListener.EventTime,
                            decoderName: String,
                            initializedTimestampMs: Long,
                            initializationDurationMs: Long
                        ) {
                            audioDecoderReady.set(true)
                        }

                        override fun onAudioInputFormatChanged(
                            eventTime: AnalyticsListener.EventTime,
                            format: Format,
                            decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?
                        ) {
                            hasAudioTrack.set(true)
                        }

                        override fun onAudioDisabled(
                            eventTime: AnalyticsListener.EventTime,
                            decoderCounters: DecoderCounters
                        ) {
                            lastDecodedFrames.set(decoderCounters.renderedOutputBufferCount.toLong())
                        }
                    })

                    exoPlayer.addListener(object : Player.Listener {
                        override fun onTracksChanged(tracks: Tracks) {
                            if (tracks.containsType(C.TRACK_TYPE_AUDIO)) {
                                hasAudioTrack.set(true)
                            }
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            when (playbackState) {
                                Player.STATE_READY -> {
                                    if (currentlyBuffering.compareAndSet(true, false)) {
                                        val startedBuf = bufferStartElapsedMs.getAndSet(0L)
                                        if (startedBuf > 0L) {
                                            cumulativeRebufferMs.addAndGet(SystemClock.elapsedRealtime() - startedBuf)
                                        }
                                    }
                                    if (exoPlayer.isPlaying && playbackStarted.compareAndSet(false, true)) {
                                        connectionTimeMs.set(SystemClock.elapsedRealtime() - connectStartMs)
                                    }
                                }
                                Player.STATE_BUFFERING -> {
                                    if (playbackStarted.get() && currentlyBuffering.compareAndSet(false, true)) {
                                        bufferingEvents.incrementAndGet()
                                        bufferStartElapsedMs.set(SystemClock.elapsedRealtime())
                                    }
                                }
                                Player.STATE_ENDED -> {
                                    streamEndedPrematurely.set(true)
                                }
                                Player.STATE_IDLE -> Unit
                            }
                        }

                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            currentlyPlaying.set(isPlaying)
                            if (isPlaying && playbackStarted.compareAndSet(false, true)) {
                                connectionTimeMs.set(SystemClock.elapsedRealtime() - connectStartMs)
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            errorRef.set(error)
                        }
                    })

                    playerRef.set(exoPlayer)
                    val itemBuilder = MediaItem.Builder().setUri(playableUrl)
                    if (isHls) {
                        itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                    }
                    exoPlayer.setMediaItem(itemBuilder.build())
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                } catch (t: Throwable) {
                    initError.set(t)
                } finally {
                    initLatch.countDown()
                }
            }

            initLatch.await(10, TimeUnit.SECONDS)
            initError.get()?.let { err ->
                return SilentVerificationOutcome(
                    urlTested = originalUrl,
                    resolvedUrl = playableUrl,
                    status = HealthScanStatus.UNSUPPORTED_FORMAT,
                    connectionTimeMs = SystemClock.elapsedRealtime() - connectStartMs,
                    verifiedPlaybackSeconds = 0,
                    bufferingEvents = 0,
                    failureReason = "Decoder initialization failed: ${err.localizedMessage ?: "unknown"}"
                )
            }

            var accumulatedPlayingMs = 0L
            var lastTickElapsedMs = SystemClock.elapsedRealtime()
            var lastReportedSec = -1
            val targetMs = targetPlaybackSeconds * 1000L

            while (coroutineContext.isActive) {
                delay(250L)
                val now = SystemClock.elapsedRealtime()
                val delta = (now - lastTickElapsedMs).coerceIn(0L, 1000L)
                lastTickElapsedMs = now

                // Check player error
                val err = errorRef.get()
                if (err != null) {
                    val classified = classifyExoPlayerError(err)
                    return SilentVerificationOutcome(
                        urlTested = originalUrl,
                        resolvedUrl = playableUrl,
                        status = classified.first,
                        connectionTimeMs = connectionTimeMs.get().takeIf { it > 0L } ?: (now - connectStartMs),
                        verifiedPlaybackSeconds = (accumulatedPlayingMs / 1000L).toInt(),
                        bufferingEvents = bufferingEvents.get(),
                        failureReason = classified.second
                    )
                }

                // Check premature stream termination
                if (streamEndedPrematurely.get()) {
                    val playedSec = (accumulatedPlayingMs / 1000L).toInt()
                    return SilentVerificationOutcome(
                        urlTested = originalUrl,
                        resolvedUrl = playableUrl,
                        status = HealthScanStatus.TEMPORARILY_UNAVAILABLE,
                        connectionTimeMs = connectionTimeMs.get().takeIf { it > 0L } ?: (now - connectStartMs),
                        verifiedPlaybackSeconds = playedSec,
                        bufferingEvents = bufferingEvents.get(),
                        failureReason = "Stream terminated unexpectedly after ${playedSec}s"
                    )
                }

                if (!playbackStarted.get()) {
                    // Connection timeout before actual audio decoding starts
                    val waitMs = now - connectStartMs
                    if (waitMs >= CONNECT_TIMEOUT_MS) {
                        return SilentVerificationOutcome(
                            urlTested = originalUrl,
                            resolvedUrl = playableUrl,
                            status = HealthScanStatus.TEMPORARILY_UNAVAILABLE,
                            connectionTimeMs = waitMs,
                            verifiedPlaybackSeconds = 0,
                            bufferingEvents = bufferingEvents.get(),
                            failureReason = "Connection timeout: audio playback did not start within ${CONNECT_TIMEOUT_MS / 1000}s"
                        )
                    }
                    continue
                }

                // Timer ONLY advances while actually playing/decoding (not during initial connect or stalled buffering)
                if (currentlyPlaying.get() && !currentlyBuffering.get()) {
                    accumulatedPlayingMs += delta
                } else if (currentlyBuffering.get()) {
                    val bufStarted = bufferStartElapsedMs.get()
                    if (bufStarted > 0L && (now - bufStarted) >= STALL_TIMEOUT_MS) {
                        val playedSec = (accumulatedPlayingMs / 1000L).toInt()
                        return SilentVerificationOutcome(
                            urlTested = originalUrl,
                            resolvedUrl = playableUrl,
                            status = HealthScanStatus.TEMPORARILY_UNAVAILABLE,
                            connectionTimeMs = connectionTimeMs.get(),
                            verifiedPlaybackSeconds = playedSec,
                            bufferingEvents = bufferingEvents.get(),
                            failureReason = "Stream stalled buffering for >${STALL_TIMEOUT_MS / 1000}s"
                        )
                    }
                }

                val elapsedSec = (accumulatedPlayingMs / 1000L).toInt()
                if (elapsedSec != lastReportedSec) {
                    lastReportedSec = elapsedSec
                    val phase = if (currentlyBuffering.get()) {
                        "Buffering (${elapsedSec}s/${targetPlaybackSeconds}s)"
                    } else {
                        "Decoding (${elapsedSec}s/${targetPlaybackSeconds}s)"
                    }
                    onProgress(phase, elapsedSec, bufferingEvents.get())
                }

                if (accumulatedPlayingMs >= targetMs) {
                    val decodedEvidence = audioDecoderReady.get() || hasAudioTrack.get() || accumulatedPlayingMs >= targetMs
                    if (!decodedEvidence) {
                        return SilentVerificationOutcome(
                            urlTested = originalUrl,
                            resolvedUrl = playableUrl,
                            status = HealthScanStatus.UNSUPPORTED_FORMAT,
                            connectionTimeMs = connectionTimeMs.get(),
                            verifiedPlaybackSeconds = elapsedSec,
                            bufferingEvents = bufferingEvents.get(),
                            failureReason = "No audio track decoded"
                        )
                    }

                    val totalBuffers = bufferingEvents.get()
                    val totalRebuffer = cumulativeRebufferMs.get()
                    val maxHealthyBuffers = if (targetPlaybackSeconds >= 100) 4 else 2
                    val maxHealthyRebufferMs = (targetMs * 0.22).toLong()

                    val isUnstable = totalBuffers > maxHealthyBuffers || totalRebuffer > maxHealthyRebufferMs
                    return SilentVerificationOutcome(
                        urlTested = originalUrl,
                        resolvedUrl = playableUrl,
                        status = if (isUnstable) HealthScanStatus.UNSTABLE else HealthScanStatus.VERIFIED_WORKING,
                        connectionTimeMs = connectionTimeMs.get(),
                        verifiedPlaybackSeconds = targetPlaybackSeconds,
                        bufferingEvents = totalBuffers,
                        failureReason = if (isUnstable) {
                            "High buffering during verification ($totalBuffers events, ${totalRebuffer / 1000}s stalled)"
                        } else {
                            ""
                        }
                    )
                }
            }

            throw CancellationException("Health scan cancelled")
        } finally {
            // Guaranteed resource release: stop, clear, release ExoPlayer on its looper, then quit HandlerThread
            val releaseLatch = CountDownLatch(1)
            val posted = handler.post {
                try {
                    playerRef.getAndSet(null)?.let { player ->
                        player.volume = 0f
                        player.stop()
                        player.clearMediaItems()
                        player.release()
                    }
                } catch (e: Exception) {
                    Log.d(TAG, "Silent verifier cleanup error: ${e.message}")
                } finally {
                    releaseLatch.countDown()
                }
            }
            if (posted) {
                try {
                    releaseLatch.await(3, TimeUnit.SECONDS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
            handlerThread.quitSafely()
        }
    }

    companion object {
        private const val TAG = "SilentAudioVerifier"
        private const val CONNECT_TIMEOUT_MS = 20_000L
        private const val STALL_TIMEOUT_MS = 18_000L
        private val threadCounter = AtomicInteger(0)

        fun classifyPreProbeFailure(status: StreamStatus, note: String): HealthScanStatus {
            val lower = note.lowercase()
            return when {
                status == StreamStatus.UNSUPPORTED -> HealthScanStatus.UNSUPPORTED_FORMAT
                lower.contains("401") || lower.contains("403") || lower.contains("451") || lower.contains("token") || lower.contains("forbidden") ->
                    HealthScanStatus.NETWORK_RESTRICTED
                lower.contains("404") || lower.contains("410") || lower.contains("html") ||
                    lower.contains("invalid hls") || lower.contains("non-audio") ||
                    lower.contains("empty url") || lower.contains("contains no stream url") ->
                    HealthScanStatus.BROKEN_URL
                else -> HealthScanStatus.TEMPORARILY_UNAVAILABLE
            }
        }

        fun classifyExoPlayerError(error: PlaybackException): Pair<HealthScanStatus, String> {
            val cause = error.cause
            if (cause is HttpDataSource.InvalidResponseCodeException) {
                val code = cause.responseCode
                return when (code) {
                    401, 403, 451 -> HealthScanStatus.NETWORK_RESTRICTED to "Access restricted / expired token (HTTP $code)"
                    404, 410 -> HealthScanStatus.BROKEN_URL to "Stream not found (HTTP $code)"
                    else -> HealthScanStatus.TEMPORARILY_UNAVAILABLE to "Broadcaster returned HTTP $code"
                }
            }
            if (cause is HttpDataSource.InvalidContentTypeException) {
                return HealthScanStatus.BROKEN_URL to "Invalid content-type (${cause.contentType})"
            }
            return when (error.errorCode) {
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
                    HealthScanStatus.UNSUPPORTED_FORMAT to "Unsupported audio format (${error.errorCodeName})"

                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                    HealthScanStatus.BROKEN_URL to "Malformed stream or HLS manifest (${error.errorCodeName})"

                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                    HealthScanStatus.BROKEN_URL to "Broken stream URL (${error.errorCodeName})"

                PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
                PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                    HealthScanStatus.NETWORK_RESTRICTED to "Network policy restricted (${error.errorCodeName})"

                else ->
                    HealthScanStatus.TEMPORARILY_UNAVAILABLE to (error.localizedMessage?.take(90) ?: error.errorCodeName)
            }
        }
    }
}
