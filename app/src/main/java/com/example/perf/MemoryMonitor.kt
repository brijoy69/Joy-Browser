package com.example.perf

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.os.SystemClock
import java.io.File
import java.util.Locale

enum class TaskCategory(val label: String) {
  CORE("Core"),
  TAB("Tab"),
  NETWORK("Network"),
  SHIELD("Shield"),
  AI("AI"),
  STORAGE("Storage"),
}

enum class TaskStatus(val label: String) {
  RUNNING("Running"),
  IDLE("Idle"),
  SLEEPING("Sleeping"),
  BACKGROUND("Background"),
  PAUSED("Paused"),
  STOPPED("Stopped"),
}

data class TaskProcessEntry(
  val id: String,
  val name: String,
  val subtitle: String,
  val category: TaskCategory,
  val status: TaskStatus,
  val memoryMb: Float,
  val detailStat: String,
  val canEndTask: Boolean = false,
  val canSleep: Boolean = false,
  val canPurgeOrRestart: Boolean = false,
  val tabId: String? = null,
)

data class MemorySnapshot(
  val appTotalPssMb: Float = 0f,
  val javaHeapUsedMb: Float = 0f,
  val javaHeapMaxMb: Float = 0f,
  val nativeHeapMb: Float = 0f,
  val graphicsMb: Float = 0f,
  val codeMb: Float = 0f,
  val systemOtherMb: Float = 0f,
  val deviceTotalRamMb: Long = 0L,
  val deviceAvailRamMb: Long = 0L,
  val deviceUsedPercent: Int = 0,
  val isDeviceLowMemory: Boolean = false,
  val threadCount: Int = 0,
  val uptimeSeconds: Long = 0L,
  val cacheSizeMb: Float = 0f,
  val peakAppPssMb: Float = 0f,
  val historyMb: List<Float> = emptyList(),
  val lastFreedMb: Float? = null,
)

object MemoryMonitor {

  private const val MAX_HISTORY_SAMPLES = 36

  fun sampleProcessMemory(
    context: Context,
    appStartElapsedMs: Long,
    previousHistory: List<Float>,
    previousPeakMb: Float,
    cachedDiskSizeMb: Float,
    lastFreedMb: Float?,
  ): MemorySnapshot {
    val dbgInfo = Debug.MemoryInfo()
    Debug.getMemoryInfo(dbgInfo)

    val totalPssMb = (dbgInfo.totalPss.coerceAtLeast(0)) / 1024f

    val rt = Runtime.getRuntime()
    val jvmUsedMb = ((rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L)) / (1024f * 1024f)
    val jvmMaxMb = (rt.maxMemory().coerceAtLeast(1L)) / (1024f * 1024f)

    val statJavaKb = dbgInfo.getMemoryStat("summary.java-heap")?.toIntOrNull()
    val statNativeKb = dbgInfo.getMemoryStat("summary.native-heap")?.toIntOrNull()
    val statGraphicsKb = dbgInfo.getMemoryStat("summary.graphics")?.toIntOrNull()
    val statCodeKb = dbgInfo.getMemoryStat("summary.code")?.toIntOrNull()
    val statStackKb = dbgInfo.getMemoryStat("summary.stack")?.toIntOrNull() ?: 0
    val statPrivateOtherKb = dbgInfo.getMemoryStat("summary.private-other")?.toIntOrNull() ?: 0

    val javaHeapMb = statJavaKb?.let { it / 1024f } ?: jvmUsedMb
    val nativeHeapMb =
      statNativeKb?.let { it / 1024f }
        ?: (Debug.getNativeHeapAllocatedSize().coerceAtLeast(0L) / (1024f * 1024f))
    val graphicsMb = (statGraphicsKb ?: 0) / 1024f
    val codeMb = (statCodeKb ?: 0) / 1024f
    val systemOtherMb = ((statStackKb + statPrivateOtherKb).coerceAtLeast(0)) / 1024f

    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val sysInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(sysInfo)

    val devTotalMb = (sysInfo.totalMem.coerceAtLeast(0L)) / (1024L * 1024L)
    val devAvailMb = (sysInfo.availMem.coerceAtLeast(0L)) / (1024L * 1024L)
    val devUsedPct =
      if (devTotalMb > 0L) (((devTotalMb - devAvailMb).coerceAtLeast(0L) * 100L) / devTotalMb).toInt().coerceIn(0, 100)
      else 0

    val updatedHistory = appendHistorySample(previousHistory, totalPssMb)
    val peakMb = maxOf(previousPeakMb, totalPssMb)
    val uptimeSec = ((SystemClock.elapsedRealtime() - appStartElapsedMs).coerceAtLeast(0L)) / 1000L

    return MemorySnapshot(
      appTotalPssMb = totalPssMb,
      javaHeapUsedMb = javaHeapMb,
      javaHeapMaxMb = jvmMaxMb,
      nativeHeapMb = nativeHeapMb,
      graphicsMb = graphicsMb,
      codeMb = codeMb,
      systemOtherMb = systemOtherMb,
      deviceTotalRamMb = devTotalMb,
      deviceAvailRamMb = devAvailMb,
      deviceUsedPercent = devUsedPct,
      isDeviceLowMemory = sysInfo.lowMemory,
      threadCount = Thread.activeCount(),
      uptimeSeconds = uptimeSec,
      cacheSizeMb = cachedDiskSizeMb,
      peakAppPssMb = peakMb,
      historyMb = updatedHistory,
      lastFreedMb = lastFreedMb,
    )
  }

  fun measureAppCacheMb(context: Context): Float {
    val totalBytes = dirSizeBytes(context.cacheDir) + dirSizeBytes(context.codeCacheDir)
    return totalBytes / (1024f * 1024f)
  }

  private fun dirSizeBytes(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    var total = 0L
    val stack = ArrayDeque<File>()
    stack.add(dir)
    var visited = 0
    while (stack.isNotEmpty() && visited < 2000) {
      val current = stack.removeLast()
      visited++
      val children = current.listFiles() ?: continue
      for (child in children) {
        if (child.isDirectory) {
          stack.add(child)
        } else {
          total += child.length()
        }
      }
    }
    return total
  }

  fun appendHistorySample(history: List<Float>, nextValueMb: Float): List<Float> {
    val list = history + nextValueMb.coerceAtLeast(0f)
    return if (list.size > MAX_HISTORY_SAMPLES) list.takeLast(MAX_HISTORY_SAMPLES) else list
  }

  fun formatMb(mb: Float): String {
    return if (mb >= 1024f) {
      String.format(Locale.US, "%.2f GB", mb / 1024f)
    } else {
      String.format(Locale.US, "%.1f MB", mb)
    }
  }

  fun formatDuration(seconds: Long): String {
    val hrs = seconds / 3600
    val mins = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hrs > 0) String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    else String.format(Locale.US, "%02d:%02d", mins, secs)
  }
}
