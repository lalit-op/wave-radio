package com.example.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.graphics.drawable.toBitmap
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Native Android Foreground Service and MediaSession controller for Web Playback.
 * Maintains system media notification, lock-screen controls, Bluetooth media buttons,
 * and audio focus while music is playing via the embedded WebView.
 */
class WebPlaybackService : Service() {

    companion object {
        const val CHANNEL_ID = "wave_radio_web_playback_channel"
        const val NOTIFICATION_ID = 2026

        const val ACTION_START = "com.example.playback.ACTION_START"
        const val ACTION_UPDATE = "com.example.playback.ACTION_UPDATE"
        const val ACTION_PLAY = "com.example.playback.ACTION_PLAY"
        const val ACTION_PAUSE = "com.example.playback.ACTION_PAUSE"
        const val ACTION_NEXT = "com.example.playback.ACTION_NEXT"
        const val ACTION_PREV = "com.example.playback.ACTION_PREV"
        const val ACTION_STOP = "com.example.playback.ACTION_STOP"

        fun start(context: Context) {
            try {
                val intent = Intent(context, WebPlaybackService::class.java).apply {
                    action = ACTION_START
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                android.util.Log.e("WebPlaybackService", "Error starting WebPlaybackService: ${e.message}", e)
            }
        }

        fun update(context: Context) {
            try {
                val intent = Intent(context, WebPlaybackService::class.java).apply {
                    action = ACTION_UPDATE
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                android.util.Log.e("WebPlaybackService", "Error updating WebPlaybackService: ${e.message}", e)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, WebPlaybackService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private var mediaSession: MediaSession? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var wasPlayingBeforeFocusLoss = false

    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private var currentArtworkBitmap: Bitmap? = null
    private var lastArtworkUrl: String? = null

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                wasPlayingBeforeFocusLoss = false
                WebPlaybackManager.pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                val currentlyPlaying = WebPlaybackManager.currentMetadata.value.isPlaying
                if (currentlyPlaying) {
                    wasPlayingBeforeFocusLoss = true
                    WebPlaybackManager.pause()
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                if (wasPlayingBeforeFocusLoss) {
                    wasPlayingBeforeFocusLoss = false
                    WebPlaybackManager.play()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        createNotificationChannel()
        setupMediaSession()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Wave Radio Web Player",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Media controls and song information for Web Playback"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun setupMediaSession() {
        mediaSession = MediaSession(this, "WaveRadioWebPlayback").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    requestAudioFocus()
                    WebPlaybackManager.play()
                }

                override fun onPause() {
                    WebPlaybackManager.pause()
                }

                override fun onSkipToNext() {
                    WebPlaybackManager.next()
                }

                override fun onSkipToPrevious() {
                    WebPlaybackManager.previous()
                }

                override fun onSeekTo(pos: Long) {
                    WebPlaybackManager.seekTo(pos)
                }

                override fun onStop() {
                    abandonAudioFocus()
                    WebPlaybackManager.stopWebPlayback(this@WebPlaybackService)
                }
            })
            isActive = true
        }
    }

    private fun requestAudioFocus(): Boolean {
        if (hasAudioFocus) return true
        val am = audioManager ?: return false

        val res = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(audioFocusChangeListener)
                .build()
            audioFocusRequest = req
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
        hasAudioFocus = (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        return hasAudioFocus
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(audioFocusChangeListener)
        }
        hasAudioFocus = false
        wasPlayingBeforeFocusLoss = false
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_UPDATE
        when (action) {
            ACTION_PLAY -> {
                requestAudioFocus()
                WebPlaybackManager.play()
            }
            ACTION_PAUSE -> {
                WebPlaybackManager.pause()
            }
            ACTION_NEXT -> {
                WebPlaybackManager.next()
            }
            ACTION_PREV -> {
                WebPlaybackManager.previous()
            }
            ACTION_STOP -> {
                abandonAudioFocus()
                stopForegroundNotification()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, ACTION_UPDATE -> {
                val metadata = WebPlaybackManager.currentMetadata.value
                if (metadata.isPlaying) {
                    requestAudioFocus()
                }
                updatePlaybackAndNotification(metadata)
            }
        }
        return START_STICKY
    }

    private fun updatePlaybackAndNotification(meta: WebSongMetadata) {
        val session = mediaSession ?: return

        // 1. Update MediaSession PlaybackState
        val state = when {
            meta.isBuffering -> PlaybackState.STATE_BUFFERING
            meta.isPlaying -> PlaybackState.STATE_PLAYING
            else -> PlaybackState.STATE_PAUSED
        }

        val stateBuilder = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SEEK_TO or
                PlaybackState.ACTION_STOP
            )
            .setState(state, meta.positionMs, 1.0f)

        session.setPlaybackState(stateBuilder.build())

        // 2. Synchronously apply notification immediately so startForeground is never delayed
        applyMetadataAndNotification(meta, currentArtworkBitmap)

        // 3. Asynchronously load high-res artwork if changed
        if (meta.artworkUrl != lastArtworkUrl) {
            lastArtworkUrl = meta.artworkUrl
            if (meta.artworkUrl.isNotBlank()) {
                serviceScope.launch {
                    val bitmap = loadArtworkBitmap(meta.artworkUrl)
                    if (bitmap != null) {
                        currentArtworkBitmap = bitmap
                        applyMetadataAndNotification(meta, bitmap)
                    }
                }
            } else {
                currentArtworkBitmap = null
            }
        }
    }

    private fun applyMetadataAndNotification(meta: WebSongMetadata, artworkBitmap: Bitmap?) {
        val session = mediaSession ?: return

        val metadataBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, meta.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, meta.artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, meta.album)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, meta.durationMs)

        if (artworkBitmap != null) {
            metadataBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artworkBitmap)
        }

        session.setMetadata(metadataBuilder.build())

        val notification = buildNotification(meta, artworkBitmap)

        try {
            if (meta.isPlaying) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            } else {
                // When paused, release strict ongoing foreground lock while keeping notification active in shade
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    stopForeground(STOP_FOREGROUND_DETACH)
                } else {
                    @Suppress("DEPRECATION")
                    stopForeground(false)
                }
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            android.util.Log.e("WebPlaybackService", "Error updating notification: ${e.message}", e)
        }
    }

    private fun buildNotification(meta: WebSongMetadata, artwork: Bitmap?): Notification {
        val session = mediaSession ?: throw IllegalStateException("MediaSession null")

        // Action PendingIntents
        val prevPending = PendingIntent.getService(
            this, 101,
            Intent(this, WebPlaybackService::class.java).apply { action = ACTION_PREV },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseAction = if (meta.isPlaying) ACTION_PAUSE else ACTION_PLAY
        val playPauseIcon = if (meta.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseTitle = if (meta.isPlaying) "Pause" else "Play"

        val playPausePending = PendingIntent.getService(
            this, 102,
            Intent(this, WebPlaybackService::class.java).apply { action = playPauseAction },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextPending = PendingIntent.getService(
            this, 103,
            Intent(this, WebPlaybackService::class.java).apply { action = ACTION_NEXT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPending = PendingIntent.getService(
            this, 104,
            Intent(this, WebPlaybackService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Tapping the notification opens MainActivity on the website player
        val contentIntent = PendingIntent.getActivity(
            this, 100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("OPEN_SCREEN", "website")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val style = Notification.MediaStyle()
            .setMediaSession(session.sessionToken)
            .setShowActionsInCompactView(0, 1, 2)

        builder
            .setContentTitle(meta.title.ifBlank { "Wave Radio Live" })
            .setContentText(meta.artist.ifBlank { "Live Stream" })
            .setSubText(meta.album.ifBlank { "Wave Radio • Live Stream" })
            .setSmallIcon(R.drawable.ic_stat_wave_radio)
            .setContentIntent(contentIntent)
            .setDeleteIntent(stopPending)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(meta.isPlaying)
            .setStyle(style)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevPending)
            .addAction(playPauseIcon, playPauseTitle, playPausePending)
            .addAction(android.R.drawable.ic_media_next, "Next", nextPending)

        val largeArt = artwork ?: run {
            try {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                BitmapFactory.decodeResource(resources, R.drawable.ic_wave_app_logo, opts)
                    ?: BitmapFactory.decodeResource(resources, R.drawable.ic_wave_logo, opts)
            } catch (e: Throwable) {
                null
            }
        }
        if (largeArt != null) {
            builder.setLargeIcon(largeArt)
        }

        return builder.build()
    }

    private suspend fun loadArtworkBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val loader = ImageLoader(this@WebPlaybackService)
            val req = ImageRequest.Builder(this@WebPlaybackService)
                .data(url)
                .allowHardware(false) // Required for Notification Bitmaps
                .build()
            val result = (loader.execute(req) as? SuccessResult)?.drawable
            result?.toBitmap(256, 256)
        } catch (e: Exception) {
            null
        }
    }

    private fun stopForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onDestroy() {
        abandonAudioFocus()
        mediaSession?.run {
            isActive = false
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
