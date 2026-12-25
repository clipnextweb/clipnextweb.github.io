package com.example.ui.components

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

class AttentiveWatchStateMachine(
  private val requiredWatchMillis: Long,
) {
  var accumulatedWatchMs: Long = 0L
    private set

  var isUnlocked: Boolean = false
    private set

  var playerState: Int = -1
    private set

  private var expectedVideoPosSec: Double? = null
  private var lastPlayTickMs: Long? = null

  fun onPlayerState(state: Int, nowElapsedMs: Long) {
    if (isUnlocked) return
    if (playerState == 1 && state != 1) {
      advancePlayTick(nowElapsedMs)
    }
    playerState = state
    lastPlayTickMs = if (state == 1) nowElapsedMs else null
  }

  fun onTick(isActive: Boolean, isLifecycleResumed: Boolean, nowElapsedMs: Long) {
    if (isUnlocked) return
    if (!isActive || !isLifecycleResumed || playerState != 1) {
      lastPlayTickMs = null
      return
    }
    advancePlayTick(nowElapsedMs)
  }

  private fun advancePlayTick(nowElapsedMs: Long) {
    val prev = lastPlayTickMs
    lastPlayTickMs = nowElapsedMs
    if (prev == null) return
    val deltaMs = (nowElapsedMs - prev).coerceIn(0L, MAX_TICK_STEP_MS)
    if (deltaMs <= 0L) return
    accumulatedWatchMs += deltaMs
    expectedVideoPosSec = expectedVideoPosSec?.let { it + (deltaMs / 1000.0) }
    if (accumulatedWatchMs >= requiredWatchMillis) {
      accumulatedWatchMs = requiredWatchMillis
      isUnlocked = true
    }
  }

  fun onVideoTimeUpdate(reportedSec: Double, nowElapsedMs: Long): Boolean {
    if (isUnlocked || reportedSec < 0.0) return false
    val expected = expectedVideoPosSec
    if (expected == null) {
      expectedVideoPosSec = reportedSec
      return false
    }
    val drift = reportedSec - expected
    val isForwardSeek = drift > FORWARD_SEEK_THRESHOLD_SEC
    val isBackwardSeek = drift < -BACKWARD_SEEK_THRESHOLD_SEC
    if (isForwardSeek || isBackwardSeek) {
      accumulatedWatchMs = 0L
      expectedVideoPosSec = reportedSec
      lastPlayTickMs = if (playerState == 1) nowElapsedMs else null
      return true
    }
    expectedVideoPosSec = reportedSec
    return false
  }

  companion object {
    const val LONG_VIDEO_REQUIRED_MS = 60_000L
    const val REEL_VIDEO_REQUIRED_MS = 30_000L
    private const val MAX_TICK_STEP_MS = 1000L
    private const val FORWARD_SEEK_THRESHOLD_SEC = 2.2
    private const val BACKWARD_SEEK_THRESHOLD_SEC = 1.8
  }
}

@Stable
class AttentiveWatchTracker(
  private val machine: AttentiveWatchStateMachine,
) {
  var accumulatedWatchMs by mutableLongStateOf(0L)
    private set

  var isUnlocked by mutableStateOf(false)
    private set

  var playerState by mutableIntStateOf(-1)
    private set

  fun onPlayerState(state: Int) {
    machine.onPlayerState(state, SystemClock.elapsedRealtime())
    syncFromMachine()
  }

  fun onVideoTime(reportedSec: Double) {
    val reset = machine.onVideoTimeUpdate(reportedSec, SystemClock.elapsedRealtime())
    if (reset) {
      syncFromMachine()
    }
  }

  fun onTick(isActive: Boolean, isLifecycleResumed: Boolean) {
    machine.onTick(isActive, isLifecycleResumed, SystemClock.elapsedRealtime())
    syncFromMachine()
  }

  private fun syncFromMachine() {
    accumulatedWatchMs = machine.accumulatedWatchMs
    isUnlocked = machine.isUnlocked
    playerState = machine.playerState
  }
}

@Composable
fun rememberAttentiveWatchTracker(
  postId: String,
  requiredWatchMillis: Long,
  isActive: Boolean,
): AttentiveWatchTracker {
  val lifecycleOwner = LocalLifecycleOwner.current
  var isResumed by remember {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
  }

  DisposableEffect(lifecycleOwner) {
    val observer =
      LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_RESUME -> isResumed = true
          Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed = false
          else -> Unit
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val tracker =
    remember(postId, requiredWatchMillis) {
      AttentiveWatchTracker(AttentiveWatchStateMachine(requiredWatchMillis))
    }

  LaunchedEffect(postId, isActive, isResumed, tracker.playerState, tracker.isUnlocked) {
    if (!isActive || !isResumed || tracker.playerState != 1 || tracker.isUnlocked) {
      tracker.onTick(isActive = false, isLifecycleResumed = false)
      return@LaunchedEffect
    }
    tracker.onTick(isActive = true, isLifecycleResumed = true)
    while (!tracker.isUnlocked) {
      delay(250L)
      tracker.onTick(isActive = isActive, isLifecycleResumed = isResumed)
    }
  }

  return tracker
}
