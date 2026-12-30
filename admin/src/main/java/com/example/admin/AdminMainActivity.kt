package com.example.admin

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.credentials.CredentialManager
import com.example.admin.data.AdminAdScriptItem
import com.example.admin.data.AdminAdSlotConfig
import com.example.admin.data.AdminAdSlotsStore
import com.example.admin.data.AdminAdType
import com.example.admin.data.AdminAuthState
import com.example.admin.data.AdminConfigVersionMeta
import com.example.admin.data.AdminModerationActionState
import com.example.admin.data.AdminModerationTarget
import com.example.admin.data.AdminReportedVideoItem
import com.example.admin.data.AdminSyncStatus
import com.example.admin.data.CacheControlConfig
import com.example.admin.data.CoinBoostControlConfig
import com.example.admin.data.DirectLinkAdItem
import com.example.admin.data.DynamicServerConfig
import com.example.admin.data.MetaTagControlConfig
import com.example.admin.data.PromotedVideoItem
import com.example.admin.data.UserAdControlConfig
import com.example.admin.data.VideoControlConfig
import com.example.admin.ui.AdScriptCard
import com.example.admin.ui.AdminAdSlotPreviewWebView
import com.example.admin.ui.CacheControlCard
import com.example.admin.ui.CoinBoostControlCard
import com.example.admin.ui.DirectLinkCard
import com.example.admin.ui.DynamicServerCard
import com.example.admin.ui.MetaTagControlCard
import com.example.admin.ui.MetaVerifyCard
import com.example.admin.ui.UserAdControlCard
import com.example.admin.ui.VideoControlCard
import com.example.admin.ui.VideoPromoteCard
import com.example.admin.ui.VideoReportDeleteIdCard
import kotlinx.coroutines.launch

private val AdminPrimary = Color(0xFF1877F2)
private val AdminPrimaryLightLight = Color(0xFFE7F3FF)
private val AdminPrimaryLightDark = Color(0xFF1B2E4B)

class AdminMainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val context = LocalContext.current
      val store = remember(context) { AdminAdSlotsStore(context) }
      DisposableEffect(store) {
        onDispose { store.release() }
      }
      val slots by store.slots.collectAsStateWithLifecycle()
      val dynamicServers by store.dynamicServers.collectAsStateWithLifecycle()
      val adminAdScripts by store.adminAdScripts.collectAsStateWithLifecycle()
      val videoControl by store.videoControl.collectAsStateWithLifecycle()
      val userAdControl by store.userAdControl.collectAsStateWithLifecycle()
      val cacheControl by store.cacheControl.collectAsStateWithLifecycle()
      val promotedVideos by store.promotedVideos.collectAsStateWithLifecycle()
      val metaTagControl by store.metaTagControl.collectAsStateWithLifecycle()
      val coinBoostControl by store.coinBoostControl.collectAsStateWithLifecycle()
      val rewardClaimControl by store.rewardClaimControl.collectAsStateWithLifecycle()
      val secretRewards by store.secretRewards.collectAsStateWithLifecycle()
      val viewerListVideos by store.viewerListVideos.collectAsStateWithLifecycle()
      val viewerListLoading by store.viewerListLoading.collectAsStateWithLifecycle()
      val rewardSchedules by store.rewardSchedules.collectAsStateWithLifecycle()
      val promoters by store.promoters.collectAsStateWithLifecycle()
      val promoterSchedule by store.promoterSchedule.collectAsStateWithLifecycle()
      val groupActivityUsers by store.groupActivityUsers.collectAsStateWithLifecycle()
      val directLinks by store.directLinks.collectAsStateWithLifecycle()
      val reportedVideos by store.reportedVideos.collectAsStateWithLifecycle()
      val moderationState by store.moderationState.collectAsStateWithLifecycle()
      val universalMetaTags by store.universalMetaTags.collectAsStateWithLifecycle()
      val adminAuthState by store.adminAuthState.collectAsStateWithLifecycle()
      val metaVerifySyncing by store.metaVerifySyncing.collectAsStateWithLifecycle()
      val metaVerifyStatusMessage by store.metaVerifyStatusMessage.collectAsStateWithLifecycle()
      val syncStatus by store.syncStatus.collectAsStateWithLifecycle()
      val configMeta by store.configMeta.collectAsStateWithLifecycle()
      val isDarkMode by store.isDarkMode.collectAsStateWithLifecycle()

      val view = LocalView.current
      if (!view.isInEditMode) {
        SideEffect {
          val window = (view.context as? Activity)?.window
          if (window != null) {
            WindowCompat.getInsetsController(window, view).apply {
              isAppearanceLightStatusBars = !isDarkMode
              isAppearanceLightNavigationBars = !isDarkMode
            }
          }
        }
      }

      MaterialTheme(
        colorScheme =
          if (isDarkMode) {
            darkColorScheme(
              primary = AdminPrimary,
              background = Color(0xFF0E1117),
              surface = Color(0xFF181C24),
              onBackground = Color(0xFFF0F2F5),
              onSurface = Color(0xFFF0F2F5),
            )
          } else {
            lightColorScheme(
              primary = AdminPrimary,
              background = Color(0xFFFFFFFF),
              surface = Color(0xFFF0F2F5),
              onBackground = Color(0xFF050505),
              onSurface = Color(0xFF050505),
            )
          }
      ) {
        AdminDashboardScreen(
          slots = slots,
          dynamicServers = dynamicServers,
          adminAdScripts = adminAdScripts,
          videoControl = videoControl,
          userAdControl = userAdControl,
          cacheControl = cacheControl,
          promotedVideos = promotedVideos,
          metaTagControl = metaTagControl,
          coinBoostControl = coinBoostControl,
          rewardClaimControl = rewardClaimControl,
          secretRewards = secretRewards,
          viewerListVideos = viewerListVideos,
          viewerListLoading = viewerListLoading,
          rewardSchedules = rewardSchedules,
          promoters = promoters,
          promoterSchedule = promoterSchedule,
          groupActivityUsers = groupActivityUsers,
          directLinks = directLinks,
          reportedVideos = reportedVideos,
          moderationState = moderationState,
          universalMetaTags = universalMetaTags,
          adminAuthState = adminAuthState,
          allowedAdminEmail = store.allowedAdminEmail,
          publicHostingUrl = store.publicHostingUrl,
          metaVerifySyncing = metaVerifySyncing,
          metaVerifyStatusMessage = metaVerifyStatusMessage,
          syncStatus = syncStatus,
          configMeta = configMeta,
          isDarkMode = isDarkMode,
          onToggleDarkMode = { store.setDarkMode(!isDarkMode) },
          onRetrySync = store::reconnectSync,
          onSaveSlot = { updated, onResult -> store.updateSlot(updated, onResult) },
          onSaveDynamicServers = { list, onResult -> store.saveDynamicServers(list, onResult) },
          onSaveAdScripts = { list, onResult -> store.saveAdminAdScripts(list, onResult) },
          onSaveVideoControl = { cfg, onResult -> store.saveVideoControl(cfg, onResult) },
          onSaveUserAdControl = { cfg, onResult -> store.saveUserAdControl(cfg, onResult) },
          onSaveCacheControl = { cfg, onResult -> store.saveCacheControl(cfg, onResult) },
          onSavePromotedVideos = { items, onResult -> store.savePromotedVideos(items, onResult) },
          onSaveMetaTagControl = { cfg, onResult -> store.saveMetaTagControl(cfg, onResult) },
          onSaveCoinBoostControl = { cfg, onResult -> store.saveCoinBoostControl(cfg, onResult) },
          onSaveRewardClaimControl = { cfg, onResult -> store.saveRewardClaimControl(cfg, onResult) },
          onSaveSecretReward = { entry, onResult -> store.saveSecretReward(entry, onResult) },
          onDeleteSecretReward = { key, onResult -> store.deleteSecretReward(key, onResult) },
          onRefreshViewerList = { onResult -> store.refreshViewerListVideos(onResult) },
          onSaveRewardSchedule = { schedule, onResult -> store.saveRewardSchedule(schedule, onResult) },
          onClearRewardSchedule = { code, onResult -> store.clearRewardSchedule(code, onResult) },
          onSavePromoterSchedule = { schedule, onResult -> store.savePromoterSchedule(schedule, onResult) },
          onClearPromoterSchedule = { onResult -> store.clearPromoterSchedule(onResult) },
          onSaveDirectLinks = { items, onResult -> store.saveDirectLinks(items, onResult) },
          onRefreshReports = store::refreshReportedVideos,
          onApplyModeration = { target, onResult -> store.applyModerationAction(target, onResult) },
          onRestoreModeration = { cat, id, onResult -> store.restoreModerationEntry(cat, id, onResult) },
          onSignInAdmin = store::signInAdminGoogle,
          onSignOutAdmin = store::signOutAdminGoogle,
          onSaveUniversalMetaTags = store::saveUniversalMetaTags,
        )
      }
    }
  }
}

@Composable
private fun AdminDashboardScreen(
  slots: List<AdminAdSlotConfig>,
  dynamicServers: List<DynamicServerConfig>,
  adminAdScripts: List<AdminAdScriptItem>,
  videoControl: VideoControlConfig,
  userAdControl: UserAdControlConfig,
  cacheControl: CacheControlConfig,
  promotedVideos: List<PromotedVideoItem>,
  metaTagControl: MetaTagControlConfig,
  coinBoostControl: CoinBoostControlConfig,
  rewardClaimControl: com.example.admin.data.RewardClaimControlConfig,
  secretRewards: List<com.example.admin.data.AdminSecretRewardEntry>,
  viewerListVideos: List<com.example.admin.data.AdminViewerVideoItem>,
  viewerListLoading: Boolean,
  rewardSchedules: Map<String, com.example.admin.data.RewardGroupSchedule>,
  promoters: List<com.example.admin.data.AdminPromoterEntry>,
  promoterSchedule: com.example.admin.data.AdminPromoterSchedule,
  groupActivityUsers: List<com.example.admin.data.AdminGroupActivityUser>,
  directLinks: List<DirectLinkAdItem>,
  reportedVideos: List<AdminReportedVideoItem>,
  moderationState: AdminModerationActionState,
  universalMetaTags: List<String>,
  adminAuthState: AdminAuthState,
  allowedAdminEmail: String,
  publicHostingUrl: String,
  metaVerifySyncing: Boolean,
  metaVerifyStatusMessage: String?,
  syncStatus: AdminSyncStatus,
  configMeta: AdminConfigVersionMeta,
  isDarkMode: Boolean,
  onToggleDarkMode: () -> Unit,
  onRetrySync: () -> Unit,
  onSaveSlot: (AdminAdSlotConfig, (Result<Unit>) -> Unit) -> Unit,
  onSaveDynamicServers: (List<DynamicServerConfig>, (Result<Unit>) -> Unit) -> Unit,
  onSaveAdScripts: (List<AdminAdScriptItem>, (Result<Unit>) -> Unit) -> Unit,
  onSaveVideoControl: (VideoControlConfig, (Result<Unit>) -> Unit) -> Unit,
  onSaveUserAdControl: (UserAdControlConfig, (Result<Unit>) -> Unit) -> Unit,
  onSaveCacheControl: (CacheControlConfig, (Result<Unit>) -> Unit) -> Unit,
  onSavePromotedVideos: (List<PromotedVideoItem>, (Result<Unit>) -> Unit) -> Unit,
  onSaveMetaTagControl: (MetaTagControlConfig, (Result<Unit>) -> Unit) -> Unit,
  onSaveCoinBoostControl: (CoinBoostControlConfig, (Result<Unit>) -> Unit) -> Unit,
  onSaveRewardClaimControl: (com.example.admin.data.RewardClaimControlConfig, (Result<Unit>) -> Unit) -> Unit,
  onSaveSecretReward: (com.example.admin.data.AdminSecretRewardEntry, (Result<Unit>) -> Unit) -> Unit,
  onDeleteSecretReward: (String, (Result<Unit>) -> Unit) -> Unit,
  onRefreshViewerList: ((Result<List<com.example.admin.data.AdminViewerVideoItem>>) -> Unit) -> Unit,
  onSaveRewardSchedule: (com.example.admin.data.RewardGroupSchedule, (Result<Unit>) -> Unit) -> Unit,
  onClearRewardSchedule: (String, (Result<Unit>) -> Unit) -> Unit,
  onSavePromoterSchedule: (com.example.admin.data.AdminPromoterSchedule, (Result<Unit>) -> Unit) -> Unit,
  onClearPromoterSchedule: ((Result<Unit>) -> Unit) -> Unit,
  onSaveDirectLinks: (List<DirectLinkAdItem>, (Result<Unit>) -> Unit) -> Unit,
  onRefreshReports: () -> Unit,
  onApplyModeration: (AdminModerationTarget, (Result<String>) -> Unit) -> Unit,
  onRestoreModeration: (String, String, (Result<Unit>) -> Unit) -> Unit,
  onSignInAdmin: suspend (Activity, CredentialManager) -> Result<String>,
  onSignOutAdmin: suspend (CredentialManager) -> Unit,
  onSaveUniversalMetaTags: suspend (List<String>) -> Result<List<String>>,
) {
  val bgColor = if (isDarkMode) Color(0xFF0E1117) else Color(0xFFFFFFFF)
  val cardColor = if (isDarkMode) Color(0xFF181C24) else Color(0xFFF0F2F5)
  val innerSurface = if (isDarkMode) Color(0xFF0E1117) else Color(0xFFFFFFFF)
  val textColor = if (isDarkMode) Color(0xFFF0F2F5) else Color(0xFF050505)
  val mutedColor = if (isDarkMode) Color(0xFF9EA6B2) else Color(0xFF65676B)
  val dividerColor = if (isDarkMode) Color(0xFF2B313C) else Color(0xFFCED0D4)
  val primaryTint = if (isDarkMode) AdminPrimaryLightDark else AdminPrimaryLightLight

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val lazyListState = rememberLazyListState()
  var isGroupChatExpanded by remember { mutableStateOf(false) }
  var isSecretRewardExpanded by remember { mutableStateOf(false) }
  var secretRewardPrefillLink by remember { mutableStateOf("") }
  var secretRewardPrefillTrigger by remember { mutableStateOf(0) }
  var selectedRewardTargetTab by remember { mutableStateOf(com.example.admin.ui.RewardTargetTab.A) }
  var expandedSlotId by remember { mutableStateOf<String?>(null) }
  var previewVisibleSlotId by remember { mutableStateOf<String?>(null) }
  val activeCount = slots.count { it.enabled }

  Scaffold(
    containerColor = bgColor,
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.navigationBarsPadding(),
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .background(bgColor)
          .statusBarsPadding()
          .padding(bottom = innerPadding.calculateBottomPadding()),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier =
          Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = primaryTint,
            modifier = Modifier.size(40.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = AdminPrimary,
                modifier = Modifier.size(21.dp),
              )
            }
          }
          Column {
            Text(
              text = stringResource(R.string.admin_header_title),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            Text(
              text = stringResource(R.string.admin_header_subtitle),
              style = MaterialTheme.typography.labelSmall,
              color = mutedColor,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = primaryTint,
          ) {
            Text(
              text = "$activeCount/${slots.size} Active",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = AdminPrimary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
          IconButton(
            onClick = onToggleDarkMode,
            modifier =
              Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(cardColor)
                .testTag("admin_toggle_theme_button"),
          ) {
            Icon(
              imageVector = if (isDarkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
              contentDescription = "Toggle theme",
              tint = textColor,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      HorizontalDivider(thickness = 1.dp, color = dividerColor)

      LazyColumn(
        state = lazyListState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("admin_ad_slot_card_list"),
      ) {
        item(key = "ad_slot_card_header") {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = primaryTint.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, AdminPrimary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth().testTag("ad_slot_card_banner"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = stringResource(R.string.ad_slot_card_section),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = AdminPrimary,
                  )
                  Text(
                    text = "Live • No Cache • configVersion v${configMeta.configVersion}",
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedColor,
                  )
                }

                val (badgeBg, badgeFg, badgeText) =
                  when (syncStatus) {
                    AdminSyncStatus.Connecting ->
                      Triple(Color(0xFFFFF4E5), Color(0xFFB45309), "Connecting…")
                    is AdminSyncStatus.Connected ->
                      Triple(Color(0xFFE8F8EE), Color(0xFF15803D), "Firebase: ${syncStatus.projectId}")
                    is AdminSyncStatus.Error ->
                      Triple(
                        Color(0xFFFEE2E2),
                        Color(0xFFB91C1C),
                        if (syncStatus.isPermissionDenied) "Rules Blocked • Retry" else "Sync Error • Retry",
                      )
                  }

                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = badgeBg,
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(999.dp))
                      .clickable {
                        onRetrySync()
                        scope.launch {
                          snackbarHostState.showSnackbar("Reconnecting to Firebase…")
                        }
                      }
                      .testTag("admin_firebase_sync_badge"),
                ) {
                  Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  )
                }
              }

              if (syncStatus is AdminSyncStatus.Error && syncStatus.isPermissionDenied) {
                Text(
                  text = "Firebase Realtime Database rules blocked access. Allow clipnest/ read & write in Firebase Console.",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFFB91C1C),
                )
              }
            }
          }
        }

        items(slots, key = { it.id }) { slot ->
          val placement = slot.placement
          val isExpanded = expandedSlotId == slot.id
          val isPreviewVisible = previewVisibleSlotId == slot.id
          var draftTitle by remember(slot.id, slot.title) { mutableStateOf(slot.title) }
          var draftAdType by remember(slot.id, slot.adType) { mutableStateOf(slot.adType) }
          var draftAdmobUnitId by remember(slot.id, slot.admobNativeUnitId) {
            mutableStateOf(slot.admobNativeUnitId)
          }
          var draftUrl by remember(slot.id, slot.adUrl) { mutableStateOf(slot.adUrl) }
          var draftHtml by remember(slot.id, slot.adHtml) { mutableStateOf(slot.adHtml) }

          Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardColor,
            border = BorderStroke(1.dp, dividerColor),
            modifier = Modifier.fillMaxWidth().testTag("ad_slot_card_${placement.slotId}"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(15.dp),
              verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = slot.title.ifBlank { placement.displayName },
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                      color = textColor,
                    )
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = primaryTint,
                    ) {
                      Text(
                        text = slot.slotCode,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = AdminPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                      )
                    }
                  }
                  Text(
                    text = "${placement.cadenceLabel} • ${slot.adType.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor,
                  )
                  Text(
                    text = "Size: ${placement.recommendedSize}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AdminPrimary.copy(alpha = 0.85f),
                  )
                }

                Switch(
                  checked = slot.enabled,
                  onCheckedChange = { enabled ->
                    onSaveSlot(slot.copy(enabled = enabled)) { result ->
                      scope.launch {
                        snackbarHostState.showSnackbar(
                          if (result.isSuccess) {
                            "${placement.displayName} ${if (enabled) "enabled" else "paused"} & synced"
                          } else {
                            "Saved locally (Firebase sync error)"
                          }
                        )
                      }
                    }
                  },
                  colors =
                    SwitchDefaults.colors(
                      checkedThumbColor = Color.White,
                      checkedTrackColor = AdminPrimary,
                    ),
                  modifier = Modifier.testTag("ad_slot_switch_${placement.slotId}"),
                )
              }

              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(innerSurface)
                    .clickable { expandedSlotId = if (isExpanded) null else slot.id }
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .testTag("ad_slot_configure_${placement.slotId}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text =
                    when {
                      slot.adType == AdminAdType.ADMOB_NATIVE && slot.admobNativeUnitId.isNotBlank() ->
                        "Google AdMob Native configured"
                      slot.adType == AdminAdType.ADMOB_NATIVE ->
                        "Configure Google AdMob Native Unit ID"
                      slot.adUrl.isNotBlank() -> "Live WebView / Adsterra URL configured"
                      slot.adHtml.isNotBlank() -> "Custom HTML/JS ad code configured"
                      else -> "Configure Ad Type, URL or HTML code"
                    },
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = AdminPrimary,
                )
                Icon(
                  imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                  contentDescription = null,
                  tint = AdminPrimary,
                )
              }

              AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  val fieldColors =
                    OutlinedTextFieldDefaults.colors(
                      focusedContainerColor = innerSurface,
                      unfocusedContainerColor = innerSurface,
                      focusedBorderColor = AdminPrimary,
                      unfocusedBorderColor = dividerColor,
                    )

                  Text(
                    text = "Ad Provider Mode",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = textColor,
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    AdminAdType.entries.forEach { typeOption ->
                      val selected = draftAdType == typeOption
                      Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) AdminPrimary else innerSurface,
                        border = BorderStroke(1.dp, if (selected) AdminPrimary else dividerColor),
                        modifier =
                          Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { draftAdType = typeOption }
                            .testTag("admin_slot_type_${placement.name}_${typeOption.name}"),
                      ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                          Text(
                            text = typeOption.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) Color.White else textColor,
                            maxLines = 1,
                          )
                        }
                      }
                    }
                  }

                  OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    label = { Text("Slot Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                  )

                  if (draftAdType == AdminAdType.ADMOB_NATIVE) {
                    OutlinedTextField(
                      value = draftAdmobUnitId,
                      onValueChange = { draftAdmobUnitId = it },
                      label = { Text("AdMob Native Ad Unit ID") },
                      placeholder = { Text("ca-app-pub-3940256099942544/2247696110") },
                      singleLine = true,
                      shape = RoundedCornerShape(12.dp),
                      colors = fieldColors,
                      modifier =
                        Modifier
                          .fillMaxWidth()
                          .testTag("admin_slot_admob_unit_${placement.slotId}"),
                    )
                    Text(
                      text = "User App will hide WebView/Adsterra and render this AdMob Native Ad unit.",
                      style = MaterialTheme.typography.labelSmall,
                      color = mutedColor,
                    )
                  } else {
                    OutlinedTextField(
                      value = draftUrl,
                      onValueChange = { draftUrl = it },
                      label = { Text("Ad WebView / Adsterra URL (optional)") },
                      placeholder = { Text("https://ads.example.com/slot") },
                      singleLine = true,
                      shape = RoundedCornerShape(12.dp),
                      colors = fieldColors,
                      modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                      value = draftHtml,
                      onValueChange = { draftHtml = it },
                      label = { Text("Ad HTML / JS Tag (if URL is empty)") },
                      placeholder = { Text("<div>...</div> or <script>...</script>") },
                      minLines = 3,
                      maxLines = 6,
                      shape = RoundedCornerShape(12.dp),
                      colors = fieldColors,
                      modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedButton(
                      onClick = {
                        previewVisibleSlotId = if (isPreviewVisible) null else slot.id
                      },
                      shape = RoundedCornerShape(10.dp),
                      border = BorderStroke(1.dp, dividerColor),
                      modifier =
                        Modifier
                          .fillMaxWidth()
                          .height(48.dp)
                          .testTag("ad_slot_preview_${placement.slotId}"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = AdminPrimary,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(
                        text = if (isPreviewVisible) "Hide WebView Preview" else "Preview Ad Slot",
                        color = AdminPrimary,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }

                    if (isPreviewVisible) {
                      Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = innerSurface,
                        border = BorderStroke(1.dp, dividerColor),
                        modifier = Modifier.fillMaxWidth(),
                      ) {
                        AdminAdSlotPreviewWebView(
                          config =
                            slot.copy(
                              title = draftTitle.trim().ifBlank { placement.displayName },
                              adType = draftAdType,
                              admobNativeUnitId = draftAdmobUnitId.trim(),
                              adUrl = draftUrl.trim(),
                              adHtml = draftHtml.trim(),
                            ),
                          slotHeight = 148.dp,
                        )
                      }
                    }
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    OutlinedButton(
                      onClick = {
                        draftTitle = placement.displayName
                        draftAdType = AdminAdType.WEBVIEW_ADSTERRA
                        draftAdmobUnitId = ""
                        draftUrl = ""
                        draftHtml = ""
                        onSaveSlot(
                          slot.copy(
                            title = placement.displayName,
                            adType = AdminAdType.WEBVIEW_ADSTERRA,
                            admobNativeUnitId = "",
                            adUrl = "",
                            adHtml = "",
                          )
                        ) { result ->
                          scope.launch {
                            snackbarHostState.showSnackbar(
                              if (result.isSuccess) {
                                "${placement.displayName} reset & synced"
                              } else {
                                "${placement.displayName} reset locally (Firebase sync error)"
                              }
                            )
                          }
                        }
                      },
                      shape = RoundedCornerShape(10.dp),
                      border = BorderStroke(1.dp, dividerColor),
                      modifier =
                        Modifier
                          .weight(1f)
                          .height(48.dp)
                          .testTag("ad_slot_reset_${placement.slotId}"),
                    ) {
                      Text("Reset", color = mutedColor)
                    }

                    Button(
                      onClick = {
                        onSaveSlot(
                          slot.copy(
                            title = draftTitle.trim().ifBlank { placement.displayName },
                            adType = draftAdType,
                            admobNativeUnitId = draftAdmobUnitId.trim(),
                            adUrl = draftUrl.trim(),
                            adHtml = draftHtml.trim(),
                          )
                        ) { result ->
                          scope.launch {
                            snackbarHostState.showSnackbar(
                              if (result.isSuccess) {
                                "${placement.displayName} saved & synced to User App"
                              } else {
                                "Saved locally (Firebase sync error)"
                              }
                            )
                          }
                        }
                        expandedSlotId = null
                      },
                      shape = RoundedCornerShape(10.dp),
                      colors = ButtonDefaults.buttonColors(containerColor = AdminPrimary),
                      modifier =
                        Modifier
                          .weight(1f)
                          .height(48.dp)
                          .testTag("ad_slot_save_${placement.slotId}"),
                    ) {
                      Text("Save Slot", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }
          }
        }

        item(key = "dynamic_server_card_section") {
          DynamicServerCard(
            savedServers = dynamicServers,
            isDarkMode = isDarkMode,
            onSaveServers = onSaveDynamicServers,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_ad_script_card_section") {
          AdScriptCard(
            savedScripts = adminAdScripts,
            isDarkMode = isDarkMode,
            onSaveScripts = onSaveAdScripts,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_video_control_card_section") {
          VideoControlCard(
            savedConfig = videoControl,
            isDarkMode = isDarkMode,
            onSaveConfig = onSaveVideoControl,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_video_promote_card_section") {
          VideoPromoteCard(
            savedItems = promotedVideos,
            isDarkMode = isDarkMode,
            onSavePromotedVideos = onSavePromotedVideos,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_coin_boost_card_section") {
          CoinBoostControlCard(
            savedConfig = coinBoostControl,
            isDarkMode = isDarkMode,
            onSaveConfig = onSaveCoinBoostControl,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_group_chat_card_section") {
          com.example.admin.ui.GroupChatScheduleCard(
            schedules = rewardSchedules,
            groupActivityUsers = groupActivityUsers,
            promoters = promoters,
            promoterSchedule = promoterSchedule,
            isDarkMode = isDarkMode,
            isExpandedOverride = isGroupChatExpanded,
            onExpandedChange = { isGroupChatExpanded = it },
            selectedTabOverride = selectedRewardTargetTab,
            onSelectedTabChange = { selectedRewardTargetTab = it },
            onSaveSchedule = onSaveRewardSchedule,
            onClearSchedule = onClearRewardSchedule,
            onSavePromoterSchedule = onSavePromoterSchedule,
            onClearPromoterSchedule = onClearPromoterSchedule,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_reward_claim_control_card_section") {
          com.example.admin.ui.RewardClaimControlCard(
            savedConfig = rewardClaimControl,
            isDarkMode = isDarkMode,
            onSaveConfig = onSaveRewardClaimControl,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_viewer_list_card_section") {
          com.example.admin.ui.ViewerListCard(
            videos = viewerListVideos,
            isLoading = viewerListLoading,
            isDarkMode = isDarkMode,
            onRefresh = {
              onRefreshViewerList { res ->
                res.fold(
                  onSuccess = { list ->
                    scope.launch {
                      snackbarHostState.showSnackbar("Viewer List updated (${list.size} videos)")
                    }
                  },
                  onFailure = { err ->
                    scope.launch {
                      snackbarHostState.showSnackbar("Failed loading Viewer List: ${err.localizedMessage ?: "Unknown error"}")
                    }
                  },
                )
              }
            },
            onSendSecretReward = { item ->
              val link = item.bestLink()
              secretRewardPrefillLink = link
              secretRewardPrefillTrigger += 1
              isSecretRewardExpanded = true
              scope.launch {
                lazyListState.animateScrollToItem(9 + slots.size)
                snackbarHostState.showSnackbar(
                  if (link.isNotBlank()) "Video link loaded into Secret Reward."
                  else "Opened Secret Reward for ${item.bestUploaderId().ifBlank { "uploader" }}."
                )
              }
            },
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_secret_reward_card_section") {
          com.example.admin.ui.SecretRewardCard(
            secretRewards = secretRewards,
            viewerListVideos = viewerListVideos,
            groupActivityUsers = groupActivityUsers,
            promoters = promoters,
            isDarkMode = isDarkMode,
            isExpandedOverride = isSecretRewardExpanded,
            onExpandedChange = { isSecretRewardExpanded = it },
            prefillVideoLink = secretRewardPrefillLink,
            prefillTrigger = secretRewardPrefillTrigger,
            onSaveSecretReward = onSaveSecretReward,
            onDeleteSecretReward = onDeleteSecretReward,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_promoter_list_card_section") {
          com.example.admin.ui.PromoterListCard(
            promoters = promoters,
            schedule = promoterSchedule,
            isDarkMode = isDarkMode,
            onOpenScheduleTab = {
              selectedRewardTargetTab = com.example.admin.ui.RewardTargetTab.PROMOTER
              isGroupChatExpanded = true
              scope.launch {
                lazyListState.animateScrollToItem(6 + slots.size)
              }
            },
          )
        }

        item(key = "admin_direct_link_card_section") {
          DirectLinkCard(
            savedLinks = directLinks,
            isDarkMode = isDarkMode,
            onSaveLinks = onSaveDirectLinks,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_cache_control_card_section") {
          CacheControlCard(
            savedConfig = cacheControl,
            isDarkMode = isDarkMode,
            onSaveConfig = onSaveCacheControl,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_user_ad_control_card_section") {
          UserAdControlCard(
            savedConfig = userAdControl,
            isDarkMode = isDarkMode,
            onSaveConfig = onSaveUserAdControl,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_report_delete_id_card_section") {
          VideoReportDeleteIdCard(
            reportedVideos = reportedVideos,
            moderationState = moderationState,
            isDarkMode = isDarkMode,
            onRefreshReports = onRefreshReports,
            onApplyModeration = onApplyModeration,
            onRestoreEntry = onRestoreModeration,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_meta_tag_control_card_section") {
          MetaTagControlCard(
            savedConfig = metaTagControl,
            isDarkMode = isDarkMode,
            onSaveConfig = onSaveMetaTagControl,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }

        item(key = "admin_meta_verify_card_section") {
          MetaVerifyCard(
            savedTags = universalMetaTags,
            authState = adminAuthState,
            allowedAdminEmail = allowedAdminEmail,
            publicHostingUrl = publicHostingUrl,
            isSyncing = metaVerifySyncing,
            firestoreStatusMessage = metaVerifyStatusMessage,
            isDarkMode = isDarkMode,
            onSignInAdmin = onSignInAdmin,
            onSignOutAdmin = onSignOutAdmin,
            onSaveTags = onSaveUniversalMetaTags,
            onShowMessage = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
          )
        }
      }
    }
  }
}
