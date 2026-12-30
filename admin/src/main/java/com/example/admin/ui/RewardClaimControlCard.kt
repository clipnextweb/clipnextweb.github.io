package com.example.admin.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.admin.data.RewardClaimControlConfig
import com.example.admin.data.RewardClaimControlLocalCache
import java.text.NumberFormat
import java.util.Locale

private val RewardCtrlPrimary = Color(0xFF1877F2)
private val RewardCtrlTeal = Color(0xFF0F766E)
private val RewardCtrlTealBgLight = Color(0xFFCCFBF1)
private val RewardCtrlTealBgDark = Color(0xFF10312E)

private val FollowerQuickPresets = listOf(0L, 10L, 50L, 100L, 500L, 1_000L)

@Composable
fun RewardClaimControlCard(
  savedConfig: RewardClaimControlConfig,
  isDarkMode: Boolean,
  onSaveConfig: (RewardClaimControlConfig, (Result<Unit>) -> Unit) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardColor = if (isDarkMode) Color(0xFF181C24) else Color(0xFFF0F2F5)
  val innerSurface = if (isDarkMode) Color(0xFF0E1117) else Color(0xFFFFFFFF)
  val textColor = if (isDarkMode) Color(0xFFF0F2F5) else Color(0xFF050505)
  val mutedColor = if (isDarkMode) Color(0xFF9EA6B2) else Color(0xFF65676B)
  val dividerColor = if (isDarkMode) Color(0xFF2B313C) else Color(0xFFCED0D4)
  val accentBg = if (isDarkMode) RewardCtrlTealBgDark else RewardCtrlTealBgLight

  var isExpanded by remember { mutableStateOf(false) }
  var minFollowersInput by remember { mutableStateOf(savedConfig.minFollowersToJoin.toString()) }
  var termsInput by remember { mutableStateOf(savedConfig.editProfileTermsText) }
  var isSaving by remember { mutableStateOf(false) }

  LaunchedEffect(savedConfig.updatedAt, savedConfig.minFollowersToJoin, savedConfig.editProfileTermsText) {
    minFollowersInput = savedConfig.minFollowersToJoin.toString()
    termsInput = savedConfig.editProfileTermsText
  }

  val parsedFollowers =
    minFollowersInput.trim().toLongOrNull()
      ?.coerceIn(
        RewardClaimControlLocalCache.MIN_FOLLOWERS_TO_JOIN,
        RewardClaimControlLocalCache.MAX_FOLLOWERS_TO_JOIN,
      )
  val numberFormatter = remember { NumberFormat.getIntegerInstance(Locale.US) }
  val summaryText =
    if (savedConfig.minFollowersToJoin == 0L) {
      "Group entry: 0+ followers (open to all) • Terms synced"
    } else {
      "Group entry: ${numberFormatter.format(savedConfig.minFollowersToJoin)}+ followers • Terms synced"
    }

  val fieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedBorderColor = RewardCtrlTeal,
      unfocusedBorderColor = dividerColor,
      focusedTextColor = textColor,
      unfocusedTextColor = textColor,
      focusedLabelColor = RewardCtrlTeal,
      unfocusedLabelColor = mutedColor,
      focusedContainerColor = innerSurface,
      unfocusedContainerColor = innerSurface,
    )

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_reward_claim_control_card"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clickable { isExpanded = !isExpanded }
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag("admin_reward_claim_control_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(42.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(accentBg),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.VerifiedUser,
            contentDescription = "Reward Claim & Terms Control",
            tint = RewardCtrlTeal,
            modifier = Modifier.size(22.dp),
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Reward Claim & Profile Terms",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = textColor,
          )
          Text(
            text = summaryText,
            style = MaterialTheme.typography.bodySmall,
            color = mutedColor,
          )
        }
        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = if (isExpanded) "Collapse" else "Expand",
          tint = mutedColor,
          modifier = Modifier.size(24.dp),
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          HorizontalDivider(color = dividerColor)

          // Section 1: Minimum Followers for Group Entry
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.GroupAdd,
                contentDescription = null,
                tint = RewardCtrlTeal,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Minimum Followers to Enter Group",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = textColor,
              )
            }
            Text(
              text =
                "Set any number from 0 upward. Users with this many followers (or more) can enter Group D right away. At 1,000+ followers, normal D/C/B/A grouping applies.",
              style = MaterialTheme.typography.bodySmall,
              color = mutedColor,
            )
            OutlinedTextField(
              value = minFollowersInput,
              onValueChange = { raw ->
                val digitsOnly = raw.filter { it.isDigit() }.take(9)
                minFollowersInput = digitsOnly
              },
              label = { Text("Required Followers (0 = Everyone)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              colors = fieldColors,
              modifier = Modifier.fillMaxWidth().testTag("admin_min_followers_input"),
            )
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FollowerQuickPresets.forEach { preset ->
                val selected = parsedFollowers == preset
                FilterChip(
                  selected = selected,
                  onClick = { minFollowersInput = preset.toString() },
                  label = {
                    Text(
                      text = if (preset == 0L) "0 (All)" else numberFormatter.format(preset),
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    )
                  },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = accentBg,
                      selectedLabelColor = RewardCtrlTeal,
                    ),
                  modifier = Modifier.heightIn(min = 48.dp).testTag("admin_min_followers_preset_$preset"),
                )
              }
            }
          }

          HorizontalDivider(color = dividerColor)

          // Section 2: Edit Profile Terms & Conditions
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Description,
                  contentDescription = null,
                  tint = RewardCtrlPrimary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Edit Profile Terms & Conditions",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = textColor,
                )
              }
              Text(
                text = "${termsInput.length}/${RewardClaimControlLocalCache.MAX_TERMS_LENGTH}",
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
              )
            }
            Text(
              text =
                "Write the Terms & Conditions shown in Step 6 of Edit Profile. Saving updates the User App and Website automatically.",
              style = MaterialTheme.typography.bodySmall,
              color = mutedColor,
            )
            OutlinedTextField(
              value = termsInput,
              onValueChange = { raw ->
                if (raw.length <= RewardClaimControlLocalCache.MAX_TERMS_LENGTH) {
                  termsInput = raw
                }
              },
              label = { Text("Terms & Conditions Text") },
              minLines = 5,
              maxLines = 12,
              colors = fieldColors,
              modifier = Modifier.fillMaxWidth().testTag("admin_edit_profile_terms_input"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = {
                termsInput = RewardClaimControlLocalCache.DEFAULT_TERMS_TEXT
                onShowMessage("Default terms restored (tap Save & Sync to apply).")
              },
              enabled = !isSaving,
              border = BorderStroke(1.dp, dividerColor),
              modifier = Modifier.heightIn(min = 48.dp).testTag("admin_reward_claim_reset_terms_btn"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Restore,
                contentDescription = "Reset Terms",
                tint = textColor,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Reset", color = textColor)
            }

            Button(
              onClick = {
                val safeFollowers = minFollowersInput.trim().toLongOrNull()
                if (safeFollowers == null || safeFollowers < 0L) {
                  onShowMessage("Enter a valid follower number (0 or higher).")
                  return@Button
                }
                val cleanTerms = termsInput.trim()
                if (cleanTerms.isEmpty()) {
                  onShowMessage("Terms & Conditions text cannot be empty.")
                  return@Button
                }
                isSaving = true
                val next =
                  RewardClaimControlConfig(
                    minFollowersToJoin = safeFollowers,
                    editProfileTermsText = cleanTerms,
                    updatedAt = System.currentTimeMillis(),
                  ).sanitized()
                onSaveConfig(next) { result ->
                  isSaving = false
                  result.fold(
                    onSuccess = {
                      onShowMessage(
                        if (next.minFollowersToJoin == 0L) {
                          "Saved! Group entry open (0+ followers) & Terms updated."
                        } else {
                          "Saved! Group entry set to ${numberFormatter.format(next.minFollowersToJoin)}+ followers & Terms updated."
                        }
                      )
                    },
                    onFailure = { err ->
                      onShowMessage("Failed saving control: ${err.localizedMessage ?: "Unknown error"}")
                    },
                  )
                }
              },
              enabled = !isSaving,
              colors = ButtonDefaults.buttonColors(containerColor = RewardCtrlTeal, contentColor = Color.White),
              modifier = Modifier.weight(1f).height(48.dp).testTag("admin_reward_claim_save_btn"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Save,
                contentDescription = "Save & Sync",
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(if (isSaving) "Saving..." else "Save & Sync", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}
