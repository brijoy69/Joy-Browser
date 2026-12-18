package com.example.ui.screens

import android.os.Build
import android.webkit.WebSettings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.webkit.WebViewCompat
import com.example.data.model.DownloadEntity
import com.example.data.repository.BrowserSettings
import com.example.dns.DnsProxyStatus
import com.example.dns.DnsTestResult
import com.example.perf.DisplayRefreshInfo
import com.example.perf.MemoryMonitor
import com.example.perf.MemorySnapshot
import com.example.rust.RustDiagnosticReport
import com.example.rust.RustEngineStatus
import com.example.security.joy_shield.JoyShieldCloudStatus
import com.example.security.joy_shield.LiveDebugTelemetry
import com.example.security.joy_shield.SecurityActivityEvent
import com.example.security.joy_shield.SecurityCountersSnapshot
import com.example.security.joy_shield.UrlReputationInspection
import com.example.ui.components.BentoCard
import com.example.ui.theme.JoySpacing
import com.example.ui.theme.LocalJoyExtraColors
import kotlin.math.roundToInt

private enum class RiskyDevConfirmAction {
  REMOTE_WEBVIEW_DEBUG,
  VERBOSE_LOGGING,
  EXPERIMENTAL_QUIC,
  RESET_DEV_PREFS,
  DISABLE_DEV_MODE,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeveloperDashboardScreen(
  settings: BrowserSettings,
  memorySnapshot: MemorySnapshot,
  displayRefreshInfo: DisplayRefreshInfo,
  dnsStatus: DnsProxyStatus,
  dnsTestResult: DnsTestResult? = null,
  isTestingDns: Boolean = false,
  rustEngineStatus: RustEngineStatus = RustEngineStatus(),
  rustDiagnosticReport: RustDiagnosticReport = RustDiagnosticReport(),
  totalTabCount: Int,
  activeWebViewsCount: Int,
  sleepingTabsCount: Int,
  securityCounters: SecurityCountersSnapshot = SecurityCountersSnapshot(),
  cloudStatus: JoyShieldCloudStatus = JoyShieldCloudStatus(),
  activityEvents: List<SecurityActivityEvent> = emptyList(),
  liveTelemetry: LiveDebugTelemetry = LiveDebugTelemetry(),
  urlReputationTestResult: UrlReputationInspection? = null,
  activeDownloadTasksCount: Int = 0,
  downloads: List<DownloadEntity> = emptyList(),
  downloadFailureLogs: List<String> = emptyList(),
  onStartTaskMonitor: () -> Unit,
  onStopTaskMonitor: () -> Unit,
  onToggleWebViewDebugging: (Boolean) -> Unit,
  onToggleFpsOverlay: (Boolean) -> Unit = {},
  onToggleVerboseLogging: (Boolean) -> Unit = {},
  onToggleExperimentalQuic: (Boolean) -> Unit = {},
  onRunDnsTest: () -> Unit = {},
  onInspectUrlReputation: (String) -> Unit = {},
  onRunRedirectProbe: () -> Unit = {},
  onRunPopupProbe: () -> Unit = {},
  onCleanStorageCache: () -> Unit,
  onClearDebugLogs: () -> Unit = {},
  onResetDeveloperPrefs: () -> Unit = {},
  onOptimizeMemory: () -> Unit,
  onOpenTaskManager: () -> Unit,
  onCopyDiagnosticReport: () -> Unit = {},
  onShareDiagnosticReport: () -> Unit = {},
  onLockDeveloperMode: () -> Unit,
  onOpenFirebaseDiagnostics: () -> Unit = {},
  firebaseOverallStatus: String = "Standby",
  securityDbVersion: Int = 100,
  securityDbVerifiedLabel: String = "Local Core",
  remoteConfigSource: String = "Local Defaults",
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)
  DisposableEffect(Unit) {
    onStartTaskMonitor()
    onDispose { onStopTaskMonitor() }
  }

  val context = LocalContext.current
  val extra = LocalJoyExtraColors.current
  val webViewPackage = remember(context) { runCatching { WebViewCompat.getCurrentWebViewPackage(context) }.getOrNull() }
  val defaultUserAgent = remember(context) { runCatching { WebSettings.getDefaultUserAgent(context) }.getOrDefault("Unavailable") }

  var pendingConfirmAction by remember { mutableStateOf<RiskyDevConfirmAction?>(null) }
  var showFullLogsDialog by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Developer Options", style = MaterialTheme.typography.titleLarge)
            Text(
              "Engine · Web · Network · Joy Shield · Logs",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        contentPadding = PaddingValues(JoySpacing.LG),
        verticalArrangement = Arrangement.spacedBy(JoySpacing.MD),
        modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      ) {
        // 7.1 Browser Info
        item {
          BentoCard(containerColor = extra.bentoCardHighlight) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Browser & Engine Info", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            DevDiagRow("App Version / Build", "3.0.0 (Build 300)")
            DevDiagRow("Engine Architecture", "Chromium WebView + Rust ${rustEngineStatus.patchId}")
            DevDiagRow("Primary ABI", rustEngineStatus.abi)
            DevDiagRow("WebView Package", webViewPackage?.packageName ?: "Android System WebView")
            DevDiagRow("Chromium Version", webViewPackage?.versionName ?: "Unknown")
            DevDiagRow("Android SDK", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
          }
        }

        // 7.2 Web Rendering Debugging
        item {
          WebRenderingDebugCard(
            settings = settings,
            liveTelemetry = liveTelemetry,
            userAgent = defaultUserAgent,
            onToggleFpsOverlay = onToggleFpsOverlay,
          )
        }

        // 7.3 Network Debugging
        item {
          NetworkDebuggingCard(
            dnsStatus = dnsStatus,
            dnsTestResult = dnsTestResult,
            isTestingDns = isTestingDns,
            liveTelemetry = liveTelemetry,
            onRunDnsTest = onRunDnsTest,
          )
        }

        // 7.4 Joy Shield Debugging
        item {
          JoyShieldDebuggingCard(
            settings = settings,
            counters = securityCounters,
            cloudStatus = cloudStatus,
            activityEvents = activityEvents,
            urlTestResult = urlReputationTestResult,
            onInspectUrl = onInspectUrlReputation,
            onRunRedirectProbe = onRunRedirectProbe,
            onRunPopupProbe = onRunPopupProbe,
          )
        }

        // 7.5 Download Debugging
        item {
          DownloadDebuggingCard(
            settings = settings,
            activeDownloadTasksCount = activeDownloadTasksCount,
            downloads = downloads,
            failureLogs = downloadFailureLogs,
          )
        }

        // 7.6 Storage & Cache Debugging (Explicit user action only; never auto-clears cookies/data)
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Storage & Cache Debugging", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            DevDiagRow("App & WebView Cache", MemoryMonitor.formatMb(memorySnapshot.cacheSizeMb))
            DevDiagRow("Storage Schema", "Room SQLite v4 (Zero-Plaintext Auth)")
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onCleanStorageCache, modifier = Modifier.fillMaxWidth()) {
              Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Purge WebView & Temp Cache Only")
            }
          }
        }

        // 7.7 Performance Debugging
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Performance Debugging", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            DevDiagRow("Display Refresh / FPS", "${displayRefreshInfo.activeHz.roundToInt()} Hz (${displayRefreshInfo.liveMeasuredFps} FPS)")
            DevDiagRow("App Total PSS", MemoryMonitor.formatMb(memorySnapshot.appTotalPssMb))
            DevDiagRow("Java Heap", "${MemoryMonitor.formatMb(memorySnapshot.javaHeapUsedMb)} / ${MemoryMonitor.formatMb(memorySnapshot.javaHeapMaxMb)}")
            DevDiagRow("Native & Graphics", "${MemoryMonitor.formatMb(memorySnapshot.nativeHeapMb)} + ${MemoryMonitor.formatMb(memorySnapshot.graphicsMb)}")
            DevDiagRow("Tab Pool", "$activeWebViewsCount live · $sleepingTabsCount sleeping / $totalTabCount total")
            DevDiagRow("Threads / Uptime", "${memorySnapshot.threadCount} threads · ${MemoryMonitor.formatDuration(memorySnapshot.uptimeSeconds)}")
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              Button(onClick = onOpenTaskManager, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Task Manager")
              }
              OutlinedButton(onClick = onOptimizeMemory, modifier = Modifier.weight(1f)) {
                Text("Optimize RAM")
              }
            }
          }
        }

        // 7.8 Advanced Controls & Rust Core
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Advanced Controls (Gated)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))

            DevSwitchRow(
              title = "WebView Remote Debugging",
              subtitle = "USB Chrome DevTools inspection (OFF by default)",
              checked = settings.webViewDebuggingEnabled,
              testTag = "dev_webview_debugging_switch",
              onCheckedChange = { enable ->
                if (enable) pendingConfirmAction = RiskyDevConfirmAction.REMOTE_WEBVIEW_DEBUG
                else onToggleWebViewDebugging(false)
              },
            )
            DevSwitchRow(
              title = "Verbose Redacted Debug Logging",
              subtitle = "Capture extra subsystem diagnostics locally",
              checked = settings.verboseDebugLogging,
              testTag = "dev_verbose_logging_switch",
              onCheckedChange = { enable ->
                if (enable) pendingConfirmAction = RiskyDevConfirmAction.VERBOSE_LOGGING
                else onToggleVerboseLogging(false)
              },
            )
            DevSwitchRow(
              title = "Experimental HTTP/3 Connection Hint",
              subtitle = "Prefer QUIC/HTTP3 DoH transport probing when supported",
              checked = settings.experimentalQuicHint,
              testTag = "dev_quic_hint_switch",
              onCheckedChange = { enable ->
                if (enable) pendingConfirmAction = RiskyDevConfirmAction.EXPERIMENTAL_QUIC
                else onToggleExperimentalQuic(false)
              },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            Text(
              text = "RUST CARGO WORKSPACE (${rustEngineStatus.crateCount} CRATES)",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              rustEngineStatus.crates.forEach { crateName ->
                Surface(
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                  shape = MaterialTheme.shapes.small,
                ) {
                  Text(
                    text = crateName,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = { pendingConfirmAction = RiskyDevConfirmAction.RESET_DEV_PREFS },
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reset Flags", maxLines = 1)
              }
              OutlinedButton(
                onClick = { pendingConfirmAction = RiskyDevConfirmAction.DISABLE_DEV_MODE },
                modifier = Modifier.weight(1f).testTag("lock_developer_mode_button"),
              ) {
                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Disable Dev", maxLines = 1)
              }
            }
          }
        }

        // Firebase Cloud Diagnostics Inspector
        item {
          FirebaseCloudDebugCard(
            settings = settings,
            firebaseOverallStatus = firebaseOverallStatus,
            securityDbVersion = securityDbVersion,
            securityDbVerifiedLabel = securityDbVerifiedLabel,
            remoteConfigSource = remoteConfigSource,
            onOpenFirebaseDiagnostics = onOpenFirebaseDiagnostics,
          )
        }

        // 7.9 Debug Log Management
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Debug Log Management (Redacted)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(6.dp))
            DevDiagRow("System Health Score", "${rustDiagnosticReport.healthScore}/100 (${rustDiagnosticReport.totalEntriesLogged} entries)")
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(onClick = { showFullLogsDialog = true }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("View Logs", maxLines = 1)
              }
              OutlinedButton(onClick = onClearDebugLogs, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clear Logs", maxLines = 1)
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = onCopyDiagnosticReport,
                modifier = Modifier.weight(1f).testTag("copy_rust_diagnostics_button"),
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Report", maxLines = 1)
              }
              Button(
                onClick = onShareDiagnosticReport,
                modifier = Modifier.weight(1f).testTag("share_rust_diagnostics_button"),
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export JSON", maxLines = 1)
              }
            }
          }
        }
      }
    }
  }

  pendingConfirmAction?.let { action ->
    val (title, body, confirmText) =
      when (action) {
        RiskyDevConfirmAction.REMOTE_WEBVIEW_DEBUG ->
          Triple(
            "Enable WebView Remote Debugging?",
            "Allows external Chrome DevTools connections over USB (chrome://inspect). Keep OFF during normal browsing.",
            "Enable",
          )
        RiskyDevConfirmAction.VERBOSE_LOGGING ->
          Triple(
            "Enable Verbose Debug Logging?",
            "Captures additional redacted diagnostic telemetry in memory.",
            "Enable",
          )
        RiskyDevConfirmAction.EXPERIMENTAL_QUIC ->
          Triple(
            "Enable Experimental HTTP/3 Hint?",
            "Turns on experimental QUIC/HTTP3 DoH connection probing, which may behave differently on some networks.",
            "Enable",
          )
        RiskyDevConfirmAction.RESET_DEV_PREFS ->
          Triple(
            "Reset Developer Flags?",
            "Resets WebView Remote Debugging, FPS Overlay, Verbose Logging, and experimental flags back to OFF.",
            "Reset",
          )
        RiskyDevConfirmAction.DISABLE_DEV_MODE ->
          Triple(
            "Disable Developer Mode?",
            "Turns off WebView Remote Debugging and hides Developer Options from Settings.",
            "Disable",
          )
      }
    AlertDialog(
      onDismissRequest = { pendingConfirmAction = null },
      title = { Text(title) },
      text = { Text(body) },
      confirmButton = {
        Button(
          onClick = {
            when (action) {
              RiskyDevConfirmAction.REMOTE_WEBVIEW_DEBUG -> onToggleWebViewDebugging(true)
              RiskyDevConfirmAction.VERBOSE_LOGGING -> onToggleVerboseLogging(true)
              RiskyDevConfirmAction.EXPERIMENTAL_QUIC -> onToggleExperimentalQuic(true)
              RiskyDevConfirmAction.RESET_DEV_PREFS -> onResetDeveloperPrefs()
              RiskyDevConfirmAction.DISABLE_DEV_MODE -> {
                onLockDeveloperMode()
                onBack()
              }
            }
            pendingConfirmAction = null
          },
          colors =
            if (action == RiskyDevConfirmAction.DISABLE_DEV_MODE || action == RiskyDevConfirmAction.REMOTE_WEBVIEW_DEBUG) {
              ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            } else {
              ButtonDefaults.buttonColors()
            },
        ) {
          Text(confirmText)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingConfirmAction = null }) { Text("Cancel") }
      },
    )
  }

  if (showFullLogsDialog) {
    AlertDialog(
      onDismissRequest = { showFullLogsDialog = false },
      title = { Text("Redacted Diagnostic Logs") },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          if (rustDiagnosticReport.recentEntries.isEmpty()) {
            Text("No redacted diagnostic entries logged.", style = MaterialTheme.typography.bodySmall)
          } else {
            rustDiagnosticReport.recentEntries.forEach { entry ->
              Text(
                text = "[${entry.severity}/${entry.subsystem}] ${entry.message}",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
              )
            }
          }
        }
      },
      confirmButton = {
        Button(onClick = { showFullLogsDialog = false }) { Text("Close") }
      },
    )
  }
}

@Composable
private fun DevSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}
