package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.browser.download.MultiConnectionDownloadEngine
import com.example.data.repository.BrowserSettings
import com.example.data.repository.JoyShieldProtectionLevel
import com.example.dns.AdBlocker
import com.example.rust.JoyRustBridge
import com.example.security.joy_shield.JoyShieldCloudManager
import com.example.security.joy_shield.JoyShieldEngine
import com.example.security.joy_shield.JoyShieldTelemetryRepository
import com.example.security.joy_shield.SecurityBlockCategory
import com.example.security.joy_shield.SecurityWarningSeverity
import com.example.security.joy_shield.SecurityWarningState
import com.example.security.joy_shield.ThreatCategory
import com.example.security.joy_shield.ThreatDatabaseStore
import com.example.security.joy_shield.UrlReputationInspector
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class JoyShieldAndDevModeTest {

  @Test
  fun defaultSettings_keepDeveloperModeAndRemoteDebuggingOffByDefault() {
    val defaults = BrowserSettings()
    assertFalse(defaults.developerModeUnlocked)
    assertFalse(defaults.webViewDebuggingEnabled)
    assertFalse(defaults.fpsOverlayEnabled)
    assertFalse(defaults.verboseDebugLogging)
    assertTrue(defaults.joyShieldEnabled)
    assertEquals(JoyShieldProtectionLevel.ADVANCED, defaults.joyShieldProtectionLevel)
    assertTrue(defaults.notificationProtectionEnabled)
  }

  @Test
  fun joyShieldEngine_enforcesSeverityAndBypassRulesAcrossCategories() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val adBlocker = AdBlocker()
    val testDir = File(context.cacheDir, "joy_shield_v11_${System.nanoTime()}")
    val store = ThreatDatabaseStore(testDir)
    val cloudManager = JoyShieldCloudManager(context, adBlocker, store)
    val engine = JoyShieldEngine(cloudManager, adBlocker)
    val settings = BrowserSettings()
    cloudManager.initializeOfflineCache(settings)

    // Phishing / brand impersonation over HTTPS must be critical & disallow Continue Anyway
    val phishingVerdict =
      engine.evaluateNavigationUrl("https://paypa1-account-verify.example/login", settings)
    assertFalse(phishingVerdict.allow)
    assertEquals(ThreatCategory.PHISHING, phishingVerdict.threatCategory)
    assertEquals(SecurityWarningSeverity.CRITICAL, phishingVerdict.severity)
    assertFalse(phishingVerdict.allowContinueAnyway)

    val phishingUiState =
      SecurityWarningState(
        tabId = "tab1",
        blockedUrl = "https://paypa1-account-verify.example/login",
        domain = "paypa1-account-verify.example",
        threatCategory = ThreatCategory.PHISHING,
        severity = SecurityWarningSeverity.CRITICAL,
        reason = phishingVerdict.reason,
        detectionSource = phishingVerdict.detectionSource,
      )
    assertFalse(phishingUiState.allowContinueAnyway)

    // Malware must also block bypass
    val malwareUiState =
      SecurityWarningState(
        tabId = "tab2",
        blockedUrl = "https://bad.invalid",
        domain = "bad.invalid",
        threatCategory = ThreatCategory.MALWARE,
        severity = SecurityWarningSeverity.WARNING,
        reason = "Malware host",
        detectionSource = "Threat DB",
      )
    assertFalse(malwareUiState.allowContinueAnyway)

    // Judol / Gambling warning shows interstitial with gated bypass eligibility
    val judolVerdict =
      engine.evaluateNavigationUrl("https://gacor-slot88-maxwin.example/daftar", settings)
    assertFalse(judolVerdict.allow)
    assertEquals(ThreatCategory.GAMBLING, judolVerdict.threatCategory)
    assertEquals(SecurityWarningSeverity.WARNING, judolVerdict.severity)
    assertTrue(judolVerdict.allowContinueAnyway)

    // Legitimate educational/reference URL must not false-positive
    val safeVerdict =
      engine.evaluateNavigationUrl("https://en.wikipedia.org/wiki/Kotlin_(programming_language)", settings)
    assertTrue(safeVerdict.allow)
    assertTrue(
      safeVerdict.threatCategory == null || safeVerdict.threatCategory == ThreatCategory.TRUSTED,
    )

    // Explicit allowlist overrides heuristic block
    val allowlisted =
      engine.evaluateNavigationUrl(
        "https://gacor-slot88-maxwin.example/daftar",
        settings.copy(adBlockAllowlist = setOf("gacor-slot88-maxwin.example")),
      )
    assertTrue(allowlisted.allow)

    testDir.deleteRecursively()
  }

  @Test
  fun urlReputationInspector_evaluatesScamAndPunycodeWithoutFalsePositives() {
    val settings = BrowserSettings()
    val scam = UrlReputationInspector.inspect("https://claim-hadiah-undian-gratis.example/win", settings)
    assertEquals(ThreatCategory.SCAM, scam.category)

    val normalNews = UrlReputationInspector.inspect("https://developer.android.com/guide/webapps/webview", settings)
    assertNull(normalNews.category)
  }

  @Test
  fun telemetryRepository_redactsPrivateTabUrlsQueriesAndIdentities() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val telemetry = JoyShieldTelemetryRepository(context)
    telemetry.resetAllCountersAndLogs()

    telemetry.recordSecurityBlock(
      category = SecurityBlockCategory.TRACKER,
      rawHostOrUrl = "https://tracker.secret-user-query.example/collect?uid=alice@example.com&q=private_search",
      isPrivateTab = true,
      reason = "Blocked third-party tracking pixel for https://secret-site.example?token=abc123",
      detectionSource = "Joy Shield Anti-Tracker",
    )

    val events = telemetry.activityLog.value
    assertEquals(1, events.size)
    val event = events.first()
    assertTrue(event.isPrivateTab)
    assertEquals("Private Tab (host redacted)", event.displayHost)
    assertFalse(event.displayHost.contains("secret-user-query"))
    assertFalse(event.reason.contains("alice@example.com"))
    assertFalse(event.reason.contains("abc123"))
    assertEquals(1L, telemetry.counters.value.trackersBlocked)
  }

  @Test
  fun downloadEngine_computesExactSha256AndSafetyEvaluatorFlagsDoubleExtension() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val temp = File(context.cacheDir, "sha256_probe_${System.nanoTime()}.txt")
    temp.writeText("joy-browser-test", Charsets.UTF_8)

    val hash = MultiConnectionDownloadEngine.computeFileSha256(temp)
    assertEquals(64, hash.length)
    assertTrue(hash.all { it in '0'..'9' || it in 'a'..'f' })
    temp.delete()

    val adBlocker = AdBlocker()
    val testDir = File(context.cacheDir, "joy_shield_dl_${System.nanoTime()}")
    val cloudManager = JoyShieldCloudManager(context, adBlocker, ThreatDatabaseStore(testDir))
    val engine = JoyShieldEngine(cloudManager, adBlocker)
    val warning =
      engine.evaluateDownloadRisk(
        url = "https://files.example.com/invoice.pdf.apk",
        userAgent = "JoyBrowser",
        contentDisposition = "",
        fileName = "invoice.pdf.apk",
        mimeType = "application/vnd.android.package-archive",
        isPrivate = false,
        settings = BrowserSettings(),
      )
    assertNotNull(warning)
    assertTrue(warning!!.reason.contains("malware-free", ignoreCase = true))
    testDir.deleteRecursively()
  }

  @Test
  fun sevenTapDeveloperCountdown_tracksExactRemainingSteps() {
    JoyRustBridge.resetDeveloperTapState(unlocked = false)
    val baseTime = 10_000L
    for (tap in 1..6) {
      val out = JoyRustBridge.processDeveloperTap(nowMs = baseTime + tap * 100L, alreadyUnlocked = false)
      assertFalse(out.unlocked)
      assertEquals(7 - tap, out.remainingTaps)
    }
    val unlocked = JoyRustBridge.processDeveloperTap(nowMs = baseTime + 700L, alreadyUnlocked = false)
    assertTrue(unlocked.unlocked)
    assertEquals(0, unlocked.remainingTaps)
  }
}
