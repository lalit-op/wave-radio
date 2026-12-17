package com.example.playback

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

/**
 * Authoritative centralized playback states for Wave Radio.
 * Shared across Full Player, Mini-Player, Home, Stations, Favourites,
 * Android Media Notification, Lock Screen, and Bluetooth controls.
 */
enum class WavePlaybackState(val displayLabel: String) {
    IDLE("Ready"),
    CONNECTING("Connecting..."),
    BUFFERING("Buffering..."),
    PLAYING("LIVE"),
    PAUSED("Paused"),
    RECONNECTING("Reconnecting..."),
    SWITCHING_STATION("Switching..."),
    STATION_UNAVAILABLE("Station Unavailable"),
    NETWORK_UNAVAILABLE("Network Unavailable"),
    PLAYBACK_FAILED("Playback Failed"),
    EXPLICITLY_STOPPED("Stopped");

    val isLoadingOrRecovering: Boolean
        get() = this == CONNECTING ||
            this == BUFFERING ||
            this == RECONNECTING ||
            this == SWITCHING_STATION

    val isRecoverableFailure: Boolean
        get() = this == STATION_UNAVAILABLE ||
            this == NETWORK_UNAVAILABLE ||
            this == PLAYBACK_FAILED

    val shouldKeepNotificationAlive: Boolean
        get() = this != IDLE && this != EXPLICITLY_STOPPED
}

/**
 * Live diagnostic telemetry for the Media3 MediaSession and playback lifecycle,
 * surfaced in Settings -> Advanced -> Media Session Diagnostics.
 */
data class PlaybackSessionDiagnostics(
    val serviceAlive: Boolean = false,
    val sessionActive: Boolean = false,
    val playerInitialized: Boolean = false,
    val notificationRecoverableMode: Boolean = false,
    val activeStationId: Int = -1,
    val activeStationName: String = "",
    val activeStationCategory: String = "",
    val activeStreamUrl: String = "",
    val playbackState: WavePlaybackState = WavePlaybackState.IDLE,
    val lastErrorReason: String = "",
    val lastErrorCode: Int = 0,
    val lastErrorTimestamp: Long = 0L,
    val retryAttempt: Int = 0,
    val maxRetries: Int = PlaybackRecoveryPolicy.MAX_RECOVERY_ATTEMPTS,
    val stationSwitchCount: Int = 0,
    val audioSessionId: Int = 0,
    val playerCreationCount: Int = 0
)

/**
 * Persisted playback, notification, appearance, and UX preferences.
 * Every field maps directly to a real, functional setting saved immediately.
 */
data class WavePlaybackPreferences(
    val audioQuality: String = "HIGH", // AUTO, HIGH, STANDARD, DATA_SAVER
    val backgroundPlaybackEnabled: Boolean = true,
    val autoReconnectEnabled: Boolean = true,
    val resumeLastStationOnLaunch: Boolean = true,
    val autoSkipFailedStation: Boolean = false,
    val audioFocusEnabled: Boolean = true,
    val bluetoothControlsEnabled: Boolean = true,
    val showNotificationArtwork: Boolean = true,
    val showFavoriteInNotification: Boolean = true,
    val lockScreenControlsEnabled: Boolean = true,
    val persistentSessionOnFailure: Boolean = true,
    val compactStationCards: Boolean = false,
    val reduceAnimations: Boolean = false
) {
    companion object {
        private const val PREF_AUDIO_QUALITY = "audio_stream_quality"
        private const val PREF_BACKGROUND_PLAYBACK = "pref_background_playback"
        private const val PREF_AUTO_RECONNECT = "pref_auto_reconnect"
        private const val PREF_RESUME_LAST = "auto_play_on_launch"
        private const val PREF_AUTO_SKIP_FAILED = "pref_auto_skip_failed"
        private const val PREF_AUDIO_FOCUS = "pref_audio_focus"
        private const val PREF_BLUETOOTH_CONTROLS = "pref_bluetooth_controls"
        private const val PREF_NOTIF_ARTWORK = "pref_notif_artwork"
        private const val PREF_NOTIF_FAVORITE = "pref_notif_favorite"
        private const val PREF_LOCKSCREEN_CONTROLS = "pref_lockscreen_controls"
        private const val PREF_PERSISTENT_SESSION = "pref_persistent_session_on_failure"
        private const val PREF_COMPACT_CARDS = "pref_compact_station_cards"
        private const val PREF_REDUCE_ANIMATIONS = "pref_reduce_animations"

        fun load(prefs: SharedPreferences): WavePlaybackPreferences {
            return WavePlaybackPreferences(
                audioQuality = prefs.getString(PREF_AUDIO_QUALITY, "HIGH") ?: "HIGH",
                backgroundPlaybackEnabled = prefs.getBoolean(PREF_BACKGROUND_PLAYBACK, true),
                autoReconnectEnabled = prefs.getBoolean(PREF_AUTO_RECONNECT, true),
                resumeLastStationOnLaunch = prefs.getBoolean(PREF_RESUME_LAST, true),
                autoSkipFailedStation = prefs.getBoolean(PREF_AUTO_SKIP_FAILED, false),
                audioFocusEnabled = prefs.getBoolean(PREF_AUDIO_FOCUS, true),
                bluetoothControlsEnabled = prefs.getBoolean(PREF_BLUETOOTH_CONTROLS, true),
                showNotificationArtwork = prefs.getBoolean(PREF_NOTIF_ARTWORK, true),
                showFavoriteInNotification = prefs.getBoolean(PREF_NOTIF_FAVORITE, true),
                lockScreenControlsEnabled = prefs.getBoolean(PREF_LOCKSCREEN_CONTROLS, true),
                persistentSessionOnFailure = prefs.getBoolean(PREF_PERSISTENT_SESSION, true),
                compactStationCards = prefs.getBoolean(PREF_COMPACT_CARDS, false),
                reduceAnimations = prefs.getBoolean(PREF_REDUCE_ANIMATIONS, false)
            )
        }

        fun save(prefs: SharedPreferences, value: WavePlaybackPreferences) {
            prefs.edit()
                .putString(PREF_AUDIO_QUALITY, value.audioQuality)
                .putBoolean(PREF_BACKGROUND_PLAYBACK, value.backgroundPlaybackEnabled)
                .putBoolean(PREF_AUTO_RECONNECT, value.autoReconnectEnabled)
                .putBoolean(PREF_RESUME_LAST, value.resumeLastStationOnLaunch)
                .putBoolean(PREF_AUTO_SKIP_FAILED, value.autoSkipFailedStation)
                .putBoolean(PREF_AUDIO_FOCUS, value.audioFocusEnabled)
                .putBoolean(PREF_BLUETOOTH_CONTROLS, value.bluetoothControlsEnabled)
                .putBoolean(PREF_NOTIF_ARTWORK, value.showNotificationArtwork)
                .putBoolean(PREF_NOTIF_FAVORITE, value.showFavoriteInNotification)
                .putBoolean(PREF_LOCKSCREEN_CONTROLS, value.lockScreenControlsEnabled)
                .putBoolean(PREF_PERSISTENT_SESSION, value.persistentSessionOnFailure)
                .putBoolean(PREF_COMPACT_CARDS, value.compactStationCards)
                .putBoolean(PREF_REDUCE_ANIMATIONS, value.reduceAnimations)
                .apply()
        }
    }
}

/**
 * Callbacks registered by MainViewModel so notification, lock-screen, and Bluetooth
 * commands execute through the unified intelligent playback & recovery pipeline.
 */
interface WaveTransportDelegate {
    fun onNextStationRequested()
    fun onPreviousStationRequested()
    fun onRetryCurrentStationRequested()
    fun onToggleCurrentFavoriteRequested()
    fun onExplicitStopRequested()
}

/**
 * Process-scoped reactive coordinator bridging PlaybackService (Media3 MediaSessionService)
 * and MainViewModel / UI screens so every surface observes the single source of truth.
 */
object WavePlaybackCoordinator {

    private val switchGenerationCounter = AtomicLong(0L)

    private val _playbackState = MutableStateFlow(WavePlaybackState.IDLE)
    val playbackState: StateFlow<WavePlaybackState> = _playbackState.asStateFlow()

    private val _diagnostics = MutableStateFlow(PlaybackSessionDiagnostics())
    val diagnostics: StateFlow<PlaybackSessionDiagnostics> = _diagnostics.asStateFlow()

    private val _preferences = MutableStateFlow(WavePlaybackPreferences())
    val preferences: StateFlow<WavePlaybackPreferences> = _preferences.asStateFlow()

    private val _currentStationIsFavorite = MutableStateFlow(false)
    val currentStationIsFavorite: StateFlow<Boolean> = _currentStationIsFavorite.asStateFlow()

    @Volatile
    var transportDelegate: WaveTransportDelegate? = null

    @Volatile
    var onRawPlayerError: ((stationId: Int, error: androidx.media3.common.PlaybackException) -> Unit)? = null

    @Volatile
    private var preferencesLoaded: Boolean = false

    fun loadPreferences(context: Context, forceReload: Boolean = false): WavePlaybackPreferences {
        if (preferencesLoaded && !forceReload) {
            return _preferences.value
        }
        val prefs = context.applicationContext.getSharedPreferences("wavecast_prefs", Context.MODE_PRIVATE)
        val loaded = WavePlaybackPreferences.load(prefs)
        _preferences.value = loaded
        preferencesLoaded = true
        return loaded
    }

    fun updatePreferences(context: Context, transform: (WavePlaybackPreferences) -> WavePlaybackPreferences): WavePlaybackPreferences {
        val prefs = context.applicationContext.getSharedPreferences("wavecast_prefs", Context.MODE_PRIVATE)
        val updated = transform(_preferences.value)
        _preferences.value = updated
        WavePlaybackPreferences.save(prefs, updated)
        return updated
    }

    fun nextSwitchGeneration(): Long {
        val gen = switchGenerationCounter.incrementAndGet()
        _diagnostics.update { it.copy(stationSwitchCount = it.stationSwitchCount + 1) }
        return gen
    }

    fun currentSwitchGeneration(): Long = switchGenerationCounter.get()

    fun setPlaybackState(
        state: WavePlaybackState,
        errorReason: String? = null,
        errorCode: Int? = null,
        retryAttempt: Int? = null
    ) {
        _playbackState.value = state
        _diagnostics.update { cur ->
            val clearError = state == WavePlaybackState.PLAYING ||
                state == WavePlaybackState.IDLE ||
                state == WavePlaybackState.EXPLICITLY_STOPPED
            cur.copy(
                playbackState = state,
                notificationRecoverableMode = state.isRecoverableFailure,
                lastErrorReason = when {
                    errorReason != null -> errorReason
                    clearError -> ""
                    else -> cur.lastErrorReason
                },
                lastErrorCode = when {
                    errorCode != null -> errorCode
                    clearError -> 0
                    else -> cur.lastErrorCode
                },
                lastErrorTimestamp = if (!errorReason.isNullOrBlank()) System.currentTimeMillis() else cur.lastErrorTimestamp,
                retryAttempt = retryAttempt ?: if (clearError) 0 else cur.retryAttempt
            )
        }
    }

    fun updateActiveStationInfo(
        stationId: Int,
        stationName: String,
        category: String,
        streamUrl: String
    ) {
        _diagnostics.update {
            it.copy(
                activeStationId = stationId,
                activeStationName = stationName,
                activeStationCategory = category,
                activeStreamUrl = streamUrl
            )
        }
    }

    fun setCurrentStationFavorite(isFavorite: Boolean) {
        _currentStationIsFavorite.value = isFavorite
    }

    fun updateServiceLifecycle(
        serviceAlive: Boolean? = null,
        sessionActive: Boolean? = null,
        playerInitialized: Boolean? = null,
        audioSessionId: Int? = null,
        incrementPlayerCreations: Boolean = false
    ) {
        _diagnostics.update { cur ->
            cur.copy(
                serviceAlive = serviceAlive ?: cur.serviceAlive,
                sessionActive = sessionActive ?: cur.sessionActive,
                playerInitialized = playerInitialized ?: cur.playerInitialized,
                audioSessionId = audioSessionId ?: cur.audioSessionId,
                playerCreationCount = if (incrementPlayerCreations) cur.playerCreationCount + 1 else cur.playerCreationCount
            )
        }
    }
}
