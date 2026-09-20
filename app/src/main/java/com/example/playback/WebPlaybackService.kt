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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var currentArtworkUrl: String? = null
    private var currentArtworkBitmap: Bitmap? = null
    private var currentPhase: Float = 0f
    private var animationJob: Job? = null

    private fun startEdgeLightingAnimation(meta: WebSongMetadata) {
        animationJob?.cancel()
        animationJob = serviceScope.launch {
            while (isActive && meta.isPlaying) {
                delay(850L)
                currentPhase = (currentPhase + 0.125f) % 1.0f
                val artToUse = currentArtworkBitmap ?: decodeFallbackBitmap()
                applyMetadataAndNotification(meta, artToUse)
            }
        }
    }

    private fun stopEdgeLightingAnimation() {
        animationJob?.cancel()
        animationJob = null
        currentPhase = 0f
    }

    private fun decodeFallbackBitmap(): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeResource(resources, R.drawable.ic_notification_app_logo, opts)
                ?: BitmapFactory.decodeResource(resources, R.drawable.wave_radio_logo, opts)
                ?: BitmapFactory.decodeResource(resources, R.drawable.ic_wave_app_logo, opts)
        } catch (_: Throwable) {
            null
        }
    }

    private suspend fun loadArtworkBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val loader = ImageLoader(this@WebPlaybackService)
            val req = ImageRequest.Builder(this@WebPlaybackService)
                .data(url)
                .allowHardware(false)
                .size(512, 512)
                .build()
            val result = (loader.execute(req) as? SuccessResult)?.drawable
            result?.toBitmap(512, 512, Bitmap.Config.ARGB_8888)
        } catch (e: Exception) {
            null
        }
    }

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

        // 1. Update MediaSession PlaybackState without ACTION_SEEK_TO to omit notification seekbar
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
                PlaybackState.ACTION_STOP
            )
            .setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1.0f)

        session.setPlaybackState(stateBuilder.build())

        // 2. Manage edge-lighting animation
        if (meta.isPlaying) {
            startEdgeLightingAnimation(meta)
        } else {
            stopEdgeLightingAnimation()
        }

        // 3. Synchronously apply notification with current/fallback artwork
        val fallback = decodeFallbackBitmap()
        val artToUse = currentArtworkBitmap ?: fallback
        applyMetadataAndNotification(meta, artToUse)

        // 4. Asynchronously load channel artwork when artworkUrl is provided
        if (meta.artworkUrl.isNotBlank() && meta.artworkUrl != currentArtworkUrl) {
            currentArtworkUrl = meta.artworkUrl
            serviceScope.launch {
                val loadedBitmap = loadArtworkBitmap(meta.artworkUrl)
                if (loadedBitmap != null) {
                    currentArtworkBitmap = loadedBitmap
                    applyMetadataAndNotification(meta, loadedBitmap)
                }
            }
        }
    }

    private fun applyMetadataAndNotification(meta: WebSongMetadata, artwork: Bitmap? = null) {
        val session = mediaSession ?: return

        val rawArt = artwork ?: currentArtworkBitmap ?: decodeFallbackBitmap()
        val title = meta.title.ifBlank { "Vividh Bharati (विविध भारती)" }
        val artist = meta.artist.ifBlank { "All India Radio (AIR)" }

        val cardArt = MediaCardArtworkRenderer.render(
            context = this,
            stationLogo = rawArt,
            stationTitle = title,
            category = "AIR",
            slogan = artist,
            isPlaying = meta.isPlaying,
            phase = currentPhase
        )

        val metadataBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "🔴 LIVE • $artist")
            .putString(MediaMetadata.METADATA_KEY_ALBUM, "All India Radio Live")
            .putLong(MediaMetadata.METADATA_KEY_DURATION, -1L)
            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, cardArt)
            .putBitmap(MediaMetadata.METADATA_KEY_ART, cardArt)

        session.setMetadata(metadataBuilder.build())

        val notification = buildNotification(meta, cardArt)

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

        val prevPending = PendingIntent.getService(
            this, 101,
            Intent(this, WebPlaybackService::class.java).apply { action = ACTION_PREV },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseAction = if (meta.isPlaying) ACTION_PAUSE else ACTION_PLAY
        val playPauseIcon = if (meta.isPlaying) R.drawable.ic_media_pause_hexagon else R.drawable.ic_media_play_hexagon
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

        val prevAction = Notification.Action.Builder(
            android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_media_prev_hexagon),
            "Previous Station",
            prevPending
        ).build()

        val playAction = Notification.Action.Builder(
            android.graphics.drawable.Icon.createWithResource(this, playPauseIcon),
            playPauseTitle,
            playPausePending
        ).build()

        val nextAction = Notification.Action.Builder(
            android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_media_next_hexagon),
            "Next Station",
            nextPending
        ).build()

        builder
            .setContentTitle(meta.title.ifBlank { "Vividh Bharati (विविध भारती)" })
            .setContentText(if (meta.artist.isNotBlank()) "🔴 LIVE • ${meta.artist}" else "🔴 LIVE • All India Radio (AIR)")
            .setSubText("🔴 LIVE • All India Radio (AIR)")
            .setColor(0xFFFF7A00.toInt())
            .setColorized(true)
            .setSmallIcon(R.drawable.ic_notification_app_logo)
            .setContentIntent(contentIntent)
            .setDeleteIntent(stopPending)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(meta.isPlaying)
            .setStyle(style)
            .addAction(prevAction)
            .addAction(playAction)
            .addAction(nextAction)

        val largeArt = artwork ?: decodeFallbackBitmap()
        if (largeArt != null) {
            builder.setLargeIcon(largeArt)
        }

        return builder.build()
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
        serviceScope.cancel()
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
