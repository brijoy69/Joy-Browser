package com.example

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.ui.BrowserViewModel
import com.example.ui.MainNavDestination
import com.example.ui.components.JoyBottomNavBar
import com.example.ui.components.JoyNavRail
import com.example.ui.components.ThemeSelectorSheet
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.DeveloperDashboardScreen
import com.example.ui.screens.DnsProtectionScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.FirebaseDiagnosticsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JoyCloudScreen
import com.example.ui.screens.JoyShieldDashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TabsScreen
import com.example.ui.screens.TaskManagerScreen

import com.example.perf.DisplayRefreshRateController
import com.example.perf.TaskCategory
import com.example.perf.TaskStatus
import com.example.ui.theme.JoyBrowserTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object RouteMainShell
@Serializable object RouteHistory
@Serializable object RouteDownloads
@Serializable object RouteDnsProtection
@Serializable object RouteTaskManager

@Serializable object RouteDeveloper
@Serializable object RouteJoyCloud
@Serializable object RouteFirebaseDiagnostics
@Serializable object RouteJoyShield

class MainActivity : ComponentActivity() {

  private val viewModel: BrowserViewModel by viewModels()
  private var isUiInitialized = false
  var isPipModeActive by mutableStateOf(false)
    private set

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    isUiInitialized = true
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    handleIncomingIntent(intent)

    setContent {
      JoyBrowserRoot(
        viewModel = viewModel,
        isPipMode = isPipModeActive,
        onEnterPip = ::enterPipMode,
        onUpdateSystemBars = { isDark, surfaceArgb ->
          enableEdgeToEdge(
            statusBarStyle =
              if (isDark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
              else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle =
              if (isDark) SystemBarStyle.dark(surfaceArgb)
              else SystemBarStyle.light(surfaceArgb, surfaceArgb),
          )
        },
      )
    }
  }

  override fun onPictureInPictureModeChanged(
    isInPictureInPictureMode: Boolean,
    newConfig: android.content.res.Configuration,
  ) {
    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    isPipModeActive = isInPictureInPictureMode
  }

  fun enterPipMode() {
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
      val params = android.app.PictureInPictureParams.Builder()
        .setAspectRatio(android.util.Rational(16, 9))
        .build()
      enterPictureInPictureMode(params)
    }
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (isUiInitialized) {
      viewModel.onTrimMemoryLevel(level)
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleIncomingIntent(intent)
  }

  private fun handleIncomingIntent(intent: Intent?) {
    if (intent?.action == Intent.ACTION_VIEW) {
      val dataString = intent.dataString
      if (!dataString.isNullOrBlank() &&
        (dataString.startsWith("http://") || dataString.startsWith("https://"))
      ) {
        viewModel.navigateToInput(dataString, forceNewTab = true)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoyBrowserRoot(
  viewModel: BrowserViewModel,
  isPipMode: Boolean = false,
  onEnterPip: () -> Unit = {},
  onUpdateSystemBars: (isDark: Boolean, surfaceArgb: Int) -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val tabs by viewModel.tabs.collectAsStateWithLifecycle()
  val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
  val isViewingBrowser by viewModel.isViewingBrowser.collectAsStateWithLifecycle()
  val currentNav by viewModel.currentNav.collectAsStateWithLifecycle()
  val recentlyClosed by viewModel.recentlyClosedStandardTab.collectAsStateWithLifecycle()
  val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
  val readingList by viewModel.readingList.collectAsStateWithLifecycle()
  val pinnedBookmarks by viewModel.pinnedBookmarks.collectAsStateWithLifecycle()
  val history by viewModel.history.collectAsStateWithLifecycle()
  val recentHistory by viewModel.recentHistory.collectAsStateWithLifecycle()
  val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
  val downloads by viewModel.downloads.collectAsStateWithLifecycle()
  val dnsStatus by viewModel.dnsProxyStatus.collectAsStateWithLifecycle()
  val blockedCount by viewModel.blockedTrackersCount.collectAsStateWithLifecycle()
  val suggestions by viewModel.searchSuggestions.collectAsStateWithLifecycle()
  val dnsTestResult by viewModel.dnsTestResult.collectAsStateWithLifecycle()
  val isTestingDns by viewModel.isTestingDns.collectAsStateWithLifecycle()
  val pendingExternalLink by viewModel.pendingExternalLink.collectAsStateWithLifecycle()
  val pendingContextLink by viewModel.pendingContextLink.collectAsStateWithLifecycle()
  val pendingPrivateDownload by viewModel.pendingPrivateDownloadNotice.collectAsStateWithLifecycle()
  val showCloseAllPrivateDialog by viewModel.showCloseAllPrivateDialog.collectAsStateWithLifecycle()
  val pendingPrivateBookmark by viewModel.pendingPrivateBookmarkConfirmation.collectAsStateWithLifecycle()
  val isMultiProfileSupported by viewModel.isMultiProfileSupported.collectAsStateWithLifecycle()
  val isAppInForeground by viewModel.isAppInForeground.collectAsStateWithLifecycle()
  val aiShieldState by viewModel.aiShieldState.collectAsStateWithLifecycle()
  val fullscreenVideo by viewModel.fullscreenVideo.collectAsStateWithLifecycle()
  val memorySnapshot by viewModel.memorySnapshot.collectAsStateWithLifecycle()
  val taskProcesses by viewModel.taskProcesses.collectAsStateWithLifecycle()
  val displayRefreshInfo by viewModel.displayRefreshInfo.collectAsStateWithLifecycle()
  val rustEngineStatus by viewModel.rustEngineStatus.collectAsStateWithLifecycle()
  val cloudUser by viewModel.cloudUser.collectAsStateWithLifecycle()
  val isCloudSigningIn by viewModel.isCloudSigningIn.collectAsStateWithLifecycle()
  val isDeviceOnline by viewModel.isDeviceOnline.collectAsStateWithLifecycle()
  val cloudSyncSummary by viewModel.cloudSyncSummary.collectAsStateWithLifecycle()
  val joyShieldCloudStatus by viewModel.joyShieldCloudStatus.collectAsStateWithLifecycle()
  val remoteBrowserPolicy by viewModel.remoteBrowserPolicy.collectAsStateWithLifecycle()
  val firebaseDiagnosticsReport by viewModel.firebaseDiagnosticsReport.collectAsStateWithLifecycle()
  val isRunningFirebaseDiagnostics by viewModel.isRunningFirebaseDiagnostics.collectAsStateWithLifecycle()
  val securityCounters by viewModel.securityCounters.collectAsStateWithLifecycle()
  val securityActivityEvents by viewModel.securityActivityEvents.collectAsStateWithLifecycle()
  val liveDebugTelemetry by viewModel.liveDebugTelemetry.collectAsStateWithLifecycle()
  val activeSecurityWarning by viewModel.activeSecurityWarning.collectAsStateWithLifecycle()
  val pendingDangerousDownload by viewModel.pendingDangerousDownload.collectAsStateWithLifecycle()
  val showDisableDeveloperConfirm by viewModel.showDisableDeveloperConfirm.collectAsStateWithLifecycle()
  val urlReputationTestResult by viewModel.urlReputationTestResult.collectAsStateWithLifecycle()
  val recentlyClosedTabs by viewModel.recentlyClosedTabs.collectAsStateWithLifecycle()
  val isPrivateUnlocked by viewModel.isPrivateUnlocked.collectAsStateWithLifecycle()
  val activeReaderArticle by viewModel.activeReaderArticle.collectAsStateWithLifecycle()
  val viewingFileDownload by viewModel.viewingFileDownload.collectAsStateWithLifecycle()

  var showPinUnlockDialog by remember { mutableStateOf(false) }
  var pinUnlockInput by remember { mutableStateOf("") }
  var pinUnlockError by remember { mutableStateOf(false) }

  val activeWebViewsCount =
    remember(taskProcesses) {
      taskProcesses.count {
        it.category == TaskCategory.TAB && (it.status == TaskStatus.RUNNING || it.status == TaskStatus.BACKGROUND)
      }
    }
  val sleepingTabsCount = remember(tabs) { tabs.count { it.isHibernated } }

  var showThemeSheet by remember { mutableStateOf(false) }

  val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()
  val isActivePrivate = isViewingBrowser && (activeTab?.isPrivate == true)

  val systemDark = isSystemInDarkTheme()
  val effectiveDark =
    when {
      isActivePrivate -> true
      settings.themeMode == ThemeMode.AMOLED -> true
      settings.themeMode == ThemeMode.DARK -> true
      settings.themeMode == ThemeMode.LIGHT && !settings.themeId.forcesDark -> false
      settings.themeId.forcesDark -> true
      else -> systemDark
    }

  // Fullscreen HTML5 video system bar & orientation management
  val isVideoFullscreen = fullscreenVideo != null
  LaunchedEffect(isVideoFullscreen) {
    val activity = context as? Activity ?: return@LaunchedEffect
    val window = activity.window
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    if (isVideoFullscreen) {
      controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      controller.hide(WindowInsetsCompat.Type.systemBars())
      activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
    } else {
      controller.show(WindowInsetsCompat.Type.systemBars())
      activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
  }

  // Unlock and apply native display refresh rate (1Hz - 180Hz) whenever mode or foreground changes
  LaunchedEffect(settings.refreshRateMode, isAppInForeground) {
    if (isAppInForeground) {
      (context as? Activity)?.let { activity ->
        val updated = DisplayRefreshRateController.applyToWindow(activity, settings.refreshRateMode)
        viewModel.updateDisplayRefreshInfo(updated)
      }
    }
  }

  // Theater Mode: Keep screen awake while watching videos or gaming
  DisposableEffect(settings.theaterModeEnabled) {
    val activity = context as? Activity
    if (settings.theaterModeEnabled) {
      activity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
      activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    onDispose {
      activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
  }

  DisposableEffect(context, settings.refreshRateMode) {
    val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    val listener =
      object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayRemoved(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) {
          val info = DisplayRefreshRateController.inspectContextDisplay(context, settings.refreshRateMode)
          viewModel.updateDisplayRefreshInfo(info)
        }
      }
    dm?.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
    onDispose { dm?.unregisterDisplayListener(listener) }
  }

  // Lifecycle observer for private session auto-cleanup & background RAM minimization
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
        Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Toast / Snackbar messages
  LaunchedEffect(Unit) {
    viewModel.toastMessage.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  // Voice search launcher
  val voiceSearchLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        val spoken =
          result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
          viewModel.navigateToInput(spoken)
        }
      }
    }

  val launchVoiceSearch: () -> Unit = {
    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Search Google by voice")
      }
    runCatching { voiceSearchLauncher.launch(intent) }.onFailure {
      scope.launch { snackbarHostState.showSnackbar("Voice search unavailable on this device") }
    }
  }

  // WebView file upload chooser
  val fileChooserLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)?.toList().orEmpty()
      viewModel.deliverFileChooserResult(uris)
    }

  LaunchedEffect(Unit) {
    viewModel.openFileChooserEvent.collect { params ->
      runCatching { fileChooserLauncher.launch(params.createIntent()) }.onFailure {
        viewModel.deliverFileChooserResult(emptyList())
      }
    }
  }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (!granted) {
        scope.launch {
          snackbarHostState.showSnackbar("Notification permission denied; background updates remain active")
        }
      }
    }

  val requestNotificationPermissionIfNeeded: () -> Unit = {
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
      val granted = androidx.core.content.ContextCompat.checkSelfPermission(
        context,
        android.Manifest.permission.POST_NOTIFICATIONS,
      ) == android.content.pm.PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  JoyBrowserTheme(
    themeId = settings.themeId,
    themeMode = settings.themeMode,
    isPrivateMode = isActivePrivate,
    fontScaleMultiplier = settings.fontScale,
    highContrast = settings.highContrastEnabled,
    reducedMotion = settings.reducedMotionEnabled,
  ) {
    val surfaceColorInt = MaterialTheme.colorScheme.surface.toArgb()
    LaunchedEffect(effectiveDark, surfaceColorInt) {
      onUpdateSystemBars(effectiveDark, surfaceColorInt)
    }

    val navController = rememberNavController()

    Box(modifier = Modifier.fillMaxSize()) {
      NavHost(
        navController = navController,
        startDestination = RouteMainShell,
      ) {
        composable<RouteMainShell> {
          if (isViewingBrowser && activeTab != null) {
            val isBookmarked = bookmarks.any { it.url == activeTab.url }
            val siteHost = com.example.dns.AdBlocker.normalizeDomain(activeTab.url)
            val isSiteShieldUp =
              settings.adBlockEnabled && !viewModel.adBlocker.isSiteAllowlisted(siteHost, settings.adBlockAllowlist)
            BrowserScreen(
              tab = activeTab,
              totalTabCount = tabs.size,
              privateTabCount = tabs.count { it.isPrivate },
              isBookmarked = isBookmarked,
              isMultiProfileSupported = isMultiProfileSupported,
              isAppInForeground = isAppInForeground,
              voiceSearchEnabled = settings.voiceSearchEnabled,
              eyeComfortEnabled = settings.eyeComfortEnabled,
              adBlockEnabled = settings.adBlockEnabled,
              aggressiveAdBlockEnabled = settings.aggressiveAdBlockEnabled,
              strictMaxShieldEnabled = settings.strictMaxShieldEnabled,
              blockPopupsEnabled = settings.blockPopupsEnabled,
              aiAutoScanEnabled = settings.aiShieldAutoScanEnabled,
              aiBlockedRulesCount = settings.aiBlockedDomains.size + settings.aiCosmeticSelectors.size,
              aiShieldState = aiShieldState,
              isSiteShieldUp = isSiteShieldUp,
              dnsStatus = dnsStatus,
              blockedCount = blockedCount,
              searchSuggestions = suggestions,
              getOrCreateWebView = viewModel::getOrCreateWebView,
              onSearchQueryChange = viewModel::onSearchQueryChanged,
              onNavigateUrl = { input -> viewModel.navigateToInput(input) },
              onVoiceSearchClick = launchVoiceSearch,
              onToggleEyeComfort = { viewModel.updateEyeComfortSettings(enabled = it) },
              onToggleSiteShield = viewModel::toggleShieldForActiveSite,
              onToggleAggressiveAdBlock = { viewModel.updateShieldSettings(aggressive = it) },
              onToggleStrictMaxShield = { viewModel.updateShieldSettings(strictMax = it) },
              onToggleBlockPopups = { viewModel.updateShieldSettings(blockPopups = it) },
              onToggleAiAutoScan = { viewModel.updateShieldSettings(aiAutoScan = it) },
              onRunAiShieldScan = { instruction -> viewModel.runAiShieldScan(userInstruction = instruction) },
              onResetAiShieldState = viewModel::resetAiShieldState,
              onBack = { viewModel.goBackInBrowser() },
              onForward = { viewModel.goForwardInBrowser() },
              onReloadOrStop = { viewModel.reloadOrStop() },
              onHome = { viewModel.goToHomeFromBrowser() },
              onOpenTabs = { viewModel.selectBottomNav(MainNavDestination.TABS) },
              onToggleBookmark = { viewModel.toggleBookmarkForActiveTab() },
              onToggleDesktopMode = { viewModel.toggleDesktopMode() },
              onNewStandardTab = { viewModel.openNewTab(isPrivate = false) },
              onNewPrivateTab = { viewModel.openNewTab(isPrivate = true) },
              onClosePrivateSession = { viewModel.requestCloseAllPrivateTabs() },
              onOpenHistory = { navController.navigate(RouteHistory) },
              onOpenDownloads = { navController.navigate(RouteDownloads) },
              onOpenDnsProtection = { navController.navigate(RouteDnsProtection) },
              onOpenSettings = { viewModel.selectBottomNav(MainNavDestination.SETTINGS) },
              onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
              settings = settings,
              onToggleDataSaver = viewModel::toggleDataSaver,
              onBoostRam = viewModel::boostRamNow,
              onCleanStorageCache = viewModel::cleanStorageCacheNow,
              onToggleBatterySaver = viewModel::toggleBatterySaver,
              onToggleTheaterMode = viewModel::toggleTheaterMode,
              onToggleBackgroundAudio = viewModel::toggleBackgroundAudio,
              onActivateGameMode = viewModel::activateGameMode,
              onOpenFiaAi = { navController.navigate(RouteFiaAi) },
              onSaveToReadingList = viewModel::saveActivePageToReadingList,
              onClearSiteData = viewModel::clearActiveSiteData,
              activeSecurityWarning = activeSecurityWarning,
              onSecurityWarningGoBack = viewModel::goBackFromSecurityWarning,
              onSecurityWarningContinueAnyway = viewModel::continueAnywayOnSecurityWarning,
              liveMeasuredFps = displayRefreshInfo.liveMeasuredFps,
              onOpenJoyShieldDashboard = { navController.navigate(RouteJoyShield) },
            )
          } else {
            BackHandler(enabled = currentNav != MainNavDestination.HOME) {
              viewModel.selectBottomNav(MainNavDestination.HOME)
            }
            val shellContent: @Composable () -> Unit = {
              when (currentNav) {
                MainNavDestination.HOME ->
                  HomeScreen(
                    settings = settings,
                    shortcuts = shortcuts,
                    pinnedBookmarks = pinnedBookmarks,
                    recentHistory = recentHistory,
                    dnsStatus = dnsStatus,
                    blockedCount = blockedCount,
                    searchSuggestions = suggestions,
                    onSearchQueryChange = viewModel::onSearchQueryChanged,
                    onNavigateUrl = { input -> viewModel.navigateToInput(input, privateTab = false) },
                    onVoiceSearchClick = launchVoiceSearch,
                    onOpenNewTab = { viewModel.openNewTab(isPrivate = false) },
                    onOpenPrivateTab = { viewModel.openNewTab(isPrivate = true) },
                    onOpenBookmarks = { viewModel.selectBottomNav(MainNavDestination.BOOKMARKS) },
                    onOpenHistory = { navController.navigate(RouteHistory) },
                    onOpenDownloads = { navController.navigate(RouteDownloads) },
                    onOpenDnsProtection = { navController.navigate(RouteDnsProtection) },
                    onOpenThemeSelector = { showThemeSheet = true },
                    onOpenSettings = { viewModel.selectBottomNav(MainNavDestination.SETTINGS) },
     
                    onAddShortcut = viewModel::addCustomShortcut,
                    onUpdateShortcut = viewModel::updateShortcut,
                    onDeleteShortcut = viewModel::deleteShortcut,
                    onMoveShortcut = viewModel::moveShortcut,
                    onRestoreDefaultShortcuts = viewModel::restoreDefaultShortcuts,
                  )

                MainNavDestination.TABS ->
                  TabsScreen(
                    tabs = tabs,
                    activeTabId = activeTabId,
                    recentlyClosedTab = recentlyClosed,
                    onSelectTab = viewModel::selectTab,
                    onCloseTab = viewModel::closeTab,
                    onCloseOtherTabs = viewModel::closeOtherTabs,
                    onNewStandardTab = { viewModel.openNewTab(isPrivate = false) },
                    onNewPrivateTab = { viewModel.openNewTab(isPrivate = true) },
                    onReopenClosedTab = viewModel::reopenRecentlyClosedTab,
                    onCloseAllStandardTabs = viewModel::closeAllStandardTabs,
                    onRequestCloseAllPrivateTabs = viewModel::requestCloseAllPrivateTabs,
                    onDuplicateTab = viewModel::duplicateTab,
                  )

                MainNavDestination.BOOKMARKS ->
                  BookmarksScreen(
                    bookmarks = bookmarks,
                    readingList = readingList,
                    onOpenUrl = { url -> viewModel.navigateToInput(url) },
                    onSaveBookmark = viewModel::saveBookmark,
                    onUpdateBookmark = viewModel::updateBookmark,
                    onDeleteBookmark = viewModel::deleteBookmark,
                    onMoveBookmark = viewModel::moveBookmark,
                    onToggleReadingListRead = viewModel::toggleReadingListRead,
                    onExportJson = viewModel::exportBookmarksJson,
                    onImportJson = viewModel::importBookmarksJson,
                    onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                  )

                MainNavDestination.SETTINGS ->
                  SettingsScreen(
                    settings = settings,
                    memorySnapshot = memorySnapshot,
                    displayRefreshInfo = displayRefreshInfo,
                    activeWebViewsCount = activeWebViewsCount,
                    sleepingTabsCount = sleepingTabsCount,
                    onStartTaskMonitor = viewModel::startTaskMonitor,
                    onStopTaskMonitor = viewModel::stopTaskMonitor,
                    onOpenTaskManager = { navController.navigate(RouteTaskManager) },
                    onOptimizeMemory = viewModel::optimizeMemoryNow,
                    onToggleUltraLightRam = { viewModel.updatePerformanceSettings(ultraLightRam = it) },
                    onToggleAutoSleepBackground = { viewModel.updatePerformanceSettings(autoSleepBackground = it) },
                    onSelectRefreshRateMode = { viewModel.updatePerformanceSettings(refreshRateMode = it) },
                    onOpenThemeSelector = { showThemeSheet = true },
                    onFontScaleChange = viewModel::updateFontScale,
                    onToggleEyeComfort = { viewModel.updateEyeComfortSettings(enabled = it) },
                    onEyeComfortWarmthChange = { viewModel.updateEyeComfortSettings(warmth = it) },
                    onToggleHomepageGreeting = { viewModel.updateHomepageVisibility(greeting = it) },
                    onToggleHomepageBookmarks = { viewModel.updateHomepageVisibility(bookmarks = it) },
                    onToggleHomepageRecent = { viewModel.updateHomepageVisibility(recent = it) },
                    onToggleSearchSuggestions = { viewModel.updateSearchSettings(suggestions = it) },
                    onToggleVoiceSearch = { viewModel.updateSearchSettings(voice = it) },
                    onToggleDoNotTrack = { viewModel.updatePrivacySettings(doNotTrack = it) },
                    onToggleThirdPartyCookies = { viewModel.updatePrivacySettings(thirdPartyCookies = it) },
                    onToggleAutoClosePrivateLeave = { viewModel.updatePrivacySettings(autoCloseLeave = it) },
                    onCycleInactivityTimeout = { viewModel.updatePrivacySettings(inactivityMinutes = it) },
                    onToggleClosePrivateExit = { viewModel.updatePrivacySettings(closeOnExit = it) },
                    onToggleExternalLinkPrompt = { viewModel.updateBrowserBehavior(externalLinkPrompt = it) },
                    onOpenDnsProtection = { navController.navigate(RouteDnsProtection) },
                    onOpenHistory = { navController.navigate(RouteHistory) },
                    onOpenDownloads = { navController.navigate(RouteDownloads) },
                    onClearBrowsingData = viewModel::clearStandardBrowsingData,
                    onRestoreDefaults = viewModel::restoreAllSettingsDefaults,
                    onToggleFiaFloating = { viewModel.updateFiaSettings(floatingEnabled = it) },
                    onToggleFiaVoice = { viewModel.updateFiaSettings(voiceEnabled = it) },
     
                    onToggleHighContrast = { viewModel.updateAccessibilitySettings(highContrast = it) },
                    onToggleReducedMotion = { viewModel.updateAccessibilitySettings(reducedMotion = it) },
                    onToggleCompactDensity = { viewModel.updateAccessibilitySettings(compactDensity = it) },
                    onBuildNumberTapped = viewModel::onBuildNumberTapped,
                    onOpenDeveloperDashboard = { navController.navigate(RouteDeveloper) },
                    cloudUserEmailMasked = cloudUser?.emailMasked,
                    cloudConnectionStatus =
                      when {
                        !isDeviceOnline -> "Offline / Standby"
                        cloudSyncSummary.lastError != null -> "Degraded"
                        cloudUser != null -> "Connected"
                        else -> "Standby (Local Only)"
                      },
                    securityDatabaseVersion = joyShieldCloudStatus.databaseVersion,
                    lastCloudSyncLabel = cloudSyncSummary.lastSyncResultLabel,
                    onOpenJoyCloud = { navController.navigate(RouteJoyCloud) },
                    onOpenJoyShield = { navController.navigate(RouteJoyShield) },
                    joyShieldSummary =
                      if (settings.joyShieldEnabled) {
                        "Active (${settings.joyShieldProtectionLevel.label}) · ${securityCounters.totalPrevented} blocked"
                      } else {
                        "Paused · Tap to resume web protection"
                      },
                  )
              }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
              if (maxWidth >= 600.dp) {
                Row(
                  modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                ) {
                  JoyNavRail(
                    currentNav = currentNav,
                    tabCount = tabs.size,
                    hasPrivateTabs = tabs.any { it.isPrivate },
                    onSelect = { viewModel.selectBottomNav(it) },
                  )
                  Box(
                    modifier = Modifier.weight(1f).fillMaxHeight().statusBarsPadding(),
                  ) {
                    shellContent()
                  }
                }
              } else {
                Scaffold(
                  containerColor = MaterialTheme.colorScheme.background,
                  contentWindowInsets = WindowInsets(0, 0, 0, 0),
                  bottomBar = {
                    JoyBottomNavBar(
                      currentNav = currentNav,
                      tabCount = tabs.size,
                      hasPrivateTabs = tabs.any { it.isPrivate },
                      onSelect = { viewModel.selectBottomNav(it) },
                    )
                  },
                ) { innerPadding ->
                  Box(
                    modifier = Modifier.fillMaxSize().statusBarsPadding().padding(innerPadding)
                  ) {
                    shellContent()
                  }
                }
              }
            }
          }
        }



        composable<RouteHistory> {
          HistoryScreen(
            history = history,
            onOpenUrl = { url ->
              navController.popBackStack()
              viewModel.navigateToInput(url, privateTab = false)
            },
            onDeleteEntry = viewModel::deleteHistoryEntry,
            onDeleteEntries = viewModel::deleteHistoryEntries,
            onClearRange = viewModel::clearHistoryRange,
            onBack = { navController.popBackStack() },
          )
        }

        composable<RouteDownloads> {
          DownloadsScreen(
            downloads = downloads,
            settings = settings,
            onOpenDownload = viewModel::openDownload,
            onShareDownload = viewModel::shareDownload,
            onCancelDownload = viewModel::cancelDownload,
            onRetryDownload = viewModel::retryDownload,
            onDeleteDownload = viewModel::deleteDownload,
            onPauseDownload = viewModel::pauseDownload,
            onResumeDownload = viewModel::resumeDownload,
            onClearCompleted = viewModel::clearCompletedDownloads,
            onUpdateDownloadSettings = viewModel::updateDownloadSettings,
            onBack = { navController.popBackStack() },
          )
        }

        composable<RouteDnsProtection> {
          DnsProtectionScreen(
            settings = settings,
            dnsStatus = dnsStatus,
            blockedCount = blockedCount,
            dnsTestResult = dnsTestResult,
            isTestingDns = isTestingDns,
            onToggleDns = viewModel::updateDnsEnabled,
            onSelectProvider = viewModel::selectDnsProvider,
            onResetDns = viewModel::resetDnsToDefault,
            onRunDnsTest = viewModel::runDnsTest,
            onToggleAdBlock = viewModel::updateAdBlockEnabled,
            onToggleAggressiveAdBlock = { viewModel.updateShieldSettings(aggressive = it) },
            onToggleStrictMaxShield = { viewModel.updateShieldSettings(strictMax = it) },
            onToggleBlockPopups = { viewModel.updateShieldSettings(blockPopups = it) },
            onToggleAiAutoScan = { viewModel.updateShieldSettings(aiAutoScan = it) },
            onAddAllowlist = viewModel::addAllowlistDomain,
            onRemoveAllowlist = viewModel::removeAllowlistDomain,
            onAddCustomBlock = viewModel::addCustomBlockDomain,
            onRemoveCustomBlock = viewModel::removeCustomBlockDomain,
            onRemoveAiDomain = viewModel::removeAiDomain,
            onClearAiRules = viewModel::clearAiLearnedRules,
            onBack = { navController.popBackStack() },
          )
        }

        composable<RouteTaskManager> {
          TaskManagerScreen(
            snapshot = memorySnapshot,
            displayRefreshInfo = displayRefreshInfo,
            processes = taskProcesses,
            settings = settings,
            activeWebViewsCount = activeWebViewsCount,
            sleepingTabsCount = sleepingTabsCount,
            onStartMonitor = viewModel::startTaskMonitor,
            onStopMonitor = viewModel::stopTaskMonitor,
            onOptimizeMemory = viewModel::optimizeMemoryNow,
            onHibernateAllInactive = viewModel::hibernateAllInactiveTabs,
            onHibernateTab = viewModel::hibernateTab,
            onSwitchToTab = { tabId ->
              navController.popBackStack()
              viewModel.wakeOrSwitchToTab(tabId)
            },
            onEndTask = viewModel::endTask,
            onToggleUltraLightRam = { viewModel.updatePerformanceSettings(ultraLightRam = it) },
            onToggleAutoSleepBackground = { viewModel.updatePerformanceSettings(autoSleepBackground = it) },
            onSelectRefreshRateMode = { viewModel.updatePerformanceSettings(refreshRateMode = it) },
            onBack = { navController.popBackStack() },
          )
        }

        composable<RouteJoyShield> {
          JoyShieldDashboardScreen(
            settings = settings,
            counters = securityCounters,
            activityEvents = securityActivityEvents,
            cloudStatus = joyShieldCloudStatus,
            onToggleMasterShield = viewModel::setJoyShieldMasterEnabled,
            onSelectProtectionLevel = viewModel::selectProtectionLevel,
            onToggleAdBlock = viewModel::updateAdBlockEnabled,
            onToggleAntiJudol = { viewModel.updateJoyShieldCategory(antiJudol = it) },
            onToggleAntiScam = { viewModel.updateJoyShieldCategory(antiScam = it) },
            onToggleAntiPhishing = { viewModel.updateJoyShieldCategory(antiPhishing = it) },
            onToggleAntiTracker = { viewModel.updateJoyShieldCategory(antiTracker = it) },
            onToggleAntiPopup = { viewModel.updateShieldSettings(blockPopups = it) },
            onToggleAntiRedirect = { viewModel.updateJoyShieldCategory(antiRedirect = it) },
            onToggleNotificationProtection = viewModel::updateNotificationProtection,
            onToggleDownloadProtection = { viewModel.updateJoyShieldCategory(downloadProtection = it) },
            onAddAllowlist = viewModel::addAllowlistDomain,
            onRemoveAllowlist = viewModel::removeAllowlistDomain,
            onAddCustomBlock = viewModel::addCustomBlockDomain,
            onRemoveCustomBlock = viewModel::removeCustomBlockDomain,
            onAddNotificationSite = viewModel::addNotificationAllowedSite,
            onRemoveNotificationSite = viewModel::removeNotificationAllowedSite,
            onUpdateSecurityDatabase = viewModel::checkSecurityDatabaseUpdate,
            onClearActivityHistory = viewModel::clearSecurityActivityHistory,
            onResetProtectionSettings = viewModel::resetJoyShieldDefaults,
            onOpenDnsSettings = { navController.navigate(RouteDnsProtection) },
            onBack = { navController.popBackStack() },
          )
        }

        composable<RouteDeveloper> {
          val diagnosticReport =
            remember(memorySnapshot, tabs) {
              viewModel.getRustDiagnosticReport()
            }
          DeveloperDashboardScreen(
            settings = settings,
            memorySnapshot = memorySnapshot,
            displayRefreshInfo = displayRefreshInfo,
            dnsStatus = dnsStatus,
            dnsTestResult = dnsTestResult,
            isTestingDns = isTestingDns,
            rustEngineStatus = rustEngineStatus,
            rustDiagnosticReport = diagnosticReport,
            totalTabCount = tabs.size,
            activeWebViewsCount = activeWebViewsCount,
            sleepingTabsCount = sleepingTabsCount,
            securityCounters = securityCounters,
            cloudStatus = joyShieldCloudStatus,
            activityEvents = securityActivityEvents,
            liveTelemetry = liveDebugTelemetry,
            urlReputationTestResult = urlReputationTestResult,
            activeDownloadTasksCount = viewModel.downloadEngine.getActiveTaskCount(),
            downloads = downloads,
            downloadFailureLogs = viewModel.downloadEngine.getRecentFailureLogs(),
            onStartTaskMonitor = viewModel::startTaskMonitor,
            onStopTaskMonitor = viewModel::stopTaskMonitor,
            onToggleWebViewDebugging = { viewModel.updateDeveloperSettings(webViewDebugging = it) },
            onToggleFpsOverlay = { viewModel.updateDeveloperFlags(fpsOverlay = it) },
            onToggleVerboseLogging = { viewModel.updateDeveloperFlags(verboseLogging = it) },
            onToggleExperimentalQuic = { viewModel.updateDeveloperFlags(experimentalQuic = it) },
            onRunDnsTest = viewModel::runDnsTest,
            onInspectUrlReputation = viewModel::inspectUrlReputation,
            onRunRedirectProbe = viewModel::runRedirectDebugProbe,
            onRunPopupProbe = viewModel::runPopupDebugProbe,
            onCleanStorageCache = viewModel::cleanStorageCacheNow,
            onClearDebugLogs = viewModel::clearDebugLogs,
            onResetDeveloperPrefs = viewModel::resetDeveloperPreferences,
            onOptimizeMemory = viewModel::optimizeMemoryNow,
            onOpenTaskManager = { navController.navigate(RouteTaskManager) },
            onCopyDiagnosticReport = {
              val reportJson = viewModel.buildRedactedDiagnosticReportJson()
              val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
              cb.setPrimaryClip(ClipData.newPlainText("Joy Browser Diagnostics", reportJson))
              scope.launch { snackbarHostState.showSnackbar("Redacted diagnostic report copied") }
            },
            onShareDiagnosticReport = {
              val reportJson = viewModel.buildRedactedDiagnosticReportJson()
              val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_SUBJECT, "Joy Browser Diagnostics (JB-RUST-CORE-001)")
                putExtra(Intent.EXTRA_TEXT, reportJson)
              }
              runCatching {
                context.startActivity(Intent.createChooser(shareIntent, "Share Redacted Diagnostics"))
              }.onFailure {
                scope.launch { snackbarHostState.showSnackbar("No app available to share diagnostics") }
              }
            },
            onLockDeveloperMode = {
              viewModel.updateDeveloperSettings(unlocked = false, webViewDebugging = false)
            },
            onOpenFirebaseDiagnostics = { navController.navigate(RouteFirebaseDiagnostics) },
            firebaseOverallStatus =
              firebaseDiagnosticsReport?.overallStatusLabel
                ?: if (isDeviceOnline) "Standby" else "Offline / Local Core",
            securityDbVersion = joyShieldCloudStatus.databaseVersion,
            securityDbVerifiedLabel = joyShieldCloudStatus.verificationLabel,
            remoteConfigSource = remoteBrowserPolicy.sourceLabel,
            onBack = { navController.popBackStack() },
          )
        }

        composable<RouteJoyCloud> {
          JoyCloudScreen(
            settings = settings,
            cloudUser = cloudUser,
            isSigningIn = isCloudSigningIn,
            isOnline = isDeviceOnline,
            syncSummary = cloudSyncSummary,
            shieldStatus = joyShieldCloudStatus,
            remotePolicy = remoteBrowserPolicy,
            onSignInGoogle = { viewModel.signInWithGoogleForCloud(context) },
            onSignOut = viewModel::signOutFromCloud,
            onSyncNow = viewModel::syncCloudNow,
            onCheckSecurityUpdate = viewModel::checkSecurityDatabaseUpdate,
            onRollbackSecurityDb = viewModel::rollbackSecurityDatabase,
            onUpdateCloudSync = viewModel::updateJoyCloudSyncOptions,
            onUpdateTelemetry = viewModel::updateCloudTelemetryOptions,
            onUpdateNotifications = viewModel::updateCloudNotificationOptions,
            onRequestNotificationPermission = requestNotificationPermissionIfNeeded,
            onSubmitThreatReport = viewModel::submitThreatReport,
            onOpenCloudDiagnostics = { navController.navigate(RouteFirebaseDiagnostics) },
            onBack = { navController.popBackStack() },
          )
        }

        composable<RouteFirebaseDiagnostics> {
          FirebaseDiagnosticsScreen(
            report = firebaseDiagnosticsReport,
            isRunningDiagnostics = isRunningFirebaseDiagnostics,
            onRunDiagnostics = viewModel::runFirebaseDiagnostics,
            onCopyRedactedReport = {
              val reportJson = viewModel.buildRedactedFirebaseDiagnosticsJson()
              val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
              cb.setPrimaryClip(ClipData.newPlainText("Joy Firebase Diagnostics", reportJson))
              scope.launch { snackbarHostState.showSnackbar("Redacted Firebase diagnostics copied") }
            },
            onShareRedactedReport = {
              val reportJson = viewModel.buildRedactedFirebaseDiagnosticsJson()
              val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_SUBJECT, "Joy Browser Firebase Diagnostics (Redacted)")
                putExtra(Intent.EXTRA_TEXT, reportJson)
              }
              runCatching {
                context.startActivity(Intent.createChooser(shareIntent, "Share Redacted Diagnostics"))
              }.onFailure {
                scope.launch { snackbarHostState.showSnackbar("No app available to share diagnostics") }
              }
            },
            onBack = { navController.popBackStack() },
          )
        }
      }

      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(bottom = 84.dp),
      )

      // Fullscreen HTML5 Video Player Container
      fullscreenVideo?.let { fs ->
        BackHandler {
          viewModel.exitFullscreenVideo()
        }
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
          AndroidView(
            factory = { ctx ->
              (fs.view.parent as? ViewGroup)?.removeView(fs.view)
              FrameLayout(ctx).apply {
                setBackgroundColor(AndroidColor.BLACK)
                layoutParams =
                  ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                  )
                addView(
                  fs.view,
                  FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                  ),
                )
              }
            },
            update = { container ->
              if (fs.view.parent !== container) {
                (fs.view.parent as? ViewGroup)?.removeView(fs.view)
                container.removeAllViews()
                container.addView(fs.view)
              }
            },
            modifier = Modifier.fillMaxSize(),
          )
        }
      }

      // Eye Comfort Blue-Light Shield Overlay (touches pass cleanly through)
      if (settings.eyeComfortEnabled) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Color(0xFFFF9E2C).copy(alpha = settings.eyeComfortWarmth.coerceIn(0.10f, 0.55f) * 0.45f)),
        )
      }
    }

    // Theme Selector Modal Sheet
    if (showThemeSheet) {
      ThemeSelectorSheet(
        selectedTheme = settings.themeId,
        selectedMode = settings.themeMode,
        onSelectTheme = viewModel::selectTheme,
        onSelectMode = viewModel::selectThemeMode,
        onDismiss = { showThemeSheet = false },
      )
    }

    // Close All Private Tabs Confirmation Dialog
    if (showCloseAllPrivateDialog) {
      AlertDialog(
        onDismissRequest = viewModel::dismissCloseAllPrivateDialog,
        title = { Text(stringResource(R.string.close_private_dialog_title)) },
        text = { Text(stringResource(R.string.close_private_dialog_body)) },
        confirmButton = {
          Button(
            onClick = viewModel::closeAllPrivateTabsImmediate,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          ) { Text(stringResource(R.string.action_close_all)) }
        },
        dismissButton = {
          TextButton(onClick = viewModel::dismissCloseAllPrivateDialog) {
            Text(stringResource(R.string.action_cancel))
          }
        },
      )
    }

    // External App Link Confirmation Dialog
    pendingExternalLink?.let { ext ->
      AlertDialog(
        onDismissRequest = viewModel::dismissExternalLink,
        title = { Text("Open external app?") },
        text = { Text("Joy Browser is about to open:\n${ext.displayLabel}") },
        confirmButton = {
          Button(onClick = viewModel::confirmExternalLink) { Text("Open") }
        },
        dismissButton = {
          TextButton(onClick = viewModel::dismissExternalLink) { Text("Cancel") }
        },
      )
    }

    // Private Download Warning Dialog
    pendingPrivateDownload?.let { notice ->
      AlertDialog(
        onDismissRequest = viewModel::dismissPrivateDownloadNotice,
        title = { Text("Private Download Started") },
        text = {
          Text(
            "\"${notice.fileName}\" is downloading to your device's Downloads folder without being added to Joy Browser history. " +
              "Note: Downloaded files remain on your device after closing Private Session."
          )
        },
        confirmButton = {
          Button(onClick = viewModel::dismissPrivateDownloadNotice) { Text("Got it") }
        },
      )
    }

    // Dangerous Download Warning Dialog
    pendingDangerousDownload?.let { warn ->
      AlertDialog(
        onDismissRequest = viewModel::dismissPendingDangerousDownload,
        title = { Text("Download Safety Warning (${warn.riskLevel})") },
        text = {
          Text(
            "File: ${warn.fileName}\nSource: ${warn.detectionSource}\n\n${warn.reason}",
          )
        },
        confirmButton = {
          Button(
            onClick = viewModel::confirmPendingDangerousDownload,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          ) { Text("Download Anyway") }
        },
        dismissButton = {
          TextButton(onClick = viewModel::dismissPendingDangerousDownload) { Text("Cancel Download") }
        },
      )
    }

    // Disable Developer Mode Confirmation Dialog (after 7 taps while unlocked)
    if (showDisableDeveloperConfirm) {
      AlertDialog(
        onDismissRequest = viewModel::dismissDisableDeveloperConfirm,
        title = { Text("Disable Developer Options?") },
        text = {
          Text("Turn off Developer Options and disable remote WebView debugging? You can re-enable it anytime with 7 taps on Build Number.")
        },
        confirmButton = {
          Button(onClick = viewModel::confirmDisableDeveloperMode) { Text("Disable") }
        },
        dismissButton = {
          TextButton(onClick = viewModel::dismissDisableDeveloperConfirm) { Text("Keep Enabled") }
        },
      )
    }

    // Private Bookmark Confirmation Dialog
    pendingPrivateBookmark?.let { (title, _) ->
      AlertDialog(
        onDismissRequest = viewModel::dismissPrivateBookmarkConfirmation,
        title = { Text("Save Bookmark Permanently?") },
        text = {
          Text("You are in Private Mode. Saving \"$title\" as a bookmark stores it permanently on your device.")
        },
        confirmButton = {
          Button(onClick = viewModel::confirmPrivateBookmark) { Text("Save Bookmark") }
        },
        dismissButton = {
          TextButton(onClick = viewModel::dismissPrivateBookmarkConfirmation) { Text("Cancel") }
        },
      )
    }

    // Long-press Link Context Sheet
    pendingContextLink?.let { ctxLink ->
      ModalBottomSheet(onDismissRequest = viewModel::dismissContextLink) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
          Text(
            text = ctxLink.url,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
          )
          ListItem(
            headlineContent = { Text("Open in New Tab") },
            leadingContent = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) },
            modifier =
              Modifier.fillMaxWidth().clickable {
                viewModel.dismissContextLink()
                viewModel.openNewTab(
                  isPrivate = ctxLink.isPrivateOrigin,
                  initialUrl = ctxLink.url,
                  switchToIt = true,
                )
              },
          )
          ListItem(
            headlineContent = { Text("Open in Background Tab") },
            leadingContent = { Icon(Icons.Default.Add, contentDescription = null) },
            modifier =
              Modifier.fillMaxWidth().clickable {
                viewModel.dismissContextLink()
                viewModel.openNewTab(
                  isPrivate = ctxLink.isPrivateOrigin,
                  initialUrl = ctxLink.url,
                  switchToIt = false,
                )
                scope.launch { snackbarHostState.showSnackbar("Opened in background tab") }
              },
          )
          ListItem(
            headlineContent = { Text("Open in Private Tab") },
            leadingContent = { Icon(Icons.Default.VisibilityOff, contentDescription = null) },
            modifier =
              Modifier.fillMaxWidth().clickable {
                viewModel.dismissContextLink()
                viewModel.openNewTab(
                  isPrivate = true,
                  initialUrl = ctxLink.url,
                  switchToIt = true,
                )
              },
          )
          ListItem(
            headlineContent = { Text("Copy Link Address") },
            leadingContent = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
            modifier =
              Modifier.fillMaxWidth().clickable {
                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cb.setPrimaryClip(ClipData.newPlainText("Link", ctxLink.url))
                viewModel.dismissContextLink()
                scope.launch { snackbarHostState.showSnackbar("Link copied") }
              },
          )
        }
      }
    }
  }
}
