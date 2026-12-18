package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.perf.RefreshRateMode
import com.example.ui.theme.JoyThemeId
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.joySettingsDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "joy_browser_settings")

enum class JoyShieldProtectionLevel(val label: String, val summary: String) {
  STANDARD("Standard", "Essential malware, phishing, scam, judol & ad protection"),
  ADVANCED("Advanced (Default)", "Balanced ads, trackers, redirects, pop-ups & notification guard"),
  MAXIMUM("Maximum", "Strict script, redirect, pop-up & fingerprinting hardening (may affect some sites)"),
}

data class BrowserSettings(
  val themeId: JoyThemeId = JoyThemeId.SYSTEM_ADAPTIVE,
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val fontScale: Float = 1.0f,
  val webTextZoom: Int = 100,
  val showGreeting: Boolean = true,
  val showRecentBookmarks: Boolean = true,
  val showRecentlyVisited: Boolean = true,
  val searchSuggestionsEnabled: Boolean = true,
  val voiceSearchEnabled: Boolean = true,
  val doNotTrackEnabled: Boolean = true,
  val thirdPartyCookiesEnabled: Boolean = false,
  val dnsEnabled: Boolean = true,
  val dnsProviderId: String = "cloudflare",
  val customDohUrl: String = "",
  val adBlockEnabled: Boolean = true,
  val aggressiveAdBlockEnabled: Boolean = true,
  val strictMaxShieldEnabled: Boolean = true,
  val blockPopupsEnabled: Boolean = true,
  val aiShieldAutoScanEnabled: Boolean = false,
  val aiBlockedDomains: Set<String> = emptySet(),
  val aiCosmeticSelectors: Set<String> = emptySet(),
  val adBlockAllowlist: Set<String> = emptySet(),
  val customBlocklist: Set<String> = emptySet(),
  val autoClosePrivateOnLeave: Boolean = false,
  val autoClosePrivateInactivityMinutes: Int = 15,
  val closePrivateOnExit: Boolean = true,
  val openExternalLinksPrompt: Boolean = true,
  val defaultHomepageUrl: String = "joy://home",
  val savedStandardTabsJson: String = "",
  val ultraLightRamMode: Boolean = true,
  val autoSleepOnBackground: Boolean = true,
  val refreshRateMode: RefreshRateMode = RefreshRateMode.AUTO_ADAPTIVE,
  val eyeComfortEnabled: Boolean = false,
  val eyeComfortWarmth: Float = 0.25f,
  val downloadConnectionsMode: String = "AUTO",
  val maxConcurrentDownloads: Int = 2,
  val turboAccelerationEnabled: Boolean = true,
  val floatingToolboxEnabled: Boolean = true,
  val dataSaverEnabled: Boolean = false,
  val batterySaverEnabled: Boolean = false,
  val theaterModeEnabled: Boolean = false,
  val backgroundAudioEnabled: Boolean = true,
  val highContrastEnabled: Boolean = false,
  val reducedMotionEnabled: Boolean = false,
  val compactDensityEnabled: Boolean = false,
  val developerModeUnlocked: Boolean = false,
  val webViewDebuggingEnabled: Boolean = false,

  // Joy Cloud & Joy Shield Cloud Intelligence (Patch 1.2.0)
  val joyCloudSyncEnabled: Boolean = false,
  val joyCloudSyncBookmarks: Boolean = true,
  val joyCloudSyncSettings: Boolean = true,
  val joyCloudSyncShieldPrefs: Boolean = true,
  val crashlyticsEnabled: Boolean = true,
  val performanceMonitoringEnabled: Boolean = true,
  val notifySecurityAlerts: Boolean = true,
  val notifyBrowserUpdates: Boolean = true,
  val notifySystemAnnouncements: Boolean = true,
  val notifyAccountEvents: Boolean = false,
  val joyShieldAutoUpdateEnabled: Boolean = true,
  val antiJudolEnabled: Boolean = true,
  val antiScamEnabled: Boolean = true,
  val antiPhishingEnabled: Boolean = true,
  val antiTrackerEnabled: Boolean = true,
  val antiRedirectEnabled: Boolean = true,
  val downloadProtectionEnabled: Boolean = true,
  // Joy Shield 1.1.0 & Hidden Developer Options
  val joyShieldEnabled: Boolean = true,
  val joyShieldProtectionLevel: JoyShieldProtectionLevel = JoyShieldProtectionLevel.ADVANCED,
  val notificationProtectionEnabled: Boolean = true,
  val notificationAllowedSites: Set<String> = emptySet(),
  val thirdPartyScriptRestrictionEnabled: Boolean = false,
  val enhancedFingerprintingProtection: Boolean = false,
  val fpsOverlayEnabled: Boolean = false,
  val verboseDebugLogging: Boolean = false,
  val experimentalQuicHint: Boolean = false,
  val privateTabsLockEnabled: Boolean = false,
  val privateTabsPinHash: String = "",
)

class SettingsRepository(private val context: Context) {

  private object Keys {
    val THEME_ID = stringPreferencesKey("theme_id")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val FONT_SCALE = floatPreferencesKey("font_scale")
    val WEB_TEXT_ZOOM = intPreferencesKey("web_text_zoom")
    val SHOW_GREETING = booleanPreferencesKey("show_greeting")
    val SHOW_RECENT_BOOKMARKS = booleanPreferencesKey("show_recent_bookmarks")
    val SHOW_RECENTLY_VISITED = booleanPreferencesKey("show_recently_visited")
    val SEARCH_SUGGESTIONS = booleanPreferencesKey("search_suggestions")
    val VOICE_SEARCH = booleanPreferencesKey("voice_search")
    val DO_NOT_TRACK = booleanPreferencesKey("do_not_track")
    val THIRD_PARTY_COOKIES = booleanPreferencesKey("third_party_cookies")
    val DNS_ENABLED = booleanPreferencesKey("dns_enabled")
    val DNS_PROVIDER_ID = stringPreferencesKey("dns_provider_id")
    val CUSTOM_DOH_URL = stringPreferencesKey("custom_doh_url")
    val AD_BLOCK_ENABLED = booleanPreferencesKey("ad_block_enabled")
    val AGGRESSIVE_AD_BLOCK = booleanPreferencesKey("aggressive_ad_block")
    val STRICT_MAX_SHIELD = booleanPreferencesKey("strict_max_shield")
    val BLOCK_POPUPS = booleanPreferencesKey("block_popups")
    val AI_SHIELD_AUTO_SCAN = booleanPreferencesKey("ai_shield_auto_scan")
    val AI_BLOCKED_DOMAINS = stringSetPreferencesKey("ai_blocked_domains")
    val AI_COSMETIC_SELECTORS = stringSetPreferencesKey("ai_cosmetic_selectors")
    val AD_BLOCK_ALLOWLIST = stringSetPreferencesKey("ad_block_allowlist")
    val CUSTOM_BLOCKLIST = stringSetPreferencesKey("custom_blocklist")
    val AUTO_CLOSE_PRIVATE_ON_LEAVE = booleanPreferencesKey("auto_close_private_on_leave")
    val AUTO_CLOSE_PRIVATE_INACTIVITY_MIN = intPreferencesKey("auto_close_private_inactivity_min")
    val CLOSE_PRIVATE_ON_EXIT = booleanPreferencesKey("close_private_on_exit")
    val OPEN_EXTERNAL_LINKS_PROMPT = booleanPreferencesKey("open_external_links_prompt")
    val DEFAULT_HOMEPAGE_URL = stringPreferencesKey("default_homepage_url")
    val SAVED_STANDARD_TABS_JSON = stringPreferencesKey("saved_standard_tabs_json")
    val ULTRA_LIGHT_RAM_MODE = booleanPreferencesKey("ultra_light_ram_mode")
    val AUTO_SLEEP_ON_BACKGROUND = booleanPreferencesKey("auto_sleep_on_background")
    val REFRESH_RATE_MODE = stringPreferencesKey("refresh_rate_mode")
    val EYE_COMFORT_ENABLED = booleanPreferencesKey("eye_comfort_enabled")
    val EYE_COMFORT_WARMTH = floatPreferencesKey("eye_comfort_warmth")
    val DOWNLOAD_CONNECTIONS_MODE = stringPreferencesKey("download_connections_mode")
    val MAX_CONCURRENT_DOWNLOADS = intPreferencesKey("max_concurrent_downloads")
    val TURBO_ACCELERATION_ENABLED = booleanPreferencesKey("turbo_acceleration_enabled")
    val FLOATING_TOOLBOX_ENABLED = booleanPreferencesKey("floating_toolbox_enabled")
    val DATA_SAVER_ENABLED = booleanPreferencesKey("data_saver_enabled")
    val BATTERY_SAVER_ENABLED = booleanPreferencesKey("battery_saver_enabled")
    val THEATER_MODE_ENABLED = booleanPreferencesKey("theater_mode_enabled")
    val BACKGROUND_AUDIO_ENABLED = booleanPreferencesKey("background_audio_enabled")
    val HIGH_CONTRAST_ENABLED = booleanPreferencesKey("high_contrast_enabled")
    val REDUCED_MOTION_ENABLED = booleanPreferencesKey("reduced_motion_enabled")
    val COMPACT_DENSITY_ENABLED = booleanPreferencesKey("compact_density_enabled")
    val DEVELOPER_MODE_UNLOCKED = booleanPreferencesKey("developer_mode_unlocked")
    val WEBVIEW_DEBUGGING_ENABLED = booleanPreferencesKey("webview_debugging_enabled")

    val JOY_CLOUD_SYNC_ENABLED = booleanPreferencesKey("joy_cloud_sync_enabled")
    val JOY_CLOUD_SYNC_BOOKMARKS = booleanPreferencesKey("joy_cloud_sync_bookmarks")
    val JOY_CLOUD_SYNC_SETTINGS = booleanPreferencesKey("joy_cloud_sync_settings")
    val JOY_CLOUD_SYNC_SHIELD_PREFS = booleanPreferencesKey("joy_cloud_sync_shield_prefs")
    val CRASHLYTICS_ENABLED = booleanPreferencesKey("crashlytics_enabled")
    val PERFORMANCE_MONITORING_ENABLED = booleanPreferencesKey("performance_monitoring_enabled")
    val NOTIFY_SECURITY_ALERTS = booleanPreferencesKey("notify_security_alerts")
    val NOTIFY_BROWSER_UPDATES = booleanPreferencesKey("notify_browser_updates")
    val NOTIFY_SYSTEM_ANNOUNCEMENTS = booleanPreferencesKey("notify_system_announcements")
    val NOTIFY_ACCOUNT_EVENTS = booleanPreferencesKey("notify_account_events")
    val JOY_SHIELD_AUTO_UPDATE_ENABLED = booleanPreferencesKey("joy_shield_auto_update_enabled")
    val ANTI_JUDOL_ENABLED = booleanPreferencesKey("anti_judol_enabled")
    val ANTI_SCAM_ENABLED = booleanPreferencesKey("anti_scam_enabled")
    val ANTI_PHISHING_ENABLED = booleanPreferencesKey("anti_phishing_enabled")
    val ANTI_TRACKER_ENABLED = booleanPreferencesKey("anti_tracker_enabled")
    val ANTI_REDIRECT_ENABLED = booleanPreferencesKey("anti_redirect_enabled")
    val DOWNLOAD_PROTECTION_ENABLED = booleanPreferencesKey("download_protection_enabled")
    val JOY_SHIELD_ENABLED = booleanPreferencesKey("joy_shield_enabled")
    val JOY_SHIELD_PROTECTION_LEVEL = stringPreferencesKey("joy_shield_protection_level")
    val NOTIFICATION_PROTECTION_ENABLED = booleanPreferencesKey("notification_protection_enabled")
    val NOTIFICATION_ALLOWED_SITES = stringSetPreferencesKey("notification_allowed_sites")
    val THIRD_PARTY_SCRIPT_RESTRICTION = booleanPreferencesKey("third_party_script_restriction")
    val ENHANCED_FINGERPRINT_PROTECTION = booleanPreferencesKey("enhanced_fingerprint_protection")
    val FPS_OVERLAY_ENABLED = booleanPreferencesKey("fps_overlay_enabled")
    val VERBOSE_DEBUG_LOGGING = booleanPreferencesKey("verbose_debug_logging")
    val EXPERIMENTAL_QUIC_HINT = booleanPreferencesKey("experimental_quic_hint")
    val PRIVATE_TABS_LOCK_ENABLED = booleanPreferencesKey("private_tabs_lock_enabled")
    val PRIVATE_TABS_PIN_HASH = stringPreferencesKey("private_tabs_pin_hash")
  }

  val settingsFlow: Flow<BrowserSettings> =
    context.joySettingsDataStore.data.map { prefs ->
      BrowserSettings(
        themeId =
          prefs[Keys.THEME_ID]?.let { name -> JoyThemeId.entries.firstOrNull { it.name == name } }
            ?: JoyThemeId.SYSTEM_ADAPTIVE,
        themeMode =
          prefs[Keys.THEME_MODE]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
            ?: ThemeMode.SYSTEM,
        fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
        webTextZoom = prefs[Keys.WEB_TEXT_ZOOM] ?: 100,
        showGreeting = prefs[Keys.SHOW_GREETING] ?: true,
        showRecentBookmarks = prefs[Keys.SHOW_RECENT_BOOKMARKS] ?: true,
        showRecentlyVisited = prefs[Keys.SHOW_RECENTLY_VISITED] ?: true,
        searchSuggestionsEnabled = prefs[Keys.SEARCH_SUGGESTIONS] ?: true,
        voiceSearchEnabled = prefs[Keys.VOICE_SEARCH] ?: true,
        doNotTrackEnabled = prefs[Keys.DO_NOT_TRACK] ?: true,
        thirdPartyCookiesEnabled = prefs[Keys.THIRD_PARTY_COOKIES] ?: false,
        dnsEnabled = prefs[Keys.DNS_ENABLED] ?: true,
        dnsProviderId = prefs[Keys.DNS_PROVIDER_ID] ?: "cloudflare",
        customDohUrl = prefs[Keys.CUSTOM_DOH_URL] ?: "",
        adBlockEnabled = prefs[Keys.AD_BLOCK_ENABLED] ?: true,
        aggressiveAdBlockEnabled = prefs[Keys.AGGRESSIVE_AD_BLOCK] ?: true,
        strictMaxShieldEnabled = prefs[Keys.STRICT_MAX_SHIELD] ?: true,
        blockPopupsEnabled = prefs[Keys.BLOCK_POPUPS] ?: true,
        aiShieldAutoScanEnabled = prefs[Keys.AI_SHIELD_AUTO_SCAN] ?: false,
        aiBlockedDomains = prefs[Keys.AI_BLOCKED_DOMAINS] ?: emptySet(),
        aiCosmeticSelectors = prefs[Keys.AI_COSMETIC_SELECTORS] ?: emptySet(),
        adBlockAllowlist = prefs[Keys.AD_BLOCK_ALLOWLIST] ?: emptySet(),
        customBlocklist = prefs[Keys.CUSTOM_BLOCKLIST] ?: emptySet(),
        autoClosePrivateOnLeave = prefs[Keys.AUTO_CLOSE_PRIVATE_ON_LEAVE] ?: false,
        autoClosePrivateInactivityMinutes = prefs[Keys.AUTO_CLOSE_PRIVATE_INACTIVITY_MIN] ?: 15,
        closePrivateOnExit = prefs[Keys.CLOSE_PRIVATE_ON_EXIT] ?: true,
        openExternalLinksPrompt = prefs[Keys.OPEN_EXTERNAL_LINKS_PROMPT] ?: true,
        defaultHomepageUrl = prefs[Keys.DEFAULT_HOMEPAGE_URL] ?: "joy://home",
        savedStandardTabsJson = prefs[Keys.SAVED_STANDARD_TABS_JSON] ?: "",
        ultraLightRamMode = prefs[Keys.ULTRA_LIGHT_RAM_MODE] ?: true,
        autoSleepOnBackground = prefs[Keys.AUTO_SLEEP_ON_BACKGROUND] ?: true,
        refreshRateMode =
          prefs[Keys.REFRESH_RATE_MODE]?.let { name -> RefreshRateMode.entries.firstOrNull { it.name == name } }
            ?: RefreshRateMode.AUTO_ADAPTIVE,
        eyeComfortEnabled = prefs[Keys.EYE_COMFORT_ENABLED] ?: false,
        eyeComfortWarmth = (prefs[Keys.EYE_COMFORT_WARMTH] ?: 0.25f).coerceIn(0.10f, 0.55f),
        downloadConnectionsMode = prefs[Keys.DOWNLOAD_CONNECTIONS_MODE] ?: "AUTO",
        maxConcurrentDownloads = (prefs[Keys.MAX_CONCURRENT_DOWNLOADS] ?: 2).coerceIn(1, 5),
        turboAccelerationEnabled = prefs[Keys.TURBO_ACCELERATION_ENABLED] ?: true,
        floatingToolboxEnabled = prefs[Keys.FLOATING_TOOLBOX_ENABLED] ?: true,
        dataSaverEnabled = prefs[Keys.DATA_SAVER_ENABLED] ?: false,
        batterySaverEnabled = prefs[Keys.BATTERY_SAVER_ENABLED] ?: false,
        theaterModeEnabled = prefs[Keys.THEATER_MODE_ENABLED] ?: false,
        backgroundAudioEnabled = prefs[Keys.BACKGROUND_AUDIO_ENABLED] ?: true,
        highContrastEnabled = prefs[Keys.HIGH_CONTRAST_ENABLED] ?: false,
        reducedMotionEnabled = prefs[Keys.REDUCED_MOTION_ENABLED] ?: false,
        compactDensityEnabled = prefs[Keys.COMPACT_DENSITY_ENABLED] ?: false,
        developerModeUnlocked = prefs[Keys.DEVELOPER_MODE_UNLOCKED] ?: false,
        webViewDebuggingEnabled = prefs[Keys.WEBVIEW_DEBUGGING_ENABLED] ?: false,

        joyCloudSyncEnabled = prefs[Keys.JOY_CLOUD_SYNC_ENABLED] ?: false,
        joyCloudSyncBookmarks = prefs[Keys.JOY_CLOUD_SYNC_BOOKMARKS] ?: true,
        joyCloudSyncSettings = prefs[Keys.JOY_CLOUD_SYNC_SETTINGS] ?: true,
        joyCloudSyncShieldPrefs = prefs[Keys.JOY_CLOUD_SYNC_SHIELD_PREFS] ?: true,
        crashlyticsEnabled = prefs[Keys.CRASHLYTICS_ENABLED] ?: true,
        performanceMonitoringEnabled = prefs[Keys.PERFORMANCE_MONITORING_ENABLED] ?: true,
        notifySecurityAlerts = prefs[Keys.NOTIFY_SECURITY_ALERTS] ?: true,
        notifyBrowserUpdates = prefs[Keys.NOTIFY_BROWSER_UPDATES] ?: true,
        notifySystemAnnouncements = prefs[Keys.NOTIFY_SYSTEM_ANNOUNCEMENTS] ?: true,
        notifyAccountEvents = prefs[Keys.NOTIFY_ACCOUNT_EVENTS] ?: false,
        joyShieldAutoUpdateEnabled = prefs[Keys.JOY_SHIELD_AUTO_UPDATE_ENABLED] ?: true,
        antiJudolEnabled = prefs[Keys.ANTI_JUDOL_ENABLED] ?: true,
        antiScamEnabled = prefs[Keys.ANTI_SCAM_ENABLED] ?: true,
        antiPhishingEnabled = prefs[Keys.ANTI_PHISHING_ENABLED] ?: true,
        antiTrackerEnabled = prefs[Keys.ANTI_TRACKER_ENABLED] ?: true,
        antiRedirectEnabled = prefs[Keys.ANTI_REDIRECT_ENABLED] ?: true,
        downloadProtectionEnabled = prefs[Keys.DOWNLOAD_PROTECTION_ENABLED] ?: true,
        joyShieldEnabled = prefs[Keys.JOY_SHIELD_ENABLED] ?: true,
        joyShieldProtectionLevel =
          prefs[Keys.JOY_SHIELD_PROTECTION_LEVEL]?.let { name ->
            JoyShieldProtectionLevel.entries.firstOrNull { it.name == name }
          } ?: JoyShieldProtectionLevel.ADVANCED,
        notificationProtectionEnabled = prefs[Keys.NOTIFICATION_PROTECTION_ENABLED] ?: true,
        notificationAllowedSites = prefs[Keys.NOTIFICATION_ALLOWED_SITES] ?: emptySet(),
        thirdPartyScriptRestrictionEnabled = prefs[Keys.THIRD_PARTY_SCRIPT_RESTRICTION] ?: false,
        enhancedFingerprintingProtection = prefs[Keys.ENHANCED_FINGERPRINT_PROTECTION] ?: false,
        fpsOverlayEnabled = prefs[Keys.FPS_OVERLAY_ENABLED] ?: false,
        verboseDebugLogging = prefs[Keys.VERBOSE_DEBUG_LOGGING] ?: false,
        experimentalQuicHint = prefs[Keys.EXPERIMENTAL_QUIC_HINT] ?: false,
        privateTabsLockEnabled = prefs[Keys.PRIVATE_TABS_LOCK_ENABLED] ?: false,
        privateTabsPinHash = prefs[Keys.PRIVATE_TABS_PIN_HASH] ?: "",
      )
    }

  suspend fun updateTheme(themeId: JoyThemeId) {
    context.joySettingsDataStore.edit { it[Keys.THEME_ID] = themeId.name }
  }

  suspend fun updateThemeMode(mode: ThemeMode) {
    context.joySettingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun updateFontScale(scale: Float) {
    context.joySettingsDataStore.edit {
      it[Keys.FONT_SCALE] = scale.coerceIn(0.85f, 1.3f)
      it[Keys.WEB_TEXT_ZOOM] = (scale * 100).toInt().coerceIn(85, 140)
    }
  }

  suspend fun updateHomepageVisibility(
    showGreeting: Boolean? = null,
    showRecentBookmarks: Boolean? = null,
    showRecentlyVisited: Boolean? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      showGreeting?.let { prefs[Keys.SHOW_GREETING] = it }
      showRecentBookmarks?.let { prefs[Keys.SHOW_RECENT_BOOKMARKS] = it }
      showRecentlyVisited?.let { prefs[Keys.SHOW_RECENTLY_VISITED] = it }
    }
  }

  suspend fun updateSearchSettings(suggestions: Boolean? = null, voice: Boolean? = null) {
    context.joySettingsDataStore.edit { prefs ->
      suggestions?.let { prefs[Keys.SEARCH_SUGGESTIONS] = it }
      voice?.let { prefs[Keys.VOICE_SEARCH] = it }
    }
  }

  suspend fun updatePrivacySettings(
    doNotTrack: Boolean? = null,
    thirdPartyCookies: Boolean? = null,
    autoCloseLeave: Boolean? = null,
    inactivityMinutes: Int? = null,
    closeOnExit: Boolean? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      doNotTrack?.let { prefs[Keys.DO_NOT_TRACK] = it }
      thirdPartyCookies?.let { prefs[Keys.THIRD_PARTY_COOKIES] = it }
      autoCloseLeave?.let { prefs[Keys.AUTO_CLOSE_PRIVATE_ON_LEAVE] = it }
      inactivityMinutes?.let { prefs[Keys.AUTO_CLOSE_PRIVATE_INACTIVITY_MIN] = it }
      closeOnExit?.let { prefs[Keys.CLOSE_PRIVATE_ON_EXIT] = it }
    }
  }

  suspend fun updateDnsSettings(
    enabled: Boolean? = null,
    providerId: String? = null,
    customDohUrl: String? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      enabled?.let { prefs[Keys.DNS_ENABLED] = it }
      providerId?.let { prefs[Keys.DNS_PROVIDER_ID] = it }
      customDohUrl?.let { prefs[Keys.CUSTOM_DOH_URL] = it }
    }
  }

  suspend fun updateAdBlock(enabled: Boolean) {
    context.joySettingsDataStore.edit { it[Keys.AD_BLOCK_ENABLED] = enabled }
  }

  suspend fun updateShieldSettings(
    aggressive: Boolean? = null,
    blockPopups: Boolean? = null,
    strictMax: Boolean? = null,
    aiAutoScan: Boolean? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      aggressive?.let { prefs[Keys.AGGRESSIVE_AD_BLOCK] = it }
      blockPopups?.let { prefs[Keys.BLOCK_POPUPS] = it }
      strictMax?.let { prefs[Keys.STRICT_MAX_SHIELD] = it }
      aiAutoScan?.let { prefs[Keys.AI_SHIELD_AUTO_SCAN] = it }
    }
  }

  suspend fun addAiLearnedRules(domains: Collection<String>, selectors: Collection<String>) {
    val cleanDomains = domains.map { com.example.dns.AdBlocker.normalizeDomain(it) }.filter { it.isNotBlank() }
    val cleanSelectors = selectors.map { it.trim() }.filter { it.isNotBlank() && it.length <= 160 }
    if (cleanDomains.isEmpty() && cleanSelectors.isEmpty()) return
    context.joySettingsDataStore.edit { prefs ->
      if (cleanDomains.isNotEmpty()) {
        prefs[Keys.AI_BLOCKED_DOMAINS] =
          ((prefs[Keys.AI_BLOCKED_DOMAINS] ?: emptySet()) + cleanDomains).take(300).toSet()
      }
      if (cleanSelectors.isNotEmpty()) {
        prefs[Keys.AI_COSMETIC_SELECTORS] =
          ((prefs[Keys.AI_COSMETIC_SELECTORS] ?: emptySet()) + cleanSelectors).take(200).toSet()
      }
    }
  }

  suspend fun removeAiDomain(domain: String) {
    context.joySettingsDataStore.edit { prefs ->
      prefs[Keys.AI_BLOCKED_DOMAINS] = (prefs[Keys.AI_BLOCKED_DOMAINS] ?: emptySet()) - domain
    }
  }

  suspend fun clearAiLearnedRules() {
    context.joySettingsDataStore.edit { prefs ->
      prefs.remove(Keys.AI_BLOCKED_DOMAINS)
      prefs.remove(Keys.AI_COSMETIC_SELECTORS)
    }
  }

  suspend fun addAllowlistDomain(domain: String) {
    val clean = com.example.dns.AdBlocker.normalizeDomain(domain)
    if (clean.isBlank()) return
    context.joySettingsDataStore.edit { prefs ->
      prefs[Keys.AD_BLOCK_ALLOWLIST] = (prefs[Keys.AD_BLOCK_ALLOWLIST] ?: emptySet()) + clean
    }
  }

  suspend fun removeAllowlistDomain(domain: String) {
    context.joySettingsDataStore.edit { prefs ->
      prefs[Keys.AD_BLOCK_ALLOWLIST] = (prefs[Keys.AD_BLOCK_ALLOWLIST] ?: emptySet()) - domain
    }
  }

  suspend fun addCustomBlockDomain(domain: String) {
    val clean = com.example.dns.AdBlocker.normalizeDomain(domain)
    if (clean.isBlank()) return
    context.joySettingsDataStore.edit { prefs ->
      prefs[Keys.CUSTOM_BLOCKLIST] = (prefs[Keys.CUSTOM_BLOCKLIST] ?: emptySet()) + clean
    }
  }

  suspend fun removeCustomBlockDomain(domain: String) {
    context.joySettingsDataStore.edit { prefs ->
      prefs[Keys.CUSTOM_BLOCKLIST] = (prefs[Keys.CUSTOM_BLOCKLIST] ?: emptySet()) - domain
    }
  }

  suspend fun updateBrowserBehavior(externalLinkPrompt: Boolean? = null, homepageUrl: String? = null) {
    context.joySettingsDataStore.edit { prefs ->
      externalLinkPrompt?.let { prefs[Keys.OPEN_EXTERNAL_LINKS_PROMPT] = it }
      homepageUrl?.let { prefs[Keys.DEFAULT_HOMEPAGE_URL] = it }
    }
  }

  suspend fun updatePerformanceSettings(
    ultraLightRam: Boolean? = null,
    autoSleepBackground: Boolean? = null,
    refreshRateMode: RefreshRateMode? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      ultraLightRam?.let { prefs[Keys.ULTRA_LIGHT_RAM_MODE] = it }
      autoSleepBackground?.let { prefs[Keys.AUTO_SLEEP_ON_BACKGROUND] = it }
      refreshRateMode?.let { prefs[Keys.REFRESH_RATE_MODE] = it.name }
    }
  }

  suspend fun updateEyeComfortSettings(
    enabled: Boolean? = null,
    warmth: Float? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      enabled?.let { prefs[Keys.EYE_COMFORT_ENABLED] = it }
      warmth?.let { prefs[Keys.EYE_COMFORT_WARMTH] = it.coerceIn(0.10f, 0.55f) }
    }
  }

  suspend fun updateDownloadSettings(
    connectionsMode: String? = null,
    maxConcurrent: Int? = null,
    turboAcceleration: Boolean? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      connectionsMode?.let { prefs[Keys.DOWNLOAD_CONNECTIONS_MODE] = it }
      maxConcurrent?.let { prefs[Keys.MAX_CONCURRENT_DOWNLOADS] = it.coerceIn(1, 5) }
      turboAcceleration?.let { prefs[Keys.TURBO_ACCELERATION_ENABLED] = it }
    }
  }

  suspend fun updateToolboxSettings(
    floatingToolbox: Boolean? = null,
    dataSaver: Boolean? = null,
    batterySaver: Boolean? = null,
    theaterMode: Boolean? = null,
    backgroundAudio: Boolean? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      floatingToolbox?.let { prefs[Keys.FLOATING_TOOLBOX_ENABLED] = it }
      dataSaver?.let { prefs[Keys.DATA_SAVER_ENABLED] = it }
      batterySaver?.let { prefs[Keys.BATTERY_SAVER_ENABLED] = it }
      theaterMode?.let { prefs[Keys.THEATER_MODE_ENABLED] = it }
      backgroundAudio?.let { prefs[Keys.BACKGROUND_AUDIO_ENABLED] = it }
    }
  }

  suspend fun updateAccessibilitySettings(
    highContrast: Boolean? = null,
    reducedMotion: Boolean? = null,
    compactDensity: Boolean? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      highContrast?.let { prefs[Keys.HIGH_CONTRAST_ENABLED] = it }
      reducedMotion?.let { prefs[Keys.REDUCED_MOTION_ENABLED] = it }
      compactDensity?.let { prefs[Keys.COMPACT_DENSITY_ENABLED] = it }
    }
  }

  suspend fun updateDeveloperSettings(
    unlocked: Boolean? = null,
    webViewDebugging: Boolean? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      unlocked?.let { prefs[Keys.DEVELOPER_MODE_UNLOCKED] = it }
      webViewDebugging?.let { prefs[Keys.WEBVIEW_DEBUGGING_ENABLED] = it }
    }
  }



  suspend fun updateJoyCloudSettings(
    cloudSyncEnabled: Boolean? = null,
    syncBookmarks: Boolean? = null,
    syncSettings: Boolean? = null,
    syncShieldPrefs: Boolean? = null,
    autoUpdateShield: Boolean? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      cloudSyncEnabled?.let { prefs[Keys.JOY_CLOUD_SYNC_ENABLED] = it }
      syncBookmarks?.let { prefs[Keys.JOY_CLOUD_SYNC_BOOKMARKS] = it }
      syncSettings?.let { prefs[Keys.JOY_CLOUD_SYNC_SETTINGS] = it }
      syncShieldPrefs?.let { prefs[Keys.JOY_CLOUD_SYNC_SHIELD_PREFS] = it }
      autoUpdateShield?.let { prefs[Keys.JOY_SHIELD_AUTO_UPDATE_ENABLED] = it }
    }
  }

  suspend fun updateTelemetrySettings(
    crashlyticsEnabled: Boolean? = null,
    performanceMonitoringEnabled: Boolean? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      crashlyticsEnabled?.let { prefs[Keys.CRASHLYTICS_ENABLED] = it }
      performanceMonitoringEnabled?.let { prefs[Keys.PERFORMANCE_MONITORING_ENABLED] = it }
    }
  }

  suspend fun updateNotificationSettings(
    securityAlerts: Boolean? = null,
    browserUpdates: Boolean? = null,
    systemAnnouncements: Boolean? = null,
    accountEvents: Boolean? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      securityAlerts?.let { prefs[Keys.NOTIFY_SECURITY_ALERTS] = it }
      browserUpdates?.let { prefs[Keys.NOTIFY_BROWSER_UPDATES] = it }
      systemAnnouncements?.let { prefs[Keys.NOTIFY_SYSTEM_ANNOUNCEMENTS] = it }
      accountEvents?.let { prefs[Keys.NOTIFY_ACCOUNT_EVENTS] = it }
    }
  }

  suspend fun updateJoyShieldCategories(
    antiJudol: Boolean? = null,
    antiScam: Boolean? = null,
    antiPhishing: Boolean? = null,
    antiTracker: Boolean? = null,
    antiRedirect: Boolean? = null,
    downloadProtection: Boolean? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      antiJudol?.let { prefs[Keys.ANTI_JUDOL_ENABLED] = it }
      antiScam?.let { prefs[Keys.ANTI_SCAM_ENABLED] = it }
      antiPhishing?.let { prefs[Keys.ANTI_PHISHING_ENABLED] = it }
      antiTracker?.let { prefs[Keys.ANTI_TRACKER_ENABLED] = it }
      antiRedirect?.let { prefs[Keys.ANTI_REDIRECT_ENABLED] = it }
      downloadProtection?.let { prefs[Keys.DOWNLOAD_PROTECTION_ENABLED] = it }
    }
  }

  suspend fun setJoyShieldMasterEnabled(enabled: Boolean) {
    context.joySettingsDataStore.edit { prefs ->
      prefs[Keys.JOY_SHIELD_ENABLED] = enabled
      prefs[Keys.AD_BLOCK_ENABLED] = enabled
    }
  }

  suspend fun applyProtectionLevel(level: JoyShieldProtectionLevel) {
    context.joySettingsDataStore.edit { prefs ->
      prefs[Keys.JOY_SHIELD_ENABLED] = true
      prefs[Keys.JOY_SHIELD_PROTECTION_LEVEL] = level.name
      prefs[Keys.AD_BLOCK_ENABLED] = true
      prefs[Keys.ANTI_JUDOL_ENABLED] = true
      prefs[Keys.ANTI_SCAM_ENABLED] = true
      prefs[Keys.ANTI_PHISHING_ENABLED] = true
      prefs[Keys.BLOCK_POPUPS] = true
      prefs[Keys.DOWNLOAD_PROTECTION_ENABLED] = true
      when (level) {
        JoyShieldProtectionLevel.STANDARD -> {
          prefs[Keys.AGGRESSIVE_AD_BLOCK] = false
          prefs[Keys.STRICT_MAX_SHIELD] = false
          prefs[Keys.ANTI_TRACKER_ENABLED] = false
          prefs[Keys.ANTI_REDIRECT_ENABLED] = false
          prefs[Keys.NOTIFICATION_PROTECTION_ENABLED] = false
          prefs[Keys.THIRD_PARTY_SCRIPT_RESTRICTION] = false
          prefs[Keys.ENHANCED_FINGERPRINT_PROTECTION] = false
        }
        JoyShieldProtectionLevel.ADVANCED -> {
          prefs[Keys.AGGRESSIVE_AD_BLOCK] = true
          prefs[Keys.STRICT_MAX_SHIELD] = false
          prefs[Keys.ANTI_TRACKER_ENABLED] = true
          prefs[Keys.ANTI_REDIRECT_ENABLED] = true
          prefs[Keys.NOTIFICATION_PROTECTION_ENABLED] = true
          prefs[Keys.THIRD_PARTY_SCRIPT_RESTRICTION] = false
          prefs[Keys.ENHANCED_FINGERPRINT_PROTECTION] = false
        }
        JoyShieldProtectionLevel.MAXIMUM -> {
          prefs[Keys.AGGRESSIVE_AD_BLOCK] = true
          prefs[Keys.STRICT_MAX_SHIELD] = true
          prefs[Keys.ANTI_TRACKER_ENABLED] = true
          prefs[Keys.ANTI_REDIRECT_ENABLED] = true
          prefs[Keys.NOTIFICATION_PROTECTION_ENABLED] = true
          prefs[Keys.THIRD_PARTY_SCRIPT_RESTRICTION] = true
          prefs[Keys.ENHANCED_FINGERPRINT_PROTECTION] = true
        }
      }
    }
  }

  suspend fun updateNotificationProtection(enabled: Boolean) {
    context.joySettingsDataStore.edit { it[Keys.NOTIFICATION_PROTECTION_ENABLED] = enabled }
  }

  suspend fun addNotificationAllowedSite(domain: String) {
    val clean = com.example.dns.AdBlocker.normalizeDomain(domain)
    if (clean.isBlank()) return
    context.joySettingsDataStore.edit { prefs ->
      prefs[Keys.NOTIFICATION_ALLOWED_SITES] = (prefs[Keys.NOTIFICATION_ALLOWED_SITES] ?: emptySet()) + clean
    }
  }

  suspend fun removeNotificationAllowedSite(domain: String) {
    context.joySettingsDataStore.edit { prefs ->
      prefs[Keys.NOTIFICATION_ALLOWED_SITES] = (prefs[Keys.NOTIFICATION_ALLOWED_SITES] ?: emptySet()) - domain
    }
  }

  suspend fun updateDeveloperFlags(
    fpsOverlay: Boolean? = null,
    verboseLogging: Boolean? = null,
    experimentalQuic: Boolean? = null,
  ) {
    context.joySettingsDataStore.edit { prefs ->
      fpsOverlay?.let { prefs[Keys.FPS_OVERLAY_ENABLED] = it }
      verboseLogging?.let { prefs[Keys.VERBOSE_DEBUG_LOGGING] = it }
      experimentalQuic?.let { prefs[Keys.EXPERIMENTAL_QUIC_HINT] = it }
    }
  }

  suspend fun resetJoyShieldDefaults() {
    applyProtectionLevel(JoyShieldProtectionLevel.ADVANCED)
  }

  suspend fun resetDeveloperPreferences() {
    context.joySettingsDataStore.edit { prefs ->
      prefs[Keys.WEBVIEW_DEBUGGING_ENABLED] = false
      prefs[Keys.FPS_OVERLAY_ENABLED] = false
      prefs[Keys.VERBOSE_DEBUG_LOGGING] = false
      prefs[Keys.EXPERIMENTAL_QUIC_HINT] = false
    }
  }

  suspend fun saveStandardTabsJson(json: String) {
    context.joySettingsDataStore.edit { it[Keys.SAVED_STANDARD_TABS_JSON] = json }
  }

  suspend fun updatePrivateTabsLock(enabled: Boolean, rawPin: String? = null) {
    context.joySettingsDataStore.edit { prefs ->
      prefs[Keys.PRIVATE_TABS_LOCK_ENABLED] = enabled
      if (rawPin != null && rawPin.isNotBlank()) {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        val hash = md.digest(rawPin.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        prefs[Keys.PRIVATE_TABS_PIN_HASH] = hash
      }
    }
  }

  suspend fun restoreDefaults() {
    context.joySettingsDataStore.edit { prefs ->
      val savedTabs = prefs[Keys.SAVED_STANDARD_TABS_JSON] ?: ""
      prefs.clear()
      if (savedTabs.isNotBlank()) {
        prefs[Keys.SAVED_STANDARD_TABS_JSON] = savedTabs
      }
    }
  }
}
