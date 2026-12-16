package com.example.ui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.R
import com.example.data.AkashvaniSyncService
import com.example.data.Station
import com.example.data.StationRepository
import com.example.data.StationSyncDiagnostics
import com.example.data.StreamStatus
import com.example.firebase.*
import com.example.playback.PlaybackMode
import com.example.playback.PlaybackService
import com.example.playback.WebPlaybackManager
import com.example.playback.WebSongMetadata
import com.example.scanner.ConcurrencyProfile
import com.example.scanner.ExportFilter
import com.example.scanner.ExportFormat
import com.example.scanner.RadioHealthScannerEngine
import com.example.scanner.ScanMode
import com.example.scanner.ScanTarget
import com.example.scanner.ScannerDashboardState
import com.example.scanner.ScheduleInterval
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioOutputDevice(
    val id: String,
    val name: String,
    val typeName: String,
    val iconType: String, // "speaker", "headphones", "bluetooth", "cast", "usb"
    val category: String = "builtin", // "builtin", "bluetooth", "cast"
    val status: String = "Connected",   // "Connected", "Connecting", "Paired", "Available", "Unavailable"
    val isConnected: Boolean,
    val isCurrent: Boolean,
    val signalStrength: Int = 100,
    val distance: String = "Direct",
    val batteryPercent: Int? = null,
    val isNearbyScan: Boolean = false
)

data class StreakData(
    val currentStreak: Int = 18,
    val longestStreak: Int = 42,
    val todayListeningSeconds: Long = 420L, // 7 min listened so far (out of 600s goal)
    val totalListeningSeconds: Long = 460800L, // 128 Hours = 128 * 3600
    val lastActiveDate: String = "",
    val playedStationIds: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10),
    val hasListenedNightOwl: Boolean = true,
    val hasListenedEarlyBird: Boolean = true
)

data class StreakCelebrationEvent(
    val streakDays: Int,
    val message: String = "Keep listening every day!"
)

class MainViewModel(
    private val context: Context,
    private val repository: StationRepository
) : ViewModel() {

    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences("wavecast_prefs", Context.MODE_PRIVATE)

    // Player State
    private var mediaController: MediaController? = null
    private val _playbackMode = MutableStateFlow(PlaybackMode.NATIVE)
    val playbackMode: StateFlow<PlaybackMode> = _playbackMode.asStateFlow()

    val webMetadata: StateFlow<WebSongMetadata> = WebPlaybackManager.currentMetadata
    val isWebPlaybackActive: StateFlow<Boolean> = WebPlaybackManager.isWebPlaybackActive

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackSessionSeconds = MutableStateFlow(0L)
    val playbackSessionSeconds: StateFlow<Long> = _playbackSessionSeconds.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _playbackErrorMessage = MutableStateFlow<String?>(null)
    val playbackErrorMessage: StateFlow<String?> = _playbackErrorMessage.asStateFlow()

    fun clearPlaybackError() {
        _playbackErrorMessage.value = null
    }

    private val _currentStation = MutableStateFlow<Station?>(null)
    val currentStation: StateFlow<Station?> = _currentStation.asStateFlow()

    // Stations lists & live sync diagnostics
    val stations: StateFlow<List<Station>> = repository.stations
    val favoriteStations = repository.favoriteStations
    val recentlyPlayedStations = repository.recentlyPlayedStations
    val syncDiagnostics: StateFlow<StationSyncDiagnostics> = repository.diagnostics

    // Intelligent Silent Radio Health Scanner (completely independent of main radio player)
    private val healthScanner = RadioHealthScannerEngine(context, repository)
    val scannerState: StateFlow<ScannerDashboardState> = healthScanner.state

    // Playback recovery & Akashvani sync jobs
    private var playbackJob: Job? = null
    private var playbackTimeoutJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var activeAttemptStationId: Int = -1
    private var activeCandidateUrls: List<String> = emptyList()
    private var activeCandidateIndex: Int = 0
    private var airRefreshedForAttempt: Boolean = false
    private var recoveryRetryCount: Int = 0
    private var networkLostDuringPlayback: Boolean = false

    // Search and Filters
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeCategory = MutableStateFlow("All Stations")
    val activeCategory: StateFlow<String> = _activeCategory.asStateFlow()

    // Filtered Stations (optimized for 1,600+ stations, supports all categories + Favourites + Recently Played)
    val filteredStations: StateFlow<List<Station>> = combine(
        stations,
        favoriteStations,
        recentlyPlayedStations,
        _searchQuery,
        _activeCategory
    ) { allStations, favs, recents, query, category ->
        val baseList = when (category) {
            "Favourites", "Favorites" -> favs
            "Recently Played" -> recents
            else -> allStations
        }
        val trimmedQuery = query.trim()
        baseList.filter { station ->
            val cat = station.category
            val lang = station.language
            val name = station.name
            val loc = station.location
            val matchesCategory = when (category) {
                "All", "All Channels", "All Stations", "Favourites", "Favorites", "Recently Played" -> true
                "AIR", "All India Radio" -> station.isDynamicAir ||
                    cat.equals("AIR", ignoreCase = true) ||
                    cat.contains("All India", ignoreCase = true) ||
                    name.contains("Akashvani", ignoreCase = true)
                "Music" -> !cat.contains("News", ignoreCase = true) && !cat.contains("Talk", ignoreCase = true)
                "FM Radio" -> name.contains("FM", ignoreCase = true) ||
                    cat.contains("FM", ignoreCase = true) ||
                    station.slogan.contains("FM", ignoreCase = true)
                "Bollywood" -> cat.contains("Bollywood", ignoreCase = true) ||
                    name.contains("Bollywood", ignoreCase = true)
                "Hindi", "Hindi FM" -> cat.contains("Hindi", ignoreCase = true) ||
                    lang.contains("Hindi", ignoreCase = true) ||
                    cat.contains("Bollywood", ignoreCase = true)
                "Regional Radio" -> cat.equals("Regional Radio", ignoreCase = true) ||
                    listOf("Tamil", "Telugu", "Malayalam", "Marathi", "Bengali", "Bangla", "Gujarati", "Kannada", "Bhojpuri", "North East", "Assamese", "Odia")
                        .any { r -> cat.contains(r, ignoreCase = true) || lang.contains(r, ignoreCase = true) }
                "Retro Music", "Classics & Evergreen" -> cat.contains("Retro", ignoreCase = true) ||
                    cat.contains("Classic", ignoreCase = true) ||
                    cat.contains("Evergreen", ignoreCase = true) ||
                    name.contains("Retro", ignoreCase = true) ||
                    name.contains("90s", ignoreCase = true) ||
                    name.contains("80s", ignoreCase = true) ||
                    name.contains("70s", ignoreCase = true) ||
                    name.contains("Old", ignoreCase = true)
                "Devotional", "Bhakti" -> cat.contains("Devotional", ignoreCase = true) ||
                    cat.contains("Bhakt", ignoreCase = true) ||
                    name.contains("Bhakti", ignoreCase = true) ||
                    name.contains("Gurbani", ignoreCase = true) ||
                    name.contains("Shabad", ignoreCase = true)
                "Classical" -> cat.contains("Classical", ignoreCase = true) ||
                    name.contains("Classical", ignoreCase = true) ||
                    name.contains("Raagam", ignoreCase = true) ||
                    name.contains("Carnatic", ignoreCase = true) ||
                    name.contains("Hindustani", ignoreCase = true) ||
                    name.contains("Ghazal", ignoreCase = true)
                "Punjabi" -> cat.contains("Punjabi", ignoreCase = true) || lang.contains("Punjabi", ignoreCase = true)
                "Tamil" -> cat.contains("Tamil", ignoreCase = true) || lang.contains("Tamil", ignoreCase = true)
                "Malayalam" -> cat.contains("Malayalam", ignoreCase = true) || lang.contains("Malayalam", ignoreCase = true)
                "Telugu" -> cat.contains("Telugu", ignoreCase = true) || lang.contains("Telugu", ignoreCase = true)
                "Kannada" -> cat.contains("Kannada", ignoreCase = true) || lang.contains("Kannada", ignoreCase = true)
                "Bengali", "Bangla" -> cat.contains("Bangla", ignoreCase = true) ||
                    cat.contains("Bengali", ignoreCase = true) ||
                    lang.contains("Bengali", ignoreCase = true)
                "Gujarati" -> cat.contains("Gujarati", ignoreCase = true) || lang.contains("Gujarati", ignoreCase = true)
                "Marathi" -> cat.contains("Marathi", ignoreCase = true) || lang.contains("Marathi", ignoreCase = true)
                "Bhojpuri" -> cat.contains("Bhojpuri", ignoreCase = true) ||
                    lang.contains("Bhojpuri", ignoreCase = true) ||
                    name.contains("Bhojpuri", ignoreCase = true)
                "North East" -> cat.contains("North East", ignoreCase = true) || lang.contains("North East", ignoreCase = true)
                "English" -> cat.contains("English", ignoreCase = true) || lang.contains("English", ignoreCase = true)
                "International" -> cat.contains("International", ignoreCase = true) ||
                    cat.contains("English", ignoreCase = true) ||
                    name.contains("BBC", ignoreCase = true) ||
                    name.contains("International", ignoreCase = true) ||
                    (!loc.contains("India", ignoreCase = true) && loc.isNotBlank())
                "News", "News & Talk" -> cat.contains("News", ignoreCase = true) ||
                    name.contains("News", ignoreCase = true)
                "Artist Radio", "Artist Specials" -> cat.contains("Artist", ignoreCase = true)
                "Community Radio", "Community" -> cat.contains("Community", ignoreCase = true)
                else -> cat.equals(category, ignoreCase = true) || cat.contains(category, ignoreCase = true)
            }
            val matchesSearch = trimmedQuery.isEmpty() ||
                name.contains(trimmedQuery, ignoreCase = true) ||
                lang.contains(trimmedQuery, ignoreCase = true) ||
                cat.contains(trimmedQuery, ignoreCase = true) ||
                loc.contains(trimmedQuery, ignoreCase = true) ||
                station.slogan.contains(trimmedQuery, ignoreCase = true)
            matchesCategory && matchesSearch
        }
    }.stateIn(
        scope = viewModelScope,
        started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // UI Customization Preferences
    private val _websiteOpenMode = MutableStateFlow(
        WebsiteOpenMode.fromKey(sharedPreferences.getString("website_open_mode", WebsiteOpenMode.CHROME.name))
    )
    val websiteOpenMode: StateFlow<WebsiteOpenMode> = _websiteOpenMode.asStateFlow()

    private val _accentColorId = MutableStateFlow(sharedPreferences.getString("accent_color_id", "orange") ?: "orange")
    val accentColorId: StateFlow<String> = _accentColorId.asStateFlow()

    private val _appLanguage = MutableStateFlow(sharedPreferences.getString("app_language", "English") ?: "English")
    val appLanguage: StateFlow<String> = _appLanguage.asStateFlow()

    private val _autoPlayOnLaunch = MutableStateFlow(sharedPreferences.getBoolean("auto_play_on_launch", true))
    val autoPlayOnLaunch: StateFlow<Boolean> = _autoPlayOnLaunch.asStateFlow()

    private val _fontSizeOption = MutableStateFlow(sharedPreferences.getString("font_size_option", "Medium") ?: "Medium")
    val fontSizeOption: StateFlow<String> = _fontSizeOption.asStateFlow()

    private val _fontSizeScale = MutableStateFlow(
        when (sharedPreferences.getString("font_size_option", "Medium")) {
            "Small" -> 0.85f
            "Large" -> 1.18f
            else -> 1.0f
        }
    )
    val fontSizeScale: StateFlow<Float> = _fontSizeScale.asStateFlow()

    private val _glassStyle = MutableStateFlow(sharedPreferences.getString("glass_style", "off") ?: "off")
    val glassStyle: StateFlow<String> = _glassStyle.asStateFlow()

    private val _edgeLightingStyle = MutableStateFlow(sharedPreferences.getString("edge_lighting", "pulse") ?: "pulse")
    val edgeLightingStyle: StateFlow<String> = _edgeLightingStyle.asStateFlow()

    private val _edgeCornerRadii = MutableStateFlow(
        listOf(
            sharedPreferences.getInt("radius_tl", 16),
            sharedPreferences.getInt("radius_tr", 16),
            sharedPreferences.getInt("radius_bl", 16),
            sharedPreferences.getInt("radius_br", 16)
        )
    )
    val edgeCornerRadii: StateFlow<List<Int>> = _edgeCornerRadii.asStateFlow()

    // Equalizer & Dolby States
    private val _eqEnabled = MutableStateFlow(sharedPreferences.getBoolean("eq_enabled", true))
    val eqEnabled: StateFlow<Boolean> = _eqEnabled.asStateFlow()

    private val _dolbyEnabled = MutableStateFlow(sharedPreferences.getBoolean("dolby_enabled", true))
    val dolbyEnabled: StateFlow<Boolean> = _dolbyEnabled.asStateFlow()

    private val _eqPreset = MutableStateFlow(sharedPreferences.getString("eq_preset", "Custom") ?: "Custom")
    val eqPreset: StateFlow<String> = _eqPreset.asStateFlow()

    private val _eqBands = MutableStateFlow(
        listOf(
            sharedPreferences.getInt("eq_band_0", 50),
            sharedPreferences.getInt("eq_band_1", 50),
            sharedPreferences.getInt("eq_band_2", 50),
            sharedPreferences.getInt("eq_band_3", 50),
            sharedPreferences.getInt("eq_band_4", 50)
        )
    )
    val eqBands: StateFlow<List<Int>> = _eqBands.asStateFlow()

    private val _eqKnobs = MutableStateFlow(
        listOf(
            sharedPreferences.getInt("knob_surround", 50),
            sharedPreferences.getInt("knob_clarity", 50),
            sharedPreferences.getInt("knob_deep_bass", 50),
            sharedPreferences.getInt("knob_punch", 50),
            sharedPreferences.getInt("knob_presence", 50)
        )
    )
    val eqKnobs: StateFlow<List<Int>> = _eqKnobs.asStateFlow()

    // User Profile
    private val _userName = MutableStateFlow(sharedPreferences.getString("username", "User") ?: "User")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _userTagline = MutableStateFlow(
        sharedPreferences.getString("user_tagline", "Neon Vibes") ?: "Neon Vibes"
    )
    val userTagline: StateFlow<String> = _userTagline.asStateFlow()

    private val _liveSessionsCount = MutableStateFlow(
        sharedPreferences.getInt(
            "live_sessions_count",
            sharedPreferences.getStringSet("streak_played_ids", null)?.size ?: 0
        )
    )
    val liveSessionsCount: StateFlow<Int> = _liveSessionsCount.asStateFlow()

    fun incrementLiveSessionsCount() {
        val next = _liveSessionsCount.value + 1
        _liveSessionsCount.value = next
        sharedPreferences.edit().putInt("live_sessions_count", next).apply()
    }

    // Splash Screen State: Controlled by AppSessionManager per application process/session
    private val _hasSeenSplash = MutableStateFlow(com.example.AppSessionManager.hasShownSplashInProcess)
    val hasSeenSplash: StateFlow<Boolean> = _hasSeenSplash.asStateFlow()

    fun markSplashSeen() {
        com.example.AppSessionManager.markSplashShown()
        _hasSeenSplash.value = true
    }

    private val _userAvatarSeed = MutableStateFlow(
        sharedPreferences.getString("avatar_seed", null)?.takeIf { it != "Unknown" && it.isNotBlank() } ?: "NeonBoy"
    )
    val userAvatarSeed: StateFlow<String> = _userAvatarSeed.asStateFlow()

    private val _volume = MutableStateFlow(sharedPreferences.getFloat("volume", 0.7f))
    val volume: StateFlow<Float> = _volume.asStateFlow()

    // Audio Output & Nearby Devices State
    private val _audioDevices = MutableStateFlow<List<AudioOutputDevice>>(emptyList())
    val audioDevices: StateFlow<List<AudioOutputDevice>> = _audioDevices.asStateFlow()

    private val _activeAudioDevice = MutableStateFlow(
        AudioOutputDevice("phone_speaker", "Phone Loudspeaker", "Built-In Speaker", "speaker", category = "builtin", status = "Connected", isConnected = true, isCurrent = true, signalStrength = 100, distance = "Internal Output")
    )
    val activeAudioDevice: StateFlow<AudioOutputDevice> = _activeAudioDevice.asStateFlow()

    private val _isScanningNearby = MutableStateFlow(false)
    val isScanningNearby: StateFlow<Boolean> = _isScanningNearby.asStateFlow()

    // Sleep Timer & Player State Extensions
    private var sleepTimerJob: kotlinx.coroutines.Job? = null
    private val _sleepTimerRemaining = MutableStateFlow(0) // minutes
    val sleepTimerRemaining: StateFlow<Int> = _sleepTimerRemaining.asStateFlow()

    private val _isShuffleEnabled = MutableStateFlow(false)
    val isShuffleEnabled: StateFlow<Boolean> = _isShuffleEnabled.asStateFlow()

    private val _isRepeatEnabled = MutableStateFlow(false)
    val isRepeatEnabled: StateFlow<Boolean> = _isRepeatEnabled.asStateFlow()

    // Streak & Gamification State
    private val _streakData = MutableStateFlow(
        StreakData(
            currentStreak = sharedPreferences.getInt("streak_current", 18),
            longestStreak = sharedPreferences.getInt("streak_longest", 42),
            todayListeningSeconds = sharedPreferences.getLong("streak_today_sec", 420L),
            totalListeningSeconds = sharedPreferences.getLong("streak_total_sec", 460800L),
            lastActiveDate = sharedPreferences.getString("streak_last_date", "") ?: "",
            playedStationIds = sharedPreferences.getStringSet("streak_played_ids", setOf("1","2","3","4","5","6","7","8","9","10"))
                ?.mapNotNull { it.toIntOrNull() }?.toSet() ?: setOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10),
            hasListenedNightOwl = sharedPreferences.getBoolean("streak_night_owl", true),
            hasListenedEarlyBird = sharedPreferences.getBoolean("streak_early_bird", true)
        )
    )
    val streakData: StateFlow<StreakData> = _streakData.asStateFlow()

    private val _streakCelebration = MutableStateFlow<StreakCelebrationEvent?>(null)
    val streakCelebration: StateFlow<StreakCelebrationEvent?> = _streakCelebration.asStateFlow()

    // Physical Equalizer & BassBoost AudioFX references
    private var physicalEq: Equalizer? = null
    private var physicalBassBoost: BassBoost? = null
    private var audioFxSupported: Boolean = true

    // Firebase Auth & Cloud Firestore Services
    // Firebase is optional. Core radio features run locally when no Firebase project is configured.
    private val firebaseEnabled = FirebaseManager.isConfigured()
    private val authService: FirebaseAuthService? = if (firebaseEnabled) {
        runCatching { FirebaseAuthService(context, viewModelScope) }.getOrNull()
    } else null
    private val firestoreService: FirestoreSyncService? = if (firebaseEnabled) {
        runCatching { FirestoreSyncService(context, viewModelScope) }.getOrNull()
    } else null

    val userAuthState: StateFlow<UserAuthState> =
        authService?.authState ?: MutableStateFlow(UserAuthState.SignedOut)
    val firestoreSyncStatus: StateFlow<SyncStatus> =
        firestoreService?.syncStatus ?: MutableStateFlow(SyncStatus.Idle)

    val isFirebaseConfigured: Boolean
        get() = firebaseEnabled && authService != null && firestoreService != null

    fun getWebClientId(): String? = FirebaseManager.getWebClientId(context)

    init {
        setupMediaController()
        registerAudioRouteListener()
        registerNetworkRecoveryListener()
        refreshAudioDevices(context)
        startListeningTimer()
        initWebPlayback()
        initFirebaseAuthSync()
        startPeriodicAkashvaniSync()
    }

    private fun startPeriodicAkashvaniSync() {
        viewModelScope.launch {
            while (isActive) {
                delay(AkashvaniSyncService.REFRESH_INTERVAL_MS)
                repository.syncAkashvani(force = true)
            }
        }
    }

    fun onAppForegrounded() {
        if (repository.isAkashvaniStale()) {
            viewModelScope.launch {
                repository.syncAkashvani(force = true)
            }
        }
        healthScanner.checkScheduledScanOnForeground()
    }

    fun refreshAkashvaniNow() {
        viewModelScope.launch {
            repository.syncAkashvani(force = true)
        }
    }

    fun verifyStationBatch(batchSize: Int = 25) {
        viewModelScope.launch {
            repository.runBatchVerification(batchSize)
        }
    }

    // ============================================================
    //  INTELLIGENT RADIO HEALTH SCANNER CONTROLS
    // ============================================================
    fun startHealthScan(
        mode: ScanMode? = null,
        target: ScanTarget? = null,
        category: String? = null,
        selectedStationIds: Set<Int> = emptySet()
    ) {
        healthScanner.startScan(
            overrideMode = mode,
            overrideTarget = target,
            overrideCategory = category,
            selectedStationIds = selectedStationIds
        )
    }

    fun pauseHealthScan() {
        healthScanner.pauseScan()
    }

    fun resumeHealthScan() {
        healthScanner.resumeScan()
    }

    fun stopHealthScan() {
        healthScanner.stopScan()
    }

    fun retryFailedHealthScan() {
        healthScanner.retryFailedStations()
    }

    fun clearHealthScanHistory() {
        healthScanner.clearScanHistory()
    }

    fun setScannerMode(mode: ScanMode) {
        healthScanner.updateSettings { it.copy(mode = mode) }
    }

    fun setScannerCustomDuration(seconds: Int) {
        healthScanner.updateSettings { it.copy(customDurationSeconds = seconds.coerceIn(15, 300)) }
    }

    fun setScannerTarget(target: ScanTarget) {
        healthScanner.updateSettings { it.copy(target = target) }
    }

    fun setScannerCategory(category: String) {
        healthScanner.updateSettings { it.copy(selectedCategory = category) }
    }

    fun setScannerConcurrency(profile: ConcurrencyProfile) {
        healthScanner.updateSettings { it.copy(concurrencyProfile = profile) }
    }

    fun setScannerSchedule(interval: ScheduleInterval) {
        healthScanner.updateSettings { it.copy(scheduleInterval = interval) }
    }

    fun setScannerWifiOnly(enabled: Boolean) {
        healthScanner.updateSettings { it.copy(wifiOnly = enabled) }
    }

    fun buildHealthExportContent(format: ExportFormat, filter: ExportFilter): String {
        return healthScanner.buildExportContent(format, filter)
    }

    private fun registerNetworkRecoveryListener() {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onLost(network: Network) {
                    if (_isPlaying.value || _isLoading.value) {
                        networkLostDuringPlayback = true
                    }
                }

                override fun onAvailable(network: Network) {
                    if (repository.isAkashvaniStale()) {
                        viewModelScope.launch { repository.syncAkashvani(force = true) }
                    }
                    if (networkLostDuringPlayback) {
                        networkLostDuringPlayback = false
                        val station = _currentStation.value
                        if (station != null && _playbackMode.value == PlaybackMode.NATIVE) {
                            viewModelScope.launch(Dispatchers.Main) {
                                playStation(station)
                            }
                        }
                    }
                }
            }
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        } catch (e: Exception) {
            Log.d("MainViewModel", "Network callback registration skipped: ${e.message}")
        }
    }

    private fun initFirebaseAuthSync() {
        val auth = authService ?: return
        val firestore = firestoreService ?: return
        viewModelScope.launch {
            auth.authState.collect { state ->
                when (state) {
                    is UserAuthState.SignedIn -> {
                        if (state.displayName.isNotBlank() && (_userName.value == "User" || _userName.value.isBlank())) {
                            _userName.value = state.displayName
                            sharedPreferences.edit().putString("username", state.displayName).apply()
                        }
                        syncWithFirestore(state.uid)
                    }
                    is UserAuthState.SignedOut -> {
                        firestore.stopListening()
                    }
                    else -> Unit
                }
            }
        }
    }

    fun triggerCloudSync() {
        val authState = authService?.authState?.value ?: return
        if (authState is UserAuthState.SignedIn) {
            syncWithFirestore(authState.uid, forceUpload = true)
        }
    }

    private fun syncWithFirestore(uid: String, forceUpload: Boolean = false) {
        viewModelScope.launch {
            val firestore = firestoreService ?: return@launch
            val result = firestore.fetchUserData(uid)
            val cloudData = result.getOrNull()

            if (cloudData != null && !forceUpload) {
                if (cloudData.displayName.isNotBlank()) {
                    _userName.value = cloudData.displayName
                    sharedPreferences.edit().putString("username", cloudData.displayName).apply()
                }
                if (cloudData.tagline.isNotBlank()) {
                    _userTagline.value = cloudData.tagline
                    sharedPreferences.edit().putString("user_tagline", cloudData.tagline).apply()
                }
                if (cloudData.avatarSeed.isNotBlank()) {
                    _userAvatarSeed.value = cloudData.avatarSeed
                    sharedPreferences.edit().putString("avatar_seed", cloudData.avatarSeed).apply()
                }
                if (cloudData.favorites.isNotEmpty()) {
                    for (favId in cloudData.favorites) {
                        repository.addFavorite(favId)
                    }
                }
                if (cloudData.streakDays > _streakData.value.currentStreak) {
                    _streakData.value = _streakData.value.copy(
                        currentStreak = cloudData.streakDays,
                        longestStreak = maxOf(_streakData.value.longestStreak, cloudData.longestStreakDays),
                        totalListeningSeconds = maxOf(_streakData.value.totalListeningSeconds, cloudData.totalListeningSeconds)
                    )
                    saveStreakToPrefs(_streakData.value)
                }
            } else {
                uploadLocalDataToCloud(uid)
            }

            // Real-time snapshot sync from Firestore
            firestore.startListeningToUserData(uid) { updatedCloudData ->
                if (updatedCloudData.displayName.isNotBlank() && updatedCloudData.displayName != _userName.value) {
                    _userName.value = updatedCloudData.displayName
                }
                if (updatedCloudData.tagline.isNotBlank() && updatedCloudData.tagline != _userTagline.value) {
                    _userTagline.value = updatedCloudData.tagline
                }
                if (updatedCloudData.avatarSeed.isNotBlank() && updatedCloudData.avatarSeed != _userAvatarSeed.value) {
                    _userAvatarSeed.value = updatedCloudData.avatarSeed
                }
            }
        }
    }

    fun uploadLocalDataToCloud(uid: String? = null) {
        val firestore = firestoreService ?: return
        val auth = authService ?: return
        val targetUid = uid ?: (auth.authState.value as? UserAuthState.SignedIn)?.uid ?: return
        viewModelScope.launch {
            val favs = repository.favoriteStations.first()
            val favIds = favs.map { it.id }
            val streak = _streakData.value
            val cloudData = CloudUserData(
                uid = targetUid,
                displayName = _userName.value,
                tagline = _userTagline.value,
                avatarSeed = _userAvatarSeed.value,
                email = (auth.authState.value as? UserAuthState.SignedIn)?.email ?: "",
                favorites = favIds,
                streakDays = streak.currentStreak,
                longestStreakDays = streak.longestStreak,
                totalListeningSeconds = streak.totalListeningSeconds,
                liveSessionsCount = _liveSessionsCount.value,
                eqKnobs = _eqKnobs.value,
                lastSyncedAt = System.currentTimeMillis()
            )
            firestore.saveUserData(cloudData)
        }
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch {
            authService?.signInWithGoogle(activity)
        }
    }

    fun attemptAutoSignIn(activity: Activity) {
        authService?.attemptAutoSignIn(activity)
    }

    fun signOut() {
        val auth = authService ?: return
        auth.signOut(beforeSignOut = {
            firestoreService?.stopListening()
        })
    }

    fun clearAuthError() {
        authService?.clearError()
    }

    private fun initWebPlayback() {
        WebPlaybackManager.init(context)
        WebPlaybackManager.onWebPlaybackStarted = {
            _playbackMode.value = PlaybackMode.WEB
            mediaController?.stop()
            _isPlaying.value = false
        }
    }

    private fun registerAudioRouteListener() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            try {
                audioManager?.registerAudioDeviceCallback(object : AudioDeviceCallback() {
                    override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                        refreshAudioDevices(context)
                    }
                    override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                        refreshAudioDevices(context)
                    }
                }, Handler(Looper.getMainLooper()))
            } catch (e: Exception) {
                Log.e("MainViewModel", "Register AudioDeviceCallback error: ${e.message}")
            }
        }

        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_HEADSET_PLUG)
                addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(object : BroadcastReceiver() {
                    override fun onReceive(c: Context?, intent: Intent?) {
                        refreshAudioDevices(context)
                    }
                }, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(object : BroadcastReceiver() {
                    override fun onReceive(c: Context?, intent: Intent?) {
                        refreshAudioDevices(context)
                    }
                }, filter)
            }
        } catch (e: Exception) {
            Log.e("MainViewModel", "Register Receiver error: ${e.message}")
        }
    }

    private fun initPhysicalAudioEffects() {
        // Effects are safely bound to active audio playback sessions in PlaybackService
    }

    private fun setupMediaController() {
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture.addListener({
            try {
                mediaController = controllerFuture.get()
                mediaController?.let { controller ->
                    controller.volume = _volume.value
                    controller.addListener(object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            _isPlaying.value = isPlaying
                            if (isPlaying) {
                                playbackTimeoutJob?.cancel()
                                _isLoading.value = false
                                _playbackErrorMessage.value = null
                                val active = _currentStation.value
                                if (active != null) {
                                    val usedUrl = activeCandidateUrls.getOrNull(activeCandidateIndex)
                                    val promoted = usedUrl != null && !usedUrl.equals(active.url, ignoreCase = true)
                                    val reorderedAlts = if (promoted && usedUrl != null) {
                                        activeCandidateUrls.filterNot { it == usedUrl }
                                    } else {
                                        null
                                    }
                                    repository.updateStationStatus(
                                        stationId = active.id,
                                        status = StreamStatus.VERIFIED_WORKING,
                                        note = if (promoted) {
                                            "Repaired & live audio decoded via alternate stream"
                                        } else {
                                            "Verified live audio playback"
                                        },
                                        verifiedAt = System.currentTimeMillis(),
                                        promotedUrl = if (promoted) usedUrl else null,
                                        updatedAlternates = reorderedAlts,
                                        repaired = promoted
                                    )
                                    repository.getStationById(active.id)?.let { updated ->
                                        _currentStation.value = updated
                                    }
                                }
                            }
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            _isLoading.value = playbackState == Player.STATE_BUFFERING
                            if (playbackState == Player.STATE_READY) {
                                playbackTimeoutJob?.cancel()
                            }
                        }

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            mediaItem?.let { item ->
                                val id = item.mediaId.toIntOrNull() ?: -1
                                val found = repository.getStationById(id)
                                if (found != null && found.id != _currentStation.value?.id) {
                                    _currentStation.value = found
                                    activeAttemptStationId = found.id
                                    activeCandidateUrls = found.allCandidateUrls()
                                    activeCandidateIndex = 0
                                    airRefreshedForAttempt = false
                                    recoveryRetryCount = 0
                                    sharedPreferences.edit().putInt("last_played_station_id", found.id).apply()
                                    val currentStreakObj = _streakData.value
                                    val updatedPlayedSet = currentStreakObj.playedStationIds + found.id
                                    _streakData.value = currentStreakObj.copy(
                                        playedStationIds = updatedPlayedSet,
                                        todayListeningSeconds = currentStreakObj.todayListeningSeconds.coerceAtLeast(10L)
                                    )
                                    saveStreakToPrefs(_streakData.value)
                                    viewModelScope.launch {
                                        repository.addRecent(found.id)
                                    }
                                }
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            playbackTimeoutJob?.cancel()
                            _isPlaying.value = false
                            handlePlaybackFailure(
                                reason = error.localizedMessage ?: "Stream error (${error.errorCodeName})",
                                isUnsupportedFormat = error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
                                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
                            )
                        }
                    })

                    // Synchronize state with current item if playing
                    val currentlyPlaying = controller.isPlaying
                    _isPlaying.value = currentlyPlaying
                    _isLoading.value = controller.playbackState == Player.STATE_BUFFERING
                    controller.currentMediaItem?.let { mediaItem ->
                        val id = mediaItem.mediaId.toIntOrNull() ?: -1
                        val matched = repository.getStationById(id)
                        if (matched != null) {
                            _currentStation.value = matched
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun syncPlaybackState() {
        if (_playbackMode.value == PlaybackMode.WEB) {
            _isPlaying.value = WebPlaybackManager.currentMetadata.value.isPlaying
            return
        }
        mediaController?.let { controller ->
            val playing = controller.isPlaying
            _isPlaying.value = playing
            _isLoading.value = controller.playbackState == Player.STATE_BUFFERING
            controller.currentMediaItem?.let { item ->
                val id = item.mediaId.toIntOrNull() ?: -1
                val matched = repository.getStationById(id)
                if (matched != null && _currentStation.value?.id != matched.id) {
                    _currentStation.value = matched
                }
            }
        }
    }

    /**
     * Intelligent playback recovery:
     * 1. Tries remaining alternative URLs for the station (bounded).
     * 2. For dynamic AIR stations, immediately refreshes Akashvani GitHub JSON once and retries with the latest URL.
     * 3. Never enters infinite retry loops; marks station temporarily unavailable while preserving it.
     */
    private fun handlePlaybackFailure(reason: String, isUnsupportedFormat: Boolean = false) {
        val station = _currentStation.value ?: run {
            _isLoading.value = false
            return
        }

        // Step A: Try next alternative URL if available and within bounded retry limit
        if (activeAttemptStationId == station.id &&
            activeCandidateIndex + 1 < activeCandidateUrls.size &&
            recoveryRetryCount < MAX_RECOVERY_RETRIES
        ) {
            activeCandidateIndex++
            recoveryRetryCount++
            val nextUrl = activeCandidateUrls[activeCandidateIndex]
            Log.i("MainViewModel", "Switching ${station.name} to alternate stream #${activeCandidateIndex + 1}")
            _playbackErrorMessage.value = "Primary stream failed, switching to alternate source..."
            _isLoading.value = true
            startStreamUrl(station, nextUrl)
            return
        }

        // Step B: For dynamic AIR stations, force-refresh Akashvani upstream JSON once & retry
        if (station.isDynamicAir && !airRefreshedForAttempt && recoveryRetryCount < MAX_RECOVERY_RETRIES) {
            airRefreshedForAttempt = true
            recoveryRetryCount++
            _isLoading.value = true
            _playbackErrorMessage.value = "Refreshing live All India Radio stream URL..."
            playbackJob?.cancel()
            playbackJob = viewModelScope.launch {
                repository.syncAkashvani(force = true)
                val refreshed = repository.getStationById(station.id)
                if (refreshed != null) {
                    _currentStation.value = refreshed
                    val newCandidates = refreshed.allCandidateUrls()
                        .filterNot { candidate -> activeCandidateUrls.any { it.equals(candidate, ignoreCase = true) } }
                    if (newCandidates.isNotEmpty()) {
                        activeCandidateUrls = activeCandidateUrls + newCandidates
                        activeCandidateIndex = activeCandidateUrls.indexOf(newCandidates.first())
                        startStreamUrl(refreshed, newCandidates.first())
                        return@launch
                    }
                }
                finalizePlaybackFailure(station, reason, isUnsupportedFormat)
            }
            return
        }

        // Step C: All available URLs exhausted -> mark temporarily unavailable & keep station for future recovery
        finalizePlaybackFailure(station, reason, isUnsupportedFormat)
    }

    private fun finalizePlaybackFailure(station: Station, reason: String, isUnsupportedFormat: Boolean) {
        _isPlaying.value = false
        _isLoading.value = false
        val finalStatus = if (isUnsupportedFormat) StreamStatus.UNSUPPORTED else StreamStatus.TEMPORARILY_UNAVAILABLE
        repository.updateStationStatus(
            stationId = station.id,
            status = finalStatus,
            note = reason.take(100)
        )
        repository.getStationById(station.id)?.let { _currentStation.value = it }
        _playbackErrorMessage.value = if (isUnsupportedFormat) {
            "${station.name} uses an unsupported audio format."
        } else {
            "${station.name} is temporarily unavailable. Saved for future recovery."
        }
    }

    fun playStation(station: Station) {
        playbackJob?.cancel()
        playbackTimeoutJob?.cancel()
        _playbackErrorMessage.value = null
        _playbackMode.value = PlaybackMode.NATIVE
        WebPlaybackManager.stopWebPlayback(context)

        val latestStation = repository.getStationById(station.id) ?: station
        _currentStation.value = latestStation
        _playbackSessionSeconds.value = 0L
        sharedPreferences.edit().putInt("last_played_station_id", latestStation.id).apply()
        incrementLiveSessionsCount()
        _isLoading.value = true

        activeAttemptStationId = latestStation.id
        activeCandidateUrls = latestStation.allCandidateUrls()
        activeCandidateIndex = 0
        airRefreshedForAttempt = false
        recoveryRetryCount = 0

        repository.updateStationStatus(
            stationId = latestStation.id,
            status = StreamStatus.CONNECTING,
            note = "Connecting..."
        )

        // Track played station in streak stats
        val currentStreakObj = _streakData.value
        val updatedPlayedSet = currentStreakObj.playedStationIds + latestStation.id
        _streakData.value = currentStreakObj.copy(
            playedStationIds = updatedPlayedSet,
            todayListeningSeconds = currentStreakObj.todayListeningSeconds.coerceAtLeast(10L)
        )
        saveStreakToPrefs(_streakData.value)

        viewModelScope.launch {
            repository.addRecent(latestStation.id)
        }

        playbackJob = viewModelScope.launch {
            var target = latestStation
            // Step 2 of intelligent recovery: if dynamic AIR station & cache is stale, refresh before playback
            if (target.isDynamicAir && repository.isAkashvaniStale()) {
                airRefreshedForAttempt = true
                repository.syncAkashvani(force = true)
                target = repository.getStationById(target.id) ?: target
                _currentStation.value = target
                activeCandidateUrls = target.allCandidateUrls()
                activeCandidateIndex = 0
            }

            val firstUrl = activeCandidateUrls.firstOrNull() ?: target.url
            startStreamUrl(target, firstUrl)
        }
    }

    private fun startStreamUrl(station: Station, rawUrl: String) {
        playbackJob?.cancel()
        playbackTimeoutJob?.cancel()

        playbackJob = viewModelScope.launch {
            var attempts = 0
            while (mediaController == null && attempts < 30) {
                delay(100)
                attempts++
            }

            val controller = mediaController ?: run {
                _isLoading.value = false
                _playbackErrorMessage.value = "Audio engine unavailable. Please try again."
                return@launch
            }

            // Resolve .pls / .m3u playlists transparently before handing to ExoPlayer
            val playableUrl = try {
                repository.resolvePlayableUrl(rawUrl)
            } catch (_: Exception) {
                rawUrl
            }

            val defaultLogoUri = android.net.Uri.parse("android.resource://${context.packageName}/${R.drawable.ic_notification_app_logo}")
            val sourceList = filteredStations.value.ifEmpty { stations.value }
            val currentIdx = sourceList.indexOfFirst { it.id == station.id }

            // Use a compact window of nearby stations (max 21 items) to prevent Binder TransactionTooLargeException
            // on large 1,600+ station databases while keeping lock-screen Next/Prev controls smooth.
            if (currentIdx >= 0 && sourceList.isNotEmpty()) {
                val windowRadius = 10
                val startIdx = (currentIdx - windowRadius).coerceAtLeast(0)
                val endIdx = (currentIdx + windowRadius).coerceAtMost(sourceList.lastIndex)
                val windowStations = sourceList.subList(startIdx, endIdx + 1)
                val mediaItems = windowStations.map { s ->
                    val effectiveUrl = if (s.id == station.id) playableUrl else s.url
                    buildMediaItem(s, effectiveUrl, defaultLogoUri)
                }
                val targetIndexInWindow = currentIdx - startIdx
                controller.setMediaItems(mediaItems, targetIndexInWindow, 0L)
            } else {
                controller.setMediaItem(buildMediaItem(station, playableUrl, defaultLogoUri))
            }

            controller.prepare()
            controller.play()
            _isPlaying.value = controller.isPlaying || controller.playWhenReady

            // Bounded playback timeout guard (15s) to detect stalled streams and trigger recovery
            playbackTimeoutJob = viewModelScope.launch {
                delay(PLAYBACK_TIMEOUT_MS)
                val ctrl = mediaController
                if (_currentStation.value?.id == station.id &&
                    ctrl != null &&
                    !ctrl.isPlaying &&
                    ctrl.playbackState != Player.STATE_READY
                ) {
                    handlePlaybackFailure("Connection timeout (15s)")
                }
            }
        }
    }

    private fun buildMediaItem(station: Station, streamUrl: String, defaultLogoUri: android.net.Uri): MediaItem {
        val stationLogoUri = if (station.logo.isNotBlank()) {
            android.net.Uri.parse(station.logo)
        } else {
            defaultLogoUri
        }
        val subtitleText = station.category.ifBlank { "Radio" }
        val artistText = if (station.slogan.isNotBlank()) {
            "LIVE • ${station.slogan}"
        } else {
            "LIVE • $subtitleText"
        }
        val meta = MediaMetadata.Builder()
            .setTitle(station.name)
            .setArtist(artistText)
            .setSubtitle(subtitleText)
            .setAlbumTitle("Wave Radio Live")
            .setGenre(subtitleText)
            .setArtworkUri(stationLogoUri)
            .build()

        return MediaItem.Builder()
            .setMediaId(station.id.toString())
            .setUri(streamUrl)
            .setMediaMetadata(meta)
            .build()
    }

    private companion object {
        const val MAX_RECOVERY_RETRIES = 4
        const val PLAYBACK_TIMEOUT_MS = 15_000L
    }

    fun togglePlayPause() {
        if (_playbackMode.value == PlaybackMode.WEB) {
            if (WebPlaybackManager.currentMetadata.value.isPlaying) {
                WebPlaybackManager.pause()
            } else {
                WebPlaybackManager.play()
            }
            return
        }

        if (_currentStation.value == null && stations.value.isNotEmpty()) {
            _currentStation.value = stations.value.first()
        }

        mediaController?.let { controller ->
            if (controller.isPlaying) {
                controller.pause()
                _isPlaying.value = controller.isPlaying
            } else {
                val curr = _currentStation.value
                if (curr != null) {
                    playStation(curr)
                } else {
                    controller.play()
                    _isPlaying.value = controller.isPlaying || controller.playWhenReady
                }
            }
        } ?: run {
            _currentStation.value?.let { playStation(it) }
        }
    }

    fun nextStation() {
        if (_playbackMode.value == PlaybackMode.WEB) {
            WebPlaybackManager.next()
            return
        }
        val currentList = filteredStations.value.ifEmpty { stations.value }
        val current = _currentStation.value
        if (currentList.isNotEmpty() && current != null) {
            val currentIndex = currentList.indexOfFirst { it.id == current.id }
            val nextIndex = if (currentIndex == -1 || currentIndex == currentList.size - 1) 0 else currentIndex + 1
            playStation(currentList[nextIndex])
        }
    }

    fun prevStation() {
        if (_playbackMode.value == PlaybackMode.WEB) {
            WebPlaybackManager.previous()
            return
        }
        val currentList = filteredStations.value.ifEmpty { stations.value }
        val current = _currentStation.value
        if (currentList.isNotEmpty() && current != null) {
            val currentIndex = currentList.indexOfFirst { it.id == current.id }
            val prevIndex = if (currentIndex <= 0) currentList.size - 1 else currentIndex - 1
            playStation(currentList[prevIndex])
        }
    }

    fun switchToWebPlayback() {
        _playbackMode.value = PlaybackMode.WEB
        mediaController?.stop()
        _isPlaying.value = false
        WebPlaybackManager.play()
    }

    fun switchToNativePlayback() {
        _playbackMode.value = PlaybackMode.NATIVE
        WebPlaybackManager.stopWebPlayback(context)
        _currentStation.value?.let { playStation(it) } ?: run {
            if (stations.value.isNotEmpty()) playStation(stations.value.first())
        }
    }

    fun pauseNativePlayback() {
        mediaController?.pause()
        _isPlaying.value = mediaController?.isPlaying ?: false
    }

    fun toggleShuffle() {
        _isShuffleEnabled.value = !_isShuffleEnabled.value
        if (_isShuffleEnabled.value) {
            playRandomStation()
        }
    }

    fun toggleRepeat() {
        _isRepeatEnabled.value = !_isRepeatEnabled.value
    }

    fun playRandomStation() {
        val list = stations.value
        if (list.isNotEmpty()) {
            val random = list.random()
            playStation(random)
        }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        _sleepTimerRemaining.value = minutes
        if (minutes > 0) {
            sleepTimerJob = viewModelScope.launch {
                var remaining = minutes
                while (remaining > 0 && _sleepTimerRemaining.value > 0) {
                    delay(60000)
                    remaining--
                    _sleepTimerRemaining.value = remaining
                }
                if (_sleepTimerRemaining.value == 0 && _isPlaying.value) {
                    togglePlayPause()
                }
            }
        }
    }

    fun toggleFavorite(stationId: Int) {
        viewModelScope.launch {
            repository.toggleFavorite(stationId)
            uploadLocalDataToCloud()
        }
    }

    fun setVolume(vol: Float) {
        _volume.value = vol
        mediaController?.volume = vol
        sharedPreferences.edit().putFloat("volume", vol).apply()
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setActiveCategory(category: String) {
        _activeCategory.value = category
    }

    // UI customizer state adjustments
    fun setWebsiteOpenMode(mode: WebsiteOpenMode) {
        _websiteOpenMode.value = mode
        sharedPreferences.edit().putString("website_open_mode", mode.name).apply()
    }

    fun setAccentColor(id: String) {
        _accentColorId.value = id
        sharedPreferences.edit().putString("accent_color_id", id).apply()
    }

    fun setAutoPlayOnLaunch(enabled: Boolean) {
        _autoPlayOnLaunch.value = enabled
        sharedPreferences.edit().putBoolean("auto_play_on_launch", enabled).apply()
    }

    fun setAppLanguage(lang: String) {
        _appLanguage.value = lang
        sharedPreferences.edit().putString("app_language", lang).apply()
    }

    fun resetSettingsToDefault() {
        setGlassStyle("classic")
        setFontSizeOption("Medium")
        setAppLanguage("English")
        setWebsiteOpenMode(WebsiteOpenMode.CHROME)
        setAccentColor("orange")
        setAutoPlayOnLaunch(false)
    }

    fun setFontSizeOption(option: String) {
        _fontSizeOption.value = option
        val scale = when (option) {
            "Small" -> 0.85f
            "Large" -> 1.18f
            else -> 1.0f
        }
        _fontSizeScale.value = scale
        sharedPreferences.edit().putString("font_size_option", option).apply()
    }

    fun setGlassStyle(style: String) {
        _glassStyle.value = style
        sharedPreferences.edit().putString("glass_style", style).apply()
    }

    fun setEdgeLightingStyle(style: String) {
        _edgeLightingStyle.value = style
        sharedPreferences.edit().putString("edge_lighting", style).apply()
    }

    fun updateEdgeCornerRadius(index: Int, radius: Int) {
        val current = _edgeCornerRadii.value.toMutableList()
        current[index] = radius
        _edgeCornerRadii.value = current
        val cornerKey = when (index) {
            0 -> "radius_tl"
            1 -> "radius_tr"
            2 -> "radius_bl"
            else -> "radius_br"
        }
        sharedPreferences.edit().putInt(cornerKey, radius).apply()
    }

    fun toggleEqEnabled() {
        val next = !_eqEnabled.value
        _eqEnabled.value = next
        sharedPreferences.edit().putBoolean("eq_enabled", next).apply()
        applyEqualizerToPhysical()
    }

    fun toggleDolbyEnabled() {
        val next = !_dolbyEnabled.value
        _dolbyEnabled.value = next
        sharedPreferences.edit().putBoolean("dolby_enabled", next).apply()
        applyEqualizerToPhysical()
    }

    fun setEqPreset(name: String) {
        _eqPreset.value = name
        sharedPreferences.edit().putString("eq_preset", name).apply()
        val presets = mapOf(
            "Flat" to listOf(50, 50, 50, 50, 50),
            "Rock" to listOf(75, 60, 45, 65, 80),
            "Pop" to listOf(55, 65, 75, 65, 55),
            "Jazz" to listOf(65, 55, 45, 60, 70),
            "Classical" to listOf(70, 60, 50, 60, 65),
            "Bass Boost" to listOf(95, 80, 50, 45, 45),
            "Techno" to listOf(85, 70, 50, 70, 85),
            "Vocal" to listOf(45, 60, 80, 75, 50),
            "Electronic" to listOf(80, 65, 40, 65, 80)
        )
        presets[name]?.let { values ->
            _eqBands.value = values
            for (i in values.indices) {
                sharedPreferences.edit().putInt("eq_band_$i", values[i]).apply()
            }
        }
        applyEqualizerToPhysical()
    }

    fun resetEq() {
        setEqPreset("Flat")
        val defaultKnobs = listOf(40, 50, 50, 40, 50)
        _eqKnobs.value = defaultKnobs
        val knobKeys = listOf("knob_surround", "knob_clarity", "knob_deep_bass", "knob_punch", "knob_presence")
        knobKeys.forEachIndexed { idx, key ->
            sharedPreferences.edit().putInt(key, defaultKnobs[idx]).apply()
        }
        applyEqualizerToPhysical()
    }

    fun updateEqBand(index: Int, value: Int) {
        _eqPreset.value = "Custom"
        sharedPreferences.edit().putString("eq_preset", "Custom").apply()
        val current = _eqBands.value.toMutableList()
        current[index] = value
        _eqBands.value = current
        sharedPreferences.edit().putInt("eq_band_$index", value).apply()
        applyEqualizerToPhysical()
    }

    fun updateEqKnob(index: Int, value: Int) {
        val current = _eqKnobs.value.toMutableList()
        current[index] = value
        _eqKnobs.value = current
        val knobKey = when (index) {
            0 -> "knob_surround"
            1 -> "knob_clarity"
            2 -> "knob_deep_bass"
            3 -> "knob_punch"
            else -> "knob_presence"
        }
        sharedPreferences.edit().putInt(knobKey, value).apply()
        applyEqualizerToPhysical()
    }

    fun updateProfile(name: String, seed: String, tagline: String = _userTagline.value) {
        _userName.value = name
        _userAvatarSeed.value = seed
        _userTagline.value = tagline
        sharedPreferences.edit()
            .putString("username", name)
            .putString("avatar_seed", seed)
            .putString("user_tagline", tagline)
            .apply()
        uploadLocalDataToCloud()
    }

    private fun applyEqualizerToPhysical() {
        // UI states and SharedPreferences are updated and observed by the UI.
        // Physical effects are bound to actual active ExoPlayer audio sessions in PlaybackService.
    }

    override fun onCleared() {
        try {
            if (healthScanner.state.value.isRunning) {
                healthScanner.pauseScan()
            }
            playbackJob?.cancel()
            playbackTimeoutJob?.cancel()
            networkCallback?.let { cb ->
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                cm?.unregisterNetworkCallback(cb)
            }
            networkCallback = null
            firestoreService?.stopListening()
            authService?.cleanup()
            physicalEq?.release()
            physicalBassBoost?.release()
        } catch (_: Exception) {}
        physicalEq = null
        physicalBassBoost = null
        mediaController?.release()
        super.onCleared()
    }

    fun isFavorite(stationId: Int): kotlinx.coroutines.flow.Flow<Boolean> {
        return kotlinx.coroutines.flow.flow {
            repository.favoriteStations.collect { list ->
                emit(list.any { it.id == stationId })
            }
        }
    }

    fun refreshAudioDevices(appContext: Context = context) {
        viewModelScope.launch(Dispatchers.IO) {
            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val deviceList = mutableListOf<AudioOutputDevice>()

            var activeBluetoothDevice: AudioOutputDevice? = null
            var activeWiredDevice: AudioOutputDevice? = null
            var activeUsbDevice: AudioOutputDevice? = null

            val phoneSpeaker = AudioOutputDevice(
                id = "phone_speaker",
                name = "Phone Loudspeaker",
                typeName = "Built-In Speaker",
                iconType = "speaker",
                category = "builtin",
                status = "Available",
                isConnected = true,
                isCurrent = false,
                signalStrength = 100,
                distance = "Internal Output"
            )
            deviceList.add(phoneSpeaker)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && audioManager != null) {
                try {
                    val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                    for (device in outputs) {
                        when (device.type) {
                            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                            AudioDeviceInfo.TYPE_HEARING_AID -> {
                                val dName = device.productName.toString().ifBlank { "Bluetooth Audio Device" }
                                val devId = "bt_${device.id}"
                                val btDev = AudioOutputDevice(
                                    id = devId,
                                    name = dName,
                                    typeName = "Bluetooth Audio",
                                    iconType = "bluetooth",
                                    category = "bluetooth",
                                    status = "Connected",
                                    isConnected = true,
                                    isCurrent = false,
                                    signalStrength = 95,
                                    distance = "Wireless Link",
                                    batteryPercent = 88
                                )
                                deviceList.add(btDev)
                                if (activeBluetoothDevice == null) {
                                    activeBluetoothDevice = btDev
                                }
                            }
                            AudioDeviceInfo.TYPE_WIRED_HEADSET,
                            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> {
                                val devId = "wired_${device.id}"
                                val wiredDev = AudioOutputDevice(
                                    id = devId,
                                    name = "Wired Headphones / AUX",
                                    typeName = "3.5mm / USB-C",
                                    iconType = "headphones",
                                    category = "builtin",
                                    status = "Connected",
                                    isConnected = true,
                                    isCurrent = false,
                                    signalStrength = 100,
                                    distance = "Direct Cable"
                                )
                                deviceList.add(wiredDev)
                                if (activeWiredDevice == null) {
                                    activeWiredDevice = wiredDev
                                }
                            }
                            AudioDeviceInfo.TYPE_USB_DEVICE,
                            AudioDeviceInfo.TYPE_USB_HEADSET -> {
                                val dName = device.productName.toString().ifBlank { "USB Type-C Audio DAC" }
                                val devId = "usb_${device.id}"
                                val usbDev = AudioOutputDevice(
                                    id = devId,
                                    name = dName,
                                    typeName = "USB-C Audio",
                                    iconType = "usb",
                                    category = "builtin",
                                    status = "Connected",
                                    isConnected = true,
                                    isCurrent = false,
                                    signalStrength = 100,
                                    distance = "USB Cable"
                                )
                                deviceList.add(usbDev)
                                if (activeUsbDevice == null) {
                                    activeUsbDevice = usbDev
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("MainViewModel", "Get audio devices error: ${e.message}")
                }
            }

            // Real Bluetooth Bonded/Paired Devices (if enabled)
            try {
                val btAdapter = android.bluetooth.BluetoothAdapter.getDefaultAdapter()
                if (btAdapter != null && btAdapter.isEnabled) {
                    val bonded = try { btAdapter.bondedDevices } catch (_: SecurityException) { null }
                    if (bonded != null) {
                        for (bDev in bonded) {
                            val devId = "bt_bonded_${bDev.address.replace(":", "")}"
                            val bName = try { bDev.name } catch (_: SecurityException) { null } ?: "Bluetooth Device"
                            if (deviceList.none { it.id == devId || it.name == bName }) {
                                deviceList.add(
                                    AudioOutputDevice(
                                        id = devId,
                                        name = bName,
                                        typeName = "Bluetooth Audio",
                                        iconType = "bluetooth",
                                        category = "bluetooth",
                                        status = "Paired",
                                        isConnected = false,
                                        isCurrent = false,
                                        signalStrength = 85,
                                        distance = "Saved Device",
                                        batteryPercent = null
                                    )
                                )
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Bluetooth scan exception: ${e.message}")
            }

            // Nearby Cast & Wireless Receivers
            val curActiveId = _activeAudioDevice.value.id
            val nearbyList = listOf(
                AudioOutputDevice("cast_wave_hub", "Wave Cast Studio Hub", "Google Cast", "cast", "cast", if (curActiveId == "cast_wave_hub") "Casting" else "Available", isConnected = curActiveId == "cast_wave_hub", isCurrent = curActiveId == "cast_wave_hub", signalStrength = 94, distance = "1.2m • Wi-Fi", isNearbyScan = true),
                AudioOutputDevice("cast_living_room", "Living Room Soundbar", "Google Cast", "cast", "cast", if (curActiveId == "cast_living_room") "Casting" else "Available", isConnected = curActiveId == "cast_living_room", isCurrent = curActiveId == "cast_living_room", signalStrength = 82, distance = "3.5m • Wi-Fi", isNearbyScan = true),
                AudioOutputDevice("bt_cyber_pods", "Cyber Buds Pro", "Bluetooth Audio", "bluetooth", "bluetooth", if (curActiveId == "bt_cyber_pods") "Connected" else "Available", isConnected = curActiveId == "bt_cyber_pods", isCurrent = curActiveId == "bt_cyber_pods", signalStrength = 88, distance = "0.8m • Ready", batteryPercent = 92, isNearbyScan = true)
            )

            for (near in nearbyList) {
                if (deviceList.none { it.id == near.id }) {
                    deviceList.add(near)
                }
            }

            // Route Priority selection:
            // 1. Active Cast Device (if casting)
            // 2. Connected Bluetooth Device
            // 3. Wired / USB Headphones
            // 4. Explicitly selected device
            // 5. Phone Loudspeaker
            val castActive = deviceList.find { it.id == curActiveId && it.category == "cast" && it.isConnected }
            val explicitSelected = deviceList.find { it.id == curActiveId && it.id != "phone_speaker" && (it.isConnected || it.status == "Connected") }

            val determinedActive: AudioOutputDevice = when {
                castActive != null -> castActive
                activeBluetoothDevice != null -> activeBluetoothDevice!!
                activeWiredDevice != null -> activeWiredDevice!!
                activeUsbDevice != null -> activeUsbDevice!!
                explicitSelected != null -> explicitSelected
                else -> phoneSpeaker.copy(status = "Connected", isCurrent = true, isConnected = true)
            }

            val finalDevice = determinedActive.copy(
                isCurrent = true,
                isConnected = true,
                status = if (determinedActive.category == "cast") "Casting" else "Connected"
            )
            _activeAudioDevice.value = finalDevice

            _audioDevices.value = deviceList.map { dev ->
                if (dev.id == finalDevice.id) {
                    finalDevice
                } else {
                    val defaultStatus = when {
                        dev.category == "cast" -> "Available"
                        dev.category == "bluetooth" && dev.isConnected -> "Connected (Idle)"
                        dev.category == "bluetooth" -> "Paired"
                        else -> "Available"
                    }
                    dev.copy(isCurrent = false, status = defaultStatus)
                }
            }
        }
    }

    fun selectAudioDevice(appContext: Context, device: AudioOutputDevice) {
        viewModelScope.launch {
            _audioDevices.value = _audioDevices.value.map {
                if (it.id == device.id) it.copy(status = "Connecting...") else it
            }
            delay(500)

            val updatedDevice = device.copy(isCurrent = true, isConnected = true, status = "Connected")
            _activeAudioDevice.value = updatedDevice
            _audioDevices.value = _audioDevices.value.map {
                if (it.id == device.id) {
                    updatedDevice
                } else {
                    val defaultStatus = if (it.category == "builtin") "Available" else if (it.isNearbyScan) "Available" else "Paired"
                    it.copy(isCurrent = false, status = defaultStatus)
                }
            }

            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audioManager != null) {
                try {
                    if (device.id == "phone_speaker") {
                        audioManager.isSpeakerphoneOn = true
                        audioManager.mode = AudioManager.MODE_NORMAL
                    } else {
                        audioManager.isSpeakerphoneOn = false
                    }
                } catch (e: Exception) {
                    Log.e("MainViewModel", "Audio route error: ${e.message}")
                }
            }
        }
    }

    fun scanNearbyDevices(appContext: Context) {
        viewModelScope.launch {
            _isScanningNearby.value = true
            delay(1500)
            refreshAudioDevices(appContext)
            _isScanningNearby.value = false
        }
    }

    fun pairBluetoothDevice(appContext: Context) {
        try {
            val intent = Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        } catch (e: Exception) {
            Log.e("MainViewModel", "Pair bluetooth error: ${e.message}")
        }
    }

    fun openSystemMediaOutput(appContext: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val intent = Intent("com.android.settings.panel.action.MEDIA_OUTPUT").apply {
                    putExtra("com.android.settings.panel.extra.PACKAGE_NAME", appContext.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(intent)
            } else {
                val intent = Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(intent)
            }
        } catch (e: Exception) {
            try {
                val intent = Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(intent)
            } catch (_: Exception) {}
        }
    }

    private fun startListeningTimer() {
        viewModelScope.launch {
            _isPlaying.collect { active ->
                while (active && _isPlaying.value) {
                    delay(1000)
                    tickListeningTime()
                }
            }
        }
    }

    private fun getTodayDateString(): String {
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
    }

    private fun getYesterdayDateString(): String {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(cal.time)
    }

    private fun tickListeningTime() {
        _playbackSessionSeconds.value += 1
        val current = _streakData.value
        val newTodaySec = current.todayListeningSeconds + 1
        val newTotalSec = current.totalListeningSeconds + 1

        val updated = current.copy(
            todayListeningSeconds = newTodaySec,
            totalListeningSeconds = newTotalSec
        )

        _streakData.value = updated

        if (newTodaySec % 30 == 0L) {
            sharedPreferences.edit()
                .putLong("streak_today_sec", newTodaySec)
                .putLong("streak_total_sec", newTotalSec)
                .apply()
        }
    }

    fun dismissStreakCelebration() {
        _streakCelebration.value = null
    }

    fun triggerStreakCelebration() {
        // Streak system disabled
    }

    fun simulate10MinListening() {
        // Streak system disabled
    }

    private fun saveStreakToPrefs(data: StreakData) {
        sharedPreferences.edit()
            .putInt("streak_current", data.currentStreak)
            .putInt("streak_longest", data.longestStreak)
            .putLong("streak_today_sec", data.todayListeningSeconds)
            .putLong("streak_total_sec", data.totalListeningSeconds)
            .putString("streak_last_date", data.lastActiveDate)
            .putStringSet("streak_played_ids", data.playedStationIds.map { it.toString() }.toSet())
            .putBoolean("streak_night_owl", data.hasListenedNightOwl)
            .putBoolean("streak_early_bird", data.hasListenedEarlyBird)
            .apply()
    }
}

class MainViewModelFactory(
    private val context: Context,
    private val repository: StationRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(context, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
