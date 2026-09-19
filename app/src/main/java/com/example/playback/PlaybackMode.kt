package com.example.playback

/**
 * Distinguishes between native app playback (ExoPlayer + Media3)
 * and web-based playback (embedded WebView + WebPlaybackService).
 */
enum class PlaybackMode {
    NATIVE,
    WEB
}
