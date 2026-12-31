package com.example.admin.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.admin.data.CoinBoostControlConfig
import com.example.admin.data.CoinBoostControlLocalCache

private val CoinAccent = Color(0xFFD97706)
private val CoinAccentDark = Color(0xFF3A2A10)
private val CoinAccentLight = Color(0xFFFEF3C7)
private val CoinPrimary = Color(0xFF1877F2)

@Composable
fun CoinBoostControlCard(
  savedConfig: CoinBoostControlConfig,
  isDarkMode: Boolean,
  onSaveConfig: (CoinBoostControlConfig, (Result<Unit>) -> Unit) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardColor = if (isDarkMode) Color(0xFF181C24) else Color(0xFFF0F2F5)
  val innerSurface = if (isDarkMode) Color(0xFF0E1117) else Color(0xFFFFFFFF)
  val textColor = if (isDarkMode) Color(0xFFF0F2F5) else Color(0xFF050505)
  val mutedColor = if (isDarkMode) Color(0xFF9EA6B2) else Color(0xFF65676B)
  val dividerColor = if (isDarkMode) Color(0xFF2B313C) else Color(0xFFCED0D4)
  val accentTint = if (isDarkMode) CoinAccentDark else CoinAccentLight

  var isExpanded by remember { mutableStateOf(false) }
  var enabled by remember(savedConfig) { mutableStateOf(savedConfig.enabled) }
  var secondsPerCoin by remember(savedConfig) { mutableIntStateOf(savedConfig.secondsPerCoin) }
  var coinsPerStep by remember(savedConfig) { mutableIntStateOf(savedConfig.coinsPerBoostStep) }
  var minutesPerStep by remember(savedConfig) { mutableIntStateOf(savedConfig.boostMinutesPerStep) }
  var directLinkMinutes by remember(savedConfig) { mutableIntStateOf(savedConfig.directLinkBoostMinutes) }
  var maxSteps by remember(savedConfig) { mutableIntStateOf(savedConfig.maxBoostStepsPerPost) }
  var promoBonusCoins by remember(savedConfig) { mutableIntStateOf(savedConfig.promoCodeBonusCoins) }

  val draftPreview =
    CoinBoostControlConfig(
      enabled = enabled,
      secondsPerCoin = secondsPerCoin,
      coinsPerBoostStep = coinsPerStep,
      boostMinutesPerStep = minutesPerStep,
      directLinkBoostMinutes = directLinkMinutes,
      maxBoostStepsPerPost = maxSteps,
      promoCodeBonusCoins = promoBonusCoins,
    ).sanitized()

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_coin_boost_card"),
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
            .testTag("admin_coin_boost_header"),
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
                imageVector = Icons.Rounded.MonetizationOn,
                contentDescription = null,
                tint = CoinAccent,
                modifier = Modifier.size(22.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.coin_boost_card_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            Text(
              text =
                if (!savedConfig.enabled) {
                  "বন্ধ আছে • কয়েন ও বোস্ট সাময়িক স্থগিত"
                } else {
                  "${savedConfig.secondsPerCoin}সে = ১ কয়েন • ${savedConfig.coinsPerBoostStep} কয়েন = ${savedConfig.formatMinutesLabel(savedConfig.boostMinutesPerStep)} • প্রোমো বোনাস = ${savedConfig.promoCodeBonusCoins}"
                },
              style = MaterialTheme.typography.labelSmall,
              color = if (savedConfig.enabled) CoinAccent else mutedColor,
            )
          }
        }
        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = "Expand Coin & Boost Control",
          tint = CoinAccent,
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = dividerColor)

          Text(
            text = stringResource(R.string.coin_boost_card_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = mutedColor,
          )

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = innerSurface,
            border = BorderStroke(1.dp, dividerColor),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "কয়েন ও ভিডিও বোস্ট সিস্টেম চালু রাখুন",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = textColor,
                )
                Text(
                  text = "বন্ধ করলে নতুন কয়েন জমা ও বোস্ট অপশন বন্ধ থাকবে",
                  style = MaterialTheme.typography.labelSmall,
                  color = mutedColor,
                )
              }
              Switch(
                checked = enabled,
                onCheckedChange = { enabled = it },
                colors =
                  SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = CoinAccent,
                  ),
                modifier = Modifier.testTag("admin_coin_boost_master_switch"),
              )
            }
          }

          NumericControlBox(
            title = "১ কয়েন অর্জনের সময় (সেকেন্ড)",
            subtitle = "যেমন: ৬০ সেকেন্ড = ১ মিনিটে ১ কয়েন",
            value = secondsPerCoin,
            min = CoinBoostControlLocalCache.MIN_SECONDS_PER_COIN,
            max = CoinBoostControlLocalCache.MAX_SECONDS_PER_COIN,
            step = 10,
            presets = listOf(30 to "30s", 60 to "1m", 120 to "2m", 180 to "3m"),
            innerSurface = innerSurface,
            textColor = textColor,
            mutedColor = mutedColor,
            dividerColor = dividerColor,
            accentTint = accentTint,
            tagPrefix = "coin_sec",
            onChange = { secondsPerCoin = it },
          )

          NumericControlBox(
            title = "১ ধাপ বোস্টের কয়েন সংখ্যা",
            subtitle = "যেমন: ৩০ কয়েন খরচ করে ১ ধাপ বোস্ট",
            value = coinsPerStep,
            min = CoinBoostControlLocalCache.MIN_COINS_PER_STEP,
            max = CoinBoostControlLocalCache.MAX_COINS_PER_STEP,
            step = 5,
            presets = listOf(10 to "10", 20 to "20", 30 to "30", 50 to "50", 60 to "60"),
            innerSurface = innerSurface,
            textColor = textColor,
            mutedColor = mutedColor,
            dividerColor = dividerColor,
            accentTint = accentTint,
            tagPrefix = "coin_step_cost",
            onChange = { coinsPerStep = it },
          )

          NumericControlBox(
            title = "১ ধাপ বোস্টের সময় (মিনিট)",
            subtitle = "যেমন: ৬০ মিনিট = ১ ঘণ্টা",
            value = minutesPerStep,
            min = CoinBoostControlLocalCache.MIN_BOOST_MINUTES_PER_STEP,
            max = CoinBoostControlLocalCache.MAX_BOOST_MINUTES_PER_STEP,
            step = 15,
            presets = listOf(30 to "30m", 60 to "1h", 120 to "2h", 180 to "3h"),
            innerSurface = innerSurface,
            textColor = textColor,
            mutedColor = mutedColor,
            dividerColor = dividerColor,
            accentTint = accentTint,
            tagPrefix = "coin_step_min",
            onChange = { minutesPerStep = it },
          )

          NumericControlBox(
            title = "এড / ডাইরেক্ট লিংক বোস্ট সময় (মিনিট)",
            subtitle = "ইউজার ডাইরেক্ট লিংক ওপেন করলে যত মিনিট অতিরিক্ত বোস্ট পাবে",
            value = directLinkMinutes,
            min = CoinBoostControlLocalCache.MIN_DIRECT_LINK_BOOST_MINUTES,
            max = CoinBoostControlLocalCache.MAX_DIRECT_LINK_BOOST_MINUTES,
            step = 5,
            presets = listOf(15 to "15m", 30 to "30m", 45 to "45m", 60 to "1h"),
            innerSurface = innerSurface,
            textColor = textColor,
            mutedColor = mutedColor,
            dividerColor = dividerColor,
            accentTint = accentTint,
            tagPrefix = "coin_dl_min",
            onChange = { directLinkMinutes = it },
          )

          NumericControlBox(
            title = "সর্বোচ্চ বোস্ট ধাপ (প্রতি ভিডিও)",
            subtitle = "যেমন: ২৪ ধাপ = সর্বোচ্চ ${draftPreview.formatMinutesLabel(maxSteps * minutesPerStep)}",
            value = maxSteps,
            min = CoinBoostControlLocalCache.MIN_MAX_STEPS,
            max = CoinBoostControlLocalCache.MAX_MAX_STEPS,
            step = 1,
            presets = listOf(6 to "6", 12 to "12", 24 to "24", 48 to "48"),
            innerSurface = innerSurface,
            textColor = textColor,
            mutedColor = mutedColor,
            dividerColor = dividerColor,
            accentTint = accentTint,
            tagPrefix = "coin_max_steps",
            onChange = { maxSteps = it },
          )

          NumericControlBox(
            title = "প্রোমোটার কোড বোনাস কয়েন",
            subtitle = "নতুন ইউজার প্রোমোটার কোড সেভ করে আসলে ভিডিও বোস্টের জন্য যত কয়েন পাবে (০ দিলে বন্ধ)",
            value = promoBonusCoins,
            min = CoinBoostControlLocalCache.MIN_PROMO_CODE_BONUS_COINS,
            max = CoinBoostControlLocalCache.MAX_PROMO_CODE_BONUS_COINS,
            step = 25,
            presets = listOf(0 to "Off (0)", 50 to "50", 100 to "100", 200 to "200", 500 to "500"),
            innerSurface = innerSurface,
            textColor = textColor,
            mutedColor = mutedColor,
            dividerColor = dividerColor,
            accentTint = accentTint,
            tagPrefix = "coin_promo_bonus",
            onChange = { promoBonusCoins = it },
          )

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = accentTint.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, CoinAccent.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Text(
                text = "প্রিভিউ হিসাব:",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = CoinAccent,
              )
              Text(
                text =
                  "• ${draftPreview.coinsPerBoostStep} কয়েন = ${draftPreview.formatMinutesLabel(draftPreview.boostMinutesPerStep)}\n" +
                    "• ${draftPreview.coinsPerBoostStep * 2} কয়েন = ${draftPreview.formatMinutesLabel(draftPreview.boostMinutesPerStep * 2)}\n" +
                    "• শুধু এড (ডাইরেক্ট লিংক) = ${draftPreview.formatMinutesLabel(draftPreview.directLinkBoostMinutes)}\n" +
                    "• ${draftPreview.coinsPerBoostStep} কয়েন + এড = ${draftPreview.formatMinutesLabel(draftPreview.boostMinutesPerStep + draftPreview.directLinkBoostMinutes)}\n" +
                    "• প্রোমোটার কোড সেভ বোনাস = ${draftPreview.promoCodeBonusCoins} কয়েন",
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
              )
            }
          }

          Button(
            onClick = {
              val next = draftPreview.copy(updatedAt = System.currentTimeMillis())
              onSaveConfig(next) { result ->
                if (result.isSuccess) {
                  onShowMessage("কয়েন ও বোস্ট সেটিংস সেভ হয়েছে")
                } else {
                  onShowMessage("লোকালে সেভ হয়েছে (Firebase সিঙ্ক ত্রুটি)")
                }
              }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CoinPrimary),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_coin_boost_save_button"),
          ) {
            Text(
              text = "কয়েন ও বোস্ট সেটিংস সেভ করুন",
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
private fun NumericControlBox(
  title: String,
  subtitle: String,
  value: Int,
  min: Int,
  max: Int,
  step: Int,
  presets: List<Pair<Int, String>>,
  innerSurface: Color,
  textColor: Color,
  mutedColor: Color,
  dividerColor: Color,
  accentTint: Color,
  tagPrefix: String,
  onChange: (Int) -> Unit,
) {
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
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = textColor,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = mutedColor,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        IconButton(
          onClick = { onChange((value - step).coerceIn(min, max)) },
          modifier = Modifier.size(48.dp).testTag("${tagPrefix}_minus"),
        ) {
          Icon(Icons.Rounded.Remove, contentDescription = "Decrease", tint = CoinAccent)
        }
        OutlinedTextField(
          value = value.toString(),
          onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }
            val parsed = digits.toIntOrNull() ?: min
            onChange(parsed.coerceIn(min, max))
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          shape = RoundedCornerShape(10.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = CoinAccent,
              unfocusedBorderColor = dividerColor,
              focusedTextColor = textColor,
              unfocusedTextColor = textColor,
            ),
          modifier = Modifier.weight(1f).testTag("${tagPrefix}_input"),
        )
        IconButton(
          onClick = { onChange((value + step).coerceIn(min, max)) },
          modifier = Modifier.size(48.dp).testTag("${tagPrefix}_plus"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = "Increase", tint = CoinAccent)
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        presets.forEach { (presetVal, label) ->
          FilterChip(
            selected = value == presetVal,
            onClick = { onChange(presetVal.coerceIn(min, max)) },
            label = { Text(label) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = accentTint,
                selectedLabelColor = CoinAccent,
              ),
            modifier = Modifier.testTag("${tagPrefix}_preset_$presetVal"),
          )
        }
      }
    }
  }
}
