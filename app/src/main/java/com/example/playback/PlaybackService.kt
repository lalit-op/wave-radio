package com.example.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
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

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    companion object {
        const val ACTION_STOP_RADIO = "com.example.playback.ACTION_STOP_RADIO"
        const val CHANNEL_ID = "wave_radio_playback_channel"
        const val NOTIFICATION_ID = 1001
    }

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        initializePlayer()
        setupNotificationProvider()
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
                // Ensure the status bar small icon uses the official Wave Radio app logo
                setSmallIcon(R.drawable.ic_stat_wave_radio)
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

        val exo = ExoPlayer.Builder(this)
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
                    override fun onPlayerError(error: PlaybackException) {
                        super.onPlayerError(error)
                        android.util.Log.e("PlaybackService", "Playback exception: ${error.message} (code ${error.errorCode})")
                    }
                })
            }

        player = exo

        // ForwardingPlayer guarantees Next & Previous station commands in the notification panel & lock screen
        val forwardingPlayer = RadioForwardingPlayer(exo)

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
            val stopButton = CommandButton.Builder()
                .setDisplayName("Stop Stream")
                .setIconResId(R.drawable.ic_notification_stop)
                .setSessionCommand(SessionCommand(ACTION_STOP_RADIO, Bundle.EMPTY))
                .build()

            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(ACTION_STOP_RADIO, Bundle.EMPTY))
                .build()

            val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                .add(Player.COMMAND_SEEK_TO_NEXT)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .build()

            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setAvailablePlayerCommands(playerCommands)
                .setCustomLayout(listOf(stopButton))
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
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        player = null
        super.onDestroy()
    }

    /**
     * Custom ForwardingPlayer that intercepts media navigation commands so that
     * "Seek to Previous" and "Seek to Next" buttons in the notification panel and lock screen
     * reliably transition to the previous/next radio station in the station playlist,
     * looping seamlessly and always signaling availability to the system UI.
     */
    private class RadioForwardingPlayer(private val wrappedPlayer: Player) : ForwardingPlayer(wrappedPlayer) {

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

        override fun hasNextMediaItem(): Boolean {
            return wrappedPlayer.mediaItemCount > 1
        }

        override fun hasPreviousMediaItem(): Boolean {
            return wrappedPlayer.mediaItemCount > 1
        }

        override fun isCommandAvailable(command: Int): Boolean {
            return when (command) {
                COMMAND_SEEK_TO_NEXT,
                COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                COMMAND_SEEK_TO_PREVIOUS,
                COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> wrappedPlayer.mediaItemCount > 1
                else -> super.isCommandAvailable(command)
            }
        }

        override fun getMediaMetadata(): MediaMetadata {
            val base = wrappedPlayer.mediaMetadata
            val currentItemMeta = wrappedPlayer.currentMediaItem?.mediaMetadata

            val artworkUri = base.artworkUri ?: currentItemMeta?.artworkUri
            val title = if (!base.title.isNullOrBlank()) base.title else currentItemMeta?.title
            val artist = if (!base.artist.isNullOrBlank()) base.artist else currentItemMeta?.artist
            val subtitle = if (!base.subtitle.isNullOrBlank()) base.subtitle else currentItemMeta?.subtitle
            val albumTitle = if (!base.albumTitle.isNullOrBlank()) base.albumTitle else (currentItemMeta?.albumTitle ?: "Wave Radio Live")

            return base.buildUpon()
                .setTitle(title)
                .setArtist(artist)
                .setSubtitle(subtitle)
                .setAlbumTitle(albumTitle)
                .setArtworkUri(artworkUri)
                .build()
        }

        override fun getAvailableCommands(): Player.Commands {
            val base = super.getAvailableCommands().buildUpon()
            if (wrappedPlayer.mediaItemCount > 1) {
                base.add(COMMAND_SEEK_TO_NEXT)
                    .add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(COMMAND_SEEK_TO_PREVIOUS)
                    .add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            }
            return base.build()
        }
    }
}

