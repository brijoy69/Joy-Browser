package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.BrowserSettings
import com.example.perf.DisplayRefreshInfo
import com.example.perf.MemoryMonitor
import com.example.perf.MemorySnapshot
import com.example.perf.RefreshRateMode
import com.example.ui.components.BentoCard
import com.example.ui.theme.LocalJoyExtraColors
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
  settings: BrowserSettings,
  memorySnapshot: MemorySnapshot,
  displayRefreshInfo: DisplayRefreshInfo,
  activeWebViewsCount: Int,
  sleepingTabsCount: Int,
  onStartTaskMonitor: () -> Unit,
  onStopTaskMonitor: () -> Unit,
  onOpenTaskManager: () -> Unit,
  onOptimizeMemory: () -> Unit,
  onToggleUltraLightRam: (Boolean) -> Unit,
  onToggleAutoSleepBackground: (Boolean) -> Unit,
  onSelectRefreshRateMode: (RefreshRateMode) -> Unit,
  onOpenThemeSelector: () -> Unit,
  onFontScaleChange: (Float) -> Unit,
  onToggleEyeComfort: (Boolean) -> Unit,
  onEyeComfortWarmthChange: (Float) -> Unit,
  onToggleHomepageGreeting: (Boolean) -> Unit,
  onToggleHomepageBookmarks: (Boolean) -> Unit,
  onToggleHomepageRecent: (Boolean) -> Unit,
  onToggleSearchSuggestions: (Boolean) -> Unit,
  onToggleVoiceSearch: (Boolean) -> Unit,
  onToggleDoNotTrack: (Boolean) -> Unit,
  onToggleThirdPartyCookies: (Boolean) -> Unit,
  onToggleAutoClosePrivateLeave: (Boolean) -> Unit,
  onCycleInactivityTimeout: (Int) -> Unit,
  onToggleClosePrivateExit: (Boolean) -> Unit,
  onToggleExternalLinkPrompt: (Boolean) -> Unit,
  onOpenDnsProtection: () -> Unit,
  onOpenHistory: () -> Unit,
  onOpenDownloads: () -> Unit,
  onClearBrowsingData: (history: Boolean, cookies: Boolean, cache: Boolean) -> Unit,
  onRestoreDefaults: () -> Unit,
) {
  DisposableEffect(Unit) {
    onStartTaskMonitor()
    onDispose { onStopTaskMonitor() }
  }

  val extra = LocalJoyExtraColors.current
  var showClearDataDialog by remember { mutableStateOf(false) }
  var showAboutDocDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
  var showRestoreConfirmDialog by remember { mutableStateOf(false) }

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
    ) {
      item {
        Text(
          text = "Settings",
          style = MaterialTheme.typography.headlineMedium,
          modifier = Modifier.padding(top = 4.dp),
        )
      }

      // 0. Live Task Manager & Performance
      item {
        BentoCard(containerColor = extra.bentoCardHighlight) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Live Task Manager",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Real-time RAM monitor & process controller",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = MemoryMonitor.formatMb(memorySnapshot.appTotalPssMb),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }

          Spacer(modifier = Modifier.height(10.dp))
          LinearProgressIndicator(
            progress = { (memorySnapshot.deviceUsedPercent / 100f).coerceIn(0f, 1f) },
            color =
              if (memorySnapshot.deviceUsedPercent >= 85 || memorySnapshot.isDeviceLowMemory) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
          )
          Spacer(modifier = Modifier.height(6.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
              text = "System RAM: ${memorySnapshot.deviceUsedPercent}% used",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "$activeWebViewsCount active · $sleepingTabsCount sleeping",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Spacer(modifier = Modifier.height(12.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = onOpenTaskManager,
              modifier = Modifier.weight(1f).testTag("settings_open_task_manager"),
            ) {
              Text("Open Task Manager", maxLines = 1)
            }
            OutlinedButton(
              onClick = onOptimizeMemory,
              modifier = Modifier.testTag("settings_optimize_ram"),
            ) {
              Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Free RAM")
            }
          }

          Spacer(modifier = Modifier.height(8.dp))
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
          SettingsSwitchRow(
            title = "Ultra-Light RAM Mode",
            subtitle = "Keep at most 1 live tab in memory; sleep others immediately",
            checked = settings.ultraLightRamMode,
            onCheckedChange = onToggleUltraLightRam,
          )
          SettingsSwitchRow(
            title = "Auto-Sleep in Background",
            subtitle = "Pause WebViews & trim caches when app moves to background",
            checked = settings.autoSleepOnBackground,
            onCheckedChange = onToggleAutoSleepBackground,
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
          Spacer(modifier = Modifier.height(8.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              Icons.Default.Speed,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Display Refresh Rate (${displayRefreshInfo.activeHz.roundToInt()} Hz · ${displayRefreshInfo.liveMeasuredFps} FPS)",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
          }
          Text(
            text = "Panel supports ${displayRefreshInfo.minSupportedHz.roundToInt()}–${displayRefreshInfo.maxSupportedHz.roundToInt()} Hz (1–180Hz engine)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(6.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(RefreshRateMode.entries) { mode ->
              FilterChip(
                selected = settings.refreshRateMode == mode,
                onClick = { onSelectRefreshRateMode(mode) },
                label = { Text(mode.label, maxLines = 1) },
                modifier = Modifier.testTag("settings_refresh_${mode.name.lowercase()}"),
              )
            }
          }
        }
      }

      // 1. Appearance
      item {
        BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
          SectionTitle("Appearance")
          SettingsActionRow(
            icon = Icons.Default.Palette,
            title = "Theme & Mode",
            subtitle = "${settings.themeId.displayName} · ${settings.themeMode.label}",
            onClick = onOpenThemeSelector,
            testTag = "settings_theme_row",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
          Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Text(
              text = "Font & Web Zoom (${(settings.fontScale * 100).roundToInt()}%)",
              style = MaterialTheme.typography.titleMedium,
            )
            Slider(
              value = settings.fontScale,
              onValueChange = onFontScaleChange,
              valueRange = 0.85f..1.30f,
              steps = 8,
            )
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
          SettingsSwitchRow(
            title = "Eye Comfort Filter",
            subtitle = "Warm blue-light shield for comfortable night reading & video",
            checked = settings.eyeComfortEnabled,
            onCheckedChange = onToggleEyeComfort,
          )
          if (settings.eyeComfortEnabled) {
            Column(modifier = Modifier.padding(bottom = 8.dp)) {
              Text(
                text = "Warmth Intensity (${(settings.eyeComfortWarmth * 100).roundToInt()}%)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Slider(
                value = settings.eyeComfortWarmth,
                onValueChange = onEyeComfortWarmthChange,
                valueRange = 0.10f..0.55f,
              )
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
          SettingsSwitchRow(
            title = "Greeting & Date on Home",
            subtitle = "Show time-of-day header",
            checked = settings.showGreeting,
            onCheckedChange = onToggleHomepageGreeting,
          )
          SettingsSwitchRow(
            title = "Pinned Bookmarks on Home",
            subtitle = "Display pinned bookmark strip",
            checked = settings.showRecentBookmarks,
            onCheckedChange = onToggleHomepageBookmarks,
          )
          SettingsSwitchRow(
            title = "Recently Visited on Home",
            subtitle = "Standard tabs only",
            checked = settings.showRecentlyVisited,
            onCheckedChange = onToggleHomepageRecent,
          )
        }
      }

      // 2. Search
      item {
        BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
          SectionTitle("Search")
          SettingsInfoRow(
            icon = Icons.Default.Search,
            title = "Default Search Engine",
            subtitle = "Google (https://www.google.com)",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
          SettingsSwitchRow(
            title = "Google Search Suggestions",
            subtitle = "Show autocomplete suggestions while typing",
            checked = settings.searchSuggestionsEnabled,
            onCheckedChange = onToggleSearchSuggestions,
          )
          SettingsSwitchRow(
            title = "Voice Search",
            subtitle = "Show microphone action in search bar",
            checked = settings.voiceSearchEnabled,
            onCheckedChange = onToggleVoiceSearch,
          )
        }
      }

      // 3. Privacy & Private Tab
      item {
        BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
          SectionTitle("Privacy & Security")
          SettingsActionRow(
            icon = Icons.Default.Shield,
            title = "DNS Protection & Ad Blocking",
            subtitle = if (settings.dnsEnabled) "DoH Enabled · ${settings.dnsProviderId.replaceFirstChar { it.uppercase() }}" else "Disabled",
            onClick = onOpenDnsProtection,
            testTag = "settings_dns_row",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
          SettingsActionRow(
            icon = Icons.Default.CleaningServices,
            title = "Clear Browsing Data",
            subtitle = "History, cookies, and cached files",
            onClick = { showClearDataDialog = true },
            testTag = "settings_clear_data_row",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
          SettingsSwitchRow(
            title = "Send Do Not Track",
            subtitle = "Include DNT & Sec-GPC headers on requests",
            checked = settings.doNotTrackEnabled,
            onCheckedChange = onToggleDoNotTrack,
          )
          SettingsSwitchRow(
            title = "Allow Third-Party Cookies",
            subtitle = "Standard tabs only (always blocked in Private)",
            checked = settings.thirdPartyCookiesEnabled,
            onCheckedChange = onToggleThirdPartyCookies,
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
          SettingsSwitchRow(
            title = "Close Private Tabs on Exit",
            subtitle = "Erase private session when Joy Browser closes",
            checked = settings.closePrivateOnExit,
            onCheckedChange = onToggleClosePrivateExit,
          )
          SettingsSwitchRow(
            title = "Auto-Close When Leaving App",
            subtitle = "Wipe private tabs when switching apps",
            checked = settings.autoClosePrivateOnLeave,
            onCheckedChange = onToggleAutoClosePrivateLeave,
          )
          val nextTimeout =
            when (settings.autoClosePrivateInactivityMinutes) {
              0 -> 5
              5 -> 15
              15 -> 30
              else -> 0
            }
          SettingsActionRow(
            icon = Icons.Default.VisibilityOff,
            title = "Private Inactivity Timeout",
            subtitle =
              if (settings.autoClosePrivateInactivityMinutes == 0) "Off"
              else "Close after ${settings.autoClosePrivateInactivityMinutes} minutes in background",
            onClick = { onCycleInactivityTimeout(nextTimeout) },
          )
        }
      }

      // 4. Browser & Tools
      item {
        BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
          SectionTitle("Browser & Data")
          SettingsActionRow(
            icon = Icons.Default.History,
            title = "Browsing History",
            subtitle = "Search or clear standard history",
            onClick = onOpenHistory,
          )
          SettingsActionRow(
            icon = Icons.Default.Download,
            title = "Download Manager",
            subtitle = "View active and completed downloads",
            onClick = onOpenDownloads,
          )
          SettingsSwitchRow(
            title = "Confirm External App Links",
            subtitle = "Ask before opening tel:, mailto:, or other apps",
            checked = settings.openExternalLinksPrompt,
            onCheckedChange = onToggleExternalLinkPrompt,
          )
          SettingsActionRow(
            icon = Icons.Default.Restore,
            title = "Restore Default Settings",
            subtitle = "Reset themes, DNS, and browser options",
            onClick = { showRestoreConfirmDialog = true },
          )
        }
      }

      // 5. About
      item {
        BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
          SectionTitle("About")
          SettingsInfoRow(
            icon = Icons.Default.Info,
            title = "Joy Browser",
            subtitle = "Version 1.0 (Build 1) · Brijoy Software",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
          SettingsActionRow(
            icon = Icons.Default.Info,
            title = "Privacy Policy",
            subtitle = "Zero telemetry, local-first storage",
            onClick = {
              showAboutDocDialog =
                "Privacy Policy" to
                "Joy Browser by Brijoy Software stores bookmarks, standard history, and settings exclusively on your device. " +
                  "Private Tabs run in an isolated WebView profile and erase cookies, cache, and storage when closed. " +
                  "WebView anonymous metrics collection is opted out by default."
            },
          )
          SettingsActionRow(
            icon = Icons.Default.Info,
            title = "Terms of Use & Open Source Licenses",
            subtitle = "AndroidX, WebKit, Jetpack Compose, Room, OkHttp",
            onClick = {
              showAboutDocDialog =
                "Open Source & Terms" to
                "Joy Browser is provided by Brijoy Software as-is for personal web browsing.\n\n" +
                  "Key Open Source Components:\n" +
                  "• AndroidX Jetpack Compose, Room, DataStore, Navigation, WebKit (Apache 2.0)\n" +
                  "• OkHttp & Kotlin Coroutines / Serialization (Apache 2.0)"
            },
          )
        }
      }

      item { Spacer(modifier = Modifier.height(12.dp)) }
    }
  }

  if (showClearDataDialog) {
    ClearBrowsingDataDialog(
      onDismiss = { showClearDataDialog = false },
      onConfirm = { h, c, ca ->
        onClearBrowsingData(h, c, ca)
        showClearDataDialog = false
      },
    )
  }

  if (showRestoreConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showRestoreConfirmDialog = false },
      title = { Text("Restore Default Settings?") },
      text = { Text("Themes, DNS presets, and browser preferences will reset to defaults. Your bookmarks will be kept.") },
      confirmButton = {
        Button(
          onClick = {
            onRestoreDefaults()
            showRestoreConfirmDialog = false
          }
        ) { Text("Restore") }
      },
      dismissButton = {
        TextButton(onClick = { showRestoreConfirmDialog = false }) { Text("Cancel") }
      },
    )
  }

  showAboutDocDialog?.let { (title, body) ->
    AlertDialog(
      onDismissRequest = { showAboutDocDialog = null },
      title = { Text(title) },
      text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
      confirmButton = { TextButton(onClick = { showAboutDocDialog = null }) { Text("Close") } },
    )
  }
}

@Composable
private fun SectionTitle(title: String) {
  Text(
    text = title,
    style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(bottom = 6.dp),
  )
}

@Composable
private fun SettingsActionRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  testTag: String? = null,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(vertical = 10.dp)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
  ) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun SettingsInfoRow(icon: ImageVector, title: String, subtitle: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
  ) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun SettingsSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clickable { onCheckedChange(!checked) }
        .padding(vertical = 6.dp),
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
private fun ClearBrowsingDataDialog(
  onDismiss: () -> Unit,
  onConfirm: (history: Boolean, cookies: Boolean, cache: Boolean) -> Unit,
) {
  var clearHistory by remember { mutableStateOf(true) }
  var clearCookies by remember { mutableStateOf(true) }
  var clearCache by remember { mutableStateOf(true) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Clear Browsing Data") },
    text = {
      Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { clearHistory = !clearHistory }) {
          Checkbox(checked = clearHistory, onCheckedChange = { clearHistory = it })
          Text("Standard Browsing History")
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { clearCookies = !clearCookies }) {
          Checkbox(checked = clearCookies, onCheckedChange = { clearCookies = it })
          Text("Cookies & Site Storage")
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { clearCache = !clearCache }) {
          Checkbox(checked = clearCache, onCheckedChange = { clearCache = it })
          Text("Cached Images & Files")
        }
      }
    },
    confirmButton = {
      Button(onClick = { onConfirm(clearHistory, clearCookies, clearCache) }) {
        Text("Clear Data")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
