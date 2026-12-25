package com.example.admin.ui

import android.app.Activity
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.admin.R
import com.example.admin.data.AdminAuthState
import com.example.admin.data.AdminMetaTagValidator
import com.example.admin.data.AdminMetaValidationResult
import kotlinx.coroutines.launch

private val MetaVerifyPrimary = Color(0xFF1877F2)
private val MetaVerifySuccess = Color(0xFF15803D)
private val MetaVerifySuccessBgLight = Color(0xFFE8F8EE)
private val MetaVerifySuccessBgDark = Color(0xFF123222)
private val MetaVerifyDanger = Color(0xFFB91C1C)
private val MetaVerifyDangerBgLight = Color(0xFFFEE2E2)
private val MetaVerifyDangerBgDark = Color(0xFF3A161A)

@Composable
fun MetaVerifyCard(
  savedTags: List<String>,
  authState: AdminAuthState,
  allowedAdminEmail: String,
  publicHostingUrl: String,
  isSyncing: Boolean,
  firestoreStatusMessage: String?,
  isDarkMode: Boolean,
  onSignInAdmin: suspend (Activity, CredentialManager) -> Result<String>,
  onSignOutAdmin: suspend (CredentialManager) -> Unit,
  onSaveTags: suspend (List<String>) -> Result<List<String>>,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardColor = if (isDarkMode) Color(0xFF181C24) else Color(0xFFF0F2F5)
  val innerSurface = if (isDarkMode) Color(0xFF0E1117) else Color(0xFFFFFFFF)
  val textColor = if (isDarkMode) Color(0xFFF0F2F5) else Color(0xFF050505)
  val mutedColor = if (isDarkMode) Color(0xFF9EA6B2) else Color(0xFF65676B)
  val dividerColor = if (isDarkMode) Color(0xFF2B313C) else Color(0xFFCED0D4)
  val primaryTint = if (isDarkMode) Color(0xFF1B2E4B) else Color(0xFFE7F3FF)
  val successBg = if (isDarkMode) MetaVerifySuccessBgDark else MetaVerifySuccessBgLight
  val dangerBg = if (isDarkMode) MetaVerifyDangerBgDark else MetaVerifyDangerBgLight

  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val scope = rememberCoroutineScope()

  var isCardExpanded by remember { mutableStateOf(false) }
  var draftInput by remember { mutableStateOf("") }
  var editingIndex by remember { mutableStateOf<Int?>(null) }
  var validationError by remember { mutableStateOf<String?>(null) }
  var isSigningIn by remember { mutableStateOf(false) }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardColor,
    border = BorderStroke(1.dp, dividerColor),
    modifier = modifier.fillMaxWidth().testTag("admin_meta_verify_card"),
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
            .testTag("admin_meta_verify_card_header"),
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
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = MetaVerifyPrimary,
                modifier = Modifier.size(21.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.meta_verify_card_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            Text(
              text =
                if (savedTags.isEmpty()) "Universal Site Meta Verification • 0 tags"
                else "${savedTags.size} Site Meta Tag(s) Active",
              style = MaterialTheme.typography.labelSmall,
              color = if (savedTags.isEmpty()) mutedColor else MetaVerifySuccess,
            )
          }
        }

        Icon(
          imageVector = if (isCardExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = "Expand Meta Verify",
          tint = MetaVerifyPrimary,
        )
      }

      AnimatedVisibility(visible = isCardExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          HorizontalDivider(color = dividerColor)

          Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
              text = stringResource(R.string.meta_verify_section_title),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
              color = textColor,
            )
            Text(
              text =
                "Paste <meta name=\"...\" content=\"...\"> or <meta http-equiv=\"...\" content=\"...\"> from any ad network (Monetag, Adsterra, A-Ads, etc.). Tags auto-inject into <head> on your Spark domain without erasing existing ones.",
              style = MaterialTheme.typography.bodySmall,
              color = mutedColor,
            )
          }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = innerSurface,
            border = BorderStroke(1.dp, dividerColor),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Public Verification Domain (Spark Free)",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = mutedColor,
                )
                Text(
                  text = publicHostingUrl,
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MetaVerifyPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(
                onClick = {
                  clipboardManager.setText(AnnotatedString(publicHostingUrl))
                  onShowMessage("Public site URL copied")
                },
                modifier = Modifier.size(48.dp).testTag("admin_meta_verify_copy_domain"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ContentCopy,
                  contentDescription = "Copy public domain URL",
                  tint = MetaVerifyPrimary,
                )
              }
            }
          }

          val isVerifiedAdmin =
            authState is AdminAuthState.VerifiedAdmin && authState.emailVerified
          Surface(
            shape = RoundedCornerShape(12.dp),
            color =
              when (authState) {
                is AdminAuthState.VerifiedAdmin ->
                  if (authState.emailVerified) successBg else dangerBg
                is AdminAuthState.UnauthorizedEmail -> dangerBg
                AdminAuthState.SignedOut -> innerSurface
              },
            border =
              BorderStroke(
                1.dp,
                when {
                  isVerifiedAdmin -> MetaVerifySuccess.copy(alpha = 0.4f)
                  authState is AdminAuthState.UnauthorizedEmail -> MetaVerifyDanger.copy(alpha = 0.4f)
                  else -> dividerColor
                },
              ),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text =
                  when (authState) {
                    AdminAuthState.SignedOut ->
                      "Admin Verification Required ($allowedAdminEmail)"
                    is AdminAuthState.UnauthorizedEmail ->
                      "Blocked: ${authState.email} is not $allowedAdminEmail"
                    is AdminAuthState.VerifiedAdmin ->
                      if (authState.emailVerified) "Verified Admin: ${authState.email}"
                      else "Email not verified for ${authState.email}"
                  },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color =
                  when {
                    isVerifiedAdmin -> MetaVerifySuccess
                    authState is AdminAuthState.UnauthorizedEmail -> MetaVerifyDanger
                    else -> textColor
                  },
              )

              if (isVerifiedAdmin) {
                OutlinedButton(
                  onClick = {
                    scope.launch {
                      onSignOutAdmin(credentialManager)
                      onShowMessage("Admin signed out")
                    }
                  },
                  shape = RoundedCornerShape(10.dp),
                  border = BorderStroke(1.dp, dividerColor),
                  modifier = Modifier.height(48.dp).testTag("admin_meta_verify_signout_btn"),
                ) {
                  Text("Sign Out Admin", color = mutedColor, fontWeight = FontWeight.SemiBold)
                }
              } else {
                Button(
                  onClick = {
                    val activity = context as? Activity
                    if (activity == null) {
                      onShowMessage("Unable to open Google Sign-In")
                      return@Button
                    }
                    isSigningIn = true
                    scope.launch {
                      val result = onSignInAdmin(activity, credentialManager)
                      isSigningIn = false
                      result
                        .onSuccess { email -> onShowMessage("Verified as $email") }
                        .onFailure { err ->
                          if (err !is GetCredentialCancellationException) {
                            onShowMessage(err.localizedMessage ?: "Admin sign-in failed")
                          }
                        }
                    }
                  },
                  enabled = !isSigningIn,
                  shape = RoundedCornerShape(10.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = MetaVerifyPrimary),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_meta_verify_signin_btn"),
                ) {
                  if (isSigningIn) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(18.dp),
                      color = Color.White,
                      strokeWidth = 2.dp,
                    )
                  } else {
                    Text(
                      text = "Sign in with Admin Gmail",
                      color = Color.White,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
          }

          if (!firestoreStatusMessage.isNullOrBlank()) {
            Text(
              text = firestoreStatusMessage,
              style = MaterialTheme.typography.labelSmall,
              color = MetaVerifyDanger,
            )
          }

          val fieldColors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = innerSurface,
              unfocusedContainerColor = innerSurface,
              focusedBorderColor = MetaVerifyPrimary,
              unfocusedBorderColor = dividerColor,
              errorBorderColor = MetaVerifyDanger,
            )

          OutlinedTextField(
            value = draftInput,
            onValueChange = { next ->
              if (next.length <= 512) {
                draftInput = next
                if (validationError != null) validationError = null
              }
            },
            label = {
              Text(
                if (editingIndex != null) "Editing Meta Tag #${editingIndex!! + 1}"
                else stringResource(R.string.meta_verify_input_label)
              )
            },
            placeholder = {
              Text("<meta name=\"monetag\" content=\"...\">")
            },
            isError = validationError != null,
            supportingText =
              validationError?.let { err ->
                { Text(text = err, color = MetaVerifyDanger) }
              },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("admin_meta_verify_input"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (editingIndex != null) {
              OutlinedButton(
                onClick = {
                  editingIndex = null
                  draftInput = ""
                  validationError = null
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, dividerColor),
                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_meta_verify_cancel_edit_btn"),
              ) {
                Text("Cancel Edit", color = mutedColor, fontWeight = FontWeight.SemiBold)
              }
            }

            Button(
              onClick = {
                when (val check = AdminMetaTagValidator.validate(draftInput)) {
                  is AdminMetaValidationResult.Invalid -> {
                    validationError = check.errorMessage
                  }
                  is AdminMetaValidationResult.Valid -> {
                    val editIdx = editingIndex
                    val existingKeys =
                      savedTags.mapIndexedNotNull { idx, raw ->
                        if (editIdx != null && idx == editIdx) null
                        else (AdminMetaTagValidator.validate(raw) as? AdminMetaValidationResult.Valid)?.dedupeKey
                      }
                    if (check.dedupeKey in existingKeys) {
                      validationError = "This meta tag is already saved."
                      return@Button
                    }
                    val nextList =
                      if (editIdx != null && editIdx in savedTags.indices) {
                        savedTags.toMutableList().apply { set(editIdx, check.sanitizedTag) }
                      } else {
                        savedTags + check.sanitizedTag
                      }
                    if (nextList.size > AdminMetaTagValidator.MAX_META_TAGS) {
                      validationError = "Maximum ${AdminMetaTagValidator.MAX_META_TAGS} tags allowed."
                      return@Button
                    }
                    scope.launch {
                      val saveRes = onSaveTags(nextList)
                      saveRes
                        .onSuccess {
                          val wasEdit = editIdx != null
                          editingIndex = null
                          draftInput = ""
                          validationError = null
                          onShowMessage(
                            if (wasEdit) "Meta tag updated & published to Firestore"
                            else "Meta tag added & published to Firestore"
                          )
                        }
                        .onFailure { err ->
                          validationError = err.localizedMessage ?: "Failed saving to Firestore"
                        }
                    }
                  }
                }
              },
              enabled = !isSyncing,
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = MetaVerifyPrimary),
              modifier = Modifier.weight(1.4f).height(48.dp).testTag("admin_meta_verify_save_btn"),
            ) {
              if (isSyncing) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  color = Color.White,
                  strokeWidth = 2.dp,
                )
              } else {
                Icon(
                  imageVector = Icons.Rounded.Add,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (editingIndex != null) "Update & Save" else "Add & Save",
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }

          if (savedTags.isEmpty()) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = innerSurface,
              border = BorderStroke(1.dp, dividerColor),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "No universal <meta> tags saved yet. Add tags from any ad network above without replacing previous ones.",
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
                modifier = Modifier.padding(12.dp),
              )
            }
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Active Universal Meta Tags (${savedTags.size}/${AdminMetaTagValidator.MAX_META_TAGS})",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = textColor,
              )

              savedTags.forEachIndexed { index, tag ->
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = innerSurface,
                  border = BorderStroke(1.dp, dividerColor),
                  modifier = Modifier.fillMaxWidth().testTag("admin_meta_verify_item_$index"),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Column(
                      modifier = Modifier.weight(1f),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Surface(shape = RoundedCornerShape(6.dp), color = primaryTint) {
                          Text(
                            text = AdminMetaTagValidator.detectBadgeLabel(tag),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MetaVerifyPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                          )
                        }
                        Text(
                          text = "#${index + 1}",
                          style = MaterialTheme.typography.labelSmall,
                          color = mutedColor,
                        )
                      }
                      Text(
                        text = tag,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = textColor,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                      IconButton(
                        onClick = {
                          editingIndex = index
                          draftInput = tag
                          validationError = null
                        },
                        modifier = Modifier.size(48.dp).testTag("admin_meta_verify_edit_$index"),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.Edit,
                          contentDescription = "Edit meta tag",
                          tint = MetaVerifyPrimary,
                        )
                      }
                      IconButton(
                        onClick = {
                          val nextList = savedTags.toMutableList().apply { removeAt(index) }
                          if (editingIndex == index) {
                            editingIndex = null
                            draftInput = ""
                            validationError = null
                          }
                          scope.launch {
                            val res = onSaveTags(nextList)
                            res
                              .onSuccess { onShowMessage("Meta tag removed from Firestore") }
                              .onFailure { err ->
                                onShowMessage(err.localizedMessage ?: "Delete failed")
                              }
                          }
                        },
                        modifier = Modifier.size(48.dp).testTag("admin_meta_verify_delete_$index"),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.DeleteOutline,
                          contentDescription = "Delete meta tag",
                          tint = MetaVerifyDanger,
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
    }
  }
}
