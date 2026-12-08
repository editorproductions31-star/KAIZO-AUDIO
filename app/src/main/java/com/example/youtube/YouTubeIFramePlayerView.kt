package com.example.youtube

import android.annotation.SuppressLint
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

@Stable
class YouTubeIFrameController(
    private val onStateUpdate: (
        isReady: Boolean?,
        isPlaying: Boolean?,
        isMuted: Boolean?,
        volume: Int?,
        playbackRate: Float?,
        currentTimeSec: Float?,
        durationSec: Float?,
        errorMsg: String?
    ) -> Unit,
    private val onVideoEnded: () -> Unit,
    private val onCustomFullscreenChanged: (View?, WebChromeClient.CustomViewCallback?) -> Unit
) {
    private var webView: WebView? = null
    private var pendingVideoId: String? = null
    private var playerReady = false

    internal fun attachWebView(wv: WebView) {
        webView = wv
    }

    internal fun handleBridgeReady() {
        playerReady = true
        onStateUpdate(true, null, null, null, null, null, null, null)
        pendingVideoId?.let { vid ->
            pendingVideoId = null
            loadVideo(vid)
        }
    }

    internal fun handlePlayerStateChange(stateCode: Int) {
        // YT.PlayerState: -1 unstarted, 0 ended, 1 playing, 2 paused, 3 buffering, 5 cued
        when (stateCode) {
            1 -> onStateUpdate(null, true, null, null, null, null, null, null)
            2, 5, -1 -> onStateUpdate(null, false, null, null, null, null, null, null)
            0 -> {
                onStateUpdate(null, false, null, null, null, null, null, null)
                onVideoEnded()
            }
        }
    }

    internal fun handleProgress(currentSec: Float, durationSec: Float, muted: Boolean, vol: Int, rate: Float) {
        onStateUpdate(null, null, muted, vol, rate, currentSec, durationSec, null)
    }

    internal fun handleError(code: Int) {
        val msg = when (code) {
            2 -> "Invalid YouTube video ID."
            5 -> "HTML5 player error on this video."
            100 -> "Video not found or removed."
            101, 150 -> "Video owner disabled embedded playback (Policy 101/150)."
            else -> "YouTube player error ($code)."
        }
        onStateUpdate(null, false, null, null, null, null, null, msg)
    }

    internal fun showFullscreenView(view: View?, callback: WebChromeClient.CustomViewCallback?) {
        onCustomFullscreenChanged(view, callback)
    }

    internal fun hideFullscreenView() {
        onCustomFullscreenChanged(null, null)
    }

    private fun evalJs(script: String) {
        webView?.post {
            webView?.evaluateJavascript(script, null)
        }
    }

    fun loadVideo(videoId: String) {
        val sanitized = videoId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        if (!playerReady) {
            pendingVideoId = sanitized
            return
        }
        evalJs("if(window.kaizoLoadVideo){window.kaizoLoadVideo('$sanitized');}")
    }

    fun cueVideo(videoId: String) {
        val sanitized = videoId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        if (!playerReady) {
            pendingVideoId = sanitized
            return
        }
        evalJs("if(window.kaizoCueVideo){window.kaizoCueVideo('$sanitized');}")
    }

    fun play() = evalJs("if(window.player&&player.playVideo){player.playVideo();}")
    fun pause() = evalJs("if(window.player&&player.pauseVideo){player.pauseVideo();}")
    fun mute() = evalJs("if(window.player&&player.mute){player.mute();}")
    fun unMute() = evalJs("if(window.player&&player.unMute){player.unMute();}")
    fun setVolume(vol: Int) = evalJs("if(window.player&&player.setVolume){player.setVolume(${vol.coerceIn(0, 100)});}")
    fun setPlaybackRate(rate: Float) = evalJs("if(window.player&&player.setPlaybackRate){player.setPlaybackRate($rate);}")
    fun seekTo(seconds: Float) = evalJs("if(window.player&&player.seekTo){player.seekTo($seconds,true);}")

    fun release() {
        webView?.apply {
            stopLoading()
            destroy()
        }
        webView = null
    }
}

private class KaizoYouTubeJsBridge(private val controller: YouTubeIFrameController) {
    @JavascriptInterface
    fun onPlayerReady() {
        controller.handleBridgeReady()
    }

    @JavascriptInterface
    fun onStateChange(state: Int) {
        controller.handlePlayerStateChange(state)
    }

    @JavascriptInterface
    fun onProgress(currentSec: Float, durationSec: Float, isMuted: Boolean, volume: Int, rate: Float) {
        controller.handleProgress(currentSec, durationSec, isMuted, volume, rate)
    }

    @JavascriptInterface
    fun onPlayerError(code: Int) {
        controller.handleError(code)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfficialYouTubeIFrameWebView(
    controller: YouTubeIFrameController,
    initialVideoId: String,
    isVisible: Boolean = true,
    modifier: Modifier = Modifier
) {
    var initialized by remember { mutableStateOf(false) }

    val htmlContent = remember(initialVideoId) {
        val safeId = initialVideoId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <style>
            * { margin: 0; padding: 0; box-sizing: border-box; }
            html, body { width: 100%; height: 100%; background: #05080E; overflow: hidden; }
            #player { width: 100%; height: 100%; }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script src="https://www.youtube.com/iframe_api"></script>
          <script>
            var player = null;
            var pollTimer = null;
            function onYouTubeIframeAPIReady() {
              player = new YT.Player('player', {
                width: '100%',
                height: '100%',
                videoId: '$safeId',
                playerVars: {
                  'playsinline': 1,
                  'rel': 0,
                  'modestbranding': 1,
                  'enablejsapi': 1,
                  'fs': 1,
                  'origin': 'https://www.youtube.com'
                },
                events: {
                  'onReady': function() {
                    if (window.KaizoYTBridge) KaizoYTBridge.onPlayerReady();
                    if (pollTimer) clearInterval(pollTimer);
                    pollTimer = setInterval(function() {
                      if (!player || !player.getCurrentTime) return;
                      try {
                        var t = player.getCurrentTime() || 0;
                        var d = player.getDuration() || 0;
                        var m = player.isMuted ? player.isMuted() : false;
                        var v = player.getVolume ? player.getVolume() : 85;
                        var r = player.getPlaybackRate ? player.getPlaybackRate() : 1.0;
                        KaizoYTBridge.onProgress(t, d, m, v, r);
                      } catch(e) {}
                    }, 500);
                  },
                  'onStateChange': function(e) {
                    if (window.KaizoYTBridge) KaizoYTBridge.onStateChange(e.data);
                  },
                  'onError': function(e) {
                    if (window.KaizoYTBridge) KaizoYTBridge.onPlayerError(e.data);
                  }
                }
              });
            }
            window.kaizoLoadVideo = function(vid) {
              if (player && player.loadVideoById) player.loadVideoById(vid);
            };
            window.kaizoCueVideo = function(vid) {
              if (player && player.cueVideoById) player.cueVideoById(vid);
            };
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    DisposableEffect(controller) {
        onDispose {
            // Lifecycle cleanup handled when Activity/ViewModel finishes
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.parseColor("#05080E"))
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    cacheMode = WebSettings.LOAD_DEFAULT
                    useWideViewPort = true
                    loadWithOverviewMode = true
                }
                addJavascriptInterface(KaizoYouTubeJsBridge(controller), "KaizoYTBridge")
                webViewClient = object : WebViewClient() {
                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: android.webkit.RenderProcessGoneDetail?
                    ): Boolean {
                        controller.handleError(5)
                        return true
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                        controller.showFullscreenView(view, callback)
                    }

                    override fun onHideCustomView() {
                        controller.hideFullscreenView()
                    }
                }
                controller.attachWebView(this)
                visibility = if (isVisible) View.VISIBLE else View.GONE
                if (!initialized) {
                    initialized = true
                    loadDataWithBaseURL("https://www.youtube.com", htmlContent, "text/html", "utf-8", null)
                }
            }
        },
        update = { wv ->
            controller.attachWebView(wv)
            val targetVis = if (isVisible) View.VISIBLE else View.GONE
            if (wv.visibility != targetVis) {
                wv.visibility = targetVis
            }
        }
    )
}
