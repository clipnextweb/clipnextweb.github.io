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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.data.AdminGroupActivityUser
import com.example.admin.data.AdminPromoterEntry
import com.example.admin.data.AdminSecretRewardEntry
import com.example.admin.data.AdminViewerVideoItem
import com.example.admin.data.SecretRewardValidator
import com.example.admin.data.ViewerVideoMatcher
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SecretAmber = Color(0xFFB45309)
private val SecretAmberLight = Color(0xFFFEF3C7)
private val SecretAmberDark = Color(0xFF3A280A)
private val SecretDanger = Color(0xFFDC2626)

private data class SecretQuickUser(
  val userId: String,
  val label: String,
)

@Composable
fun SecretRewardCard(
  secretRewards: List<AdminSecretRewardEntry>,
  viewerListVideos: List<AdminViewerVideoItem> = emptyList(),
  groupActivityUsers: List<AdminGroupActivityUser> = emptyList(),
  promoters: List<AdminPromoterEntry> = emptyList(),
  isDarkMode: Boolean,
  isExpandedOverride: Boolean? = null,
  onExpandedChange: ((Boolean) -> Unit)? = null,
  prefillVideoLink: String = "",
  prefillTrigger: Int = 0,
  onSaveSecretReward: (AdminSecretRewardEntry, (Result<Unit>) -> Unit) -> Unit,
  onDeleteSecretReward: (String, (Result<Unit>) -> Unit) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardColor = if (isDarkMode) Color(0xFF181C24) else Color(0xFFF0F2F5)
  val innerSurface = if (isDarkMode) Color(0xFF0E1117) else Color(0xFFFFFFFF)
  val textColor = if (isDarkMode) Color(0xFFF0F2F5) else Color(0xFF050505)
  val mutedColor = if (isDarkMode) Color(0xFF9EA6B2) else Color(0xFF65676B)
  val dividerColor = if (isDarkMode) Color(0xFF2B313C) else Color(0xFFCED0D4)
  val amberTint = if (isDarkMode) SecretAmberDark else SecretAmberLight
  val accentColor = if (isDarkMode) Color(0xFFFBBF24) else SecretAmber
  val matchBg = if (isDarkMode) Color(0xFF0F2E1E) else Color(0xFFECFDF5)
  val matchFg = if (isDarkMode) Color(0xFF6EE7B7) else Color(0xFF047857)

  var internalExpanded by remember { mutableStateOf(false) }
  val isExpanded = isExpandedOverride ?: internalExpanded
  val setExpanded: (Boolean) -> Unit = { next ->
    internalExpanded = next
    onExpandedChange?.invoke(next)
  }

  var videoLinkInput by remember { mutableStateOf("") }
  var targetUserIdInput by remember { mutableStateOf("") }
  var rewardValueInput by remember { mutableStateOf("") }
  var messageInput by remember { mutableStateOf("") }
  var isSaving by remember { mutableStateOf(false) }
  var deletingKey by remember { mutableStateOf<String?>(null) }

  val numFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

  LaunchedEffect(prefillTrigger) {
    if (prefillTrigger > 0 && prefillVideoLink.isNotBlank()) {
      videoLinkInput = prefillVideoLink
      val match = ViewerVideoMatcher.findByVideoLink(viewerListVideos, prefillVideoLink)
      val uid = match?.bestUploaderId().orEmpty()
      if (uid.isNotBlank()) {
        targetUserIdInput = uid
      }
    }
  }

  val matchedVideo =
    remember(videoLinkInput, viewerListVideos) {
      ViewerVideoMatcher.findByVideoLink(viewerListVideos, videoLinkInput)
    }

  val quickUsers =
    remember(groupActivityUsers, promoters) {
      val seen = linkedMapOf<String, SecretQuickUser>()
      groupActivityUsers.forEach { u ->
        val id = u.userId.trim()
        if (id.isNotBlank() && id !in seen) {
          val label = u.displayName.ifBlank { u.username.ifBlank { id } }
          seen[id] = SecretQuickUser(userId = id, label = label)
        }
      }
      promoters.forEach { p ->
        val id = p.userId.trim()
        if (id.isNotBlank() && id !in seen) {
          val label = p.displayName.ifBlank { p.username.ifBlank { p.promoCode } }
          seen[id] = SecretQuickUser(userId = id, label = label)
        }
      }
      seen.values.take(15)
    }

  val dateFormatter = remember { SimpleDateFormat("MMM dd, hh:mm a", Locale.US) }

  val fieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedBorderColor = accentColor,
      unfocusedBorderColor = dividerColor,
      focusedTextColor = textColor,
      unfocusedTextColor = textColor,
      focusedLabelColor = accentColor,
      unfocusedLabelColor = mutedColor,
      focusedContainerColor = innerSurface,
      unfocusedContainerColor = innerSurface,
    )

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_secret_reward_card"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clickable { setExpanded(!isExpanded) }
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag("admin_secret_reward_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(42.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(amberTint),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.CardGiftcard,
            contentDescription = "Secret Reward",
            tint = accentColor,
            modifier = Modifier.size(22.dp),
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "Secret Reward",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            Icon(
              imageVector = Icons.Rounded.Lock,
              contentDescription = "Private",
              tint = accentColor,
              modifier = Modifier.size(15.dp),
            )
          }
          Text(
            text =
              if (secretRewards.isEmpty()) {
                "Send a private reward link or code to one specific user only"
              } else {
                "${secretRewards.size} private reward${if (secretRewards.size == 1) "" else "s"} active • Visible only to recipient"
              },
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
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          HorizontalDivider(color = dividerColor)

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = amberTint,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text =
                  "Admin-only privacy: Users never see Secret Reward or Viewer List. Only the matched uploader receives this reward as a quiet gift on their own profile.",
                style = MaterialTheme.typography.bodySmall,
                color = textColor,
              )
            }
          }

          OutlinedTextField(
            value = videoLinkInput,
            onValueChange = { raw ->
              if (raw.length <= AdminSecretRewardEntry.MAX_REWARD_VALUE_LEN) {
                videoLinkInput = raw
                val match = ViewerVideoMatcher.findByVideoLink(viewerListVideos, raw)
                val uid = match?.bestUploaderId().orEmpty()
                if (uid.isNotBlank()) {
                  targetUserIdInput = uid
                }
              }
            },
            label = { Text("Video Link (Optional — Auto-fills Uploader)") },
            placeholder = { Text("Paste link from Viewer List to find uploader") },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = "Video Link",
                tint = accentColor,
                modifier = Modifier.size(20.dp),
              )
            },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("admin_secret_reward_video_link_input"),
          )

          if (matchedVideo != null) {
            val mName = matchedVideo.authorName.ifBlank { matchedVideo.authorUsername.ifBlank { "Uploader" } }
            val mHandle =
              if (matchedVideo.authorUsername.isNotBlank()) " (@${matchedVideo.authorUsername.removePrefix("@")})"
              else ""
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = matchBg,
              border = BorderStroke(1.dp, matchFg.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth().testTag("admin_secret_reward_matched_banner"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = "Uploader Matched",
                  tint = matchFg,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Matched: $mName$mHandle • ${numFmt.format(matchedVideo.viewCount)} views",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = matchFg,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          } else if (videoLinkInput.isNotBlank()) {
            Text(
              text =
                if (viewerListVideos.isEmpty()) "Load Viewer List to auto-match video links, or enter Target User ID below."
                else "Video link not found in loaded Viewer List. You can still enter Target User ID below.",
              style = MaterialTheme.typography.labelSmall,
              color = mutedColor,
            )
          }

          OutlinedTextField(
            value = targetUserIdInput,
            onValueChange = { raw ->
              if (raw.length <= AdminSecretRewardEntry.MAX_USER_ID_LEN) {
                targetUserIdInput = raw
              }
            },
            label = { Text("Target User ID or @username") },
            placeholder = { Text("Auto-filled from video link or paste user ID") },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("admin_secret_reward_user_input"),
          )

          if (quickUsers.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "Quick Pick User",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = mutedColor,
              )
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                quickUsers.forEach { qu ->
                  val selected = SecretRewardValidator.normalizeTargetId(targetUserIdInput) == qu.userId
                  FilterChip(
                    selected = selected,
                    onClick = { targetUserIdInput = qu.userId },
                    label = {
                      Text(
                        text = qu.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                      )
                    },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = amberTint,
                        selectedLabelColor = accentColor,
                      ),
                    modifier = Modifier.heightIn(min = 48.dp),
                  )
                }
              }
            }
          }

          OutlinedTextField(
            value = rewardValueInput,
            onValueChange = { raw ->
              if (raw.length <= AdminSecretRewardEntry.MAX_REWARD_VALUE_LEN) {
                rewardValueInput = raw
              }
            },
            label = { Text("Reward Link or Code") },
            placeholder = { Text("https://... or redeem/gift code") },
            singleLine = false,
            minLines = 1,
            maxLines = 3,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("admin_secret_reward_value_input"),
          )

          OutlinedTextField(
            value = messageInput,
            onValueChange = { raw ->
              if (raw.length <= AdminSecretRewardEntry.MAX_MESSAGE_LEN) {
                messageInput = raw
              }
            },
            label = { Text("Message (Reason for reward)") },
            placeholder = { Text("Tell this user why they received this secret reward...") },
            minLines = 2,
            maxLines = 5,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("admin_secret_reward_message_input"),
          )

          Button(
            onClick = {
              val cleanId =
                SecretRewardValidator.normalizeTargetId(targetUserIdInput)
                  .ifBlank { matchedVideo?.bestUploaderId().orEmpty() }
              val cleanVideoLink = videoLinkInput.trim()
              val cleanReward = rewardValueInput.trim()
              val cleanMsg = messageInput.trim()
              if (cleanId.isBlank()) {
                onShowMessage("Please paste a matched Video Link or enter a Target User ID.")
                return@Button
              }
              if (cleanReward.isBlank()) {
                onShowMessage("Please enter a Reward link or code.")
                return@Button
              }
              val key = SecretRewardValidator.sanitizeFirebaseKey(cleanId)
              if (key.isBlank()) {
                onShowMessage("Invalid User ID.")
                return@Button
              }
              isSaving = true
              val entry =
                AdminSecretRewardEntry(
                  targetKey = key,
                  targetUserId = cleanId,
                  videoLink = cleanVideoLink,
                  rewardValue = cleanReward,
                  message = cleanMsg,
                  updatedAtMs = System.currentTimeMillis(),
                ).sanitized()
              onSaveSecretReward(entry) { result ->
                isSaving = false
                result.fold(
                  onSuccess = {
                    videoLinkInput = ""
                    targetUserIdInput = ""
                    rewardValueInput = ""
                    messageInput = ""
                    onShowMessage("Reward saved privately for ${entry.targetUserId}.")
                  },
                  onFailure = { err ->
                    onShowMessage("Failed sending secret reward: ${err.localizedMessage ?: "Unknown error"}")
                  },
                )
              }
            },
            enabled = !isSaving,
            colors = ButtonDefaults.buttonColors(containerColor = SecretAmber, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_secret_reward_save_btn"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Send,
              contentDescription = "Send Secret Reward",
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = if (isSaving) "Sending..." else "Save & Send Secret Reward",
              fontWeight = FontWeight.Bold,
            )
          }

          if (secretRewards.isNotEmpty()) {
            HorizontalDivider(color = dividerColor)
            Text(
              text = "Sent Secret Rewards (${secretRewards.size})",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = textColor,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              secretRewards.forEachIndexed { idx, item ->
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = innerSurface,
                  border = BorderStroke(1.dp, dividerColor),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                      Text(
                        text = item.targetUserId,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = item.rewardValue,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = textColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                      if (item.videoLink.isNotBlank()) {
                        Text(
                          text = "Video: ${item.videoLink}",
                          style = MaterialTheme.typography.labelSmall,
                          color = mutedColor,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      if (item.message.isNotBlank()) {
                        Text(
                          text = item.message,
                          style = MaterialTheme.typography.bodySmall,
                          color = mutedColor,
                          maxLines = 3,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      if (item.updatedAtMs > 0L) {
                        Text(
                          text = dateFormatter.format(Date(item.updatedAtMs)),
                          style = MaterialTheme.typography.labelSmall,
                          color = mutedColor,
                        )
                      }
                    }
                    IconButton(
                      onClick = {
                        videoLinkInput = item.videoLink
                        targetUserIdInput = item.targetUserId
                        rewardValueInput = item.rewardValue
                        messageInput = item.message
                      },
                      modifier = Modifier.size(48.dp).testTag("admin_secret_reward_edit_$idx"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit Secret Reward",
                        tint = textColor,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                    IconButton(
                      onClick = {
                        deletingKey = item.targetKey
                        onDeleteSecretReward(item.targetKey) { res ->
                          deletingKey = null
                          res.fold(
                            onSuccess = {
                              onShowMessage("Removed secret reward for ${item.targetUserId}.")
                            },
                            onFailure = { err ->
                              onShowMessage("Delete failed: ${err.localizedMessage ?: "Unknown error"}")
                            },
                          )
                        }
                      },
                      enabled = deletingKey != item.targetKey,
                      modifier = Modifier.size(48.dp).testTag("admin_secret_reward_del_$idx"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete Secret Reward",
                        tint = SecretDanger,
                        modifier = Modifier.size(20.dp),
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
