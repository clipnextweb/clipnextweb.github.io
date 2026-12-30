package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.RewardGroupSchedule
import com.example.data.RewardPromoRtdbSync
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestDivider
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestSecondary
import com.example.ui.theme.ClipNestText
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

enum class RewardGroupCode(
  val code: String,
  val displayLabel: String,
  val badgeBg: Color,
  val badgeFg: Color,
  val badgeBorder: Color,
) {
  D(
    code = "D",
    displayLabel = "Group D",
    badgeBg = Color(0xFFDBEAFE),
    badgeFg = Color(0xFF1D4ED8),
    badgeBorder = Color(0xFF93C5FD),
  ),
  C(
    code = "C",
    displayLabel = "Group C",
    badgeBg = Color(0xFFCCFBF1),
    badgeFg = Color(0xFF0F766E),
    badgeBorder = Color(0xFF5EEAD4),
  ),
  B(
    code = "B",
    displayLabel = "Group B",
    badgeBg = Color(0xFFEEF2FF),
    badgeFg = Color(0xFF4338CA),
    badgeBorder = Color(0xFFA5B4FC),
  ),
  A(
    code = "A",
    displayLabel = "Group A",
    badgeBg = Color(0xFFFEF3C7),
    badgeFg = Color(0xFFB45309),
    badgeBorder = Color(0xFFFCD34D),
  ),
}

data class RewardGroupAssignment(
  val unlocked: Boolean,
  val followerCount: Long,
  val group: RewardGroupCode?,
  val cycle: Long,
  val rangeStart: Long,
  val rangeEnd: Long,
  val followersToUnlock: Long,
)

object RewardClaimGroupResolver {
  const val MIN_FOLLOWERS_TO_UNLOCK = 1_000L

  fun resolve(
    rawFollowers: Long,
    minFollowersToUnlock: Long = MIN_FOLLOWERS_TO_UNLOCK,
  ): RewardGroupAssignment {
    val count = rawFollowers.coerceAtLeast(0L)
    val required = minFollowersToUnlock.coerceAtLeast(0L)
    if (count < required) {
      return RewardGroupAssignment(
        unlocked = false,
        followerCount = count,
        group = null,
        cycle = 0L,
        rangeStart = 0L,
        rangeEnd = (required - 1L).coerceAtLeast(0L),
        followersToUnlock = required - count,
      )
    }
    if (count < MIN_FOLLOWERS_TO_UNLOCK) {
      return RewardGroupAssignment(
        unlocked = true,
        followerCount = count,
        group = RewardGroupCode.D,
        cycle = 1L,
        rangeStart = required,
        rangeEnd = MIN_FOLLOWERS_TO_UNLOCK - 1L,
        followersToUnlock = 0L,
      )
    }
    val thousandBucket = count / MIN_FOLLOWERS_TO_UNLOCK
    val zeroBased = thousandBucket - 1L
    val group =
      when ((zeroBased % 4L).toInt()) {
        0 -> RewardGroupCode.D
        1 -> RewardGroupCode.C
        2 -> RewardGroupCode.B
        else -> RewardGroupCode.A
      }
    val cycle = (zeroBased / 4L) + 1L
    val rangeStart = thousandBucket * MIN_FOLLOWERS_TO_UNLOCK
    val rangeEnd = rangeStart + (MIN_FOLLOWERS_TO_UNLOCK - 1L)
    return RewardGroupAssignment(
      unlocked = true,
      followerCount = count,
      group = group,
      cycle = cycle,
      rangeStart = rangeStart,
      rangeEnd = rangeEnd,
      followersToUnlock = 0L,
    )
  }

  fun formatCount(value: Long): String = NumberFormat.getIntegerInstance(Locale.US).format(value.coerceAtLeast(0L))
}

object RewardClaimMembershipStore {
  private const val PREFS_NAME = "clipnest_reward_group_membership"

  private fun key(userId: String, groupCode: String): String {
    val safeUser = userId.trim().ifBlank { "guest" }
    val safeGroup = groupCode.trim().uppercase(Locale.US)
    return "joined_${safeUser}_$safeGroup"
  }

  fun getJoinedAtMs(context: Context, userId: String, groupCode: String): Long =
    context.applicationContext
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getLong(key(userId, groupCode), 0L)

  fun ensureMembershipIfAllowed(
    context: Context,
    userId: String,
    assignment: RewardGroupAssignment,
    schedule: RewardGroupSchedule?,
    nowMs: Long = System.currentTimeMillis(),
  ): Long {
    val group = assignment.group ?: return 0L
    if (!assignment.unlocked) return 0L
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val k = key(userId, group.code)
    val existing = prefs.getLong(k, 0L)
    if (existing > 0L) return existing
    // Do NOT grant entry if an active schedule currently locks new users out.
    if (schedule != null && schedule.isActive() && nowMs < schedule.entryLockUntilMs) {
      return 0L
    }
    prefs.edit().putLong(k, nowMs).apply()
    return nowMs
  }
}

@Composable
fun ProfileRewardCountdownCard(
  followerCount: Long,
  minFollowersToJoin: Long = RewardClaimGroupResolver.MIN_FOLLOWERS_TO_UNLOCK,
  assignedSchedule: RewardGroupSchedule?,
  joinedAtMs: Long,
  onOpenRewardClaim: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val assignment =
    remember(followerCount, minFollowersToJoin) {
      RewardClaimGroupResolver.resolve(followerCount, minFollowersToJoin)
    }
  val group = assignment.group
  if (!assignment.unlocked || group == null) return
  if (assignedSchedule == null || !assignedSchedule.isActive() || assignedSchedule.groupCode != group.code) {
    return
  }

  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(assignedSchedule.updatedAt, assignedSchedule.targetTimeMs) {
    while (true) {
      nowMs = System.currentTimeMillis()
      delay(1_000L)
    }
  }

  val isEntryLocked = assignedSchedule.isEntryLockedForUser(joinedAtMs, nowMs)
  val isUnlocked = assignedSchedule.isRewardUnlocked(nowMs)
  val accentColor =
    when {
      isEntryLocked -> Color(0xFFD97706)
      isUnlocked -> Color(0xFF059669)
      else -> group.badgeFg
    }
  val bgColor =
    when {
      isEntryLocked -> Color(0xFFFEF3C7)
      isUnlocked -> Color(0xFFD1FAE5)
      else -> group.badgeBg
    }
  val borderColor =
    when {
      isEntryLocked -> Color(0xFFFCD34D)
      isUnlocked -> Color(0xFF6EE7B7)
      else -> group.badgeBorder
    }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = bgColor,
    border = BorderStroke(1.dp, borderColor),
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onOpenRewardClaim)
        .testTag("profile_reward_countdown_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier.size(34.dp).clip(CircleShape).background(accentColor),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector =
            when {
              isEntryLocked -> Icons.Rounded.LockClock
              isUnlocked -> Icons.Rounded.CardGiftcard
              else -> Icons.Rounded.Schedule
            },
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(18.dp),
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
          text =
            when {
              isEntryLocked -> "${group.displayLabel} • New Entry Locked"
              isUnlocked -> "${group.displayLabel} • Reward Available!"
              else -> "${group.displayLabel} Reward Countdown"
            },
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
          color = accentColor,
        )
        Text(
          text =
            when {
              isEntryLocked ->
                "Reopens in ${RewardGroupSchedule.formatCountdown(assignedSchedule.entryLockUntilMs - nowMs)}"
              isUnlocked -> "Tap to claim your reward link / code"
              else ->
                "${RewardGroupSchedule.formatCountdown(assignedSchedule.targetTimeMs - nowMs)} left • ${assignedSchedule.dayName}"
            },
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color = accentColor.copy(alpha = 0.88f),
        )
      }
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = "Open Reward Claim",
        tint = accentColor,
      )
    }
  }
}

@Composable
fun RewardClaimSettingsCard(
  followerCount: Long,
  minFollowersToJoin: Long = RewardClaimGroupResolver.MIN_FOLLOWERS_TO_UNLOCK,
  assignedSchedule: RewardGroupSchedule? = null,
  joinedAtMs: Long = 0L,
  onOpenAssignedGroup: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val safeMinFollowers = minFollowersToJoin.coerceAtLeast(0L)
  val assignment =
    remember(followerCount, safeMinFollowers) {
      RewardClaimGroupResolver.resolve(followerCount, safeMinFollowers)
    }
  val progress =
    if (safeMinFollowers <= 0L) 1f
    else (assignment.followerCount.toFloat() / safeMinFollowers.toFloat()).coerceIn(0f, 1f)
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  val validSchedule =
    assignedSchedule?.takeIf {
      it.isActive() && assignment.group != null && it.groupCode == assignment.group.code
    }
  LaunchedEffect(validSchedule?.updatedAt, validSchedule?.targetTimeMs) {
    if (validSchedule == null) return@LaunchedEffect
    while (true) {
      nowMs = System.currentTimeMillis()
      delay(1_000L)
    }
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = ClipNestSecondary,
    border =
      BorderStroke(
        width = 1.dp,
        color = assignment.group?.badgeBorder ?: ClipNestDivider,
      ),
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .clickable(enabled = assignment.unlocked, onClick = onOpenAssignedGroup)
        .testTag("settings_reward_claim_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(13.dp))
              .background(
                if (assignment.unlocked) {
                  Brush.linearGradient(
                    listOf(Color(0xFFF59E0B), Color(0xFFD97706)),
                  )
                } else {
                  Brush.linearGradient(
                    listOf(Color(0xFF94A3B8), Color(0xFF64748B)),
                  )
                },
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (assignment.unlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock,
            contentDescription = "Reward Claim",
            tint = Color.White,
            modifier = Modifier.size(23.dp),
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Reward Claim",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = ClipNestText,
            )
            val assignedGroup = assignment.group
            if (assignment.unlocked && assignedGroup != null) {
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = assignedGroup.badgeBg,
                border = BorderStroke(1.dp, assignedGroup.badgeBorder),
              ) {
                Text(
                  text = assignedGroup.displayLabel,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = assignedGroup.badgeFg,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
          }
          Text(
            text =
              if (assignment.unlocked && assignment.group != null) {
                "Cycle ${RewardClaimGroupResolver.formatCount(assignment.cycle)} • ${RewardClaimGroupResolver.formatCount(assignment.followerCount)} followers"
              } else {
                "Locked • ${RewardClaimGroupResolver.formatCount(assignment.followerCount)} / ${RewardClaimGroupResolver.formatCount(safeMinFollowers)} followers"
              },
            style = MaterialTheme.typography.labelSmall,
            color = ClipNestMuted,
          )
        }
        if (assignment.unlocked) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Open Reward Claim",
            tint = ClipNestPrimary,
            modifier = Modifier.size(24.dp),
          )
        }
      }

      if (!assignment.unlocked) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
            color = ClipNestPrimary,
            trackColor = ClipNestDivider,
          )
          Text(
            text = "Reach ${RewardClaimGroupResolver.formatCount(safeMinFollowers)} followers to unlock your private Reward Claim group (${RewardClaimGroupResolver.formatCount(assignment.followersToUnlock)} more needed).",
            style = MaterialTheme.typography.labelSmall,
            color = ClipNestMuted,
          )
        }
      } else if (validSchedule != null) {
        val isEntryLocked = validSchedule.isEntryLockedForUser(joinedAtMs, nowMs)
        val isUnlocked = validSchedule.isRewardUnlocked(nowMs)
        val pillColor =
          when {
            isEntryLocked -> Color(0xFFD97706)
            isUnlocked -> Color(0xFF059669)
            else -> ClipNestPrimary
          }
        Text(
          text =
            when {
              isEntryLocked ->
                "Entry locked for new users • reopens in ${RewardGroupSchedule.formatCountdown(validSchedule.entryLockUntilMs - nowMs)}"
              isUnlocked -> "Reward LIVE now! Tap to view your link or code."
              else ->
                "Next reward in ${RewardGroupSchedule.formatCountdown(validSchedule.targetTimeMs - nowMs)} (${validSchedule.dateText})"
            },
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = pillColor,
        )
      } else {
        Text(
          text = "Tap to view your assigned group only. Messaging & other groups are disabled.",
          style = MaterialTheme.typography.labelSmall,
          color = ClipNestMuted,
        )
      }
    }
  }
}

@Composable
fun RewardClaimDetailScreen(
  followerCount: Long,
  minFollowersToJoin: Long = RewardClaimGroupResolver.MIN_FOLLOWERS_TO_UNLOCK,
  userId: String = "",
  assignedSchedule: RewardGroupSchedule? = null,
  joinedAtMs: Long = 0L,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)

  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val assignment =
    remember(followerCount, minFollowersToJoin) {
      RewardClaimGroupResolver.resolve(followerCount, minFollowersToJoin)
    }
  val group = assignment.group
  val schedule =
    assignedSchedule?.takeIf {
      it.isActive() && group != null && it.groupCode == group.code
    }

  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  var copiedNotice by remember { mutableStateOf(false) }
  var personalRewardValue by remember(group?.code, userId, schedule?.updatedAt) { mutableStateOf<String?>(null) }

  LaunchedEffect(schedule?.updatedAt, schedule?.targetTimeMs) {
    while (true) {
      nowMs = System.currentTimeMillis()
      delay(1_000L)
    }
  }

  val isUnlockedNow = schedule != null && schedule.isRewardUnlocked(nowMs)
  LaunchedEffect(isUnlockedNow, group?.code, userId, schedule?.updatedAt) {
    if (isUnlockedNow && group != null && userId.isNotBlank()) {
      personalRewardValue = RewardPromoRtdbSync.fetchMyGroupReward(context, group.code, userId)
    }
  }

  LaunchedEffect(copiedNotice) {
    if (copiedNotice) {
      delay(2_000L)
      copiedNotice = false
    }
  }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(ClipNestBackground)
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("reward_claim_detail_screen"),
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
        modifier = Modifier.size(48.dp).testTag("reward_claim_back_btn"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
          tint = ClipNestText,
        )
      }
      Text(
        text = "Reward Claim",
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
        color = ClipNestText,
      )
    }

    HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)

    Column(
      modifier =
        Modifier
          .widthIn(max = 640.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      if (!assignment.unlocked || group == null) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = ClipNestSecondary,
          border = BorderStroke(1.dp, ClipNestDivider),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier = Modifier.size(54.dp).clip(CircleShape).background(ClipNestDivider),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Lock, contentDescription = null, tint = ClipNestMuted, modifier = Modifier.size(26.dp))
            }
            Text(
              text = "Reward Claim Locked",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = ClipNestText,
            )
            Text(
              text = "You need at least 1,000 followers to access your private Reward Claim group.",
              style = MaterialTheme.typography.bodySmall,
              color = ClipNestMuted,
            )
          }
        }
      } else {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = group.badgeBg,
          border = BorderStroke(1.5.dp, group.badgeBorder),
          modifier = Modifier.fillMaxWidth().testTag("reward_claim_assigned_group_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier = Modifier.size(48.dp).clip(CircleShape).background(group.badgeFg),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = group.code,
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                  color = Color.White,
                )
              }
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = group.displayLabel,
                  style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
                  color = group.badgeFg,
                )
                Text(
                  text = "Cycle ${RewardClaimGroupResolver.formatCount(assignment.cycle)} • ${RewardClaimGroupResolver.formatCount(assignment.rangeStart)}–${RewardClaimGroupResolver.formatCount(assignment.rangeEnd)} followers",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = group.badgeFg.copy(alpha = 0.85f),
                )
              }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "Your followers: ${RewardClaimGroupResolver.formatCount(assignment.followerCount)}",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
              color = group.badgeFg,
            )
          }
        }

        if (schedule != null && schedule.isEntryLockedForUser(joinedAtMs, nowMs)) {
          val remainMs = (schedule.entryLockUntilMs - nowMs).coerceAtLeast(0L)
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFFFEF3C7),
            border = BorderStroke(1.5.dp, Color(0xFFFCD34D)),
            modifier = Modifier.fillMaxWidth().testTag("reward_claim_entry_locked_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier = Modifier.size(52.dp).clip(CircleShape).background(Color(0xFFD97706)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Rounded.LockClock, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
              }
              Text(
                text = "New Member Entry Locked",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color(0xFF92400E),
              )
              Text(
                text =
                  "A reward drop is already scheduled for ${group.displayLabel}. New members can enter 5 hours after the scheduled time ends.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF92400E),
              )
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFFCD34D)),
              ) {
                Text(
                  text = "Entry reopens in ${RewardGroupSchedule.formatCountdown(remainMs)}",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = Color(0xFFB45309),
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
              }
            }
          }
        } else if (schedule != null) {
          val isRewardUnlocked = schedule.isRewardUnlocked(nowMs)
          val remainingMs = (schedule.targetTimeMs - nowMs).coerceAtLeast(0L)

          Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (isRewardUnlocked) Color(0xFFECFDF5) else ClipNestSecondary,
            border =
              BorderStroke(
                1.5.dp,
                if (isRewardUnlocked) Color(0xFF6EE7B7) else group.badgeBorder,
              ),
            modifier = Modifier.fillMaxWidth().testTag("reward_claim_schedule_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = if (isRewardUnlocked) Icons.Rounded.CardGiftcard else Icons.Rounded.Schedule,
                  contentDescription = null,
                  tint = if (isRewardUnlocked) Color(0xFF059669) else group.badgeFg,
                  modifier = Modifier.size(22.dp),
                )
                Text(
                  text = if (isRewardUnlocked) "Reward Drop is LIVE!" else "Upcoming Reward Drop",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                  color = if (isRewardUnlocked) Color(0xFF065F46) else ClipNestText,
                )
              }

              Surface(
                shape = RoundedCornerShape(12.dp),
                color = ClipNestBackground,
                border = BorderStroke(1.dp, ClipNestDivider),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = "${schedule.dateText} • ${schedule.dayName} • ${schedule.timeText}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ClipNestMuted,
                  )
                  Text(
                    text =
                      if (isRewardUnlocked) "00:00:00" else RewardGroupSchedule.formatCountdown(remainingMs),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                    color = if (isRewardUnlocked) Color(0xFF059669) else group.badgeFg,
                    modifier = Modifier.testTag("reward_claim_live_countdown"),
                  )
                  Text(
                    text = if (isRewardUnlocked) "Countdown completed" else "Time remaining",
                    style = MaterialTheme.typography.labelSmall,
                    color = ClipNestMuted,
                  )
                }
              }

              if (schedule.englishNote.isNotBlank()) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = ClipNestBackground,
                  border = BorderStroke(1.dp, ClipNestDivider),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = "English Notice",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                      color = ClipNestPrimary,
                    )
                    Text(
                      text = schedule.englishNote,
                      style = MaterialTheme.typography.bodyMedium,
                      color = ClipNestText,
                    )
                  }
                }
              }

              if (schedule.banglaNote.isNotBlank()) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = ClipNestBackground,
                  border = BorderStroke(1.dp, ClipNestDivider),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = "বাংলা নোটিশ",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                      color = ClipNestPrimary,
                    )
                    Text(
                      text = schedule.banglaNote,
                      style = MaterialTheme.typography.bodyMedium,
                      color = ClipNestText,
                    )
                  }
                }
              }

              // STRICT HIDING: Never render, copy, or open reward before targetTimeMs.
              // Also NEVER display bucket/part numbers or indicate any split.
              val activeRewardText =
                personalRewardValue?.takeIf { it.isNotBlank() }
                  ?: schedule.rewardLinkOrCode.takeIf { it.isNotBlank() }
                  ?: ""
              val isSafeRewardLink = RewardPromoRtdbSync.isSafeHttpLink(activeRewardText)
              if (isRewardUnlocked && activeRewardText.isNotBlank()) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color(0xFFD1FAE5),
                  border = BorderStroke(1.5.dp, Color(0xFF10B981)),
                  modifier = Modifier.fillMaxWidth().testTag("reward_claim_unlocked_reward_box"),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = if (isSafeRewardLink) "Reward Link Unlocked" else "Reward Code Unlocked",
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                      color = Color(0xFF065F46),
                    )
                    Text(
                      text = activeRewardText,
                      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                      color = Color(0xFF064E3B),
                    )
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Button(
                        onClick = {
                          clipboardManager.setText(AnnotatedString(activeRewardText))
                          copiedNotice = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("reward_claim_copy_btn"),
                      ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (copiedNotice) "Copied!" else "Copy", fontWeight = FontWeight.Bold)
                      }
                      if (isSafeRewardLink) {
                        OutlinedButton(
                          onClick = {
                            runCatching {
                              context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(activeRewardText.trim())),
                              )
                            }
                          },
                          shape = RoundedCornerShape(10.dp),
                          border = BorderStroke(1.dp, Color(0xFF059669)),
                          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF059669)),
                          modifier = Modifier.weight(1f).height(48.dp).testTag("reward_claim_open_link_btn"),
                        ) {
                          Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                          Spacer(modifier = Modifier.width(6.dp))
                          Text("Open Link", fontWeight = FontWeight.Bold)
                        }
                      }
                    }
                  }
                }
              } else if (!isRewardUnlocked) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = ClipNestBackground,
                  border = BorderStroke(1.dp, ClipNestDivider),
                  modifier = Modifier.fillMaxWidth().testTag("reward_claim_hidden_reward_box"),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = ClipNestMuted, modifier = Modifier.size(20.dp))
                    Text(
                      text = "Reward link / code is strictly hidden until the countdown reaches 00:00:00.",
                      style = MaterialTheme.typography.bodySmall,
                      color = ClipNestMuted,
                    )
                  }
                }
              }
            }
          }
        } else {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = ClipNestSecondary,
            border = BorderStroke(1.dp, ClipNestDivider),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(Icons.Rounded.Schedule, contentDescription = null, tint = ClipNestMuted, modifier = Modifier.size(22.dp))
              Text(
                text = "No reward drop is currently scheduled for ${group.displayLabel}.",
                style = MaterialTheme.typography.bodySmall,
                color = ClipNestMuted,
              )
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = ClipNestSecondary,
          border = BorderStroke(1.dp, ClipNestDivider),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.VerifiedUser,
              contentDescription = null,
              tint = ClipNestPrimary,
              modifier = Modifier.size(22.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Private • Your Assigned Group Only",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = ClipNestText,
              )
              Text(
                text = "You can only view and access ${group.displayLabel}. All other groups are hidden and strictly locked.",
                style = MaterialTheme.typography.bodySmall,
                color = ClipNestMuted,
              )
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = ClipNestSecondary,
          border = BorderStroke(1.dp, ClipNestDivider),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Block,
              contentDescription = null,
              tint = ClipNestMuted,
              modifier = Modifier.size(22.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Read-Only • No Messaging or Chat",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = ClipNestText,
              )
              Text(
                text = "Messaging, comments, and member conversations are completely disabled inside Reward Claim groups.",
                style = MaterialTheme.typography.bodySmall,
                color = ClipNestMuted,
              )
            }
          }
        }
      }
    }
  }
}

