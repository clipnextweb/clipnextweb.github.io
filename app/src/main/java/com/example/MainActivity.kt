package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.AppSettings
import com.example.data.AppSettingsStore
import com.example.ui.components.AdMobSdkController
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClipNestAppShell
import com.example.ui.screens.PremiumSplashScreen
import com.example.ui.screens.attemptAutoSignIn
import com.example.ui.theme.ClipNestTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls
    configureAppCheck(this, intent)

    lifecycleScope.launch(Dispatchers.IO) {
      AdMobSdkController.startInitialization(applicationContext)
    }
    enableEdgeToEdge()
    setContent {
      val context = LocalContext.current
      val settingsStore = remember(context) { AppSettingsStore(context) }
      val appSettings by settingsStore.settings.collectAsStateWithLifecycle()

      ClipNestTheme(darkTheme = appSettings.isDarkMode) {
        ClipNestRoot(
          appSettings = appSettings,
          settingsStore = settingsStore,
        )
      }
    }
  }
}

private enum class RootAuthRoute {
  SPLASH,
  AUTH,
  HOME,
}

@Composable
fun ClipNestRoot(
  appSettings: AppSettings,
  settingsStore: AppSettingsStore,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val auth = remember { Firebase.auth }
  val securityGuard = remember(context) { com.example.data.AuthSecurityGuard(context) }

  var firebaseUser by remember { mutableStateOf(auth.currentUser) }
  var isSplashComplete by remember { mutableStateOf(false) }
  var isAutoSignInSettled by remember { mutableStateOf(false) }
  var isDeviceLockVerified by remember { mutableStateOf(false) }
  var authErrorMessage by remember { mutableStateOf<String?>(null) }

  DisposableEffect(auth) {
    val listener =
      FirebaseAuth.AuthStateListener { firebaseAuth ->
        val updated = firebaseAuth.currentUser
        firebaseUser = updated
        if (updated == null) {
          isDeviceLockVerified = false
        }
      }
    auth.addAuthStateListener(listener)
    onDispose { auth.removeAuthStateListener(listener) }
  }

  LaunchedEffect(Unit) {
    delay(1300L)
    val current = auth.currentUser
    if (current == null) {
      attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {
          authErrorMessage = null
          firebaseUser = auth.currentUser
          isDeviceLockVerified = true
          isAutoSignInSettled = true
        },
        onUnauthenticated = { deniedMsg ->
          authErrorMessage = deniedMsg
          firebaseUser = null
          isDeviceLockVerified = false
          isAutoSignInSettled = true
        },
        scope = scope,
      )
    } else {
      when (val lockResult = securityGuard.verifyOrBindDeviceAccount(current)) {
        com.example.data.DeviceLockResult.Allowed -> {
          authErrorMessage = null
          firebaseUser = current
          isDeviceLockVerified = true
          isAutoSignInSettled = true
        }
        is com.example.data.DeviceLockResult.Denied -> {
          com.example.ui.screens.signOutUser(credentialManager, scope) {
            authErrorMessage = lockResult.userMessage
            firebaseUser = null
            isDeviceLockVerified = false
            isAutoSignInSettled = true
          }
        }
      }
    }
    isSplashComplete = true
  }

  val route =
    when {
      !isSplashComplete || !isAutoSignInSettled -> RootAuthRoute.SPLASH
      firebaseUser == null || !isDeviceLockVerified -> RootAuthRoute.AUTH
      else -> RootAuthRoute.HOME
    }

  Crossfade(
    targetState = route,
    animationSpec = tween(durationMillis = 360),
    label = "root_transition",
  ) { currentRoute ->
    when (currentRoute) {
      RootAuthRoute.SPLASH -> PremiumSplashScreen()
      RootAuthRoute.AUTH ->
        AuthScreen(
          initialErrorMessage = authErrorMessage,
          onAuthSuccess = {
            authErrorMessage = null
            firebaseUser = auth.currentUser
            isDeviceLockVerified = true
          },
        )
      RootAuthRoute.HOME -> {
        val activeUser = firebaseUser
        if (activeUser != null && isDeviceLockVerified) {
          key(activeUser.uid) {
            ClipNestAppShell(
              currentUserId = activeUser.uid,
              initialDisplayName =
                activeUser.displayName?.takeIf { it.isNotBlank() } ?: "ClipNest Creator",
              initialPhotoUrl = activeUser.photoUrl?.toString(),
              isLoginEnabled = true,
              appSettings = appSettings,
              settingsStore = settingsStore,
            )
          }
        } else {
          AuthScreen(
            initialErrorMessage = authErrorMessage,
            onAuthSuccess = {
              authErrorMessage = null
              firebaseUser = auth.currentUser
              isDeviceLockVerified = true
            },
          )
        }
      }
    }
  }
}
