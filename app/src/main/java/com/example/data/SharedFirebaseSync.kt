package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.Timestamp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

class SharedFirebaseSync(
  context: Context,
  private val nowProvider: () -> Long = { System.currentTimeMillis() },
) {
  private val appContext = context.applicationContext
  private val projectId = appContext.getString(R.string.shared_firebase_project_id)
  private val databaseUrl = appContext.getString(R.string.shared_firebase_database_url)
  private val dynamicServerStore = DynamicServerArrayStore(appContext)
  private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val refreshMutex = Mutex()
  private val dynamicCheckMutex = Mutex()

  @Volatile private var isAssigningRoundRobin = false
  @Volatile private var lastDynamicServerCheckMs: Long = 0L

  private val _configMeta = MutableStateFlow(readCachedConfigMeta())
  private val _adSlots = MutableStateFlow(readCachedAdSlots())
  private val _adminAdScripts = MutableStateFlow(readCachedAdScripts())
  private val _videoControl = MutableStateFlow(readCachedVideoControl())
  private val _userAdControl = MutableStateFlow(readCachedUserAdControl())
  private val _cacheControl = MutableStateFlow(readCachedCacheControl())
  private val _promotedVideos = MutableStateFlow(readCachedPromotedVideos())
  private val _metaTagControl = MutableStateFlow(readCachedMetaTagControl())
  private val _coinBoostControl = MutableStateFlow(readCachedCoinBoostControl())
  private val _rewardClaimControl = MutableStateFlow(readCachedRewardClaimControl())
  private val _rewardSchedules = MutableStateFlow(readCachedRewardSchedules())
  private val _directLinks = MutableStateFlow(readCachedDirectLinks())
  private val _boostedVideos = MutableStateFlow(readCachedBoostedVideos())
  private val _moderationState = MutableStateFlow(readCachedModerationState())
  private val _remotePosts = MutableStateFlow(readCachedRemotePosts())
  private val _promoBonusCoinsMap = MutableStateFlow<Map<String, Long>>(emptyMap())

  @Volatile private var latestModerationState: AdminModerationState = _moderationState.value

  val dynamicServersArray: StateFlow<List<DynamicServerConfig>> = dynamicServerStore.servers
  val assignedDynamicServerId: StateFlow<String?> = dynamicServerStore.assignedServerId

  init {
    ensureProjectCacheNamespace()
    val cachedActive = dynamicServerStore.servers.value.filter { it.enabled && it.isValidConfig() }
    if (cachedActive.isNotEmpty()) {
      ensureRoundRobinAssignment(cachedActive)
    }
    syncScope.launch {
      refreshConfigIfExpired(forceCheckConfigMeta = true)
    }
  }

  fun currentConfigVersion(): Long = _configMeta.value.configVersion

  fun currentModerationState(): AdminModerationState = latestModerationState

  fun observeAdSlots(): Flow<List<AdSlotConfig>> {
    triggerBackgroundRefreshIfExpired()
    return _adSlots.asStateFlow()
  }

  fun observeAdminAdScripts(): Flow<List<AdminAdScriptItem>> {
    triggerBackgroundRefreshIfExpired()
    return _adminAdScripts.asStateFlow()
  }

  fun observeVideoControlConfig(): Flow<VideoControlConfig> {
    triggerBackgroundRefreshIfExpired()
    return _videoControl.asStateFlow()
  }

  fun currentCacheControl(): CacheControlConfig = _cacheControl.value

  fun currentCacheTtlMs(): Long = _cacheControl.value.ttlMillis()

  fun currentMaxReadPerCacheFetch(): Int = _cacheControl.value.effectiveReadLimit()

  fun observeUserAdControlConfig(): Flow<UserAdControlConfig> {
    triggerBackgroundRefreshIfExpired()
    return _userAdControl.asStateFlow()
  }

  fun observeCacheControlConfig(): Flow<CacheControlConfig> {
    triggerBackgroundRefreshIfExpired()
    return _cacheControl.asStateFlow()
  }

  fun currentPromotedVideos(): List<PromotedVideoItem> = _promotedVideos.value

  fun observePromotedVideos(): Flow<List<PromotedVideoItem>> {
    triggerBackgroundRefreshIfExpired()
    return _promotedVideos.asStateFlow()
  }

  fun observeMetaTagControlConfig(): Flow<MetaTagControlConfig> {
    triggerBackgroundRefreshIfExpired()
    return _metaTagControl.asStateFlow()
  }

  fun currentCoinBoostControl(): CoinBoostControlConfig = _coinBoostControl.value

  fun observeCoinBoostControlConfig(): Flow<CoinBoostControlConfig> {
    triggerBackgroundRefreshIfExpired()
    return _coinBoostControl.asStateFlow()
  }

  private fun sanitizePromoUserKey(userId: String): String =
    userId.trim().replace(Regex("[.#\\$\\[\\]/\\s]+"), "_").take(120)

  private fun readLocalPromoBonusBalance(userId: String): Long {
    if (userId.isBlank()) return 0L
    val prefs = appContext.getSharedPreferences(PROMO_BONUS_PREFS, Context.MODE_PRIVATE)
    return prefs.getLong("bal_${sanitizePromoUserKey(userId)}", 0L).coerceAtLeast(0L)
  }

  private fun isLocalPromoBonusClaimed(userId: String): Boolean {
    if (userId.isBlank()) return false
    val prefs = appContext.getSharedPreferences(PROMO_BONUS_PREFS, Context.MODE_PRIVATE)
    return prefs.getBoolean("claimed_${sanitizePromoUserKey(userId)}", false)
  }

  private fun saveLocalPromoBonusState(userId: String, claimed: Boolean, remaining: Long, promoCode: String) {
    if (userId.isBlank()) return
    val key = sanitizePromoUserKey(userId)
    val safeRemaining = remaining.coerceAtLeast(0L)
    appContext
      .getSharedPreferences(PROMO_BONUS_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putBoolean("claimed_$key", claimed)
      .putLong("bal_$key", safeRemaining)
      .putString("code_$key", promoCode)
      .apply()
    _promoBonusCoinsMap.value = _promoBonusCoinsMap.value + (key to safeRemaining)
  }

  fun currentPromoBonusCoins(userId: String): Long {
    if (userId.isBlank()) return 0L
    val key = sanitizePromoUserKey(userId)
    return _promoBonusCoinsMap.value[key] ?: readLocalPromoBonusBalance(userId)
  }

  fun observePromoBonusCoins(userId: String): Flow<Long> {
    if (userId.isBlank()) return kotlinx.coroutines.flow.flowOf(0L)
    val key = sanitizePromoUserKey(userId)
    val localBal = readLocalPromoBonusBalance(userId)
    if (key !in _promoBonusCoinsMap.value) {
      _promoBonusCoinsMap.value = _promoBonusCoinsMap.value + (key to localBal)
    }
    syncScope.launch { refreshPromoBonusFromRtdb(userId) }
    return _promoBonusCoinsMap.asStateFlow().map { map -> map[key] ?: localBal }
  }

  suspend fun refreshPromoBonusFromRtdb(userId: String) {
    if (userId.isBlank()) return
    val db = ensurePrimaryDatabase() ?: return
    val key = sanitizePromoUserKey(userId)
    runCatching {
      val snap = db.getReference(PATH_PROMO_BONUS_CLAIMS).child(key).get().await()
      if (snap.exists()) {
        val granted = (snap.child("coinsGranted").getValue(Long::class.java) ?: 0L).coerceAtLeast(0L)
        if (granted > 0L) {
          val remaining =
            (snap.child("coinsRemaining").getValue(Long::class.java) ?: 0L)
              .coerceIn(0L, granted)
          val code = snap.child("promoCode").getValue(String::class.java).orEmpty()
          saveLocalPromoBonusState(userId, claimed = true, remaining = remaining, promoCode = code)
        }
      }
    }
  }

  suspend fun claimPromoCodeBonusIfEligible(
    userId: String,
    referredPromoCode: String,
    myPromoCode: String,
  ): Long {
    val cleanUser = userId.trim()
    val cleanRef = referredPromoCode.trim().uppercase(Locale.US)
    val cleanMine = myPromoCode.trim().uppercase(Locale.US)
    val bonus = currentCoinBoostControl().sanitized().promoCodeBonusCoins.toLong()
    if (cleanUser.isBlank() || cleanUser.equals("guest", ignoreCase = true)) return 0L
    if (bonus <= 0L || cleanRef.length != 4 || cleanRef == cleanMine) return 0L
    if (isLocalPromoBonusClaimed(cleanUser)) return 0L

    val key = sanitizePromoUserKey(cleanUser)
    val db = ensurePrimaryDatabase()
    if (db != null) {
      val existing =
        runCatching {
          db.getReference(PATH_PROMO_BONUS_CLAIMS).child(key).get().await()
        }.getOrNull()
      if (existing != null && existing.exists()) {
        val prevGranted = (existing.child("coinsGranted").getValue(Long::class.java) ?: 0L).coerceAtLeast(0L)
        val prevRem =
          (existing.child("coinsRemaining").getValue(Long::class.java) ?: 0L)
            .coerceIn(0L, prevGranted)
        val prevCode = existing.child("promoCode").getValue(String::class.java).orEmpty()
        if (prevGranted > 0L) {
          saveLocalPromoBonusState(cleanUser, claimed = true, remaining = prevRem, promoCode = prevCode)
          return 0L
        }
      }
    }

    saveLocalPromoBonusState(cleanUser, claimed = true, remaining = bonus, promoCode = cleanRef)
    if (db != null) {
      runCatching {
        db.getReference(PATH_PROMO_BONUS_CLAIMS)
          .child(key)
          .setValue(
            mapOf(
              "userId" to cleanUser,
              "promoCode" to cleanRef,
              "coinsGranted" to bonus,
              "coinsRemaining" to bonus,
              "claimedAtMs" to System.currentTimeMillis(),
            )
          )
          .await()
      }.onFailure { err ->
        Log.w(TAG, "Failed writing promo_bonus_claims/$key", err)
      }
    }
    return bonus
  }

  fun spendPromoBonusCoins(userId: String, amountToSpend: Long): Long {
    if (userId.isBlank() || amountToSpend <= 0L) return 0L
    val current = currentPromoBonusCoins(userId)
    if (current <= 0L) return 0L
    val deducted = current.coerceAtMost(amountToSpend)
    val remaining = (current - deducted).coerceAtLeast(0L)
    val key = sanitizePromoUserKey(userId)
    val prefs = appContext.getSharedPreferences(PROMO_BONUS_PREFS, Context.MODE_PRIVATE)
    val code = prefs.getString("code_$key", "").orEmpty()
    saveLocalPromoBonusState(userId, claimed = isLocalPromoBonusClaimed(userId), remaining = remaining, promoCode = code)
    syncScope.launch {
      val db = ensurePrimaryDatabase() ?: return@launch
      runCatching {
        db.getReference(PATH_PROMO_BONUS_CLAIMS)
          .child(key)
          .child("coinsRemaining")
          .setValue(remaining)
          .await()
      }.onFailure { err ->
        Log.w(TAG, "Failed updating promo bonus coinsRemaining for $key", err)
      }
    }
    return deducted
  }

  fun currentRewardClaimControl(): RewardClaimControlConfig = _rewardClaimControl.value

  fun observeRewardClaimControlConfig(): Flow<RewardClaimControlConfig> {
    triggerBackgroundRefreshIfExpired()
    return _rewardClaimControl.asStateFlow()
  }

  fun observeRewardSchedules(): Flow<Map<String, RewardGroupSchedule>> {
    triggerBackgroundRefreshIfExpired()
    return _rewardSchedules.asStateFlow()
  }

  fun observeDirectLinks(): Flow<List<DirectLinkAdItem>> {
    triggerBackgroundRefreshIfExpired()
    return _directLinks.asStateFlow()
  }

  fun observeBoostedVideos(): Flow<List<BoostedVideoRecord>> {
    triggerBackgroundRefreshIfExpired()
    return _boostedVideos.asStateFlow()
  }

  fun observeModerationState(): Flow<AdminModerationState> {
    triggerBackgroundRefreshIfExpired()
    return _moderationState.asStateFlow()
  }

  fun observeRemotePosts(): Flow<List<VideoPost>> {
    triggerBackgroundRefreshIfExpired()
    return _remotePosts.asStateFlow()
  }

  private fun triggerBackgroundRefreshIfExpired() {
    val now = nowProvider()
    if (!CacheTtlPolicy.shouldUseCache(lastConfigSyncTimestampMs(), now, currentCacheTtlMs())) {
      syncScope.launch {
        refreshConfigIfExpired(forceCheckConfigMeta = false)
      }
    }
  }

  suspend fun refreshConfigIfExpired(
    forceCheckConfigMeta: Boolean = false,
  ): RefreshOutcome = refreshMutex.withLock {
    val now = nowProvider()
    val lastSyncTs = lastConfigSyncTimestampMs()
    val hasCachedConfig = lastSyncTs > 0L
    val currentTtlMs = currentCacheTtlMs()

    if (!forceCheckConfigMeta && CacheTtlPolicy.shouldUseCache(lastSyncTs, now, currentTtlMs)) {
      val remSec = ((currentTtlMs - (now - lastSyncTs)).coerceAtLeast(1000L) / 1000L)
      return@withLock RefreshOutcome.ServedFromCache(remSec)
    }

    val db = ensurePrimaryDatabase()
    if (db == null) {
      return@withLock RefreshOutcome.OfflineFallback("Firebase unavailable")
    }

    return@withLock try {
      val metaSnap = db.getReference(PATH_CONFIG_META).get().await()
      val remoteVer = metaSnap.child("configVersion").getValue(Long::class.java) ?: 0L
      val remoteUpd = metaSnap.child("updatedAt").getValue(Long::class.java) ?: 0L
      val localMeta = _configMeta.value

      val versionChanged =
        !hasCachedConfig ||
          CacheTtlPolicy.shouldUpdateConfigForVersion(
            localVersion = localMeta.configVersion,
            localUpdatedAtMs = localMeta.updatedAtMs,
            remoteVersion = remoteVer,
            remoteUpdatedAtMs = remoteUpd,
          )

      if (versionChanged || (forceCheckConfigMeta && remoteVer == 0L && remoteUpd == 0L)) {
        fetchAndCacheAllDynamicConfig(db, remoteVer, remoteUpd, now)
        fetchAndCacheRemotePosts(now)
        saveConfigSyncTimestamp(now)
        saveCachedConfigMeta(ConfigVersionMeta(configVersion = remoteVer, updatedAtMs = remoteUpd))
        RefreshOutcome.RefreshedFromServer
      } else {
        // Always refresh tiny ad_slots/ad_scripts/dynamic_servers/video_promote when explicitly checking config_meta
        if (forceCheckConfigMeta) {
          fetchAndCacheDynamicServers(db, remoteVer, remoteUpd, now)
          fetchAndCacheAdSlotsAndScripts(db, now)
          fetchAndCachePromotedVideos(db, now)
          fetchAndCacheMetaTagControl(db, now)
          fetchAndCacheCoinBoostControl(db, now)
          fetchAndCacheRewardClaimControl(db, now)
          fetchAndCacheRewardSchedules(db, now)
          fetchAndCacheDirectLinks(db, now)
          fetchAndCacheBoostedVideos(db, now)
        }
        val activeTtlMs = currentCacheTtlMs()
        // Version unchanged: avoid redundant config downloads, only refresh remote_posts if expired
        if (!CacheTtlPolicy.shouldUseCache(readRemotePostsTimestampMs(), now, activeTtlMs)) {
          fetchAndCacheRemotePosts(now)
        }
        if (forceCheckConfigMeta && CacheTtlPolicy.shouldUseCache(lastSyncTs, now, activeTtlMs)) {
          val remSec = ((activeTtlMs - (now - lastSyncTs)).coerceAtLeast(1000L) / 1000L)
          RefreshOutcome.ServedFromCache(remSec)
        } else {
          saveConfigSyncTimestamp(now)
          dynamicServerStore.updateTimestampOnly(now)
          RefreshOutcome.RefreshedFromServer
        }
      }
    } catch (e: Exception) {
      Log.w(TAG, "Config refresh failed, falling back to local cache: ${e.message}")
      RefreshOutcome.OfflineFallback(e.localizedMessage ?: "Offline")
    }
  }

  suspend fun ensureFreshDynamicServers(maxAgeMs: Long = DYNAMIC_SERVER_CHECK_TTL_MS) {
    val now = nowProvider()
    if (lastDynamicServerCheckMs > 0L && (now - lastDynamicServerCheckMs) in 0L until maxAgeMs) {
      return
    }
    dynamicCheckMutex.withLock {
      val lockNow = nowProvider()
      if (lastDynamicServerCheckMs > 0L && (lockNow - lastDynamicServerCheckMs) in 0L until maxAgeMs) {
        return
      }
      val db = ensurePrimaryDatabase() ?: return
      withTimeoutOrNull(4_000L) {
        runCatching {
          val metaSnap = db.getReference(PATH_CONFIG_META).get().await()
          val remoteVer = metaSnap.child("configVersion").getValue(Long::class.java) ?: 0L
          val remoteUpd = metaSnap.child("updatedAt").getValue(Long::class.java) ?: 0L
          fetchAndCacheDynamicServers(db, remoteVer, remoteUpd, nowProvider())
        }.onFailure { err ->
          Log.w(TAG, "Failed quick refresh of dynamic_servers: ${err.message}")
        }
      }
    }
  }

  private suspend fun fetchAndCacheDynamicServers(
    db: FirebaseDatabase,
    configVersion: Long,
    serverUpdatedAtMs: Long,
    nowMs: Long,
  ) {
    val dynSnap = db.getReference(PATH_DYNAMIC_SERVERS).get().await()
    val dynList =
      if (!dynSnap.exists() || dynSnap.childrenCount == 0L) {
        emptyList()
      } else {
        dynSnap.children
          .mapNotNull { child ->
            val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
            if (id.isBlank()) return@mapNotNull null
            val order = child.child("order").getValue(Long::class.java) ?: 0L
            order to
              DynamicServerConfig(
                id = id.trim(),
                label = child.child("label").getValue(String::class.java).orEmpty().trim(),
                enabled = child.child("enabled").getValue(Boolean::class.java) ?: true,
                apiKey = child.child("apiKey").getValue(String::class.java).orEmpty().trim(),
                authDomain = child.child("authDomain").getValue(String::class.java).orEmpty().trim(),
                databaseUrl =
                  child.child("databaseUrl").getValue(String::class.java).orEmpty().trim().trimEnd('/'),
                projectId = child.child("projectId").getValue(String::class.java).orEmpty().trim(),
                storageBucket =
                  child.child("storageBucket").getValue(String::class.java).orEmpty().trim(),
                messagingSenderId =
                  child.child("messagingSenderId").getValue(String::class.java).orEmpty().trim(),
                appId = child.child("appId").getValue(String::class.java).orEmpty().trim(),
                measurementId =
                  child.child("measurementId").getValue(String::class.java).orEmpty().trim(),
              )
          }
          .sortedBy { it.first }
          .map { it.second }
      }
    dynamicServerStore.saveArray(
      list = dynList,
      configVersion = configVersion,
      serverUpdatedAtMs = serverUpdatedAtMs,
      timestampMs = nowMs,
    )
    lastDynamicServerCheckMs = nowMs
    ensureRoundRobinAssignment(dynList.filter { it.enabled && it.isValidConfig() })
  }

  private suspend fun fetchAndCacheAllDynamicConfig(
    db: FirebaseDatabase,
    configVersion: Long,
    serverUpdatedAtMs: Long,
    nowMs: Long,
  ) {
    fetchAndCacheDynamicServers(db, configVersion, serverUpdatedAtMs, nowMs)

    fetchAndCacheAdSlotsAndScripts(db, nowMs)

    val vcSnap = db.getReference(PATH_VIDEO_CONTROL).get().await()
    val nextVc =
      if (!vcSnap.exists()) {
        VideoControlConfig()
      } else {
        VideoControlConfig(
          limitEnabled = vcSnap.child("limitEnabled").getValue(Boolean::class.java) ?: false,
          dailyLimit = (vcSnap.child("dailyLimit").getValue(Long::class.java)?.toInt() ?: 5).coerceIn(1, 100),
          updatedAt = vcSnap.child("updatedAt").getValue(Long::class.java) ?: 0L,
        )
      }
    saveCachedVideoControl(nextVc, nowMs)

    val uacSnap = db.getReference(PATH_USER_AD_CONTROL).get().await()
    val nextUac =
      if (!uacSnap.exists()) {
        UserAdControlConfig()
      } else {
        UserAdControlConfig(
          longVideoDelaySeconds =
            uacSnap.child("longVideoDelaySeconds").getValue(Long::class.java)?.toInt()
              ?: UserAdControlConfig.DEFAULT_LONG_VIDEO_DELAY_SECONDS,
          reelDelaySeconds =
            uacSnap.child("reelDelaySeconds").getValue(Long::class.java)?.toInt()
              ?: UserAdControlConfig.DEFAULT_REEL_DELAY_SECONDS,
          updatedAt = uacSnap.child("updatedAt").getValue(Long::class.java) ?: 0L,
        ).sanitized()
      }
    saveCachedUserAdControl(nextUac, nowMs)

    val ccSnap = db.getReference(PATH_CACHE_CONTROL).get().await()
    val nextCc =
      if (!ccSnap.exists()) {
        CacheControlConfig()
      } else {
        CacheControlConfig(
          cacheIntervalMinutes =
            ccSnap.child("cacheIntervalMinutes").getValue(Long::class.java)?.toInt()
              ?: CacheControlConfig.DEFAULT_CACHE_INTERVAL_MINUTES,
          maxReadPerCacheFetch =
            ccSnap.child("maxReadPerCacheFetch").getValue(Long::class.java)?.toInt()
              ?: CacheControlConfig.DEFAULT_MAX_READ_PER_CACHE_FETCH,
          updatedAt = ccSnap.child("updatedAt").getValue(Long::class.java) ?: 0L,
        ).sanitized()
      }
    saveCachedCacheControl(nextCc, nowMs)
    fetchAndCachePromotedVideos(db, nowMs)
    fetchAndCacheMetaTagControl(db, nowMs)
    fetchAndCacheCoinBoostControl(db, nowMs)
    fetchAndCacheRewardClaimControl(db, nowMs)
    fetchAndCacheRewardSchedules(db, nowMs)
    fetchAndCacheDirectLinks(db, nowMs)
    fetchAndCacheBoostedVideos(db, nowMs)

    val modSnap = db.getReference(PATH_MODERATION).get().await()
    val deletedVideos =
      modSnap.child("deleted_videos").children.mapNotNull { child ->
        val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
        val postId = child.child("postId").getValue(String::class.java).orEmpty()
        val youtubeUrl = child.child("youtubeUrl").getValue(String::class.java).orEmpty()
        val youtubeVideoId = child.child("youtubeVideoId").getValue(String::class.java).orEmpty()
        if (id.isBlank() && postId.isBlank() && youtubeVideoId.isBlank() && youtubeUrl.isBlank()) {
          return@mapNotNull null
        }
        AdminDeletedVideoRule(
          id = id,
          postId = postId,
          youtubeUrl = youtubeUrl,
          youtubeVideoId = youtubeVideoId,
          targetUserId = child.child("targetUserId").getValue(String::class.java).orEmpty(),
          targetUsername = child.child("targetUsername").getValue(String::class.java).orEmpty(),
          reason = child.child("reason").getValue(String::class.java).orEmpty(),
          createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L,
        )
      }
    val deletedUsers =
      modSnap.child("deleted_users").children.mapNotNull { child ->
        val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
        val targetUserId = child.child("targetUserId").getValue(String::class.java).orEmpty()
        val targetUsername = child.child("targetUsername").getValue(String::class.java).orEmpty()
        if (targetUserId.isBlank() && targetUsername.isBlank()) return@mapNotNull null
        AdminDeletedUserRule(
          id = id,
          targetUserId = targetUserId,
          targetUsername = targetUsername,
          youtubeUrl = child.child("youtubeUrl").getValue(String::class.java).orEmpty(),
          reason = child.child("reason").getValue(String::class.java).orEmpty(),
          createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L,
        )
      }
    val deletedUserAds =
      modSnap.child("deleted_user_ads").children.mapNotNull { child ->
        val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
        val postId = child.child("postId").getValue(String::class.java).orEmpty()
        val youtubeUrl = child.child("youtubeUrl").getValue(String::class.java).orEmpty()
        val youtubeVideoId = child.child("youtubeVideoId").getValue(String::class.java).orEmpty()
        val targetUserId = child.child("targetUserId").getValue(String::class.java).orEmpty()
        val targetUsername = child.child("targetUsername").getValue(String::class.java).orEmpty()
        if (postId.isBlank() && youtubeVideoId.isBlank() && youtubeUrl.isBlank() &&
          targetUserId.isBlank() && targetUsername.isBlank()
        ) {
          return@mapNotNull null
        }
        AdminDeletedUserAdRule(
          id = id,
          postId = postId,
          youtubeUrl = youtubeUrl,
          youtubeVideoId = youtubeVideoId,
          targetUserId = targetUserId,
          targetUsername = targetUsername,
          reason = child.child("reason").getValue(String::class.java).orEmpty(),
          createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L,
        )
      }
    val nextMod = AdminModerationState(deletedVideos, deletedUsers, deletedUserAds)
    latestModerationState = nextMod
    saveCachedModerationState(nextMod, nowMs)
  }

  private suspend fun fetchAndCacheAdSlotsAndScripts(
    db: FirebaseDatabase,
    nowMs: Long,
  ) {
    val slotsSnap = db.getReference(PATH_AD_SLOTS).get().await()
    val defaults = defaultAdSlots()
    val parsedSlots =
      if (!slotsSnap.exists() || slotsSnap.childrenCount == 0L) {
        defaults
      } else {
        val remoteByPlacement = mutableMapOf<AdSlotPlacement, AdSlotConfig>()
        for (child in slotsSnap.children) {
          val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
          val placementRaw = child.child("placement").getValue(String::class.java).orEmpty()
          val placement =
            AdSlotPlacement.entries.firstOrNull { it.name == placementRaw || it.slotId == id }
              ?: continue
          val enabledVal = child.child("enabled").getValue(Boolean::class.java) ?: true
          val adTypeVal =
            AdSlotType.safeValueOf(child.child("adType").getValue(String::class.java)).name
          val admobUnitVal = child.child("admobNativeUnitId").getValue(String::class.java).orEmpty()
          val titleVal =
            child.child("title").getValue(String::class.java).orEmpty().ifBlank {
              placement.displayName
            }
          val urlVal = child.child("adUrl").getValue(String::class.java).orEmpty()
          val htmlVal = child.child("adHtml").getValue(String::class.java).orEmpty()
          val codeVal =
            child.child("slotCode").getValue(String::class.java).orEmpty().ifBlank {
              placement.slotCode
            }
          remoteByPlacement[placement] =
            AdSlotConfig(
              id = placement.slotId,
              placement = placement.name,
              title = titleVal,
              enabled = enabledVal,
              adType = adTypeVal,
              admobNativeUnitId = admobUnitVal,
              adUrl = urlVal,
              adHtml = htmlVal,
              slotCode = codeVal,
            )
        }
        defaults.map { base -> remoteByPlacement[base.resolvedPlacement()] ?: base }
      }
    saveCachedAdSlots(parsedSlots, nowMs)

    val scriptsSnap = db.getReference(PATH_ADMIN_AD_SCRIPTS).get().await()
    val parsedScripts =
      if (!scriptsSnap.exists() || scriptsSnap.childrenCount == 0L) {
        emptyList()
      } else {
        scriptsSnap.children
          .mapNotNull { child ->
            val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
            if (id.isBlank()) return@mapNotNull null
            val order = child.child("order").getValue(Long::class.java) ?: 0L
            order to
              AdminAdScriptItem(
                id = id,
                title = child.child("title").getValue(String::class.java).orEmpty(),
                enabled = child.child("enabled").getValue(Boolean::class.java) ?: true,
                scriptCode = child.child("scriptCode").getValue(String::class.java).orEmpty(),
              )
          }
          .sortedBy { it.first }
          .map { it.second }
      }
    saveCachedAdScripts(parsedScripts, nowMs)
  }

  private suspend fun fetchAndCachePromotedVideos(
    db: FirebaseDatabase,
    nowMs: Long,
  ) {
    val vpSnap = db.getReference(PATH_VIDEO_PROMOTE).get().await()
    val parsed =
      if (!vpSnap.exists() || vpSnap.childrenCount == 0L) {
        emptyList()
      } else {
        vpSnap.children
          .mapNotNull { child ->
            val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
            val link = child.child("videoLink").getValue(String::class.java).orEmpty().trim()
            if (id.isBlank() || link.isBlank()) return@mapNotNull null
            val order = child.child("order").getValue(Long::class.java) ?: 0L
            val ytId =
              child.child("youtubeVideoId").getValue(String::class.java).orEmpty().ifBlank {
                extractYouTubeVideoId(link).orEmpty()
              }
            val postId =
              child.child("postId").getValue(String::class.java).orEmpty().ifBlank {
                PromotedVideoMatcher.extractPostIdFromLink(link)
              }
            val createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L
            order to
              PromotedVideoItem(
                id = id,
                videoLink = link,
                youtubeVideoId = ytId,
                postId = postId,
                createdAtMs = createdAtMs,
              )
          }
          .sortedBy { it.first }
          .map { it.second }
      }
    saveCachedPromotedVideos(parsed, nowMs)
  }

  private suspend fun fetchAndCacheMetaTagControl(
    db: FirebaseDatabase,
    nowMs: Long,
  ) {
    val mtcSnap = db.getReference(PATH_META_TAG_CONTROL).get().await()
    val nextMtc =
      if (!mtcSnap.exists()) {
        MetaTagControlConfig()
      } else {
        MetaTagControlConfig(
          monetagBoxEnabled = mtcSnap.child("monetagBoxEnabled").getValue(Boolean::class.java) ?: true,
          adsterraBoxEnabled = mtcSnap.child("adsterraBoxEnabled").getValue(Boolean::class.java) ?: true,
          dailySaveLimitEnabled =
            mtcSnap.child("dailySaveLimitEnabled").getValue(Boolean::class.java) ?: false,
          dailySaveLimit =
            mtcSnap.child("dailySaveLimit").getValue(Long::class.java)?.toInt()
              ?: MetaTagControlConfig.DEFAULT_DAILY_SAVE_LIMIT,
          updatedAt = mtcSnap.child("updatedAt").getValue(Long::class.java) ?: 0L,
        ).sanitized()
      }
    saveCachedMetaTagControl(nextMtc, nowMs)
  }

  private suspend fun fetchAndCacheCoinBoostControl(
    db: FirebaseDatabase,
    nowMs: Long,
  ) {
    runCatching {
      val snap = db.getReference(PATH_COIN_BOOST_CONTROL).get().await()
      val next =
        if (!snap.exists()) {
          CoinBoostControlConfig()
        } else {
          CoinBoostControlConfig(
            enabled = snap.child("enabled").getValue(Boolean::class.java) ?: true,
            secondsPerCoin =
              snap.child("secondsPerCoin").getValue(Long::class.java)?.toInt()
                ?: CoinBoostControlConfig.DEFAULT_SECONDS_PER_COIN,
            coinsPerBoostStep =
              snap.child("coinsPerBoostStep").getValue(Long::class.java)?.toInt()
                ?: CoinBoostControlConfig.DEFAULT_COINS_PER_STEP,
            boostMinutesPerStep =
              snap.child("boostMinutesPerStep").getValue(Long::class.java)?.toInt()
                ?: CoinBoostControlConfig.DEFAULT_BOOST_MINUTES_PER_STEP,
            directLinkBoostMinutes =
              snap.child("directLinkBoostMinutes").getValue(Long::class.java)?.toInt()
                ?: CoinBoostControlConfig.DEFAULT_DIRECT_LINK_BOOST_MINUTES,
            maxBoostStepsPerPost =
              snap.child("maxBoostStepsPerPost").getValue(Long::class.java)?.toInt()
                ?: CoinBoostControlConfig.DEFAULT_MAX_STEPS,
            promoCodeBonusCoins =
              snap.child("promoCodeBonusCoins").getValue(Long::class.java)?.toInt()
                ?: CoinBoostControlConfig.DEFAULT_PROMO_CODE_BONUS_COINS,
            updatedAt = snap.child("updatedAt").getValue(Long::class.java) ?: 0L,
          ).sanitized()
        }
      saveCachedCoinBoostControl(next, nowMs)
    }
  }

  private suspend fun fetchAndCacheRewardClaimControl(
    db: FirebaseDatabase,
    nowMs: Long,
  ) {
    runCatching {
      val snap = db.getReference(PATH_REWARD_CLAIM_CONTROL).get().await()
      val next =
        if (!snap.exists()) {
          RewardClaimControlConfig()
        } else {
          RewardClaimControlConfig(
            minFollowersToJoin =
              snap.child("minFollowersToJoin").getValue(Long::class.java)
                ?: RewardClaimControlConfig.DEFAULT_MIN_FOLLOWERS_TO_JOIN,
            editProfileTermsText =
              snap.child("editProfileTermsText").getValue(String::class.java)
                ?.takeIf { it.isNotBlank() }
                ?: ProfileOnboardingDefaults.TERMS_TEXT_BN,
            updatedAt = snap.child("updatedAt").getValue(Long::class.java) ?: 0L,
          ).sanitized()
        }
      saveCachedRewardClaimControl(next, nowMs)
    }
  }

  private suspend fun fetchAndCacheRewardSchedules(
    db: FirebaseDatabase,
    nowMs: Long,
  ) {
    runCatching {
      val snap = db.getReference(PATH_REWARD_SCHEDULES).get().await()
      val parsed =
        if (!snap.exists() || snap.childrenCount == 0L) {
          emptyMap()
        } else {
          buildMap {
            for (code in RewardGroupSchedule.VALID_CODES) {
              val child = snap.child(code)
              if (!child.exists()) continue
              put(
                code,
                RewardGroupSchedule(
                  groupCode = code,
                  enabled = child.child("enabled").getValue(Boolean::class.java) ?: false,
                  dateText = child.child("dateText").getValue(String::class.java).orEmpty(),
                  dayName = child.child("dayName").getValue(String::class.java).orEmpty(),
                  timeText = child.child("timeText").getValue(String::class.java).orEmpty(),
                  targetTimeMs = child.child("targetTimeMs").getValue(Long::class.java) ?: 0L,
                  savedAtMs = child.child("savedAtMs").getValue(Long::class.java) ?: 0L,
                  entryLockUntilMs = child.child("entryLockUntilMs").getValue(Long::class.java) ?: 0L,
                  englishNote = child.child("englishNote").getValue(String::class.java).orEmpty(),
                  banglaNote = child.child("banglaNote").getValue(String::class.java).orEmpty(),
                  rewardLinkOrCode = child.child("rewardLinkOrCode").getValue(String::class.java).orEmpty(),
                  updatedAt = child.child("updatedAt").getValue(Long::class.java) ?: 0L,
                ).sanitized(),
              )
            }
          }
        }
      saveCachedRewardSchedules(parsed, nowMs)
    }
  }

  private suspend fun fetchAndCacheDirectLinks(
    db: FirebaseDatabase,
    nowMs: Long,
  ) {
    runCatching {
      val snap = db.getReference(PATH_DIRECT_LINKS).get().await()
      val parsed =
        if (!snap.exists() || snap.childrenCount == 0L) {
          emptyList()
        } else {
          snap.children
            .mapNotNull { child ->
              val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
              val url = child.child("url").getValue(String::class.java).orEmpty().trim()
              if (!DirectLinkValidator.isSafeHttpUrl(url)) return@mapNotNull null
              val order = child.child("order").getValue(Long::class.java) ?: 0L
              order to
                DirectLinkAdItem(
                  id = id.ifBlank { "dl_${order + 1}" },
                  title = child.child("title").getValue(String::class.java).orEmpty().ifBlank { "Direct Link" },
                  url = url,
                  enabled = child.child("enabled").getValue(Boolean::class.java) ?: true,
                  createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L,
                )
            }
            .sortedBy { it.first }
            .map { it.second }
        }
      saveCachedDirectLinks(parsed, nowMs)
    }
  }

  private suspend fun fetchAndCacheBoostedVideos(
    db: FirebaseDatabase,
    nowMs: Long,
  ) {
    runCatching {
      val snap = db.getReference(PATH_BOOSTED_VIDEOS).get().await()
      val parsed =
        if (!snap.exists() || snap.childrenCount == 0L) {
          emptyList()
        } else {
          snap.children.mapNotNull { child ->
            val postId = child.child("postId").getValue(String::class.java).orEmpty()
            val ytId = child.child("youtubeVideoId").getValue(String::class.java).orEmpty()
            val expiresMs = child.child("boostExpiresAtMs").getValue(Long::class.java) ?: 0L
            if (ytId.isBlank() || expiresMs <= nowMs) return@mapNotNull null
            BoostedVideoRecord(
              id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty(),
              postId = postId,
              youtubeVideoId = ytId,
              authorId = child.child("authorId").getValue(String::class.java).orEmpty(),
              boostExpiresAtMs = expiresMs,
            )
          }
        }
      saveCachedBoostedVideos(parsed, nowMs)
    }
  }

  fun syncBoostedVideo(post: VideoPost) {
    if (post.boostExpiresAtMillis <= System.currentTimeMillis()) return
    val db = ensurePrimaryDatabase() ?: return
    val payload =
      mapOf(
        "id" to post.id,
        "postId" to post.id,
        "youtubeVideoId" to post.youtubeVideoId,
        "authorId" to post.authorId,
        "boostExpiresAtMs" to post.boostExpiresAtMillis,
        "updatedAt" to System.currentTimeMillis(),
      )
    db.getReference(PATH_BOOSTED_VIDEOS).child(post.id).setValue(payload).addOnFailureListener { err ->
      Log.w(TAG, "Failed syncing boosted_videos entry for ${post.id}", err)
    }
    val updated = (_boostedVideos.value.filterNot { it.postId == post.id }) +
      BoostedVideoRecord(
        id = post.id,
        postId = post.id,
        youtubeVideoId = post.youtubeVideoId,
        authorId = post.authorId,
        boostExpiresAtMs = post.boostExpiresAtMillis,
      )
    saveCachedBoostedVideos(updated, System.currentTimeMillis())
  }

  private fun parseRtdbPostSnapshot(child: DataSnapshot): VideoPost? {
    val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
    val videoId = child.child("youtubeVideoId").getValue(String::class.java).orEmpty()
    if (id.isBlank() || videoId.isBlank()) return null
    val createdMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L
    val updatedMs = child.child("updatedAtMs").getValue(Long::class.java) ?: createdMs
    return VideoPost(
      id = id,
      authorId = child.child("authorId").getValue(String::class.java).orEmpty(),
      authorName =
        child.child("authorName").getValue(String::class.java).orEmpty().ifBlank {
          "ClipNest Creator"
        },
      authorPhotoUrl = child.child("authorPhotoUrl").getValue(String::class.java),
      authorUsername = child.child("authorUsername").getValue(String::class.java).orEmpty(),
      caption = child.child("caption").getValue(String::class.java).orEmpty(),
      youtubeUrl = child.child("youtubeUrl").getValue(String::class.java).orEmpty(),
      youtubeVideoId = videoId,
      postType =
        child.child("postType").getValue(String::class.java).orEmpty().ifBlank {
          PostType.VIDEO.name
        },
      userAdScript = child.child("userAdScript").getValue(String::class.java).orEmpty(),
      visibility =
        child.child("visibility").getValue(String::class.java).orEmpty().ifBlank {
          "public"
        },
      status = "published",
      hiddenReason = child.child("hiddenReason").getValue(String::class.java).orEmpty(),
      reportCount = child.child("reportCount").getValue(Long::class.java) ?: 0L,
      viewCount = child.child("viewCount").getValue(Long::class.java) ?: 0L,
      likeCount = child.child("likeCount").getValue(Long::class.java) ?: 0L,
      commentCount = child.child("commentCount").getValue(Long::class.java) ?: 0L,
      shareCount = child.child("shareCount").getValue(Long::class.java) ?: 0L,
      boostExpiresAtMillis = child.child("boostExpiresAtMillis").getValue(Long::class.java) ?: 0L,
      createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else Timestamp.now(),
      updatedAt = if (updatedMs > 0L) Timestamp(Date(updatedMs)) else Timestamp.now(),
    )
  }

  private suspend fun fetchAndCacheRemotePosts(nowMs: Long) {
    val activeServers = activeDynamicServers()
    val readLimit = currentMaxReadPerCacheFetch()
    val parsedMap = linkedMapOf<String, VideoPost>()
    val dbsToRead =
      if (activeServers.isNotEmpty()) {
        activeServers.mapNotNull(::ensureDynamicDatabase)
      } else if (dynamicServerStore.servers.value.isEmpty()) {
        listOfNotNull(ensurePrimaryDatabase())
      } else {
        emptyList()
      }
    for (db in dbsToRead) {
      withTimeoutOrNull(3_500L) {
        runCatching {
          val snap =
            db.getReference(PATH_POSTS)
              .orderByChild("createdAtMs")
              .limitToLast(readLimit)
              .get()
              .await()
          if (snap.exists()) {
            snap.children.forEach { child ->
              parseRtdbPostSnapshot(child)?.let { post ->
                if (!parsedMap.containsKey(post.id)) parsedMap[post.id] = post
              }
            }
          }
        }
      }
    }
    val promoted = currentPromotedVideos()
    if (promoted.isNotEmpty()) {
      promoted.forEach { promo ->
        val alreadyMatched = parsedMap.values.any { PromotedVideoMatcher.matchesPost(it, promo) }
        val targetPostId = promo.resolvedPostId()
        if (!alreadyMatched && targetPostId.isNotBlank()) {
          for (db in dbsToRead) {
            var found = false
            runCatching {
              val promoSnap = db.getReference(PATH_POSTS).child(targetPostId).get().await()
              if (promoSnap.exists()) {
                parseRtdbPostSnapshot(promoSnap)?.let {
                  parsedMap[it.id] = it
                  found = true
                }
              }
            }
            if (found) break
          }
        }
      }
    }
    val promotedPosts = parsedMap.values.filter { PromotedVideoMatcher.promotionIndex(it, promoted) >= 0 }
    val organicPosts =
      parsedMap.values
        .filter { PromotedVideoMatcher.promotionIndex(it, promoted) < 0 }
        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        .take(readLimit)
    val parsed = (promotedPosts + organicPosts).distinctBy { it.id }
    saveCachedRemotePosts(parsed, nowMs)
  }

  private fun ensurePrimaryDatabase(): FirebaseDatabase? =
    runCatching {
      val sharedApp =
        FirebaseApp.getApps(appContext).firstOrNull { it.name == SHARED_APP_NAME }
          ?: FirebaseApp.initializeApp(
            appContext,
            FirebaseOptions.Builder()
              .setApiKey(appContext.getString(R.string.shared_firebase_api_key))
              .setApplicationId(appContext.getString(R.string.shared_firebase_app_id))
              .setProjectId(projectId)
              .setDatabaseUrl(databaseUrl)
              .setStorageBucket(appContext.getString(R.string.shared_firebase_storage_bucket))
              .setGcmSenderId(appContext.getString(R.string.shared_firebase_sender_id))
              .build(),
            SHARED_APP_NAME,
          )
      FirebaseDatabase.getInstance(sharedApp, databaseUrl)
    }
      .onFailure { err ->
        Log.w(TAG, "Failed to initialize primary FirebaseApp ($projectId)", err)
      }
      .getOrNull()

  private fun ensureDynamicFirebaseApp(server: DynamicServerConfig): FirebaseApp? {
    if (!server.isValidConfig()) return null
    val cleanApiKey = server.apiKey.trim()
    val cleanAppId = server.appId.trim()
    val cleanProjectId = server.projectId.trim()
    val cleanDbUrl = server.databaseUrl.trim().trimEnd('/')
    val cleanBucket = server.storageBucket.trim()
    val cleanSenderId = server.messagingSenderId.trim()
    val appName = "clipnest_dyn_${server.id}_${server.fingerprint()}"
    return runCatching {
      FirebaseApp.getApps(appContext).firstOrNull { it.name == appName }
        ?: FirebaseApp.initializeApp(
          appContext,
          FirebaseOptions.Builder()
            .setApiKey(cleanApiKey)
            .setApplicationId(cleanAppId)
            .setProjectId(cleanProjectId)
            .setDatabaseUrl(cleanDbUrl)
            .apply {
              if (cleanBucket.isNotBlank()) setStorageBucket(cleanBucket)
              if (cleanSenderId.isNotBlank()) setGcmSenderId(cleanSenderId)
            }
            .build(),
          appName,
        )
    }
      .onFailure { err ->
        Log.w(TAG, "Failed to initialize dynamic FirebaseApp (${server.projectId})", err)
      }
      .getOrNull()
  }

  private fun ensureDynamicDatabase(server: DynamicServerConfig): FirebaseDatabase? {
    val dynApp = ensureDynamicFirebaseApp(server) ?: return null
    val cleanDbUrl = server.databaseUrl.trim().trimEnd('/')
    return runCatching {
      FirebaseDatabase.getInstance(dynApp, cleanDbUrl)
    }
      .onFailure { err ->
        Log.w(TAG, "Failed to initialize dynamic RTDB (${server.projectId})", err)
      }
      .getOrNull()
  }

  private fun ensureDynamicFirestore(server: DynamicServerConfig): FirebaseFirestore? {
    val dynApp = ensureDynamicFirebaseApp(server) ?: return null
    return runCatching {
      FirebaseFirestore.getInstance(dynApp)
    }
      .onFailure { err ->
        Log.w(TAG, "Failed to initialize dynamic Firestore (${server.projectId})", err)
      }
      .getOrNull()
  }

  private fun ensureRoundRobinAssignment(activeServers: List<DynamicServerConfig>) {
    if (activeServers.isEmpty()) {
      dynamicServerStore.setAssignedServerId(null)
      return
    }
    if (activeServers.size == 1) {
      val only = activeServers.first()
      if (dynamicServerStore.assignedServerId.value != only.id) {
        dynamicServerStore.setAssignedServerId(only.id)
      }
      return
    }
    val currentAssignedId = dynamicServerStore.assignedServerId.value
    if (currentAssignedId != null && activeServers.any { it.id == currentAssignedId }) {
      return
    }
    if (isAssigningRoundRobin) return

    val primaryDb = ensurePrimaryDatabase()
    if (primaryDb == null) {
      assignDeterministicFallback(activeServers)
      return
    }

    isAssigningRoundRobin = true
    primaryDb
      .getReference(PATH_RR_COUNTER)
      .runTransaction(
        object : Transaction.Handler {
          override fun doTransaction(currentData: MutableData): Transaction.Result {
            val current = currentData.getValue(Long::class.java) ?: 0L
            currentData.value = current + 1L
            return Transaction.success(currentData)
          }

          override fun onComplete(
            error: DatabaseError?,
            committed: Boolean,
            currentData: DataSnapshot?,
          ) {
            isAssigningRoundRobin = false
            val latestActive = activeDynamicServers()
            if (latestActive.isEmpty()) {
              dynamicServerStore.setAssignedServerId(null)
              return
            }
            if (error == null && committed) {
              val counter = currentData?.getValue(Long::class.java) ?: 1L
              val idx = DynamicServerRoutingPolicy.pickRoundRobinIndex(counter, latestActive.size)
              val picked = latestActive[idx]
              dynamicServerStore.setAssignedServerId(picked.id)
            } else {
              assignDeterministicFallback(latestActive)
            }
          }
        }
      )
  }

  private fun activeDynamicServers(): List<DynamicServerConfig> =
    DynamicServerRoutingPolicy.activeServers(dynamicServerStore.servers.value)

  fun resolveUploadTarget(): VideoUploadTarget =
    DynamicServerRoutingPolicy.resolveUploadTarget(dynamicServerStore.servers.value)

  fun hasActiveDynamicServer(): Boolean =
    resolveUploadTarget() == VideoUploadTarget.DYNAMIC_SERVER_ONLY

  private suspend fun awaitAssignedDynamicServer(): DynamicServerConfig? {
    val active = activeDynamicServers()
    if (active.isEmpty()) return null
    if (active.size == 1) {
      val only = active.first()
      if (dynamicServerStore.assignedServerId.value != only.id) {
        dynamicServerStore.setAssignedServerId(only.id)
      }
      return only
    }
    resolveSingleAssignedServer(active, dynamicServerStore.assignedServerId.value)?.let { return it }

    val primaryDb = ensurePrimaryDatabase() ?: return assignDeterministicFallback(active)
    val deferred = CompletableDeferred<DynamicServerConfig>()
    primaryDb
      .getReference(PATH_RR_COUNTER)
      .runTransaction(
        object : Transaction.Handler {
          override fun doTransaction(currentData: MutableData): Transaction.Result {
            val current = currentData.getValue(Long::class.java) ?: 0L
            currentData.value = current + 1L
            return Transaction.success(currentData)
          }

          override fun onComplete(
            error: DatabaseError?,
            committed: Boolean,
            currentData: DataSnapshot?,
          ) {
            val latestActive = activeDynamicServers()
            if (latestActive.isEmpty()) {
              deferred.complete(active.first())
              return
            }
            val picked =
              if (error == null && committed) {
                val counter = currentData?.getValue(Long::class.java) ?: 1L
                val idx = DynamicServerRoutingPolicy.pickRoundRobinIndex(counter, latestActive.size)
                latestActive[idx]
              } else {
                assignDeterministicFallback(latestActive)
              }
            dynamicServerStore.setAssignedServerId(picked.id)
            deferred.complete(picked)
          }
        }
      )
    return withTimeoutOrNull(3_000L) { deferred.await() } ?: assignDeterministicFallback(active)
  }

  private fun assignDeterministicFallback(activeServers: List<DynamicServerConfig>): DynamicServerConfig {
    val idx = (dynamicServerStore.clientInstanceId.hashCode() and 0x7fffffff) % activeServers.size
    val picked = activeServers[idx]
    dynamicServerStore.setAssignedServerId(picked.id)
    return picked
  }

  private fun resolveSingleAssignedServer(
    activeServers: List<DynamicServerConfig>,
    assignedId: String?,
  ): DynamicServerConfig? {
    if (activeServers.isEmpty()) return null
    if (activeServers.size == 1) return activeServers.first()
    return activeServers.firstOrNull { it.id == assignedId }
  }

  private fun resolveActiveTargetServer(): DynamicServerConfig? {
    val activeServers = activeDynamicServers()
    if (activeServers.isEmpty()) return null
    return resolveSingleAssignedServer(activeServers, dynamicServerStore.assignedServerId.value)
      ?: assignDeterministicFallback(activeServers)
  }

  private fun targetDatabaseForWrite(): FirebaseDatabase? {
    val all = dynamicServerStore.servers.value
    val active = DynamicServerRoutingPolicy.activeServers(all)
    if (active.isNotEmpty()) {
      val assigned = resolveActiveTargetServer() ?: return null
      return ensureDynamicDatabase(assigned)
    }
    if (all.isNotEmpty()) return null
    return ensurePrimaryDatabase()
  }

  private fun targetFirestoreForWrite(): FirebaseFirestore? {
    val assigned = resolveActiveTargetServer() ?: return null
    return ensureDynamicFirestore(assigned)
  }

  suspend fun fetchRemotePostsForFeed(): List<VideoPost> {
    ensureFreshDynamicServers()
    val readLimit = currentMaxReadPerCacheFetch()
    val activeServers = activeDynamicServers()
    val merged = linkedMapOf<String, VideoPost>()
    for (server in activeServers) {
      val dynFirestore = ensureDynamicFirestore(server)
      if (dynFirestore != null) {
        withTimeoutOrNull(4_000L) {
          runCatching {
            val snap =
              dynFirestore
                .collection("posts")
                .whereEqualTo("visibility", "public")
                .limit(readLimit.toLong())
                .get()
                .await()
            snap.documents.forEach { doc ->
              val videoId = doc.getString("youtubeVideoId").orEmpty()
              if (videoId.isNotBlank() && !merged.containsKey(doc.id)) {
                val createdTs = doc.getTimestamp("createdAt") ?: Timestamp.now()
                val updatedTs = doc.getTimestamp("updatedAt") ?: createdTs
                merged[doc.id] =
                  VideoPost(
                    id = doc.id,
                    authorId = doc.getString("authorId").orEmpty(),
                    authorName = doc.getString("authorName").orEmpty().ifBlank { "ClipNest Creator" },
                    authorPhotoUrl = doc.getString("authorPhotoUrl"),
                    authorUsername = doc.getString("authorUsername").orEmpty(),
                    caption = doc.getString("caption").orEmpty(),
                    youtubeUrl = doc.getString("youtubeUrl").orEmpty(),
                    youtubeVideoId = videoId,
                    postType = doc.getString("postType").orEmpty().ifBlank { PostType.VIDEO.name },
                    userAdScript = doc.getString("userAdScript").orEmpty(),
                    visibility = doc.getString("visibility").orEmpty().ifBlank { "public" },
                    status = "published",
                    hiddenReason = doc.getString("hiddenReason").orEmpty(),
                    reportCount = doc.getLong("reportCount") ?: 0L,
                    viewCount = doc.getLong("viewCount") ?: 0L,
                    likeCount = doc.getLong("likeCount") ?: 0L,
                    commentCount = doc.getLong("commentCount") ?: 0L,
                    shareCount = doc.getLong("shareCount") ?: 0L,
                    createdAt = createdTs,
                    updatedAt = updatedTs,
                  )
              }
            }
          }.onFailure { err ->
            Log.w(TAG, "Dynamic Firestore feed read skipped (${server.projectId}): ${err.message}")
          }
        }
      }
    }
    withTimeoutOrNull(4_000L) {
      runCatching { fetchAndCacheRemotePosts(nowProvider()) }
        .onFailure { err -> Log.w(TAG, "Dynamic RTDB feed read skipped: ${err.message}") }
    }
    val promoted = currentPromotedVideos()
    if (activeServers.isNotEmpty() && promoted.isNotEmpty()) {
      val missingYtIds =
        promoted
          .filter { promo -> merged.values.none { PromotedVideoMatcher.matchesPost(it, promo) } }
          .mapNotNull { it.resolvedYoutubeId().takeIf(String::isNotBlank) }
          .distinct()
      if (missingYtIds.isNotEmpty()) {
        for (server in activeServers) {
          val dynFirestore = ensureDynamicFirestore(server) ?: continue
          missingYtIds.chunked(10).forEach { chunk ->
            withTimeoutOrNull(3_000L) {
              runCatching {
                val promoSnap =
                  dynFirestore.collection("posts").whereIn("youtubeVideoId", chunk).get().await()
                promoSnap.documents.forEach { doc ->
                  val vis = doc.getString("visibility").orEmpty().ifBlank { "public" }
                  val videoId = doc.getString("youtubeVideoId").orEmpty()
                  if (vis == "public" && videoId.isNotBlank() && !merged.containsKey(doc.id)) {
                    val createdTs = doc.getTimestamp("createdAt") ?: Timestamp.now()
                    val updatedTs = doc.getTimestamp("updatedAt") ?: createdTs
                    merged[doc.id] =
                      VideoPost(
                        id = doc.id,
                        authorId = doc.getString("authorId").orEmpty(),
                        authorName = doc.getString("authorName").orEmpty().ifBlank { "ClipNest Creator" },
                        authorPhotoUrl = doc.getString("authorPhotoUrl"),
                        authorUsername = doc.getString("authorUsername").orEmpty(),
                        caption = doc.getString("caption").orEmpty(),
                        youtubeUrl = doc.getString("youtubeUrl").orEmpty(),
                        youtubeVideoId = videoId,
                        postType = doc.getString("postType").orEmpty().ifBlank { PostType.VIDEO.name },
                        userAdScript = doc.getString("userAdScript").orEmpty(),
                        visibility = vis,
                        status = "published",
                        hiddenReason = doc.getString("hiddenReason").orEmpty(),
                        reportCount = doc.getLong("reportCount") ?: 0L,
                        viewCount = doc.getLong("viewCount") ?: 0L,
                        likeCount = doc.getLong("likeCount") ?: 0L,
                        commentCount = doc.getLong("commentCount") ?: 0L,
                        shareCount = doc.getLong("shareCount") ?: 0L,
                        createdAt = createdTs,
                        updatedAt = updatedTs,
                      )
                  }
                }
              }
            }
          }
        }
      }
    }
    _remotePosts.value.forEach { post ->
      if (post.visibility == "public" && !merged.containsKey(post.id)) {
        merged[post.id] = post
      }
    }
    val promotedMerged =
      merged.values.filter { PromotedVideoMatcher.promotionIndex(it, promoted) >= 0 }
    val organicMerged =
      merged.values
        .filter { PromotedVideoMatcher.promotionIndex(it, promoted) < 0 }
        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        .take(readLimit)
    return (promotedMerged + organicMerged).distinctBy { it.id }
  }

  suspend fun syncUserLogin(
    userId: String,
    username: String,
    displayName: String,
    email: String?,
    bio: String,
    photoUrl: String?,
    coverUrl: String?,
    monetagMeta: String,
    adsterraMeta: String,
  ) {
    if (userId.isBlank()) return
    ensureFreshDynamicServers()
    val assignedServer = resolveActiveTargetServer()
    val nowMs = System.currentTimeMillis()
    val safeName = displayName.trim().ifEmpty { "ClipNest Creator" }.take(60)
    val safeBio = bio.trim().take(240)
    val safePhoto = photoUrl?.take(500).orEmpty()
    val safeCover = coverUrl?.take(500).orEmpty()
    val safeMonetag = monetagMeta.trim().take(MetaTagValidator.MAX_META_TAG_LENGTH)
    val safeAdsterra = adsterraMeta.trim().take(MetaTagValidator.MAX_META_TAG_LENGTH)

    val rtdbUserPayload =
      linkedMapOf<String, Any>(
        "userId" to userId,
        "username" to username,
        "displayName" to safeName,
        "bio" to safeBio,
        "photoUrl" to safePhoto,
        "coverUrl" to safeCover,
        "monetag_meta" to safeMonetag,
        "adsterra_meta" to safeAdsterra,
        "assignedServerId" to (assignedServer?.id ?: "primary"),
        "assignedProjectId" to (assignedServer?.projectId ?: projectId),
        "lastLoginAtMs" to nowMs,
        "updatedAtMs" to nowMs,
      ).apply {
        if (!email.isNullOrBlank()) put("email", email.trim().take(160))
      }

    val targetDb = targetDatabaseForWrite()
    targetDb?.getReference(PATH_USERS)?.child(userId)?.updateChildren(rtdbUserPayload)
      ?.addOnFailureListener { err ->
        Log.w(TAG, "Failed syncing user login $userId to RTDB (${assignedServer?.projectId ?: projectId})", err)
      }

    if (MetaTagValidator.isValidUsername(username)) {
      val publicUpdates =
        mapOf(
          "ownerId" to userId,
          "username" to username,
          "displayName" to safeName,
          "bio" to safeBio,
          "photoUrl" to safePhoto,
          "coverUrl" to safeCover,
          "monetag_meta" to safeMonetag,
          "adsterra_meta" to safeAdsterra,
          "assignedServerId" to (assignedServer?.id ?: "primary"),
          "updatedAtMs" to nowMs,
        )
      targetDb?.getReference(PATH_PUBLIC_PROFILES)?.child(username)?.updateChildren(publicUpdates)
        ?.addOnFailureListener { err ->
          Log.w(TAG, "Failed syncing public profile @$username to RTDB", err)
        }
    }

    val dynFirestore = assignedServer?.let(::ensureDynamicFirestore)
    if (dynFirestore != null) {
      val fsUserPayload =
        linkedMapOf<String, Any>(
          "userId" to userId,
          "username" to username,
          "displayName" to safeName,
          "bio" to safeBio,
          "photoUrl" to safePhoto,
          "coverUrl" to safeCover,
          "monetag_meta" to safeMonetag,
          "adsterra_meta" to safeAdsterra,
          "assignedServerId" to assignedServer.id,
          "lastLoginAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).apply {
          if (!email.isNullOrBlank()) put("email", email.trim().take(160))
        }
      dynFirestore.collection("users").document(userId).set(fsUserPayload, SetOptions.merge())
        .addOnFailureListener { err ->
          Log.w(TAG, "Failed syncing user login $userId to Dynamic Firestore (${assignedServer.projectId})", err)
        }

      if (MetaTagValidator.isValidUsername(username)) {
        val fsPublicPayload =
          mapOf(
            "ownerId" to userId,
            "username" to username,
            "displayName" to safeName,
            "bio" to safeBio,
            "photoUrl" to safePhoto,
            "coverUrl" to safeCover,
            "monetag_meta" to safeMonetag,
            "adsterra_meta" to safeAdsterra,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        dynFirestore.collection("public_profiles").document(username).set(fsPublicPayload, SetOptions.merge())
          .addOnFailureListener { err ->
            Log.w(TAG, "Failed syncing public_profiles @$username to Dynamic Firestore (${assignedServer.projectId})", err)
          }
      }
    }
  }

  suspend fun syncUploadedPostExclusive(post: VideoPost, username: String): Result<Unit> {
    ensureFreshDynamicServers(maxAgeMs = if (dynamicServerStore.servers.value.isEmpty()) 0L else DYNAMIC_SERVER_CHECK_TTL_MS)
    val assignedServer =
      awaitAssignedDynamicServer()
        ?: return Result.failure(IllegalStateException("No active dynamic server available for upload."))

    val dynDb = ensureDynamicDatabase(assignedServer)
    val dynFirestore = ensureDynamicFirestore(assignedServer)
    if (dynDb == null && dynFirestore == null) {
      return Result.failure(
        IllegalStateException("Assigned dynamic server (${assignedServer.projectId}) is unavailable.")
      )
    }

    val createdMs = post.createdAt?.toDate()?.time ?: System.currentTimeMillis()
    val updatedMs = post.updatedAt?.toDate()?.time ?: createdMs
    val rtdbPayload =
      mapOf(
        "id" to post.id,
        "authorId" to post.authorId,
        "authorName" to post.authorName,
        "authorPhotoUrl" to post.authorPhotoUrl,
        "authorUsername" to post.authorUsername,
        "caption" to post.caption,
        "youtubeUrl" to post.youtubeUrl,
        "youtubeVideoId" to post.youtubeVideoId,
        "postType" to post.postType,
        "userAdScript" to post.userAdScript,
        "visibility" to post.visibility,
        "hiddenReason" to post.hiddenReason,
        "reportCount" to post.reportCount,
        "viewCount" to post.viewCount,
        "likeCount" to post.likeCount,
        "commentCount" to post.commentCount,
        "shareCount" to post.shareCount,
        "boostExpiresAtMillis" to post.boostExpiresAtMillis,
        "assignedServerId" to assignedServer.id,
        "createdAtMs" to createdMs,
        "updatedAtMs" to updatedMs,
      ).filterValues { it != null }

    var anySucceeded = false
    var lastError: Throwable? = null

    if (dynDb != null) {
      val rtdbResult =
        runCatching {
          dynDb.getReference(PATH_POSTS).child(post.id).setValue(rtdbPayload).await()
          if (MetaTagValidator.isValidUsername(username)) {
            val channelPayload =
              mapOf(
                "postId" to post.id,
                "ownerId" to post.authorId,
                "authorUsername" to username,
                "authorName" to post.authorName.take(60),
                "caption" to post.caption.take(500),
                "youtubeUrl" to post.youtubeUrl.take(300),
                "youtubeVideoId" to post.youtubeVideoId,
                "postType" to post.postType,
                "visibility" to "public",
                "assignedServerId" to assignedServer.id,
                "updatedAtMs" to System.currentTimeMillis(),
              )
            dynDb
              .getReference(PATH_PUBLIC_PROFILES)
              .child(username)
              .child("videos")
              .child(post.id)
              .setValue(channelPayload)
              .await()
          }
        }
      if (rtdbResult.isSuccess) {
        anySucceeded = true
      } else {
        lastError = rtdbResult.exceptionOrNull()
        Log.w(TAG, "Failed uploading post ${post.id} to Dynamic RTDB (${assignedServer.projectId})", lastError)
      }
    }

    if (dynFirestore != null) {
      val fsResult =
        runCatching {
          val fsPayload =
            linkedMapOf<String, Any>(
              "id" to post.id,
              "authorId" to post.authorId,
              "authorName" to post.authorName,
              "authorUsername" to post.authorUsername,
              "caption" to post.caption,
              "youtubeUrl" to post.youtubeUrl,
              "youtubeVideoId" to post.youtubeVideoId,
              "postType" to post.postType,
              "visibility" to post.visibility,
              "hiddenReason" to post.hiddenReason,
              "reportCount" to post.reportCount,
              "viewCount" to post.viewCount,
              "likeCount" to post.likeCount,
              "commentCount" to post.commentCount,
              "shareCount" to post.shareCount,
              "assignedServerId" to assignedServer.id,
              "createdAt" to (post.createdAt ?: FieldValue.serverTimestamp()),
              "updatedAt" to FieldValue.serverTimestamp(),
            ).apply {
              if (!post.authorPhotoUrl.isNullOrBlank()) put("authorPhotoUrl", post.authorPhotoUrl)
              if (post.userAdScript.isNotBlank()) put("userAdScript", post.userAdScript)
            }
          dynFirestore.collection("posts").document(post.id).set(fsPayload, SetOptions.merge()).await()
          if (MetaTagValidator.isValidUsername(username)) {
            dynFirestore
              .collection("public_profiles")
              .document(username)
              .collection("videos")
              .document(post.id)
              .set(
                mapOf(
                  "postId" to post.id,
                  "ownerId" to post.authorId,
                  "authorUsername" to username,
                  "authorName" to post.authorName.take(60),
                  "caption" to post.caption.take(500),
                  "youtubeUrl" to post.youtubeUrl.take(300),
                  "youtubeVideoId" to post.youtubeVideoId,
                  "postType" to post.postType,
                  "visibility" to "public",
                  "createdAt" to (post.createdAt ?: FieldValue.serverTimestamp()),
                  "updatedAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge(),
              )
              .await()
          }
        }
      if (fsResult.isSuccess) {
        anySucceeded = true
      } else {
        if (lastError == null) lastError = fsResult.exceptionOrNull()
        Log.w(
          TAG,
          "Dynamic Firestore upload skipped/failed (${assignedServer.projectId}): ${fsResult.exceptionOrNull()?.message}",
        )
      }
    }

    if (!anySucceeded) {
      return Result.failure(
        lastError ?: IllegalStateException("Failed uploading video to dynamic server (${assignedServer.projectId}).")
      )
    }

    val publishedCopy = post.copy(status = "published")
    val nextCached = listOf(publishedCopy) + _remotePosts.value.filterNot { it.id == post.id }
    saveCachedRemotePosts(nextCached, readRemotePostsTimestampMs().takeIf { it > 0L } ?: nowProvider())
    return Result.success(Unit)
  }

  suspend fun syncUploadedPost(post: VideoPost, username: String) {
    ensureFreshDynamicServers()
    pushPostInternal(post)
    if (MetaTagValidator.isValidUsername(username)) {
      pushPublicChannelVideoInternal(username, post)
    }
  }

  fun pushPost(post: VideoPost) {
    syncScope.launch {
      ensureFreshDynamicServers()
      pushPostInternal(post)
    }
  }

  private fun pushPostInternal(post: VideoPost) {
    val assignedServer = resolveActiveTargetServer()
    val targetDb = targetDatabaseForWrite()
    val createdMs = post.createdAt?.toDate()?.time ?: System.currentTimeMillis()
    val updatedMs = post.updatedAt?.toDate()?.time ?: createdMs
    val payload =
      mapOf(
        "id" to post.id,
        "authorId" to post.authorId,
        "authorName" to post.authorName,
        "authorPhotoUrl" to post.authorPhotoUrl,
        "authorUsername" to post.authorUsername,
        "caption" to post.caption,
        "youtubeUrl" to post.youtubeUrl,
        "youtubeVideoId" to post.youtubeVideoId,
        "postType" to post.postType,
        "userAdScript" to post.userAdScript,
        "visibility" to post.visibility,
        "hiddenReason" to post.hiddenReason,
        "reportCount" to post.reportCount,
        "viewCount" to post.viewCount,
        "likeCount" to post.likeCount,
        "commentCount" to post.commentCount,
        "shareCount" to post.shareCount,
        "boostExpiresAtMillis" to post.boostExpiresAtMillis,
        "assignedServerId" to (assignedServer?.id ?: "primary"),
        "createdAtMs" to createdMs,
        "updatedAtMs" to updatedMs,
      ).filterValues { it != null }
    targetDb?.getReference(PATH_POSTS)?.child(post.id)?.setValue(payload)?.addOnFailureListener { err ->
      Log.w(TAG, "Failed syncing post ${post.id} to RTDB (${assignedServer?.projectId ?: projectId})", err)
    }

    val dynFirestore = assignedServer?.let(::ensureDynamicFirestore)
    if (dynFirestore != null) {
      val fsPayload =
        linkedMapOf<String, Any>(
          "id" to post.id,
          "authorId" to post.authorId,
          "authorName" to post.authorName,
          "authorUsername" to post.authorUsername,
          "caption" to post.caption,
          "youtubeUrl" to post.youtubeUrl,
          "youtubeVideoId" to post.youtubeVideoId,
          "postType" to post.postType,
          "visibility" to post.visibility,
          "hiddenReason" to post.hiddenReason,
          "reportCount" to post.reportCount,
          "viewCount" to post.viewCount,
          "likeCount" to post.likeCount,
          "commentCount" to post.commentCount,
          "shareCount" to post.shareCount,
          "assignedServerId" to assignedServer.id,
          "createdAt" to (post.createdAt ?: FieldValue.serverTimestamp()),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).apply {
          if (!post.authorPhotoUrl.isNullOrBlank()) put("authorPhotoUrl", post.authorPhotoUrl)
          if (post.userAdScript.isNotBlank()) put("userAdScript", post.userAdScript)
        }
      dynFirestore.collection("posts").document(post.id).set(fsPayload, SetOptions.merge())
        .addOnFailureListener { err ->
          Log.w(TAG, "Failed syncing post ${post.id} to Dynamic Firestore (${assignedServer.projectId})", err)
        }
    }

    val publishedCopy = post.copy(status = "published")
    val nextCached = listOf(publishedCopy) + _remotePosts.value.filterNot { it.id == post.id }
    saveCachedRemotePosts(nextCached, readRemotePostsTimestampMs().takeIf { it > 0L } ?: nowProvider())
  }

  fun deletePost(postId: String) {
    val next = _remotePosts.value.filterNot { it.id == postId }
    saveCachedRemotePosts(next, readRemotePostsTimestampMs().takeIf { it > 0L } ?: nowProvider())
    val active = activeDynamicServers()
    if (active.isNotEmpty()) {
      active.forEach { server ->
        ensureDynamicDatabase(server)?.getReference(PATH_POSTS)?.child(postId)?.removeValue()
        ensureDynamicFirestore(server)?.collection("posts")?.document(postId)?.delete()
      }
    } else if (dynamicServerStore.servers.value.isEmpty()) {
      ensurePrimaryDatabase()?.getReference(PATH_POSTS)?.child(postId)?.removeValue()
    }
  }

  fun pushContentReport(
    report: ContentReport,
    authorUsername: String = "",
    post: VideoPost? = null,
  ) {
    val updatedPosts =
      _remotePosts.value.map { item ->
        if (item.id == report.postId) {
          item.copy(visibility = "hidden", hiddenReason = report.issueType)
        } else {
          item
        }
      }
    saveCachedRemotePosts(updatedPosts, readRemotePostsTimestampMs().takeIf { it > 0L } ?: nowProvider())

    val primaryDb = ensurePrimaryDatabase()
    val reportNodeId = "${report.postId}_${report.reporterId}"
    val payload =
      mapOf(
        "id" to reportNodeId,
        "postId" to report.postId,
        "postAuthorId" to report.postAuthorId,
        "postAuthorName" to (post?.authorName?.take(60).orEmpty()),
        "postAuthorUsername" to authorUsername,
        "youtubeUrl" to (post?.youtubeUrl?.take(300).orEmpty()),
        "youtubeVideoId" to (post?.youtubeVideoId.orEmpty()),
        "caption" to (post?.caption?.take(300).orEmpty()),
        "postType" to (post?.postType ?: PostType.VIDEO.name),
        "hasUserAd" to (post?.userAdScript?.isNotBlank() == true),
        "reporterId" to report.reporterId,
        "reporterName" to report.reporterName,
        "issueType" to report.issueType,
        "reason" to report.reason,
        "createdAtMs" to (report.createdAt?.toDate()?.time ?: System.currentTimeMillis()),
      )
    primaryDb?.getReference(PATH_REPORTS)?.child(reportNodeId)?.setValue(payload)
      ?.addOnFailureListener { err ->
        Log.w(TAG, "Failed syncing content report $reportNodeId to primary", err)
      }

    val updateMap =
      mapOf(
        "visibility" to "hidden",
        "hiddenReason" to report.issueType,
        "updatedAtMs" to System.currentTimeMillis(),
      )
    val active = activeDynamicServers()
    if (active.isNotEmpty()) {
      active.forEach { server ->
        val dynDb = ensureDynamicDatabase(server)
        if (dynDb != null && dynDb !== primaryDb) {
          dynDb.getReference(PATH_REPORTS).child(reportNodeId).setValue(payload)
        }
        dynDb?.getReference(PATH_POSTS)?.child(report.postId)?.updateChildren(updateMap)
        ensureDynamicFirestore(server)?.collection("posts")?.document(report.postId)?.set(
          mapOf(
            "visibility" to "hidden",
            "hiddenReason" to report.issueType,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
          SetOptions.merge(),
        )
      }
    } else if (dynamicServerStore.servers.value.isEmpty()) {
      primaryDb?.getReference(PATH_POSTS)?.child(report.postId)?.updateChildren(updateMap)
    }
    if (MetaTagValidator.isValidUsername(authorUsername)) {
      deletePublicChannelVideo(authorUsername, report.postId)
    }
  }

  private suspend fun locateDynamicServerForPost(
    postId: String,
  ): Pair<DynamicServerConfig, DataSnapshot?>? {
    val active = activeDynamicServers()
    if (active.isEmpty()) return null
    val assigned = resolveActiveTargetServer()
    val ordered =
      if (assigned != null) {
        listOf(assigned) + active.filterNot { it.id == assigned.id }
      } else {
        active
      }
    for (server in ordered) {
      val dynDb = ensureDynamicDatabase(server) ?: continue
      val snap =
        withTimeoutOrNull(2_500L) {
          runCatching { dynDb.getReference(PATH_POSTS).child(postId).get().await() }.getOrNull()
        }
      if (snap != null && snap.exists()) {
        return server to snap
      }
    }
    return ordered.firstOrNull()?.let { it to null }
  }

  suspend fun incrementRemoteViewCount(
    postId: String,
    viewerId: String,
    watchDurationMs: Long,
  ): Result<Unit> {
    val located = locateDynamicServerForPost(postId) ?: return Result.success(Unit)
    val (server, postSnap) = located
    val authorId = postSnap?.child("authorId")?.getValue(String::class.java).orEmpty()
    val visibility = postSnap?.child("visibility")?.getValue(String::class.java).orEmpty().ifBlank { "public" }
    if (visibility != "public" || (authorId.isNotBlank() && authorId == viewerId)) {
      return Result.success(Unit)
    }
    val dynDb = ensureDynamicDatabase(server)
    if (dynDb != null) {
      val viewRef = dynDb.getReference(PATH_POST_VIEWS).child(postId).child(viewerId)
      val alreadyViewed = runCatching { viewRef.get().await().exists() }.getOrDefault(false)
      if (alreadyViewed) return Result.success(Unit)
      runCatching {
        viewRef.setValue(
          mapOf(
            "postId" to postId,
            "viewerId" to viewerId,
            "watchDurationMs" to watchDurationMs,
            "createdAtMs" to System.currentTimeMillis(),
          )
        ).await()
        incrementRtdbCounter(dynDb.getReference(PATH_POSTS).child(postId).child("viewCount"), +1L)
      }
    }
    ensureDynamicFirestore(server)?.let { dynFs ->
      runCatching {
        dynFs.collection("posts").document(postId).update(
          mapOf(
            "viewCount" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
    }
    updateLocalRemotePostCache(postId) { it.copy(viewCount = it.viewCount + 1L) }
    return Result.success(Unit)
  }

  suspend fun toggleRemoteLike(
    postId: String,
    userId: String,
    currentlyLiked: Boolean,
  ): Result<Unit> {
    val located = locateDynamicServerForPost(postId)
      ?: return Result.failure(IllegalStateException("Dynamic server unavailable."))
    val (server, _) = located
    val dynDb = ensureDynamicDatabase(server)
    val delta = if (currentlyLiked) -1L else 1L
    var anyOk = false
    if (dynDb != null) {
      val postLikeRef = dynDb.getReference(PATH_POST_LIKES).child(postId).child(userId)
      val userLikeRef = dynDb.getReference(PATH_USER_LIKES).child(userId).child(postId)
      val rtdbRes =
        runCatching {
          val existed = postLikeRef.get().await().exists()
          if (currentlyLiked) {
            if (existed) {
              postLikeRef.removeValue().await()
              userLikeRef.removeValue().await()
              incrementRtdbCounter(dynDb.getReference(PATH_POSTS).child(postId).child("likeCount"), -1L)
            }
          } else {
            if (!existed) {
              val payload = mapOf("postId" to postId, "userId" to userId, "createdAtMs" to System.currentTimeMillis())
              postLikeRef.setValue(payload).await()
              userLikeRef.setValue(payload).await()
              incrementRtdbCounter(dynDb.getReference(PATH_POSTS).child(postId).child("likeCount"), +1L)
            }
          }
        }
      if (rtdbRes.isSuccess) anyOk = true
    }
    ensureDynamicFirestore(server)?.let { dynFs ->
      val fsRes =
        runCatching {
          dynFs.collection("posts").document(postId).update(
            mapOf(
              "likeCount" to FieldValue.increment(delta),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
      if (fsRes.isSuccess) anyOk = true
    }
    if (!anyOk) {
      return Result.failure(IllegalStateException("Failed updating like on dynamic server."))
    }
    updateLocalRemotePostCache(postId) { post ->
      post.copy(likeCount = (post.likeCount + delta).coerceAtLeast(0L))
    }
    return Result.success(Unit)
  }

  suspend fun fetchRemoteLikedPostIds(userId: String): Set<String> {
    val result = linkedSetOf<String>()
    for (server in activeDynamicServers()) {
      val dynDb = ensureDynamicDatabase(server) ?: continue
      withTimeoutOrNull(2_500L) {
        runCatching {
          val snap = dynDb.getReference(PATH_USER_LIKES).child(userId).get().await()
          if (snap.exists()) {
            snap.children.mapNotNullTo(result) { it.key }
          }
        }
      }
    }
    return result
  }

  suspend fun addRemoteComment(
    postId: String,
    commentId: String,
    authorId: String,
    text: String,
    actorName: String,
    actorPhotoUrl: String?,
  ): Result<Unit> {
    val located = locateDynamicServerForPost(postId)
      ?: return Result.failure(IllegalStateException("Dynamic server unavailable."))
    val (server, _) = located
    val nowMs = System.currentTimeMillis()
    val payload =
      mapOf(
        "id" to commentId,
        "postId" to postId,
        "authorId" to authorId,
        "authorName" to actorName,
        "authorPhotoUrl" to actorPhotoUrl?.take(500),
        "text" to text,
        "postVisibility" to "public",
        "createdAtMs" to nowMs,
      ).filterValues { it != null }
    var anyOk = false
    ensureDynamicDatabase(server)?.let { dynDb ->
      val res =
        runCatching {
          dynDb.getReference(PATH_POST_COMMENTS).child(postId).child(commentId).setValue(payload).await()
          incrementRtdbCounter(dynDb.getReference(PATH_POSTS).child(postId).child("commentCount"), +1L)
        }
      if (res.isSuccess) anyOk = true
    }
    ensureDynamicFirestore(server)?.let { dynFs ->
      val res =
        runCatching {
          dynFs.collection("posts").document(postId).collection("comments").document(commentId)
            .set(
              mapOf(
                "postId" to postId,
                "authorId" to authorId,
                "authorName" to actorName,
                "authorPhotoUrl" to actorPhotoUrl?.take(500),
                "text" to text,
                "postVisibility" to "public",
                "createdAt" to FieldValue.serverTimestamp(),
              ).filterValues { it != null }
            ).await()
          dynFs.collection("posts").document(postId).update(
            mapOf(
              "commentCount" to FieldValue.increment(1L),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
      if (res.isSuccess) anyOk = true
    }
    if (!anyOk) {
      return Result.failure(IllegalStateException("Failed posting comment on dynamic server."))
    }
    updateLocalRemotePostCache(postId) { it.copy(commentCount = it.commentCount + 1L) }
    return Result.success(Unit)
  }

  suspend fun fetchRemoteComments(postId: String): List<PostComment> {
    val commentsById = linkedMapOf<String, PostComment>()
    val located = locateDynamicServerForPost(postId)
    val servers =
      if (located != null) {
        listOf(located.first) + activeDynamicServers().filterNot { it.id == located.first.id }
      } else {
        activeDynamicServers()
      }
    for (server in servers) {
      val dynDb = ensureDynamicDatabase(server) ?: continue
      val snap =
        withTimeoutOrNull(2_500L) {
          runCatching { dynDb.getReference(PATH_POST_COMMENTS).child(postId).get().await() }.getOrNull()
        }
      if (snap != null && snap.exists()) {
        snap.children.forEach { child ->
          val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
          val text = child.child("text").getValue(String::class.java).orEmpty()
          if (id.isNotBlank() && text.isNotBlank() && !commentsById.containsKey(id)) {
            val createdMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L
            commentsById[id] =
              PostComment(
                id = id,
                postId = postId,
                authorId = child.child("authorId").getValue(String::class.java).orEmpty(),
                authorName = child.child("authorName").getValue(String::class.java).orEmpty().ifBlank { "ClipNest User" },
                authorPhotoUrl = child.child("authorPhotoUrl").getValue(String::class.java),
                text = text,
                postVisibility = "public",
                createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else Timestamp.now(),
              )
          }
        }
        if (commentsById.isNotEmpty()) break
      }
    }
    return commentsById.values.sortedBy { it.createdAt ?: Timestamp(0, 0) }
  }

  suspend fun recordRemoteShare(postId: String, sharerId: String): Result<Unit> {
    val located = locateDynamicServerForPost(postId) ?: return Result.success(Unit)
    val (server, _) = located
    val dynDb = ensureDynamicDatabase(server)
    if (dynDb != null) {
      val shareRef = dynDb.getReference(PATH_POST_SHARES).child(postId).child(sharerId)
      val alreadyShared = runCatching { shareRef.get().await().exists() }.getOrDefault(false)
      if (alreadyShared) return Result.success(Unit)
      runCatching {
        shareRef.setValue(
          mapOf("postId" to postId, "sharerId" to sharerId, "createdAtMs" to System.currentTimeMillis())
        ).await()
        incrementRtdbCounter(dynDb.getReference(PATH_POSTS).child(postId).child("shareCount"), +1L)
      }
    }
    ensureDynamicFirestore(server)?.let { dynFs ->
      runCatching {
        dynFs.collection("posts").document(postId).update(
          mapOf(
            "shareCount" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
    }
    updateLocalRemotePostCache(postId) { it.copy(shareCount = it.shareCount + 1L) }
    return Result.success(Unit)
  }

  suspend fun purgeUserPosts(userId: String, username: String) {
    val remaining = _remotePosts.value.filterNot { it.authorId == userId }
    saveCachedRemotePosts(remaining, readRemotePostsTimestampMs().takeIf { it > 0L } ?: nowProvider())
    for (server in activeDynamicServers()) {
      ensureDynamicDatabase(server)?.let { dynDb ->
        runCatching {
          val snap = dynDb.getReference(PATH_POSTS).orderByChild("authorId").equalTo(userId).get().await()
          snap.children.forEach { child ->
            val pid = child.key.orEmpty()
            child.ref.removeValue()
            if (MetaTagValidator.isValidUsername(username) && pid.isNotBlank()) {
              dynDb.getReference(PATH_PUBLIC_PROFILES).child(username).child("videos").child(pid).removeValue()
            }
          }
        }
      }
      ensureDynamicFirestore(server)?.let { dynFs ->
        runCatching {
          val docs = dynFs.collection("posts").whereEqualTo("authorId", userId).get().await()
          docs.documents.forEach { it.reference.delete() }
        }
      }
    }
  }

  private suspend fun incrementRtdbCounter(
    ref: com.google.firebase.database.DatabaseReference,
    delta: Long,
  ) {
    val done = CompletableDeferred<Unit>()
    ref.runTransaction(
      object : Transaction.Handler {
        override fun doTransaction(currentData: MutableData): Transaction.Result {
          val cur = currentData.getValue(Long::class.java) ?: 0L
          currentData.value = (cur + delta).coerceAtLeast(0L)
          return Transaction.success(currentData)
        }

        override fun onComplete(
          error: DatabaseError?,
          committed: Boolean,
          currentData: DataSnapshot?,
        ) {
          done.complete(Unit)
        }
      }
    )
    withTimeoutOrNull(2_500L) { done.await() }
  }

  private fun updateLocalRemotePostCache(postId: String, transform: (VideoPost) -> VideoPost) {
    val current = _remotePosts.value
    if (current.none { it.id == postId }) return
    val updated = current.map { if (it.id == postId) transform(it) else it }
    saveCachedRemotePosts(updated, readRemotePostsTimestampMs().takeIf { it > 0L } ?: nowProvider())
  }

  fun deletePublicProfile(username: String) {
    if (!MetaTagValidator.isValidUsername(username)) return
    targetDatabaseForWrite()
      ?.getReference(PATH_PUBLIC_PROFILES)
      ?.child(username)
      ?.removeValue()
      ?.addOnFailureListener { err ->
        Log.w(TAG, "Failed deleting public profile @$username", err)
      }
    targetFirestoreForWrite()?.collection("public_profiles")?.document(username)?.delete()
  }

  suspend fun fetchVerifiedPostAdScript(post: VideoPost): String? {
    val moderation = latestModerationState
    if (moderation.findVideoDeletion(post) != null ||
      moderation.findUserDeletion(post.authorId, post.authorUsername) != null ||
      moderation.findUserAdDeletionForPost(post) != null
    ) {
      return null
    }

    val currentVer = currentConfigVersion()
    val now = nowProvider()
    val cachedEntry = readCachedRtdbPostAd(post.id)
    if (cachedEntry != null &&
      cachedEntry.isFresh(now, currentCacheTtlMs()) &&
      (currentVer <= 0L || cachedEntry.configVersion >= currentVer)
    ) {
      return cachedEntry.data.takeIf { it.isNotBlank() }
    }

    val fallback =
      cachedEntry?.data?.takeIf { it.isNotBlank() }
        ?: post.userAdScript.trim().takeIf { it.isNotBlank() }
    val located = locateDynamicServerForPost(post.id)
    val db = located?.first?.let(::ensureDynamicDatabase) ?: targetDatabaseForWrite() ?: return fallback
    return runCatching {
      val snapshot = located?.second ?: db.getReference(PATH_POSTS).child(post.id).get().await()
      val resolved =
        if (snapshot.exists()) {
          val remoteAuthorId = snapshot.child("authorId").getValue(String::class.java).orEmpty()
          val remoteAdScript =
            snapshot.child("userAdScript").getValue(String::class.java).orEmpty().trim()
          if (remoteAuthorId.isNotBlank() && post.authorId.isNotBlank() && remoteAuthorId != post.authorId) {
            null
          } else {
            remoteAdScript.ifBlank { post.userAdScript.trim() }.takeIf { it.isNotBlank() }
          }
        } else {
          fallback
        }
      saveCachedRtdbPostAd(post.id, resolved.orEmpty(), currentVer, now)
      resolved
    }.getOrElse { fallback }
  }

  fun pushPublicProfile(
    ownerId: String,
    username: String,
    displayName: String,
    bio: String,
    photoUrl: String?,
    monetagMeta: String,
    adsterraMeta: String,
    coverUrl: String? = null,
  ) {
    syncScope.launch {
      ensureFreshDynamicServers()
      pushPublicProfileInternal(
        ownerId = ownerId,
        username = username,
        displayName = displayName,
        bio = bio,
        photoUrl = photoUrl,
        monetagMeta = monetagMeta,
        adsterraMeta = adsterraMeta,
        coverUrl = coverUrl,
      )
    }
  }

  private fun pushPublicProfileInternal(
    ownerId: String,
    username: String,
    displayName: String,
    bio: String,
    photoUrl: String?,
    monetagMeta: String,
    adsterraMeta: String,
    coverUrl: String? = null,
  ) {
    if (!MetaTagValidator.isValidUsername(username)) return
    val assignedServer = resolveActiveTargetServer()
    val targetDb = targetDatabaseForWrite() ?: return
    val nowMs = System.currentTimeMillis()
    val safeName = displayName.trim().ifEmpty { "ClipNest Creator" }.take(60)
    val safeBio = bio.trim().take(240)
    val safePhoto = photoUrl?.take(500).orEmpty()
    val safeMonetag = monetagMeta.trim().take(MetaTagValidator.MAX_META_TAG_LENGTH)
    val safeAdsterra = adsterraMeta.trim().take(MetaTagValidator.MAX_META_TAG_LENGTH)

    val updates =
      linkedMapOf<String, Any>(
        "ownerId" to ownerId,
        "username" to username,
        "displayName" to safeName,
        "bio" to safeBio,
        "photoUrl" to safePhoto,
        "monetag_meta" to safeMonetag,
        "adsterra_meta" to safeAdsterra,
        "assignedServerId" to (assignedServer?.id ?: "primary"),
        "updatedAtMs" to nowMs,
      ).apply {
        if (!coverUrl.isNullOrBlank()) put("coverUrl", coverUrl.take(500))
      }
    targetDb.getReference(PATH_PUBLIC_PROFILES).child(username).updateChildren(updates)
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed syncing public profile @$username to RTDB (${assignedServer?.projectId ?: projectId})", err)
      }
    if (ownerId.isNotBlank()) {
      val userUpdates = updates.toMutableMap().apply {
        remove("ownerId")
        put("userId", ownerId)
      }
      targetDb.getReference(PATH_USERS).child(ownerId).updateChildren(userUpdates)
    }

    val dynFirestore = assignedServer?.let(::ensureDynamicFirestore)
    if (dynFirestore != null) {
      val fsPublic =
        linkedMapOf<String, Any>(
          "ownerId" to ownerId,
          "username" to username,
          "displayName" to safeName,
          "bio" to safeBio,
          "photoUrl" to safePhoto,
          "monetag_meta" to safeMonetag,
          "adsterra_meta" to safeAdsterra,
          "updatedAt" to FieldValue.serverTimestamp(),
        ).apply {
          if (!coverUrl.isNullOrBlank()) put("coverUrl", coverUrl.take(500))
        }
      dynFirestore.collection("public_profiles").document(username).set(fsPublic, SetOptions.merge())
        .addOnFailureListener { err ->
          Log.w(TAG, "Failed syncing public_profiles @$username to Dynamic Firestore", err)
        }
      if (ownerId.isNotBlank()) {
        val fsUser = fsPublic.toMutableMap().apply {
          remove("ownerId")
          put("userId", ownerId)
        }
        dynFirestore.collection("users").document(ownerId).set(fsUser, SetOptions.merge())
      }
    }
  }

  fun pushPublicChannelVideo(
    username: String,
    post: VideoPost,
  ) {
    syncScope.launch {
      ensureFreshDynamicServers()
      pushPublicChannelVideoInternal(username, post)
    }
  }

  private fun pushPublicChannelVideoInternal(
    username: String,
    post: VideoPost,
  ) {
    if (!MetaTagValidator.isValidUsername(username)) return
    val assignedServer = resolveActiveTargetServer()
    val targetDb = targetDatabaseForWrite() ?: return
    val payload =
      mapOf(
        "postId" to post.id,
        "ownerId" to post.authorId,
        "authorUsername" to username,
        "authorName" to post.authorName.take(60),
        "caption" to post.caption.take(500),
        "youtubeUrl" to post.youtubeUrl.take(300),
        "youtubeVideoId" to post.youtubeVideoId,
        "postType" to post.postType,
        "visibility" to "public",
        "assignedServerId" to (assignedServer?.id ?: "primary"),
        "updatedAtMs" to System.currentTimeMillis(),
      )
    targetDb
      .getReference(PATH_PUBLIC_PROFILES)
      .child(username)
      .child("videos")
      .child(post.id)
      .setValue(payload)
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed syncing public channel video ${post.id}", err)
      }

    val dynFirestore = assignedServer?.let(::ensureDynamicFirestore)
    if (dynFirestore != null) {
      dynFirestore
        .collection("public_profiles")
        .document(username)
        .collection("videos")
        .document(post.id)
        .set(
          mapOf(
            "postId" to post.id,
            "ownerId" to post.authorId,
            "authorUsername" to username,
            "authorName" to post.authorName.take(60),
            "caption" to post.caption.take(500),
            "youtubeUrl" to post.youtubeUrl.take(300),
            "youtubeVideoId" to post.youtubeVideoId,
            "postType" to post.postType,
            "visibility" to "public",
            "createdAt" to (post.createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
          SetOptions.merge(),
        )
    }
  }

  fun deletePublicChannelVideo(
    username: String,
    postId: String,
  ) {
    if (!MetaTagValidator.isValidUsername(username) || postId.isBlank()) return
    val active = activeDynamicServers()
    if (active.isNotEmpty()) {
      active.forEach { server ->
        ensureDynamicDatabase(server)
          ?.getReference(PATH_PUBLIC_PROFILES)
          ?.child(username)
          ?.child("videos")
          ?.child(postId)
          ?.removeValue()
        ensureDynamicFirestore(server)
          ?.collection("public_profiles")
          ?.document(username)
          ?.collection("videos")
          ?.document(postId)
          ?.delete()
      }
    } else if (dynamicServerStore.servers.value.isEmpty()) {
      ensurePrimaryDatabase()
        ?.getReference(PATH_PUBLIC_PROFILES)
        ?.child(username)
        ?.child("videos")
        ?.child(postId)
        ?.removeValue()
    }
  }

  fun getTodayRecordedEmbedShares(userId: String): Int {
    val prefs = appContext.getSharedPreferences(QUOTA_PREFS, Context.MODE_PRIVATE)
    val dayKey = currentDayKey()
    return prefs.getInt("count_${userId}_$dayKey", 0).coerceAtLeast(0)
  }

  fun recordTodayEmbedShare(userId: String) {
    val prefs = appContext.getSharedPreferences(QUOTA_PREFS, Context.MODE_PRIVATE)
    val dayKey = currentDayKey()
    val key = "count_${userId}_$dayKey"
    val next = prefs.getInt(key, 0).coerceAtLeast(0) + 1
    prefs.edit().putInt(key, next).apply()
  }

  fun getTodayRecordedMetaSaves(userId: String): Int {
    val prefs = appContext.getSharedPreferences(META_QUOTA_PREFS, Context.MODE_PRIVATE)
    val dayKey = currentDayKey()
    return prefs.getInt("meta_save_count_${userId}_$dayKey", 0).coerceAtLeast(0)
  }

  fun recordTodayMetaSave(userId: String) {
    val prefs = appContext.getSharedPreferences(META_QUOTA_PREFS, Context.MODE_PRIVATE)
    val dayKey = currentDayKey()
    val key = "meta_save_count_${userId}_$dayKey"
    val next = prefs.getInt(key, 0).coerceAtLeast(0) + 1
    prefs.edit().putInt(key, next).apply()
  }

  private fun currentDayKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

  // Local cache serialization helpers
  private fun ensureProjectCacheNamespace() {
    val metaPrefs = appContext.getSharedPreferences(CONFIG_META_PREFS, Context.MODE_PRIVATE)
    val cachedProject = metaPrefs.getString(KEY_SYNCED_PROJECT_ID, null)
    if (cachedProject == projectId) return

    metaPrefs.edit().clear().putString(KEY_SYNCED_PROJECT_ID, projectId).apply()
    appContext.getSharedPreferences(AD_SLOTS_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    appContext.getSharedPreferences(AD_SCRIPTS_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    appContext.getSharedPreferences(VIDEO_CONTROL_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    appContext.getSharedPreferences(USER_AD_CONTROL_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    appContext.getSharedPreferences(CACHE_CONTROL_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    appContext.getSharedPreferences(VIDEO_PROMOTE_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    appContext.getSharedPreferences(META_TAG_CONTROL_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    appContext.getSharedPreferences(COIN_BOOST_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    appContext.getSharedPreferences(DIRECT_LINKS_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    appContext.getSharedPreferences(BOOSTED_VIDEOS_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    appContext.getSharedPreferences(MODERATION_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    appContext.getSharedPreferences(REMOTE_POSTS_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    appContext.getSharedPreferences(RTDB_POST_AD_PREFS, Context.MODE_PRIVATE).edit().clear().apply()

    _configMeta.value = ConfigVersionMeta()
    _adSlots.value = defaultAdSlots()
    _adminAdScripts.value = emptyList()
    _videoControl.value = VideoControlConfig()
    _userAdControl.value = UserAdControlConfig()
    _cacheControl.value = CacheControlConfig()
    _promotedVideos.value = emptyList()
    _metaTagControl.value = MetaTagControlConfig()
    _coinBoostControl.value = CoinBoostControlConfig()
    _rewardClaimControl.value = RewardClaimControlConfig()
    _rewardSchedules.value = emptyMap()
    _directLinks.value = emptyList()
    _boostedVideos.value = emptyList()
    latestModerationState = AdminModerationState()
    _moderationState.value = latestModerationState
    _remotePosts.value = emptyList()
  }

  private fun lastConfigSyncTimestampMs(): Long =
    appContext.getSharedPreferences(CONFIG_META_PREFS, Context.MODE_PRIVATE)
      .getLong(KEY_LAST_CONFIG_SYNC_TS, 0L)

  private fun saveConfigSyncTimestamp(tsMs: Long) {
    appContext.getSharedPreferences(CONFIG_META_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_SYNCED_PROJECT_ID, projectId)
      .putLong(KEY_LAST_CONFIG_SYNC_TS, tsMs)
      .apply()
  }

  private fun readCachedConfigMeta(): ConfigVersionMeta {
    val prefs = appContext.getSharedPreferences(CONFIG_META_PREFS, Context.MODE_PRIVATE)
    return ConfigVersionMeta(
      configVersion = prefs.getLong(KEY_CONFIG_VERSION, 0L),
      updatedAtMs = prefs.getLong(KEY_CONFIG_UPDATED_AT, 0L),
    )
  }

  private fun saveCachedConfigMeta(meta: ConfigVersionMeta) {
    appContext.getSharedPreferences(CONFIG_META_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putLong(KEY_CONFIG_VERSION, meta.configVersion)
      .putLong(KEY_CONFIG_UPDATED_AT, meta.updatedAtMs)
      .apply()
    _configMeta.value = meta
  }

  private fun readCachedAdSlots(): List<AdSlotConfig> {
    val defaults = defaultAdSlots()
    val prefs = appContext.getSharedPreferences(AD_SLOTS_PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_AD_SLOTS_JSON, null) ?: return defaults
    return runCatching {
      val array = JSONArray(raw)
      val byPlacement = mutableMapOf<AdSlotPlacement, AdSlotConfig>()
      for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        val placementRaw = obj.optString("placement")
        val id = obj.optString("id")
        val placement =
          AdSlotPlacement.entries.firstOrNull { it.name == placementRaw || it.slotId == id }
            ?: continue
        byPlacement[placement] =
          AdSlotConfig(
            id = placement.slotId,
            placement = placement.name,
            title = obj.optString("title").ifBlank { placement.displayName },
            enabled = obj.optBoolean("enabled", true),
            adType = AdSlotType.safeValueOf(obj.optString("adType")).name,
            admobNativeUnitId = obj.optString("admobNativeUnitId"),
            adUrl = obj.optString("adUrl"),
            adHtml = obj.optString("adHtml"),
            slotCode = obj.optString("slotCode").ifBlank { placement.slotCode },
          )
      }
      defaults.map { base -> byPlacement[base.resolvedPlacement()] ?: base }
    }.getOrDefault(defaults)
  }

  private fun saveCachedAdSlots(slots: List<AdSlotConfig>, nowMs: Long) {
    val array = JSONArray()
    slots.forEach { slot ->
      array.put(
        JSONObject().apply {
          put("id", slot.id)
          put("placement", slot.placement)
          put("title", slot.title)
          put("enabled", slot.enabled)
          put("adType", slot.resolvedAdType().name)
          put("admobNativeUnitId", slot.admobNativeUnitId)
          put("adUrl", slot.adUrl)
          put("adHtml", slot.adHtml)
          put("slotCode", slot.slotCode)
        }
      )
    }
    appContext.getSharedPreferences(AD_SLOTS_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_AD_SLOTS_JSON, array.toString())
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _adSlots.value = slots
  }

  private fun readCachedAdScripts(): List<AdminAdScriptItem> {
    val prefs = appContext.getSharedPreferences(AD_SCRIPTS_PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_AD_SCRIPTS_JSON, null) ?: return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.getJSONObject(i)
          val id = obj.optString("id")
          if (id.isBlank()) continue
          add(
            AdminAdScriptItem(
              id = id,
              title = obj.optString("title"),
              enabled = obj.optBoolean("enabled", true),
              scriptCode = obj.optString("scriptCode"),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun saveCachedAdScripts(scripts: List<AdminAdScriptItem>, nowMs: Long) {
    val array = JSONArray()
    scripts.forEach { item ->
      array.put(
        JSONObject().apply {
          put("id", item.id)
          put("title", item.title)
          put("enabled", item.enabled)
          put("scriptCode", item.scriptCode)
        }
      )
    }
    appContext
      .getSharedPreferences(AD_SCRIPTS_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_AD_SCRIPTS_JSON, array.toString())
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _adminAdScripts.value = scripts
  }

  private fun readCachedVideoControl(): VideoControlConfig {
    val prefs = appContext.getSharedPreferences(VIDEO_CONTROL_PREFS, Context.MODE_PRIVATE)
    return VideoControlConfig(
      limitEnabled = prefs.getBoolean(KEY_VC_ENABLED, false),
      dailyLimit = prefs.getInt(KEY_VC_LIMIT, 5).coerceIn(1, 100),
      updatedAt = prefs.getLong(KEY_VC_UPDATED, 0L),
    )
  }

  private fun saveCachedVideoControl(config: VideoControlConfig, nowMs: Long) {
    appContext
      .getSharedPreferences(VIDEO_CONTROL_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putBoolean(KEY_VC_ENABLED, config.limitEnabled)
      .putInt(KEY_VC_LIMIT, config.dailyLimit)
      .putLong(KEY_VC_UPDATED, config.updatedAt)
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _videoControl.value = config
  }

  private fun readCachedMetaTagControl(): MetaTagControlConfig {
    val prefs = appContext.getSharedPreferences(META_TAG_CONTROL_PREFS, Context.MODE_PRIVATE)
    return MetaTagControlConfig(
      monetagBoxEnabled = prefs.getBoolean(KEY_MTC_MONETAG_ENABLED, true),
      adsterraBoxEnabled = prefs.getBoolean(KEY_MTC_ADSTERRA_ENABLED, true),
      dailySaveLimitEnabled = prefs.getBoolean(KEY_MTC_LIMIT_ENABLED, false),
      dailySaveLimit =
        prefs.getInt(KEY_MTC_DAILY_LIMIT, MetaTagControlConfig.DEFAULT_DAILY_SAVE_LIMIT),
      updatedAt = prefs.getLong(KEY_MTC_UPDATED, 0L),
    ).sanitized()
  }

  private fun saveCachedMetaTagControl(config: MetaTagControlConfig, nowMs: Long) {
    val safe = config.sanitized()
    appContext
      .getSharedPreferences(META_TAG_CONTROL_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putBoolean(KEY_MTC_MONETAG_ENABLED, safe.monetagBoxEnabled)
      .putBoolean(KEY_MTC_ADSTERRA_ENABLED, safe.adsterraBoxEnabled)
      .putBoolean(KEY_MTC_LIMIT_ENABLED, safe.dailySaveLimitEnabled)
      .putInt(KEY_MTC_DAILY_LIMIT, safe.dailySaveLimit)
      .putLong(KEY_MTC_UPDATED, safe.updatedAt)
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _metaTagControl.value = safe
  }

  private fun readCachedCoinBoostControl(): CoinBoostControlConfig {
    val prefs = appContext.getSharedPreferences(COIN_BOOST_PREFS, Context.MODE_PRIVATE)
    return CoinBoostControlConfig(
      enabled = prefs.getBoolean(KEY_CBC_ENABLED, true),
      secondsPerCoin =
        prefs.getInt(KEY_CBC_SEC_PER_COIN, CoinBoostControlConfig.DEFAULT_SECONDS_PER_COIN),
      coinsPerBoostStep =
        prefs.getInt(KEY_CBC_COINS_PER_STEP, CoinBoostControlConfig.DEFAULT_COINS_PER_STEP),
      boostMinutesPerStep =
        prefs.getInt(KEY_CBC_MIN_PER_STEP, CoinBoostControlConfig.DEFAULT_BOOST_MINUTES_PER_STEP),
      directLinkBoostMinutes =
        prefs.getInt(KEY_CBC_DL_MIN, CoinBoostControlConfig.DEFAULT_DIRECT_LINK_BOOST_MINUTES),
      maxBoostStepsPerPost =
        prefs.getInt(KEY_CBC_MAX_STEPS, CoinBoostControlConfig.DEFAULT_MAX_STEPS),
      promoCodeBonusCoins =
        prefs.getInt(KEY_CBC_PROMO_BONUS_COINS, CoinBoostControlConfig.DEFAULT_PROMO_CODE_BONUS_COINS),
      updatedAt = prefs.getLong(KEY_CBC_UPDATED, 0L),
    ).sanitized()
  }

  private fun saveCachedCoinBoostControl(config: CoinBoostControlConfig, nowMs: Long) {
    val safe = config.sanitized()
    appContext
      .getSharedPreferences(COIN_BOOST_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putBoolean(KEY_CBC_ENABLED, safe.enabled)
      .putInt(KEY_CBC_SEC_PER_COIN, safe.secondsPerCoin)
      .putInt(KEY_CBC_COINS_PER_STEP, safe.coinsPerBoostStep)
      .putInt(KEY_CBC_MIN_PER_STEP, safe.boostMinutesPerStep)
      .putInt(KEY_CBC_DL_MIN, safe.directLinkBoostMinutes)
      .putInt(KEY_CBC_MAX_STEPS, safe.maxBoostStepsPerPost)
      .putInt(KEY_CBC_PROMO_BONUS_COINS, safe.promoCodeBonusCoins)
      .putLong(KEY_CBC_UPDATED, safe.updatedAt)
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _coinBoostControl.value = safe
  }

  private fun readCachedRewardSchedules(): Map<String, RewardGroupSchedule> {
    val prefs = appContext.getSharedPreferences(REWARD_SCHEDULES_PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_REWARD_SCHEDULES_JSON, null) ?: return emptyMap()
    return runCatching {
      val root = JSONObject(raw)
      buildMap {
        for (code in RewardGroupSchedule.VALID_CODES) {
          val o = root.optJSONObject(code) ?: continue
          put(
            code,
            RewardGroupSchedule(
              groupCode = code,
              enabled = o.optBoolean("enabled", false),
              dateText = o.optString("dateText", ""),
              dayName = o.optString("dayName", ""),
              timeText = o.optString("timeText", ""),
              targetTimeMs = o.optLong("targetTimeMs", 0L),
              savedAtMs = o.optLong("savedAtMs", 0L),
              entryLockUntilMs = o.optLong("entryLockUntilMs", 0L),
              englishNote = o.optString("englishNote", ""),
              banglaNote = o.optString("banglaNote", ""),
              rewardLinkOrCode = o.optString("rewardLinkOrCode", ""),
              updatedAt = o.optLong("updatedAt", 0L),
            ).sanitized(),
          )
        }
      }
    }.getOrDefault(emptyMap())
  }

  private fun saveCachedRewardSchedules(
    schedules: Map<String, RewardGroupSchedule>,
    nowMs: Long,
  ) {
    val clean =
      buildMap {
        schedules.forEach { (key, s) ->
          val code = key.trim().uppercase(java.util.Locale.US)
          if (code in RewardGroupSchedule.VALID_CODES) {
            put(code, s.copy(groupCode = code).sanitized())
          }
        }
      }
    val root = JSONObject()
    clean.forEach { (code, s) ->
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
          put("updatedAt", s.updatedAt)
        },
      )
    }
    appContext
      .getSharedPreferences(REWARD_SCHEDULES_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_REWARD_SCHEDULES_JSON, root.toString())
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _rewardSchedules.value = clean
  }

  private fun readCachedRewardClaimControl(): RewardClaimControlConfig {
    val prefs = appContext.getSharedPreferences(REWARD_CLAIM_CONTROL_PREFS, Context.MODE_PRIVATE)
    return RewardClaimControlConfig(
      minFollowersToJoin =
        prefs.getLong(
          KEY_RCC_MIN_FOLLOWERS,
          RewardClaimControlConfig.DEFAULT_MIN_FOLLOWERS_TO_JOIN,
        ),
      editProfileTermsText =
        prefs.getString(KEY_RCC_TERMS, null)
          ?.takeIf { it.isNotBlank() }
          ?: ProfileOnboardingDefaults.TERMS_TEXT_BN,
      updatedAt = prefs.getLong(KEY_RCC_UPDATED_AT, 0L),
    ).sanitized()
  }

  private fun saveCachedRewardClaimControl(
    config: RewardClaimControlConfig,
    nowMs: Long,
  ) {
    val safe = config.sanitized()
    appContext
      .getSharedPreferences(REWARD_CLAIM_CONTROL_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putLong(KEY_RCC_MIN_FOLLOWERS, safe.minFollowersToJoin)
      .putString(KEY_RCC_TERMS, safe.editProfileTermsText)
      .putLong(KEY_RCC_UPDATED_AT, safe.updatedAt)
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _rewardClaimControl.value = safe
  }

  private fun readCachedDirectLinks(): List<DirectLinkAdItem> {
    val prefs = appContext.getSharedPreferences(DIRECT_LINKS_PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_DIRECT_LINKS_JSON, null) ?: return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          val url = o.optString("url").trim()
          if (!DirectLinkValidator.isSafeHttpUrl(url)) continue
          add(
            DirectLinkAdItem(
              id = o.optString("id"),
              title = o.optString("title"),
              url = url,
              enabled = o.optBoolean("enabled", true),
              createdAtMs = o.optLong("createdAtMs", 0L),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun saveCachedDirectLinks(items: List<DirectLinkAdItem>, nowMs: Long) {
    val arr = JSONArray()
    items.forEach { item ->
      if (!DirectLinkValidator.isSafeHttpUrl(item.url)) return@forEach
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("title", item.title)
          put("url", item.url)
          put("enabled", item.enabled)
          put("createdAtMs", item.createdAtMs)
        }
      )
    }
    appContext
      .getSharedPreferences(DIRECT_LINKS_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_DIRECT_LINKS_JSON, arr.toString())
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _directLinks.value = items
  }

  private fun readCachedBoostedVideos(): List<BoostedVideoRecord> {
    val prefs = appContext.getSharedPreferences(BOOSTED_VIDEOS_PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_BOOSTED_VIDEOS_JSON, null) ?: return emptyList()
    val nowMs = System.currentTimeMillis()
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          val expires = o.optLong("boostExpiresAtMs", 0L)
          if (expires <= nowMs) continue
          add(
            BoostedVideoRecord(
              id = o.optString("id"),
              postId = o.optString("postId"),
              youtubeVideoId = o.optString("youtubeVideoId"),
              authorId = o.optString("authorId"),
              boostExpiresAtMs = expires,
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun saveCachedBoostedVideos(items: List<BoostedVideoRecord>, nowMs: Long) {
    val arr = JSONArray()
    items.forEach { item ->
      if (item.boostExpiresAtMs <= nowMs) return@forEach
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("postId", item.postId)
          put("youtubeVideoId", item.youtubeVideoId)
          put("authorId", item.authorId)
          put("boostExpiresAtMs", item.boostExpiresAtMs)
        }
      )
    }
    appContext
      .getSharedPreferences(BOOSTED_VIDEOS_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_BOOSTED_VIDEOS_JSON, arr.toString())
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _boostedVideos.value = items.filter { it.boostExpiresAtMs > nowMs }
  }

  private fun readCachedUserAdControl(): UserAdControlConfig {
    val prefs = appContext.getSharedPreferences(USER_AD_CONTROL_PREFS, Context.MODE_PRIVATE)
    return UserAdControlConfig(
      longVideoDelaySeconds =
        prefs.getInt(KEY_UAC_LONG_SEC, UserAdControlConfig.DEFAULT_LONG_VIDEO_DELAY_SECONDS),
      reelDelaySeconds =
        prefs.getInt(KEY_UAC_REEL_SEC, UserAdControlConfig.DEFAULT_REEL_DELAY_SECONDS),
      updatedAt = prefs.getLong(KEY_UAC_UPDATED, 0L),
    ).sanitized()
  }

  private fun saveCachedUserAdControl(config: UserAdControlConfig, nowMs: Long) {
    val safe = config.sanitized()
    appContext
      .getSharedPreferences(USER_AD_CONTROL_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putInt(KEY_UAC_LONG_SEC, safe.longVideoDelaySeconds)
      .putInt(KEY_UAC_REEL_SEC, safe.reelDelaySeconds)
      .putLong(KEY_UAC_UPDATED, safe.updatedAt)
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _userAdControl.value = safe
  }

  private fun readCachedCacheControl(): CacheControlConfig {
    val prefs = appContext.getSharedPreferences(CACHE_CONTROL_PREFS, Context.MODE_PRIVATE)
    return CacheControlConfig(
      cacheIntervalMinutes =
        prefs.getInt(KEY_CC_INTERVAL_MIN, CacheControlConfig.DEFAULT_CACHE_INTERVAL_MINUTES),
      maxReadPerCacheFetch =
        prefs.getInt(KEY_CC_MAX_READS, CacheControlConfig.DEFAULT_MAX_READ_PER_CACHE_FETCH),
      updatedAt = prefs.getLong(KEY_CC_UPDATED, 0L),
    ).sanitized()
  }

  private fun saveCachedCacheControl(config: CacheControlConfig, nowMs: Long) {
    val safe = config.sanitized()
    appContext
      .getSharedPreferences(CACHE_CONTROL_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putInt(KEY_CC_INTERVAL_MIN, safe.cacheIntervalMinutes)
      .putInt(KEY_CC_MAX_READS, safe.maxReadPerCacheFetch)
      .putLong(KEY_CC_UPDATED, safe.updatedAt)
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _cacheControl.value = safe
  }

  private fun readCachedPromotedVideos(): List<PromotedVideoItem> {
    val prefs = appContext.getSharedPreferences(VIDEO_PROMOTE_PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_VIDEO_PROMOTE_JSON, null) ?: return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          val link = o.optString("videoLink").trim()
          if (link.isBlank()) continue
          add(
            PromotedVideoItem(
              id = o.optString("id"),
              videoLink = link,
              youtubeVideoId = o.optString("youtubeVideoId"),
              postId = o.optString("postId"),
              createdAtMs = o.optLong("createdAtMs", 0L),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun saveCachedPromotedVideos(items: List<PromotedVideoItem>, nowMs: Long) {
    val arr = JSONArray()
    items.forEach { item ->
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("videoLink", item.videoLink)
          put("youtubeVideoId", item.youtubeVideoId)
          put("postId", item.postId)
          put("createdAtMs", item.createdAtMs)
        }
      )
    }
    appContext
      .getSharedPreferences(VIDEO_PROMOTE_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_VIDEO_PROMOTE_JSON, arr.toString())
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _promotedVideos.value = items
  }

  private fun readCachedModerationState(): AdminModerationState {
    val prefs = appContext.getSharedPreferences(MODERATION_PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_MODERATION_JSON, null) ?: return AdminModerationState()
    return runCatching {
      val root = JSONObject(raw)
      val videosArr = root.optJSONArray("deleted_videos") ?: JSONArray()
      val usersArr = root.optJSONArray("deleted_users") ?: JSONArray()
      val adsArr = root.optJSONArray("deleted_user_ads") ?: JSONArray()
      val videos =
        buildList {
          for (i in 0 until videosArr.length()) {
            val o = videosArr.getJSONObject(i)
            add(
              AdminDeletedVideoRule(
                id = o.optString("id"),
                postId = o.optString("postId"),
                youtubeUrl = o.optString("youtubeUrl"),
                youtubeVideoId = o.optString("youtubeVideoId"),
                targetUserId = o.optString("targetUserId"),
                targetUsername = o.optString("targetUsername"),
                reason = o.optString("reason"),
                createdAtMs = o.optLong("createdAtMs"),
              )
            )
          }
        }
      val users =
        buildList {
          for (i in 0 until usersArr.length()) {
            val o = usersArr.getJSONObject(i)
            add(
              AdminDeletedUserRule(
                id = o.optString("id"),
                targetUserId = o.optString("targetUserId"),
                targetUsername = o.optString("targetUsername"),
                youtubeUrl = o.optString("youtubeUrl"),
                reason = o.optString("reason"),
                createdAtMs = o.optLong("createdAtMs"),
              )
            )
          }
        }
      val ads =
        buildList {
          for (i in 0 until adsArr.length()) {
            val o = adsArr.getJSONObject(i)
            add(
              AdminDeletedUserAdRule(
                id = o.optString("id"),
                postId = o.optString("postId"),
                youtubeUrl = o.optString("youtubeUrl"),
                youtubeVideoId = o.optString("youtubeVideoId"),
                targetUserId = o.optString("targetUserId"),
                targetUsername = o.optString("targetUsername"),
                reason = o.optString("reason"),
                createdAtMs = o.optLong("createdAtMs"),
              )
            )
          }
        }
      AdminModerationState(videos, users, ads)
    }.getOrDefault(AdminModerationState())
  }

  private fun saveCachedModerationState(state: AdminModerationState, nowMs: Long) {
    val root = JSONObject()
    val videosArr = JSONArray()
    state.deletedVideos.forEach { v ->
      videosArr.put(
        JSONObject().apply {
          put("id", v.id)
          put("postId", v.postId)
          put("youtubeUrl", v.youtubeUrl)
          put("youtubeVideoId", v.youtubeVideoId)
          put("targetUserId", v.targetUserId)
          put("targetUsername", v.targetUsername)
          put("reason", v.reason)
          put("createdAtMs", v.createdAtMs)
        }
      )
    }
    val usersArr = JSONArray()
    state.deletedUsers.forEach { u ->
      usersArr.put(
        JSONObject().apply {
          put("id", u.id)
          put("targetUserId", u.targetUserId)
          put("targetUsername", u.targetUsername)
          put("youtubeUrl", u.youtubeUrl)
          put("reason", u.reason)
          put("createdAtMs", u.createdAtMs)
        }
      )
    }
    val adsArr = JSONArray()
    state.deletedUserAds.forEach { a ->
      adsArr.put(
        JSONObject().apply {
          put("id", a.id)
          put("postId", a.postId)
          put("youtubeUrl", a.youtubeUrl)
          put("youtubeVideoId", a.youtubeVideoId)
          put("targetUserId", a.targetUserId)
          put("targetUsername", a.targetUsername)
          put("reason", a.reason)
          put("createdAtMs", a.createdAtMs)
        }
      )
    }
    root.put("deleted_videos", videosArr)
    root.put("deleted_users", usersArr)
    root.put("deleted_user_ads", adsArr)
    appContext
      .getSharedPreferences(MODERATION_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_MODERATION_JSON, root.toString())
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _moderationState.value = state
  }

  private fun readRemotePostsTimestampMs(): Long =
    appContext.getSharedPreferences(REMOTE_POSTS_PREFS, Context.MODE_PRIVATE)
      .getLong(KEY_CACHE_TS, 0L)

  private fun readCachedRemotePosts(): List<VideoPost> {
    val prefs = appContext.getSharedPreferences(REMOTE_POSTS_PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_REMOTE_POSTS_JSON, null) ?: return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          val createdMs = o.optLong("createdAtMs", 0L)
          val updatedMs = o.optLong("updatedAtMs", createdMs)
          add(
            VideoPost(
              id = o.optString("id"),
              authorId = o.optString("authorId"),
              authorName = o.optString("authorName").ifBlank { "ClipNest Creator" },
              authorPhotoUrl = o.optString("authorPhotoUrl").ifBlank { null },
              authorUsername = o.optString("authorUsername"),
              caption = o.optString("caption"),
              youtubeUrl = o.optString("youtubeUrl"),
              youtubeVideoId = o.optString("youtubeVideoId"),
              postType = o.optString("postType").ifBlank { PostType.VIDEO.name },
              userAdScript = o.optString("userAdScript"),
              visibility = o.optString("visibility").ifBlank { "public" },
              status = o.optString("status").ifBlank { "published" },
              hiddenReason = o.optString("hiddenReason"),
              reportCount = o.optLong("reportCount", 0L),
              viewCount = o.optLong("viewCount", 0L),
              likeCount = o.optLong("likeCount", 0L),
              commentCount = o.optLong("commentCount", 0L),
              shareCount = o.optLong("shareCount", 0L),
              createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else Timestamp.now(),
              updatedAt = if (updatedMs > 0L) Timestamp(Date(updatedMs)) else Timestamp.now(),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun saveCachedRemotePosts(posts: List<VideoPost>, nowMs: Long) {
    val arr = JSONArray()
    posts.forEach { p ->
      arr.put(
        JSONObject().apply {
          put("id", p.id)
          put("authorId", p.authorId)
          put("authorName", p.authorName)
          put("authorPhotoUrl", p.authorPhotoUrl.orEmpty())
          put("authorUsername", p.authorUsername)
          put("caption", p.caption)
          put("youtubeUrl", p.youtubeUrl)
          put("youtubeVideoId", p.youtubeVideoId)
          put("postType", p.postType)
          put("userAdScript", p.userAdScript)
          put("visibility", p.visibility)
          put("status", p.status)
          put("hiddenReason", p.hiddenReason)
          put("reportCount", p.reportCount)
          put("viewCount", p.viewCount)
          put("likeCount", p.likeCount)
          put("commentCount", p.commentCount)
          put("shareCount", p.shareCount)
          put("createdAtMs", p.createdAt?.toDate()?.time ?: 0L)
          put("updatedAtMs", p.updatedAt?.toDate()?.time ?: 0L)
        }
      )
    }
    appContext.getSharedPreferences(REMOTE_POSTS_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_REMOTE_POSTS_JSON, arr.toString())
      .putLong(KEY_CACHE_TS, nowMs)
      .apply()
    _remotePosts.value = posts
  }

  private fun readCachedRtdbPostAd(postId: String): TimedCacheEntry<String>? {
    val raw =
      appContext.getSharedPreferences(RTDB_POST_AD_PREFS, Context.MODE_PRIVATE)
        .getString("ad_$postId", null) ?: return null
    return runCatching {
      val obj = JSONObject(raw)
      val ts = obj.optLong("ts", 0L)
      val ver = obj.optLong("cfgVer", 0L)
      val script = obj.optString("script", "")
      if (ts > 0L) TimedCacheEntry(data = script, timestampMs = ts, configVersion = ver) else null
    }.getOrNull()
  }

  private fun saveCachedRtdbPostAd(postId: String, script: String, configVersion: Long, nowMs: Long) {
    val json =
      JSONObject().apply {
        put("ts", nowMs)
        put("cfgVer", configVersion)
        put("script", script)
      }
    appContext.getSharedPreferences(RTDB_POST_AD_PREFS, Context.MODE_PRIVATE)
      .edit()
      .putString("ad_$postId", json.toString())
      .apply()
  }

  private companion object {
    const val TAG = "SharedFirebaseSync"
    const val SHARED_APP_NAME = "clipnest_shared_e05a1"
    const val PATH_AD_SLOTS = "clipnest/ad_slots"
    const val PATH_ADMIN_AD_SCRIPTS = "clipnest/admin_ad_scripts"
    const val PATH_DYNAMIC_SERVERS = "clipnest/dynamic_servers"
    const val PATH_CONFIG_META = "clipnest/config_meta"
    const val PATH_RR_COUNTER = "clipnest/rr_counter"
    const val PATH_POSTS = "clipnest/posts"
    const val PATH_POST_VIEWS = "clipnest/post_views"
    const val PATH_POST_LIKES = "clipnest/post_likes"
    const val PATH_USER_LIKES = "clipnest/user_likes"
    const val PATH_POST_COMMENTS = "clipnest/post_comments"
    const val PATH_POST_SHARES = "clipnest/post_shares"
    const val PATH_REPORTS = "clipnest/reports"
    const val PATH_USERS = "clipnest/users"
    const val PATH_PUBLIC_PROFILES = "clipnest/public_profiles"
    const val PATH_VIDEO_CONTROL = "clipnest/video_control"
    const val PATH_USER_AD_CONTROL = "clipnest/user_ad_control"
    const val PATH_CACHE_CONTROL = "clipnest/cache_control"
    const val PATH_VIDEO_PROMOTE = "clipnest/video_promote"
    const val PATH_META_TAG_CONTROL = "clipnest/meta_tag_control"
    const val PATH_COIN_BOOST_CONTROL = "clipnest/coin_boost_control"
    const val PATH_REWARD_CLAIM_CONTROL = "clipnest/reward_claim_control"
    const val PATH_REWARD_SCHEDULES = "clipnest/reward_schedules"
    const val PATH_DIRECT_LINKS = "clipnest/direct_links"
    const val PATH_BOOSTED_VIDEOS = "clipnest/boosted_videos"
    const val PATH_PROMO_BONUS_CLAIMS = "clipnest/promo_bonus_claims"
    const val PATH_MODERATION = "clipnest/moderation"
    const val DYNAMIC_SERVER_CHECK_TTL_MS = 15_000L

    const val CONFIG_META_PREFS = "clipnest_user_config_meta_cache"
    const val KEY_SYNCED_PROJECT_ID = "synced_project_id"
    const val KEY_LAST_CONFIG_SYNC_TS = "last_config_sync_ts"
    const val KEY_CONFIG_VERSION = "config_version"
    const val KEY_CONFIG_UPDATED_AT = "config_updated_at"
    const val KEY_CACHE_TS = "cache_timestamp_ms"

    const val AD_SLOTS_PREFS = "clipnest_user_ad_slots_cache"
    const val KEY_AD_SLOTS_JSON = "ad_slots_json"
    const val AD_SCRIPTS_PREFS = "clipnest_user_admin_ad_scripts"
    const val KEY_AD_SCRIPTS_JSON = "admin_ad_scripts_json"
    const val VIDEO_CONTROL_PREFS = "clipnest_user_video_control"
    const val KEY_VC_ENABLED = "vc_limit_enabled"
    const val KEY_VC_LIMIT = "vc_daily_limit"
    const val KEY_VC_UPDATED = "vc_updated_at"
    const val REWARD_CLAIM_CONTROL_PREFS = "clipnest_user_reward_claim_control"
    const val KEY_RCC_MIN_FOLLOWERS = "rcc_min_followers"
    const val KEY_RCC_TERMS = "rcc_terms_text"
    const val KEY_RCC_UPDATED_AT = "rcc_updated_at"
    const val USER_AD_CONTROL_PREFS = "clipnest_user_ad_control"
    const val KEY_UAC_LONG_SEC = "uac_long_delay_sec"
    const val KEY_UAC_REEL_SEC = "uac_reel_delay_sec"
    const val KEY_UAC_UPDATED = "uac_updated_at"
    const val CACHE_CONTROL_PREFS = "clipnest_user_cache_control"
    const val KEY_CC_INTERVAL_MIN = "cc_interval_minutes"
    const val KEY_CC_MAX_READS = "cc_max_reads_per_cache"
    const val KEY_CC_UPDATED = "cc_updated_at"
    const val VIDEO_PROMOTE_PREFS = "clipnest_user_video_promote"
    const val KEY_VIDEO_PROMOTE_JSON = "video_promote_json"
    const val META_TAG_CONTROL_PREFS = "clipnest_user_meta_tag_control"
    const val KEY_MTC_MONETAG_ENABLED = "mtc_monetag_enabled"
    const val KEY_MTC_ADSTERRA_ENABLED = "mtc_adsterra_enabled"
    const val KEY_MTC_LIMIT_ENABLED = "mtc_limit_enabled"
    const val KEY_MTC_DAILY_LIMIT = "mtc_daily_limit"
    const val KEY_MTC_UPDATED = "mtc_updated_at"
    const val COIN_BOOST_PREFS = "clipnest_user_coin_boost_control"
    const val PROMO_BONUS_PREFS = "clipnest_promo_bonus_claims"
    const val KEY_CBC_ENABLED = "cbc_enabled"
    const val KEY_CBC_SEC_PER_COIN = "cbc_sec_per_coin"
    const val KEY_CBC_COINS_PER_STEP = "cbc_coins_per_step"
    const val KEY_CBC_MIN_PER_STEP = "cbc_min_per_step"
    const val KEY_CBC_DL_MIN = "cbc_dl_min"
    const val KEY_CBC_MAX_STEPS = "cbc_max_steps"
    const val KEY_CBC_PROMO_BONUS_COINS = "cbc_promo_bonus_coins"
    const val KEY_CBC_UPDATED = "cbc_updated_at"
    const val REWARD_SCHEDULES_PREFS = "clipnest_user_reward_schedules"
    const val KEY_REWARD_SCHEDULES_JSON = "reward_schedules_json"
    const val DIRECT_LINKS_PREFS = "clipnest_user_direct_links"
    const val KEY_DIRECT_LINKS_JSON = "direct_links_json"
    const val BOOSTED_VIDEOS_PREFS = "clipnest_user_boosted_videos"
    const val KEY_BOOSTED_VIDEOS_JSON = "boosted_videos_json"
    const val MODERATION_PREFS = "clipnest_user_moderation"
    const val KEY_MODERATION_JSON = "moderation_json"
    const val REMOTE_POSTS_PREFS = "clipnest_user_remote_posts_cache"
    const val KEY_REMOTE_POSTS_JSON = "remote_posts_json"
    const val RTDB_POST_AD_PREFS = "clipnest_user_rtdb_post_ad_cache"
    const val QUOTA_PREFS = "clipnest_user_daily_embed_quota"
    const val META_QUOTA_PREFS = "clipnest_user_daily_meta_quota"
  }
}
