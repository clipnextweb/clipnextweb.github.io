package com.example.admin.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.R
import com.example.admin.data.AdminModerationActionState
import com.example.admin.data.AdminModerationTarget
import com.example.admin.data.AdminModerationValidator
import com.example.admin.data.AdminReportedVideoItem

private val ReportDanger = Color(0xFFDC2626)
private val ReportWarning = Color(0xFFD97706)
private val ReportPrimary = Color(0xFF1877F2)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoReportDeleteIdCard(
  reportedVideos: List<AdminReportedVideoItem>,
  moderationState: AdminModerationActionState,
  isDarkMode: Boolean,
  onRefreshReports: () -> Unit,
  onApplyModeration: (AdminModerationTarget, (Result<String>) -> Unit) -> Unit,
  onRestoreEntry: (category: String, id: String, (Result<Unit>) -> Unit) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardColor = if (isDarkMode) Color(0xFF181C24) else Color(0xFFF0F2F5)
  val innerSurface = if (isDarkMode) Color(0xFF0E1117) else Color(0xFFFFFFFF)
  val textColor = if (isDarkMode) Color(0xFFF0F2F5) else Color(0xFF050505)
  val mutedColor = if (isDarkMode) Color(0xFF9EA6B2) else Color(0xFF65676B)
  val dividerColor = if (isDarkMode) Color(0xFF2B313C) else Color(0xFFCED0D4)
  val dangerTint = if (isDarkMode) Color(0xFF3A1619) else Color(0xFFFEE2E2)
  val primaryTint = if (isDarkMode) Color(0xFF1B2E4B) else Color(0xFFE7F3FF)

  var isExpanded by remember { mutableStateOf(false) }
  var selectedPostId by remember { mutableStateOf("") }
  var videoLinkText by remember { mutableStateOf("") }
  var userIdOrHandleText by remember { mutableStateOf("") }
  var reasonText by remember { mutableStateOf("") }

  var deleteVideoChecked by remember { mutableStateOf(true) }
  var deleteUserIdChecked by remember { mutableStateOf(false) }
  var deleteUserAdChecked by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }

  val extractedVideoId =
    remember(videoLinkText) { AdminModerationValidator.extractYouTubeVideoId(videoLinkText) }

  fun buildTarget(
    overrideVideo: Boolean = deleteVideoChecked,
    overrideUserId: Boolean = deleteUserIdChecked,
    overrideUserAd: Boolean = deleteUserAdChecked,
  ): AdminModerationTarget {
    val (parsedUid, parsedUsername) = AdminModerationValidator.parseUserInput(userIdOrHandleText)
    return AdminModerationTarget(
      postId = selectedPostId.trim(),
      youtubeUrl = videoLinkText.trim(),
      targetUserId = parsedUid,
      targetUsername = parsedUsername,
      reason = reasonText.trim(),
      deleteVideo = overrideVideo,
      deleteUserId = overrideUserId,
      deleteUserAd = overrideUserAd,
    )
  }

  fun submitTarget(target: AdminModerationTarget) {
    val err = AdminModerationValidator.validate(target)
    if (err != null) {
      onShowMessage(err)
      return
    }
    isSubmitting = true
    onApplyModeration(target) { result ->
      isSubmitting = false
      result
        .onSuccess { msg ->
          onShowMessage(msg)
          selectedPostId = ""
          videoLinkText = ""
          userIdOrHandleText = ""
          reasonText = ""
          deleteUserIdChecked = false
          deleteUserAdChecked = false
        }
        .onFailure { error ->
          onShowMessage(error.localizedMessage ?: "ডিলিট করতে সমস্যা হয়েছে")
        }
    }
  }

  val fieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedContainerColor = innerSurface,
      unfocusedContainerColor = innerSurface,
      focusedBorderColor = ReportDanger,
      unfocusedBorderColor = dividerColor,
    )

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_report_delete_id_card"),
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
            .testTag("admin_report_delete_id_header"),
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
            color = dangerTint,
            modifier = Modifier.size(42.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Gavel,
                contentDescription = null,
                tint = ReportDanger,
                modifier = Modifier.size(21.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.report_delete_card_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            Text(
              text =
                "রিপোর্ট: ${reportedVideos.size}টি • ডিলিট অ্যাকশন: ${moderationState.totalCount}টি",
              style = MaterialTheme.typography.labelSmall,
              color = if (reportedVideos.isNotEmpty()) ReportDanger else mutedColor,
            )
          }
        }

        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = "Expand Report Delete ID Card",
          tint = ReportDanger,
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = dividerColor)

          Text(
            text = stringResource(R.string.report_delete_card_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = mutedColor,
          )

          // 1. Incoming Reported Videos Section (Shows Video Link & User ID)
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
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.ReportProblem,
                    contentDescription = null,
                    tint = ReportWarning,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "রিপোর্ট করা ভিডিও তালিকা (${reportedVideos.size})",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = textColor,
                  )
                }
                IconButton(
                  onClick = onRefreshReports,
                  modifier = Modifier.size(40.dp).testTag("admin_report_refresh_btn"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh reports",
                    tint = ReportPrimary,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }

              if (reportedVideos.isEmpty()) {
                Text(
                  text =
                    "কোনো নতুন রিপোর্ট নেই। চাইলে নিচে সরাসরি ভিডিও লিংক বা ইউজার আইডি বসিয়ে ডিলিট করতে পারবেন।",
                  style = MaterialTheme.typography.bodySmall,
                  color = mutedColor,
                )
              } else {
                reportedVideos.take(6).forEach { report ->
                  val isSelected = selectedPostId.isNotBlank() && selectedPostId == report.postId
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) dangerTint.copy(alpha = 0.55f) else cardColor,
                    border =
                      BorderStroke(
                        1.dp,
                        if (isSelected) ReportDanger else dividerColor,
                      ),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                          selectedPostId = report.postId
                          videoLinkText = report.resolvedDisplayLink()
                          userIdOrHandleText =
                            report.postAuthorUsername
                              .takeIf { it.isNotBlank() }
                              ?.let { "@$it" }
                              ?: report.postAuthorId
                          if (reasonText.isBlank() && report.reporterReason.isNotBlank()) {
                            reasonText = report.reporterReason
                          }
                        }
                        .testTag("admin_reported_item_${report.postId}"),
                  ) {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(10.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                      ) {
                        Surface(
                          shape = RoundedCornerShape(6.dp),
                          color = dangerTint,
                        ) {
                          Text(
                            text = report.issueType,
                            style =
                              MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ReportDanger,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                          )
                        }
                        Text(
                          text =
                            if (isSelected) "সিলেক্টেড" else "সিলেক্ট করুন",
                          style =
                            MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                          color = if (isSelected) ReportDanger else ReportPrimary,
                        )
                      }
                      if (report.caption.isNotBlank()) {
                        Text(
                          text = report.caption,
                          style =
                            MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                          color = textColor,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      Text(
                        text = "ভিডিও লিংক: ${report.resolvedDisplayLink()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ReportPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text =
                          buildString {
                            append("ইউজার: ${report.postAuthorName}")
                            if (report.postAuthorUsername.isNotBlank()) {
                              append(" (@${report.postAuthorUsername})")
                            } else if (report.postAuthorId.isNotBlank()) {
                              append(" (ID: ${report.postAuthorId})")
                            }
                            if (report.hasUserAd) append(" • এড যুক্ত")
                          },
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      if (report.reporterReason.isNotBlank()) {
                        Text(
                          text = "রিপোর্ট কারণ: ${report.reporterReason}",
                          style = MaterialTheme.typography.labelSmall,
                          color = textColor,
                          maxLines = 2,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          // 2. Target Video Link Show / Input + User ID Input
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = innerSurface,
            border = BorderStroke(1.dp, dividerColor),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "টার্গেট ভিডিও লিংক ও ইউজার আইডি",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = textColor,
              )

              OutlinedTextField(
                value = videoLinkText,
                onValueChange = {
                  videoLinkText = it
                  if (it.isBlank()) selectedPostId = ""
                },
                label = { Text("ভিডিও লিংক শো / ইনপুট (Video Link)") },
                placeholder = { Text("https://youtube.com/watch?v=... বা shorts/...") },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = ReportPrimary,
                  )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().testTag("admin_moderation_video_link_input"),
              )

              if (videoLinkText.isNotBlank()) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = primaryTint,
                  modifier = Modifier.fillMaxWidth().testTag("admin_moderation_video_link_preview"),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Text(
                      text = "ভিডিও লিংকটি:",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = ReportPrimary,
                    )
                    Text(
                      text =
                        buildString {
                          append(videoLinkText.trim())
                          if (extractedVideoId.isNotBlank()) {
                            append(" (ID: $extractedVideoId)")
                          }
                        },
                      style = MaterialTheme.typography.bodySmall,
                      color = textColor,
                    )
                  }
                }
              }

              OutlinedTextField(
                value = userIdOrHandleText,
                onValueChange = { userIdOrHandleText = it },
                label = { Text("ইউজার আইডি / @username (User ID)") },
                placeholder = { Text("যেমন: @user123 বা Firebase User ID") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().testTag("admin_moderation_user_id_input"),
              )
            }
          }

          // 3. Reason Box ("কি কারণে ডিলিট করা হবে")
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
                text = "কি কারণে ডিলিট করা হবে (কারণ লিখুন)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = textColor,
              )

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(
                  "কপিরাইট ভায়োলেশন",
                  "নীতিমালা ভঙ্গ",
                  "স্প্যাম / ভুয়া লিংক",
                  "নিষিদ্ধ ইউজার এড",
                ).forEach { preset ->
                  FilterChip(
                    selected = reasonText.trim() == preset,
                    onClick = { reasonText = preset },
                    label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = dangerTint,
                        selectedLabelColor = ReportDanger,
                      ),
                  )
                }
              }

              OutlinedTextField(
                value = reasonText,
                onValueChange = { if (it.length <= 500) reasonText = it },
                label = { Text("ডিলিট করার কারণ লিখুন") },
                placeholder = {
                  Text("ইউজারকে দেখানোর জন্য পরিষ্কার কারণ লিখুন...")
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().testTag("admin_moderation_reason_input"),
              )
            }
          }

          // 4. Three Action Boxes (ভিডিও ডিলিট বক্স, ইউজার আইডি ডিলিট বক্স, ইউজার এড ডিলিট বক্স)
          Text(
            text = "৩টি ডিলিট বক্স (যেকোনো বক্স সেভ করলেই কার্যকর হবে)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = textColor,
          )

          ModerationActionBox(
            title = "১. ভিডিও ডিলিট বক্স (রিপোর্ট বক্স)",
            subtitle =
              if (videoLinkText.isNotBlank()) {
                "ডিলিট হবে ভিডিও লিংক: ${videoLinkText.trim()}"
              } else {
                "ভিডিওটি ইউজার ফিড, রিলস ও চ্যানেল থেকে সম্পূর্ণ ডিলিট হবে"
              },
            saveButtonText = "রিপোর্ট বক্স সেভ করুন",
            icon = Icons.Rounded.DeleteForever,
            checked = deleteVideoChecked,
            enabled = !isSubmitting,
            innerSurface = innerSurface,
            textColor = textColor,
            mutedColor = mutedColor,
            dividerColor = dividerColor,
            dangerTint = dangerTint,
            boxTestTag = "admin_box_delete_video",
            checkboxTestTag = "admin_checkbox_delete_video",
            saveTestTag = "admin_save_box_delete_video",
            onCheckedChange = { deleteVideoChecked = it },
            onSaveSingle = {
              submitTarget(
                buildTarget(
                  overrideVideo = true,
                  overrideUserId = false,
                  overrideUserAd = false,
                )
              )
            },
          )

          ModerationActionBox(
            title = "২. ইউজার আইডি ডিলিট বক্স (আইডি ডিলিট)",
            subtitle =
              if (userIdOrHandleText.isNotBlank()) {
                "ডিলিট হবে আইডি: ${userIdOrHandleText.trim()} (অ্যাকাউন্ট ও সব ভিডিও)"
              } else {
                "ইউজারের আইডি, প্রোফাইল ও অ্যাকাউন্ট সম্পূর্ণ ডিলিট হবে"
              },
            saveButtonText = "আইডি ডিলিট সেভ করুন",
            icon = Icons.Rounded.PersonOff,
            checked = deleteUserIdChecked,
            enabled = !isSubmitting,
            innerSurface = innerSurface,
            textColor = textColor,
            mutedColor = mutedColor,
            dividerColor = dividerColor,
            dangerTint = dangerTint,
            boxTestTag = "admin_box_delete_user_id",
            checkboxTestTag = "admin_checkbox_delete_user_id",
            saveTestTag = "admin_save_box_delete_user_id",
            onCheckedChange = { deleteUserIdChecked = it },
            onSaveSingle = {
              submitTarget(
                buildTarget(
                  overrideVideo = false,
                  overrideUserId = true,
                  overrideUserAd = false,
                )
              )
            },
          )

          ModerationActionBox(
            title = "৩. ইউজার এড ডিলিট বক্স (এড ডিলিট)",
            subtitle = "ইউজারের ভিডিও এড স্ক্রিপ্ট ও Monetag/Adsterra এড ডিলিট হবে",
            saveButtonText = "এড বক্স সেভ করুন",
            icon = Icons.Rounded.Block,
            checked = deleteUserAdChecked,
            enabled = !isSubmitting,
            innerSurface = innerSurface,
            textColor = textColor,
            mutedColor = mutedColor,
            dividerColor = dividerColor,
            dangerTint = dangerTint,
            boxTestTag = "admin_box_delete_user_ad",
            checkboxTestTag = "admin_checkbox_delete_user_ad",
            saveTestTag = "admin_save_box_delete_user_ad",
            onCheckedChange = { deleteUserAdChecked = it },
            onSaveSingle = {
              submitTarget(
                buildTarget(
                  overrideVideo = false,
                  overrideUserId = false,
                  overrideUserAd = true,
                )
              )
            },
          )

          Button(
            onClick = { submitTarget(buildTarget()) },
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ReportDanger),
            modifier =
              Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("admin_moderation_save_all_button"),
          ) {
            Text(
              text =
                if (isSubmitting) "প্রসেস হচ্ছে..." else "সিলেক্ট করা বক্সগুলো সেভ ও ডিলিট করুন",
              color = Color.White,
              fontWeight = FontWeight.Bold,
            )
          }

          // 5. Recent Moderation / Deleted History
          val history = moderationState.allSortedDesc()
          if (history.isNotEmpty()) {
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
                  text = "ডিলিট হিস্ট্রি (${history.size})",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = textColor,
                )
                history.take(8).forEach { item ->
                  val badgeLabel =
                    when (item.category) {
                      "VIDEO_DELETE" -> "ভিডিও ডিলিট"
                      "USER_DELETE" -> "আইডি ডিলিট"
                      else -> "এড ডিলিট"
                    }
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = cardColor,
                    border = BorderStroke(1.dp, dividerColor),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Column(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                      ) {
                        Text(
                          text = badgeLabel,
                          style =
                            MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                          color = ReportDanger,
                        )
                        val targetLabel =
                          listOfNotNull(
                            item.youtubeUrl.takeIf { it.isNotBlank() },
                            item.targetUsername.takeIf { it.isNotBlank() }?.let { "@$it" },
                            item.targetUserId.takeIf { it.isNotBlank() },
                            item.postId.takeIf { it.isNotBlank() },
                          ).joinToString(" • ")
                        if (targetLabel.isNotBlank()) {
                          Text(
                            text = targetLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                        if (item.reason.isNotBlank()) {
                          Text(
                            text = "কারণ: ${item.reason}",
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                      OutlinedButton(
                        onClick = {
                          onRestoreEntry(item.category, item.id) { res ->
                            if (res.isSuccess) {
                              onShowMessage("রিস্টোর করা হয়েছে")
                            } else {
                              onShowMessage("রিস্টোর ব্যর্থ হয়েছে")
                            }
                          }
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, dividerColor),
                        modifier = Modifier.height(38.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.Restore,
                          contentDescription = null,
                          tint = ReportPrimary,
                          modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                          text = "রিস্টোর",
                          style = MaterialTheme.typography.labelSmall,
                          color = ReportPrimary,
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

@Composable
private fun ModerationActionBox(
  title: String,
  subtitle: String,
  saveButtonText: String,
  icon: ImageVector,
  checked: Boolean,
  enabled: Boolean,
  innerSurface: Color,
  textColor: Color,
  mutedColor: Color,
  dividerColor: Color,
  dangerTint: Color,
  boxTestTag: String,
  checkboxTestTag: String,
  saveTestTag: String,
  onCheckedChange: (Boolean) -> Unit,
  onSaveSingle: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (checked) dangerTint.copy(alpha = 0.38f) else innerSurface,
    border = BorderStroke(1.2.dp, if (checked) ReportDanger else dividerColor),
    modifier = Modifier.fillMaxWidth().testTag(boxTestTag),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Checkbox(
          checked = checked,
          onCheckedChange = onCheckedChange,
          colors =
            CheckboxDefaults.colors(
              checkedColor = ReportDanger,
              checkmarkColor = Color.White,
            ),
          modifier = Modifier.testTag(checkboxTestTag),
        )
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = ReportDanger,
          modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = textColor,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = mutedColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      OutlinedButton(
        onClick = onSaveSingle,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, ReportDanger.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth().height(44.dp).testTag(saveTestTag),
      ) {
        Text(
          text = saveButtonText,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = ReportDanger,
        )
      }
    }
  }
}
