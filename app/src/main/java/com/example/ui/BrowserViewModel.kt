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
import com.example.data.repository.SettingsRepository
import com.example.dns.AdBlocker
import com.example.dns.CosmeticFilterEngine
import com.example.dns.DnsProviderPreset
import com.example.dns.DnsProviders
import com.example.dns.DnsProxyStatus
import com.example.dns.DnsTestResult
import com.example.dns.DohResolver
import com.example.dns.LocalDohProxy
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

  private val json = Json { ignoreUnknownKeys = true }

  val settings: StateFlow<BrowserSettings> =
    settingsRepository.settingsFlow.stateIn(
      viewModelScope,
      SharingStarted.Eagerly,
      BrowserSettings(),
    )

  val bookmarks: StateFlow<List<BookmarkEntity>> =
    repository.bookmarks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
          _tabs.update { list ->
            list.map {
              if (it.id == tabId) it.copy(blockedAdsCount = it.blockedAdsCount + delta) else it
            }
          }
        }
      },
      onPopupBlocked = { _, _ ->
        // Silent block: tracked via Joy Shield counter without annoying Snackbar spam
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
      prepareWebViewCacheDirectoriesAsync()
      repository.ensureDefaultShortcutsSeeded()
      val initialSettings = settingsRepository.settingsFlow.first()
      applyDnsAndAdBlockConfig(initialSettings, bindWebViewProxy = false)
      restoreStandardTabsFromSnapshot(initialSettings.savedStandardTabsJson)

      settingsRepository.settingsFlow
        .drop(1)
        .distinctUntilChanged()
        .collect { current ->
          applyDnsAndAdBlockConfig(current, bindWebViewProxy = webViewEngineBootstrapped)
          // Update live WebViews textZoom and dark content setting
          webViewPool.forEach { (tabId, wv) ->
            val tab = _tabs.value.firstOrNull { it.id == tabId }
            wv.settings.textZoom = current.webTextZoom
            val darkWeb = (tab?.isPrivate == true) || current.themeId == JoyThemeId.AMOLED || current.themeMode == ThemeMode.DARK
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
        adBlockEnabledProvider = { settings.value.adBlockEnabled },
        aggressiveAdBlockProvider = { settings.value.aggressiveAdBlockEnabled },
        strictMaxModeProvider = { settings.value.strictMaxShieldEnabled },
        blockPopupsProvider = { settings.value.blockPopupsEnabled },
        customBlocklistProvider = { settings.value.customBlocklist },
        allowlistProvider = { settings.value.adBlockAllowlist },
        aiBlocklistProvider = { settings.value.aiBlockedDomains },
        aiSelectorsProvider = { settings.value.aiCosmeticSelectors },
        thirdPartyCookiesProvider = { settings.value.thirdPartyCookiesEnabled },
        textZoomProvider = { settings.value.webTextZoom },
        darkWebContentProvider = {
          settings.value.themeId == JoyThemeId.AMOLED || settings.value.themeMode == ThemeMode.DARK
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
    val normalized = BrowserRepository.normalizeUrlInput(trimmed)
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

  fun closeTab(tabId: String) {
    val closing = _tabs.value.firstOrNull { it.id == tabId } ?: return
    if (!closing.isPrivate && !closing.isHomePage) {
      _recentlyClosedStandardTab.value = closing.copy(isHibernated = false, isLoading = false)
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

  fun goBackInBrowser(): Boolean {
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
    val tab = activeTab()
    if (tab != null && tab.isPrivate) {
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

  // Downloads (UC Browser-inspired Turbo Multi-Connection Engine)
  private fun startDownload(
    url: String,
    userAgent: String,
    contentDisposition: String,
    mimeType: String,
    isPrivate: Boolean,
  ) {
    viewModelScope.launch {
      val entity =
        downloadEngine.enqueueDownload(
          url = url,
          userAgent = userAgent,
          contentDisposition = contentDisposition,
          mimeType = mimeType,
          isPrivate = isPrivate,
          connectionMode = settings.value.downloadConnectionsMode,
          maxConcurrent = settings.value.maxConcurrentDownloads,
        )
      if (entity == null) {
        _toastMessage.tryEmit("Unable to start download")
        return@launch
      }
      if (isPrivate) {
        _pendingPrivateDownloadNotice.value = PendingPrivateDownloadNotice(entity.fileName)
      } else {
        _toastMessage.tryEmit("Downloading ${entity.fileName}")
      }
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
      _dnsTestResult.value = dohResolver.testEndpoint(preset, s.customDohUrl)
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
      activeTab()?.let { tab ->
        webViewPool[tab.id]?.let { wv ->
          val current = settings.value
          val script =
            CosmeticFilterEngine.buildShieldScript(
              aggressiveMode = aggressive ?: current.aggressiveAdBlockEnabled,
              strictMaxMode = strictMax ?: current.strictMaxShieldEnabled,
              blockPopups = blockPopups ?: current.blockPopupsEnabled,
              aiSelectors = current.aiCosmeticSelectors,
            )
          wv.evaluateJavascript(script, null)
        }
      }
    }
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
      liveFpsTracker.stop()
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
    if (monitorSubscribers > 0) {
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
    savedTabStates.remove(tabId)
    webViewPool.remove(tabId)?.let { wv ->
      JoyWebViewFactory.disposeWebView(wv)
    }
  }

  override fun onCleared() {
    super.onCleared()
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
  }

  companion object {
    private const val TAG = "BrowserViewModel"
  }
}
