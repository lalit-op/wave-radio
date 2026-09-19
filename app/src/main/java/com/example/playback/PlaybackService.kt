package com.example.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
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
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.io.ByteArrayOutputStream

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    companion object {
        const val ACTION_STOP_RADIO = "com.example.playback.ACTION_STOP_RADIO"
        const val CHANNEL_ID = "wave_radio_playback_channel"
        const val NOTIFICATION_ID = 1001
    }

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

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
            android.util.Log.d("PlaybackService", "Audio effects initialization on session $sessionId bypassed: ${e.message}")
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
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .setChannelName(R.string.app_name)
            .setNotificationId(NOTIFICATION_ID)
            .build()
            .apply {
                // Application notification logo requested by user
                setSmallIcon(R.drawable.ic_notification_app_logo)
            }
        setMediaNotificationProvider(notificationProvider)
    }

    private fun initializePlayer() {
        val httpDataSourceFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(15000)

        val mediaSourceFactory = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(this)
            .setDataSourceFactory(httpDataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // Optimized load control for live audio streams: fast start, minimal memory footprint
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000, // minBufferMs
                30_000, // maxBufferMs
                1_500,  // bufferForPlaybackMs
                3_000   // bufferForPlaybackAfterRebufferMs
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
            .setHandleAudioBecomingNoisy(true) // Pauses when headphones unplugged
            .build()
            .apply {
                playWhenReady = false
                repeatMode = Player.REPEAT_MODE_ALL
                addListener(object : Player.Listener {
                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        super.onAudioSessionIdChanged(audioSessionId)
                        attachAudioEffects(audioSessionId)
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        super.onPlayerError(error)
                        android.util.Log.e("PlaybackService", "Playback exception: ${error.message} (code ${error.errorCode})")
                    }
                })
            }

        player = exo

        // ForwardingPlayer guarantees running channel logo, removes notification seek bar, and provides Next & Previous
        val forwardingPlayer = RadioForwardingPlayer(exo, defaultAppLogoUri)

        // Tapping the notification opens MainActivity on the player screen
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
        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(sessionActivityPendingIntent)
            .setBitmapLoader(bitmapLoader)
            .setCallback(RadioSessionCallback())
            .build()
    }

    private inner class RadioSessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(ACTION_STOP_RADIO, Bundle.EMPTY))
                .build()

            // Keep ONLY backward (previous station), play/pause, and forward (next station).
            // Seek bar / scrubbing actions are explicitly excluded.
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

            // Empty custom layout: keep strictly backward, play/pause, forward in notification panel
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
     * Custom ForwardingPlayer that:
     * 1. Completely suppresses the notification seek bar by advertising live indeterminate audio streams.
     * 2. Displays the running channel's logo as the media artwork in the notification panel (with fallback to app logo).
     * 3. Wires forward (next station) and backward (previous station) controls smoothly.
     */
    private class RadioForwardingPlayer(
        private val wrappedPlayer: Player,
        private val fallbackAppLogoUri: Uri
    ) : ForwardingPlayer(wrappedPlayer) {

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
            // Remove seek actions so Android SystemUI omits the seekbar / progress scrubber
            base.remove(COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                .remove(COMMAND_SEEK_BACK)
                .remove(COMMAND_SEEK_FORWARD)
                .remove(COMMAND_SEEK_TO_DEFAULT_POSITION)
            // Guarantee Next and Previous station options in notification panel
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

            val title = if (!base.title.isNullOrBlank()) base.title else (currentItemMeta?.title ?: "Wave Radio")
            val artist = if (!base.artist.isNullOrBlank()) base.artist else (currentItemMeta?.artist ?: "Live Stream")
            val subtitle = if (!base.subtitle.isNullOrBlank()) base.subtitle else (currentItemMeta?.subtitle ?: "Wave Radio")
            val albumTitle = if (!base.albumTitle.isNullOrBlank()) base.albumTitle else (currentItemMeta?.albumTitle ?: "Wave Radio Live")

            // Running channel's logo: use current item's artwork URI first
            val channelArtworkUri = currentItemMeta?.artworkUri ?: base.artworkUri ?: fallbackAppLogoUri

            val builder = base.buildUpon()
                .setTitle(title)
                .setArtist(artist)
                .setSubtitle(subtitle)
                .setAlbumTitle(albumTitle)
                .setArtworkUri(channelArtworkUri)

            if (currentItemMeta?.artworkData != null) {
                builder.setArtworkData(currentItemMeta.artworkData, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            } else if (base.artworkData != null) {
                builder.setArtworkData(base.artworkData, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }

            return builder.build()
        }
    }
}

