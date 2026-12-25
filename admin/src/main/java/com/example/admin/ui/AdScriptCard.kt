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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.data.AdminAdScriptItem
import java.util.UUID

private val ScriptPrimary = Color(0xFF1877F2)

@Composable
fun AdScriptCard(
  savedScripts: List<AdminAdScriptItem>,
  isDarkMode: Boolean,
  onSaveScripts: (List<AdminAdScriptItem>, (Result<Unit>) -> Unit) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardColor = if (isDarkMode) Color(0xFF181C24) else Color(0xFFF0F2F5)
  val innerSurface = if (isDarkMode) Color(0xFF0E1117) else Color(0xFFFFFFFF)
  val textColor = if (isDarkMode) Color(0xFFF0F2F5) else Color(0xFF050505)
  val mutedColor = if (isDarkMode) Color(0xFF9EA6B2) else Color(0xFF65676B)
  val dividerColor = if (isDarkMode) Color(0xFF2B313C) else Color(0xFFCED0D4)
  val primaryTint = if (isDarkMode) Color(0xFF1B2E4B) else Color(0xFFE7F3FF)

  var isCardExpanded by remember { mutableStateOf(false) }
  val draftScripts =
    remember(savedScripts) {
      mutableStateListOf<AdminAdScriptItem>().apply { addAll(savedScripts) }
    }
  var expandedBoxIds by remember { mutableStateOf(setOf<String>()) }

  val activeSavedCount = savedScripts.count { it.enabled && it.scriptCode.isNotBlank() }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_ad_script_card"),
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
            .clickable { isCardExpanded = !isCardExpanded }
            .padding(vertical = 4.dp)
            .testTag("admin_ad_script_card_header"),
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
                tint = ScriptPrimary,
                modifier = Modifier.size(21.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Ad Script",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            Text(
              text =
                when {
                  activeSavedCount == 0 -> "0 scripts • Individual slot configs active"
                  activeSavedCount == 1 -> "1 script • Showing in all Admin slots"
                  else -> "$activeSavedCount scripts • Rotating across all Admin slots"
                },
              style = MaterialTheme.typography.labelSmall,
              color = if (activeSavedCount == 0) mutedColor else ScriptPrimary,
            )
          }
        }

        Icon(
          imageVector = if (isCardExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = "Expand Ad Script",
          tint = ScriptPrimary,
        )
      }

      AnimatedVisibility(visible = isCardExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = dividerColor)

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Ad Script Boxes (${draftScripts.size})",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = textColor,
              )
              Text(
                text = "Tap + to add a new Ad Script box",
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
              )
            }

            Button(
              onClick = {
                val nextIndex = draftScripts.size + 1
                val newItem =
                  AdminAdScriptItem(
                    id = "scr_${UUID.randomUUID().toString().take(8)}",
                    title = "Ad Script #$nextIndex",
                    enabled = true,
                    scriptCode = "",
                  )
                draftScripts.add(newItem)
                expandedBoxIds = expandedBoxIds + newItem.id
              },
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = ScriptPrimary),
              modifier = Modifier.height(48.dp).testTag("admin_ad_script_add_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add Ad Script Box",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "Add",
                color = Color.White,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          if (draftScripts.isEmpty()) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = innerSurface,
              border = BorderStroke(1.dp, dividerColor),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  "No Ad Script box added yet. Tap + above to add scripts. 1 saved script fills every Admin slot in User App; 2 or more rotate cleanly across all slots.",
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
                modifier = Modifier.padding(14.dp),
              )
            }
          } else {
            draftScripts.forEachIndexed { index, item ->
              val isBoxExpanded = expandedBoxIds.contains(item.id)
              AdScriptBoxEditor(
                index = index,
                item = item,
                isExpanded = isBoxExpanded,
                innerSurface = innerSurface,
                textColor = textColor,
                mutedColor = mutedColor,
                dividerColor = dividerColor,
                primaryTint = primaryTint,
                onToggleExpand = {
                  expandedBoxIds =
                    if (isBoxExpanded) expandedBoxIds - item.id else expandedBoxIds + item.id
                },
                onUpdate = { updated -> draftScripts[index] = updated },
                onDelete = {
                  draftScripts.removeAt(index)
                  expandedBoxIds = expandedBoxIds - item.id
                },
              )
            }
          }

          Button(
            onClick = {
              val emptyIndices =
                draftScripts.mapIndexedNotNull { idx, item ->
                  if (item.scriptCode.trim().isBlank()) idx + 1 else null
                }
              if (emptyIndices.isNotEmpty()) {
                onShowMessage("Please paste HTML or JS Ad Script for Ad Script #${emptyIndices.first()}")
                return@Button
              }
              val toSave = draftScripts.toList()
              onSaveScripts(toSave) { result ->
                if (result.isSuccess) {
                  val active = toSave.count { it.enabled && it.scriptCode.isNotBlank() }
                  onShowMessage(
                    when {
                      active == 0 -> "Saved 0 active Ad Scripts — slots use default config"
                      active == 1 -> "1 Ad Script saved — showing in all Admin slots"
                      else -> "$active Ad Scripts saved — rotating across all Admin slots"
                    }
                  )
                } else {
                  onShowMessage("Saved locally (Firebase sync error)")
                }
              }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ScriptPrimary),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_ad_script_save_all_button"),
          ) {
            Text(
              text =
                if (draftScripts.isEmpty()) {
                  "Save (Clear Ad Scripts)"
                } else {
                  "Save ${draftScripts.size} Ad Script(s)"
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
private fun AdScriptBoxEditor(
  index: Int,
  item: AdminAdScriptItem,
  isExpanded: Boolean,
  innerSurface: Color,
  textColor: Color,
  mutedColor: Color,
  dividerColor: Color,
  primaryTint: Color,
  onToggleExpand: () -> Unit,
  onUpdate: (AdminAdScriptItem) -> Unit,
  onDelete: () -> Unit,
) {
  val fieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedContainerColor = innerSurface,
      unfocusedContainerColor = innerSurface,
      focusedBorderColor = ScriptPrimary,
      unfocusedBorderColor = dividerColor,
    )

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = innerSurface,
    border = BorderStroke(1.dp, dividerColor),
    modifier = Modifier.fillMaxWidth().testTag("admin_ad_script_box_$index"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier =
            Modifier
              .weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onToggleExpand)
              .padding(vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(shape = RoundedCornerShape(6.dp), color = primaryTint) {
            Text(
              text = "#${index + 1}",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = ScriptPrimary,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = item.title.ifBlank { "Ad Script #${index + 1}" },
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = textColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (item.scriptCode.isNotBlank()) "Script ready (${item.scriptCode.trim().length} chars)"
                else "Tap to paste Ad Script / HTML / JS",
              style = MaterialTheme.typography.labelSmall,
              color = mutedColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Switch(
            checked = item.enabled,
            onCheckedChange = { onUpdate(item.copy(enabled = it)) },
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ScriptPrimary,
              ),
          )
          IconButton(
            onClick = onDelete,
            modifier = Modifier.size(48.dp).testTag("admin_ad_script_delete_$index"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = "Remove Ad Script box",
              tint = Color(0xFFB91C1C),
            )
          }
        }
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = item.title,
            onValueChange = { if (it.length <= 80) onUpdate(item.copy(title = it)) },
            label = { Text("Script Name / Label") },
            placeholder = { Text("Ad Script #${index + 1}") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("admin_ad_script_title_$index"),
          )

          OutlinedTextField(
            value = item.scriptCode,
            onValueChange = { if (it.length <= 6000) onUpdate(item.copy(scriptCode = it)) },
            label = { Text("Ad Script / HTML / JS Tag") },
            placeholder = { Text("<script>...</script> or <div>...</div>") },
            minLines = 3,
            maxLines = 8,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("admin_ad_script_input_$index"),
          )
        }
      }
    }
  }
}
