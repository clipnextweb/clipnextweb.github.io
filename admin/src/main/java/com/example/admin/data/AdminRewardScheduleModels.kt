package com.example.admin.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AdminRewardGroupCode(
  val code: String,
  val displayLabel: String,
  val followerRangeHint: String,
) {
  A("A", "Group A", "4,000–4,999 (Cycle 1, 8K, 12K...)"),
  B("B", "Group B", "3,000–3,999 (Cycle 1, 7K, 11K...)"),
  C("C", "Group C", "2,000–2,999 (Cycle 1, 6K, 10K...)"),
  D("D", "Group D", "1,000–1,999 (Cycle 1, 5K, 9K...)"),
  ;

  companion object {
    val VALID_CODES: Set<String> = entries.map { it.code }.toSet()

    fun fromCode(raw: String?): AdminRewardGroupCode? =
      entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) }
  }
}

data class RewardGroupSchedule(
  val groupCode: String,
  val enabled: Boolean = false,
  val dateText: String = "",
  val dayName: String = "",
  val timeText: String = "",
  val targetTimeMs: Long = 0L,
  val savedAtMs: Long = 0L,
  val entryLockUntilMs: Long = 0L,
  val englishNote: String = "",
  val banglaNote: String = "",
  val rewardLinkOrCode: String = "",
  val splitCount: Int = 0, // 0 = All (no split), 2..100 = number of parts
  val rewardBuckets: List<String> = emptyList(),
  val updatedAt: Long = 0L,
) {
  fun sanitized(): RewardGroupSchedule {
    val safeCode = AdminRewardGroupCode.fromCode(groupCode)?.code ?: "A"
    val cleanDate = dateText.trim().take(20)
    val cleanTime = timeText.trim().take(16)
    val computedTarget =
      if (targetTimeMs > 0L) {
        targetTimeMs
      } else {
        RewardScheduleTimeUtils.parseDateAndTimeToEpochMs(cleanDate, cleanTime) ?: 0L
      }
    val derivedDay =
      dayName.trim().ifBlank {
        RewardScheduleTimeUtils.deriveDayName(cleanDate, computedTarget)
      }.take(24)
    val safeSaved = savedAtMs.coerceAtLeast(0L)
    val computedLock =
      if (entryLockUntilMs > 0L) {
        entryLockUntilMs
      } else if (computedTarget > 0L) {
        RewardScheduleTimeUtils.computeEntryLockUntilMs(computedTarget)
      } else {
        0L
      }
    val safeSplit = if (splitCount <= 1) 0 else splitCount.coerceAtMost(100)
    val cleanBuckets = rewardBuckets.map { it.trim().take(1000) }.take(100)
    val fallbackPrimary = rewardLinkOrCode.trim().take(1000)
    val resolvedPrimary =
      if (fallbackPrimary.isNotBlank()) fallbackPrimary
      else cleanBuckets.firstOrNull { it.isNotBlank() }.orEmpty()
    val effectiveBuckets =
      if (cleanBuckets.isNotEmpty()) cleanBuckets
      else if (resolvedPrimary.isNotBlank()) listOf(resolvedPrimary)
      else emptyList()
    return copy(
      groupCode = safeCode,
      dateText = cleanDate,
      dayName = derivedDay,
      timeText = cleanTime,
      targetTimeMs = computedTarget.coerceAtLeast(0L),
      savedAtMs = safeSaved,
      entryLockUntilMs = computedLock.coerceAtLeast(0L),
      englishNote = englishNote.trim().take(1000),
      banglaNote = banglaNote.trim().take(1000),
      rewardLinkOrCode = resolvedPrimary,
      splitCount = safeSplit,
      rewardBuckets = effectiveBuckets,
      updatedAt = updatedAt.coerceAtLeast(0L),
    )
  }

  fun isActive(): Boolean = enabled && targetTimeMs > 0L

  fun isRewardUnlocked(nowMs: Long): Boolean = isActive() && nowMs >= targetTimeMs

  fun isNewUserEntryLocked(nowMs: Long): Boolean = isActive() && nowMs < entryLockUntilMs
}

object RewardScheduleTimeUtils {
  const val NEW_USER_LOCK_DURATION_MS: Long = 5L * 60L * 60L * 1000L

  fun computeEntryLockUntilMs(targetTimeMs: Long): Long =
    if (targetTimeMs > 0L) targetTimeMs + NEW_USER_LOCK_DURATION_MS else 0L

  fun parseDateAndTimeToEpochMs(dateText: String, timeText: String): Long? {
    val cleanDate = dateText.trim()
    val cleanTime = timeText.trim()
    if (cleanDate.isBlank() || cleanTime.isBlank()) return null
    val normalizedTime = if (cleanTime.length == 5) cleanTime else return null
    return runCatching {
      val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
      sdf.isLenient = false
      sdf.parse("$cleanDate $normalizedTime")?.time
    }.getOrNull()
  }

  fun deriveDayName(dateText: String, fallbackEpochMs: Long = 0L): String {
    val parsed =
      runCatching {
        if (dateText.trim().length == 10) {
          val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
          sdf.isLenient = false
          sdf.parse(dateText.trim())
        } else {
          null
        }
      }.getOrNull()
    val targetDate = parsed ?: fallbackEpochMs.takeIf { it > 0L }?.let { Date(it) } ?: return ""
    return SimpleDateFormat("EEEE", Locale.ENGLISH).format(targetDate)
  }

  fun todayDateText(nowMs: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

  fun defaultTimeText(nowMs: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date(nowMs + 60L * 60L * 1000L))

  fun formatDateTimeShort(epochMs: Long): String {
    if (epochMs <= 0L) return "Not set"
    return SimpleDateFormat("yyyy-MM-dd • EEE • HH:mm", Locale.US).format(Date(epochMs))
  }

  fun formatCountdown(remainingMs: Long): String {
    val totalSec = (remainingMs.coerceAtLeast(0L)) / 1000L
    val days = totalSec / 86_400L
    val hours = (totalSec % 86_400L) / 3_600L
    val minutes = (totalSec % 3_600L) / 60L
    val seconds = totalSec % 60L
    return if (days > 0L) {
      String.format(Locale.US, "%dd %02d:%02d:%02d", days, hours, minutes, seconds)
    } else {
      String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }
  }
}

class AdminRewardSchedulesLocalCache(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val _schedules = MutableStateFlow(readPersisted())
  val schedules: StateFlow<Map<String, RewardGroupSchedule>> = _schedules.asStateFlow()

  private fun readPersisted(): Map<String, RewardGroupSchedule> {
    val raw = prefs.getString(KEY_SCHEDULES_JSON, null) ?: return emptyMap()
    return runCatching {
      val root = JSONObject(raw)
      buildMap {
        for (group in AdminRewardGroupCode.entries) {
          val obj = root.optJSONObject(group.code) ?: continue
          val bucketsArr = obj.optJSONArray("rewardBuckets")
          val bucketsList =
            if (bucketsArr != null) {
              List(bucketsArr.length()) { idx -> bucketsArr.optString(idx, "") }
            } else {
              emptyList()
            }
          put(
            group.code,
            RewardGroupSchedule(
              groupCode = group.code,
              enabled = obj.optBoolean("enabled", false),
              dateText = obj.optString("dateText", ""),
              dayName = obj.optString("dayName", ""),
              timeText = obj.optString("timeText", ""),
              targetTimeMs = obj.optLong("targetTimeMs", 0L),
              savedAtMs = obj.optLong("savedAtMs", 0L),
              entryLockUntilMs = obj.optLong("entryLockUntilMs", 0L),
              englishNote = obj.optString("englishNote", ""),
              banglaNote = obj.optString("banglaNote", ""),
              rewardLinkOrCode = obj.optString("rewardLinkOrCode", ""),
              splitCount = obj.optInt("splitCount", 0),
              rewardBuckets = bucketsList,
              updatedAt = obj.optLong("updatedAt", 0L),
            ).sanitized(),
          )
        }
      }
    }.getOrDefault(emptyMap())
  }

  fun replaceAll(next: Map<String, RewardGroupSchedule>) {
    val clean =
      buildMap {
        next.forEach { (key, value) ->
          val group = AdminRewardGroupCode.fromCode(key) ?: return@forEach
          put(group.code, value.copy(groupCode = group.code).sanitized())
        }
      }
    persist(clean)
  }

  fun saveSingle(schedule: RewardGroupSchedule) {
    val safe = schedule.sanitized()
    val updated = _schedules.value.toMutableMap()
    updated[safe.groupCode] = safe
    persist(updated)
  }

  fun removeSingle(groupCode: String) {
    val group = AdminRewardGroupCode.fromCode(groupCode) ?: return
    val updated = _schedules.value.toMutableMap()
    updated.remove(group.code)
    persist(updated)
  }

  private fun persist(map: Map<String, RewardGroupSchedule>) {
    _schedules.value = map
    val root = JSONObject()
    map.forEach { (code, s) ->
      val bucketsArr = org.json.JSONArray()
      s.rewardBuckets.forEach { bucketsArr.put(it) }
      root.put(
        code,
        JSONObject().apply {
          put("groupCode", s.groupCode)
          put("enabled", s.enabled)
          put("dateText", s.dateText)
          put("dayName", s.dayName)
          put("timeText", s.timeText)
          put("targetTimeMs", s.targetTimeMs)
          put("savedAtMs", s.savedAtMs)
          put("entryLockUntilMs", s.entryLockUntilMs)
          put("englishNote", s.englishNote)
          put("banglaNote", s.banglaNote)
          put("rewardLinkOrCode", s.rewardLinkOrCode)
          put("splitCount", s.splitCount)
          put("rewardBuckets", bucketsArr)
          put("updatedAt", s.updatedAt)
        },
      )
    }
    prefs.edit().putString(KEY_SCHEDULES_JSON, root.toString()).apply()
  }

  companion object {
    private const val PREFS_NAME = "clipnest_admin_reward_schedules"
    private const val KEY_SCHEDULES_JSON = "reward_schedules_json"
  }
}
