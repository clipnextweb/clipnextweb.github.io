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

  private var directLinksRef: DatabaseReference? = null
  private var directLinksListener: ValueEventListener? = null
  private var onRemoteDirectLinksCallback: ((List<DirectLinkAdItem>) -> Unit)? = null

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
    onRemoteDirectLinks: (List<DirectLinkAdItem>) -> Unit = {},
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
    onRemoteDirectLinksCallback = onRemoteDirectLinks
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
    startObserving(currentSlotsProvider, slotsCb, dynCb, scriptsCb, vcCb, uacCb, ccCb, vpCb, repCb, modCb, mtcCb)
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

    val dlRef = directLinksRef
    val dlListener = directLinksListener
    if (dlRef != null && dlListener != null) {
      dlRef.removeEventListener(dlListener)
    }
    directLinksListener = null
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
    const val PATH_DIRECT_LINKS = "clipnest/direct_links"
    const val PATH_CONFIG_META = "clipnest/config_meta"
    const val PATH_POSTS = "clipnest/posts"
    const val PATH_REPORTS = "clipnest/reports"
    const val PATH_PUBLIC_PROFILES = "clipnest/public_profiles"
    const val PATH_MODERATION = "clipnest/moderation"
  }
}
