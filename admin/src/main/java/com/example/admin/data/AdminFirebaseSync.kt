package com.example.admin.data

import android.content.Context
import android.util.Log
import com.example.admin.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AdminConfigVersionMeta(
  val configVersion: Long = 0L,
  val updatedAt: Long = 0L,
)

object AdminConfigVersionPolicy {
  fun nextVersion(currentVersion: Long): Long = (currentVersion.coerceAtLeast(0L)) + 1L
}

sealed interface AdminSyncStatus {
  data object Connecting : AdminSyncStatus

  data class Connected(val projectId: String) : AdminSyncStatus

  data class Error(val message: String, val isPermissionDenied: Boolean = false) : AdminSyncStatus
}

class AdminFirebaseSync(context: Context) {
  private val appContext = context.applicationContext
  private val projectId = appContext.getString(R.string.shared_firebase_project_id)
  private val databaseUrl = appContext.getString(R.string.shared_firebase_database_url)

  private val _syncStatus = MutableStateFlow<AdminSyncStatus>(AdminSyncStatus.Connecting)
  val syncStatus: StateFlow<AdminSyncStatus> = _syncStatus.asStateFlow()

  private val _configMeta = MutableStateFlow(AdminConfigVersionMeta())
  val configMeta: StateFlow<AdminConfigVersionMeta> = _configMeta.asStateFlow()

  private var adSlotsRef: DatabaseReference? = null
  private var adSlotsListener: ValueEventListener? = null
  private var onRemoteSlotsCallback: ((List<AdminAdSlotConfig>) -> Unit)? = null

  private var dynamicServersRef: DatabaseReference? = null
  private var dynamicServersListener: ValueEventListener? = null
  private var onRemoteDynamicServersCallback: ((List<DynamicServerConfig>) -> Unit)? = null

  private var adScriptsRef: DatabaseReference? = null
  private var adScriptsListener: ValueEventListener? = null
  private var onRemoteAdScriptsCallback: ((List<AdminAdScriptItem>) -> Unit)? = null

  private var videoControlRef: DatabaseReference? = null
  private var videoControlListener: ValueEventListener? = null
  private var onRemoteVideoControlCallback: ((VideoControlConfig) -> Unit)? = null

  private var userAdControlRef: DatabaseReference? = null
  private var userAdControlListener: ValueEventListener? = null
  private var onRemoteUserAdControlCallback: ((UserAdControlConfig) -> Unit)? = null

  private var cacheControlRef: DatabaseReference? = null
  private var cacheControlListener: ValueEventListener? = null
  private var onRemoteCacheControlCallback: ((CacheControlConfig) -> Unit)? = null

  private var videoPromoteRef: DatabaseReference? = null
  private var videoPromoteListener: ValueEventListener? = null
  private var onRemoteVideoPromoteCallback: ((List<PromotedVideoItem>) -> Unit)? = null

  private var reportsRef: DatabaseReference? = null
  private var reportsListener: ValueEventListener? = null
  private var onRemoteReportsCallback: ((List<AdminReportedVideoItem>) -> Unit)? = null

  private var moderationRef: DatabaseReference? = null
  private var moderationListener: ValueEventListener? = null
  private var onRemoteModerationCallback: ((AdminModerationActionState) -> Unit)? = null

  private var metaTagControlRef: DatabaseReference? = null
  private var metaTagControlListener: ValueEventListener? = null
  private var onRemoteMetaTagControlCallback: ((MetaTagControlConfig) -> Unit)? = null

  private var coinBoostControlRef: DatabaseReference? = null
  private var coinBoostControlListener: ValueEventListener? = null
  private var onRemoteCoinBoostControlCallback: ((CoinBoostControlConfig) -> Unit)? = null

  private var rewardClaimControlRef: DatabaseReference? = null
  private var rewardClaimControlListener: ValueEventListener? = null
  private var onRemoteRewardClaimControlCallback: ((RewardClaimControlConfig) -> Unit)? = null

  private var secretRewardsRef: DatabaseReference? = null
  private var secretRewardsListener: ValueEventListener? = null
  private var onRemoteSecretRewardsCallback: ((List<AdminSecretRewardEntry>) -> Unit)? = null

  private var directLinksRef: DatabaseReference? = null
  private var directLinksListener: ValueEventListener? = null
  private var onRemoteDirectLinksCallback: ((List<DirectLinkAdItem>) -> Unit)? = null

  private var rewardSchedulesRef: DatabaseReference? = null
  private var rewardSchedulesListener: ValueEventListener? = null
  private var onRemoteRewardSchedulesCallback: ((Map<String, RewardGroupSchedule>) -> Unit)? = null

  private var promotersRef: DatabaseReference? = null
  private var promotersListener: ValueEventListener? = null
  private var onRemotePromotersCallback: ((List<AdminPromoterEntry>) -> Unit)? = null

  private var promoterScheduleRef: DatabaseReference? = null
  private var promoterScheduleListener: ValueEventListener? = null
  private var onRemotePromoterScheduleCallback: ((AdminPromoterSchedule) -> Unit)? = null

  private var groupActivityRef: DatabaseReference? = null
  private var groupActivityListener: ValueEventListener? = null
  private var onRemoteGroupActivityCallback: ((List<AdminGroupActivityUser>) -> Unit)? = null

  private var configMetaRef: DatabaseReference? = null
  private var configMetaListener: ValueEventListener? = null

  private fun ensureDatabase(): FirebaseDatabase? =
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
        Log.w(TAG, "Failed to initialize shared FirebaseApp", err)
        _syncStatus.value =
          AdminSyncStatus.Error(err.localizedMessage ?: "Firebase init failed")
      }
      .getOrNull()

  fun startObserving(
    currentSlotsProvider: () -> List<AdminAdSlotConfig>,
    onRemoteSlots: (List<AdminAdSlotConfig>) -> Unit,
    onRemoteDynamicServers: (List<DynamicServerConfig>) -> Unit,
    onRemoteAdScripts: (List<AdminAdScriptItem>) -> Unit,
    onRemoteVideoControl: (VideoControlConfig) -> Unit,
    onRemoteUserAdControl: (UserAdControlConfig) -> Unit,
    onRemoteCacheControl: (CacheControlConfig) -> Unit = {},
    onRemoteVideoPromote: (List<PromotedVideoItem>) -> Unit = {},
    onRemoteReports: (List<AdminReportedVideoItem>) -> Unit = {},
    onRemoteModeration: (AdminModerationActionState) -> Unit = {},
    onRemoteMetaTagControl: (MetaTagControlConfig) -> Unit = {},
    onRemoteCoinBoostControl: (CoinBoostControlConfig) -> Unit = {},
    onRemoteRewardClaimControl: (RewardClaimControlConfig) -> Unit = {},
    onRemoteSecretRewards: (List<AdminSecretRewardEntry>) -> Unit = {},
    onRemoteDirectLinks: (List<DirectLinkAdItem>) -> Unit = {},
    onRemoteRewardSchedules: (Map<String, RewardGroupSchedule>) -> Unit = {},
    onRemotePromoters: (List<AdminPromoterEntry>) -> Unit = {},
    onRemotePromoterSchedule: (AdminPromoterSchedule) -> Unit = {},
    onRemoteGroupActivity: (List<AdminGroupActivityUser>) -> Unit = {},
  ) {
    onRemoteSlotsCallback = onRemoteSlots
    onRemoteDynamicServersCallback = onRemoteDynamicServers
    onRemoteAdScriptsCallback = onRemoteAdScripts
    onRemoteVideoControlCallback = onRemoteVideoControl
    onRemoteUserAdControlCallback = onRemoteUserAdControl
    onRemoteCacheControlCallback = onRemoteCacheControl
    onRemoteVideoPromoteCallback = onRemoteVideoPromote
    onRemoteReportsCallback = onRemoteReports
    onRemoteModerationCallback = onRemoteModeration
    onRemoteMetaTagControlCallback = onRemoteMetaTagControl
    onRemoteCoinBoostControlCallback = onRemoteCoinBoostControl
    onRemoteRewardClaimControlCallback = onRemoteRewardClaimControl
    onRemoteSecretRewardsCallback = onRemoteSecretRewards
    onRemoteDirectLinksCallback = onRemoteDirectLinks
    onRemoteRewardSchedulesCallback = onRemoteRewardSchedules
    onRemotePromotersCallback = onRemotePromoters
    onRemotePromoterScheduleCallback = onRemotePromoterSchedule
    onRemoteGroupActivityCallback = onRemoteGroupActivity
    val db = ensureDatabase() ?: return

    val slotsRef = db.getReference(PATH_AD_SLOTS)
    adSlotsRef = slotsRef
    adSlotsListener?.let { slotsRef.removeEventListener(it) }
    _syncStatus.value = AdminSyncStatus.Connecting

    val slotsValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists() || snapshot.childrenCount == 0L) {
            seedSlotsIfMissing(slotsRef, currentSlotsProvider())
            return
          }
          val defaults = defaultAdminAdSlots()
          val remoteById = mutableMapOf<String, AdminAdSlotConfig>()
          for (child in snapshot.children) {
            val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
            val placementRaw = child.child("placement").getValue(String::class.java).orEmpty()
            val placement =
              AdSlotPlacement.entries.firstOrNull {
                it.name == placementRaw || it.slotId == id
              } ?: continue
            val enabledVal = child.child("enabled").getValue(Boolean::class.java) ?: true
            val titleVal =
              child.child("title").getValue(String::class.java).orEmpty().ifBlank {
                placement.displayName
              }
            val adTypeVal =
              AdminAdType.safeValueOf(child.child("adType").getValue(String::class.java))
            val admobUnitVal =
              child.child("admobNativeUnitId").getValue(String::class.java).orEmpty()
            val urlVal = child.child("adUrl").getValue(String::class.java).orEmpty()
            val htmlVal = child.child("adHtml").getValue(String::class.java).orEmpty()
            val codeVal =
              child.child("slotCode").getValue(String::class.java).orEmpty().ifBlank {
                placement.slotCode
              }
            remoteById[placement.slotId] =
              AdminAdSlotConfig(
                id = placement.slotId,
                placement = placement,
                title = titleVal,
                enabled = enabledVal,
                adType = adTypeVal,
                admobNativeUnitId = admobUnitVal,
                adUrl = urlVal,
                adHtml = htmlVal,
                slotCode = codeVal,
              )
          }
          if (remoteById.isNotEmpty()) {
            val merged = defaults.map { base -> remoteById[base.id] ?: base }
            onRemoteSlotsCallback?.invoke(merged)
          }
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin ad_slots listener cancelled: ${error.message}")
          _syncStatus.value =
            AdminSyncStatus.Error(
              message = error.message,
              isPermissionDenied = error.code == DatabaseError.PERMISSION_DENIED,
            )
        }
      }

    adSlotsListener = slotsValueListener
    slotsRef.addValueEventListener(slotsValueListener)

    val dynRef = db.getReference(PATH_DYNAMIC_SERVERS)
    dynamicServersRef = dynRef
    dynamicServersListener?.let { dynRef.removeEventListener(it) }

    val dynValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists() || snapshot.childrenCount == 0L) {
            onRemoteDynamicServersCallback?.invoke(emptyList())
            return
          }
          val parsed =
            snapshot.children
              .mapNotNull { child ->
                val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
                if (id.isBlank()) return@mapNotNull null
                val order = child.child("order").getValue(Long::class.java) ?: 0L
                val server =
                  DynamicServerConfig(
                    id = id,
                    label = child.child("label").getValue(String::class.java).orEmpty(),
                    enabled = child.child("enabled").getValue(Boolean::class.java) ?: true,
                    apiKey = child.child("apiKey").getValue(String::class.java).orEmpty(),
                    authDomain = child.child("authDomain").getValue(String::class.java).orEmpty(),
                    databaseUrl = child.child("databaseUrl").getValue(String::class.java).orEmpty(),
                    projectId = child.child("projectId").getValue(String::class.java).orEmpty(),
                    storageBucket =
                      child.child("storageBucket").getValue(String::class.java).orEmpty(),
                    messagingSenderId =
                      child.child("messagingSenderId").getValue(String::class.java).orEmpty(),
                    appId = child.child("appId").getValue(String::class.java).orEmpty(),
                    measurementId =
                      child.child("measurementId").getValue(String::class.java).orEmpty(),
                  )
                order to server
              }
              .sortedBy { it.first }
              .map { it.second }
          onRemoteDynamicServersCallback?.invoke(parsed)
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin dynamic_servers listener cancelled: ${error.message}")
          _syncStatus.value =
            AdminSyncStatus.Error(
              message = error.message,
              isPermissionDenied = error.code == DatabaseError.PERMISSION_DENIED,
            )
        }
      }

    dynamicServersListener = dynValueListener
    dynRef.addValueEventListener(dynValueListener)

    val scriptsRef = db.getReference(PATH_ADMIN_AD_SCRIPTS)
    adScriptsRef = scriptsRef
    adScriptsListener?.let { scriptsRef.removeEventListener(it) }

    val scriptsValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists() || snapshot.childrenCount == 0L) {
            onRemoteAdScriptsCallback?.invoke(emptyList())
            return
          }
          val parsed =
            snapshot.children
              .mapNotNull { child ->
                val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
                if (id.isBlank()) return@mapNotNull null
                val order = child.child("order").getValue(Long::class.java) ?: 0L
                val script =
                  AdminAdScriptItem(
                    id = id,
                    title = child.child("title").getValue(String::class.java).orEmpty(),
                    enabled = child.child("enabled").getValue(Boolean::class.java) ?: true,
                    scriptCode = child.child("scriptCode").getValue(String::class.java).orEmpty(),
                  )
                order to script
              }
              .sortedBy { it.first }
              .map { it.second }
          onRemoteAdScriptsCallback?.invoke(parsed)
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin ad_scripts listener cancelled: ${error.message}")
          _syncStatus.value =
            AdminSyncStatus.Error(
              message = error.message,
              isPermissionDenied = error.code == DatabaseError.PERMISSION_DENIED,
            )
        }
      }

    adScriptsListener = scriptsValueListener
    scriptsRef.addValueEventListener(scriptsValueListener)

    val vcRef = db.getReference(PATH_VIDEO_CONTROL)
    videoControlRef = vcRef
    videoControlListener?.let { vcRef.removeEventListener(it) }

    val vcValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists()) {
            onRemoteVideoControlCallback?.invoke(VideoControlConfig())
            return
          }
          val enabled = snapshot.child("limitEnabled").getValue(Boolean::class.java) ?: false
          val limit =
            (snapshot.child("dailyLimit").getValue(Long::class.java)?.toInt() ?: 5).coerceIn(
              VideoControlLocalCache.MIN_DAILY_LIMIT,
              VideoControlLocalCache.MAX_DAILY_LIMIT,
            )
          val updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L
          onRemoteVideoControlCallback?.invoke(
            VideoControlConfig(limitEnabled = enabled, dailyLimit = limit, updatedAt = updatedAt)
          )
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin video_control listener cancelled: ${error.message}")
        }
      }

    videoControlListener = vcValueListener
    vcRef.addValueEventListener(vcValueListener)

    val uacRef = db.getReference(PATH_USER_AD_CONTROL)
    userAdControlRef = uacRef
    userAdControlListener?.let { uacRef.removeEventListener(it) }

    val uacValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists()) {
            onRemoteUserAdControlCallback?.invoke(UserAdControlConfig())
            return
          }
          val longSec =
            (snapshot.child("longVideoDelaySeconds").getValue(Long::class.java)?.toInt()
              ?: UserAdControlLocalCache.DEFAULT_LONG_VIDEO_DELAY_SECONDS)
          val reelSec =
            (snapshot.child("reelDelaySeconds").getValue(Long::class.java)?.toInt()
              ?: UserAdControlLocalCache.DEFAULT_REEL_DELAY_SECONDS)
          val updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L
          onRemoteUserAdControlCallback?.invoke(
            UserAdControlConfig(
              longVideoDelaySeconds = longSec,
              reelDelaySeconds = reelSec,
              updatedAt = updatedAt,
            ).sanitized()
          )
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin user_ad_control listener cancelled: ${error.message}")
        }
      }

    userAdControlListener = uacValueListener
    uacRef.addValueEventListener(uacValueListener)

    val ccRef = db.getReference(PATH_CACHE_CONTROL)
    cacheControlRef = ccRef
    cacheControlListener?.let { ccRef.removeEventListener(it) }

    val ccValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists()) {
            onRemoteCacheControlCallback?.invoke(CacheControlConfig())
            return
          }
          val intervalMin =
            snapshot.child("cacheIntervalMinutes").getValue(Long::class.java)?.toInt()
              ?: CacheControlLocalCache.DEFAULT_CACHE_INTERVAL_MINUTES
          val maxRead =
            snapshot.child("maxReadPerCacheFetch").getValue(Long::class.java)?.toInt()
              ?: CacheControlLocalCache.DEFAULT_MAX_READ_PER_CACHE_FETCH
          val updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L
          onRemoteCacheControlCallback?.invoke(
            CacheControlConfig(
              cacheIntervalMinutes = intervalMin,
              maxReadPerCacheFetch = maxRead,
              updatedAt = updatedAt,
            ).sanitized()
          )
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin cache_control listener cancelled: ${error.message}")
        }
      }

    cacheControlListener = ccValueListener
    ccRef.addValueEventListener(ccValueListener)

    val vpRef = db.getReference(PATH_VIDEO_PROMOTE)
    videoPromoteRef = vpRef
    videoPromoteListener?.let { vpRef.removeEventListener(it) }

    val vpValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists() || snapshot.childrenCount == 0L) {
            onRemoteVideoPromoteCallback?.invoke(emptyList())
            return
          }
          val parsed =
            snapshot.children
              .mapNotNull { child ->
                val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
                val link = child.child("videoLink").getValue(String::class.java).orEmpty().trim()
                if (id.isBlank() || link.isBlank()) return@mapNotNull null
                val order = child.child("order").getValue(Long::class.java) ?: 0L
                val ytId =
                  child.child("youtubeVideoId").getValue(String::class.java).orEmpty().ifBlank {
                    AdminVideoPromoteValidator.extractYouTubeVideoId(link)
                  }
                val postId =
                  child.child("postId").getValue(String::class.java).orEmpty().ifBlank {
                    AdminVideoPromoteValidator.extractPostId(link)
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
          onRemoteVideoPromoteCallback?.invoke(parsed)
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin video_promote listener cancelled: ${error.message}")
        }
      }

    videoPromoteListener = vpValueListener
    vpRef.addValueEventListener(vpValueListener)

    val repRef = db.getReference(PATH_REPORTS)
    reportsRef = repRef
    reportsListener?.let { repRef.removeEventListener(it) }

    val repValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists() || snapshot.childrenCount == 0L) {
            onRemoteReportsCallback?.invoke(emptyList())
            return
          }
          val list =
            snapshot.children
              .mapNotNull { child ->
                val postId = child.child("postId").getValue(String::class.java).orEmpty()
                if (postId.isBlank()) return@mapNotNull null
                AdminReportedVideoItem(
                  reportId = child.child("id").getValue(String::class.java) ?: child.key.orEmpty(),
                  postId = postId,
                  postAuthorId = child.child("postAuthorId").getValue(String::class.java).orEmpty(),
                  postAuthorName =
                    child.child("postAuthorName").getValue(String::class.java).orEmpty().ifBlank {
                      "ClipNest Creator"
                    },
                  postAuthorUsername =
                    child.child("postAuthorUsername").getValue(String::class.java).orEmpty(),
                  youtubeUrl = child.child("youtubeUrl").getValue(String::class.java).orEmpty(),
                  youtubeVideoId = child.child("youtubeVideoId").getValue(String::class.java).orEmpty(),
                  caption = child.child("caption").getValue(String::class.java).orEmpty(),
                  postType = child.child("postType").getValue(String::class.java).orEmpty(),
                  hasUserAd = child.child("hasUserAd").getValue(Boolean::class.java) ?: false,
                  reporterId = child.child("reporterId").getValue(String::class.java).orEmpty(),
                  reporterName =
                    child.child("reporterName").getValue(String::class.java).orEmpty().ifBlank {
                      "User"
                    },
                  issueType =
                    child.child("issueType").getValue(String::class.java).orEmpty().ifBlank {
                      "REPORT"
                    },
                  reporterReason = child.child("reason").getValue(String::class.java).orEmpty(),
                  createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L,
                )
              }
              .sortedByDescending { it.createdAtMs }
          onRemoteReportsCallback?.invoke(list)
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin reports listener cancelled: ${error.message}")
        }
      }

    reportsListener = repValueListener
    repRef.addValueEventListener(repValueListener)

    val modRef = db.getReference(PATH_MODERATION)
    moderationRef = modRef
    moderationListener?.let { modRef.removeEventListener(it) }

    val modValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          val deletedVideos =
            snapshot.child("deleted_videos").children.mapNotNull { child ->
              val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
              if (id.isBlank()) return@mapNotNull null
              AdminModerationHistoryItem(
                id = id,
                category = "VIDEO_DELETE",
                postId = child.child("postId").getValue(String::class.java).orEmpty(),
                youtubeUrl = child.child("youtubeUrl").getValue(String::class.java).orEmpty(),
                youtubeVideoId = child.child("youtubeVideoId").getValue(String::class.java).orEmpty(),
                targetUserId = child.child("targetUserId").getValue(String::class.java).orEmpty(),
                targetUsername = child.child("targetUsername").getValue(String::class.java).orEmpty(),
                reason = child.child("reason").getValue(String::class.java).orEmpty(),
                createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L,
              )
            }
          val deletedUsers =
            snapshot.child("deleted_users").children.mapNotNull { child ->
              val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
              if (id.isBlank()) return@mapNotNull null
              AdminModerationHistoryItem(
                id = id,
                category = "USER_DELETE",
                youtubeUrl = child.child("youtubeUrl").getValue(String::class.java).orEmpty(),
                targetUserId = child.child("targetUserId").getValue(String::class.java).orEmpty(),
                targetUsername = child.child("targetUsername").getValue(String::class.java).orEmpty(),
                reason = child.child("reason").getValue(String::class.java).orEmpty(),
                createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L,
              )
            }
          val deletedUserAds =
            snapshot.child("deleted_user_ads").children.mapNotNull { child ->
              val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
              if (id.isBlank()) return@mapNotNull null
              AdminModerationHistoryItem(
                id = id,
                category = "USER_AD_DELETE",
                postId = child.child("postId").getValue(String::class.java).orEmpty(),
                youtubeUrl = child.child("youtubeUrl").getValue(String::class.java).orEmpty(),
                youtubeVideoId = child.child("youtubeVideoId").getValue(String::class.java).orEmpty(),
                targetUserId = child.child("targetUserId").getValue(String::class.java).orEmpty(),
                targetUsername = child.child("targetUsername").getValue(String::class.java).orEmpty(),
                reason = child.child("reason").getValue(String::class.java).orEmpty(),
                createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L,
              )
            }
          onRemoteModerationCallback?.invoke(
            AdminModerationActionState(
              deletedVideos = deletedVideos.sortedByDescending { it.createdAtMs },
              deletedUsers = deletedUsers.sortedByDescending { it.createdAtMs },
              deletedUserAds = deletedUserAds.sortedByDescending { it.createdAtMs },
            )
          )
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin moderation listener cancelled: ${error.message}")
        }
      }

    moderationListener = modValueListener
    modRef.addValueEventListener(modValueListener)

    val cfgMetaRef = db.getReference(PATH_CONFIG_META)
    configMetaRef = cfgMetaRef
    configMetaListener?.let { cfgMetaRef.removeEventListener(it) }

    val cfgMetaValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          val version = snapshot.child("configVersion").getValue(Long::class.java) ?: 0L
          val updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L
          _configMeta.value = AdminConfigVersionMeta(configVersion = version, updatedAt = updatedAt)
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin config_meta listener cancelled: ${error.message}")
        }
      }

    configMetaListener = cfgMetaValueListener
    cfgMetaRef.addValueEventListener(cfgMetaValueListener)

    val mtcRef = db.getReference(PATH_META_TAG_CONTROL)
    metaTagControlRef = mtcRef
    metaTagControlListener?.let { mtcRef.removeEventListener(it) }

    val mtcValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists()) {
            onRemoteMetaTagControlCallback?.invoke(MetaTagControlConfig())
            return
          }
          val monetagEnabled = snapshot.child("monetagBoxEnabled").getValue(Boolean::class.java) ?: true
          val adsterraEnabled = snapshot.child("adsterraBoxEnabled").getValue(Boolean::class.java) ?: true
          val limitEnabled = snapshot.child("dailySaveLimitEnabled").getValue(Boolean::class.java) ?: false
          val dailyLimit =
            (snapshot.child("dailySaveLimit").getValue(Long::class.java)?.toInt()
              ?: MetaTagControlLocalCache.DEFAULT_DAILY_SAVE_LIMIT)
          val updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L
          onRemoteMetaTagControlCallback?.invoke(
            MetaTagControlConfig(
              monetagBoxEnabled = monetagEnabled,
              adsterraBoxEnabled = adsterraEnabled,
              dailySaveLimitEnabled = limitEnabled,
              dailySaveLimit = dailyLimit,
              updatedAt = updatedAt,
            ).sanitized()
          )
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin meta_tag_control listener cancelled: ${error.message}")
        }
      }

    metaTagControlListener = mtcValueListener
    mtcRef.addValueEventListener(mtcValueListener)

    val cbcRef = db.getReference(PATH_COIN_BOOST_CONTROL)
    coinBoostControlRef = cbcRef
    coinBoostControlListener?.let { cbcRef.removeEventListener(it) }
    val cbcValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists()) {
            onRemoteCoinBoostControlCallback?.invoke(CoinBoostControlConfig())
            return
          }
          onRemoteCoinBoostControlCallback?.invoke(
            CoinBoostControlConfig(
              enabled = snapshot.child("enabled").getValue(Boolean::class.java) ?: true,
              secondsPerCoin =
                (snapshot.child("secondsPerCoin").getValue(Long::class.java)?.toInt()
                  ?: CoinBoostControlLocalCache.DEFAULT_SECONDS_PER_COIN),
              coinsPerBoostStep =
                (snapshot.child("coinsPerBoostStep").getValue(Long::class.java)?.toInt()
                  ?: CoinBoostControlLocalCache.DEFAULT_COINS_PER_STEP),
              boostMinutesPerStep =
                (snapshot.child("boostMinutesPerStep").getValue(Long::class.java)?.toInt()
                  ?: CoinBoostControlLocalCache.DEFAULT_BOOST_MINUTES_PER_STEP),
              directLinkBoostMinutes =
                (snapshot.child("directLinkBoostMinutes").getValue(Long::class.java)?.toInt()
                  ?: CoinBoostControlLocalCache.DEFAULT_DIRECT_LINK_BOOST_MINUTES),
              maxBoostStepsPerPost =
                (snapshot.child("maxBoostStepsPerPost").getValue(Long::class.java)?.toInt()
                  ?: CoinBoostControlLocalCache.DEFAULT_MAX_STEPS),
              promoCodeBonusCoins =
                (snapshot.child("promoCodeBonusCoins").getValue(Long::class.java)?.toInt()
                  ?: CoinBoostControlLocalCache.DEFAULT_PROMO_CODE_BONUS_COINS),
              updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L,
            ).sanitized()
          )
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin coin_boost_control listener cancelled: ${error.message}")
        }
      }
    coinBoostControlListener = cbcValueListener
    cbcRef.addValueEventListener(cbcValueListener)

    val rccRef = db.getReference(PATH_REWARD_CLAIM_CONTROL)
    rewardClaimControlRef = rccRef
    rewardClaimControlListener?.let { rccRef.removeEventListener(it) }
    val rccValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists()) {
            onRemoteRewardClaimControlCallback?.invoke(RewardClaimControlConfig())
            return
          }
          onRemoteRewardClaimControlCallback?.invoke(
            RewardClaimControlConfig(
              minFollowersToJoin =
                snapshot.child("minFollowersToJoin").getValue(Long::class.java)
                  ?: RewardClaimControlLocalCache.DEFAULT_MIN_FOLLOWERS_TO_JOIN,
              editProfileTermsText =
                snapshot.child("editProfileTermsText").getValue(String::class.java)
                  ?.takeIf { it.isNotBlank() }
                  ?: RewardClaimControlLocalCache.DEFAULT_TERMS_TEXT,
              updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L,
            ).sanitized()
          )
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin reward_claim_control listener cancelled: ${error.message}")
        }
      }
    rewardClaimControlListener = rccValueListener
    rccRef.addValueEventListener(rccValueListener)

    val srRef = db.getReference(PATH_SECRET_REWARDS)
    secretRewardsRef = srRef
    secretRewardsListener?.let { srRef.removeEventListener(it) }
    val srValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists() || snapshot.childrenCount == 0L) {
            onRemoteSecretRewardsCallback?.invoke(emptyList())
            return
          }
          val list =
            snapshot.children.mapNotNull { child ->
              val key = child.key.orEmpty().trim()
              val targetUserId =
                child.child("targetUserId").getValue(String::class.java).orEmpty().ifBlank { key }
              val videoLink =
                child.child("videoLink").getValue(String::class.java).orEmpty()
              val rewardValue =
                child.child("rewardValue").getValue(String::class.java).orEmpty()
              val message =
                child.child("message").getValue(String::class.java).orEmpty()
              val updatedAtMs =
                child.child("updatedAtMs").getValue(Long::class.java) ?: 0L
              if (key.isBlank() || rewardValue.isBlank()) null
              else {
                AdminSecretRewardEntry(
                  targetKey = key,
                  targetUserId = targetUserId,
                  videoLink = videoLink,
                  rewardValue = rewardValue,
                  message = message,
                  updatedAtMs = updatedAtMs,
                ).sanitized()
              }
            }.sortedByDescending { it.updatedAtMs }
          onRemoteSecretRewardsCallback?.invoke(list)
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin secret_rewards listener cancelled: ${error.message}")
        }
      }
    secretRewardsListener = srValueListener
    srRef.addValueEventListener(srValueListener)

    val rsRef = db.getReference(PATH_REWARD_SCHEDULES)
    rewardSchedulesRef = rsRef
    rewardSchedulesListener?.let { rsRef.removeEventListener(it) }
    val rsValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists() || snapshot.childrenCount == 0L) {
            onRemoteRewardSchedulesCallback?.invoke(emptyMap())
            return
          }
          // Load admin bucket values alongside schedule metadata
          db.getReference(PATH_REWARD_BUCKET_REWARDS).get().addOnCompleteListener { bucketTask ->
            val bucketSnap = if (bucketTask.isSuccessful) bucketTask.result else null
            val map = linkedMapOf<String, RewardGroupSchedule>()
            for (group in AdminRewardGroupCode.entries) {
              val child = snapshot.child(group.code)
              if (!child.exists()) continue
              val bucketsNode = bucketSnap?.child(group.code)
              val bucketList =
                if (bucketsNode != null && bucketsNode.exists() && bucketsNode.childrenCount > 0L) {
                  bucketsNode.children
                    .mapNotNull { b ->
                      val idx = b.key?.toIntOrNull() ?: return@mapNotNull null
                      val v = b.child("value").getValue(String::class.java)
                        ?: b.getValue(String::class.java).orEmpty()
                      idx to v
                    }
                    .sortedBy { it.first }
                    .map { it.second }
                } else {
                  emptyList()
                }
              map[group.code] =
                RewardGroupSchedule(
                  groupCode = group.code,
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
                  splitCount = child.child("splitCount").getValue(Long::class.java)?.toInt() ?: 0,
                  rewardBuckets = bucketList,
                  updatedAt = child.child("updatedAt").getValue(Long::class.java) ?: 0L,
                ).sanitized()
            }
            onRemoteRewardSchedulesCallback?.invoke(map)
          }
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin reward_schedules listener cancelled: ${error.message}")
        }
      }
    rewardSchedulesListener = rsValueListener
    rsRef.addValueEventListener(rsValueListener)

    val pRef = db.getReference(PATH_PROMOTERS)
    promotersRef = pRef
    promotersListener?.let { pRef.removeEventListener(it) }
    val pValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          if (!snapshot.exists() || snapshot.childrenCount == 0L) {
            onRemotePromotersCallback?.invoke(emptyList())
            return
          }
          val list =
            snapshot.children
              .mapNotNull { child ->
                val code =
                  (child.child("promoCode").getValue(String::class.java) ?: child.key.orEmpty())
                    .trim()
                    .uppercase()
                if (code.length != 4) return@mapNotNull null
                val referrals =
                  child.child("referrals").children.mapNotNull { refChild ->
                    val rUid = refChild.child("userId").getValue(String::class.java) ?: refChild.key.orEmpty()
                    if (rUid.isBlank()) return@mapNotNull null
                    AdminPromoterReferral(
                      userId = rUid,
                      displayName = refChild.child("displayName").getValue(String::class.java).orEmpty().ifBlank { "ClipNest User" },
                      username = refChild.child("username").getValue(String::class.java).orEmpty(),
                      savedAtMs = refChild.child("savedAtMs").getValue(Long::class.java) ?: 0L,
                    )
                  }.sortedByDescending { it.savedAtMs }
                val storedCount = child.child("referralCount").getValue(Long::class.java)?.toInt() ?: 0
                AdminPromoterEntry(
                  promoCode = code,
                  userId = child.child("userId").getValue(String::class.java).orEmpty(),
                  displayName = child.child("displayName").getValue(String::class.java).orEmpty().ifBlank { "ClipNest Promoter" },
                  username = child.child("username").getValue(String::class.java).orEmpty(),
                  email = child.child("email").getValue(String::class.java).orEmpty(),
                  workRole = child.child("workRole").getValue(String::class.java).orEmpty().ifBlank { "PROMOTER" },
                  approvalStatus = child.child("approvalStatus").getValue(String::class.java).orEmpty(),
                  referralCount = storedCount,
                  referrals = referrals,
                  createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L,
                  updatedAtMs = child.child("updatedAtMs").getValue(Long::class.java) ?: 0L,
                )
              }
              .sortedWith(
                compareByDescending<AdminPromoterEntry> { it.effectiveReferralCount }
                  .thenByDescending { it.updatedAtMs }
                  .thenBy { it.promoCode }
              )
          onRemotePromotersCallback?.invoke(list)
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin promoters listener cancelled: ${error.message}")
        }
      }
    promotersListener = pValueListener
    pRef.addValueEventListener(pValueListener)

    val psRef = db.getReference(PATH_PROMOTER_SCHEDULE)
    promoterScheduleRef = psRef
    promoterScheduleListener?.let { psRef.removeEventListener(it) }
    val psValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          if (!snapshot.exists()) {
            onRemotePromoterScheduleCallback?.invoke(AdminPromoterSchedule())
            return
          }
          db.getReference(PATH_PROMOTER_BUCKET_REWARDS).get().addOnCompleteListener { bTask ->
            val bSnap = if (bTask.isSuccessful) bTask.result else null
            val bucketList =
              if (bSnap != null && bSnap.exists() && bSnap.childrenCount > 0L) {
                bSnap.children
                  .mapNotNull { b ->
                    val idx = b.key?.toIntOrNull() ?: return@mapNotNull null
                    val v = b.child("value").getValue(String::class.java)
                      ?: b.getValue(String::class.java).orEmpty()
                    idx to v
                  }
                  .sortedBy { it.first }
                  .map { it.second }
              } else {
                emptyList()
              }
            onRemotePromoterScheduleCallback?.invoke(
              AdminPromoterSchedule(
                enabled = snapshot.child("enabled").getValue(Boolean::class.java) ?: false,
                dateText = snapshot.child("dateText").getValue(String::class.java).orEmpty(),
                dayName = snapshot.child("dayName").getValue(String::class.java).orEmpty(),
                timeText = snapshot.child("timeText").getValue(String::class.java).orEmpty(),
                targetTimeMs = snapshot.child("targetTimeMs").getValue(Long::class.java) ?: 0L,
                savedAtMs = snapshot.child("savedAtMs").getValue(Long::class.java) ?: 0L,
                englishNote = snapshot.child("englishNote").getValue(String::class.java).orEmpty(),
                banglaNote = snapshot.child("banglaNote").getValue(String::class.java).orEmpty(),
                splitCount = snapshot.child("splitCount").getValue(Long::class.java)?.toInt() ?: 0,
                rewardBuckets = bucketList,
                updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: 0L,
              ).sanitized()
            )
          }
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin promoter_schedule listener cancelled: ${error.message}")
        }
      }
    promoterScheduleListener = psValueListener
    psRef.addValueEventListener(psValueListener)

    val gaRef = db.getReference(PATH_GROUP_ACTIVITY)
    groupActivityRef = gaRef
    groupActivityListener?.let { gaRef.removeEventListener(it) }
    val gaValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          val list =
            if (!snapshot.exists() || snapshot.childrenCount == 0L) {
              emptyList()
            } else {
              snapshot.children.mapNotNull { child ->
                val uid = child.child("userId").getValue(String::class.java) ?: child.key.orEmpty()
                if (uid.isBlank()) return@mapNotNull null
                val followers = child.child("followerCount").getValue(Long::class.java) ?: 0L
                val rawGroup = child.child("groupCode").getValue(String::class.java).orEmpty().uppercase()
                val resolvedGroup = rawGroup.takeIf { it in AdminRewardGroupCode.VALID_CODES }
                  ?: RewardSplitPlanner.resolveGroupCode(followers).orEmpty()
                AdminGroupActivityUser(
                  userId = uid,
                  displayName = child.child("displayName").getValue(String::class.java).orEmpty().ifBlank { "ClipNest User" },
                  username = child.child("username").getValue(String::class.java).orEmpty(),
                  groupCode = resolvedGroup,
                  followerCount = followers,
                  uploadsCount = child.child("uploadsCount").getValue(Long::class.java) ?: 0L,
                  dailyUploads = child.child("dailyUploads").getValue(Long::class.java) ?: 0L,
                  totalViews = child.child("totalViews").getValue(Long::class.java) ?: 0L,
                  boostCount = child.child("boostCount").getValue(Long::class.java) ?: 0L,
                  timeSpentMinutes = child.child("timeSpentMinutes").getValue(Long::class.java) ?: 0L,
                  updatedAtMs = child.child("updatedAtMs").getValue(Long::class.java) ?: 0L,
                )
              }
            }
          onRemoteGroupActivityCallback?.invoke(list)
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin group_activity listener cancelled: ${error.message}")
        }
      }
    groupActivityListener = gaValueListener
    gaRef.addValueEventListener(gaValueListener)

    val dlRef = db.getReference(PATH_DIRECT_LINKS)
    directLinksRef = dlRef
    directLinksListener?.let { dlRef.removeEventListener(it) }
    val dlValueListener =
      object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          if (!snapshot.exists() || snapshot.childrenCount == 0L) {
            onRemoteDirectLinksCallback?.invoke(emptyList())
            return
          }
          val parsed =
            snapshot.children
              .mapNotNull { child ->
                val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
                val url = child.child("url").getValue(String::class.java).orEmpty().trim()
                if (!AdminDirectLinkValidator.isValidDirectLinkUrl(url)) return@mapNotNull null
                val order = child.child("order").getValue(Long::class.java) ?: 0L
                val title =
                  child.child("title").getValue(String::class.java).orEmpty().ifBlank {
                    "Direct Link"
                  }
                val enabled = child.child("enabled").getValue(Boolean::class.java) ?: true
                val createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L
                order to
                  DirectLinkAdItem(
                    id = id.ifBlank { "dl_${order + 1}" },
                    title = title,
                    url = url,
                    enabled = enabled,
                    createdAtMs = createdAtMs,
                  )
              }
              .sortedBy { it.first }
              .map { it.second }
          onRemoteDirectLinksCallback?.invoke(parsed)
        }

        override fun onCancelled(error: DatabaseError) {
          Log.w(TAG, "Admin direct_links listener cancelled: ${error.message}")
        }
      }
    directLinksListener = dlValueListener
    dlRef.addValueEventListener(dlValueListener)
  }

  private fun bumpConfigVersion(db: FirebaseDatabase) {
    val nowMs = System.currentTimeMillis()
    val metaRef = configMetaRef ?: db.getReference(PATH_CONFIG_META)
    metaRef.runTransaction(
      object : Transaction.Handler {
        override fun doTransaction(currentData: MutableData): Transaction.Result {
          val currentVer = currentData.child("configVersion").getValue(Long::class.java) ?: 0L
          val nextVer = AdminConfigVersionPolicy.nextVersion(currentVer)
          currentData.child("configVersion").value = nextVer
          currentData.child("updatedAt").value = nowMs
          return Transaction.success(currentData)
        }

        override fun onComplete(
          error: DatabaseError?,
          committed: Boolean,
          currentData: DataSnapshot?,
        ) {
          if (error != null) {
            Log.w(TAG, "Failed bumping configVersion: ${error.message}")
          } else if (committed && currentData != null) {
            val ver = currentData.child("configVersion").getValue(Long::class.java) ?: 1L
            val upd = currentData.child("updatedAt").getValue(Long::class.java) ?: nowMs
            _configMeta.value = AdminConfigVersionMeta(configVersion = ver, updatedAt = upd)
          }
        }
      }
    )
  }

  private fun seedSlotsIfMissing(ref: DatabaseReference, slots: List<AdminAdSlotConfig>) {
    val batchMap = slots.associate { slot -> slot.id to slot.toFirebaseMap() }
    ref.updateChildren(batchMap)
      .addOnSuccessListener {
        ensureDatabase()?.let { bumpConfigVersion(it) }
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed seeding initial ad_slots to Firebase", err)
      }
  }

  fun pushSlot(
    slot: AdminAdSlotConfig,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val ref = (adSlotsRef ?: db.getReference(PATH_AD_SLOTS)).child(slot.id)
    ref
      .setValue(slot.toFirebaseMap())
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing ad_slot ${slot.id}", err)
        val msg = err.localizedMessage ?: "Sync failed"
        _syncStatus.value =
          AdminSyncStatus.Error(
            message = msg,
            isPermissionDenied = msg.contains("permission", ignoreCase = true),
          )
        onComplete(Result.failure(err))
      }
  }

  fun pushDynamicServers(
    servers: List<DynamicServerConfig>,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val ref = dynamicServersRef ?: db.getReference(PATH_DYNAMIC_SERVERS)
    val payload: Any? =
      if (servers.isEmpty()) {
        null
      } else {
        servers.mapIndexed { index, server ->
          server.id to server.toFirebaseMap(order = index.toLong())
        }.toMap()
      }
    ref
      .setValue(payload)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing dynamic_servers", err)
        val msg = err.localizedMessage ?: "Sync failed"
        _syncStatus.value =
          AdminSyncStatus.Error(
            message = msg,
            isPermissionDenied = msg.contains("permission", ignoreCase = true),
          )
        onComplete(Result.failure(err))
      }
  }

  fun pushAdScripts(
    scripts: List<AdminAdScriptItem>,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val ref = adScriptsRef ?: db.getReference(PATH_ADMIN_AD_SCRIPTS)
    val payload: Any? =
      if (scripts.isEmpty()) {
        null
      } else {
        scripts.mapIndexed { index, item ->
          item.id to item.toFirebaseMap(order = index.toLong())
        }.toMap()
      }
    ref
      .setValue(payload)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing admin_ad_scripts", err)
        val msg = err.localizedMessage ?: "Sync failed"
        _syncStatus.value =
          AdminSyncStatus.Error(
            message = msg,
            isPermissionDenied = msg.contains("permission", ignoreCase = true),
          )
        onComplete(Result.failure(err))
      }
  }

  fun pushAdminMetaTags(
    metaTags: List<String>,
    updatedBy: String,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val ref = db.getReference(PATH_ADMIN_META)
    val payload =
      mapOf(
        "meta_tags" to metaTags,
        "updatedBy" to updatedBy,
        "updatedAt" to System.currentTimeMillis(),
      )
    ref
      .setValue(payload)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing admin_meta mirror to RTDB", err)
        onComplete(Result.failure(err))
      }
  }

  fun pushVideoControl(
    config: VideoControlConfig,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val ref = videoControlRef ?: db.getReference(PATH_VIDEO_CONTROL)
    val payload =
      mapOf(
        "limitEnabled" to config.limitEnabled,
        "dailyLimit" to
          config.dailyLimit.coerceIn(
            VideoControlLocalCache.MIN_DAILY_LIMIT,
            VideoControlLocalCache.MAX_DAILY_LIMIT,
          ),
        "updatedAt" to System.currentTimeMillis(),
      )
    ref
      .setValue(payload)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing video_control", err)
        val msg = err.localizedMessage ?: "Sync failed"
        _syncStatus.value =
          AdminSyncStatus.Error(
            message = msg,
            isPermissionDenied = msg.contains("permission", ignoreCase = true),
          )
        onComplete(Result.failure(err))
      }
  }

  fun pushUserAdControl(
    config: UserAdControlConfig,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val safe = config.sanitized()
    val ref = userAdControlRef ?: db.getReference(PATH_USER_AD_CONTROL)
    val payload =
      mapOf(
        "longVideoDelaySeconds" to safe.longVideoDelaySeconds,
        "reelDelaySeconds" to safe.reelDelaySeconds,
        "updatedAt" to System.currentTimeMillis(),
      )
    ref
      .setValue(payload)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing user_ad_control", err)
        val msg = err.localizedMessage ?: "Sync failed"
        _syncStatus.value =
          AdminSyncStatus.Error(
            message = msg,
            isPermissionDenied = msg.contains("permission", ignoreCase = true),
          )
        onComplete(Result.failure(err))
      }
  }

  fun pushCacheControl(
    config: CacheControlConfig,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val safe = config.sanitized()
    val ref = cacheControlRef ?: db.getReference(PATH_CACHE_CONTROL)
    val payload =
      mapOf(
        "cacheIntervalMinutes" to safe.cacheIntervalMinutes,
        "maxReadPerCacheFetch" to safe.maxReadPerCacheFetch,
        "updatedAt" to System.currentTimeMillis(),
      )
    ref
      .setValue(payload)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing cache_control", err)
        val msg = err.localizedMessage ?: "Sync failed"
        _syncStatus.value =
          AdminSyncStatus.Error(
            message = msg,
            isPermissionDenied = msg.contains("permission", ignoreCase = true),
          )
        onComplete(Result.failure(err))
      }
  }

  fun pushPromotedVideos(
    items: List<PromotedVideoItem>,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val clean = AdminVideoPromoteValidator.sanitize(items)
    val ref = videoPromoteRef ?: db.getReference(PATH_VIDEO_PROMOTE)
    val payload: Any? =
      if (clean.isEmpty()) {
        null
      } else {
        clean.mapIndexed { index, item ->
          item.id to item.toFirebaseMap(order = index.toLong())
        }.toMap()
      }
    ref
      .setValue(payload)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing video_promote", err)
        val msg = err.localizedMessage ?: "Sync failed"
        _syncStatus.value =
          AdminSyncStatus.Error(
            message = msg,
            isPermissionDenied = msg.contains("permission", ignoreCase = true),
          )
        onComplete(Result.failure(err))
      }
  }

  fun pushMetaTagControl(
    config: MetaTagControlConfig,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val safe = config.sanitized()
    val ref = metaTagControlRef ?: db.getReference(PATH_META_TAG_CONTROL)
    val payload =
      mapOf(
        "monetagBoxEnabled" to safe.monetagBoxEnabled,
        "adsterraBoxEnabled" to safe.adsterraBoxEnabled,
        "dailySaveLimitEnabled" to safe.dailySaveLimitEnabled,
        "dailySaveLimit" to safe.dailySaveLimit,
        "updatedAt" to System.currentTimeMillis(),
      )
    ref
      .setValue(payload)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing meta_tag_control", err)
        val msg = err.localizedMessage ?: "Sync failed"
        _syncStatus.value =
          AdminSyncStatus.Error(
            message = msg,
            isPermissionDenied = msg.contains("permission", ignoreCase = true),
          )
        onComplete(Result.failure(err))
      }
  }

  fun pushCoinBoostControl(
    config: CoinBoostControlConfig,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val safe = config.sanitized()
    val ref = coinBoostControlRef ?: db.getReference(PATH_COIN_BOOST_CONTROL)
    val payload =
      mapOf(
        "enabled" to safe.enabled,
        "secondsPerCoin" to safe.secondsPerCoin,
        "coinsPerBoostStep" to safe.coinsPerBoostStep,
        "boostMinutesPerStep" to safe.boostMinutesPerStep,
        "directLinkBoostMinutes" to safe.directLinkBoostMinutes,
        "maxBoostStepsPerPost" to safe.maxBoostStepsPerPost,
        "promoCodeBonusCoins" to safe.promoCodeBonusCoins,
        "updatedAt" to System.currentTimeMillis(),
      )
    ref
      .setValue(payload)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing coin_boost_control", err)
        val msg = err.localizedMessage ?: "Sync failed"
        _syncStatus.value =
          AdminSyncStatus.Error(
            message = msg,
            isPermissionDenied = msg.contains("permission", ignoreCase = true),
          )
        onComplete(Result.failure(err))
      }
  }

  fun pushRewardClaimControl(
    config: RewardClaimControlConfig,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val safe = config.sanitized()
    val ref = rewardClaimControlRef ?: db.getReference(PATH_REWARD_CLAIM_CONTROL)
    val payload =
      mapOf(
        "minFollowersToJoin" to safe.minFollowersToJoin,
        "editProfileTermsText" to safe.editProfileTermsText,
        "updatedAt" to System.currentTimeMillis(),
      )
    ref
      .setValue(payload)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing reward_claim_control", err)
        val msg = err.localizedMessage ?: "Sync failed"
        _syncStatus.value =
          AdminSyncStatus.Error(
            message = msg,
            isPermissionDenied = msg.contains("permission", ignoreCase = true),
          )
        onComplete(Result.failure(err))
      }
  }

  fun pushSecretReward(
    entry: AdminSecretRewardEntry,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val safe = entry.sanitized()
    if (!safe.isValid() || safe.targetKey.isBlank()) {
      onComplete(Result.failure(IllegalArgumentException("Target User ID and reward are required.")))
      return
    }
    val ref = (secretRewardsRef ?: db.getReference(PATH_SECRET_REWARDS)).child(safe.targetKey)
    val payload =
      mapOf(
        "targetUserId" to safe.targetUserId,
        "videoLink" to safe.videoLink,
        "rewardValue" to safe.rewardValue,
        "message" to safe.message,
        "updatedAtMs" to System.currentTimeMillis(),
      )
    ref
      .setValue(payload)
      .addOnSuccessListener {
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing secret reward for ${safe.targetKey}", err)
        onComplete(Result.failure(err))
      }
  }

  fun deleteSecretReward(
    targetKey: String,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val cleanKey = SecretRewardValidator.sanitizeFirebaseKey(targetKey)
    if (cleanKey.isBlank()) {
      onComplete(Result.failure(IllegalArgumentException("Invalid key.")))
      return
    }
    val ref = (secretRewardsRef ?: db.getReference(PATH_SECRET_REWARDS)).child(cleanKey)
    ref
      .removeValue()
      .addOnSuccessListener {
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed deleting secret reward $cleanKey", err)
        onComplete(Result.failure(err))
      }
  }

  /**
   * Loads user videos from primary RTDB and all enabled Dynamic Server RTDB endpoints,
   * deduplicates by postId (keeping highest viewCount), and sorts highest views first.
   */
  fun fetchViewerListVideos(
    dynamicServers: List<DynamicServerConfig>,
    onComplete: (Result<List<AdminViewerVideoItem>>) -> Unit,
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    db.getReference(PATH_POSTS)
      .get()
      .addOnSuccessListener { primarySnap ->
        Thread {
          runCatching {
            val merged = linkedMapOf<String, AdminViewerVideoItem>()

            fun upsert(item: AdminViewerVideoItem) {
              val id = item.postId.trim()
              if (id.isBlank()) return
              val existing = merged[id]
              if (existing == null || item.viewCount > existing.viewCount) {
                merged[id] = item
              }
            }

            if (primarySnap.exists()) {
              primarySnap.children.forEach { child ->
                if (child.child("hiddenByAdmin").getValue(Boolean::class.java) == true) return@forEach
                val postId = child.key.orEmpty().trim()
                val ytUrl = child.child("youtubeUrl").getValue(String::class.java).orEmpty().trim()
                val ytId =
                  child.child("youtubeVideoId").getValue(String::class.java).orEmpty().trim()
                    .ifBlank { AdminModerationValidator.extractYouTubeVideoId(ytUrl) }
                val authorId = child.child("authorId").getValue(String::class.java).orEmpty().trim()
                val authorName = child.child("authorName").getValue(String::class.java).orEmpty().trim()
                val authorUsername = child.child("authorUsername").getValue(String::class.java).orEmpty().trim()
                if (authorId.isBlank() && authorUsername.isBlank()) return@forEach
                val caption = child.child("caption").getValue(String::class.java).orEmpty().trim()
                val viewCount = (child.child("viewCount").getValue(Long::class.java) ?: 0L).coerceAtLeast(0L)
                val createdAtMs =
                  child.child("createdAtMillis").getValue(Long::class.java)
                    ?: child.child("createdAtMs").getValue(Long::class.java)
                    ?: 0L
                upsert(
                  AdminViewerVideoItem(
                    postId = postId,
                    authorId = authorId,
                    authorName = authorName,
                    authorUsername = authorUsername,
                    caption = caption,
                    youtubeUrl = ytUrl,
                    youtubeVideoId = ytId,
                    viewCount = viewCount,
                    createdAtMs = createdAtMs,
                  )
                )
              }
            }

            // Also merge posts from enabled Dynamic Servers (Round-Robin storage)
            dynamicServers
              .filter { it.enabled && it.databaseUrl.trim().startsWith("https://", ignoreCase = true) }
              .forEach { srv ->
                val urlStr = srv.databaseUrl.trim().trimEnd('/') + "/clipnest/posts.json"
                runCatching {
                  val conn = (java.net.URL(urlStr).openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6_000
                    readTimeout = 6_000
                  }
                  if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    if (body.isNotBlank() && body.trim() != "null") {
                      val root = org.json.JSONObject(body)
                      val keys = root.keys()
                      while (keys.hasNext()) {
                        val k = keys.next()
                        val obj = root.optJSONObject(k) ?: continue
                        if (obj.optBoolean("hiddenByAdmin", false)) continue
                        val ytUrl = obj.optString("youtubeUrl", "").trim()
                        val ytId =
                          obj.optString("youtubeVideoId", "").trim()
                            .ifBlank { AdminModerationValidator.extractYouTubeVideoId(ytUrl) }
                        val authorId = obj.optString("authorId", "").trim()
                        val authorName = obj.optString("authorName", "").trim()
                        val authorUsername = obj.optString("authorUsername", "").trim()
                        if (authorId.isBlank() && authorUsername.isBlank()) continue
                        val caption = obj.optString("caption", "").trim()
                        val viewCount = obj.optLong("viewCount", 0L).coerceAtLeast(0L)
                        val createdAtMs =
                          if (obj.has("createdAtMillis")) obj.optLong("createdAtMillis", 0L)
                          else obj.optLong("createdAtMs", 0L)
                        upsert(
                          AdminViewerVideoItem(
                            postId = obj.optString("id", k).ifBlank { k },
                            authorId = authorId,
                            authorName = authorName,
                            authorUsername = authorUsername,
                            caption = caption,
                            youtubeUrl = ytUrl,
                            youtubeVideoId = ytId,
                            viewCount = viewCount,
                            createdAtMs = createdAtMs,
                          )
                        )
                      }
                    }
                  }
                  conn.disconnect()
                }.onFailure { err ->
                  Log.w(TAG, "Viewer list skipped server ${srv.projectId}: ${err.message}")
                }
              }

            merged.values.sortedWith(
              compareByDescending<AdminViewerVideoItem> { it.viewCount }
                .thenByDescending { it.createdAtMs }
            )
          }.let { result ->
            android.os.Handler(android.os.Looper.getMainLooper()).post {
              onComplete(result)
            }
          }
        }.start()
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed loading Viewer List posts", err)
        onComplete(Result.failure(err))
      }
  }

  fun pushRewardSchedule(
    schedule: RewardGroupSchedule,
    rankedGroupUsers: List<AdminGroupActivityUser> = emptyList(),
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val safe = schedule.sanitized()
    val isSplitMode = safe.splitCount >= 2
    val now = System.currentTimeMillis()
    val primaryLegacy =
      if (!isSplitMode) {
        safe.rewardBuckets.firstOrNull { it.isNotBlank() } ?: safe.rewardLinkOrCode
      } else {
        // STRICT PRIVACY: never expose bucket links in the shared schedule node when split!
        ""
      }

    val payload =
      mapOf(
        "groupCode" to safe.groupCode,
        "enabled" to safe.enabled,
        "dateText" to safe.dateText,
        "dayName" to safe.dayName,
        "timeText" to safe.timeText,
        "targetTimeMs" to safe.targetTimeMs,
        "savedAtMs" to (if (safe.savedAtMs > 0L) safe.savedAtMs else now),
        "entryLockUntilMs" to RewardScheduleTimeUtils.computeEntryLockUntilMs(safe.targetTimeMs),
        "englishNote" to safe.englishNote,
        "banglaNote" to safe.banglaNote,
        "rewardLinkOrCode" to primaryLegacy,
        "splitCount" to safe.splitCount,
        "bucketCount" to safe.rewardBuckets.size,
        "updatedAt" to now,
      )

    // Store raw buckets separately for Admin Panel editing only
    val bucketPayload = linkedMapOf<String, Any>()
    safe.rewardBuckets.forEachIndexed { idx, value ->
      bucketPayload[idx.toString()] = mapOf("value" to value.trim(), "updatedAt" to now)
    }

    // Divide users silently by activity rank -> write ONLY each user's assigned reward string
    // (NO bucketIndex, NO splitCount, NO partNumber ever stored on the user's reward node!)
    val sortedUsers =
      rankedGroupUsers
        .filter { it.userId.isNotBlank() && it.groupCode.equals(safe.groupCode, ignoreCase = true) }
        .sortedWith(compareByDescending<AdminGroupActivityUser> { it.activityScore }.thenByDescending { it.updatedAtMs })
    val userRewardsPayload = linkedMapOf<String, Any>()
    if (safe.rewardBuckets.isNotEmpty() && sortedUsers.isNotEmpty()) {
      val effectiveParts = if (isSplitMode) safe.splitCount else 1
      val divided = RewardSplitPlanner.divideRanked(sortedUsers, effectiveParts)
      divided.forEachIndexed { bucketIdx, bucketUsers ->
        val rewardValue =
          safe.rewardBuckets.getOrNull(bucketIdx)?.trim()
            ?: safe.rewardBuckets.lastOrNull()?.trim().orEmpty()
        if (rewardValue.isNotBlank()) {
          bucketUsers.forEach { u ->
            val uKey = RewardSplitPlanner.sanitizeFirebaseKey(u.userId)
            userRewardsPayload[uKey] =
              mapOf(
                "reward" to rewardValue,
                "targetTimeMs" to safe.targetTimeMs,
                "updatedAt" to now,
              )
          }
        }
      }
    }

    val updates =
      hashMapOf<String, Any?>(
        "$PATH_REWARD_SCHEDULES/${safe.groupCode}" to payload,
        "$PATH_REWARD_BUCKET_REWARDS/${safe.groupCode}" to (bucketPayload.takeIf { it.isNotEmpty() }),
        "$PATH_REWARD_USER_REWARDS/${safe.groupCode}" to (userRewardsPayload.takeIf { it.isNotEmpty() }),
      )

    db.reference
      .updateChildren(updates)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing reward_schedules/${safe.groupCode}", err)
        val msg = err.localizedMessage ?: "Sync failed"
        _syncStatus.value =
          AdminSyncStatus.Error(
            message = msg,
            isPermissionDenied = msg.contains("permission", ignoreCase = true),
          )
        onComplete(Result.failure(err))
      }
  }

  fun clearRewardSchedule(
    groupCode: String,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val group = AdminRewardGroupCode.fromCode(groupCode)
    if (group == null) {
      onComplete(Result.failure(IllegalArgumentException("Invalid group code")))
      return
    }
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val updates =
      hashMapOf<String, Any?>(
        "$PATH_REWARD_SCHEDULES/${group.code}" to null,
        "$PATH_REWARD_BUCKET_REWARDS/${group.code}" to null,
        "$PATH_REWARD_USER_REWARDS/${group.code}" to null,
      )
    db.reference
      .updateChildren(updates)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed clearing reward_schedules/${group.code}", err)
        val msg = err.localizedMessage ?: "Clear failed"
        _syncStatus.value =
          AdminSyncStatus.Error(
            message = msg,
            isPermissionDenied = msg.contains("permission", ignoreCase = true),
          )
        onComplete(Result.failure(err))
      }
  }

  fun pushPromoterSchedule(
    schedule: AdminPromoterSchedule,
    rankedPromoters: List<AdminPromoterEntry>,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val safe = schedule.sanitized()
    val isSplitMode = safe.splitCount >= 2
    val now = System.currentTimeMillis()
    val payload =
      mapOf(
        "enabled" to safe.enabled,
        "dateText" to safe.dateText,
        "dayName" to safe.dayName,
        "timeText" to safe.timeText,
        "targetTimeMs" to safe.targetTimeMs,
        "savedAtMs" to (if (safe.savedAtMs > 0L) safe.savedAtMs else now),
        "englishNote" to safe.englishNote,
        "banglaNote" to safe.banglaNote,
        "splitCount" to safe.splitCount,
        "bucketCount" to safe.rewardBuckets.size,
        "rewardLinkOrCode" to (if (!isSplitMode) safe.rewardBuckets.firstOrNull().orEmpty() else ""),
        "updatedAt" to now,
      )
    val bucketPayload = linkedMapOf<String, Any>()
    safe.rewardBuckets.forEachIndexed { idx, value ->
      bucketPayload[idx.toString()] = mapOf("value" to value.trim(), "updatedAt" to now)
    }

    // Divide promoters sorted by referral count (top referrers in Part 1, silent per-promoter delivery)
    val sortedPromoters =
      rankedPromoters
        .filter { it.promoCode.length == 4 }
        .sortedWith(compareByDescending<AdminPromoterEntry> { it.effectiveReferralCount }.thenByDescending { it.updatedAtMs })
    val userRewardsPayload = linkedMapOf<String, Any>()
    if (safe.rewardBuckets.isNotEmpty() && sortedPromoters.isNotEmpty()) {
      val effectiveParts = if (isSplitMode) safe.splitCount else 1
      val divided = RewardSplitPlanner.divideRanked(sortedPromoters, effectiveParts)
      divided.forEachIndexed { bucketIdx, bucketPromoters ->
        val rewardValue =
          safe.rewardBuckets.getOrNull(bucketIdx)?.trim()
            ?: safe.rewardBuckets.lastOrNull()?.trim().orEmpty()
        if (rewardValue.isNotBlank()) {
          bucketPromoters.forEach { p ->
            userRewardsPayload[p.promoCode.uppercase()] =
              mapOf(
                "reward" to rewardValue,
                "targetTimeMs" to safe.targetTimeMs,
                "updatedAt" to now,
              )
          }
        }
      }
    }

    val updates =
      hashMapOf<String, Any?>(
        PATH_PROMOTER_SCHEDULE to payload,
        PATH_PROMOTER_BUCKET_REWARDS to bucketPayload.takeIf { it.isNotEmpty() },
        PATH_PROMOTER_USER_REWARDS to userRewardsPayload.takeIf { it.isNotEmpty() },
      )
    db.reference
      .updateChildren(updates)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing promoter_schedule", err)
        onComplete(Result.failure(err))
      }
  }

  fun clearPromoterSchedule(onComplete: (Result<Unit>) -> Unit = {}) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val updates =
      hashMapOf<String, Any?>(
        PATH_PROMOTER_SCHEDULE to null,
        PATH_PROMOTER_BUCKET_REWARDS to null,
        PATH_PROMOTER_USER_REWARDS to null,
      )
    db.reference
      .updateChildren(updates)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { onComplete(Result.failure(it)) }
  }

  fun pushDirectLinks(
    items: List<DirectLinkAdItem>,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val clean = AdminDirectLinkValidator.sanitize(items)
    val ref = directLinksRef ?: db.getReference(PATH_DIRECT_LINKS)
    val payload: Any? =
      if (clean.isEmpty()) {
        null
      } else {
        clean.mapIndexed { index, item ->
          item.id to item.toFirebaseMap(order = index.toLong())
        }.toMap()
      }
    ref
      .setValue(payload)
      .addOnSuccessListener {
        bumpConfigVersion(db)
        _syncStatus.value = AdminSyncStatus.Connected(projectId)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { err ->
        Log.w(TAG, "Failed writing direct_links", err)
        val msg = err.localizedMessage ?: "Sync failed"
        _syncStatus.value =
          AdminSyncStatus.Error(
            message = msg,
            isPermissionDenied = msg.contains("permission", ignoreCase = true),
          )
        onComplete(Result.failure(err))
      }
  }

  fun applyModerationAction(
    target: AdminModerationTarget,
    onComplete: (Result<String>) -> Unit = {},
  ) {
    val validationError = AdminModerationValidator.validate(target)
    if (validationError != null) {
      onComplete(Result.failure(IllegalArgumentException(validationError)))
      return
    }
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }

    val cleanUrl = target.youtubeUrl.trim()
    val extractedVidId = AdminModerationValidator.extractYouTubeVideoId(cleanUrl)
    val cleanPostId = target.postId.trim()
    val cleanUserId = target.targetUserId.trim()
    val cleanUsername = target.targetUsername.trim().removePrefix("@").lowercase()
    val cleanReason = target.reason.trim().take(600)
    val nowMs = System.currentTimeMillis()

    val modRoot = moderationRef ?: db.getReference(PATH_MODERATION)
    val postsRef = db.getReference(PATH_POSTS)
    val profilesRef = db.getReference(PATH_PUBLIC_PROFILES)
    val repRef = reportsRef ?: db.getReference(PATH_REPORTS)

    postsRef.get().addOnSuccessListener { postsSnap ->
      var resolvedPostId = cleanPostId
      var resolvedUserId = cleanUserId
      var resolvedUsername = cleanUsername
      val matchedPostChildren = mutableListOf<DataSnapshot>()

      for (child in postsSnap.children) {
        val cPostId = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
        val cVidId = child.child("youtubeVideoId").getValue(String::class.java).orEmpty()
        val cUrl = child.child("youtubeUrl").getValue(String::class.java).orEmpty()
        val cAuthorId = child.child("authorId").getValue(String::class.java).orEmpty()
        val cAuthorUsername = child.child("authorUsername").getValue(String::class.java).orEmpty()

        val matchesVideo =
          (cleanPostId.isNotBlank() && cPostId == cleanPostId) ||
            (extractedVidId.isNotBlank() && cVidId.equals(extractedVidId, ignoreCase = true)) ||
            (cleanUrl.isNotBlank() && cUrl.trim().equals(cleanUrl, ignoreCase = true))
        val matchesUser =
          (cleanUserId.isNotBlank() && cAuthorId == cleanUserId) ||
            (cleanUsername.isNotBlank() && cAuthorUsername.equals(cleanUsername, ignoreCase = true))

        if (matchesVideo) {
          if (resolvedPostId.isBlank()) resolvedPostId = cPostId
          if (resolvedUserId.isBlank() && cAuthorId.isNotBlank()) resolvedUserId = cAuthorId
          if (resolvedUsername.isBlank() && cAuthorUsername.isNotBlank()) resolvedUsername = cAuthorUsername
        }
        if ((target.deleteVideo && matchesVideo) ||
          (target.deleteUserId && matchesUser) ||
          (target.deleteUserAd && (matchesVideo || matchesUser))
        ) {
          matchedPostChildren.add(child)
        }
      }

      val updates = linkedMapOf<String, Any?>()
      val performedLabels = mutableListOf<String>()

      if (target.deleteVideo) {
        val videoKey =
          AdminModerationValidator.sanitizeFirebaseKey(
            when {
              resolvedPostId.isNotBlank() -> "post_$resolvedPostId"
              extractedVidId.isNotBlank() -> "yt_$extractedVidId"
              else -> "url_${cleanUrl.hashCode()}"
            }
          )
        updates["deleted_videos/$videoKey"] =
          mapOf(
            "id" to videoKey,
            "postId" to resolvedPostId,
            "youtubeUrl" to cleanUrl,
            "youtubeVideoId" to extractedVidId,
            "targetUserId" to resolvedUserId,
            "targetUsername" to resolvedUsername,
            "reason" to cleanReason,
            "createdAtMs" to nowMs,
          )
        for (child in matchedPostChildren) {
          val cPostId = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
          val cVidId = child.child("youtubeVideoId").getValue(String::class.java).orEmpty()
          val cUrl = child.child("youtubeUrl").getValue(String::class.java).orEmpty()
          val matchesVideo =
            (resolvedPostId.isNotBlank() && cPostId == resolvedPostId) ||
              (extractedVidId.isNotBlank() && cVidId.equals(extractedVidId, ignoreCase = true)) ||
              (cleanUrl.isNotBlank() && cUrl.trim().equals(cleanUrl, ignoreCase = true))
          if (matchesVideo) {
            child.key?.let { k -> postsRef.child(k).removeValue() }
            val cUsername = child.child("authorUsername").getValue(String::class.java).orEmpty()
            if (cUsername.isNotBlank() && cPostId.isNotBlank()) {
              profilesRef.child(cUsername).child("videos").child(cPostId).removeValue()
            }
          }
        }
        if (resolvedUsername.isNotBlank() && resolvedPostId.isNotBlank()) {
          profilesRef.child(resolvedUsername).child("videos").child(resolvedPostId).removeValue()
        }
        performedLabels.add("ভিডিও ডিলিট")
      }

      if (target.deleteUserId) {
        val userKey =
          AdminModerationValidator.sanitizeFirebaseKey(
            when {
              resolvedUserId.isNotBlank() -> "uid_$resolvedUserId"
              resolvedUsername.isNotBlank() -> "uname_$resolvedUsername"
              else -> "user_$nowMs"
            }
          )
        updates["deleted_users/$userKey"] =
          mapOf(
            "id" to userKey,
            "targetUserId" to resolvedUserId,
            "targetUsername" to resolvedUsername,
            "youtubeUrl" to cleanUrl,
            "reason" to cleanReason,
            "createdAtMs" to nowMs,
          )
        for (child in matchedPostChildren) {
          val cAuthorId = child.child("authorId").getValue(String::class.java).orEmpty()
          val cAuthorUsername = child.child("authorUsername").getValue(String::class.java).orEmpty()
          val matchesUser =
            (resolvedUserId.isNotBlank() && cAuthorId == resolvedUserId) ||
              (resolvedUsername.isNotBlank() && cAuthorUsername.equals(resolvedUsername, ignoreCase = true))
          if (matchesUser) {
            child.key?.let { k -> postsRef.child(k).removeValue() }
          }
        }
        if (resolvedUsername.isNotBlank()) {
          profilesRef.child(resolvedUsername).removeValue()
        }
        if (resolvedUserId.isNotBlank()) {
          profilesRef.get().addOnSuccessListener { profSnap ->
            for (pChild in profSnap.children) {
              val ownerId = pChild.child("ownerId").getValue(String::class.java).orEmpty()
              if (ownerId == resolvedUserId) {
                pChild.key?.let { pk -> profilesRef.child(pk).removeValue() }
              }
            }
          }
        }
        performedLabels.add("ইউজার আইডি ডিলিট")
      }

      if (target.deleteUserAd) {
        val adKey =
          AdminModerationValidator.sanitizeFirebaseKey(
            when {
              resolvedUserId.isNotBlank() -> "ad_uid_$resolvedUserId"
              resolvedUsername.isNotBlank() -> "ad_uname_$resolvedUsername"
              resolvedPostId.isNotBlank() -> "ad_post_$resolvedPostId"
              extractedVidId.isNotBlank() -> "ad_yt_$extractedVidId"
              else -> "ad_$nowMs"
            }
          )
        updates["deleted_user_ads/$adKey"] =
          mapOf(
            "id" to adKey,
            "postId" to resolvedPostId,
            "youtubeUrl" to cleanUrl,
            "youtubeVideoId" to extractedVidId,
            "targetUserId" to resolvedUserId,
            "targetUsername" to resolvedUsername,
            "reason" to cleanReason,
            "createdAtMs" to nowMs,
          )
        for (child in matchedPostChildren) {
          val cPostId = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
          val cVidId = child.child("youtubeVideoId").getValue(String::class.java).orEmpty()
          val cUrl = child.child("youtubeUrl").getValue(String::class.java).orEmpty()
          val cAuthorId = child.child("authorId").getValue(String::class.java).orEmpty()
          val cAuthorUsername = child.child("authorUsername").getValue(String::class.java).orEmpty()
          val matchesTarget =
            (resolvedPostId.isNotBlank() && cPostId == resolvedPostId) ||
              (extractedVidId.isNotBlank() && cVidId.equals(extractedVidId, ignoreCase = true)) ||
              (cleanUrl.isNotBlank() && cUrl.trim().equals(cleanUrl, ignoreCase = true)) ||
              (resolvedUserId.isNotBlank() && cAuthorId == resolvedUserId) ||
              (resolvedUsername.isNotBlank() && cAuthorUsername.equals(resolvedUsername, ignoreCase = true))
          if (matchesTarget) {
            child.key?.let { k ->
              postsRef.child(k).updateChildren(
                mapOf(
                  "userAdScript" to "",
                  "updatedAtMs" to nowMs,
                )
              )
            }
          }
        }
        if (resolvedUsername.isNotBlank()) {
          profilesRef.child(resolvedUsername).updateChildren(
            mapOf(
              "monetag_meta" to "",
              "adsterra_meta" to "",
              "updatedAtMs" to nowMs,
            )
          )
        }
        if (resolvedUserId.isNotBlank()) {
          profilesRef.get().addOnSuccessListener { profSnap ->
            for (pChild in profSnap.children) {
              val ownerId = pChild.child("ownerId").getValue(String::class.java).orEmpty()
              if (ownerId == resolvedUserId) {
                pChild.key?.let { pk ->
                  profilesRef.child(pk).updateChildren(
                    mapOf(
                      "monetag_meta" to "",
                      "adsterra_meta" to "",
                      "updatedAtMs" to nowMs,
                    )
                  )
                }
              }
            }
          }
        }
        performedLabels.add("ইউজার এড ডিলিট")
      }

      modRoot
        .updateChildren(updates)
        .addOnSuccessListener {
          repRef.get().addOnSuccessListener { repSnap ->
            for (rChild in repSnap.children) {
              val rPostId = rChild.child("postId").getValue(String::class.java).orEmpty()
              val rVidId = rChild.child("youtubeVideoId").getValue(String::class.java).orEmpty()
              val rUrl = rChild.child("youtubeUrl").getValue(String::class.java).orEmpty()
              val rAuthorId = rChild.child("postAuthorId").getValue(String::class.java).orEmpty()
              val rAuthorUsername = rChild.child("postAuthorUsername").getValue(String::class.java).orEmpty()
              val matchesReport =
                (resolvedPostId.isNotBlank() && rPostId == resolvedPostId) ||
                  (extractedVidId.isNotBlank() && rVidId.equals(extractedVidId, ignoreCase = true)) ||
                  (cleanUrl.isNotBlank() && rUrl.trim().equals(cleanUrl, ignoreCase = true)) ||
                  (target.deleteUserId && (
                    (resolvedUserId.isNotBlank() && rAuthorId == resolvedUserId) ||
                      (resolvedUsername.isNotBlank() && rAuthorUsername.equals(resolvedUsername, ignoreCase = true))
                    ))
              if (matchesReport) {
                rChild.key?.let { rk -> repRef.child(rk).removeValue() }
              }
            }
          }
          bumpConfigVersion(db)
          _syncStatus.value = AdminSyncStatus.Connected(projectId)
          onComplete(Result.success("${performedLabels.joinToString(" + ")} সম্পন্ন হয়েছে"))
        }
        .addOnFailureListener { err ->
          Log.w(TAG, "Failed writing moderation action", err)
          onComplete(Result.failure(err))
        }
    }.addOnFailureListener { err ->
      Log.w(TAG, "Failed reading posts during moderation action", err)
      onComplete(Result.failure(err))
    }
  }

  fun restoreModerationEntry(
    category: String,
    id: String,
    onComplete: (Result<Unit>) -> Unit = {},
  ) {
    val db = ensureDatabase()
    if (db == null) {
      onComplete(Result.failure(IllegalStateException("Firebase unavailable")))
      return
    }
    val bucket =
      when (category) {
        "VIDEO_DELETE" -> "deleted_videos"
        "USER_DELETE" -> "deleted_users"
        "USER_AD_DELETE" -> "deleted_user_ads"
        else -> {
          onComplete(Result.failure(IllegalArgumentException("Unknown category")))
          return
        }
      }
    (moderationRef ?: db.getReference(PATH_MODERATION))
      .child(bucket)
      .child(id)
      .removeValue()
      .addOnSuccessListener {
        bumpConfigVersion(db)
        onComplete(Result.success(Unit))
      }
      .addOnFailureListener { onComplete(Result.failure(it)) }
  }

  fun reconnect(currentSlotsProvider: () -> List<AdminAdSlotConfig>) {
    val slotsCb = onRemoteSlotsCallback ?: return
    val dynCb = onRemoteDynamicServersCallback ?: return
    val scriptsCb = onRemoteAdScriptsCallback ?: return
    val vcCb = onRemoteVideoControlCallback ?: return
    val uacCb = onRemoteUserAdControlCallback ?: return
    val ccCb = onRemoteCacheControlCallback ?: {}
    val vpCb = onRemoteVideoPromoteCallback ?: {}
    val repCb = onRemoteReportsCallback ?: {}
    val modCb = onRemoteModerationCallback ?: {}
    val mtcCb = onRemoteMetaTagControlCallback ?: {}
    val cbcCb = onRemoteCoinBoostControlCallback ?: {}
    val rccCb = onRemoteRewardClaimControlCallback ?: {}
    val srCb = onRemoteSecretRewardsCallback ?: {}
    val dlCb = onRemoteDirectLinksCallback ?: {}
    val rsCb = onRemoteRewardSchedulesCallback ?: {}
    val pCb = onRemotePromotersCallback ?: {}
    val psCb = onRemotePromoterScheduleCallback ?: {}
    val gaCb = onRemoteGroupActivityCallback ?: {}
    startObserving(
      currentSlotsProvider,
      slotsCb,
      dynCb,
      scriptsCb,
      vcCb,
      uacCb,
      ccCb,
      vpCb,
      repCb,
      modCb,
      mtcCb,
      cbcCb,
      rccCb,
      srCb,
      dlCb,
      rsCb,
      pCb,
      psCb,
      gaCb,
    )
  }

  fun stop() {
    val slotsRef = adSlotsRef
    val slotsListener = adSlotsListener
    if (slotsRef != null && slotsListener != null) {
      slotsRef.removeEventListener(slotsListener)
    }
    adSlotsListener = null

    val dynRef = dynamicServersRef
    val dynListener = dynamicServersListener
    if (dynRef != null && dynListener != null) {
      dynRef.removeEventListener(dynListener)
    }
    dynamicServersListener = null

    val scriptsRef = adScriptsRef
    val scriptsListener = adScriptsListener
    if (scriptsRef != null && scriptsListener != null) {
      scriptsRef.removeEventListener(scriptsListener)
    }
    adScriptsListener = null

    val vcRef = videoControlRef
    val vcListener = videoControlListener
    if (vcRef != null && vcListener != null) {
      vcRef.removeEventListener(vcListener)
    }
    videoControlListener = null

    val uacRef = userAdControlRef
    val uacListener = userAdControlListener
    if (uacRef != null && uacListener != null) {
      uacRef.removeEventListener(uacListener)
    }
    userAdControlListener = null

    val ccRef = cacheControlRef
    val ccListener = cacheControlListener
    if (ccRef != null && ccListener != null) {
      ccRef.removeEventListener(ccListener)
    }
    cacheControlListener = null

    val vpRef = videoPromoteRef
    val vpListener = videoPromoteListener
    if (vpRef != null && vpListener != null) {
      vpRef.removeEventListener(vpListener)
    }
    videoPromoteListener = null

    val repRef = reportsRef
    val repListener = reportsListener
    if (repRef != null && repListener != null) {
      repRef.removeEventListener(repListener)
    }
    reportsListener = null

    val modRef = moderationRef
    val modListener = moderationListener
    if (modRef != null && modListener != null) {
      modRef.removeEventListener(modListener)
    }
    moderationListener = null

    val cfgRef = configMetaRef
    val cfgListener = configMetaListener
    if (cfgRef != null && cfgListener != null) {
      cfgRef.removeEventListener(cfgListener)
    }
    configMetaListener = null

    val mtcRef = metaTagControlRef
    val mtcListener = metaTagControlListener
    if (mtcRef != null && mtcListener != null) {
      mtcRef.removeEventListener(mtcListener)
    }
    metaTagControlListener = null

    val cbcRef = coinBoostControlRef
    val cbcListener = coinBoostControlListener
    if (cbcRef != null && cbcListener != null) {
      cbcRef.removeEventListener(cbcListener)
    }
    coinBoostControlListener = null

    val rccRef = rewardClaimControlRef
    val rccListener = rewardClaimControlListener
    if (rccRef != null && rccListener != null) {
      rccRef.removeEventListener(rccListener)
    }
    rewardClaimControlListener = null

    val srRef = secretRewardsRef
    val srListener = secretRewardsListener
    if (srRef != null && srListener != null) {
      srRef.removeEventListener(srListener)
    }
    secretRewardsListener = null

    val dlRef = directLinksRef
    val dlListener = directLinksListener
    if (dlRef != null && dlListener != null) {
      dlRef.removeEventListener(dlListener)
    }
    directLinksListener = null

    val rsRef = rewardSchedulesRef
    val rsListener = rewardSchedulesListener
    if (rsRef != null && rsListener != null) {
      rsRef.removeEventListener(rsListener)
    }
    rewardSchedulesListener = null

    val pRef = promotersRef
    val pListener = promotersListener
    if (pRef != null && pListener != null) {
      pRef.removeEventListener(pListener)
    }
    promotersListener = null

    val psRef = promoterScheduleRef
    val psListener = promoterScheduleListener
    if (psRef != null && psListener != null) {
      psRef.removeEventListener(psListener)
    }
    promoterScheduleListener = null

    val gaRef = groupActivityRef
    val gaListener = groupActivityListener
    if (gaRef != null && gaListener != null) {
      gaRef.removeEventListener(gaListener)
    }
    groupActivityListener = null
  }

  private fun AdminAdSlotConfig.toFirebaseMap(): Map<String, Any> =
    mapOf(
      "id" to id,
      "placement" to placement.name,
      "title" to title,
      "enabled" to enabled,
      "adType" to adType.name,
      "admobNativeUnitId" to admobNativeUnitId,
      "adUrl" to adUrl,
      "adHtml" to adHtml,
      "slotCode" to slotCode,
      "updatedAt" to System.currentTimeMillis(),
    )

  private fun DynamicServerConfig.toFirebaseMap(order: Long): Map<String, Any> =
    mapOf(
      "id" to id,
      "order" to order,
      "label" to label,
      "enabled" to enabled,
      "apiKey" to apiKey,
      "authDomain" to authDomain,
      "databaseUrl" to databaseUrl,
      "projectId" to projectId,
      "storageBucket" to storageBucket,
      "messagingSenderId" to messagingSenderId,
      "appId" to appId,
      "measurementId" to measurementId,
      "updatedAt" to System.currentTimeMillis(),
    )

  private fun AdminAdScriptItem.toFirebaseMap(order: Long): Map<String, Any> =
    mapOf(
      "id" to id,
      "order" to order,
      "title" to title,
      "enabled" to enabled,
      "scriptCode" to scriptCode,
      "updatedAt" to System.currentTimeMillis(),
    )

  private fun PromotedVideoItem.toFirebaseMap(order: Long): Map<String, Any> =
    mapOf(
      "id" to id,
      "order" to order,
      "videoLink" to videoLink,
      "youtubeVideoId" to youtubeVideoId,
      "postId" to postId,
      "createdAtMs" to createdAtMs,
      "updatedAt" to System.currentTimeMillis(),
    )

  private fun DirectLinkAdItem.toFirebaseMap(order: Long): Map<String, Any> =
    mapOf(
      "id" to id,
      "order" to order,
      "title" to title,
      "url" to url,
      "enabled" to enabled,
      "createdAtMs" to createdAtMs,
      "updatedAt" to System.currentTimeMillis(),
    )

  private companion object {
    const val TAG = "AdminFirebaseSync"
    const val SHARED_APP_NAME = "clipnest_shared_e05a1"
    const val PATH_AD_SLOTS = "clipnest/ad_slots"
    const val PATH_DYNAMIC_SERVERS = "clipnest/dynamic_servers"
    const val PATH_ADMIN_AD_SCRIPTS = "clipnest/admin_ad_scripts"
    const val PATH_ADMIN_META = "clipnest/admin_meta"
    const val PATH_VIDEO_CONTROL = "clipnest/video_control"
    const val PATH_USER_AD_CONTROL = "clipnest/user_ad_control"
    const val PATH_CACHE_CONTROL = "clipnest/cache_control"
    const val PATH_VIDEO_PROMOTE = "clipnest/video_promote"
    const val PATH_META_TAG_CONTROL = "clipnest/meta_tag_control"
    const val PATH_COIN_BOOST_CONTROL = "clipnest/coin_boost_control"
    const val PATH_REWARD_CLAIM_CONTROL = "clipnest/reward_claim_control"
    const val PATH_SECRET_REWARDS = "clipnest/secret_rewards"
    const val PATH_REWARD_SCHEDULES = "clipnest/reward_schedules"
    const val PATH_REWARD_BUCKET_REWARDS = "clipnest/reward_bucket_rewards"
    const val PATH_REWARD_USER_REWARDS = "clipnest/reward_user_rewards"
    const val PATH_PROMOTERS = "clipnest/promoters"
    const val PATH_PROMOTER_SCHEDULE = "clipnest/promoter_schedule"
    const val PATH_PROMOTER_BUCKET_REWARDS = "clipnest/promoter_bucket_rewards"
    const val PATH_PROMOTER_USER_REWARDS = "clipnest/promoter_user_rewards"
    const val PATH_GROUP_ACTIVITY = "clipnest/group_activity"
    const val PATH_DIRECT_LINKS = "clipnest/direct_links"
    const val PATH_CONFIG_META = "clipnest/config_meta"
    const val PATH_POSTS = "clipnest/posts"
    const val PATH_REPORTS = "clipnest/reports"
    const val PATH_PUBLIC_PROFILES = "clipnest/public_profiles"
    const val PATH_MODERATION = "clipnest/moderation"
  }
}
