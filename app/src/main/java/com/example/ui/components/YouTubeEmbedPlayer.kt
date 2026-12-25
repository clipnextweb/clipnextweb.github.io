package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.ClipNestDarkSurface
import com.example.ui.theme.ClipNestPrimary

private const val YT_PLAYER_TAG = "ClipNestYouTubePlayer"
private val YouTubeThumbOverlayBrush =
  Brush.verticalGradient(
    colors =
      listOf(
        Color.Black.copy(alpha = 0.12f),
        Color.Transparent,
        Color.Black.copy(alpha = 0.48f),
      )
  )

sealed interface EmbedPlaybackStatus {
  data object Loading : EmbedPlaybackStatus

  data object Ready : EmbedPlaybackStatus

  data object Playing : EmbedPlaybackStatus

  data class Error(val code: String) : EmbedPlaybackStatus
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeEmbedPlayer(
  videoId: String,
  aspectRatio: Float = 16f / 9f,
  fillMaxSize: Boolean = false,
  autoPlayOnStart: Boolean = false,
  isExternallyPaused: Boolean = false,
  unmountWhenInactive: Boolean = false,
  suppressThumbnailOverlay: Boolean = false,
  enablePinchZoom: Boolean = false,
  triggerFullscreenOnPinchOut: Boolean = false,
  zoomToggleTrigger: Int = 0,
  zoomResetKey: Any? = null,
  cornerRadius: Dp = 14.dp,
  onThumbnailClick: (() -> Unit)? = null,
  onPlaybackStatusChange: ((EmbedPlaybackStatus) -> Unit)? = null,
  onPlayerStateChange: ((Int) -> Unit)? = null,
  onVideoTimeUpdate: ((Double) -> Unit)? = null,
  onZoomStateChanged: ((ZoomOverlayState) -> Unit)? = null,
  onPinchOutToFullscreen: (() -> Unit)? = null,
  onVideoSingleTap: (() -> Unit)? = null,
  onEnterNativeFullscreen: ((View, WebChromeClient.CustomViewCallback) -> Unit)? = null,
  onExitNativeFullscreen: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  testTag: String = "youtube_player_$videoId",
) {
  val containerSizeModifier =
    if (fillMaxSize) {
      modifier.fillMaxSize()
    } else {
      modifier.fillMaxWidth().aspectRatio(aspectRatio)
    }

  // Fast-path for feed cards that only display thumbnails and open Watch screen on tap:
  // skips WebView / playback observers and uses RGB_565 decoding with no crossfade animation.
  if (onThumbnailClick != null && !autoPlayOnStart) {
    val context = LocalContext.current
    val thumbRequest =
      remember(context, videoId) {
        ImageRequest.Builder(context)
          .data("https://img.youtube.com/vi/$videoId/hqdefault.jpg")
          .allowRgb565(true)
          .crossfade(false)
          .build()
      }
    Box(
      modifier =
        containerSizeModifier
          .clip(RoundedCornerShape(cornerRadius))
          .background(ClipNestDarkSurface)
          .clickable(onClick = onThumbnailClick)
          .testTag(testTag),
      contentAlignment = Alignment.Center,
    ) {
      AsyncImage(
        model = thumbRequest,
        contentDescription = "YouTube video thumbnail",
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
      )
      if (!suppressThumbnailOverlay) {
        Box(modifier = Modifier.fillMaxSize().background(YouTubeThumbOverlayBrush))
        Box(
          modifier = Modifier.size(60.dp).clip(CircleShape).background(ClipNestPrimary.copy(alpha = 0.94f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = "Play YouTube video",
            tint = Color.White,
            modifier = Modifier.size(34.dp),
          )
        }
        Box(
          modifier =
            Modifier
              .align(Alignment.BottomStart)
              .padding(10.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(Color.Black.copy(alpha = 0.65f))
              .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
          Text(
            text = "YouTube",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }
      }
    }
    return
  }

  var isPlaying by remember(videoId) { mutableStateOf(autoPlayOnStart) }
  var userTappedPlay by remember(videoId) { mutableStateOf(false) }
  var reloadGeneration by remember(videoId) { mutableIntStateOf(0) }
  var isPageLoading by remember(videoId, reloadGeneration) { mutableStateOf(true) }
  var isPlayerReady by remember(videoId, reloadGeneration) { mutableStateOf(false) }
  var rendererCrashed by remember(videoId, reloadGeneration) { mutableStateOf(false) }
  var webViewAvailable by remember(videoId, reloadGeneration) { mutableStateOf(true) }
  val currentStatusCallback by rememberUpdatedState(onPlaybackStatusChange)
  val currentPlayerStateCallback by rememberUpdatedState(onPlayerStateChange)
  val currentVideoTimeCallback by rememberUpdatedState(onVideoTimeUpdate)
  val currentZoomStateCallback by rememberUpdatedState(onZoomStateChanged)
  val currentPinchOutCallback by rememberUpdatedState(onPinchOutToFullscreen)
  val currentSingleTapCallback by rememberUpdatedState(onVideoSingleTap)
  val currentEnterNativeFullscreen by rememberUpdatedState(onEnterNativeFullscreen)
  val currentExitNativeFullscreen by rememberUpdatedState(onExitNativeFullscreen)

  // When a precomposed pager item (e.g. VerticalPager Reels) scrolls into focus,
  // autoPlayOnStart flips from false -> true, so mount and start the WebView player.
  // When unmountWhenInactive is true, dispose off-screen WebViews immediately so VerticalPager scrolls smoothly.
  LaunchedEffect(autoPlayOnStart, unmountWhenInactive) {
    if (autoPlayOnStart) {
      isPlaying = true
    } else if (unmountWhenInactive) {
      isPlaying = false
      userTappedPlay = false
      isPlayerReady = false
      isPageLoading = true
    }
  }

  val shouldPlayInWebView = (autoPlayOnStart || userTappedPlay) && !isExternallyPaused
  val currentShouldPlay by rememberUpdatedState(shouldPlayInWebView)

  val handlePlayTap: () -> Unit = {
    if (onThumbnailClick != null) {
      onThumbnailClick()
    } else {
      userTappedPlay = true
      isPlaying = true
    }
  }

  Box(
    modifier =
      containerSizeModifier
        .clip(RoundedCornerShape(cornerRadius))
        .background(ClipNestDarkSurface)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    if (!isPlaying) {
      val context = LocalContext.current
      val thumbRequest =
        remember(context, videoId) {
          ImageRequest.Builder(context)
            .data("https://img.youtube.com/vi/$videoId/hqdefault.jpg")
            .allowRgb565(true)
            .crossfade(false)
            .build()
        }
      AsyncImage(
        model = thumbRequest,
        contentDescription = "YouTube video thumbnail",
        modifier = Modifier.fillMaxSize().clickable(onClick = handlePlayTap),
        contentScale = ContentScale.Crop,
      )
      if (!suppressThumbnailOverlay) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(YouTubeThumbOverlayBrush)
              .clickable(onClick = handlePlayTap)
        )
        Surface(
          shape = CircleShape,
          color = ClipNestPrimary.copy(alpha = 0.94f),
          shadowElevation = 6.dp,
          modifier = Modifier.size(60.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = "Play YouTube video",
              tint = Color.White,
              modifier = Modifier.size(34.dp),
            )
          }
        }
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Color.Black.copy(alpha = 0.65f),
          modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "YouTube",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
            )
          }
        }
      }
    } else if (!webViewAvailable || rendererCrashed) {
      val context = LocalContext.current
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(16.dp),
      ) {
        Text(
          text =
            if (rendererCrashed) {
              "Video player paused due to WebView reset"
            } else {
              "Player unavailable on this device"
            },
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          if (rendererCrashed) {
            OutlinedButton(
              onClick = {
                rendererCrashed = false
                webViewAvailable = true
                isPageLoading = true
                isPlayerReady = false
                reloadGeneration++
              }
            ) {
              Text("Reload Player", color = Color.White)
            }
          }
          Button(
            onClick = {
              runCatching {
                context.startActivity(
                  Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId"))
                )
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ClipNestPrimary),
          ) {
            Text("Open on YouTube", color = Color.White)
          }
        }
      }
    } else {
      val context = LocalContext.current
      val lifecycleOwner = LocalLifecycleOwner.current
      val clientOrigin = remember(context) { "https://${context.packageName}" }
      var activeWebView by remember(videoId, reloadGeneration) { mutableStateOf<WebView?>(null) }
      var zoomContainerRef by remember(videoId, reloadGeneration) {
        mutableStateOf<PinchZoomVideoContainer?>(null)
      }

      LaunchedEffect(zoomToggleTrigger) {
        if (zoomToggleTrigger > 0) {
          zoomContainerRef?.toggleFillZoom()
        }
      }

      LaunchedEffect(zoomResetKey, enablePinchZoom) {
        zoomContainerRef?.resetZoom(animate = false)
      }

      LaunchedEffect(shouldPlayInWebView, activeWebView, isPlayerReady, reloadGeneration) {
        val target = activeWebView ?: return@LaunchedEffect
        if (shouldPlayInWebView) {
          runCatching { target.onResume() }
        }
        val wantPlayLiteral = if (shouldPlayInWebView) "true" else "false"
        val cmd = if (shouldPlayInWebView) "playVideo" else "pauseVideo"
        runCatching {
          target.evaluateJavascript(
            "try{window.__clipNestWantPlay=$wantPlayLiteral;if(window.__clipNestSyncPlay){window.__clipNestSyncPlay($wantPlayLiteral);}else{var f=document.getElementById('ytframe');if(f&&f.contentWindow){f.contentWindow.postMessage(JSON.stringify({event:'command',func:'$cmd',args:[]}),'*');}}}catch(e){}",
            null,
          )
        }
      }

      DisposableEffect(activeWebView, lifecycleOwner) {
        val target = activeWebView
        val observer =
          if (target != null) {
            LifecycleEventObserver { _, event ->
              when (event) {
                Lifecycle.Event.ON_RESUME -> {
                  runCatching { target.onResume() }
                  if (currentShouldPlay) {
                    runCatching {
                      target.evaluateJavascript(
                        "try{if(window.__clipNestSyncPlay){window.__clipNestSyncPlay(true);}}catch(e){}",
                        null,
                      )
                    }
                  }
                }
                Lifecycle.Event.ON_PAUSE -> {
                  runCatching { target.onPause() }
                  currentPlayerStateCallback?.invoke(2)
                }
                else -> Unit
              }
            }.also { lifecycleOwner.lifecycle.addObserver(it) }
          } else {
            null
          }
        onDispose {
          if (observer != null) {
            lifecycleOwner.lifecycle.removeObserver(observer)
          }
        }
      }

      key(videoId, reloadGeneration) {
        AndroidView(
          factory = { viewContext ->
            val created =
              runCatching {
                WebView(viewContext).apply {
                  layoutParams =
                    FrameLayout.LayoutParams(
                      ViewGroup.LayoutParams.MATCH_PARENT,
                      ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                  setBackgroundColor(AndroidColor.BLACK)
                  isVerticalScrollBarEnabled = false
                  isHorizontalScrollBarEnabled = false
                  overScrollMode = View.OVER_SCROLL_NEVER

                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                  }

                  val targetWebView = this
                  runCatching {
                    CookieManager.getInstance().apply {
                      setAcceptCookie(true)
                      setAcceptThirdPartyCookies(targetWebView, true)
                    }
                  }

                  webChromeClient =
                    object : WebChromeClient() {
                      override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                        val enterHandler = currentEnterNativeFullscreen
                        if (view != null && callback != null && enterHandler != null) {
                          enterHandler(view, callback)
                        } else {
                          callback?.onCustomViewHidden()
                        }
                      }

                      override fun onHideCustomView() {
                        currentExitNativeFullscreen?.invoke()
                      }
                    }
                  webViewClient =
                    object : WebViewClient() {
                      override fun onPageFinished(view: WebView?, url: String?) {
                        isPageLoading = false
                        currentStatusCallback?.invoke(EmbedPlaybackStatus.Ready)
                        val wantLiteral = if (currentShouldPlay) "true" else "false"
                        runCatching {
                          view?.evaluateJavascript(
                            "try{if(window.__clipNestSyncPlay){window.__clipNestSyncPlay($wantLiteral);}}catch(e){}",
                            null,
                          )
                        }
                      }

                      override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?,
                      ): Boolean {
                        Log.w(
                          YT_PLAYER_TAG,
                          "Handled YouTube WebView renderer termination (didCrash=${
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) detail?.didCrash() else null
                          })",
                        )
                        if (view != null) {
                          safeDestroyPlayerWebView(view)
                        }
                        activeWebView = null
                        isPageLoading = false
                        isPlayerReady = false
                        rendererCrashed = true
                        currentStatusCallback?.invoke(EmbedPlaybackStatus.Error("renderer_reset"))
                        return true
                      }
                    }

                  addJavascriptInterface(
                    object {
                      @JavascriptInterface
                      fun onEvent(event: String, detail: String) {
                        post {
                          when (event) {
                            "error" -> currentStatusCallback?.invoke(EmbedPlaybackStatus.Error(detail))
                            "ready" -> {
                              isPlayerReady = true
                              currentStatusCallback?.invoke(EmbedPlaybackStatus.Ready)
                            }
                            "state" -> {
                              val code = detail.toIntOrNull()
                              if (code != null) {
                                currentPlayerStateCallback?.invoke(code)
                              }
                              if (detail == "1") {
                                currentStatusCallback?.invoke(EmbedPlaybackStatus.Playing)
                              }
                            }
                            "time" -> {
                              val sec = detail.toDoubleOrNull()
                              if (sec != null && sec >= 0.0) {
                                currentVideoTimeCallback?.invoke(sec)
                              }
                            }
                          }
                        }
                      }
                    },
                    "ClipNestPlayer",
                  )

                  settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                  }
                }
              }.getOrNull()

            if (created == null) {
              webViewAvailable = false
              View(viewContext)
            } else {
              activeWebView = created
              val interactiveZoom = enablePinchZoom
              val pinchOutFullscreen = triggerFullscreenOnPinchOut
              val container = PinchZoomVideoContainer(viewContext)
              container.layoutParams =
                ViewGroup.LayoutParams(
                  ViewGroup.LayoutParams.MATCH_PARENT,
                  ViewGroup.LayoutParams.MATCH_PARENT,
                )
              container.setBackgroundColor(AndroidColor.BLACK)
              container.allowInteractiveZoom = interactiveZoom
              container.triggerFullscreenOnPinchOut = pinchOutFullscreen
              container.onZoomStateChanged = { state -> currentZoomStateCallback?.invoke(state) }
              container.onPinchOutTriggered = { currentPinchOutCallback?.invoke() }
              container.onVideoSingleTap = { currentSingleTapCallback?.invoke() }
              container.addView(created)
              zoomContainerRef = container
              container
            }
          },
          update = { view ->
            val container = view as? PinchZoomVideoContainer
            val webView = (container?.getChildAt(0) as? WebView) ?: (view as? WebView) ?: return@AndroidView
            if (container != null) {
              zoomContainerRef = container
              container.allowInteractiveZoom = enablePinchZoom
              container.triggerFullscreenOnPinchOut = triggerFullscreenOnPinchOut
              container.onZoomStateChanged = { state -> currentZoomStateCallback?.invoke(state) }
              container.onPinchOutTriggered = { currentPinchOutCallback?.invoke() }
              container.onVideoSingleTap = { currentSingleTapCallback?.invoke() }
            }
            if (webView.tag != videoId) {
              webView.tag = videoId
              isPageLoading = true
              isPlayerReady = false
              val encodedOrigin = Uri.encode(clientOrigin)
              val initialAutoPlayFlag = if (shouldPlayInWebView) 1 else 0
              val initialWantPlayJs = if (shouldPlayInWebView) "true" else "false"
              val embedUrl =
                "https://www.youtube.com/embed/$videoId?autoplay=$initialAutoPlayFlag&playsinline=1&rel=0&enablejsapi=1&origin=$encodedOrigin&widget_referrer=$encodedOrigin"
              val html =
                """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                  <meta name="referrer" content="strict-origin-when-cross-origin">
                  <style>
                    html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
                    iframe { width: 100%; height: 100%; border: 0; }
                  </style>
                </head>
                <body>
                  <iframe
                    id="ytframe"
                    src="$embedUrl"
                    referrerpolicy="strict-origin-when-cross-origin"
                    allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
                    allowfullscreen>
                  </iframe>
                  <script>
                    window.__clipNestWantPlay = $initialWantPlayJs;
                    var __clipNestReady = false;
                    var __clipNestKickCount = 0;
                    var frame = document.getElementById('ytframe');
                    function bindListening() {
                      if (!frame || !frame.contentWindow) return;
                      try {
                        frame.contentWindow.postMessage(JSON.stringify({event: 'listening', id: 1}), '*');
                      } catch (err) {}
                    }
                    function sendCmd(func) {
                      if (!frame || !frame.contentWindow) return;
                      try {
                        frame.contentWindow.postMessage(JSON.stringify({event: 'command', func: func, args: []}), '*');
                      } catch (err) {}
                    }
                    window.__clipNestSyncPlay = function(wantPlay) {
                      window.__clipNestWantPlay = !!wantPlay;
                      bindListening();
                      sendCmd(wantPlay ? 'playVideo' : 'pauseVideo');
                    };
                    window.addEventListener('message', function(e) {
                      if (typeof e.data === 'string' && e.data.indexOf('{') === 0) {
                        try {
                          var msg = JSON.parse(e.data);
                          if (msg.event === 'onError') {
                            ClipNestPlayer.onEvent('error', String(msg.info || ''));
                          } else if (msg.event === 'onReady') {
                            __clipNestReady = true;
                            ClipNestPlayer.onEvent('ready', '');
                            sendCmd(window.__clipNestWantPlay ? 'playVideo' : 'pauseVideo');
                          } else if (msg.event === 'infoDelivery' && msg.info) {
                            if (!__clipNestReady) {
                              __clipNestReady = true;
                              ClipNestPlayer.onEvent('ready', '');
                            }
                            if (typeof msg.info.playerState === 'number') {
                              var st = msg.info.playerState;
                              ClipNestPlayer.onEvent('state', String(st));
                              if ((st === -1 || st === 5) && window.__clipNestWantPlay && __clipNestKickCount < 3) {
                                __clipNestKickCount++;
                                setTimeout(function() {
                                  if (window.__clipNestWantPlay) sendCmd('playVideo');
                                }, 250);
                              }
                            }
                            if (typeof msg.info.currentTime === 'number') {
                              ClipNestPlayer.onEvent('time', String(msg.info.currentTime));
                            }
                          }
                        } catch (err) {}
                      }
                    });
                    if (frame) {
                      frame.addEventListener('load', function() {
                        bindListening();
                        if (window.__clipNestWantPlay) {
                          sendCmd('playVideo');
                        }
                      });
                    }
                    var __clipNestPoll = setInterval(function() {
                      if (__clipNestReady) {
                        clearInterval(__clipNestPoll);
                        return;
                      }
                      bindListening();
                    }, 400);
                    setTimeout(function() { clearInterval(__clipNestPoll); }, 12000);
                  </script>
                </body>
                </html>
                """.trimIndent()
              runCatching {
                webView.loadDataWithBaseURL(clientOrigin, html, "text/html", "UTF-8", clientOrigin)
              }.onFailure {
                isPageLoading = false
                rendererCrashed = true
              }
            }
          },
          onRelease = { view ->
            val container = view as? PinchZoomVideoContainer
            val webView = (container?.getChildAt(0) as? WebView) ?: (view as? WebView) ?: return@AndroidView
            if (zoomContainerRef === container) {
              zoomContainerRef = null
            }
            if (activeWebView === webView) {
              activeWebView = null
            }
            container?.onVideoSingleTap = null
            safeDestroyPlayerWebView(webView)
            container?.removeAllViews()
          },
          modifier = Modifier.fillMaxSize(),
        )
      }

      if (isPageLoading) {
        CircularProgressIndicator(color = ClipNestPrimary)
      }
    }
  }
}

private fun safeDestroyPlayerWebView(webView: WebView) {
  runCatching {
    webView.stopLoading()
    webView.onPause()
    webView.removeJavascriptInterface("ClipNestPlayer")
    webView.webChromeClient = null
    webView.webViewClient = WebViewClient()
    webView.clearHistory()
    webView.loadUrl("about:blank")
    (webView.parent as? ViewGroup)?.removeView(webView)
    webView.removeAllViews()
    webView.destroy()
  }
}
