package com.example.playback

/**
 * Metadata and state representing audio currently playing inside the embedded WebView.
 */
data class WebSongMetadata(
    val title: String = "Wave Radio Web",
    val artist: String = "Live Web Stream",
    val album: String = "Wave Radio",
    val artworkUrl: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val canGoNext: Boolean = true,
    val canGoPrevious: Boolean = true
)
