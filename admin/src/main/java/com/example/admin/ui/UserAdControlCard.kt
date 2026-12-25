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
import androidx.compose.material.icons.rounded.Timer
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
import com.example.admin.data.UserAdControlConfig
import com.example.admin.data.UserAdControlLocalCache
import com.example.admin.data.formatAdDelayBangla

private val UserAdControlPrimary = Color(0xFF1877F2)

private enum class AdDelayUnit(val label: String) {
  SECONDS("সেকেন্ড (Sec)"),
  MINUTES("মিনিট (Min)"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserAdControlCard(
  savedConfig: UserAdControlConfig,
  isDarkMode: Boolean,
  onSaveConfig: (UserAdControlConfig, (Result<Unit>) -> Unit) -> Unit,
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

  var longUnit by remember(savedConfig) {
    mutableStateOf(
      if (savedConfig.longVideoDelaySeconds >= 60 && savedConfig.longVideoDelaySeconds % 60 == 0) {
        AdDelayUnit.MINUTES
      } else {
        AdDelayUnit.SECONDS
      }
    )
  }
  var longInputText by remember(savedConfig) {
    mutableStateOf(
      if (savedConfig.longVideoDelaySeconds >= 60 && savedConfig.longVideoDelaySeconds % 60 == 0) {
        (savedConfig.longVideoDelaySeconds / 60).toString()
      } else {
        savedConfig.longVideoDelaySeconds.toString()
      }
    )
  }

  var reelUnit by remember(savedConfig) {
    mutableStateOf(
      if (savedConfig.reelDelaySeconds >= 60 && savedConfig.reelDelaySeconds % 60 == 0) {
        AdDelayUnit.MINUTES
      } else {
        AdDelayUnit.SECONDS
      }
    )
  }
  var reelInputText by remember(savedConfig) {
    mutableStateOf(
      if (savedConfig.reelDelaySeconds >= 60 && savedConfig.reelDelaySeconds % 60 == 0) {
        (savedConfig.reelDelaySeconds / 60).toString()
      } else {
        savedConfig.reelDelaySeconds.toString()
      }
    )
  }

  fun resolveSeconds(text: String, unit: AdDelayUnit, fallbackSec: Int): Int {
    val num = text.toIntOrNull() ?: return fallbackSec
    val rawSeconds = if (unit == AdDelayUnit.MINUTES) num * 60 else num
    return rawSeconds.coerceIn(
      UserAdControlLocalCache.MIN_AD_DELAY_SECONDS,
      UserAdControlLocalCache.MAX_AD_DELAY_SECONDS,
    )
  }

  val effectiveLongSec = resolveSeconds(longInputText, longUnit, savedConfig.longVideoDelaySeconds)
  val effectiveReelSec = resolveSeconds(reelInputText, reelUnit, savedConfig.reelDelaySeconds)

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_user_ad_control_card"),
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
            .testTag("admin_user_ad_control_header"),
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
                imageVector = Icons.Rounded.Timer,
                contentDescription = null,
                tint = UserAdControlPrimary,
                modifier = Modifier.size(21.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.user_ad_control_card_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            Text(
              text =
                "লং ভিডিও: ${formatAdDelayBangla(savedConfig.longVideoDelaySeconds)} • রিল: ${formatAdDelayBangla(savedConfig.reelDelaySeconds)}",
              style = MaterialTheme.typography.labelSmall,
              color = UserAdControlPrimary,
            )
          }
        }

        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = "Expand User Ad Control",
          tint = UserAdControlPrimary,
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = dividerColor)

          Text(
            text = stringResource(R.string.user_ad_control_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = mutedColor,
          )

          DelayControlSection(
            title = "লং ভিডিও এড সময় (Long Video Ad Delay)",
            helperPreview = "বর্তমান মান: ${formatAdDelayBangla(effectiveLongSec)}",
            selectedUnit = longUnit,
            inputText = longInputText,
            presetsSeconds = listOf(15, 30, 60, 120, 300),
            innerSurface = innerSurface,
            textColor = textColor,
            mutedColor = mutedColor,
            dividerColor = dividerColor,
            primaryTint = primaryTint,
            sectionTagPrefix = "long_video",
            onSelectUnit = { nextUnit ->
              val curSec = resolveSeconds(longInputText, longUnit, savedConfig.longVideoDelaySeconds)
              longUnit = nextUnit
              longInputText =
                if (nextUnit == AdDelayUnit.MINUTES) {
                  (curSec / 60).coerceIn(1, 30).toString()
                } else {
                  curSec.toString()
                }
            },
            onInputChange = { digits -> longInputText = digits },
            onStep = { delta ->
              val maxVal = if (longUnit == AdDelayUnit.MINUTES) 30 else UserAdControlLocalCache.MAX_AD_DELAY_SECONDS
              val minVal = if (longUnit == AdDelayUnit.MINUTES) 1 else UserAdControlLocalCache.MIN_AD_DELAY_SECONDS
              val current = longInputText.toIntOrNull() ?: minVal
              longInputText = (current + delta).coerceIn(minVal, maxVal).toString()
            },
            onPickPresetSeconds = { sec ->
              if (sec >= 60 && sec % 60 == 0) {
                longUnit = AdDelayUnit.MINUTES
                longInputText = (sec / 60).toString()
              } else {
                longUnit = AdDelayUnit.SECONDS
                longInputText = sec.toString()
              }
            },
          )

          DelayControlSection(
            title = "রিল ভিডিও এড সময় (Reel Video Ad Delay)",
            helperPreview = "বর্তমান মান: ${formatAdDelayBangla(effectiveReelSec)}",
            selectedUnit = reelUnit,
            inputText = reelInputText,
            presetsSeconds = listOf(10, 15, 30, 45, 60),
            innerSurface = innerSurface,
            textColor = textColor,
            mutedColor = mutedColor,
            dividerColor = dividerColor,
            primaryTint = primaryTint,
            sectionTagPrefix = "reel_video",
            onSelectUnit = { nextUnit ->
              val curSec = resolveSeconds(reelInputText, reelUnit, savedConfig.reelDelaySeconds)
              reelUnit = nextUnit
              reelInputText =
                if (nextUnit == AdDelayUnit.MINUTES) {
                  (curSec / 60).coerceIn(1, 30).toString()
                } else {
                  curSec.toString()
                }
            },
            onInputChange = { digits -> reelInputText = digits },
            onStep = { delta ->
              val maxVal = if (reelUnit == AdDelayUnit.MINUTES) 30 else UserAdControlLocalCache.MAX_AD_DELAY_SECONDS
              val minVal = if (reelUnit == AdDelayUnit.MINUTES) 1 else UserAdControlLocalCache.MIN_AD_DELAY_SECONDS
              val current = reelInputText.toIntOrNull() ?: minVal
              reelInputText = (current + delta).coerceIn(minVal, maxVal).toString()
            },
            onPickPresetSeconds = { sec ->
              if (sec >= 60 && sec % 60 == 0) {
                reelUnit = AdDelayUnit.MINUTES
                reelInputText = (sec / 60).toString()
              } else {
                reelUnit = AdDelayUnit.SECONDS
                reelInputText = sec.toString()
              }
            },
          )

          Text(
            text = "নিরাপত্তা সীমা: ন্যূনতম ৫ সেকেন্ড থেকে সর্বোচ্চ ৩০ মিনিট। ভিউ শুধুমাত্র এড শো হলেই গণনা হবে।",
            style = MaterialTheme.typography.labelSmall,
            color = mutedColor,
          )

          Button(
            onClick = {
              val longParsed = longInputText.toIntOrNull()
              val reelParsed = reelInputText.toIntOrNull()
              if (longParsed == null || reelParsed == null) {
                onShowMessage("সঠিক সংখ্যা লিখুন (ন্যূনতম ৫ সেকেন্ড বা ১ মিনিট)")
                return@Button
              }
              val longSecRaw = if (longUnit == AdDelayUnit.MINUTES) longParsed * 60 else longParsed
              val reelSecRaw = if (reelUnit == AdDelayUnit.MINUTES) reelParsed * 60 else reelParsed
              if (longSecRaw !in UserAdControlLocalCache.MIN_AD_DELAY_SECONDS..UserAdControlLocalCache.MAX_AD_DELAY_SECONDS ||
                reelSecRaw !in UserAdControlLocalCache.MIN_AD_DELAY_SECONDS..UserAdControlLocalCache.MAX_AD_DELAY_SECONDS
              ) {
                onShowMessage("সময় অবশ্যই ৫ সেকেন্ড থেকে ৩০ মিনিটের মধ্যে হতে হবে")
                return@Button
              }
              val nextConfig =
                UserAdControlConfig(
                  longVideoDelaySeconds = longSecRaw,
                  reelDelaySeconds = reelSecRaw,
                ).sanitized()
              onSaveConfig(nextConfig) { result ->
                if (result.isSuccess) {
                  onShowMessage(
                    "সেভ হয়েছে: লং ভিডিও ${formatAdDelayBangla(nextConfig.longVideoDelaySeconds)}, রিল ${formatAdDelayBangla(nextConfig.reelDelaySeconds)}"
                  )
                } else {
                  onShowMessage("লোকালে সেভ হয়েছে (Firebase সিঙ্ক ত্রুটি)")
                }
              }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = UserAdControlPrimary),
            modifier =
              Modifier.fillMaxWidth().height(48.dp).testTag("admin_user_ad_control_save_button"),
          ) {
            Text(
              text = "সেভ করুন (Save User Ad Control)",
              color = Color.White,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DelayControlSection(
  title: String,
  helperPreview: String,
  selectedUnit: AdDelayUnit,
  inputText: String,
  presetsSeconds: List<Int>,
  innerSurface: Color,
  textColor: Color,
  mutedColor: Color,
  dividerColor: Color,
  primaryTint: Color,
  sectionTagPrefix: String,
  onSelectUnit: (AdDelayUnit) -> Unit,
  onInputChange: (String) -> Unit,
  onStep: (Int) -> Unit,
  onPickPresetSeconds: (Int) -> Unit,
) {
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
          text = title,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = textColor,
        )
        Text(
          text = helperPreview,
          style = MaterialTheme.typography.labelSmall,
          color = UserAdControlPrimary,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AdDelayUnit.entries.forEach { unit ->
          val active = selectedUnit == unit
          FilterChip(
            selected = active,
            onClick = { onSelectUnit(unit) },
            label = { Text(unit.label) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = primaryTint,
                selectedLabelColor = UserAdControlPrimary,
              ),
            modifier = Modifier.testTag("admin_uac_${sectionTagPrefix}_unit_${unit.name.lowercase()}"),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedIconButton(
          onClick = { onStep(-1) },
          border = BorderStroke(1.dp, dividerColor),
          modifier = Modifier.size(48.dp).testTag("admin_uac_${sectionTagPrefix}_minus"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Remove,
            contentDescription = "Decrease delay",
            tint = textColor,
          )
        }

        OutlinedTextField(
          value = inputText,
          onValueChange = { raw -> onInputChange(raw.filter { it.isDigit() }.take(4)) },
          label = {
            Text(if (selectedUnit == AdDelayUnit.MINUTES) "মিনিট (1-30)" else "সেকেন্ড (5-1800)")
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          shape = RoundedCornerShape(12.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = innerSurface,
              unfocusedContainerColor = innerSurface,
              focusedBorderColor = UserAdControlPrimary,
              unfocusedBorderColor = dividerColor,
            ),
          modifier = Modifier.weight(1f).testTag("admin_uac_${sectionTagPrefix}_input"),
        )

        OutlinedIconButton(
          onClick = { onStep(1) },
          border = BorderStroke(1.dp, dividerColor),
          modifier = Modifier.size(48.dp).testTag("admin_uac_${sectionTagPrefix}_plus"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Increase delay",
            tint = UserAdControlPrimary,
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        presetsSeconds.forEach { presetSec ->
          val chipLabel = if (presetSec >= 60 && presetSec % 60 == 0) "${presetSec / 60}m" else "${presetSec}s"
          val resolvedCurrentSec =
            inputText.toIntOrNull()?.let { if (selectedUnit == AdDelayUnit.MINUTES) it * 60 else it }
          FilterChip(
            selected = resolvedCurrentSec == presetSec,
            onClick = { onPickPresetSeconds(presetSec) },
            label = { Text(chipLabel) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = primaryTint,
                selectedLabelColor = UserAdControlPrimary,
              ),
            modifier = Modifier.testTag("admin_uac_${sectionTagPrefix}_preset_$presetSec"),
          )
        }
      }
    }
  }
}
