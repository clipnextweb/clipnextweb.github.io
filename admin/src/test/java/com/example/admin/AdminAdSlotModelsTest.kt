package com.example.admin

import com.example.admin.data.AdSlotPlacement
import com.example.admin.data.AdminAdType
import com.example.admin.data.defaultAdminAdSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminAdSlotModelsTest {
  @Test
  fun safeValueOf_parsesSupportedModesAndDefaultsToWebView() {
    assertEquals(AdminAdType.ADMOB_NATIVE, AdminAdType.safeValueOf("ADMOB_NATIVE"))
    assertEquals(AdminAdType.ADMOB_NATIVE, AdminAdType.safeValueOf(" admob_native "))
    assertEquals(AdminAdType.WEBVIEW_ADSTERRA, AdminAdType.safeValueOf("WEBVIEW_ADSTERRA"))
    assertEquals(AdminAdType.WEBVIEW_ADSTERRA, AdminAdType.safeValueOf(null))
    assertEquals(AdminAdType.WEBVIEW_ADSTERRA, AdminAdType.safeValueOf("UNKNOWN"))
  }

  @Test
  fun defaultSlots_includeAllPlacementsWithWebViewDefault() {
    val defaults = defaultAdminAdSlots()
    assertEquals(AdSlotPlacement.entries.size, defaults.size)
    assertTrue(defaults.all { it.adType == AdminAdType.WEBVIEW_ADSTERRA })
    assertTrue(defaults.all { it.admobNativeUnitId.isEmpty() })
  }
}
