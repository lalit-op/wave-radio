package com.example.playback

import kotlin.math.min

/**
 * Pure, unit-testable playback recovery & error classification engine.
 * Guarantees:
 * - Bounded retry attempts (never infinite loops)
 * - Exponential backoff for transient network/server glitches
 * - Priority Akashvani live URL refresh for AIR stations
 * - Alternative stream fallback before declaring Station Unavailable
 * - Never auto-skips stations unless explicitly enabled by user preference
 */
object PlaybackRecoveryPolicy {

    const val MAX_RECOVERY_ATTEMPTS = 4
    const val PLAYBACK_CONNECT_TIMEOUT_MS = 15_000L
    const val BASE_BACKOFF_MS = 1_200L
    const val MAX_BACKOFF_MS = 6_000L

    enum class FailureKind {
        NETWORK_OFFLINE,
        UNSUPPORTED_FORMAT,
        HTTP_OR_SERVER_ERROR,
        TIMEOUT_OR_IO,
        UNKNOWN
    }

    sealed class RecoveryDecision {
        data class RefreshAkashvaniAndRetry(val backoffMs: Long) : RecoveryDecision()
        data class SwitchToAlternateUrl(val nextCandidateIndex: Int, val url: String, val backoffMs: Long) : RecoveryDecision()
        data class RetrySameUrlWithBackoff(val backoffMs: Long) : RecoveryDecision()
        data class Exhausted(
            val finalState: WavePlaybackState,
            val userFacingMessage: String,
            val shouldAutoSkipNext: Boolean
        ) : RecoveryDecision()
    }

    data class RecoveryInput(
        val stationName: String,
        val isAirStation: Boolean,
        val airAlreadyRefreshed: Boolean,
        val candidateUrls: List<String>,
        val currentCandidateIndex: Int,
        val recoveryAttemptsSoFar: Int,
        val isNetworkConnected: Boolean,
        val failureKind: FailureKind,
        val rawReason: String,
        val autoReconnectEnabled: Boolean,
        val autoSkipEnabled: Boolean
    )

    fun backoffDelayMs(attemptNumber: Int): Long {
        if (attemptNumber <= 0) return 0L
        val shift = (attemptNumber - 1).coerceIn(0, 4)
        val raw = BASE_BACKOFF_MS * (1L shl shift)
        return min(raw, MAX_BACKOFF_MS)
    }

    fun classifyError(
        isNetworkConnected: Boolean,
        errorCodeName: String,
        rawReason: String,
        isUnsupportedFormat: Boolean
    ): FailureKind {
        if (!isNetworkConnected) return FailureKind.NETWORK_OFFLINE
        if (isUnsupportedFormat) return FailureKind.UNSUPPORTED_FORMAT
        val lower = "$errorCodeName $rawReason".lowercase()
        return when {
            lower.contains("network_connection_failed") ||
                lower.contains("unknownhost") ||
                lower.contains("enetunreach") ||
                lower.contains("no internet") -> FailureKind.TIMEOUT_OR_IO
            lower.contains("http 404") ||
                lower.contains("http 403") ||
                lower.contains("http 410") ||
                lower.contains("http 5") ||
                lower.contains("bad_http_status") -> FailureKind.HTTP_OR_SERVER_ERROR
            lower.contains("timeout") ||
                lower.contains("io_") ||
                lower.contains("behind_live_window") -> FailureKind.TIMEOUT_OR_IO
            else -> FailureKind.UNKNOWN
        }
    }

    fun decide(input: RecoveryInput): RecoveryDecision {
        // 1. Offline device: fail cleanly to NETWORK_UNAVAILABLE, preserve station & session
        if (!input.isNetworkConnected || input.failureKind == FailureKind.NETWORK_OFFLINE) {
            return RecoveryDecision.Exhausted(
                finalState = WavePlaybackState.NETWORK_UNAVAILABLE,
                userFacingMessage = "Network unavailable — check your internet connection",
                shouldAutoSkipNext = false
            )
        }

        // 2. If auto-reconnect is disabled by the user, immediately report recoverable failure
        if (!input.autoReconnectEnabled) {
            return RecoveryDecision.Exhausted(
                finalState = if (input.failureKind == FailureKind.UNSUPPORTED_FORMAT) {
                    WavePlaybackState.PLAYBACK_FAILED
                } else {
                    WavePlaybackState.STATION_UNAVAILABLE
                },
                userFacingMessage = "${input.stationName} unavailable: ${input.rawReason}",
                shouldAutoSkipNext = input.autoSkipEnabled
            )
        }

        val nextAttempt = input.recoveryAttemptsSoFar + 1
        val canRetry = input.recoveryAttemptsSoFar < MAX_RECOVERY_ATTEMPTS

        // 3. Priority A: AIR stations refresh live Akashvani JSON FIRST before anything else
        if (input.isAirStation && !input.airAlreadyRefreshed && canRetry) {
            return RecoveryDecision.RefreshAkashvaniAndRetry(backoffMs = 0L)
        }

        // 4. Priority B: Try next available alternative stream URL
        val nextAltIdx = input.currentCandidateIndex + 1
        if (canRetry && nextAltIdx in input.candidateUrls.indices) {
            return RecoveryDecision.SwitchToAlternateUrl(
                nextCandidateIndex = nextAltIdx,
                url = input.candidateUrls[nextAltIdx],
                backoffMs = backoffDelayMs(nextAttempt).coerceAtMost(2_000L)
            )
        }

        // 5. Priority C: Single bounded backoff reconnect for transient IO / timeout / behind-live-window
        val isTransient = input.failureKind == FailureKind.TIMEOUT_OR_IO ||
            input.failureKind == FailureKind.UNKNOWN
        if (canRetry && isTransient && input.recoveryAttemptsSoFar < 2) {
            return RecoveryDecision.RetrySameUrlWithBackoff(
                backoffMs = backoffDelayMs(nextAttempt)
            )
        }

        // 6. All bounded recovery options exhausted -> retain station in recoverable non-playing state
        val finalState = when (input.failureKind) {
            FailureKind.NETWORK_OFFLINE -> WavePlaybackState.NETWORK_UNAVAILABLE
            FailureKind.UNSUPPORTED_FORMAT -> WavePlaybackState.PLAYBACK_FAILED
            else -> WavePlaybackState.STATION_UNAVAILABLE
        }
        val msg = when (input.failureKind) {
            FailureKind.UNSUPPORTED_FORMAT -> "${input.stationName}: unsupported audio format"
            FailureKind.HTTP_OR_SERVER_ERROR -> "${input.stationName} is currently offline (${input.rawReason})"
            else -> "${input.stationName} temporarily unavailable (${input.rawReason})"
        }
        return RecoveryDecision.Exhausted(
            finalState = finalState,
            userFacingMessage = msg,
            shouldAutoSkipNext = input.autoSkipEnabled
        )
    }

    /**
     * Authoritative rule determining whether Media3's ForwardingPlayer should preserve a
     * non-IDLE recoverable session state so Android does not cancel the notification.
     */
    fun shouldPreserveRecoverableSession(
        wrappedPlaybackStateIsIdle: Boolean,
        hasCurrentMediaItem: Boolean,
        isExplicitlyStopped: Boolean,
        isTransitioningOrRecovering: Boolean,
        recoverableFailureState: WavePlaybackState?,
        persistentSessionPreferenceEnabled: Boolean
    ): Boolean {
        if (!wrappedPlaybackStateIsIdle) return false
        if (!hasCurrentMediaItem) return false
        if (isExplicitlyStopped) return false
        if (isTransitioningOrRecovering) return true
        return persistentSessionPreferenceEnabled && recoverableFailureState != null
    }

    /**
     * Authoritative rule determining whether a freshly launched UI session should reconnect
     * to an existing Media3 session:
     * - Returns true ONLY when a genuinely active playback session is currently running
     *   (playing or playWhenReady/buffering).
     * - Returns false when the session is idle, stopped, ended, or holds a stale paused item,
     *   so fresh app launches open cleanly to Home without restoring an old paused station.
     */
    fun shouldReconnectActiveMediaSession(
        hasMediaItem: Boolean,
        isPlaying: Boolean,
        playWhenReady: Boolean,
        isBuffering: Boolean,
        isIdleOrEnded: Boolean,
        isExplicitlyStopped: Boolean
    ): Boolean {
        if (!hasMediaItem || isExplicitlyStopped || isIdleOrEnded) return false
        return isPlaying || playWhenReady || (playWhenReady && isBuffering)
    }

    /**
     * Authoritative rule for PlaybackService.onTaskRemoved():
     * - Keeps the service alive ONLY when background playback is enabled and audio is
     *   genuinely active (playing or playWhenReady).
     * - Stops the service and clears stale notifications when paused, stopped, or idle.
     */
    fun shouldKeepServiceAliveOnTaskRemoved(
        backgroundPlaybackEnabled: Boolean,
        hasMediaItem: Boolean,
        isPlaying: Boolean,
        playWhenReady: Boolean,
        isExplicitlyStopped: Boolean
    ): Boolean {
        if (!backgroundPlaybackEnabled || !hasMediaItem || isExplicitlyStopped) return false
        return isPlaying || playWhenReady
    }
}
