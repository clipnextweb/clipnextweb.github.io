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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.VideoSettings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.admin.R
import com.example.admin.data.VideoControlConfig
import com.example.admin.data.VideoControlLocalCache

private val VideoControlPrimary = Color(0xFF1877F2)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoControlCard(
  savedConfig: VideoControlConfig,
  isDarkMode: Boolean,
  onSaveConfig: (VideoControlConfig, (Result<Unit>) -> Unit) -> Unit,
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
  var draftEnabled by remember(savedConfig) { mutableStateOf(savedConfig.limitEnabled) }
  var draftLimitText by
    remember(savedConfig) { mutableStateOf(savedConfig.dailyLimit.toString()) }

  val parsedLimit =
    draftLimitText.toIntOrNull()?.coerceIn(
      VideoControlLocalCache.MIN_DAILY_LIMIT,
      VideoControlLocalCache.MAX_DAILY_LIMIT,
    ) ?: savedConfig.dailyLimit

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_video_control_card"),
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
            .testTag("admin_video_control_header"),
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
                imageVector = Icons.Rounded.VideoSettings,
                contentDescription = null,
                tint = VideoControlPrimary,
                modifier = Modifier.size(21.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.video_control_card_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            Text(
              text =
                if (savedConfig.limitEnabled) {
                  "লিমিট চালু • প্রতিদিন সর্বোচ্চ ${savedConfig.dailyLimit}টি এম্বেড লিংক শেয়ার"
                } else {
                  "লিমিট বন্ধ (Unlimited) • যেকোনো সংখ্যক এম্বেড লিংক শেয়ার"
                },
              style = MaterialTheme.typography.labelSmall,
              color = if (savedConfig.limitEnabled) VideoControlPrimary else mutedColor,
            )
          }
        }

        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = "Expand Video Control",
          tint = VideoControlPrimary,
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = dividerColor)

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = innerSurface,
            border = BorderStroke(1.dp, dividerColor),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(
                modifier = Modifier.weight(1f).padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = "দৈনিক এম্বেড লিংক শেয়ার সীমা চালু করুন",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = textColor,
                )
                Text(
                  text = stringResource(R.string.video_control_subtitle),
                  style = MaterialTheme.typography.labelSmall,
                  color = mutedColor,
                )
              }

              Switch(
                checked = draftEnabled,
                onCheckedChange = { draftEnabled = it },
                colors =
                  SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = VideoControlPrimary,
                  ),
                modifier = Modifier.testTag("admin_video_control_switch"),
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = innerSurface,
            border = BorderStroke(1.dp, dividerColor),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "প্রতিদিন কতটি এম্বেড লিংক শেয়ার করতে পারবে",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = textColor,
                )
                Text(
                  text =
                    if (draftEnabled) {
                      "নির্বাচিত সীমা: প্রতিদিন সর্বোচ্চ ${parsedLimit}টি এম্বেড লিংক"
                    } else {
                      "সীমা এখন বন্ধ আছে (${parsedLimit}টি/দিন বাছাই করলে বা সুইচ অন করলে চালু হবে)"
                    },
                  style = MaterialTheme.typography.labelSmall,
                  color = if (draftEnabled) VideoControlPrimary else mutedColor,
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedIconButton(
                  onClick = {
                    val next = (parsedLimit - 1).coerceAtLeast(VideoControlLocalCache.MIN_DAILY_LIMIT)
                    draftLimitText = next.toString()
                    draftEnabled = true
                  },
                  border = BorderStroke(1.dp, dividerColor),
                  modifier = Modifier.size(48.dp).testTag("admin_video_control_minus"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease daily limit",
                    tint = textColor,
                  )
                }

                OutlinedTextField(
                  value = draftLimitText,
                  onValueChange = { input ->
                    val digitsOnly = input.filter { it.isDigit() }.take(3)
                    draftLimitText = digitsOnly
                  },
                  label = { Text("প্রতিদিন লিংক সংখ্যা (1-100)") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  shape = RoundedCornerShape(12.dp),
                  colors =
                    OutlinedTextFieldDefaults.colors(
                      focusedContainerColor = innerSurface,
                      unfocusedContainerColor = innerSurface,
                      focusedBorderColor = VideoControlPrimary,
                      unfocusedBorderColor = dividerColor,
                    ),
                  modifier = Modifier.weight(1f).testTag("admin_video_control_input"),
                )

                OutlinedIconButton(
                  onClick = {
                    val next = (parsedLimit + 1).coerceAtMost(VideoControlLocalCache.MAX_DAILY_LIMIT)
                    draftLimitText = next.toString()
                    draftEnabled = true
                  },
                  border = BorderStroke(1.dp, dividerColor),
                  modifier = Modifier.size(48.dp).testTag("admin_video_control_plus"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase daily limit",
                    tint = VideoControlPrimary,
                  )
                }
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(1, 2, 3, 5, 10, 15, 20).forEach { preset ->
                  val selected = parsedLimit == preset
                  FilterChip(
                    selected = selected,
                    onClick = {
                      draftLimitText = preset.toString()
                      draftEnabled = true
                    },
                    label = { Text("${preset}টি/দিন") },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primaryTint,
                        selectedLabelColor = VideoControlPrimary,
                      ),
                    modifier = Modifier.testTag("admin_video_control_preset_$preset"),
                  )
                }
              }
            }
          }

          Button(
            onClick = {
              val value = draftLimitText.toIntOrNull()
              if (value == null || value !in VideoControlLocalCache.MIN_DAILY_LIMIT..VideoControlLocalCache.MAX_DAILY_LIMIT) {
                onShowMessage("দয়া করে ১ থেকে ১০০ এর মধ্যে একটি বৈধ সংখ্যা লিখুন")
                return@Button
              }
              val nextConfig = VideoControlConfig(limitEnabled = draftEnabled, dailyLimit = value)
              onSaveConfig(nextConfig) { result ->
                if (result.isSuccess) {
                  onShowMessage(
                    if (nextConfig.limitEnabled) {
                      "সেভ হয়েছে: প্রতিদিন সর্বোচ্চ ${nextConfig.dailyLimit}টি এম্বেড লিংক শেয়ার করা যাবে"
                    } else {
                      "সেভ হয়েছে: দৈনিক এম্বেড লিংক শেয়ার আনলিমিটেড"
                    }
                  )
                } else {
                  onShowMessage("লোকালে সেভ হয়েছে (Firebase সিঙ্ক ত্রুটি)")
                }
              }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = VideoControlPrimary),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_video_control_save_button"),
          ) {
            Text(
              text = "সেভ করুন (Save Video Control)",
              color = Color.White,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}
