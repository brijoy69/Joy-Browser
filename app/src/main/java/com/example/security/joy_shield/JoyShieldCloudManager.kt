package com.example.security.joy_shield

import android.content.Context
import com.example.data.repository.BrowserSettings
import com.example.dns.AdBlocker
import com.example.firebase.FirebaseInitializer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class JoyShieldCloudStatus(
  val databaseVersion: Int = 100,
  val lastUpdatedAtMs: Long = 0L,
  val lastCheckedAtMs: Long = 0L,
  val totalBlockedDomains: Int = 0,
  val trustedDomainsCount: Int = 0,
  val signatureVerified: Boolean = true,
  val verificationLabel: String = "Local Core Ready",
  val isUpdating: Boolean = false,
  val rolledBack: Boolean = false,
  val lastError: String? = null,
)

class JoyShieldCloudManager(
  private val context: Context,
  private val adBlocker: AdBlocker,
  private val store: ThreatDatabaseStore = ThreatDatabaseStore(context),
  private val updateManager: ThreatUpdateManager = ThreatUpdateManager(context, store),
) {
  private val _snapshot = MutableStateFlow(store.loadActiveOrDefault())
  val snapshot: StateFlow<ThreatDatabaseSnapshot> = _snapshot.asStateFlow()

  private val _status = MutableStateFlow(buildStatus(_snapshot.value))
  val status: StateFlow<JoyShieldCloudStatus> = _status.asStateFlow()

  fun initializeOfflineCache(settings: BrowserSettings) {
    val loaded = store.loadActiveOrDefault()
    _snapshot.value = loaded
    applySnapshotToAdBlocker(loaded, settings)
    _status.value = buildStatus(loaded)
  }

  fun applyPolicySettings(settings: BrowserSettings) {
    applySnapshotToAdBlocker(_snapshot.value, settings)
  }

  suspend fun checkAndUpdateDatabase(
    settings: BrowserSettings,
    perfEnabled: Boolean = settings.performanceMonitoringEnabled,
  ): ThreatUpdateOutcome {
    val trace = FirebaseInitializer.startPerfTrace("joy_shield_database_update", perfEnabled)
    _status.value = _status.value.copy(isUpdating = true, lastError = null)

    val outcome = updateManager.checkAndApplyIncrementalUpdates(_snapshot.value)
    val latestSnap = store.loadActiveOrDefault()
    _snapshot.value = latestSnap
    applySnapshotToAdBlocker(latestSnap, settings)

    _status.value = buildStatus(latestSnap).copy(
      lastCheckedAtMs = System.currentTimeMillis(),
      verificationLabel = outcome.verificationLabel,
      isUpdating = false,
      rolledBack = outcome.rolledBack,
      lastError = outcome.errorMessage,
    )

    FirebaseInitializer.stopPerfTrace(
      trace,
      mapOf(
        "updated" to outcome.updated.toString(),
        "version" to outcome.newVersion.toString(),
        "rolled_back" to outcome.rolledBack.toString(),
      ),
    )
    return outcome
  }

  fun rollbackDatabase(settings: BrowserSettings): Boolean {
    val rolled = store.rollbackToBackup() ?: return false
    _snapshot.value = rolled
    applySnapshotToAdBlocker(rolled, settings)
    _status.value = buildStatus(rolled).copy(
      lastCheckedAtMs = System.currentTimeMillis(),
      verificationLabel = "Manual Rollback (v${rolled.version})",
      rolledBack = true,
    )
    return true
  }

  fun classifyHost(host: String?, settings: BrowserSettings): ThreatCategory? {
    val clean = host?.let { ThreatSignatureVerifier.normalizeDomainOrNull(it) } ?: return null
    val snap = _snapshot.value
    if (matchesHost(clean, snap.trustedDomains)) return ThreatCategory.TRUSTED
    if (matchesHost(clean, snap.malwareDomains)) return ThreatCategory.MALWARE
    if (settings.antiPhishingEnabled && matchesHost(clean, snap.phishingDomains)) return ThreatCategory.PHISHING
    if (settings.antiScamEnabled && matchesHost(clean, snap.scamDomains)) return ThreatCategory.SCAM
    if (settings.antiJudolEnabled && matchesHost(clean, snap.gamblingDomains)) return ThreatCategory.GAMBLING
    if (settings.antiRedirectEnabled && matchesHost(clean, snap.maliciousRedirects)) return ThreatCategory.MALICIOUS_REDIRECT
    if (settings.adBlockEnabled && matchesHost(clean, snap.adDomains)) return ThreatCategory.ADS
    if (settings.antiTrackerEnabled && matchesHost(clean, snap.trackingDomains)) return ThreatCategory.TRACKERS
    if (settings.downloadProtectionEnabled && matchesHost(clean, snap.suspiciousDownloads)) {
      return ThreatCategory.SUSPICIOUS_DOWNLOAD
    }
    return null
  }

  private fun applySnapshotToAdBlocker(
    snap: ThreatDatabaseSnapshot,
    settings: BrowserSettings,
  ) {
    val activeBlocked = buildSet {
      addAll(snap.malwareDomains)
      if (settings.antiPhishingEnabled) addAll(snap.phishingDomains)
      if (settings.antiScamEnabled) addAll(snap.scamDomains)
      if (settings.antiJudolEnabled) addAll(snap.gamblingDomains)
      if (settings.antiRedirectEnabled) addAll(snap.maliciousRedirects)
      if (settings.adBlockEnabled) addAll(snap.adDomains)
      if (settings.antiTrackerEnabled) addAll(snap.trackingDomains)
      if (settings.downloadProtectionEnabled) addAll(snap.suspiciousDownloads)
    }
    adBlocker.updateCloudThreatDomains(
      blockedDomains = activeBlocked,
      trustedDomains = snap.trustedDomains,
    )
  }

  private fun matchesHost(host: String, domainSet: Set<String>): Boolean {
    if (host in domainSet) return true
    var dot = host.indexOf('.')
    while (dot != -1 && dot + 1 < host.length) {
      if (host.substring(dot + 1) in domainSet) return true
      dot = host.indexOf('.', dot + 1)
    }
    return false
  }

  private fun buildStatus(snap: ThreatDatabaseSnapshot): JoyShieldCloudStatus =
    JoyShieldCloudStatus(
      databaseVersion = snap.version,
      lastUpdatedAtMs = snap.updatedAtMs,
      totalBlockedDomains = snap.totalBlockedDomainCount(),
      trustedDomainsCount = snap.trustedDomains.size,
      signatureVerified = snap.signatureVerified,
      verificationLabel = snap.source,
    )
}
