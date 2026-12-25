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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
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
import com.example.admin.data.MetaTagControlConfig
import com.example.admin.data.MetaTagControlLocalCache

private val MetaTagControlPrimary = Color(0xFF1877F2)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetaTagControlCard(
  savedConfig: MetaTagControlConfig,
  isDarkMode: Boolean,
  onSaveConfig: (MetaTagControlConfig, (Result<Unit>) -> Unit) -> Unit,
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
  var draftMonetagEnabled by remember(savedConfig) { mutableStateOf(savedConfig.monetagBoxEnabled) }
  var draftAdsterraEnabled by
    remember(savedConfig) { mutableStateOf(savedConfig.adsterraBoxEnabled) }
  var draftLimitEnabled by
    remember(savedConfig) { mutableStateOf(savedConfig.dailySaveLimitEnabled) }
  var draftLimitText by
    remember(savedConfig) { mutableStateOf(savedConfig.dailySaveLimit.toString()) }

  val parsedLimit =
    draftLimitText.toIntOrNull()?.coerceIn(
      MetaTagControlLocalCache.MIN_DAILY_SAVE_LIMIT,
      MetaTagControlLocalCache.MAX_DAILY_SAVE_LIMIT,
    ) ?: savedConfig.dailySaveLimit

  val savedBoxesSummary =
    when {
      savedConfig.monetagBoxEnabled && savedConfig.adsterraBoxEnabled -> "সব বক্স চালু"
      savedConfig.monetagBoxEnabled -> "শুধু Monetag বক্স চালু"
      savedConfig.adsterraBoxEnabled -> "শুধু Adsterra বক্স চালু"
      else -> "মেটা ট্যাগ বক্স বন্ধ"
    }
  val savedLimitSummary =
    if (savedConfig.dailySaveLimitEnabled) {
      "দিনে ${savedConfig.dailySaveLimit}বার সেভ"
    } else {
      "আনলিমিটেড সেভ"
    }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_meta_tag_control_card"),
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
            .testTag("admin_meta_tag_control_header"),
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
                imageVector = Icons.Rounded.Code,
                contentDescription = null,
                tint = MetaTagControlPrimary,
                modifier = Modifier.size(21.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.meta_tag_control_card_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            Text(
              text = "$savedBoxesSummary • $savedLimitSummary",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (!savedConfig.areAnyBoxesEnabled() || savedConfig.dailySaveLimitEnabled) {
                  MetaTagControlPrimary
                } else {
                  mutedColor
                },
            )
          }
        }

        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = "Expand Meta Tag Control",
          tint = MetaTagControlPrimary,
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = dividerColor)

          Text(
            text = stringResource(R.string.meta_tag_control_subtitle),
            style = MaterialTheme.typography.labelSmall,
            color = mutedColor,
          )

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = innerSurface,
            border = BorderStroke(1.dp, dividerColor),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              MetaControlSwitchRow(
                title = "ইউজার অ্যাপ মেটা ট্যাগ বক্স (সব বক্স অন/অফ)",
                subtitle =
                  if (draftMonetagEnabled || draftAdsterraEnabled) {
                    "চালু আছে — ইউজার সেটিংসে মেটা ট্যাগ বক্স দেখতে পাবে"
                  } else {
                    "বন্ধ আছে — ইউজার অ্যাপে সব মেটা ট্যাগ বক্স হাইড থাকবে"
                  },
                checked = draftMonetagEnabled || draftAdsterraEnabled,
                onCheckedChange = { enabled ->
                  draftMonetagEnabled = enabled
                  draftAdsterraEnabled = enabled
                },
                textColor = textColor,
                mutedColor = mutedColor,
                testTag = "admin_meta_tag_control_master_switch",
              )
              HorizontalDivider(color = dividerColor)
              MetaControlSwitchRow(
                title = "Monetag মেটা ট্যাগ বক্স",
                subtitle =
                  if (draftMonetagEnabled) "ইউজার অ্যাপে Monetag বক্স চালু"
                  else "ইউজার অ্যাপে Monetag বক্স বন্ধ",
                checked = draftMonetagEnabled,
                onCheckedChange = { draftMonetagEnabled = it },
                textColor = textColor,
                mutedColor = mutedColor,
                testTag = "admin_meta_tag_control_monetag_switch",
              )
              HorizontalDivider(color = dividerColor)
              MetaControlSwitchRow(
                title = "Adsterra মেটা ট্যাগ বক্স",
                subtitle =
                  if (draftAdsterraEnabled) "ইউজার অ্যাপে Adsterra বক্স চালু"
                  else "ইউজার অ্যাপে Adsterra বক্স বন্ধ",
                checked = draftAdsterraEnabled,
                onCheckedChange = { draftAdsterraEnabled = it },
                textColor = textColor,
                mutedColor = mutedColor,
                testTag = "admin_meta_tag_control_adsterra_switch",
              )
            }
          }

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
                  text = "দৈনিক মেটা ট্যাগ সেভ লিমিট চালু করুন",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = textColor,
                )
                Text(
                  text = "চালু করলে একজন ইউজার প্রতিদিন নির্দিষ্ট সংখ্যক বারের বেশি মেটা ট্যাগ সেভ করতে পারবে না",
                  style = MaterialTheme.typography.labelSmall,
                  color = mutedColor,
                )
              }

              Switch(
                checked = draftLimitEnabled,
                onCheckedChange = { draftLimitEnabled = it },
                colors =
                  SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = MetaTagControlPrimary,
                  ),
                modifier = Modifier.testTag("admin_meta_tag_control_limit_switch"),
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
                  text = "প্রতিদিন কয়বার মেটা ট্যাগ সেভ করতে পারবে",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = textColor,
                )
                Text(
                  text =
                    if (draftLimitEnabled) {
                      "নির্বাচিত সীমা: প্রতিদিন সর্বোচ্চ ${parsedLimit}বার মেটা ট্যাগ সেভ"
                    } else {
                      "লিমিট বন্ধ আছে (${parsedLimit}বার বাছাই করলে বা সুইচ অন করলে চালু হবে)"
                    },
                  style = MaterialTheme.typography.labelSmall,
                  color = if (draftLimitEnabled) MetaTagControlPrimary else mutedColor,
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedIconButton(
                  onClick = {
                    val next =
                      (parsedLimit - 1).coerceAtLeast(MetaTagControlLocalCache.MIN_DAILY_SAVE_LIMIT)
                    draftLimitText = next.toString()
                    draftLimitEnabled = true
                  },
                  border = BorderStroke(1.dp, dividerColor),
                  modifier = Modifier.size(48.dp).testTag("admin_meta_tag_control_minus"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease daily meta save limit",
                    tint = textColor,
                  )
                }

                OutlinedTextField(
                  value = draftLimitText,
                  onValueChange = { input ->
                    draftLimitText = input.filter { it.isDigit() }.take(3)
                  },
                  label = { Text("প্রতিদিন সেভ সংখ্যা (1-100)") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  shape = RoundedCornerShape(12.dp),
                  colors =
                    OutlinedTextFieldDefaults.colors(
                      focusedContainerColor = innerSurface,
                      unfocusedContainerColor = innerSurface,
                      focusedBorderColor = MetaTagControlPrimary,
                      unfocusedBorderColor = dividerColor,
                    ),
                  modifier = Modifier.weight(1f).testTag("admin_meta_tag_control_input"),
                )

                OutlinedIconButton(
                  onClick = {
                    val next =
                      (parsedLimit + 1).coerceAtMost(MetaTagControlLocalCache.MAX_DAILY_SAVE_LIMIT)
                    draftLimitText = next.toString()
                    draftLimitEnabled = true
                  },
                  border = BorderStroke(1.dp, dividerColor),
                  modifier = Modifier.size(48.dp).testTag("admin_meta_tag_control_plus"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase daily meta save limit",
                    tint = MetaTagControlPrimary,
                  )
                }
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(1, 2, 3, 5, 10, 20).forEach { preset ->
                  val selected = parsedLimit == preset
                  FilterChip(
                    selected = selected,
                    onClick = {
                      draftLimitText = preset.toString()
                      draftLimitEnabled = true
                    },
                    label = { Text("${preset}বার/দিন") },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primaryTint,
                        selectedLabelColor = MetaTagControlPrimary,
                      ),
                    modifier = Modifier.testTag("admin_meta_tag_control_preset_$preset"),
                  )
                }
              }
            }
          }

          Button(
            onClick = {
              val value = draftLimitText.toIntOrNull()
              if (value == null ||
                value !in
                  MetaTagControlLocalCache.MIN_DAILY_SAVE_LIMIT..MetaTagControlLocalCache.MAX_DAILY_SAVE_LIMIT
              ) {
                onShowMessage("দয়া করে ১ থেকে ১০০ এর মধ্যে একটি বৈধ সংখ্যা লিখুন")
                return@Button
              }
              val nextConfig =
                MetaTagControlConfig(
                  monetagBoxEnabled = draftMonetagEnabled,
                  adsterraBoxEnabled = draftAdsterraEnabled,
                  dailySaveLimitEnabled = draftLimitEnabled,
                  dailySaveLimit = value,
                )
              onSaveConfig(nextConfig) { result ->
                if (result.isSuccess) {
                  val boxesMsg =
                    if (nextConfig.areAnyBoxesEnabled()) "মেটা ট্যাগ বক্স চালু" else "মেটা ট্যাগ বক্স বন্ধ"
                  val limitMsg =
                    if (nextConfig.dailySaveLimitEnabled) {
                      "দিনে সর্বোচ্চ ${nextConfig.dailySaveLimit}বার সেভ"
                    } else {
                      "আনলিমিটেড সেভ"
                    }
                  onShowMessage("সেভ হয়েছে: $boxesMsg • $limitMsg")
                } else {
                  onShowMessage("লোকালে সেভ হয়েছে (Firebase সিঙ্ক ত্রুটি)")
                }
              }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MetaTagControlPrimary),
            modifier =
              Modifier.fillMaxWidth().height(48.dp).testTag("admin_meta_tag_control_save_button"),
          ) {
            Text(
              text = "সেভ করুন (Save Meta Tag Control)",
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
private fun MetaControlSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  textColor: Color,
  mutedColor: Color,
  testTag: String,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable { onCheckedChange(!checked) }
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(
      modifier = Modifier.weight(1f).padding(end = 10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = textColor,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = mutedColor,
      )
    }

    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = Color.White,
          checkedTrackColor = MetaTagControlPrimary,
        ),
      modifier = Modifier.testTag(testTag),
    )
  }
}
