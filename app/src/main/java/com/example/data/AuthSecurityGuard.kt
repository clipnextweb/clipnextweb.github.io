package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.example.R
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await

sealed interface LoginCheckResult {
  data object Allowed : LoginCheckResult

  data class Blocked(
    val userMessage: String,
    val remainingSeconds: Long,
  ) : LoginCheckResult
}

sealed interface DeviceLockResult {
  data object Allowed : DeviceLockResult

  data class Denied(
    val userMessage: String,
  ) : DeviceLockResult
}

fun findActivity(context: Context): Activity? {
  var current: Context? = context
  while (current is ContextWrapper) {
    if (current is Activity) return current
    current = current.baseContext
  }
  return null
}

/**
 * Enforces:
 * 1) Login cooldown & escalating lockout to prevent rapid repeated sign-in abuse.
 * 2) Hourly login cap per device.
 * 3) One-device -> one-account binding backed locally and server-side in Firestore /device_locks/{deviceHash}.
 */
class AuthSecurityGuard(context: Context) {
  private val appContext = context.applicationContext
  private val prefs =
    appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val antiFarmGuard = AntiFarmGuard(appContext)

  private fun firestore(): FirebaseFirestore {
    val dbId = appContext.getString(R.string.firestore_database_id)
    return FirebaseFirestore.getInstance(dbId)
  }

  private fun isVerifiedAdminUser(user: FirebaseUser): Boolean {
    return user.email.equals(VERIFIED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
  }

  fun checkLoginAllowed(nowMs: Long = System.currentTimeMillis()): LoginCheckResult {
    val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL_MS, 0L)
    if (nowMs < lockoutUntil) {
      val rem = ((lockoutUntil - nowMs + 999L) / 1000L).coerceAtLeast(1L)
      return LoginCheckResult.Blocked(
        userMessage = "Too many login attempts. Please wait ${rem}s before trying again.",
        remainingSeconds = rem,
      )
    }

    val lastAttempt = prefs.getLong(KEY_LAST_ATTEMPT_MS, 0L)
    if (lastAttempt > 0L && nowMs - lastAttempt < SIGN_IN_ATTEMPT_COOLDOWN_MS) {
      val rem =
        ((SIGN_IN_ATTEMPT_COOLDOWN_MS - (nowMs - lastAttempt) + 999L) / 1000L).coerceAtLeast(1L)
      return LoginCheckResult.Blocked(
        userMessage = "Please wait ${rem}s before signing in again.",
        remainingSeconds = rem,
      )
    }

    val windowStart = prefs.getLong(KEY_HOURLY_WINDOW_START_MS, 0L)
    val hourlyCount =
      if (windowStart == 0L || nowMs - windowStart >= HOURLY_WINDOW_MS) {
        0
      } else {
        prefs.getInt(KEY_HOURLY_SIGN_IN_COUNT, 0)
      }
    if (hourlyCount >= MAX_SIGN_INS_PER_HOUR) {
      val rem =
        ((HOURLY_WINDOW_MS - (nowMs - windowStart) + 999L) / 1000L).coerceAtLeast(1L)
      val mins = ((rem + 59L) / 60L).coerceAtLeast(1L)
      return LoginCheckResult.Blocked(
        userMessage = "Hourly login limit reached. Please try again in ${mins}m.",
        remainingSeconds = rem,
      )
    }

    return LoginCheckResult.Allowed
  }

  fun getRemainingCooldownSeconds(nowMs: Long = System.currentTimeMillis()): Long {
    return when (val result = checkLoginAllowed(nowMs)) {
      LoginCheckResult.Allowed -> 0L
      is LoginCheckResult.Blocked -> result.remainingSeconds
    }
  }

  fun recordSignInAttempt(nowMs: Long = System.currentTimeMillis()) {
    prefs.edit().putLong(KEY_LAST_ATTEMPT_MS, nowMs).commit()
  }

  fun recordFailedAttempt(nowMs: Long = System.currentTimeMillis()) {
    val failed = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
    val lockoutMs =
      when {
        failed >= 7 -> 10L * 60L * 1000L
        failed >= 5 -> 2L * 60L * 1000L
        failed >= 3 -> 30L * 1000L
        else -> 0L
      }
    val editor = prefs.edit().putInt(KEY_FAILED_ATTEMPTS, failed)
    if (lockoutMs > 0L) {
      editor.putLong(KEY_LOCKOUT_UNTIL_MS, nowMs + lockoutMs)
    }
    editor.commit()
  }

  fun recordSignInSuccess(uid: String, nowMs: Long = System.currentTimeMillis()) {
    val windowStart = prefs.getLong(KEY_HOURLY_WINDOW_START_MS, 0L)
    val isNewWindow = windowStart == 0L || nowMs - windowStart >= HOURLY_WINDOW_MS
    val newCount = if (isNewWindow) 1 else prefs.getInt(KEY_HOURLY_SIGN_IN_COUNT, 0) + 1
    val editor =
      prefs
        .edit()
        .putInt(KEY_FAILED_ATTEMPTS, 0)
        .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
        .putLong(KEY_HOURLY_WINDOW_START_MS, if (isNewWindow) nowMs else windowStart)
        .putInt(KEY_HOURLY_SIGN_IN_COUNT, newCount)
    val existingBound = prefs.getString(KEY_BOUND_UID, null).orEmpty()
    if (existingBound.isBlank()) {
      editor.putString(KEY_BOUND_UID, uid)
    }
    editor.commit()
  }

  /**
   * Verifies that this hardware device is not already bound to another ClipNest account.
   * Uses Firestore /device_locks/{deviceHash} with zero-trust ownership rules.
   */
  suspend fun verifyOrBindDeviceAccount(
    user: FirebaseUser,
    nowMs: Long = System.currentTimeMillis(),
  ): DeviceLockResult {
    val isAdmin = isVerifiedAdminUser(user)
    val localBoundUid = prefs.getString(KEY_BOUND_UID, null).orEmpty()
    if (!isAdmin && localBoundUid.isNotBlank() && localBoundUid != user.uid) {
      return DeviceLockResult.Denied(DUPLICATE_DEVICE_ACCOUNT_MESSAGE)
    }

    val deviceHash = antiFarmGuard.stableDeviceIdHash()
    val lockRef = firestore().collection(DEVICE_LOCKS_COLLECTION).document(deviceHash)

    return try {
      val snapshot = lockRef.get().await()
      if (snapshot.exists()) {
        val existingOwner = snapshot.getString("ownerId").orEmpty()
        if (existingOwner == user.uid) {
          prefs
            .edit()
            .putString(KEY_BOUND_UID, user.uid)
            .putString(KEY_BOUND_DEVICE_HASH, deviceHash)
            .commit()

          val lastTouch = prefs.getLong(KEY_LAST_LOCK_TOUCH_MS, 0L)
          if (nowMs - lastTouch >= LOCK_TOUCH_INTERVAL_MS) {
            runCatching {
              lockRef.update("updatedAt", FieldValue.serverTimestamp()).await()
              prefs.edit().putLong(KEY_LAST_LOCK_TOUCH_MS, nowMs).apply()
            }.onFailure { err ->
              Log.w(TAG, "Skipped non-critical device lock heartbeat: ${err.message}")
            }
          }
          DeviceLockResult.Allowed
        } else if (isAdmin) {
          // Verified admin may sign in to manage the app without overwriting the lock owner.
          DeviceLockResult.Allowed
        } else {
          prefs
            .edit()
            .putString(KEY_BOUND_UID, existingOwner)
            .putString(KEY_BOUND_DEVICE_HASH, deviceHash)
            .commit()
          DeviceLockResult.Denied(DUPLICATE_DEVICE_ACCOUNT_MESSAGE)
        }
      } else {
        val payload =
          mapOf(
            "deviceHash" to deviceHash,
            "ownerId" to user.uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        lockRef.set(payload).await()
        prefs
          .edit()
          .putString(KEY_BOUND_UID, user.uid)
          .putString(KEY_BOUND_DEVICE_HASH, deviceHash)
          .putLong(KEY_LAST_LOCK_TOUCH_MS, nowMs)
          .commit()
        DeviceLockResult.Allowed
      }
    } catch (e: FirebaseFirestoreException) {
      Log.e(TAG, "Device lock check failed (${e.code}): ${e.message}", e)
      when (e.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED,
        FirebaseFirestoreException.Code.ALREADY_EXISTS ->
          DeviceLockResult.Denied(
            "Security check blocked this sign-in. This device may already be linked to another account."
          )
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> {
          if (localBoundUid == user.uid || isAdmin) {
            // Allow already-bound returning users offline without letting new accounts bypass the lock.
            DeviceLockResult.Allowed
          } else {
            DeviceLockResult.Denied(
              "Internet connection required to verify this device. Please try again."
            )
          }
        }
        else ->
          if (localBoundUid == user.uid || isAdmin) {
            DeviceLockResult.Allowed
          } else {
            DeviceLockResult.Denied("Could not verify device security. Please try again.")
          }
      }
    } catch (e: Exception) {
      Log.e(TAG, "Unexpected error verifying device lock: ${e.message}", e)
      if (localBoundUid == user.uid || isAdmin) {
        DeviceLockResult.Allowed
      } else {
        DeviceLockResult.Denied("Could not verify device security. Please try again.")
      }
    }
  }

  companion object {
    private const val TAG = "AuthSecurityGuard"
    private const val PREFS_NAME = "clipnest_auth_security"
    private const val DEVICE_LOCKS_COLLECTION = "device_locks"
    private const val VERIFIED_ADMIN_EMAIL = "shahadathosssain111@gmail.com"

    private const val KEY_LAST_ATTEMPT_MS = "last_login_attempt_ms"
    private const val KEY_FAILED_ATTEMPTS = "failed_login_attempts"
    private const val KEY_LOCKOUT_UNTIL_MS = "login_lockout_until_ms"
    private const val KEY_HOURLY_WINDOW_START_MS = "hourly_login_window_start_ms"
    private const val KEY_HOURLY_SIGN_IN_COUNT = "hourly_login_count"
    private const val KEY_BOUND_UID = "bound_uid"
    private const val KEY_BOUND_DEVICE_HASH = "bound_device_hash"
    private const val KEY_LAST_LOCK_TOUCH_MS = "last_lock_touch_ms"

    const val SIGN_IN_ATTEMPT_COOLDOWN_MS = 10_000L
    const val HOURLY_WINDOW_MS = 60L * 60L * 1000L
    const val MAX_SIGN_INS_PER_HOUR = 5
    const val LOCK_TOUCH_INTERVAL_MS = 24L * 60L * 60L * 1000L

    const val DUPLICATE_DEVICE_ACCOUNT_MESSAGE =
      "This device is already linked to another ClipNest account. Multiple accounts on one device are not allowed."
  }
}
