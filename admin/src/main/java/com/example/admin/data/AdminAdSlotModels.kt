package com.example.admin.data

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AdSlotPlacement(
  val slotId: String,
  val displayName: String,
  val cadenceLabel: String,
  val recommendedSize: String,
  val slotCode: String,
) {
  HOME_FEED(
    slotId = "home_feed_6_videos",
    displayName = "Home Feed Ad Slot",
    cadenceLabel = "After every 6 long videos",
    recommendedSize = "Banner / Card (320×140)",
    slotCode = "CN-HOME-6V",
  ),
  REELS_PLAYER(
    slotId = "reels_player_6_reels",
    displayName = "Reels Player Ad Slot",
    cadenceLabel = "After every 6 reel videos",
    recommendedSize = "Full-Screen Reel (9:16)",
    slotCode = "CN-REEL-6R",
  ),
  STORY_BAR(
    slotId = "story_bar_single_slot",
    displayName = "Story Bar Ad Slot",
    cadenceLabel = "1 slot in Story bar",
    recommendedSize = "Vertical Card (126×210)",
    slotCode = "CN-STORY-1",
  ),
  REELS_FOUR_CARD_GRID(
    slotId = "reels_4_card_grid_slot",
    displayName = "Reels 4-Card Grid Ad Slot",
    cadenceLabel = "1 of 4 cards in Reels block",
    recommendedSize = "Grid Card (3:4)",
    slotCode = "CN-GRID4-1",
  ),
  WATCH_UP_NEXT(
    slotId = "watch_up_next_slot",
    displayName = "Watch Up Next Ad Slot",
    cadenceLabel = "After 2nd video in Up Next",
    recommendedSize = "Banner / Card (320×110)",
    slotCode = "CN-WATCH-UPNEXT",
  ),
}

enum class AdminAdType(val label: String) {
  WEBVIEW_ADSTERRA("WebView / Adsterra"),
  ADMOB_NATIVE("Google AdMob Native");

  companion object {
    fun safeValueOf(raw: String?): AdminAdType {
      val clean = raw?.trim().orEmpty()
      return entries.firstOrNull { it.name.equals(clean, ignoreCase = true) } ?: WEBVIEW_ADSTERRA
    }
  }
}

data class AdminAdSlotConfig(
  val id: String,
  val placement: AdSlotPlacement,
  val title: String,
  val enabled: Boolean,
  val adType: AdminAdType = AdminAdType.WEBVIEW_ADSTERRA,
  val admobNativeUnitId: String = "",
  val adUrl: String,
  val adHtml: String,
  val slotCode: String,
)

fun defaultAdminAdSlots(): List<AdminAdSlotConfig> =
  AdSlotPlacement.entries.map { p ->
    AdminAdSlotConfig(
      id = p.slotId,
      placement = p,
      title = p.displayName,
      enabled = true,
      adType = AdminAdType.WEBVIEW_ADSTERRA,
      admobNativeUnitId = "",
      adUrl = "",
      adHtml = "",
      slotCode = p.slotCode,
    )
  }

class AdminAdSlotsStore(context: Context) {
  private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val firebaseSync = AdminFirebaseSync(context.applicationContext)
  private val dynamicServerCache = DynamicServerLocalCache(context.applicationContext)
  private val adScriptCache = AdminAdScriptLocalCache(context.applicationContext)
  private val videoControlCache = VideoControlLocalCache(context.applicationContext)
  private val userAdControlCache = UserAdControlLocalCache(context.applicationContext)
  private val cacheControlCache = CacheControlLocalCache(context.applicationContext)
  private val videoPromoteCache = VideoPromoteLocalCache(context.applicationContext)
  private val metaTagControlCache = MetaTagControlLocalCache(context.applicationContext)
  private val coinBoostControlCache = CoinBoostControlLocalCache(context.applicationContext)
  private val rewardClaimControlCache = RewardClaimControlLocalCache(context.applicationContext)
  private val rewardSchedulesCache = AdminRewardSchedulesLocalCache(context.applicationContext)
  private val promoterScheduleCache = AdminPromoterScheduleLocalCache(context.applicationContext)
  private val directLinkCache = DirectLinkLocalCache(context.applicationContext)
  private val metaVerifyRepository =
    AdminMetaVerifyRepository(context.applicationContext, firebaseSync)

  private val _slots = MutableStateFlow(defaultAdminAdSlots())
  val slots: StateFlow<List<AdminAdSlotConfig>> = _slots.asStateFlow()

  val configMeta: StateFlow<AdminConfigVersionMeta> = firebaseSync.configMeta

  val dynamicServers: StateFlow<List<DynamicServerConfig>> = dynamicServerCache.servers

  val adminAdScripts: StateFlow<List<AdminAdScriptItem>> = adScriptCache.scripts

  val videoControl: StateFlow<VideoControlConfig> = videoControlCache.config

  val userAdControl: StateFlow<UserAdControlConfig> = userAdControlCache.config

  val cacheControl: StateFlow<CacheControlConfig> = cacheControlCache.config

  val promotedVideos: StateFlow<List<PromotedVideoItem>> = videoPromoteCache.items

  val metaTagControl: StateFlow<MetaTagControlConfig> = metaTagControlCache.config

  val coinBoostControl: StateFlow<CoinBoostControlConfig> = coinBoostControlCache.config

  val rewardClaimControl: StateFlow<RewardClaimControlConfig> = rewardClaimControlCache.config

  private val _secretRewards = MutableStateFlow<List<AdminSecretRewardEntry>>(emptyList())
  val secretRewards: StateFlow<List<AdminSecretRewardEntry>> = _secretRewards.asStateFlow()

  private val _viewerListVideos = MutableStateFlow<List<AdminViewerVideoItem>>(emptyList())
  val viewerListVideos: StateFlow<List<AdminViewerVideoItem>> = _viewerListVideos.asStateFlow()

  private val _viewerListLoading = MutableStateFlow(false)
  val viewerListLoading: StateFlow<Boolean> = _viewerListLoading.asStateFlow()

  val rewardSchedules: StateFlow<Map<String, RewardGroupSchedule>> = rewardSchedulesCache.schedules

  private val _promoters = MutableStateFlow<List<AdminPromoterEntry>>(emptyList())
  val promoters: StateFlow<List<AdminPromoterEntry>> = _promoters.asStateFlow()

  val promoterSchedule: StateFlow<AdminPromoterSchedule> = promoterScheduleCache.schedule

  private val _groupActivityUsers = MutableStateFlow<List<AdminGroupActivityUser>>(emptyList())
  val groupActivityUsers: StateFlow<List<AdminGroupActivityUser>> = _groupActivityUsers.asStateFlow()

  val directLinks: StateFlow<List<DirectLinkAdItem>> = directLinkCache.items

  private val _rtdbReports = MutableStateFlow<List<AdminReportedVideoItem>>(emptyList())
  private val _firestoreReports = MutableStateFlow<List<AdminReportedVideoItem>>(emptyList())
  private val _reportedVideos = MutableStateFlow<List<AdminReportedVideoItem>>(emptyList())
  val reportedVideos: StateFlow<List<AdminReportedVideoItem>> = _reportedVideos.asStateFlow()

  private val _moderationState = MutableStateFlow(AdminModerationActionState())
  val moderationState: StateFlow<AdminModerationActionState> = _moderationState.asStateFlow()

  val universalMetaTags: StateFlow<List<String>> = metaVerifyRepository.metaTags
  val adminAuthState: StateFlow<AdminAuthState> = metaVerifyRepository.authState
  val metaVerifySyncing: StateFlow<Boolean> = metaVerifyRepository.isSyncing
  val metaVerifyStatusMessage: StateFlow<String?> = metaVerifyRepository.statusMessage
  val allowedAdminEmail: String = metaVerifyRepository.allowedAdminEmail
  val publicHostingUrl: String = metaVerifyRepository.publicHostingUrl

  private val _isDarkMode = MutableStateFlow(prefs.getBoolean(KEY_DARK_MODE, false))
  val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

  val syncStatus: StateFlow<AdminSyncStatus> = firebaseSync.syncStatus

  init {
    firebaseSync.startObserving(
      currentSlotsProvider = { _slots.value },
      onRemoteSlots = { remoteList ->
        persistLocalOnly(remoteList)
      },
      onRemoteDynamicServers = { remoteServers ->
        dynamicServerCache.saveLocal(remoteServers)
      },
      onRemoteAdScripts = { remoteScripts ->
        adScriptCache.saveLocal(remoteScripts)
      },
      onRemoteVideoControl = { remoteVc ->
        videoControlCache.saveLocal(remoteVc)
      },
      onRemoteUserAdControl = { remoteUac ->
        userAdControlCache.saveLocal(remoteUac)
      },
      onRemoteCacheControl = { remoteCc ->
        cacheControlCache.saveLocal(remoteCc)
      },
      onRemoteVideoPromote = { remotePromoted ->
        videoPromoteCache.saveLocal(remotePromoted)
      },
      onRemoteReports = { remoteReports ->
        _rtdbReports.value = remoteReports
        mergeReports()
      },
      onRemoteModeration = { remoteMod ->
        _moderationState.value = remoteMod
        mergeReports()
      },
      onRemoteMetaTagControl = { remoteMtc ->
        metaTagControlCache.saveLocal(remoteMtc)
      },
      onRemoteCoinBoostControl = { remoteCbc ->
        coinBoostControlCache.saveLocal(remoteCbc)
      },
      onRemoteRewardClaimControl = { remoteRcc ->
        rewardClaimControlCache.saveLocal(remoteRcc)
      },
      onRemoteSecretRewards = { remoteSr ->
        _secretRewards.value = remoteSr
      },
      onRemoteDirectLinks = { remoteLinks ->
        directLinkCache.saveLocal(remoteLinks)
      },
      onRemoteRewardSchedules = { remoteSchedules ->
        rewardSchedulesCache.replaceAll(remoteSchedules)
      },
      onRemotePromoters = { remotePromoters ->
        _promoters.value = remotePromoters
      },
      onRemotePromoterSchedule = { remotePromoterSchedule ->
        promoterScheduleCache.save(remotePromoterSchedule)
      },
      onRemoteGroupActivity = { remoteUsers ->
        _groupActivityUsers.value = remoteUsers
      },
    )
    refreshReportedVideos()
  }

  private fun mergeReports() {
    val deletedPostIds = _moderationState.value.deletedVideos.mapNotNull { it.postId.takeIf(String::isNotBlank) }.toSet()
    val deletedUserIds = _moderationState.value.deletedUsers.mapNotNull { it.targetUserId.takeIf(String::isNotBlank) }.toSet()
    val byPostId = linkedMapOf<String, AdminReportedVideoItem>()
    (_rtdbReports.value + _firestoreReports.value).forEach { item ->
      if (item.postId !in deletedPostIds && item.postAuthorId !in deletedUserIds) {
        val existing = byPostId[item.postId]
        if (existing == null || item.createdAtMs > existing.createdAtMs) {
          byPostId[item.postId] = item
        }
      }
    }
    _reportedVideos.value = byPostId.values.sortedByDescending { it.createdAtMs }
  }

  fun refreshReportedVideos() {
    storeScope.launch {
      val fsReports = metaVerifyRepository.fetchFirestoreReportedVideos()
      _firestoreReports.value = fsReports
      mergeReports()
    }
  }

  private fun persistLocalOnly(list: List<AdminAdSlotConfig>) {
    _slots.value = list
  }

  fun updateSlot(
    updated: AdminAdSlotConfig,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val clean =
      updated.copy(
        title = updated.title.trim().take(80).ifBlank { updated.placement.displayName },
        adType = updated.adType,
        admobNativeUnitId = updated.admobNativeUnitId.trim().take(120),
        adUrl = updated.adUrl.trim().take(500),
        adHtml = updated.adHtml.trim().take(4000),
        slotCode = updated.slotCode.trim().take(40).ifBlank { updated.placement.slotCode },
      )
    val next = _slots.value.map { if (it.id == clean.id) clean else it }
    persistLocalOnly(next)
    firebaseSync.pushSlot(clean, onSyncResult)
  }

  fun saveDynamicServers(
    servers: List<DynamicServerConfig>,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val sanitized =
      servers.mapIndexed { index, s ->
        s.copy(
          label = s.label.trim().ifBlank { "Server #${index + 1}" },
          apiKey = s.apiKey.trim(),
          authDomain = s.authDomain.trim(),
          databaseUrl = s.databaseUrl.trim(),
          projectId = s.projectId.trim(),
          storageBucket = s.storageBucket.trim(),
          messagingSenderId = s.messagingSenderId.trim(),
          appId = s.appId.trim(),
          measurementId = s.measurementId.trim(),
        )
      }
    dynamicServerCache.saveLocal(sanitized)
    firebaseSync.pushDynamicServers(sanitized, onSyncResult)
  }

  fun saveAdminAdScripts(
    scripts: List<AdminAdScriptItem>,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val sanitized =
      scripts.mapIndexed { index, item ->
        item.copy(
          title = item.title.trim().take(80).ifBlank { "Ad Script #${index + 1}" },
          scriptCode = item.scriptCode.trim().take(6000),
        )
      }
    adScriptCache.saveLocal(sanitized)
    firebaseSync.pushAdScripts(sanitized, onSyncResult)
  }

  fun saveVideoControl(
    config: VideoControlConfig,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val sanitized =
      config.copy(
        dailyLimit =
          config.dailyLimit.coerceIn(
            VideoControlLocalCache.MIN_DAILY_LIMIT,
            VideoControlLocalCache.MAX_DAILY_LIMIT,
          ),
        updatedAt = System.currentTimeMillis(),
      )
    videoControlCache.saveLocal(sanitized)
    firebaseSync.pushVideoControl(sanitized, onSyncResult)
  }

  fun saveUserAdControl(
    config: UserAdControlConfig,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val sanitized = config.copy(updatedAt = System.currentTimeMillis()).sanitized()
    userAdControlCache.saveLocal(sanitized)
    firebaseSync.pushUserAdControl(sanitized, onSyncResult)
  }

  fun saveCacheControl(
    config: CacheControlConfig,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val sanitized = config.copy(updatedAt = System.currentTimeMillis()).sanitized()
    cacheControlCache.saveLocal(sanitized)
    firebaseSync.pushCacheControl(sanitized, onSyncResult)
  }

  fun savePromotedVideos(
    items: List<PromotedVideoItem>,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val clean = AdminVideoPromoteValidator.sanitize(items)
    videoPromoteCache.saveLocal(clean)
    firebaseSync.pushPromotedVideos(clean, onSyncResult)
  }

  fun saveMetaTagControl(
    config: MetaTagControlConfig,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val sanitized = config.copy(updatedAt = System.currentTimeMillis()).sanitized()
    metaTagControlCache.saveLocal(sanitized)
    firebaseSync.pushMetaTagControl(sanitized, onSyncResult)
  }

  fun saveCoinBoostControl(
    config: CoinBoostControlConfig,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val sanitized = config.copy(updatedAt = System.currentTimeMillis()).sanitized()
    coinBoostControlCache.saveLocal(sanitized)
    firebaseSync.pushCoinBoostControl(sanitized, onSyncResult)
  }

  fun saveRewardClaimControl(
    config: RewardClaimControlConfig,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val sanitized = config.copy(updatedAt = System.currentTimeMillis()).sanitized()
    rewardClaimControlCache.saveLocal(sanitized)
    firebaseSync.pushRewardClaimControl(sanitized, onSyncResult)
  }

  fun saveSecretReward(
    entry: AdminSecretRewardEntry,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val safe = entry.sanitized()
    firebaseSync.pushSecretReward(safe, onSyncResult)
  }

  fun deleteSecretReward(
    targetKey: String,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    firebaseSync.deleteSecretReward(targetKey, onSyncResult)
  }

  fun refreshViewerListVideos(onResult: (Result<List<AdminViewerVideoItem>>) -> Unit = {}) {
    if (_viewerListLoading.value) return
    _viewerListLoading.value = true
    firebaseSync.fetchViewerListVideos(dynamicServerCache.servers.value) { res ->
      _viewerListLoading.value = false
      res.onSuccess { list -> _viewerListVideos.value = list }
      onResult(res)
    }
  }

  fun saveRewardSchedule(
    schedule: RewardGroupSchedule,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val now = System.currentTimeMillis()
    val sanitized =
      schedule
        .copy(
          savedAtMs = now,
          entryLockUntilMs = RewardScheduleTimeUtils.computeEntryLockUntilMs(schedule.targetTimeMs),
          updatedAt = now,
        )
        .sanitized()
    rewardSchedulesCache.saveSingle(sanitized)
    val groupUsers =
      _groupActivityUsers.value
        .filter { it.groupCode.equals(sanitized.groupCode, ignoreCase = true) }
        .sortedWith(compareByDescending<AdminGroupActivityUser> { it.activityScore }.thenByDescending { it.updatedAtMs })
    firebaseSync.pushRewardSchedule(sanitized, groupUsers, onSyncResult)
  }

  fun clearRewardSchedule(
    groupCode: String,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    rewardSchedulesCache.removeSingle(groupCode)
    firebaseSync.clearRewardSchedule(groupCode, onSyncResult)
  }

  fun savePromoterSchedule(
    schedule: AdminPromoterSchedule,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val now = System.currentTimeMillis()
    val sanitized = schedule.copy(savedAtMs = now, updatedAt = now).sanitized()
    promoterScheduleCache.save(sanitized)
    firebaseSync.pushPromoterSchedule(sanitized, _promoters.value, onSyncResult)
  }

  fun clearPromoterSchedule(onSyncResult: (Result<Unit>) -> Unit = {}) {
    promoterScheduleCache.clear()
    firebaseSync.clearPromoterSchedule(onSyncResult)
  }

  fun saveDirectLinks(
    items: List<DirectLinkAdItem>,
    onSyncResult: (Result<Unit>) -> Unit = {},
  ) {
    val clean = AdminDirectLinkValidator.sanitize(items)
    directLinkCache.saveLocal(clean)
    firebaseSync.pushDirectLinks(clean, onSyncResult)
  }

  suspend fun signInAdminGoogle(
    activity: Activity,
    credentialManager: CredentialManager,
  ): Result<String> {
    val result = metaVerifyRepository.signInWithAdminGoogle(activity, credentialManager)
    if (result.isSuccess) {
      refreshReportedVideos()
    }
    return result
  }

  suspend fun signOutAdminGoogle(credentialManager: CredentialManager) {
    metaVerifyRepository.signOutAdmin(credentialManager)
  }

  suspend fun saveUniversalMetaTags(tags: List<String>): Result<List<String>> =
    metaVerifyRepository.saveMetaTags(tags)

  fun applyModerationAction(
    target: AdminModerationTarget,
    onResult: (Result<String>) -> Unit = {},
  ) {
    firebaseSync.applyModerationAction(target) { rtdbResult ->
      if (rtdbResult.isFailure) {
        onResult(rtdbResult)
        return@applyModerationAction
      }
      storeScope.launch {
        metaVerifyRepository.executeFirestoreModeration(target)
        refreshReportedVideos()
        onResult(rtdbResult)
      }
    }
  }

  fun restoreModerationEntry(
    category: String,
    id: String,
    onResult: (Result<Unit>) -> Unit = {},
  ) {
    firebaseSync.restoreModerationEntry(category, id, onResult)
  }

  fun reconnectSync() {
    firebaseSync.reconnect { _slots.value }
    refreshReportedVideos()
  }

  fun release() {
    firebaseSync.stop()
    metaVerifyRepository.release()
    storeScope.cancel()
  }

  fun setDarkMode(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
    _isDarkMode.value = enabled
  }

  private companion object {
    const val PREFS_NAME = "clipnest_admin_ad_slots"
    const val KEY_DARK_MODE = "admin_dark_mode"
  }
}
