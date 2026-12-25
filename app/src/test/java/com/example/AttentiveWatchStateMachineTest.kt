package com.example

import com.example.ui.components.AttentiveWatchStateMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AttentiveWatchStateMachineTest {
  @Test
  fun longVideo_staysLockedUntil60ContinuousSeconds() {
    val machine = AttentiveWatchStateMachine(AttentiveWatchStateMachine.LONG_VIDEO_REQUIRED_MS)
    var now = 1_000L
    machine.onPlayerState(1, now)
    machine.onVideoTimeUpdate(0.0, now)

    repeat(59) { sec ->
      repeat(4) {
        now += 250L
        machine.onTick(isActive = true, isLifecycleResumed = true, nowElapsedMs = now)
      }
      machine.onVideoTimeUpdate((sec + 1).toDouble(), now)
      assertFalse("Should still be locked at ${sec + 1}s", machine.isUnlocked)
    }

    repeat(4) {
      now += 250L
      machine.onTick(isActive = true, isLifecycleResumed = true, nowElapsedMs = now)
    }
    assertTrue("Should unlock at 60s continuous watch", machine.isUnlocked)
    assertEquals(60_000L, machine.accumulatedWatchMs)
  }

  @Test
  fun reelVideo_unlocksAt30ContinuousSeconds() {
    val machine = AttentiveWatchStateMachine(AttentiveWatchStateMachine.REEL_VIDEO_REQUIRED_MS)
    var now = 5_000L
    machine.onPlayerState(1, now)
    machine.onVideoTimeUpdate(0.0, now)

    repeat(29) { sec ->
      repeat(4) {
        now += 250L
        machine.onTick(isActive = true, isLifecycleResumed = true, nowElapsedMs = now)
      }
      machine.onVideoTimeUpdate((sec + 1).toDouble(), now)
      assertFalse(machine.isUnlocked)
    }

    repeat(4) {
      now += 250L
      machine.onTick(isActive = true, isLifecycleResumed = true, nowElapsedMs = now)
    }
    assertTrue(machine.isUnlocked)
    assertEquals(30_000L, machine.accumulatedWatchMs)
  }

  @Test
  fun seekingForwardOrBackward_resetsTimerAndStartsFromNewSpot() {
    val machine = AttentiveWatchStateMachine(AttentiveWatchStateMachine.REEL_VIDEO_REQUIRED_MS)
    var now = 1_000L
    machine.onPlayerState(1, now)
    machine.onVideoTimeUpdate(0.0, now)

    // Watch 20 seconds cleanly
    repeat(20) { sec ->
      repeat(4) {
        now += 250L
        machine.onTick(isActive = true, isLifecycleResumed = true, nowElapsedMs = now)
      }
      machine.onVideoTimeUpdate((sec + 1).toDouble(), now)
    }
    assertEquals(20_000L, machine.accumulatedWatchMs)
    assertFalse(machine.isUnlocked)

    // Viewer seeks forward to 45s
    val didResetForward = machine.onVideoTimeUpdate(45.0, now)
    assertTrue(didResetForward)
    assertEquals(0L, machine.accumulatedWatchMs)
    assertFalse(machine.isUnlocked)

    // Watch 15 seconds from 45s -> 60s (not 30s yet!)
    repeat(15) { sec ->
      repeat(4) {
        now += 250L
        machine.onTick(isActive = true, isLifecycleResumed = true, nowElapsedMs = now)
      }
      machine.onVideoTimeUpdate(45.0 + sec + 1, now)
    }
    assertEquals(15_000L, machine.accumulatedWatchMs)
    assertFalse(machine.isUnlocked)

    // Scrub backward to 50s -> resets again!
    val didResetBack = machine.onVideoTimeUpdate(50.0, now)
    assertTrue(didResetBack)
    assertEquals(0L, machine.accumulatedWatchMs)

    // Watch full 30 seconds cleanly from 50s -> unlocks!
    repeat(30) { sec ->
      repeat(4) {
        now += 250L
        machine.onTick(isActive = true, isLifecycleResumed = true, nowElapsedMs = now)
      }
      machine.onVideoTimeUpdate(50.0 + sec + 1, now)
    }
    assertTrue(machine.isUnlocked)
  }

  @Test
  fun pausing_doesNotAdvanceTimer() {
    val machine = AttentiveWatchStateMachine(AttentiveWatchStateMachine.REEL_VIDEO_REQUIRED_MS)
    var now = 1_000L
    machine.onPlayerState(1, now)
    machine.onVideoTimeUpdate(0.0, now)

    repeat(10) {
      now += 1_000L
      machine.onTick(isActive = true, isLifecycleResumed = true, nowElapsedMs = now)
      machine.onVideoTimeUpdate((it + 1).toDouble(), now)
    }
    assertEquals(10_000L, machine.accumulatedWatchMs)

    // Pause for 25 seconds
    machine.onPlayerState(2, now)
    repeat(25) {
      now += 1_000L
      machine.onTick(isActive = true, isLifecycleResumed = true, nowElapsedMs = now)
    }
    assertEquals(10_000L, machine.accumulatedWatchMs)
    assertFalse(machine.isUnlocked)
  }

  @Test
  fun adminConfiguredDelays_unlockAtExactConfiguredSeconds() {
    val customConfig =
      com.example.data.UserAdControlConfig(
        longVideoDelaySeconds = 120,
        reelDelaySeconds = 15,
      ).sanitized()
    assertEquals(120_000L, customConfig.longVideoRequiredMillis())
    assertEquals(15_000L, customConfig.reelRequiredMillis())

    val reelMachine = AttentiveWatchStateMachine(customConfig.reelRequiredMillis())
    var now = 2_000L
    reelMachine.onPlayerState(1, now)
    reelMachine.onVideoTimeUpdate(0.0, now)
    repeat(14) { sec ->
      repeat(4) {
        now += 250L
        reelMachine.onTick(isActive = true, isLifecycleResumed = true, nowElapsedMs = now)
      }
      reelMachine.onVideoTimeUpdate((sec + 1).toDouble(), now)
      assertFalse(reelMachine.isUnlocked)
    }
    repeat(4) {
      now += 250L
      reelMachine.onTick(isActive = true, isLifecycleResumed = true, nowElapsedMs = now)
    }
    assertTrue(reelMachine.isUnlocked)
    assertEquals(15_000L, reelMachine.accumulatedWatchMs)
  }

  @Test
  fun userAdControlConfig_clampsSafetyBoundsAndFormatsLabels() {
    val clampedLow =
      com.example.data.UserAdControlConfig(longVideoDelaySeconds = 1, reelDelaySeconds = 0).sanitized()
    assertEquals(5, clampedLow.longVideoDelaySeconds)
    assertEquals(5, clampedLow.reelDelaySeconds)

    val clampedHigh =
      com.example.data.UserAdControlConfig(longVideoDelaySeconds = 9999, reelDelaySeconds = 2000).sanitized()
    assertEquals(1800, clampedHigh.longVideoDelaySeconds)
    assertEquals(1800, clampedHigh.reelDelaySeconds)

    assertEquals("15s", com.example.data.UserAdControlConfig.formatDelayLabel(15))
    assertEquals("2 min", com.example.data.UserAdControlConfig.formatDelayLabel(120))
    assertEquals("1m 30s", com.example.data.UserAdControlConfig.formatDelayLabel(90))
  }
}
