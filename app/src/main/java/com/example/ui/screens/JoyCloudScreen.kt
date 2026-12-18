package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.BrowserSettings
import com.example.firebase.CloudSyncSummary
import com.example.firebase.JoyCloudUser
import com.example.firebase.RemoteBrowserPolicy
import com.example.security.joy_shield.JoyShieldCloudStatus
import com.example.ui.components.BentoCard
import com.example.ui.theme.JoySpacing
import com.example.ui.theme.LocalJoyExtraColors
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoyCloudScreen(
  settings: BrowserSettings,
  cloudUser: JoyCloudUser?,
  isSigningIn: Boolean,
  isOnline: Boolean,
  syncSummary: CloudSyncSummary,
  shieldStatus: JoyShieldCloudStatus,
  remotePolicy: RemoteBrowserPolicy,
  onSignInGoogle: () -> Unit,
  onSignOut: () -> Unit,
  onSyncNow: () -> Unit,
  onCheckSecurityUpdate: () -> Unit,
  onRollbackSecurityDb: () -> Unit,
  onUpdateCloudSync: (enabled: Boolean?, bookmarks: Boolean?, prefs: Boolean?, shieldPrefs: Boolean?, autoUpdate: Boolean?) -> Unit,
  onUpdateTelemetry: (crashlytics: Boolean?, perf: Boolean?) -> Unit,
  onUpdateNotifications: (security: Boolean?, updates: Boolean?, system: Boolean?, account: Boolean?) -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onSubmitThreatReport: (host: String, category: String, reason: String) -> Unit,
  onOpenCloudDiagnostics: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val extra = LocalJoyExtraColors.current
  var showReportDialog by remember { mutableStateOf(false) }

  val connectionLabel =
    when {
      !isOnline -> "Offline · Local Protection Active"
      syncSummary.lastError != null -> "Degraded (${syncSummary.lastError.take(36)})"
      cloudUser != null -> "Connected (${remotePolicy.sourceLabel})"
      else -> "Standby · Signed Out (Local Mode)"
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Joy Cloud & Shield Intelligence", style = MaterialTheme.typography.titleLarge)
            Text(
              connectionLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("joy_cloud_back")) {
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
        modifier = Modifier.fillMaxSize().widthIn(max = 700.dp),
      ) {
        // 1. Live Cloud & Security Database Overview
        item {
          BentoCard(containerColor = extra.bentoCardHighlight) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text("Joy Cloud Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                  connectionLabel,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Spacer(modifier = Modifier.height(10.dp))
            CloudStatusRow("Security Database", "v${shieldStatus.databaseVersion} (${shieldStatus.totalBlockedDomains} rules)")
            CloudStatusRow("Integrity Check", shieldStatus.verificationLabel)
            CloudStatusRow("Last Security Update", formatCloudTimestamp(shieldStatus.lastUpdatedAtMs))
            CloudStatusRow("Last Cloud Sync", formatCloudTimestamp(syncSummary.lastSyncAtMs))
            CloudStatusRow("Remote Policy", "${remotePolicy.sourceLabel} · Min v${remotePolicy.minimumSupportedVersion}")
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              Button(
                onClick = onCheckSecurityUpdate,
                enabled = !shieldStatus.isUpdating,
                modifier = Modifier.weight(1f).testTag("joy_cloud_check_security_update"),
              ) {
                Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (shieldStatus.isUpdating) "Updating…" else "Check Update", maxLines = 1)
              }
              OutlinedButton(
                onClick = onSyncNow,
                enabled = !syncSummary.isSyncing && cloudUser != null,
                modifier = Modifier.weight(1f).testTag("joy_cloud_sync_now"),
              ) {
                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (syncSummary.isSyncing) "Syncing…" else "Sync Now", maxLines = 1)
              }
            }
            if (shieldStatus.rolledBack) {
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "Database automatically protected via rollback safeguard.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }

        // 2. Optional Google Account
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(8.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text("Optional Cloud Account", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                  text = if (cloudUser != null) "${cloudUser.displayName} (${cloudUser.emailMasked})"
                  else "Not signed in · Browsing & local Joy Shield remain 100% active",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (cloudUser == null) {
              Button(
                onClick = onSignInGoogle,
                enabled = !isSigningIn,
                modifier = Modifier.fillMaxWidth().testTag("joy_cloud_google_signin"),
              ) {
                Text(if (isSigningIn) "Connecting Google Account…" else "Sign in with Google (Optional)")
              }
            } else {
              OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().testTag("joy_cloud_signout"),
              ) {
                Text("Sign Out & Keep Data Local")
              }
            }
          }
        }

        // 3. Selective Cloud Sync (strictly excludes history & private tabs)
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Manage Cloud Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(
              text = "Private tabs, browsing history, cookies, and passwords are never synced to the cloud.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
            CloudSwitchRow(
              title = "Enable Joy Cloud Sync",
              subtitle = if (cloudUser == null) "Requires optional Google Sign-In" else "Sync opted-in bookmarks & preferences",
              checked = settings.joyCloudSyncEnabled,
              enabled = cloudUser != null,
              onCheckedChange = { onUpdateCloudSync(it, null, null, null, null) },
            )
            CloudSwitchRow(
              title = "Sync Bookmarks & Reading List",
              subtitle = "${syncSummary.syncedBookmarksCount} synced",
              checked = settings.joyCloudSyncBookmarks,
              enabled = cloudUser != null && settings.joyCloudSyncEnabled,
              onCheckedChange = { onUpdateCloudSync(null, it, null, null, null) },
            )
            CloudSwitchRow(
              title = "Sync Themes & Appearance",
              subtitle = "Theme ID, light/dark mode & font scale",
              checked = settings.joyCloudSyncSettings,
              enabled = cloudUser != null && settings.joyCloudSyncEnabled,
              onCheckedChange = { onUpdateCloudSync(null, null, it, null, null) },
            )
            CloudSwitchRow(
              title = "Sync Joy Shield Preferences",
              subtitle = "Filter toggles & DoH preset",
              checked = settings.joyCloudSyncShieldPrefs,
              enabled = cloudUser != null && settings.joyCloudSyncEnabled,
              onCheckedChange = { onUpdateCloudSync(null, null, null, it, null) },
            )
            CloudSwitchRow(
              title = "Auto-Update Threat Intelligence",
              subtitle = "Fetch signed ECDSA + SHA-256 updates cleanly in background",
              checked = settings.joyShieldAutoUpdateEnabled,
              enabled = true,
              onCheckedChange = { onUpdateCloudSync(null, null, null, null, it) },
            )
          }
        }

        // 4. Privacy & Diagnostics Telemetry Toggles
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Privacy & Cloud Telemetry", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(
              text = "URLs, search queries, passwords, cookies, and form inputs are never logged.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
            CloudSwitchRow(
              title = "Crash Reporting (Crashlytics)",
              subtitle = if (settings.crashlyticsEnabled) "Active · Engine & security error telemetry" else "Paused",
              checked = settings.crashlyticsEnabled,
              enabled = true,
              onCheckedChange = { onUpdateTelemetry(it, null) },
            )
            CloudSwitchRow(
              title = "Performance Monitoring",
              subtitle = if (settings.performanceMonitoringEnabled) "Active · Startup, shield scan & download traces" else "Paused",
              checked = settings.performanceMonitoringEnabled,
              enabled = true,
              onCheckedChange = { onUpdateTelemetry(null, it) },
            )
          }
        }

        // 5. Notification Channels (FCM)
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Notification Channels (FCM)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(6.dp))
            CloudSwitchRow(
              title = "Security & Threat Updates (JOY_SECURITY)",
              subtitle = "Triggers verified HTTPS security DB refresh",
              checked = settings.notifySecurityAlerts,
              enabled = true,
              onCheckedChange = {
                if (it) onRequestNotificationPermission()
                onUpdateNotifications(it, null, null, null)
              },
            )
            CloudSwitchRow(
              title = "Browser Updates (JOY_UPDATE)",
              subtitle = "Version & patch announcements",
              checked = settings.notifyBrowserUpdates,
              enabled = true,
              onCheckedChange = {
                if (it) onRequestNotificationPermission()
                onUpdateNotifications(null, it, null, null)
              },
            )
            CloudSwitchRow(
              title = "System Notices (JOY_SYSTEM)",
              subtitle = "Service maintenance advisories",
              checked = settings.notifySystemAnnouncements,
              enabled = true,
              onCheckedChange = {
                if (it) onRequestNotificationPermission()
                onUpdateNotifications(null, null, it, null)
              },
            )
            CloudSwitchRow(
              title = "Account Activity (JOY_ACCOUNT)",
              subtitle = "Optional Joy Cloud sync status",
              checked = settings.notifyAccountEvents,
              enabled = true,
              onCheckedChange = {
                if (it) onRequestNotificationPermission()
                onUpdateNotifications(null, null, null, it)
              },
            )
          }
        }

        // 6. Security Report, Rollback & Cloud Diagnostics
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Cloud Intelligence Actions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = { showReportDialog = true },
                modifier = Modifier.weight(1f).testTag("joy_cloud_report_threat"),
              ) {
                Icon(Icons.Default.Report, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Report Threat", maxLines = 1)
              }
              OutlinedButton(
                onClick = onRollbackSecurityDb,
                modifier = Modifier.weight(1f).testTag("joy_cloud_rollback_db"),
              ) {
                Text("Rollback DB", maxLines = 1)
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
              onClick = onOpenCloudDiagnostics,
              modifier = Modifier.fillMaxWidth().testTag("joy_cloud_open_diagnostics"),
            ) {
              Text("View Cloud Diagnostics")
            }
          }
        }
      }
    }
  }

  if (showReportDialog) {
    ReportThreatDialog(
      onDismiss = { showReportDialog = false },
      onSubmit = { host, category, reason ->
        onSubmitThreatReport(host, category, reason)
        showReportDialog = false
      },
    )
  }
}

@Composable
private fun CloudStatusRow(label: String, value: String) {
  Row(
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
  }
}

@Composable
private fun CloudSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  enabled: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .clickable(enabled = enabled) { onCheckedChange(!checked) }
      .padding(vertical = 6.dp),
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
  }
}

@Composable
private fun ReportThreatDialog(
  onDismiss: () -> Unit,
  onSubmit: (host: String, category: String, reason: String) -> Unit,
) {
  var hostInput by remember { mutableStateOf("") }
  var reasonInput by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf("phishing") }
  val categories = listOf("phishing", "scam", "gambling", "malware", "redirect")

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Report Suspicious Domain") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          "Only the domain name and reason are submitted. Full URLs, query parameters, and cookies are automatically stripped.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = hostInput,
          onValueChange = { hostInput = it },
          label = { Text("Domain (e.g. fake-login.example)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          categories.take(3).forEach { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = cat },
              label = { Text(cat) },
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          categories.drop(3).forEach { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = cat },
              label = { Text(cat) },
            )
          }
        }
        OutlinedTextField(
          value = reasonInput,
          onValueChange = { reasonInput = it },
          label = { Text("Reason") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(hostInput, selectedCategory, reasonInput) },
        enabled = hostInput.isNotBlank() && reasonInput.trim().length >= 4,
      ) {
        Text("Submit")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

private fun formatCloudTimestamp(ms: Long): String {
  if (ms <= 0L) return "Not yet synced"
  return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(ms))
}
