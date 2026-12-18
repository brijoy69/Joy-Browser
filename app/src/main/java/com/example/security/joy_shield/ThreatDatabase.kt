package com.example.security.joy_shield

import android.content.Context
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class ThreatCategory(val firestoreId: String, val label: String) {
  MALWARE("malware_domains", "Malware"),
  PHISHING("phishing_domains", "Phishing"),
  SCAM("scam_domains", "Scam"),
  GAMBLING("gambling_domains", "Gambling / Judol"),
  MALICIOUS_REDIRECT("malicious_redirects", "Malicious Redirects"),
  ADS("ad_domains", "Ad Domains"),
  TRACKERS("tracking_domains", "Tracking Domains"),
  SUSPICIOUS_DOWNLOAD("suspicious_downloads", "Suspicious Downloads"),
  TRUSTED("trusted_domains", "Trusted Allowlist"),
}

@Serializable
data class ThreatDatabaseSnapshot(
  val version: Int = 100,
  val previousVersion: Int = 0,
  val updatedAtMs: Long = 0L,
  val signatureVerified: Boolean = true,
  val source: String = "Built-in Offline Core",
  val bundleHashes: Map<String, String> = emptyMap(),
  val malwareDomains: Set<String> = DEFAULT_MALWARE,
  val phishingDomains: Set<String> = DEFAULT_PHISHING,
  val scamDomains: Set<String> = DEFAULT_SCAM,
  val gamblingDomains: Set<String> = DEFAULT_GAMBLING,
  val maliciousRedirects: Set<String> = DEFAULT_REDIRECTS,
  val adDomains: Set<String> = DEFAULT_ADS,
  val trackingDomains: Set<String> = DEFAULT_TRACKERS,
  val suspiciousDownloads: Set<String> = DEFAULT_SUSPICIOUS_DOWNLOADS,
  val trustedDomains: Set<String> = DEFAULT_TRUSTED,
) {
  fun domainsFor(category: ThreatCategory): Set<String> =
    when (category) {
      ThreatCategory.MALWARE -> malwareDomains
      ThreatCategory.PHISHING -> phishingDomains
      ThreatCategory.SCAM -> scamDomains
      ThreatCategory.GAMBLING -> gamblingDomains
      ThreatCategory.MALICIOUS_REDIRECT -> maliciousRedirects
      ThreatCategory.ADS -> adDomains
      ThreatCategory.TRACKERS -> trackingDomains
      ThreatCategory.SUSPICIOUS_DOWNLOAD -> suspiciousDownloads
      ThreatCategory.TRUSTED -> trustedDomains
    }

  fun withUpdatedCategory(
    category: ThreatCategory,
    domains: Set<String>,
    newVersion: Int,
    sha256: String,
    sourceLabel: String,
    verified: Boolean,
  ): ThreatDatabaseSnapshot {
    val cleanDomains = domains.mapNotNull { ThreatSignatureVerifier.normalizeDomainOrNull(it) }.toSet()
    val hashes = bundleHashes + (category.firestoreId to sha256)
    val base = copy(
      version = maxOf(version, newVersion),
      previousVersion = version,
      updatedAtMs = System.currentTimeMillis(),
      signatureVerified = verified,
      source = sourceLabel,
      bundleHashes = hashes,
    )
    return when (category) {
      ThreatCategory.MALWARE -> base.copy(malwareDomains = cleanDomains)
      ThreatCategory.PHISHING -> base.copy(phishingDomains = cleanDomains)
      ThreatCategory.SCAM -> base.copy(scamDomains = cleanDomains)
      ThreatCategory.GAMBLING -> base.copy(gamblingDomains = cleanDomains)
      ThreatCategory.MALICIOUS_REDIRECT -> base.copy(maliciousRedirects = cleanDomains)
      ThreatCategory.ADS -> base.copy(adDomains = cleanDomains)
      ThreatCategory.TRACKERS -> base.copy(trackingDomains = cleanDomains)
      ThreatCategory.SUSPICIOUS_DOWNLOAD -> base.copy(suspiciousDownloads = cleanDomains)
      ThreatCategory.TRUSTED -> base.copy(trustedDomains = cleanDomains)
    }
  }

  fun totalBlockedDomainCount(): Int =
    (malwareDomains +
      phishingDomains +
      scamDomains +
      gamblingDomains +
      maliciousRedirects +
      adDomains +
      trackingDomains +
      suspiciousDownloads).size

  companion object {
    val DEFAULT_MALWARE = setOf("malware-drop.invalid", "trojan-loader.invalid", "spyware-cdn.invalid")
    val DEFAULT_PHISHING = setOf("login-verify-security.invalid", "account-unlock-alert.invalid", "wallet-recovery-auth.invalid")
    val DEFAULT_SCAM = setOf("prize-claim-urgent.invalid", "giftcard-winner-now.invalid", "fake-support-desk.invalid")
    val DEFAULT_GAMBLING = setOf("slot-gacor-maxwin.invalid", "judol-promo.invalid", "casino-jackpot-id.invalid")
    val DEFAULT_REDIRECTS = setOf("popcash.net", "popads.net", "propellerclick.com", "zeroredirect.com")
    val DEFAULT_ADS = setOf("doubleclick.net", "adsterra.com", "exoclick.com", "taboola.com")
    val DEFAULT_TRACKERS = setOf("scorecardresearch.com", "hotjar.com", "demdex.net", "krxd.net")
    val DEFAULT_SUSPICIOUS_DOWNLOADS = setOf("mod-apk-loader.invalid", "cracked-installer-dl.invalid")
    val DEFAULT_TRUSTED = setOf("google.com", "android.com", "wikipedia.org", "github.com", "mozilla.org")
  }
}

class ThreatDatabaseStore(private val storageDir: File) {

  constructor(context: Context) : this(File(context.filesDir, "joy_shield"))

  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = false
  }

  private val activeFile = File(storageDir, "threat_db_active.json")
  private val backupFile = File(storageDir, "threat_db_backup.json")
  private val tempFile = File(storageDir, "threat_db_active.tmp")
  private val lock = Any()

  fun loadActiveOrDefault(): ThreatDatabaseSnapshot {
    synchronized(lock) {
      if (activeFile.exists()) {
        val loaded = runCatching {
          json.decodeFromString<ThreatDatabaseSnapshot>(activeFile.readText())
        }.getOrNull()
        if (loaded != null) return loaded
      }
      if (backupFile.exists()) {
        val restored = runCatching {
          json.decodeFromString<ThreatDatabaseSnapshot>(backupFile.readText())
        }.getOrNull()
        if (restored != null) {
          persistAtomicallyInternal(restored)
          return restored
        }
      }
      return ThreatDatabaseSnapshot()
    }
  }

  /**
   * Atomically replaces the active threat database while preserving the previous snapshot for rollback.
   */
  fun saveAtomically(snapshot: ThreatDatabaseSnapshot): Boolean {
    synchronized(lock) {
      return persistAtomicallyInternal(snapshot)
    }
  }

  fun rollbackToBackup(): ThreatDatabaseSnapshot? {
    synchronized(lock) {
      if (!backupFile.exists()) return null
      val backup = runCatching {
        json.decodeFromString<ThreatDatabaseSnapshot>(backupFile.readText())
      }.getOrNull() ?: return null
      persistAtomicallyInternal(backup.copy(source = "Rolled Back (v${backup.version})"), saveBackup = false)
      return backup
    }
  }

  private fun persistAtomicallyInternal(
    snapshot: ThreatDatabaseSnapshot,
    saveBackup: Boolean = true,
  ): Boolean {
    return runCatching {
      if (!storageDir.exists()) storageDir.mkdirs()
      if (saveBackup && activeFile.exists()) {
        activeFile.copyTo(backupFile, overwrite = true)
      }
      val serialized = json.encodeToString(snapshot)
      tempFile.writeText(serialized)
      if (activeFile.exists()) activeFile.delete()
      check(tempFile.renameTo(activeFile)) { "Atomic rename failed for threat DB" }
      true
    }.getOrDefault(false)
  }
}
