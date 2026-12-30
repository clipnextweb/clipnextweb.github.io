package com.example.admin.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.example.admin.data.DynamicServerConfig
import com.example.admin.data.defaultClipnestDynamicServer
import com.example.admin.data.parseFirebaseJsConfig
import java.util.UUID

private val DynPrimary = Color(0xFF1877F2)

@Composable
fun DynamicServerCard(
  savedServers: List<DynamicServerConfig>,
  isDarkMode: Boolean,
  onSaveServers: (List<DynamicServerConfig>, (Result<Unit>) -> Unit) -> Unit,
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
  val draftServers =
    remember(savedServers) {
      mutableStateListOf<DynamicServerConfig>().apply { addAll(savedServers) }
    }
  var expandedBoxIds by remember { mutableStateOf(setOf<String>()) }

  val activeSavedCount = savedServers.count { it.enabled && it.isValidConfig() }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("dynamic_server_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(15.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Tappable Dynamic Server Card header
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { isCardExpanded = !isCardExpanded }
            .padding(vertical = 4.dp)
            .testTag("dynamic_server_card_header"),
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
                imageVector = Icons.Rounded.Dns,
                contentDescription = null,
                tint = DynPrimary,
                modifier = Modifier.size(21.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Dynamic Server",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            Text(
              text =
                when {
                  activeSavedCount == 0 -> "0 servers • Primary Firebase handles all"
                  activeSavedCount == 1 -> "1 server • All videos & docs routed to Server #1"
                  else -> "$activeSavedCount servers • Round-Robin videos & docs active"
                },
              style = MaterialTheme.typography.labelSmall,
              color = if (activeSavedCount == 0) mutedColor else DynPrimary,
            )
          }
        }

        Icon(
          imageVector = if (isCardExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = "Expand Dynamic Server",
          tint = DynPrimary,
        )
      }

      AnimatedVisibility(visible = isCardExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = dividerColor)

          // Plus (+) button bar: tapping opens a new Firebase Config box each time
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Firebase Config Boxes (${draftServers.size})",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = textColor,
              )
              Text(
                text = "Tap + to open a new Firebase config box",
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
              )
            }

            Button(
              onClick = {
                val nextIndex = draftServers.size + 1
                val newServer =
                  DynamicServerConfig(
                    id = "srv_${UUID.randomUUID().toString().take(8)}",
                    label = "Server #$nextIndex",
                    enabled = true,
                  )
                draftServers.add(newServer)
                expandedBoxIds = expandedBoxIds + newServer.id
              },
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = DynPrimary),
              modifier = Modifier.height(48.dp).testTag("dynamic_server_add_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add Firebase Config Box",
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

          if (draftServers.none { it.projectId.equals("clipnest-e05a1", ignoreCase = true) }) {
            OutlinedButton(
              onClick = {
                val preset =
                  defaultClipnestDynamicServer(
                    label = "Server #${draftServers.size + 1} (clipnest-e05a1)",
                  )
                draftServers.add(preset)
                onShowMessage("Added clipnest-e05a1. Tap Save below to sync.")
              },
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, DynPrimary.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dynamic_server_add_clipnest_preset"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = DynPrimary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Quick Add clipnest-e05a1",
                color = DynPrimary,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          if (draftServers.isEmpty()) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = innerSurface,
              border = BorderStroke(1.dp, dividerColor),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  "No Dynamic Server added yet. Primary Firebase (clipnest-e05a1) handles all data automatically. Tap + above to add 1 or more servers.",
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
                modifier = Modifier.padding(14.dp),
              )
            }
          } else {
            draftServers.forEachIndexed { index, server ->
              val isBoxExpanded = expandedBoxIds.contains(server.id)
              DynamicServerConfigBox(
                index = index,
                server = server,
                isExpanded = isBoxExpanded,
                innerSurface = innerSurface,
                textColor = textColor,
                mutedColor = mutedColor,
                dividerColor = dividerColor,
                primaryTint = primaryTint,
                onToggleExpand = {
                  expandedBoxIds =
                    if (isBoxExpanded) expandedBoxIds - server.id else expandedBoxIds + server.id
                },
                onUpdate = { updated -> draftServers[index] = updated },
                onDelete = {
                  draftServers.removeAt(index)
                  expandedBoxIds = expandedBoxIds - server.id
                },
                onShowMessage = onShowMessage,
              )
            }
          }

          Button(
            onClick = {
              val invalidIndices =
                draftServers.mapIndexedNotNull { idx, item ->
                  if (!item.isValidConfig()) idx + 1 else null
                }
              if (invalidIndices.isNotEmpty()) {
                onShowMessage(
                  "Please fill apiKey, databaseURL, projectId & appId for Server #${invalidIndices.first()}"
                )
                return@Button
              }
              val toSave = draftServers.toList()
              onSaveServers(toSave) { result ->
                if (result.isSuccess) {
                  val count = toSave.count { it.enabled }
                  onShowMessage(
                    if (count == 0) {
                      "Saved 0 dynamic servers — Primary Firebase handles all"
                    } else {
                      "$count Dynamic Server(s) saved & synced to User App"
                    }
                  )
                } else {
                  onShowMessage("Saved locally (Firebase sync error)")
                }
              }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DynPrimary),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dynamic_server_save_all_button"),
          ) {
            Text(
              text =
                if (draftServers.isEmpty()) {
                  "Save (Use Primary Server)"
                } else {
                  "Save ${draftServers.size} Dynamic Server(s)"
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
private fun DynamicServerConfigBox(
  index: Int,
  server: DynamicServerConfig,
  isExpanded: Boolean,
  innerSurface: Color,
  textColor: Color,
  mutedColor: Color,
  dividerColor: Color,
  primaryTint: Color,
  onToggleExpand: () -> Unit,
  onUpdate: (DynamicServerConfig) -> Unit,
  onDelete: () -> Unit,
  onShowMessage: (String) -> Unit,
) {
  var jsPasteText by remember(server.id) { mutableStateOf("") }
  val fieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedContainerColor = innerSurface,
      unfocusedContainerColor = innerSurface,
      focusedBorderColor = DynPrimary,
      unfocusedBorderColor = dividerColor,
    )

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = innerSurface,
    border = BorderStroke(1.dp, dividerColor),
    modifier = Modifier.fillMaxWidth().testTag("dynamic_server_box_$index"),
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
              color = DynPrimary,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
          }
          Column {
            Text(
              text = server.label.ifBlank { "Server #${index + 1}" },
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = textColor,
            )
            Text(
              text =
                server.projectId.ifBlank { "Tap to configure Firebase keys" },
              style = MaterialTheme.typography.labelSmall,
              color = mutedColor,
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Switch(
            checked = server.enabled,
            onCheckedChange = { onUpdate(server.copy(enabled = it)) },
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = DynPrimary,
              ),
          )
          IconButton(
            onClick = onDelete,
            modifier = Modifier.size(48.dp).testTag("dynamic_server_delete_$index"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = "Remove server box",
              tint = Color(0xFFB91C1C),
            )
          }
        }
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = jsPasteText,
            onValueChange = { pasted ->
              jsPasteText = pasted
              val parsed = parseFirebaseJsConfig(pasted, server.id, server.label)
              if (parsed != null && parsed.isValidConfig()) {
                onUpdate(parsed.copy(enabled = server.enabled))
                jsPasteText = ""
                onShowMessage("Firebase config auto-filled for Server #${index + 1}")
              }
            },
            label = { Text("Paste firebaseConfig JS snippet (auto-fills)") },
            placeholder = { Text("const firebaseConfig = { apiKey: \"...\", ... };") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("dynamic_server_paste_$index"),
          )

          OutlinedButton(
            onClick = {
              val parsed = parseFirebaseJsConfig(jsPasteText, server.id, server.label)
              if (parsed != null) {
                onUpdate(parsed.copy(enabled = server.enabled))
                jsPasteText = ""
                onShowMessage("Firebase config parsed into fields")
              } else {
                onShowMessage("Could not detect Firebase keys in pasted text")
              }
            },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, dividerColor),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Text("Parse Pasted Config", color = DynPrimary, fontWeight = FontWeight.SemiBold)
          }

          OutlinedTextField(
            value = server.apiKey,
            onValueChange = { onUpdate(server.copy(apiKey = it)) },
            label = { Text("apiKey") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = server.authDomain,
            onValueChange = { onUpdate(server.copy(authDomain = it)) },
            label = { Text("authDomain") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = server.databaseUrl,
            onValueChange = { onUpdate(server.copy(databaseUrl = it)) },
            label = { Text("databaseURL") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = server.projectId,
            onValueChange = { onUpdate(server.copy(projectId = it)) },
            label = { Text("projectId") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = server.storageBucket,
            onValueChange = { onUpdate(server.copy(storageBucket = it)) },
            label = { Text("storageBucket") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = server.messagingSenderId,
            onValueChange = { onUpdate(server.copy(messagingSenderId = it)) },
            label = { Text("messagingSenderId") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = server.appId,
            onValueChange = { onUpdate(server.copy(appId = it)) },
            label = { Text("appId") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = server.measurementId,
            onValueChange = { onUpdate(server.copy(measurementId = it)) },
            label = { Text("measurementId (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }
  }
}
