package com.example.ui

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewStartUpConfig
import com.example.ai.AiShieldAnalyzer
import com.example.ai.AiShieldUiState
import com.example.browser.AndroidDownloadHelper
import com.example.browser.download.MultiConnectionDownloadEngine
import com.example.browser.BrowserTab
import com.example.browser.JoyWebViewFactory
import com.example.browser.PendingContextLink
import com.example.browser.PendingExternalLink
import com.example.browser.PendingPrivateDownloadNotice
import com.example.browser.PrivateSessionCleanup
import com.example.browser.WebViewCallbacks
import com.example.data.local.JoyDatabase
import com.example.data.model.BookmarkEntity
import com.example.data.model.DownloadEntity
import com.example.data.model.DownloadStatus
import com.example.data.model.HistoryEntity
import com.example.data.model.SavedTabSnapshot
import com.example.data.model.ShortcutEntity
import com.example.data.repository.BrowserRepository
import com.example.data.repository.BrowserSettings
import com.example.data.repository.JoyShieldProtectionLevel
import com.example.data.repository.SettingsRepository
import com.example.dns.AdBlocker
import com.example.dns.CosmeticFilterEngine
import com.example.dns.DnsProviderPreset
import com.example.dns.DnsProviders
import com.example.dns.DnsProxyStatus
import com.example.dns.DnsTestResult
import com.example.dns.DohResolver
import com.example.dns.LocalDohProxy
import com.example.firebase.CloudSyncSummary
import com.example.firebase.FcmUpdateSignal
import com.example.firebase.FirebaseAuthManager
import com.example.firebase.FirebaseConfigManager
import com.example.firebase.FirebaseDiagnostics
import com.example.firebase.FirebaseDiagnosticsReport
import com.example.firebase.FirebaseInitializer
import com.example.firebase.FirebaseSyncManager
import com.example.firebase.JoyCloudUser
import com.example.firebase.JoyFcmCoordinator
import com.example.firebase.RemoteBrowserPolicy
import com.example.network.GoogleSuggestClient
import com.example.perf.DisplayRefreshInfo
import com.example.perf.DisplayRefreshRateController
import com.example.perf.LiveFpsTracker
import com.example.perf.MemoryMonitor
import com.example.perf.MemorySnapshot
import com.example.perf.RefreshRateMode
import com.example.perf.TaskCategory
import com.example.perf.TaskProcessEntry
import com.example.perf.TaskStatus
import com.example.rust.JoyRustBridge
import com.example.rust.RustDiagnosticReport
import com.example.rust.RustEngineStatus
import com.example.security.joy_shield.ConsoleLogEntry
import com.example.security.joy_shield.FailedResourceEntry
import com.example.security.joy_shield.JoyShieldCloudManager
import com.example.security.joy_shield.JoyShieldCloudStatus
import com.example.security.joy_shield.JoyShieldEngine
import com.example.security.joy_shield.JoyShieldTelemetryRepository
import com.example.security.joy_shield.LiveDebugTelemetry
import com.example.security.joy_shield.PendingDangerousDownloadWarning
import com.example.security.joy_shield.RedirectHopEntry
import com.example.security.joy_shield.SecurityActivityEvent
import com.example.security.joy_shield.SecurityBlockCategory
import com.example.security.joy_shield.SecurityCountersSnapshot
import com.example.security.joy_shield.SecurityWarningSeverity
import com.example.security.joy_shield.SecurityWarningState
import com.example.security.joy_shield.ThreatCategory
import com.example.security.joy_shield.ThreatReportManager
import com.example.security.joy_shield.UrlReputationInspection
import com.example.security.joy_shield.UrlReputationInspector
import com.example.ui.theme.JoyThemeId
import com.example.ui.theme.ThemeMode
import com.example.vpn.StubVpnArchitectureController
import com.example.vpn.VpnTunnelController
import java.io.File
import java.util.Collections
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONTokener

enum class MainNavDestination {
  HOME,
  TABS,
  BOOKMARKS,
  SETTINGS,
}

enum class HistoryClearRange(val label: String, val millisBack: Long?) {
  LAST_HOUR("Last hour", 3_600_000L),
  TODAY("Today", 86_400_000L),
  LAST_7_DAYS("Last 7 days", 7 * 86_400_000L),
  LAST_30_DAYS("Last 30 days", 30L * 86_400_000L),
  ALL_TIME("All time", null),
}

data class FullscreenVideoState(
  val tabId: String,
  val view: android.view.View,
  val callback: WebChromeClient.CustomViewCallback,
)

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

  private val db = JoyDatabase.getInstance(application)
  private val repository = BrowserRepository(db)
  private val settingsRepository = SettingsRepository(application)
  private val downloadHelper = AndroidDownloadHelper(application)
  val downloadEngine = MultiConnectionDownloadEngine(application, repository, viewModelScope)

  val dohResolver = DohResolver()
  val adBlocker = AdBlocker()
  val localDohProxy = LocalDohProxy(dohResolver, adBlocker)
  val vpnController: VpnTunnelController = StubVpnArchitectureController()
  private val suggestClient = GoogleSuggestClient(dohResolver)
  private val aiShieldAnalyzer = AiShieldAnalyzer()

  // Firebase Cloud Infrastructure + Joy Shield Cloud Intelligence (Patch 1.2.0)
  val firebaseConfigManager = FirebaseConfigManager(application)
  val firebaseAuthManager = FirebaseAuthManager(application)
  val firebaseSyncManager = FirebaseSyncManager(application, firebaseAuthManager)
  val joyShieldCloudManager = JoyShieldCloudManager(application, adBlocker)
  val joyShieldEngine = JoyShieldEngine(joyShieldCloudManager, adBlocker)
  val shieldTelemetry = JoyShieldTelemetryRepository(application)
  val threatReportManager = ThreatReportManager(application, firebaseAuthManager)
  val firebaseDiagnostics = FirebaseDiagnostics(application, firebaseConfigManager, firebaseAuthManager)

  val cloudUser: StateFlow<JoyCloudUser?> = firebaseAuthManager.currentUser
  val isCloudSigningIn: StateFlow<Boolean> = firebaseAuthManager.isSigningIn
  val remoteBrowserPolicy: StateFlow<RemoteBrowserPolicy> = firebaseConfigManager.policy
  val cloudSyncSummary: StateFlow<CloudSyncSummary> = firebaseSyncManager.syncSummary
  val joyShieldCloudStatus: StateFlow<JoyShieldCloudStatus> = joyShieldCloudManager.status
  val securityCounters: StateFlow<SecurityCountersSnapshot> = shieldTelemetry.counters
  val securityActivityEvents: StateFlow<List<SecurityActivityEvent>> = shieldTelemetry.activityLog
  val liveDebugTelemetry: StateFlow<LiveDebugTelemetry> = shieldTelemetry.liveTelemetry

  private val _activeSecurityWarning = MutableStateFlow<SecurityWarningState?>(null)
  val activeSecurityWarning: StateFlow<SecurityWarningState?> = _activeSecurityWarning.asStateFlow()

  private val _pendingDangerousDownload = MutableStateFlow<PendingDangerousDownloadWarning?>(null)
  val pendingDangerousDownload: StateFlow<PendingDangerousDownloadWarning?> = _pendingDangerousDownload.asStateFlow()

  private val _showDisableDeveloperConfirm = MutableStateFlow(false)
  val showDisableDeveloperConfirm: StateFlow<Boolean> = _showDisableDeveloperConfirm.asStateFlow()

  private val _urlReputationTestResult = MutableStateFlow<UrlReputationInspection?>(null)
  val urlReputationTestResult: StateFlow<UrlReputationInspection?> = _urlReputationTestResult.asStateFlow()

  private val _firebaseDiagnosticsReport = MutableStateFlow<FirebaseDiagnosticsReport?>(null)
  val firebaseDiagnosticsReport: StateFlow<FirebaseDiagnosticsReport?> = _firebaseDiagnosticsReport.asStateFlow()

  private val _isRunningFirebaseDiagnostics = MutableStateFlow(false)
  val isRunningFirebaseDiagnostics: StateFlow<Boolean> = _isRunningFirebaseDiagnostics.asStateFlow()

  private val _isDeviceOnline = MutableStateFlow(FirebaseInitializer.isOnline(application))
  val isDeviceOnline: StateFlow<Boolean> = _isDeviceOnline.asStateFlow()

  private val sessionBypassedDomains = mutableMapOf<String, MutableSet<String>>()
  private var developerDisableTapCount = 0
  private var lastDeveloperDisableTapAt = 0L

  private val json = Json { ignoreUnknownKeys = true }

  val settings: StateFlow<BrowserSettings> =
    settingsRepository.settingsFlow.stateIn(
      viewModelScope,
      SharingStarted.Eagerly,
      BrowserSettings(),
    )

  val bookmarks: StateFlow<List<BookmarkEntity>> =
    repository.bookmarks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val readingList: StateFlow<List<BookmarkEntity>> =
    repository.readingList.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val pinnedBookmarks: StateFlow<List<BookmarkEntity>> =
    repository.pinnedBookmarks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val history: StateFlow<List<HistoryEntity>> =
    repository.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val recentHistory: StateFlow<List<HistoryEntity>> =
    repository.recentHistory.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val shortcuts: StateFlow<List<ShortcutEntity>> =
    repository.shortcuts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val downloads: StateFlow<List<DownloadEntity>> =
    repository.downloads.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val dnsProxyStatus: StateFlow<DnsProxyStatus> = localDohProxy.status
  val blockedTrackersCount: StateFlow<Int> = adBlocker.blockedCount

  private val _tabs = MutableStateFlow<List<BrowserTab>>(listOf(BrowserTab()))
  val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

  private val _activeTabId = MutableStateFlow<String?>(_tabs.value.firstOrNull()?.id)
  val activeTabId: StateFlow<String?> = _activeTabId.asStateFlow()

  private val _isViewingBrowser = MutableStateFlow(false)
  val isViewingBrowser: StateFlow<Boolean> = _isViewingBrowser.asStateFlow()

  private val _currentNav = MutableStateFlow(MainNavDestination.HOME)
  val currentNav: StateFlow<MainNavDestination> = _currentNav.asStateFlow()

  private val _recentlyClosedStandardTab = MutableStateFlow<BrowserTab?>(null)
  val recentlyClosedStandardTab: StateFlow<BrowserTab?> = _recentlyClosedStandardTab.asStateFlow()

  private val _recentlyClosedTabs = MutableStateFlow<List<com.example.browser.ClosedTabRecord>>(emptyList())
  val recentlyClosedTabs: StateFlow<List<com.example.browser.ClosedTabRecord>> = _recentlyClosedTabs.asStateFlow()

  private val _isPrivateUnlocked = MutableStateFlow(false)
  val isPrivateUnlocked: StateFlow<Boolean> = _isPrivateUnlocked.asStateFlow()

  private val _activeReaderArticle = MutableStateFlow<com.example.ui.screens.ReaderArticleData?>(null)
  val activeReaderArticle: StateFlow<com.example.ui.screens.ReaderArticleData?> = _activeReaderArticle.asStateFlow()

  private val _viewingFileDownload = MutableStateFlow<DownloadEntity?>(null)
  val viewingFileDownload: StateFlow<DownloadEntity?> = _viewingFileDownload.asStateFlow()

  private val _searchSuggestions = MutableStateFlow<List<String>>(emptyList())
  val searchSuggestions: StateFlow<List<String>> = _searchSuggestions.asStateFlow()

  private val _dnsTestResult = MutableStateFlow<DnsTestResult?>(null)
  val dnsTestResult: StateFlow<DnsTestResult?> = _dnsTestResult.asStateFlow()

  private val _isTestingDns = MutableStateFlow(false)
  val isTestingDns: StateFlow<Boolean> = _isTestingDns.asStateFlow()

  private val _pendingExternalLink = MutableStateFlow<PendingExternalLink?>(null)
  val pendingExternalLink: StateFlow<PendingExternalLink?> = _pendingExternalLink.asStateFlow()

  private val _pendingContextLink = MutableStateFlow<PendingContextLink?>(null)
  val pendingContextLink: StateFlow<PendingContextLink?> = _pendingContextLink.asStateFlow()

  private val _pendingPrivateDownloadNotice = MutableStateFlow<PendingPrivateDownloadNotice?>(null)
  val pendingPrivateDownloadNotice: StateFlow<PendingPrivateDownloadNotice?> =
    _pendingPrivateDownloadNotice.asStateFlow()

  private val _showCloseAllPrivateDialog = MutableStateFlow(false)
  val showCloseAllPrivateDialog: StateFlow<Boolean> = _showCloseAllPrivateDialog.asStateFlow()

  private val _pendingPrivateBookmarkConfirmation = MutableStateFlow<Pair<String, String>?>(null)
  val pendingPrivateBookmarkConfirmation: StateFlow<Pair<String, String>?> =
    _pendingPrivateBookmarkConfirmation.asStateFlow()

  private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

  private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
  private val _openFileChooserEvent = MutableSharedFlow<WebChromeClient.FileChooserParams>(extraBufferCapacity = 2)
  val openFileChooserEvent: SharedFlow<WebChromeClient.FileChooserParams> =
    _openFileChooserEvent.asSharedFlow()

  private val _isMultiProfileSupported = MutableStateFlow(false)
  val isMultiProfileSupported: StateFlow<Boolean> = _isMultiProfileSupported.asStateFlow()

  private val _isAppInForeground = MutableStateFlow(true)
  val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

  private val _aiShieldState = MutableStateFlow<AiShieldUiState>(AiShieldUiState.Idle)
  val aiShieldState: StateFlow<AiShieldUiState> = _aiShieldState.asStateFlow()

  private val _fullscreenVideo = MutableStateFlow<FullscreenVideoState?>(null)
  val fullscreenVideo: StateFlow<FullscreenVideoState?> = _fullscreenVideo.asStateFlow()

  private val appStartElapsedMs = SystemClock.elapsedRealtime()
  private val _memorySnapshot = MutableStateFlow(MemorySnapshot())
  val memorySnapshot: StateFlow<MemorySnapshot> = _memorySnapshot.asStateFlow()

  private val _taskProcesses = MutableStateFlow<List<TaskProcessEntry>>(emptyList())
  val taskProcesses: StateFlow<List<TaskProcessEntry>> = _taskProcesses.asStateFlow()

  private val _displayRefreshInfo =
    MutableStateFlow(
      DisplayRefreshRateController.inspectContextDisplay(application, RefreshRateMode.AUTO_ADAPTIVE),
    )
  val displayRefreshInfo: StateFlow<DisplayRefreshInfo> = _displayRefreshInfo.asStateFlow()

  private val _rustEngineStatus = MutableStateFlow(RustEngineStatus())
  val rustEngineStatus: StateFlow<RustEngineStatus> = _rustEngineStatus.asStateFlow()

  private val liveFpsTracker =
    LiveFpsTracker { measuredFps ->
      _displayRefreshInfo.update { it.copy(liveMeasuredFps = measuredFps) }
    }

  // Active WebView LRU pool + capped external saved state map (keeps Compose states & 4GB RAM tiny)
  private val webViewPool = LinkedHashMap<String, WebView>(4, 0.75f, true)
  private val savedTabStates =
    object : LinkedHashMap<String, Bundle>(8, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bundle>?): Boolean = size > 8
    }
  private var downloadPollJob: Job? = null
  private var suggestJob: Job? = null
  private var aiScanJob: Job? = null
  private var monitorJob: Job? = null
  private var monitorSubscribers = 0
  private var cachedDiskSizeMb: Float = 0f
  private var lastFreedMb: Float? = null
  private var webViewEngineBootstrapped = false
  private val autoScannedUrls = Collections.synchronizedSet(mutableSetOf<String>())
  private var backgroundedAtMillis: Long? = null
  private var lastRecordedHistoryUrl: String? = null
  private var lastRecordedHistoryAt: Long = 0L

  private val webViewCallbacks =
    WebViewCallbacks(
      onPageStarted = { tabId, url ->
        _tabs.update { list ->
          list.map {
            if (it.id == tabId) {
              val isSamePage = it.url == url
              it.copy(
                url = url,
                isLoading = true,
                progress = 10,
                isSecureHttps = url.startsWith("https://"),
                errorMessage = null,
                blockedAdsCount = if (isSamePage) it.blockedAdsCount else 0,
                lastActiveAt = System.currentTimeMillis(),
              )
            } else it
          }
        }
      },
      onPageFinished = { tabId, url, title, canBack, canForward ->
        _tabs.update { list ->
          list.map {
            if (it.id == tabId) {
              it.copy(
                url = url,
                title = title,
                isLoading = false,
                progress = 100,
                canGoBack = canBack,
                canGoForward = canForward,
                isSecureHttps = url.startsWith("https://"),
              )
            } else it
          }
        }
        persistStandardTabsSnapshot()
        val tab = _tabs.value.firstOrNull { it.id == tabId }
        val currentSettings = settings.value
        val pageHost = AdBlocker.normalizeDomain(url)
        if (tab != null &&
          !tab.isPrivate &&
          tabId == _activeTabId.value &&
          currentSettings.aiShieldAutoScanEnabled &&
          currentSettings.adBlockEnabled &&
          url.startsWith("http") &&
          !adBlocker.isSiteAllowlisted(pageHost, currentSettings.adBlockAllowlist) &&
          autoScannedUrls.add(url)
        ) {
          if (autoScannedUrls.size > 60) {
            autoScannedUrls.clear()
            autoScannedUrls.add(url)
          }
          runAiShieldScan(autoTriggered = true)
        }
      },
      onProgressChanged = { tabId, progress ->
        _tabs.update { list ->
          list.map {
            if (it.id == tabId) it.copy(progress = progress, isLoading = progress < 100) else it
          }
        }
      },
      onTitleReceived = { tabId, title ->
        _tabs.update { list ->
          list.map { if (it.id == tabId) it.copy(title = title) else it }
        }
      },
      onPageVisited = { tabId, title, url ->
        val tab = _tabs.value.firstOrNull { it.id == tabId }
        val now = System.currentTimeMillis()
        val isDuplicate = url == lastRecordedHistoryUrl && (now - lastRecordedHistoryAt) < 5_000L
        if (tab != null && !tab.isPrivate && !isDuplicate) {
          lastRecordedHistoryUrl = url
          lastRecordedHistoryAt = now
          viewModelScope.launch { repository.recordHistory(title, url) }
        }
      },
      onPageError = { tabId, message ->
        _tabs.update { list ->
          list.map {
            if (it.id == tabId) it.copy(isLoading = false, errorMessage = message) else it
          }
        }
      },
      onExternalLink = { url ->
        _tabs.update { list ->
          list.map { if (it.id == _activeTabId.value) it.copy(isLoading = false) else it }
        }
        if (settings.value.openExternalLinksPrompt) {
          _pendingExternalLink.value =
            PendingExternalLink(url = url, displayLabel = url.take(80))
        } else {
          launchExternalIntent(url)
        }
      },
      onLongPressLink = { url, isPrivate ->
        _pendingContextLink.value = PendingContextLink(url = url, isPrivateOrigin = isPrivate)
      },
      onDownloadRequested = { url, ua, disp, mime, isPrivate ->
        startDownload(url, ua, disp, mime, isPrivate)
      },
      onFileChooser = { callback, params ->
        fileChooserCallback?.onReceiveValue(null)
        fileChooserCallback = callback
        _openFileChooserEvent.tryEmit(params)
        true
      },
      onRendererGone = { tabId, didCrash ->
        destroyWebViewForTab(tabId)
        val tab = _tabs.value.firstOrNull { it.id == tabId }
        if (!didCrash && tabId == _activeTabId.value && tab != null && !tab.isHomePage && _isViewingBrowser.value) {
          // Realtime recovery: OS reclaimed memory for active tab — rebuild WebView seamlessly
          _tabs.update { list ->
            list.map {
              if (it.id == tabId) it.copy(isLoading = true, errorMessage = null, isHibernated = false) else it
            }
          }
          savedTabStates.remove(tabId)
          getOrCreateWebView(tab.copy(errorMessage = null, isHibernated = false))
        } else {
          _tabs.update { list ->
            list.map {
              if (it.id == tabId) {
                it.copy(
                  isLoading = false,
                  errorMessage =
                    if (didCrash) "Page renderer stopped unexpectedly. Tap Retry to reload."
                    else "Page unloaded to free memory. Tap Retry to restore.",
                )
              } else it
            }
          }
        }
      },
      onAdBlocked = { tabId, delta ->
        if (delta > 0) {
          val tab = _tabs.value.firstOrNull { it.id == tabId }
          _tabs.update { list ->
            list.map {
              if (it.id == tabId) it.copy(blockedAdsCount = it.blockedAdsCount + delta) else it
            }
          }
          shieldTelemetry.recordSecurityBlock(
            category = SecurityBlockCategory.ADS,
            rawHostOrUrl = tab?.url.orEmpty(),
            isPrivateTab = tab?.isPrivate == true,
            reason = "Ad/cosmetic element blocked",
            detectionSource = "Joy Shield AdBlocker",
            delta = delta,
            appendToLog = false,
          )
        }
      },
      onPopupBlocked = { tabId, blockedUrl ->
        val tab = _tabs.value.firstOrNull { it.id == tabId }
        shieldTelemetry.recordSecurityBlock(
          category = SecurityBlockCategory.POPUP,
          rawHostOrUrl = blockedUrl.ifBlank { tab?.url.orEmpty() },
          isPrivateTab = tab?.isPrivate == true,
          reason = "Blocked pop-up window attempt",
          detectionSource = "Joy Shield Pop-up Guard",
        )
      },
      onTrackerBlocked = { tabId, host, isPrivate ->
        shieldTelemetry.recordSecurityBlock(
          category = SecurityBlockCategory.TRACKER,
          rawHostOrUrl = host,
          isPrivateTab = isPrivate,
          reason = "Blocked third-party tracking request",
          detectionSource = "Joy Shield Anti-Tracker",
        )
        _tabs.update { list ->
          list.map { if (it.id == tabId) it.copy(blockedAdsCount = it.blockedAdsCount + 1) else it }
        }
      },
      onNotificationBlocked = { _, host, isPrivate ->
        shieldTelemetry.recordSecurityBlock(
          category = SecurityBlockCategory.NOTIFICATION,
          rawHostOrUrl = host,
          isPrivateTab = isPrivate,
          reason = "Blocked unsolicited notification permission request",
          detectionSource = "Joy Shield Notification Guard",
        )
      },
      onRedirectBlocked = { _, url, isPrivate ->
        shieldTelemetry.recordSecurityBlock(
          category = SecurityBlockCategory.REDIRECT,
          rawHostOrUrl = url,
          isPrivateTab = isPrivate,
          reason = "Prevented suspicious forced redirect",
          detectionSource = "Joy Shield Redirect Guard",
        )
      },
      onShouldBlockMainNavigation = { tabId, url, isPrivate ->
        val host = AdBlocker.normalizeDomain(url)
        val bypassed = sessionBypassedDomains[tabId]?.contains(host) == true
        if (bypassed) {
          false
        } else {
          val verdict = joyShieldEngine.evaluateNavigationUrl(url, settings.value)
          if (!verdict.allow) {
            shieldTelemetry.recordSecurityBlock(
              category = SecurityBlockCategory.MALICIOUS_SITE,
              rawHostOrUrl = host.ifBlank { url },
              isPrivateTab = isPrivate,
              reason = verdict.reason,
              detectionSource = verdict.detectionSource,
            )
            _activeSecurityWarning.value =
              SecurityWarningState(
                tabId = tabId,
                blockedUrl = url,
                domain = host,
                threatCategory = verdict.threatCategory ?: ThreatCategory.SCAM,
                severity = verdict.severity ?: SecurityWarningSeverity.CRITICAL,
                reason = verdict.reason,
                detectionSource = verdict.detectionSource,
              )
            _tabs.update { list ->
              list.map { if (it.id == tabId) it.copy(isLoading = false) else it }
            }
            true
          } else {
            false
          }
        }
      },
      onCriticalSslError = { tabId, url, detail, isPrivate ->
        val host = AdBlocker.normalizeDomain(url)
        shieldTelemetry.recordSecurityBlock(
          category = SecurityBlockCategory.SSL,
          rawHostOrUrl = host.ifBlank { url },
          isPrivateTab = isPrivate,
          reason = detail,
          detectionSource = "Chromium TLS Validator",
        )
        _activeSecurityWarning.value =
          SecurityWarningState(
            tabId = tabId,
            blockedUrl = url,
            domain = host,
            threatCategory = ThreatCategory.MALICIOUS_REDIRECT,
            severity = SecurityWarningSeverity.CRITICAL,
            reason = "Untrusted or invalid HTTPS certificate ($detail). Connection refused.",
            detectionSource = "Chromium TLS Certificate Check",
          )
        _tabs.update { list ->
          list.map { if (it.id == tabId) it.copy(isLoading = false) else it }
        }
      },
      onConsoleMessage = { level, message, isPrivate ->
        val safeMsg =
          if (isPrivate) "[Private Tab] ${JoyRustBridge.redactSensitiveText(message)}"
          else JoyRustBridge.redactSensitiveText(message)
        shieldTelemetry.recordConsoleMessage(level, safeMsg, isPrivate)
        if (settings.value.verboseDebugLogging) {
          JoyRustBridge.logDiagnostic("web-console", 0, "[$level] $safeMsg")
        }
      },
      onFailedResource = { url, detail, isPrivate ->
        shieldTelemetry.recordFailedResource(url, detail, isPrivate)
      },
      onRedirectHop = { fromUrl, toUrl, isPrivate ->
        shieldTelemetry.recordRedirectHop(fromUrl, toUrl, isPrivate)
      },
      onPageTimingMeasured = { url, loadMs, domReadyMs, isPrivate ->
        shieldTelemetry.recordPageTiming(url, loadMs, domReadyMs, isPrivate)
      },
      onShowCustomView = { tabId, customView, callback ->
        val prev = _fullscreenVideo.value
        if (prev != null && prev.callback !== callback) {
          runCatching { prev.callback.onCustomViewHidden() }
        }
        _fullscreenVideo.value = FullscreenVideoState(tabId = tabId, view = customView, callback = callback)
      },
      onHideCustomView = { _ ->
        exitFullscreenVideo()
      },
    )

  init {
    viewModelScope.launch {
      val initialSettings = settingsRepository.settingsFlow.first()
      val startupTrace =
        FirebaseInitializer.startPerfTrace(
          "joy_browser_startup",
          initialSettings.performanceMonitoringEnabled,
        )
      // Immediately initialize offline Joy Shield cache & privacy telemetry flags without blocking UI
      joyShieldCloudManager.initializeOfflineCache(initialSettings)
      FirebaseInitializer.configureTelemetryPrivacy(
        context = getApplication(),
        crashlyticsEnabled = initialSettings.crashlyticsEnabled,
        performanceEnabled = initialSettings.performanceMonitoringEnabled,
        shieldEnabled = initialSettings.adBlockEnabled,
        securityDbVersion = joyShieldCloudManager.status.value.databaseVersion,
        developerModeEnabled = initialSettings.developerModeUnlocked,
      )
      firebaseAuthManager.startObserving()

      prepareWebViewCacheDirectoriesAsync()
      repository.ensureDefaultShortcutsSeeded()
      _rustEngineStatus.value = JoyRustBridge.initCore(initialSettings.developerModeUnlocked)
      runCatching { WebView.setWebContentsDebuggingEnabled(initialSettings.webViewDebuggingEnabled) }
      applyDnsAndAdBlockConfig(initialSettings, bindWebViewProxy = false)
      restoreStandardTabsFromSnapshot(initialSettings.savedStandardTabsJson)
      if (initialSettings.fpsOverlayEnabled) liveFpsTracker.start()
      FirebaseInitializer.stopPerfTrace(startupTrace)

      // Async cloud bootstrap (never blocks startup or offline browsing)
      launch(Dispatchers.IO) {
        _isDeviceOnline.value = FirebaseInitializer.isOnline(getApplication())
        firebaseConfigManager.initializeAndFetch(forceRefresh = false)
        if (initialSettings.joyShieldAutoUpdateEnabled) {
          joyShieldCloudManager.checkAndUpdateDatabase(
            settings = initialSettings,
            perfEnabled = initialSettings.performanceMonitoringEnabled,
          )
        }
        JoyFcmCoordinator.syncTopicSubscriptions(
          securityAlerts = initialSettings.notifySecurityAlerts,
          browserUpdates = initialSettings.notifyBrowserUpdates,
          systemAnnouncements = initialSettings.notifySystemAnnouncements,
        )
      }

      // Listen for FCM background update signals (triggers verified HTTPS/Firestore sync)
      launch(Dispatchers.IO) {
        JoyFcmCoordinator.updateSignals.collect { signal ->
          val current = settings.value
          when (signal) {
            FcmUpdateSignal.THREAT_DB_UPDATE -> {
              if (current.joyShieldAutoUpdateEnabled) {
                joyShieldCloudManager.checkAndUpdateDatabase(current)
              }
            }
            FcmUpdateSignal.REMOTE_CONFIG_REFRESH -> {
              firebaseConfigManager.initializeAndFetch(forceRefresh = true)
            }
            FcmUpdateSignal.MAINTENANCE_NOTICE -> {
              firebaseConfigManager.initializeAndFetch(forceRefresh = true)
            }
          }
        }
      }

      settingsRepository.settingsFlow
        .drop(1)
        .distinctUntilChanged()
        .collect { current ->
          _isDeviceOnline.value = FirebaseInitializer.isOnline(getApplication())
          joyShieldCloudManager.applyPolicySettings(current)
          FirebaseInitializer.configureTelemetryPrivacy(
            context = getApplication(),
            crashlyticsEnabled = current.crashlyticsEnabled,
            performanceEnabled = current.performanceMonitoringEnabled,
            shieldEnabled = current.adBlockEnabled,
            securityDbVersion = joyShieldCloudManager.status.value.databaseVersion,
            developerModeEnabled = current.developerModeUnlocked,
          )
          runCatching { WebView.setWebContentsDebuggingEnabled(current.webViewDebuggingEnabled) }
          applyDnsAndAdBlockConfig(current, bindWebViewProxy = webViewEngineBootstrapped)
          syncLiveFpsTrackerState()
          // Update live WebViews textZoom and dark content setting
          webViewPool.forEach { (tabId, wv) ->
            val tab = _tabs.value.firstOrNull { it.id == tabId }
            wv.settings.textZoom = current.webTextZoom
            val darkWeb =
              (tab?.isPrivate == true) ||
                current.themeId.forcesDark ||
                current.themeId.forcesAmoled ||
                current.themeMode == ThemeMode.DARK ||
                current.themeMode == ThemeMode.AMOLED
            JoyWebViewFactory.applyDarkModeIfSupported(wv, darkWeb)
          }
        }
    }
  }

  private fun prepareWebViewCacheDirectoriesAsync() {
    viewModelScope.launch(Dispatchers.IO) {
      val app = getApplication<Application>()
      val cacheRoot = app.cacheDir
      runCatching {
        cacheRoot.mkdirs()
        File(cacheRoot, "WebView/Default/HTTP Cache/Code Cache/js").mkdirs()
        File(cacheRoot, "WebView/Default/HTTP Cache/Code Cache/wasm").mkdirs()
      }
      runCatching {
        val webViewDir = app.getDir("webview", android.content.Context.MODE_PRIVATE)
        listOf("variations_seed", "variations_seed_new").forEach { name ->
          val seedFile = File(webViewDir, name)
          if (seedFile.exists() && seedFile.length() == 0L) {
            seedFile.delete()
          }
        }
      }
    }
  }

  private fun ensureWebViewEngineBootstrapped() {
    if (!webViewEngineBootstrapped) {
      webViewEngineBootstrapped = true
      _isMultiProfileSupported.value = PrivateSessionCleanup.isMultiProfileIsolationSupported()
    }
    if (!localDohProxy.isProxyRunning() && settings.value.dnsEnabled && settings.value.dnsProviderId != "automatic") {
      applyDnsAndAdBlockConfig(settings.value, bindWebViewProxy = true)
    }
  }

  private fun applyDnsAndAdBlockConfig(current: BrowserSettings, bindWebViewProxy: Boolean) {
    val preset = DnsProviders.findById(current.dnsProviderId)
    localDohProxy.updateAdBlockRules(
      enabled = current.adBlockEnabled,
      customBlock = current.customBlocklist,
      allow = current.adBlockAllowlist,
      aiBlock = current.aiBlockedDomains,
    )
    localDohProxy.applyDnsConfig(
      enabled = current.dnsEnabled,
      provider = preset,
      customDohUrl = current.customDohUrl,
      bindWebViewProxy = bindWebViewProxy,
    )
  }

  private fun restoreStandardTabsFromSnapshot(rawJson: String) {
    if (rawJson.isBlank()) return
    runCatching {
      val snapshots = json.decodeFromString<List<SavedTabSnapshot>>(rawJson)
      if (snapshots.isNotEmpty()) {
        val restored =
          snapshots.map { snap ->
            BrowserTab(
              id = snap.id,
              url = snap.url,
              title = snap.title,
              isPrivate = false,
              isSecureHttps = snap.url.startsWith("https://"),
            )
          }
        val current = _tabs.value
        val isUntouchedInitial =
          current.size == 1 && current.first().isHomePage && !current.first().isPrivate && !_isViewingBrowser.value
        if (isUntouchedInitial) {
          _tabs.value = restored
          _activeTabId.value = restored.first().id
        } else {
          val existingIds = current.mapTo(mutableSetOf()) { it.id }
          val missingRestored = restored.filterNot { it.id in existingIds }
          if (missingRestored.isNotEmpty()) {
            _tabs.value = missingRestored + current
          }
        }
      }
    }
  }

  private fun persistStandardTabsSnapshot() {
    val standardTabs =
      _tabs.value
        .filter { !it.isPrivate }
        .map { SavedTabSnapshot(id = it.id, url = it.url, title = it.title) }
    viewModelScope.launch {
      settingsRepository.saveStandardTabsJson(json.encodeToString(standardTabs))
    }
  }

  fun activeTab(): BrowserTab? = _tabs.value.firstOrNull { it.id == _activeTabId.value }
  val currentTab: BrowserTab? get() = activeTab()

  private fun maxLiveWebViewsAllowed(): Int =
    if (settings.value.ultraLightRamMode) 1 else 3

  fun getOrCreateWebView(tab: BrowserTab, autoLoadUrl: Boolean = true): WebView {
    ensureWebViewEngineBootstrapped()
    val existing = webViewPool[tab.id]
    if (existing != null) {
      if (tab.id == _activeTabId.value && _isViewingBrowser.value && _isAppInForeground.value) {
        runCatching {
          existing.resumeTimers()
          existing.onResume()
        }
      }
      return existing
    }

    // Pause inactive WebViews and evict/hibernate excess WebViews immediately to keep RAM minimal
    val maxPool = maxLiveWebViewsAllowed()
    while (webViewPool.size >= maxPool) {
      val eldestEntry = webViewPool.entries.firstOrNull { it.key != _activeTabId.value && it.key != tab.id }
        ?: break
      hibernateTabInternal(eldestEntry.key)
    }

    val created =
      JoyWebViewFactory.createWebView(
        context = getApplication(),
        tab = tab,
        adBlocker = adBlocker,
        adBlockEnabledProvider = { settings.value.joyShieldEnabled && settings.value.adBlockEnabled },
        aggressiveAdBlockProvider = { settings.value.joyShieldEnabled && settings.value.aggressiveAdBlockEnabled },
        strictMaxModeProvider = { settings.value.joyShieldEnabled && settings.value.strictMaxShieldEnabled },
        blockPopupsProvider = { settings.value.joyShieldEnabled && settings.value.blockPopupsEnabled },
        antiTrackerProvider = { settings.value.joyShieldEnabled && settings.value.antiTrackerEnabled },
        antiRedirectProvider = { settings.value.joyShieldEnabled && settings.value.antiRedirectEnabled },
        notificationProtectionProvider = { settings.value.joyShieldEnabled && settings.value.notificationProtectionEnabled },
        notificationAllowedSitesProvider = { settings.value.notificationAllowedSites },
        thirdPartyScriptRestrictionProvider = { settings.value.joyShieldEnabled && settings.value.thirdPartyScriptRestrictionEnabled },
        enhancedFingerprintingProvider = { settings.value.joyShieldEnabled && settings.value.enhancedFingerprintingProtection },
        customBlocklistProvider = { settings.value.customBlocklist },
        allowlistProvider = { settings.value.adBlockAllowlist },
        aiBlocklistProvider = { settings.value.aiBlockedDomains },
        aiSelectorsProvider = { settings.value.aiCosmeticSelectors },
        thirdPartyCookiesProvider = { settings.value.thirdPartyCookiesEnabled },
        textZoomProvider = { settings.value.webTextZoom },
        darkWebContentProvider = {
          settings.value.themeId.forcesDark ||
            settings.value.themeId.forcesAmoled ||
            settings.value.themeMode == ThemeMode.DARK ||
            settings.value.themeMode == ThemeMode.AMOLED
        },
        dataSaverProvider = { settings.value.dataSaverEnabled },
        backgroundAudioProvider = { settings.value.backgroundAudioEnabled },
        callbacks = webViewCallbacks,
      )

    webViewPool[tab.id] = created
    runCatching {
      created.resumeTimers()
      created.onResume()
    }
    if (tab.isHibernated) {
      _tabs.update { list -> list.map { if (it.id == tab.id) it.copy(isHibernated = false) else it } }
    }

    if (autoLoadUrl) {
      val savedBundle = savedTabStates.remove(tab.id)
      val restoredList =
        if (savedBundle != null) {
          runCatching { created.restoreState(savedBundle) }.getOrNull()
        } else null
      if ((restoredList == null || restoredList.size == 0) && !tab.isHomePage) {
        loadUrlOnWebView(created, tab.url)
      }
    }
    return created
  }

  private fun loadUrlOnWebView(webView: WebView, url: String) {
    if (settings.value.doNotTrackEnabled) {
      webView.loadUrl(url, mapOf("DNT" to "1", "Sec-GPC" to "1"))
    } else {
      webView.loadUrl(url)
    }
  }

  fun navigateToInput(input: String, forceNewTab: Boolean = false, privateTab: Boolean? = null) {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return
    val currentSettings = settings.value
    val navTrace = FirebaseInitializer.startPerfTrace(
      "joy_browser_navigation",
      currentSettings.performanceMonitoringEnabled,
    )
    val securityVerdict = JoyRustBridge.validateAndClassifyUrl(trimmed)
    if (!securityVerdict.allowNavigation) {
      JoyRustBridge.logDiagnostic("joy-security", 1, "Blocked unsafe navigation URI: ${securityVerdict.reason}")
      _toastMessage.tryEmit(securityVerdict.reason)
      FirebaseInitializer.stopPerfTrace(navTrace, mapOf("verdict" to "blocked_rust"))
      return
    }
    val normalized =
      if (securityVerdict.classification == "SearchQuery") {
        BrowserRepository.normalizeUrlInput(trimmed)
      } else {
        securityVerdict.normalizedUrl.ifBlank { BrowserRepository.normalizeUrlInput(trimmed) }
      }
    _searchSuggestions.value = emptyList()
    val current = activeTab()
    val usePrivate = privateTab ?: (current?.isPrivate ?: false)

    val targetTab =
      if (forceNewTab || current == null || current.isPrivate != usePrivate) {
        val newTab =
          BrowserTab(
            url = normalized,
            title = BrowserRepository.extractDomain(normalized),
            isPrivate = usePrivate,
            isLoading = true,
            isSecureHttps = normalized.startsWith("https://"),
          )
        _tabs.update { it + newTab }
        _activeTabId.value = newTab.id
        newTab
      } else {
        val updated =
          current.copy(
            url = normalized,
            title = BrowserRepository.extractDomain(normalized),
            isLoading = true,
            isSecureHttps = normalized.startsWith("https://"),
            errorMessage = null,
          )
        _tabs.update { list -> list.map { if (it.id == current.id) updated else it } }
        updated
      }

    if (securityVerdict.classification != "SearchQuery") {
      val host = AdBlocker.normalizeDomain(normalized)
      val isBypassed = sessionBypassedDomains[targetTab.id]?.contains(host) == true
      if (!isBypassed) {
        val shieldVerdict = joyShieldEngine.evaluateNavigationUrl(normalized, currentSettings)
        if (!shieldVerdict.allow) {
          adBlocker.recordCosmeticBlocks(1)
          shieldTelemetry.recordSecurityBlock(
            category = SecurityBlockCategory.MALICIOUS_SITE,
            rawHostOrUrl = host.ifBlank { normalized },
            isPrivateTab = targetTab.isPrivate,
            reason = shieldVerdict.reason,
            detectionSource = shieldVerdict.detectionSource,
          )
          JoyRustBridge.logDiagnostic("joy-shield", 1, "Blocked domain by Joy Shield (${shieldVerdict.threatCategory?.name ?: "SECURITY"})")
          _tabs.update { list -> list.map { if (it.id == targetTab.id) it.copy(isLoading = false) else it } }
          _activeSecurityWarning.value =
            SecurityWarningState(
              tabId = targetTab.id,
              blockedUrl = normalized,
              domain = host,
              threatCategory = shieldVerdict.threatCategory ?: ThreatCategory.SCAM,
              severity = shieldVerdict.severity ?: SecurityWarningSeverity.CRITICAL,
              reason = shieldVerdict.reason,
              detectionSource = shieldVerdict.detectionSource,
            )
          _isViewingBrowser.value = true
          FirebaseInitializer.stopPerfTrace(navTrace, mapOf("verdict" to "blocked_shield"))
          return
        }
      }
    }

    _activeSecurityWarning.value = null
    JoyRustBridge.logDiagnostic("joy-network", 0, "Navigate class=${securityVerdict.classification} host=${if (usePrivate) "[private]" else securityVerdict.host}")
    FirebaseInitializer.stopPerfTrace(navTrace, mapOf("verdict" to "allowed"))
    _isViewingBrowser.value = true
    val wv = getOrCreateWebView(targetTab, autoLoadUrl = false)
    loadUrlOnWebView(wv, normalized)
    if (!targetTab.isPrivate) persistStandardTabsSnapshot()
  }

  fun openNewTab(isPrivate: Boolean, initialUrl: String = "joy://home", switchToIt: Boolean = true) {
    if (isPrivate) {
      _isMultiProfileSupported.value = PrivateSessionCleanup.isMultiProfileIsolationSupported()
    }
    val newTab =
      BrowserTab(
        url = initialUrl,
        title = if (isPrivate) "Private Tab" else "New Tab",
        isPrivate = isPrivate,
        isSecureHttps = initialUrl.startsWith("https://"),
      )
    _tabs.update { it + newTab }
    if (switchToIt) {
      _activeSecurityWarning.value = null
      _activeTabId.value = newTab.id
      _isViewingBrowser.value = isPrivate || initialUrl != "joy://home"
      if (isPrivate && initialUrl == "joy://home") {
        _currentNav.value = MainNavDestination.HOME
      }
      if (!newTab.isHomePage) {
        val wv = getOrCreateWebView(newTab, autoLoadUrl = false)
        loadUrlOnWebView(wv, initialUrl)
      }
    }
    if (!isPrivate) persistStandardTabsSnapshot()
  }

  fun selectTab(tabId: String) {
    exitFullscreenVideo()
    val prevId = _activeTabId.value
    val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
    if (prevId != null && prevId != tabId) {
      if (_activeSecurityWarning.value?.tabId != tabId) {
        _activeSecurityWarning.value = null
      }
      if (settings.value.ultraLightRamMode) {
        hibernateTabInternal(prevId)
      } else {
        webViewPool[prevId]?.onPause()
      }
    }
    _activeTabId.value = tab.id
    _isViewingBrowser.value = tab.isPrivate || !tab.isHomePage
    _currentNav.value = MainNavDestination.HOME
    webViewPool[tab.id]?.let { wv ->
      runCatching {
        wv.resumeTimers()
        wv.onResume()
      }
    }
  }

  fun duplicateTab(tabId: String) {
    val source = _tabs.value.firstOrNull { it.id == tabId } ?: return
    val copy =
      BrowserTab(
        url = source.url,
        title = source.title,
        isPrivate = source.isPrivate,
        desktopMode = source.desktopMode,
        isSecureHttps = source.isSecureHttps,
      )
    _tabs.update { it + copy }
    _activeTabId.value = copy.id
    _isViewingBrowser.value = copy.isPrivate || !copy.isHomePage
    if (!copy.isHomePage) {
      val wv = getOrCreateWebView(copy, autoLoadUrl = false)
      loadUrlOnWebView(wv, copy.url)
    }
    if (!copy.isPrivate) persistStandardTabsSnapshot()
    _toastMessage.tryEmit("Tab duplicated")
  }

  fun closeTab(tabId: String) {
    val closing = _tabs.value.firstOrNull { it.id == tabId } ?: return
    if (!closing.isHomePage) {
      _recentlyClosedStandardTab.value = closing.copy(isHibernated = false, isLoading = false)
      val record = com.example.browser.ClosedTabRecord(
        url = closing.url,
        title = closing.title,
        isPrivate = closing.isPrivate,
      )
      _recentlyClosedTabs.value = (listOf(record) + _recentlyClosedTabs.value).take(15)
    }

    val remainingPrivateAfter = _tabs.value.count { it.isPrivate && it.id != tabId }
    if (closing.isPrivate && remainingPrivateAfter == 0) {
      // Prompt or wipe clean immediately when last private tab is closed
      closeAllPrivateTabsImmediate()
      return
    }

    destroyWebViewForTab(tabId)
    val remaining = _tabs.value.filterNot { it.id == tabId }
    if (remaining.isEmpty()) {
      val fallback = BrowserTab(isPrivate = false)
      _tabs.value = listOf(fallback)
      _activeTabId.value = fallback.id
      _isViewingBrowser.value = false
    } else {
      _tabs.value = remaining
      if (_activeTabId.value == tabId) {
        val next = remaining.last()
        _activeTabId.value = next.id
        _isViewingBrowser.value = next.isPrivate || !next.isHomePage
      }
    }
    persistStandardTabsSnapshot()
  }

  fun restoreClosedRecord(record: com.example.browser.ClosedTabRecord) {
    _recentlyClosedTabs.value = _recentlyClosedTabs.value.filterNot { it == record }
    openNewTab(isPrivate = record.isPrivate, initialUrl = record.url, switchToIt = true)
  }

  fun updateTabGroup(tabId: String, newGroup: String) {
    _tabs.value = _tabs.value.map {
      if (it.id == tabId) it.copy(groupTag = newGroup) else it
    }
    persistStandardTabsSnapshot()
  }

  fun unlockPrivateTabsWithPin(inputPin: String): Boolean {
    val md = java.security.MessageDigest.getInstance("SHA-256")
    val hash = md.digest(inputPin.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    val targetHash = settings.value.privateTabsPinHash
    return if (hash == targetHash || targetHash.isBlank()) {
      _isPrivateUnlocked.value = true
      true
    } else {
      false
    }
  }

  fun lockPrivateTabsNow() {
    _isPrivateUnlocked.value = false
  }

  fun setPrivateTabsLock(enabled: Boolean, rawPin: String? = null) {
    viewModelScope.launch {
      settingsRepository.updatePrivateTabsLock(enabled, rawPin)
      if (!enabled) {
        _isPrivateUnlocked.value = true
      }
    }
  }

  fun openFileViewer(download: DownloadEntity) {
    _viewingFileDownload.value = download
  }

  fun closeFileViewer() {
    _viewingFileDownload.value = null
  }

  fun renameDownloadFile(download: DownloadEntity, newName: String) {
    viewModelScope.launch(Dispatchers.IO) {
      val oldFile = java.io.File(download.filePath)
      if (oldFile.exists()) {
        val parent = oldFile.parentFile ?: oldFile
        val newFile = java.io.File(parent, newName)
        if (oldFile.renameTo(newFile)) {
          val updated = download.copy(fileName = newName, filePath = newFile.absolutePath)
          db.downloadDao().update(updated)
          _viewingFileDownload.value = updated
          _toastMessage.tryEmit("Nama berkas berhasil diubah")
        } else {
          _toastMessage.tryEmit("Gagal mengubah nama berkas")
        }
      }
    }
  }

  fun deleteDownloadFile(download: DownloadEntity) {
    viewModelScope.launch(Dispatchers.IO) {
      val file = java.io.File(download.filePath)
      if (file.exists()) {
        file.delete()
      }
      db.downloadDao().deleteById(download.id)
      if (_viewingFileDownload.value?.id == download.id) {
        _viewingFileDownload.value = null
      }
      _toastMessage.tryEmit("Berkas unduhan dihapus")
    }
  }

  fun openReaderModeForActiveTab() {
    val tab = currentTab ?: return
    if (tab.isHomePage) return
    val wv = webViewPool[tab.id] ?: return
    wv.evaluateJavascript(
      """
      (function() {
        try {
          var article = document.querySelector('article') || document.querySelector('main') || document.querySelector('.post-content') || document.querySelector('.article-content') || document.body;
          var paras = Array.from(article.querySelectorAll('p')).map(function(p) { return p.innerText.trim(); }).filter(function(t) { return t.length > 20; });
          var title = document.title || '';
          var h1 = document.querySelector('h1');
          if (h1 && h1.innerText.trim()) { title = h1.innerText.trim(); }
          return JSON.stringify({ title: title, paragraphs: paras });
        } catch(e) {
          return JSON.stringify({ title: document.title, paragraphs: [] });
        }
      })()
      """.trimIndent()
    ) { result ->
      try {
        val jsonStr = result?.removeSurrounding("\"")?.replace("\\n", "\n")?.replace("\\\"", "\"") ?: "{}"
        val obj = org.json.JSONObject(jsonStr)
        val title = obj.optString("title", tab.title)
        val parasArray = obj.optJSONArray("paragraphs")
        val paras = mutableListOf<String>()
        if (parasArray != null) {
          for (i in 0 until parasArray.length()) {
            paras.add(parasArray.optString(i))
          }
        }
        val domain = Uri.parse(tab.url).host ?: tab.url
        _activeReaderArticle.value = com.example.ui.screens.ReaderArticleData(
          title = title,
          domain = domain,
          url = tab.url,
          paragraphs = paras,
        )
      } catch (e: Exception) {
        _toastMessage.tryEmit("Halaman ini tidak mendukung Mode Baca")
      }
    }
  }

  fun closeReaderMode() {
    _activeReaderArticle.value = null
  }

  fun getActivePageDomText(onResult: (title: String, url: String, content: String) -> Unit) {
    val tab = currentTab
    if (tab == null || tab.isHomePage) {
      onResult("Joy Browser", "joy://home", "")
      return
    }
    val wv = webViewPool[tab.id]
    if (wv == null) {
      onResult(tab.title, tab.url, "")
      return
    }
    wv.evaluateJavascript(
      """
      (function() {
        try {
          var article = document.querySelector('article') || document.querySelector('main') || document.body;
          return (article ? article.innerText : document.body.innerText) || '';
        } catch(e) { return ''; }
      })()
      """.trimIndent()
    ) { rawResult ->
      val text = rawResult?.removeSurrounding("\"")?.replace("\\n", "\n")?.replace("\\\"", "\"") ?: ""
      onResult(tab.title, tab.url, text.take(6000))
    }
  }

  fun closeOtherTabs(keepTabId: String) {
    val kept = _tabs.value.firstOrNull { it.id == keepTabId } ?: return
    val toClose = _tabs.value.filter { it.id != keepTabId }
    val privateToClose = toClose.filter { it.isPrivate }
    toClose.filter { !it.isPrivate }.forEach { destroyWebViewForTab(it.id) }

    if (privateToClose.isNotEmpty() && !kept.isPrivate) {
      val privateWvs = privateToClose.mapNotNull { webViewPool.remove(it.id) }
      viewModelScope.launch {
        PrivateSessionCleanup.destroyAndWipePrivateSession(getApplication(), privateWvs)
      }
    } else {
      privateToClose.forEach { destroyWebViewForTab(it.id) }
    }

    _tabs.value = listOf(kept)
    _activeTabId.value = kept.id
    persistStandardTabsSnapshot()
  }

  fun closeAllStandardTabs() {
    val standard = _tabs.value.filter { !it.isPrivate }
    standard.forEach { destroyWebViewForTab(it.id) }
    val privateRemaining = _tabs.value.filter { it.isPrivate }
    if (privateRemaining.isEmpty()) {
      val fresh = BrowserTab(isPrivate = false)
      _tabs.value = listOf(fresh)
      _activeTabId.value = fresh.id
      _isViewingBrowser.value = false
    } else {
      _tabs.value = privateRemaining
      _activeTabId.value = privateRemaining.last().id
      _isViewingBrowser.value = true
    }
    persistStandardTabsSnapshot()
  }

  fun requestCloseAllPrivateTabs() {
    if (_tabs.value.any { it.isPrivate }) {
      _showCloseAllPrivateDialog.value = true
    }
  }

  fun dismissCloseAllPrivateDialog() {
    _showCloseAllPrivateDialog.value = false
  }

  fun closeAllPrivateTabsImmediate() {
    _showCloseAllPrivateDialog.value = false
    val privateTabs = _tabs.value.filter { it.isPrivate }
    if (privateTabs.isEmpty()) return

    privateTabs.forEach { pt ->
      sessionBypassedDomains.remove(pt.id)
      if (_activeSecurityWarning.value?.tabId == pt.id) {
        _activeSecurityWarning.value = null
      }
    }
    val privateWebViews = privateTabs.mapNotNull { webViewPool.remove(it.id) }
    val remainingStandard = _tabs.value.filter { !it.isPrivate }

    if (remainingStandard.isEmpty()) {
      val fresh = BrowserTab(isPrivate = false)
      _tabs.value = listOf(fresh)
      _activeTabId.value = fresh.id
      _isViewingBrowser.value = false
    } else {
      _tabs.value = remainingStandard
      val activeStillExists = remainingStandard.any { it.id == _activeTabId.value }
      if (!activeStillExists) {
        val next = remainingStandard.last()
        _activeTabId.value = next.id
        _isViewingBrowser.value = !next.isHomePage
      }
    }

    viewModelScope.launch {
      PrivateSessionCleanup.destroyAndWipePrivateSession(getApplication(), privateWebViews)
      _toastMessage.tryEmit("Private session closed and data erased")
    }
  }

  fun reopenRecentlyClosedTab() {
    val closed = _recentlyClosedStandardTab.value ?: return
    _recentlyClosedStandardTab.value = null
    val reopened = closed.copy(id = java.util.UUID.randomUUID().toString(), isLoading = true)
    _tabs.update { it + reopened }
    _activeTabId.value = reopened.id
    _isViewingBrowser.value = !reopened.isHomePage
    if (!reopened.isHomePage) {
      val wv = getOrCreateWebView(reopened, autoLoadUrl = false)
      loadUrlOnWebView(wv, reopened.url)
    }
    persistStandardTabsSnapshot()
  }

  fun goBackFromSecurityWarning() {
    val warning = _activeSecurityWarning.value ?: return
    _activeSecurityWarning.value = null
    val wv = webViewPool[warning.tabId]
    if (wv != null && wv.canGoBack()) {
      wv.goBack()
    } else {
      goToHomeFromBrowser()
    }
  }

  fun continueAnywayOnSecurityWarning() {
    val warning = _activeSecurityWarning.value ?: return
    if (!warning.allowContinueAnyway) {
      _toastMessage.tryEmit("Direct bypass disabled for critical security threats")
      return
    }
    if (warning.domain.isNotBlank()) {
      sessionBypassedDomains.getOrPut(warning.tabId) { mutableSetOf() }.add(warning.domain)
    }
    _activeSecurityWarning.value = null
    val tab = _tabs.value.firstOrNull { it.id == warning.tabId } ?: return
    val updated = tab.copy(url = warning.blockedUrl, isLoading = true, errorMessage = null)
    _tabs.update { list -> list.map { if (it.id == tab.id) updated else it } }
    val wv = getOrCreateWebView(updated, autoLoadUrl = false)
    loadUrlOnWebView(wv, warning.blockedUrl)
  }

  fun goBackInBrowser(): Boolean {
    if (_activeSecurityWarning.value != null) {
      goBackFromSecurityWarning()
      return true
    }
    val tab = activeTab() ?: return false
    if (tab.isHomePage) {
      if (tab.isPrivate) {
        _isViewingBrowser.value = false
        _currentNav.value = MainNavDestination.TABS
        return true
      }
      _isViewingBrowser.value = false
      return true
    }
    val wv = webViewPool[tab.id]
    if (wv != null && wv.canGoBack()) {
      wv.goBack()
      return true
    }
    // Navigate back to Home for this tab
    destroyWebViewForTab(tab.id)
    savedTabStates.remove(tab.id)
    _tabs.update { list ->
      list.map {
        if (it.id == tab.id) it.copy(url = "joy://home", title = if (it.isPrivate) "Private Tab" else "New Tab", isLoading = false, canGoBack = false, errorMessage = null, isHibernated = false)
        else it
      }
    }
    if (!tab.isPrivate) {
      _isViewingBrowser.value = false
      persistStandardTabsSnapshot()
    }
    return true
  }

  fun goForwardInBrowser() {
    val tab = activeTab() ?: return
    webViewPool[tab.id]?.let { wv ->
      if (wv.canGoForward()) wv.goForward()
    }
  }

  fun reloadOrStop() {
    val tab = activeTab() ?: return
    if (tab.isHomePage) return
    _activeSecurityWarning.value = null
    val existing = webViewPool[tab.id]
    if (existing == null) {
      savedTabStates.remove(tab.id)
      val clearedTab = tab.copy(errorMessage = null, isLoading = true, isHibernated = false)
      _tabs.update { list -> list.map { if (it.id == tab.id) clearedTab else it } }
      val recreated = getOrCreateWebView(clearedTab, autoLoadUrl = false)
      loadUrlOnWebView(recreated, clearedTab.url)
      return
    }
    if (tab.isLoading) {
      existing.stopLoading()
      _tabs.update { list -> list.map { if (it.id == tab.id) it.copy(isLoading = false) else it } }
    } else {
      _tabs.update { list -> list.map { if (it.id == tab.id) it.copy(errorMessage = null, isLoading = true) else it } }
      if (existing.url.isNullOrBlank()) {
        loadUrlOnWebView(existing, tab.url)
      } else {
        existing.reload()
      }
    }
  }

  fun goToHomeFromBrowser() {
    exitFullscreenVideo()
    _activeSecurityWarning.value = null
    val tab = activeTab()
    if (tab != null && tab.isPrivate) {
      sessionBypassedDomains.remove(tab.id)
      destroyWebViewForTab(tab.id)
      savedTabStates.remove(tab.id)
      _tabs.update { list ->
        list.map { if (it.id == tab.id) it.copy(url = "joy://home", title = "Private Tab", isLoading = false, errorMessage = null, isHibernated = false) else it }
      }
      _isViewingBrowser.value = true
    } else {
      if (tab != null && settings.value.ultraLightRamMode) {
        hibernateTabInternal(tab.id)
      } else {
        webViewPool.values.forEach { runCatching { it.onPause() } }
      }
      _isViewingBrowser.value = false
      _currentNav.value = MainNavDestination.HOME
    }
  }

  fun toggleDesktopMode() {
    val tab = activeTab() ?: return
    val nextDesktop = !tab.desktopMode
    _tabs.update { list -> list.map { if (it.id == tab.id) it.copy(desktopMode = nextDesktop) else it } }
    webViewPool[tab.id]?.let { wv ->
      wv.settings.userAgentString =
        if (nextDesktop) {
          "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        } else {
          android.webkit.WebSettings.getDefaultUserAgent(getApplication())
        }
      wv.reload()
    }
    _toastMessage.tryEmit(if (nextDesktop) "Desktop site enabled" else "Mobile site enabled")
  }

  // --- FLOATING TOOLBOX ACTIONS ---
  fun toggleDataSaver() {
    val next = !settings.value.dataSaverEnabled
    viewModelScope.launch {
      settingsRepository.updateToolboxSettings(dataSaver = next)
      webViewPool.values.forEach { wv ->
        wv.settings.loadsImagesAutomatically = !next
        wv.settings.blockNetworkImage = next
      }
      _toastMessage.tryEmit(
        if (next) "Hemat Data aktif: Gambar & media berat diblokir"
        else "Hemat Data dinonaktifkan: Gambar dimuat normal"
      )
    }
  }

  fun boostRamNow() {
    viewModelScope.launch {
      val hibernated = hibernateAllInactiveTabsInternal(keepActiveId = _activeTabId.value)
      webViewPool.values.forEach { wv ->
        runCatching {
          wv.clearFormData()
        }
      }
      System.gc()
      _toastMessage.tryEmit("⚡ RAM Dibersihkan: $hibernated tab latar belakang dihibernasi!")
    }
  }

  fun cleanStorageCacheNow() {
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        val screenshotsDir = File(app.cacheDir, "screenshots")
        if (screenshotsDir.exists()) screenshotsDir.deleteRecursively()
        dohResolver.clearCache()
      }
      webViewPool.values.forEach { wv ->
        runCatching { wv.clearCache(true) }
      }
      _toastMessage.tryEmit("🧹 Ruang Penyimpanan Hemat: Cache & file sementara dibersihkan!")
    }
  }

  fun toggleBatterySaver() {
    val next = !settings.value.batterySaverEnabled
    viewModelScope.launch {
      settingsRepository.updateToolboxSettings(batterySaver = next)
      if (next) {
        settingsRepository.updatePerformanceSettings(refreshRateMode = RefreshRateMode.BATTERY_60HZ)
        _toastMessage.tryEmit("🔋 Hemat Baterai aktif: Layar dikunci 60Hz & konsumsi daya diminimalkan")
      } else {
        settingsRepository.updatePerformanceSettings(refreshRateMode = RefreshRateMode.AUTO_ADAPTIVE)
        _toastMessage.tryEmit("Hemat Baterai dinonaktifkan: Mode adaptif dipulihkan")
      }
    }
  }

  fun toggleTheaterMode() {
    val next = !settings.value.theaterModeEnabled
    viewModelScope.launch {
      settingsRepository.updateToolboxSettings(theaterMode = next)
      _toastMessage.tryEmit(
        if (next) "🎬 Mode Teater aktif: Layar tetap menyala & bebas gangguan saat menonton"
        else "Mode Teater dinonaktifkan"
      )
    }
  }

  fun toggleBackgroundAudio() {
    val next = !settings.value.backgroundAudioEnabled
    viewModelScope.launch {
      settingsRepository.updateToolboxSettings(backgroundAudio = next)
      webViewPool.values.forEach { wv ->
        wv.settings.mediaPlaybackRequiresUserGesture = !next
      }
      _toastMessage.tryEmit(
        if (next) "🎵 Audio Latar Belakang aktif: Musik tetap menyala saat beralih tab"
        else "Audio Latar Belakang dinonaktifkan"
      )
    }
  }

  fun activateGameMode() {
    viewModelScope.launch {
      settingsRepository.updatePerformanceSettings(refreshRateMode = RefreshRateMode.PEAK_NATIVE)
      _toastMessage.tryEmit("🎮 Mode Game aktif: Refresh Rate maksimal (hingga 180Hz) untuk gaming responsif!")
    }
  }

  fun toggleFloatingToolbox(enabled: Boolean? = null) {
    val next = enabled ?: !settings.value.floatingToolboxEnabled
    viewModelScope.launch {
      settingsRepository.updateToolboxSettings(floatingToolbox = next)
    }
  }

  fun getLiveWebView(tabId: String): WebView? = webViewPool[tabId]

  fun selectBottomNav(destination: MainNavDestination) {
    _isViewingBrowser.value = false
    _currentNav.value = destination
    webViewPool.values.forEach { runCatching { it.onPause() } }
    if (settings.value.ultraLightRamMode) {
      hibernateAllInactiveTabsInternal(keepActiveId = _activeTabId.value)
    }
  }

  fun openBrowserForActiveTab() {
    val tab = activeTab()
    if (tab == null) {
      openNewTab(isPrivate = false)
      return
    }
    _isViewingBrowser.value = tab.isPrivate || !tab.isHomePage
  }

  fun onSearchQueryChanged(query: String) {
    suggestJob?.cancel()
    if (!settings.value.searchSuggestionsEnabled || query.trim().length < 2) {
      _searchSuggestions.value = emptyList()
      return
    }
    suggestJob =
      viewModelScope.launch {
        delay(180)
        _searchSuggestions.value = suggestClient.fetchSuggestions(query)
      }
  }

  fun clearSuggestions() {
    _searchSuggestions.value = emptyList()
  }

  // Bookmarks
  fun toggleBookmarkForActiveTab() {
    val tab = activeTab() ?: return
    if (tab.isHomePage) return
    if (tab.isPrivate) {
      // Check if already bookmarked; if adding, ask confirmation!
      val already = bookmarks.value.any { it.url == tab.url }
      if (!already) {
        _pendingPrivateBookmarkConfirmation.value = tab.title to tab.url
        return
      }
    }
    viewModelScope.launch {
      val added = repository.toggleBookmark(tab.title, tab.url)
      _toastMessage.tryEmit(if (added) "Bookmarked" else "Bookmark removed")
    }
  }

  fun confirmPrivateBookmark() {
    val pair = _pendingPrivateBookmarkConfirmation.value ?: return
    _pendingPrivateBookmarkConfirmation.value = null
    viewModelScope.launch {
      repository.saveBookmark(BookmarkEntity(title = pair.first, url = pair.second))
      _toastMessage.tryEmit("Bookmark saved permanently")
    }
  }

  fun dismissPrivateBookmarkConfirmation() {
    _pendingPrivateBookmarkConfirmation.value = null
  }

  fun saveActivePageToReadingList() {
    val tab = activeTab() ?: return
    if (tab.isHomePage) return
    viewModelScope.launch {
      val added = repository.saveToReadingList(tab.title, tab.url)
      _toastMessage.tryEmit(
        if (added) "Saved to Reading List" else "Already in Reading List"
      )
    }
  }

  fun toggleReadingListRead(item: BookmarkEntity) {
    viewModelScope.launch {
      repository.toggleReadingListRead(item)
    }
  }

  fun saveBookmark(bookmark: BookmarkEntity) {
    viewModelScope.launch { repository.saveBookmark(bookmark) }
  }

  fun updateBookmark(bookmark: BookmarkEntity) {
    viewModelScope.launch { repository.updateBookmark(bookmark) }
  }

  fun deleteBookmark(id: Long) {
    viewModelScope.launch { repository.deleteBookmark(id) }
  }

  fun moveBookmark(fromIndex: Int, toIndex: Int) {
    val current = bookmarks.value
    viewModelScope.launch { repository.swapBookmarksOrder(current, fromIndex, toIndex) }
  }

  suspend fun exportBookmarksJson(): String = repository.exportBookmarksJson()

  fun importBookmarksJson(rawJson: String) {
    viewModelScope.launch {
      val count = runCatching { repository.importBookmarksJson(rawJson) }.getOrDefault(-1)
      _toastMessage.tryEmit(
        if (count >= 0) "Imported $count bookmarks" else "Invalid bookmark file",
      )
    }
  }

  // Shortcuts
  fun addCustomShortcut(title: String, url: String) {
    viewModelScope.launch {
      repository.addShortcut(title, url)
      _toastMessage.tryEmit("Shortcut added")
    }
  }

  fun updateShortcut(shortcut: ShortcutEntity) {
    viewModelScope.launch { repository.updateShortcut(shortcut) }
  }

  fun deleteShortcut(id: Long) {
    viewModelScope.launch { repository.deleteShortcut(id) }
  }

  fun moveShortcut(fromIndex: Int, toIndex: Int) {
    val list = shortcuts.value
    viewModelScope.launch { repository.swapShortcutsOrder(list, fromIndex, toIndex) }
  }

  fun restoreDefaultShortcuts() {
    viewModelScope.launch {
      repository.restoreDefaultShortcuts()
      _toastMessage.tryEmit("Default Google shortcuts restored")
    }
  }

  // History
  fun deleteHistoryEntry(id: Long) {
    viewModelScope.launch { repository.deleteHistoryEntry(id) }
  }

  fun deleteHistoryEntries(ids: List<Long>) {
    viewModelScope.launch { repository.deleteHistoryEntries(ids) }
  }

  fun clearHistoryRange(range: HistoryClearRange) {
    viewModelScope.launch {
      val back = range.millisBack
      if (back == null) {
        repository.clearAllHistory()
      } else {
        repository.clearHistorySince(System.currentTimeMillis() - back)
      }
      _toastMessage.tryEmit("History cleared (${range.label})")
    }
  }

  fun clearActiveSiteData(url: String) {
    val origin =
      runCatching {
        val parsed = Uri.parse(url)
        val scheme = parsed.scheme ?: "https"
        val host = parsed.host ?: return@runCatching null
        "$scheme://$host"
      }.getOrNull()
    viewModelScope.launch {
      if (origin != null) {
        runCatching { WebStorage.getInstance().deleteOrigin(origin) }
        val cm = CookieManager.getInstance()
        val cookieString = cm.getCookie(origin)
        if (!cookieString.isNullOrBlank()) {
          cookieString.split(";").forEach { part ->
            val name = part.substringBefore("=").trim()
            if (name.isNotBlank()) {
              cm.setCookie(origin, "$name=; Max-Age=0")
            }
          }
          cm.flush()
        }
      }
      activeTab()?.let { tab ->
        webViewPool[tab.id]?.let { wv ->
          wv.clearCache(true)
          wv.reload()
        }
      }
      val displayHost = BrowserRepository.extractDomain(url)
      _toastMessage.tryEmit("Cleared cookies & storage for $displayHost")
    }
  }

  // Clear Browsing Data (Standard Browsing)
  fun clearStandardBrowsingData(clearHistory: Boolean, clearCookies: Boolean, clearCache: Boolean) {
    viewModelScope.launch {
      if (clearHistory) {
        repository.clearAllHistory()
      }
      if (clearCookies) {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
      }
      if (clearCache) {
        webViewPool.forEach { (id, wv) ->
          val tab = _tabs.value.firstOrNull { it.id == id }
          if (tab?.isPrivate == false) {
            wv.clearCache(true)
            wv.clearFormData()
          }
        }
      }
      _toastMessage.tryEmit("Selected browsing data cleared")
    }
  }

  // Downloads (UC Browser-inspired Turbo Multi-Connection Engine + Joy Shield Safety Guard)
  private fun startDownload(
    url: String,
    userAgent: String,
    contentDisposition: String,
    mimeType: String,
    isPrivate: Boolean,
  ) {
    viewModelScope.launch {
      val current = settings.value
      val guessedName = url.substringBefore('?').substringAfterLast('/', "download.bin")
      val warning =
        joyShieldEngine.evaluateDownloadRisk(
          url = url,
          userAgent = userAgent,
          contentDisposition = contentDisposition,
          fileName = guessedName,
          mimeType = mimeType,
          isPrivate = isPrivate,
          settings = current,
        )
      if (warning != null) {
        shieldTelemetry.recordSecurityBlock(
          category = SecurityBlockCategory.DOWNLOAD,
          rawHostOrUrl = AdBlocker.normalizeDomain(url).ifBlank { url },
          isPrivateTab = isPrivate,
          reason = "${warning.fileName}: ${warning.reason}",
          detectionSource = warning.detectionSource,
        )
        JoyRustBridge.logDiagnostic("joy-download", 1, "Download warning (${warning.riskLevel}): ${warning.fileName}")
        _pendingDangerousDownload.value = warning
        return@launch
      }
      enqueueDownloadInternal(url, userAgent, contentDisposition, mimeType, isPrivate)
    }
  }

  fun confirmPendingDangerousDownload() {
    val warning = _pendingDangerousDownload.value ?: return
    _pendingDangerousDownload.value = null
    viewModelScope.launch {
      enqueueDownloadInternal(
        url = warning.url,
        userAgent = warning.userAgent,
        contentDisposition = warning.contentDisposition,
        mimeType = warning.mimeType,
        isPrivate = warning.isPrivate,
      )
    }
  }

  fun dismissPendingDangerousDownload() {
    _pendingDangerousDownload.value = null
    _toastMessage.tryEmit("Download cancelled by Joy Shield safety warning")
  }

  private suspend fun enqueueDownloadInternal(
    url: String,
    userAgent: String,
    contentDisposition: String,
    mimeType: String,
    isPrivate: Boolean,
  ) {
    val current = settings.value
    val dlTrace = FirebaseInitializer.startPerfTrace(
      "joy_download_start",
      current.performanceMonitoringEnabled,
    )
    val entity =
      downloadEngine.enqueueDownload(
        url = url,
        userAgent = userAgent,
        contentDisposition = contentDisposition,
        mimeType = mimeType,
        isPrivate = isPrivate,
        connectionMode = current.downloadConnectionsMode,
        maxConcurrent = current.maxConcurrentDownloads,
      )
    if (entity == null) {
      FirebaseInitializer.stopPerfTrace(dlTrace, mapOf("verdict" to "failed"))
      _toastMessage.tryEmit("Unable to start download")
      return
    }
    FirebaseInitializer.stopPerfTrace(dlTrace, mapOf("verdict" to "started"))
    if (isPrivate) {
      _pendingPrivateDownloadNotice.value = PendingPrivateDownloadNotice(entity.fileName)
    } else {
      _toastMessage.tryEmit("Downloading ${entity.fileName}")
    }
  }

  fun dismissPrivateDownloadNotice() {
    _pendingPrivateDownloadNotice.value = null
  }

  fun pauseDownload(id: Long) {
    downloadEngine.pauseDownload(id)
  }

  fun resumeDownload(id: Long) {
    downloadEngine.resumeDownload(
      id = id,
      connectionMode = settings.value.downloadConnectionsMode,
      maxConcurrent = settings.value.maxConcurrentDownloads,
    )
  }

  fun cancelDownload(entity: DownloadEntity) {
    downloadEngine.cancelDownload(entity.id)
    if (entity.systemDownloadId > 0) {
      downloadHelper.cancelSystemDownload(entity.systemDownloadId)
    }
  }

  fun retryDownload(entity: DownloadEntity) {
    if (entity.url.isBlank()) {
      _toastMessage.tryEmit("Original URL unavailable for retry")
      return
    }
    downloadEngine.retryDownload(
      id = entity.id,
      connectionMode = settings.value.downloadConnectionsMode,
      maxConcurrent = settings.value.maxConcurrentDownloads,
    )
  }

  fun openDownload(entity: DownloadEntity) {
    if (!downloadEngine.openDownloadedFile(entity) && !downloadHelper.openDownloadedFile(entity)) {
      _toastMessage.tryEmit("No app found to open ${entity.fileName}")
    }
  }

  fun shareDownload(entity: DownloadEntity) {
    if (!downloadEngine.shareDownloadedFile(entity) && !downloadHelper.shareDownloadedFile(entity)) {
      _toastMessage.tryEmit("Unable to share ${entity.fileName}")
    }
  }

  fun deleteDownload(entity: DownloadEntity) {
    downloadEngine.deleteDownload(entity)
    if (entity.systemDownloadId > 0) {
      downloadHelper.cancelSystemDownload(entity.systemDownloadId)
    }
  }

  fun clearCompletedDownloads() {
    viewModelScope.launch {
      downloadEngine.clearCompletedDownloads()
      _toastMessage.tryEmit("Completed downloads cleared")
    }
  }

  fun updateDownloadSettings(
    connectionsMode: String? = null,
    maxConcurrent: Int? = null,
    turboAcceleration: Boolean? = null,
  ) {
    viewModelScope.launch {
      settingsRepository.updateDownloadSettings(
        connectionsMode = connectionsMode,
        maxConcurrent = maxConcurrent,
        turboAcceleration = turboAcceleration,
      )
    }
  }

  // DNS & AdBlock Settings
  fun updateDnsEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.updateDnsSettings(enabled = enabled) }
  }

  fun selectDnsProvider(provider: DnsProviderPreset, customUrl: String? = null) {
    viewModelScope.launch {
      settingsRepository.updateDnsSettings(
        enabled = provider.id != "automatic",
        providerId = provider.id,
        customDohUrl = customUrl,
      )
      _toastMessage.tryEmit("DNS set to ${provider.name}")
    }
  }

  fun resetDnsToDefault() {
    viewModelScope.launch {
      settingsRepository.updateDnsSettings(
        enabled = true,
        providerId = DnsProviders.Cloudflare.id,
        customDohUrl = "",
      )
      _toastMessage.tryEmit("DNS reset to Cloudflare (1.1.1.1)")
    }
  }

  fun runDnsTest() {
    if (_isTestingDns.value) return
    _isTestingDns.value = true
    viewModelScope.launch {
      val s = settings.value
      val preset = DnsProviders.findById(s.dnsProviderId)
      val result = dohResolver.testEndpoint(preset, s.customDohUrl)
      _dnsTestResult.value = result
      shieldTelemetry.recordDnsLatency(result.latencyMs)
      _isTestingDns.value = false
    }
  }

  fun updateAdBlockEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.updateAdBlock(enabled) }
  }

  fun updateShieldSettings(
    aggressive: Boolean? = null,
    blockPopups: Boolean? = null,
    strictMax: Boolean? = null,
    aiAutoScan: Boolean? = null,
  ) {
    viewModelScope.launch {
      settingsRepository.updateShieldSettings(
        aggressive = aggressive,
        blockPopups = blockPopups,
        strictMax = strictMax,
        aiAutoScan = aiAutoScan,
      )
      reinjectActiveShieldScripts()
    }
  }

  private fun reinjectActiveShieldScripts() {
    activeTab()?.let { tab ->
      webViewPool[tab.id]?.let { wv ->
        val current = settings.value
        if (!current.joyShieldEnabled || !current.adBlockEnabled) return@let
        val pageHost = AdBlocker.normalizeDomain(tab.url)
        val notifAllowed = adBlocker.isSiteAllowlisted(pageHost, current.notificationAllowedSites)
        val script =
          CosmeticFilterEngine.buildShieldScript(
            aggressiveMode = current.aggressiveAdBlockEnabled,
            strictMaxMode = current.strictMaxShieldEnabled,
            blockPopups = current.blockPopupsEnabled,
            aiSelectors = current.aiCosmeticSelectors,
            notificationProtection = current.notificationProtectionEnabled,
            notificationAllowed = notifAllowed,
            fingerprintingProtection = current.enhancedFingerprintingProtection,
          )
        wv.evaluateJavascript(script, null)
      }
    }
  }

  fun setJoyShieldMasterEnabled(enabled: Boolean) {
    viewModelScope.launch {
      settingsRepository.setJoyShieldMasterEnabled(enabled)
      _toastMessage.tryEmit(if (enabled) "Joy Shield protection enabled" else "Joy Shield protection paused")
    }
  }

  fun selectProtectionLevel(level: JoyShieldProtectionLevel) {
    viewModelScope.launch {
      settingsRepository.applyProtectionLevel(level)
      reinjectActiveShieldScripts()
      _toastMessage.tryEmit("Protection Level set to ${level.label}")
    }
  }

  fun updateJoyShieldCategory(
    antiJudol: Boolean? = null,
    antiScam: Boolean? = null,
    antiPhishing: Boolean? = null,
    antiTracker: Boolean? = null,
    antiRedirect: Boolean? = null,
    downloadProtection: Boolean? = null,
  ) {
    viewModelScope.launch {
      settingsRepository.updateJoyShieldCategories(
        antiJudol = antiJudol,
        antiScam = antiScam,
        antiPhishing = antiPhishing,
        antiTracker = antiTracker,
        antiRedirect = antiRedirect,
        downloadProtection = downloadProtection,
      )
    }
  }

  fun updateNotificationProtection(enabled: Boolean) {
    viewModelScope.launch {
      settingsRepository.updateNotificationProtection(enabled)
      reinjectActiveShieldScripts()
    }
  }

  fun addNotificationAllowedSite(domain: String) {
    viewModelScope.launch { settingsRepository.addNotificationAllowedSite(domain) }
  }

  fun removeNotificationAllowedSite(domain: String) {
    viewModelScope.launch { settingsRepository.removeNotificationAllowedSite(domain) }
  }

  fun resetJoyShieldDefaults() {
    viewModelScope.launch {
      settingsRepository.resetJoyShieldDefaults()
      reinjectActiveShieldScripts()
      _toastMessage.tryEmit("Joy Shield reset to default Advanced protection")
    }
  }

  fun clearSecurityActivityHistory() {
    shieldTelemetry.resetAllCountersAndLogs()
    adBlocker.resetCounter()
    _toastMessage.tryEmit("Security activity history & counters cleared")
  }

  fun resetAiShieldState() {
    _aiShieldState.value = AiShieldUiState.Idle
  }

  fun runAiShieldScan(userInstruction: String? = null, autoTriggered: Boolean = false) {
    val tab = activeTab()
    if (tab == null || tab.isHomePage) {
      if (!autoTriggered) {
        _aiShieldState.value = AiShieldUiState.Error("Open a webpage first before scanning with AI Shield.")
      }
      return
    }
    val webView = webViewPool[tab.id]
    if (webView == null) {
      if (!autoTriggered) {
        _aiShieldState.value = AiShieldUiState.Error("Page is still loading. Try again in a moment.")
      }
      return
    }

    aiScanJob?.cancel()
    aiScanJob =
      viewModelScope.launch {
        _aiShieldState.value = AiShieldUiState.Scanning
        try {
          val telemetryJson = extractDomTelemetry(webView)
          if (telemetryJson.isBlank()) {
            _aiShieldState.value = AiShieldUiState.Error("Unable to inspect DOM on this page.")
            return@launch
          }
          val pageHost = AdBlocker.normalizeDomain(tab.url)
          val result = aiShieldAnalyzer.analyzePage(telemetryJson, userInstruction, pageHost)

          settingsRepository.addAiLearnedRules(
            domains = result.domainsToBlock,
            selectors = result.cssSelectorsToHide,
          )

          val domainSelectors =
            result.domainsToBlock.flatMap { dom ->
              listOf("iframe[src*=\"$dom\"]", "a[href*=\"$dom\"]", "script[src*=\"$dom\"]")
            }
          val liveScript =
            CosmeticFilterEngine.buildLiveCssInjectionScript(result.cssSelectorsToHide + domainSelectors)
          if (liveScript.isNotBlank()) {
            webViewPool[tab.id]?.evaluateJavascript(liveScript, null)
          }

          val totalApplied = result.domainsToBlock.size + result.cssSelectorsToHide.size
          _aiShieldState.value =
            AiShieldUiState.Success(
              result = result,
              appliedDomainsCount = result.domainsToBlock.size,
              appliedSelectorsCount = result.cssSelectorsToHide.size,
            )
          if (!autoTriggered || totalApplied > 0) {
            _toastMessage.tryEmit(
              if (totalApplied > 0) {
                "AI Shield applied ${result.domainsToBlock.size} domains & ${result.cssSelectorsToHide.size} CSS rules"
              } else {
                "AI Shield scan complete: ${result.threatLevel}"
              },
            )
          }
        } catch (e: TimeoutCancellationException) {
          Log.e(TAG, "AI Shield scan timed out", e)
          _aiShieldState.value = AiShieldUiState.Error("AI Shield scan timed out. Please try again.")
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.e(TAG, "AI Shield scan failed", e)
          _aiShieldState.value = AiShieldUiState.Error(e.localizedMessage ?: "AI Shield scan failed.")
        }
      }
  }

  private suspend fun extractDomTelemetry(webView: WebView): String {
    val raw =
      withTimeoutOrNull(4_000L) {
        suspendCancellableCoroutine<String?> { cont ->
          webView.evaluateJavascript(CosmeticFilterEngine.buildDomTelemetryScript()) { result ->
            if (cont.isActive) cont.resume(result)
          }
        }
      } ?: return ""

    if (raw == "null" || raw.isBlank()) return ""
    return runCatching {
      val parsed = JSONTokener(raw).nextValue()
      parsed as? String ?: raw
    }.getOrDefault(raw)
  }

  fun removeAiDomain(domain: String) {
    viewModelScope.launch { settingsRepository.removeAiDomain(domain) }
  }

  fun clearAiLearnedRules() {
    viewModelScope.launch {
      settingsRepository.clearAiLearnedRules()
      _aiShieldState.value = AiShieldUiState.Idle
      _toastMessage.tryEmit("AI-learned ad rules cleared")
    }
  }

  fun toggleShieldForActiveSite() {
    val tab = activeTab() ?: return
    if (tab.isHomePage) return
    val domain = AdBlocker.normalizeDomain(tab.url)
    if (domain.isBlank()) return
    val currentlyAllowlisted = adBlocker.isSiteAllowlisted(domain, settings.value.adBlockAllowlist)
    viewModelScope.launch {
      if (currentlyAllowlisted) {
        val matching = settings.value.adBlockAllowlist.filter {
          domain == it || domain.endsWith(".$it")
        }
        matching.forEach { settingsRepository.removeAllowlistDomain(it) }
        settingsRepository.removeAllowlistDomain(domain)
        _toastMessage.tryEmit("Shields UP for $domain")
      } else {
        settingsRepository.addAllowlistDomain(domain)
        _toastMessage.tryEmit("Shields DOWN for $domain")
      }
      webViewPool[tab.id]?.let { wv ->
        _tabs.update { list ->
          list.map { if (it.id == tab.id) it.copy(blockedAdsCount = 0, isLoading = true) else it }
        }
        wv.reload()
      }
    }
  }

  fun addAllowlistDomain(domain: String) {
    viewModelScope.launch { settingsRepository.addAllowlistDomain(domain) }
  }

  fun removeAllowlistDomain(domain: String) {
    viewModelScope.launch { settingsRepository.removeAllowlistDomain(domain) }
  }

  fun addCustomBlockDomain(domain: String) {
    viewModelScope.launch { settingsRepository.addCustomBlockDomain(domain) }
  }

  fun removeCustomBlockDomain(domain: String) {
    viewModelScope.launch { settingsRepository.removeCustomBlockDomain(domain) }
  }

  // Theme & Appearance
  fun selectTheme(themeId: JoyThemeId) {
    viewModelScope.launch { settingsRepository.updateTheme(themeId) }
  }

  fun selectThemeMode(mode: ThemeMode) {
    viewModelScope.launch { settingsRepository.updateThemeMode(mode) }
  }

  fun updateFontScale(scale: Float) {
    viewModelScope.launch { settingsRepository.updateFontScale(scale) }
  }

  fun updateEyeComfortSettings(enabled: Boolean? = null, warmth: Float? = null) {
    viewModelScope.launch { settingsRepository.updateEyeComfortSettings(enabled, warmth) }
  }

  fun exitFullscreenVideo() {
    val current = _fullscreenVideo.value ?: return
    _fullscreenVideo.value = null
    runCatching {
      (current.view.parent as? android.view.ViewGroup)?.removeView(current.view)
      current.callback.onCustomViewHidden()
    }
  }

  fun updateHomepageVisibility(greeting: Boolean? = null, bookmarks: Boolean? = null, recent: Boolean? = null) {
    viewModelScope.launch { settingsRepository.updateHomepageVisibility(greeting, bookmarks, recent) }
  }

  fun updateSearchSettings(suggestions: Boolean? = null, voice: Boolean? = null) {
    viewModelScope.launch { settingsRepository.updateSearchSettings(suggestions, voice) }
  }

  fun updatePrivacySettings(
    doNotTrack: Boolean? = null,
    thirdPartyCookies: Boolean? = null,
    autoCloseLeave: Boolean? = null,
    inactivityMinutes: Int? = null,
    closeOnExit: Boolean? = null,
  ) {
    viewModelScope.launch {
      settingsRepository.updatePrivacySettings(
        doNotTrack,
        thirdPartyCookies,
        autoCloseLeave,
        inactivityMinutes,
        closeOnExit,
      )
    }
  }

  fun updateBrowserBehavior(externalLinkPrompt: Boolean? = null) {
    viewModelScope.launch { settingsRepository.updateBrowserBehavior(externalLinkPrompt = externalLinkPrompt) }
  }

  fun updateAccessibilitySettings(
    highContrast: Boolean? = null,
    reducedMotion: Boolean? = null,
    compactDensity: Boolean? = null,
  ) {
    viewModelScope.launch {
      settingsRepository.updateAccessibilitySettings(highContrast, reducedMotion, compactDensity)
    }
  }

  fun onBuildNumberTapped() {
    val nowMs = System.currentTimeMillis()
    if (!settings.value.developerModeUnlocked) {
      val outcome =
        JoyRustBridge.processDeveloperTap(
          nowMs = nowMs,
          alreadyUnlocked = false,
        )
      if (outcome.unlocked) {
        viewModelScope.launch {
          settingsRepository.updateDeveloperSettings(unlocked = true)
          _toastMessage.tryEmit("Developer Mode has been enabled.")
        }
      } else {
        val rem = outcome.remainingTaps.coerceIn(1, 6)
        _toastMessage.tryEmit(
          "You are $rem ${if (rem == 1) "step" else "steps"} away from becoming a developer.",
        )
      }
    } else {
      if (nowMs - lastDeveloperDisableTapAt > 2_500L) {
        developerDisableTapCount = 0
      }
      lastDeveloperDisableTapAt = nowMs
      developerDisableTapCount++
      if (developerDisableTapCount >= 7) {
        developerDisableTapCount = 0
        _showDisableDeveloperConfirm.value = true
      } else {
        val rem = 7 - developerDisableTapCount
        _toastMessage.tryEmit("Developer Mode is enabled ($rem more taps to lock)")
      }
    }
  }

  fun confirmDisableDeveloperMode() {
    _showDisableDeveloperConfirm.value = false
    developerDisableTapCount = 0
    updateDeveloperSettings(unlocked = false, webViewDebugging = false)
    _toastMessage.tryEmit("Developer Mode has been disabled.")
  }

  fun dismissDisableDeveloperConfirm() {
    _showDisableDeveloperConfirm.value = false
    developerDisableTapCount = 0
  }

  fun unlockDeveloperMode() {
    if (settings.value.developerModeUnlocked) {
      _toastMessage.tryEmit("Developer Mode is already enabled")
      return
    }
    viewModelScope.launch {
      JoyRustBridge.resetDeveloperTapState(true)
      settingsRepository.updateDeveloperSettings(unlocked = true)
      _toastMessage.tryEmit("Developer Mode has been enabled.")
    }
  }

  fun updateDeveloperSettings(unlocked: Boolean? = null, webViewDebugging: Boolean? = null) {
    viewModelScope.launch {
      if (unlocked != null) {
        JoyRustBridge.resetDeveloperTapState(unlocked)
      }
      settingsRepository.updateDeveloperSettings(unlocked, webViewDebugging)
      if (webViewDebugging != null) {
        runCatching { WebView.setWebContentsDebuggingEnabled(webViewDebugging) }
      }
    }
  }

  fun updateDeveloperFlags(
    fpsOverlay: Boolean? = null,
    verboseLogging: Boolean? = null,
    experimentalQuic: Boolean? = null,
  ) {
    viewModelScope.launch {
      settingsRepository.updateDeveloperFlags(
        fpsOverlay = fpsOverlay,
        verboseLogging = verboseLogging,
        experimentalQuic = experimentalQuic,
      )
      syncLiveFpsTrackerState()
    }
  }

  fun inspectUrlReputation(rawInput: String) {
    val clean = rawInput.trim()
    if (clean.isBlank()) return
    _urlReputationTestResult.value = UrlReputationInspector.inspect(clean, settings.value)
  }

  fun runRedirectDebugProbe() {
    val testTarget = "https://redirect-probe.example/hop?url=https%3A%2F%2Fpromo-bonus-claim.example"
    val verdict = joyShieldEngine.evaluateNavigationUrl(testTarget, settings.value)
    shieldTelemetry.recordRedirectHop(
      fromUrl = "https://redirect-probe.example",
      toUrl = "https://promo-bonus-claim.example",
      isPrivateTab = false,
    )
    if (!verdict.allow) {
      shieldTelemetry.recordSecurityBlock(
        category = SecurityBlockCategory.REDIRECT,
        rawHostOrUrl = "promo-bonus-claim.example",
        isPrivateTab = false,
        reason = "Developer probe intercepted suspicious redirect",
        detectionSource = verdict.detectionSource,
      )
      _toastMessage.tryEmit("Redirect probe intercepted (${verdict.threatCategory?.label ?: "Redirect"})")
    } else {
      _toastMessage.tryEmit("Redirect probe completed: no redirect trap flagged under current level")
    }
  }

  fun runPopupDebugProbe() {
    shieldTelemetry.recordSecurityBlock(
      category = SecurityBlockCategory.POPUP,
      rawHostOrUrl = "popup-probe.local",
      isPrivateTab = false,
      reason = "Developer probe simulated window.open pop-up block",
      detectionSource = "Joy Shield Pop-up Guard (Probe)",
    )
    _toastMessage.tryEmit("Pop-up guard probe recorded (+1 Pop-up blocked)")
  }

  fun clearDebugLogs() {
    JoyRustBridge.logDiagnostic("developer", 0, "Debug telemetry and live console logs cleared")
    shieldTelemetry.clearDebugTelemetryOnly()
    _urlReputationTestResult.value = null
    _toastMessage.tryEmit("Debug telemetry & console logs cleared")
  }

  fun resetDeveloperPreferences() {
    viewModelScope.launch {
      settingsRepository.resetDeveloperPreferences()
      runCatching { WebView.setWebContentsDebuggingEnabled(false) }
      syncLiveFpsTrackerState()
      _toastMessage.tryEmit("Developer preferences reset to safe defaults")
    }
  }

  private fun syncLiveFpsTrackerState() {
    if (monitorSubscribers > 0 || (settings.value.fpsOverlayEnabled && _isAppInForeground.value)) {
      liveFpsTracker.start()
    } else {
      liveFpsTracker.stop()
    }
  }

  fun getRustDiagnosticReport(): RustDiagnosticReport =
    JoyRustBridge.buildDiagnosticReport(
      ramUsedPercent = _memorySnapshot.value.deviceUsedPercent,
      activeTabs = _tabs.value.size,
    )

  fun buildRedactedDiagnosticReportJson(): String =
    JoyRustBridge.formatDiagnosticReportText(
      ramUsedPercent = _memorySnapshot.value.deviceUsedPercent,
      activeTabs = _tabs.value.size,
    )



  fun restoreAllSettingsDefaults() {
    viewModelScope.launch {
      settingsRepository.restoreDefaults()
      _toastMessage.tryEmit("Settings restored to defaults")
    }
  }

  // External link & context link & file upload handling
  fun confirmExternalLink() {
    val link = _pendingExternalLink.value ?: return
    _pendingExternalLink.value = null
    launchExternalIntent(link.url)
  }

  fun dismissExternalLink() {
    _pendingExternalLink.value = null
  }

  private fun launchExternalIntent(url: String) {
    val intent =
      runCatching {
        if (url.startsWith("intent://")) {
          Intent.parseUri(url, Intent.URI_INTENT_SCHEME).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            component = null
            selector = null
          }
        } else {
          Intent(Intent.ACTION_VIEW, Uri.parse(url))
        }
      }.getOrNull() ?: return
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { getApplication<Application>().startActivity(intent) }
      .onFailure { _toastMessage.tryEmit("No application available to handle link") }
  }

  fun dismissContextLink() {
    _pendingContextLink.value = null
  }

  fun deliverFileChooserResult(uris: List<Uri>) {
    fileChooserCallback?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
    fileChooserCallback = null
  }

  // Performance, 1-180Hz Display Refresh Rate & Windows-Style Live Task Manager
  fun startTaskMonitor() {
    monitorSubscribers++
    if (monitorSubscribers == 1) {
      liveFpsTracker.start()
    }
    if (monitorJob?.isActive == true) return
    monitorJob =
      viewModelScope.launch {
        var tick = 0
        while (isActive) {
          if (tick % 5 == 0) {
            cachedDiskSizeMb = withContext(Dispatchers.IO) { MemoryMonitor.measureAppCacheMb(getApplication()) }
          }
          refreshTaskSnapshotNow(lastFreedMb)
          tick++
          delay(1000L)
        }
      }
  }

  fun stopTaskMonitor() {
    monitorSubscribers = (monitorSubscribers - 1).coerceAtLeast(0)
    if (monitorSubscribers == 0) {
      if (!settings.value.fpsOverlayEnabled) {
        liveFpsTracker.stop()
      }
      monitorJob?.cancel()
      monitorJob = null
    }
  }

  fun updateDisplayRefreshInfo(info: DisplayRefreshInfo) {
    val measured = _displayRefreshInfo.value.liveMeasuredFps
    _displayRefreshInfo.value = info.copy(liveMeasuredFps = measured)
  }

  fun updatePerformanceSettings(
    ultraLightRam: Boolean? = null,
    autoSleepBackground: Boolean? = null,
    refreshRateMode: RefreshRateMode? = null,
  ) {
    viewModelScope.launch {
      settingsRepository.updatePerformanceSettings(ultraLightRam, autoSleepBackground, refreshRateMode)
      if (ultraLightRam == true) {
        hibernateAllInactiveTabsInternal(keepActiveId = _activeTabId.value)
      }
      refreshTaskSnapshotNow(lastFreedMb)
    }
  }

  fun hibernateTab(tabId: String) {
    if (hibernateTabInternal(tabId)) {
      _toastMessage.tryEmit("Tab put to sleep to save RAM")
    }
    refreshTaskSnapshotNow(lastFreedMb)
  }

  fun hibernateAllInactiveTabs() {
    val count = hibernateAllInactiveTabsInternal(keepActiveId = if (_isViewingBrowser.value) _activeTabId.value else null)
    _toastMessage.tryEmit(
      if (count > 0) "$count inactive tab(s) put to sleep" else "No inactive WebViews running",
    )
    refreshTaskSnapshotNow(lastFreedMb)
  }

  fun wakeOrSwitchToTab(tabId: String) {
    selectTab(tabId)
  }

  fun endTask(entry: TaskProcessEntry) {
    when {
      entry.tabId != null -> {
        closeTab(entry.tabId)
        _toastMessage.tryEmit("Ended tab process")
      }
      entry.id == "ai_shield" -> {
        aiScanJob?.cancel()
        _aiShieldState.value = AiShieldUiState.Idle
        _toastMessage.tryEmit("AI Shield task stopped")
      }
      entry.id == "doh_proxy" -> {
        dohResolver.clearCache()
        dohResolver.evictIdleConnections()
        localDohProxy.purgeAndReset()
        _toastMessage.tryEmit("DoH proxy & DNS cache cleared")
      }
      entry.id == "cache_storage" -> {
        clearStandardBrowsingData(clearHistory = false, clearCookies = false, clearCache = true)
        viewModelScope.launch {
          withContext(Dispatchers.IO) {
            getApplication<Application>().cacheDir.listFiles()?.forEach { child ->
              if (child.name != "WebView") child.deleteRecursively()
            }
          }
          cachedDiskSizeMb = withContext(Dispatchers.IO) { MemoryMonitor.measureAppCacheMb(getApplication()) }
          refreshTaskSnapshotNow(lastFreedMb)
        }
      }
      entry.id == "joy_shield" -> {
        adBlocker.resetCounter()
        _toastMessage.tryEmit("Shield session counter reset")
      }
      else -> optimizeMemoryNow()
    }
    refreshTaskSnapshotNow(lastFreedMb)
  }

  fun optimizeMemoryNow() {
    viewModelScope.launch {
      val beforePss = _memorySnapshot.value.appTotalPssMb.takeIf { it > 0f }
        ?: MemoryMonitor.sampleProcessMemory(
          getApplication(),
          appStartElapsedMs,
          _memorySnapshot.value.historyMb,
          _memorySnapshot.value.peakAppPssMb,
          cachedDiskSizeMb,
          null,
        ).appTotalPssMb

      val sleptTabs = hibernateAllInactiveTabsInternal(keepActiveId = if (_isViewingBrowser.value) _activeTabId.value else null)
      webViewPool.values.forEach { wv ->
        runCatching { wv.clearCache(false) }
      }
      dohResolver.clearCache()
      dohResolver.evictIdleConnections()
      autoScannedUrls.clear()
      System.gc()
      delay(180L)
      cachedDiskSizeMb = withContext(Dispatchers.IO) { MemoryMonitor.measureAppCacheMb(getApplication()) }
      val afterSnap =
        MemoryMonitor.sampleProcessMemory(
          context = getApplication(),
          appStartElapsedMs = appStartElapsedMs,
          previousHistory = _memorySnapshot.value.historyMb,
          previousPeakMb = _memorySnapshot.value.peakAppPssMb,
          cachedDiskSizeMb = cachedDiskSizeMb,
          lastFreedMb = null,
        )
      val freed = (beforePss - afterSnap.appTotalPssMb).coerceAtLeast(0f)
      lastFreedMb = freed
      _memorySnapshot.value = afterSnap.copy(lastFreedMb = freed)
      refreshTaskSnapshotNow(freed)
      _toastMessage.tryEmit(
        if (freed >= 0.5f) {
          "RAM optimized · Freed ${MemoryMonitor.formatMb(freed)} ($sleptTabs tab(s) slept)"
        } else {
          "RAM optimized · $sleptTabs inactive tab(s) put to sleep"
        },
      )
    }
  }

  private fun refreshTaskSnapshotNow(freedMb: Float?) {
    val snap =
      MemoryMonitor.sampleProcessMemory(
        context = getApplication(),
        appStartElapsedMs = appStartElapsedMs,
        previousHistory = _memorySnapshot.value.historyMb,
        previousPeakMb = _memorySnapshot.value.peakAppPssMb,
        cachedDiskSizeMb = cachedDiskSizeMb,
        lastFreedMb = freedMb,
      )
    _memorySnapshot.value = snap

    val currentSettings = settings.value
    val liveCount = webViewPool.size.coerceAtLeast(1)
    val perLiveTabEstMb =
      if (webViewPool.isEmpty()) 0f
      else ((snap.nativeHeapMb + snap.graphicsMb) / liveCount).coerceIn(6f, 95f)

    val list = buildList {
      add(
        TaskProcessEntry(
          id = "core_ui",
          name = "Joy Browser Core (UI & ART)",
          subtitle = "Main Jetpack Compose & App Runtime",
          category = TaskCategory.CORE,
          status = TaskStatus.RUNNING,
          memoryMb = snap.javaHeapUsedMb + snap.codeMb + snap.systemOtherMb,
          detailStat = "${snap.threadCount} threads · Up ${MemoryMonitor.formatDuration(snap.uptimeSeconds)}",
          canPurgeOrRestart = true,
        )
      )
      add(
        TaskProcessEntry(
          id = "native_engine",
          name = "Chromium & Graphics Heap",
          subtitle = "WebView native C++ & GPU textures",
          category = TaskCategory.CORE,
          status = if (webViewPool.isNotEmpty()) TaskStatus.RUNNING else TaskStatus.IDLE,
          memoryMb = snap.nativeHeapMb + snap.graphicsMb,
          detailStat = "${webViewPool.size}/${maxLiveWebViewsAllowed()} active WebView(s)",
        )
      )

      _tabs.value.forEach { tab ->
        val isLive = tab.id in webViewPool
        val isActiveViewing = tab.id == _activeTabId.value && _isViewingBrowser.value
        val tabStatus =
          when {
            isLive && isActiveViewing -> TaskStatus.RUNNING
            isLive -> TaskStatus.BACKGROUND
            tab.isHibernated -> TaskStatus.SLEEPING
            else -> TaskStatus.IDLE
          }
        val memEst = if (isLive) perLiveTabEstMb else 0.2f
        val prefix = if (tab.isPrivate) "[Private] " else ""
        add(
          TaskProcessEntry(
            id = "tab_${tab.id}",
            name = "$prefix${tab.title.ifBlank { "New Tab" }}",
            subtitle = if (tab.isHomePage) "joy://home" else tab.url,
            category = TaskCategory.TAB,
            status = tabStatus,
            memoryMb = memEst,
            detailStat =
              if (isLive) "${tab.blockedAdsCount} ads blocked · Live renderer"
              else "Sleeping · 0 MB WebView",
            canEndTask = true,
            canSleep = isLive && !tab.isHomePage,
            tabId = tab.id,
          )
        )
      }

      add(
        TaskProcessEntry(
          id = "doh_proxy",
          name = "Encrypted DoH DNS Proxy",
          subtitle = "${dnsProxyStatus.value.activeProviderName} · 127.0.0.1",
          category = TaskCategory.NETWORK,
          status = if (localDohProxy.isProxyRunning()) TaskStatus.RUNNING else TaskStatus.STOPPED,
          memoryMb = 1.2f + (dohResolver.cacheSize() * 0.01f),
          detailStat = "Port ${localDohProxy.activePort()} · ${dohResolver.cacheSize()} DNS cached",
          canPurgeOrRestart = true,
        )
      )

      add(
        TaskProcessEntry(
          id = "joy_shield",
          name = "Joy Shield & AdBlocker",
          subtitle = if (currentSettings.strictMaxShieldEnabled) "Strict Max Mode active" else "Standard Shield",
          category = TaskCategory.SHIELD,
          status = if (currentSettings.adBlockEnabled) TaskStatus.RUNNING else TaskStatus.PAUSED,
          memoryMb = 1.8f,
          detailStat = "${adBlocker.blockedCount.value} blocked · ${currentSettings.aiBlockedDomains.size + currentSettings.aiCosmeticSelectors.size} AI rules",
          canPurgeOrRestart = true,
        )
      )

      add(
        TaskProcessEntry(
          id = "ai_shield",
          name = "AI Shield Analyzer (Gemini)",
          subtitle = if (currentSettings.aiShieldAutoScanEnabled) "Auto-scan enabled" else "On-demand scan",
          category = TaskCategory.AI,
          status = if (_aiShieldState.value is AiShieldUiState.Scanning) TaskStatus.RUNNING else TaskStatus.IDLE,
          memoryMb = if (_aiShieldState.value is AiShieldUiState.Scanning) 4.5f else 0.4f,
          detailStat = if (_aiShieldState.value is AiShieldUiState.Scanning) "Analyzing page DOM..." else "Standby",
          canEndTask = _aiShieldState.value is AiShieldUiState.Scanning,
        )
      )

      add(
        TaskProcessEntry(
          id = "cache_storage",
          name = "WebView & App Cache",
          subtitle = "Local HTTP & JS code cache",
          category = TaskCategory.STORAGE,
          status = TaskStatus.IDLE,
          memoryMb = snap.cacheSizeMb,
          detailStat = "Disk storage · Tap purge to clean",
          canPurgeOrRestart = true,
        )
      )
    }
    _taskProcesses.value = list
  }

  private fun hibernateTabInternal(tabId: String): Boolean {
    val wv = webViewPool.remove(tabId) ?: return false
    val bundle = Bundle()
    runCatching { wv.saveState(bundle) }
    savedTabStates[tabId] = bundle
    JoyWebViewFactory.disposeWebView(wv)
    _tabs.update { list ->
      list.map { if (it.id == tabId) it.copy(isHibernated = true, isLoading = false) else it }
    }
    return true
  }

  private fun hibernateAllInactiveTabsInternal(keepActiveId: String?): Int {
    val targetIds = webViewPool.keys.filter { it != keepActiveId }
    var count = 0
    for (id in targetIds) {
      if (hibernateTabInternal(id)) count++
    }
    return count
  }

  @Suppress("DEPRECATION")
  fun onTrimMemoryLevel(level: Int) {
    when {
      level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> {
        hibernateAllInactiveTabsInternal(keepActiveId = null)
        if (!_isAppInForeground.value) {
          savedTabStates.clear()
        }
        dohResolver.clearCache()
        dohResolver.evictIdleConnections()
        autoScannedUrls.clear()
      }
      level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
        level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
        level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
        hibernateAllInactiveTabsInternal(keepActiveId = if (_isViewingBrowser.value && _isAppInForeground.value) _activeTabId.value else null)
        webViewPool.values.forEach { runCatching { it.clearCache(false) } }
        dohResolver.evictIdleConnections()
      }
    }
  }

  // Lifecycle hooks for private session security & background RAM minimization
  fun onAppBackgrounded() {
    _isAppInForeground.value = false
    liveFpsTracker.stop()
    backgroundedAtMillis = System.currentTimeMillis()
    if (settings.value.autoClosePrivateOnLeave && _tabs.value.any { it.isPrivate }) {
      closeAllPrivateTabsImmediate()
    }
    webViewPool.values.forEach { wv ->
      runCatching {
        wv.onPause()
        wv.pauseTimers()
      }
    }
    if (settings.value.autoSleepOnBackground) {
      // Sleep ALL WebViews (including active tab's saved bundle) for zero WebView RAM in background
      hibernateAllInactiveTabsInternal(keepActiveId = null)
      dohResolver.evictIdleConnections()
    }
  }

  fun onAppForegrounded() {
    _isAppInForeground.value = true
    if (monitorSubscribers > 0 || settings.value.fpsOverlayEnabled) {
      liveFpsTracker.start()
    }
    val bgAt = backgroundedAtMillis
    backgroundedAtMillis = null
    val timeoutMin = settings.value.autoClosePrivateInactivityMinutes
    if (bgAt != null && timeoutMin > 0 && _tabs.value.any { it.isPrivate }) {
      val elapsed = System.currentTimeMillis() - bgAt
      if (elapsed >= timeoutMin * 60_000L) {
        closeAllPrivateTabsImmediate()
      }
    }
    val activeId = _activeTabId.value
    if (activeId != null && _isViewingBrowser.value) {
      webViewPool[activeId]?.let { wv ->
        runCatching {
          wv.resumeTimers()
          wv.onResume()
        }
      }
    }
  }

  private fun destroyWebViewForTab(tabId: String) {
    if (_fullscreenVideo.value?.tabId == tabId) {
      exitFullscreenVideo()
    }
    if (_activeSecurityWarning.value?.tabId == tabId) {
      _activeSecurityWarning.value = null
    }
    sessionBypassedDomains.remove(tabId)
    savedTabStates.remove(tabId)
    webViewPool.remove(tabId)?.let { wv ->
      JoyWebViewFactory.disposeWebView(wv)
    }
  }

  // Joy Cloud & Shield Cloud Intelligence Actions (Patch 1.2.0)
  fun signInWithGoogleForCloud(activityContext: android.content.Context) {
    viewModelScope.launch {
      val result = firebaseAuthManager.signInWithGoogle(activityContext)
      result.fold(
        onSuccess = { user ->
          settingsRepository.updateJoyCloudSettings(cloudSyncEnabled = true)
          _toastMessage.tryEmit("Signed in to Joy Cloud (${user.emailMasked})")
          syncCloudNow()
        },
        onFailure = { err ->
          if (err !is FirebaseAuthManager.CancellationExceptionSilent) {
            _toastMessage.tryEmit(err.message ?: "Google Sign-In unavailable")
          }
        },
      )
    }
  }

  fun signOutFromCloud() {
    viewModelScope.launch {
      firebaseAuthManager.signOut()
      settingsRepository.updateJoyCloudSettings(cloudSyncEnabled = false)
      _toastMessage.tryEmit("Signed out · All browser data stays local")
    }
  }

  fun syncCloudNow() {
    viewModelScope.launch {
      _isDeviceOnline.value = FirebaseInitializer.isOnline(getApplication())
      val current = settings.value
      val currentBookmarks = bookmarks.value + readingList.value
      val result =
        firebaseSyncManager.syncAllAllowedUserData(
          settings = current,
          localBookmarks = currentBookmarks,
          onMergeRemoteBookmark = { remoteBm ->
            repository.saveBookmark(remoteBm)
          },
        )
      result.fold(
        onSuccess = { summary ->
          _toastMessage.tryEmit("Joy Cloud synced (${summary.syncedBookmarksCount} bookmarks)")
        },
        onFailure = { err ->
          _toastMessage.tryEmit(err.message ?: "Cloud sync unavailable offline")
        },
      )
    }
  }

  fun checkSecurityDatabaseUpdate() {
    viewModelScope.launch {
      _isDeviceOnline.value = FirebaseInitializer.isOnline(getApplication())
      val current = settings.value
      firebaseConfigManager.initializeAndFetch(forceRefresh = true)
      val outcome = joyShieldCloudManager.checkAndUpdateDatabase(current)
      _toastMessage.tryEmit(outcome.verificationLabel)
    }
  }

  fun rollbackSecurityDatabase() {
    val ok = joyShieldCloudManager.rollbackDatabase(settings.value)
    _toastMessage.tryEmit(
      if (ok) "Rolled back Joy Shield database to previous verified snapshot"
      else "No previous database snapshot available for rollback",
    )
  }

  fun updateJoyCloudSyncOptions(
    enabled: Boolean? = null,
    bookmarks: Boolean? = null,
    prefs: Boolean? = null,
    shieldPrefs: Boolean? = null,
    autoUpdate: Boolean? = null,
  ) {
    viewModelScope.launch {
      settingsRepository.updateJoyCloudSettings(
        cloudSyncEnabled = enabled,
        syncBookmarks = bookmarks,
        syncSettings = prefs,
        syncShieldPrefs = shieldPrefs,
        autoUpdateShield = autoUpdate,
      )
    }
  }

  fun updateCloudTelemetryOptions(
    crashlyticsEnabled: Boolean? = null,
    performanceEnabled: Boolean? = null,
  ) {
    viewModelScope.launch {
      settingsRepository.updateTelemetrySettings(
        crashlyticsEnabled = crashlyticsEnabled,
        performanceMonitoringEnabled = performanceEnabled,
      )
    }
  }

  fun updateCloudNotificationOptions(
    securityAlerts: Boolean? = null,
    browserUpdates: Boolean? = null,
    systemAnnouncements: Boolean? = null,
    accountEvents: Boolean? = null,
  ) {
    viewModelScope.launch {
      settingsRepository.updateNotificationSettings(
        securityAlerts = securityAlerts,
        browserUpdates = browserUpdates,
        systemAnnouncements = systemAnnouncements,
        accountEvents = accountEvents,
      )
      val updated = settings.value
      JoyFcmCoordinator.syncTopicSubscriptions(
        securityAlerts = securityAlerts ?: updated.notifySecurityAlerts,
        browserUpdates = browserUpdates ?: updated.notifyBrowserUpdates,
        systemAnnouncements = systemAnnouncements ?: updated.notifySystemAnnouncements,
      )
    }
  }

  fun submitThreatReport(host: String, category: String, reason: String) {
    viewModelScope.launch {
      val result = threatReportManager.submitThreatReport(host, category, reason)
      result.fold(
        onSuccess = { _toastMessage.tryEmit("Threat report submitted for verification") },
        onFailure = { err -> _toastMessage.tryEmit(err.message ?: "Unable to submit report") },
      )
    }
  }

  fun runFirebaseDiagnostics() {
    viewModelScope.launch {
      _isRunningFirebaseDiagnostics.value = true
      _isDeviceOnline.value = FirebaseInitializer.isOnline(getApplication())
      val current = settings.value
      val report =
        firebaseDiagnostics.runLiveDiagnostics(
          shieldStatus = joyShieldCloudStatus.value,
          syncSummary = cloudSyncSummary.value,
          crashlyticsConsent = current.crashlyticsEnabled,
          perfConsent = current.performanceMonitoringEnabled,
        )
      _firebaseDiagnosticsReport.value = report
      _isRunningFirebaseDiagnostics.value = false
    }
  }

  fun buildRedactedFirebaseDiagnosticsJson(): String {
    val report = _firebaseDiagnosticsReport.value ?: return "{}"
    return firebaseDiagnostics.exportRedactedReportJson(report)
  }

  override fun onCleared() {
    super.onCleared()
    firebaseAuthManager.stopObserving()
    liveFpsTracker.stop()
    monitorJob?.cancel()
    if (settings.value.closePrivateOnExit) {
      val privateIds = _tabs.value.filter { it.isPrivate }.map { it.id }
      privateIds.forEach { destroyWebViewForTab(it) }
    }
    webViewPool.values.forEach { wv ->
      JoyWebViewFactory.disposeWebView(wv)
    }
    webViewPool.clear()
    savedTabStates.clear()
    localDohProxy.shutdown()
    JoyRustBridge.shutdown()
  }

  companion object {
    private const val TAG = "BrowserViewModel"
  }
}
