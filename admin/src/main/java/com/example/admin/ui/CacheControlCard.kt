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
import androidx.compose.material.icons.rounded.Cached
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
import com.example.admin.data.CacheControlConfig
import com.example.admin.data.CacheControlLocalCache
import com.example.admin.data.formatCacheIntervalBangla

private val CacheControlPrimary = Color(0xFF1877F2)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CacheControlCard(
  savedConfig: CacheControlConfig,
  isDarkMode: Boolean,
  onSaveConfig: (CacheControlConfig, (Result<Unit>) -> Unit) -> Unit,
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
  var intervalInputText by
    remember(savedConfig) { mutableStateOf(savedConfig.cacheIntervalMinutes.toString()) }
  var maxReadInputText by
    remember(savedConfig) { mutableStateOf(savedConfig.maxReadPerCacheFetch.toString()) }

  val effectiveIntervalMinutes =
    intervalInputText.toIntOrNull()?.coerceIn(
      CacheControlLocalCache.MIN_CACHE_INTERVAL_MINUTES,
      CacheControlLocalCache.MAX_CACHE_INTERVAL_MINUTES,
    ) ?: savedConfig.cacheIntervalMinutes

  val effectiveMaxReads =
    maxReadInputText.toIntOrNull()?.coerceIn(
      CacheControlLocalCache.MIN_READ_LIMIT,
      CacheControlLocalCache.MAX_READ_LIMIT,
    ) ?: savedConfig.maxReadPerCacheFetch

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_cache_control_card"),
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
            .testTag("admin_cache_control_header"),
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
                imageVector = Icons.Rounded.Cached,
                contentDescription = null,
                tint = CacheControlPrimary,
                modifier = Modifier.size(21.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.cache_control_card_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            Text(
              text =
                "${formatCacheIntervalBangla(savedConfig.cacheIntervalMinutes)} পর পর • প্রতি কেসে ${savedConfig.maxReadPerCacheFetch}টি ডাটা রিড",
              style = MaterialTheme.typography.labelSmall,
              color = CacheControlPrimary,
            )
          }
        }

        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = "Expand Caching Control",
          tint = CacheControlPrimary,
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = dividerColor)

          Text(
            text = stringResource(R.string.cache_control_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = mutedColor,
          )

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
                  text = "কত মিনিট পর পর কেসিং হবে (Cache Interval)",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = textColor,
                )
                Text(
                  text = "বর্তমান মান: ${formatCacheIntervalBangla(effectiveIntervalMinutes)} পর পর সার্ভার থেকে ডাটা আপডেট হবে",
                  style = MaterialTheme.typography.labelSmall,
                  color = CacheControlPrimary,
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
                      (effectiveIntervalMinutes - 1).coerceAtLeast(
                        CacheControlLocalCache.MIN_CACHE_INTERVAL_MINUTES
                      )
                    intervalInputText = next.toString()
                  },
                  border = BorderStroke(1.dp, dividerColor),
                  modifier = Modifier.size(48.dp).testTag("admin_cache_interval_minus"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease cache interval",
                    tint = textColor,
                  )
                }

                OutlinedTextField(
                  value = intervalInputText,
                  onValueChange = { raw -> intervalInputText = raw.filter { it.isDigit() }.take(4) },
                  label = { Text("মিনিট (1-1440)") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  shape = RoundedCornerShape(12.dp),
                  colors =
                    OutlinedTextFieldDefaults.colors(
                      focusedContainerColor = innerSurface,
                      unfocusedContainerColor = innerSurface,
                      focusedBorderColor = CacheControlPrimary,
                      unfocusedBorderColor = dividerColor,
                    ),
                  modifier = Modifier.weight(1f).testTag("admin_cache_interval_input"),
                )

                OutlinedIconButton(
                  onClick = {
                    val next =
                      (effectiveIntervalMinutes + 1).coerceAtMost(
                        CacheControlLocalCache.MAX_CACHE_INTERVAL_MINUTES
                      )
                    intervalInputText = next.toString()
                  },
                  border = BorderStroke(1.dp, dividerColor),
                  modifier = Modifier.size(48.dp).testTag("admin_cache_interval_plus"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase cache interval",
                    tint = CacheControlPrimary,
                  )
                }
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(1, 2, 3, 5, 10, 15, 30, 60).forEach { presetMin ->
                  val chipLabel = if (presetMin >= 60) "${presetMin / 60} ঘণ্টা" else "${presetMin} মি."
                  FilterChip(
                    selected = effectiveIntervalMinutes == presetMin,
                    onClick = { intervalInputText = presetMin.toString() },
                    label = { Text(chipLabel) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primaryTint,
                        selectedLabelColor = CacheControlPrimary,
                      ),
                    modifier = Modifier.testTag("admin_cache_interval_preset_$presetMin"),
                  )
                }
              }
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
                  text = "প্রতিটি কেসে সার্ভার থেকে কতটি ডাটা রিড করে আনবে",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = textColor,
                )
                Text(
                  text = "বর্তমান মান: প্রতি কেস রিফ্রেশে সর্বোচ্চ ${effectiveMaxReads}টি ডাটা রিড করবে",
                  style = MaterialTheme.typography.labelSmall,
                  color = CacheControlPrimary,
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
                      (effectiveMaxReads - 5).coerceAtLeast(CacheControlLocalCache.MIN_READ_LIMIT)
                    maxReadInputText = next.toString()
                  },
                  border = BorderStroke(1.dp, dividerColor),
                  modifier = Modifier.size(48.dp).testTag("admin_cache_reads_minus"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease server read count",
                    tint = textColor,
                  )
                }

                OutlinedTextField(
                  value = maxReadInputText,
                  onValueChange = { raw -> maxReadInputText = raw.filter { it.isDigit() }.take(3) },
                  label = { Text("ডাটা রিড সংখ্যা (5-500)") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  shape = RoundedCornerShape(12.dp),
                  colors =
                    OutlinedTextFieldDefaults.colors(
                      focusedContainerColor = innerSurface,
                      unfocusedContainerColor = innerSurface,
                      focusedBorderColor = CacheControlPrimary,
                      unfocusedBorderColor = dividerColor,
                    ),
                  modifier = Modifier.weight(1f).testTag("admin_cache_reads_input"),
                )

                OutlinedIconButton(
                  onClick = {
                    val next =
                      (effectiveMaxReads + 5).coerceAtMost(CacheControlLocalCache.MAX_READ_LIMIT)
                    maxReadInputText = next.toString()
                  },
                  border = BorderStroke(1.dp, dividerColor),
                  modifier = Modifier.size(48.dp).testTag("admin_cache_reads_plus"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase server read count",
                    tint = CacheControlPrimary,
                  )
                }
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(10, 20, 30, 50, 100, 200).forEach { presetCount ->
                  FilterChip(
                    selected = effectiveMaxReads == presetCount,
                    onClick = { maxReadInputText = presetCount.toString() },
                    label = { Text("${presetCount}টি") },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primaryTint,
                        selectedLabelColor = CacheControlPrimary,
                      ),
                    modifier = Modifier.testTag("admin_cache_reads_preset_$presetCount"),
                  )
                }
              }
            }
          }

          Text(
            text = "সীমা: কেসিং সময় ১ থেকে ১৪৪০ মিনিট এবং প্রতি কেসে ৫ থেকে ৫০০টি ডাটা সার্ভার থেকে রিড করা যাবে।",
            style = MaterialTheme.typography.labelSmall,
            color = mutedColor,
          )

          Button(
            onClick = {
              val intervalMin = intervalInputText.toIntOrNull()
              val maxReads = maxReadInputText.toIntOrNull()
              if (intervalMin == null ||
                intervalMin !in CacheControlLocalCache.MIN_CACHE_INTERVAL_MINUTES..CacheControlLocalCache.MAX_CACHE_INTERVAL_MINUTES
              ) {
                onShowMessage("কেসিং সময় অবশ্যই ১ থেকে ১৪৪০ মিনিটের মধ্যে হতে হবে")
                return@Button
              }
              if (maxReads == null ||
                maxReads !in CacheControlLocalCache.MIN_READ_LIMIT..CacheControlLocalCache.MAX_READ_LIMIT
              ) {
                onShowMessage("প্রতি কেসে ডাটা রিড সংখ্যা অবশ্যই ৫ থেকে ৫০০ এর মধ্যে হতে হবে")
                return@Button
              }
              val nextConfig =
                CacheControlConfig(
                  cacheIntervalMinutes = intervalMin,
                  maxReadPerCacheFetch = maxReads,
                ).sanitized()
              onSaveConfig(nextConfig) { result ->
                if (result.isSuccess) {
                  onShowMessage(
                    "সেভ হয়েছে: ${formatCacheIntervalBangla(nextConfig.cacheIntervalMinutes)} পর পর • প্রতি কেসে ${nextConfig.maxReadPerCacheFetch}টি ডাটা রিড"
                  )
                } else {
                  onShowMessage("লোকালে সেভ হয়েছে (Firebase সিঙ্ক ত্রুটি)")
                }
              }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CacheControlPrimary),
            modifier =
              Modifier.fillMaxWidth().height(48.dp).testTag("admin_cache_control_save_button"),
          ) {
            Text(
              text = "সেভ করুন (Save Caching Control)",
              color = Color.White,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}
