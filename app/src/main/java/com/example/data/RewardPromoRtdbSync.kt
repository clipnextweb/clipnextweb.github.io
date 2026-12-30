package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import kotlinx.coroutines.tasks.await
import java.util.Locale

data class UserPromoterRewardSchedule(
  val enabled: Boolean = false,
  val dateText: String = "",
  val dayName: String = "",
  val timeText: String = "",
  val targetTimeMs: Long = 0L,
  val englishNote: String = "",
  val banglaNote: String = "",
  val legacySingleReward: String = "",
  val updatedAt: Long = 0L,
) {
  fun isActive(): Boolean = enabled && targetTimeMs > 0L

  fun isRewardUnlocked(nowMs: Long): Boolean = isActive() && nowMs >= targetTimeMs
}

data class UserSecretReward(
  val targetUserId: String = "",
  val videoLink: String = "",
  val rewardValue: String = "",
  val message: String = "",
  val updatedAtMs: Long = 0L,
)

object RewardPromoRtdbSync {
  private const val TAG = "RewardPromoRtdbSync"
  private const val SHARED_APP_NAME = "clipnest_shared_e05a1"
  private const val PATH_PROMOTERS = "clipnest/promoters"
  private const val PATH_PROMOTER_SCHEDULE = "clipnest/promoter_schedule"
  private const val PATH_PROMOTER_USER_REWARDS = "clipnest/promoter_user_rewards"
  private const val PATH_REWARD_USER_REWARDS = "clipnest/reward_user_rewards"
  private const val PATH_GROUP_ACTIVITY = "clipnest/group_activity"
  private const val PATH_SECRET_REWARDS = "clipnest/secret_rewards"

  fun sanitizeFirebaseKey(raw: String): String {
    val trimmed = raw.trim().ifBlank { "unknown" }
    return trimmed.replace(Regex("[.#\\$\\[\\]/\\s]+"), "_").take(120)
  }

  fun isSafeHttpLink(raw: String): Boolean {
    val trimmed = raw.trim()
    return trimmed.startsWith("https://", ignoreCase = true) ||
      trimmed.startsWith("http://", ignoreCase = true)
  }

  private fun ensureDatabase(context: Context): FirebaseDatabase? =
    runCatching {
      val appCtx = context.applicationContext
      val dbUrl = appCtx.getString(R.string.shared_firebase_database_url)
      val sharedApp =
        FirebaseApp.getApps(appCtx).firstOrNull { it.name == SHARED_APP_NAME }
          ?: FirebaseApp.initializeApp(
            appCtx,
            FirebaseOptions.Builder()
              .setApiKey(appCtx.getString(R.string.shared_firebase_api_key))
              .setApplicationId(appCtx.getString(R.string.shared_firebase_app_id))
              .setProjectId(appCtx.getString(R.string.shared_firebase_project_id))
              .setDatabaseUrl(dbUrl)
              .setStorageBucket(appCtx.getString(R.string.shared_firebase_storage_bucket))
              .setGcmSenderId(appCtx.getString(R.string.shared_firebase_sender_id))
              .build(),
            SHARED_APP_NAME,
          )
      FirebaseDatabase.getInstance(sharedApp, dbUrl)
    }.onFailure { err ->
      Log.w(TAG, "Shared RTDB unavailable", err)
    }.getOrNull()

  /**
   * Registers a user's own 4-character promo code under clipnest/promoters/{promoCode},
   * and if they entered another promoter's promo code, adds them to that promoter's referrals list.
   */
  fun syncPromoterOnboarding(
    context: Context,
    userId: String,
    displayName: String,
    username: String,
    email: String = "",
    data: ProfileOnboardingData,
  ) {
    val db = ensureDatabase(context) ?: return
    val now = System.currentTimeMillis()
    val safeName = displayName.trim().ifBlank { "ClipNest User" }.take(80)
    val safeUser = username.trim().removePrefix("@").take(40)

    val myCode = data.myPromoCode.trim().uppercase(Locale.US)
    if (myCode.length == 4 && data.workRole?.getsPromoCode == true) {
      val promoterUpdates =
        mapOf(
          "promoCode" to myCode,
          "userId" to userId.trim(),
          "displayName" to safeName,
          "username" to safeUser,
          "email" to email.trim().take(160),
          "workRole" to (data.workRole.key),
          "approvalStatus" to data.approvalStatus,
          "updatedAtMs" to now,
        )
      db.getReference(PATH_PROMOTERS)
        .child(myCode)
        .updateChildren(promoterUpdates)
        .addOnFailureListener { Log.w(TAG, "Failed registering promoter $myCode", it) }
    }

    val refCode = data.referredPromoCode.trim().uppercase(Locale.US)
    if (refCode.length == 4 && refCode != myCode) {
      val refUserKey = sanitizeFirebaseKey(userId.ifBlank { safeUser.ifBlank { "guest_$now" } })
      val refNode = db.getReference(PATH_PROMOTERS).child(refCode)
      val referralPayload =
        mapOf(
          "userId" to userId.trim(),
          "displayName" to safeName,
          "username" to safeUser,
          "savedAtMs" to now,
        )
      refNode.child("referrals").child(refUserKey).setValue(referralPayload)
        .addOnSuccessListener {
          // Safely keep referralCount synced with children count
          refNode.child("referralCount").runTransaction(
            object : Transaction.Handler {
              override fun doTransaction(currentData: MutableData): Transaction.Result {
                val cur = currentData.getValue(Long::class.java) ?: 0L
                currentData.value = cur + 1L
                return Transaction.success(currentData)
              }

              override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?,
              ) = Unit
            },
          )
        }
        .addOnFailureListener { Log.w(TAG, "Failed saving referral under $refCode", it) }
    }
  }

  /**
   * Syncs the user's activity stats silently so Admin can rank A/B/C/D groups fairly.
   */
  fun syncGroupActivity(
    context: Context,
    userId: String,
    displayName: String,
    username: String,
    followerCount: Long,
    groupCode: String,
    uploadsCount: Long,
    dailyUploads: Long,
    totalViews: Long,
    boostCount: Long,
    timeSpentMinutes: Long,
  ) {
    if (userId.isBlank() || groupCode.isBlank()) return
    val db = ensureDatabase(context) ?: return
    val key = sanitizeFirebaseKey(userId)
    val payload =
      mapOf(
        "userId" to userId.trim(),
        "displayName" to displayName.trim().ifBlank { "ClipNest User" }.take(80),
        "username" to username.trim().removePrefix("@").take(40),
        "groupCode" to groupCode.trim().uppercase(Locale.US),
        "followerCount" to followerCount.coerceAtLeast(0L),
        "uploadsCount" to uploadsCount.coerceAtLeast(0L),
        "dailyUploads" to dailyUploads.coerceAtLeast(0L),
        "totalViews" to totalViews.coerceAtLeast(0L),
        "boostCount" to boostCount.coerceAtLeast(0L),
        "timeSpentMinutes" to timeSpentMinutes.coerceAtLeast(0L),
        "updatedAtMs" to System.currentTimeMillis(),
      )
    db.getReference(PATH_GROUP_ACTIVITY)
      .child(key)
      .updateChildren(payload)
      .addOnFailureListener { Log.w(TAG, "Failed syncing group activity for $key", it) }
  }

  /**
   * Fetches ONLY this single user's assigned reward string for their group.
   * No bucket index, no split count, and no other user's reward is ever read.
   */
  suspend fun fetchMyGroupReward(
    context: Context,
    groupCode: String,
    userId: String,
  ): String? {
    val cleanGroup = groupCode.trim().uppercase(Locale.US)
    if (cleanGroup !in RewardGroupSchedule.VALID_CODES || userId.isBlank()) return null
    val db = ensureDatabase(context) ?: return null
    val uKey = sanitizeFirebaseKey(userId)
    return runCatching {
      val snap = db.getReference(PATH_REWARD_USER_REWARDS).child(cleanGroup).child(uKey).get().await()
      snap.child("reward").getValue(String::class.java)?.trim()?.takeIf { it.isNotBlank() }
    }.getOrNull()
  }

  /**
   * Fetches the Promoter List reward schedule metadata (never other promoters' rewards).
   */
  suspend fun fetchPromoterSchedule(context: Context): UserPromoterRewardSchedule? {
    val db = ensureDatabase(context) ?: return null
    return runCatching {
      val snap = db.getReference(PATH_PROMOTER_SCHEDULE).get().await()
      if (!snap.exists()) return@runCatching null
      UserPromoterRewardSchedule(
        enabled = snap.child("enabled").getValue(Boolean::class.java) ?: false,
        dateText = snap.child("dateText").getValue(String::class.java).orEmpty(),
        dayName = snap.child("dayName").getValue(String::class.java).orEmpty(),
        timeText = snap.child("timeText").getValue(String::class.java).orEmpty(),
        targetTimeMs = snap.child("targetTimeMs").getValue(Long::class.java) ?: 0L,
        englishNote = snap.child("englishNote").getValue(String::class.java).orEmpty(),
        banglaNote = snap.child("banglaNote").getValue(String::class.java).orEmpty(),
        legacySingleReward = snap.child("rewardLinkOrCode").getValue(String::class.java).orEmpty().trim(),
        updatedAt = snap.child("updatedAt").getValue(Long::class.java) ?: 0L,
      )
    }.getOrNull()
  }

  /**
   * Fetches ONLY this promoter's assigned reward string (keyed by their 4-char promoCode).
   * Must only be called when nowMs >= schedule.targetTimeMs.
   */
  suspend fun fetchMyPromoterReward(context: Context, promoCode: String): String? {
    val cleanCode = promoCode.trim().uppercase(Locale.US)
    if (cleanCode.length != 4) return null
    val db = ensureDatabase(context) ?: return null
    return runCatching {
      val snap = db.getReference(PATH_PROMOTER_USER_REWARDS).child(cleanCode).get().await()
      snap.child("reward").getValue(String::class.java)?.trim()?.takeIf { it.isNotBlank() }
    }.getOrNull()
  }

  /**
   * Fetches ONLY this signed-in user's private Secret Reward from clipnest/secret_rewards/{key}.
   * Never lists or reads the parent collection, and verifies targetUserId matches this user.
   */
  suspend fun fetchMySecretReward(
    context: Context,
    userId: String,
    username: String,
  ): UserSecretReward? {
    val cleanUid = userId.trim()
    val cleanUser = username.trim().removePrefix("@").trim()
    val candidateKeys = buildList {
      if (cleanUid.isNotBlank() && !cleanUid.equals("guest", ignoreCase = true)) {
        add(sanitizeFirebaseKey(cleanUid))
      }
      if (cleanUser.isNotBlank() && !cleanUser.equals("clipnest_user", ignoreCase = true)) {
        val uKey = sanitizeFirebaseKey(cleanUser)
        if (uKey !in this) add(uKey)
        val uLowerKey = sanitizeFirebaseKey(cleanUser.lowercase(Locale.US))
        if (uLowerKey !in this) add(uLowerKey)
      }
    }
    if (candidateKeys.isEmpty()) return null
    val db = ensureDatabase(context) ?: return null
    return runCatching {
      for (key in candidateKeys) {
        val snap = db.getReference(PATH_SECRET_REWARDS).child(key).get().await()
        if (!snap.exists()) continue
        val targetId = snap.child("targetUserId").getValue(String::class.java).orEmpty().trim().removePrefix("@")
        val videoLink = snap.child("videoLink").getValue(String::class.java).orEmpty().trim()
        val rewardValue = snap.child("rewardValue").getValue(String::class.java).orEmpty().trim()
        val message = snap.child("message").getValue(String::class.java).orEmpty().trim()
        val updatedAtMs = snap.child("updatedAtMs").getValue(Long::class.java) ?: 0L
        if (rewardValue.isBlank()) continue
        val matchesUid = cleanUid.isNotBlank() && !cleanUid.equals("guest", ignoreCase = true) && targetId == cleanUid
        val matchesUser =
          cleanUser.isNotBlank() &&
            !cleanUser.equals("clipnest_user", ignoreCase = true) &&
            targetId.equals(cleanUser, ignoreCase = true)
        if (matchesUid || matchesUser) {
          return@runCatching UserSecretReward(
            targetUserId = targetId,
            videoLink = videoLink,
            rewardValue = rewardValue,
            message = message,
            updatedAtMs = updatedAtMs,
          )
        }
      }
      null
    }.getOrNull()
  }
}
