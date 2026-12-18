package com.example.firebase

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class RemoteBrowserPolicy(
  val joyShieldEnabled: Boolean = true,
  val antiJudolEnabled: Boolean = true,
  val antiScamEnabled: Boolean = true,
  val antiPhishingEnabled: Boolean = true,
  val adBlockEnabled: Boolean = true,
  val antiTrackerEnabled: Boolean = true,
  val antiPopupEnabled: Boolean = true,
  val antiRedirectEnabled: Boolean = true,
  val downloadProtectionEnabled: Boolean = true,
  val securityDatabaseVersion: Int = 100,
  val securityUpdateIntervalHours: Int = 12,
  val maintenanceMode: Boolean = false,
  val minimumSupportedVersion: String = "1.0",
  val latestBrowserVersion: String = BuildConfig.VERSION_NAME,
  val lastFetchedAtMs: Long = 0L,
  val sourceLabel: String = "Local Defaults",
)

class FirebaseConfigManager(private val context: Context) {

  private val _policy = MutableStateFlow(RemoteBrowserPolicy())
  val policy: StateFlow<RemoteBrowserPolicy> = _policy.asStateFlow()

  private var remoteConfig: FirebaseRemoteConfig? = null

  private val defaultValues: Map<String, Any> =
    mapOf(
      KEY_JOY_SHIELD_ENABLED to true,
      KEY_ANTI_JUDOL_ENABLED to true,
      KEY_ANTI_SCAM_ENABLED to true,
      KEY_ANTI_PHISHING_ENABLED to true,
      KEY_AD_BLOCK_ENABLED to true,
      KEY_ANTI_TRACKER_ENABLED to true,
      KEY_ANTI_POPUP_ENABLED to true,
      KEY_ANTI_REDIRECT_ENABLED to true,
      KEY_DOWNLOAD_PROTECTION_ENABLED to true,
      KEY_SECURITY_DB_VERSION to 100L,
      KEY_SECURITY_UPDATE_INTERVAL_HOURS to 12L,
      KEY_MAINTENANCE_MODE to false,
      KEY_MINIMUM_SUPPORTED_VERSION to "1.0",
      KEY_LATEST_BROWSER_VERSION to BuildConfig.VERSION_NAME,
    )

  suspend fun initializeAndFetch(forceRefresh: Boolean = false): Result<RemoteBrowserPolicy> {
    FirebaseInitializer.ensureInitialized(context)
    val rc = runCatching {
      remoteConfig ?: FirebaseRemoteConfig.getInstance().also { instance ->
        instance.setConfigSettingsAsync(
          remoteConfigSettings {
            minimumFetchIntervalInSeconds = if (BuildConfig.DEBUG) 300L else 3600L
          },
        )
        instance.setDefaultsAsync(defaultValues)
        remoteConfig = instance
      }
    }.getOrElse { err ->
      Log.w(TAG, "Remote Config initialization failed; preserving local defaults", err)
      return Result.failure(err)
    }

    // Apply currently cached/default values immediately without blocking
    applyValidatedConfig(rc, source = "Cached/Default")

    if (!FirebaseInitializer.isOnline(context)) {
      return Result.success(_policy.value)
    }

    return runCatching {
      val activated = withTimeoutOrNull(8_000L) {
        if (forceRefresh) rc.fetch(0L).await() else rc.fetchAndActivate().await()
        if (forceRefresh) rc.activate().await() else true
      } ?: false
      applyValidatedConfig(
        rc,
        source = if (activated) "Remote Config Active" else "Cached/Standby",
      )
      _policy.value
    }.onFailure { err ->
      Log.w(TAG, "Remote Config fetch failed; retaining local safety defaults", err)
    }
  }

  private fun applyValidatedConfig(rc: FirebaseRemoteConfig, source: String) {
    val validated = validatePolicyValues(
      joyShield = rc.getBoolean(KEY_JOY_SHIELD_ENABLED),
      antiJudol = rc.getBoolean(KEY_ANTI_JUDOL_ENABLED),
      antiScam = rc.getBoolean(KEY_ANTI_SCAM_ENABLED),
      antiPhishing = rc.getBoolean(KEY_ANTI_PHISHING_ENABLED),
      adBlock = rc.getBoolean(KEY_AD_BLOCK_ENABLED),
      antiTracker = rc.getBoolean(KEY_ANTI_TRACKER_ENABLED),
      antiPopup = rc.getBoolean(KEY_ANTI_POPUP_ENABLED),
      antiRedirect = rc.getBoolean(KEY_ANTI_REDIRECT_ENABLED),
      downloadProtection = rc.getBoolean(KEY_DOWNLOAD_PROTECTION_ENABLED),
      dbVersion = rc.getLong(KEY_SECURITY_DB_VERSION).toInt(),
      intervalHours = rc.getLong(KEY_SECURITY_UPDATE_INTERVAL_HOURS).toInt(),
      maintenanceMode = rc.getBoolean(KEY_MAINTENANCE_MODE),
      minSupported = rc.getString(KEY_MINIMUM_SUPPORTED_VERSION),
      latestVersion = rc.getString(KEY_LATEST_BROWSER_VERSION),
      source = source,
    )
    _policy.value = validated
  }

  companion object {
    private const val TAG = "FirebaseConfigManager"

    const val KEY_JOY_SHIELD_ENABLED = "joy_shield_enabled"
    const val KEY_ANTI_JUDOL_ENABLED = "anti_judol_enabled"
    const val KEY_ANTI_SCAM_ENABLED = "anti_scam_enabled"
    const val KEY_ANTI_PHISHING_ENABLED = "anti_phishing_enabled"
    const val KEY_AD_BLOCK_ENABLED = "ad_block_enabled"
    const val KEY_ANTI_TRACKER_ENABLED = "anti_tracker_enabled"
    const val KEY_ANTI_POPUP_ENABLED = "anti_popup_enabled"
    const val KEY_ANTI_REDIRECT_ENABLED = "anti_redirect_enabled"
    const val KEY_DOWNLOAD_PROTECTION_ENABLED = "download_protection_enabled"
    const val KEY_SECURITY_DB_VERSION = "security_database_version"
    const val KEY_SECURITY_UPDATE_INTERVAL_HOURS = "security_update_interval_hours"
    const val KEY_MAINTENANCE_MODE = "maintenance_mode"
    const val KEY_MINIMUM_SUPPORTED_VERSION = "minimum_supported_version"
    const val KEY_LATEST_BROWSER_VERSION = "latest_browser_version"

    /**
     * Validates remote parameters before applying so compromised or malformed values
     * cannot silently disable critical local security protections or set unsafe intervals.
     */
    fun validatePolicyValues(
      joyShield: Boolean,
      antiJudol: Boolean,
      antiScam: Boolean,
      antiPhishing: Boolean,
      adBlock: Boolean,
      antiTracker: Boolean,
      antiPopup: Boolean,
      antiRedirect: Boolean,
      downloadProtection: Boolean,
      dbVersion: Int,
      intervalHours: Int,
      maintenanceMode: Boolean,
      minSupported: String,
      latestVersion: String,
      source: String,
    ): RemoteBrowserPolicy {
      val safeDbVersion = dbVersion.coerceIn(100, 99_999_999)
      val safeInterval = intervalHours.coerceIn(1, 168)
      val cleanMin = minSupported.trim().takeIf { it.isNotBlank() && it.length <= 24 } ?: "1.0"
      val cleanLatest = latestVersion.trim().takeIf { it.isNotBlank() && it.length <= 24 } ?: BuildConfig.VERSION_NAME
      return RemoteBrowserPolicy(
        joyShieldEnabled = joyShield,
        antiJudolEnabled = antiJudol,
        antiScamEnabled = antiScam,
        antiPhishingEnabled = antiPhishing,
        adBlockEnabled = adBlock,
        antiTrackerEnabled = antiTracker,
        antiPopupEnabled = antiPopup,
        antiRedirectEnabled = antiRedirect,
        downloadProtectionEnabled = downloadProtection,
        securityDatabaseVersion = safeDbVersion,
        securityUpdateIntervalHours = safeInterval,
        maintenanceMode = maintenanceMode,
        minimumSupportedVersion = cleanMin,
        latestBrowserVersion = cleanLatest,
        lastFetchedAtMs = System.currentTimeMillis(),
        sourceLabel = source,
      )
    }
  }
}
