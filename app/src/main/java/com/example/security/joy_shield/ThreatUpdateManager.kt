package com.example.security.joy_shield

import android.content.Context
import android.util.Log
import com.example.firebase.FirebaseInitializer
import com.example.firebase.FirestoreErrorHandler
import com.example.firebase.OperationType
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class ThreatUpdateOutcome(
  val updated: Boolean,
  val appliedCategories: Int,
  val newVersion: Int,
  val verificationLabel: String,
  val rolledBack: Boolean = false,
  val errorMessage: String? = null,
)

class ThreatUpdateManager(
  private val context: Context,
  private val store: ThreatDatabaseStore,
  private val publicKeySpkiBase64: String = ThreatSignatureVerifier.DEFAULT_PUBLIC_KEY_SPKI_BASE64,
) {

  suspend fun checkAndApplyIncrementalUpdates(
    currentSnapshot: ThreatDatabaseSnapshot,
  ): ThreatUpdateOutcome {
    if (!FirebaseInitializer.isOnline(context)) {
      return ThreatUpdateOutcome(
        updated = false,
        appliedCategories = 0,
        newVersion = currentSnapshot.version,
        verificationLabel = "Offline Standby (v${currentSnapshot.version})",
      )
    }

    val db = runCatching { FirebaseInitializer.getNamedFirestore(context) }.getOrElse { err ->
      return ThreatUpdateOutcome(
        updated = false,
        appliedCategories = 0,
        newVersion = currentSnapshot.version,
        verificationLabel = "Local Core (v${currentSnapshot.version})",
        errorMessage = err.message,
      )
    }

    val manifestSnap = try {
      withTimeoutOrNull(6_000L) {
        db.collection("threat_intelligence").document("manifest").get().await()
      }
    } catch (e: Exception) {
      FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, "threat_intelligence/manifest")
      return ThreatUpdateOutcome(
        updated = false,
        appliedCategories = 0,
        newVersion = currentSnapshot.version,
        verificationLabel = "Update Check Deferred",
        errorMessage = e.message,
      )
    }

    if (manifestSnap == null || !manifestSnap.exists()) {
      return ThreatUpdateOutcome(
        updated = false,
        appliedCategories = 0,
        newVersion = currentSnapshot.version,
        verificationLabel = "Verified Local Core (No cloud delta published)",
      )
    }

    val remoteVersion = (manifestSnap.getLong("version") ?: 0L).toInt()
    val categoriesRaw = (manifestSnap.get("domains") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
    val manifestHash = manifestSnap.getString("sha256").orEmpty()
    val manifestSig = manifestSnap.getString("signature").orEmpty()

    if (remoteVersion <= currentSnapshot.version) {
      return ThreatUpdateOutcome(
        updated = false,
        appliedCategories = 0,
        newVersion = currentSnapshot.version,
        verificationLabel = "Up to date (v${currentSnapshot.version})",
      )
    }

    // Verify manifest authenticity first before fetching categories
    val manifestCheck = ThreatSignatureVerifier.verifyBundle(
      ThreatBundlePayload(
        category = "manifest",
        version = remoteVersion,
        domains = categoriesRaw,
        expectedSha256 = manifestHash,
        signatureBase64 = manifestSig,
      ),
      publicKeySpkiBase64 = publicKeySpkiBase64,
    )
    if (manifestCheck is VerificationResult.Invalid) {
      Log.w(TAG, "Threat manifest failed cryptographic verification: ${manifestCheck.reason}")
      return ThreatUpdateOutcome(
        updated = false,
        appliedCategories = 0,
        newVersion = currentSnapshot.version,
        verificationLabel = "Signature Verification Failed · Rolled Back",
        rolledBack = true,
        errorMessage = manifestCheck.reason,
      )
    }

    var workingSnapshot = currentSnapshot
    var appliedCount = 0

    for (cat in ThreatCategory.entries) {
      if (categoriesRaw.isNotEmpty() && cat.firestoreId !in categoriesRaw) continue
      val path = "threat_intelligence/${cat.firestoreId}"
      val doc = try {
        withTimeoutOrNull(5_000L) { db.document(path).get().await() }
      } catch (e: Exception) {
        FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, path)
        continue
      } ?: continue
      if (!doc.exists()) continue

      val bundleVersion = (doc.getLong("version") ?: 0L).toInt()
      if (bundleVersion <= currentSnapshot.version) continue

      val domains = (doc.get("domains") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
      val removed = (doc.get("removedDomains") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
      val sha256 = doc.getString("sha256").orEmpty()
      val sig = doc.getString("signature").orEmpty()

      val payload = ThreatBundlePayload(
        category = cat.firestoreId,
        version = bundleVersion,
        domains = domains,
        removedDomains = removed,
        expectedSha256 = sha256,
        signatureBase64 = sig,
      )

      when (val check = ThreatSignatureVerifier.verifyBundle(payload, publicKeySpkiBase64)) {
        is VerificationResult.Invalid -> {
          Log.w(TAG, "Category ${cat.firestoreId} failed verification (${check.reason}); rolling back")
          val rolledBack = store.rollbackToBackup() ?: currentSnapshot
          return ThreatUpdateOutcome(
            updated = false,
            appliedCategories = 0,
            newVersion = rolledBack.version,
            verificationLabel = "Integrity Rollback (${check.reason})",
            rolledBack = true,
            errorMessage = check.reason,
          )
        }
        is VerificationResult.Valid -> {
          val existingSet = workingSnapshot.domainsFor(cat)
          val normalizedAdded = domains.mapNotNull { ThreatSignatureVerifier.normalizeDomainOrNull(it) }.toSet()
          val normalizedRemoved = removed.mapNotNull { ThreatSignatureVerifier.normalizeDomainOrNull(it) }.toSet()
          val merged = (existingSet - normalizedRemoved) + normalizedAdded
          workingSnapshot = workingSnapshot.withUpdatedCategory(
            category = cat,
            domains = merged,
            newVersion = bundleVersion,
            sha256 = check.computedSha256,
            sourceLabel = "Joy Shield Cloud (Verified v$bundleVersion)",
            verified = true,
          )
          appliedCount++
        }
      }
    }

    if (appliedCount > 0) {
      val saved = store.saveAtomically(workingSnapshot)
      if (!saved) {
        val rolled = store.rollbackToBackup() ?: currentSnapshot
        return ThreatUpdateOutcome(
          updated = false,
          appliedCategories = 0,
          newVersion = rolled.version,
          verificationLabel = "Atomic Save Failed · Rolled Back",
          rolledBack = true,
          errorMessage = "Disk write failed",
        )
      }
    }

    return ThreatUpdateOutcome(
      updated = appliedCount > 0,
      appliedCategories = appliedCount,
      newVersion = workingSnapshot.version,
      verificationLabel = "Verified ECDSA+SHA256 (v${workingSnapshot.version})",
    )
  }

  /**
   * Direct programmatic application helper for signed bundles (supports atomic swap + rollback testing).
   */
  fun applySignedBundle(
    currentSnapshot: ThreatDatabaseSnapshot,
    category: ThreatCategory,
    bundle: ThreatBundlePayload,
  ): Result<ThreatDatabaseSnapshot> {
    val verification = ThreatSignatureVerifier.verifyBundle(bundle, publicKeySpkiBase64)
    if (verification is VerificationResult.Invalid) {
      store.rollbackToBackup()
      return Result.failure(SecurityException(verification.reason))
    }
    val valid = verification as VerificationResult.Valid
    val merged = (currentSnapshot.domainsFor(category) - bundle.removedDomains.mapNotNull {
      ThreatSignatureVerifier.normalizeDomainOrNull(it)
    }.toSet()) + bundle.domains.mapNotNull { ThreatSignatureVerifier.normalizeDomainOrNull(it) }.toSet()

    val updatedSnapshot = currentSnapshot.withUpdatedCategory(
      category = category,
      domains = merged,
      newVersion = bundle.version,
      sha256 = valid.computedSha256,
      sourceLabel = "Joy Shield Cloud (Verified v${bundle.version})",
      verified = true,
    )
    if (!store.saveAtomically(updatedSnapshot)) {
      store.rollbackToBackup()
      return Result.failure(IllegalStateException("Failed atomic threat DB swap"))
    }
    return Result.success(updatedSnapshot)
  }

  companion object {
    private const val TAG = "ThreatUpdateManager"
  }
}
