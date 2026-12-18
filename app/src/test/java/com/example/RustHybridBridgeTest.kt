package com.example

import com.example.rust.JoyRustBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RustHybridBridgeTest {

  @Before
  fun resetBridgeState() {
    JoyRustBridge.resetDeveloperTapState(unlocked = false)
  }

  @Test
  fun initCore_returnsPatchManifestAndAll11CratesWithoutCrashing() {
    val status = JoyRustBridge.initCore(initialDevUnlocked = false)
    assertEquals("JB-RUST-CORE-001", status.patchId)
    assertEquals(11, status.crateCount)
    assertTrue(status.crates.contains("joy-core"))
    assertTrue(status.crates.contains("joy-security"))
    assertTrue(status.crates.contains("joy-ffi"))
    assertEquals(3, status.storageSchemaVersion)
  }

  @Test
  fun developerTapStateMachine_unlocksOnSevenRapidTapsAndResetsAfterTimeout() {
    // 2 taps, then >2500ms pause must reset back to 1 tap
    assertFalse(JoyRustBridge.processDeveloperTap(nowMs = 1_000L, alreadyUnlocked = false).unlocked)
    assertFalse(JoyRustBridge.processDeveloperTap(nowMs = 1_200L, alreadyUnlocked = false).unlocked)
    val afterGap = JoyRustBridge.processDeveloperTap(nowMs = 5_000L, alreadyUnlocked = false)
    assertFalse(afterGap.unlocked)
    assertEquals(1, afterGap.currentTaps)

    // Complete remaining 6 rapid taps cleanly
    for (step in 2..6) {
      val outcome = JoyRustBridge.processDeveloperTap(nowMs = 5_000L + step * 150L, alreadyUnlocked = false)
      assertFalse(outcome.unlocked)
      assertEquals(step, outcome.currentTaps)
      assertEquals(step >= 3, outcome.showCountdownHint)
    }
    val unlockOutcome = JoyRustBridge.processDeveloperTap(nowMs = 6_200L, alreadyUnlocked = false)
    assertTrue(unlockOutcome.unlocked)
    assertEquals(0, unlockOutcome.remainingTaps)
  }

  @Test
  fun urlSecurityValidation_blocksDangerousSchemesAndUpgradesDomains() {
    val js = JoyRustBridge.validateAndClassifyUrl("javascript:alert(1)")
    assertFalse(js.allowNavigation)
    assertEquals("Blocked", js.riskLevel)

    val fileUri = JoyRustBridge.validateAndClassifyUrl("file:///etc/hosts")
    assertFalse(fileUri.allowNavigation)

    val upgraded = JoyRustBridge.validateAndClassifyUrl("developer.android.com/jetpack")
    assertTrue(upgraded.allowNavigation)
    assertEquals("https://developer.android.com/jetpack", upgraded.normalizedUrl)
    assertTrue(upgraded.safeBrowsingDelegatedToChromium)
  }

  @Test
  fun downloadAndRedirectHeuristics_detectSuspiciousAssetsAndDowngrades() {
    val spoofed = JoyRustBridge.analyzeDownloadSafety("invoice.pdf.apk", "application/pdf", "https://cdn.example.com/a")
    assertTrue(spoofed.suspicious)
    assertTrue(spoofed.hasDoubleExtension)
    assertEquals("Warning", spoofed.riskLevel)

    val safeZip = JoyRustBridge.analyzeDownloadSafety("archive.zip", "application/zip", "https://cdn.example.com/a.zip")
    assertFalse(safeZip.suspicious)

    val downgrade = JoyRustBridge.analyzeRedirectChain(
      listOf("https://secure.example.com", "http://downgrade.example.com/login"),
    )
    assertFalse(downgrade.safeToProceed)
    assertTrue(downgrade.hasHttpsDowngrade)

    val loop = JoyRustBridge.analyzeRedirectChain(listOf("https://a.test", "https://b.test", "https://a.test"))
    assertFalse(loop.safeToProceed)
    assertTrue(loop.hasLoop)
  }

  @Test
  fun diagnostics_redactsSensitiveTokensCookiesAndEmails() {
    val redacted = JoyRustBridge.logDiagnostic(
      subsystem = "network",
      severityCode = 1,
      rawMessage = "Authorization: Bearer secret_jwt_token_123 user=test@example.com https://ex.com/auth?token=xyz99&ok=1 password=hunter2",
      timestampMs = 42_000L,
    )
    assertFalse(redacted.contains("secret_jwt_token_123"))
    assertFalse(redacted.contains("test@example.com"))
    assertFalse(redacted.contains("xyz99"))
    assertFalse(redacted.contains("hunter2"))
    assertTrue(redacted.contains("[REDACTED_TOKEN]"))
    assertTrue(redacted.contains("[REDACTED_EMAIL]"))
    assertTrue(redacted.contains("token=[REDACTED]"))

    val report = JoyRustBridge.buildDiagnosticReport(ramUsedPercent = 52, activeTabs = 2)
    assertTrue(report.redacted)
    assertTrue(report.healthScore in 10..100)
    assertTrue(report.totalEntriesLogged >= 1L)
  }

  @Test
  fun networkRetryAndPerformanceTiering_computeExpectedPolicies() {
    assertEquals(400L, JoyRustBridge.computeRetryDelayMs(0, isOffline = false, isMetered = false))
    assertEquals(1600L, JoyRustBridge.computeRetryDelayMs(1, isOffline = false, isMetered = true))
    assertNull(JoyRustBridge.computeRetryDelayMs(0, isOffline = true, isMetered = false))

    val progress = JoyRustBridge.computeDownloadProgress(500_000L, 1_000_000L, 2_000L)
    assertEquals(50, progress.progressPercent)
    assertEquals(250_000L, progress.speedBytesPerSec)
    assertNotNull(progress.etaSeconds)

    val lowRamPlan = JoyRustBridge.evaluateDeviceCapability(totalRamMb = 4096, cpuCores = 8, usedPercent = 65, batterySaver = false)
    assertEquals("LowRam", lowRamPlan.tier)
    assertEquals(1, lowRamPlan.maxLiveWebviews)
  }
}
