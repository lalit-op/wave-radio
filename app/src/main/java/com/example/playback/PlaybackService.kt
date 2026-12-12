package com.example.playback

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
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import coil.Coil
import coil.request.ImageRequest
import com.example.MainActivity
import com.example.R
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.CopyOnWriteArraySet

/**
 * AndroidX Media3 MediaSessionService managing live radio streaming,
 * dynamic edge-lit media card rendering, and custom hexagonal notification controls.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    companion object {
        const val ACTION_STOP_RADIO = "com.example.playback.ACTION_STOP_RADIO"
        const val CHANNEL_ID = "wave_radio_playback_channel"
        const val NOTIFICATION_ID = 1001
    }

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var forwardingPlayer: RadioForwardingPlayer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var cachedStationLogo: Bitmap? = null

    private val defaultAppLogoUri: Uri by lazy {
        Uri.parse("android.resource://$packageName/${R.drawable.ic_notification_app_logo}")
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        initializePlayer()
        setupNotificationProvider()
    }

    private fun attachAudioEffects(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return
        try {
            releaseAudioEffects()
            equalizer = Equalizer(0, sessionId).apply {
                enabled = true
            }
            bassBoost = BassBoost(0, sessionId).apply {
                enabled = true
            }
        } catch (e: Throwable) {
            android.util.Log.d("PlaybackService", "Audio effects bypassed: ${e.message}")
            releaseAudioEffects()
        }
    }

    private fun releaseAudioEffects() {
        try {
            equalizer?.release()
        } catch (_: Throwable) {}
        equalizer = null
        try {
            bassBoost?.release()
        } catch (_: Throwable) {}
        bassBoost = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Wave Radio Stream",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Live radio station controls and metadata notification"
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun setupNotificationProvider() {
        val notificationProvider = WaveMediaNotificationProvider(this)
        setMediaNotificationProvider(notificationProvider)
    }

    private fun initializePlayer() {
        val httpDataSourceFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) WaveRadio/2.0 Chrome/124.0.0.0 Mobile Safari/537.36")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12000)
            .setReadTimeoutMs(15000)
            .setDefaultRequestProperties(
                mapOf(
                    "Icy-MetaData" to "1",
                    "Accept" to "*/*"
                )
            )

        val mediaSourceFactory = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(this)
            .setDataSourceFactory(httpDataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000,
                30_000,
                1_500,
                3_000
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)

        val exo = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setLoadControl(loadControl)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                playWhenReady = false
                repeatMode = Player.REPEAT_MODE_ALL
                addListener(object : Player.Listener {
                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        super.onAudioSessionIdChanged(audioSessionId)
                        attachAudioEffects(audioSessionId)
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        super.onIsPlayingChanged(isPlaying)
                        forwardingPlayer?.notifyMetadataChanged()
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        super.onMediaItemTransition(mediaItem, reason)
                        fetchStationArtwork(mediaItem?.mediaMetadata?.artworkUri)
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        super.onPlayerError(error)
                        android.util.Log.e("PlaybackService", "Playback exception: ${error.message} (code ${error.errorCode})")
                    }
                })
            }

        player = exo

        val radioPlayer = RadioForwardingPlayer(exo, defaultAppLogoUri)
        forwardingPlayer = radioPlayer

        val sessionIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("OPEN_SCREEN", "player")
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            sessionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bitmapLoader = CacheBitmapLoader(CoilBitmapLoader(this))
        mediaSession = MediaSession.Builder(this, radioPlayer)
            .setSessionActivity(sessionActivityPendingIntent)
            .setBitmapLoader(bitmapLoader)
            .setCallback(RadioSessionCallback())
            .build()
    }

    private fun fetchStationArtwork(uri: Uri?) {
        cachedStationLogo = null
        val p = forwardingPlayer
        p?.customArtworkData = null
        p?.notifyMetadataChanged()

        if (uri == null) {
            return
        }

        val request = ImageRequest.Builder(this)
            .data(uri)
            .allowHardware(false)
            .size(512, 512)
            .target(
                onSuccess = { drawable ->
                    val bmp = (drawable as? BitmapDrawable)?.bitmap
                        ?: drawable.toBitmap(512, 512, Bitmap.Config.ARGB_8888)
                    cachedStationLogo = bmp
                    val stream = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, stream)
                    p?.customArtworkData = stream.toByteArray()
                    p?.notifyMetadataChanged()
                },
                onError = {
                    cachedStationLogo = null
                    p?.customArtworkData = null
                    p?.notifyMetadataChanged()
                }
            )
            .build()
        Coil.imageLoader(this).enqueue(request)
    }

    private inner class RadioSessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(ACTION_STOP_RADIO, Bundle.EMPTY))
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
                .setCustomLayout(emptyList())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == ACTION_STOP_RADIO) {
                session.player.stop()
                session.player.clearMediaItems()
                stopSelf()
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = mediaSession?.player
        if (p == null || !p.playWhenReady || p.playbackState == Player.STATE_IDLE) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        releaseAudioEffects()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        player = null
        super.onDestroy()
    }

    /**
     * Custom MediaNotificationProvider implementing modern hexagonal shape-based controls
     * and compact layout styling.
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
            val playPauseIcon = if (showPauseButton) {
                R.drawable.ic_media_pause_hexagon
            } else {
                R.drawable.ic_media_play_hexagon
            }
            val playPauseName = if (showPauseButton) "Pause" else "Play"

            val prevButton = CommandButton.Builder()
                .setPlayerCommand(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .setIconResId(R.drawable.ic_media_prev_hexagon)
                .setDisplayName("Previous Station")
                .build()

            val playButton = CommandButton.Builder()
                .setPlayerCommand(Player.COMMAND_PLAY_PAUSE)
                .setIconResId(playPauseIcon)
                .setDisplayName(playPauseName)
                .build()

            val nextButton = CommandButton.Builder()
                .setPlayerCommand(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .setIconResId(R.drawable.ic_media_next_hexagon)
                .setDisplayName("Next Station")
                .build()

            return ImmutableList.of(prevButton, playButton, nextButton)
        }

        override fun addNotificationActions(
            session: MediaSession,
            mediaButtons: ImmutableList<CommandButton>,
            builder: NotificationCompat.Builder,
            actionFactory: MediaNotification.ActionFactory
        ): IntArray {
            builder.setChannelId(CHANNEL_ID)
            builder.setSmallIcon(R.drawable.ic_notification_app_logo)
            val genre = session.player.mediaMetadata.genre?.toString()?.takeIf { it.isNotBlank() }
                ?: session.player.mediaMetadata.subtitle?.toString()?.takeIf { it.isNotBlank() }
                ?: "Wave Radio"
            builder.setSubText("LIVE • $genre")
            builder.color = 0xFFFF7A00.toInt()
            builder.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

            super.addNotificationActions(session, mediaButtons, builder, actionFactory)
            // Display all three buttons in compact mode
            return intArrayOf(0, 1, 2)
        }

        override fun getNotificationContentTitle(metadata: MediaMetadata): CharSequence? {
            val title = metadata.title
            return if (!title.isNullOrBlank()) title else "Wave Radio"
        }

        override fun getNotificationContentText(metadata: MediaMetadata): CharSequence? {
            val artist = metadata.artist
            val subtitle = metadata.subtitle
            return if (!artist.isNullOrBlank()) artist else if (!subtitle.isNullOrBlank()) subtitle else "Live Radio Stream"
        }
    }

    /**
     * Custom ForwardingPlayer that:
     * 1. Completely suppresses the notification seek bar by advertising live indeterminate audio streams.
     * 2. Displays the dynamically rendered edge-lit card as the media artwork in the notification panel.
     * 3. Wires forward (next station) and backward (previous station) controls smoothly.
     */
    private class RadioForwardingPlayer(
        private val wrappedPlayer: Player,
        private val fallbackAppLogoUri: Uri
    ) : ForwardingPlayer(wrappedPlayer) {

        var customArtworkData: ByteArray? = null
        private val registeredListeners = CopyOnWriteArraySet<Player.Listener>()

        override fun addListener(listener: Player.Listener) {
            registeredListeners.add(listener)
            super.addListener(listener)
        }

        override fun removeListener(listener: Player.Listener) {
            registeredListeners.remove(listener)
            super.removeListener(listener)
        }

        fun notifyMetadataChanged() {
            val meta = getMediaMetadata()
            registeredListeners.forEach { it.onMediaMetadataChanged(meta) }
        }

        // --- Live Stream / Seek Bar Elimination ---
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

        override fun seekToNext() {
            seekToNextMediaItem()
        }

        override fun seekToNextMediaItem() {
            val count = wrappedPlayer.mediaItemCount
            if (count > 0) {
                val nextIndex = (wrappedPlayer.currentMediaItemIndex + 1) % count
                wrappedPlayer.seekToDefaultPosition(nextIndex)
                wrappedPlayer.prepare()
                wrappedPlayer.play()
            }
        }

        override fun seekToPrevious() {
            seekToPreviousMediaItem()
        }

        override fun seekToPreviousMediaItem() {
            val count = wrappedPlayer.mediaItemCount
            if (count > 0) {
                val currentIndex = wrappedPlayer.currentMediaItemIndex
                val prevIndex = if (currentIndex <= 0) count - 1 else currentIndex - 1
                wrappedPlayer.seekToDefaultPosition(prevIndex)
                wrappedPlayer.prepare()
                wrappedPlayer.play()
            }
        }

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

            val title = if (!currentItemMeta?.title.isNullOrBlank()) currentItemMeta?.title else if (!base.title.isNullOrBlank()) base.title else "Wave Radio"
            val artist = if (!currentItemMeta?.artist.isNullOrBlank()) currentItemMeta?.artist else if (!base.artist.isNullOrBlank()) base.artist else "Wave Radio Live"
            val subtitle = if (!currentItemMeta?.subtitle.isNullOrBlank()) currentItemMeta?.subtitle else if (!base.subtitle.isNullOrBlank()) base.subtitle else "Live Radio"
            val albumTitle = if (!currentItemMeta?.albumTitle.isNullOrBlank()) currentItemMeta?.albumTitle else if (!base.albumTitle.isNullOrBlank()) base.albumTitle else "Wave Radio Live"
            val genre = if (!currentItemMeta?.genre.isNullOrBlank()) currentItemMeta?.genre else if (!base.genre.isNullOrBlank()) base.genre else "Radio"

            val channelArtworkUri = currentItemMeta?.artworkUri ?: base.artworkUri ?: fallbackAppLogoUri

            val builder = base.buildUpon()
                .setTitle(title)
                .setArtist(artist)
                .setSubtitle(subtitle)
                .setAlbumTitle(albumTitle)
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
