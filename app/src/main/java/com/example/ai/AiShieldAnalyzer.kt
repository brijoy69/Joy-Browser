package com.example.ai

import android.util.Log
import com.example.dns.AdBlocker
import com.example.dns.CosmeticFilterEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class AiShieldResult(
  val summary: String,
  val threatLevel: String,
  val domainsToBlock: List<String>,
  val cssSelectorsToHide: List<String>,
  val recommendedAction: String,
)

sealed interface AiShieldUiState {
  data object Idle : AiShieldUiState
  data object Scanning : AiShieldUiState
  data class Success(
    val result: AiShieldResult,
    val appliedDomainsCount: Int,
    val appliedSelectorsCount: Int,
  ) : AiShieldUiState

  data class Error(val message: String) : AiShieldUiState
}

class AiShieldAnalyzer {

  private val shieldSchema =
    Schema.obj(
      properties =
        mapOf(
          "summary" to Schema.string(description = "Concise 1-2 sentence explanation of ad/tracker findings on the page"),
          "threatLevel" to
            Schema.enumeration(
              values = listOf("CLEAN", "LOW", "MEDIUM", "HIGH"),
              description = "Severity of stubborn ads, popunders, or deceptive overlays detected",
            ),
          "domainsToBlock" to
            Schema.array(
              items = Schema.string(),
              description = "Third-party ad, popunder, or tracker hostnames/domains observed in scripts/iframes/links to block (never include the site's own main domain or core CDNs)",
            ),
          "cssSelectorsToHide" to
            Schema.array(
              items = Schema.string(),
              description = "Specific valid CSS selectors for annoying ad banners, floating overlays, or popup wrappers to hide immediately (never use broad tags like body, html, div, main, article)",
            ),
          "recommendedAction" to Schema.string(description = "Short recommendation for the user"),
        ),
    )

  private val systemInstructionContent =
    content {
      text(
        "You are Joy Shield AI, an ad-blocking and anti-popup security analyst inside Joy Browser. " +
          "Analyze DOM telemetry (external scripts, iframes, floating/sticky elements, and suspicious links) " +
          "plus any user instruction. Identify stubborn ad networks, popunders, betting/spam banners, " +
          "fake close overlays, and sticky ad containers. " +
          "Rules: (1) NEVER block the visited page's own host/root domain or legitimate asset CDNs (google.com, gstatic.com, googleapis.com, cloudflare.com, jsdelivr.net, unpkg.com, jquery.com, youtube.com). " +
          "(2) Return specific CSS selectors (IDs, classes, attribute selectors) — NEVER broad selectors like div, a, img, body, html, main, section, or *. " +
          "(3) Respect the user's language in summary and recommendedAction (Indonesian if requested in Indonesian).",
      )
    }

  private fun createConfig(level: ThinkingLevel) =
    generationConfig {
      responseMimeType = "application/json"
      responseSchema = shieldSchema
      maxOutputTokens = 4096
      thinkingConfig = thinkingConfig {
        thinkingLevel = level
      }
    }

  private val primaryModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-4-hydrogen",
      generationConfig = createConfig(ThinkingLevel.LOW),
      systemInstruction = systemInstructionContent,
    )
  }

  private val fallbackModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.5-flash-lite",
      generationConfig = createConfig(ThinkingLevel.MINIMAL),
      systemInstruction = systemInstructionContent,
    )
  }

  suspend fun analyzePage(
    telemetryJson: String,
    userInstruction: String?,
    pageHost: String?,
  ): AiShieldResult {
    val cleanInstruction = userInstruction?.trim().orEmpty()
    val prompt =
      buildString {
        appendLine("Analyze this webpage telemetry and generate precision ad-blocking rules.")
        if (!pageHost.isNullOrBlank()) {
          appendLine("Visited page host (DO NOT block this host): $pageHost")
        }
        if (cleanInstruction.isNotBlank()) {
          appendLine("User instruction: $cleanInstruction")
        } else {
          appendLine("User instruction: Block stubborn ads, floating banners, popunders, redirect traps, and spam overlays.")
        }
        appendLine("Telemetry JSON:")
        appendLine(telemetryJson.take(12_000))
      }

    val rawJson =
      runWithFallback { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            buffer.append(delta)
          }
        }
        buffer.toString()
      }

    if (rawJson.isBlank()) {
      throw IllegalStateException("AI Shield returned an empty response.")
    }

    val parsed = JSONObject(rawJson)
    val summary = parsed.optString("summary", "Analysis complete.")
    val threatLevel = parsed.optString("threatLevel", "LOW")
    val recommendedAction = parsed.optString("recommendedAction", "")

    val domainsArr = parsed.optJSONArray("domainsToBlock")
    val rawDomains =
      if (domainsArr != null) {
        (0 until domainsArr.length()).map { domainsArr.optString(it) }
      } else emptyList()

    val selectorsArr = parsed.optJSONArray("cssSelectorsToHide")
    val rawSelectors =
      if (selectorsArr != null) {
        (0 until selectorsArr.length()).map { selectorsArr.optString(it) }
      } else emptyList()

    val safePageHost = pageHost?.let { AdBlocker.normalizeDomain(it) }?.takeIf { it.isNotBlank() }
    val safeDomains =
      rawDomains
        .map { AdBlocker.normalizeDomain(it) }
        .filter { dom ->
          dom.contains('.') &&
            dom.length in 4..120 &&
            !isProtectedCoreDomain(dom) &&
            (safePageHost == null || (dom != safePageHost && !safePageHost.endsWith(".$dom")))
        }
        .distinct()
        .take(25)

    val safeSelectors =
      CosmeticFilterEngine.sanitizeCssSelectors(rawSelectors)
        .take(25)

    return AiShieldResult(
      summary = summary,
      threatLevel = threatLevel,
      domainsToBlock = safeDomains,
      cssSelectorsToHide = safeSelectors,
      recommendedAction = recommendedAction,
    )
  }

  private fun isProtectedCoreDomain(domain: String): Boolean {
    return PROTECTED_CORE_DOMAINS.any { core -> domain == core || domain.endsWith(".$core") }
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
  }

  companion object {
    private const val TAG = "AiShieldAnalyzer"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES =
      listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded",
      )

    private val PROTECTED_CORE_DOMAINS =
      setOf(
        "google.com",
        "gstatic.com",
        "googleapis.com",
        "googleusercontent.com",
        "youtube.com",
        "youtu.be",
        "ytimg.com",
        "cloudflare.com",
        "cdnjs.cloudflare.com",
        "jsdelivr.net",
        "unpkg.com",
        "jquery.com",
        "github.com",
        "githubusercontent.com",
        "w3.org",
      )
  }
}
