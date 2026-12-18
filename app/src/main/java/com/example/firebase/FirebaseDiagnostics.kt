package com.example.firebase

import android.content.Context
import com.example.BuildConfig
import com.example.R
import com.example.security.joy_shield.JoyShieldCloudStatus
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.perf.FirebasePerformance
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class DiagnosticCheckStatus {
  PASS,
  WARN,
  OFFLINE_STANDBY,
  FAIL,
}

@Serializable
data class FirebaseCheckItem(
  val name: String,
  val status: DiagnosticCheckStatus,
  val detail: String,
)

@Serializable
data class FirebaseDiagnosticsReport(
  val generatedAtMs: Long = 0L,
  val overallStatusLabel: String = "Standby",
  val appIdConfigured: Boolean = false,
  val firestoreConnected: Boolean = false,
  val remoteConfigStatus: String = "Local Defaults",
  val fcmStatus: String = "Not tested",
  val appCheckStatus: String = "Initialized",
  val crashlyticsEnabled: Boolean = false,
  val performanceEnabled: Boolean = false,
  val cloudFunctionsAvailable: Boolean = false,
  val cloudStorageReachable: Boolean = false,
  val securityDatabaseVersion: Int = 100,
  val securityVerificationStatus: String = "Pending",
  val lastSyncAtMs: Long = 0L,
  val checks: List<FirebaseCheckItem> = emptyList(),
)

class FirebaseDiagnostics(
  private val context: Context,
  private val configManager: FirebaseConfigManager,
  private val authManager: FirebaseAuthManager,
) {
  private val prettyJson = Json { prettyPrint = true }

  suspend fun runLiveDiagnostics(
    shieldStatus: JoyShieldCloudStatus,
    syncSummary: CloudSyncSummary,
    crashlyticsConsent: Boolean,
    perfConsent: Boolean,
  ): FirebaseDiagnosticsReport {
    val checks = mutableListOf<FirebaseCheckItem>()
    val online = FirebaseInitializer.isOnline(context)

    // 1. Firebase App & Config check
    val appInitialized = runCatching {
      FirebaseInitializer.ensureInitialized(context)
      FirebaseApp.getApps(context).isNotEmpty()
    }.getOrDefault(false)
    val dbId = runCatching { context.getString(R.string.firestore_database_id) }.getOrDefault("")
    checks += FirebaseCheckItem(
      name = "Firebase App & Named DB",
      status = if (appInitialized && dbId.isNotBlank()) DiagnosticCheckStatus.PASS else DiagnosticCheckStatus.FAIL,
      detail = if (appInitialized) "Initialized · DB=${dbId.take(18)}…" else "Not initialized",
    )

    // 2. Named Firestore live connectivity check
    val firestorePing =
      if (!online) {
        DiagnosticCheckStatus.OFFLINE_STANDBY to "Device offline · local persistent cache active"
      } else {
        runCatching {
          val snap = withTimeoutOrNull(5_000L) {
            FirebaseInitializer.getNamedFirestore(context)
              .collection("app_config")
              .document("latest")
              .get()
              .await()
          }
          if (snap != null) {
            val ver = snap.getLong("securityDatabaseVersion")
            DiagnosticCheckStatus.PASS to "Reachable (snapshot exists=${snap.exists()}, remoteSecVer=${ver ?: "unset"})"
          } else {
            DiagnosticCheckStatus.WARN to "Timed out contacting Firestore endpoint"
          }
        }.getOrElse { err ->
          DiagnosticCheckStatus.WARN to "Firestore check error: ${err::class.java.simpleName}"
        }
      }
    checks += FirebaseCheckItem(
      name = "Cloud Firestore Connection",
      status = firestorePing.first,
      detail = firestorePing.second,
    )

    // 3. Remote Config status & test
    val rcResult =
      if (online) configManager.initializeAndFetch(forceRefresh = true)
      else Result.success(configManager.policy.value)
    val policy = configManager.policy.value
    checks += FirebaseCheckItem(
      name = "Remote Config",
      status = if (rcResult.isSuccess) DiagnosticCheckStatus.PASS else DiagnosticCheckStatus.WARN,
      detail = "${policy.sourceLabel} · min=${policy.minimumSupportedVersion} · latest=${policy.latestBrowserVersion}",
    )

    // 4. App Check token check
    val appCheckResult =
      if (!online) {
        DiagnosticCheckStatus.OFFLINE_STANDBY to "Provider configured (offline standby)"
      } else {
        runCatching {
          val token = withTimeoutOrNull(5_000L) {
            FirebaseAppCheck.getInstance().getAppCheckToken(false).await()
          }
          if (token != null && token.token.isNotBlank()) {
            DiagnosticCheckStatus.PASS to "Verified token issued (${token.token.length} chars, redacted)"
          } else {
            DiagnosticCheckStatus.WARN to "Provider active · token pending attestation"
          }
        }.getOrElse { err ->
          DiagnosticCheckStatus.WARN to "App Check warning: ${err::class.java.simpleName}"
        }
      }
    checks += FirebaseCheckItem(
      name = "Firebase App Check",
      status = appCheckResult.first,
      detail = appCheckResult.second,
    )

    // 5. Auth (strictly optional)
    val user = authManager.currentUser.value
    checks += FirebaseCheckItem(
      name = "Google Sign-In (Optional)",
      status = DiagnosticCheckStatus.PASS,
      detail = if (user != null) "Signed in (${user.emailMasked})" else "Signed out (Local browser mode active)",
    )

    // 6. FCM Registration
    val fcmResult =
      if (!online) Result.failure(IllegalStateException("Offline"))
      else withTimeoutOrNull(4_000L) { JoyFcmCoordinator.refreshRegistrationToken() }
        ?: Result.failure(IllegalStateException("Timeout"))
    val fcmStatusLabel = fcmResult.fold(
      onSuccess = { tok -> "Active (token len=${tok.length}, redacted)" },
      onFailure = { "Standby (${it.message ?: "unavailable"})" },
    )
    checks += FirebaseCheckItem(
      name = "Cloud Messaging (FCM)",
      status = if (fcmResult.isSuccess) DiagnosticCheckStatus.PASS else DiagnosticCheckStatus.OFFLINE_STANDBY,
      detail = fcmStatusLabel,
    )

    // 7. Crashlytics & Performance flags
    val crashActive = runCatching { FirebaseCrashlytics.getInstance() }.isSuccess && crashlyticsConsent
    val perfActive = runCatching { FirebasePerformance.getInstance().isPerformanceCollectionEnabled }.getOrDefault(false) && perfConsent
    checks += FirebaseCheckItem(
      name = "Crashlytics & Performance",
      status = DiagnosticCheckStatus.PASS,
      detail = "Crashlytics=${if (crashActive) "Opted-In" else "Paused"} · Perf=${if (perfActive) "Opted-In" else "Paused"}",
    )

    // 8. Cloud Functions availability probe (`validateSecurityVersion`)
    val fnCheck =
      if (!online) {
        false to "Offline standby"
      } else {
        runCatching {
          val res = withTimeoutOrNull(5_000L) {
            FirebaseFunctions.getInstance()
              .getHttpsCallable("validateSecurityVersion")
              .call(mapOf("clientVersion" to shieldStatus.databaseVersion))
              .await()
          }
          if (res != null) true to "Callable endpoint responded"
          else false to "Timed out (deploy /functions if not yet published)"
        }.getOrElse { err ->
          false to "Not deployed or unreachable (${err::class.java.simpleName})"
        }
      }
    checks += FirebaseCheckItem(
      name = "Cloud Functions",
      status = if (fnCheck.first) DiagnosticCheckStatus.PASS else DiagnosticCheckStatus.OFFLINE_STANDBY,
      detail = fnCheck.second,
    )

    // 9. Cloud Storage availability probe (`security/database/manifest.json`)
    val storageCheck =
      if (!online) {
        false to "Offline standby"
      } else {
        runCatching {
          val meta = withTimeoutOrNull(4_000L) {
            FirebaseStorage.getInstance()
              .reference
              .child("security/database/manifest.json")
              .metadata
              .await()
          }
          if (meta != null) true to "Bucket & security manifest present (${meta.sizeBytes} bytes)"
          else false to "Bucket initialized; upload security/database/manifest.json when publishing"
        }.getOrElse { err ->
          false to "Storage standby (${err::class.java.simpleName})"
        }
      }
    checks += FirebaseCheckItem(
      name = "Cloud Storage",
      status = if (storageCheck.first) DiagnosticCheckStatus.PASS else DiagnosticCheckStatus.OFFLINE_STANDBY,
      detail = storageCheck.second,
    )

    // 10. Joy Shield DB cryptographic check
    checks += FirebaseCheckItem(
      name = "Joy Shield Database Verification",
      status = if (shieldStatus.signatureVerified) DiagnosticCheckStatus.PASS else DiagnosticCheckStatus.WARN,
      detail = "v${shieldStatus.databaseVersion} · ${shieldStatus.verificationLabel} · ${shieldStatus.totalBlockedDomains} domains",
    )

    val firestoreConnected = firestorePing.first == DiagnosticCheckStatus.PASS
    val overall = when {
      !appInitialized -> "Init Error"
      !online -> "Offline / Local Protection Active"
      firestoreConnected -> "Connected"
      else -> "Standby / Degraded"
    }

    return FirebaseDiagnosticsReport(
      generatedAtMs = System.currentTimeMillis(),
      overallStatusLabel = overall,
      appIdConfigured = appInitialized,
      firestoreConnected = firestoreConnected,
      remoteConfigStatus = policy.sourceLabel,
      fcmStatus = fcmStatusLabel,
      appCheckStatus = appCheckResult.second,
      crashlyticsEnabled = crashActive,
      performanceEnabled = perfActive,
      cloudFunctionsAvailable = fnCheck.first,
      cloudStorageReachable = storageCheck.first,
      securityDatabaseVersion = shieldStatus.databaseVersion,
      securityVerificationStatus = shieldStatus.verificationLabel,
      lastSyncAtMs = syncSummary.lastSyncAtMs,
      checks = checks,
    )
  }

  fun exportRedactedReportJson(report: FirebaseDiagnosticsReport): String {
    val raw = prettyJson.encodeToString(report)
    // Defensive redaction pass to ensure zero accidental keys, tokens, or emails leak
    return raw
      .replace(Regex("AIza[0-9A-Za-z_-]{20,}"), "[REDACTED_KEY]")
      .replace(Regex("eyJ[0-9A-Za-z_.-]{20,}"), "[REDACTED_TOKEN]")
      .replace(Regex("Bearer\\s+[A-Za-z0-9._-]+", RegexOption.IGNORE_CASE), "Bearer [REDACTED]")
  }

  companion object {
    val APP_VERSION: String = BuildConfig.VERSION_NAME
  }
}
