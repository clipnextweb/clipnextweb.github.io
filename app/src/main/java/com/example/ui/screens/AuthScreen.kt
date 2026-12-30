package com.example.ui.screens

import android.content.Context
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.AuthSecurityGuard
import com.example.data.DeviceLockResult
import com.example.data.LoginCheckResult
import com.example.data.findActivity
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestBadge
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestPrimaryLight
import com.example.ui.theme.ClipNestSecondary
import com.example.ui.theme.ClipNestText
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun attemptAutoSignIn(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: () -> Unit,
  onUnauthenticated: (String?) -> Unit,
  scope: CoroutineScope,
) {
  val securityGuard = AuthSecurityGuard(context)
  val current = Firebase.auth.currentUser
  if (current != null) {
    scope.launch {
      when (val lockResult = securityGuard.verifyOrBindDeviceAccount(current)) {
        DeviceLockResult.Allowed -> onAuthSuccess()
        is DeviceLockResult.Denied -> {
          signOutUser(credentialManager, scope) {
            onUnauthenticated(lockResult.userMessage)
          }
        }
      }
    }
    return
  }

  if (securityGuard.checkLoginAllowed() is LoginCheckResult.Blocked) {
    onUnauthenticated(null)
    return
  }

  val clientId =
    try {
      context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
      onUnauthenticated(null)
      return
    }
  val googleIdOption =
    GetGoogleIdOption.Builder()
      .setFilterByAuthorizedAccounts(true)
      .setServerClientId(clientId)
      .setAutoSelectEnabled(true)
      .build()
  val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
  scope.launch {
    try {
      val cred = credentialManager.getCredential(context, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val authResult =
          Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        val user = authResult.user
        if (user == null) {
          onUnauthenticated(null)
          return@launch
        }
        when (val lockResult = securityGuard.verifyOrBindDeviceAccount(user)) {
          DeviceLockResult.Allowed -> {
            securityGuard.recordSignInSuccess(user.uid)
            onAuthSuccess()
          }
          is DeviceLockResult.Denied -> {
            securityGuard.recordFailedAttempt()
            signOutUser(credentialManager, scope) {
              onUnauthenticated(lockResult.userMessage)
            }
          }
        }
      } else {
        onUnauthenticated(null)
      }
    } catch (_: Exception) {
      onUnauthenticated(null)
    }
  }
}

fun onGoogleSignInClicked(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  scope: CoroutineScope,
  onAuthCancelled: () -> Unit = {},
) {
  val securityGuard = AuthSecurityGuard(context)
  when (val check = securityGuard.checkLoginAllowed()) {
    is LoginCheckResult.Blocked -> {
      onAuthError(check.userMessage)
      return
    }
    LoginCheckResult.Allowed -> Unit
  }

  val clientId =
    try {
      context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
      onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
      return
    }

  val activity = findActivity(context)
  if (activity == null) {
    onAuthError("Unable to launch sign-in from non-activity context.")
    return
  }

  securityGuard.recordSignInAttempt()
  val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
  val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
  scope.launch {
    try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val authResult =
          Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        val user = authResult.user
        if (user == null) {
          securityGuard.recordFailedAttempt()
          onAuthError("Sign in failed. Please try again.")
          return@launch
        }
        when (val lockResult = securityGuard.verifyOrBindDeviceAccount(user)) {
          DeviceLockResult.Allowed -> {
            securityGuard.recordSignInSuccess(user.uid)
            onAuthSuccess()
          }
          is DeviceLockResult.Denied -> {
            securityGuard.recordFailedAttempt()
            withContext(NonCancellable) {
              try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
              } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
              } finally {
                Firebase.auth.signOut()
              }
            }
            onAuthError(lockResult.userMessage)
          }
        }
      } else {
        securityGuard.recordFailedAttempt()
        onAuthError("Unexpected credential type returned.")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
      onAuthCancelled()
    } catch (e: Exception) {
      Log.e("Auth", "Google Sign-In failed", e)
      securityGuard.recordFailedAttempt()
      onAuthError(e.localizedMessage ?: "Sign in failed")
    }
  }
}

fun signOutUser(
  credentialManager: CredentialManager,
  scope: CoroutineScope,
  onSignOutComplete: () -> Unit = {},
) {
  scope.launch {
    withContext(NonCancellable) {
      try {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w("Auth", "Failed to clear credential state: ${e.message}")
      } finally {
        Firebase.auth.signOut()
        onSignOutComplete()
      }
    }
  }
}

@Composable
fun AuthScreen(
  onAuthSuccess: () -> Unit,
  initialErrorMessage: String? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val securityGuard = remember(context) { AuthSecurityGuard(context) }

  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember(initialErrorMessage) { mutableStateOf(initialErrorMessage) }
  var cooldownRemainingSec by remember {
    mutableLongStateOf(securityGuard.getRemainingCooldownSeconds())
  }

  LaunchedEffect(cooldownRemainingSec) {
    if (cooldownRemainingSec > 0L) {
      delay(1000L)
      cooldownRemainingSec = securityGuard.getRemainingCooldownSeconds()
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(ClipNestBackground)
        .statusBarsPadding()
        .navigationBarsPadding(),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 10.dp,
        color = ClipNestPrimary,
        modifier = Modifier.size(76.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.ic_clipnest_icon),
          contentDescription = stringResource(R.string.app_name),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }

      Spacer(modifier = Modifier.height(20.dp))

      Text(
        text = stringResource(R.string.auth_welcome_title),
        style = MaterialTheme.typography.headlineMedium,
        color = ClipNestText,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = stringResource(R.string.auth_welcome_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = ClipNestMuted,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(28.dp))

      Surface(
        shape = RoundedCornerShape(18.dp),
        color = ClipNestSecondary,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          AuthFeatureRow(
            icon = Icons.Rounded.PlayCircle,
            title = "YouTube & Shorts Feed",
            subtitle = "Share videos & watch Shorts in a smooth native feed.",
          )
          AuthFeatureRow(
            icon = Icons.Rounded.NotificationsActive,
            title = "Real-Time Activity",
            subtitle = "Instant notifications for likes, comments, mentions & shares.",
          )
          AuthFeatureRow(
            icon = Icons.Rounded.Shield,
            title = "Protected Single-Device Account",
            subtitle = "App Check security & one verified account per device.",
          )
        }
      }

      Spacer(modifier = Modifier.height(28.dp))

      val isCoolingDown = cooldownRemainingSec > 0L
      Button(
        onClick = {
          errorMessage = null
          isLoading = true
          onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
              isLoading = false
              cooldownRemainingSec = securityGuard.getRemainingCooldownSeconds()
              onAuthSuccess()
            },
            onAuthError = { msg ->
              isLoading = false
              cooldownRemainingSec = securityGuard.getRemainingCooldownSeconds()
              errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
              isLoading = false
              cooldownRemainingSec = securityGuard.getRemainingCooldownSeconds()
            },
          )
        },
        enabled = !isLoading && !isCoolingDown,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = ClipNestPrimary),
        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("google_sign_in_button"),
      ) {
        if (isLoading) {
          CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            color = Color.White,
            strokeWidth = 2.5.dp,
          )
        } else {
          Text(
            text =
              if (isCoolingDown) {
                "Wait ${cooldownRemainingSec}s"
              } else {
                stringResource(R.string.btn_sign_in_google)
              },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }
      }

      if (!errorMessage.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = errorMessage!!,
          style = MaterialTheme.typography.bodyMedium,
          color = ClipNestBadge,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun AuthFeatureRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier =
        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(ClipNestPrimaryLight),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = ClipNestPrimary,
        modifier = Modifier.size(22.dp),
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = ClipNestText,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = ClipNestMuted,
      )
    }
  }
}
