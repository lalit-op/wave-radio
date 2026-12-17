package com.example

import com.example.playback.PlaybackRecoveryPolicy
import com.example.playback.WavePlaybackCoordinator
import com.example.playback.WavePlaybackPreferences
import com.example.playback.WavePlaybackState
import com.example.ui.settings.SettingsDestination
import com.example.ui.settings.SettingsSearchIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit verification suite for the Wave Radio persistent media notification architecture,
 * centralized playback state machine, intelligent bounded recovery policy, and
 * reorganized searchable Settings index.
 */
class WavePlaybackUpgradeTest {

    @Test
    fun persistentSessionPreservedWhenBrokenStationEntersIdle() {
        // Scenario 2: Switching from working station -> broken station
        // ExoPlayer transitions to STATE_IDLE on PlaybackException, while MediaItem remains set
        // and recoverableFailureState = STATION_UNAVAILABLE.
        val preserved = PlaybackRecoveryPolicy.shouldPreserveRecoverableSession(
            wrappedPlaybackStateIsIdle = true,
            hasCurrentMediaItem = true,
            isExplicitlyStopped = false,
            isTransitioningOrRecovering = false,
            recoverableFailureState = WavePlaybackState.STATION_UNAVAILABLE,
            persistentSessionPreferenceEnabled = true
        )
        assertTrue("Notification session MUST remain preserved on recoverable failure", preserved)
    }

    @Test
    fun persistentSessionPreservedDuringRapidStationSwitching() {
        val preserved = PlaybackRecoveryPolicy.shouldPreserveRecoverableSession(
            wrappedPlaybackStateIsIdle = true,
            hasCurrentMediaItem = true,
            isExplicitlyStopped = false,
            isTransitioningOrRecovering = true,
            recoverableFailureState = null,
            persistentSessionPreferenceEnabled = false
        )
        assertTrue("Session MUST remain alive while switching/connecting", preserved)
    }

    @Test
    fun explicitStopTerminatesPersistentSessionCleanly() {
        val preserved = PlaybackRecoveryPolicy.shouldPreserveRecoverableSession(
            wrappedPlaybackStateIsIdle = true,
            hasCurrentMediaItem = true,
            isExplicitlyStopped = true,
            isTransitioningOrRecovering = false,
            recoverableFailureState = WavePlaybackState.STATION_UNAVAILABLE,
            persistentSessionPreferenceEnabled = true
        )
        assertFalse("Explicit user stop MUST allow session dismissal", preserved)
    }

    @Test
    fun airStationFailurePrioritizesImmediateAkashvaniRefresh() {
        // Scenario 5: Expired Akashvani URL must trigger immediate GitHub refresh FIRST
        val decision = PlaybackRecoveryPolicy.decide(
            PlaybackRecoveryPolicy.RecoveryInput(
                stationName = "Akashvani Vividh Bharati",
                isAirStation = true,
                airAlreadyRefreshed = false,
                candidateUrls = listOf("https://expired.air/stream.m3u8", "https://backup.air/stream.m3u8"),
                currentCandidateIndex = 0,
                recoveryAttemptsSoFar = 0,
                isNetworkConnected = true,
                failureKind = PlaybackRecoveryPolicy.FailureKind.HTTP_OR_SERVER_ERROR,
                rawReason = "HTTP 403 Forbidden",
                autoReconnectEnabled = true,
                autoSkipEnabled = false
            )
        )
        assertTrue(decision is PlaybackRecoveryPolicy.RecoveryDecision.RefreshAkashvaniAndRetry)
        assertEquals(0L, (decision as PlaybackRecoveryPolicy.RecoveryDecision.RefreshAkashvaniAndRetry).backoffMs)
    }

    @Test
    fun nonAirStationFallsBackToAlternateUrlBeforeDeclaringUnavailable() {
        val decision = PlaybackRecoveryPolicy.decide(
            PlaybackRecoveryPolicy.RecoveryInput(
                stationName = "Bollywood Retro FM",
                isAirStation = false,
                airAlreadyRefreshed = false,
                candidateUrls = listOf("https://primary.broken/stream", "https://alt.working/stream"),
                currentCandidateIndex = 0,
                recoveryAttemptsSoFar = 0,
                isNetworkConnected = true,
                failureKind = PlaybackRecoveryPolicy.FailureKind.HTTP_OR_SERVER_ERROR,
                rawReason = "HTTP 404 Not Found",
                autoReconnectEnabled = true,
                autoSkipEnabled = false
            )
        )
        assertTrue(decision is PlaybackRecoveryPolicy.RecoveryDecision.SwitchToAlternateUrl)
        val alt = decision as PlaybackRecoveryPolicy.RecoveryDecision.SwitchToAlternateUrl
        assertEquals(1, alt.nextCandidateIndex)
        assertEquals("https://alt.working/stream", alt.url)
    }

    @Test
    fun offlineDeviceTransitionsDirectlyToNetworkUnavailableWithoutAutoSkip() {
        // Scenario 4: Network disconnect -> NETWORK_UNAVAILABLE, never silently skips station
        val decision = PlaybackRecoveryPolicy.decide(
            PlaybackRecoveryPolicy.RecoveryInput(
                stationName = "Radio Mirchi",
                isAirStation = false,
                airAlreadyRefreshed = false,
                candidateUrls = listOf("https://a/stream", "https://b/stream"),
                currentCandidateIndex = 0,
                recoveryAttemptsSoFar = 0,
                isNetworkConnected = false,
                failureKind = PlaybackRecoveryPolicy.FailureKind.NETWORK_OFFLINE,
                rawReason = "No internet",
                autoReconnectEnabled = true,
                autoSkipEnabled = true
            )
        )
        assertTrue(decision is PlaybackRecoveryPolicy.RecoveryDecision.Exhausted)
        val ex = decision as PlaybackRecoveryPolicy.RecoveryDecision.Exhausted
        assertEquals(WavePlaybackState.NETWORK_UNAVAILABLE, ex.finalState)
        assertFalse("Must NOT auto-skip when device is offline", ex.shouldAutoSkipNext)
    }

    @Test
    fun boundedRetriesPreventInfiniteLoopsAndRespectDefaultAutoSkipOff() {
        val defaultPrefs = WavePlaybackPreferences()
        assertFalse("Auto-skip failed station must default to OFF", defaultPrefs.autoSkipFailedStation)
        assertTrue("Persistent session on failure must default to ON", defaultPrefs.persistentSessionOnFailure)

        val decision = PlaybackRecoveryPolicy.decide(
            PlaybackRecoveryPolicy.RecoveryInput(
                stationName = "Broken Radio",
                isAirStation = false,
                airAlreadyRefreshed = true,
                candidateUrls = listOf("https://broken/stream"),
                currentCandidateIndex = 0,
                recoveryAttemptsSoFar = PlaybackRecoveryPolicy.MAX_RECOVERY_ATTEMPTS,
                isNetworkConnected = true,
                failureKind = PlaybackRecoveryPolicy.FailureKind.TIMEOUT_OR_IO,
                rawReason = "Connection timeout",
                autoReconnectEnabled = true,
                autoSkipEnabled = defaultPrefs.autoSkipFailedStation
            )
        )
        assertTrue(decision is PlaybackRecoveryPolicy.RecoveryDecision.Exhausted)
        val ex = decision as PlaybackRecoveryPolicy.RecoveryDecision.Exhausted
        assertEquals(WavePlaybackState.STATION_UNAVAILABLE, ex.finalState)
        assertFalse(ex.shouldAutoSkipNext)
    }

    @Test
    fun exponentialBackoffIsBounded() {
        val d1 = PlaybackRecoveryPolicy.backoffDelayMs(1)
        val d2 = PlaybackRecoveryPolicy.backoffDelayMs(2)
        val d3 = PlaybackRecoveryPolicy.backoffDelayMs(3)
        val d10 = PlaybackRecoveryPolicy.backoffDelayMs(10)
        assertTrue(d1 > 0L)
        assertTrue(d2 > d1)
        assertTrue(d3 >= d2)
        assertTrue(d10 <= PlaybackRecoveryPolicy.MAX_BACKOFF_MS)
    }

    @Test
    fun rapidSwitchGenerationIsStrictlyMonotonic() {
        val g1 = WavePlaybackCoordinator.nextSwitchGeneration()
        val g2 = WavePlaybackCoordinator.nextSwitchGeneration()
        val g3 = WavePlaybackCoordinator.nextSwitchGeneration()
        assertTrue(g2 > g1 && g3 > g2)
        assertEquals(g3, WavePlaybackCoordinator.currentSwitchGeneration())
    }

    @Test
    fun playbackStateFlagsAccuratelySeparatePlayingLoadingFailureAndStop() {
        assertFalse(WavePlaybackState.PLAYING.isRecoverableFailure)
        assertFalse(WavePlaybackState.PLAYING.isLoadingOrRecovering)
        assertTrue(WavePlaybackState.PLAYING.shouldKeepNotificationAlive)

        assertTrue(WavePlaybackState.CONNECTING.isLoadingOrRecovering)
        assertTrue(WavePlaybackState.RECONNECTING.isLoadingOrRecovering)
        assertTrue(WavePlaybackState.SWITCHING_STATION.isLoadingOrRecovering)

        assertTrue(WavePlaybackState.STATION_UNAVAILABLE.isRecoverableFailure)
        assertTrue(WavePlaybackState.STATION_UNAVAILABLE.shouldKeepNotificationAlive)
        assertTrue(WavePlaybackState.NETWORK_UNAVAILABLE.isRecoverableFailure)
        assertTrue(WavePlaybackState.PLAYBACK_FAILED.isRecoverableFailure)

        assertFalse(WavePlaybackState.EXPLICITLY_STOPPED.shouldKeepNotificationAlive)
        assertFalse(WavePlaybackState.IDLE.shouldKeepNotificationAlive)
    }

    @Test
    fun reorganizedSettingsCoversAllEightCategoriesAndSearchNavigatesAccurately() {
        assertEquals(8, SettingsSearchIndex.topLevelCategories.size)

        val notifMatches = SettingsSearchIndex.search("notification")
        assertTrue(notifMatches.any { it.destination == SettingsDestination.NOTIFICATIONS_MEDIA })

        val scannerMatches = SettingsSearchIndex.search("scanner")
        assertTrue(scannerMatches.any { it.destination == SettingsDestination.TOOL_HEALTH_SCANNER })

        val logoMatches = SettingsSearchIndex.search("logo")
        assertTrue(logoMatches.any { it.destination == SettingsDestination.TOOL_LOGO_MANAGER })

        val airMatches = SettingsSearchIndex.search("akashvani")
        assertTrue(airMatches.any { it.destination == SettingsDestination.TOOL_AKASHVANI_SYNC })

        val diagMatches = SettingsSearchIndex.search("media session")
        assertTrue(diagMatches.any { it.destination == SettingsDestination.ADVANCED_DIAGNOSTICS })
    }
}
