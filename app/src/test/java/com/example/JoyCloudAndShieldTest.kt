package com.example

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.BrowserSettings
import com.example.dns.AdBlocker
import com.example.firebase.DiagnosticCheckStatus
import com.example.firebase.FirebaseAuthManager
import com.example.firebase.FirebaseCheckItem
import com.example.firebase.FirebaseConfigManager
import com.example.firebase.FirebaseDiagnostics
import com.example.firebase.FirebaseDiagnosticsReport
import com.example.security.joy_shield.JoyShieldCloudManager
import com.example.security.joy_shield.JoyShieldEngine
import com.example.security.joy_shield.ThreatBundlePayload
import com.example.security.joy_shield.ThreatCategory
import com.example.security.joy_shield.ThreatDatabaseStore
import com.example.security.joy_shield.ThreatSignatureVerifier
import com.example.security.joy_shield.ThreatUpdateManager
import com.example.security.joy_shield.VerificationResult
import java.io.File
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class JoyCloudAndShieldTest {

  private fun generateEcdsaTestKeyPair(): Pair<String, PrivateKey> {
    val gen = KeyPairGenerator.getInstance("EC")
    gen.initialize(ECGenParameterSpec("secp256r1"))
    val pair = gen.generateKeyPair()
    val pubBase64 = Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP)
    return pubBase64 to pair.private
  }

  private fun signCanonical(payload: String, privateKey: PrivateKey): String {
    val sig = Signature.getInstance("SHA256withECDSA")
    sig.initSign(privateKey)
    sig.update(payload.toByteArray(Charsets.UTF_8))
    return Base64.encodeToString(sig.sign(), Base64.NO_WRAP)
  }

  @Test
  fun threatSignatureVerifier_acceptsValidSignatureAndRejectsTampering() {
    val (pubBase64, privateKey) = generateEcdsaTestKeyPair()
    val domains = listOf("evil-phish.example", "fake-wallet.example")
    val canonical = ThreatSignatureVerifier.computeCanonicalPayload("phishing_domains", 150, domains)
    val sha256 = ThreatSignatureVerifier.sha256Hex(canonical)
    val signature = signCanonical(canonical, privateKey)

    val validPayload = ThreatBundlePayload(
      category = "phishing_domains",
      version = 150,
      domains = domains,
      expectedSha256 = sha256,
      signatureBase64 = signature,
    )
    assertTrue(ThreatSignatureVerifier.verifyBundle(validPayload, pubBase64) is VerificationResult.Valid)

    val tamperedPayload = validPayload.copy(domains = listOf("evil-phish.example", "attacker-injected.example"))
    assertTrue(ThreatSignatureVerifier.verifyBundle(tamperedPayload, pubBase64) is VerificationResult.Invalid)

    val wrongSignature = validPayload.copy(signatureBase64 = Base64.encodeToString("bad-sig".toByteArray(), Base64.NO_WRAP))
    assertTrue(ThreatSignatureVerifier.verifyBundle(wrongSignature, pubBase64) is VerificationResult.Invalid)
  }

  @Test
  fun threatUpdateManager_performsAtomicSwapAndRollsBackOnCorruptUpdate() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val testDir = File(context.cacheDir, "joy_shield_test_${System.nanoTime()}")
    val store = ThreatDatabaseStore(testDir)
    val (pubBase64, privateKey) = generateEcdsaTestKeyPair()
    val updateManager = ThreatUpdateManager(context, store, pubBase64)

    val initial = store.loadActiveOrDefault()
    assertEquals(100, initial.version)
    assertTrue(store.saveAtomically(initial))

    // Valid incremental update to v150
    val newDomains = listOf("new-judol-site.invalid", "slot-spin-scam.invalid")
    val canonical = ThreatSignatureVerifier.computeCanonicalPayload(ThreatCategory.GAMBLING.firestoreId, 150, newDomains)
    val validBundle = ThreatBundlePayload(
      category = ThreatCategory.GAMBLING.firestoreId,
      version = 150,
      domains = newDomains,
      expectedSha256 = ThreatSignatureVerifier.sha256Hex(canonical),
      signatureBase64 = signCanonical(canonical, privateKey),
    )

    val updatedRes = updateManager.applySignedBundle(initial, ThreatCategory.GAMBLING, validBundle)
    assertTrue(updatedRes.isSuccess)
    val v150 = updatedRes.getOrThrow()
    assertEquals(150, v150.version)
    assertTrue("new-judol-site.invalid" in v150.gamblingDomains)

    // Invalid signature v160 bundle must fail and roll back cleanly to v100 backup
    val badBundle = ThreatBundlePayload(
      category = ThreatCategory.MALWARE.firestoreId,
      version = 160,
      domains = listOf("google.com"),
      expectedSha256 = ThreatSignatureVerifier.sha256Hex("tampered"),
      signatureBase64 = "aW52YWxpZFNpZw==",
    )
    val failedRes = updateManager.applySignedBundle(v150, ThreatCategory.MALWARE, badBundle)
    assertTrue(failedRes.isFailure)
    val persistedAfterRollback = store.loadActiveOrDefault()
    assertFalse("google.com" in persistedAfterRollback.malwareDomains)

    testDir.deleteRecursively()
  }

  @Test
  fun joyShieldCloudManager_operatesOfflineAndHonorsCategoryFlags() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val adBlocker = AdBlocker()
    val testDir = File(context.cacheDir, "joy_shield_offline_${System.nanoTime()}")
    val store = ThreatDatabaseStore(testDir)
    val cloudManager = JoyShieldCloudManager(context, adBlocker, store)
    val engine = JoyShieldEngine(cloudManager, adBlocker)

    val settings = BrowserSettings(antiJudolEnabled = true, antiPhishingEnabled = true)
    cloudManager.initializeOfflineCache(settings)

    // Offline default classification works without internet or login
    val judolVerdict = engine.evaluateNavigationUrl("https://slot-gacor-maxwin.invalid/play", settings)
    assertFalse(judolVerdict.allow)
    assertEquals(ThreatCategory.GAMBLING, judolVerdict.threatCategory)

    val trustedVerdict = engine.evaluateNavigationUrl("https://developer.android.com/compose", settings)
    assertTrue(trustedVerdict.allow)

    // Respects disabled anti-judol toggle
    val relaxedSettings = settings.copy(antiJudolEnabled = false)
    assertNull(cloudManager.classifyHost("slot-gacor-maxwin.invalid", relaxedSettings))

    testDir.deleteRecursively()
  }

  @Test
  fun remoteConfigValidation_clampsUnsafeBounds() {
    val validated = FirebaseConfigManager.validatePolicyValues(
      joyShield = true,
      antiJudol = true,
      antiScam = true,
      antiPhishing = true,
      adBlock = true,
      antiTracker = true,
      antiPopup = true,
      antiRedirect = true,
      downloadProtection = true,
      dbVersion = -50,
      intervalHours = 9999,
      maintenanceMode = false,
      minSupported = "   ",
      latestVersion = "3.0.1",
      source = "Test",
    )
    assertEquals(100, validated.securityDatabaseVersion)
    assertEquals(168, validated.securityUpdateIntervalHours)
    assertEquals("1.0", validated.minimumSupportedVersion)
    assertEquals("3.0.1", validated.latestBrowserVersion)
  }

  @Test
  fun diagnosticsExport_redactsSensitiveKeysAndBearerTokens() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val cfg = FirebaseConfigManager(context)
    val auth = FirebaseAuthManager(context)
    val diagnostics = FirebaseDiagnostics(context, cfg, auth)

    val report = FirebaseDiagnosticsReport(
      generatedAtMs = 1000L,
      overallStatusLabel = "Connected",
      appIdConfigured = true,
      firestoreConnected = true,
      checks = listOf(
        FirebaseCheckItem(
          name = "Auth Probe",
          status = DiagnosticCheckStatus.PASS,
          detail = "key=AIzaSyDummyKey12345678901234567890 Bearer top_secret_bearer_token",
        ),
      ),
    )

    val exported = diagnostics.exportRedactedReportJson(report)
    assertFalse(exported.contains("AIzaSyDummyKey12345678901234567890"))
    assertFalse(exported.contains("top_secret_bearer_token"))
    assertTrue(exported.contains("[REDACTED_KEY]"))
    assertTrue(exported.contains("Bearer [REDACTED]"))
  }
}
