package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppSettings
import com.example.data.MetaTagControlConfig
import com.example.data.MetaTagValidator
import com.example.ui.components.RewardClaimDetailScreen
import com.example.ui.components.RewardClaimSettingsCard
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestBadge
import com.example.ui.theme.ClipNestDivider
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestPrimaryLight
import com.example.ui.theme.ClipNestSecondary
import com.example.ui.theme.ClipNestText

@Composable
fun SettingsScreen(
  settings: AppSettings,
  publicUsername: String,
  personalChannelUrl: String,
  savedMonetagMeta: String,
  savedAdsterraMeta: String,
  metaTagControl: MetaTagControlConfig = MetaTagControlConfig(),
  todayMetaSavesUsed: Int = 0,
  followerCount: Long = 0L,
  minFollowersToJoin: Long = com.example.data.RewardClaimControlConfig.DEFAULT_MIN_FOLLOWERS_TO_JOIN,
  userId: String = "",
  assignedRewardSchedule: com.example.data.RewardGroupSchedule? = null,
  rewardGroupJoinedAtMs: Long = 0L,
  initialOpenRewardClaim: Boolean = false,
  profileOnboarding: com.example.data.ProfileOnboardingData? = null,
  onCopyPromoCode: (String) -> Unit = {},
  onClose: () -> Unit,
  onToggleDarkMode: (Boolean) -> Unit,
  onToggleAutoPlay: (Boolean) -> Unit,
  onToggleDataSaver: (Boolean) -> Unit,
  onToggleNotifications: (Boolean) -> Unit,
  onCopyPersonalUrl: () -> Unit,
  onSaveMetaVerification: (monetagMeta: String, adsterraMeta: String, onDone: () -> Unit, onError: (String) -> Unit) -> Unit,
  onDeleteMetaVerification: (onDone: () -> Unit, onError: (String) -> Unit) -> Unit,
  onClearSessionViews: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showRewardClaimDetail by remember(initialOpenRewardClaim) { mutableStateOf(initialOpenRewardClaim) }
  BackHandler(enabled = !showRewardClaimDetail, onBack = onClose)

  if (showRewardClaimDetail) {
    RewardClaimDetailScreen(
      followerCount = followerCount,
      minFollowersToJoin = minFollowersToJoin,
      userId = userId,
      assignedSchedule = assignedRewardSchedule,
      joinedAtMs = rewardGroupJoinedAtMs,
      onClose = {
        showRewardClaimDetail = false
        if (initialOpenRewardClaim) onClose()
      },
      modifier = modifier,
    )
    return
  }

  var draftMonetagMeta by remember(savedMonetagMeta) { mutableStateOf(savedMonetagMeta) }
  var draftAdsterraMeta by remember(savedAdsterraMeta) { mutableStateOf(savedAdsterraMeta) }
  var metaErrorText by remember(savedMonetagMeta, savedAdsterraMeta) { mutableStateOf<String?>(null) }
  var isSavingMeta by remember { mutableStateOf(false) }

  val hasSavedVerification = savedMonetagMeta.isNotBlank() || savedAdsterraMeta.isNotBlank()
  val anyMetaBoxEnabled = metaTagControl.areAnyBoxesEnabled()
  val canSaveMetaToday = metaTagControl.canSaveToday(todayMetaSavesUsed)
  val metaQuotaExhausted = metaTagControl.dailySaveLimitEnabled && !canSaveMetaToday
  val hasEnabledInput =
    (metaTagControl.monetagBoxEnabled && draftMonetagMeta.isNotBlank()) ||
      (metaTagControl.adsterraBoxEnabled && draftAdsterraMeta.isNotBlank())

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(ClipNestBackground)
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("settings_screen"),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier =
        Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth()
          .height(58.dp)
          .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      IconButton(
        onClick = onClose,
        modifier = Modifier.size(48.dp).testTag("settings_back_btn"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
          tint = ClipNestText,
        )
      }
      Text(
        text = stringResource(R.string.settings_title),
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
        color = ClipNestText,
      )
    }

    HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)

    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().testTag("settings_list"),
    ) {
      item(key = "settings_reward_claim") {
        RewardClaimSettingsCard(
          followerCount = followerCount,
          minFollowersToJoin = minFollowersToJoin,
          assignedSchedule = assignedRewardSchedule,
          joinedAtMs = rewardGroupJoinedAtMs,
          onOpenAssignedGroup = { showRewardClaimDetail = true },
        )
      }
      if (profileOnboarding != null && profileOnboarding.locked && profileOnboarding.myPromoCode.isNotBlank()) {
        item(key = "settings_promo_code") {
          com.example.ui.components.PromoCodeSettingsCard(
            onboarding = profileOnboarding,
            onCopyPromoCode = onCopyPromoCode,
          )
        }
      }
      item(key = "settings_general") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Appearance & Playback",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ClipNestPrimary,
          )
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = ClipNestSecondary,
            border = BorderStroke(1.dp, ClipNestDivider),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              SettingsSwitchRow(
                icon = Icons.Rounded.DarkMode,
                title = "Dark Mode",
                subtitle = "Switch ClipNest between light and dark theme",
                checked = settings.isDarkMode,
                onCheckedChange = onToggleDarkMode,
                testTag = "setting_dark_mode_switch",
              )
              HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)
              SettingsSwitchRow(
                icon = Icons.Rounded.PlayCircleOutline,
                title = "Autoplay on Video Open",
                subtitle = "Automatically load & play video when Watch screen opens",
                checked = settings.autoPlayOnWatch,
                onCheckedChange = onToggleAutoPlay,
                testTag = "setting_autoplay_switch",
              )
              HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)
              SettingsSwitchRow(
                icon = Icons.Rounded.DataSaverOn,
                title = "Data Saver Mode",
                subtitle = "Reduce background preloading on mobile connections",
                checked = settings.dataSaverMode,
                onCheckedChange = onToggleDataSaver,
                testTag = "setting_data_saver_switch",
              )
              HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)
              SettingsSwitchRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "Activity Alerts",
                subtitle = "Show badge & updates for comments, likes, and mentions",
                checked = settings.notificationsEnabled,
                onCheckedChange = onToggleNotifications,
                testTag = "setting_notifications_switch",
              )
            }
          }
        }
      }

      // Per-User Isolated Monetag & Adsterra Verification ("Meta Verify")
      item(key = "settings_your_id_monetization") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = stringResource(R.string.meta_verify_title),
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = ClipNestPrimary,
            )
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = ClipNestPrimaryLight,
            ) {
              Text(
                text = if (hasSavedVerification) "Active" else "Monetag & Adsterra",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = ClipNestPrimary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(18.dp),
            color = ClipNestSecondary,
            border = BorderStroke(1.2.dp, ClipNestPrimary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("your_id_monetization_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = ClipNestPrimary,
                  modifier = Modifier.size(40.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Rounded.VerifiedUser,
                      contentDescription = null,
                      tint = Color.White,
                      modifier = Modifier.size(21.dp),
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = stringResource(R.string.meta_verify_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = ClipNestText,
                  )
                  Text(
                    text = "Unique channel URL & isolated <meta> verification",
                    style = MaterialTheme.typography.labelSmall,
                    color = ClipNestMuted,
                  )
                }
              }

              // Unique personal channel link card with Copy button
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = ClipNestBackground,
                border = BorderStroke(1.dp, ClipNestDivider),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = ClipNestPrimary,
                        modifier = Modifier.size(16.dp),
                      )
                      Text(
                        text = "Your Personal Link (@$publicUsername)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = ClipNestText,
                      )
                    }
                  }

                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(
                      text = personalChannelUrl,
                      style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                      color = ClipNestPrimary,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f).testTag("personal_channel_url_text"),
                    )
                    OutlinedButton(
                      onClick = onCopyPersonalUrl,
                      shape = RoundedCornerShape(10.dp),
                      border = BorderStroke(1.dp, ClipNestPrimary.copy(alpha = 0.5f)),
                      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                      modifier = Modifier.height(48.dp).testTag("copy_personal_channel_url_btn"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy Personal Link",
                        tint = ClipNestPrimary,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.size(6.dp))
                      Text("Copy Link", color = ClipNestPrimary, fontWeight = FontWeight.Bold)
                    }
                  }

                  Text(
                    text = "Submit this URL in Monetag / Adsterra. Only your own <meta> tags load at /u/$publicUsername.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ClipNestMuted,
                  )
                }
              }

              if (metaTagControl.dailySaveLimitEnabled) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color =
                    if (metaQuotaExhausted) ClipNestBadge.copy(alpha = 0.12f)
                    else ClipNestPrimaryLight,
                  border =
                    BorderStroke(
                      1.dp,
                      if (metaQuotaExhausted) ClipNestBadge.copy(alpha = 0.45f)
                      else ClipNestPrimary.copy(alpha = 0.35f),
                    ),
                  modifier = Modifier.fillMaxWidth().testTag("meta_save_quota_banner"),
                ) {
                  val remaining = metaTagControl.remainingSavesToday(todayMetaSavesUsed) ?: 0
                  Text(
                    text =
                      if (metaQuotaExhausted) {
                        "আজকের মেটা ট্যাগ সেভ সীমা শেষ ($todayMetaSavesUsed / ${metaTagControl.dailySaveLimit}বার)। আগামীকাল আবার চেষ্টা করুন।"
                      } else {
                        "আজকের মেটা ট্যাগ সেভ: $todayMetaSavesUsed / ${metaTagControl.dailySaveLimit}বার (বাকি ${remaining}বার)"
                      },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (metaQuotaExhausted) ClipNestBadge else ClipNestPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  )
                }
              }

              if (!anyMetaBoxEnabled) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = ClipNestBackground,
                  border = BorderStroke(1.dp, ClipNestDivider),
                  modifier = Modifier.fillMaxWidth().testTag("meta_boxes_disabled_notice"),
                ) {
                  Text(
                    text = "অ্যাডমিন প্যানেল থেকে মেটা ট্যাগ বক্সগুলো বর্তমানে বন্ধ রাখা হয়েছে।",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ClipNestMuted,
                    modifier = Modifier.padding(14.dp),
                  )
                }
              } else {
                if (metaTagControl.monetagBoxEnabled) {
                  OutlinedTextField(
                    value = draftMonetagMeta,
                    onValueChange = {
                      draftMonetagMeta = it
                      metaErrorText = null
                    },
                    enabled = canSaveMetaToday && !isSavingMeta,
                    label = { Text("Monetag Meta Tag") },
                    placeholder = { Text("<meta name=\"monetag\" content=\"your_code\">") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors =
                      OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ClipNestBackground,
                        unfocusedContainerColor = ClipNestBackground,
                        focusedBorderColor = ClipNestPrimary,
                        unfocusedBorderColor = ClipNestDivider,
                      ),
                    modifier = Modifier.fillMaxWidth().testTag("monetag_meta_input"),
                  )
                }

                if (metaTagControl.adsterraBoxEnabled) {
                  OutlinedTextField(
                    value = draftAdsterraMeta,
                    onValueChange = {
                      draftAdsterraMeta = it
                      metaErrorText = null
                    },
                    enabled = canSaveMetaToday && !isSavingMeta,
                    label = { Text("Adsterra Meta Tag") },
                    placeholder = { Text("<meta name=\"adsterra-site-verification\" content=\"your_code\">") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors =
                      OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ClipNestBackground,
                        unfocusedContainerColor = ClipNestBackground,
                        focusedBorderColor = ClipNestPrimary,
                        unfocusedBorderColor = ClipNestDivider,
                      ),
                    modifier = Modifier.fillMaxWidth().testTag("adsterra_meta_input"),
                  )
                }

                if (!metaTagControl.monetagBoxEnabled || !metaTagControl.adsterraBoxEnabled) {
                  val disabledBoxName =
                    if (!metaTagControl.monetagBoxEnabled) "Monetag" else "Adsterra"
                  Text(
                    text = "$disabledBoxName মেটা ট্যাগ বক্সটি অ্যাডমিন প্যানেল থেকে বন্ধ রাখা হয়েছে।",
                    style = MaterialTheme.typography.labelSmall,
                    color = ClipNestMuted,
                  )
                }
              }

              metaErrorText?.let { errorMsg ->
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = ClipNestBadge.copy(alpha = 0.1f),
                  border = BorderStroke(1.dp, ClipNestBadge.copy(alpha = 0.4f)),
                  modifier = Modifier.fillMaxWidth().testTag("meta_verify_error"),
                ) {
                  Text(
                    text = errorMsg,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ClipNestBadge,
                    modifier = Modifier.padding(10.dp),
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedButton(
                  onClick = {
                    if (isSavingMeta) return@OutlinedButton
                    isSavingMeta = true
                    metaErrorText = null
                    onDeleteMetaVerification(
                      {
                        draftMonetagMeta = ""
                        draftAdsterraMeta = ""
                        isSavingMeta = false
                      },
                      { err ->
                        metaErrorText = err
                        isSavingMeta = false
                      },
                    )
                  },
                  enabled = !isSavingMeta && (hasSavedVerification || draftMonetagMeta.isNotBlank() || draftAdsterraMeta.isNotBlank()),
                  shape = RoundedCornerShape(10.dp),
                  border = BorderStroke(1.dp, ClipNestBadge.copy(alpha = 0.45f)),
                  modifier = Modifier.weight(1f).height(48.dp).testTag("delete_your_id_meta_tag_btn"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = ClipNestBadge,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.size(6.dp))
                  Text("Delete", color = ClipNestBadge, fontWeight = FontWeight.Bold)
                }

                Button(
                  onClick = {
                    if (isSavingMeta) return@Button
                    if (!anyMetaBoxEnabled) {
                      metaErrorText = "অ্যাডমিন প্যানেল থেকে মেটা ট্যাগ বক্সগুলো বর্তমানে বন্ধ রাখা হয়েছে।"
                      return@Button
                    }
                    if (!canSaveMetaToday) {
                      metaErrorText =
                        "আজকের মেটা ট্যাগ সেভ করার সীমা শেষ (${metaTagControl.dailySaveLimit}বার/দিন)। আগামীকাল আবার চেষ্টা করুন।"
                      return@Button
                    }
                    val monetagCheck =
                      if (metaTagControl.monetagBoxEnabled) {
                        MetaTagValidator.validateMetaTag(draftMonetagMeta, "Monetag")
                      } else {
                        Result.success(savedMonetagMeta)
                      }
                    val adsterraCheck =
                      if (metaTagControl.adsterraBoxEnabled) {
                        MetaTagValidator.validateMetaTag(draftAdsterraMeta, "Adsterra")
                      } else {
                        Result.success(savedAdsterraMeta)
                      }
                    val firstFailure = monetagCheck.exceptionOrNull() ?: adsterraCheck.exceptionOrNull()
                    if (firstFailure != null) {
                      metaErrorText = firstFailure.localizedMessage
                      return@Button
                    }
                    isSavingMeta = true
                    metaErrorText = null
                    onSaveMetaVerification(
                      monetagCheck.getOrDefault(""),
                      adsterraCheck.getOrDefault(""),
                      { isSavingMeta = false },
                      { err ->
                        metaErrorText = err
                        isSavingMeta = false
                      },
                    )
                  },
                  enabled = !isSavingMeta && anyMetaBoxEnabled && canSaveMetaToday && hasEnabledInput,
                  shape = RoundedCornerShape(10.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = ClipNestPrimary),
                  modifier = Modifier.weight(1f).height(48.dp).testTag("save_your_id_meta_tag_btn"),
                ) {
                  if (isSavingMeta) {
                    CircularProgressIndicator(
                      color = Color.White,
                      strokeWidth = 2.dp,
                      modifier = Modifier.size(18.dp),
                    )
                  } else {
                    Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }
      }

      item(key = "settings_storage_about") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Storage & App Info",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ClipNestPrimary,
          )
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = ClipNestSecondary,
            border = BorderStroke(1.dp, ClipNestDivider),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable(onClick = onClearSessionViews)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .testTag("setting_clear_session_views"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.CleaningServices,
                  contentDescription = null,
                  tint = ClipNestPrimary,
                  modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Reset Session View Cache",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ClipNestText,
                  )
                  Text(
                    text = "Clear local deduplicated view memory for this session",
                    style = MaterialTheme.typography.labelSmall,
                    color = ClipNestMuted,
                  )
                }
              }

              HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)

              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Info,
                  contentDescription = null,
                  tint = ClipNestMuted,
                  modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "ClipNest v1.0",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ClipNestText,
                  )
                  Text(
                    text = "Official YouTube IFrame Embed compliant player",
                    style = MaterialTheme.typography.labelSmall,
                    color = ClipNestMuted,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsSwitchRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable { onCheckedChange(!checked) }
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = ClipNestPrimary,
      modifier = Modifier.size(22.dp),
    )
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = ClipNestText,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = ClipNestMuted,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = Color.White,
          checkedTrackColor = ClipNestPrimary,
        ),
      modifier = Modifier.testTag(testTag),
    )
  }
}
