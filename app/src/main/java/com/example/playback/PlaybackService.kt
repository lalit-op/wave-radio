package com.example.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import coil.Coil
import coil.request.CachePolicy
import coil.request.Disposable
import coil.request.ImageRequest
import com.example.MainActivity
import com.example.R
import com.example.WaveRadioApp
import com.example.data.Station
import com.example.data.StationMerger
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicLong

/**
 * Persistent AndroidX Media3 MediaSessionService for Wave Radio.
 *
 * Key architectural guarantees:
 * 1. Single persistent MediaSession and reusable primary ExoPlayer (never recreated on switch/error).
 * 2. Recoverable playback failures (broken URL, offline station, temporary network drop, expired AIR URL)
 *    NEVER release the player, clear the MediaItem, or terminate the MediaSession/service.
 * 3. Honest Media3 state exposure: on recoverable failure, playWhenReady=false & isPlaying=false
 *    (so Android detaches from foreground cleanly and NEVER falsely reports audio as playing),
 *    while preserving a non-IDLE recoverable state so Android's MediaNotificationManager does not
 *    discard the notification panel controls (Previous, Play/Retry, Next, Favourite).
 * 4. Strict artwork generation tracking and Coil request cancellation prevent delayed artwork from
 *    a previous station from ever overwriting the newly selected station's artwork.
 * 5. Completely isolated from the silent RadioHealthScannerEngine players.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    companion object {
        private const val TAG = "PlaybackService"
        const val CHANNEL_ID = "wave_radio_playback_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_STOP_RADIO = "com.example.playback.ACTION_STOP_RADIO"
        const val ACTION_RETRY_PLAYBACK = "com.example.playback.ACTION_RETRY_PLAYBACK"
        const val ACTION_TOGGLE_FAVORITE = "com.example.playback.ACTION_TOGGLE_FAVORITE"
        const val ACTION_SYNC_PLAYBACK_STATUS = "com.example.playback.ACTION_SYNC_PLAYBACK_STATUS"

        const val EXTRA_OPEN_SCREEN = "OPEN_SCREEN"
        const val EXTRA_STATE_NAME = "state_name"
        const val EXTRA_ERROR_TEXT = "error_text"
        const val EXTRA_IS_FAVORITE = "is_favorite"
        const val EXTRA_STATION_ID = "station_id"
        const val EXTRA_STATION_NAME = "station_name"
        const val EXTRA_STATION_CATEGORY = "station_category"
        const val EXTRA_STATION_LOGO = "station_logo"
    }

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var forwardingPlayer: RadioForwardingPlayer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var backgroundSwitchJob: Job? = null

    // Artwork cancellation & generation guard so previous station logos NEVER overwrite current station
    private val artworkGeneration = AtomicLong(0L)
    private var activeArtworkDisposable: Disposable? = null
    private var lastLoadedArtworkKey: String = ""

    private val defaultAppLogoUri: Uri by lazy {
        Uri.parse("android.resource://$packageName/${R.drawable.ic_notification_app_logo}")
    }

    override fun onCreate() {
        super.onCreate()
        WavePlaybackCoordinator.loadPreferences(this)
        createNotificationChannel()
        initializePlayer()
        setupNotificationProvider()
        observeCoordinatorUpdates()
        WavePlaybackCoordinator.updateServiceLifecycle(
            serviceAlive = true,
            sessionActive = mediaSession != null,
            playerInitialized = player != null
        )
    }

    private fun observeCoordinatorUpdates() {
        serviceScope.launch {
            WavePlaybackCoordinator.preferences.collectLatest { prefs ->
                player?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    prefs.audioFocusEnabled
                )
                forwardingPlayer?.persistentSessionOnFailure = prefs.persistentSessionOnFailure
                forwardingPlayer?.notifySessionMetadataAndStateChanged()
                refreshNotificationSafely()
            }
        }
        serviceScope.launch {
            WavePlaybackCoordinator.currentStationIsFavorite.collectLatest { isFav ->
                forwardingPlayer?.isCurrentStationFavorite = isFav
                updateCustomSessionLayout()
                refreshNotificationSafely()
            }
        }
    }

    private fun attachAudioEffects(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return
        WavePlaybackCoordinator.updateServiceLifecycle(audioSessionId = sessionId)
        try {
            releaseAudioEffects()
            equalizer = Equalizer(0, sessionId).apply { enabled = true }
            bassBoost = BassBoost(0, sessionId).apply { enabled = true }
        } catch (e: Throwable) {
            Log.d(TAG, "Audio effects bypassed: ${e.message}")
            releaseAudioEffects()
        }
    }

    private fun releaseAudioEffects() {
        try { equalizer?.release() } catch (_: Throwable) {}
        equalizer = null
        try { bassBoost?.release() } catch (_: Throwable) {}
        bassBoost = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Wave Radio Player",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Live radio station playback controls and status"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun setupNotificationProvider() {
        setMediaNotificationProvider(WaveMediaNotificationProvider(this))
    }

    private fun initializePlayer() {
        val hlsHttpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) WaveRadio/2.0 Chrome/124.0.0.0 Mobile Safari/537.36")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(18_000)
            .setDefaultRequestProperties(
                mapOf("Accept" to "application/vnd.apple.mpegurl, application/x-mpegURL, */*")
            )

        val progressiveHttpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) WaveRadio/2.0 Chrome/124.0.0.0 Mobile Safari/537.36")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(18_000)
            .setDefaultRequestProperties(
                mapOf(
                    "Icy-MetaData" to "1",
                    "Accept" to "*/*"
                )
            )

        val loadErrorPolicy = DefaultLoadErrorHandlingPolicy(/* minimumLoadableRetryCount = */ 3)
        val hlsMediaSourceFactory = HlsMediaSource.Factory(hlsHttpDataSourceFactory)
            .setAllowChunklessPreparation(true)
            .setLoadErrorHandlingPolicy(loadErrorPolicy)

        val defaultMediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(progressiveHttpDataSourceFactory)
            .setLoadErrorHandlingPolicy(loadErrorPolicy)

        val routingMediaSourceFactory = object : MediaSource.Factory {
            override fun setDrmSessionManagerProvider(drmSessionManagerProvider: DrmSessionManagerProvider): MediaSource.Factory {
                hlsMediaSourceFactory.setDrmSessionManagerProvider(drmSessionManagerProvider)
                defaultMediaSourceFactory.setDrmSessionManagerProvider(drmSessionManagerProvider)
                return this
            }

            override fun setLoadErrorHandlingPolicy(loadErrorHandlingPolicy: LoadErrorHandlingPolicy): MediaSource.Factory {
                hlsMediaSourceFactory.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
                defaultMediaSourceFactory.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
                return this
            }

            override fun getSupportedTypes(): IntArray = defaultMediaSourceFactory.supportedTypes

            override fun createMediaSource(mediaItem: MediaItem): MediaSource {
                val uriStr = mediaItem.localConfiguration?.uri?.toString().orEmpty().lowercase()
                val mime = mediaItem.localConfiguration?.mimeType.orEmpty()
                val isHls = mime.equals(MimeTypes.APPLICATION_M3U8, ignoreCase = true) ||
                    uriStr.contains(".m3u8") ||
                    (uriStr.contains("playlist") && uriStr.contains("hls"))
                return if (isHls) {
                    val hlsItem = if (mime.isBlank()) {
                        mediaItem.buildUpon().setMimeType(MimeTypes.APPLICATION_M3U8).build()
                    } else {
                        mediaItem
                    }
                    hlsMediaSourceFactory.createMediaSource(hlsItem)
                } else {
                    defaultMediaSourceFactory.createMediaSource(mediaItem)
                }
            }
        }

        val prefs = WavePlaybackCoordinator.preferences.value
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val perfSnapshot = com.example.ui.AdaptivePerformanceCoordinator.resolveAdaptiveSnapshot(this)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                perfSnapshot.mediaMinBufferMs,
                perfSnapshot.mediaMaxBufferMs,
                perfSnapshot.mediaBufferForPlaybackMs,
                perfSnapshot.mediaBufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)

        val exo = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(routingMediaSourceFactory)
            .setAudioAttributes(audioAttributes, prefs.audioFocusEnabled)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setLoadControl(loadControl)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                playWhenReady = false
                repeatMode = Player.REPEAT_MODE_ALL
                addListener(object : Player.Listener {
                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        attachAudioEffects(audioSessionId)
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (isPlaying) {
                            forwardingPlayer?.clearFailureAndTransitionState()
                            forwardingPlayer?.notifySessionMetadataAndStateChanged()
                            updateCustomSessionLayout()
                            refreshNotificationSafely()
                        } else {
                            forwardingPlayer?.notifySessionMetadataAndStateChanged()
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING) {
                            if (playbackState == Player.STATE_READY) {
                                forwardingPlayer?.isTransitioningOrRecovering = false
                            }
                            forwardingPlayer?.notifySessionMetadataAndStateChanged()
                        }
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        val title = mediaItem?.mediaMetadata?.title?.toString().orEmpty()
                        val category = mediaItem?.mediaMetadata?.genre?.toString()
                            ?: mediaItem?.mediaMetadata?.subtitle?.toString()
                            ?: "Radio"
                        val artworkUri = mediaItem?.mediaMetadata?.artworkUri
                        loadArtworkForCurrentStation(
                            stationId = mediaItem?.mediaId.orEmpty(),
                            stationName = title,
                            category = category,
                            uri = artworkUri
                        )
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        Log.w(TAG, "Stream error (session preserved): ${error.errorCodeName} - ${error.message}")
                        // CRITICAL: Do NOT stopSelf(), do NOT clearMediaItems(), do NOT release MediaSession.
                        // Keep the session in recoverable mode while MainViewModel runs automatic recovery
                        // (or if UI is closed, keep the notification interactive with Retry/Next/Prev).
                        val currentId = currentMediaItem?.mediaId?.toIntOrNull() ?: -1
                        val rawErrorHandler = WavePlaybackCoordinator.onRawPlayerError
                        val fp = forwardingPlayer
                        if (fp != null && !fp.isExplicitlyStopped) {
                            if (WavePlaybackCoordinator.transportDelegate == null) {
                                // App UI is closed in background: mark recoverable failure directly so notification stays visible
                                fp.markRecoverableFailure(
                                    WavePlaybackState.STATION_UNAVAILABLE,
                                    "Station Unavailable • Tap to retry"
                                )
                                WavePlaybackCoordinator.setPlaybackState(
                                    state = WavePlaybackState.STATION_UNAVAILABLE,
                                    errorReason = error.errorCodeName,
                                    errorCode = error.errorCode
                                )
                            } else {
                                // UI ViewModel is active and running intelligent recovery (AIR refresh / alternates / backoff)
                                fp.isTransitioningOrRecovering = true
                            }
                            fp.notifySessionMetadataAndStateChanged()
                            updateCustomSessionLayout()
                            refreshNotificationSafely()
                        }
                        rawErrorHandler?.invoke(currentId, error)
                    }
                })
            }

        player = exo
        WavePlaybackCoordinator.updateServiceLifecycle(
            playerInitialized = true,
            incrementPlayerCreations = true
        )

        val radioPlayer = RadioForwardingPlayer(
            wrappedPlayer = exo,
            fallbackAppLogoUri = defaultAppLogoUri,
            onRequestNext = { handleNextAction() },
            onRequestPrevious = { handlePreviousAction() },
            onRequestRetry = { handleRetryAction() }
        ).apply {
            persistentSessionOnFailure = prefs.persistentSessionOnFailure
            isCurrentStationFavorite = WavePlaybackCoordinator.currentStationIsFavorite.value
        }
        forwardingPlayer = radioPlayer

        val sessionIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_SCREEN, "player")
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            101,
            sessionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bitmapLoader = CacheBitmapLoader(CoilBitmapLoader(this))
        mediaSession = MediaSession.Builder(this, radioPlayer)
            .setSessionActivity(sessionActivityPendingIntent)
            .setBitmapLoader(bitmapLoader)
            .setCallback(RadioSessionCallback())
            .build()

        updateCustomSessionLayout()
        WavePlaybackCoordinator.updateServiceLifecycle(sessionActive = true)
    }

    /**
     * Loads station artwork via Coil's shared memory/disk cache with strict cancellation
     * and monotonic generation validation so delayed artwork from Station A can NEVER
     * overwrite Station B's notification image.
     */
    private fun loadArtworkForCurrentStation(
        stationId: String,
        stationName: String,
        category: String,
        uri: Uri?
    ) {
        val artworkKey = "$stationId|${uri?.toString().orEmpty()}|$stationName"
        val prefs = WavePlaybackCoordinator.preferences.value
        val fp = forwardingPlayer ?: return

        if (artworkKey == lastLoadedArtworkKey && fp.customArtworkData != null) {
            return
        }
        lastLoadedArtworkKey = artworkKey

        // Cancel any previous in-flight artwork request immediately!
        activeArtworkDisposable?.dispose()
        activeArtworkDisposable = null
        val gen = artworkGeneration.incrementAndGet()

        if (!prefs.showNotificationArtwork) {
            fp.customArtworkData = null
            fp.notifySessionMetadataAndStateChanged()
            return
        }

        // Immediately set a crisp deterministic fallback for the NEW station so the previous
        // station's artwork is cleared instantaneously without waiting for network I/O.
        val fallbackBytes = if (stationName.isNotBlank()) {
            CoilBitmapLoader.bitmapToPngBytes(
                CoilBitmapLoader.generateStationFallbackBitmap(stationName, category)
            )
        } else {
            null
        }
        fp.customArtworkData = fallbackBytes
        fp.notifySessionMetadataAndStateChanged()

        val uriStr = uri?.toString().orEmpty()
        if (uri == null || uriStr.isBlank() || uri == defaultAppLogoUri) {
            return
        }

        val request = ImageRequest.Builder(this)
            .data(uri)
            .allowHardware(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .size(512, 512)
            .target(
                onSuccess = { drawable ->
                    if (gen != artworkGeneration.get()) return@target
                    val bmp = (drawable as? BitmapDrawable)?.bitmap
                        ?: drawable.toBitmap(512, 512, Bitmap.Config.ARGB_8888)
                    val safeBmp = if (bmp.config == Bitmap.Config.HARDWARE) {
                        bmp.copy(Bitmap.Config.ARGB_8888, false)
                    } else {
                        bmp
                    }
                    fp.customArtworkData = CoilBitmapLoader.bitmapToPngBytes(safeBmp)
                    fp.notifySessionMetadataAndStateChanged()
                    refreshNotificationSafely()
                },
                onError = {
                    if (gen != artworkGeneration.get()) return@target
                    // Keep deterministic station initials fallback already set above
                    fp.notifySessionMetadataAndStateChanged()
                }
            )
            .build()
        activeArtworkDisposable = Coil.imageLoader(this).enqueue(request)
    }

    private fun handleNextAction() {
        val delegate = WavePlaybackCoordinator.transportDelegate
        if (delegate != null) {
            delegate.onNextStationRequested()
            return
        }
        switchStationInBackground(offset = +1)
    }

    private fun handlePreviousAction() {
        val delegate = WavePlaybackCoordinator.transportDelegate
        if (delegate != null) {
            delegate.onPreviousStationRequested()
            return
        }
        switchStationInBackground(offset = -1)
    }

    private fun handleRetryAction() {
        val delegate = WavePlaybackCoordinator.transportDelegate
        if (delegate != null) {
            delegate.onRetryCurrentStationRequested()
            return
        }
        val exo = player ?: return
        val fp = forwardingPlayer ?: return
        val currentId = exo.currentMediaItem?.mediaId?.toIntOrNull()
        val app = application as? WaveRadioApp
        if (currentId != null && app != null) {
            val station = app.stationRepository.getStationById(currentId)
            if (station != null) {
                playStationDirectlyInService(station, forceRefreshAir = true)
                return
            }
        }
        fp.clearFailureAndTransitionState()
        fp.isTransitioningOrRecovering = true
        WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.RECONNECTING)
        exo.prepare()
        exo.play()
    }

    private fun handleToggleFavoriteAction() {
        val delegate = WavePlaybackCoordinator.transportDelegate
        if (delegate != null) {
            delegate.onToggleCurrentFavoriteRequested()
            return
        }
        val currentId = player?.currentMediaItem?.mediaId?.toIntOrNull() ?: return
        val app = application as? WaveRadioApp ?: return
        serviceScope.launch(Dispatchers.IO) {
            app.stationRepository.toggleFavorite(currentId)
            val isNowFav = !WavePlaybackCoordinator.currentStationIsFavorite.value
            WavePlaybackCoordinator.setCurrentStationFavorite(isNowFav)
        }
    }

    /**
     * Background fallback when the user switches stations from the notification panel,
     * lock screen, or Bluetooth headset while MainActivity / MainViewModel is not alive.
     */
    private fun switchStationInBackground(offset: Int) {
        val app = application as? WaveRadioApp ?: return
        val repo = app.stationRepository
        val list = repo.stations.value
        if (list.isEmpty()) return

        val currentId = player?.currentMediaItem?.mediaId?.toIntOrNull() ?: -1
        val curIndex = list.indexOfFirst { it.id == currentId }
        val targetIndex = if (curIndex < 0) {
            0
        } else {
            ((curIndex + offset) % list.size + list.size) % list.size
        }
        playStationDirectlyInService(list[targetIndex], forceRefreshAir = false)
    }

    private fun playStationDirectlyInService(station: Station, forceRefreshAir: Boolean) {
        val exo = player ?: return
        val fp = forwardingPlayer ?: return
        val app = application as? WaveRadioApp ?: return
        val repo = app.stationRepository

        backgroundSwitchJob?.cancel()
        val gen = WavePlaybackCoordinator.nextSwitchGeneration()
        fp.isExplicitlyStopped = false
        fp.recoverableFailureState = null
        fp.recoverableErrorText = null
        fp.isTransitioningOrRecovering = true
        WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.SWITCHING_STATION)
        WavePlaybackCoordinator.updateActiveStationInfo(station.id, station.name, station.category, station.url)

        backgroundSwitchJob = serviceScope.launch {
            val target = if (StationMerger.isAkashvaniStation(station)) {
                repo.ensureFreshAkashvaniForPlayback(station, forceRefresh = forceRefreshAir)
            } else {
                station
            }
            if (gen != WavePlaybackCoordinator.currentSwitchGeneration()) return@launch
            val playableUrl = try {
                repo.resolvePlayableUrl(target.url)
            } catch (_: Exception) {
                target.url
            }
            if (gen != WavePlaybackCoordinator.currentSwitchGeneration()) return@launch

            val item = buildServiceMediaItem(target, playableUrl)
            exo.setMediaItem(item)
            exo.prepare()
            exo.play()
            WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.CONNECTING)
        }
    }

    private fun buildServiceMediaItem(station: Station, streamUrl: String): MediaItem {
        val artworkUri = if (station.logo.isNotBlank()) Uri.parse(station.logo) else defaultAppLogoUri
        val categoryLabel = station.category.ifBlank { "Radio" }
        val artistText = if (station.slogan.isNotBlank()) {
            station.slogan
        } else {
            "$categoryLabel • Wave Radio"
        }
        val meta = MediaMetadata.Builder()
            .setTitle(station.name)
            .setArtist(artistText)
            .setSubtitle(categoryLabel)
            .setAlbumTitle("Wave Radio")
            .setGenre(categoryLabel)
            .setArtworkUri(artworkUri)
            .build()

        val isHls = streamUrl.contains(".m3u8", ignoreCase = true) ||
            station.formatHint.equals("HLS", ignoreCase = true)

        val builder = MediaItem.Builder()
            .setMediaId(station.id.toString())
            .setUri(streamUrl)
            .setMediaMetadata(meta)
        if (isHls) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        return builder.build()
    }

    private fun buildCustomLayoutButtons(): List<CommandButton> {
        val prefs = WavePlaybackCoordinator.preferences.value
        val fp = forwardingPlayer
        val buttons = mutableListOf<CommandButton>()
        if (fp?.recoverableFailureState != null) {
            buttons.add(
                CommandButton.Builder()
                    .setSessionCommand(SessionCommand(ACTION_RETRY_PLAYBACK, Bundle.EMPTY))
                    .setIconResId(R.drawable.ic_media_retry)
                    .setDisplayName("Retry Playback")
                    .build()
            )
        }
        if (prefs.showFavoriteInNotification) {
            val isFav = fp?.isCurrentStationFavorite == true
            buttons.add(
                CommandButton.Builder()
                    .setSessionCommand(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
                    .setIconResId(if (isFav) R.drawable.ic_media_fav_filled else R.drawable.ic_media_fav_outline)
                    .setDisplayName(if (isFav) "Remove Favourite" else "Add Favourite")
                    .build()
            )
        }
        return buttons
    }

    private fun updateCustomSessionLayout() {
        val session = mediaSession ?: return
        try {
            session.setCustomLayout(buildCustomLayoutButtons())
        } catch (e: Throwable) {
            Log.d(TAG, "Custom layout update skipped: ${e.message}")
        }
    }

    private fun refreshNotificationSafely() {
        val session = mediaSession ?: return
        val fp = forwardingPlayer ?: return
        try {
            val shouldStartForeground = fp.isPlaying || fp.isTransitioningOrRecovering
            onUpdateNotification(session, shouldStartForeground)
        } catch (e: Throwable) {
            Log.d(TAG, "Notification refresh deferred: ${e.message}")
        }
    }

    private inner class RadioSessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(ACTION_STOP_RADIO, Bundle.EMPTY))
                .add(SessionCommand(ACTION_RETRY_PLAYBACK, Bundle.EMPTY))
                .add(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
                .add(SessionCommand(ACTION_SYNC_PLAYBACK_STATUS, Bundle.EMPTY))
                .build()

            val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                .add(Player.COMMAND_SEEK_TO_NEXT)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .add(Player.COMMAND_PLAY_PAUSE)
                .remove(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                .remove(Player.COMMAND_SEEK_BACK)
                .remove(Player.COMMAND_SEEK_FORWARD)
                .remove(Player.COMMAND_SEEK_TO_DEFAULT_POSITION)
                .build()

            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setAvailablePlayerCommands(playerCommands)
                .setCustomLayout(buildCustomLayoutButtons())
                .build()
        }

        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent
        ): Boolean {
            if (!WavePlaybackCoordinator.preferences.value.bluetoothControlsEnabled) {
                return true // Consume silently if user disabled Bluetooth/headset media buttons
            }
            return super.onMediaButtonEvent(session, controllerInfo, intent)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                ACTION_STOP_RADIO -> {
                    forwardingPlayer?.let { fp ->
                        fp.isExplicitlyStopped = true
                        fp.recoverableFailureState = null
                        fp.recoverableErrorText = null
                        fp.isTransitioningOrRecovering = false
                    }
                    WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.EXPLICITLY_STOPPED)
                    player?.stop()
                    player?.clearMediaItems()
                    stopSelf()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                ACTION_RETRY_PLAYBACK -> {
                    handleRetryAction()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                ACTION_TOGGLE_FAVORITE -> {
                    handleToggleFavoriteAction()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                ACTION_SYNC_PLAYBACK_STATUS -> {
                    val stateName = args.getString(EXTRA_STATE_NAME).orEmpty()
                    val errorText = args.getString(EXTRA_ERROR_TEXT)
                    val parsedState = WavePlaybackState.entries.firstOrNull { it.name == stateName }
                    val isFav = if (args.containsKey(EXTRA_IS_FAVORITE)) args.getBoolean(EXTRA_IS_FAVORITE) else null
                    val stationId = args.getString(EXTRA_STATION_ID).orEmpty()
                    val stationName = args.getString(EXTRA_STATION_NAME).orEmpty()
                    val stationCategory = args.getString(EXTRA_STATION_CATEGORY).orEmpty()
                    val stationLogo = args.getString(EXTRA_STATION_LOGO).orEmpty()

                    forwardingPlayer?.let { fp ->
                        if (isFav != null) fp.isCurrentStationFavorite = isFav
                        if (stationName.isNotBlank()) {
                            fp.overrideTitle = stationName
                            fp.overrideCategory = stationCategory
                        }
                        when (parsedState) {
                            WavePlaybackState.SWITCHING_STATION,
                            WavePlaybackState.CONNECTING,
                            WavePlaybackState.BUFFERING,
                            WavePlaybackState.RECONNECTING -> {
                                fp.isExplicitlyStopped = false
                                fp.recoverableFailureState = null
                                fp.recoverableErrorText = errorText
                                fp.isTransitioningOrRecovering = true
                            }
                            WavePlaybackState.PLAYING -> {
                                fp.clearFailureAndTransitionState()
                            }
                            WavePlaybackState.PAUSED -> {
                                fp.isExplicitlyStopped = false
                                fp.recoverableFailureState = null
                                fp.recoverableErrorText = null
                                fp.isTransitioningOrRecovering = false
                            }
                            WavePlaybackState.STATION_UNAVAILABLE,
                            WavePlaybackState.NETWORK_UNAVAILABLE,
                            WavePlaybackState.PLAYBACK_FAILED -> {
                                fp.markRecoverableFailure(
                                    parsedState,
                                    errorText ?: "${parsedState.displayLabel} • Tap to retry"
                                )
                            }
                            WavePlaybackState.EXPLICITLY_STOPPED -> {
                                fp.isExplicitlyStopped = true
                                fp.recoverableFailureState = null
                                fp.recoverableErrorText = null
                                fp.isTransitioningOrRecovering = false
                            }
                            else -> Unit
                        }
                        if (stationId.isNotBlank() && stationName.isNotBlank()) {
                            val parsedUri = stationLogo.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                            loadArtworkForCurrentStation(stationId, stationName, stationCategory, parsedUri)
                        }
                        fp.notifySessionMetadataAndStateChanged()
                    }
                    updateCustomSessionLayout()
                    refreshNotificationSafely()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val prefs = WavePlaybackCoordinator.preferences.value
        val fp = forwardingPlayer
        val keepAlive = fp != null && PlaybackRecoveryPolicy.shouldKeepServiceAliveOnTaskRemoved(
            backgroundPlaybackEnabled = prefs.backgroundPlaybackEnabled,
            hasMediaItem = fp.currentMediaItem != null,
            isPlaying = fp.isPlaying,
            playWhenReady = fp.playWhenReady,
            isExplicitlyStopped = fp.isExplicitlyStopped
        )
        if (!keepAlive) {
            try {
                fp?.isExplicitlyStopped = true
                player?.stop()
                player?.clearMediaItems()
                WavePlaybackCoordinator.setPlaybackState(WavePlaybackState.IDLE)
                stopForeground(STOP_FOREGROUND_REMOVE)
            } catch (_: Throwable) {}
            stopSelf()
        }
    }

    override fun onDestroy() {
        activeArtworkDisposable?.dispose()
        activeArtworkDisposable = null
        backgroundSwitchJob?.cancel()
        serviceScope.cancel()
        releaseAudioEffects()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        player = null
        forwardingPlayer = null
        WavePlaybackCoordinator.updateServiceLifecycle(
            serviceAlive = false,
            sessionActive = false,
            playerInitialized = false
        )
        super.onDestroy()
    }

    /**
     * Native Media3 MediaNotificationProvider displaying:
     * - Station name as title, category/status/error as content text
     * - Honest LIVE / Connecting / Unavailable subtext
     * - Functional Previous, Play/Pause/Retry, Next, and Favourite controls
     * - Respects lock-screen visibility & artwork preferences
     */
    @OptIn(UnstableApi::class)
    private inner class WaveMediaNotificationProvider(context: Context) :
        DefaultMediaNotificationProvider(context) {

        init {
            setSmallIcon(R.drawable.ic_notification_app_logo)
        }

        override fun getMediaButtons(
            session: MediaSession,
            playerCommands: Player.Commands,
            customLayout: ImmutableList<CommandButton>,
            showPauseButton: Boolean
        ): ImmutableList<CommandButton> {
            val fp = forwardingPlayer
            val isFailure = fp?.recoverableFailureState != null
            val prefs = WavePlaybackCoordinator.preferences.value

            val prevButton = CommandButton.Builder()
                .setPlayerCommand(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .setIconResId(R.drawable.ic_media_prev_hexagon)
                .setDisplayName("Previous Station")
                .build()

            val primaryButton = if (isFailure) {
                CommandButton.Builder()
                    .setSessionCommand(SessionCommand(ACTION_RETRY_PLAYBACK, Bundle.EMPTY))
                    .setIconResId(R.drawable.ic_media_retry)
                    .setDisplayName("Retry Playback")
                    .build()
            } else {
                CommandButton.Builder()
                    .setPlayerCommand(Player.COMMAND_PLAY_PAUSE)
                    .setIconResId(
                        if (showPauseButton) R.drawable.ic_media_pause_hexagon else R.drawable.ic_media_play_hexagon
                    )
                    .setDisplayName(if (showPauseButton) "Pause" else "Play")
                    .build()
            }

            val nextButton = CommandButton.Builder()
                .setPlayerCommand(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .setIconResId(R.drawable.ic_media_next_hexagon)
                .setDisplayName("Next Station")
                .build()

            val listBuilder = ImmutableList.builder<CommandButton>()
                .add(prevButton)
                .add(primaryButton)
                .add(nextButton)

            if (prefs.showFavoriteInNotification) {
                val isFav = fp?.isCurrentStationFavorite == true
                listBuilder.add(
                    CommandButton.Builder()
                        .setSessionCommand(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
                        .setIconResId(if (isFav) R.drawable.ic_media_fav_filled else R.drawable.ic_media_fav_outline)
                        .setDisplayName(if (isFav) "Remove Favourite" else "Add Favourite")
                        .build()
                )
            }

            return listBuilder.build()
        }

        override fun addNotificationActions(
            session: MediaSession,
            mediaButtons: ImmutableList<CommandButton>,
            builder: NotificationCompat.Builder,
            actionFactory: MediaNotification.ActionFactory
        ): IntArray {
            val fp = forwardingPlayer
            val prefs = WavePlaybackCoordinator.preferences.value
            val currentState = WavePlaybackCoordinator.playbackState.value

            builder.setChannelId(CHANNEL_ID)
            builder.setSmallIcon(R.drawable.ic_notification_app_logo)

            val category = session.player.mediaMetadata.genre?.toString()?.takeIf { it.isNotBlank() }
                ?: session.player.mediaMetadata.subtitle?.toString()?.takeIf { it.isNotBlank() }
                ?: "Radio"

            val subText = when {
                fp?.recoverableFailureState != null -> "${fp.recoverableFailureState!!.displayLabel} • Wave Radio"
                fp?.isTransitioningOrRecovering == true -> "${currentState.displayLabel} • $category"
                session.player.isPlaying -> "LIVE • $category"
                else -> "PAUSED • $category"
            }
            builder.setSubText(subText)
            builder.color = if (fp?.recoverableFailureState != null) 0xFFE53935.toInt() else 0xFFFF7A00.toInt()
            builder.setVisibility(
                if (prefs.lockScreenControlsEnabled) NotificationCompat.VISIBILITY_PUBLIC
                else NotificationCompat.VISIBILITY_SECRET
            )
            builder.setShowWhen(false)

            super.addNotificationActions(session, mediaButtons, builder, actionFactory)
            // Compact view: Previous (0), Play/Pause/Retry (1), Next (2)
            return intArrayOf(0, 1, 2)
        }

        override fun getNotificationContentTitle(metadata: MediaMetadata): CharSequence {
            val title = metadata.title?.toString()
            return if (!title.isNullOrBlank()) title else "Wave Radio"
        }

        override fun getNotificationContentText(metadata: MediaMetadata): CharSequence {
            val fp = forwardingPlayer
            if (fp?.recoverableFailureState != null) {
                return fp.recoverableErrorText?.takeIf { it.isNotBlank() }
                    ?: "${fp.recoverableFailureState!!.displayLabel} • Tap to retry"
            }
            if (fp?.isTransitioningOrRecovering == true) {
                val stateLabel = WavePlaybackCoordinator.playbackState.value.displayLabel
                val cat = metadata.genre?.toString()?.takeIf { it.isNotBlank() }
                return if (cat != null) "$stateLabel • $cat" else stateLabel
            }
            val artist = metadata.artist?.toString()
            val subtitle = metadata.subtitle?.toString()
            return when {
                !artist.isNullOrBlank() -> artist
                !subtitle.isNullOrBlank() -> subtitle
                else -> "Wave Radio Live"
            }
        }
    }

    /**
     * Persistent ForwardingPlayer wrapping the single primary ExoPlayer instance.
     *
     * Solves the root cause of Android Media3 notification disappearance:
     * - Media3's MediaNotificationManager cancels the notification whenever
     *   session.player.playbackState == Player.STATE_IDLE (which ExoPlayer enters
     *   on any PlaybackException).
     * - When a recoverable failure occurs, this player reports STATE_READY with
     *   playWhenReady=false & isPlaying=false (NEVER falsely reporting playing!),
     *   preserves the selected MediaItem & artwork, and exposes honest error metadata
     *   and functional Retry / Next / Previous / Favourite controls.
     * - Suppresses seek bar and fabricated durations for live streams.
     */
    private class RadioForwardingPlayer(
        private val wrappedPlayer: Player,
        private val fallbackAppLogoUri: Uri,
        private val onRequestNext: () -> Unit,
        private val onRequestPrevious: () -> Unit,
        private val onRequestRetry: () -> Unit
    ) : ForwardingPlayer(wrappedPlayer) {

        @Volatile var customArtworkData: ByteArray? = null
        @Volatile var recoverableFailureState: WavePlaybackState? = null
        @Volatile var recoverableErrorText: String? = null
        @Volatile var isTransitioningOrRecovering: Boolean = false
        @Volatile var isExplicitlyStopped: Boolean = false
        @Volatile var persistentSessionOnFailure: Boolean = true
        @Volatile var isCurrentStationFavorite: Boolean = false
        @Volatile var overrideTitle: String? = null
        @Volatile var overrideCategory: String? = null

        private val registeredListeners = CopyOnWriteArraySet<Player.Listener>()

        override fun addListener(listener: Player.Listener) {
            registeredListeners.add(listener)
            super.addListener(listener)
        }

        override fun removeListener(listener: Player.Listener) {
            registeredListeners.remove(listener)
            super.removeListener(listener)
        }

        fun clearFailureAndTransitionState() {
            isExplicitlyStopped = false
            recoverableFailureState = null
            recoverableErrorText = null
            isTransitioningOrRecovering = false
        }

        fun markRecoverableFailure(state: WavePlaybackState, errorText: String) {
            isExplicitlyStopped = false
            isTransitioningOrRecovering = false
            recoverableFailureState = state
            recoverableErrorText = errorText
        }

        fun notifySessionMetadataAndStateChanged() {
            val meta = getMediaMetadata()
            val state = getPlaybackState()
            val playing = isPlaying
            registeredListeners.forEach { listener ->
                try {
                    listener.onMediaMetadataChanged(meta)
                    listener.onPlaybackStateChanged(state)
                    listener.onIsPlayingChanged(playing)
                } catch (_: Throwable) {}
            }
        }

        private fun isInPreservedRecoverableMode(): Boolean {
            return PlaybackRecoveryPolicy.shouldPreserveRecoverableSession(
                wrappedPlaybackStateIsIdle = wrappedPlayer.playbackState == STATE_IDLE,
                hasCurrentMediaItem = wrappedPlayer.currentMediaItem != null,
                isExplicitlyStopped = isExplicitlyStopped,
                isTransitioningOrRecovering = isTransitioningOrRecovering,
                recoverableFailureState = recoverableFailureState,
                persistentSessionPreferenceEnabled = persistentSessionOnFailure
            )
        }

        override fun getPlaybackState(): Int {
            val base = wrappedPlayer.playbackState
            if (isInPreservedRecoverableMode()) {
                return if (isTransitioningOrRecovering) STATE_BUFFERING else STATE_READY
            }
            return base
        }

        override fun getPlayWhenReady(): Boolean {
            if (recoverableFailureState != null) return false
            return wrappedPlayer.playWhenReady
        }

        override fun isPlaying(): Boolean {
            if (recoverableFailureState != null) return false
            return wrappedPlayer.isPlaying
        }

        override fun getPlayerError(): PlaybackException? {
            // Suppress fatal error on the MediaSession surface ONLY while in recoverable mode
            // so Media3 keeps the session commands & notification interactive.
            // Authoritative error details are always published via WavePlaybackCoordinator & metadata.
            if (isInPreservedRecoverableMode()) return null
            return wrappedPlayer.playerError
        }

        override fun play() {
            if (recoverableFailureState != null || wrappedPlayer.playbackState == STATE_IDLE) {
                onRequestRetry()
            } else {
                super.play()
            }
        }

        // --- Live Stream / Seek Bar Suppression (No Fabricated Durations) ---
        override fun isCurrentMediaItemLive(): Boolean = true
        override fun isCurrentMediaItemSeekable(): Boolean = false
        override fun isCurrentMediaItemDynamic(): Boolean = true
        override fun getDuration(): Long = C.TIME_UNSET
        override fun getContentDuration(): Long = C.TIME_UNSET
        override fun getCurrentPosition(): Long = 0L
        override fun getContentPosition(): Long = 0L
        override fun getBufferedPosition(): Long = 0L
        override fun getBufferedPercentage(): Int = 0
        override fun getTotalBufferedDuration(): Long = 0L

        override fun seekToNext() = onRequestNext()
        override fun seekToNextMediaItem() = onRequestNext()
        override fun seekToPrevious() = onRequestPrevious()
        override fun seekToPreviousMediaItem() = onRequestPrevious()

        override fun hasNextMediaItem(): Boolean = true
        override fun hasPreviousMediaItem(): Boolean = true

        override fun isCommandAvailable(command: Int): Boolean {
            return when (command) {
                COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                COMMAND_SEEK_BACK,
                COMMAND_SEEK_FORWARD,
                COMMAND_SEEK_TO_DEFAULT_POSITION -> false
                COMMAND_SEEK_TO_NEXT,
                COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                COMMAND_SEEK_TO_PREVIOUS,
                COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                COMMAND_PLAY_PAUSE -> true
                else -> super.isCommandAvailable(command)
            }
        }

        override fun getAvailableCommands(): Player.Commands {
            val base = super.getAvailableCommands().buildUpon()
            base.remove(COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                .remove(COMMAND_SEEK_BACK)
                .remove(COMMAND_SEEK_FORWARD)
                .remove(COMMAND_SEEK_TO_DEFAULT_POSITION)
            base.add(COMMAND_SEEK_TO_NEXT)
                .add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(COMMAND_SEEK_TO_PREVIOUS)
                .add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .add(COMMAND_PLAY_PAUSE)
            return base.build()
        }

        override fun getMediaMetadata(): MediaMetadata {
            val base = wrappedPlayer.mediaMetadata
            val currentItemMeta = wrappedPlayer.currentMediaItem?.mediaMetadata

            val title = currentItemMeta?.title?.toString()?.takeIf { it.isNotBlank() }
                ?: overrideTitle?.takeIf { it.isNotBlank() }
                ?: base.title?.toString()?.takeIf { it.isNotBlank() }
                ?: "Wave Radio"

            val genre = currentItemMeta?.genre?.toString()?.takeIf { it.isNotBlank() }
                ?: overrideCategory?.takeIf { it.isNotBlank() }
                ?: base.genre?.toString()?.takeIf { it.isNotBlank() }
                ?: "Radio"

            val defaultArtist = currentItemMeta?.artist?.toString()?.takeIf { it.isNotBlank() }
                ?: base.artist?.toString()?.takeIf { it.isNotBlank() }
                ?: "$genre • Wave Radio"

            val artist = when {
                recoverableFailureState != null -> recoverableErrorText?.takeIf { it.isNotBlank() }
                    ?: "${recoverableFailureState!!.displayLabel} • Tap to retry"
                isTransitioningOrRecovering -> WavePlaybackCoordinator.playbackState.value.displayLabel
                else -> defaultArtist
            }

            val subtitle = currentItemMeta?.subtitle?.toString()?.takeIf { it.isNotBlank() }
                ?: genre

            val channelArtworkUri = currentItemMeta?.artworkUri ?: base.artworkUri ?: fallbackAppLogoUri

            val builder = base.buildUpon()
                .setTitle(title)
                .setArtist(artist)
                .setSubtitle(subtitle)
                .setAlbumTitle("Wave Radio")
                .setGenre(genre)
                .setArtworkUri(channelArtworkUri)

            val artData = customArtworkData ?: currentItemMeta?.artworkData ?: base.artworkData
            if (artData != null) {
                builder.setArtworkData(artData, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }

            return builder.build()
        }
    }
}
