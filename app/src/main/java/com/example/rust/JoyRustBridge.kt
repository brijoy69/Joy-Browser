package com.example.rust

import android.os.Build
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URLEncoder
import java.util.ArrayDeque
import java.util.Locale

@Serializable
data class RustEngineStatus(
  @SerialName("patch_id") val patchId: String = "JB-RUST-CORE-001",
  @SerialName("rust_version") val rustVersion: String = "3.0.0",
  val abi: String = "unknown",
  @SerialName("storage_schema_version") val storageSchemaVersion: Int = 3,
  @SerialName("firebase_model") val firebaseModel: String = "gemini-2.5-flash",
  @SerialName("crate_count") val crateCount: Int = 11,
  val crates: List<String> = DEFAULT_CRATES,
  val nativeLibraryLoaded: Boolean = false,
  val runtimeModeLabel: String = "Kotlin Hybrid Fallback (Compile libjoy_core.so via rust/build-android.sh)",
) {
  companion object {
    val DEFAULT_CRATES = listOf(
      "joy-core",
      "joy-security",
      "joy-network",
      "joy-download",
      "joy-storage",
      "joy-tabs",
      "joy-performance",
      "joy-diagnostics",
      "joy-devtools",
      "joy-firebase",
      "joy-ffi",
    )
  }
}

@Serializable
data class DevTapOutcome(
  @SerialName("current_taps") val currentTaps: Int,
  @SerialName("remaining_taps") val remainingTaps: Int,
  val unlocked: Boolean,
  @SerialName("show_countdown_hint") val showCountdownHint: Boolean,
  val message: String,
)

@Serializable
data class UrlSecurityVerdict(
  @SerialName("normalized_url") val normalizedUrl: String,
  val host: String,
  val classification: String,
  @SerialName("risk_level") val riskLevel: String,
  @SerialName("allow_navigation") val allowNavigation: Boolean,
  val reason: String,
  @SerialName("safe_browsing_delegated_to_chromium") val safeBrowsingDelegatedToChromium: Boolean,
)

@Serializable
data class DownloadSafetyVerdict(
  val suspicious: Boolean,
  @SerialName("risk_level") val riskLevel: String,
  val extension: String,
  @SerialName("has_double_extension") val hasDoubleExtension: Boolean,
  val reason: String,
)

@Serializable
data class RedirectChainVerdict(
  @SerialName("safe_to_proceed") val safeToProceed: Boolean,
  @SerialName("hop_count") val hopCount: Int,
  @SerialName("has_loop") val hasLoop: Boolean,
  @SerialName("has_https_downgrade") val hasHttpsDowngrade: Boolean,
  val reason: String,
)

@Serializable
data class DownloadMetricsVerdict(
  @SerialName("progress_percent") val progressPercent: Int,
  @SerialName("speed_bytes_per_sec") val speedBytesPerSec: Long,
  @SerialName("eta_seconds") val etaSeconds: Long? = null,
)

@Serializable
data class AdaptivePerformanceVerdict(
  val tier: String,
  @SerialName("max_live_webviews") val maxLiveWebviews: Int,
  @SerialName("recommended_refresh_policy") val recommendedRefreshPolicy: String,
  @SerialName("hibernate_background_after_ms") val hibernateBackgroundAfterMs: Long,
  @SerialName("trim_on_background") val trimOnBackground: Boolean,
)

@Serializable
data class RustDiagnosticEntry(
  @SerialName("timestamp_ms") val timestampMs: Long,
  val subsystem: String,
  val severity: String,
  val message: String,
)

@Serializable
data class RustDiagnosticReport(
  @SerialName("patch_id") val patchId: String = "JB-RUST-CORE-001",
  @SerialName("health_score") val healthScore: Int = 100,
  val redacted: Boolean = true,
  @SerialName("total_entries_logged") val totalEntriesLogged: Long = 0,
  @SerialName("recent_entries") val recentEntries: List<RustDiagnosticEntry> = emptyList(),
  val summary: String = "",
)

/**
 * Safe Kotlin <-> Rust FFI coordinator (`libjoy_core.so`).
 * Attempts to load native Rust JNI library cleanly and provides a deterministic Kotlin mirror
 * when compiled `.so` binaries are absent in pure JVM test or host build environments.
 */
object JoyRustBridge {
  private const val DEV_TAP_TARGET = 7
  private const val DEV_TAP_WINDOW_MS = 2_500L
  private const val MAX_LOG_RING_CAPACITY = 200

  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = false
  }

  private val prettyJson = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
  }

  private val lock = Any()
  private var nativeAttempted = false
  private var nativeAvailable = false

  // Deterministic Kotlin fallback state (mirrors joy-core & joy-diagnostics 1:1)
  private var fallbackTapCount = 0
  private var fallbackLastTapMs: Long? = null
  private var fallbackDevUnlocked = false
  private var fallbackTotalLogged = 0L
  private val fallbackLogs = ArrayDeque<RustDiagnosticEntry>(MAX_LOG_RING_CAPACITY)

  @JvmStatic
  private external fun nativeInitCore(abi: String, initialDevUnlocked: Boolean): String

  @JvmStatic
  private external fun nativeProcessDevTap(nowMs: Long, alreadyUnlocked: Boolean): String

  @JvmStatic
  private external fun nativeResetDevTapState(unlocked: Boolean)

  @JvmStatic
  private external fun nativeValidateUrl(rawUrl: String): String

  @JvmStatic
  private external fun nativeAnalyzeDownload(filename: String, mimeType: String, sourceUrl: String): String

  @JvmStatic
  private external fun nativeCheckRedirectChain(hops: Array<String>, maxHops: Int): String

  @JvmStatic
  private external fun nativeComputeRetryDelayMs(attempt: Int, isOffline: Boolean, isMetered: Boolean): Long

  @JvmStatic
  private external fun nativeComputeDownloadProgress(downloadedBytes: Long, totalBytes: Long, elapsedMs: Long): String

  @JvmStatic
  private external fun nativeEvaluateDeviceTier(
    totalRamMb: Int,
    cpuCores: Int,
    usedPercent: Int,
    batterySaver: Boolean,
  ): String

  @JvmStatic
  private external fun nativeRedactDiagnosticLog(
    timestampMs: Long,
    subsystem: String,
    severityCode: Int,
    rawMessage: String,
  ): String

  @JvmStatic
  private external fun nativeBuildDiagnosticReportJson(ramUsedPercent: Int, activeTabs: Int): String

  @JvmStatic
  private external fun nativeShutdown()

  private fun ensureNativeLoaded(): Boolean {
    synchronized(lock) {
      if (!nativeAttempted) {
        nativeAttempted = true
        nativeAvailable = runCatching {
          System.loadLibrary("joy_core")
          true
        }.getOrDefault(false)
      }
      return nativeAvailable
    }
  }

  private fun primaryAbi(): String =
    runCatching { Build.SUPPORTED_ABIS?.firstOrNull() }.getOrNull().orEmpty().ifBlank { "unknown" }

  fun isNativeLibraryLoaded(): Boolean = ensureNativeLoaded()

  fun initCore(initialDevUnlocked: Boolean): RustEngineStatus {
    val abi = primaryAbi()
    synchronized(lock) {
      fallbackDevUnlocked = initialDevUnlocked
      if (initialDevUnlocked) {
        fallbackTapCount = 0
      }
    }
    if (ensureNativeLoaded()) {
      val parsed = runCatching {
        val raw = nativeInitCore(abi, initialDevUnlocked)
        json.decodeFromString<RustEngineStatus>(raw).copy(
          nativeLibraryLoaded = true,
          runtimeModeLabel = "Native Rust JNI Active (libjoy_core.so)",
        )
      }.getOrNull()
      if (parsed != null) return parsed
    }
    logDiagnostic("joy-core", 0, "Initialized Joy Hybrid Core ABI=$abi (Kotlin mirror)")
    return RustEngineStatus(
      abi = abi,
      nativeLibraryLoaded = false,
      runtimeModeLabel = "Kotlin Hybrid Fallback (libjoy_core.so not bundled)",
    )
  }

  fun processDeveloperTap(
    nowMs: Long = System.currentTimeMillis(),
    alreadyUnlocked: Boolean,
  ): DevTapOutcome {
    if (ensureNativeLoaded()) {
      val parsed = runCatching {
        val raw = nativeProcessDevTap(nowMs, alreadyUnlocked)
        json.decodeFromString<DevTapOutcome>(raw)
      }.getOrNull()
      if (parsed != null) return parsed
    }

    synchronized(lock) {
      if (alreadyUnlocked) {
        fallbackDevUnlocked = true
        fallbackTapCount = 0
        return DevTapOutcome(
          currentTaps = DEV_TAP_TARGET,
          remainingTaps = 0,
          unlocked = true,
          showCountdownHint = false,
          message = "Developer Mode is already enabled",
        )
      }
      if (fallbackDevUnlocked) {
        // Store wasn't unlocked yet per caller; honor caller state
        fallbackDevUnlocked = false
      }
      val prev = fallbackLastTapMs
      val expired = prev != null && (nowMs < prev || (nowMs - prev) > DEV_TAP_WINDOW_MS)
      fallbackTapCount = if (expired) 1 else (fallbackTapCount + 1)
      fallbackLastTapMs = nowMs

      if (fallbackTapCount >= DEV_TAP_TARGET) {
        fallbackDevUnlocked = true
        fallbackTapCount = 0
        fallbackLastTapMs = null
        pushFallbackDiagnostic(nowMs, "joy-core", "Info", "Developer mode enabled via 7-tap state machine")
        return DevTapOutcome(
          currentTaps = DEV_TAP_TARGET,
          remainingTaps = 0,
          unlocked = true,
          showCountdownHint = false,
          message = "Developer Mode unlocked!",
        )
      }

      val remaining = DEV_TAP_TARGET - fallbackTapCount
      val showHint = fallbackTapCount >= 3
      val msg = if (showHint) "$remaining step(s) away from Developer Mode" else ""
      return DevTapOutcome(
        currentTaps = fallbackTapCount,
        remainingTaps = remaining,
        unlocked = false,
        showCountdownHint = showHint,
        message = msg,
      )
    }
  }

  fun resetDeveloperTapState(unlocked: Boolean) {
    synchronized(lock) {
      fallbackDevUnlocked = unlocked
      fallbackTapCount = 0
      fallbackLastTapMs = null
    }
    if (ensureNativeLoaded()) {
      runCatching { nativeResetDevTapState(unlocked) }
    }
  }

  fun validateAndClassifyUrl(rawUrl: String): UrlSecurityVerdict {
    if (ensureNativeLoaded()) {
      val parsed = runCatching {
        val raw = nativeValidateUrl(rawUrl)
        if (!raw.contains("\"error\"")) json.decodeFromString<UrlSecurityVerdict>(raw) else null
      }.getOrNull()
      if (parsed != null) return parsed
    }
    return fallbackValidateUrl(rawUrl)
  }

  fun analyzeDownloadSafety(filename: String, mimeType: String, sourceUrl: String): DownloadSafetyVerdict {
    if (ensureNativeLoaded()) {
      val parsed = runCatching {
        val raw = nativeAnalyzeDownload(filename, mimeType, sourceUrl)
        json.decodeFromString<DownloadSafetyVerdict>(raw)
      }.getOrNull()
      if (parsed != null) return parsed
    }
    return fallbackAnalyzeDownload(filename, mimeType, sourceUrl)
  }

  fun analyzeRedirectChain(hops: List<String>, maxHops: Int = 10): RedirectChainVerdict {
    if (ensureNativeLoaded()) {
      val parsed = runCatching {
        val raw = nativeCheckRedirectChain(hops.toTypedArray(), maxHops)
        json.decodeFromString<RedirectChainVerdict>(raw)
      }.getOrNull()
      if (parsed != null) return parsed
    }
    val seen = HashSet<String>(hops.size)
    var hasLoop = false
    var hasDowngrade = false
    var sawHttps = false
    for (hop in hops) {
      val clean = hop.trim().lowercase(Locale.ROOT)
      if (clean.isEmpty()) continue
      if (clean.startsWith("https://")) {
        sawHttps = true
      } else if (clean.startsWith("http://") && sawHttps) {
        hasDowngrade = true
      }
      if (!seen.add(clean)) {
        hasLoop = true
      }
    }
    val tooMany = hops.size > maxHops.coerceAtLeast(1)
    val safe = !hasLoop && !hasDowngrade && !tooMany
    val reason = when {
      hasLoop -> "Redirect loop detected"
      hasDowngrade -> "HTTPS-to-HTTP downgrade redirect detected"
      tooMany -> "Redirect chain exceeded limit of ${maxHops.coerceAtLeast(1)} hops"
      else -> "Redirect chain within safe bounds"
    }
    return RedirectChainVerdict(
      safeToProceed = safe,
      hopCount = hops.size,
      hasLoop = hasLoop,
      hasHttpsDowngrade = hasDowngrade,
      reason = reason,
    )
  }

  fun computeRetryDelayMs(attempt: Int, isOffline: Boolean, isMetered: Boolean): Long? {
    if (ensureNativeLoaded()) {
      val nativeMs = runCatching { nativeComputeRetryDelayMs(attempt, isOffline, isMetered) }.getOrNull()
      if (nativeMs != null) return nativeMs.takeIf { it >= 0L }
    }
    if (isOffline || attempt < 0 || attempt >= 4) return null
    val exp = 1L shl attempt.coerceAtMost(10)
    val raw = 400L * exp * if (isMetered) 2L else 1L
    return raw.coerceAtMost(12_000L)
  }

  fun computeDownloadProgress(
    downloadedBytes: Long,
    totalBytes: Long,
    elapsedMs: Long,
  ): DownloadMetricsVerdict {
    if (ensureNativeLoaded()) {
      val parsed = runCatching {
        val raw = nativeComputeDownloadProgress(downloadedBytes, totalBytes, elapsedMs)
        json.decodeFromString<DownloadMetricsVerdict>(raw)
      }.getOrNull()
      if (parsed != null) return parsed
    }
    val dl = downloadedBytes.coerceAtLeast(0L)
    val total = totalBytes.coerceAtLeast(0L)
    val pct = if (total == 0L) 0 else ((dl.coerceAtMost(total) * 100L) / total).toInt()
    val speed = if (elapsedMs <= 0L) 0L else (dl * 1_000L) / elapsedMs
    val rem = (total - dl).coerceAtLeast(0L)
    val eta = if (total > 0L && speed > 0L) (rem + speed - 1L) / speed else null
    return DownloadMetricsVerdict(pct, speed, eta)
  }

  fun evaluateDeviceCapability(
    totalRamMb: Int,
    cpuCores: Int,
    usedPercent: Int,
    batterySaver: Boolean,
  ): AdaptivePerformanceVerdict {
    if (ensureNativeLoaded()) {
      val parsed = runCatching {
        val raw = nativeEvaluateDeviceTier(totalRamMb, cpuCores, usedPercent, batterySaver)
        json.decodeFromString<AdaptivePerformanceVerdict>(raw)
      }.getOrNull()
      if (parsed != null) return parsed
    }
    val tier = when {
      totalRamMb <= 4_200 || cpuCores <= 4 -> "LowRam"
      totalRamMb <= 8_200 -> "Balanced"
      else -> "Flagship"
    }
    val pressure = usedPercent >= 82
    val maxLive = when {
      tier == "LowRam" || pressure || batterySaver -> 1
      tier == "Balanced" -> 2
      else -> 3
    }
    val refresh = if (batterySaver || pressure) "Battery60Hz" else "AutoAdaptive"
    val hibernateMs = when (tier) {
      "LowRam" -> 15_000L
      "Balanced" -> 45_000L
      else -> 120_000L
    }
    return AdaptivePerformanceVerdict(
      tier = tier,
      maxLiveWebviews = maxLive,
      recommendedRefreshPolicy = refresh,
      hibernateBackgroundAfterMs = hibernateMs,
      trimOnBackground = tier == "LowRam" || pressure,
    )
  }

  fun logDiagnostic(
    subsystem: String,
    severityCode: Int,
    rawMessage: String,
    timestampMs: Long = System.currentTimeMillis(),
  ): String {
    if (ensureNativeLoaded()) {
      val nativeRedacted = runCatching {
        nativeRedactDiagnosticLog(timestampMs, subsystem, severityCode, rawMessage)
      }.getOrNull()
      if (nativeRedacted != null) return nativeRedacted
    }
    val severityLabel = when (severityCode) {
      2 -> "Error"
      1 -> "Warn"
      else -> "Info"
    }
    return pushFallbackDiagnostic(timestampMs, subsystem, severityLabel, rawMessage)
  }

  fun buildDiagnosticReport(ramUsedPercent: Int, activeTabs: Int): RustDiagnosticReport {
    if (ensureNativeLoaded()) {
      val parsed = runCatching {
        val raw = nativeBuildDiagnosticReportJson(ramUsedPercent, activeTabs)
        json.decodeFromString<RustDiagnosticReport>(raw)
      }.getOrNull()
      if (parsed != null) return parsed
    }
    synchronized(lock) {
      val errorCount = fallbackLogs.count { it.severity == "Error" }
      val warnCount = fallbackLogs.count { it.severity == "Warn" }
      var score = 100
      if (ramUsedPercent >= 85) score -= 20 else if (ramUsedPercent >= 70) score -= 8
      score -= errorCount.coerceAtMost(6) * 8
      score -= warnCount.coerceAtMost(5) * 3
      val clamped = score.coerceIn(10, 100)
      val recent = fallbackLogs.reversed().take(25)
      return RustDiagnosticReport(
        patchId = "JB-RUST-CORE-001",
        healthScore = clamped,
        redacted = true,
        totalEntriesLogged = fallbackTotalLogged,
        recentEntries = recent,
        summary = "Health $clamped/100 · RAM $ramUsedPercent% · $activeTabs tab(s) · ${fallbackLogs.size} redacted log(s)",
      )
    }
  }

  fun formatDiagnosticReportText(ramUsedPercent: Int, activeTabs: Int): String {
    val report = buildDiagnosticReport(ramUsedPercent, activeTabs)
    return prettyJson.encodeToString(report)
  }

  fun redactSensitiveText(raw: String): String {
    val words = raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return ""
    val out = ArrayList<String>(words.size)
    var maskNextBearer = false
    for (word in words) {
      val lower = word.lowercase(Locale.ROOT)
      if (maskNextBearer) {
        if (lower == "bearer" || lower == "basic") {
          out.add(word)
        } else {
          out.add("[REDACTED_TOKEN]")
          maskNextBearer = false
        }
        continue
      }
      if (lower == "bearer" || lower == "authorization:" || lower == "cookie:" || lower == "set-cookie:") {
        out.add(word)
        maskNextBearer = true
        continue
      }
      if (lower.startsWith("http://") || lower.startsWith("https://")) {
        out.add(redactUrlQuery(word))
        continue
      }
      val kv = redactSensitiveKv(word)
      if (kv != null) {
        out.add(kv)
        continue
      }
      if (looksLikeEmail(word)) {
        out.add("[REDACTED_EMAIL]")
        continue
      }
      out.add(word)
    }
    return out.joinToString(" ")
  }

  fun shutdown() {
    if (ensureNativeLoaded()) {
      runCatching { nativeShutdown() }
    }
  }

  private fun pushFallbackDiagnostic(
    timestampMs: Long,
    subsystem: String,
    severityLabel: String,
    rawMessage: String,
  ): String {
    val cleanSub = subsystem.trim().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(32)
      .ifEmpty { "core" }
    val redacted = redactSensitiveText(rawMessage)
    synchronized(lock) {
      if (fallbackLogs.size >= MAX_LOG_RING_CAPACITY) {
        fallbackLogs.removeFirst()
      }
      fallbackTotalLogged++
      fallbackLogs.addLast(
        RustDiagnosticEntry(
          timestampMs = timestampMs,
          subsystem = cleanSub,
          severity = severityLabel,
          message = redacted,
        )
      )
    }
    return redacted
  }

  private fun redactUrlQuery(url: String): String {
    val qIdx = url.indexOf('?')
    if (qIdx < 0) return url
    val base = url.substring(0, qIdx)
    val query = url.substring(qIdx + 1)
    val cleaned = query.split('&').joinToString("&") { part -> redactSensitiveKv(part) ?: part }
    return "$base?$cleaned"
  }

  private fun redactSensitiveKv(token: String): String? {
    val eqIdx = token.indexOf('=')
    if (eqIdx <= 0) return null
    val key = token.substring(0, eqIdx)
    val cleanKey = key.trimStart('?', '&', '"', '\'').lowercase(Locale.ROOT)
    val sensitiveKeys = setOf(
      "token", "access_token", "refresh_token", "auth", "authorization",
      "password", "passwd", "cookie", "session", "sessionid", "secret",
      "api_key", "apikey", "key",
    )
    return if (sensitiveKeys.any { cleanKey == it || cleanKey.endsWith("_$it") }) {
      "$key=[REDACTED]"
    } else {
      null
    }
  }

  private fun looksLikeEmail(word: String): Boolean {
    val trimmed = word.trim { !it.isLetterOrDigit() && it != '@' && it != '.' && it != '_' && it != '-' }
    val at = trimmed.indexOf('@')
    if (at <= 0 || at >= trimmed.length - 1) return false
    val domain = trimmed.substring(at + 1)
    return domain.contains('.') && !domain.startsWith('.') && !domain.endsWith('.')
  }

  private fun fallbackValidateUrl(rawInput: String): UrlSecurityVerdict {
    val trimmed = rawInput.trim()
    val lower = trimmed.lowercase(Locale.ROOT)
    if (trimmed.isEmpty()) {
      return UrlSecurityVerdict("", "", "BlockedDangerousScheme", "Blocked", false, "Empty URL", false)
    }
    if (lower.startsWith("joy://")) {
      return UrlSecurityVerdict(trimmed, "joy.internal", "InternalJoy", "Safe", true, "Internal Joy Browser route", false)
    }
    val dangerous = listOf("javascript:", "data:", "vbscript:", "file:", "content:")
    if (dangerous.any { lower.startsWith(it) }) {
      return UrlSecurityVerdict(
        trimmed,
        "",
        "BlockedDangerousScheme",
        "Blocked",
        false,
        "Blocked potentially unsafe script or local file URI scheme",
        false,
      )
    }
    val external = listOf("tel:", "mailto:", "sms:", "geo:", "intent:", "market:")
    if (external.any { lower.startsWith(it) }) {
      return UrlSecurityVerdict(
        trimmed,
        "",
        "ExternalIntent",
        "Advisory",
        true,
        "External application intent requires user confirmation",
        false,
      )
    }
    if (lower.startsWith("https://")) {
      val host = extractHost(trimmed)
      val suspiciousIdn = host.split('.').any { it.startsWith("xn--") }
      return UrlSecurityVerdict(
        trimmed,
        host,
        "TrustedHttps",
        if (host.isEmpty() || suspiciousIdn) "Warning" else "Safe",
        true,
        if (suspiciousIdn) "Suspicious IDN/host formatting detected" else "Encrypted HTTPS transport (verified alongside Chromium Safe Browsing)",
        true,
      )
    }
    if (lower.startsWith("http://")) {
      return UrlSecurityVerdict(
        trimmed,
        extractHost(trimmed),
        "CleartextHttp",
        "Warning",
        true,
        "Unencrypted HTTP connection — traffic is visible on local networks",
        true,
      )
    }
    val looksLikeDomain = !trimmed.contains(' ') && trimmed.contains('.') && !trimmed.endsWith('.')
    if (looksLikeDomain) {
      val upgraded = "https://$trimmed"
      return UrlSecurityVerdict(
        upgraded,
        extractHost(upgraded),
        "TrustedHttps",
        "Safe",
        true,
        "Upgraded domain navigation to HTTPS",
        true,
      )
    }
    val encoded = runCatching { URLEncoder.encode(trimmed, "UTF-8") }.getOrDefault(trimmed)
    return UrlSecurityVerdict(
      "https://www.google.com/search?q=$encoded",
      "www.google.com",
      "SearchQuery",
      "Safe",
      true,
      "Normalized search query via HTTPS",
      true,
    )
  }

  private fun fallbackAnalyzeDownload(
    filename: String,
    mimeType: String,
    sourceUrl: String,
  ): DownloadSafetyVerdict {
    val cleanName = filename.trim().lowercase(Locale.ROOT)
    val parts = cleanName.split('.').filter { it.isNotEmpty() }
    val ext = parts.lastOrNull().orEmpty()
    val execExts = setOf("apk", "apks", "xapk", "exe", "msi", "bat", "cmd", "sh", "dex", "jar", "so", "elf", "vbs", "ps1", "scr")
    val benignLead = setOf("pdf", "doc", "docx", "jpg", "png", "txt", "zip")
    val isExec = ext in execExts
    val doubleExt = parts.size >= 3 && isExec && parts[parts.size - 2] in benignLead
    val execMime = mimeType.contains("android.package-archive") || mimeType.contains("x-msdownload") || mimeType.contains("x-executable")
    val cleartextExec = (isExec || execMime) && sourceUrl.trim().lowercase(Locale.ROOT).startsWith("http://")
    return when {
      doubleExt -> DownloadSafetyVerdict(true, "Warning", ext, true, "Masqueraded double-extension executable file detected")
      cleartextExec -> DownloadSafetyVerdict(true, "Warning", ext, false, "Executable or package downloaded over unencrypted HTTP")
      isExec || execMime -> DownloadSafetyVerdict(true, "Advisory", ext, false, "Executable package requires user awareness before opening")
      else -> DownloadSafetyVerdict(false, "Safe", ext, false, "No local file-type warning triggered")
    }
  }

  private fun extractHost(url: String): String {
    val afterScheme = url.substringAfter("://", url)
    val authority = afterScheme.substringBefore('/')
    val hostPort = authority.substringAfterLast('@')
    return hostPort.substringBefore(':').trim().lowercase(Locale.ROOT)
  }
}
