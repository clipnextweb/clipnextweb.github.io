package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import com.example.data.RewardPromoRtdbSync
import com.example.data.UserSecretReward
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GiftCardBg = Color(0xFFFFFBEB)
private val GiftCardBorder = Color(0xFFF59E0B)
private val GiftAccent = Color(0xFFB45309)

@Composable
fun SecretRewardPrivateCard(
  reward: UserSecretReward,
  onCopied: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (reward.rewardValue.isBlank()) return
  val clipboardManager = LocalClipboardManager.current
  val uriHandler = LocalUriHandler.current
  val isLink = remember(reward.rewardValue) { RewardPromoRtdbSync.isSafeHttpLink(reward.rewardValue) }
  val isVideoHttpLink =
    remember(reward.videoLink) {
      reward.videoLink.isNotBlank() && RewardPromoRtdbSync.isSafeHttpLink(reward.videoLink)
    }
  val dateText =
    remember(reward.updatedAtMs) {
      if (reward.updatedAtMs <= 0L) ""
      else SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date(reward.updatedAtMs))
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = GiftCardBg,
    border = BorderStroke(1.5.dp, GiftCardBorder),
    modifier = modifier.fillMaxWidth().testTag("profile_gift_reward_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(40.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFB45309)))),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.CardGiftcard,
            contentDescription = "Reward Gift",
            tint = Color.White,
            modifier = Modifier.size(22.dp),
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Gift Reward",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = Color(0xFF78350F),
          )
          Text(
            text =
              when {
                reward.videoLink.isNotBlank() && dateText.isNotBlank() -> "For your video • $dateText"
                reward.videoLink.isNotBlank() -> "For your video"
                dateText.isNotBlank() -> "Sent to you • $dateText"
                else -> "Thank you for sharing on ClipNest"
              },
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = GiftAccent,
          )
        }
      }

      if (reward.message.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color.White.copy(alpha = 0.85f),
          border = BorderStroke(1.dp, GiftCardBorder.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = reward.message,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF1F2937),
            modifier = Modifier.padding(10.dp),
          )
        }
      }

      if (reward.videoLink.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color.White.copy(alpha = 0.72f),
          border = BorderStroke(1.dp, GiftCardBorder.copy(alpha = 0.35f)),
          modifier =
            Modifier
              .fillMaxWidth()
              .then(
                if (isVideoHttpLink) {
                  Modifier.clickable {
                    runCatching { uriHandler.openUri(reward.videoLink.trim()) }
                  }
                } else {
                  Modifier
                }
              )
              .testTag("profile_gift_video_link_row"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Link,
              contentDescription = "Video link",
              tint = GiftAccent,
              modifier = Modifier.size(16.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Video",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = GiftAccent,
              )
              Text(
                text = reward.videoLink,
                style = MaterialTheme.typography.bodySmall,
                color = ClipNestText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = ClipNestBackground,
        border = BorderStroke(1.dp, GiftCardBorder.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = reward.rewardValue,
          style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
          color = ClipNestText,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = {
            clipboardManager.setText(AnnotatedString(reward.rewardValue))
            onCopied("Reward copied!")
          },
          border = BorderStroke(1.dp, GiftCardBorder),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_gift_copy_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.ContentCopy,
            contentDescription = "Copy Reward",
            tint = GiftAccent,
            modifier = Modifier.size(17.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Copy", color = GiftAccent, fontWeight = FontWeight.Bold)
        }

        if (isLink) {
          Button(
            onClick = {
              runCatching { uriHandler.openUri(reward.rewardValue.trim()) }
            },
            colors = ButtonDefaults.buttonColors(containerColor = GiftAccent, contentColor = Color.White),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_gift_open_btn"),
          ) {
            Icon(
              imageVector = Icons.Rounded.OpenInNew,
              contentDescription = "Open Reward Link",
              modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Open", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
