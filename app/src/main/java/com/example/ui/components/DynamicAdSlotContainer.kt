package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AdSlotConfig
import com.example.data.AdSlotPlacement
import com.example.data.DynamicAdResolver
import com.example.data.ResolvedAdSpec
import com.example.data.YourIdMonetizationConfig

@Composable
fun DynamicAdminAdSlot(
  config: AdSlotConfig,
  overrideAdScript: String? = null,
  slotHeight: Dp? = null,
  compactMode: Boolean = false,
  webviewTestTag: String,
  nativeTestTag: String = "${webviewTestTag}_native",
  onAdLoadFailed: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val resolved =
    remember(config, overrideAdScript) {
      DynamicAdResolver.resolveAdminSlotAd(config = config, overrideAdScript = overrideAdScript)
    }
  var loadFailed by remember(resolved) { mutableStateOf(false) }

  if (resolved is ResolvedAdSpec.None || loadFailed) return

  val isDarkSlot = config.resolvedPlacement() == AdSlotPlacement.REELS_PLAYER
  when (resolved) {
    is ResolvedAdSpec.AdMobNative -> {
      AdMobNativeAdCard(
        adUnitId = resolved.adUnitId,
        slotHeight = slotHeight,
        compactMode = compactMode,
        darkTheme = isDarkSlot,
        showMedia = !compactMode || config.resolvedPlacement() == AdSlotPlacement.REELS_PLAYER,
        testTag = nativeTestTag,
        onAdFailed = {
          loadFailed = true
          onAdLoadFailed?.invoke()
        },
        modifier = modifier,
      )
    }

    is ResolvedAdSpec.WebView -> {
      ClipNestAdSlotWebView(
        config = config,
        slotHeight = slotHeight,
        compactMode = compactMode,
        overrideAdScript = overrideAdScript,
        hideOnEmptyOrFailure = true,
        testTag = webviewTestTag,
        onAdLoadFailed = {
          loadFailed = true
          onAdLoadFailed?.invoke()
        },
        modifier = modifier,
      )
    }

    ResolvedAdSpec.None -> Unit
  }
}

@Composable
fun DynamicUserVideoAdSlot(
  monetizationConfig: YourIdMonetizationConfig,
  postAdScript: String,
  slotHeight: Dp = 64.dp,
  webviewTestTag: String = "user_banner_ad_slot",
  nativeTestTag: String = "${webviewTestTag}_native",
  onAdShown: () -> Unit,
  onAdLoadFailed: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val resolved =
    remember(monetizationConfig.enabled, postAdScript) {
      DynamicAdResolver.resolveUserVideoAd(
        monetizationEnabled = monetizationConfig.enabled,
        rawUserAdInput = postAdScript,
      )
    }
  var loadFailed by remember(resolved) { mutableStateOf(false) }

  if (resolved is ResolvedAdSpec.None || loadFailed) return

  when (resolved) {
    is ResolvedAdSpec.AdMobNative -> {
      AdMobNativeAdCard(
        adUnitId = resolved.adUnitId,
        slotHeight = slotHeight.coerceAtLeast(68.dp),
        compactMode = true,
        darkTheme = true,
        showMedia = false,
        testTag = nativeTestTag,
        onAdShown = onAdShown,
        onAdFailed = {
          loadFailed = true
          onAdLoadFailed?.invoke()
        },
        modifier = modifier,
      )
    }

    is ResolvedAdSpec.WebView -> {
      UserBannerAdSlotWebView(
        monetizationConfig = monetizationConfig,
        postAdScript = resolved.scriptOverride,
        slotHeight = slotHeight,
        testTag = webviewTestTag,
        onAdLoadFailed = {
          loadFailed = true
          onAdLoadFailed?.invoke()
        },
        onAdShown = onAdShown,
        modifier = modifier,
      )
    }

    ResolvedAdSpec.None -> Unit
  }
}
