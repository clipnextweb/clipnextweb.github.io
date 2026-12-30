package com.example.admin.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil

data class AdminPromoterReferral(
  val userId: String = "",
  val displayName: String = "",
  val username: String = "",
  val savedAtMs: Long = 0L,
)

data class AdminPromoterEntry(
  val promoCode: String = "",
  val userId: String = "",
  val displayName: String = "",
  val username: String = "",
  val email: String = "",
  val workRole: String = "PROMOTER", // "PROMOTER" | "BOTH"
  val approvalStatus: String = "",
  val referralCount: Int = 0,
  val referrals: List<AdminPromoterReferral> = emptyList(),
  val createdAtMs: Long = 0L,
  val updatedAtMs: Long = 0L,
) {
  val effectiveReferralCount: Int
    get() = maxOf(referralCount, referrals.size)
}

data class AdminGroupActivityUser(
  val userId: String = "",
  val displayName: String = "",
  val username: String = "",
  val groupCode: String = "",
  val followerCount: Long = 0L,
  val uploadsCount: Long = 0L,
  val dailyUploads: Long = 0L,
  val totalViews: Long = 0L,
  val boostCount: Long = 0L,
  val timeSpentMinutes: Long = 0L,
  val updatedAtMs: Long = 0L,
) {
  val activityScore: Long
    get() = RewardSplitPlanner.computeActivityScore(this)
}

data class AdminPromoterSchedule(
  val enabled: Boolean = false,
  val dateText: String = "",
  val dayName: String = "",
  val timeText: String = "",
  val targetTimeMs: Long = 0L,
  val savedAtMs: Long = 0L,
  val englishNote: String = "",
  val banglaNote: String = "",
  val splitCount: Int = 0, // 0 = All (no split), 2..100 = parts
  val rewardBuckets: List<String> = emptyList(),
  val updatedAt: Long = 0L,
) {
  fun sanitized(): AdminPromoterSchedule {
    val cleanDate = dateText.trim().take(20)
    val cleanTime = timeText.trim().take(16)
    val computedTarget =
      if (targetTimeMs > 0L) targetTimeMs
      else RewardScheduleTimeUtils.parseDateAndTimeToEpochMs(cleanDate, cleanTime) ?: 0L
    val derivedDay =
      dayName.trim().ifBlank {
        RewardScheduleTimeUtils.deriveDayName(cleanDate, computedTarget)
      }.take(24)
    val safeSplit = if (splitCount <= 1) 0 else splitCount.coerceAtMost(100)
    val cleanBuckets = rewardBuckets.map { it.trim().take(1000) }.take(100)
    return copy(
      dateText = cleanDate,
      dayName = derivedDay,
      timeText = cleanTime,
      targetTimeMs = computedTarget.coerceAtLeast(0L),
      savedAtMs = savedAtMs.coerceAtLeast(0L),
      englishNote = englishNote.trim().take(1000),
      banglaNote = banglaNote.trim().take(1000),
      splitCount = safeSplit,
      rewardBuckets = cleanBuckets,
      updatedAt = updatedAt.coerceAtLeast(0L),
    )
  }

  fun isActive(): Boolean = enabled && targetTimeMs > 0L

  fun isRewardUnlocked(nowMs: Long): Boolean = isActive() && nowMs >= targetTimeMs
}

object RewardSplitPlanner {
  fun sanitizeFirebaseKey(raw: String): String {
    val trimmed = raw.trim().ifBlank { "unknown" }
    return trimmed.replace(Regex("[.#\\$\\[\\]/\\s]+"), "_").take(120)
  }

  fun resolveGroupCode(followerCount: Long): String? {
    val count = followerCount.coerceAtLeast(0L)
    if (count < 1_000L) return null
    val bucket = count / 1_000L
    val zeroBased = bucket - 1L
    return when ((zeroBased % 4L).toInt()) {
      0 -> "D"
      1 -> "C"
      2 -> "B"
      else -> "A"
    }
  }

  /**
   * Activity ranking formula used for A/B/C/D reward division:
   * - Daily uploads & total uploads
   * - Video views
   * - Time spent in app (minutes)
   * - Coin boosts used on videos
   * - Follower activity
   */
  fun computeActivityScore(user: AdminGroupActivityUser): Long {
    return (user.dailyUploads.coerceAtLeast(0L) * 50L) +
      (user.uploadsCount.coerceAtLeast(0L) * 20L) +
      (user.boostCount.coerceAtLeast(0L) * 80L) +
      (user.timeSpentMinutes.coerceAtLeast(0L) * 2L) +
      (user.totalViews.coerceAtLeast(0L)) +
      (user.followerCount.coerceAtLeast(0L))
  }

  /**
   * Splits an already-ranked list (highest performer first) into [splitCount] parts.
   * When splitCount <= 1 ("All"), all items go into bucket 0.
   * Part 1 (index 0) receives top performers, Part 2 (index 1) next, and so on.
   */
  fun <T> divideRanked(items: List<T>, splitCount: Int): List<List<T>> {
    if (items.isEmpty()) return emptyList()
    val parts = if (splitCount <= 1) 1 else splitCount.coerceAtMost(100)
    if (parts == 1) return listOf(items)
    val chunkSize = ceil(items.size.toDouble() / parts.toDouble()).toInt().coerceAtLeast(1)
    return buildList {
      var start = 0
      for (bucketIdx in 0 until parts) {
        if (start >= items.size) {
          add(emptyList())
        } else {
          val end = (start + chunkSize).coerceAtMost(items.size)
          add(items.subList(start, end))
          start = end
        }
      }
    }
  }
}

class AdminPromoterScheduleLocalCache(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val _schedule = MutableStateFlow(readPersisted())
  val schedule: StateFlow<AdminPromoterSchedule> = _schedule.asStateFlow()

  private fun readPersisted(): AdminPromoterSchedule {
    val raw = prefs.getString(KEY_JSON, null) ?: return AdminPromoterSchedule()
    return runCatching {
      val o = JSONObject(raw)
      val arr = o.optJSONArray("rewardBuckets")
      val buckets =
        if (arr != null) List(arr.length()) { idx -> arr.optString(idx, "") } else emptyList()
      AdminPromoterSchedule(
        enabled = o.optBoolean("enabled", false),
        dateText = o.optString("dateText", ""),
        dayName = o.optString("dayName", ""),
        timeText = o.optString("timeText", ""),
        targetTimeMs = o.optLong("targetTimeMs", 0L),
        savedAtMs = o.optLong("savedAtMs", 0L),
        englishNote = o.optString("englishNote", ""),
        banglaNote = o.optString("banglaNote", ""),
        splitCount = o.optInt("splitCount", 0),
        rewardBuckets = buckets,
        updatedAt = o.optLong("updatedAt", 0L),
      ).sanitized()
    }.getOrDefault(AdminPromoterSchedule())
  }

  fun save(next: AdminPromoterSchedule) {
    val safe = next.sanitized()
    _schedule.value = safe
    val arr = JSONArray()
    safe.rewardBuckets.forEach { arr.put(it) }
    val obj =
      JSONObject().apply {
        put("enabled", safe.enabled)
        put("dateText", safe.dateText)
        put("dayName", safe.dayName)
        put("timeText", safe.timeText)
        put("targetTimeMs", safe.targetTimeMs)
        put("savedAtMs", safe.savedAtMs)
        put("englishNote", safe.englishNote)
        put("banglaNote", safe.banglaNote)
        put("splitCount", safe.splitCount)
        put("rewardBuckets", arr)
        put("updatedAt", safe.updatedAt)
      }
    prefs.edit().putString(KEY_JSON, obj.toString()).apply()
  }

  fun clear() {
    _schedule.value = AdminPromoterSchedule()
    prefs.edit().remove(KEY_JSON).apply()
  }

  companion object {
    private const val PREFS_NAME = "clipnest_admin_promoter_schedule"
    private const val KEY_JSON = "promoter_schedule_json"
  }
}
