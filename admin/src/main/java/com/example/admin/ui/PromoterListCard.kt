package com.example.admin.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ScheduleSend
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.admin.data.AdminPromoterEntry
import com.example.admin.data.AdminPromoterSchedule
import com.example.admin.data.RewardScheduleTimeUtils
import com.example.admin.data.RewardSplitPlanner
import kotlinx.coroutines.delay

private val PromoterPrimary = Color(0xFF059669)
private val PromoterTintLight = Color(0xFFD1FAE5)
private val PromoterTintDark = Color(0xFF0F2D24)
private val PromoterBlue = Color(0xFF1877F2)

@Composable
fun PromoterListCard(
  promoters: List<AdminPromoterEntry>,
  schedule: AdminPromoterSchedule,
  isDarkMode: Boolean,
  onOpenScheduleTab: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardColor = if (isDarkMode) Color(0xFF181C24) else Color(0xFFF0F2F5)
  val innerSurface = if (isDarkMode) Color(0xFF0E1117) else Color(0xFFFFFFFF)
  val textColor = if (isDarkMode) Color(0xFFF0F2F5) else Color(0xFF050505)
  val mutedColor = if (isDarkMode) Color(0xFF9EA6B2) else Color(0xFF65676B)
  val dividerColor = if (isDarkMode) Color(0xFF2B313C) else Color(0xFFCED0D4)
  val tintBg = if (isDarkMode) PromoterTintDark else PromoterTintLight

  var isExpanded by remember { mutableStateOf(false) }
  var expandedPromoCode by remember { mutableStateOf<String?>(null) }
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

  LaunchedEffect(isExpanded, schedule.enabled, schedule.targetTimeMs) {
    if (!isExpanded || !schedule.isActive()) return@LaunchedEffect
    while (true) {
      nowMs = System.currentTimeMillis()
      delay(1_000L)
    }
  }

  val sortedPromoters =
    remember(promoters) {
      promoters.sortedWith(
        compareByDescending<AdminPromoterEntry> { it.effectiveReferralCount }
          .thenByDescending { it.updatedAtMs }
          .thenBy { it.promoCode },
      )
    }
  val dividedPreview =
    remember(sortedPromoters, schedule.splitCount) {
      RewardSplitPlanner.divideRanked(sortedPromoters, schedule.splitCount)
    }
  val bucketCount = remember(schedule.rewardBuckets) { schedule.rewardBuckets.count { it.isNotBlank() } }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_promoter_list_card"),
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
            .clickable { isExpanded = !isExpanded }
            .padding(vertical = 4.dp)
            .testTag("admin_promoter_list_header"),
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
            color = tintBg,
            modifier = Modifier.size(42.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Campaign,
                contentDescription = null,
                tint = PromoterPrimary,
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
                text = "Promoter List",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = textColor,
              )
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = PromoterPrimary.copy(alpha = 0.14f),
              ) {
                Text(
                  text = "${sortedPromoters.size} Promoters",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = PromoterPrimary,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
            Text(
              text = "Top referrers ranked serially • Manage rewards in Group Chat",
              style = MaterialTheme.typography.labelSmall,
              color = mutedColor,
            )
          }
        }
        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = if (isExpanded) "Collapse Promoter List" else "Expand Promoter List",
          tint = mutedColor,
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = dividerColor)

          // Live Schedule Summary + Quick Jump to Group Chat -> Promoter List tab
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = innerSurface,
            border = BorderStroke(1.dp, PromoterPrimary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              val isActive = schedule.isActive()
              val isUnlocked = schedule.isRewardUnlocked(nowMs)
              val statusColor =
                when {
                  !isActive -> mutedColor
                  isUnlocked -> PromoterPrimary
                  else -> PromoterBlue
                }
              val statusLabel =
                when {
                  !isActive -> "No active reward schedule"
                  isUnlocked -> "Reward LIVE now"
                  else -> "Countdown: ${RewardScheduleTimeUtils.formatCountdown(schedule.targetTimeMs - nowMs)}"
                }
              val splitLabel =
                if (schedule.splitCount >= 2) "${schedule.splitCount} parts" else "All mode"

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.LockClock,
                  contentDescription = null,
                  tint = statusColor,
                  modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = statusColor,
                  )
                  Text(
                    text = "Split: $splitLabel • $bucketCount reward link/code(s) saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedColor,
                  )
                }
              }

              Button(
                onClick = onOpenScheduleTab,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PromoterPrimary),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_promoter_open_schedule_btn"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ScheduleSend,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Schedule / Send Promoter Rewards",
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }

          // Ranked Promoter Leaderboard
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  Icons.Rounded.People,
                  contentDescription = null,
                  tint = PromoterPrimary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Promoters Serial List (${sortedPromoters.size})",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = textColor,
                )
              }

              if (sortedPromoters.isEmpty()) {
                Text(
                  text =
                    "No promoters registered yet. Users who pick Promoter or Both in Edit Profile will appear here automatically with their 4-char promo code.",
                  style = MaterialTheme.typography.bodySmall,
                  color = mutedColor,
                )
              } else {
                val bucketLookup =
                  buildMap {
                    dividedPreview.forEachIndexed { idx, list ->
                      list.forEach { put(it.promoCode, idx + 1) }
                    }
                  }
                sortedPromoters.forEachIndexed { index, entry ->
                  val partNum = bucketLookup[entry.promoCode] ?: 1
                  val isRowExpanded = expandedPromoCode == entry.promoCode
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cardColor,
                    border =
                      BorderStroke(
                        1.dp,
                        if (index == 0) PromoterPrimary.copy(alpha = 0.55f) else dividerColor,
                      ),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                          expandedPromoCode = if (isRowExpanded) null else entry.promoCode
                        }
                        .testTag("admin_promoter_row_${entry.promoCode}"),
                  ) {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(10.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        Box(
                          modifier =
                            Modifier
                              .size(32.dp)
                              .clip(CircleShape)
                              .background(
                                if (index == 0) PromoterPrimary else PromoterPrimary.copy(alpha = 0.16f),
                              ),
                          contentAlignment = Alignment.Center,
                        ) {
                          Text(
                            text = "#${index + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                            color = if (index == 0) Color.White else PromoterPrimary,
                          )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = entry.displayName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = textColor,
                          )
                          Text(
                            text =
                              buildString {
                                if (entry.username.isNotBlank()) append("@${entry.username}")
                                if (schedule.splitCount >= 2) {
                                  if (isNotEmpty()) append(" • ")
                                  append("Part $partNum")
                                }
                              }.ifBlank { entry.email.ifBlank { entry.workRole } },
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor,
                          )
                        }
                        Column(
                          horizontalAlignment = Alignment.End,
                          verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                          Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = tintBg,
                            border = BorderStroke(1.dp, PromoterPrimary.copy(alpha = 0.4f)),
                          ) {
                            Text(
                              text = entry.promoCode,
                              style =
                                MaterialTheme.typography.labelMedium.copy(
                                  fontWeight = FontWeight.Black,
                                  fontFamily = FontFamily.Monospace,
                                ),
                              color = PromoterPrimary,
                              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                          }
                          Text(
                            text = "${entry.effectiveReferralCount} joined",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (entry.effectiveReferralCount > 0) PromoterPrimary else mutedColor,
                          )
                        }
                      }

                      AnimatedVisibility(visible = isRowExpanded) {
                        Column(
                          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                          verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                          HorizontalDivider(color = dividerColor)
                          if (entry.referrals.isEmpty()) {
                            Text(
                              text = "No users have saved promo code ${entry.promoCode} yet.",
                              style = MaterialTheme.typography.labelSmall,
                              color = mutedColor,
                            )
                          } else {
                            entry.referrals.forEachIndexed { rIdx, ref ->
                              Text(
                                text =
                                  "${rIdx + 1}. ${ref.displayName}" +
                                    (if (ref.username.isNotBlank()) " (@${ref.username})" else ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor,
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
          }
        }
      }
    }
  }
}
