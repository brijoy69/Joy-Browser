package com.example.security.joy_shield

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import android.util.Base64

data class ThreatBundlePayload(
  val category: String,
  val version: Int,
  val domains: List<String>,
  val removedDomains: List<String> = emptyList(),
  val expectedSha256: String,
  val signatureBase64: String,
)

sealed class VerificationResult {
  data class Valid(val computedSha256: String) : VerificationResult()
  data class Invalid(val reason: String) : VerificationResult()
}

object ThreatSignatureVerifier {
  /**
   * Embedded ECDSA P-256 X.509 SPKI public key used exclusively to verify signed Threat Intelligence
   * bundles published by the backend. Private signing keys never ship inside the client APK.
   */
  const val DEFAULT_PUBLIC_KEY_SPKI_BASE64 =
    "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEyp85jZQQi07sMYvoteDXv/ucFVTA3VWuzQyR3pfRmwQPtUwTTTa92wCTRjRLe2NncyG/g98bAJpGxfC9ZTud5Q=="

  fun normalizeDomainOrNull(raw: String): String? {
    val clean = raw
      .trim()
      .lowercase()
      .removePrefix("https://")
      .removePrefix("http://")
      .substringBefore('/')
      .substringBefore('?')
      .substringBefore(':')
      .removePrefix("www.")
      .trim('.')
    if (clean.isBlank() || clean.length > 253) return null
    if (clean.any { it.isWhitespace() || it == '@' || it == '&' || it == '=' }) return null
    if (!clean.contains('.')) return null
    return clean
  }

  fun computeCanonicalPayload(
    category: String,
    version: Int,
    domains: List<String>,
  ): String {
    val sortedUnique = domains.mapNotNull { normalizeDomainOrNull(it) }.distinct().sorted()
    return "$category|$version|${sortedUnique.joinToString(",")}"
  }

  fun sha256Hex(input: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
  }

  fun verifyBundle(
    bundle: ThreatBundlePayload,
    publicKeySpkiBase64: String = DEFAULT_PUBLIC_KEY_SPKI_BASE64,
  ): VerificationResult {
    if (bundle.version <= 0 || bundle.category.isBlank()) {
      return VerificationResult.Invalid("Invalid bundle metadata")
    }
    if (bundle.expectedSha256.isBlank() || bundle.signatureBase64.isBlank()) {
      return VerificationResult.Invalid("Missing checksum or cryptographic signature")
    }

    val canonical = computeCanonicalPayload(bundle.category, bundle.version, bundle.domains)
    val computedHash = sha256Hex(canonical)
    if (!computedHash.equals(bundle.expectedSha256.trim(), ignoreCase = true)) {
      return VerificationResult.Invalid("SHA-256 checksum mismatch")
    }

    val signatureValid = verifyEcdsaSignature(
      canonicalPayload = canonical,
      signatureBase64 = bundle.signatureBase64,
      publicKeySpkiBase64 = publicKeySpkiBase64,
    )
    return if (signatureValid) {
      VerificationResult.Valid(computedHash)
    } else {
      VerificationResult.Invalid("ECDSA signature verification failed")
    }
  }

  private fun verifyEcdsaSignature(
    canonicalPayload: String,
    signatureBase64: String,
    publicKeySpkiBase64: String,
  ): Boolean {
    return runCatching {
      val keyBytes = Base64.decode(publicKeySpkiBase64.trim(), Base64.DEFAULT)
      val sigBytes = Base64.decode(signatureBase64.trim(), Base64.DEFAULT)
      val publicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(keyBytes))
      val verifier = Signature.getInstance("SHA256withECDSA")
      verifier.initVerify(publicKey)
      verifier.update(canonicalPayload.toByteArray(Charsets.UTF_8))
      verifier.verify(sigBytes)
    }.getOrDefault(false)
  }
}
