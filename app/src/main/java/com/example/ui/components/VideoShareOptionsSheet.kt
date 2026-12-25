package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Copyright
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ContentIssueType
import com.example.data.VideoPost
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestBadge
import com.example.ui.theme.ClipNestDivider
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestPrimaryLight
import com.example.ui.theme.ClipNestSecondary
import com.example.ui.theme.ClipNestText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoShareOptionsSheet(
  post: VideoPost,
  onDismiss: () -> Unit,
  onShareViaSystem: (VideoPost) -> Unit,
  onCopyLink: (VideoPost) -> Unit,
  onSubmitIssue: (
    post: VideoPost,
    issueType: ContentIssueType,
    reason: String,
    onDone: () -> Unit,
    onError: (String) -> Unit,
  ) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedIssue by remember(post.id) { mutableStateOf<ContentIssueType?>(null) }
  var reasonText by remember(post.id) { mutableStateOf("") }
  var isSubmitting by remember(post.id) { mutableStateOf(false) }
  var errorText by remember(post.id) { mutableStateOf<String?>(null) }

  val copyrightPresets =
    remember {
      listOf("Unauthorized re-upload", "My original video / DMCA", "Audio or music copyright")
    }
  val reportPresets =
    remember {
      listOf("Spam or misleading", "Harmful or abusive", "Broken video / Scam link")
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = ClipNestBackground,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp)
          .navigationBarsPadding()
          .testTag("video_share_options_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Share & Clip Options",
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
          color = ClipNestText,
        )
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close", tint = ClipNestMuted)
        }
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = ClipNestSecondary,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AsyncImage(
            model = post.thumbnailUrl(),
            contentDescription = post.caption,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width = 72.dp, height = 46.dp).clip(RoundedCornerShape(8.dp)),
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = post.caption.ifBlank { "Shared YouTube Clip" },
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = ClipNestText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = post.authorName,
              style = MaterialTheme.typography.labelSmall,
              color = ClipNestMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = {
            onShareViaSystem(post)
            onDismiss()
          },
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ClipNestPrimary),
          modifier = Modifier.weight(1f).height(46.dp).testTag("share_sheet_system_share_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Share Clip", color = Color.White, fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
          onClick = {
            onCopyLink(post)
            onDismiss()
          },
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, ClipNestDivider),
          modifier = Modifier.weight(1f).height(46.dp).testTag("share_sheet_copy_link_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.ContentCopy,
            contentDescription = null,
            tint = ClipNestText,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Copy Link", color = ClipNestText, fontWeight = FontWeight.SemiBold)
        }
      }

      HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)

      Text(
        text = "Copyright & Report",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = ClipNestMuted,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val isCopyrightSelected = selectedIssue == ContentIssueType.COPYRIGHT
        val isReportSelected = selectedIssue == ContentIssueType.REPORT

        OutlinedButton(
          onClick = {
            selectedIssue =
              if (isCopyrightSelected) null else ContentIssueType.COPYRIGHT
            errorText = null
          },
          shape = RoundedCornerShape(12.dp),
          border =
            BorderStroke(
              width = if (isCopyrightSelected) 1.6.dp else 1.dp,
              color = if (isCopyrightSelected) ClipNestPrimary else ClipNestDivider,
            ),
          colors =
            ButtonDefaults.outlinedButtonColors(
              containerColor =
                if (isCopyrightSelected) ClipNestPrimaryLight else ClipNestSecondary,
            ),
          modifier = Modifier.weight(1f).height(46.dp).testTag("share_sheet_copyright_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Copyright,
            contentDescription = null,
            tint = if (isCopyrightSelected) ClipNestPrimary else ClipNestText,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Copyright",
            color = if (isCopyrightSelected) ClipNestPrimary else ClipNestText,
            fontWeight = FontWeight.Bold,
          )
        }

        OutlinedButton(
          onClick = {
            selectedIssue =
              if (isReportSelected) null else ContentIssueType.REPORT
            errorText = null
          },
          shape = RoundedCornerShape(12.dp),
          border =
            BorderStroke(
              width = if (isReportSelected) 1.6.dp else 1.dp,
              color = if (isReportSelected) ClipNestBadge else ClipNestDivider,
            ),
          colors =
            ButtonDefaults.outlinedButtonColors(
              containerColor =
                if (isReportSelected) ClipNestBadge.copy(alpha = 0.12f) else ClipNestSecondary,
            ),
          modifier = Modifier.weight(1f).height(46.dp).testTag("share_sheet_report_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Flag,
            contentDescription = null,
            tint = ClipNestBadge,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Report",
            color = ClipNestBadge,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      AnimatedVisibility(visible = selectedIssue != null) {
        val activeIssue = selectedIssue ?: ContentIssueType.REPORT
        val isCopyright = activeIssue == ContentIssueType.COPYRIGHT
        val accentColor = if (isCopyright) ClipNestPrimary else ClipNestBadge
        val presets = if (isCopyright) copyrightPresets else reportPresets

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = ClipNestSecondary,
          border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("share_sheet_reason_box"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text =
                if (isCopyright) "Copyright Claim Reason"
                else "Report Video Reason",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
              color = accentColor,
            )

            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              presets.forEach { preset ->
                val selected = reasonText.trim().equals(preset, ignoreCase = true)
                FilterChip(
                  selected = selected,
                  onClick = {
                    reasonText = preset
                    errorText = null
                  },
                  label = { Text(preset) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = accentColor.copy(alpha = 0.15f),
                      selectedLabelColor = accentColor,
                      containerColor = ClipNestBackground,
                      labelColor = ClipNestMuted,
                    ),
                )
              }
            }

            OutlinedTextField(
              value = reasonText,
              onValueChange = {
                if (it.length <= 1000) reasonText = it
                errorText = null
              },
              label = {
                Text(
                  if (isCopyright) "Explain copyright reason"
                  else "Explain why you are reporting this video",
                )
              },
              placeholder = {
                Text(
                  if (isCopyright) "Describe ownership / copyright violation details..."
                  else "Write the reason for reporting this video...",
                )
              },
              minLines = 3,
              maxLines = 6,
              shape = RoundedCornerShape(12.dp),
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = accentColor,
                  unfocusedBorderColor = ClipNestDivider,
                  focusedContainerColor = ClipNestBackground,
                  unfocusedContainerColor = ClipNestBackground,
                ),
              modifier = Modifier.fillMaxWidth().testTag("share_sheet_reason_input"),
            )

            if (!errorText.isNullOrBlank()) {
              Text(
                text = errorText!!,
                style = MaterialTheme.typography.bodySmall,
                color = ClipNestBadge,
              )
            }

            Button(
              onClick = {
                if (reasonText.trim().length < 3) {
                  errorText = "Please enter the reason in the box above."
                  return@Button
                }
                isSubmitting = true
                onSubmitIssue(
                  post,
                  activeIssue,
                  reasonText,
                  {
                    isSubmitting = false
                    onDismiss()
                  },
                  { err ->
                    isSubmitting = false
                    errorText = err
                  },
                )
              },
              enabled = !isSubmitting,
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = accentColor),
              modifier = Modifier.fillMaxWidth().height(46.dp).testTag("share_sheet_submit_issue_btn"),
            ) {
              if (isSubmitting) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  color = Color.White,
                  strokeWidth = 2.dp,
                )
              } else {
                Text(
                  text = if (isCopyright) "Submit Copyright Claim" else "Submit Report",
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }
    }
  }
}
