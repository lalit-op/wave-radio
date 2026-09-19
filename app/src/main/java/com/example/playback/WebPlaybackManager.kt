package com.example.playback

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates Web Playback lifecycle, the retained WebView instance,
 * two-way JavaScript bridge communication, and synchronization with WebPlaybackService.
 */
object WebPlaybackManager {

    private val mainHandler = Handler(Looper.getMainLooper())

    @SuppressLint("StaticFieldLeak")
    private var webViewInstance: WebView? = null
    private var appContext: Context? = null

    private val _currentMetadata = MutableStateFlow(WebSongMetadata())
    val currentMetadata: StateFlow<WebSongMetadata> = _currentMetadata.asStateFlow()

    private val _isWebPlaybackActive = MutableStateFlow(false)
    val isWebPlaybackActive: StateFlow<Boolean> = _isWebPlaybackActive.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _loadProgress = MutableStateFlow(0f)
    val loadProgress: StateFlow<Float> = _loadProgress.asStateFlow()

    private val _hasError = MutableStateFlow(false)
    val hasError: StateFlow<Boolean> = _hasError.asStateFlow()

    // Callback fired when web player begins playing, used to notify MainViewModel to pause Native playback
    var onWebPlaybackStarted: (() -> Unit)? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /**
     * Obtains or lazily initializes the single retained WebView instance for web playback.
     */
    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(context: Context): WebView {
        appContext = context.applicationContext
        if (webViewInstance != null) {
            return webViewInstance!!
        }

        val wv = WebView(context.applicationContext).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.parseColor("#0B0D1B"))
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                loadWithOverviewMode = true
                useWideViewPort = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                mediaPlaybackRequiresUserGesture = false
                cacheMode = WebSettings.LOAD_DEFAULT
                userAgentString = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
                allowFileAccess = true
                allowContentAccess = true
                javaScriptCanOpenWindowsAutomatically = true
            }

            addJavascriptInterface(WebAppInterface(), "AndroidBridge")

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    _loadProgress.value = newProgress / 100f
                    if (newProgress >= 100) {
                        _isLoading.value = false
                        injectBridgeScript(view)
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    _isLoading.value = true
                    _hasError.value = false
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    _isLoading.value = false
                    injectBridgeScript(view)
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        _hasError.value = true
                        _isLoading.value = false
                    }
                }
            }
        }

        webViewInstance = wv
        return wv
    }

    /**
     * Injects JavaScript bridge and event observers into the web page.
     */
    fun injectBridgeScript(view: WebView?) {
        val script = """
            (function() {
                // Ensure audio prototype hooks to capture all play/pause calls
                if (window.HTMLAudioElement && !window._waveAudioHooked) {
                    window._waveAudioHooked = true;
                    var origPlay = HTMLAudioElement.prototype.play;
                    HTMLAudioElement.prototype.play = function() {
                        var p = origPlay.apply(this, arguments);
                        try {
                            if (window.syncToAndroid) window.syncToAndroid(true);
                        } catch(e) {}
                        return p;
                    };
                    var origPause = HTMLAudioElement.prototype.pause;
                    HTMLAudioElement.prototype.pause = function() {
                        var p = origPause.apply(this, arguments);
                        try {
                            if (window.syncToAndroid) window.syncToAndroid(false);
                        } catch(e) {}
                        return p;
                    };
                }

                // Station stream healing for expired/dead CloudFront links in STATIONS
                if (window.STATIONS && Array.isArray(window.STATIONS)) {
                    var validLiveAir = [
                        "https://air.pc.cdn.bitgravity.com/air/live/pbaudio001/playlist.m3u8", // Vividh Bharati
                        "https://airhlspush.pc.cdn.bitgravity.com/httppush/hlspbaudio002/hlspbaudio00264kbps.m3u8", // AIR Live
                        "https://airhlspush.pc.cdn.bitgravity.com/httppush/hlspbaudio005/hlspbaudio00564kbps.m3u8"  // FM Gold
                    ];
                    for (var i = 0; i < window.STATIONS.length; i++) {
                        var s = window.STATIONS[i];
                        if (s && s.url && s.url.indexOf('cloudfront.net') !== -1) {
                            if (s.url.indexOf('0b6f48bb61b49957') !== -1 ||
                                s.url.indexOf('51244bb8a94ec8ec') !== -1 ||
                                s.url.indexOf('c3ae5f110a14d3ba') !== -1) {
                                s.url = validLiveAir[i % validLiveAir.length];
                            }
                        }
                    }
                }

                function cleanText(txt, fallback) {
                    if (!txt || typeof txt !== 'string') return fallback || '';
                    var t = txt.trim();
                    return t.length > 0 ? t : (fallback || '');
                }

                function getMeta() {
                    var title = '';
                    var artist = '';
                    var artwork = '';

                    if (navigator.mediaSession && navigator.mediaSession.metadata) {
                        var m = navigator.mediaSession.metadata;
                        title = cleanText(m.title);
                        artist = cleanText(m.artist);
                        if (m.artwork && m.artwork.length > 0) {
                            artwork = cleanText(m.artwork[m.artwork.length - 1].src);
                        }
                    }

                    if (!title) {
                        var elT = document.getElementById('player-title');
                        if (elT) title = cleanText(elT.textContent);
                    }
                    if (!artist) {
                        var elG = document.getElementById('player-genre') || document.getElementById('player-location');
                        if (elG) artist = cleanText(elG.textContent);
                    }
                    if (!artwork) {
                        var elA = document.getElementById('player-artwork-img');
                        if (elA) artwork = cleanText(elA.src);
                    }

                    if (!title) title = 'Wave Radio Web';
                    if (!artist) artist = 'Live Stream';

                    return { title: title, artist: artist, album: 'Wave Radio Live', artwork: artwork };
                }

                window.syncToAndroid = function(playing) {
                    var meta = getMeta();
                    var pos = 0;
                    var dur = 0;
                    var audio = document.getElementById('audio-player') || document.querySelector('audio');
                    if (audio) {
                        pos = Math.floor((audio.currentTime || 0) * 1000);
                        dur = (isFinite(audio.duration) && audio.duration > 0) ? Math.floor(audio.duration * 1000) : 0;
                        if (typeof playing !== 'boolean') {
                            playing = !audio.paused;
                        }
                    }
                    if (window.AndroidBridge) {
                        window.AndroidBridge.updatePlaybackState(!!playing, pos, dur);
                        window.AndroidBridge.updateSongMetadata(meta.title, meta.artist, meta.album, meta.artwork);
                    }
                };

                function attachListeners() {
                    var audio = document.getElementById('audio-player') || document.querySelector('audio');
                    if (audio && !audio._waveListenersAttached) {
                        audio._waveListenersAttached = true;
                        audio.addEventListener('play', function() { window.syncToAndroid(true); });
                        audio.addEventListener('playing', function() { window.syncToAndroid(true); });
                        audio.addEventListener('pause', function() { window.syncToAndroid(false); });
                        audio.addEventListener('ended', function() { window.syncToAndroid(false); });
                        audio.addEventListener('waiting', function() {
                            if (window.AndroidBridge) window.AndroidBridge.onBuffering();
                        });
                        audio.addEventListener('timeupdate', function() {
                            var pos = Math.floor((audio.currentTime || 0) * 1000);
                            var dur = (isFinite(audio.duration) && audio.duration > 0) ? Math.floor(audio.duration * 1000) : 0;
                            if (window.AndroidBridge && !audio.paused) {
                                window.AndroidBridge.onTimeUpdate(pos, dur);
                            }
                        });
                    }
                }

                attachListeners();
                if (!window._waveRadioInterval) {
                    window._waveRadioInterval = setInterval(function() {
                        attachListeners();
                        var a = document.getElementById('audio-player') || document.querySelector('audio');
                        if (a && !a.paused) {
                            window.syncToAndroid(true);
                        }
                    }, 2000);
                }

                if ('mediaSession' in navigator && !window._waveMediaSessionHooked) {
                    window._waveMediaSessionHooked = true;
                    try {
                        var currentMeta = navigator.mediaSession.metadata;
                        Object.defineProperty(navigator.mediaSession, 'metadata', {
                            get: function() { return currentMeta; },
                            set: function(val) {
                                currentMeta = val;
                                setTimeout(function() {
                                    var a = document.getElementById('audio-player') || document.querySelector('audio');
                                    var isPlay = a ? !a.paused : true;
                                    window.syncToAndroid(isPlay);
                                }, 60);
                            },
                            configurable: true
                        });
                    } catch(e) {}
                }

                var observer = new MutationObserver(function() {
                    var a = document.getElementById('audio-player') || document.querySelector('audio');
                    var isPlay = a ? !a.paused : false;
                    window.syncToAndroid(isPlay);
                });
                var container = document.getElementById('view-player') || document.body;
                if (container) {
                    observer.observe(container, { subtree: true, childList: true, characterData: true });
                }

                window.WaveRadioNative = {
                    play: function() {
                        var audio = document.getElementById('audio-player') || document.querySelector('audio');
                        var pBtn = document.getElementById('player-play-btn') || document.getElementById('hero-play-btn');
                        if (audio && audio.paused) {
                            if (pBtn) pBtn.click();
                            else if (typeof togglePlay === 'function') togglePlay();
                            else audio.play();
                        }
                        window.syncToAndroid(true);
                    },
                    pause: function() {
                        var audio = document.getElementById('audio-player') || document.querySelector('audio');
                        var pBtn = document.getElementById('player-play-btn') || document.getElementById('hero-play-btn');
                        if (audio && !audio.paused) {
                            if (pBtn) pBtn.click();
                            else if (typeof togglePlay === 'function') togglePlay();
                            else audio.pause();
                        }
                        window.syncToAndroid(false);
                    },
                    next: function() {
                        var nBtn = document.getElementById('player-next-btn');
                        if (nBtn) nBtn.click();
                        else if (typeof nextStation === 'function') nextStation();
                        setTimeout(function() { window.syncToAndroid(true); }, 350);
                    },
                    previous: function() {
                        var prBtn = document.getElementById('player-prev-btn');
                        if (prBtn) prBtn.click();
                        else if (typeof prevStation === 'function') prevStation();
                        setTimeout(function() { window.syncToAndroid(true); }, 350);
                    },
                    seekTo: function(posMs) {
                        var audio = document.getElementById('audio-player') || document.querySelector('audio');
                        if (audio && isFinite(audio.duration)) {
                            audio.currentTime = posMs / 1000;
                            window.syncToAndroid(!audio.paused);
                        }
                    }
                };

                setTimeout(function() {
                    var a = document.getElementById('audio-player') || document.querySelector('audio');
                    if (a && !a.paused) window.syncToAndroid(true);
                }, 400);
            })();
        """.trimIndent()

        view?.evaluateJavascript(script, null)
    }

    /**
     * Sends a command to the WebView on the Main Looper with resilient fallback.
     */
    private fun executeScript(script: String) {
        mainHandler.post {
            webViewInstance?.evaluateJavascript(script, null)
        }
    }

    fun play() {
        executeScript("""
            if (window.WaveRadioNative && typeof window.WaveRadioNative.play === 'function') {
                window.WaveRadioNative.play();
            } else {
                var p = document.getElementById('player-play-btn') || document.getElementById('hero-play-btn');
                if (p) p.click();
                else {
                    var a = document.getElementById('audio-player') || document.querySelector('audio');
                    if (a) a.play();
                }
            }
        """.trimIndent())
    }

    fun pause() {
        executeScript("""
            if (window.WaveRadioNative && typeof window.WaveRadioNative.pause === 'function') {
                window.WaveRadioNative.pause();
            } else {
                var p = document.getElementById('player-play-btn') || document.getElementById('hero-play-btn');
                if (p) p.click();
                else {
                    var a = document.getElementById('audio-player') || document.querySelector('audio');
                    if (a) a.pause();
                }
            }
        """.trimIndent())
    }

    fun next() {
        executeScript("""
            if (window.WaveRadioNative && typeof window.WaveRadioNative.next === 'function') {
                window.WaveRadioNative.next();
            } else {
                var n = document.getElementById('player-next-btn');
                if (n) n.click();
                else if (typeof nextStation === 'function') nextStation();
            }
        """.trimIndent())
    }

    fun previous() {
        executeScript("""
            if (window.WaveRadioNative && typeof window.WaveRadioNative.previous === 'function') {
                window.WaveRadioNative.previous();
            } else {
                var pr = document.getElementById('player-prev-btn');
                if (pr) pr.click();
                else if (typeof prevStation === 'function') prevStation();
            }
        """.trimIndent())
    }

    fun seekTo(positionMs: Long) {
        executeScript("window.WaveRadioNative && window.WaveRadioNative.seekTo($positionMs);")
    }

    fun reload() {
        mainHandler.post {
            _hasError.value = false
            webViewInstance?.reload()
        }
    }

    fun stopWebPlayback(context: Context) {
        pause()
        _isWebPlaybackActive.value = false
        val current = _currentMetadata.value
        _currentMetadata.value = current.copy(isPlaying = false)
        WebPlaybackService.stop(context)
    }

    /**
     * Bridge class exposed to JavaScript inside the WebView.
     */
    class WebAppInterface {

        @JavascriptInterface
        fun updatePlaybackState(isPlaying: Boolean, position: Long, duration: Long) {
            mainHandler.post {
                val old = _currentMetadata.value
                val updated = old.copy(
                    isPlaying = isPlaying,
                    isBuffering = false,
                    positionMs = position,
                    durationMs = duration
                )
                _currentMetadata.value = updated
                _isWebPlaybackActive.value = isPlaying

                if (isPlaying) {
                    onWebPlaybackStarted?.invoke()
                    appContext?.let { WebPlaybackService.start(it) }
                } else {
                    appContext?.let { WebPlaybackService.update(it) }
                }
            }
        }

        @JavascriptInterface
        fun updateSongMetadata(title: String, artist: String, album: String, artwork: String) {
            mainHandler.post {
                val old = _currentMetadata.value
                val safeTitle = if (title.isBlank()) "Wave Radio Web" else title
                val safeArtist = if (artist.isBlank()) "Live Stream" else artist
                val safeAlbum = if (album.isBlank()) "Wave Radio Live" else album

                val hasChanged = old.title != safeTitle ||
                        old.artist != safeArtist ||
                        old.artworkUrl != artwork

                if (hasChanged) {
                    val updated = old.copy(
                        title = safeTitle,
                        artist = safeArtist,
                        album = safeAlbum,
                        artworkUrl = artwork
                    )
                    _currentMetadata.value = updated
                    if (_isWebPlaybackActive.value) {
                        appContext?.let { WebPlaybackService.update(it) }
                    }
                }
            }
        }

        @JavascriptInterface
        fun onBuffering() {
            mainHandler.post {
                val old = _currentMetadata.value
                _currentMetadata.value = old.copy(isBuffering = true)
                if (_isWebPlaybackActive.value) {
                    appContext?.let { WebPlaybackService.update(it) }
                }
            }
        }

        @JavascriptInterface
        fun onTimeUpdate(position: Long, duration: Long) {
            // Can be used for fine-grained position tracking
            val old = _currentMetadata.value
            _currentMetadata.value = old.copy(positionMs = position, durationMs = duration)
        }

        @JavascriptInterface
        fun setCanGoNext(canGo: Boolean) {
            mainHandler.post {
                val old = _currentMetadata.value
                _currentMetadata.value = old.copy(canGoNext = canGo)
            }
        }

        @JavascriptInterface
        fun setCanGoPrevious(canGo: Boolean) {
            mainHandler.post {
                val old = _currentMetadata.value
                _currentMetadata.value = old.copy(canGoPrevious = canGo)
            }
        }
    }
}
