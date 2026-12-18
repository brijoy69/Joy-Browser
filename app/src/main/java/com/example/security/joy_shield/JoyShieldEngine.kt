package com.example.security.joy_shield

import com.example.data.repository.BrowserSettings
import com.example.dns.AdBlocker
import com.example.firebase.FirebaseInitializer
import com.example.rust.JoyRustBridge

data class JoyShieldNavigationVerdict(
  val allow: Boolean,
  val threatCategory: ThreatCategory? = null,
  val severity: SecurityWarningSeverity? = null,
  val detectionSource: String = "Joy Shield",
  val allowContinueAnyway: Boolean = true,
  val reason: String = "Safe",
)

class JoyShieldEngine(
  private val cloudManager: JoyShieldCloudManager,
  private val adBlocker: AdBlocker,
) {
  fun evaluateNavigationUrl(
    url: String,
    settings: BrowserSettings,
  ): JoyShieldNavigationVerdict {
    val trace = FirebaseInitializer.startPerfTrace("joy_shield_scan", settings.performanceMonitoringEnabled)
    val host = AdBlocker.normalizeDomain(url)

    // 1. Rust core scheme & URI structural check always runs (blocks javascript:, file:, etc.)
    val rustVerdict = JoyRustBridge.validateAndClassifyUrl(url)
    if (!rustVerdict.allowNavigation) {
      FirebaseInitializer.stopPerfTrace(trace, mapOf("verdict" to "blocked_rust"))
      return JoyShieldNavigationVerdict(
        allow = false,
        threatCategory = ThreatCategory.MALICIOUS_REDIRECT,
        severity = SecurityWarningSeverity.CRITICAL,
        detectionSource = "Rust Core URI Validator",
        allowContinueAnyway = false,
        reason = rustVerdict.reason,
      )
    }

    if (!settings.joyShieldEnabled) {
      FirebaseInitializer.stopPerfTrace(trace, mapOf("verdict" to "shield_off"))
      return JoyShieldNavigationVerdict(allow = true, reason = "Joy Shield paused by user")
    }

    // 2. Explicit user allowlist takes precedence for advisory blocks
    if (adBlocker.isSiteAllowlisted(host, settings.adBlockAllowlist)) {
      FirebaseInitializer.stopPerfTrace(trace, mapOf("verdict" to "allowlist"))
      return JoyShieldNavigationVerdict(allow = true, reason = "Site in Allowlist")
    }

    // 3. Explicit user custom blocklist
    if (host.isNotBlank() && adBlocker.isSiteAllowlisted(host, settings.customBlocklist)) {
      FirebaseInitializer.stopPerfTrace(trace, mapOf("verdict" to "custom_blocklist"))
      return JoyShieldNavigationVerdict(
        allow = false,
        threatCategory = ThreatCategory.SCAM,
        severity = SecurityWarningSeverity.WARNING,
        detectionSource = "Custom User Blocklist",
        allowContinueAnyway = true,
        reason = "Domain blocked by your Custom Blocklist",
      )
    }

    // 4. Cloud Intelligence offline threat database
    val cloudCategory = cloudManager.classifyHost(host, settings)
    if (cloudCategory == ThreatCategory.TRUSTED) {
      FirebaseInitializer.stopPerfTrace(trace, mapOf("verdict" to "trusted"))
      return JoyShieldNavigationVerdict(allow = true, threatCategory = ThreatCategory.TRUSTED, reason = "Trusted domain")
    }
    if (cloudCategory != null && cloudCategory != ThreatCategory.ADS && cloudCategory != ThreatCategory.TRACKERS) {
      val isCritical = cloudCategory == ThreatCategory.MALWARE || cloudCategory == ThreatCategory.PHISHING
      FirebaseInitializer.stopPerfTrace(trace, mapOf("verdict" to "blocked_${cloudCategory.name}"))
      return JoyShieldNavigationVerdict(
        allow = false,
        threatCategory = cloudCategory,
        severity = if (isCritical) SecurityWarningSeverity.CRITICAL else SecurityWarningSeverity.WARNING,
        detectionSource = "Joy Shield Threat Database v${cloudManager.status.value.databaseVersion}",
        allowContinueAnyway = !isCritical,
        reason = "Blocked by Joy Shield (${cloudCategory.label})",
      )
    }

    // 5. Multi-signal URL Reputation & Anti-Judol / Anti-Scam / Anti-Phishing heuristics
    val rep = UrlReputationInspector.inspect(url, settings)
    if (rep.category != null && rep.severity != null) {
      val isCritical =
        rep.severity == SecurityWarningSeverity.CRITICAL ||
          rep.category == ThreatCategory.MALWARE ||
          rep.category == ThreatCategory.PHISHING
      FirebaseInitializer.stopPerfTrace(trace, mapOf("verdict" to "blocked_rep_${rep.category.name}"))
      return JoyShieldNavigationVerdict(
        allow = false,
        threatCategory = rep.category,
        severity = rep.severity,
        detectionSource = rep.detectionSource,
        allowContinueAnyway = !isCritical,
        reason = rep.signals.joinToString("; ").ifBlank { "Threat detected (${rep.category.label})" },
      )
    }

    FirebaseInitializer.stopPerfTrace(trace, mapOf("verdict" to "clean"))
    return JoyShieldNavigationVerdict(allow = true, reason = "No local threat indicators found")
  }

  fun evaluateDownloadRisk(
    url: String,
    userAgent: String,
    contentDisposition: String,
    fileName: String,
    mimeType: String,
    isPrivate: Boolean,
    settings: BrowserSettings,
  ): PendingDangerousDownloadWarning? {
    if (!settings.joyShieldEnabled || !settings.downloadProtectionEnabled) return null
    val host = AdBlocker.normalizeDomain(url)
    if (adBlocker.isSiteAllowlisted(host, settings.adBlockAllowlist)) return null

    val hostCat = cloudManager.classifyHost(host, settings)
    if (hostCat == ThreatCategory.MALWARE ||
      hostCat == ThreatCategory.SUSPICIOUS_DOWNLOAD ||
      hostCat == ThreatCategory.PHISHING
    ) {
      return PendingDangerousDownloadWarning(
        url = url,
        userAgent = userAgent,
        contentDisposition = contentDisposition,
        mimeType = mimeType,
        isPrivate = isPrivate,
        fileName = fileName,
        riskLevel = "High",
        reason = "Source domain flagged as ${hostCat.label}. Downloading this file may put your device at risk.",
        detectionSource = "Joy Shield Download Guard",
      )
    }

    val rustSafety = JoyRustBridge.analyzeDownloadSafety(fileName, mimeType, url)
    if (rustSafety.suspicious) {
      return PendingDangerousDownloadWarning(
        url = url,
        userAgent = userAgent,
        contentDisposition = contentDisposition,
        mimeType = mimeType,
        isPrivate = isPrivate,
        fileName = fileName,
        riskLevel = rustSafety.riskLevel,
        reason = "${rustSafety.reason}. Absence from a blocklist never guarantees a file is malware-free.",
        detectionSource = "Rust Download Safety Analyzer",
      )
    }

    return null
  }
}
