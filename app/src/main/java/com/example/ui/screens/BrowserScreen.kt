package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.ai.AiShieldUiState
import com.example.browser.BrowserTab
import com.example.dns.DnsProxyStatus
import com.example.data.repository.BrowserSettings
import com.example.security.joy_shield.SecurityWarningState
import com.example.ui.components.BentoCard
import com.example.ui.components.FloatingToolboxFab
import com.example.ui.components.FloatingToolboxSheet
import com.example.ui.components.captureAndShareWebView
import com.example.ui.components.JoySearchBar
import com.example.ui.theme.PrivatePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
  tab: BrowserTab,
  totalTabCount: Int,
  privateTabCount: Int,
  isBookmarked: Boolean,
  isMultiProfileSupported: Boolean,
  isAppInForeground: Boolean,
  voiceSearchEnabled: Boolean,
  eyeComfortEnabled: Boolean,
  adBlockEnabled: Boolean,
  aggressiveAdBlockEnabled: Boolean,
  strictMaxShieldEnabled: Boolean,
  blockPopupsEnabled: Boolean,
  aiAutoScanEnabled: Boolean,
  aiBlockedRulesCount: Int,
  aiShieldState: AiShieldUiState,
  isSiteShieldUp: Boolean,
  dnsStatus: DnsProxyStatus,
  blockedCount: Int,
  searchSuggestions: List<String>,
  getOrCreateWebView: (BrowserTab) -> WebView,
  onSearchQueryChange: (String) -> Unit,
  onNavigateUrl: (String) -> Unit,
  onVoiceSearchClick: () -> Unit,
  onToggleEyeComfort: (Boolean) -> Unit,
  onToggleSiteShield: () -> Unit,
  onToggleAggressiveAdBlock: (Boolean) -> Unit,
  onToggleStrictMaxShield: (Boolean) -> Unit,
  onToggleBlockPopups: (Boolean) -> Unit,
  onToggleAiAutoScan: (Boolean) -> Unit,
  onRunAiShieldScan: (String?) -> Unit,
  onResetAiShieldState: () -> Unit,
  onBack: () -> Boolean,
  onForward: () -> Unit,
  onReloadOrStop: () -> Unit,
  onHome: () -> Unit,
  onOpenTabs: () -> Unit,
  onToggleBookmark: () -> Unit,
  onToggleDesktopMode: () -> Unit,
  onNewStandardTab: () -> Unit,
  onNewPrivateTab: () -> Unit,
  onClosePrivateSession: () -> Unit,
  onOpenHistory: () -> Unit,
  onOpenDownloads: () -> Unit,
  onOpenDnsProtection: () -> Unit,
  onOpenSettings: () -> Unit,
  onShowToast: (String) -> Unit,
  settings: BrowserSettings = BrowserSettings(),
  onToggleDataSaver: () -> Unit = {},
  onBoostRam: () -> Unit = {},
  onCleanStorageCache: () -> Unit = {},
  onToggleBatterySaver: () -> Unit = {},
  onToggleTheaterMode: () -> Unit = {},
  onToggleBackgroundAudio: () -> Unit = {},
  onActivateGameMode: () -> Unit = {},

  onSaveToReadingList: () -> Unit = {},
  onClearSiteData: (String) -> Unit = {},
  activeSecurityWarning: SecurityWarningState? = null,
  onSecurityWarningGoBack: () -> Unit = {},
  onSecurityWarningContinueAnyway: () -> Unit = {},
  liveMeasuredFps: Int = 60,
  onOpenJoyShieldDashboard: () -> Unit = {},
  isPipMode: Boolean = false,
  onEnterPip: () -> Unit = {},
  onOpenReaderMode: () -> Unit = {},
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  var isEditingAddress by remember { mutableStateOf(false) }
  var hadAddressFocus by remember { mutableStateOf(false) }
  val addressFocusRequester = remember { FocusRequester() }
  var addressInput by remember(tab.id) { mutableStateOf(if (tab.isHomePage) "" else tab.url) }
  var showMenuSheet by remember { mutableStateOf(false) }
  var showShieldSheet by remember { mutableStateOf(false) }
  var showSiteInfoSheet by remember { mutableStateOf(false) }
  var showToolboxSheet by remember { mutableStateOf(false) }
  var isImmersiveMode by remember { mutableStateOf(false) }
  var isFindInPageActive by remember { mutableStateOf(false) }
  var findInPageQuery by remember { mutableStateOf("") }
  var findMatchOrdinal by remember { mutableStateOf(0) }
  var findMatchCount by remember { mutableStateOf(0) }

  LaunchedEffect(tab.url, isEditingAddress) {
    if (!isEditingAddress) {
      addressInput = if (tab.isHomePage) "" else tab.url
      hadAddressFocus = false
    } else {
      runCatching { addressFocusRequester.requestFocus() }
    }
  }

  LaunchedEffect(tab.isHomePage) {
    if (tab.isHomePage) isImmersiveMode = false
  }

  if (isPipMode) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
      AndroidView(
        factory = { getOrCreateWebView(tab) },
        update = { wv ->
          if (!tab.isHomePage && wv.url != tab.url) {
            wv.loadUrl(tab.url)
          }
        },
        modifier = Modifier.fillMaxSize(),
      )
    }
    return
  }

  BackHandler {
    when {
      isFindInPageActive -> {
        isFindInPageActive = false
        findInPageQuery = ""
        runCatching { getOrCreateWebView(tab).clearMatches() }
      }
      isEditingAddress -> {
        isEditingAddress = false
        focusManager.clearFocus()
      }
      isImmersiveMode -> isImmersiveMode = false
      else -> onBack()
    }
  }

  val animatedProgress by animateFloatAsState(
    targetValue = (tab.progress.coerceIn(5, 100)) / 100f,
    label = "webProgress",
  )

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(if (tab.isPrivate) PrivatePalette.Background else MaterialTheme.colorScheme.background)
        .statusBarsPadding(),
  ) {
    // Top Address Bar (hidden in Focus/Immersive Mode or Home)
    AnimatedVisibility(visible = !tab.isHomePage && !isImmersiveMode) {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
          ) {
            if (tab.isPrivate) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(30.dp)
                    .clip(CircleShape)
                    .background(PrivatePalette.PrimaryContainer),
              ) {
                Icon(
                  imageVector = Icons.Default.VisibilityOff,
                  contentDescription = stringResource(R.string.cd_private_mode),
                  tint = PrivatePalette.Primary,
                  modifier = Modifier.size(16.dp),
                )
              }
              Spacer(modifier = Modifier.width(6.dp))
            }

            Surface(
              shape = RoundedCornerShape(22.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
              border =
                BorderStroke(
                  1.dp,
                  if (isEditingAddress) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                ),
              modifier = Modifier.weight(1f),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .clip(CircleShape)
                      .clickable { showSiteInfoSheet = true }
                      .padding(4.dp)
                      .testTag("address_security_info_button"),
                ) {
                  Icon(
                    imageVector = if (tab.isSecureHttps) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription =
                      stringResource(
                        if (tab.isSecureHttps) R.string.cd_security_https else R.string.cd_security_http
                      ),
                    tint =
                      if (tab.isSecureHttps) Color(0xFF10B981)
                      else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                  )
                }
                Spacer(modifier = Modifier.width(4.dp))

                val displayDomain =
                  remember(tab.url) {
                    runCatching { Uri.parse(tab.url).host?.removePrefix("www.") ?: tab.url }
                      .getOrDefault(tab.url)
                  }

                Box(modifier = Modifier.weight(1f)) {
                  if (!isEditingAddress) {
                    Text(
                      text = displayDomain,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Medium,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier =
                        Modifier.fillMaxWidth()
                          .clickable {
                            addressInput = tab.url
                            isEditingAddress = true
                          }
                          .testTag("address_bar_display"),
                    )
                  } else {
                    BasicTextField(
                      value = addressInput,
                      onValueChange = {
                        addressInput = it
                        onSearchQueryChange(it)
                      },
                      singleLine = true,
                      textStyle =
                        MaterialTheme.typography.bodyMedium.copy(
                          color = MaterialTheme.colorScheme.onSurface,
                        ),
                      cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                      keyboardActions =
                        KeyboardActions(
                          onGo = {
                            if (addressInput.isNotBlank()) {
                              isEditingAddress = false
                              focusManager.clearFocus()
                              onNavigateUrl(addressInput)
                            }
                          }
                        ),
                      modifier =
                        Modifier.fillMaxWidth()
                          .focusRequester(addressFocusRequester)
                          .onFocusChanged { state ->
                            if (state.isFocused) {
                              hadAddressFocus = true
                            } else if (hadAddressFocus) {
                              hadAddressFocus = false
                              isEditingAddress = false
                            }
                          }
                          .testTag("address_bar_input"),
                    )
                  }
                }

                if (isEditingAddress && addressInput.isNotEmpty()) {
                  Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.cd_clear_input),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clickable {
                          addressInput = ""
                          onSearchQueryChange("")
                        }
                        .padding(4.dp)
                        .size(18.dp),
                  )
                }
              }
            }

            IconButton(
              onClick = { showShieldSheet = true },
              modifier = Modifier.testTag("browser_shield_button"),
            ) {
              val shieldActive = adBlockEnabled && isSiteShieldUp
              Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                  imageVector = Icons.Default.Shield,
                  contentDescription = "Joy Shield",
                  tint =
                    if (shieldActive) Color(0xFF10B981)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (shieldActive && tab.blockedAdsCount > 0) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier.clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                  ) {
                    Text(
                      text = if (tab.blockedAdsCount > 99) "99+" else tab.blockedAdsCount.toString(),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onPrimary,
                    )
                  }
                }
              }
            }

            IconButton(
              onClick = onToggleBookmark,
              modifier = Modifier.testTag("browser_bookmark_button"),
            ) {
              Icon(
                imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                contentDescription = stringResource(R.string.cd_bookmark),
                tint =
                  if (isBookmarked) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            IconButton(
              onClick = onReloadOrStop,
              modifier = Modifier.testTag("browser_reload_button"),
            ) {
              Icon(
                imageVector = if (tab.isLoading) Icons.Default.Close else Icons.Default.Refresh,
                contentDescription =
                  stringResource(if (tab.isLoading) R.string.cd_stop_loading else R.string.cd_reload),
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          if (tab.isLoading) {
            LinearProgressIndicator(
              progress = { animatedProgress },
              modifier = Modifier.fillMaxWidth().height(2.5.dp),
              color = MaterialTheme.colorScheme.primary,
              trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
          }
        }
      }
    }

    // Live search suggestions while editing address bar
    AnimatedVisibility(visible = !tab.isHomePage && !isImmersiveMode && isEditingAddress && searchSuggestions.isNotEmpty()) {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          searchSuggestions.forEach { suggestion ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    isEditingAddress = false
                    focusManager.clearFocus()
                    onNavigateUrl(suggestion)
                  }
                  .padding(horizontal = 16.dp, vertical = 11.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Text(text = suggestion, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
          }
        }
      }
    }

    // Main Content: Private Homepage OR Active WebView
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      if (activeSecurityWarning != null && activeSecurityWarning.tabId == tab.id) {
        SecurityWarningInterstitial(
          warning = activeSecurityWarning,
          onGoBack = onSecurityWarningGoBack,
          onContinueAnyway = onSecurityWarningContinueAnyway,
          modifier = Modifier.fillMaxSize(),
        )
      } else if (tab.isHomePage && tab.isPrivate) {
        PrivateHomeView(
          isMultiProfileSupported = isMultiProfileSupported,
          voiceSearchEnabled = voiceSearchEnabled,
          searchSuggestions = searchSuggestions,
          onSearchQueryChange = onSearchQueryChange,
          onNavigateUrl = onNavigateUrl,
          onVoiceSearchClick = onVoiceSearchClick,
          onNewPrivateTab = onNewPrivateTab,
          onClosePrivateSession = onClosePrivateSession,
        )
      } else {
        if (tab.errorMessage == null && isAppInForeground) {
          key(tab.id) {
            AndroidView(
              factory = { ctx ->
                val wv = getOrCreateWebView(tab)
                (wv.parent as? ViewGroup)?.removeView(wv)
                FrameLayout(ctx).apply {
                  layoutParams =
                    ViewGroup.LayoutParams(
                      ViewGroup.LayoutParams.MATCH_PARENT,
                      ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                  addView(
                    wv,
                    FrameLayout.LayoutParams(
                      ViewGroup.LayoutParams.MATCH_PARENT,
                      ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                  )
                }
              },
              update = { container ->
                val wv = getOrCreateWebView(tab)
                if (wv.parent !== container) {
                  (wv.parent as? ViewGroup)?.removeView(wv)
                  container.removeAllViews()
                  container.addView(wv)
                }
              },
              modifier = Modifier.fillMaxSize(),
            )
          }
        }

        if (tab.errorMessage != null) {
          BrandedBrowserErrorPage(
            url = tab.url,
            errorMessage = tab.errorMessage,
            canGoBack = tab.canGoBack,
            onBack = { onBack() },
            onHome = onHome,
            onRetry = onReloadOrStop,
          )
        }
      }

      if (settings.fpsOverlayEnabled && !tab.isHomePage) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          modifier =
            Modifier.align(Alignment.TopEnd)
              .padding(top = 10.dp, end = 10.dp)
              .testTag("developer_fps_overlay_badge"),
        ) {
          Text(
            text = "$liveMeasuredFps FPS",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      // Interactive Find in Page Bar
      if (isFindInPageActive) {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 6.dp,
          shadowElevation = 6.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
          shape = RoundedCornerShape(20.dp),
          modifier =
            Modifier.align(Alignment.TopCenter)
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
          ) {
            Icon(
              Icons.Default.Search,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            BasicTextField(
              value = findInPageQuery,
              onValueChange = { query ->
                findInPageQuery = query
                val wv = getOrCreateWebView(tab)
                if (query.isBlank()) {
                  wv.clearMatches()
                  findMatchCount = 0
                  findMatchOrdinal = 0
                } else {
                  wv.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
                    findMatchOrdinal = activeMatchOrdinal
                    findMatchCount = numberOfMatches
                  }
                  wv.findAllAsync(query)
                }
              },
              singleLine = true,
              textStyle =
                MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
              modifier = Modifier.weight(1f),
              decorationBox = { innerTextField ->
                if (findInPageQuery.isEmpty()) {
                  Text(
                    "Cari kata di halaman...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                innerTextField()
              },
            )
            if (findInPageQuery.isNotBlank()) {
              Text(
                text = "${if (findMatchCount > 0) findMatchOrdinal + 1 else 0}/$findMatchCount",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = { getOrCreateWebView(tab).findNext(false) },
              enabled = findMatchCount > 0,
            ) {
              Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Sebelumnya",
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = { getOrCreateWebView(tab).findNext(true) },
              enabled = findMatchCount > 0,
            ) {
              Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Berikutnya",
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = {
                getOrCreateWebView(tab).clearMatches()
                isFindInPageActive = false
                findInPageQuery = ""
              },
            ) {
              Icon(
                Icons.Default.Close,
                contentDescription = "Tutup cari di halaman",
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      // Floating Toolbox Trigger Button
      if (settings.floatingToolboxEnabled && !tab.isHomePage) {
        FloatingToolboxFab(
          settings = settings,
          onClick = { showToolboxSheet = true },
          modifier =
            Modifier.align(Alignment.CenterEnd)
              .padding(end = 10.dp),
        )
      }



      if (isImmersiveMode && !tab.isHomePage) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
          tonalElevation = 6.dp,
          shadowElevation = 6.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .navigationBarsPadding()
              .padding(end = 14.dp, bottom = 14.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { onBack() },
              modifier = Modifier.testTag("immersive_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
              )
            }
            IconButton(
              onClick = { isImmersiveMode = false },
              modifier = Modifier.testTag("exit_focus_mode_button"),
            ) {
              Icon(
                imageVector = Icons.Default.FullscreenExit,
                contentDescription = "Show address bar",
              )
            }
          }
        }
      }
    }

    if (showToolboxSheet) {
      FloatingToolboxSheet(
        settings = settings,
        currentUrl = tab.url,
        isDesktopMode = tab.desktopMode,
        onDismiss = { showToolboxSheet = false },
        onToggleDataSaver = onToggleDataSaver,
        onBoostRam = onBoostRam,
        onCleanStorageCache = onCleanStorageCache,
        onToggleBatterySaver = onToggleBatterySaver,
        onToggleTheaterMode = onToggleTheaterMode,
        onToggleBackgroundAudio = onToggleBackgroundAudio,
        onActivateGameMode = onActivateGameMode,
        onToggleDesktopMode = onToggleDesktopMode,
        onToggleEyeComfort = { onToggleEyeComfort(!eyeComfortEnabled) },
        onFindInPage = { isFindInPageActive = true },
        onTakeScreenshot = {
          val wv = getOrCreateWebView(tab)
          captureAndShareWebView(context, wv)
        },
        onTranslatePage = {
          if (tab.url.startsWith("http://") || tab.url.startsWith("https://")) {
            val translateUrl = "https://translate.google.com/translate?sl=auto&tl=id&u=" + Uri.encode(tab.url)
            onNavigateUrl(translateUrl)
          }
        },
        onCopyPageLink = {
          val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
          clipboard.setPrimaryClip(ClipData.newPlainText("URL", tab.url))
          onShowToast("Tautan disalin ke papan klip")
        },
        onEnterPip = onEnterPip,
        onOpenReaderMode = onOpenReaderMode,
        onOpenFiaAi = onOpenFiaAi,
      )
    }

    // Bottom Browser Navigation Bar (auto-hidden in Focus/Immersive Mode)
    AnimatedVisibility(visible = !isImmersiveMode) {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
      ) {
        Row(
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        ) {
          IconButton(
            onClick = { onBack() },
            enabled = !tab.isHomePage,
            modifier = Modifier.testTag("browser_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
            )
          }
          IconButton(
            onClick = onForward,
            enabled = tab.canGoForward,
            modifier = Modifier.testTag("browser_forward_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = stringResource(R.string.cd_forward),
            )
          }
          IconButton(
            onClick = onHome,
            modifier = Modifier.testTag("browser_home_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Home,
              contentDescription = stringResource(R.string.cd_home),
            )
          }
          IconButton(
            onClick = onOpenTabs,
            modifier = Modifier.testTag("browser_tabs_button"),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(24.dp)
                  .clip(RoundedCornerShape(7.dp))
                  .background(
                    if (tab.isPrivate) PrivatePalette.PrimaryContainer
                    else MaterialTheme.colorScheme.primaryContainer
                  ),
            ) {
              Text(
                text = totalTabCount.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color =
                  if (tab.isPrivate) PrivatePalette.Primary
                  else MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
          IconButton(
            onClick = { showMenuSheet = true },
            modifier = Modifier.testTag("browser_menu_button"),
          ) {
            Icon(
              imageVector = Icons.Default.MoreVert,
              contentDescription = stringResource(R.string.cd_menu),
            )
          }
        }
      }
    }
  }

  if (showSiteInfoSheet) {
    val siteHost =
      remember(tab.url) {
        runCatching { Uri.parse(tab.url).host?.removePrefix("www.") ?: tab.url }
          .getOrDefault(tab.url)
      }
    val shieldActive = adBlockEnabled && isSiteShieldUp
    ModalBottomSheet(onDismissRequest = { showSiteInfoSheet = false }) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(44.dp)
                .clip(CircleShape)
                .background(
                  if (tab.isSecureHttps) Color(0xFF10B981).copy(alpha = 0.16f)
                  else MaterialTheme.colorScheme.errorContainer
                ),
          ) {
            Icon(
              imageVector = if (tab.isSecureHttps) Icons.Default.VerifiedUser else Icons.Default.GppBad,
              contentDescription = null,
              tint = if (tab.isSecureHttps) Color(0xFF10B981) else MaterialTheme.colorScheme.error,
              modifier = Modifier.size(24.dp),
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = siteHost,
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (tab.isSecureHttps) "Connection is secure (HTTPS)"
                else "Not encrypted (HTTP)",
              style = MaterialTheme.typography.bodyMedium,
              color = if (tab.isSecureHttps) Color(0xFF10B981) else MaterialTheme.colorScheme.error,
            )
          }
        }

        BentoCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
          Text(
            text =
              if (tab.isSecureHttps) {
                "Your connection to this site is encrypted and verified using TLS."
              } else {
                "Data sent to this site is not encrypted. Avoid entering passwords or payment information."
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (!tab.isHomePage) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = tab.url,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(
              imageVector = Icons.Default.Shield,
              contentDescription = null,
              tint = if (shieldActive) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Joy Shield Protection",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "${tab.blockedAdsCount} ads/trackers blocked · DNS: ${dnsStatus.activeProviderName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = isSiteShieldUp,
              enabled = adBlockEnabled,
              onCheckedChange = { onToggleSiteShield() },
            )
          }
        }

        if (!tab.isHomePage) {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = {
                showSiteInfoSheet = false
                onSaveToReadingList()
              },
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Default.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Read Later", maxLines = 1)
            }

          }

          OutlinedButton(
            onClick = {
              showSiteInfoSheet = false
              onClearSiteData(tab.url)
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Clear Site Cookies & Storage")
          }
        }
      }
    }
  }

  if (showMenuSheet) {
    ModalBottomSheet(onDismissRequest = { showMenuSheet = false }) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Shield,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "${dnsStatus.activeProviderName} · $blockedCount trackers blocked",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        MenuSectionLabel("Tabs")
        BrowserMenuRow(Icons.Default.Add, "New Standard Tab") {
          showMenuSheet = false
          onNewStandardTab()
        }
        BrowserMenuRow(Icons.Default.VisibilityOff, "New Private Tab") {
          showMenuSheet = false
          onNewPrivateTab()
        }

        if (!tab.isHomePage) {
          HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
          MenuSectionLabel("Page Actions")
          BrowserMenuRow(Icons.Default.FindInPage, "Find in Page") {
            showMenuSheet = false
            isFindInPageActive = true
          }
          if (tab.url.startsWith("http://") || tab.url.startsWith("https://")) {
            BrowserMenuRow(Icons.Default.Translate, "Translate Page") {
              showMenuSheet = false
              val translateUrl = "https://translate.google.com/translate?sl=auto&tl=id&u=" + Uri.encode(tab.url)
              onNavigateUrl(translateUrl)
            }
          }
          BrowserMenuRow(Icons.Default.BookmarkAdded, "Save to Reading List") {
            showMenuSheet = false
            onSaveToReadingList()
          }
          BrowserMenuRow(Icons.Default.ContentCopy, "Copy URL") {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cb.setPrimaryClip(ClipData.newPlainText("URL", tab.url))
            showMenuSheet = false
            onShowToast("URL copied")
          }
          BrowserMenuRow(Icons.Default.Share, "Share URL") {
            showMenuSheet = false
            val send =
              Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, tab.title)
                putExtra(Intent.EXTRA_TEXT, tab.url)
              }
            context.startActivity(Intent.createChooser(send, "Share URL"))
          }
        }

        BrowserMenuRow(Icons.Default.ContentPaste, "Paste & Go") {
          showMenuSheet = false
          val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
          val pasted = cb.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
          if (!pasted.isNullOrBlank()) {
            onNavigateUrl(pasted)
          } else {
            onShowToast("Clipboard is empty")
          }
        }

        if (!tab.isHomePage) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable {
                  showMenuSheet = false
                  onToggleDesktopMode()
                }
                .padding(horizontal = 8.dp, vertical = 10.dp),
          ) {
            Icon(Icons.Default.DesktopWindows, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Text("Desktop Site", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = tab.desktopMode, onCheckedChange = {
              showMenuSheet = false
              onToggleDesktopMode()
            })
          }

          BrowserMenuRow(
            icon = if (isImmersiveMode) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
            label = if (isImmersiveMode) "Exit Focus Mode" else "Focus / Immersive Mode",
          ) {
            showMenuSheet = false
            isImmersiveMode = !isImmersiveMode
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.small)
              .clickable {
                onToggleEyeComfort(!eyeComfortEnabled)
              }
              .padding(horizontal = 8.dp, vertical = 10.dp),
        ) {
          Icon(Icons.Default.WbTwilight, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(14.dp))
          Text("Eye Comfort Filter", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
          Switch(checked = eyeComfortEnabled, onCheckedChange = onToggleEyeComfort)
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        MenuSectionLabel("Library & Tools")


        BrowserMenuRow(Icons.Default.History, "History") {
          showMenuSheet = false
          onOpenHistory()
        }
        BrowserMenuRow(Icons.Default.Download, "Downloads") {
          showMenuSheet = false
          onOpenDownloads()
        }
        BrowserMenuRow(Icons.Default.Shield, "DNS Protection & Ad Block") {
          showMenuSheet = false
          onOpenDnsProtection()
        }
        BrowserMenuRow(Icons.Default.Settings, "Settings") {
          showMenuSheet = false
          onOpenSettings()
        }

        if (privateTabCount > 0) {
          HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
          BrowserMenuRow(
            icon = Icons.Default.Close,
            label = "Close Private Session ($privateTabCount)",
            tint = MaterialTheme.colorScheme.error,
          ) {
            showMenuSheet = false
            onClosePrivateSession()
          }
        }
      }
    }
  }

  if (showShieldSheet) {
    val siteHost =
      remember(tab.url) {
        runCatching { Uri.parse(tab.url).host?.removePrefix("www.") ?: tab.url }
          .getOrDefault(tab.url)
      }
    val shieldActive = adBlockEnabled && isSiteShieldUp
    var aiInstructionInput by remember(tab.id) { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = { showShieldSheet = false }) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(44.dp)
                .clip(CircleShape)
                .background(
                  if (shieldActive) Color(0xFF10B981).copy(alpha = 0.16f)
                  else MaterialTheme.colorScheme.surfaceVariant
                ),
          ) {
            Icon(
              imageVector = Icons.Default.Shield,
              contentDescription = null,
              tint = if (shieldActive) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(24.dp),
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (shieldActive) "Joy Shield is UP" else "Joy Shield is DOWN",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = siteHost,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Switch(
            checked = isSiteShieldUp,
            enabled = adBlockEnabled,
            onCheckedChange = { onToggleSiteShield() },
            modifier = Modifier.testTag("site_shield_switch"),
          )
        }

        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = tab.blockedAdsCount.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "Blocked on page",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = blockedCount.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "Session total",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // AI Shield Control Card
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
              Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "AI Shield Control",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
              )
              if (aiBlockedRulesCount > 0) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                ) {
                  Text(
                    text = "$aiBlockedRulesCount rules",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }
            }

            OutlinedTextField(
              value = aiInstructionInput,
              onValueChange = { aiInstructionInput = it },
              placeholder = { Text("Optional: e.g. Block floating video / popup here") },
              singleLine = true,
              enabled = adBlockEnabled && aiShieldState !is AiShieldUiState.Scanning,
              modifier = Modifier.fillMaxWidth().testTag("ai_shield_instruction_input"),
            )

            Button(
              onClick = { onRunAiShieldScan(aiInstructionInput.takeIf { it.isNotBlank() }) },
              enabled = adBlockEnabled && !tab.isHomePage && aiShieldState !is AiShieldUiState.Scanning,
              modifier = Modifier.fillMaxWidth().testTag("ai_shield_scan_button"),
            ) {
              if (aiShieldState is AiShieldUiState.Scanning) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Analyzing DOM & Scripts...")
              } else {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("AI Scan & Auto-Block Ads")
              }
            }

            when (aiShieldState) {
              is AiShieldUiState.Success -> {
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.colorScheme.surface,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      text = "Threat: ${aiShieldState.result.threatLevel} · +${aiShieldState.appliedDomainsCount} domains, +${aiShieldState.appliedSelectorsCount} CSS",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = Color(0xFF10B981),
                    )
                    Text(
                      text = aiShieldState.result.summary,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }
              is AiShieldUiState.Error -> {
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                  ) {
                    Text(
                      text = aiShieldState.message,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onErrorContainer,
                      modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onResetAiShieldState) { Text("Dismiss") }
                  }
                }
              }
              else -> Unit
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Auto AI Scan on Pages", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                  "Automatically detect & hide stubborn ads after page loads",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = aiAutoScanEnabled,
                enabled = adBlockEnabled,
                onCheckedChange = onToggleAiAutoScan,
                modifier = Modifier.testTag("ai_auto_scan_switch"),
              )
            }
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text("Aggressive Stubborn-Ad Blocking", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
              "Cosmetic hiding, floating overlay removal & video ad skip",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = aggressiveAdBlockEnabled,
            enabled = adBlockEnabled,
            onCheckedChange = onToggleAggressiveAdBlock,
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text("Strict Max Blocker", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
              "Click-trap interceptor, notification spam block & regional ads",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = strictMaxShieldEnabled,
            enabled = adBlockEnabled,
            onCheckedChange = onToggleStrictMaxShield,
            modifier = Modifier.testTag("strict_max_shield_switch"),
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text("Block Popups & Ad Redirects", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
              "Stop forced popup windows, popunders & hijack redirects",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = blockPopupsEnabled,
            enabled = adBlockEnabled,
            onCheckedChange = onToggleBlockPopups,
          )
        }

        OutlinedButton(
          onClick = {
            showShieldSheet = false
            onOpenJoyShieldDashboard()
          },
          modifier = Modifier.fillMaxWidth().testTag("open_joy_shield_dashboard_btn"),
        ) {
          Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Open Joy Shield Security Center")
        }

        OutlinedButton(
          onClick = {
            showShieldSheet = false
            onOpenDnsProtection()
          },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Advanced Filters & DoH Settings")
        }
      }
    }
  }
}

@Composable
private fun BrandedBrowserErrorPage(
  url: String,
  errorMessage: String,
  canGoBack: Boolean,
  onBack: () -> Unit,
  onHome: () -> Unit,
  onRetry: () -> Unit,
) {
  var showDetails by remember { mutableStateOf(false) }
  val lower = errorMessage.lowercase()
  val (icon, title, explanation) =
    when {
      lower.contains("ssl") || lower.contains("cert") || lower.contains("tls") ->
        Triple(
          Icons.Default.GppBad,
          "Connection Not Private",
          "The security certificate for this site could not be verified. Joy Browser blocked the connection to protect your privacy.",
        )
      lower.contains("internet_disconnected") || lower.contains("offline") || lower.contains("no internet") ->
        Triple(
          Icons.Default.WifiOff,
          "No Internet Connection",
          "Check your Wi-Fi or mobile data connection, then tap Retry.",
        )
      lower.contains("name_not_resolved") || lower.contains("dns") || lower.contains("host") ->
        Triple(
          Icons.Default.ErrorOutline,
          "Site Can't Be Reached",
          "The server address could not be resolved. Check the URL spelling or verify DNS Protection settings.",
        )
      else ->
        Triple(
          Icons.Default.ErrorOutline,
          "Unable to Load Page",
          "Joy Browser encountered a network issue while opening this webpage.",
        )
    }

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = Modifier.fillMaxSize(),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(72.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(36.dp),
        )
      }
      Spacer(modifier = Modifier.height(16.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = explanation,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(20.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (canGoBack) {
          OutlinedButton(onClick = onBack) { Text("Back") }
        }
        OutlinedButton(onClick = onHome) { Text("Home") }
        Button(onClick = onRetry) { Text("Retry") }
      }
      Spacer(modifier = Modifier.height(16.dp))
      TextButton(onClick = { showDetails = !showDetails }) {
        Text(if (showDetails) "Hide Technical Details" else "Technical Details")
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
          imageVector = if (showDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
      }
      AnimatedVisibility(visible = showDetails) {
        BentoCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
          Text(
            text = "URL: $url\nError: $errorMessage",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun MenuSectionLabel(title: String) {
  Text(
    text = title.uppercase(),
    style = MaterialTheme.typography.labelSmall,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
  )
}

@Composable
private fun BrowserMenuRow(
  icon: ImageVector,
  label: String,
  tint: Color = MaterialTheme.colorScheme.onSurface,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clip(MaterialTheme.shapes.small)
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 12.dp),
  ) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    Spacer(modifier = Modifier.width(14.dp))
    Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
  }
}

@Composable
private fun PrivateHomeView(
  isMultiProfileSupported: Boolean,
  voiceSearchEnabled: Boolean,
  searchSuggestions: List<String>,
  onSearchQueryChange: (String) -> Unit,
  onNavigateUrl: (String) -> Unit,
  onVoiceSearchClick: () -> Unit,
  onNewPrivateTab: () -> Unit,
  onClosePrivateSession: () -> Unit,
) {
  var query by remember { mutableStateOf("") }

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(PrivatePalette.Background)
        .verticalScroll(rememberScrollState())
        .padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(PrivatePalette.PrimaryContainer),
      ) {
        Icon(
          imageVector = Icons.Default.VisibilityOff,
          contentDescription = stringResource(R.string.cd_private_mode),
          tint = PrivatePalette.Primary,
          modifier = Modifier.size(26.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column {
        Text(
          text = "Private Tab",
          style = MaterialTheme.typography.headlineMedium,
          color = PrivatePalette.OnBackground,
        )
        Text(
          text =
            if (isMultiProfileSupported) "Isolated WebView profile · Ephemeral storage"
            else "Private session · Platform profile isolation limited on this WebView",
          style = MaterialTheme.typography.labelMedium,
          color = PrivatePalette.Primary,
        )
      }
    }

    JoySearchBar(
      query = query,
      onQueryChange = {
        query = it
        onSearchQueryChange(it)
      },
      onSubmit = { submitted ->
        query = ""
        onNavigateUrl(submitted)
      },
      suggestions = searchSuggestions,
      onSuggestionClick = { s ->
        query = ""
        onNavigateUrl(s)
      },
      voiceSearchEnabled = voiceSearchEnabled,
      onVoiceSearchClick = onVoiceSearchClick,
      placeholder = stringResource(R.string.private_search_placeholder),
      isPrivate = true,
    )

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
      OutlinedButton(
        onClick = onNewPrivateTab,
        border = BorderStroke(1.dp, PrivatePalette.Primary.copy(alpha = 0.5f)),
        modifier = Modifier.weight(1f),
      ) {
        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("New Private Tab")
      }
      Button(
        onClick = onClosePrivateSession,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = PrivatePalette.PrimaryContainer,
            contentColor = PrivatePalette.OnPrimaryContainer,
          ),
        modifier = Modifier.weight(1f).testTag("close_private_session_button"),
      ) {
        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("End Session")
      }
    }

    BentoCard(
      containerColor = PrivatePalette.Surface,
      borderColor = PrivatePalette.Outline,
    ) {
      Text(
        text = "What Private Mode Protects",
        style = MaterialTheme.typography.titleMedium,
        color = PrivatePalette.OnBackground,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text =
          "• Zero browsing or search history saved locally.\n" +
            "• Cookies, cache, localStorage, IndexedDB, and login sessions are isolated from Standard Tabs and wiped when you close the Private Session.\n" +
            "• Downloads remain on your device unless you delete them manually.",
        style = MaterialTheme.typography.bodyMedium,
        color = PrivatePalette.OnSurfaceVariant,
      )
    }

    BentoCard(
      containerColor = PrivatePalette.Surface,
      borderColor = PrivatePalette.Outline,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Default.Info,
          contentDescription = null,
          tint = PrivatePalette.Primary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Private Mode is not a VPN",
          style = MaterialTheme.typography.titleMedium,
          color = PrivatePalette.OnBackground,
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text =
          "Websites, your ISP, Wi-Fi router, or workplace network can still see your public IP address and traffic metadata.",
        style = MaterialTheme.typography.bodyMedium,
        color = PrivatePalette.OnSurfaceVariant,
      )
    }
  }
}
