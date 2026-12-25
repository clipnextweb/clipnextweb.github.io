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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.admin.data.AdminDirectLinkValidator
import com.example.admin.data.DirectLinkAdItem
import java.util.UUID

private val DirectLinkPrimary = Color(0xFF0F766E)
private val DirectLinkTintDark = Color(0xFF10312E)
private val DirectLinkTintLight = Color(0xFFCCFBF1)
private val DirectLinkDanger = Color(0xFFDC2626)
private val DirectLinkSuccess = Color(0xFF15803D)

@Composable
fun DirectLinkCard(
  savedLinks: List<DirectLinkAdItem>,
  isDarkMode: Boolean,
  onSaveLinks: (List<DirectLinkAdItem>, (Result<Unit>) -> Unit) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardColor = if (isDarkMode) Color(0xFF181C24) else Color(0xFFF0F2F5)
  val innerSurface = if (isDarkMode) Color(0xFF0E1117) else Color(0xFFFFFFFF)
  val textColor = if (isDarkMode) Color(0xFFF0F2F5) else Color(0xFF050505)
  val mutedColor = if (isDarkMode) Color(0xFF9EA6B2) else Color(0xFF65676B)
  val dividerColor = if (isDarkMode) Color(0xFF2B313C) else Color(0xFFCED0D4)
  val accentTint = if (isDarkMode) DirectLinkTintDark else DirectLinkTintLight

  var isExpanded by remember { mutableStateOf(false) }
  val draftItems =
    remember(savedLinks) {
      mutableStateListOf<DirectLinkAdItem>().apply { addAll(savedLinks) }
    }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_direct_link_card"),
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
            .testTag("admin_direct_link_header"),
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
            color = accentTint,
            modifier = Modifier.size(42.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = DirectLinkPrimary,
                modifier = Modifier.size(21.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.direct_link_card_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            val activeCount = savedLinks.count { it.enabled }
            Text(
              text =
                if (savedLinks.isEmpty()) {
                  "০টি ডাইরেক্ট লিংক • + বাটনে চাপ দিয়ে বক্স যোগ করুন"
                } else {
                  "${activeCount}/${savedLinks.size}টি চালু • এড দেখে বোস্টে ব্যবহৃত হচ্ছে"
                },
              style = MaterialTheme.typography.labelSmall,
              color = if (activeCount == 0) mutedColor else DirectLinkPrimary,
            )
          }
        }
        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = "Expand Direct Link",
          tint = DirectLinkPrimary,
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
                text = "ডাইরেক্ট লিংক বক্স (${draftItems.size}টি)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = textColor,
              )
              Text(
                text = stringResource(R.string.direct_link_card_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
              )
            }

            Button(
              onClick = {
                draftItems.add(
                  DirectLinkAdItem(
                    id = "dl_${UUID.randomUUID().toString().take(8)}",
                    title = "Direct Link #${draftItems.size + 1}",
                    url = "",
                    enabled = true,
                    createdAtMs = System.currentTimeMillis(),
                  )
                )
              },
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = DirectLinkPrimary),
              modifier = Modifier.height(48.dp).testTag("admin_direct_link_add_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "নতুন ডাইরেক্ট লিংক বক্স যোগ করুন",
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
                  "এখনো কোনো ডাইরেক্ট লিংক নেই। উপরের + বাটনে চাপ দিয়ে যেকোনো এড কোম্পানির (Adsterra, Monetag ইত্যাদি) https:// ডাইরেক্ট লিংক সেভ করুন।",
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
                modifier = Modifier.padding(14.dp),
              )
            }
          } else {
            draftItems.forEachIndexed { index, item ->
              DirectLinkBoxRow(
                index = index,
                item = item,
                innerSurface = innerSurface,
                textColor = textColor,
                mutedColor = mutedColor,
                dividerColor = dividerColor,
                accentTint = accentTint,
                onTitleChange = { newTitle ->
                  draftItems[index] = item.copy(title = newTitle)
                },
                onUrlChange = { newUrl ->
                  draftItems[index] = item.copy(url = newUrl)
                },
                onToggleEnabled = { isEnabled ->
                  draftItems[index] = item.copy(enabled = isEnabled)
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
                draftItems.indexOfFirst { !AdminDirectLinkValidator.isValidDirectLinkUrl(it.url) }
              if (invalidIdx >= 0) {
                onShowMessage(
                  "বক্স #${invalidIdx + 1}-এ সঠিক https:// বা http:// ডাইরেক্ট লিংক দিন (অথবা বক্সটি ডিলিট করুন)"
                )
                return@Button
              }
              val clean = AdminDirectLinkValidator.sanitize(draftItems)
              onSaveLinks(clean) { result ->
                if (result.isSuccess) {
                  onShowMessage(
                    if (clean.isEmpty()) {
                      "সব ডাইরেক্ট লিংক মুছে ফেলা হয়েছে"
                    } else {
                      "সেভ হয়েছে: ${clean.size}টি ডাইরেক্ট লিংক চালু আছে"
                    }
                  )
                } else {
                  onShowMessage("লোকালে সেভ হয়েছে (Firebase সিঙ্ক ত্রুটি)")
                }
              }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DirectLinkPrimary),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_direct_link_save_button"),
          ) {
            Text(
              text =
                if (draftItems.isEmpty()) {
                  "সেভ করুন (Clear Links)"
                } else {
                  "সেভ করুন (${draftItems.size}টি ডাইরেক্ট লিংক)"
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
private fun DirectLinkBoxRow(
  index: Int,
  item: DirectLinkAdItem,
  innerSurface: Color,
  textColor: Color,
  mutedColor: Color,
  dividerColor: Color,
  accentTint: Color,
  onTitleChange: (String) -> Unit,
  onUrlChange: (String) -> Unit,
  onToggleEnabled: (Boolean) -> Unit,
  onDelete: () -> Unit,
) {
  val isValid =
    remember(item.url) { AdminDirectLinkValidator.isValidDirectLinkUrl(item.url) }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = innerSurface,
    border = BorderStroke(1.dp, dividerColor),
    modifier = Modifier.fillMaxWidth().testTag("admin_direct_link_box_$index"),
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
          modifier = Modifier.weight(1f),
        ) {
          Surface(shape = RoundedCornerShape(6.dp), color = accentTint) {
            Text(
              text = "লিংক #${index + 1}",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = DirectLinkPrimary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
          Text(
            text =
              when {
                item.url.isBlank() -> "https:// লিংক দিন"
                isValid -> "সঠিক লিংক ✓"
                else -> "অবৈধ URL"
              },
            style = MaterialTheme.typography.labelSmall,
            color = if (isValid) DirectLinkSuccess else mutedColor,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Switch(
            checked = item.enabled,
            onCheckedChange = onToggleEnabled,
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = DirectLinkPrimary,
              ),
            modifier = Modifier.testTag("admin_direct_link_switch_$index"),
          )
          IconButton(
            onClick = onDelete,
            modifier = Modifier.size(48.dp).testTag("admin_direct_link_delete_$index"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = "Delete Direct Link box",
              tint = DirectLinkDanger,
            )
          }
        }
      }

      OutlinedTextField(
        value = item.title,
        onValueChange = { if (it.length <= 80) onTitleChange(it) },
        label = { Text("নাম (ঐচ্ছিক, যেমন: Adsterra Direct #1)") },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = DirectLinkPrimary,
            unfocusedBorderColor = dividerColor,
            focusedTextColor = textColor,
            unfocusedTextColor = textColor,
          ),
        modifier = Modifier.fillMaxWidth().testTag("admin_direct_link_title_$index"),
      )

      OutlinedTextField(
        value = item.url,
        onValueChange = { if (it.length <= 500) onUrlChange(it) },
        label = { Text("এড কোম্পানির ডাইরেক্ট লিংক (https://...)") },
        placeholder = { Text("https://example.com/direct-link...") },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Link,
            contentDescription = null,
            tint = DirectLinkPrimary,
          )
        },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = DirectLinkPrimary,
            unfocusedBorderColor = dividerColor,
            focusedTextColor = textColor,
            unfocusedTextColor = textColor,
          ),
        modifier = Modifier.fillMaxWidth().testTag("admin_direct_link_url_$index"),
      )
    }
  }
}
