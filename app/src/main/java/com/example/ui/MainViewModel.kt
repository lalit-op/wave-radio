package com.example.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.HttpDataSource
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.R
import com.example.data.AkashvaniSyncService
import com.example.data.Station
import com.example.data.StationMerger
import com.example.data.StationRepository
import com.example.data.StationSyncDiagnostics
import com.example.data.StreamStatus
import com.example.firebase.*
import android.os.Bundle
import androidx.media3.session.SessionCommand
import com.example.playback.PlaybackMode
import com.example.playback.PlaybackRecoveryPolicy
import com.example.playback.PlaybackSessionDiagnostics
import com.example.playback.PlaybackService
import com.example.playback.WavePlaybackCoordinator
import com.example.playback.WavePlaybackPreferences
import com.example.playback.WavePlaybackState
import com.example.playback.WaveTransportDelegate
import com.example.playback.WebPlaybackManager
import com.example.playback.WebSongMetadata
import com.example.logo.LogoManagerDashboardState
import com.example.logo.StationLogoManager
import com.example.scanner.ConcurrencyProfile
import com.example.scanner.ExportFilter
import com.example.scanner.ExportFormat
import com.example.scanner.RadioHealthScannerEngine
import com.example.scanner.ScanMode
import com.example.scanner.ScanTarget
import com.example.scanner.ScannerDashboardState
import com.example.scanner.ScheduleInterval
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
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

enum class StationStatusFilter(val label: String) {
    ALL("All"),
    VERIFIED("Verified"),
    UNVERIFIED("Unverified"),
    UNAVAILABLE("Unavailable")
}

enum class StationSortOrder(val label: String) {
    DEFAULT("Default"),
    NAME_ASC("A–Z"),
    VERIFIED_FIRST("Verified First")
}

enum class FavoritesSortOrder(val label: String) {
    RECENTLY_ADDED("Recently Added"),
    NAME_ASC("Name A–Z"),
    RECENTLY_PLAYED("Recently Played")
}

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

    // Authoritative centralized playback state, diagnostics & preferences
    val playbackState: StateFlow<WavePlaybackState> = WavePlaybackCoordinator.playbackState
    val sessionDiagnostics: StateFlow<PlaybackSessionDiagnostics> = WavePlaybackCoordinator.diagnostics
    val playbackPreferences: StateFlow<WavePlaybackPreferences> = WavePlaybackCoordinator.preferences

    // Player State (derived & synchronized with authoritative playbackState)
    private var mediaController: MediaController? = null
    private var mediaControllerFuture: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null
    private val _playbackMode = MutableStateFlow(PlaybackMode.NATIVE)
    val playbackMode: StateFlow<PlaybackMode> = _playbackMode.asStateFlow()

    val webMetadata: StateFlow<WebSongMetadata> = WebPlaybackManager.currentMetadata
    val isWebPlaybackActive: StateFlow<Boolean> = WebPlaybackManager.isWebPlaybackActive

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    // True once the currently selected station has genuinely started playing (preserved across pause)
    private val _hasCurrentStationStartedPlaying = MutableStateFlow(false)
    val hasCurrentStationStartedPlaying: StateFlow<Boolean> = _hasCurrentStationStartedPlaying.asStateFlow()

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
    val isEssentialStartupReady: StateFlow<Boolean> = repository.isStationsLoaded
    val favoriteStations = repository.favoriteStations
    val recentlyPlayedStations = repository.recentlyPlayedStations
    val syncDiagnostics: StateFlow<StationSyncDiagnostics> = repository.diagnostics

    // Priority 3 (On-Demand): Lazy-initialized Health Scanner so zero disk I/O runs during cold startup
    private val healthScannerDelegate = lazy { RadioHealthScannerEngine(context, repository) }
    private val healthScanner: RadioHealthScannerEngine
        get() = healthScannerDelegate.value
    val scannerState: StateFlow<ScannerDashboardState>
        get() = healthScanner.state

    // Priority 3 (On-Demand): Lazy-initialized Station Logo Manager (strictly isolated from startup critical path)
    private val logoManagerDelegate = lazy { StationLogoManager(context, repository) }
    private val logoManager: StationLogoManager
        get() = logoManagerDelegate.value
    val logoManagerState: StateFlow<LogoManagerDashboardState>
        get() = logoManager.state

    // Local, cost-free per-profile Listening History Store & Weighted Recommendation Engine
    private val listeningHistoryStore by lazy { com.example.recommendation.ListeningHistoryStore(context) }
    private var activeListeningProfileKey: String = "local_default"
    private val _listeningProfile = MutableStateFlow(com.example.recommendation.UserListeningProfile())
    val listeningProfile: StateFlow<com.example.recommendation.UserListeningProfile> = _listeningProfile.asStateFlow()

    fun clearListeningHistoryAndRecommendations() {
        _listeningProfile.value = listeningHistoryStore.clearProfile(activeListeningProfileKey)
    }

    fun scanMissingLogos() = logoManager.scanMissingLogos()
    fun repairBrokenLogos() = logoManager.repairBrokenLogos()
    fun refreshAllLogos() = logoManager.refreshAllLogos()
    fun stopLogoScan() = logoManager.stopActiveTask()
    fun setAutoLogoUpdates(enabled: Boolean) = logoManager.setAutoLogoUpdates(enabled)
    fun setWifiOnlyLogoDownloads(enabled: Boolean) = logoManager.setWifiOnlyDownloads(enabled)
    fun clearLogoImageCache() = logoManager.clearImageCache()
    fun requestLazyLogoResolve(station: Station) {
        if (!isEssentialStartupReady.value) return
        logoManager.requestLazyLogoResolve(station)
    }
    fun reportRuntimeLogoLoadFailure(station: Station, failedUrl: String) {
        if (!isEssentialStartupReady.value) return
        logoManager.reportRuntimeLogoLoadFailure(station, failedUrl)
    }

    // Playback recovery & Akashvani sync jobs
    private var playbackJob: Job? = null
    private var playbackTimeoutJob: Job? = null
    private var playbackVerificationJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var activeAttemptStationId: Int = -1
    private var activeAttemptGeneration: Long = 0L
    private var activeAttemptUrl: String = ""
    private var activeCandidateUrls: List<String> = emptyList()
    private var activeCandidateIndex: Int = 0
    private var airRefreshedForAttempt: Boolean = false
    private var recoveryRetryCount: Int = 0
    private var networkLostDuringPlayback: Boolean = false
    private var lastHandledRawErrorAt: Long = 0L

    // Search, Recent Searches, Status Filter & Sorting
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeCategory = MutableStateFlow("All Stations")
    val activeCategory: StateFlow<String> = _activeCategory.asStateFlow()

    private val _statusFilter = MutableStateFlow(StationStatusFilter.ALL)
    val statusFilter: StateFlow<StationStatusFilter> = _statusFilter.asStateFlow()

    private val _stationSortOrder = MutableStateFlow(StationSortOrder.DEFAULT)
    val stationSortOrder: StateFlow<StationSortOrder> = _stationSortOrder.asStateFlow()

    private val _favoritesSortOrder = MutableStateFlow(FavoritesSortOrder.RECENTLY_ADDED)
    val favoritesSortOrder: StateFlow<FavoritesSortOrder> = _favoritesSortOrder.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(
        sharedPreferences.getString("recent_searches_csv", "")
            ?.split("|")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.distinct()
            ?.take(8)
            ?: emptyList()
    )
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    fun setStatusFilter(filter: StationStatusFilter) {
        _statusFilter.value = filter
    }

    fun setStationSortOrder(order: StationSortOrder) {
        _stationSortOrder.value = order
    }

    fun setFavoritesSortOrder(order: FavoritesSortOrder) {
        _favoritesSortOrder.value = order
    }

    fun recordRecentSearch(query: String) {
        val cleaned = query.trim()
        if (cleaned.length < 2) return
        val updated = (listOf(cleaned) + _recentSearches.value.filterNot { it.equals(cleaned, ignoreCase = true) }).take(8)
        _recentSearches.value = updated
        sharedPreferences.edit().putString("recent_searches_csv", updated.joinToString("|")).apply()
    }

    fun removeRecentSearch(query: String) {
        val updated = _recentSearches.value.filterNot { it.equals(query, ignoreCase = true) }
        _recentSearches.value = updated
        sharedPreferences.edit().putString("recent_searches_csv", updated.joinToString("|")).apply()
    }

    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
        sharedPreferences.edit().remove("recent_searches_csv").apply()
    }

    private val _appLanguage = MutableStateFlow(sharedPreferences.getString("app_language", "English") ?: "English")
    val appLanguage: StateFlow<String> = _appLanguage.asStateFlow()

    // Intelligent "Suggested for you" recommendations powered by weighted local scoring (30/25/20/15/10)
    // Stable during browsing; updates on confirmed listening sessions, favorites changes, profile changes, or history reset.
    val suggestedStations: StateFlow<List<Station>> = combine(
        stations,
        favoriteStations,
        _listeningProfile,
        _currentStation,
        _appLanguage
    ) { all, favs, profile, activeStation, appLang ->
        com.example.recommendation.LocalRecommendationEngine.generateRecommendations(
            allStations = all,
            favoriteStations = favs,
            profile = profile,
            currentStationId = activeStation?.id,
            preferredAppLanguage = appLang,
            limit = 10
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Existing desktop/legacy recommendations alias preserved
    val recommendedStations: StateFlow<List<Station>> = suggestedStations

    // Contextual "Suggested for you" recommendations for Full-Screen Now Playing:
    // blends currently playing station similarity with the user's listening history & favorites.
    val nowPlayingSuggestedStations: StateFlow<List<Station>> = combine(
        stations,
        _currentStation,
        favoriteStations,
        _listeningProfile,
        _appLanguage
    ) { all, activeStation, favs, profile, appLang ->
        com.example.recommendation.LocalRecommendationEngine.generateNowPlayingRecommendations(
            allStations = all,
            currentStation = activeStation,
            favoriteStations = favs,
            profile = profile,
            preferredAppLanguage = appLang,
            limit = 12
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Filtered & sorted Stations (180ms search debounce + off-main-thread filtering for 1,650+ stations)
    @OptIn(FlowPreview::class)
    private val debouncedSearchQuery = _searchQuery
        .debounce { query -> if (query.isBlank()) 0L else 180L }
        .distinctUntilChanged()

    private val filterCriteria = combine(
        debouncedSearchQuery,
        _activeCategory,
        _statusFilter,
        _stationSortOrder
    ) { q, cat, status, sort ->
        FilterCriteria(q, cat, status, sort)
    }.distinctUntilChanged()

    private data class FilterCriteria(
        val query: String,
        val category: String,
        val statusFilter: StationStatusFilter,
        val sortOrder: StationSortOrder
    )

    val filteredStations: StateFlow<List<Station>> = combine(
        stations,
        favoriteStations,
        recentlyPlayedStations,
        filterCriteria
    ) { allStations, favs, recents, criteria ->
        val category = criteria.category
        val baseList = when (category) {
            "Favourites", "Favorites" -> favs
            "Recently Played" -> recents
            else -> allStations
        }
        val index = com.example.data.StationSearchIndex.getOrBuild(baseList)
        val entries = index.entries
        val categoryLower = category.lowercase()
        val queryTokens = com.example.data.StationSearchIndex.tokenizeLower(criteria.query)
        val isAllCategory = category == "All" || category == "All Channels" ||
            category == "All Stations" || category == "Favourites" ||
            category == "Favorites" || category == "Recently Played"

        val matchedEntries = ArrayList<com.example.data.StationSearchIndex.IndexedStation>(entries.size)
        for (i in 0 until entries.size) {
            val entry = entries[i]
            val station = entry.station

            val matchesCategory = if (isAllCategory) {
                true
            } else {
                when (category) {
                    "AIR", "All India Radio" -> entry.isAirCategory
                    "Music" -> entry.isMusicCategory
                    "FM Radio" -> entry.isFmCategory
                    "Bollywood" -> entry.isBollywoodCategory
                    "Hindi", "Hindi FM" -> entry.isHindiCategory
                    "Regional Radio" -> entry.isRegionalCategory
                    "Retro Music", "Classics & Evergreen" -> entry.isRetroCategory
                    "Devotional", "Bhakti" -> entry.isDevotionalCategory
                    "Classical" -> entry.isClassicalCategory
                    "Punjabi" -> entry.catLower.contains("punjabi") || entry.langLower.contains("punjabi")
                    "Tamil" -> entry.catLower.contains("tamil") || entry.langLower.contains("tamil")
                    "Malayalam" -> entry.catLower.contains("malayalam") || entry.langLower.contains("malayalam")
                    "Telugu" -> entry.catLower.contains("telugu") || entry.langLower.contains("telugu")
                    "Kannada" -> entry.catLower.contains("kannada") || entry.langLower.contains("kannada")
                    "Bengali", "Bangla" -> entry.catLower.contains("bangla") ||
                        entry.catLower.contains("bengali") ||
                        entry.langLower.contains("bengali")
                    "Gujarati" -> entry.catLower.contains("gujarati") || entry.langLower.contains("gujarati")
                    "Marathi" -> entry.catLower.contains("marathi") || entry.langLower.contains("marathi")
                    "Bhojpuri" -> entry.catLower.contains("bhojpuri") ||
                        entry.langLower.contains("bhojpuri") ||
                        entry.nameLower.contains("bhojpuri")
                    "North East" -> entry.catLower.contains("north east") || entry.langLower.contains("north east")
                    "English" -> entry.catLower.contains("english") || entry.langLower.contains("english")
                    "International" -> entry.isInternationalCategory
                    "News", "News & Talk" -> entry.isNewsCategory
                    "Artist Radio", "Artist Specials" -> entry.catLower.contains("artist")
                    "Community Radio", "Community" -> entry.catLower.contains("community")
                    else -> entry.catLower == categoryLower || entry.catLower.contains(categoryLower)
                }
            }
            if (!matchesCategory) continue

            val matchesStatus = when (criteria.statusFilter) {
                StationStatusFilter.ALL -> true
                StationStatusFilter.VERIFIED -> station.status == StreamStatus.VERIFIED_WORKING
                StationStatusFilter.UNVERIFIED -> station.status == StreamStatus.UNVERIFIED
                StationStatusFilter.UNAVAILABLE -> station.status == StreamStatus.TEMPORARILY_UNAVAILABLE ||
                    station.status == StreamStatus.PLAYBACK_FAILED ||
                    station.status == StreamStatus.UNSUPPORTED
            }
            if (!matchesStatus) continue

            var matchesSearch = true
            for (t in 0 until queryTokens.size) {
                if (!entry.matchesTokenLower(queryTokens[t])) {
                    matchesSearch = false
                    break
                }
            }
            if (matchesSearch) {
                matchedEntries.add(entry)
            }
        }

        when (criteria.sortOrder) {
            StationSortOrder.DEFAULT -> matchedEntries.map { it.station }
            StationSortOrder.NAME_ASC -> matchedEntries
                .sortedBy { it.nameLower }
                .map { it.station }
            StationSortOrder.VERIFIED_FIRST -> matchedEntries
                .sortedWith(
                    compareByDescending<com.example.data.StationSearchIndex.IndexedStation> {
                        it.station.status == StreamStatus.VERIFIED_WORKING
                    }.thenBy {
                        it.station.status == StreamStatus.TEMPORARILY_UNAVAILABLE ||
                            it.station.status == StreamStatus.PLAYBACK_FAILED
                    }.thenBy { it.nameLower }
                )
                .map { it.station }
        }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // UI Customization Preferences
    private val _websiteOpenMode = MutableStateFlow(
        WebsiteOpenMode.fromKey(sharedPreferences.getString("website_open_mode", WebsiteOpenMode.CHROME.name))
    )
    val websiteOpenMode: StateFlow<WebsiteOpenMode> = _websiteOpenMode.asStateFlow()

    private val _accentColorId = MutableStateFlow(sharedPreferences.getString("accent_color_id", "lavender") ?: "lavender")
    val accentColorId: StateFlow<String> = _accentColorId.asStateFlow()

    private val _themeMode = MutableStateFlow(
        com.example.ui.mobile.AppThemeMode.fromWire(
            sharedPreferences.getString("app_theme_mode", com.example.ui.mobile.AppThemeMode.SYSTEM.name)
        )
    )
    val themeMode: StateFlow<com.example.ui.mobile.AppThemeMode> = _themeMode.asStateFlow()

    // Mobile Bottom Navigation labels toggle (hidden by default)
    private val _showMobileNavLabels = MutableStateFlow(
        sharedPreferences.getBoolean("mobile_show_nav_labels", false)
    )
    val showMobileNavLabels: StateFlow<Boolean> = _showMobileNavLabels.asStateFlow()

    // Shared Stations & Favorites layout preference (rectangular LIST by default, persisted permanently)
    private val _mobileStationsLayoutMode = MutableStateFlow(
        com.example.ui.mobile.MobileStationsLayoutMode.fromWire(
            sharedPreferences.getString("mobile_stations_layout_mode", com.example.ui.mobile.MobileStationsLayoutMode.LIST.wireValue)
        )
    )
    val mobileStationsLayoutMode: StateFlow<com.example.ui.mobile.MobileStationsLayoutMode> =
        _mobileStationsLayoutMode.asStateFlow()

    // Customizable Startup Animation preference (Wave Motion default for new users; Classic preserved for existing users)
    private val _startupAnimationMode = MutableStateFlow(resolveInitialStartupAnimationMode())
    val startupAnimationMode: StateFlow<StartupAnimationMode> = _startupAnimationMode.asStateFlow()

    private fun resolveInitialStartupAnimationMode(): StartupAnimationMode {
        val saved = sharedPreferences.getString(StartupAnimationPolicy.PREF_KEY_STARTUP_ANIMATION, null)
        val isExistingUser = sharedPreferences.contains(StartupAnimationPolicy.PREF_KEY_HAS_LAUNCHED_BEFORE) ||
            sharedPreferences.contains("username") ||
            sharedPreferences.contains("accent_color_id") ||
            sharedPreferences.contains("app_theme_mode") ||
            sharedPreferences.contains("mobile_stations_layout_mode")
        val resolved = StartupAnimationPolicy.resolveInitialMode(
            savedModeId = saved,
            isExistingUserWithoutPref = isExistingUser
        )
        if (!sharedPreferences.contains(StartupAnimationPolicy.PREF_KEY_HAS_LAUNCHED_BEFORE)) {
            sharedPreferences.edit()
                .putBoolean(StartupAnimationPolicy.PREF_KEY_HAS_LAUNCHED_BEFORE, true)
                .apply()
        }
        return resolved
    }

    fun setStartupAnimationMode(mode: StartupAnimationMode) {
        if (_startupAnimationMode.value == mode) return
        _startupAnimationMode.value = mode
        sharedPreferences.edit()
            .putString(StartupAnimationPolicy.PREF_KEY_STARTUP_ANIMATION, mode.id)
            .putBoolean(StartupAnimationPolicy.PREF_KEY_HAS_LAUNCHED_BEFORE, true)
            .apply()

        val uid = (authService.authState.value as? UserAuthState.SignedIn)?.uid ?: return
        viewModelScope.launch {
            val fallback = buildCurrentCloudProfile(uid)
            firestoreService.updateStartupAnimationPreference(
                uid = uid,
                startupAnimation = mode.id,
                fallbackProfile = fallback
            )
        }
    }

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
        sharedPreferences.getString("avatar_seed", null)?.takeIf { it != "Unknown" && it.isNotBlank() } ?: "aurora"
    )
    val userAvatarSeed: StateFlow<String> = _userAvatarSeed.asStateFlow()

    private val _userAvatarPreference = MutableStateFlow(
        com.example.ui.mobile.UserAvatarPreference(
            avatarType = AvatarType.fromId(sharedPreferences.getString("avatar_type", AvatarType.GOOGLE.id)),
            selectedAvatarId = PredefinedAvatar.fromIdOrDefault(
                sharedPreferences.getString("selected_avatar_id", PredefinedAvatar.DEFAULT.id)
            ).id,
            cloudPhotoUrl = sharedPreferences.getString("cloud_photo_url", "").orEmpty()
        )
    )
    val userAvatarPreference: StateFlow<com.example.ui.mobile.UserAvatarPreference> = _userAvatarPreference.asStateFlow()

    private fun persistAvatarPreferenceLocally(pref: com.example.ui.mobile.UserAvatarPreference) {
        if (_userAvatarPreference.value != pref) {
            _userAvatarPreference.value = pref
        }
        sharedPreferences.edit()
            .putString("avatar_type", pref.avatarType.id)
            .putString("selected_avatar_id", pref.selectedAvatarId)
            .putString("cloud_photo_url", pref.cloudPhotoUrl)
            .apply()
    }

    private val _volume = MutableStateFlow(sharedPreferences.getFloat("volume", 0.7f))
    val volume: StateFlow<Float> = _volume.asStateFlow()

    // Sleep Timer & Player State Extensions
    private var sleepTimerJob: kotlinx.coroutines.Job? = null
    private val _sleepTimerRemaining = MutableStateFlow(0) // minutes (rounded up for legacy displays)
    val sleepTimerRemaining: StateFlow<Int> = _sleepTimerRemaining.asStateFlow()

    private val _sleepTimerRemainingSeconds = MutableStateFlow(0) // exact seconds for live Now Playing countdown
    val sleepTimerRemainingSeconds: StateFlow<Int> = _sleepTimerRemainingSeconds.asStateFlow()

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
    val authService = FirebaseAuthService(context, viewModelScope)
    val firestoreService = FirestoreSyncService(context, viewModelScope)

    val userAuthState: StateFlow<UserAuthState> = authService.authState
    val firestoreSyncStatus: StateFlow<SyncStatus> = firestoreService.syncStatus

    val isFirebaseConfigured: Boolean
        get() = FirebaseManager.isConfigured()

    fun getWebClientId(): String? = FirebaseManager.getWebClientId(context)

    @Volatile
    private var deferredInitStarted: Boolean = false

    init {
        // Priority 1 (Essential, fast, non-blocking, zero network):
        // Preferences are already pre-loaded in WaveRadioApp.onCreate(); loadPreferences is a fast no-op guard here.
        WavePlaybackCoordinator.loadPreferences(context)
        AdaptivePerformanceCoordinator.loadPreference(context)
        registerPlaybackTransportDelegate()
        observeCurrentStationFavoriteStatus()

        // On warm start / background resume where PlaybackService is ALREADY alive, reconnect immediately
        // so active background radio playback stays in sync with zero Media3 restart.
        // On a genuinely fresh cold launch, defer MediaController binding until Home is interactive or Play is tapped.
        if (WavePlaybackCoordinator.diagnostics.value.serviceAlive) {
            setupMediaController()
        }

        // Load local listening history profile off the main thread immediately in parallel with splash/Home
        viewModelScope.launch(Dispatchers.IO) {
            _listeningProfile.value = listeningHistoryStore.loadProfile(activeListeningProfileKey)
        }
    }

    /**
     * Priority 2 (Post-Home-interactive):
     * Invoked once Home becomes visible and interactive (after splash dismissal or immediately on NONE/warm start).
     * Starts non-essential background services (Media3 controller bind if idle, Firestore sync, throttled Firebase
     * profile reload, Akashvani stale-cache refresh, network monitor) without blocking cold startup.
     */
    fun onHomeInteractive() {
        if (deferredInitStarted) return
        deferredInitStarted = true
        setupMediaController()
        registerNetworkRecoveryListener()
        startListeningTimer()
        initWebPlayback()
        initFirebaseAuthSync()
        authService.refreshCurrentUserProfile(force = false)
        startPeriodicAkashvaniSync()
        repository.scheduleDeferredAkashvaniSyncIfStale()
        observeCurrentStationLogoUpdates()
    }

    private fun registerPlaybackTransportDelegate() {
        WavePlaybackCoordinator.transportDelegate = object : WaveTransportDelegate {
            override fun onNextStationRequested() {
                viewModelScope.launch(Dispatchers.Main) { nextStation() }
            }
            override fun onPreviousStationRequested() {
                viewModelScope.launch(Dispatchers.Main) { prevStation() }
            }
            override fun onRetryCurrentStationRequested() {
                viewModelScope.launch(Dispatchers.Main) { retryCurrentStation() }
            }
            override fun onToggleCurrentFavoriteRequested() {
                _currentStation.value?.let { toggleFavorite(it.id) }
            }
            override fun onExplicitStopRequested() {
                viewModelScope.launch(Dispatchers.Main) { stopPlaybackExplicitly() }
            }
        }
        WavePlaybackCoordinator.onRawPlayerError = { stationId, error ->
            viewModelScope.launch(Dispatchers.Main) {
                val now = System.currentTimeMillis()
                if (now - lastHandledRawErrorAt < 400L) return@launch
                val activeId = _currentStation.value?.id ?: -1
                if (stationId != -1 && activeId != -1 && stationId != activeId) return@launch
                lastHandledRawErrorAt = now
                handleExoPlaybackException(error)
            }
        }
    }

    private fun observeCurrentStationFavoriteStatus() {
        viewModelScope.launch {
            combine(_currentStation, favoriteStations) { current, favs ->
                current != null && favs.any { it.id == current.id }
            }.collect { isFav ->
                WavePlaybackCoordinator.setCurrentStationFavorite(isFav)
                val cur = _currentStation.value
                if (cur != null) {
                    syncStatusToPlaybackService(
                        state = playbackState.value,
                        station = cur,
                        errorText = _playbackErrorMessage.value,
                        isFavorite = isFav
                    )
                }
            }
        }
    }

    fun refreshUserProfile() {
        authService.refreshCurrentUserProfile()
    }

    private fun observeCurrentStationLogoUpdates() {
        viewModelScope.launch {
            repository.stations.collect { list ->
                val cur = _currentStation.value ?: return@collect
                val latest = list.firstOrNull { it.id == cur.id } ?: return@collect
                if (latest.logo != cur.logo || latest.image != cur.image) {
                    val updated = cur.copy(logo = latest.logo, image = latest.image)
                    _currentStation.value = updated
                    syncStatusToPlaybackService(
                        state = playbackState.value,
                        station = updated,
                        errorText = _playbackErrorMessage.value
                    )
                }
            }
        }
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
        // Skip network checks during cold start onStart(); run only on genuine background resume after Home is live
        if (!deferredInitStarted) return
        if (repository.isAkashvaniStale()) {
            viewModelScope.launch {
                repository.syncAkashvani(force = false)
            }
        }
        if (healthScannerDelegate.isInitialized()) {
            healthScanner.checkScheduledScanOnForeground()
        }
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

    private fun isNetworkConnected(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    private fun syncStatusToPlaybackService(
        state: WavePlaybackState,
        station: Station? = _currentStation.value,
        errorText: String? = null,
        isFavorite: Boolean = WavePlaybackCoordinator.currentStationIsFavorite.value
    ) {
        try {
            val intent = Intent(context, PlaybackService::class.java).apply {
                action = PlaybackService.ACTION_SYNC_PLAYBACK_STATUS
                putExtra(PlaybackService.EXTRA_STATE_NAME, state.name)
                if (!errorText.isNullOrBlank()) {
                    putExtra(PlaybackService.EXTRA_ERROR_TEXT, errorText)
                }
                putExtra(PlaybackService.EXTRA_IS_FAVORITE, isFavorite)
                if (station != null) {
                    putExtra(PlaybackService.EXTRA_STATION_ID, station.id)
                    putExtra(PlaybackService.EXTRA_STATION_NAME, station.name)
                    putExtra(PlaybackService.EXTRA_STATION_CATEGORY, station.category)
                    putExtra(PlaybackService.EXTRA_STATION_LOGO, station.logo)
                }
            }
            context.startService(intent)
        } catch (e: Exception) {
            Log.d("MainViewModel", "PlaybackService status sync skipped: ${e.message}")
        }
    }

    private fun registerNetworkRecoveryListener() {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onLost(network: Network) {
                    viewModelScope.launch(Dispatchers.Main) {
                        if (!isNetworkConnected()) {
                            val currentState = playbackState.value
                            if (_isPlaying.value || _isLoading.value || currentState.isLoadingOrRecovering) {
                                networkLostDuringPlayback = true
                                _isPlaying.value = false
                                _isLoading.value = false
                                val err = "Network unavailable — waiting for connection"
                                _playbackErrorMessage.value = err
                                WavePlaybackCoordinator.setPlaybackState(
                                    WavePlaybackState.NETWORK_UNAVAILABLE,
                                    errorReason = err
                                )
                                syncStatusToPlaybackService(
                                    state = WavePlaybackState.NETWORK_UNAVAILABLE,
                                    station = _currentStation.value,
                                    errorText = err
                                )
                            }
                        }
                    }
                }

                override fun onAvailable(network: Network) {
                    if (repository.isAkashvaniStale()) {
                        viewModelScope.launch { repository.syncAkashvani(force = true) }
                    }
                    val shouldAutoReconnect = playbackPreferences.value.autoReconnectEnabled &&
                        (networkLostDuringPlayback || playbackState.value == WavePlaybackState.NETWORK_UNAVAILABLE)
                    if (shouldAutoReconnect) {
                        networkLostDuringPlayback = false
                        val station = _currentStation.value
                        if (station != null && _playbackMode.value == PlaybackMode.NATIVE) {
                            viewModelScope.launch(Dispatchers.Main) {
                                WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.RECONNECTING)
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
        viewModelScope.launch {
            authService.authState.collect { state ->
                when (state) {
                    is UserAuthState.SignedIn -> {
                        activeListeningProfileKey = state.uid
                        _listeningProfile.value = listeningHistoryStore.loadProfile(activeListeningProfileKey)
                        if (state.displayName.isNotBlank() && (_userName.value == "User" || _userName.value.isBlank())) {
                            _userName.value = state.displayName
                            sharedPreferences.edit().putString("username", state.displayName).apply()
                        }
                        val authPhoto = state.photoUrl?.trim().orEmpty()
                        if (authPhoto.isNotBlank() && _userAvatarPreference.value.cloudPhotoUrl != authPhoto) {
                            persistAvatarPreferenceLocally(
                                _userAvatarPreference.value.copy(cloudPhotoUrl = authPhoto)
                            )
                        }
                        syncWithFirestore(state.uid)
                    }
                    is UserAuthState.SignedOut -> {
                        activeListeningProfileKey = "local_default"
                        _listeningProfile.value = listeningHistoryStore.loadProfile(activeListeningProfileKey)
                        firestoreService.stopListening()
                        if (_userAvatarPreference.value.cloudPhotoUrl.isNotBlank()) {
                            persistAvatarPreferenceLocally(
                                _userAvatarPreference.value.copy(cloudPhotoUrl = "")
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    fun triggerCloudSync() {
        val authState = authService.authState.value
        if (authState is UserAuthState.SignedIn) {
            syncWithFirestore(authState.uid, forceUpload = true)
        }
    }

    private fun applyCloudAvatarPreference(cloudData: CloudUserData) {
        val authPhoto = (authService.authState.value as? UserAuthState.SignedIn)?.photoUrl?.trim().orEmpty()
        val resolvedCloudPhoto = cloudData.photoURL.trim().ifBlank { authPhoto }
        val resolvedType = AvatarType.fromId(cloudData.avatarType)
        val resolvedAvatarId = PredefinedAvatar.fromIdOrDefault(cloudData.selectedAvatarId).id
        val nextPref = com.example.ui.mobile.UserAvatarPreference(
            avatarType = resolvedType,
            selectedAvatarId = resolvedAvatarId,
            cloudPhotoUrl = resolvedCloudPhoto
        )
        if (_userAvatarPreference.value != nextPref) {
            persistAvatarPreferenceLocally(nextPref)
        }
    }

    private fun syncWithFirestore(uid: String, forceUpload: Boolean = false) {
        viewModelScope.launch {
            val result = firestoreService.fetchUserData(uid)
            val cloudData = result.getOrNull()

            if (cloudData != null && !forceUpload) {
                if (cloudData.displayName.isNotBlank() && cloudData.displayName != _userName.value) {
                    _userName.value = cloudData.displayName
                    sharedPreferences.edit().putString("username", cloudData.displayName).apply()
                }
                if (cloudData.tagline.isNotBlank() && cloudData.tagline != _userTagline.value) {
                    _userTagline.value = cloudData.tagline
                    sharedPreferences.edit().putString("user_tagline", cloudData.tagline).apply()
                }
                if (cloudData.avatarSeed.isNotBlank() && cloudData.avatarSeed != _userAvatarSeed.value) {
                    _userAvatarSeed.value = cloudData.avatarSeed
                    sharedPreferences.edit().putString("avatar_seed", cloudData.avatarSeed).apply()
                }
                applyCloudAvatarPreference(cloudData)
                applyCloudStartupAnimationPreference(cloudData.startupAnimation)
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
            firestoreService.startListeningToUserData(uid) { updatedCloudData ->
                if (updatedCloudData.displayName.isNotBlank() && updatedCloudData.displayName != _userName.value) {
                    _userName.value = updatedCloudData.displayName
                    sharedPreferences.edit().putString("username", updatedCloudData.displayName).apply()
                }
                if (updatedCloudData.tagline.isNotBlank() && updatedCloudData.tagline != _userTagline.value) {
                    _userTagline.value = updatedCloudData.tagline
                    sharedPreferences.edit().putString("user_tagline", updatedCloudData.tagline).apply()
                }
                if (updatedCloudData.avatarSeed.isNotBlank() && updatedCloudData.avatarSeed != _userAvatarSeed.value) {
                    _userAvatarSeed.value = updatedCloudData.avatarSeed
                    sharedPreferences.edit().putString("avatar_seed", updatedCloudData.avatarSeed).apply()
                }
                applyCloudAvatarPreference(updatedCloudData)
                applyCloudStartupAnimationPreference(updatedCloudData.startupAnimation)
            }
        }
    }

    private fun applyCloudStartupAnimationPreference(cloudModeId: String) {
        val parsed = StartupAnimationMode.fromId(cloudModeId) ?: return
        if (_startupAnimationMode.value != parsed) {
            _startupAnimationMode.value = parsed
            sharedPreferences.edit()
                .putString(StartupAnimationPolicy.PREF_KEY_STARTUP_ANIMATION, parsed.id)
                .putBoolean(StartupAnimationPolicy.PREF_KEY_HAS_LAUNCHED_BEFORE, true)
                .apply()
        }
    }

    private suspend fun buildCurrentCloudProfile(targetUid: String): CloudUserData {
        val favs = repository.favoriteStations.first()
        val favIds = favs.map { it.id }
        val streak = _streakData.value
        val signedIn = authService.authState.value as? UserAuthState.SignedIn
        val pref = _userAvatarPreference.value
        val bestPhotoUrl = signedIn?.photoUrl?.trim().orEmpty().ifBlank { pref.cloudPhotoUrl }
        return CloudUserData(
            uid = targetUid,
            displayName = _userName.value,
            tagline = _userTagline.value,
            avatarSeed = _userAvatarSeed.value,
            email = signedIn?.email ?: "",
            photoURL = bestPhotoUrl,
            avatarType = pref.avatarType.id,
            selectedAvatarId = pref.selectedAvatarId,
            startupAnimation = _startupAnimationMode.value.id,
            favorites = favIds,
            streakDays = streak.currentStreak,
            longestStreakDays = streak.longestStreak,
            totalListeningSeconds = streak.totalListeningSeconds,
            liveSessionsCount = _liveSessionsCount.value,
            eqKnobs = _eqKnobs.value,
            lastSyncedAt = System.currentTimeMillis()
        )
    }

    fun uploadLocalDataToCloud(uid: String? = null) {
        val targetUid = uid ?: (authService.authState.value as? UserAuthState.SignedIn)?.uid ?: return
        viewModelScope.launch {
            val cloudData = buildCurrentCloudProfile(targetUid)
            firestoreService.saveUserData(cloudData)
        }
    }

    /**
     * Immediately switches the user's profile avatar to one of the bundled predefined
     * avatars (Aurora, Wave, Eclipse), caches locally for offline use, and syncs
     * only the changed avatar fields to Firestore under the authenticated user's UID.
     */
    fun selectPredefinedAvatar(avatar: PredefinedAvatar) {
        val current = _userAvatarPreference.value
        if (current.avatarType == AvatarType.PRESET && current.selectedAvatarId == avatar.id) return

        val signedIn = authService.authState.value as? UserAuthState.SignedIn
        val preservedPhotoUrl = signedIn?.photoUrl?.trim().orEmpty().ifBlank { current.cloudPhotoUrl }
        val updated = current.copy(
            avatarType = AvatarType.PRESET,
            selectedAvatarId = avatar.id,
            cloudPhotoUrl = preservedPhotoUrl
        )
        persistAvatarPreferenceLocally(updated)
        _userAvatarSeed.value = avatar.id
        sharedPreferences.edit().putString("avatar_seed", avatar.id).apply()

        val uid = signedIn?.uid ?: return
        viewModelScope.launch {
            val fallback = buildCurrentCloudProfile(uid)
            firestoreService.updateAvatarPreference(
                uid = uid,
                photoURL = preservedPhotoUrl,
                avatarType = AvatarType.PRESET,
                selectedAvatarId = avatar.id,
                fallbackProfile = fallback
            )
        }
    }

    /**
     * Switches the user's profile picture back to their Firebase Authentication Google photo
     * without modifying the actual Google account profile picture.
     */
    fun selectGoogleProfilePicture() {
        val signedIn = authService.authState.value as? UserAuthState.SignedIn ?: return
        val googlePhoto = signedIn.photoUrl?.trim().orEmpty().ifBlank { _userAvatarPreference.value.cloudPhotoUrl }
        if (googlePhoto.isBlank()) return

        val current = _userAvatarPreference.value
        if (current.avatarType == AvatarType.GOOGLE && current.cloudPhotoUrl == googlePhoto) return

        val updated = current.copy(
            avatarType = AvatarType.GOOGLE,
            cloudPhotoUrl = googlePhoto
        )
        persistAvatarPreferenceLocally(updated)

        viewModelScope.launch {
            val fallback = buildCurrentCloudProfile(signedIn.uid)
            firestoreService.updateAvatarPreference(
                uid = signedIn.uid,
                photoURL = googlePhoto,
                avatarType = AvatarType.GOOGLE,
                selectedAvatarId = updated.selectedAvatarId,
                fallbackProfile = fallback
            )
        }
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch {
            authService.signInWithGoogle(activity)
        }
    }

    fun attemptAutoSignIn(activity: Activity) {
        authService.attemptAutoSignIn(activity)
    }

    fun signOut() {
        authService.signOut(beforeSignOut = {
            firestoreService.stopListening()
        })
    }

    fun clearAuthError() {
        authService.clearError()
    }

    private fun initWebPlayback() {
        WebPlaybackManager.init(context)
        WebPlaybackManager.onWebPlaybackStarted = {
            _playbackMode.value = PlaybackMode.WEB
            mediaController?.stop()
            _isPlaying.value = false
        }
    }

    private fun setupMediaController() {
        if (mediaController != null || mediaControllerFuture != null) return
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        mediaControllerFuture = controllerFuture
        controllerFuture.addListener({
            try {
                mediaController = controllerFuture.get()
                mediaController?.let { controller ->
                    controller.volume = _volume.value
                    controller.addListener(object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            _isPlaying.value = isPlaying
                            if (isPlaying) {
                                _hasCurrentStationStartedPlaying.value = true
                                playbackTimeoutJob?.cancel()
                                networkLostDuringPlayback = false
                                _isLoading.value = false
                                _playbackErrorMessage.value = null
                                repository.clearPlaybackFailureDiagnostic()
                                WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.PLAYING)
                                val active = _currentStation.value
                                if (active != null) {
                                    syncStatusToPlaybackService(WavePlaybackState.PLAYING, active)
                                    startSixtySecondPlaybackVerification(active.id, activeAttemptUrl.ifBlank { active.url })
                                }
                            } else {
                                playbackVerificationJob?.cancel()
                                val curState = playbackState.value
                                if (!curState.isRecoverableFailure &&
                                    !curState.isLoadingOrRecovering &&
                                    curState != WavePlaybackState.EXPLICITLY_STOPPED &&
                                    curState != WavePlaybackState.IDLE &&
                                    controller.playbackState == Player.STATE_READY &&
                                    !controller.playWhenReady
                                ) {
                                    WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.PAUSED)
                                    syncStatusToPlaybackService(WavePlaybackState.PAUSED, _currentStation.value)
                                }
                            }
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            val currentWaveState = this@MainViewModel.playbackState.value
                            when (playbackState) {
                                Player.STATE_BUFFERING -> {
                                    _isLoading.value = true
                                    if (!currentWaveState.isRecoverableFailure &&
                                        currentWaveState != WavePlaybackState.RECONNECTING &&
                                        currentWaveState != WavePlaybackState.SWITCHING_STATION
                                    ) {
                                        WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.BUFFERING)
                                        syncStatusToPlaybackService(WavePlaybackState.BUFFERING, _currentStation.value)
                                    }
                                }
                                Player.STATE_READY -> {
                                    playbackTimeoutJob?.cancel()
                                    if (!currentWaveState.isRecoverableFailure) {
                                        _isLoading.value = false
                                        if (controller.isPlaying) {
                                            _hasCurrentStationStartedPlaying.value = true
                                            WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.PLAYING)
                                        } else if (currentWaveState != WavePlaybackState.EXPLICITLY_STOPPED) {
                                            WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.PAUSED)
                                        }
                                    }
                                }
                                Player.STATE_IDLE -> {
                                    if (!currentWaveState.isRecoverableFailure &&
                                        !currentWaveState.isLoadingOrRecovering
                                    ) {
                                        _isLoading.value = false
                                        _isPlaying.value = false
                                    }
                                }
                                else -> Unit
                            }
                        }

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            mediaItem?.let { item ->
                                val id = item.mediaId.toIntOrNull() ?: -1
                                val found = repository.getStationById(id)
                                if (found != null && found.id != _currentStation.value?.id) {
                                    _currentStation.value = found
                                    _hasCurrentStationStartedPlaying.value = false
                                    activeAttemptStationId = found.id
                                    activeAttemptUrl = found.url
                                    activeCandidateUrls = found.allCandidateUrls()
                                    activeCandidateIndex = 0
                                    airRefreshedForAttempt = false
                                    recoveryRetryCount = 0
                                    playbackVerificationJob?.cancel()
                                    sharedPreferences.edit().putInt("last_played_station_id", found.id).apply()
                                    WavePlaybackCoordinator.updateActiveStationInfo(
                                        found.id, found.name, found.category, found.url
                                    )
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
                                    // If user skipped via lock-screen Next/Prev onto an AIR station, ensure fresh live URL
                                    if (StationMerger.isAkashvaniStation(found) &&
                                        reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK
                                    ) {
                                        playStation(found)
                                    }
                                }
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            val now = System.currentTimeMillis()
                            if (now - lastHandledRawErrorAt < 400L) return
                            lastHandledRawErrorAt = now
                            handleExoPlaybackException(error)
                        }
                    })

                    // Reconnect ONLY to a genuinely active Media3 playback session.
                    // Never restore a stale paused or idle station on a fresh app launch.
                    val isIdleOrEnded = controller.playbackState == Player.STATE_IDLE ||
                        controller.playbackState == Player.STATE_ENDED
                    val isBuffering = controller.playbackState == Player.STATE_BUFFERING
                    val isExplicitlyStopped = playbackState.value == WavePlaybackState.EXPLICITLY_STOPPED
                    val shouldReconnect = PlaybackRecoveryPolicy.shouldReconnectActiveMediaSession(
                        hasMediaItem = controller.currentMediaItem != null,
                        isPlaying = controller.isPlaying,
                        playWhenReady = controller.playWhenReady,
                        isBuffering = isBuffering,
                        isIdleOrEnded = isIdleOrEnded,
                        isExplicitlyStopped = isExplicitlyStopped
                    )

                    if (shouldReconnect) {
                        val currentlyPlaying = controller.isPlaying
                        _isPlaying.value = currentlyPlaying
                        _isLoading.value = isBuffering
                        controller.currentMediaItem?.let { mediaItem ->
                            val id = mediaItem.mediaId.toIntOrNull() ?: -1
                            val matched = repository.getStationById(id)
                            if (matched != null) {
                                _currentStation.value = matched
                            }
                        }
                        if (currentlyPlaying) {
                            _hasCurrentStationStartedPlaying.value = true
                            WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.PLAYING)
                        }
                    } else if (_currentStation.value == null) {
                        _isPlaying.value = false
                        _isLoading.value = false
                        _hasCurrentStationStartedPlaying.value = false
                        _playbackErrorMessage.value = null
                        if (controller.currentMediaItem != null) {
                            // Clear any stale paused/idle media item so no stale notification lingers
                            controller.stop()
                            controller.clearMediaItems()
                        }
                        WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.IDLE)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun handleExoPlaybackException(error: PlaybackException) {
        playbackTimeoutJob?.cancel()
        playbackVerificationJob?.cancel()
        _isPlaying.value = false
        val detailReason = formatPlaybackException(error)
        val isUnsupported = error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED
        handlePlaybackFailure(
            reason = detailReason,
            errorCode = error.errorCode,
            errorCodeName = error.errorCodeName,
            isUnsupportedFormat = isUnsupported,
            expectedGeneration = activeAttemptGeneration
        )
    }

    /**
     * Verifies at least 60 seconds of genuine continuous audio playback before promoting a station
     * to VERIFIED_WORKING. Never marks a stream verified on HTTP 200 or initial connect alone.
     */
    private fun startSixtySecondPlaybackVerification(stationId: Int, streamUrl: String) {
        playbackVerificationJob?.cancel()
        playbackVerificationJob = viewModelScope.launch {
            var verifiedSec = 0
            while (isActive && verifiedSec < LIVE_VERIFY_REQUIRED_SECONDS) {
                delay(1_000L)
                val ctrl = mediaController
                val current = _currentStation.value
                if (current == null || current.id != stationId || ctrl == null) return@launch
                if (ctrl.isPlaying && ctrl.playbackState == Player.STATE_READY) {
                    verifiedSec++
                }
            }
            val active = repository.getStationById(stationId) ?: return@launch
            val isAir = StationMerger.isAkashvaniStation(active)
            val promoted = !isAir && streamUrl.isNotBlank() && !streamUrl.equals(active.url, ignoreCase = true)
            val reorderedAlts = if (promoted) {
                activeCandidateUrls.filterNot { it.equals(streamUrl, ignoreCase = true) }
            } else {
                null
            }
            repository.updateStationStatus(
                stationId = active.id,
                status = StreamStatus.VERIFIED_WORKING,
                note = if (promoted) {
                    "Verified ${LIVE_VERIFY_REQUIRED_SECONDS}s live audio via alternate stream"
                } else {
                    "Verified ${LIVE_VERIFY_REQUIRED_SECONDS}s continuous live audio playback"
                },
                verifiedAt = System.currentTimeMillis(),
                promotedUrl = if (promoted) streamUrl else null,
                updatedAlternates = reorderedAlts,
                repaired = promoted
            )
            repository.getStationById(active.id)?.let { updated ->
                if (_currentStation.value?.id == updated.id) {
                    _currentStation.value = updated
                }
            }
        }
    }

    private fun formatPlaybackException(error: PlaybackException): String {
        val cause = error.cause
        if (cause is HttpDataSource.InvalidResponseCodeException) {
            return "HTTP ${cause.responseCode} ${cause.responseMessage.orEmpty()} (${error.errorCodeName})".trim()
        }
        if (cause is HttpDataSource.InvalidContentTypeException) {
            return "Invalid content-type: ${cause.contentType} (${error.errorCodeName})"
        }
        val msg = error.localizedMessage?.take(100)
        return if (!msg.isNullOrBlank()) "$msg (${error.errorCodeName})" else error.errorCodeName
    }

    fun syncPlaybackState() {
        // Only trigger throttled Firebase profile refresh on warm foreground resumes (never on cold startup)
        if (deferredInitStarted) {
            authService.refreshCurrentUserProfile(force = false)
        }
        if (_playbackMode.value == PlaybackMode.WEB) {
            _isPlaying.value = WebPlaybackManager.currentMetadata.value.isPlaying
            return
        }
        // Reconnect immediately if background PlaybackService is alive and controller is not yet bound
        if (mediaController == null && WavePlaybackCoordinator.diagnostics.value.serviceAlive) {
            setupMediaController()
        }
        mediaController?.let { controller ->
            val playing = controller.isPlaying
            val isBuffering = controller.playbackState == Player.STATE_BUFFERING
            val isIdleOrEnded = controller.playbackState == Player.STATE_IDLE ||
                controller.playbackState == Player.STATE_ENDED
            val shouldReconnect = PlaybackRecoveryPolicy.shouldReconnectActiveMediaSession(
                hasMediaItem = controller.currentMediaItem != null,
                isPlaying = playing,
                playWhenReady = controller.playWhenReady,
                isBuffering = isBuffering,
                isIdleOrEnded = isIdleOrEnded,
                isExplicitlyStopped = playbackState.value == WavePlaybackState.EXPLICITLY_STOPPED
            )

            _isPlaying.value = playing
            if (playing) {
                _hasCurrentStationStartedPlaying.value = true
            }
            _isLoading.value = isBuffering

            if (shouldReconnect || _currentStation.value != null) {
                controller.currentMediaItem?.let { item ->
                    val id = item.mediaId.toIntOrNull() ?: -1
                    val matched = repository.getStationById(id)
                    if (matched != null && _currentStation.value?.id != matched.id) {
                        _currentStation.value = matched
                    }
                }
            }
        }
    }

    /**
     * Centralized, bounded playback recovery powered by [PlaybackRecoveryPolicy]:
     * 1. Guards against stale callbacks from previously switched stations via [expectedGeneration].
     * 2. Records exact HTTP/ExoPlayer failure reason in diagnostics.
     * 3. Checks network connectivity first -> transitions cleanly to NETWORK_UNAVAILABLE when offline.
     * 4. For AIR stations: force-refreshes live GitHub JSON FIRST.
     * 5. For stations with alternate streams: falls back cleanly with bounded backoff.
     * 6. For transient IO/timeouts: retries with exponential backoff (never infinite loops).
     * 7. When exhausted: preserves active station & persistent MediaSession notification so user
     *    can immediately Retry, Skip Next, or Skip Previous without losing notification controls.
     */
    private fun handlePlaybackFailure(
        reason: String,
        errorCode: Int = 0,
        errorCodeName: String = "",
        isUnsupportedFormat: Boolean = false,
        expectedGeneration: Long = activeAttemptGeneration
    ) {
        if (expectedGeneration != activeAttemptGeneration) {
            Log.d("MainViewModel", "Ignoring stale playback error from generation $expectedGeneration")
            return
        }
        val station = _currentStation.value ?: run {
            _isLoading.value = false
            return
        }

        val failedUrl = activeAttemptUrl.ifBlank { station.url }
        repository.recordPlaybackFailureDiagnostic(station.name, failedUrl, reason)

        val prefs = playbackPreferences.value
        val online = isNetworkConnected()
        val failureKind = PlaybackRecoveryPolicy.classifyError(
            isNetworkConnected = online,
            errorCodeName = errorCodeName,
            rawReason = reason,
            isUnsupportedFormat = isUnsupportedFormat
        )
        val decision = PlaybackRecoveryPolicy.decide(
            PlaybackRecoveryPolicy.RecoveryInput(
                stationName = station.name,
                isAirStation = StationMerger.isAkashvaniStation(station),
                airAlreadyRefreshed = airRefreshedForAttempt,
                candidateUrls = if (activeAttemptStationId == station.id) activeCandidateUrls else station.allCandidateUrls(),
                currentCandidateIndex = activeCandidateIndex,
                recoveryAttemptsSoFar = recoveryRetryCount,
                isNetworkConnected = online,
                failureKind = failureKind,
                rawReason = reason,
                autoReconnectEnabled = prefs.autoReconnectEnabled,
                autoSkipEnabled = prefs.autoSkipFailedStation
            )
        )

        when (decision) {
            is PlaybackRecoveryPolicy.RecoveryDecision.RefreshAkashvaniAndRetry -> {
                airRefreshedForAttempt = true
                recoveryRetryCount++
                _isLoading.value = true
                val msg = "Refreshing live Akashvani stream..."
                _playbackErrorMessage.value = msg
                WavePlaybackCoordinator.setPlaybackState(
                    WavePlaybackState.RECONNECTING,
                    errorReason = reason,
                    errorCode = errorCode,
                    retryAttempt = recoveryRetryCount
                )
                syncStatusToPlaybackService(WavePlaybackState.RECONNECTING, station, msg)
                playbackJob?.cancel()
                playbackJob = viewModelScope.launch {
                    if (decision.backoffMs > 0) delay(decision.backoffMs)
                    if (expectedGeneration != activeAttemptGeneration) return@launch
                    val refreshed = repository.ensureFreshAkashvaniForPlayback(station, forceRefresh = true)
                    if (expectedGeneration != activeAttemptGeneration) return@launch
                    _currentStation.value = refreshed
                    val freshUrl = refreshed.url.trim()
                    activeCandidateUrls = refreshed.allCandidateUrls()
                    activeCandidateIndex = 0
                    if (freshUrl.isNotBlank()) {
                        startStreamUrlSuspend(refreshed, freshUrl, expectedGeneration)
                    } else {
                        finalizePlaybackFailure(
                            station = refreshed,
                            finalState = WavePlaybackState.STATION_UNAVAILABLE,
                            reason = reason,
                            userMessage = "${refreshed.name} temporarily unavailable",
                            errorCode = errorCode,
                            isUnsupportedFormat = isUnsupportedFormat,
                            shouldAutoSkipNext = prefs.autoSkipFailedStation
                        )
                    }
                }
            }
            is PlaybackRecoveryPolicy.RecoveryDecision.SwitchToAlternateUrl -> {
                activeCandidateIndex = decision.nextCandidateIndex
                recoveryRetryCount++
                _isLoading.value = true
                val msg = "Switching to alternate stream (${recoveryRetryCount}/${PlaybackRecoveryPolicy.MAX_RECOVERY_ATTEMPTS})..."
                _playbackErrorMessage.value = msg
                WavePlaybackCoordinator.setPlaybackState(
                    WavePlaybackState.RECONNECTING,
                    errorReason = reason,
                    errorCode = errorCode,
                    retryAttempt = recoveryRetryCount
                )
                syncStatusToPlaybackService(WavePlaybackState.RECONNECTING, station, msg)
                playbackJob?.cancel()
                playbackJob = viewModelScope.launch {
                    if (decision.backoffMs > 0) delay(decision.backoffMs)
                    if (expectedGeneration != activeAttemptGeneration) return@launch
                    startStreamUrlSuspend(station, decision.url, expectedGeneration)
                }
            }
            is PlaybackRecoveryPolicy.RecoveryDecision.RetrySameUrlWithBackoff -> {
                recoveryRetryCount++
                _isLoading.value = true
                val msg = "Reconnecting (${recoveryRetryCount}/${PlaybackRecoveryPolicy.MAX_RECOVERY_ATTEMPTS})..."
                _playbackErrorMessage.value = msg
                WavePlaybackCoordinator.setPlaybackState(
                    WavePlaybackState.RECONNECTING,
                    errorReason = reason,
                    errorCode = errorCode,
                    retryAttempt = recoveryRetryCount
                )
                syncStatusToPlaybackService(WavePlaybackState.RECONNECTING, station, msg)
                playbackJob?.cancel()
                playbackJob = viewModelScope.launch {
                    delay(decision.backoffMs)
                    if (expectedGeneration != activeAttemptGeneration) return@launch
                    startStreamUrlSuspend(station, activeAttemptUrl.ifBlank { station.url }, expectedGeneration)
                }
            }
            is PlaybackRecoveryPolicy.RecoveryDecision.Exhausted -> {
                finalizePlaybackFailure(
                    station = station,
                    finalState = decision.finalState,
                    reason = reason,
                    userMessage = decision.userFacingMessage,
                    errorCode = errorCode,
                    isUnsupportedFormat = isUnsupportedFormat,
                    shouldAutoSkipNext = decision.shouldAutoSkipNext
                )
            }
        }
    }

    private fun finalizePlaybackFailure(
        station: Station,
        finalState: WavePlaybackState,
        reason: String,
        userMessage: String,
        errorCode: Int = 0,
        isUnsupportedFormat: Boolean = false,
        shouldAutoSkipNext: Boolean = false
    ) {
        _isPlaying.value = false
        _isLoading.value = false
        if (finalState == WavePlaybackState.NETWORK_UNAVAILABLE) {
            networkLostDuringPlayback = true
        }
        val finalStatus = when {
            isUnsupportedFormat -> StreamStatus.UNSUPPORTED
            finalState == WavePlaybackState.NETWORK_UNAVAILABLE -> station.status
            else -> StreamStatus.TEMPORARILY_UNAVAILABLE
        }
        if (finalState != WavePlaybackState.NETWORK_UNAVAILABLE) {
            repository.updateStationStatus(
                stationId = station.id,
                status = finalStatus,
                note = reason.take(120)
            )
            repository.getStationById(station.id)?.let { _currentStation.value = it }
        }
        _playbackErrorMessage.value = userMessage
        WavePlaybackCoordinator.setPlaybackState(
            state = finalState,
            errorReason = reason,
            errorCode = errorCode,
            retryAttempt = recoveryRetryCount
        )
        // Push recoverable failure status to PlaybackService so notification stays alive & honest
        syncStatusToPlaybackService(
            state = finalState,
            station = _currentStation.value ?: station,
            errorText = userMessage
        )
        if (shouldAutoSkipNext) {
            viewModelScope.launch {
                delay(1_800L)
                if (_currentStation.value?.id == station.id && playbackState.value == finalState) {
                    nextStation()
                }
            }
        }
    }

    fun retryCurrentStation() {
        val station = _currentStation.value ?: return
        playStation(station)
    }

    fun stopPlaybackExplicitly() {
        activeAttemptGeneration = WavePlaybackCoordinator.nextSwitchGeneration()
        playbackJob?.cancel()
        playbackTimeoutJob?.cancel()
        playbackVerificationJob?.cancel()
        networkLostDuringPlayback = false
        _isPlaying.value = false
        _hasCurrentStationStartedPlaying.value = false
        _isLoading.value = false
        _playbackErrorMessage.value = null
        WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.EXPLICITLY_STOPPED)
        try {
            val stopIntent = Intent(context, PlaybackService::class.java).apply {
                action = PlaybackService.ACTION_STOP_RADIO
            }
            context.startService(stopIntent)
        } catch (_: Exception) {
            mediaController?.stop()
        }
    }

    /**
     * Explicitly stops playback and clears the selected station so the mobile home banner
     * transitions cleanly back to the time-based Welcome Banner.
     */
    fun clearCurrentStation() {
        stopPlaybackExplicitly()
        _currentStation.value = null
        _hasCurrentStationStartedPlaying.value = false
        WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.IDLE)
    }

    fun playStation(station: Station) {
        // Ensure Media3 controller is bound on demand if user taps Play before deferred Home init finishes
        setupMediaController()
        val generation = WavePlaybackCoordinator.nextSwitchGeneration()
        activeAttemptGeneration = generation
        playbackJob?.cancel()
        playbackTimeoutJob?.cancel()
        playbackVerificationJob?.cancel()
        _playbackErrorMessage.value = null
        _playbackMode.value = PlaybackMode.NATIVE
        WebPlaybackManager.stopWebPlayback(context)

        val latestStation = repository.getStationById(station.id) ?: station
        val isSwitching = _currentStation.value != null && _currentStation.value?.id != latestStation.id
        _currentStation.value = latestStation
        _hasCurrentStationStartedPlaying.value = false
        _playbackSessionSeconds.value = 0L
        sharedPreferences.edit().putInt("last_played_station_id", latestStation.id).apply()
        incrementLiveSessionsCount()
        _isLoading.value = true
        _isPlaying.value = false

        activeAttemptStationId = latestStation.id
        activeAttemptUrl = latestStation.url
        activeCandidateUrls = latestStation.allCandidateUrls()
        activeCandidateIndex = 0
        airRefreshedForAttempt = false
        recoveryRetryCount = 0

        val initialState = if (isSwitching) WavePlaybackState.SWITCHING_STATION else WavePlaybackState.CONNECTING
        WavePlaybackCoordinator.updateActiveStationInfo(
            latestStation.id, latestStation.name, latestStation.category, latestStation.url
        )
        WavePlaybackCoordinator.setPlaybackState(initialState, retryAttempt = 0)
        syncStatusToPlaybackService(initialState, latestStation)

        if (!isNetworkConnected()) {
            finalizePlaybackFailure(
                station = latestStation,
                finalState = WavePlaybackState.NETWORK_UNAVAILABLE,
                reason = "No active internet connection",
                userMessage = "Network unavailable — check your internet connection"
            )
            return
        }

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
            // Always fetch latest upstream Akashvani data before playing ANY AIR station (60s shared cache)
            if (StationMerger.isAkashvaniStation(target)) {
                target = repository.ensureFreshAkashvaniForPlayback(target, forceRefresh = false)
                if (generation != activeAttemptGeneration) return@launch
                _currentStation.value = target
                activeCandidateUrls = target.allCandidateUrls()
                activeCandidateIndex = 0
                WavePlaybackCoordinator.updateActiveStationInfo(
                    target.id, target.name, target.category, target.url
                )
            }

            if (generation != activeAttemptGeneration) return@launch
            WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.CONNECTING, retryAttempt = recoveryRetryCount)
            syncStatusToPlaybackService(WavePlaybackState.CONNECTING, target)

            val firstUrl = target.url.trim().ifBlank { activeCandidateUrls.firstOrNull().orEmpty() }
            if (firstUrl.isBlank()) {
                finalizePlaybackFailure(
                    station = target,
                    finalState = WavePlaybackState.STATION_UNAVAILABLE,
                    reason = "No stream URL available",
                    userMessage = "${target.name} has no playable stream URL"
                )
                return@launch
            }
            startStreamUrlSuspend(target, firstUrl, generation)
        }
    }

    private suspend fun startStreamUrlSuspend(
        station: Station,
        rawUrl: String,
        expectedGeneration: Long = activeAttemptGeneration
    ) {
        if (expectedGeneration != activeAttemptGeneration) return
        playbackTimeoutJob?.cancel()
        activeAttemptUrl = rawUrl

        var attempts = 0
        while (mediaController == null && attempts < 30) {
            delay(100)
            attempts++
        }
        if (expectedGeneration != activeAttemptGeneration) return

        val controller = mediaController ?: run {
            _isLoading.value = false
            val err = "Audio engine unavailable. Please try again."
            repository.recordPlaybackFailureDiagnostic(station.name, rawUrl, err)
            finalizePlaybackFailure(
                station = station,
                finalState = WavePlaybackState.PLAYBACK_FAILED,
                reason = err,
                userMessage = err
            )
            return
        }

        // Resolve .pls / .m3u playlists transparently before handing to ExoPlayer (leaves .m3u8 HLS intact)
        val playableUrl = try {
            repository.resolvePlayableUrl(rawUrl)
        } catch (_: Exception) {
            rawUrl
        }
        if (expectedGeneration != activeAttemptGeneration) return
        activeAttemptUrl = playableUrl
        WavePlaybackCoordinator.updateActiveStationInfo(
            station.id, station.name, station.category, playableUrl
        )

        val defaultLogoUri = android.net.Uri.parse("android.resource://${context.packageName}/${R.drawable.ic_notification_app_logo}")
        val sourceList = filteredStations.value.ifEmpty { stations.value }
        val currentIdx = sourceList.indexOfFirst { it.id == station.id }

        // Compact window of nearby stations (max 21 items) avoids Binder TransactionTooLargeException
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

        // Bounded playback timeout guard (15s) to detect stalled streams and trigger recovery
        playbackTimeoutJob = viewModelScope.launch {
            delay(PLAYBACK_TIMEOUT_MS)
            if (expectedGeneration != activeAttemptGeneration) return@launch
            val ctrl = mediaController
            if (_currentStation.value?.id == station.id &&
                ctrl != null &&
                !ctrl.isPlaying &&
                ctrl.playbackState != Player.STATE_READY
            ) {
                handlePlaybackFailure(
                    reason = "Connection timeout (15s without audio ready)",
                    errorCodeName = "IO_NETWORK_CONNECTION_TIMEOUT",
                    expectedGeneration = expectedGeneration
                )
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

        val isHls = streamUrl.contains(".m3u8", ignoreCase = true) ||
            station.formatHint.equals("HLS", ignoreCase = true)

        val builder = MediaItem.Builder()
            .setMediaId(station.id.toString())
            .setUri(streamUrl)
            .setMediaMetadata(meta)

        if (isHls) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            builder.setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setMaxPlaybackSpeed(1.02f)
                    .build()
            )
        }

        return builder.build()
    }

    private companion object {
        const val PLAYBACK_TIMEOUT_MS = PlaybackRecoveryPolicy.PLAYBACK_CONNECT_TIMEOUT_MS
        const val LIVE_VERIFY_REQUIRED_SECONDS = 60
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

        if (playbackState.value.isRecoverableFailure) {
            retryCurrentStation()
            return
        }

        mediaController?.let { controller ->
            if (controller.isPlaying) {
                controller.pause()
                _isPlaying.value = false
                WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.PAUSED)
                syncStatusToPlaybackService(WavePlaybackState.PAUSED, _currentStation.value)
            } else {
                val curr = _currentStation.value
                if (curr != null) {
                    playStation(curr)
                } else {
                    controller.play()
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
        val safeMinutes = minutes.coerceIn(0, 480)
        val totalSeconds = safeMinutes * 60
        _sleepTimerRemaining.value = safeMinutes
        _sleepTimerRemainingSeconds.value = totalSeconds
        if (totalSeconds > 0) {
            sleepTimerJob = viewModelScope.launch {
                var remainingSec = totalSeconds
                while (remainingSec > 0 && _sleepTimerRemainingSeconds.value > 0) {
                    delay(1000L)
                    remainingSec--
                    _sleepTimerRemainingSeconds.value = remainingSec
                    _sleepTimerRemaining.value = if (remainingSec == 0) 0 else ((remainingSec + 59) / 60)
                }
                if (_sleepTimerRemainingSeconds.value == 0) {
                    // Automatically stop/pause radio playback cleanly when sleep timer expires
                    mediaController?.pause()
                    _isPlaying.value = false
                    _isLoading.value = false
                    WebPlaybackManager.stopWebPlayback(context)
                    WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.PAUSED)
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

    fun setThemeMode(mode: com.example.ui.mobile.AppThemeMode) {
        _themeMode.value = mode
        sharedPreferences.edit().putString("app_theme_mode", mode.name).apply()
    }

    fun setShowMobileNavLabels(show: Boolean) {
        _showMobileNavLabels.value = show
        sharedPreferences.edit().putBoolean("mobile_show_nav_labels", show).apply()
    }

    fun setMobileStationsLayoutMode(mode: com.example.ui.mobile.MobileStationsLayoutMode) {
        _mobileStationsLayoutMode.value = mode
        sharedPreferences.edit().putString("mobile_stations_layout_mode", mode.wireValue).apply()
    }

    fun toggleMobileStationsLayoutMode() {
        setMobileStationsLayoutMode(_mobileStationsLayoutMode.value.toggled())
    }

    fun setAudioQuality(quality: String) {
        WavePlaybackCoordinator.updatePreferences(context) { it.copy(audioQuality = quality) }
    }

    fun setBackgroundPlayback(enabled: Boolean) {
        WavePlaybackCoordinator.updatePreferences(context) { it.copy(backgroundPlaybackEnabled = enabled) }
    }

    fun setAutoReconnect(enabled: Boolean) {
        WavePlaybackCoordinator.updatePreferences(context) { it.copy(autoReconnectEnabled = enabled) }
    }

    fun setAutoSkipFailedStation(enabled: Boolean) {
        WavePlaybackCoordinator.updatePreferences(context) { it.copy(autoSkipFailedStation = enabled) }
    }

    fun setAudioFocusEnabled(enabled: Boolean) {
        WavePlaybackCoordinator.updatePreferences(context) { it.copy(audioFocusEnabled = enabled) }
    }

    fun setBluetoothControlsEnabled(enabled: Boolean) {
        WavePlaybackCoordinator.updatePreferences(context) { it.copy(bluetoothControlsEnabled = enabled) }
    }

    fun setShowNotificationArtwork(enabled: Boolean) {
        WavePlaybackCoordinator.updatePreferences(context) { it.copy(showNotificationArtwork = enabled) }
    }

    fun setShowFavoriteInNotification(enabled: Boolean) {
        WavePlaybackCoordinator.updatePreferences(context) { it.copy(showFavoriteInNotification = enabled) }
    }

    fun setLockScreenControlsEnabled(enabled: Boolean) {
        WavePlaybackCoordinator.updatePreferences(context) { it.copy(lockScreenControlsEnabled = enabled) }
    }

    fun setPersistentSessionOnFailure(enabled: Boolean) {
        WavePlaybackCoordinator.updatePreferences(context) { it.copy(persistentSessionOnFailure = enabled) }
    }

    fun setCompactStationCards(enabled: Boolean) {
        WavePlaybackCoordinator.updatePreferences(context) { it.copy(compactStationCards = enabled) }
    }

    val performanceProfileMode: StateFlow<PerformanceProfileMode> = AdaptivePerformanceCoordinator.profileMode

    fun setPerformanceProfileMode(mode: PerformanceProfileMode) {
        AdaptivePerformanceCoordinator.setProfileMode(context, mode)
    }

    fun getAdaptivePerformanceSnapshot(): AdaptivePerformanceSnapshot {
        return AdaptivePerformanceCoordinator.resolveAdaptiveSnapshot(
            context = context,
            userReduceMotion = playbackPreferences.value.reduceAnimations
        )
    }

    fun setReduceAnimations(enabled: Boolean) {
        WavePlaybackCoordinator.updatePreferences(context) { it.copy(reduceAnimations = enabled) }
    }

    fun clearTemporaryCache(): Long {
        var clearedBytes = 0L
        try {
            logoManager.clearImageCache()
            val cacheDir = context.cacheDir
            cacheDir?.listFiles()?.forEach { file ->
                if (file.name != "image_cache") {
                    clearedBytes += if (file.isDirectory) {
                        file.walkTopDown().sumOf { it.length() }
                    } else {
                        file.length()
                    }
                    file.deleteRecursively()
                }
            }
            clearRecentSearches()
        } catch (_: Exception) {}
        return clearedBytes
    }

    fun estimateCacheSizeBytes(): Long {
        return try {
            context.cacheDir?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        } catch (_: Exception) {
            0L
        }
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
        setShowMobileNavLabels(false)
        WavePlaybackCoordinator.updatePreferences(context) { WavePlaybackPreferences() }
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
            WavePlaybackCoordinator.transportDelegate = null
            WavePlaybackCoordinator.onRawPlayerError = null
            if (healthScannerDelegate.isInitialized() && healthScanner.state.value.isRunning) {
                healthScanner.pauseScan()
            }
            if (logoManagerDelegate.isInitialized()) {
                logoManager.cleanup()
            }
            sleepTimerJob?.cancel()
            sleepTimerJob = null
            playbackJob?.cancel()
            playbackTimeoutJob?.cancel()
            playbackVerificationJob?.cancel()
            networkCallback?.let { cb ->
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                cm?.unregisterNetworkCallback(cb)
            }
            networkCallback = null
            firestoreService.stopListening()
            authService.cleanup()
            physicalEq?.release()
            physicalBassBoost?.release()
        } catch (_: Exception) {}
        physicalEq = null
        physicalBassBoost = null
        mediaControllerFuture?.let { MediaController.releaseFuture(it) }
        mediaControllerFuture = null
        mediaController = null
        super.onCleared()
    }

    fun isFavorite(stationId: Int): kotlinx.coroutines.flow.Flow<Boolean> {
        return kotlinx.coroutines.flow.flow {
            repository.favoriteStations.collect { list ->
                emit(list.any { it.id == stationId })
            }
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
        val sessionSec = _playbackSessionSeconds.value

        // Record ONLY confirmed, meaningful playback sessions (>= 10s of actual audio playing)
        // Never records accidental taps, buffering attempts, or failed streams.
        val activeStation = _currentStation.value
        if (activeStation != null && _isPlaying.value && _playbackMode.value == PlaybackMode.NATIVE) {
            if (sessionSec == com.example.recommendation.UserListeningProfile.MIN_MEANINGFUL_SECONDS) {
                _listeningProfile.value = listeningHistoryStore.recordSuccessfulPlayback(
                    profileKey = activeListeningProfileKey,
                    station = activeStation,
                    additionalSeconds = sessionSec,
                    incrementSessionCount = true
                )
            } else if (sessionSec > com.example.recommendation.UserListeningProfile.MIN_MEANINGFUL_SECONDS && sessionSec % 20L == 0L) {
                _listeningProfile.value = listeningHistoryStore.recordSuccessfulPlayback(
                    profileKey = activeListeningProfileKey,
                    station = activeStation,
                    additionalSeconds = 20L,
                    incrementSessionCount = false
                )
            }
        }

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
