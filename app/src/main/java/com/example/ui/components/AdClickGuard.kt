package com.example.ui.components

import android.content.Context
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject

/**
 * Policy-compliant ad invalid-traffic (IVT) & accidental scroll-click guard.
 *
 * - Blocks accidental ad navigations triggered during or immediately after scrolling/swiping.
 * - Enforces global and per-slot cooldowns + hourly/daily caps persisted in SharedPreferences
 *   so repeated/spam clicking pauses ad slots safely to protect publisher accounts.
 */
object AdClickGuard {
  private const val PREFS_NAME = "clipnest_ad_click_guard_v1"
  private const val KEY_CLICKS = "clicks_json"

  private const val SCROLL_SETTLE_MS = 450L
  private const val GLOBAL_COOLDOWN_MS = 20_000L
  private const val SLOT_COOLDOWN_MS = 60_000L
  private const val HOUR_MS = 3_600_000L
  private const val DAY_MS = 86_400_000L
  private const val MAX_SLOT_CLICKS_PER_HOUR = 3
  private const val MAX_TOTAL_CLICKS_PER_HOUR = 8
  private const val MAX_TOTAL_CLICKS_PER_DAY = 16
  private const val MAX_STORED_EVENTS = 60

  @Volatile private var lastScrollUptimeMs: Long = 0L

  fun notifyScrollGesture() {
    lastScrollUptimeMs = SystemClock.uptimeMillis()
  }

  fun isScrollLocked(): Boolean {
    val last = lastScrollUptimeMs
    return last > 0L && (SystemClock.uptimeMillis() - last) < SCROLL_SETTLE_MS
  }

  fun isSlotPaused(context: Context, slotKey: String): Boolean =
    getPauseReason(context, slotKey) != null

  fun getPauseReason(context: Context, slotKey: String): String? {
    val cleanKey = sanitizeKey(slotKey)
    val now = System.currentTimeMillis()
    val clicks = loadRecentClicks(context, now)
    val hourCutoff = now - HOUR_MS
    var lastGlobal = 0L
    var lastSlot = 0L
    var slotHour = 0
    var totalHour = 0

    for (entry in clicks) {
      if (entry.timeMs > lastGlobal) lastGlobal = entry.timeMs
      if (entry.slotKey == cleanKey && entry.timeMs > lastSlot) lastSlot = entry.timeMs
      if (entry.timeMs >= hourCutoff) {
        totalHour++
        if (entry.slotKey == cleanKey) slotHour++
      }
    }

    if (lastSlot > 0L && (now - lastSlot) < SLOT_COOLDOWN_MS) return "cooldown"
    if (lastGlobal > 0L && (now - lastGlobal) < GLOBAL_COOLDOWN_MS) return "cooldown"
    if (slotHour >= MAX_SLOT_CLICKS_PER_HOUR) return "limit"
    if (totalHour >= MAX_TOTAL_CLICKS_PER_HOUR) return "limit"
    if (clicks.size >= MAX_TOTAL_CLICKS_PER_DAY) return "limit"
    return null
  }

  /**
   * Returns true if the ad click is valid and recorded; false if blocked by scroll guard or limits.
   */
  fun tryConsumeAdClick(context: Context, slotKey: String): Boolean {
    if (isScrollLocked()) return false
    if (isSlotPaused(context, slotKey)) return false
    recordClick(context, slotKey)
    return true
  }

  fun recordClick(context: Context, slotKey: String) {
    val cleanKey = sanitizeKey(slotKey)
    val now = System.currentTimeMillis()
    val clicks = loadRecentClicks(context, now).toMutableList()
    clicks.add(ClickEntry(slotKey = cleanKey, timeMs = now))
    val trimmed = if (clicks.size > MAX_STORED_EVENTS) clicks.takeLast(MAX_STORED_EVENTS) else clicks
    saveClicks(context, trimmed)
  }

  private fun sanitizeKey(raw: String): String =
    raw.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifEmpty { "ad_slot" }

  private data class ClickEntry(val slotKey: String, val timeMs: Long)

  private fun loadRecentClicks(context: Context, nowMs: Long): List<ClickEntry> {
    val raw =
      runCatching {
        context.applicationContext
          .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
          .getString(KEY_CLICKS, null)
      }.getOrNull() ?: return emptyList()

    val cutoff = nowMs - DAY_MS
    val out = ArrayList<ClickEntry>()
    runCatching {
      val arr = JSONArray(raw)
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val slot = obj.optString("s")
        val time = obj.optLong("t", 0L)
        if (slot.isNotBlank() && time >= cutoff) {
          out.add(ClickEntry(slotKey = slot, timeMs = time))
        }
      }
    }
    return out
  }

  private fun saveClicks(context: Context, entries: List<ClickEntry>) {
    val arr = JSONArray()
    entries.forEach { e ->
      arr.put(
        JSONObject()
          .put("s", e.slotKey)
          .put("t", e.timeMs)
      )
    }
    runCatching {
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_CLICKS, arr.toString())
        .apply()
    }
  }
}
