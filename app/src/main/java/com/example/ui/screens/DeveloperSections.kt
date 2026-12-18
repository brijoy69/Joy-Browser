package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DownloadEntity
import com.example.data.repository.BrowserSettings
import com.example.dns.DnsProxyStatus
import com.example.dns.DnsTestResult
import com.example.security.joy_shield.JoyShieldCloudStatus
import com.example.security.joy_shield.LiveDebugTelemetry
import com.example.security.joy_shield.SecurityActivityEvent
import com.example.security.joy_shield.SecurityCountersSnapshot
import com.example.security.joy_shield.UrlReputationInspection
import com.example.ui.components.BentoCard

@Composable
internal fun DevDiagRow(label: String, value: String) {
  Row(
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.45f),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(0.55f),
    )
  }
}

@Composable
internal fun WebRenderingDebugCard(
  settings: BrowserSettings,
  liveTelemetry: LiveDebugTelemetry,
  userAgent: String,
  onToggleFpsOverlay: (Boolean) -> Unit,
) {
  BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Default.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
      Spacer(modifier = Modifier.width(8.dp))
      Text("Web Rendering Debugging", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    Spacer(modifier = Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
        Text("FPS Counter Overlay", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Text(
          "Display real-time FPS badge inside active browser tabs",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Switch(
        checked = settings.fpsOverlayEnabled,
        onCheckedChange = onToggleFpsOverlay,
        modifier = Modifier.testTag("dev_fps_overlay_switch"),
      )
    }
    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
    DevDiagRow("Last Inspected Host", liveTelemetry.lastVisitedHost.ifBlank { "None" })
    DevDiagRow("DOM Ready Timing", if (liveTelemetry.lastDomReadyMs > 0) "${liveTelemetry.lastDomReadyMs} ms" else "Pending")
    DevDiagRow("Page Load Duration", if (liveTelemetry.lastPageLoadMs > 0) "${liveTelemetry.lastPageLoadMs} ms" else "Pending")
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "Console Errors & Warnings (${liveTelemetry.consoleErrors.size})",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.Bold,
    )
    if (liveTelemetry.consoleErrors.isEmpty()) {
      Text(
        "No console errors recorded (sensitive parameters redacted).",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    } else {
      liveTelemetry.consoleErrors.take(4).forEach { entry ->
        Text(
          text = "[${entry.level}] ${entry.message}",
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (liveTelemetry.failedResources.isNotEmpty()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "Failed Resources (${liveTelemetry.failedResources.size})",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
        fontWeight = FontWeight.Bold,
      )
      liveTelemetry.failedResources.take(3).forEach { res ->
        Text(
          text = "${res.host}: ${res.statusCodeOrError}",
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "ACTIVE USER-AGENT",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.Bold,
    )
    Text(
      text = userAgent,
      style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 3,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
internal fun NetworkDebuggingCard(
  dnsStatus: DnsProxyStatus,
  dnsTestResult: DnsTestResult?,
  isTestingDns: Boolean,
  liveTelemetry: LiveDebugTelemetry,
  onRunDnsTest: () -> Unit,
) {
  BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Default.NetworkCheck, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
      Spacer(modifier = Modifier.width(8.dp))
      Text("Network & Redirect Debugging", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    Spacer(modifier = Modifier.height(8.dp))
    DevDiagRow("DoH Resolver", "${dnsStatus.activeProviderName} (${if (dnsStatus.isDohEnabled) "Active" else "Off"})")
    DevDiagRow("Last DoH Latency", if (liveTelemetry.lastDnsLatencyMs > 0) "${liveTelemetry.lastDnsLatencyMs} ms" else "Run probe")
    DevDiagRow("TLS / HTTPS Summary", liveTelemetry.lastTlsSummary)
    if (dnsTestResult != null) {
      DevDiagRow("Latest DNS Probe", "${dnsTestResult.latencyMs}ms · ${dnsTestResult.resolvedIps.firstOrNull() ?: dnsTestResult.errorMessage ?: "No IP"}")
    }
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedButton(
      onClick = onRunDnsTest,
      enabled = !isTestingDns,
      modifier = Modifier.fillMaxWidth().testTag("dev_run_dns_lookup_button"),
    ) {
      Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text(if (isTestingDns) "Resolving via DoH..." else "Test Live DNS Lookup")
    }
    if (liveTelemetry.redirectHops.isNotEmpty()) {
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = "REDIRECT CHAIN HOPS (${liveTelemetry.redirectHops.size})",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
      )
      liveTelemetry.redirectHops.take(4).forEach { hop ->
        Text(
          text = "${hop.fromHost} -> ${hop.toHost}${if (hop.isHttpsDowngrade) " [DOWNGRADE!]" else ""}",
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
          color = if (hop.isHttpsDowngrade) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "Privacy Guard: Cookies, OTPs, passwords & auth tokens are stripped from network traces.",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
internal fun JoyShieldDebuggingCard(
  settings: BrowserSettings,
  counters: SecurityCountersSnapshot,
  cloudStatus: JoyShieldCloudStatus,
  activityEvents: List<SecurityActivityEvent>,
  urlTestResult: UrlReputationInspection?,
  onInspectUrl: (String) -> Unit,
  onRunRedirectProbe: () -> Unit,
  onRunPopupProbe: () -> Unit,
) {
  var urlInput by remember { mutableStateOf("https://slot-gacor-maxwin.invalid/promo") }

  BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
      Spacer(modifier = Modifier.width(8.dp))
      Text("Joy Shield Debugging", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    Spacer(modifier = Modifier.height(8.dp))
    DevDiagRow("Protection Level", settings.joyShieldProtectionLevel.label)
    DevDiagRow("Threat DB Domains", "${cloudStatus.totalBlockedDomains} indexed (v${cloudStatus.databaseVersion})")
    DevDiagRow("Total Prevented", "${counters.totalPrevented} events")
    DevDiagRow("Custom Rules", "${settings.customBlocklist.size} blocked / ${settings.adBlockAllowlist.size} allowed")
    Spacer(modifier = Modifier.height(10.dp))

    Text(
      text = "URL REPUTATION TESTER",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.Bold,
    )
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(
      value = urlInput,
      onValueChange = { urlInput = it },
      label = { Text("Enter URL or domain to inspect") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("dev_url_tester_input"),
    )
    Spacer(modifier = Modifier.height(8.dp))
    Button(
      onClick = { onInspectUrl(urlInput) },
      modifier = Modifier.fillMaxWidth().testTag("dev_url_tester_run_button"),
    ) {
      Text("Inspect URL Reputation")
    }

    urlTestResult?.let { res ->
      Spacer(modifier = Modifier.height(8.dp))
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Host: ${res.host.ifBlank { res.normalizedUrl }} · Risk Score: ${res.score}/100",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
          )
          Text(
            text = "Verdict: ${res.category?.label ?: "Clean / Safe"} · Source: ${res.detectionSource}",
            style = MaterialTheme.typography.bodySmall,
            color = if (res.category != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
          )
          if (res.signals.isNotEmpty()) {
            Text(
              text = "Signals: ${res.signals.joinToString("; ")}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      OutlinedButton(onClick = onRunRedirectProbe, modifier = Modifier.weight(1f)) {
        Text("Test Redirect Check", maxLines = 1)
      }
      OutlinedButton(onClick = onRunPopupProbe, modifier = Modifier.weight(1f)) {
        Text("Test Popup Guard", maxLines = 1)
      }
    }

    if (activityEvents.isNotEmpty()) {
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = "RECENT BLOCKED DOMAINS (${activityEvents.size})",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
      )
      activityEvents.take(4).forEach { ev ->
        Text(
          text = "[${ev.category.name}] ${ev.displayHost}",
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
internal fun DownloadDebuggingCard(
  settings: BrowserSettings,
  activeDownloadTasksCount: Int,
  downloads: List<DownloadEntity>,
  failureLogs: List<String>,
) {
  BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
      Spacer(modifier = Modifier.width(8.dp))
      Text("Download Debugging", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    Spacer(modifier = Modifier.height(8.dp))
    DevDiagRow("Engine Connections", "${settings.downloadConnectionsMode} · Max Concurrent ${settings.maxConcurrentDownloads}")
    DevDiagRow("Active Queue Tasks", activeDownloadTasksCount.toString())
    DevDiagRow("Recorded Downloads", downloads.size.toString())
    val hashedLatest = downloads.firstOrNull { it.sha256Hash.isNotBlank() }
    if (hashedLatest != null) {
      DevDiagRow("Latest SHA-256", "${hashedLatest.fileName}: ${hashedLatest.sha256Hash.take(16)}...")
    } else {
      DevDiagRow("Latest SHA-256", "No hashed completed file yet")
    }
    if (failureLogs.isNotEmpty()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "RECENT DOWNLOAD ERRORS",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
        fontWeight = FontWeight.Bold,
      )
      failureLogs.take(3).forEach { err ->
        Text(
          text = err,
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
internal fun FirebaseCloudDebugCard(
  settings: BrowserSettings,
  firebaseOverallStatus: String,
  securityDbVersion: Int,
  securityDbVerifiedLabel: String,
  remoteConfigSource: String,
  onOpenFirebaseDiagnostics: () -> Unit,
) {
  BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Default.CloudQueue, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
      Spacer(modifier = Modifier.width(8.dp))
      Text("Firebase & Joy Cloud Diagnostics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    Spacer(modifier = Modifier.height(8.dp))
    DevDiagRow("Cloud Status", firebaseOverallStatus)
    DevDiagRow("Security DB", "v$securityDbVersion ($securityDbVerifiedLabel)")
    DevDiagRow("Remote Config", remoteConfigSource)
    DevDiagRow("Crashlytics / Perf", "Crash=${settings.crashlyticsEnabled} · Perf=${settings.performanceMonitoringEnabled}")
    Spacer(modifier = Modifier.height(10.dp))
    Button(
      onClick = onOpenFirebaseDiagnostics,
      modifier = Modifier.fillMaxWidth().testTag("dev_open_firebase_diagnostics"),
    ) {
      Text("Open Firebase Diagnostics Inspector")
    }
  }
}
