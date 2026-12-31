package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.ClipNestPrimary
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.nativead.AdChoicesView
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val ADMOB_LOG_TAG = "ClipNestAdMob"
private const val SDK_INIT_TIMEOUT_MS = 2500L

object AdMobSdkController {
  private val initializedFlow = MutableStateFlow(false)
  private val initStarted = AtomicBoolean(false)

  fun isInitialized(): Boolean = initializedFlow.value

  fun startInitialization(context: Context) {
    if (initializedFlow.value) return
    if (initStarted.compareAndSet(false, true)) {
      val appCtx = context.applicationContext
      runCatching {
        MobileAds.initialize(appCtx) {
          initializedFlow.value = true
        }
      }.onFailure { err ->
        Log.w(ADMOB_LOG_TAG, "MobileAds.initialize failed: ${err.message}")
        initializedFlow.value = true
      }
    }
  }

  suspend fun ensureInitialized(context: Context) {
    if (initializedFlow.value) return
    withContext(Dispatchers.IO) {
      startInitialization(context)
    }
    withTimeoutOrNull(SDK_INIT_TIMEOUT_MS) {
      initializedFlow.first { it }
    }
    initializedFlow.value = true
  }
}

private enum class NativeAdLayoutMode {
  HORIZONTAL_STRIP,
  VERTICAL_COMPACT_CARD,
  FULL_CARD,
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

private fun isFormatMismatchError(adError: LoadAdError): Boolean {
  val msg = adError.message
  return adError.code == AdRequest.ERROR_CODE_INVALID_REQUEST ||
    msg.contains("format", ignoreCase = true) ||
    msg.contains("banner", ignoreCase = true) ||
    msg.contains("does not match", ignoreCase = true) ||
    msg.contains("doesn't match", ignoreCase = true)
}

@Composable
fun AdMobNativeAdCard(
  adUnitId: String,
  modifier: Modifier = Modifier,
  slotHeight: Dp? = null,
  compactMode: Boolean = false,
  darkTheme: Boolean = false,
  showMedia: Boolean = !compactMode,
  testTag: String = "admob_native_ad_view",
  onAdShown: (() -> Unit)? = null,
  onAdFailed: (() -> Unit)? = null,
) {
  val cleanUnitId = adUnitId.trim()
  val currentOnAdShown by rememberUpdatedState(onAdShown)
  val currentOnAdFailed by rememberUpdatedState(onAdFailed)

  if (cleanUnitId.isEmpty()) {
    LaunchedEffect(Unit) {
      currentOnAdFailed?.invoke()
    }
    return
  }

  val context = LocalContext.current
  val adContext = remember(context) { context.findActivity() ?: context }

  if (remember(cleanUnitId, testTag) { AdClickGuard.isSlotPaused(adContext, testTag) }) {
    LaunchedEffect(cleanUnitId, testTag) {
      currentOnAdFailed?.invoke()
    }
    return
  }

  var sdkReady by remember { mutableStateOf(AdMobSdkController.isInitialized()) }
  LaunchedEffect(adContext) {
    if (!sdkReady) {
      AdMobSdkController.ensureInitialized(adContext.applicationContext)
      sdkReady = true
    }
  }

  val containerModifier =
    if (slotHeight != null) {
      modifier.fillMaxWidth().height(slotHeight).testTag(testTag)
    } else {
      modifier.fillMaxSize().testTag(testTag)
    }

  BoxWithConstraints(modifier = containerModifier, contentAlignment = Alignment.Center) {
    val availableWidth = maxWidth
    val availableHeight = maxHeight
    val allowBannerFallback = availableWidth >= 280.dp

    val layoutMode =
      remember(compactMode, slotHeight, availableHeight) {
        when {
          !compactMode -> NativeAdLayoutMode.FULL_CARD
          slotHeight != null && slotHeight < 120.dp -> NativeAdLayoutMode.HORIZONTAL_STRIP
          availableHeight != Dp.Infinity && availableHeight < 120.dp -> NativeAdLayoutMode.HORIZONTAL_STRIP
          else -> NativeAdLayoutMode.VERTICAL_COMPACT_CARD
        }
      }

    var loadedNativeAd by remember(cleanUnitId) { mutableStateOf<NativeAd?>(null) }
    var isLoading by remember(cleanUnitId) { mutableStateOf(true) }
    var hasFailed by remember(cleanUnitId) { mutableStateOf(false) }
    var fallbackToBanner by remember(cleanUnitId) { mutableStateOf(false) }

    DisposableEffect(cleanUnitId, sdkReady, allowBannerFallback) {
      if (!sdkReady) {
        return@DisposableEffect onDispose {}
      }
      var active = true
      var adRef: NativeAd? = null
      var shownNotified = false
      isLoading = true
      hasFailed = false
      fallbackToBanner = false

      val result = runCatching {
        val loader =
          AdLoader.Builder(adContext, cleanUnitId)
            .forNativeAd { nativeAd ->
              if (!active) {
                runCatching { nativeAd.destroy() }
                return@forNativeAd
              }
              adRef?.let { oldAd -> runCatching { oldAd.destroy() } }
              adRef = nativeAd
              loadedNativeAd = nativeAd
              isLoading = false
              hasFailed = false
              Log.i(ADMOB_LOG_TAG, "NativeAd loaded unit=$cleanUnitId headline=${nativeAd.headline}")
              if (!shownNotified) {
                shownNotified = true
                currentOnAdShown?.invoke()
              }
            }
            .withAdListener(
              object : AdListener() {
                override fun onAdLoaded() {
                  if (active) {
                    isLoading = false
                    if (!shownNotified) {
                      shownNotified = true
                      currentOnAdShown?.invoke()
                    }
                  }
                }

                override fun onAdImpression() {
                  if (active && !shownNotified) {
                    shownNotified = true
                    currentOnAdShown?.invoke()
                  }
                }

                override fun onAdClicked() {
                  AdClickGuard.recordClick(adContext, testTag)
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                  if (!active) return
                  Log.w(
                    ADMOB_LOG_TAG,
                    "NativeAd failed unit=$cleanUnitId code=${adError.code} domain=${adError.domain} msg=${adError.message}",
                  )
                  if (allowBannerFallback && isFormatMismatchError(adError)) {
                    Log.i(ADMOB_LOG_TAG, "Falling back to Banner AdView for unit=$cleanUnitId")
                    fallbackToBanner = true
                    isLoading = false
                    hasFailed = false
                  } else {
                    isLoading = false
                    hasFailed = true
                    currentOnAdFailed?.invoke()
                  }
                }
              }
            )
            .withNativeAdOptions(
              NativeAdOptions.Builder()
                .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                .build()
            )
            .build()

        loader.loadAd(AdRequest.Builder().build())
      }

      if (result.isFailure) {
        Log.w(ADMOB_LOG_TAG, "NativeAd loader exception unit=$cleanUnitId: ${result.exceptionOrNull()?.message}")
        isLoading = false
        hasFailed = true
        currentOnAdFailed?.invoke()
      }

      onDispose {
        active = false
        adRef?.let { ad -> runCatching { ad.destroy() } }
        if (loadedNativeAd === adRef) {
          loadedNativeAd = null
        }
      }
    }

    if (hasFailed) return@BoxWithConstraints

    if (fallbackToBanner) {
      val useMediumRectangle =
        availableWidth >= 300.dp &&
          (slotHeight == null || slotHeight >= 250.dp) &&
          (availableHeight == Dp.Infinity || availableHeight >= 250.dp)
      val bannerWidthDp = availableWidth.value.toInt().coerceAtLeast(300)
      AdMobBannerFallbackView(
        adContext = adContext,
        adUnitId = cleanUnitId,
        slotKey = testTag,
        bannerWidthDp = bannerWidthDp,
        useMediumRectangle = useMediumRectangle,
        onAdShown = { currentOnAdShown?.invoke() },
        onAdFailed = {
          hasFailed = true
          currentOnAdFailed?.invoke()
        },
        modifier = Modifier.fillMaxSize(),
      )
      return@BoxWithConstraints
    }

    val activeAd = loadedNativeAd
    if (activeAd != null) {
      val enableMedia = showMedia && layoutMode == NativeAdLayoutMode.FULL_CARD
      AndroidView(
        factory = { viewContext ->
          createNativeAdViewHierarchy(
            context = viewContext,
            layoutMode = layoutMode,
            darkTheme = darkTheme,
            showMedia = enableMedia,
          )
        },
        update = { holder ->
          bindNativeAdToView(
            nativeAdView = holder,
            nativeAd = activeAd,
            layoutMode = layoutMode,
            showMedia = enableMedia,
          )
        },
        onRelease = { view ->
          (view.tag as? NativeAdViewRefs)?.boundAd = null
          runCatching { (view as? NativeAdView)?.destroy() }
        },
        modifier = Modifier.fillMaxSize(),
      )
    }

    if (isLoading) {
      CircularProgressIndicator(
        color = ClipNestPrimary,
        strokeWidth = 2.dp,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@Composable
private fun AdMobBannerFallbackView(
  adContext: Context,
  adUnitId: String,
  slotKey: String,
  bannerWidthDp: Int,
  useMediumRectangle: Boolean,
  onAdShown: () -> Unit,
  onAdFailed: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val currentOnAdShown by rememberUpdatedState(onAdShown)
  val currentOnAdFailed by rememberUpdatedState(onAdFailed)
  var isBannerLoading by remember(adUnitId) { mutableStateOf(true) }

  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    AndroidView(
      factory = { _ ->
        var shownNotified = false
        val adSize =
          if (useMediumRectangle) {
            AdSize.MEDIUM_RECTANGLE
          } else {
            AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(adContext, bannerWidthDp)
          }
        AdView(adContext).apply {
          this.adUnitId = adUnitId
          setAdSize(adSize)
          layoutParams =
            FrameLayout.LayoutParams(
              ViewGroup.LayoutParams.WRAP_CONTENT,
              ViewGroup.LayoutParams.WRAP_CONTENT,
              Gravity.CENTER,
            )
          adListener =
            object : AdListener() {
              override fun onAdLoaded() {
                isBannerLoading = false
                Log.i(ADMOB_LOG_TAG, "Banner AdView loaded unit=$adUnitId")
                if (!shownNotified) {
                  shownNotified = true
                  currentOnAdShown()
                }
              }

              override fun onAdImpression() {
                if (!shownNotified) {
                  shownNotified = true
                  currentOnAdShown()
                }
              }

              override fun onAdClicked() {
                AdClickGuard.recordClick(adContext, slotKey)
              }

              override fun onAdFailedToLoad(adError: LoadAdError) {
                isBannerLoading = false
                Log.w(
                  ADMOB_LOG_TAG,
                  "Banner AdView failed unit=$adUnitId code=${adError.code} domain=${adError.domain} msg=${adError.message}",
                )
                currentOnAdFailed()
              }
            }
          loadAd(AdRequest.Builder().build())
        }
      },
      onRelease = { adView ->
        runCatching { adView.destroy() }
      },
      modifier = Modifier.fillMaxSize(),
    )

    if (isBannerLoading) {
      CircularProgressIndicator(
        color = ClipNestPrimary,
        strokeWidth = 2.dp,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

private class NativeAdViewRefs(
  val iconView: ImageView,
  val headlineView: TextView,
  val bodyView: TextView,
  val mediaView: MediaView?,
  val ctaView: Button,
  val adChoicesView: AdChoicesView,
  var boundAd: NativeAd? = null,
)

private fun dpToPx(context: Context, dp: Float): Int =
  TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP,
    dp,
    context.resources.displayMetrics,
  ).toInt()

private fun createAdBadge(context: Context, badgeBgColor: Int): TextView =
  TextView(context).apply {
    text = "Ad"
    textSize = 9.5f
    setTextColor(AndroidColor.WHITE)
    setTypeface(null, Typeface.BOLD)
    val bPadH = dpToPx(context, 5f)
    val bPadV = dpToPx(context, 1.5f)
    setPadding(bPadH, bPadV, bPadH, bPadV)
    background =
      GradientDrawable().apply {
        setColor(badgeBgColor)
        cornerRadius = dpToPx(context, 4f).toFloat()
      }
    layoutParams =
      LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
      ).apply {
        marginEnd = dpToPx(context, 6f)
      }
  }

private fun createCtaButton(
  context: Context,
  badgeBgColor: Int,
  compact: Boolean,
  fullWidth: Boolean,
): Button =
  Button(context).apply {
    isAllCaps = false
    textSize = if (compact) 11f else 12f
    setTextColor(AndroidColor.WHITE)
    setTypeface(null, Typeface.BOLD)
    maxLines = 1
    ellipsize = TextUtils.TruncateAt.END
    val hPad = dpToPx(context, if (compact) 10f else 14f)
    val vPad = dpToPx(context, 4f)
    setPadding(hPad, vPad, hPad, vPad)
    minHeight = dpToPx(context, if (compact) 34f else 38f)
    minimumHeight = dpToPx(context, if (compact) 34f else 38f)
    background =
      GradientDrawable().apply {
        setColor(badgeBgColor)
        cornerRadius = dpToPx(context, 999f).toFloat()
      }
    layoutParams =
      if (fullWidth) {
        LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          dpToPx(context, if (compact) 34f else 38f),
        ).apply {
          topMargin = dpToPx(context, 6f)
        }
      } else {
        maxWidth = dpToPx(context, 112f)
        LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.WRAP_CONTENT,
          ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
          marginStart = dpToPx(context, 8f)
        }
      }
  }

private fun createNativeAdViewHierarchy(
  context: Context,
  layoutMode: NativeAdLayoutMode,
  darkTheme: Boolean,
  showMedia: Boolean,
): NativeAdView {
  val bgColor = if (darkTheme) AndroidColor.rgb(22, 29, 46) else AndroidColor.WHITE
  val titleColor = if (darkTheme) AndroidColor.WHITE else AndroidColor.rgb(17, 24, 39)
  val subColor =
    if (darkTheme) AndroidColor.argb(205, 226, 232, 240) else AndroidColor.rgb(100, 116, 139)
  val badgeBgColor = AndroidColor.rgb(24, 119, 242)

  val nativeAdView =
    NativeAdView(context).apply {
      layoutParams =
        FrameLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )
      setBackgroundColor(bgColor)
    }

  val padPx =
    dpToPx(
      context,
      when (layoutMode) {
        NativeAdLayoutMode.HORIZONTAL_STRIP -> 8f
        NativeAdLayoutMode.VERTICAL_COMPACT_CARD -> 10f
        NativeAdLayoutMode.FULL_CARD -> 12f
      },
    )

  val root =
    LinearLayout(context).apply {
      orientation = LinearLayout.VERTICAL
      layoutParams =
        FrameLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )
      setPadding(padPx, padPx, padPx, padPx)
      gravity = Gravity.CENTER_VERTICAL
    }

  val adBadge = createAdBadge(context, badgeBgColor)
  val adChoicesView =
    AdChoicesView(context).apply {
      layoutParams =
        LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.WRAP_CONTENT,
          ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
          marginStart = dpToPx(context, 4f)
        }
    }

  lateinit var iconView: ImageView
  lateinit var headlineView: TextView
  lateinit var bodyView: TextView
  var mediaView: MediaView? = null
  lateinit var ctaView: Button

  when (layoutMode) {
    NativeAdLayoutMode.VERTICAL_COMPACT_CARD -> {
      val topRow =
        LinearLayout(context).apply {
          orientation = LinearLayout.HORIZONTAL
          gravity = Gravity.CENTER_VERTICAL
          layoutParams =
            LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }

      val iconSize = dpToPx(context, 28f)
      iconView =
        ImageView(context).apply {
          scaleType = ImageView.ScaleType.CENTER_CROP
          layoutParams =
            LinearLayout.LayoutParams(iconSize, iconSize).apply {
              marginEnd = dpToPx(context, 6f)
            }
        }

      val topSpacer = View(context).apply { layoutParams = LinearLayout.LayoutParams(0, 0, 1f) }
      topRow.addView(iconView)
      topRow.addView(adBadge)
      topRow.addView(topSpacer)
      topRow.addView(adChoicesView)

      headlineView =
        TextView(context).apply {
          setTextColor(titleColor)
          textSize = 13f
          setTypeface(null, Typeface.BOLD)
          maxLines = 2
          ellipsize = TextUtils.TruncateAt.END
          layoutParams =
            LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
              topMargin = dpToPx(context, 6f)
            }
        }

      bodyView =
        TextView(context).apply {
          setTextColor(subColor)
          textSize = 11f
          maxLines = 3
          ellipsize = TextUtils.TruncateAt.END
          layoutParams =
            LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              0,
              1f,
            ).apply {
              topMargin = dpToPx(context, 4f)
            }
        }

      ctaView = createCtaButton(context, badgeBgColor, compact = true, fullWidth = true)

      root.addView(topRow)
      root.addView(headlineView)
      root.addView(bodyView)
      root.addView(ctaView)
    }

    NativeAdLayoutMode.HORIZONTAL_STRIP -> {
      val headerRow =
        LinearLayout(context).apply {
          orientation = LinearLayout.HORIZONTAL
          gravity = Gravity.CENTER_VERTICAL
          layoutParams =
            LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }

      val iconSize = dpToPx(context, 34f)
      iconView =
        ImageView(context).apply {
          scaleType = ImageView.ScaleType.CENTER_CROP
          layoutParams =
            LinearLayout.LayoutParams(iconSize, iconSize).apply {
              marginEnd = dpToPx(context, 8f)
            }
        }

      val textCol =
        LinearLayout(context).apply {
          orientation = LinearLayout.VERTICAL
          layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

      val badgeAndTitleRow =
        LinearLayout(context).apply {
          orientation = LinearLayout.HORIZONTAL
          gravity = Gravity.CENTER_VERTICAL
        }

      headlineView =
        TextView(context).apply {
          setTextColor(titleColor)
          textSize = 12.5f
          setTypeface(null, Typeface.BOLD)
          maxLines = 1
          ellipsize = TextUtils.TruncateAt.END
          layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

      badgeAndTitleRow.addView(adBadge)
      badgeAndTitleRow.addView(headlineView)
      badgeAndTitleRow.addView(adChoicesView)

      bodyView =
        TextView(context).apply {
          setTextColor(subColor)
          textSize = 10.5f
          maxLines = 1
          ellipsize = TextUtils.TruncateAt.END
          layoutParams =
            LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
              topMargin = dpToPx(context, 2f)
            }
        }

      textCol.addView(badgeAndTitleRow)
      textCol.addView(bodyView)

      ctaView = createCtaButton(context, badgeBgColor, compact = true, fullWidth = false)

      headerRow.addView(iconView)
      headerRow.addView(textCol)
      headerRow.addView(ctaView)
      root.addView(headerRow)
    }

    NativeAdLayoutMode.FULL_CARD -> {
      val headerRow =
        LinearLayout(context).apply {
          orientation = LinearLayout.HORIZONTAL
          gravity = Gravity.CENTER_VERTICAL
          layoutParams =
            LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }

      val iconSize = dpToPx(context, 40f)
      iconView =
        ImageView(context).apply {
          scaleType = ImageView.ScaleType.CENTER_CROP
          layoutParams =
            LinearLayout.LayoutParams(iconSize, iconSize).apply {
              marginEnd = dpToPx(context, 8f)
            }
        }

      val textCol =
        LinearLayout(context).apply {
          orientation = LinearLayout.VERTICAL
          layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

      val badgeAndTitleRow =
        LinearLayout(context).apply {
          orientation = LinearLayout.HORIZONTAL
          gravity = Gravity.CENTER_VERTICAL
        }

      headlineView =
        TextView(context).apply {
          setTextColor(titleColor)
          textSize = 14f
          setTypeface(null, Typeface.BOLD)
          maxLines = 1
          ellipsize = TextUtils.TruncateAt.END
          layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

      badgeAndTitleRow.addView(adBadge)
      badgeAndTitleRow.addView(headlineView)
      badgeAndTitleRow.addView(adChoicesView)

      bodyView =
        TextView(context).apply {
          setTextColor(subColor)
          textSize = 12f
          maxLines = 2
          ellipsize = TextUtils.TruncateAt.END
          layoutParams =
            LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
              topMargin = dpToPx(context, 2f)
            }
        }

      textCol.addView(badgeAndTitleRow)
      textCol.addView(bodyView)

      headerRow.addView(iconView)
      headerRow.addView(textCol)
      root.addView(headerRow)

      if (showMedia) {
        val media =
          MediaView(context).apply {
            minimumHeight = dpToPx(context, 120f)
            layoutParams =
              LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
              ).apply {
                topMargin = dpToPx(context, 8f)
                bottomMargin = dpToPx(context, 6f)
              }
          }
        mediaView = media
        root.addView(media)
      }

      ctaView = createCtaButton(context, badgeBgColor, compact = false, fullWidth = true)
      root.addView(ctaView)
    }
  }

  nativeAdView.addView(root)
  nativeAdView.iconView = iconView
  nativeAdView.headlineView = headlineView
  nativeAdView.bodyView = bodyView
  nativeAdView.callToActionView = ctaView
  nativeAdView.adChoicesView = adChoicesView
  if (mediaView != null) {
    nativeAdView.mediaView = mediaView
  }
  nativeAdView.tag =
    NativeAdViewRefs(
      iconView = iconView,
      headlineView = headlineView,
      bodyView = bodyView,
      mediaView = mediaView,
      ctaView = ctaView,
      adChoicesView = adChoicesView,
    )
  return nativeAdView
}

private fun bindNativeAdToView(
  nativeAdView: NativeAdView,
  nativeAd: NativeAd,
  layoutMode: NativeAdLayoutMode,
  showMedia: Boolean,
) {
  val refs = nativeAdView.tag as? NativeAdViewRefs ?: return
  if (refs.boundAd === nativeAd) return
  refs.boundAd = nativeAd

  refs.headlineView.text = nativeAd.headline.orEmpty()

  val body = nativeAd.body
  if (body.isNullOrBlank()) {
    refs.bodyView.visibility = View.GONE
  } else {
    refs.bodyView.visibility = View.VISIBLE
    refs.bodyView.text = body
  }

  val icon = nativeAd.icon
  if (icon?.drawable != null) {
    refs.iconView.visibility = View.VISIBLE
    refs.iconView.setImageDrawable(icon.drawable)
  } else {
    refs.iconView.visibility = View.GONE
  }

  val cta = nativeAd.callToAction
  if (cta.isNullOrBlank()) {
    refs.ctaView.visibility = View.GONE
  } else {
    refs.ctaView.visibility = View.VISIBLE
    refs.ctaView.text = cta
  }

  val mediaView = refs.mediaView
  if (mediaView != null) {
    if (showMedia && layoutMode == NativeAdLayoutMode.FULL_CARD && nativeAd.mediaContent != null) {
      mediaView.visibility = View.VISIBLE
      mediaView.mediaContent = nativeAd.mediaContent
    } else {
      mediaView.visibility = View.GONE
    }
  }

  nativeAdView.setNativeAd(nativeAd)
}
