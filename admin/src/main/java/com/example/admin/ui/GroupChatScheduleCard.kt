package com.example.admin.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.admin.data.AdminGroupActivityUser
import com.example.admin.data.AdminPromoterEntry
import com.example.admin.data.AdminPromoterSchedule
import com.example.admin.data.AdminRewardGroupCode
import com.example.admin.data.RewardGroupSchedule
import com.example.admin.data.RewardScheduleTimeUtils
import com.example.admin.data.RewardSplitPlanner
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

private val GroupChatPrimary = Color(0xFF1877F2)
private val GroupChatAccent = Color(0xFF7C3AED)
private val GroupChatAccentLight = Color(0xFFEDE9FE)
private val GroupChatAccentDark = Color(0xFF2E1E4A)
private val GroupChatGreen = Color(0xFF059669)
private val GroupChatGreenLight = Color(0xFFD1FAE5)
private val GroupChatGreenDark = Color(0xFF0F2D24)
private val GroupChatAmber = Color(0xFFD97706)
private val GroupChatDanger = Color(0xFFDC2626)

enum class RewardTargetTab(
  val key: String,
  val displayLabel: String,
  val groupCode: AdminRewardGroupCode?,
  val subtitleHint: String,
) {
  A(
    key = AdminRewardGroupCode.A.code,
    displayLabel = AdminRewardGroupCode.A.displayLabel,
    groupCode = AdminRewardGroupCode.A,
    subtitleHint = "Followers: ${AdminRewardGroupCode.A.followerRangeHint}",
  ),
  B(
    key = AdminRewardGroupCode.B.code,
    displayLabel = AdminRewardGroupCode.B.displayLabel,
    groupCode = AdminRewardGroupCode.B,
    subtitleHint = "Followers: ${AdminRewardGroupCode.B.followerRangeHint}",
  ),
  C(
    key = AdminRewardGroupCode.C.code,
    displayLabel = AdminRewardGroupCode.C.displayLabel,
    groupCode = AdminRewardGroupCode.C,
    subtitleHint = "Followers: ${AdminRewardGroupCode.C.followerRangeHint}",
  ),
  D(
    key = AdminRewardGroupCode.D.code,
    displayLabel = AdminRewardGroupCode.D.displayLabel,
    groupCode = AdminRewardGroupCode.D,
    subtitleHint = "Followers: ${AdminRewardGroupCode.D.followerRangeHint}",
  ),
  PROMOTER(
    key = "PROMOTER",
    displayLabel = "Promoter List",
    groupCode = null,
    subtitleHint = "Ranked by total referral sign-ups (4-char promo codes)",
  ),
}

@Composable
fun GroupChatScheduleCard(
  schedules: Map<String, RewardGroupSchedule>,
  groupActivityUsers: List<AdminGroupActivityUser> = emptyList(),
  promoters: List<AdminPromoterEntry> = emptyList(),
  promoterSchedule: AdminPromoterSchedule = AdminPromoterSchedule(),
  isDarkMode: Boolean,
  isExpandedOverride: Boolean? = null,
  onExpandedChange: ((Boolean) -> Unit)? = null,
  selectedTabOverride: RewardTargetTab? = null,
  onSelectedTabChange: ((RewardTargetTab) -> Unit)? = null,
  onSaveSchedule: (RewardGroupSchedule, (Result<Unit>) -> Unit) -> Unit,
  onClearSchedule: (String, (Result<Unit>) -> Unit) -> Unit,
  onSavePromoterSchedule: (AdminPromoterSchedule, (Result<Unit>) -> Unit) -> Unit = { _, _ -> },
  onClearPromoterSchedule: ((Result<Unit>) -> Unit) -> Unit = {},
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val cardColor = if (isDarkMode) Color(0xFF181C24) else Color(0xFFF0F2F5)
  val innerSurface = if (isDarkMode) Color(0xFF0E1117) else Color(0xFFFFFFFF)
  val textColor = if (isDarkMode) Color(0xFFF0F2F5) else Color(0xFF050505)
  val mutedColor = if (isDarkMode) Color(0xFF9EA6B2) else Color(0xFF65676B)
  val dividerColor = if (isDarkMode) Color(0xFF2B313C) else Color(0xFFCED0D4)
  val purpleTint = if (isDarkMode) GroupChatAccentDark else GroupChatAccentLight
  val emeraldTint = if (isDarkMode) GroupChatGreenDark else GroupChatGreenLight

  var localExpanded by remember { mutableStateOf(false) }
  var localSelectedTab by remember { mutableStateOf(RewardTargetTab.A) }
  val isExpanded = isExpandedOverride ?: localExpanded
  val selectedTab = selectedTabOverride ?: localSelectedTab

  fun setExpanded(next: Boolean) {
    if (onExpandedChange != null) onExpandedChange(next) else localExpanded = next
  }

  fun setSelectedTab(next: RewardTargetTab) {
    if (onSelectedTabChange != null) onSelectedTabChange(next) else localSelectedTab = next
  }

  var isSaving by remember { mutableStateOf(false) }
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

  LaunchedEffect(isExpanded) {
    if (!isExpanded) return@LaunchedEffect
    while (true) {
      nowMs = System.currentTimeMillis()
      delay(1_000L)
    }
  }

  val isPromoterTab = selectedTab == RewardTargetTab.PROMOTER
  val tabAccent = if (isPromoterTab) GroupChatGreen else GroupChatAccent
  val tabTint = if (isPromoterTab) emeraldTint else purpleTint
  val tabTintText =
    if (isDarkMode) {
      if (isPromoterTab) Color(0xFF6EE7B7) else Color(0xFFD8B4FE)
    } else {
      tabAccent
    }

  val savedGroupSchedule = if (!isPromoterTab) schedules[selectedTab.key] else null
  val savedUpdatedAt =
    if (isPromoterTab) promoterSchedule.updatedAt else (savedGroupSchedule?.updatedAt ?: 0L)
  val hasSavedSchedule =
    if (isPromoterTab) promoterSchedule.updatedAt > 0L else savedGroupSchedule != null

  var enabled by remember(selectedTab, savedUpdatedAt) {
    mutableStateOf(
      if (isPromoterTab) {
        if (promoterSchedule.updatedAt > 0L) promoterSchedule.enabled else true
      } else {
        savedGroupSchedule?.enabled ?: true
      },
    )
  }
  var dateText by remember(selectedTab, savedUpdatedAt) {
    val saved = if (isPromoterTab) promoterSchedule.dateText else savedGroupSchedule?.dateText.orEmpty()
    mutableStateOf(saved.ifBlank { RewardScheduleTimeUtils.todayDateText() })
  }
  var timeText by remember(selectedTab, savedUpdatedAt) {
    val saved = if (isPromoterTab) promoterSchedule.timeText else savedGroupSchedule?.timeText.orEmpty()
    mutableStateOf(saved.ifBlank { RewardScheduleTimeUtils.defaultTimeText() })
  }
  var englishNote by remember(selectedTab, savedUpdatedAt) {
    mutableStateOf(
      if (isPromoterTab) promoterSchedule.englishNote else savedGroupSchedule?.englishNote.orEmpty(),
    )
  }
  var banglaNote by remember(selectedTab, savedUpdatedAt) {
    mutableStateOf(
      if (isPromoterTab) promoterSchedule.banglaNote else savedGroupSchedule?.banglaNote.orEmpty(),
    )
  }
  var splitInputText by remember(selectedTab, savedUpdatedAt) {
    val sc = if (isPromoterTab) promoterSchedule.splitCount else (savedGroupSchedule?.splitCount ?: 0)
    mutableStateOf(if (sc >= 2) sc.toString() else "")
  }
  var appliedSplitCount by remember(selectedTab, savedUpdatedAt) {
    mutableStateOf(
      if (isPromoterTab) promoterSchedule.splitCount else (savedGroupSchedule?.splitCount ?: 0),
    )
  }
  val rewardBuckets = remember(selectedTab, savedUpdatedAt) {
    mutableStateListOf<String>().apply {
      if (isPromoterTab) {
        addAll(promoterSchedule.rewardBuckets)
      } else {
        val initial = savedGroupSchedule?.rewardBuckets.orEmpty()
        if (initial.isNotEmpty()) {
          addAll(initial)
        } else {
          val legacy = savedGroupSchedule?.rewardLinkOrCode.orEmpty()
          if (legacy.isNotBlank()) add(legacy)
        }
      }
    }
  }

  val rankedGroupUsers =
    remember(groupActivityUsers, selectedTab) {
      if (isPromoterTab) {
        emptyList()
      } else {
        groupActivityUsers
          .filter { it.groupCode.equals(selectedTab.key, ignoreCase = true) }
          .sortedWith(
            compareByDescending<AdminGroupActivityUser> { it.activityScore }
              .thenByDescending { it.updatedAtMs },
          )
      }
    }
  val rankedPromoters =
    remember(promoters) {
      promoters.sortedWith(
        compareByDescending<AdminPromoterEntry> { it.effectiveReferralCount }
          .thenByDescending { it.updatedAtMs }
          .thenBy { it.promoCode },
      )
    }

  val dividedGroupPreview =
    remember(rankedGroupUsers, appliedSplitCount) {
      RewardSplitPlanner.divideRanked(rankedGroupUsers, appliedSplitCount)
    }
  val dividedPromoterPreview =
    remember(rankedPromoters, appliedSplitCount) {
      RewardSplitPlanner.divideRanked(rankedPromoters, appliedSplitCount)
    }

  val derivedDayName = remember(dateText) { RewardScheduleTimeUtils.deriveDayName(dateText) }
  val activeCount =
    schedules.values.count { it.isActive() } + (if (promoterSchedule.isActive()) 1 else 0)

  val textFieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedBorderColor = tabAccent,
      unfocusedBorderColor = dividerColor,
      focusedTextColor = textColor,
      unfocusedTextColor = textColor,
      focusedLabelColor = tabAccent,
      unfocusedLabelColor = mutedColor,
      cursorColor = tabAccent,
      focusedContainerColor = innerSurface,
      unfocusedContainerColor = innerSurface,
    )

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_group_chat_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(15.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { setExpanded(!isExpanded) }
            .padding(vertical = 4.dp)
            .testTag("admin_group_chat_header"),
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
            color = purpleTint,
            modifier = Modifier.size(42.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Forum,
                contentDescription = null,
                tint = GroupChatAccent,
                modifier = Modifier.size(22.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Group Chat",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = textColor,
              )
              if (activeCount > 0) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = GroupChatGreen.copy(alpha = 0.14f),
                ) {
                  Text(
                    text = "$activeCount Active",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = GroupChatGreen,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  )
                }
              }
            }
            Text(
              text = "Separate schedule, notes, split & + reward links (A / B / C / D / Promoter)",
              style = MaterialTheme.typography.labelSmall,
              color = mutedColor,
            )
          }
        }
        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = if (isExpanded) "Collapse Group Chat" else "Expand Group Chat",
          tint = mutedColor,
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = dividerColor)

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            RewardTargetTab.entries.forEach { tab ->
              val isSelected = selectedTab == tab
              val isTabPromoter = tab == RewardTargetTab.PROMOTER
              val isActive =
                if (isTabPromoter) {
                  promoterSchedule.isActive()
                } else {
                  schedules[tab.key]?.isActive() == true
                }
              val chipSelectedColor = if (isTabPromoter) GroupChatGreen else GroupChatAccent
              FilterChip(
                selected = isSelected,
                onClick = { setSelectedTab(tab) },
                leadingIcon =
                  if (isTabPromoter) {
                    {
                      Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  } else {
                    null
                  },
                label = {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = tab.displayLabel,
                      fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    )
                    if (isActive) {
                      Box(
                        modifier =
                          Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) Color.White else GroupChatGreen),
                      )
                    }
                  }
                },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = chipSelectedColor,
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White,
                    containerColor = innerSurface,
                    labelColor = textColor,
                    iconColor = GroupChatGreen,
                  ),
                modifier = Modifier.testTag("admin_group_chat_chip_${tab.key}"),
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = innerSurface,
            border = BorderStroke(1.dp, dividerColor),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${selectedTab.displayLabel} Schedule",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = textColor,
                  )
                  Text(
                    text = selectedTab.subtitleHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedColor,
                  )
                }
                Switch(
                  checked = enabled,
                  onCheckedChange = { enabled = it },
                  colors = SwitchDefaults.colors(checkedTrackColor = tabAccent),
                  modifier = Modifier.testTag("admin_group_chat_enable_switch"),
                )
              }

              if (isPromoterTab && promoterSchedule.isActive()) {
                val isUnlocked = promoterSchedule.isRewardUnlocked(nowMs)
                val statusText =
                  if (!isUnlocked) {
                    "Countdown: ${RewardScheduleTimeUtils.formatCountdown(promoterSchedule.targetTimeMs - nowMs)} • Reward hidden"
                  } else {
                    "Reward LIVE • Visible to assigned promoters"
                  }
                val statusColor = if (!isUnlocked) GroupChatPrimary else GroupChatGreen
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = statusColor.copy(alpha = 0.12f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.LockClock,
                      contentDescription = null,
                      tint = statusColor,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = statusText,
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = statusColor,
                    )
                  }
                }
              } else if (!isPromoterTab && savedGroupSchedule != null && savedGroupSchedule.isActive()) {
                val isUnlocked = savedGroupSchedule.isRewardUnlocked(nowMs)
                val isEntryLocked = savedGroupSchedule.isNewUserEntryLocked(nowMs)
                val statusText =
                  when {
                    !isUnlocked ->
                      "Countdown: ${RewardScheduleTimeUtils.formatCountdown(savedGroupSchedule.targetTimeMs - nowMs)} • Reward hidden"
                    isEntryLocked ->
                      "Reward LIVE • New users locked ${RewardScheduleTimeUtils.formatCountdown(savedGroupSchedule.entryLockUntilMs - nowMs)}"
                    else -> "Reward LIVE • Entry open to new users"
                  }
                val statusColor =
                  when {
                    !isUnlocked -> GroupChatPrimary
                    isEntryLocked -> GroupChatAmber
                    else -> GroupChatGreen
                  }
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = statusColor.copy(alpha = 0.12f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.LockClock,
                      contentDescription = null,
                      tint = statusColor,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = statusText,
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = statusColor,
                    )
                  }
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedTextField(
              value = dateText,
              onValueChange = { dateText = it.take(10) },
              label = { Text("Date (YYYY-MM-DD)") },
              singleLine = true,
              colors = textFieldColors,
              modifier = Modifier.weight(1f).testTag("admin_group_chat_date_input"),
            )
            OutlinedButton(
              onClick = {
                val cal = Calendar.getInstance()
                val existing = RewardScheduleTimeUtils.parseDateAndTimeToEpochMs(dateText, "12:00")
                if (existing != null) cal.timeInMillis = existing
                DatePickerDialog(
                  context,
                  { _, year, month, dayOfMonth ->
                    dateText =
                      String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                  },
                  cal.get(Calendar.YEAR),
                  cal.get(Calendar.MONTH),
                  cal.get(Calendar.DAY_OF_MONTH),
                ).show()
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.height(56.dp).testTag("admin_group_chat_pick_date_btn"),
            ) {
              Icon(Icons.Rounded.CalendarToday, contentDescription = "Pick Date", modifier = Modifier.size(18.dp))
            }
          }

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = tabTint,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Day (auto):",
                style = MaterialTheme.typography.labelMedium,
                color = tabTintText,
              )
              Text(
                text = derivedDayName.ifBlank { "Invalid date" },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = if (isDarkMode) Color.White else tabAccent,
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedTextField(
              value = timeText,
              onValueChange = { timeText = it.take(5) },
              label = { Text("Time (HH:mm, 24h)") },
              singleLine = true,
              colors = textFieldColors,
              modifier = Modifier.weight(1f).testTag("admin_group_chat_time_input"),
            )
            OutlinedButton(
              onClick = {
                val cal = Calendar.getInstance()
                val existing = RewardScheduleTimeUtils.parseDateAndTimeToEpochMs(dateText, timeText)
                if (existing != null) cal.timeInMillis = existing
                TimePickerDialog(
                  context,
                  { _, hourOfDay, minute ->
                    timeText = String.format(Locale.US, "%02d:%02d", hourOfDay, minute)
                  },
                  cal.get(Calendar.HOUR_OF_DAY),
                  cal.get(Calendar.MINUTE),
                  true,
                ).show()
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.height(56.dp).testTag("admin_group_chat_pick_time_btn"),
            ) {
              Icon(Icons.Rounded.Schedule, contentDescription = "Pick Time", modifier = Modifier.size(18.dp))
            }
          }

          OutlinedTextField(
            value = englishNote,
            onValueChange = { englishNote = it.take(1000) },
            label = { Text("1. English Note (SMS / Notice)") },
            placeholder = { Text("Write announcement in English...") },
            minLines = 2,
            maxLines = 4,
            colors = textFieldColors,
            modifier = Modifier.fillMaxWidth().testTag("admin_group_chat_english_input"),
          )

          OutlinedTextField(
            value = banglaNote,
            onValueChange = { banglaNote = it.take(1000) },
            label = { Text("2. Bangla Note (বাংলা নোট)") },
            placeholder = { Text("বাংলায় নোটিশ লিখুন...") },
            minLines = 2,
            maxLines = 4,
            colors = textFieldColors,
            modifier = Modifier.fillMaxWidth().testTag("admin_group_chat_bangla_input"),
          )

          // Admin-only user/promoter division (All vs N parts)
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = innerSurface,
            border = BorderStroke(1.dp, dividerColor),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text =
                  if (isPromoterTab) {
                    "Split Promoter List (Admin Only)"
                  } else {
                    "Split ${selectedTab.displayLabel} Users (Admin Only)"
                  },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = textColor,
              )
              Text(
                text =
                  if (isPromoterTab) {
                    if (appliedSplitCount <= 1) {
                      "Mode: All • ${rankedPromoters.size} promoter(s) tracked"
                    } else {
                      "Mode: $appliedSplitCount parts • ${rankedPromoters.size} promoter(s) ranked by total referrals (Part 1 = top referrers)"
                    }
                  } else {
                    if (appliedSplitCount <= 1) {
                      "Mode: All • ${rankedGroupUsers.size} member(s) tracked"
                    } else {
                      "Mode: $appliedSplitCount parts • ${rankedGroupUsers.size} member(s) ranked by daily uploads, views, time spent, coin boosts & followers"
                    }
                  },
                style = MaterialTheme.typography.labelSmall,
                color = tabAccent,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedTextField(
                  value = splitInputText,
                  onValueChange = { raw -> splitInputText = raw.filter { it.isDigit() }.take(3) },
                  label = { Text("Parts (All)") },
                  placeholder = { Text("All (e.g. 4, 5, 8, 10)") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  colors = textFieldColors,
                  modifier = Modifier.weight(1f).testTag("admin_group_chat_split_input"),
                )
                Button(
                  onClick = {
                    val parsed = splitInputText.trim().toIntOrNull() ?: 0
                    appliedSplitCount = if (parsed <= 1) 0 else parsed.coerceAtMost(100)
                    onShowMessage(
                      if (appliedSplitCount <= 1) {
                        "${selectedTab.displayLabel} set to All mode."
                      } else if (isPromoterTab) {
                        "Promoter List divided into $appliedSplitCount parts (top referrers in Part 1)."
                      } else {
                        "${selectedTab.displayLabel} divided into $appliedSplitCount parts (top active users in Part 1)."
                      },
                    )
                  },
                  shape = RoundedCornerShape(12.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = tabAccent),
                  modifier = Modifier.height(52.dp).testTag("admin_group_chat_split_apply_btn"),
                ) {
                  Text("Apply", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                  onClick = {
                    splitInputText = ""
                    appliedSplitCount = 0
                    onShowMessage("${selectedTab.displayLabel} reset to All.")
                  },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.height(52.dp).testTag("admin_group_chat_split_all_btn"),
                ) {
                  Text("All", fontWeight = FontWeight.Bold)
                }
              }
              if (isPromoterTab && dividedPromoterPreview.isNotEmpty() && appliedSplitCount >= 2) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  dividedPromoterPreview.forEachIndexed { idx, bucket ->
                    val topNames =
                      bucket.take(2).joinToString(", ") {
                        "${it.displayName} (${it.effectiveReferralCount})"
                      }
                    Text(
                      text =
                        "Part ${idx + 1}: ${bucket.size} promoter(s)" +
                          (if (topNames.isNotBlank()) " — $topNames" else ""),
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = mutedColor,
                    )
                  }
                }
              } else if (!isPromoterTab && dividedGroupPreview.isNotEmpty() && appliedSplitCount >= 2) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  dividedGroupPreview.forEachIndexed { idx, bucket ->
                    val topNames = bucket.take(2).joinToString(", ") { it.displayName }
                    Text(
                      text =
                        "Part ${idx + 1}: ${bucket.size} user(s)" +
                          (if (topNames.isNotBlank()) " — $topNames" else ""),
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = mutedColor,
                    )
                  }
                }
              }
            }
          }

          // Dynamic + Reward Link / Code Buckets
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = innerSurface,
            border = BorderStroke(1.dp, dividerColor),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "3. ${selectedTab.displayLabel} Reward Links / Codes (${rewardBuckets.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = textColor,
                  )
                  Text(
                    text =
                      if (isPromoterTab) {
                        "Tap + to add Reward Part 1, Part 2, etc. Promoters only see their own link/code after countdown ends."
                      } else {
                        "Tap + to add Reward Part 1, Part 2, etc. Users only see their own reward after countdown ends."
                      },
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedColor,
                  )
                }
                IconButton(
                  onClick = { rewardBuckets.add("") },
                  modifier =
                    Modifier
                      .size(48.dp)
                      .clip(CircleShape)
                      .background(tabTint)
                      .testTag("admin_group_chat_add_bucket_btn"),
                ) {
                  Icon(Icons.Rounded.Add, contentDescription = "Add Reward Part", tint = tabAccent)
                }
              }

              if (rewardBuckets.isEmpty()) {
                OutlinedButton(
                  onClick = { rewardBuckets.add("") },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_group_chat_add_first_bucket_btn"),
                ) {
                  Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Add Reward Part 1", fontWeight = FontWeight.Bold)
                }
              } else {
                rewardBuckets.forEachIndexed { idx, value ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    OutlinedTextField(
                      value = value,
                      onValueChange = { rewardBuckets[idx] = it.take(1000) },
                      label = { Text("Reward Part ${idx + 1} (Link or Code)") },
                      placeholder = { Text("https://app.binance.com/... or CODE") },
                      leadingIcon = {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = tabAccent)
                      },
                      singleLine = true,
                      colors = textFieldColors,
                      modifier = Modifier.weight(1f).testTag("admin_group_chat_bucket_input_$idx"),
                    )
                    IconButton(
                      onClick = { rewardBuckets.removeAt(idx) },
                      modifier = Modifier.size(48.dp).testTag("admin_group_chat_bucket_del_$idx"),
                    ) {
                      Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove Part ${idx + 1}",
                        tint = GroupChatDanger,
                      )
                    }
                  }
                }
              }
            }
          }

          Text(
            text =
              if (isPromoterTab) {
                "Separate from Groups A–D. Only promoters with a 4-char promo code see this schedule & their own reward link/code after countdown ends. No part numbers or other links are shown."
              } else {
                "Only ${selectedTab.displayLabel} sees this schedule & countdown. Users never see part numbers or other parts' links/codes. New users stay locked until 5 hours after the scheduled time."
              },
            style = MaterialTheme.typography.labelSmall,
            color = mutedColor,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              enabled = !isSaving,
              onClick = {
                val targetMs = RewardScheduleTimeUtils.parseDateAndTimeToEpochMs(dateText, timeText)
                if (targetMs == null) {
                  onShowMessage("Enter valid Date (YYYY-MM-DD) and Time (HH:mm).")
                  return@Button
                }
                val day = RewardScheduleTimeUtils.deriveDayName(dateText, targetMs)
                val now = System.currentTimeMillis()
                val parsedSplit = splitInputText.trim().toIntOrNull() ?: appliedSplitCount
                val safeSplit = if (parsedSplit <= 1) 0 else parsedSplit.coerceAtMost(100)
                appliedSplitCount = safeSplit
                val cleanBuckets = rewardBuckets.map { it.trim() }

                isSaving = true
                if (isPromoterTab) {
                  val nextPromoterSchedule =
                    AdminPromoterSchedule(
                      enabled = enabled,
                      dateText = dateText.trim(),
                      dayName = day,
                      timeText = timeText.trim(),
                      targetTimeMs = targetMs,
                      savedAtMs = now,
                      englishNote = englishNote.trim(),
                      banglaNote = banglaNote.trim(),
                      splitCount = safeSplit,
                      rewardBuckets = cleanBuckets,
                      updatedAt = now,
                    )
                  onSavePromoterSchedule(nextPromoterSchedule) { result ->
                    isSaving = false
                    if (result.isSuccess) {
                      onShowMessage("Promoter List schedule & reward parts saved silently!")
                    } else {
                      onShowMessage(
                        result.exceptionOrNull()?.localizedMessage ?: "Failed to save promoter schedule",
                      )
                    }
                  }
                } else {
                  val schedule =
                    RewardGroupSchedule(
                      groupCode = selectedTab.key,
                      enabled = enabled,
                      dateText = dateText.trim(),
                      dayName = day,
                      timeText = timeText.trim(),
                      targetTimeMs = targetMs,
                      savedAtMs = now,
                      entryLockUntilMs = RewardScheduleTimeUtils.computeEntryLockUntilMs(targetMs),
                      englishNote = englishNote.trim(),
                      banglaNote = banglaNote.trim(),
                      rewardLinkOrCode = cleanBuckets.firstOrNull { it.isNotBlank() }.orEmpty(),
                      splitCount = safeSplit,
                      rewardBuckets = cleanBuckets,
                      updatedAt = now,
                    )
                  onSaveSchedule(schedule) { result ->
                    isSaving = false
                    if (result.isSuccess) {
                      onShowMessage("${selectedTab.displayLabel} schedule & reward parts saved silently!")
                    } else {
                      onShowMessage(
                        result.exceptionOrNull()?.localizedMessage ?: "Failed to save schedule",
                      )
                    }
                  }
                }
              },
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = tabAccent),
              modifier = Modifier.weight(1f).height(48.dp).testTag("admin_group_chat_save_btn"),
            ) {
              Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (isSaving) "Saving..." else "Save ${selectedTab.displayLabel}",
                fontWeight = FontWeight.Bold,
              )
            }

            if (hasSavedSchedule) {
              OutlinedButton(
                enabled = !isSaving,
                onClick = {
                  isSaving = true
                  val onDone: (Result<Unit>) -> Unit = { result ->
                    isSaving = false
                    if (result.isSuccess) {
                      englishNote = ""
                      banglaNote = ""
                      splitInputText = ""
                      appliedSplitCount = 0
                      rewardBuckets.clear()
                      enabled = false
                      onShowMessage("${selectedTab.displayLabel} schedule cleared.")
                    } else {
                      onShowMessage(
                        result.exceptionOrNull()?.localizedMessage ?: "Failed to clear schedule",
                      )
                    }
                  }
                  if (isPromoterTab) {
                    onClearPromoterSchedule(onDone)
                  } else {
                    onClearSchedule(selectedTab.key, onDone)
                  }
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GroupChatDanger.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = GroupChatDanger),
                modifier = Modifier.height(48.dp).testTag("admin_group_chat_clear_btn"),
              ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear Schedule", modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    }
  }
}
