package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.ZoomInMap
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.R
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.delay

data class ZoomOverlayState(
  val scale: Float = 1f,
  val label: String = "Original",
  val isZoomedToFill: Boolean = false,
  val isPinching: Boolean = false,
  val changeSeq: Int = 0,
)

class PinchZoomVideoContainer(context: Context) : FrameLayout(context) {
  var allowInteractiveZoom: Boolean = false
    set(value) {
      field = value
      if (!value) {
        resetZoom(animate = false)
      }
    }

  var triggerFullscreenOnPinchOut: Boolean = false
  var onZoomStateChanged: ((ZoomOverlayState) -> Unit)? = null
  var onPinchOutTriggered: (() -> Unit)? = null
  var onVideoSingleTap: (() -> Unit)? = null

  private var currentScale = 1f
  private var fillScale = 1.25f
  private val maxScale = 3.0f
  private var transX = 0f
  private var transY = 0f

  private var isPinching = false
  private var isSingleFingerPanning = false
  private var consumedMultiTouchGesture = false
  private var movedBeyondSlop = false
  private var hasDispatchedCancel = false
  private var lastFocusX = 0f
  private var lastFocusY = 0f
  private var downX = 0f
  private var downY = 0f
  private var lastPanX = 0f
  private var lastPanY = 0f
  private var changeCounter = 0

  private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

  private val scaleDetector =
    ScaleGestureDetector(
      context,
      object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
          if (!allowInteractiveZoom) return false
          isPinching = true
          consumedMultiTouchGesture = true
          lastFocusX = detector.focusX
          lastFocusY = detector.focusY
          targetChild()?.animate()?.cancel()
          return true
        }

        override fun onScale(detector: ScaleGestureDetector): Boolean {
          if (!allowInteractiveZoom) return false
          val prevScale = currentScale
          val nextScale = (prevScale * detector.scaleFactor).coerceIn(0.92f, maxScale)
          currentScale = nextScale

          if (triggerFullscreenOnPinchOut && nextScale >= 1.16f) {
            isPinching = false
            resetZoom(animate = false)
            onPinchOutTriggered?.invoke()
            return true
          }

          if (nextScale <= 1.02f) {
            transX = 0f
            transY = 0f
          } else {
            val dx = detector.focusX - lastFocusX
            val dy = detector.focusY - lastFocusY
            transX += dx
            transY += dy
            clampTranslations()
          }
          lastFocusX = detector.focusX
          lastFocusY = detector.focusY

          applyTransformImmediate()
          emitZoomState(label = formatLiveScaleLabel(nextScale), pinching = true)
          return true
        }

        override fun onScaleEnd(detector: ScaleGestureDetector) {
          finishPinchGesture()
        }
      },
    )

  override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
    super.onSizeChanged(w, h, oldw, oldh)
    if (w > 0 && h > 0) {
      val containerAspect = w.toFloat() / h.toFloat()
      val videoAspect = 16f / 9f
      val computed =
        if (containerAspect > videoAspect + 0.02f) {
          containerAspect / videoAspect
        } else {
          videoAspect / containerAspect
        }
      fillScale = computed.coerceIn(1.18f, 1.85f)
      targetChild()?.let { child ->
        child.pivotX = w / 2f
        child.pivotY = h / 2f
      }
      clampTranslations()
      applyTransformImmediate()
    }
  }

  override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
    if (!allowInteractiveZoom) {
      return super.dispatchTouchEvent(ev)
    }

    scaleDetector.onTouchEvent(ev)
    val action = ev.actionMasked

    if (ev.pointerCount >= 2) {
      isPinching = true
      consumedMultiTouchGesture = true
      cancelChildTouchIfNeeded(ev)
      return true
    }

    if (consumedMultiTouchGesture && action != MotionEvent.ACTION_DOWN) {
      if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
        if (isPinching) {
          finishPinchGesture()
        }
        consumedMultiTouchGesture = false
        hasDispatchedCancel = false
        isSingleFingerPanning = false
      }
      return true
    }

    when (action) {
      MotionEvent.ACTION_DOWN -> {
        downX = ev.x
        downY = ev.y
        lastPanX = ev.x
        lastPanY = ev.y
        isSingleFingerPanning = false
        consumedMultiTouchGesture = false
        movedBeyondSlop = false
        hasDispatchedCancel = false
      }
      MotionEvent.ACTION_MOVE -> {
        val dist = hypot((ev.x - downX).toDouble(), (ev.y - downY).toDouble()).toFloat()
        if (dist > touchSlop) {
          movedBeyondSlop = true
        }
        if (!isPinching && currentScale > fillScale + 0.08f) {
          if (!isSingleFingerPanning && dist > touchSlop) {
            isSingleFingerPanning = true
            cancelChildTouchIfNeeded(ev)
          }
          if (isSingleFingerPanning) {
            transX += ev.x - lastPanX
            transY += ev.y - lastPanY
            clampTranslations()
            applyTransformImmediate()
            lastPanX = ev.x
            lastPanY = ev.y
            return true
          }
        }
        lastPanX = ev.x
        lastPanY = ev.y
      }
      MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
        val wasPanning = isSingleFingerPanning
        val wasTap =
          action == MotionEvent.ACTION_UP &&
            !wasPanning &&
            !isPinching &&
            !consumedMultiTouchGesture &&
            !movedBeyondSlop
        isSingleFingerPanning = false
        consumedMultiTouchGesture = false
        movedBeyondSlop = false
        if (isPinching) {
          finishPinchGesture()
          hasDispatchedCancel = false
          return true
        }
        hasDispatchedCancel = false
        if (wasPanning) {
          return true
        }
        if (wasTap) {
          onVideoSingleTap?.invoke()
        }
      }
    }

    return super.dispatchTouchEvent(ev)
  }

  fun toggleFillZoom() {
    val zoomedToFill = currentScale >= fillScale - 0.06f
    setZoomPreset(zoomToFill = !zoomedToFill, animate = true)
  }

  fun setZoomPreset(zoomToFill: Boolean, animate: Boolean = true) {
    val target = if (zoomToFill) fillScale else 1f
    currentScale = target
    transX = 0f
    transY = 0f
    val label = if (zoomToFill) "Zoomed to fill" else "Original"
    applyTargetTransform(target, 0f, 0f, animate)
    emitZoomState(label = label, pinching = false)
  }

  fun resetZoom(animate: Boolean = false) {
    val changed = currentScale != 1f || transX != 0f || transY != 0f
    currentScale = 1f
    transX = 0f
    transY = 0f
    isPinching = false
    isSingleFingerPanning = false
    applyTargetTransform(1f, 0f, 0f, animate)
    if (changed) {
      emitZoomState(label = "Original", pinching = false)
    }
  }

  private fun finishPinchGesture() {
    if (!isPinching) return
    isPinching = false
    if (triggerFullscreenOnPinchOut) {
      val triggered = currentScale >= 1.15f
      resetZoom(animate = !triggered)
      if (triggered) {
        onPinchOutTriggered?.invoke()
      }
      return
    }

    when {
      currentScale < 1.12f -> {
        currentScale = 1f
        transX = 0f
        transY = 0f
        applyTargetTransform(1f, 0f, 0f, animate = true)
        emitZoomState(label = "Original", pinching = false)
      }
      currentScale <= fillScale + 0.14f -> {
        currentScale = fillScale
        transX = 0f
        transY = 0f
        applyTargetTransform(fillScale, 0f, 0f, animate = true)
        emitZoomState(label = "Zoomed to fill", pinching = false)
      }
      else -> {
        clampTranslations()
        applyTransformImmediate()
        emitZoomState(
          label = String.format(Locale.US, "%.1fx", currentScale),
          pinching = false,
        )
      }
    }
  }

  private fun formatLiveScaleLabel(scale: Float): String =
    when {
      scale < 1.06f -> "Original"
      abs(scale - fillScale) <= 0.08f -> "Zoomed to fill"
      else -> String.format(Locale.US, "%.1fx", scale)
    }

  private fun clampTranslations() {
    val maxTx = ((width * (currentScale - 1f)) / 2f).coerceAtLeast(0f)
    val maxTy = ((height * (currentScale - 1f)) / 2f).coerceAtLeast(0f)
    transX = transX.coerceIn(-maxTx, maxTx)
    transY = transY.coerceIn(-maxTy, maxTy)
  }

  private fun targetChild(): View? = if (childCount > 0) getChildAt(0) else null

  private fun applyTransformImmediate() {
    val child = targetChild() ?: return
    child.pivotX = width / 2f
    child.pivotY = height / 2f
    child.scaleX = currentScale
    child.scaleY = currentScale
    child.translationX = transX
    child.translationY = transY
  }

  private fun applyTargetTransform(scale: Float, tx: Float, ty: Float, animate: Boolean) {
    val child = targetChild() ?: return
    child.pivotX = width / 2f
    child.pivotY = height / 2f
    if (animate) {
      child
        .animate()
        .scaleX(scale)
        .scaleY(scale)
        .translationX(tx)
        .translationY(ty)
        .setDuration(180L)
        .start()
    } else {
      child.animate().cancel()
      child.scaleX = scale
      child.scaleY = scale
      child.translationX = tx
      child.translationY = ty
    }
  }

  private fun cancelChildTouchIfNeeded(sourceEvent: MotionEvent) {
    if (hasDispatchedCancel) return
    hasDispatchedCancel = true
    val cancelEvent =
      MotionEvent.obtain(
        sourceEvent.downTime,
        SystemClock.uptimeMillis(),
        MotionEvent.ACTION_CANCEL,
        sourceEvent.x,
        sourceEvent.y,
        0,
      )
    super.dispatchTouchEvent(cancelEvent)
    cancelEvent.recycle()
  }

  private fun emitZoomState(label: String, pinching: Boolean) {
    changeCounter++
    onZoomStateChanged?.invoke(
      ZoomOverlayState(
        scale = currentScale,
        label = label,
        isZoomedToFill = currentScale >= fillScale - 0.06f,
        isPinching = pinching,
        changeSeq = changeCounter,
      )
    )
  }
}

private tailrec fun Context.findWatchActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findWatchActivity()
    else -> null
  }

@Composable
fun WatchFullscreenPlayerOverlay(
  zoomState: ZoomOverlayState,
  onToggleZoomFill: () -> Unit,
  onExitFullscreen: () -> Unit,
  controlsTapSeq: Int = 0,
  nativeCustomView: View? = null,
  onNativeZoomStateChanged: ((ZoomOverlayState) -> Unit)? = null,
  inlinePlayerContent: (@Composable () -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onExitFullscreen)

  val context = LocalContext.current
  val view = LocalView.current
  val activity = remember(context) { context.findWatchActivity() }

  DisposableEffect(activity, view) {
    val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    val window = activity?.window
    val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
    controller?.apply {
      systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      hide(WindowInsetsCompat.Type.systemBars())
    }

    onDispose {
      activity?.requestedOrientation = prevOrientation
      controller?.show(WindowInsetsCompat.Type.systemBars())
    }
  }

  var showZoomPill by remember { mutableStateOf(false) }
  LaunchedEffect(zoomState.changeSeq, zoomState.isPinching) {
    if (zoomState.changeSeq > 0) {
      showZoomPill = true
      if (!zoomState.isPinching) {
        delay(1400L)
        showZoomPill = false
      }
    }
  }

  var areControlsVisible by remember { mutableStateOf(false) }
  var nativeTapSeq by remember { mutableIntStateOf(0) }
  var controlInteractionBump by remember { mutableIntStateOf(0) }
  val combinedTapSeq = controlsTapSeq + nativeTapSeq
  val currentZoomCallback by rememberUpdatedState(onNativeZoomStateChanged)

  LaunchedEffect(combinedTapSeq) {
    if (combinedTapSeq > 0) {
      areControlsVisible = !areControlsVisible
    }
  }

  LaunchedEffect(areControlsVisible, combinedTapSeq, controlInteractionBump) {
    if (areControlsVisible) {
      delay(3000L)
      areControlsVisible = false
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black)
        .testTag("watch_fullscreen_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    var nativeContainerRef by remember { mutableStateOf<PinchZoomVideoContainer?>(null) }

    if (nativeCustomView != null) {
      AndroidView(
        factory = { ctx ->
          PinchZoomVideoContainer(ctx).apply {
            layoutParams =
              FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
              )
            allowInteractiveZoom = true
            onZoomStateChanged = { state -> currentZoomCallback?.invoke(state) }
            onVideoSingleTap = { nativeTapSeq++ }
            (nativeCustomView.parent as? ViewGroup)?.removeView(nativeCustomView)
            addView(
              nativeCustomView,
              FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
              ),
            )
            nativeContainerRef = this
          }
        },
        update = { container ->
          container.allowInteractiveZoom = true
          container.onZoomStateChanged = { state -> currentZoomCallback?.invoke(state) }
          container.onVideoSingleTap = { nativeTapSeq++ }
          nativeContainerRef = container
        },
        onRelease = { container ->
          container.onVideoSingleTap = null
          container.removeAllViews()
          nativeContainerRef = null
        },
        modifier = Modifier.fillMaxSize(),
      )
    } else if (inlinePlayerContent != null) {
      inlinePlayerContent()
    }

    // Center live pinch-to-zoom pill indicator ("1.4x", "2.2x", "Zoomed to fill", "Original")
    AnimatedVisibility(
      visible = showZoomPill,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.Center),
    ) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color.Black.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        modifier = Modifier.testTag("fullscreen_zoom_pill"),
      ) {
        Text(
          text = zoomState.label,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
      }
    }

    // Top-right fullscreen buttons: transparent background, visible only when user taps screen
    AnimatedVisibility(
      visible = areControlsVisible,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier =
        Modifier
          .align(Alignment.TopEnd)
          .displayCutoutPadding()
          .padding(top = 12.dp, end = 14.dp),
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val fillLabel = stringResource(R.string.zoom_label_fill)
        val originalLabel = stringResource(R.string.zoom_label_original)
        Box(
          modifier =
            Modifier
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable {
                controlInteractionBump++
                if (nativeCustomView != null) {
                  nativeContainerRef?.toggleFillZoom()
                } else {
                  onToggleZoomFill()
                }
              }
              .testTag("fullscreen_zoom_toggle_btn"),
          contentAlignment = Alignment.Center,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector =
                if (zoomState.isZoomedToFill) Icons.Rounded.ZoomInMap else Icons.Rounded.ZoomOutMap,
              contentDescription = stringResource(R.string.cd_toggle_zoom_fill),
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = if (zoomState.isZoomedToFill) originalLabel else fillLabel,
              style =
                MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.SemiBold,
                  shadow =
                    Shadow(
                      color = Color.Black.copy(alpha = 0.65f),
                      offset = Offset(0f, 1f),
                      blurRadius = 4f,
                    ),
                ),
              color = Color.White,
            )
          }
        }

        IconButton(
          onClick = {
            controlInteractionBump++
            onExitFullscreen()
          },
          modifier =
            Modifier
              .size(48.dp)
              .clip(CircleShape)
              .testTag("watch_exit_fullscreen_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.FullscreenExit,
            contentDescription = stringResource(R.string.cd_exit_fullscreen),
            tint = Color.White,
            modifier = Modifier.size(26.dp),
          )
        }
      }
    }
  }
}
