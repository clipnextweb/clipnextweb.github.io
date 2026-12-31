package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProfileOnboardingData
import com.example.data.ProfileOnboardingDefaults
import com.example.data.ProfileWorkRole
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestBadge
import com.example.ui.theme.ClipNestDivider
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestPrimaryLight
import com.example.ui.theme.ClipNestSecondary
import com.example.ui.theme.ClipNestText

private val ClipNestApproveGreen = Color(0xFF16A34A)
private val ClipNestApproveGreenBg = Color(0x1A16A34A)
private val ClipNestDenyRed = Color(0xFFDC2626)
private val ClipNestDenyRedBg = Color(0x14DC2626)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileOnboardingFormSection(
  draft: ProfileOnboardingData,
  isLocked: Boolean,
  termsText: String = ProfileOnboardingDefaults.TERMS_TEXT_BN,
  promoCodeBonusCoins: Int = com.example.data.CoinBoostControlConfig.DEFAULT_PROMO_CODE_BONUS_COINS,
  onDraftChange: (ProfileOnboardingData) -> Unit,
) {
  if (isLocked) {
    val isApproved = draft.approvalStatus == "APPROVED"
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = if (isApproved) ClipNestApproveGreenBg else ClipNestDenyRedBg,
      border =
        BorderStroke(
          1.dp,
          if (isApproved) ClipNestApproveGreen.copy(alpha = 0.45f)
          else ClipNestDenyRed.copy(alpha = 0.45f),
        ),
      modifier = Modifier.fillMaxWidth().testTag("edit_profile_locked_banner"),
    ) {
      Row(
        modifier = Modifier.padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
      ) {
        Icon(
          imageVector = if (isApproved) Icons.Rounded.Lock else Icons.Rounded.WarningAmber,
          contentDescription = null,
          tint = if (isApproved) ClipNestApproveGreen else ClipNestDenyRed,
          modifier = Modifier.size(20.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text =
              if (isApproved) "Status: Approved"
              else "Status: Not Approved",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (isApproved) ClipNestApproveGreen else ClipNestDenyRed,
          )
          Text(
            text = "These details and terms are permanently locked and cannot be edited again.",
            style = MaterialTheme.typography.bodySmall,
            color = ClipNestText,
          )
          if (draft.myPromoCode.isNotBlank()) {
            Text(
              text = "Your 4-character promo code: ${draft.myPromoCode} (Copy it from Settings)",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = ClipNestApproveGreen,
            )
          }
        }
      }
    }
  }

  // 1. Where did you hear about ClipNest?
  OnboardingSectionCard(
    number = "1",
    title = "Where did you hear about this website or videos?",
    helper = "Select one option",
  ) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      ProfileOnboardingDefaults.heardFromOptions.forEach { option ->
        val selected = draft.heardFrom == option
        FilterChip(
          selected = selected,
          enabled = !isLocked,
          onClick = {
            if (!isLocked) onDraftChange(draft.copy(heardFrom = option))
          },
          label = { Text(option, style = MaterialTheme.typography.labelSmall) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = ClipNestPrimaryLight,
              selectedLabelColor = ClipNestPrimary,
            ),
        )
      }
    }
  }

  // 2. Optional Promo Code
  OnboardingSectionCard(
    number = "2",
    title = "Promo Code (Optional)",
    helper = "Referred by someone? Enter their 4-character promo code (optional).",
  ) {
    OutlinedTextField(
      value = draft.referredPromoCode,
      onValueChange = { raw ->
        if (!isLocked) {
          val clean = raw.uppercase().replace(Regex("[^A-Z0-9]"), "").take(4)
          onDraftChange(draft.copy(referredPromoCode = clean))
        }
      },
      enabled = !isLocked,
      singleLine = true,
      placeholder = { Text("e.g. K7M9") },
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth().testTag("edit_profile_ref_promo_input"),
    )
    if (!isLocked && promoCodeBonusCoins > 0) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = androidx.compose.ui.graphics.Color(0xFFFEF3C7),
        border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFFF59E0B).copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth().testTag("edit_profile_promo_bonus_hint"),
      ) {
        Text(
          text = "Save a valid 4-character promoter code to get +$promoCodeBonusCoins bonus coins for boosting videos!",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = androidx.compose.ui.graphics.Color(0xFF92400E),
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
        )
      }
    }
  }

  // 3. Work Role Selection
  OnboardingSectionCard(
    number = "3",
    title = "How would you like to earn rewards?",
    helper = "Tick one option (Promoter roles receive a unique 4-character promo code in Settings)",
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      ProfileWorkRole.entries.forEach { role ->
        val checked = draft.workRole == role
        OnboardingCheckboxCard(
          checked = checked,
          enabled = !isLocked,
          title = role.title,
          subtitle = role.description,
          activeColor = ClipNestPrimary,
          activeBg = ClipNestPrimaryLight,
          onToggle = {
            if (!isLocked) {
              onDraftChange(draft.copy(workRole = if (checked) null else role))
            }
          },
          testTag = "ep_role_${role.key.lowercase()}",
        )
      }
    }
  }

  // 4. YouTube Embed Video Categories
  OnboardingSectionCard(
    number = "4",
    title = "YouTube Embed Video Categories",
    helper = "Which types of YouTube embed videos will you share? Select one or more.",
  ) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      ProfileOnboardingDefaults.youtubeCategories.forEach { cat ->
        val selected = draft.categories.contains(cat)
        FilterChip(
          selected = selected,
          enabled = !isLocked,
          onClick = {
            if (!isLocked) {
              val next =
                if (selected) draft.categories - cat else draft.categories + cat
              onDraftChange(draft.copy(categories = next))
            }
          },
          label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = ClipNestPrimaryLight,
              selectedLabelColor = ClipNestPrimary,
            ),
        )
      }
    }
  }

  // 5. Own vs Public Video Source
  OnboardingSectionCard(
    number = "5",
    title = "Video Sharing Preference",
    helper = "Select at least one option",
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      OnboardingCheckboxCard(
        checked = draft.shareOwnVideos,
        enabled = !isLocked,
        title = "Your Own YouTube Embed Videos",
        subtitle = "Will you share your own YouTube embed videos?",
        activeColor = ClipNestPrimary,
        activeBg = ClipNestPrimaryLight,
        onToggle = {
          if (!isLocked) onDraftChange(draft.copy(shareOwnVideos = !draft.shareOwnVideos))
        },
        testTag = "ep_source_own",
      )
      OnboardingCheckboxCard(
        checked = draft.sharePublicVideos,
        enabled = !isLocked,
        title = "Public YouTube Embed Videos",
        subtitle = "Will you share public YouTube embed videos?",
        activeColor = ClipNestPrimary,
        activeBg = ClipNestPrimaryLight,
        onToggle = {
          if (!isLocked) onDraftChange(draft.copy(sharePublicVideos = !draft.sharePublicVideos))
        },
        testTag = "ep_source_public",
      )
    }
  }

  // 6. Terms & Conditions + Yes / No Approval Choice
  OnboardingSectionCard(
    number = "6",
    title = "ClipNest Terms & Conditions",
    helper = "Read carefully and select Yes or No",
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = ClipNestBackground,
        border = BorderStroke(1.dp, ClipNestDivider),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = termsText.trim().ifBlank { ProfileOnboardingDefaults.TERMS_TEXT_BN },
          style = MaterialTheme.typography.bodySmall,
          color = ClipNestText,
          lineHeight = 19.sp,
          modifier = Modifier.padding(10.dp),
        )
      }
      OnboardingCheckboxCard(
        checked = draft.termsChoice == "YES",
        enabled = !isLocked,
        title = "Yes",
        subtitle = "I agree to these terms (Eligible for approval)",
        activeColor = ClipNestApproveGreen,
        activeBg = ClipNestApproveGreenBg,
        onToggle = {
          if (!isLocked) {
            onDraftChange(draft.copy(termsChoice = if (draft.termsChoice == "YES") "" else "YES"))
          }
        },
        testTag = "ep_terms_yes",
      )
      OnboardingCheckboxCard(
        checked = draft.termsChoice == "NO",
        enabled = !isLocked,
        title = "No",
        subtitle = "I do not agree (Will not receive approval)",
        activeColor = ClipNestDenyRed,
        activeBg = ClipNestDenyRedBg,
        onToggle = {
          if (!isLocked) {
            onDraftChange(draft.copy(termsChoice = if (draft.termsChoice == "NO") "" else "NO"))
          }
        },
        testTag = "ep_terms_no",
      )
    }
  }

  if (!isLocked) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = ClipNestApproveGreenBg,
      border = BorderStroke(1.5.dp, ClipNestApproveGreen),
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .clickable { onDraftChange(draft.copy(finalAgreed = !draft.finalAgreed)) }
          .testTag("ep_final_agree_row"),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Checkbox(
          checked = draft.finalAgreed,
          onCheckedChange = { onDraftChange(draft.copy(finalAgreed = it)) },
          colors = CheckboxDefaults.colors(checkedColor = ClipNestApproveGreen),
          modifier = Modifier.testTag("ep_final_agree_checkbox"),
        )
        Text(
          text = "Do you agree to all ClipNest terms? (Once saved, these choices cannot be changed)",
          style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
          color = ClipNestText,
          modifier = Modifier.padding(end = 6.dp),
        )
      }
    }
  }
}

@Composable
private fun OnboardingSectionCard(
  number: String,
  title: String,
  helper: String,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = ClipNestSecondary,
    border = BorderStroke(1.dp, ClipNestDivider),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.size(22.dp).background(ClipNestPrimary, CircleShape),
        ) {
          Text(
            text = number,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
          )
        }
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = ClipNestText,
        )
      }
      Text(
        text = helper,
        style = MaterialTheme.typography.labelSmall,
        color = ClipNestMuted,
      )
      content()
    }
  }
}

@Composable
private fun OnboardingCheckboxCard(
  checked: Boolean,
  enabled: Boolean,
  title: String,
  subtitle: String,
  activeColor: Color,
  activeBg: Color,
  onToggle: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = if (checked) activeBg else ClipNestBackground,
    border = BorderStroke(if (checked) 1.5.dp else 1.dp, if (checked) activeColor else ClipNestDivider),
    modifier =
      Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clickable(enabled = enabled, onClick = onToggle)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Checkbox(
        checked = checked,
        enabled = enabled,
        onCheckedChange = { if (enabled) onToggle() },
        colors = CheckboxDefaults.colors(checkedColor = activeColor),
      )
      Column(
        modifier = Modifier.padding(top = 6.dp, end = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = ClipNestText,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = ClipNestMuted,
          lineHeight = 16.sp,
        )
      }
    }
  }
}

@Composable
fun PromoCodeSettingsCard(
  onboarding: ProfileOnboardingData,
  onCopyPromoCode: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!onboarding.locked || onboarding.myPromoCode.isBlank()) return
  val context = androidx.compose.ui.platform.LocalContext.current
  val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
  val isApproved = onboarding.approvalStatus == "APPROVED"

  var promoterSchedule by remember(onboarding.myPromoCode) {
    mutableStateOf<com.example.data.UserPromoterRewardSchedule?>(null)
  }
  var myPromoterReward by remember(onboarding.myPromoCode) { mutableStateOf<String?>(null) }
  var nowMs by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
  var copiedReward by remember { mutableStateOf(false) }

  LaunchedEffect(onboarding.myPromoCode) {
    promoterSchedule = com.example.data.RewardPromoRtdbSync.fetchPromoterSchedule(context)
  }

  LaunchedEffect(promoterSchedule?.updatedAt, promoterSchedule?.targetTimeMs) {
    if (promoterSchedule?.isActive() != true) return@LaunchedEffect
    while (true) {
      nowMs = System.currentTimeMillis()
      kotlinx.coroutines.delay(1_000L)
    }
  }

  val sched = promoterSchedule?.takeIf { it.isActive() }
  val isRewardUnlocked = sched != null && sched.isRewardUnlocked(nowMs)
  LaunchedEffect(isRewardUnlocked, onboarding.myPromoCode, sched?.updatedAt) {
    if (isRewardUnlocked) {
      myPromoterReward =
        com.example.data.RewardPromoRtdbSync.fetchMyPromoterReward(context, onboarding.myPromoCode)
    }
  }

  LaunchedEffect(copiedReward) {
    if (copiedReward) {
      kotlinx.coroutines.delay(2_000L)
      copiedReward = false
    }
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = ClipNestApproveGreenBg,
    border = BorderStroke(1.5.dp, ClipNestApproveGreen.copy(alpha = 0.5f)),
    modifier = modifier.fillMaxWidth().testTag("settings_promo_code_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(40.dp).background(ClipNestApproveGreen, RoundedCornerShape(12.dp)),
          ) {
            Icon(
              imageVector = Icons.Rounded.CardGiftcard,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
          Column {
            Text(
              text = "Your Promo Code",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = ClipNestText,
            )
            Text(
              text = onboarding.workRole?.title ?: "ClipNest Promoter",
              style = MaterialTheme.typography.bodySmall,
              color = ClipNestMuted,
            )
          }
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = ClipNestBackground,
          border = BorderStroke(1.5.dp, ClipNestApproveGreen),
        ) {
          Text(
            text = onboarding.myPromoCode,
            style =
              MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
              ),
            color = ClipNestApproveGreen,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = if (isApproved) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (isApproved) ClipNestApproveGreen else ClipNestBadge,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = if (isApproved) "Approved" else "Not Approved",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (isApproved) ClipNestApproveGreen else ClipNestBadge,
          )
        }
        Button(
          onClick = { onCopyPromoCode(onboarding.myPromoCode) },
          colors = ButtonDefaults.buttonColors(containerColor = ClipNestApproveGreen),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("settings_copy_promo_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.ContentCopy,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Copy Code", color = Color.White, fontWeight = FontWeight.Bold)
        }
      }

      if (sched != null) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = ClipNestBackground,
          border = BorderStroke(1.dp, ClipNestApproveGreen.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth().testTag("settings_promoter_reward_box"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text =
                if (isRewardUnlocked) {
                  "Promoter Reward Unlocked"
                } else {
                  "Next Promoter Reward: ${com.example.data.RewardGroupSchedule.formatCountdown(sched.targetTimeMs - nowMs)}"
                },
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = ClipNestApproveGreen,
            )
            if (sched.englishNote.isNotBlank()) {
              Text(
                text = sched.englishNote,
                style = MaterialTheme.typography.bodySmall,
                color = ClipNestText,
              )
            }
            if (sched.banglaNote.isNotBlank()) {
              Text(
                text = sched.banglaNote,
                style = MaterialTheme.typography.bodySmall,
                color = ClipNestText,
              )
            }

            val rewardValue =
              myPromoterReward?.takeIf { it.isNotBlank() }
                ?: sched.legacySingleReward.takeIf { it.isNotBlank() }
                ?: ""
            if (isRewardUnlocked && rewardValue.isNotBlank()) {
              val isLink = com.example.data.RewardPromoRtdbSync.isSafeHttpLink(rewardValue)
              Text(
                text = rewardValue,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = ClipNestText,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = {
                    clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(rewardValue))
                    copiedReward = true
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = ClipNestApproveGreen),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                  Text(if (copiedReward) "Copied!" else "Copy Reward", color = Color.White, fontWeight = FontWeight.Bold)
                }
                if (isLink) {
                  androidx.compose.material3.OutlinedButton(
                    onClick = {
                      runCatching {
                        context.startActivity(
                          android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(rewardValue.trim()),
                          ),
                        )
                      }
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ClipNestApproveGreen),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                  ) {
                    Text("Open Link", color = ClipNestApproveGreen, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
