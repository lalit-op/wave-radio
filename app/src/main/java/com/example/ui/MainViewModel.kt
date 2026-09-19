package com.example.ui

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
import com.example.data.Station
import com.example.data.StationRepository
import com.example.playback.PlaybackMode
import com.example.playback.PlaybackService
import com.example.playback.WebPlaybackManager
import com.example.playback.WebSongMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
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

    // Stations lists
    val stations: StateFlow<List<Station>> = repository.stations
    val favoriteStations = repository.favoriteStations
    val recentlyPlayedStations = repository.recentlyPlayedStations

    // Search and Filters
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeCategory = MutableStateFlow("All Channels")
    val activeCategory: StateFlow<String> = _activeCategory.asStateFlow()

    // Filtered Stations
    val filteredStations: StateFlow<List<Station>> = combine(
        stations,
        _searchQuery,
        _activeCategory
    ) { allStations, query, category ->
        allStations.filter { station ->
            val matchesCategory = when (category) {
                "All", "All Channels" -> true
                "AIR" -> station.category.equals("AIR", ignoreCase = true) || station.category.contains("All India", ignoreCase = true)
                "Bollywood" -> station.category.contains("Bollywood", ignoreCase = true)
                "Hindi FM" -> station.category.contains("Hindi", ignoreCase = true)
                "Classics & Evergreen" -> station.category.contains("Classic", ignoreCase = true) || station.category.contains("Evergreen", ignoreCase = true)
                "Bhakti" -> station.category.contains("Bhakt", ignoreCase = true)
                "Punjabi" -> station.category.contains("Punjabi", ignoreCase = true)
                "Tamil" -> station.category.contains("Tamil", ignoreCase = true)
                "Malayalam" -> station.category.contains("Malayalam", ignoreCase = true)
                "Telugu" -> station.category.contains("Telugu", ignoreCase = true)
                "Kannada" -> station.category.contains("Kannada", ignoreCase = true)
                "Bangla" -> station.category.contains("Bangla", ignoreCase = true) || station.category.contains("Bengali", ignoreCase = true)
                "Gujarati" -> station.category.contains("Gujarati", ignoreCase = true)
                "Marathi" -> station.category.contains("Marathi", ignoreCase = true)
                "North East" -> station.category.contains("North East", ignoreCase = true)
                "English" -> station.category.contains("English", ignoreCase = true)
                "News & Talk" -> station.category.contains("News", ignoreCase = true)
                "Artist Specials" -> station.category.contains("Artist", ignoreCase = true)
                "Community" -> station.category.contains("Community", ignoreCase = true)
                else -> station.category.equals(category, ignoreCase = true) || station.category.contains(category, ignoreCase = true)
            }
            val matchesSearch = query.isEmpty() ||
                    station.name.contains(query, ignoreCase = true) ||
                    station.slogan.contains(query, ignoreCase = true) ||
                    station.category.contains(query, ignoreCase = true) ||
                    station.location.contains(query, ignoreCase = true)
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

    init {
        setupMediaController()
        initPhysicalAudioEffects()
        registerAudioRouteListener()
        refreshAudioDevices(context)
        startListeningTimer()
        initWebPlayback()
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
            context.registerReceiver(object : BroadcastReceiver() {
                override fun onReceive(c: Context?, intent: Intent?) {
                    refreshAudioDevices(context)
                }
            }, filter)
        } catch (e: Exception) {
            Log.e("MainViewModel", "Register Receiver error: ${e.message}")
        }
    }

    private fun initPhysicalAudioEffects() {
        if (!audioFxSupported) return
        try {
            if (physicalEq == null) {
                physicalEq = Equalizer(0, 0).apply {
                    enabled = _eqEnabled.value
                }
            }
            if (physicalBassBoost == null) {
                physicalBassBoost = BassBoost(0, 0).apply {
                    enabled = _eqEnabled.value
                }
            }
            applyEqualizerToPhysical()
        } catch (t: Throwable) {
            audioFxSupported = false
            try {
                physicalEq?.release()
            } catch (_: Throwable) {}
            try {
                physicalBassBoost?.release()
            } catch (_: Throwable) {}
            physicalEq = null
            physicalBassBoost = null
            Log.w("MainViewModel", "Physical AudioFX unavailable on this system/device: ${t.message}")
        }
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
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            _isLoading.value = playbackState == Player.STATE_BUFFERING
                        }

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            mediaItem?.let { item ->
                                val id = item.mediaId.toIntOrNull() ?: -1
                                val found = stations.value.find { it.id == id }
                                if (found != null && found.id != _currentStation.value?.id) {
                                    _currentStation.value = found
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
                            _isPlaying.value = false
                            _isLoading.value = false
                            val stationName = _currentStation.value?.name ?: "Radio station"
                            _playbackErrorMessage.value = "$stationName stream is currently unavailable. Try another channel."
                        }
                    })

                    // Synchronize state with current item if playing
                    if (controller.isPlaying) {
                        controller.currentMediaItem?.let { mediaItem ->
                            val id = mediaItem.mediaId.toIntOrNull() ?: -1
                            _currentStation.value = stations.value.find { it.id == id }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun playStation(station: Station) {
        _playbackErrorMessage.value = null
        _playbackMode.value = PlaybackMode.NATIVE
        WebPlaybackManager.stopWebPlayback(context)

        _currentStation.value = station
        _playbackSessionSeconds.value = 0L
        sharedPreferences.edit().putInt("last_played_station_id", station.id).apply()
        _isLoading.value = true
        
        // Track played station in streak stats
        val currentStreakObj = _streakData.value
        val updatedPlayedSet = currentStreakObj.playedStationIds + station.id
        _streakData.value = currentStreakObj.copy(
            playedStationIds = updatedPlayedSet,
            todayListeningSeconds = currentStreakObj.todayListeningSeconds.coerceAtLeast(10L)
        )
        saveStreakToPrefs(_streakData.value)

        viewModelScope.launch {
            repository.addRecent(station.id)
        }

        viewModelScope.launch {
            var attempts = 0
            while (mediaController == null && attempts < 30) {
                delay(100)
                attempts++
            }

            mediaController?.let { controller ->
                val list = if (stations.value.isNotEmpty()) stations.value else filteredStations.value
                if (list.isNotEmpty() && list.any { it.id == station.id }) {
                    val mediaItems = list.map { s ->
                        val artUri = if (s.logo.isNotBlank()) {
                            android.net.Uri.parse(s.logo)
                        } else {
                            android.net.Uri.parse("https://lalit-op.github.io/harshu/radio/logo.png")
                        }
                        val subtitleText = if (s.category.isNotBlank()) s.category else "Live Radio"
                        val artistText = if (s.slogan.isNotBlank()) s.slogan else "$subtitleText • Wave Radio"
                        val metaBuilder = MediaMetadata.Builder()
                            .setTitle(s.name)
                            .setArtist(artistText)
                            .setSubtitle(subtitleText)
                            .setAlbumTitle("Wave Radio Live")
                            .setArtworkUri(artUri)

                        MediaItem.Builder()
                            .setMediaId(s.id.toString())
                            .setUri(s.url)
                            .setMediaMetadata(metaBuilder.build())
                            .build()
                    }
                    val targetIndex = list.indexOfFirst { it.id == station.id }.coerceAtLeast(0)
                    controller.setMediaItems(mediaItems, targetIndex, 0L)
                } else {
                    val artUri = if (station.logo.isNotBlank()) {
                        android.net.Uri.parse(station.logo)
                    } else {
                        android.net.Uri.parse("https://lalit-op.github.io/harshu/radio/logo.png")
                    }
                    val subtitleText = if (station.category.isNotBlank()) station.category else "Live Radio"
                    val artistText = if (station.slogan.isNotBlank()) station.slogan else "$subtitleText • Wave Radio"
                    val metaBuilder = MediaMetadata.Builder()
                        .setTitle(station.name)
                        .setArtist(artistText)
                        .setSubtitle(subtitleText)
                        .setAlbumTitle("Wave Radio Live")
                        .setArtworkUri(artUri)

                    val singleItem = MediaItem.Builder()
                        .setMediaId(station.id.toString())
                        .setUri(station.url)
                        .setMediaMetadata(metaBuilder.build())
                        .build()
                    controller.setMediaItem(singleItem)
                }
                controller.prepare()
                controller.play()
                _isPlaying.value = true
            } ?: run {
                _isLoading.value = false
            }
        }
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
                _isPlaying.value = false
            } else {
                val curr = _currentStation.value
                if (curr != null) {
                    playStation(curr)
                } else {
                    controller.play()
                    _isPlaying.value = true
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
        _isPlaying.value = false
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

    fun updateProfile(name: String, seed: String) {
        _userName.value = name
        _userAvatarSeed.value = seed
        sharedPreferences.edit()
            .putString("username", name)
            .putString("avatar_seed", seed)
            .apply()
    }

    private fun applyEqualizerToPhysical() {
        if (!audioFxSupported) return
        try {
            if (physicalEq == null) {
                initPhysicalAudioEffects()
            }

            physicalEq?.let { eq ->
                val isEqActive = _eqEnabled.value
                eq.enabled = isEqActive
                if (isEqActive && eq.numberOfBands > 0) {
                    val numBands = eq.numberOfBands.toInt()
                    val minLevel = eq.bandLevelRange[0] // e.g. -1500 millibels
                    val maxLevel = eq.bandLevelRange[1] // e.g. +1500 millibels
                    val bands = _eqBands.value

                    for (i in 0 until numBands) {
                        val bandVal = if (i < bands.size) bands[i] else 50
                        val millibels = minLevel + ((bandVal / 100f) * (maxLevel - minLevel)).toInt()
                        val targetLevel = millibels.coerceIn(minLevel.toInt(), maxLevel.toInt()).toShort()
                        eq.setBandLevel(i.toShort(), targetLevel)
                    }
                }
            }

            physicalBassBoost?.let { bass ->
                val isEqActive = _eqEnabled.value
                bass.enabled = isEqActive
                if (isEqActive) {
                    val subBassKnob = _eqKnobs.value.getOrElse(2) { 50 }
                    val strength = ((subBassKnob / 100f) * 1000).toInt().coerceIn(0, 1000).toShort()
                    if (bass.strengthSupported) {
                        bass.setStrength(strength)
                    }
                }
            }
        } catch (t: Throwable) {
            audioFxSupported = false
            Log.d("MainViewModel", "applyEqualizerToPhysical unavailable: ${t.message}")
        }
    }

    override fun onCleared() {
        try {
            physicalEq?.release()
            physicalBassBoost?.release()
        } catch (e: Exception) {
            Log.d("MainViewModel", "Release AudioFX error: ${e.message}")
        }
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
