package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.ModeComment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.content.Intent
import android.net.Uri
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AdSlotConfig
import com.example.data.AdminAdScriptItem
import com.example.data.CoinBoostControlConfig
import com.example.data.DirectLinkAdItem
import com.example.data.DirectLinkValidator
import com.example.data.DynamicAdResolver
import com.example.data.PostComment
import com.example.data.PostType
import com.example.data.PresetProfileMedia
import com.example.data.ResolvedAdSpec
import com.example.data.UserAdControlConfig
import com.example.data.VideoControlConfig
import com.example.data.VideoPost
import com.example.data.YourIdMonetizationConfig
import com.example.data.buildAutoEmbedUrl
import com.example.data.extractYouTubeVideoId
import com.example.data.formatCompactCount
import com.example.data.formatRelativeTime
import com.example.data.isShortsUrl
import com.example.data.pickAdminAdScriptForSlot
import com.example.ui.UiState
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestBadge
import com.example.ui.theme.ClipNestButtonGray
import com.example.ui.theme.ClipNestDivider
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestPrimaryLight
import com.example.ui.theme.ClipNestSecondary
import com.example.ui.theme.ClipNestText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePostModalSheet(
  videoControl: VideoControlConfig = VideoControlConfig(),
  userAdControl: UserAdControlConfig = UserAdControlConfig(),
  coinBoostControl: CoinBoostControlConfig = CoinBoostControlConfig(),
  coinBalance: Long = 0L,
  availableDirectLinksCount: Int = 0,
  onPickDirectLink: () -> DirectLinkAdItem? = { null },
  todaySharesUsed: Int = 0,
  onDismiss: () -> Unit,
  onSubmit: (
    youtubeUrl: String,
    caption: String,
    postType: PostType,
    userAdScript: String,
    coinBoostSteps: Int,
    usedDirectLinkBoost: Boolean,
    onDone: () -> Unit,
    onError: (String) -> Unit,
  ) -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var youtubeUrl by remember { mutableStateOf("") }
  var caption by remember { mutableStateOf("") }
  var userAdScript by remember { mutableStateOf("") }
  var selectedType by remember { mutableStateOf(PostType.VIDEO) }
  var isSubmitting by remember { mutableStateOf(false) }
  var isPreviewConfirmed by remember { mutableStateOf(false) }
  var previewStatus by remember { mutableStateOf<EmbedPlaybackStatus>(EmbedPlaybackStatus.Loading) }
  var previewReloadNonce by remember { mutableIntStateOf(0) }
  var coinBoostSteps by remember { mutableIntStateOf(0) }
  var usedDirectLinkBoost by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  val safeBoostCfg = remember(coinBoostControl) { coinBoostControl.sanitized() }
  val maxAffordableSteps = remember(safeBoostCfg, coinBalance) { safeBoostCfg.maxAffordableSteps(coinBalance) }
  val selectedCoinCost = safeBoostCfg.computeCoinCost(coinBoostSteps)
  val totalBoostMinutes = safeBoostCfg.computeTotalBoostMinutes(coinBoostSteps, usedDirectLinkBoost)

  val detectedVideoId = remember(youtubeUrl) { extractYouTubeVideoId(youtubeUrl) }
  val autoEmbedUrl = remember(detectedVideoId) { detectedVideoId?.let(::buildAutoEmbedUrl) }

  LaunchedEffect(youtubeUrl) {
    if (isShortsUrl(youtubeUrl)) {
      selectedType = PostType.SHORT
    }
  }

  LaunchedEffect(detectedVideoId) {
    isPreviewConfirmed = false
    previewStatus = EmbedPlaybackStatus.Loading
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = ClipNestBackground,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp)
          .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Share a YouTube Clip",
          style = MaterialTheme.typography.titleLarge,
          color = ClipNestText,
        )
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close", tint = ClipNestMuted)
        }
      }

      if (videoControl.limitEnabled) {
        val quotaExhausted = todaySharesUsed >= videoControl.dailyLimit
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (quotaExhausted) ClipNestBadge.copy(alpha = 0.12f) else ClipNestPrimaryLight,
          border =
            BorderStroke(
              1.dp,
              if (quotaExhausted) ClipNestBadge.copy(alpha = 0.55f) else ClipNestPrimary.copy(alpha = 0.35f),
            ),
          modifier = Modifier.fillMaxWidth().testTag("post_daily_quota_banner"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = if (quotaExhausted) Icons.Rounded.ErrorOutline else Icons.Rounded.Tune,
              contentDescription = null,
              tint = if (quotaExhausted) ClipNestBadge else ClipNestPrimary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text =
                if (quotaExhausted) {
                  "Daily limit reached ($todaySharesUsed / ${videoControl.dailyLimit} embed links shared today). Try again tomorrow."
                } else {
                  "Daily embed quota: $todaySharesUsed / ${videoControl.dailyLimit} shared today"
                },
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = if (quotaExhausted) ClipNestBadge else ClipNestPrimary,
            )
          }
        }
      }

      OutlinedTextField(
        value = youtubeUrl,
        onValueChange = {
          youtubeUrl = it
          errorText = null
        },
        label = { Text("YouTube Video or Shorts Link") },
        placeholder = { Text("https://youtube.com/watch?v=... or https://youtu.be/...") },
        supportingText = {
          Text("Any normal YouTube link will automatically convert to Embed Preview below.")
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ClipNestPrimary,
            unfocusedBorderColor = ClipNestDivider,
            focusedContainerColor = ClipNestSecondary,
            unfocusedContainerColor = ClipNestSecondary,
          ),
        modifier = Modifier.fillMaxWidth().testTag("post_youtube_url_input"),
      )

      if (detectedVideoId != null && autoEmbedUrl != null) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = ClipNestSecondary,
          border =
            BorderStroke(
              1.2.dp,
              if (previewStatus is EmbedPlaybackStatus.Error) ClipNestBadge.copy(alpha = 0.65f)
              else ClipNestPrimary.copy(alpha = 0.35f),
            ),
          modifier = Modifier.fillMaxWidth().testTag("post_embed_preview_box"),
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
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Auto-Embed Preview",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = ClipNestText,
                )
                Text(
                  text = autoEmbedUrl,
                  style = MaterialTheme.typography.labelSmall,
                  color = ClipNestPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color =
                    when (previewStatus) {
                      is EmbedPlaybackStatus.Error -> ClipNestBadge.copy(alpha = 0.14f)
                      else -> ClipNestPrimaryLight
                    },
                ) {
                  Text(
                    text =
                      when (val s = previewStatus) {
                        is EmbedPlaybackStatus.Playing -> "Playing OK"
                        is EmbedPlaybackStatus.Ready -> "Embed Ready"
                        is EmbedPlaybackStatus.Error ->
                          if (s.code.isNotBlank()) "Error ${s.code}" else "Blocked"
                        is EmbedPlaybackStatus.Loading -> "Loading..."
                      },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color =
                      if (previewStatus is EmbedPlaybackStatus.Error) ClipNestBadge
                      else ClipNestPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
                IconButton(
                  onClick = {
                    previewStatus = EmbedPlaybackStatus.Loading
                    previewReloadNonce += 1
                  },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reload Preview",
                    tint = ClipNestPrimary,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }

            key(detectedVideoId, previewReloadNonce) {
              YouTubeEmbedPlayer(
                videoId = detectedVideoId,
                aspectRatio = 16f / 9f,
                autoPlayOnStart = true,
                cornerRadius = 12.dp,
                onPlaybackStatusChange = { status -> previewStatus = status },
                testTag = "post_preview_youtube_player",
              )
            }

            if (previewStatus is EmbedPlaybackStatus.Error) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ErrorOutline,
                  contentDescription = null,
                  tint = ClipNestBadge,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "This video may block external embedding. Try another YouTube link.",
                  style = MaterialTheme.typography.labelSmall,
                  color = ClipNestBadge,
                )
              }
            }

            Surface(
              shape = RoundedCornerShape(12.dp),
              color =
                if (isPreviewConfirmed) ClipNestPrimaryLight.copy(alpha = 0.7f)
                else ClipNestBackground,
              border =
                BorderStroke(
                  1.dp,
                  if (isPreviewConfirmed) ClipNestPrimary else ClipNestDivider,
                ),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable {
                    isPreviewConfirmed = !isPreviewConfirmed
                    errorText = null
                  }
                  .testTag("post_preview_confirm_row"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Checkbox(
                  checked = isPreviewConfirmed,
                  onCheckedChange = { checked ->
                    isPreviewConfirmed = checked
                    errorText = null
                  },
                  colors =
                    CheckboxDefaults.colors(
                      checkedColor = ClipNestPrimary,
                      uncheckedColor = ClipNestMuted,
                    ),
                  modifier = Modifier.testTag("post_preview_confirm_checkbox"),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Video plays properly — Confirm",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (isPreviewConfirmed) ClipNestPrimary else ClipNestText,
                  )
                  Text(
                    text = "Verify the video above plays cleanly before sharing.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ClipNestMuted,
                  )
                }
                if (isPreviewConfirmed) {
                  Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = ClipNestPrimary,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }
          }
        }
      }

      OutlinedTextField(
        value = caption,
        onValueChange = {
          if (it.length <= 500) caption = it
          errorText = null
        },
        label = { Text("Caption (use @mention to tag)") },
        placeholder = { Text("Say something about this clip…") },
        minLines = 2,
        maxLines = 4,
        shape = RoundedCornerShape(14.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ClipNestPrimary,
            unfocusedBorderColor = ClipNestDivider,
            focusedContainerColor = ClipNestSecondary,
            unfocusedContainerColor = ClipNestSecondary,
          ),
        modifier = Modifier.fillMaxWidth().testTag("post_caption_input"),
      )

      Text(
        text = "Format",
        style = MaterialTheme.typography.labelLarge,
        color = ClipNestText,
      )

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            PostType.VIDEO to "Video",
            PostType.SHORT to "Short / Reel",
            PostType.THUMBNAIL to "Thumbnail",
          )
          .forEach { (type, title) ->
            val selected = selectedType == type
            FilterChip(
              selected = selected,
              onClick = { selectedType = type },
              label = { Text(title) },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = ClipNestPrimaryLight,
                  selectedLabelColor = ClipNestPrimary,
                  containerColor = ClipNestSecondary,
                  labelColor = ClipNestMuted,
                ),
            )
          }
      }

      OutlinedTextField(
        value = userAdScript,
        onValueChange = {
          if (it.length <= 4000) userAdScript = it
          errorText = null
        },
        label = { Text("Ad Zone ID / Adsterra Script / AdMob Native Unit ID (Optional)") },
        placeholder = {
          Text("Enter AdMob Native Unit ID (ca-app-pub-...) or Adsterra / Monetag script or link")
        },
        supportingText = {
          val longLabel = UserAdControlConfig.formatDelayLabel(userAdControl.longVideoDelaySeconds)
          val reelLabel = UserAdControlConfig.formatDelayLabel(userAdControl.reelDelaySeconds)
          Text("Saved to server with this clip. Stays hidden until viewer watches $longLabel (Long video) or $reelLabel (Reel) without seeking.")
        },
        minLines = 3,
        maxLines = 6,
        shape = RoundedCornerShape(14.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ClipNestPrimary,
            unfocusedBorderColor = ClipNestDivider,
            focusedContainerColor = ClipNestSecondary,
            unfocusedContainerColor = ClipNestSecondary,
          ),
        modifier = Modifier.fillMaxWidth().testTag("post_ad_script_input"),
      )

      if (safeBoostCfg.enabled) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = ClipNestSecondary,
          border = BorderStroke(1.2.dp, if (totalBoostMinutes > 0) ClipNestPrimary.copy(alpha = 0.6f) else Color(0xFFF59E0B).copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth().testTag("post_boost_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                PremiumRocketBadge(badgeSize = 32.dp, iconSize = 18.dp)
                Text(
                  text = "Video Boost (Optional)",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = ClipNestText,
                )
              }
              PremiumCoinPill(coinBalance = coinBalance)
            }

            Text(
              text = "${safeBoostCfg.coinsPerBoostStep} coins = ${safeBoostCfg.formatBoostDuration(safeBoostCfg.boostMinutesPerStep)} boost. Boosted videos appear completely normal in the feed.",
              style = MaterialTheme.typography.labelSmall,
              color = ClipNestMuted,
            )

            Surface(
              shape = RoundedCornerShape(12.dp),
              color = ClipNestBackground,
              border = BorderStroke(1.dp, ClipNestDivider),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                IconButton(
                  onClick = { if (coinBoostSteps > 0) coinBoostSteps -= 1 },
                  enabled = coinBoostSteps > 0,
                  modifier = Modifier.size(48.dp).testTag("post_boost_coin_minus"),
                ) {
                  Icon(Icons.Rounded.Remove, contentDescription = "Reduce boost", tint = if (coinBoostSteps > 0) ClipNestPrimary else ClipNestMuted)
                }
                Column(
                  modifier = Modifier.weight(1f),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Text(
                    text =
                      if (coinBoostSteps == 0) {
                        "Boost Off (0 Coins)"
                      } else {
                        "$selectedCoinCost Coins → ${safeBoostCfg.formatBoostDuration(coinBoostSteps * safeBoostCfg.boostMinutesPerStep)}"
                      },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (coinBoostSteps > 0) ClipNestPrimary else ClipNestText,
                  )
                  Text(
                    text =
                      if (maxAffordableSteps == 0) {
                        "Need at least ${safeBoostCfg.coinsPerBoostStep} coins to boost"
                      } else {
                        "Up to $maxAffordableSteps step(s) available"
                      },
                    style = MaterialTheme.typography.labelSmall,
                    color = ClipNestMuted,
                  )
                }
                IconButton(
                  onClick = {
                    if (coinBoostSteps < maxAffordableSteps) {
                      coinBoostSteps += 1
                      errorText = null
                    } else {
                      errorText = "Earn more coins to boost longer (${safeBoostCfg.coinsPerBoostStep} coins/step)."
                    }
                  },
                  modifier = Modifier.size(48.dp).testTag("post_boost_coin_plus"),
                ) {
                  Icon(
                    Icons.Rounded.Add,
                    contentDescription = "Add coin boost",
                    tint = if (coinBoostSteps < maxAffordableSteps) ClipNestPrimary else ClipNestMuted,
                  )
                }
              }
            }

            OutlinedButton(
              onClick = {
                val chosen = onPickDirectLink()
                if (chosen != null && DirectLinkValidator.isSafeHttpUrl(chosen.url)) {
                  runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(chosen.url)).apply {
                      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                  }
                  usedDirectLinkBoost = true
                  errorText = null
                } else if (availableDirectLinksCount == 0) {
                  errorText = "No active ad-boost link is available right now."
                }
              },
              shape = RoundedCornerShape(12.dp),
              border =
                BorderStroke(
                  1.dp,
                  if (usedDirectLinkBoost) Color(0xFF0F766E) else Color(0xFFD97706).copy(alpha = 0.7f),
                ),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  containerColor =
                    if (usedDirectLinkBoost) Color(0xFF0F766E) else Color(0xFFFEF3C7),
                ),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("post_direct_link_boost_button"),
            ) {
              Icon(
                imageVector = if (usedDirectLinkBoost) Icons.Rounded.CheckCircle else Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = if (usedDirectLinkBoost) Color.White else Color(0xFF92400E),
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text =
                  if (usedDirectLinkBoost) {
                    "Ad Boost Applied (+${safeBoostCfg.formatBoostDuration(safeBoostCfg.directLinkBoostMinutes)})"
                  } else {
                    "Watch Ad to Boost (+${safeBoostCfg.formatBoostDuration(safeBoostCfg.directLinkBoostMinutes)})"
                  },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (usedDirectLinkBoost) Color.White else Color(0xFF92400E),
              )
            }

            if (totalBoostMinutes > 0) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFCCFBF1),
                border = BorderStroke(1.dp, Color(0xFF5EEAD4)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                val breakdown =
                  buildList {
                    if (coinBoostSteps > 0) add("$selectedCoinCost Coins")
                    if (usedDirectLinkBoost) add("Ad Boost")
                  }.joinToString(" + ")
                Text(
                  text = "Total Boost: ${safeBoostCfg.formatBoostDuration(totalBoostMinutes)} ($breakdown)",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = Color(0xFF0F766E),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                )
              }
            }
          }
        }
      }

      if (!errorText.isNullOrBlank()) {
        Text(
          text = errorText!!,
          style = MaterialTheme.typography.bodyMedium,
          color = ClipNestBadge,
        )
      }

      val quotaBlocked = videoControl.limitEnabled && todaySharesUsed >= videoControl.dailyLimit
      Button(
        onClick = {
          if (quotaBlocked) {
            errorText = "Daily limit reached (${videoControl.dailyLimit} embed link(s)/day). Try again tomorrow."
            return@Button
          }
          if (detectedVideoId == null) {
            errorText = "Please paste a valid YouTube link or video ID."
            return@Button
          }
          if (!isPreviewConfirmed) {
            errorText = "Please check the preview box above and confirm the video plays properly."
            return@Button
          }
          isSubmitting = true
          onSubmit(
            autoEmbedUrl ?: youtubeUrl,
            caption,
            selectedType,
            userAdScript,
            coinBoostSteps,
            usedDirectLinkBoost,
            {
              isSubmitting = false
              onDismiss()
            },
            { err ->
              isSubmitting = false
              errorText = err
            },
          )
        },
        enabled = !isSubmitting && !quotaBlocked,
        shape = RoundedCornerShape(12.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = if (detectedVideoId != null && isPreviewConfirmed) ClipNestPrimary else ClipNestPrimary.copy(alpha = 0.65f),
          ),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("submit_post_button"),
      ) {
        if (isSubmitting) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
          Text(
            text = "Confirm & Share Clip",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsModalSheet(
  post: VideoPost,
  commentsState: UiState<List<PostComment>>,
  onDismiss: () -> Unit,
  onSubmitComment: (String, onDone: () -> Unit) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var commentInput by remember { mutableStateOf("") }
  var isSending by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = ClipNestBackground,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth().heightIn(min = 280.dp, max = 520.dp).navigationBarsPadding(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Comments (${post.commentCount})",
          style = MaterialTheme.typography.titleLarge,
          color = ClipNestText,
        )
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close comments", tint = ClipNestMuted)
        }
      }
      HorizontalDivider(color = ClipNestDivider)

      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (commentsState) {
          is UiState.Loading ->
            CircularProgressIndicator(
              color = ClipNestPrimary,
              modifier = Modifier.align(Alignment.Center),
            )
          is UiState.Error ->
            Text(
              text = commentsState.message,
              color = ClipNestBadge,
              modifier = Modifier.align(Alignment.Center).padding(20.dp),
            )
          is UiState.Success -> {
            if (commentsState.data.isEmpty()) {
              Text(
                text = "No comments yet. Start the conversation!",
                style = MaterialTheme.typography.bodyMedium,
                color = ClipNestMuted,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
              )
            } else {
              LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                items(commentsState.data, key = { it.id }) { comment ->
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    AsyncImage(
                      model = PresetProfileMedia.resolveAvatarModel(comment.authorPhotoUrl),
                      placeholder = painterResource(R.drawable.img_default_avatar),
                      error = painterResource(R.drawable.img_default_avatar),
                      contentDescription = comment.authorName,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.size(34.dp).clip(CircleShape),
                    )
                    Surface(
                      shape = RoundedCornerShape(14.dp),
                      color = ClipNestSecondary,
                      modifier = Modifier.weight(1f),
                    ) {
                      Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(
                          horizontalArrangement = Arrangement.SpaceBetween,
                          modifier = Modifier.fillMaxWidth(),
                        ) {
                          Text(
                            text = comment.authorName,
                            style = MaterialTheme.typography.labelLarge,
                            color = ClipNestText,
                          )
                          Text(
                            text = formatRelativeTime(comment.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = ClipNestMuted,
                          )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                          text = comment.text,
                          style = MaterialTheme.typography.bodyMedium,
                          color = ClipNestText,
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      HorizontalDivider(color = ClipNestDivider)
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = commentInput,
          onValueChange = { if (it.length <= 500) commentInput = it },
          placeholder = { Text("Write a comment or @mention…") },
          singleLine = true,
          shape = RoundedCornerShape(24.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = ClipNestSecondary,
              unfocusedContainerColor = ClipNestSecondary,
              focusedBorderColor = ClipNestPrimary,
              unfocusedBorderColor = Color.Transparent,
            ),
          modifier = Modifier.weight(1f).testTag("comment_input"),
        )
        IconButton(
          onClick = {
            if (commentInput.isNotBlank() && !isSending) {
              isSending = true
              onSubmitComment(commentInput) {
                commentInput = ""
                isSending = false
              }
            }
          },
          enabled = commentInput.isNotBlank() && !isSending,
          modifier = Modifier.size(48.dp).testTag("send_comment_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.Send,
            contentDescription = "Send comment",
            tint = if (commentInput.isNotBlank()) ClipNestPrimary else ClipNestMuted,
          )
        }
      }
    }
  }
}

private const val REELS_AD_INTERVAL = 6

private sealed interface ReelPagerItem {
  data class Video(val shortIndex: Int, val post: VideoPost) : ReelPagerItem

  data class Ad(val sequence: Int) : ReelPagerItem
}

@Composable
fun ShortsFullScreenViewer(
  shorts: List<VideoPost>,
  initialIndex: Int,
  likedPostIds: Set<String>,
  reelsAdConfig: AdSlotConfig? = null,
  adminAdScripts: List<AdminAdScriptItem> = emptyList(),
  userMonetization: YourIdMonetizationConfig = YourIdMonetizationConfig(),
  userAdControl: UserAdControlConfig = UserAdControlConfig(),
  onResolvePostAdScript: suspend (VideoPost) -> String? = {
    it.userAdScript.trim().takeIf { s -> s.isNotBlank() }
  },
  onOpenCreatorProfile: (creatorId: String, creatorName: String, creatorPhotoUrl: String?) -> Unit = { _, _, _ -> },
  onClose: () -> Unit,
  onVerifiedView: (postId: String, watchDurationMs: Long) -> Unit,
  onLike: (VideoPost) -> Unit,
  onComment: (VideoPost) -> Unit,
  onShare: (VideoPost) -> Unit,
) {
  BackHandler { onClose() }

  val pagerItems =
    remember(shorts, reelsAdConfig, adminAdScripts) {
      buildList {
        shorts.forEachIndexed { idx, post ->
          add(ReelPagerItem.Video(shortIndex = idx, post = post))
          val shouldInsertAd =
            (idx + 1) % REELS_AD_INTERVAL == 0 ||
              (shorts.size in 2 until REELS_AD_INTERVAL && idx == shorts.lastIndex)
          if (shouldInsertAd) {
            val seq =
              if (shorts.size < REELS_AD_INTERVAL) 1
              else (idx + 1) / REELS_AD_INTERVAL
            val slotOverride =
              pickAdminAdScriptForSlot(
                scripts = adminAdScripts,
                slotOrdinal = (seq - 1).coerceAtLeast(0),
              )
            if (DynamicAdResolver.resolveAdminSlotAd(reelsAdConfig, slotOverride) !is ResolvedAdSpec.None) {
              add(ReelPagerItem.Ad(sequence = seq))
            }
          }
        }
      }
    }

  val targetInitialPage =
    remember(pagerItems, initialIndex) {
      val mapped =
        pagerItems.indexOfFirst {
          it is ReelPagerItem.Video && it.shortIndex == initialIndex
        }
      if (mapped >= 0) mapped else 0
    }

  Dialog(
    onDismissRequest = onClose,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    val pagerState =
      rememberPagerState(
        initialPage = targetInitialPage.coerceIn(0, (pagerItems.size - 1).coerceAtLeast(0)),
        pageCount = { pagerItems.size },
      )

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0B111B))) {
      VerticalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        flingBehavior =
          PagerDefaults.flingBehavior(
            state = pagerState,
            snapPositionalThreshold = 0.22f,
          ),
        key = { page ->
          when (val item = pagerItems[page]) {
            is ReelPagerItem.Video -> "reel_${item.post.id}_${item.shortIndex}"
            is ReelPagerItem.Ad -> "reel_ad_${item.sequence}"
          }
        },
        modifier = Modifier.fillMaxSize(),
      ) { page ->
        when (val item = pagerItems[page]) {
          is ReelPagerItem.Video -> {
            val post = item.post
            val isLiked = likedPostIds.contains(post.id)
            val isCurrentPage = page == pagerState.currentPage
            val isSettledCurrentPage = isCurrentPage && !pagerState.isScrollInProgress
            var isReelPaused by remember(post.id, isCurrentPage) { mutableStateOf(false) }
            val watchTracker =
              rememberAttentiveWatchTracker(
                postId = post.id,
                requiredWatchMillis = userAdControl.reelRequiredMillis(),
                isActive = isCurrentPage,
              )
            var unlockedUserAdScript by remember(post.id) { mutableStateOf<String?>(null) }

            LaunchedEffect(post.id, watchTracker.isUnlocked) {
              unlockedUserAdScript =
                if (watchTracker.isUnlocked) {
                  onResolvePostAdScript(post)?.trim()?.takeIf { it.isNotBlank() }
                } else {
                  null
                }
            }

            Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
              Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                YouTubeEmbedPlayer(
                  videoId = post.youtubeVideoId,
                  fillMaxSize = true,
                  autoPlayOnStart = isSettledCurrentPage,
                  isExternallyPaused = isReelPaused || pagerState.isScrollInProgress,
                  unmountWhenInactive = true,
                  suppressThumbnailOverlay = true,
                  cornerRadius = 0.dp,
                  onPlayerStateChange = watchTracker::onPlayerState,
                  onVideoTimeUpdate = watchTracker::onVideoTime,
                  modifier = Modifier.fillMaxSize(),
                  testTag = "shorts_player_${post.id}",
                )

                // Transparent Compose gesture layer: vertical drags glide directly through to
                // VerticalPager without WebView touch interception, while single taps toggle pause/play.
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .pointerInput(post.id) {
                        detectTapGestures(
                          onTap = { isReelPaused = !isReelPaused }
                        )
                      }
                      .testTag("shorts_tap_pause_overlay_${post.id}"),
                )

                if (isReelPaused && isCurrentPage) {
                  Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.54f),
                    modifier = Modifier.align(Alignment.Center).size(64.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Resume reel",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                      )
                    }
                  }
                }

                val overlayTextShadow =
                  Shadow(
                    color = Color.Black.copy(alpha = 0.7f),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 4f,
                  )

                // Transparent creator overlay (no black background bar)
                Column(
                  modifier =
                    Modifier
                      .align(Alignment.BottomStart)
                      .fillMaxWidth(0.76f)
                      .padding(start = 14.dp, bottom = 44.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier =
                      Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                          onOpenCreatorProfile(post.authorId, post.authorName, post.authorPhotoUrl)
                        }
                        .padding(horizontal = 2.dp, vertical = 4.dp)
                        .testTag("reels_creator_profile_${post.id}"),
                  ) {
                    AsyncImage(
                      model = PresetProfileMedia.resolveAvatarModel(post.authorPhotoUrl),
                      placeholder = painterResource(R.drawable.img_default_avatar),
                      error = painterResource(R.drawable.img_default_avatar),
                      contentDescription = post.authorName,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.size(34.dp).clip(CircleShape),
                    )
                    Text(
                      text = post.authorName,
                      style =
                        MaterialTheme.typography.titleMedium.copy(
                          fontWeight = FontWeight.Bold,
                          shadow = overlayTextShadow,
                        ),
                      color = Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  if (post.caption.isNotBlank()) {
                    Text(
                      text = post.caption,
                      style = MaterialTheme.typography.bodyMedium.copy(shadow = overlayTextShadow),
                      color = Color.White,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }

                // Centered right-edge View / Like / Comment / Share icons with no black background box
                Column(
                  modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  ShortsActionMetric(
                    icon = Icons.Rounded.Visibility,
                    count = formatCompactCount(post.viewCount),
                    tint = Color.White,
                    textShadow = overlayTextShadow,
                    onClick = {},
                  )
                  ShortsActionMetric(
                    icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    count = formatCompactCount(post.likeCount),
                    tint = if (isLiked) ClipNestPrimary else Color.White,
                    textShadow = overlayTextShadow,
                    onClick = { onLike(post) },
                  )
                  ShortsActionMetric(
                    icon = Icons.Rounded.ModeComment,
                    count = formatCompactCount(post.commentCount),
                    tint = Color.White,
                    textShadow = overlayTextShadow,
                    onClick = { onComment(post) },
                  )
                  ShortsActionMetric(
                    icon = Icons.Rounded.Share,
                    count = formatCompactCount(post.shareCount),
                    tint = Color.White,
                    textShadow = overlayTextShadow,
                    onClick = { onShare(post) },
                  )
                }
              }

              // Hidden until viewer attentively watches admin-configured reel delay without seeking, and only shown if author has an AdMob Native Unit ID or Ad Zone / Script.
              // Views count strictly when the user ad actually renders/shows so views match ad impressions.
              val activeAdScript = unlockedUserAdScript.orEmpty()
              val resolvedUserAd =
                remember(userMonetization.enabled, activeAdScript) {
                  DynamicAdResolver.resolveUserVideoAd(
                    monetizationEnabled = userMonetization.enabled,
                    rawUserAdInput = activeAdScript,
                  )
                }
              var userAdFailed by remember(post.id, activeAdScript) { mutableStateOf(false) }
              AnimatedVisibility(visible = resolvedUserAd !is ResolvedAdSpec.None && !userAdFailed) {
                val reelsBottomAdHeight =
                  if (resolvedUserAd is ResolvedAdSpec.AdMobNative) {
                    76.dp
                  } else {
                    resolveUserAdSlotHeight(
                      postAdScript = activeAdScript,
                      compactDefault = 62.dp,
                      maxAllowedHeight = 262.dp,
                    )
                  }
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color(0xFF161D2E),
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(horizontal = 12.dp, vertical = 8.dp)
                      .clip(RoundedCornerShape(12.dp)),
                ) {
                  DynamicUserVideoAdSlot(
                    monetizationConfig = userMonetization,
                    postAdScript = activeAdScript,
                    slotHeight = reelsBottomAdHeight,
                    webviewTestTag = "reels_user_bottom_ad_slot_${post.id}",
                    nativeTestTag = "reels_user_bottom_native_ad_slot_${post.id}",
                    onAdShown = {
                      if (isCurrentPage) {
                        onVerifiedView(post.id, watchTracker.accumulatedWatchMs)
                      }
                    },
                    onAdLoadFailed = { userAdFailed = true },
                  )
                }
              }
            }
          }

          is ReelPagerItem.Ad -> {
            val activeAdConfig = reelsAdConfig ?: AdSlotConfig()
            val slotOverride =
              pickAdminAdScriptForSlot(
                scripts = adminAdScripts,
                slotOrdinal = (item.sequence - 1).coerceAtLeast(0),
              )
            var adPageFailed by remember(item.sequence, activeAdConfig, slotOverride) { mutableStateOf(false) }
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .statusBarsPadding()
                  .navigationBarsPadding()
                  .testTag("reels_player_ad_page_${item.sequence}"),
            ) {
              if (!adPageFailed) {
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .padding(top = 16.dp, bottom = 56.dp, start = 14.dp, end = 14.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF10192A),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth().aspectRatio(9f / 16f),
                  ) {
                    DynamicAdminAdSlot(
                      config = activeAdConfig,
                      overrideAdScript = slotOverride,
                      slotHeight = null,
                      compactMode = false,
                      webviewTestTag = "reels_player_ad_webview_${item.sequence}",
                      nativeTestTag = "reels_player_ad_native_${item.sequence}",
                      onAdLoadFailed = { adPageFailed = true },
                    )
                  }
                }
              }

              Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.SwipeUp,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = "Swipe up for next reel",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ShortsActionMetric(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  count: String,
  tint: Color,
  textShadow: Shadow = Shadow.None,
  onClick: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier =
      Modifier
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .clickable(onClick = onClick)
        .padding(4.dp),
  ) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = count,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, shadow = textShadow),
      color = Color.White,
    )
  }
}

@Composable
fun EditProfileDialog(
  userId: String = "guest",
  initialName: String,
  initialBio: String,
  initialPhotoUrl: String? = null,
  initialCoverUrl: String? = null,
  termsText: String = com.example.data.ProfileOnboardingDefaults.TERMS_TEXT_BN,
  promoCodeBonusCoins: Int = com.example.data.CoinBoostControlConfig.DEFAULT_PROMO_CODE_BONUS_COINS,
  onOnboardingSaved: (com.example.data.ProfileOnboardingData) -> Unit = {},
  onDismiss: () -> Unit,
  onSave: (
    name: String,
    bio: String,
    photoUrl: String?,
    coverUrl: String,
    onDone: () -> Unit,
    onError: (String) -> Unit,
  ) -> Unit,
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val onboardingStore = remember(context) { com.example.data.ProfileOnboardingStore(context) }
  val mediaLockStore = remember(context) { com.example.data.ProfileMediaLockStore(context) }
  val existingOnboarding = remember(onboardingStore, userId) { onboardingStore.load(userId) }
  val isOnboardingLocked = existingOnboarding?.locked == true

  val nowCheckMs = remember { System.currentTimeMillis() }
  val photoLockedUntilMs = remember(mediaLockStore, userId) { mediaLockStore.getPhotoLockedUntilMs(userId) }
  val coverLockedUntilMs = remember(mediaLockStore, userId) { mediaLockStore.getCoverLockedUntilMs(userId) }
  val isPhotoLocked = nowCheckMs < photoLockedUntilMs
  val isCoverLocked = nowCheckMs < coverLockedUntilMs

  var onboardingDraft by remember(existingOnboarding) {
    mutableStateOf(existingOnboarding ?: com.example.data.ProfileOnboardingData())
  }
  var name by remember { mutableStateOf(initialName) }
  var bio by remember { mutableStateOf(initialBio) }
  val initialSanitizedPhoto = remember(initialPhotoUrl) {
    PresetProfileMedia.sanitizePresetPhotoUrl(
      candidate = initialPhotoUrl,
      fallback = initialPhotoUrl,
    ) ?: PresetProfileMedia.AVATAR_DEFAULT_KEY
  }
  val initialSanitizedCover = remember(initialCoverUrl) {
    PresetProfileMedia.sanitizePresetCoverUrl(
      candidate = initialCoverUrl,
      fallback = PresetProfileMedia.COVER_DEFAULT_KEY,
    )
  }
  var selectedPhotoUrl by remember { mutableStateOf(initialSanitizedPhoto) }
  var customPhotoUrlInput by remember {
    mutableStateOf(
      if (PresetProfileMedia.isValidCustomImageUrl(initialPhotoUrl)) initialPhotoUrl.orEmpty() else "",
    )
  }
  var selectedCoverUrl by remember { mutableStateOf(initialSanitizedCover) }
  var customCoverUrlInput by remember {
    mutableStateOf(
      if (PresetProfileMedia.isValidCustomImageUrl(initialCoverUrl)) initialCoverUrl.orEmpty() else "",
    )
  }
  var isSaving by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = ClipNestBackground,
    title = { Text("Edit Profile", style = MaterialTheme.typography.titleLarge, color = ClipNestText) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = stringResource(R.string.edit_profile_choose_avatar),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = ClipNestText,
        )

        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          contentPadding = PaddingValues(horizontal = 2.dp),
          modifier = Modifier.fillMaxWidth().testTag("edit_profile_avatar_picker"),
        ) {
          items(PresetProfileMedia.presetAvatars, key = { it.key }) { option ->
            val isSelected = selectedPhotoUrl == option.key
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
              modifier =
                Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(enabled = !isPhotoLocked) {
                    selectedPhotoUrl = option.key
                    customPhotoUrlInput = ""
                  }
                  .padding(4.dp)
                  .testTag("preset_avatar_${option.key}"),
            ) {
              Box(contentAlignment = Alignment.BottomEnd) {
                Image(
                  painter = painterResource(id = option.drawableRes),
                  contentDescription = option.label,
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier
                      .size(58.dp)
                      .clip(CircleShape)
                      .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) ClipNestPrimary else ClipNestDivider,
                        shape = CircleShape,
                      ),
                )
                if (isSelected) {
                  Surface(
                    shape = CircleShape,
                    color = ClipNestPrimary,
                    modifier = Modifier.size(20.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }
              Text(
                text = option.label,
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                  ),
                color = if (isSelected) ClipNestPrimary else ClipNestMuted,
                maxLines = 1,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AsyncImage(
            model = PresetProfileMedia.resolveAvatarModel(customPhotoUrlInput.trim().ifBlank { selectedPhotoUrl }),
            placeholder = painterResource(R.drawable.img_default_avatar),
            error = painterResource(R.drawable.img_default_avatar),
            contentDescription = "Profile photo preview",
            contentScale = ContentScale.Crop,
            modifier =
              Modifier
                .size(46.dp)
                .clip(CircleShape)
                .border(1.5.dp, ClipNestPrimary, CircleShape),
          )
          OutlinedTextField(
            value = customPhotoUrlInput,
            onValueChange = { raw ->
              customPhotoUrlInput = raw.trim().take(500)
              if (PresetProfileMedia.isValidCustomImageUrl(customPhotoUrlInput)) {
                selectedPhotoUrl = customPhotoUrlInput
                errorText = null
              }
            },
            enabled = !isPhotoLocked,
            label = { Text("Profile Photo URL (https://)") },
            placeholder = { Text("https://i.ibb.co/.../photo.webp") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).testTag("edit_profile_photo_url_input"),
          )
        }
        Text(
          text =
            if (isPhotoLocked) {
              "🔒 ${mediaLockStore.formatRemainingLock(photoLockedUntilMs, nowCheckMs)}"
            } else {
              "Paste a direct https:// image link. Once saved, you can change it again after 1 month (30 days)."
            },
          style = MaterialTheme.typography.labelSmall,
          color = if (isPhotoLocked) ClipNestBadge else ClipNestMuted,
        )

        Text(
          text = stringResource(R.string.edit_profile_choose_cover),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = ClipNestText,
        )

        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(horizontal = 2.dp),
          modifier = Modifier.fillMaxWidth().testTag("edit_profile_cover_picker"),
        ) {
          items(PresetProfileMedia.presetCovers, key = { it.key }) { option ->
            val isSelected = selectedCoverUrl == option.key
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
              modifier =
                Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(enabled = !isCoverLocked) {
                    selectedCoverUrl = option.key
                    customCoverUrlInput = ""
                  }
                  .padding(2.dp)
                  .testTag("preset_cover_${option.key}"),
            ) {
              Box(
                modifier =
                  Modifier
                    .width(132.dp)
                    .height(74.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                      width = if (isSelected) 3.dp else 1.dp,
                      color = if (isSelected) ClipNestPrimary else ClipNestDivider,
                      shape = RoundedCornerShape(10.dp),
                    ),
              ) {
                Image(
                  painter = painterResource(id = option.drawableRes),
                  contentDescription = option.label,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
                if (isSelected) {
                  Surface(
                    shape = CircleShape,
                    color = ClipNestPrimary,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }
              Text(
                text = option.label,
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                  ),
                color = if (isSelected) ClipNestPrimary else ClipNestMuted,
                maxLines = 1,
              )
            }
          }
        }

        AsyncImage(
          model = PresetProfileMedia.resolveCoverModel(customCoverUrlInput.trim().ifBlank { selectedCoverUrl }),
          placeholder = painterResource(R.drawable.img_profile_cover),
          error = painterResource(R.drawable.img_profile_cover),
          contentDescription = "Cover photo preview",
          contentScale = ContentScale.Crop,
          modifier =
            Modifier
              .fillMaxWidth()
              .height(78.dp)
              .clip(RoundedCornerShape(12.dp))
              .border(1.dp, ClipNestDivider, RoundedCornerShape(12.dp)),
        )
        OutlinedTextField(
          value = customCoverUrlInput,
          onValueChange = { raw ->
            customCoverUrlInput = raw.trim().take(500)
            if (PresetProfileMedia.isValidCustomImageUrl(customCoverUrlInput)) {
              selectedCoverUrl = customCoverUrlInput
              errorText = null
            }
          },
          enabled = !isCoverLocked,
          label = { Text("Cover Photo URL (https://)") },
          placeholder = { Text("https://i.ibb.co/.../cover.webp") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("edit_profile_cover_url_input"),
        )
        Text(
          text =
            if (isCoverLocked) {
              "🔒 ${mediaLockStore.formatRemainingLock(coverLockedUntilMs, nowCheckMs)}"
            } else {
              "Paste a direct https:// image link. Once saved, you can change it again after 1 month (30 days)."
            },
          style = MaterialTheme.typography.labelSmall,
          color = if (isCoverLocked) ClipNestBadge else ClipNestMuted,
        )

        OutlinedTextField(
          value = name,
          onValueChange = { if (it.length <= 60) name = it },
          label = { Text("Channel / Display Name") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("edit_profile_name_input"),
        )
        OutlinedTextField(
          value = bio,
          onValueChange = { if (it.length <= 240) bio = it },
          label = { Text("Bio") },
          minLines = 2,
          maxLines = 4,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("edit_profile_bio_input"),
        )

        ProfileOnboardingFormSection(
          draft = onboardingDraft,
          isLocked = isOnboardingLocked,
          termsText = termsText,
          promoCodeBonusCoins = promoCodeBonusCoins,
          onDraftChange = {
            onboardingDraft = it
            errorText = null
          },
        )

        if (!errorText.isNullOrBlank()) {
          Text(text = errorText!!, style = MaterialTheme.typography.bodyMedium, color = ClipNestBadge)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.trim().isEmpty()) {
            errorText = "Name cannot be empty."
            return@Button
          }
          if (!isOnboardingLocked) {
            when {
              onboardingDraft.heardFrom.isBlank() -> {
                errorText = "Step 1: Please select where you heard about ClipNest."
                return@Button
              }
              onboardingDraft.workRole == null -> {
                errorText = "Step 3: Please choose Creator, Promoter, or Both."
                return@Button
              }
              onboardingDraft.categories.isEmpty() -> {
                errorText = "Step 4: Please select at least one YouTube video category."
                return@Button
              }
              !onboardingDraft.shareOwnVideos && !onboardingDraft.sharePublicVideos -> {
                errorText = "Step 5: Please tick at least one video sharing preference."
                return@Button
              }
              onboardingDraft.termsChoice != "YES" && onboardingDraft.termsChoice != "NO" -> {
                errorText = "Step 6: Please select Yes or No for the Terms & Conditions."
                return@Button
              }
              onboardingDraft.termsChoice == "YES" && !onboardingDraft.finalAgreed -> {
                errorText = "Please tick 'Do you agree to all ClipNest terms?' before saving."
                return@Button
              }
            }
          }
          val trimmedPhotoInput = customPhotoUrlInput.trim()
          val trimmedCoverInput = customCoverUrlInput.trim()
          if (!isPhotoLocked && trimmedPhotoInput.isNotEmpty() && !PresetProfileMedia.isValidCustomImageUrl(trimmedPhotoInput)) {
            errorText = "Enter a valid direct https:// Profile Photo URL."
            return@Button
          }
          if (!isCoverLocked && trimmedCoverInput.isNotEmpty() && !PresetProfileMedia.isValidCustomImageUrl(trimmedCoverInput)) {
            errorText = "Enter a valid direct https:// Cover Photo URL."
            return@Button
          }
          val finalPhotoUrl =
            when {
              isPhotoLocked -> initialSanitizedPhoto
              trimmedPhotoInput.isNotEmpty() -> trimmedPhotoInput
              else -> selectedPhotoUrl
            }
          val finalCoverUrl =
            when {
              isCoverLocked -> initialSanitizedCover
              trimmedCoverInput.isNotEmpty() -> trimmedCoverInput
              else -> selectedCoverUrl
            }
          val photoChanged = !isPhotoLocked && finalPhotoUrl != initialSanitizedPhoto
          val coverChanged = !isCoverLocked && finalCoverUrl != initialSanitizedCover

          isSaving = true
          onSave(
            name,
            bio,
            finalPhotoUrl,
            finalCoverUrl,
            {
              val savedAtMs = System.currentTimeMillis()
              if (photoChanged) mediaLockStore.markPhotoChanged(userId, savedAtMs)
              if (coverChanged) mediaLockStore.markCoverChanged(userId, savedAtMs)
              if (!isOnboardingLocked) {
                val savedLocked =
                  onboardingStore.saveLocked(
                    userId = userId,
                    draft = onboardingDraft,
                    promoSeed = userId.ifBlank { name },
                  )
                onOnboardingSaved(savedLocked)
              }
              isSaving = false
              onDismiss()
            },
            { err ->
              isSaving = false
              errorText = err
            },
          )
        },
        enabled = !isSaving,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
        modifier = Modifier.testTag("edit_profile_save_button"),
      ) {
        Text(
          text = if (isOnboardingLocked) "Save Name & Bio" else "Save",
          color = Color.White,
          fontWeight = FontWeight.Bold,
        )
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        colors = ButtonDefaults.textButtonColors(contentColor = ClipNestMuted),
      ) {
        Text("Cancel")
      }
    },
  )
}
