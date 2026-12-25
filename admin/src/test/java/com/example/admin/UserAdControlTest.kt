package com.example.admin

import com.example.admin.data.UserAdControlConfig
import com.example.admin.data.formatAdDelayBangla
import org.junit.Assert.assertEquals
import org.junit.Test

class UserAdControlTest {
  @Test
  fun userAdControl_enforcesMinAndMaxDelayBounds() {
    val tooLow = UserAdControlConfig(longVideoDelaySeconds = 1, reelDelaySeconds = 2).sanitized()
    assertEquals(5, tooLow.longVideoDelaySeconds)
    assertEquals(5, tooLow.reelDelaySeconds)

    val tooHigh = UserAdControlConfig(longVideoDelaySeconds = 5000, reelDelaySeconds = 3600).sanitized()
    assertEquals(1800, tooHigh.longVideoDelaySeconds)
    assertEquals(1800, tooHigh.reelDelaySeconds)
  }

  @Test
  fun userAdControl_formatsBanglaSecondsAndMinutes() {
    assertEquals("30 সেকেন্ড", formatAdDelayBangla(30))
    assertEquals("1 মিনিট (60s)", formatAdDelayBangla(60))
    assertEquals("2 মিনিট (120s)", formatAdDelayBangla(120))
    assertEquals("1মি 30সে", formatAdDelayBangla(90))
  }
}
