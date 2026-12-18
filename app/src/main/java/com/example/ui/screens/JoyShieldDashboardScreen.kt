package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.BrowserSettings
import com.example.data.repository.JoyShieldProtectionLevel
import com.example.security.joy_shield.JoyShieldCloudStatus
import com.example.security.joy_shield.SecurityActivityEvent
import com.example.security.joy_shield.SecurityCountersSnapshot
import com.example.ui.components.BentoCard
import com.example.ui.theme.JoySpacing
import com.example.ui.theme.LocalJoyExtraColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ShieldListManagerModal {
  BLOCKLIST,
  ALLOWLIST,
  NOTIFICATIONS,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoyShieldDashboardScreen(
  settings: BrowserSettings,
  counters: SecurityCountersSnapshot,
  activityEvents: List<SecurityActivityEvent>,
  cloudStatus: JoyShieldCloudStatus,
  onToggleMasterShield: (Boolean) -> Unit,
  onSelectProtectionLevel: (JoyShieldProtectionLevel) -> Unit,
  onToggleAdBlock: (Boolean) -> Unit,
  onToggleAntiJudol: (Boolean) -> Unit,
  onToggleAntiScam: (Boolean) -> Unit,
  onToggleAntiPhishing: (Boolean) -> Unit,
  onToggleAntiTracker: (Boolean) -> Unit,
  onToggleAntiPopup: (Boolean) -> Unit,
  onToggleAntiRedirect: (Boolean) -> Unit,
  onToggleNotificationProtection: (Boolean) -> Unit,
  onToggleDownloadProtection: (Boolean) -> Unit,
  onAddAllowlist: (String) -> Unit,
  onRemoveAllowlist: (String) -> Unit,
  onAddCustomBlock: (String) -> Unit,
  onRemoveCustomBlock: (String) -> Unit,
  onAddNotificationSite: (String) -> Unit,
  onRemoveNotificationSite: (String) -> Unit,
  onUpdateSecurityDatabase: () -> Unit,
  onClearActivityHistory: () -> Unit,
  onResetProtectionSettings: () -> Unit,
  onOpenDnsSettings: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val extra = LocalJoyExtraColors.current
  var showSecurityReportDialog by remember { mutableStateOf(false) }
  var activeListModal by remember { mutableStateOf<ShieldListManagerModal?>(null) }
  var showResetConfirm by remember { mutableStateOf(false) }

  val lastUpdatedLabel =
    remember(cloudStatus.lastUpdatedAtMs, cloudStatus.lastCheckedAtMs) {
      val ts = maxOf(cloudStatus.lastUpdatedAtMs, cloudStatus.lastCheckedAtMs)
      if (ts > 0L) SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(ts))
      else "Built-in Offline Core Ready"
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Joy Shield", style = MaterialTheme.typography.titleLarge)
            Text(
              text =
                if (settings.joyShieldEnabled) "Active · ${settings.joyShieldProtectionLevel.label}"
                else "Protection Paused",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (settings.joyShieldEnabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("joy_shield_back_button")) {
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
        // 1. Master Status & Database Metadata Card
        item {
          BentoCard(containerColor = extra.bentoCardHighlight) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(
                imageVector = if (settings.joyShieldEnabled) Icons.Default.Shield else Icons.Default.Warning,
                contentDescription = null,
                tint =
                  if (settings.joyShieldEnabled) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(30.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (settings.joyShieldEnabled) "Protection ON" else "Protection OFF",
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "Threat DB v${cloudStatus.databaseVersion} · Updated: $lastUpdatedLabel",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.joyShieldEnabled,
                onCheckedChange = onToggleMasterShield,
                modifier = Modifier.testTag("joy_shield_master_switch"),
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text =
                "Real-time multi-layer defense against judol, phishing, scams, trackers, ads, pop-ups, and suspicious downloads.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              Button(
                onClick = onUpdateSecurityDatabase,
                enabled = !cloudStatus.isUpdating,
                modifier = Modifier.weight(1f).testTag("joy_shield_update_db_button"),
              ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (cloudStatus.isUpdating) "Updating..." else "Update Security DB", maxLines = 1)
              }
              OutlinedButton(
                onClick = { showSecurityReportDialog = true },
                modifier = Modifier.weight(1f).testTag("joy_shield_report_button"),
              ) {
                Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Security Report", maxLines = 1)
              }
            }
          }
        }

        // 2. Bento 2x3 Counters Grid
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Text(
              text = "Protection Statistics",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                CounterTile("Ads Blocked", counters.adsBlocked, Modifier.weight(1f))
                CounterTile("Trackers Blocked", counters.trackersBlocked, Modifier.weight(1f))
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                CounterTile("Malicious Prevented", counters.maliciousSitesPrevented, Modifier.weight(1f))
                CounterTile("Pop-ups Prevented", counters.popupsBlocked, Modifier.weight(1f))
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                CounterTile("Redirects Blocked", counters.redirectsBlocked, Modifier.weight(1f))
                CounterTile("Notif Requests Blocked", counters.notificationRequestsBlocked, Modifier.weight(1f))
              }
            }
          }
        }

        // 3. Protection Level Presets (Standard / Advanced / Maximum)
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Text(
              text = "Protection Level",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              JoyShieldProtectionLevel.entries.forEach { level ->
                FilterChip(
                  selected = settings.joyShieldProtectionLevel == level,
                  onClick = { onSelectProtectionLevel(level) },
                  label = {
                    Text(
                      text = when (level) {
                        JoyShieldProtectionLevel.STANDARD -> "Standard"
                        JoyShieldProtectionLevel.ADVANCED -> "Advanced"
                        JoyShieldProtectionLevel.MAXIMUM -> "Maximum"
                      },
                      maxLines = 1,
                    )
                  },
                  modifier = Modifier.testTag("shield_level_${level.name.lowercase()}"),
                )
              }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = settings.joyShieldProtectionLevel.summary,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (settings.joyShieldProtectionLevel == JoyShieldProtectionLevel.MAXIMUM) {
              Spacer(modifier = Modifier.height(8.dp))
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
              ) {
                Text(
                  text =
                    "Compatibility Notice: Maximum level applies strict 3rd-party tracking script blocking and fingerprinting defense. Some interactive login/media sites may display reduced widgets unless allowlisted.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }
          }
        }

        // 4. Granular Protection Toggles
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Text(
              text = "Active Protection Layers",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            ShieldSwitchRow("Ad Blocking", "Filter banner ads, pop-unders & intrusive overlays", settings.adBlockEnabled, onToggleAdBlock)
            ShieldSwitchRow("Anti-Judol Protection", "Block online gambling domains, aliases & promo redirects", settings.antiJudolEnabled, onToggleAntiJudol)
            ShieldSwitchRow("Anti-Scam Protection", "Block fake giveaways, fraud portals & support lures", settings.antiScamEnabled, onToggleAntiScam)
            ShieldSwitchRow("Anti-Phishing Protection", "Detect lookalike impersonation, punycode & credential lures", settings.antiPhishingEnabled, onToggleAntiPhishing)
            ShieldSwitchRow("Anti-Tracker Protection", "Block analytics pixels & cross-site tracking scripts", settings.antiTrackerEnabled, onToggleAntiTracker)
            ShieldSwitchRow("Anti-Popup Protection", "Prevent unsolicited new-tab pop-ups & overlays", settings.blockPopupsEnabled, onToggleAntiPopup)
            ShieldSwitchRow("Anti-Redirect Protection", "Stop forced ad-network & multi-hop redirects", settings.antiRedirectEnabled, onToggleAntiRedirect)
            ShieldSwitchRow("Notification Protection", "Block notification permission spam by default", settings.notificationProtectionEnabled, onToggleNotificationProtection)
            ShieldSwitchRow("Malicious Download Protection", "Warn on risky APKs/executables & compute SHA-256", settings.downloadProtectionEnabled, onToggleDownloadProtection)
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenDnsSettings).padding(vertical = 10.dp),
            ) {
              Icon(Icons.Default.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text("Secure DNS (DoH)", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                  text = if (settings.dnsEnabled) "Active (${settings.dnsProviderId})" else "Disabled",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text("Configure", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
          }
        }

        // 5. Rule Management & Reset Buttons
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Text(
              text = "Lists & Preferences",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = { activeListModal = ShieldListManagerModal.BLOCKLIST },
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Blocklist (${settings.customBlocklist.size})", maxLines = 1)
              }
              OutlinedButton(
                onClick = { activeListModal = ShieldListManagerModal.ALLOWLIST },
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Allowlist (${settings.adBlockAllowlist.size})", maxLines = 1)
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = { activeListModal = ShieldListManagerModal.NOTIFICATIONS },
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.NotificationsOff, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Notif Sites (${settings.notificationAllowedSites.size})", maxLines = 1)
              }
              OutlinedButton(
                onClick = { showResetConfirm = true },
                modifier = Modifier.weight(1f).testTag("joy_shield_reset_button"),
              ) {
                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset Shield", maxLines = 1)
              }
            }
          }
        }

        // 6. Security Activity History
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Security Activity History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              }
              if (activityEvents.isNotEmpty()) {
                TextButton(onClick = onClearActivityHistory) {
                  Text("Clear")
                }
              }
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (activityEvents.isEmpty()) {
              Text(
                text = "No blocked threats recorded yet. Private Tab URLs and identities are never logged.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              activityEvents.take(15).forEachIndexed { idx, event ->
                if (idx > 0) {
                  HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                  )
                }
                val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(event.timestampMs))
                Column(modifier = Modifier.fillMaxWidth()) {
                  Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(
                      text = "${event.category.label} · ${event.displayHost}",
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = timeStr,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    text = "${event.reason} (${event.detectionSource})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showSecurityReportDialog) {
    AlertDialog(
      onDismissRequest = { showSecurityReportDialog = false },
      title = { Text("Joy Shield Security Report") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Status: ${if (settings.joyShieldEnabled) "Active (${settings.joyShieldProtectionLevel.label})" else "Disabled"}")
          Text("Threat Database: v${cloudStatus.databaseVersion} (${cloudStatus.totalBlockedDomains} indexed domains)")
          Text("Signature Verification: ${cloudStatus.verificationLabel}")
          HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
          Text(
            text =
              "• Ads Blocked: ${counters.adsBlocked}\n" +
                "• Trackers Blocked: ${counters.trackersBlocked}\n" +
                "• Malicious Sites Prevented: ${counters.maliciousSitesPrevented}\n" +
                "• Pop-ups Prevented: ${counters.popupsBlocked}\n" +
                "• Redirects Prevented: ${counters.redirectsBlocked}\n" +
                "• Notifications Blocked: ${counters.notificationRequestsBlocked}\n" +
                "• Downloads Warned: ${counters.downloadsFlagged}",
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      },
      confirmButton = {
        Button(onClick = { showSecurityReportDialog = false }) { Text("Close") }
      },
    )
  }

  if (showResetConfirm) {
    AlertDialog(
      onDismissRequest = { showResetConfirm = false },
      title = { Text("Reset Joy Shield Settings?") },
      text = {
        Text("This restores Joy Shield to the Advanced (Default) protection profile. Custom allowlist/blocklist domains stay intact unless removed manually.")
      },
      confirmButton = {
        Button(
          onClick = {
            onResetProtectionSettings()
            showResetConfirm = false
          }
        ) { Text("Reset") }
      },
      dismissButton = {
        TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
      },
    )
  }

  activeListModal?.let { modal ->
    val title =
      when (modal) {
        ShieldListManagerModal.BLOCKLIST -> "Manage Custom Blocklist"
        ShieldListManagerModal.ALLOWLIST -> "Manage Trusted Allowlist"
        ShieldListManagerModal.NOTIFICATIONS -> "Allowed Notification Sites"
      }
    val domains =
      when (modal) {
        ShieldListManagerModal.BLOCKLIST -> settings.customBlocklist.sorted()
        ShieldListManagerModal.ALLOWLIST -> settings.adBlockAllowlist.sorted()
        ShieldListManagerModal.NOTIFICATIONS -> settings.notificationAllowedSites.sorted()
      }
    var newDomainInput by remember(modal) { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { activeListModal = null },
      title = { Text(title) },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
              value = newDomainInput,
              onValueChange = { newDomainInput = it },
              placeholder = { Text("example.com") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            IconButton(
              onClick = {
                val input = newDomainInput.trim()
                if (input.isNotEmpty()) {
                  when (modal) {
                    ShieldListManagerModal.BLOCKLIST -> onAddCustomBlock(input)
                    ShieldListManagerModal.ALLOWLIST -> onAddAllowlist(input)
                    ShieldListManagerModal.NOTIFICATIONS -> onAddNotificationSite(input)
                  }
                  newDomainInput = ""
                }
              }
            ) {
              Icon(Icons.Default.Add, contentDescription = "Add domain")
            }
          }
          if (domains.isEmpty()) {
            Text("No domains configured.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            domains.forEach { domain ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = domain,
                  style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                IconButton(
                  onClick = {
                    when (modal) {
                      ShieldListManagerModal.BLOCKLIST -> onRemoveCustomBlock(domain)
                      ShieldListManagerModal.ALLOWLIST -> onRemoveAllowlist(domain)
                      ShieldListManagerModal.NOTIFICATIONS -> onRemoveNotificationSite(domain)
                    }
                  }
                ) {
                  Icon(Icons.Default.Delete, contentDescription = "Remove domain")
                }
              }
            }
          }
        }
      },
      confirmButton = {
        Button(onClick = { activeListModal = null }) { Text("Done") }
      },
    )
  }
}

@Composable
private fun CounterTile(label: String, count: Long, modifier: Modifier = Modifier) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Text(
        text = count.toString(),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun ShieldSwitchRow(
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
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
