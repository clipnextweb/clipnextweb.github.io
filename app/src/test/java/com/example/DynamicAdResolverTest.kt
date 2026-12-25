package com.example

import com.example.data.AdSlotConfig
import com.example.data.AdSlotPlacement
import com.example.data.AdSlotType
import com.example.data.DynamicAdResolver
import com.example.data.ResolvedAdSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicAdResolverTest {

  @Test
  fun resolveAdminSlotAd_disabledSlot_returnsNone() {
    val cfg =
      AdSlotConfig(
        id = AdSlotPlacement.HOME_FEED.slotId,
        placement = AdSlotPlacement.HOME_FEED.name,
        enabled = false,
        adType = AdSlotType.ADMOB_NATIVE.name,
        admobNativeUnitId = "ca-app-pub-3940256099942544/2247696110",
        adUrl = "https://ads.example.com/banner",
      )
    assertEquals(ResolvedAdSpec.None, DynamicAdResolver.resolveAdminSlotAd(cfg, "<script></script>"))
  }

  @Test
  fun resolveAdminSlotAd_admobNativeSelected_requiresUnitIdAndExcludesWebView() {
    val validCfg =
      AdSlotConfig(
        id = AdSlotPlacement.HOME_FEED.slotId,
        placement = AdSlotPlacement.HOME_FEED.name,
        enabled = true,
        adType = AdSlotType.ADMOB_NATIVE.name,
        admobNativeUnitId = "ca-app-pub-3940256099942544/2247696110",
        adUrl = "https://ads.example.com/should-be-ignored",
      )
    val resolved = DynamicAdResolver.resolveAdminSlotAd(validCfg, "<script>ignored()</script>")
    assertEquals(
      ResolvedAdSpec.AdMobNative("ca-app-pub-3940256099942544/2247696110"),
      resolved,
    )

    val blankUnitCfg = validCfg.copy(admobNativeUnitId = "   ")
    assertEquals(ResolvedAdSpec.None, DynamicAdResolver.resolveAdminSlotAd(blankUnitCfg, "<script>x()</script>"))
  }

  @Test
  fun resolveAdminSlotAd_webViewAdsterraSelected_returnsWebViewOrNoneWhenEmpty() {
    val emptyCfg =
      AdSlotConfig(
        id = AdSlotPlacement.STORY_BAR.slotId,
        placement = AdSlotPlacement.STORY_BAR.name,
        enabled = true,
        adType = AdSlotType.WEBVIEW_ADSTERRA.name,
        admobNativeUnitId = "ca-app-pub-3940256099942544/2247696110",
        adUrl = "",
        adHtml = "",
      )
    assertEquals(ResolvedAdSpec.None, DynamicAdResolver.resolveAdminSlotAd(emptyCfg, null))

    val urlCfg = emptyCfg.copy(adUrl = "https://adsterra.example.com/tag")
    assertEquals(
      ResolvedAdSpec.WebView(url = "https://adsterra.example.com/tag", html = "", scriptOverride = ""),
      DynamicAdResolver.resolveAdminSlotAd(urlCfg, null),
    )

    val scriptResolved = DynamicAdResolver.resolveAdminSlotAd(emptyCfg, "<script>adsterra()</script>")
    assertEquals(
      ResolvedAdSpec.WebView(url = "", html = "", scriptOverride = "<script>adsterra()</script>"),
      scriptResolved,
    )
  }

  @Test
  fun resolveUserVideoAd_switchesBetweenAdMobNativeAndWebViewExclusively() {
    assertTrue(DynamicAdResolver.isAdMobAdUnitId("ca-app-pub-3940256099942544/2247696110"))
    assertFalse(DynamicAdResolver.isAdMobAdUnitId("1234567"))
    assertFalse(DynamicAdResolver.isAdMobAdUnitId("<script src='https://x.js'></script>"))

    assertEquals(
      ResolvedAdSpec.AdMobNative("ca-app-pub-3940256099942544/2247696110"),
      DynamicAdResolver.resolveUserVideoAd(true, "  ca-app-pub-3940256099942544/2247696110  "),
    )
    assertEquals(
      ResolvedAdSpec.WebView(scriptOverride = "987654"),
      DynamicAdResolver.resolveUserVideoAd(true, "987654"),
    )
    assertEquals(
      ResolvedAdSpec.None,
      DynamicAdResolver.resolveUserVideoAd(false, "ca-app-pub-3940256099942544/2247696110"),
    )
    assertEquals(
      ResolvedAdSpec.None,
      DynamicAdResolver.resolveUserVideoAd(true, "   "),
    )
  }

  @Test
  fun resolveAds_rejectsAdMobAppIdWithTilde() {
    val appId = "ca-app-pub-1386126886098880~5743694846"
    assertTrue(DynamicAdResolver.isAdMobAppId(appId))
    assertFalse(DynamicAdResolver.isAdMobAdUnitId(appId))

    val cfg =
      AdSlotConfig(
        id = AdSlotPlacement.HOME_FEED.slotId,
        placement = AdSlotPlacement.HOME_FEED.name,
        enabled = true,
        adType = AdSlotType.ADMOB_NATIVE.name,
        admobNativeUnitId = appId,
      )
    assertEquals(ResolvedAdSpec.None, DynamicAdResolver.resolveAdminSlotAd(cfg))
    assertEquals(ResolvedAdSpec.None, DynamicAdResolver.resolveUserVideoAd(true, appId))
  }

  @Test
  fun resolveAdminSlotAd_detectsAdMobUnitIdInAdScriptOrWebViewFields() {
    val unitId = "ca-app-pub-1386126886098880/3817118089"
    val defaultWebSlot =
      AdSlotConfig(
        id = AdSlotPlacement.HOME_FEED.slotId,
        placement = AdSlotPlacement.HOME_FEED.name,
        enabled = true,
        adType = AdSlotType.WEBVIEW_ADSTERRA.name,
      )

    assertEquals(
      ResolvedAdSpec.AdMobNative(unitId),
      DynamicAdResolver.resolveAdminSlotAd(defaultWebSlot, overrideAdScript = unitId),
    )
    assertEquals(
      ResolvedAdSpec.AdMobNative(unitId),
      DynamicAdResolver.resolveAdminSlotAd(defaultWebSlot.copy(adUrl = unitId), overrideAdScript = null),
    )
    assertEquals(
      ResolvedAdSpec.AdMobNative(unitId),
      DynamicAdResolver.resolveAdminSlotAd(defaultWebSlot.copy(adHtml = unitId), overrideAdScript = null),
    )

    val nativeBlankSlot = defaultWebSlot.copy(adType = AdSlotType.ADMOB_NATIVE.name, admobNativeUnitId = "")
    assertEquals(
      ResolvedAdSpec.AdMobNative(unitId),
      DynamicAdResolver.resolveAdminSlotAd(nativeBlankSlot, overrideAdScript = unitId),
    )
  }
}
