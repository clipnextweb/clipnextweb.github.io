package com.example.data

import android.content.Context

enum class ProfileWorkRole(
  val key: String,
  val title: String,
  val description: String,
  val getsPromoCode: Boolean,
) {
  CREATOR(
    key = "CREATOR",
    title = "Content Creator Only",
    description = "Do you want to earn rewards only as a Content Creator?",
    getsPromoCode = false,
  ),
  PROMOTER(
    key = "PROMOTER",
    title = "ClipNest Promoter Only",
    description =
      "Do you want to earn rewards by promoting ClipNest videos on Facebook, YouTube, TikTok, Likee, Instagram, X (Twitter), WhatsApp, IMO, Telegram, Snapchat, Threads, or Pinterest?",
    getsPromoCode = true,
  ),
  BOTH(
    key = "BOTH",
    title = "Content Creator & Promoter (Double Reward)",
    description =
      "Do you want to work as both a Content Creator and ClipNest Promoter to earn double rewards?",
    getsPromoCode = true,
  );

  companion object {
    fun fromKey(key: String?): ProfileWorkRole? = entries.firstOrNull { it.key == key }
  }
}

data class ProfileOnboardingData(
  val locked: Boolean = false,
  val lockedAtMs: Long = 0L,
  val heardFrom: String = "",
  val referredPromoCode: String = "",
  val workRole: ProfileWorkRole? = null,
  val categories: Set<String> = emptySet(),
  val shareOwnVideos: Boolean = false,
  val sharePublicVideos: Boolean = false,
  val termsChoice: String = "", // "YES" | "NO" | ""
  val finalAgreed: Boolean = false,
  val approvalStatus: String = "", // "APPROVED" | "NOT_APPROVED"
  val myPromoCode: String = "",
)

object ProfileOnboardingDefaults {
  val heardFromOptions = listOf(
    "Facebook",
    "YouTube",
    "TikTok",
    "Likee",
    "Instagram",
    "WhatsApp",
    "IMO",
    "Telegram",
    "X (Twitter)",
    "Snapchat",
    "Threads",
    "Pinterest",
    "Reddit",
    "Friend / Family",
    "Google Search",
    "Other",
  )

  val youtubeCategories = listOf(
    "Music",
    "Gaming",
    "Entertainment",
    "News & Politics",
    "Sports",
    "Education",
    "Science & Technology",
    "Howto & Style",
    "Comedy",
    "Film & Animation",
    "People & Blogs",
    "Pets & Animals",
    "Travel & Events",
    "Autos & Vehicles",
    "Nonprofits & Activism",
    "Shorts / Reels",
    "Cooking & Food",
    "Islamic & Spiritual",
  )

  const val TERMS_TEXT_BN =
    "On ClipNest, you can earn rewards through daily activity — watching videos, uploading videos, and spending time in the app. " +
      "ClipNest does not offer monthly or yearly rewards. " +
      "Reward groups are assigned based on your activity, video views, uploads, and time spent on ClipNest, and rewards are distributed per group. " +
      "Smaller creators receive smaller rewards and larger creators receive larger rewards. " +
      "The same rule applies to promoters — smaller promoters receive smaller rewards and larger promoters receive larger rewards."

  /**
   * Generates a deterministic, unique 4-character alphanumeric promo code entirely inside app code.
   * No server token or network call is required.
   */
  fun generateLocalPromoCode4(seedInput: String): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val raw = "clipnest_promo_v1:${seedInput.trim().lowercase().ifBlank { "guest" }}"
    var h1 = 0x811c9dc5.toInt()
    var h2 = 0x9e3779b9.toInt()
    for (ch in raw) {
      val c = ch.code
      h1 = (h1 xor c) * 0x01000193
      h2 = (h2 xor (c + 31)) * 0x85ebca6b.toInt()
    }
    return buildString(4) {
      append(alphabet[h1 and 31])
      append(alphabet[(h1 ushr 5) and 31])
      append(alphabet[h2 and 31])
      append(alphabet[(h2 ushr 5) and 31])
    }
  }
}

class ProfileOnboardingStore(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private fun keyFor(userId: String, field: String): String {
    val safeId = userId.trim().ifBlank { "guest" }
    return "ob_${safeId}_$field"
  }

  fun load(userId: String): ProfileOnboardingData? {
    val isLocked = prefs.getBoolean(keyFor(userId, "locked"), false)
    if (!isLocked) return null
    val rawCats = prefs.getStringSet(keyFor(userId, "categories"), emptySet()).orEmpty()
    return ProfileOnboardingData(
      locked = true,
      lockedAtMs = prefs.getLong(keyFor(userId, "locked_at"), 0L),
      heardFrom = prefs.getString(keyFor(userId, "heard_from"), "").orEmpty(),
      referredPromoCode = prefs.getString(keyFor(userId, "ref_promo"), "").orEmpty(),
      workRole = ProfileWorkRole.fromKey(prefs.getString(keyFor(userId, "work_role"), null)),
      categories = rawCats.toSet(),
      shareOwnVideos = prefs.getBoolean(keyFor(userId, "share_own"), false),
      sharePublicVideos = prefs.getBoolean(keyFor(userId, "share_public"), false),
      termsChoice = prefs.getString(keyFor(userId, "terms_choice"), "").orEmpty(),
      finalAgreed = prefs.getBoolean(keyFor(userId, "final_agreed"), false),
      approvalStatus = prefs.getString(keyFor(userId, "approval_status"), "").orEmpty(),
      myPromoCode = prefs.getString(keyFor(userId, "my_promo"), "").orEmpty(),
    )
  }

  /**
   * Saves and permanently locks the onboarding answers for this userId.
   * Once locked, subsequent calls return the existing locked record unchanged.
   */
  fun saveLocked(
    userId: String,
    draft: ProfileOnboardingData,
    promoSeed: String = userId,
  ): ProfileOnboardingData {
    load(userId)?.let { existing ->
      if (existing.locked) return existing
    }
    val role = draft.workRole
    val promoCode =
      if (role?.getsPromoCode == true) {
        ProfileOnboardingDefaults.generateLocalPromoCode4(promoSeed)
      } else {
        ""
      }
    val approval =
      if (draft.termsChoice == "YES" && draft.finalAgreed) "APPROVED" else "NOT_APPROVED"
    val cleanRef =
      draft.referredPromoCode.trim().uppercase().replace(Regex("[^A-Z0-9]"), "").take(4)
    val lockedRecord =
      draft.copy(
        locked = true,
        lockedAtMs = System.currentTimeMillis(),
        referredPromoCode = cleanRef,
        approvalStatus = approval,
        myPromoCode = promoCode,
      )
    prefs
      .edit()
      .putBoolean(keyFor(userId, "locked"), true)
      .putLong(keyFor(userId, "locked_at"), lockedRecord.lockedAtMs)
      .putString(keyFor(userId, "heard_from"), lockedRecord.heardFrom)
      .putString(keyFor(userId, "ref_promo"), lockedRecord.referredPromoCode)
      .putString(keyFor(userId, "work_role"), lockedRecord.workRole?.key.orEmpty())
      .putStringSet(keyFor(userId, "categories"), lockedRecord.categories.toSet())
      .putBoolean(keyFor(userId, "share_own"), lockedRecord.shareOwnVideos)
      .putBoolean(keyFor(userId, "share_public"), lockedRecord.sharePublicVideos)
      .putString(keyFor(userId, "terms_choice"), lockedRecord.termsChoice)
      .putBoolean(keyFor(userId, "final_agreed"), lockedRecord.finalAgreed)
      .putString(keyFor(userId, "approval_status"), lockedRecord.approvalStatus)
      .putString(keyFor(userId, "my_promo"), lockedRecord.myPromoCode)
      .commit()
    return lockedRecord
  }

  companion object {
    private const val PREFS_NAME = "clipnest_profile_onboarding"
  }
}
