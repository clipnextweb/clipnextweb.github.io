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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.data.AdminViewerVideoItem
import java.text.NumberFormat
import java.util.Locale

private val ViewerBlue = Color(0xFF1877F2)
private val ViewerBlueBgLight = Color(0xFFDBEAFE)
private val ViewerBlueBgDark = Color(0xFF132642)
private val ViewerAmber = Color(0xFFB45309)

@Composable
fun ViewerListCard(
  videos: List<AdminViewerVideoItem>,
  isLoading: Boolean,
  isDarkMode: Boolean,
  onRefresh: () -> Unit,
  onSendSecretReward: (AdminViewerVideoItem) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboardManager = LocalClipboardManager.current
  val cardColor = if (isDarkMode) Color(0xFF181C24) else Color(0xFFF0F2F5)
  val innerSurface = if (isDarkMode) Color(0xFF0E1117) else Color(0xFFFFFFFF)
  val textColor = if (isDarkMode) Color(0xFFF0F2F5) else Color(0xFF050505)
  val mutedColor = if (isDarkMode) Color(0xFF9EA6B2) else Color(0xFF65676B)
  val dividerColor = if (isDarkMode) Color(0xFF2B313C) else Color(0xFFCED0D4)
  val blueTint = if (isDarkMode) ViewerBlueBgDark else ViewerBlueBgLight

  var isExpanded by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  val numFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

  val filteredVideos =
    remember(videos, searchQuery) {
      val q = searchQuery.trim().lowercase(Locale.US)
      if (q.isEmpty()) videos
      else {
        videos.filter { v ->
          v.caption.lowercase(Locale.US).contains(q) ||
            v.authorName.lowercase(Locale.US).contains(q) ||
            v.authorUsername.lowercase(Locale.US).contains(q) ||
            v.authorId.lowercase(Locale.US).contains(q) ||
            v.youtubeUrl.lowercase(Locale.US).contains(q)
        }
      }
    }

  val topViewsText =
    videos.firstOrNull()?.let { "${numFmt.format(it.viewCount)} top views" } ?: "No videos loaded yet"

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_viewer_list_card"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clickable {
              isExpanded = !isExpanded
              if (isExpanded && videos.isEmpty() && !isLoading) {
                onRefresh()
              }
            }
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag("admin_viewer_list_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(42.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(blueTint),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Leaderboard,
            contentDescription = "Viewer List",
            tint = ViewerBlue,
            modifier = Modifier.size(22.dp),
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Viewer List",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = textColor,
          )
          Text(
            text =
              if (videos.isEmpty()) "Ranked by views (highest first) • Tap to load"
              else "${videos.size} video${if (videos.size == 1) "" else "s"} • $topViewsText",
            style = MaterialTheme.typography.bodySmall,
            color = mutedColor,
          )
        }
        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = if (isExpanded) "Collapse" else "Expand",
          tint = mutedColor,
          modifier = Modifier.size(24.dp),
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          HorizontalDivider(color = dividerColor)

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              placeholder = { Text("Search video, user, or ID...") },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.Search,
                  contentDescription = "Search",
                  tint = mutedColor,
                  modifier = Modifier.size(20.dp),
                )
              },
              singleLine = true,
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = ViewerBlue,
                  unfocusedBorderColor = dividerColor,
                  focusedTextColor = textColor,
                  unfocusedTextColor = textColor,
                  focusedContainerColor = innerSurface,
                  unfocusedContainerColor = innerSurface,
                ),
              modifier = Modifier.weight(1f).testTag("admin_viewer_list_search_input"),
            )
            IconButton(
              onClick = onRefresh,
              enabled = !isLoading,
              modifier = Modifier.size(48.dp).testTag("admin_viewer_list_refresh_btn"),
            ) {
              if (isLoading) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  strokeWidth = 2.dp,
                  color = ViewerBlue,
                )
              } else {
                Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = "Refresh Viewer List",
                  tint = ViewerBlue,
                  modifier = Modifier.size(24.dp),
                )
              }
            }
          }

          Text(
            text =
              "Top viewed videos appear first (#1, #2, #3...). Copy a link or tap Secret Reward to send a private reward directly to the uploader.",
            style = MaterialTheme.typography.bodySmall,
            color = mutedColor,
          )

          if (isLoading && videos.isEmpty()) {
            Box(
              modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(color = ViewerBlue)
            }
          } else if (filteredVideos.isEmpty()) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = innerSurface,
              border = BorderStroke(1.dp, dividerColor),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = if (videos.isEmpty()) "No videos found yet. Tap refresh to retry." else "No videos match your search.",
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
                modifier = Modifier.padding(16.dp),
              )
            }
          } else {
            val visibleItems = filteredVideos.take(100)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              visibleItems.forEachIndexed { idx, item ->
                val rank = idx + 1
                val rankBg =
                  when (rank) {
                    1 -> Color(0xFFFEF3C7)
                    2 -> Color(0xFFE5E7EB)
                    3 -> Color(0xFFFED7AA)
                    else -> blueTint
                  }
                val rankFg =
                  when (rank) {
                    1 -> Color(0xFFB45309)
                    2 -> Color(0xFF374151)
                    3 -> Color(0xFF9A3412)
                    else -> ViewerBlue
                  }
                val link = item.bestLink()
                val uploaderDisplay = item.authorName.ifBlank { item.authorUsername.ifBlank { "Unknown" } }
                val handleText =
                  if (item.authorUsername.isNotBlank()) "@${item.authorUsername.removePrefix("@")}"
                  else ""

                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = innerSurface,
                  border = BorderStroke(1.dp, if (rank == 1) Color(0xFFF59E0B) else dividerColor),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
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
                        Surface(
                          shape = RoundedCornerShape(999.dp),
                          color = rankBg,
                        ) {
                          Text(
                            text = "#$rank",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                            color = rankFg,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                          )
                        }
                        Text(
                          text = "$uploaderDisplay${if (handleText.isNotBlank()) " ($handleText)" else ""}",
                          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                          color = textColor,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = blueTint,
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                          Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = "Views",
                            tint = ViewerBlue,
                            modifier = Modifier.size(14.dp),
                          )
                          Text(
                            text = "${numFmt.format(item.viewCount)} views",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = ViewerBlue,
                          )
                        }
                      }
                    }

                    if (item.caption.isNotBlank()) {
                      Text(
                        text = item.caption,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = textColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }

                    Text(
                      text = "User ID: ${item.bestUploaderId().ifBlank { "Unknown" }}",
                      style = MaterialTheme.typography.labelSmall,
                      color = mutedColor,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )

                    if (link.isNotBlank()) {
                      Text(
                        text = link,
                        style = MaterialTheme.typography.labelSmall,
                        color = ViewerBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }

                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      OutlinedButton(
                        onClick = {
                          if (link.isNotBlank()) {
                            clipboardManager.setText(AnnotatedString(link))
                            onShowMessage("Video link copied!")
                          } else {
                            onShowMessage("No link available for this video.")
                          }
                        },
                        enabled = link.isNotBlank(),
                        border = BorderStroke(1.dp, dividerColor),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_viewer_copy_link_$idx"),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.ContentCopy,
                          contentDescription = "Copy Link",
                          tint = textColor,
                          modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Link", color = textColor, maxLines = 1)
                      }
                      Button(
                        onClick = { onSendSecretReward(item) },
                        colors = ButtonDefaults.buttonColors(containerColor = ViewerAmber, contentColor = Color.White),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_viewer_reward_btn_$idx"),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.CardGiftcard,
                          contentDescription = "Send Secret Reward",
                          modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Secret Reward", fontWeight = FontWeight.Bold, maxLines = 1)
                      }
                    }
                  }
                }
              }
              if (filteredVideos.size > 100) {
                Text(
                  text = "Showing top 100 of ${filteredVideos.size} videos. Use search to find older videos.",
                  style = MaterialTheme.typography.labelSmall,
                  color = mutedColor,
                  modifier = Modifier.padding(top = 4.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}
