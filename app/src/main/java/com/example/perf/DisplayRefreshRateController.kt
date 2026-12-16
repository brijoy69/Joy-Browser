package com.example.perf

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.Display

enum class RefreshRateMode(val label: String, val subtitle: String) {
  AUTO_ADAPTIVE(
    label = "Auto Native (1–180 Hz)",
    subtitle = "Unlocks full panel Hz (up to 180Hz) & scales down to 1Hz on static pages",
  ),
  PEAK_NATIVE(
    label = "Peak Max Hz (Always Smooth)",
    subtitle = "Locks highest supported hardware refresh rate up to 180Hz",
  ),
  BATTERY_60HZ(
    label = "Battery Saver (60 Hz)",
    subtitle = "Caps refresh rate at 60Hz for extended battery life",
  ),
}

data class DisplayRefreshInfo(
  val activeHz: Float = 60f,
  val minSupportedHz: Float = 60f,
  val maxSupportedHz: Float = 60f,
  val supportedRatesHz: List<Float> = listOf(60f),
  val liveMeasuredFps: Int = 60,
  val isAdaptiveArrSupported: Boolean = false,
  val mode: RefreshRateMode = RefreshRateMode.AUTO_ADAPTIVE,
)

object DisplayRefreshRateController {

  const val MIN_SUPPORTED_HZ = 1f
  const val MAX_SUPPORTED_HZ = 180f

  fun applyToWindow(activity: Activity, mode: RefreshRateMode): DisplayRefreshInfo {
    val display = getActiveDisplay(activity) ?: return DisplayRefreshInfo(mode = mode)
    val currentMode = display.mode
    val allModes = display.supportedModes

    val sameResModes =
      allModes.filter {
        it.physicalWidth == currentMode.physicalWidth &&
          it.physicalHeight == currentMode.physicalHeight &&
          it.refreshRate in MIN_SUPPORTED_HZ..180.5f
      }.ifEmpty { allModes.toList() }

    val targetMode =
      when (mode) {
        RefreshRateMode.BATTERY_60HZ ->
          sameResModes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) } ?: currentMode
        RefreshRateMode.AUTO_ADAPTIVE,
        RefreshRateMode.PEAK_NATIVE ->
          sameResModes.maxByOrNull { it.refreshRate } ?: currentMode
      }

    val window = activity.window
    val attrs = window.attributes
    val desiredRate = targetMode.refreshRate.coerceIn(MIN_SUPPORTED_HZ, MAX_SUPPORTED_HZ)
    if (attrs.preferredDisplayModeId != targetMode.modeId || attrs.preferredRefreshRate != desiredRate) {
      attrs.preferredDisplayModeId = targetMode.modeId
      attrs.preferredRefreshRate = desiredRate
      window.attributes = attrs
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
      runCatching {
        when (mode) {
          RefreshRateMode.AUTO_ADAPTIVE -> {
            window.isFrameRatePowerSavingsBalanced = true
            window.setFrameRateBoostOnTouchEnabled(true)
          }
          RefreshRateMode.PEAK_NATIVE -> {
            window.isFrameRatePowerSavingsBalanced = false
            window.setFrameRateBoostOnTouchEnabled(true)
          }
          RefreshRateMode.BATTERY_60HZ -> {
            window.isFrameRatePowerSavingsBalanced = true
          }
        }
      }
    }

    return inspectDisplay(display, mode)
  }

  fun inspectContextDisplay(
    context: Context,
    mode: RefreshRateMode,
    measuredFps: Int = 60,
  ): DisplayRefreshInfo {
    val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
      ?: return DisplayRefreshInfo(mode = mode, liveMeasuredFps = measuredFps)
    return inspectDisplay(display, mode, measuredFps)
  }

  fun inspectDisplay(
    display: Display,
    mode: RefreshRateMode,
    measuredFps: Int? = null,
  ): DisplayRefreshInfo {
    val currentMode = display.mode
    val allRates = collectSupportedRates(display, currentMode)
    val maxHz = allRates.maxOrNull() ?: currentMode.refreshRate.coerceIn(MIN_SUPPORTED_HZ, MAX_SUPPORTED_HZ)
    val minHz = allRates.minOrNull() ?: currentMode.refreshRate.coerceIn(MIN_SUPPORTED_HZ, MAX_SUPPORTED_HZ)
    val activeHz = currentMode.refreshRate.coerceIn(MIN_SUPPORTED_HZ, MAX_SUPPORTED_HZ)

    return DisplayRefreshInfo(
      activeHz = activeHz,
      minSupportedHz = minHz,
      maxSupportedHz = maxHz,
      supportedRatesHz = allRates,
      liveMeasuredFps = (measuredFps ?: activeHz.toInt()).coerceIn(1, 180),
      isAdaptiveArrSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM,
      mode = mode,
    )
  }

  fun selectBestRefreshRate(supportedRates: List<Float>, mode: RefreshRateMode): Float {
    val valid = supportedRates.filter { it in MIN_SUPPORTED_HZ..180.5f }
    if (valid.isEmpty()) return 60f
    return when (mode) {
      RefreshRateMode.BATTERY_60HZ -> valid.minByOrNull { kotlin.math.abs(it - 60f) } ?: 60f
      RefreshRateMode.AUTO_ADAPTIVE,
      RefreshRateMode.PEAK_NATIVE -> valid.maxOrNull()?.coerceAtMost(MAX_SUPPORTED_HZ) ?: 60f
    }
  }

  private fun collectSupportedRates(display: Display, currentMode: Display.Mode): List<Float> {
    val rates = mutableListOf<Float>()
    display.supportedModes
      .filter {
        it.physicalWidth == currentMode.physicalWidth &&
          it.physicalHeight == currentMode.physicalHeight
      }
      .forEach { m ->
        if (m.refreshRate in MIN_SUPPORTED_HZ..180.5f) {
          rates.add(m.refreshRate.coerceAtMost(MAX_SUPPORTED_HZ))
        }
      }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      currentMode.alternativeRefreshRates.forEach { alt ->
        if (alt in MIN_SUPPORTED_HZ..180.5f) {
          rates.add(alt.coerceAtMost(MAX_SUPPORTED_HZ))
        }
      }
    }

    if (rates.isEmpty()) {
      rates.add(display.refreshRate.coerceIn(MIN_SUPPORTED_HZ, MAX_SUPPORTED_HZ))
    }

    return rates
      .map { (it * 10f).toInt() / 10f }
      .distinct()
      .sorted()
  }

  private fun getActiveDisplay(activity: Activity): Display? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      activity.display ?: (activity.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)
        ?.getDisplay(Display.DEFAULT_DISPLAY)
    } else {
      @Suppress("DEPRECATION")
      activity.windowManager.defaultDisplay
    }
  }
}

class LiveFpsTracker(
  private val onFpsUpdated: (Int) -> Unit,
) {
  private var running = false
  private var frameCount = 0
  private var windowStartNs = 0L
  private val mainHandler = Handler(Looper.getMainLooper())

  private val callback =
    object : Choreographer.FrameCallback {
      override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        if (windowStartNs == 0L) {
          windowStartNs = frameTimeNanos
        }
        frameCount++
        val elapsedNs = frameTimeNanos - windowStartNs
        if (elapsedNs >= 1_000_000_000L) {
          val fps = ((frameCount * 1_000_000_000L) / elapsedNs).toInt().coerceIn(1, 180)
          onFpsUpdated(fps)
          frameCount = 0
          windowStartNs = frameTimeNanos
        }
        Choreographer.getInstance().postFrameCallback(this)
      }
    }

  fun start() {
    if (running) return
    running = true
    frameCount = 0
    windowStartNs = 0L
    mainHandler.post {
      if (running) {
        Choreographer.getInstance().postFrameCallback(callback)
      }
    }
  }

  fun stop() {
    running = false
    mainHandler.post {
      runCatching { Choreographer.getInstance().removeFrameCallback(callback) }
    }
  }
}
