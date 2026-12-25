package com.example.admin.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.admin.R
import com.example.admin.data.AdminVideoPromoteValidator
import com.example.admin.data.PromotedVideoItem
import java.util.UUID

private val PromotePrimary = Color(0xFF1877F2)
private val PromoteSuccess = Color(0xFF15803D)
private val PromoteDanger = Color(0xFFDC2626)

@Composable
fun VideoPromoteCard(
  savedItems: List<PromotedVideoItem>,
  isDarkMode: Boolean,
  onSavePromotedVideos: (List<PromotedVideoItem>, (Result<Unit>) -> Unit) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardColor = if (isDarkMode) Color(0xFF181C24) else Color(0xFFF0F2F5)
  val innerSurface = if (isDarkMode) Color(0xFF0E1117) else Color(0xFFFFFFFF)
  val textColor = if (isDarkMode) Color(0xFFF0F2F5) else Color(0xFF050505)
  val mutedColor = if (isDarkMode) Color(0xFF9EA6B2) else Color(0xFF65676B)
  val dividerColor = if (isDarkMode) Color(0xFF2B313C) else Color(0xFFCED0D4)
  val primaryTint = if (isDarkMode) Color(0xFF1B2E4B) else Color(0xFFE7F3FF)

  var isExpanded by remember { mutableStateOf(false) }
  val draftItems =
    remember(savedItems) {
      mutableStateListOf<PromotedVideoItem>().apply { addAll(savedItems) }
    }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_video_promote_card"),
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
            .testTag("admin_video_promote_header"),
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
            color = primaryTint,
            modifier = Modifier.size(42.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.TrendingUp,
                contentDescription = null,
                tint = PromotePrimary,
                modifier = Modifier.size(21.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.video_promote_card_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            Text(
              text =
                if (savedItems.isEmpty()) {
                  "০টি ভিডিও প্রমোট • + বাটনে চাপ দিয়ে লিংক বক্স তৈরি করুন"
                } else {
                  "${savedItems.size}টি প্রমোটেড ভিডিও • সবার ফিডে নরমাল ভিডিওর মতো চলছে"
                },
              style = MaterialTheme.typography.labelSmall,
              color = if (savedItems.isEmpty()) mutedColor else PromotePrimary,
            )
          }
        }

        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = "Expand Video Promote",
          tint = PromotePrimary,
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = dividerColor)

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(
              modifier = Modifier.weight(1f).padding(end = 10.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = "প্রমোট ভিডিও লিংক বক্স (${draftItems.size}টি)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = textColor,
              )
              Text(
                text = stringResource(R.string.video_promote_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
              )
            }

            Button(
              onClick = {
                draftItems.add(
                  PromotedVideoItem(
                    id = "promo_${UUID.randomUUID().toString().take(8)}",
                    videoLink = "",
                    createdAtMs = System.currentTimeMillis(),
                  )
                )
              },
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = PromotePrimary),
              modifier = Modifier.height(48.dp).testTag("admin_video_promote_add_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "নতুন প্রমোট বক্স যোগ করুন",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "বক্স (+)",
                color = Color.White,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          if (draftItems.isEmpty()) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = innerSurface,
              border = BorderStroke(1.dp, dividerColor),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  "এখনো কোনো বক্স নেই। উপরের + বাটনে যতবার চাপ দেবেন ততটি বক্স তৈরি হবে। প্রতিটি বক্সে ইউজারের ভিডিও লিংক দিলে তা সবার ফিডে সাধারণ ভিডিওর মতো প্রমোট হবে।",
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
                modifier = Modifier.padding(14.dp),
              )
            }
          } else {
            draftItems.forEachIndexed { index, item ->
              PromotedVideoBoxRow(
                index = index,
                item = item,
                innerSurface = innerSurface,
                textColor = textColor,
                mutedColor = mutedColor,
                dividerColor = dividerColor,
                primaryTint = primaryTint,
                onLinkChange = { newLink ->
                  val ytId = AdminVideoPromoteValidator.extractYouTubeVideoId(newLink)
                  val postId = AdminVideoPromoteValidator.extractPostId(newLink)
                  draftItems[index] =
                    item.copy(
                      videoLink = newLink,
                      youtubeVideoId = ytId,
                      postId = postId,
                    )
                },
                onDelete = {
                  draftItems.removeAt(index)
                },
              )
            }
          }

          Button(
            onClick = {
              val invalidIdx =
                draftItems.indexOfFirst { !AdminVideoPromoteValidator.isValidVideoLink(it.videoLink) }
              if (invalidIdx >= 0) {
                onShowMessage(
                  "বক্স #${invalidIdx + 1}-এ সঠিক ইউজার ভিডিও বা এম্বেড লিংক দিন (অথবা বক্সটি ডিলিট করুন)"
                )
                return@Button
              }
              val cleanItems = AdminVideoPromoteValidator.sanitize(draftItems)
              onSavePromotedVideos(cleanItems) { result ->
                if (result.isSuccess) {
                  onShowMessage(
                    if (cleanItems.isEmpty()) {
                      "সেভ হয়েছে: সব প্রমোট লিংক মুছে ফেলা হয়েছে"
                    } else {
                      "সেভ হয়েছে: ${cleanItems.size}টি ভিডিও সবার ফিডে নরমাল ভিডিওর মতো প্রমোট হচ্ছে"
                    }
                  )
                } else {
                  onShowMessage("লোকালে সেভ হয়েছে (Firebase সিঙ্ক ত্রুটি)")
                }
              }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PromotePrimary),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_video_promote_save_button"),
          ) {
            Text(
              text =
                if (draftItems.isEmpty()) {
                  "সেভ করুন (Clear Promote)"
                } else {
                  "সেভ করুন (${draftItems.size}টি প্রমোট)"
                },
              color = Color.White,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PromotedVideoBoxRow(
  index: Int,
  item: PromotedVideoItem,
  innerSurface: Color,
  textColor: Color,
  mutedColor: Color,
  dividerColor: Color,
  primaryTint: Color,
  onLinkChange: (String) -> Unit,
  onDelete: () -> Unit,
) {
  val detectedVideoId =
    remember(item.videoLink) { AdminVideoPromoteValidator.extractYouTubeVideoId(item.videoLink) }
  val detectedPostId =
    remember(item.videoLink) { AdminVideoPromoteValidator.extractPostId(item.videoLink) }
  val isValid =
    remember(item.videoLink) { AdminVideoPromoteValidator.isValidVideoLink(item.videoLink) }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = innerSurface,
    border = BorderStroke(1.dp, dividerColor),
    modifier = Modifier.fillMaxWidth().testTag("admin_video_promote_box_$index"),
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
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(shape = RoundedCornerShape(6.dp), color = primaryTint) {
            Text(
              text = "বক্স #${index + 1}",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = PromotePrimary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
          Text(
            text =
              when {
                detectedVideoId.isNotBlank() -> "ID: $detectedVideoId"
                detectedPostId.isNotBlank() -> "Post: $detectedPostId"
                item.videoLink.isBlank() -> "লিংক পেস্ট করুন"
                isValid -> "লিংক প্রস্তুত"
                else -> "বৈধ ভিডিও লিংক দিন"
              },
            style = MaterialTheme.typography.labelSmall,
            color = if (isValid) PromoteSuccess else mutedColor,
          )
        }

        IconButton(
          onClick = onDelete,
          modifier = Modifier.size(48.dp).testTag("admin_video_promote_delete_$index"),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete Video Promote box",
            tint = PromoteDanger,
          )
        }
      }

      OutlinedTextField(
        value = item.videoLink,
        onValueChange = { if (it.length <= 400) onLinkChange(it) },
        label = { Text("ইউজারের ভিডিও / এম্বেড লিংক") },
        placeholder = { Text("https://youtube.com/watch?v=... বা Shorts/Embed লিংক") },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Link,
            contentDescription = null,
            tint = PromotePrimary,
          )
        },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor = innerSurface,
            unfocusedContainerColor = innerSurface,
            focusedBorderColor = PromotePrimary,
            unfocusedBorderColor = dividerColor,
            focusedTextColor = textColor,
            unfocusedTextColor = textColor,
          ),
        modifier = Modifier.fillMaxWidth().testTag("admin_video_promote_input_$index"),
      )
    }
  }
}
