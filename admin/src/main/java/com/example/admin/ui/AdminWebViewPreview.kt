package com.example.admin.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.admin.data.AdSlotPlacement
import com.example.admin.data.AdminAdSlotConfig

private const val ADMIN_WEBVIEW_TAG = "ClipNestAdminWebView"

private sealed interface AdminPreviewSource {
  data class Url(val url: String) : AdminPreviewSource

  data class Html(val html: String) : AdminPreviewSource
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AdminAdSlotPreviewWebView(
  config: AdminAdSlotConfig,
  slotHeight: Dp = 132.dp,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val source =
    remember(config.adUrl, config.adHtml, config.title, config.slotCode, config.placement) {
      when {
        config.adUrl.isNotBlank() -> AdminPreviewSource.Url(config.adUrl.trim())
        config.adHtml.isNotBlank() ->
          AdminPreviewSource.Html(wrapHtmlSnippet(config.adHtml.trim()))
        else -> AdminPreviewSource.Html(buildPlaceholderHtml(config))
      }
    }

  var reloadGeneration by remember(source) { mutableIntStateOf(0) }
  var isLoading by remember(source, reloadGeneration) { mutableStateOf(true) }
  var hasError by remember(source, reloadGeneration) { mutableStateOf(false) }
  var webViewAvailable by remember(context, reloadGeneration) { mutableStateOf(true) }
  var activeWebView by remember(reloadGeneration) { mutableStateOf<WebView?>(null) }

  DisposableEffect(activeWebView, lifecycleOwner) {
    val target = activeWebView
    val observer =
      if (target != null) {
        LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_RESUME -> runCatching { target.onResume() }
            Lifecycle.Event.ON_PAUSE -> runCatching { target.onPause() }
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

  if (!webViewAvailable || hasError) {
    Box(
      modifier =
        modifier
          .fillMaxWidth()
          .height(slotHeight)
          .clickable {
            hasError = false
            webViewAvailable = true
            isLoading = true
            reloadGeneration++
          }
          .padding(12.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = config.title,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = Color(0xFF1877F2),
        )
        Text(
          text = if (webViewAvailable) "Preview paused • Tap to reload" else "WebView unavailable",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFF65676B),
        )
      }
    }
    return
  }

  key(reloadGeneration) {
    Box(
      modifier = modifier.fillMaxWidth().height(slotHeight),
      contentAlignment = Alignment.Center,
    ) {
      AndroidView(
        factory = { viewContext ->
          val created =
            runCatching {
              WebView(viewContext).apply {
                val targetWebView = this
                layoutParams =
                  ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                  )
                setBackgroundColor(AndroidColor.WHITE)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                  setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
                }

                runCatching {
                  CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(targetWebView, true)
                  }
                }

                settings.apply {
                  javaScriptEnabled = true
                  domStorageEnabled = true
                  loadsImagesAutomatically = true
                  useWideViewPort = true
                  loadWithOverviewMode = true
                  mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                  setSupportZoom(false)
                  builtInZoomControls = false
                  displayZoomControls = false
                }

                webViewClient =
                  object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                      view: WebView?,
                      request: WebResourceRequest?,
                    ): Boolean {
                      val uri = request?.url ?: return false
                      val scheme = uri.scheme?.lowercase()
                      if (request.hasGesture() && (scheme == "http" || scheme == "https")) {
                        runCatching {
                          context.startActivity(
                            Intent(Intent.ACTION_VIEW, uri).apply {
                              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                          )
                        }
                        return true
                      }
                      return false
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                      isLoading = false
                    }

                    override fun onReceivedError(
                      view: WebView?,
                      request: WebResourceRequest?,
                      error: WebResourceError?,
                    ) {
                      if (request?.isForMainFrame == true) {
                        isLoading = false
                        hasError = true
                      }
                    }

                    override fun onRenderProcessGone(
                      view: WebView?,
                      detail: RenderProcessGoneDetail?,
                    ): Boolean {
                      Log.w(
                        ADMIN_WEBVIEW_TAG,
                        "Handled Admin WebView renderer termination (didCrash=${
                          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) detail?.didCrash() else null
                        })",
                      )
                      if (view != null) {
                        safeDestroyAdminWebView(view)
                      }
                      activeWebView = null
                      isLoading = false
                      hasError = true
                      return true
                    }
                  }
              }
            }.getOrNull()

          if (created == null) {
            webViewAvailable = false
            View(viewContext)
          } else {
            activeWebView = created
            created
          }
        },
        update = { view ->
          val webView = view as? WebView ?: return@AndroidView
          if (webView.tag != source) {
            webView.tag = source
            isLoading = true
            hasError = false
            runCatching {
              when (source) {
                is AdminPreviewSource.Url -> webView.loadUrl(source.url)
                is AdminPreviewSource.Html ->
                  webView.loadDataWithBaseURL(
                    "https://clipnest.local",
                    source.html,
                    "text/html",
                    "UTF-8",
                    null,
                  )
              }
            }.onFailure {
              isLoading = false
              hasError = true
            }
          }
        },
        onRelease = { view ->
          val webView = view as? WebView ?: return@AndroidView
          if (activeWebView === webView) {
            activeWebView = null
          }
          safeDestroyAdminWebView(webView)
        },
        modifier = Modifier.fillMaxSize(),
      )

      if (isLoading) {
        CircularProgressIndicator(color = Color(0xFF1877F2))
      }
    }
  }
}

private fun safeDestroyAdminWebView(webView: WebView) {
  runCatching {
    webView.stopLoading()
    webView.onPause()
    webView.webViewClient = WebViewClient()
    webView.clearHistory()
    webView.loadUrl("about:blank")
    (webView.parent as? ViewGroup)?.removeView(webView)
    webView.removeAllViews()
    webView.destroy()
  }
}

private fun wrapHtmlSnippet(bodySnippet: String): String =
  if (bodySnippet.contains("<html", ignoreCase = true)) {
    bodySnippet
  } else {
    """
    <!DOCTYPE html>
    <html>
    <head>
      <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
      <style>
        html, body {
          margin: 0; padding: 0; width: 100%; height: 100%;
          display: flex; align-items: center; justify-content: center;
          background: #FFFFFF; overflow: hidden;
          font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
        }
      </style>
    </head>
    <body>$bodySnippet</body>
    </html>
    """.trimIndent()
  }

private fun buildPlaceholderHtml(config: AdminAdSlotConfig): String {
  val placement = config.placement
  val isDark = placement == AdSlotPlacement.REELS_PLAYER
  val bg =
    if (isDark) "linear-gradient(145deg, #10192A 0%, #162947 55%, #1877F2 100%)"
    else "linear-gradient(135deg, #FFFFFF 0%, #E7F3FF 62%, #F0F2F5 100%)"
  val textColor = if (isDark) "#FFFFFF" else "#050505"
  val subColor = if (isDark) "rgba(255,255,255,0.78)" else "#65676B"
  val borderColor = if (isDark) "rgba(255,255,255,0.22)" else "#DCE6F4"

  return """
  <!DOCTYPE html>
  <html>
  <head>
    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
    <style>
      * { box-sizing: border-box; }
      html, body { margin: 0; padding: 0; width: 100%; height: 100%; overflow: hidden; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; }
      .slot {
        width: 100%; height: 100%; background: $bg;
        border: 1.5px dashed $borderColor; border-radius: 14px;
        padding: 12px 14px; display: flex; flex-direction: column; justify-content: space-between;
        color: $textColor;
      }
      .top { display: flex; align-items: center; justify-content: space-between; gap: 6px; }
      .badge { background: #1877F2; color: #FFF; font-size: 10px; font-weight: 700; padding: 3px 8px; border-radius: 999px; }
      .code { font-size: 10px; font-weight: 700; color: ${if (isDark) "#CFE3FF" else "#1877F2"}; }
      .title { font-size: 14px; font-weight: 800; margin: 4px 0 2px 0; }
      .sub { font-size: 11px; color: $subColor; margin: 0; }
    </style>
  </head>
  <body>
    <div class="slot">
      <div class="top">
        <span class="badge">WebView Preview</span>
        <span class="code">${escapeHtml(config.slotCode)}</span>
      </div>
      <div>
        <p class="title">${escapeHtml(config.title)}</p>
        <p class="sub">${escapeHtml(placement.cadenceLabel)} • ${escapeHtml(placement.recommendedSize)}</p>
      </div>
    </div>
  </body>
  </html>
  """.trimIndent()
}

private fun escapeHtml(raw: String): String =
  raw
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
