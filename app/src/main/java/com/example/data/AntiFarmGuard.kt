package com.example.data

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import java.security.MessageDigest

enum class FarmActionType(
  val firestoreKey: String,
  val cooldownMs: Long,
  val dailyCap: Int,
) {
  VIEW(firestoreKey = "view", cooldownMs = 4_000L, dailyCap = 200),
  LIKE(firestoreKey = "like", cooldownMs = 2_000L, dailyCap = 120),
  COMMENT(firestoreKey = "comment", cooldownMs = 12_000L, dailyCap = 30),
  SHARE(firestoreKey = "share", cooldownMs = 5_000L, dailyCap = 40),
}

sealed interface AntiFarmCheckResult {
  data object Allowed : AntiFarmCheckResult

  data class Blocked(
    val userMessage: String,
    val isDuplicateOrSilent: Boolean = false,
  ) : AntiFarmCheckResult
}

interface AntiFarmPersistence {
  fun getLong(key: String, default: Long): Long
  fun putLong(key: String, value: Long)
  fun getInt(key: String, default: Int): Int
  fun putInt(key: String, value: Int)
  fun getStringSet(key: String): Set<String>
  fun putStringSet(key: String, value: Set<String>)
}

class InMemoryAntiFarmPersistence : AntiFarmPersistence {
  private val longs = mutableMapOf<String, Long>()
  private val ints = mutableMapOf<String, Int>()
  private val sets = mutableMapOf<String, Set<String>>()

  override fun getLong(key: String, default: Long): Long = longs[key] ?: default
  override fun putLong(key: String, value: Long) { longs[key] = value }
  override fun getInt(key: String, default: Int): Int = ints[key] ?: default
  override fun putInt(key: String, value: Int) { ints[key] = value }
  override fun getStringSet(key: String): Set<String> = sets[key] ?: emptySet()
  override fun putStringSet(key: String, value: Set<String>) { sets[key] = value }
}

private class SharedPrefsAntiFarmPersistence(
  private val prefs: SharedPreferences,
) : AntiFarmPersistence {
  override fun getLong(key: String, default: Long): Long = prefs.getLong(key, default)
  override fun putLong(key: String, value: Long) { prefs.edit().putLong(key, value).apply() }
  override fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)
  override fun putInt(key: String, value: Int) { prefs.edit().putInt(key, value).apply() }
  override fun getStringSet(key: String): Set<String> =
    prefs.getStringSet(key, emptySet())?.toSet() ?: emptySet()
  override fun putStringSet(key: String, value: Set<String>) {
    prefs.edit().putStringSet(key, value.toSet()).apply()
  }
}

/**
 * Pure Kotlin anti-farming / anti-clicker policy engine.
 * Enforces cooldowns, 24h daily caps, minimum watch duration, duplicate suppression,
 * burst rate protection, and robotic zero-variance interval detection.
 */
class AntiFarmPolicy(
  private val store: AntiFarmPersistence = InMemoryAntiFarmPersistence(),
  private val automationDetector: () -> String? = { null },
) {
  companion object {
    const val MIN_WATCH_DURATION_MS = 5_000L
    const val DAY_WINDOW_MS = 24L * 60L * 60L * 1000L
    const val BOT_LOCKOUT_MS = 30_000L
    const val BURST_WINDOW_MS = 3_500L
    const val BURST_THRESHOLD = 6
    const val CADENCE_SAMPLE_SIZE = 4 // 4 intervals = 5 taps
    const val CADENCE_MAX_INTERVAL_MS = 1_200L
    const val CADENCE_MIN_VARIANCE_RANGE_MS = 35L
    private const val MAX_TRACKED_IDS = 500
  }

  private val recentTapTimestamps = ArrayDeque<Long>()
  private var botLockUntilMs: Long = 0L
  private val recentCommentsByPost = mutableMapOf<String, String>()
  private val notifiedLikePairs = mutableSetOf<String>()

  @Synchronized
  fun checkAndRecordView(
    uid: String,
    postId: String,
    watchDurationMs: Long,
    nowMs: Long = System.currentTimeMillis(),
  ): AntiFarmCheckResult {
    if (watchDurationMs < MIN_WATCH_DURATION_MS) {
      return AntiFarmCheckResult.Blocked(
        userMessage = "Watch at least 5 seconds to count a verified view.",
        isDuplicateOrSilent = true,
      )
    }
    automationDetector()?.let { reason ->
      return AntiFarmCheckResult.Blocked("Automated activity blocked ($reason).")
    }
    if (hasSeenPost(uid, "views", postId)) {
      return AntiFarmCheckResult.Blocked(
        userMessage = "View already verified for this video.",
        isDuplicateOrSilent = true,
      )
    }
    val rateCheck = checkActionQuota(uid, FarmActionType.VIEW, nowMs, bypassBotLock = false)
    if (rateCheck is AntiFarmCheckResult.Blocked) return rateCheck
    return AntiFarmCheckResult.Allowed
  }

  @Synchronized
  fun markViewRecorded(uid: String, postId: String, nowMs: Long = System.currentTimeMillis()) {
    recordSeenPost(uid, "views", postId)
    recordActionTimestamp(uid, FarmActionType.VIEW, nowMs)
  }

  @Synchronized
  fun checkLike(
    uid: String,
    postId: String,
    currentlyLiked: Boolean,
    nowMs: Long = System.currentTimeMillis(),
  ): AntiFarmCheckResult {
    // Unliking should always remain responsive for normal users
    if (currentlyLiked) return AntiFarmCheckResult.Allowed

    automationDetector()?.let { reason ->
      return AntiFarmCheckResult.Blocked("Automated tapper blocked ($reason).")
    }
    val botResult = checkBotBehavior(nowMs, recordTap = true)
    if (botResult is AntiFarmCheckResult.Blocked) return botResult

    return checkActionQuota(uid, FarmActionType.LIKE, nowMs, bypassBotLock = true)
  }

  @Synchronized
  fun markLikeRecorded(uid: String, nowMs: Long = System.currentTimeMillis()) {
    recordActionTimestamp(uid, FarmActionType.LIKE, nowMs)
  }

  @Synchronized
  fun shouldNotifyLike(uid: String, postId: String): Boolean {
    return notifiedLikePairs.add("$uid:$postId")
  }

  @Synchronized
  fun checkComment(
    uid: String,
    postId: String,
    text: String,
    nowMs: Long = System.currentTimeMillis(),
  ): AntiFarmCheckResult {
    val normalized = normalizeComment(text)
    if (normalized.length < 2) {
      return AntiFarmCheckResult.Blocked("Please write at least 2 characters.")
    }
    if (normalized.length > 500) {
      return AntiFarmCheckResult.Blocked("Comment cannot exceed 500 characters.")
    }
    automationDetector()?.let { reason ->
      return AntiFarmCheckResult.Blocked("Automated commenting blocked ($reason).")
    }
    val botResult = checkBotBehavior(nowMs, recordTap = true)
    if (botResult is AntiFarmCheckResult.Blocked) return botResult

    val prevForPost = recentCommentsByPost["$uid:$postId"]
    if (prevForPost != null && prevForPost == normalized.lowercase()) {
      return AntiFarmCheckResult.Blocked("Duplicate comment detected. Write something new.")
    }

    return checkActionQuota(uid, FarmActionType.COMMENT, nowMs, bypassBotLock = true)
  }

  @Synchronized
  fun markCommentRecorded(
    uid: String,
    postId: String,
    text: String,
    nowMs: Long = System.currentTimeMillis(),
  ) {
    recentCommentsByPost["$uid:$postId"] = normalizeComment(text).lowercase()
    recordActionTimestamp(uid, FarmActionType.COMMENT, nowMs)
  }

  @Synchronized
  fun checkShare(
    uid: String,
    postId: String,
    nowMs: Long = System.currentTimeMillis(),
  ): AntiFarmCheckResult {
    automationDetector()?.let { reason ->
      return AntiFarmCheckResult.Blocked("Automated share blocked ($reason).")
    }
    if (hasSeenPost(uid, "shares", postId)) {
      return AntiFarmCheckResult.Blocked(
        userMessage = "Share already counted for this video.",
        isDuplicateOrSilent = true,
      )
    }
    val botResult = checkBotBehavior(nowMs, recordTap = true)
    if (botResult is AntiFarmCheckResult.Blocked) return botResult

    return checkActionQuota(uid, FarmActionType.SHARE, nowMs, bypassBotLock = true)
  }

  @Synchronized
  fun markShareRecorded(uid: String, postId: String, nowMs: Long = System.currentTimeMillis()) {
    recordSeenPost(uid, "shares", postId)
    recordActionTimestamp(uid, FarmActionType.SHARE, nowMs)
  }

  fun normalizeComment(raw: String): String {
    return raw.trim().replace(Regex("\\s+"), " ")
  }

  private fun checkBotBehavior(nowMs: Long, recordTap: Boolean): AntiFarmCheckResult {
    if (nowMs < botLockUntilMs) {
      val remainingSec = ((botLockUntilMs - nowMs + 999L) / 1000L).coerceAtLeast(1L)
      return AntiFarmCheckResult.Blocked(
        "Unusual rapid tapping detected. Please wait ${remainingSec}s.",
      )
    }

    if (!recordTap) return AntiFarmCheckResult.Allowed

    while (recentTapTimestamps.isNotEmpty() && nowMs - recentTapTimestamps.first() > 60_000L) {
      recentTapTimestamps.removeFirst()
    }
    recentTapTimestamps.addLast(nowMs)

    val burstCount = recentTapTimestamps.count { nowMs - it <= BURST_WINDOW_MS }
    if (burstCount >= BURST_THRESHOLD) {
      botLockUntilMs = nowMs + BOT_LOCKOUT_MS
      return AntiFarmCheckResult.Blocked(
        "Too many rapid taps detected. Security pause for 30s.",
      )
    }

    if (recentTapTimestamps.size >= CADENCE_SAMPLE_SIZE + 1) {
      val tail = recentTapTimestamps.takeLast(CADENCE_SAMPLE_SIZE + 1)
      val intervals = (1 until tail.size).map { idx -> (tail[idx] - tail[idx - 1]).coerceAtLeast(0L) }
      val maxInterval = intervals.maxOrNull() ?: Long.MAX_VALUE
      val minInterval = intervals.minOrNull() ?: 0L
      if (maxInterval in 1L..CADENCE_MAX_INTERVAL_MS &&
        (maxInterval - minInterval) <= CADENCE_MIN_VARIANCE_RANGE_MS
      ) {
        botLockUntilMs = nowMs + BOT_LOCKOUT_MS
        return AntiFarmCheckResult.Blocked(
          "Robotic tap rhythm blocked. Please wait 30s.",
        )
      }
    }

    return AntiFarmCheckResult.Allowed
  }

  private fun checkActionQuota(
    uid: String,
    action: FarmActionType,
    nowMs: Long,
    bypassBotLock: Boolean,
  ): AntiFarmCheckResult {
    if (!bypassBotLock && nowMs < botLockUntilMs) {
      val remainingSec = ((botLockUntilMs - nowMs + 999L) / 1000L).coerceAtLeast(1L)
      return AntiFarmCheckResult.Blocked(
        "Security pause active. Try again in ${remainingSec}s.",
        isDuplicateOrSilent = action == FarmActionType.VIEW,
      )
    }

    val lastAt = store.getLong("last_${uid}_${action.firestoreKey}", 0L)
    if (lastAt > 0L && nowMs - lastAt < action.cooldownMs) {
      val waitSec = ((action.cooldownMs - (nowMs - lastAt) + 999L) / 1000L).coerceAtLeast(1L)
      return AntiFarmCheckResult.Blocked(
        userMessage = "Slow down a little — wait ${waitSec}s before next ${action.firestoreKey}.",
        isDuplicateOrSilent = action == FarmActionType.VIEW || action == FarmActionType.SHARE,
      )
    }

    val windowStart = store.getLong("win_${uid}_${action.firestoreKey}", 0L)
    val count = if (windowStart == 0L || nowMs - windowStart >= DAY_WINDOW_MS) {
      0
    } else {
      store.getInt("cnt_${uid}_${action.firestoreKey}", 0)
    }
    if (count >= action.dailyCap) {
      return AntiFarmCheckResult.Blocked(
        userMessage = "Daily ${action.firestoreKey} safety limit (${action.dailyCap}) reached.",
        isDuplicateOrSilent = action == FarmActionType.VIEW,
      )
    }
    return AntiFarmCheckResult.Allowed
  }

  private fun recordActionTimestamp(uid: String, action: FarmActionType, nowMs: Long) {
    val winKey = "win_${uid}_${action.firestoreKey}"
    val cntKey = "cnt_${uid}_${action.firestoreKey}"
    val lastKey = "last_${uid}_${action.firestoreKey}"
    val existingWin = store.getLong(winKey, 0L)
    if (existingWin == 0L || nowMs - existingWin >= DAY_WINDOW_MS) {
      store.putLong(winKey, nowMs)
      store.putInt(cntKey, 1)
    } else {
      store.putInt(cntKey, store.getInt(cntKey, 0) + 1)
    }
    store.putLong(lastKey, nowMs)
  }

  private fun hasSeenPost(uid: String, kind: String, postId: String): Boolean {
    return store.getStringSet("seen_${uid}_$kind").contains(postId)
  }

  private fun recordSeenPost(uid: String, kind: String, postId: String) {
    val key = "seen_${uid}_$kind"
    val updated = store.getStringSet(key).toMutableList()
    if (!updated.contains(postId)) {
      updated.add(postId)
      val trimmed = if (updated.size > MAX_TRACKED_IDS) {
        updated.takeLast(MAX_TRACKED_IDS)
      } else {
        updated
      }
      store.putStringSet(key, trimmed.toSet())
    }
  }
}

/**
 * Android runtime wrapper adding accessibility auto-clicker checks, monkey-test detection,
 * salted hardware fingerprint hashing, and SharedPreferences-backed quota persistence.
 */
class AntiFarmGuard(context: Context) {
  private val appContext = context.applicationContext
  private val policy = AntiFarmPolicy(
    store = SharedPrefsAntiFarmPersistence(
      appContext.getSharedPreferences("clipnest_anti_farm", Context.MODE_PRIVATE),
    ),
    automationDetector = { detectAutomationReason(appContext) },
  )

  fun deviceFingerprintHash(uid: String): String {
    val androidId = runCatching {
      Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
    }.getOrNull().orEmpty()
    val raw = "${androidId}|${Build.BRAND}|${Build.MODEL}|${Build.BOARD}|$uid|clipnest_farm_salt_v1"
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }.take(24)
  }

  /**
   * UID-independent hardware hash used to bind one physical device to a single ClipNest account.
   */
  fun stableDeviceIdHash(): String {
    val androidId = runCatching {
      Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
    }.getOrNull().orEmpty()
    val raw = "${androidId}|${Build.BRAND}|${Build.MODEL}|${Build.BOARD}|clipnest_device_lock_v1"
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }.take(32)
  }

  fun checkView(uid: String, postId: String, watchDurationMs: Long): AntiFarmCheckResult =
    policy.checkAndRecordView(uid, postId, watchDurationMs)

  fun markViewRecorded(uid: String, postId: String) = policy.markViewRecorded(uid, postId)

  fun checkLike(uid: String, postId: String, currentlyLiked: Boolean): AntiFarmCheckResult =
    policy.checkLike(uid, postId, currentlyLiked)

  fun markLikeRecorded(uid: String) = policy.markLikeRecorded(uid)

  fun shouldNotifyLike(uid: String, postId: String): Boolean = policy.shouldNotifyLike(uid, postId)

  fun checkComment(uid: String, postId: String, text: String): AntiFarmCheckResult =
    policy.checkComment(uid, postId, text)

  fun markCommentRecorded(uid: String, postId: String, text: String) =
    policy.markCommentRecorded(uid, postId, text)

  fun checkShare(uid: String, postId: String): AntiFarmCheckResult = policy.checkShare(uid, postId)

  fun markShareRecorded(uid: String, postId: String) = policy.markShareRecorded(uid, postId)

  fun normalizeComment(raw: String): String = policy.normalizeComment(raw)

  private fun detectAutomationReason(context: Context): String? {
    if (ActivityManager.isUserAMonkey()) {
      return "monkey_automation"
    }
    val accessibilityManager =
      context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return null
    if (!accessibilityManager.isEnabled) return null

    val enabledServices = runCatching {
      accessibilityManager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
    }.getOrNull().orEmpty()

    for (service in enabledServices) {
      val serviceId = service.id?.lowercase().orEmpty()
      val pkgName = service.resolveInfo?.serviceInfo?.packageName?.lowercase().orEmpty()
      val combined = "$serviceId $pkgName"
      if (ALLOWLISTED_ACCESSIBILITY_KEYWORDS.any { combined.contains(it) }) {
        continue
      }
      if (AUTO_CLICKER_PACKAGE_KEYWORDS.any { combined.contains(it) }) {
        return "auto_clicker_service"
      }
    }
    return null
  }

  companion object {
    private val ALLOWLISTED_ACCESSIBILITY_KEYWORDS = listOf(
      "talkback",
      "switchaccess",
      "voiceaccess",
      "braille",
      "magnification",
      "selecttospeak",
      "soundamplifier",
      "marvin",
      "google.android.accessibility",
    )

    private val AUTO_CLICKER_PACKAGE_KEYWORDS = listOf(
      "autoclick",
      "auto_click",
      "auto.click",
      "clicker",
      "macro",
      "repetitouch",
      "freps",
      "ankulua",
      "tasker",
      "automate",
      "tapper",
      "auto_tap",
      "autotap",
      "opautoclicker",
      "clickassistant",
      "quicktouch",
    )
  }
}
