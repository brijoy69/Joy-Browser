package com.example.security.joy_shield

import android.content.Context
import com.example.data.repository.BrowserSettings
import com.example.dns.AdBlocker
import com.example.rust.JoyRustBridge
import java.net.IDN
import java.net.URI
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class SecurityBlockCategory(val label: String) {
  ADS("Ad Blocked"),
  TRACKER("Tracker Blocked"),
  MALICIOUS_SITE("Malicious Site Prevented"),
  POPUP("Pop-up Prevented"),
  REDIRECT("Suspicious Redirect Prevented"),
  NOTIFICATION("Notification Blocked"),
  DOWNLOAD("Suspicious Download Warned"),
  SSL("Certificate Error"),
}

@Serializable
data class SecurityCountersSnapshot(
  val adsBlocked: Long = 0L,
  val trackersBlocked: Long = 0L,
  val maliciousSitesPrevented: Long = 0L,
  val popupsBlocked: Long = 0L,
  val redirectsBlocked: Long = 0L,
  val notificationRequestsBlocked: Long = 0L,
  val downloadsFlagged: Long = 0L,
) {
  val totalPrevented: Long
    get() =
      adsBlocked +
        trackersBlocked +
        maliciousSitesPrevented +
        popupsBlocked +
        redirectsBlocked +
        notificationRequestsBlocked +
        downloadsFlagged
}

@Serializable
data class SecurityActivityEvent(
  val id: String,
  val timestampMs: Long,
  val displayHost: String,
  val isPrivateTab: Boolean,
  val category: SecurityBlockCategory,
  val reason: String,
  val detectionSource: String,
)

enum class SecurityWarningSeverity {
  CRITICAL,
  WARNING,
}

data class SecurityWarningState(
  val tabId: String,
  val blockedUrl: String,
  val domain: String,
  val threatCategory: ThreatCategory,
  val severity: SecurityWarningSeverity,
  val reason: String,
  val detectionSource: String,
  val detectedAtMs: Long = System.currentTimeMillis(),
) {
  val allowContinueAnyway: Boolean
    get() =
      severity != SecurityWarningSeverity.CRITICAL &&
        threatCategory != ThreatCategory.MALWARE &&
        threatCategory != ThreatCategory.PHISHING
}

data class PendingDangerousDownloadWarning(
  val url: String,
  val userAgent: String,
  val contentDisposition: String,
  val mimeType: String,
  val isPrivate: Boolean,
  val fileName: String,
  val riskLevel: String,
  val reason: String,
  val detectionSource: String,
)

data class ConsoleLogEntry(
  val timestampMs: Long,
  val level: String,
  val message: String,
)

data class FailedResourceEntry(
  val timestampMs: Long,
  val host: String,
  val statusCodeOrError: String,
)

data class RedirectHopEntry(
  val timestampMs: Long,
  val fromHost: String,
  val toHost: String,
  val isHttpsDowngrade: Boolean,
)

data class LiveDebugTelemetry(
  val lastVisitedHost: String = "",
  val lastPageLoadMs: Long = 0L,
  val lastDomReadyMs: Long = 0L,
  val lastTlsSummary: String = "No active TLS session inspected",
  val lastDnsLatencyMs: Long = 0L,
  val consoleErrors: List<ConsoleLogEntry> = emptyList(),
  val failedResources: List<FailedResourceEntry> = emptyList(),
  val redirectHops: List<RedirectHopEntry> = emptyList(),
)

data class UrlReputationInspection(
  val normalizedUrl: String,
  val host: String,
  val score: Int,
  val category: ThreatCategory?,
  val severity: SecurityWarningSeverity?,
  val signals: List<String>,
  val detectionSource: String,
)

/**
 * Persists Joy Shield block counters and privacy-safe security activity logs locally.
 * Strict Private Tab rule: never stores full URLs, queries, paths, or user identities from Private Tabs.
 */
class JoyShieldTelemetryRepository(context: Context) {
  private val prefs = context.getSharedPreferences("joy_shield_telemetry", Context.MODE_PRIVATE)
  private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
  private val lock = Any()

  private val _counters = MutableStateFlow(loadCounters())
  val counters: StateFlow<SecurityCountersSnapshot> = _counters.asStateFlow()

  private val _activityLog = MutableStateFlow(loadEvents())
  val activityLog: StateFlow<List<SecurityActivityEvent>> = _activityLog.asStateFlow()

  private val _liveTelemetry = MutableStateFlow(LiveDebugTelemetry())
  val liveTelemetry: StateFlow<LiveDebugTelemetry> = _liveTelemetry.asStateFlow()

  fun recordSecurityBlock(
    category: SecurityBlockCategory,
    rawHostOrUrl: String,
    isPrivateTab: Boolean,
    reason: String,
    detectionSource: String,
    delta: Int = 1,
    appendToLog: Boolean = true,
  ) {
    if (delta <= 0) return
    val safeDelta = delta.coerceAtMost(50).toLong()
    val updatedCounters =
      synchronized(lock) {
        val current = _counters.value
        val next =
          when (category) {
            SecurityBlockCategory.ADS -> current.copy(adsBlocked = current.adsBlocked + safeDelta)
            SecurityBlockCategory.TRACKER -> current.copy(trackersBlocked = current.trackersBlocked + safeDelta)
            SecurityBlockCategory.MALICIOUS_SITE,
            SecurityBlockCategory.SSL ->
              current.copy(maliciousSitesPrevented = current.maliciousSitesPrevented + safeDelta)
            SecurityBlockCategory.POPUP -> current.copy(popupsBlocked = current.popupsBlocked + safeDelta)
            SecurityBlockCategory.REDIRECT -> current.copy(redirectsBlocked = current.redirectsBlocked + safeDelta)
            SecurityBlockCategory.NOTIFICATION ->
              current.copy(notificationRequestsBlocked = current.notificationRequestsBlocked + safeDelta)
            SecurityBlockCategory.DOWNLOAD -> current.copy(downloadsFlagged = current.downloadsFlagged + safeDelta)
          }
        _counters.value = next
        saveCounters(next)
        next
      }

    if (!appendToLog) return

    val privacySafeHost =
      if (isPrivateTab) {
        "Private Tab (host redacted)"
      } else {
        AdBlocker.normalizeDomain(rawHostOrUrl).ifBlank { "unknown-host" }
      }

    val safeReason = JoyRustBridge.redactSensitiveText(reason).take(140)
    val event =
      SecurityActivityEvent(
        id = "${System.currentTimeMillis()}_${updatedCounters.totalPrevented}",
        timestampMs = System.currentTimeMillis(),
        displayHost = privacySafeHost,
        isPrivateTab = isPrivateTab,
        category = category,
        reason = safeReason,
        detectionSource = detectionSource,
      )

    synchronized(lock) {
      val list = (listOf(event) + _activityLog.value).take(MAX_HISTORY_EVENTS)
      _activityLog.value = list
      saveEvents(list)
    }
  }

  fun recordConsoleMessage(level: String, rawMessage: String, isPrivateTab: Boolean) {
    val cleanMsg =
      if (isPrivateTab) "[Private Tab] ${JoyRustBridge.redactSensitiveText(rawMessage).take(120)}"
      else JoyRustBridge.redactSensitiveText(rawMessage).take(180)
    _liveTelemetry.update { state ->
      val entry = ConsoleLogEntry(System.currentTimeMillis(), level, cleanMsg)
      state.copy(consoleErrors = (listOf(entry) + state.consoleErrors).take(30))
    }
  }

  fun recordFailedResource(rawUrl: String, detail: String, isPrivateTab: Boolean) {
    val host =
      if (isPrivateTab) "[Private Tab]"
      else AdBlocker.normalizeDomain(rawUrl).ifBlank { "resource" }
    val safeDetail = JoyRustBridge.redactSensitiveText(detail).take(90)
    _liveTelemetry.update { state ->
      val entry = FailedResourceEntry(System.currentTimeMillis(), host, safeDetail)
      state.copy(failedResources = (listOf(entry) + state.failedResources).take(25))
    }
  }

  fun recordRedirectHop(fromUrl: String, toUrl: String, isPrivateTab: Boolean) {
    val fromHost = if (isPrivateTab) "[Private]" else AdBlocker.normalizeDomain(fromUrl).ifBlank { "?" }
    val toHost = if (isPrivateTab) "[Private]" else AdBlocker.normalizeDomain(toUrl).ifBlank { "?" }
    val downgrade = fromUrl.startsWith("https://", ignoreCase = true) && toUrl.startsWith("http://", ignoreCase = true)
    _liveTelemetry.update { state ->
      val entry = RedirectHopEntry(System.currentTimeMillis(), fromHost, toHost, downgrade)
      state.copy(redirectHops = (listOf(entry) + state.redirectHops).take(25))
    }
  }

  fun recordPageTiming(url: String, loadMs: Long, domReadyMs: Long, isPrivateTab: Boolean) {
    val host = if (isPrivateTab) "[Private Tab]" else AdBlocker.normalizeDomain(url)
    val tls =
      when {
        url.startsWith("https://", ignoreCase = true) -> "TLS HTTPS Active (${if (isPrivateTab) "Private" else host})"
        url.startsWith("http://", ignoreCase = true) -> "Cleartext HTTP (Unencrypted)"
        else -> "Internal / Local"
      }
    _liveTelemetry.update { state ->
      state.copy(
        lastVisitedHost = host,
        lastPageLoadMs = loadMs.coerceAtLeast(0L),
        lastDomReadyMs = domReadyMs.coerceAtLeast(0L),
        lastTlsSummary = tls,
      )
    }
  }

  fun recordDnsLatency(latencyMs: Long) {
    _liveTelemetry.update { it.copy(lastDnsLatencyMs = latencyMs.coerceAtLeast(0L)) }
  }

  fun clearDebugTelemetryOnly() {
    _liveTelemetry.value = LiveDebugTelemetry()
  }

  fun resetAllCountersAndLogs() {
    synchronized(lock) {
      _counters.value = SecurityCountersSnapshot()
      _activityLog.value = emptyList()
      prefs.edit().remove(KEY_COUNTERS).remove(KEY_EVENTS).apply()
    }
  }

  private fun loadCounters(): SecurityCountersSnapshot {
    val raw = prefs.getString(KEY_COUNTERS, null) ?: return SecurityCountersSnapshot()
    return runCatching { json.decodeFromString<SecurityCountersSnapshot>(raw) }
      .getOrDefault(SecurityCountersSnapshot())
  }

  private fun saveCounters(snapshot: SecurityCountersSnapshot) {
    prefs.edit().putString(KEY_COUNTERS, json.encodeToString(snapshot)).apply()
  }

  private fun loadEvents(): List<SecurityActivityEvent> {
    val raw = prefs.getString(KEY_EVENTS, null) ?: return emptyList()
    return runCatching { json.decodeFromString<List<SecurityActivityEvent>>(raw) }
      .getOrDefault(emptyList())
  }

  private fun saveEvents(events: List<SecurityActivityEvent>) {
    prefs.edit().putString(KEY_EVENTS, json.encodeToString(events)).apply()
  }

  private companion object {
    const val MAX_HISTORY_EVENTS = 60
    const val KEY_COUNTERS = "counters_json"
    const val KEY_EVENTS = "events_json"
  }
}

/**
 * Multi-signal local URL reputation & impersonation analyzer.
 * Avoids naive keyword-only false positives by combining structural URI traits,
 * lookalike brand distance, punycode/IDN homographs, credential lure paths, and scam/judol signals.
 */
object UrlReputationInspector {
  private val trustedOfficialBrands =
    mapOf(
      "google" to "google.com",
      "gmail" to "google.com",
      "bca" to "klikbca.com",
      "mandiri" to "bankmandiri.co.id",
      "bri" to "bri.co.id",
      "bni" to "bni.co.id",
      "dana" to "dana.id",
      "ovo" to "ovo.id",
      "gopay" to "gopay.co.id",
      "tokopedia" to "tokopedia.com",
      "shopee" to "shopee.co.id",
      "paypal" to "paypal.com",
      "microsoft" to "microsoft.com",
      "apple" to "apple.com",
      "instagram" to "instagram.com",
      "facebook" to "facebook.com",
      "whatsapp" to "whatsapp.com",
    )

  private val highRiskJudolHostTokens =
    setOf(
      "slotgacor", "slot-gacor", "maxwin", "judol", "togelonline", "togel-online",
      "bandartogel", "sbobet", "pragmaticplay-slot", "casinojackpot", "gacor88", "slot88",
      "depo-qris", "rtp-slot", "zeus-slot", "scatter-hitam",
    )

  private val scamGiftLureTokens =
    setOf(
      "prize-claim", "claim-prize", "claim-hadiah", "giveaway-resmi", "hadiah-resmi",
      "undian-berhadiah", "giftcard-winner", "urgent-account-verify", "blokir-rekening",
      "verifikasi-dana", "customer-service-resmi", "cs-resmi", "bantuan-resmi",
    )

  private val phishingCredentialPaths =
    setOf(
      "/verify-otp", "/update-pin", "/confirm-wallet", "/seed-phrase", "/relogin-auth",
      "/blokir-akun", "/verifikasi-rekening", "/kirim-otp",
    )

  private val riskyFreeTlds = setOf(".xyz", ".top", ".buzz", ".click", ".gq", ".tk", ".ml", ".cf", ".loan")

  private val shortLinkHosts = setOf("bit.ly", "tinyurl.com", "t.co", "s.id", "cutt.ly", "rb.gy", "is.gd")

  fun inspect(
    rawUrl: String,
    settings: BrowserSettings,
  ): UrlReputationInspection {
    val cleanUrl = rawUrl.trim()
    val host = AdBlocker.normalizeDomain(cleanUrl)
    val lowerUrl = cleanUrl.lowercase(Locale.ROOT)
    val signals = mutableListOf<String>()
    var score = 0
    var detectedCategory: ThreatCategory? = null
    var severity: SecurityWarningSeverity? = null

    if (host.isBlank()) {
      return UrlReputationInspection(
        normalizedUrl = cleanUrl,
        host = "",
        score = 0,
        category = null,
        severity = null,
        signals = emptyList(),
        detectionSource = "Reputation Inspector",
      )
    }

    // Check credential authority injection (@ sign before first slash)
    val authority = cleanUrl.substringAfter("://", "").substringBefore('/')
    if (authority.contains('@') && settings.antiPhishingEnabled) {
      score += 75
      signals += "URI authority obfuscation ('@' credential lure)"
      detectedCategory = ThreatCategory.PHISHING
      severity = SecurityWarningSeverity.CRITICAL
    }

    // Check IPv4 raw host serving login/payment/OTP patterns
    val isRawIpv4 = host.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$"))
    if (isRawIpv4 && (lowerUrl.contains("login") || lowerUrl.contains("otp") || lowerUrl.contains("bank"))) {
      score += 70
      signals += "Raw IP host with sensitive credential path"
      if (settings.antiPhishingEnabled) {
        detectedCategory = ThreatCategory.PHISHING
        severity = SecurityWarningSeverity.CRITICAL
      }
    }

    // Punycode / IDN homograph check
    val unicodeHost = runCatching { IDN.toUnicode(host) }.getOrDefault(host)
    val hasPunycode = host.split('.').any { it.startsWith("xn--") }
    if (hasPunycode) {
      score += 45
      signals += "Internationalized IDN punycode domain ($unicodeHost)"
      if (settings.antiPhishingEnabled && looksLikeLookalikeDomain(host)) {
        score += 45
        signals += "Brand homograph impersonation risk"
        detectedCategory = ThreatCategory.PHISHING
        severity = SecurityWarningSeverity.CRITICAL
      }
    }

    // Brand lookalike / typosquatting detection (HTTPS does NOT exempt impersonation)
    if (settings.antiPhishingEnabled) {
      val impersonated = findImpersonatedBrand(host)
      if (impersonated != null) {
        score += 80
        signals += "Lookalike/impersonation of trusted domain '$impersonated'"
        detectedCategory = ThreatCategory.PHISHING
        severity = SecurityWarningSeverity.CRITICAL
      } else if (phishingCredentialPaths.any { lowerUrl.contains(it) } &&
        (riskyFreeTlds.any { host.endsWith(it) } || !cleanUrl.startsWith("https://"))
      ) {
        score += 65
        signals += "Sensitive OTP/PIN collection path on untrusted domain/transport"
        detectedCategory = ThreatCategory.PHISHING
        severity = SecurityWarningSeverity.CRITICAL
      }
    }

    // Anti-Judol multi-signal detection (domain + gambling TLD/structural indicators, avoiding benign news articles)
    if (settings.antiJudolEnabled) {
      val hostHit = highRiskJudolHostTokens.count { host.contains(it) }
      val subdomainDepth = host.count { it == '.' }
      if (hostHit >= 1 && (subdomainDepth >= 1 || riskyFreeTlds.any { host.endsWith(it) } || lowerUrl.contains("daftar") || lowerUrl.contains("deposit"))) {
        score = maxOf(score, 75)
        signals += "Online gambling (judol) domain signature detected"
        if (detectedCategory == null) {
          detectedCategory = ThreatCategory.GAMBLING
          severity = SecurityWarningSeverity.WARNING
        }
      }
    }

    // Anti-Scam fake prize/support detection
    if (settings.antiScamEnabled) {
      val scamHit = scamGiftLureTokens.any { host.contains(it) || lowerUrl.contains("/$it") }
      if (scamHit) {
        score = maxOf(score, 70)
        signals += "Fraudulent giveaway / urgent verification lure signature"
        if (detectedCategory == null) {
          detectedCategory = ThreatCategory.SCAM
          severity = SecurityWarningSeverity.WARNING
        }
      }
    }

    // Short-link / masked redirect with sensitive or ad query parameters
    if (settings.antiRedirectEnabled && host in shortLinkHosts &&
      (lowerUrl.contains("clickid=") || lowerUrl.contains("zoneid=") || lowerUrl.contains("aff_id="))
    ) {
      score = maxOf(score, 55)
      signals += "Tracking/monetized short-link redirect signature"
      if (detectedCategory == null) {
        detectedCategory = ThreatCategory.MALICIOUS_REDIRECT
        severity = SecurityWarningSeverity.WARNING
      }
    }

    // Subdomain stuffing heuristic (>3 hyphens in hostname)
    if (host.count { it == '-' } >= 4 && !signals.any { it.contains("impersonation") }) {
      score += 25
      signals += "Excessive hyphenation in hostname"
    }

    return UrlReputationInspection(
      normalizedUrl = cleanUrl,
      host = host,
      score = score.coerceIn(0, 100),
      category = if (score >= 60) detectedCategory else null,
      severity = if (score >= 60) severity else null,
      signals = signals,
      detectionSource = if (signals.isEmpty()) "Clean" else "Joy Shield Heuristic + Reputation",
    )
  }

  private fun findImpersonatedBrand(host: String): String? {
    val clean = host.lowercase(Locale.ROOT).removePrefix("www.")
    val visualClean = clean.replace('0', 'o').replace('1', 'l').replace("rn", "m")
    for ((brand, officialDomain) in trustedOfficialBrands) {
      if (clean == officialDomain || clean.endsWith(".$officialDomain")) {
        continue
      }
      val targets = listOf(clean, visualClean)
      val containsBrandCombo =
        targets.any { target ->
          target.contains("$brand-") ||
            target.contains("-$brand") ||
            target.contains("${brand}login") ||
            target.contains("${brand}verify") ||
            target.contains("${brand}auth") ||
            target.contains("${brand}promo") ||
            target.contains("${brand}cs") ||
            target.contains("${brand}care")
        }
      if (containsBrandCombo) {
        return officialDomain
      }
      val sld = clean.substringBeforeLast('.')
      val normalizedVisual = sld.replace('0', 'o').replace('1', 'l').replace("rn", "m")
      if (brand.length >= 4 && normalizedVisual == brand && sld != brand) {
        return officialDomain
      }
    }
    return null
  }

  private fun looksLikeLookalikeDomain(host: String): Boolean {
    return trustedOfficialBrands.keys.any { brand ->
      brand.length >= 4 && host.contains(brand) && host != trustedOfficialBrands[brand]
    }
  }
}
