package com.example.security.joy_shield

import android.content.Context
import com.example.BuildConfig
import com.example.firebase.FirebaseAuthManager
import com.example.firebase.FirebaseInitializer
import com.example.firebase.FirestoreErrorHandler
import com.example.firebase.OperationType
import com.google.firebase.firestore.FieldValue
import com.google.firebase.functions.FirebaseFunctions
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class ThreatReportManager(
  private val context: Context,
  private val authManager: FirebaseAuthManager,
) {
  private val submissionTimestamps = ConcurrentLinkedQueue<Long>()
  @Volatile private var lastSubmissionMs = 0L

  suspend fun submitThreatReport(
    rawUrlOrHost: String,
    categoryKey: String,
    reason: String,
  ): Result<String> {
    val uid = authManager.currentUidOrNull()
      ?: return Result.failure(IllegalStateException("Sign in via Joy Cloud to submit verified threat reports"))

    val normalizedHost = ThreatSignatureVerifier.normalizeDomainOrNull(rawUrlOrHost)
      ?: return Result.failure(IllegalArgumentException("Invalid domain host"))

    val safeReason = reason.trim().replace(Regex("[<>]"), "").take(400)
    if (safeReason.length < 4) {
      return Result.failure(IllegalArgumentException("Please provide a short reason (at least 4 characters)"))
    }

    val cleanCategory = categoryKey.lowercase().trim()
    if (cleanCategory !in ALLOWED_CATEGORIES) {
      return Result.failure(IllegalArgumentException("Unsupported threat category"))
    }

    val now = System.currentTimeMillis()
    if (now - lastSubmissionMs < COOLDOWN_MS) {
      return Result.failure(IllegalStateException("Please wait 30 seconds between threat reports"))
    }
    while (submissionTimestamps.peek()?.let { now - it > ONE_HOUR_MS } == true) {
      submissionTimestamps.poll()
    }
    if (submissionTimestamps.size >= MAX_REPORTS_PER_HOUR) {
      return Result.failure(IllegalStateException("Hourly report rate limit reached (10/hr)"))
    }

    if (!FirebaseInitializer.isOnline(context)) {
      return Result.failure(IllegalStateException("Cannot submit report while offline"))
    }

    val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(20)}"
    // Validate with Cloud Function if deployed; fall back gracefully to Firestore rule enforcement
    runCatching {
      withTimeoutOrNull(4_000L) {
        FirebaseFunctions.getInstance()
          .getHttpsCallable("validateThreatReport")
          .call(
            mapOf(
              "reportedHost" to normalizedHost,
              "category" to cleanCategory,
              "reason" to safeReason,
            ),
          )
          .await()
      }
    }

    val path = "security_reports/$reportId"
    return try {
      val db = FirebaseInitializer.getNamedFirestore(context)
      db.document(path).set(
        mapOf(
          "reportId" to reportId,
          "reporterUid" to uid,
          "reportedHost" to normalizedHost,
          "category" to cleanCategory,
          "reason" to safeReason,
          "clientVersion" to BuildConfig.VERSION_NAME,
          "status" to "pending",
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      ).await()

      lastSubmissionMs = now
      submissionTimestamps.add(now)
      Result.success(reportId)
    } catch (e: Exception) {
      Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path))
    }
  }

  companion object {
    private const val COOLDOWN_MS = 30_000L
    private const val ONE_HOUR_MS = 3_600_000L
    private const val MAX_REPORTS_PER_HOUR = 10
    val ALLOWED_CATEGORIES = setOf(
      "malware",
      "phishing",
      "scam",
      "gambling",
      "redirect",
      "ad",
      "tracker",
      "download",
    )
  }
}
