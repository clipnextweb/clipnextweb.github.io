package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AdSlotConfig
import com.example.data.AdSlotPlacement
import com.example.data.YourIdMonetizationConfig
import com.example.ui.theme.ClipNestDivider
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestSecondary

private const val AD_WEBVIEW_TAG = "ClipNestAdWebView"

sealed interface AdSlotSource {
  data class Url(val url: String) : AdSlotSource

  data class Html(val html: String, val baseUrl: String? = null) : AdSlotSource
}

@Composable
fun ClipNestAdSlotWebView(
  config: AdSlotConfig,
  modifier: Modifier = Modifier,
  slotHeight: Dp? = null,
  compactMode: Boolean = false,
  overrideAdScript: String? = null,
  hideOnEmptyOrFailure: Boolean = true,
  testTag: String = "ad_slot_${config.resolvedPlacement().slotId}",
  onAdLoadFailed: (() -> Unit)? = null,
  onAdShown: (() -> Unit)? = null,
) {
  val isDarkSlot = config.resolvedPlacement() == AdSlotPlacement.REELS_PLAYER
  val effectiveOverride = overrideAdScript?.trim().orEmpty()
  val hasAnyWebPayload =
    effectiveOverride.isNotBlank() || config.adUrl.isNotBlank() || config.adHtml.isNotBlank()
  val currentOnEmptyFail by rememberUpdatedState(onAdLoadFailed)
  if (hideOnEmptyOrFailure && !hasAnyWebPayload) {
    LaunchedEffect(Unit) {
      currentOnEmptyFail?.invoke()
    }
    return
  }

  val source =
    remember(
      effectiveOverride,
      config.adUrl,
      config.adHtml,
      config.placement,
      config.title,
      config.slotCode,
      compactMode,
      isDarkSlot,
    ) {
      when {
        effectiveOverride.isNotBlank() ->
          AdSlotSource.Html(
            html = wrapResponsiveAdHtml(effectiveOverride, darkTheme = isDarkSlot),
            baseUrl = "https://clipnest.local",
          )
        config.adUrl.isNotBlank() -> AdSlotSource.Url(config.adUrl.trim())
        config.adHtml.isNotBlank() ->
          AdSlotSource.Html(
            html = wrapResponsiveAdHtml(config.adHtml.trim(), darkTheme = isDarkSlot),
            baseUrl = "https://clipnest.local",
          )
        else ->
          AdSlotSource.Html(
            html = buildAdminPlaceholderHtml(config, compactMode),
            baseUrl = "https://clipnest.local",
          )
      }
    }

  AdSlotWebView(
    source = source,
    modifier = modifier,
    slotHeight = slotHeight,
    backgroundColorInt = if (isDarkSlot) AndroidColor.rgb(16, 25, 42) else AndroidColor.WHITE,
    fallbackTitle = config.title.ifBlank { config.resolvedPlacement().displayName },
    hideOnFailure = hideOnEmptyOrFailure,
    testTag = testTag,
    onAdLoadFailed = onAdLoadFailed,
    onAdShown = onAdShown,
  )
}

fun resolveAdminFeedAdHeight(
  overrideAdScript: String?,
  config: AdSlotConfig,
  defaultHeight: Dp = 148.dp,
  maxHeight: Dp = 268.dp,
): Dp {
  val candidate = overrideAdScript?.takeIf { it.isNotBlank() } ?: config.adHtml
  if (candidate.isBlank()) return defaultHeight
  val heightRegex = Regex("""['"]?height['"]?\s*[:=]\s*['"]?(\d{2,3})""", RegexOption.IGNORE_CASE)
  val parsedHeight = heightRegex.find(candidate)?.groupValues?.getOrNull(1)?.toIntOrNull()
  return if (parsedHeight != null) {
    (parsedHeight + 12).dp.coerceIn(defaultHeight, maxHeight)
  } else {
    defaultHeight
  }
}

fun resolveUserAdSlotHeight(
  postAdScript: String,
  compactDefault: Dp,
  maxAllowedHeight: Dp,
): Dp {
  if (postAdScript.isBlank()) return compactDefault
  val heightRegex = Regex("""['"]?height['"]?\s*[:=]\s*['"]?(\d{2,3})""", RegexOption.IGNORE_CASE)
  val parsedHeight = heightRegex.find(postAdScript)?.groupValues?.getOrNull(1)?.toIntOrNull()
  return if (parsedHeight != null) {
    (parsedHeight + 12).dp.coerceIn(compactDefault, maxAllowedHeight)
  } else {
    compactDefault.coerceAtLeast(80.dp).coerceAtMost(maxAllowedHeight)
  }
}

@Composable
fun UserBannerAdSlotWebView(
  monetizationConfig: YourIdMonetizationConfig = YourIdMonetizationConfig(),
  postAdScript: String = "",
  modifier: Modifier = Modifier,
  slotHeight: Dp = 64.dp,
  testTag: String = "user_banner_ad_slot",
  onAdLoadFailed: (() -> Unit)? = null,
  onAdShown: (() -> Unit)? = null,
) {
  val trimmed = postAdScript.trim()
  val currentOnFail by rememberUpdatedState(onAdLoadFailed)
  if (!monetizationConfig.enabled || trimmed.isEmpty()) {
    LaunchedEffect(monetizationConfig.enabled, trimmed) {
      currentOnFail?.invoke()
    }
    return
  }

  val source =
    remember(monetizationConfig.metaTagCode, trimmed) {
      if (
        trimmed.startsWith("http://", ignoreCase = true) ||
          trimmed.startsWith("https://", ignoreCase = true)
      ) {
        AdSlotSource.Url(trimmed)
      } else {
        AdSlotSource.Html(
          html = buildUserSponsoredBannerHtml(monetizationConfig.metaTagCode, trimmed),
          baseUrl = "https://clipnest.local",
        )
      }
    }
  AdSlotWebView(
    source = source,
    modifier = modifier,
    slotHeight = slotHeight,
    backgroundColorInt = AndroidColor.rgb(23, 29, 46),
    fallbackTitle = "Sponsored • Ad Slot",
    hideOnFailure = true,
    testTag = testTag,
    onAdLoadFailed = onAdLoadFailed,
    onAdShown = onAdShown,
  )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AdSlotWebView(
  source: AdSlotSource,
  modifier: Modifier = Modifier,
  slotHeight: Dp? = 60.dp,
  backgroundColorInt: Int = AndroidColor.WHITE,
  fallbackTitle: String = "Sponsored • Ad Slot",
  hideOnFailure: Boolean = false,
  testTag: String = "ad_slot_webview",
  onAdLoadFailed: (() -> Unit)? = null,
  onAdShown: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentOnAdLoadFailed by rememberUpdatedState(onAdLoadFailed)
  val currentOnAdShown by rememberUpdatedState(onAdShown)
  var reloadGeneration by remember(source) { mutableIntStateOf(0) }
  var isLoading by remember(source, reloadGeneration) { mutableStateOf(true) }
  var hasError by remember(source, reloadGeneration) { mutableStateOf(false) }
  var hasReportedAdShown by remember(source, reloadGeneration) { mutableStateOf(false) }
  var webViewAvailable by remember(context, reloadGeneration) { mutableStateOf(true) }
  var activeWebView by remember(reloadGeneration) { mutableStateOf<WebView?>(null) }
  var pausedByClickGuard by remember(testTag, source) {
    mutableStateOf(AdClickGuard.isSlotPaused(context, testTag))
  }

  val containerModifier =
    if (slotHeight != null) {
      modifier.fillMaxWidth().height(slotHeight).testTag(testTag)
    } else {
      modifier.fillMaxSize().testTag(testTag)
    }

  if (pausedByClickGuard) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = ClipNestSecondary,
      border = BorderStroke(1.dp, ClipNestDivider),
      modifier = containerModifier,
    ) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = "Ad paused",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ClipNestPrimary,
          )
          Text(
            text = "Paused briefly to prevent accidental clicks",
            style = MaterialTheme.typography.labelSmall,
            color = ClipNestMuted,
          )
        }
      }
    }
    return
  }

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
    if (hideOnFailure) {
      LaunchedEffect(webViewAvailable, hasError) {
        currentOnAdLoadFailed?.invoke()
      }
      return
    }
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = ClipNestSecondary,
      border = BorderStroke(1.dp, ClipNestDivider),
      modifier =
        containerModifier.clickable {
          hasError = false
          webViewAvailable = true
          isLoading = true
          reloadGeneration++
        },
    ) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Text(
            text = fallbackTitle,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ClipNestPrimary,
          )
          Text(
            text = if (webViewAvailable) "Sponsored slot • Tap to reload" else "WebView unavailable on preview runtime",
            style = MaterialTheme.typography.labelSmall,
            color = ClipNestMuted,
          )
        }
      }
    }
    return
  }

  key(reloadGeneration) {
    Box(
      modifier = containerModifier,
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
                setBackgroundColor(backgroundColorInt)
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
                  javaScriptCanOpenWindowsAutomatically = false
                  setSupportMultipleWindows(false)
                  domStorageEnabled = true
                  loadsImagesAutomatically = true
                  useWideViewPort = true
                  loadWithOverviewMode = true
                  mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                  setSupportZoom(false)
                  builtInZoomControls = false
                  displayZoomControls = false
                }

                // Track drag/scroll gestures to block accidental ad taps during fast scrolling.
                val touchSlop = ViewConfiguration.get(viewContext).scaledTouchSlop
                var downX = 0f
                var downY = 0f
                var wasDragging = false
                setOnTouchListener { _, event ->
                  when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                      downX = event.x
                      downY = event.y
                      wasDragging = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                      if (
                        kotlin.math.abs(event.x - downX) > touchSlop ||
                        kotlin.math.abs(event.y - downY) > touchSlop
                      ) {
                        wasDragging = true
                        AdClickGuard.notifyScrollGesture()
                      }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                      if (wasDragging) {
                        AdClickGuard.notifyScrollGesture()
                      }
                    }
                  }
                  false
                }

                webViewClient =
                  object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                      view: WebView?,
                      request: WebResourceRequest?,
                    ): Boolean {
                      val uri = request?.url ?: return false
                      val scheme = uri.scheme?.lowercase()
                      if (scheme == "http" || scheme == "https") {
                        if (!request.hasGesture()) {
                          // Block forced auto-redirects without a real user tap.
                          return true
                        }
                        if (AdClickGuard.isScrollLocked()) {
                          // User was actively scrolling; ignore accidental swipe tap.
                          return true
                        }
                        if (!AdClickGuard.tryConsumeAdClick(context, testTag)) {
                          pausedByClickGuard = true
                          Toast.makeText(
                            context,
                            "Please wait before opening another ad.",
                            Toast.LENGTH_SHORT,
                          ).show()
                          return true
                        }
                        pausedByClickGuard = true
                        runCatching {
                          val intent =
                            Intent(Intent.ACTION_VIEW, uri).apply {
                              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                          context.startActivity(intent)
                        }
                        return true
                      }
                      return false
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                      isLoading = false
                      val loadedBlank = url.isNullOrBlank() || url == "about:blank"
                      if (!hasError && !loadedBlank && !hasReportedAdShown) {
                        hasReportedAdShown = true
                        currentOnAdShown?.invoke()
                      }
                    }

                    override fun onReceivedError(
                      view: WebView?,
                      request: WebResourceRequest?,
                      error: WebResourceError?,
                    ) {
                      if (request?.isForMainFrame == true) {
                        isLoading = false
                        hasError = true
                        currentOnAdLoadFailed?.invoke()
                      }
                    }

                    override fun onRenderProcessGone(
                      view: WebView?,
                      detail: RenderProcessGoneDetail?,
                    ): Boolean {
                      Log.w(
                        AD_WEBVIEW_TAG,
                        "Handled WebView renderer termination (didCrash=${
                          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) detail?.didCrash() else null
                        })",
                      )
                      if (view != null) {
                        safeDestroyAdWebView(view)
                      }
                      activeWebView = null
                      isLoading = false
                      hasError = true
                      currentOnAdLoadFailed?.invoke()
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
            hasReportedAdShown = false
            runCatching {
              when (source) {
                is AdSlotSource.Url -> webView.loadUrl(source.url)
                is AdSlotSource.Html ->
                  webView.loadDataWithBaseURL(source.baseUrl, source.html, "text/html", "UTF-8", null)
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
          safeDestroyAdWebView(webView)
        },
        modifier = Modifier.fillMaxSize(),
      )

      if (isLoading) {
        CircularProgressIndicator(color = ClipNestPrimary)
      }
    }
  }
}

private fun safeDestroyAdWebView(webView: WebView) {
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

private fun wrapResponsiveAdHtml(
  bodySnippet: String,
  darkTheme: Boolean = false,
): String {
  if (bodySnippet.contains("<html", ignoreCase = true)) {
    return bodySnippet
  }
  val metaRegex = Regex("""<meta\b[^>]*>""", RegexOption.IGNORE_CASE)
  val extractedMetas = metaRegex.findAll(bodySnippet).map { it.value }.distinct().joinToString("\n      ")
  val cleanedBody = metaRegex.replace(bodySnippet, "").trim()
  val bgHex = if (darkTheme) "#10192A" else "#FFFFFF"
  return """
    <!DOCTYPE html>
    <html>
    <head>
      <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
      $extractedMetas
      <style>
        html, body {
          margin: 0;
          padding: 0;
          width: 100%;
          height: 100%;
          display: flex;
          align-items: center;
          justify-content: center;
          background: $bgHex;
          overflow: hidden;
          font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
        }
      </style>
    </head>
    <body>$cleanedBody</body>
    </html>
    """.trimIndent()
}

private fun buildAdminPlaceholderHtml(config: AdSlotConfig, compactMode: Boolean): String {
  val placement = config.resolvedPlacement()
  val title = escapeHtml(config.title.ifBlank { placement.displayName })
  val cadence = escapeHtml(placement.cadenceLabel)
  val code = escapeHtml(config.slotCode.ifBlank { placement.slotCode })
  val sizeHint = escapeHtml(placement.recommendedSize)
  val isFullScreenDark = placement == AdSlotPlacement.REELS_PLAYER

  val bg =
    if (isFullScreenDark) {
      "linear-gradient(145deg, #10192A 0%, #162947 55%, #1877F2 100%)"
    } else if (compactMode) {
      "linear-gradient(155deg, #E7F3FF 0%, #FFFFFF 55%, #F0F2F5 100%)"
    } else {
      "linear-gradient(135deg, #FFFFFF 0%, #E7F3FF 62%, #F0F2F5 100%)"
    }
  val textColor = if (isFullScreenDark) "#FFFFFF" else "#050505"
  val subColor = if (isFullScreenDark) "rgba(255,255,255,0.78)" else "#65676B"
  val borderColor = if (isFullScreenDark) "rgba(255,255,255,0.18)" else "#DCE6F4"
  val badgeBg = if (isFullScreenDark) "rgba(24,119,242,0.9)" else "#1877F2"
  val padding = if (compactMode) "12px 10px" else "16px 18px"
  val titleSize = if (compactMode) "13px" else if (isFullScreenDark) "20px" else "15px"

  return """
    <!DOCTYPE html>
    <html>
    <head>
      <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
      <style>
        * { box-sizing: border-box; }
        html, body {
          margin: 0;
          padding: 0;
          width: 100%;
          height: 100%;
          overflow: hidden;
          font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
        }
        .slot {
          width: 100%;
          height: 100%;
          background: $bg;
          border: 1.5px dashed $borderColor;
          border-radius: ${if (isFullScreenDark) "18px" else "14px"};
          padding: $padding;
          display: flex;
          flex-direction: column;
          justify-content: space-between;
          color: $textColor;
        }
        .top {
          display: flex;
          align-items: center;
          justify-content: space-between;
          gap: 6px;
          flex-wrap: wrap;
        }
        .badge {
          background: $badgeBg;
          color: #FFFFFF;
          font-size: 10px;
          font-weight: 700;
          letter-spacing: 0.4px;
          padding: 3px 8px;
          border-radius: 999px;
          text-transform: uppercase;
        }
        .code {
          font-size: 10px;
          font-weight: 700;
          color: ${if (isFullScreenDark) "#CFE3FF" else "#1877F2"};
          background: ${if (isFullScreenDark) "rgba(255,255,255,0.12)" else "#E7F3FF"};
          padding: 3px 7px;
          border-radius: 6px;
        }
        .mid {
          margin: auto 0;
        }
        .title {
          font-size: $titleSize;
          font-weight: 800;
          line-height: 1.28;
          margin: 0 0 4px 0;
        }
        .cadence {
          font-size: ${if (compactMode) "11px" else "12px"};
          color: $subColor;
          margin: 0;
        }
        .foot {
          display: flex;
          align-items: center;
          justify-content: space-between;
          font-size: 10px;
          color: $subColor;
          border-top: 1px solid $borderColor;
          padding-top: 7px;
        }
      </style>
    </head>
    <body>
      <div class="slot">
        <div class="top">
          <span class="badge">Sponsored • WebView</span>
          <span class="code">$code</span>
        </div>
        <div class="mid">
          <p class="title">$title</p>
          <p class="cadence">$cadence</p>
        </div>
        <div class="foot">
          <span>Sponsored Slot</span>
          <span>${if (compactMode) "WebView Ready" else sizeHint}</span>
        </div>
      </div>
    </body>
    </html>
  """.trimIndent()
}

private fun buildUserSponsoredBannerHtml(
  metaTagCode: String,
  postAdScript: String,
): String {
  val trimmedMeta = metaTagCode.trim()
  val trimmedScript = postAdScript.trim()

  if (trimmedScript.contains("<html", ignoreCase = true)) {
    return trimmedScript
  }
  if (trimmedScript.isEmpty() && trimmedMeta.contains("<html", ignoreCase = true)) {
    return trimmedMeta
  }

  val metaRegex = Regex("""<meta\b[^>]*>""", RegexOption.IGNORE_CASE)
  val headMetaTags =
    (metaRegex.findAll(trimmedMeta).map { it.value } +
        metaRegex.findAll(trimmedScript).map { it.value })
      .distinct()
      .joinToString("\n    ")

  val scriptBody = metaRegex.replace(trimmedScript, "").trim()
  val metaBodyFallback = metaRegex.replace(trimmedMeta, "").trim()
  val activeAdBody = scriptBody.ifBlank { metaBodyFallback }

  val isHtmlOrTag = activeAdBody.contains("<")
  val isBareJs =
    !isHtmlOrTag &&
      (activeAdBody.contains("atOptions", ignoreCase = true) ||
        activeAdBody.contains("document.", ignoreCase = true) ||
        activeAdBody.contains("window.", ignoreCase = true))

  val zoneMetaTag =
    if (!isHtmlOrTag && !isBareJs && activeAdBody.isNotBlank()) {
      """<meta name="ad-zone-id" content="${escapeHtml(activeAdBody)}">"""
    } else {
      ""
    }
  val combinedHeadMeta =
    listOf(headMetaTags, zoneMetaTag).filter { it.isNotBlank() }.joinToString("\n    ")

  val bodyContent =
    when {
      isHtmlOrTag -> """<div class="ad-wrap">$activeAdBody</div>"""
      isBareJs -> """<div class="ad-wrap"><script>$activeAdBody</script></div>"""
      activeAdBody.isNotBlank() -> {
        val safeZone = escapeHtml(activeAdBody)
        """
        <div class="banner">
          <div class="left">
            <div class="logo">Z</div>
            <div class="copy">
              <p class="title">Sponsored Banner • Zone $safeZone</p>
              <p class="sub">Creator Ad Zone Active</p>
            </div>
          </div>
          <div class="cta">Ad Zone</div>
        </div>
        """.trimIndent()
      }
      else -> ""
    }

  return """
  <!DOCTYPE html>
  <html>
  <head>
    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
    $combinedHeadMeta
    <style>
      * { box-sizing: border-box; }
      html, body {
        margin: 0;
        padding: 0;
        width: 100%;
        height: 100%;
        background: #171D2E;
        overflow: hidden;
        font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
      }
      .ad-wrap {
        width: 100%;
        height: 100%;
        display: flex;
        align-items: center;
        justify-content: center;
        overflow: hidden;
      }
      .banner {
        width: 100%;
        height: 100%;
        padding: 10px 12px;
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 10px;
        background: linear-gradient(90deg, #161C2C 0%, #1F2940 100%);
      }
      .left {
        display: flex;
        align-items: center;
        gap: 10px;
        min-width: 0;
        flex: 1;
      }
      .logo {
        width: 34px;
        height: 34px;
        border-radius: 9px;
        background: #27B567;
        color: #FFFFFF;
        font-size: 16px;
        font-weight: 800;
        display: flex;
        align-items: center;
        justify-content: center;
        flex-shrink: 0;
      }
      .copy {
        min-width: 0;
      }
      .title {
        color: #FFFFFF;
        font-size: 12.5px;
        font-weight: 700;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
        margin: 0 0 2px 0;
      }
      .sub {
        color: rgba(255,255,255,0.72);
        font-size: 11px;
        margin: 0;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
      }
      .cta {
        background: #FFFFFF;
        color: #050505;
        font-size: 12px;
        font-weight: 700;
        padding: 8px 14px;
        border-radius: 999px;
        white-space: nowrap;
        text-decoration: none;
        flex-shrink: 0;
      }
    </style>
  </head>
  <body>
    $bodyContent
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
