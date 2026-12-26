package com.example.wavefret.practice.playalong

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.core.view.isVisible

/**
 * Plays a YouTube video through YouTube's official embedded IFrame Player
 * API inside a WebView, as YouTube's terms allow: the video is streamed and
 * shown by YouTube's own player, never downloaded. The song position is
 * polled from the player every [POSITION_POLL_MILLIS].
 *
 * Thin wrapper over WebView, verified on-device. The video id is checked
 * against YouTube's id format before it is placed in the page.
 *
 * @param webView WebView to show the player in. Type: WebView
 * @param retryButton Shown when the video doesn't load, to load it again. Type: View
 * @param videoId 11-character YouTube video id. Type: String
 * @param onLoading Called each time the video starts to load. Type: () -> Unit
 * @param onLoadFailed Called if it can't load or takes too long; [onReady] may still follow. Type: () -> Unit
 * @param onReady Called once the player can be controlled. Type: () -> Unit
 * @param onError Called with YouTube's error code (e.g. 101/150: embedding not allowed). Type: (Int) -> Unit
 */
// Modelled in docs/tla/VideoPlayer.tla; change both together.
@SuppressLint("SetJavaScriptEnabled")
class YouTubePlayAlongPlayer(
    private val webView: WebView,
    private val retryButton: View,
    private val videoId: String,
    private val onLoading: () -> Unit,
    private val onLoadFailed: () -> Unit,
    private val onReady: () -> Unit,
    private val onError: (Int) -> Unit
) : PlayAlongMediaPlayer {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var latestPositionMillis = 0L
    private var isReady = false
    private var currentLoad = 0
    private var latestIsPlaying = false

    private val positionPoller = object : Runnable {
        override fun run() {
            webView.evaluateJavascript("wfPosition()") { positionText ->
                positionText?.trim('"')?.toLongOrNull()?.takeIf { it >= 0 }?.let { latestPositionMillis = it }
            }
            mainHandler.postDelayed(this, POSITION_POLL_MILLIS)
        }
    }

    private val loadTimeout = Runnable { failLoading() }

    init {
        require(videoId.matches(VIDEO_ID_FORMAT)) { "Not a YouTube video id" }
        webView.settings.javaScriptEnabled = true
        webView.settings.mediaPlaybackRequiresUserGesture = false
        retryButton.setOnClickListener { load() }
        load()
    }

    /** @return Unit */
    private fun load() {
        stopWaiting()
        mainHandler.removeCallbacks(positionPoller)
        isReady = false
        // The page being replaced keeps its own object, so what it still says is told apart.
        webView.addJavascriptInterface(PlayerEvents(++currentLoad), JAVASCRIPT_BRIDGE_NAME)
        onLoading()
        webView.loadDataWithBaseURL(EMBED_ORIGIN, playerPage(videoId), "text/html", "utf-8", null)
        mainHandler.postDelayed(loadTimeout, LOAD_TIMEOUT_MILLIS)
    }

    /** @return Unit */
    private fun failLoading() {
        stopWaiting()
        retryButton.isVisible = true
        onLoadFailed()
    }

    /** @return Unit */
    private fun stopWaiting() {
        mainHandler.removeCallbacks(loadTimeout)
        retryButton.isVisible = false
    }

    /** Latest polled position, in milliseconds. Type: Long */
    override val positionMillis: Long get() = latestPositionMillis

    /** True while YouTube reports the video playing. Type: Boolean */
    override val isPlaying: Boolean get() = latestIsPlaying

    /** @return Unit */
    override fun play() {
        if (isReady) webView.evaluateJavascript("player.playVideo()", null)
    }

    /** @return Unit */
    override fun pause() {
        if (isReady) webView.evaluateJavascript("player.pauseVideo()", null)
    }

    /**
     * @param positionMillis Where to jump to. Type: Long
     * @return Unit
     */
    override fun seekTo(positionMillis: Long) {
        if (isReady) webView.evaluateJavascript("player.seekTo(${positionMillis / MILLIS_PER_SECOND.toDouble()}, true)", null)
        latestPositionMillis = positionMillis
    }

    /** @return Unit */
    override fun release() {
        currentLoad++
        mainHandler.removeCallbacks(positionPoller)
        mainHandler.removeCallbacks(loadTimeout)
        webView.removeJavascriptInterface(JAVASCRIPT_BRIDGE_NAME)
        webView.loadUrl("about:blank")
    }

    /**
     * Receives player events from one load of the page (on a background
     * thread). They wait their turn on the main thread, and by then the
     * player may have been loaded again or released: those are ignored.
     *
     * @property load Number of the load they come from. Type: Int
     */
    private inner class PlayerEvents(private val load: Int) {

        /**
         * @param event What to do on the main thread if this load is still the current one. Type: () -> Unit
         * @return Unit
         */
        private fun onMainThread(event: () -> Unit) {
            mainHandler.post { if (load == currentLoad) event() }
        }

        /** @return Unit */
        @JavascriptInterface
        fun onReady() = onMainThread {
            stopWaiting()
            isReady = true
            mainHandler.post(positionPoller)
            this@YouTubePlayAlongPlayer.onReady()
        }

        /** @return Unit */
        @JavascriptInterface
        fun onLoadFailed() = onMainThread { failLoading() }

        /**
         * @param playerState YouTube player state (1 = playing). Type: Int
         * @return Unit
         */
        @JavascriptInterface
        fun onStateChange(playerState: Int) = onMainThread { latestIsPlaying = playerState == YOUTUBE_STATE_PLAYING }

        /**
         * @param errorCode YouTube error code. Type: Int
         * @return Unit
         */
        @JavascriptInterface
        fun onError(errorCode: Int) = onMainThread {
            stopWaiting()
            this@YouTubePlayAlongPlayer.onError(errorCode)
        }
    }

    private companion object {
        /** YouTube asks embedding apps to identify themselves with an https://<package> origin. */
        const val EMBED_ORIGIN = "https://com.example.wavefret"
        const val JAVASCRIPT_BRIDGE_NAME = "WaveFret"
        const val POSITION_POLL_MILLIS = 50L
        const val LOAD_TIMEOUT_MILLIS = 15_000L
        const val MILLIS_PER_SECOND = 1_000L
        const val YOUTUBE_STATE_PLAYING = 1
        val VIDEO_ID_FORMAT = Regex("[A-Za-z0-9_-]{11}")

        /**
         * @param videoId Validated video id. Type: String
         * @return HTML hosting the IFrame player and the position helper. Type: String
         */
        fun playerPage(videoId: String) = """
            <!DOCTYPE html><html><head>
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <style>html,body{margin:0;height:100%;background:#000}#player{width:100%;height:100%}</style>
            </head><body><div id="player"></div>
            <script src="https://www.youtube.com/iframe_api" onerror="WaveFret.onLoadFailed()"></script>
            <script>
            var player;
            function onYouTubeIframeAPIReady() {
              player = new YT.Player('player', {
                videoId: '$videoId',
                playerVars: { playsinline: 1, rel: 0, origin: '$EMBED_ORIGIN' },
                events: {
                  onReady: function() { WaveFret.onReady(); },
                  onStateChange: function(event) { WaveFret.onStateChange(event.data); },
                  onError: function(event) { WaveFret.onError(event.data); }
                }
              });
            }
            function wfPosition() {
              return (player && player.getCurrentTime) ? Math.round(player.getCurrentTime() * 1000) : -1;
            }
            </script></body></html>
        """.trimIndent()
    }
}
