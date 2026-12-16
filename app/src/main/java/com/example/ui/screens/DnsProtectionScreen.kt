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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.BrowserSettings
import com.example.dns.DnsProviderPreset
import com.example.dns.DnsProviders
import com.example.dns.DnsProxyStatus
import com.example.dns.DnsTestResult
import com.example.ui.components.BentoCard
import com.example.ui.theme.LocalJoyExtraColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DnsProtectionScreen(
  settings: BrowserSettings,
  dnsStatus: DnsProxyStatus,
  blockedCount: Int,
  dnsTestResult: DnsTestResult?,
  isTestingDns: Boolean,
  onToggleDns: (Boolean) -> Unit,
  onSelectProvider: (DnsProviderPreset, String?) -> Unit,
  onResetDns: () -> Unit,
  onRunDnsTest: () -> Unit,
  onToggleAdBlock: (Boolean) -> Unit,
  onToggleAggressiveAdBlock: (Boolean) -> Unit,
  onToggleStrictMaxShield: (Boolean) -> Unit,
  onToggleBlockPopups: (Boolean) -> Unit,
  onToggleAiAutoScan: (Boolean) -> Unit,
  onAddAllowlist: (String) -> Unit,
  onRemoveAllowlist: (String) -> Unit,
  onAddCustomBlock: (String) -> Unit,
  onRemoveCustomBlock: (String) -> Unit,
  onRemoveAiDomain: (String) -> Unit,
  onClearAiRules: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val extra = LocalJoyExtraColors.current

  var customUrlInput by remember(settings.customDohUrl) { mutableStateOf(settings.customDohUrl) }
  var showAllowlistDialog by remember { mutableStateOf(false) }
  var showCustomBlockDialog by remember { mutableStateOf(false) }
  var showAiRulesDialog by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("DNS Protection & Ad Block") },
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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
      ) {
        // Status & Master Toggle
        item {
          BentoCard(containerColor = extra.bentoCardHighlight) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
              Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint =
                  if (dnsStatus.isDohEnabled) extra.shieldActive
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(30.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "DNS-over-HTTPS (DoH)",
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = dnsStatus.detailMessage,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.dnsEnabled,
                onCheckedChange = onToggleDns,
                modifier = Modifier.testTag("dns_master_switch"),
              )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
              Button(
                onClick = onRunDnsTest,
                enabled = !isTestingDns,
                modifier = Modifier.weight(1f).testTag("dns_test_button"),
              ) {
                if (isTestingDns) {
                  CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                  Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isTestingDns) "Testing..." else "Test DNS")
              }
              OutlinedButton(onClick = onResetDns) {
                Text("Reset")
              }
            }

            dnsTestResult?.let { res ->
              Spacer(modifier = Modifier.height(10.dp))
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(12.dp),
                ) {
                  Icon(
                    imageVector = if (res.success) Icons.Default.CheckCircle else Icons.Default.Error,
                    contentDescription = null,
                    tint = if (res.success) extra.shieldActive else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Column {
                    Text(
                      text =
                        if (res.success) "${res.providerName} verified · ${res.latencyMs} ms"
                        else "DNS Test Failed",
                      style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                      text =
                        if (res.success) "${res.testDomain} → ${res.resolvedIps.joinToString()}"
                        else res.errorMessage ?: "Unknown error",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }

        // DNS Provider Presets
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Text(
              text = "Select DNS Provider",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            DnsProviders.presets.forEachIndexed { idx, preset ->
              val selected = settings.dnsProviderId == preset.id
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable {
                      if (preset.id == "custom") {
                        onSelectProvider(preset, customUrlInput)
                      } else {
                        onSelectProvider(preset, settings.customDohUrl)
                      }
                    }
                    .padding(vertical = 10.dp)
                    .testTag("dns_provider_${preset.id}"),
              ) {
                Icon(
                  imageVector =
                    if (selected) Icons.Default.RadioButtonChecked
                    else Icons.Default.RadioButtonUnchecked,
                  contentDescription = null,
                  tint =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = preset.name,
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text = "${preset.primaryIp} / ${preset.secondaryIp} · ${preset.description}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              if (idx < DnsProviders.presets.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
              }
            }

            if (settings.dnsProviderId == "custom") {
              Spacer(modifier = Modifier.height(10.dp))
              OutlinedTextField(
                value = customUrlInput,
                onValueChange = { customUrlInput = it },
                label = { Text("Custom DoH Endpoint (https://...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              Spacer(modifier = Modifier.height(8.dp))
              Button(
                onClick = { onSelectProvider(DnsProviders.Custom, customUrlInput) },
                modifier = Modifier.align(Alignment.End),
              ) {
                Text("Apply Custom Endpoint")
              }
            }
          }
        }

        // Ad & Tracker Blocking
        item {
          BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
              Icon(
                imageVector = Icons.Default.Block,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text("Ad & Tracker Blocking", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "$blockedCount requests blocked this session",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.adBlockEnabled,
                onCheckedChange = onToggleAdBlock,
                modifier = Modifier.testTag("adblock_switch"),
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Brave-Style Aggressive Shield", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                  "Hide stubborn banners, floating ads & skip video ads",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.aggressiveAdBlockEnabled,
                enabled = settings.adBlockEnabled,
                onCheckedChange = onToggleAggressiveAdBlock,
                modifier = Modifier.testTag("aggressive_adblock_switch"),
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Strict Max Blocker", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                  "Click-trap interceptor, notification spam block & regional ad filters",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.strictMaxShieldEnabled,
                enabled = settings.adBlockEnabled,
                onCheckedChange = onToggleStrictMaxShield,
                modifier = Modifier.testTag("strict_max_switch"),
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Block Popups & Ad Redirects", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                  "Stop forced new tabs, popunders & external store hijacks",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.blockPopupsEnabled,
                enabled = settings.adBlockEnabled,
                onCheckedChange = onToggleBlockPopups,
                modifier = Modifier.testTag("popup_block_switch"),
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Auto AI Shield Scan", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                  "Automatically scan loaded pages with Gemini AI to block new ad selectors",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.aiShieldAutoScanEnabled,
                enabled = settings.adBlockEnabled,
                onCheckedChange = onToggleAiAutoScan,
                modifier = Modifier.testTag("dns_ai_autoscan_switch"),
              )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = { showAllowlistDialog = true },
                modifier = Modifier.weight(1f),
              ) {
                Text("Allowlist (${settings.adBlockAllowlist.size})")
              }
              OutlinedButton(
                onClick = { showCustomBlockDialog = true },
                modifier = Modifier.weight(1f),
              ) {
                Text("Blocklist (${settings.customBlocklist.size})")
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
              onClick = { showAiRulesDialog = true },
              modifier = Modifier.fillMaxWidth().testTag("ai_rules_button"),
            ) {
              Text(
                "AI-Learned Rules (${settings.aiBlockedDomains.size} domains · ${settings.aiCosmeticSelectors.size} CSS)"
              )
            }
          }
        }

        // VPN-Ready Architecture Notice
        item {
          BentoCard(containerColor = extra.bentoCardAlt) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.VpnLock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "DNS Protection vs VPN",
                style = MaterialTheme.typography.titleMedium,
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text =
                "Joy Browser encrypts DNS lookups via DNS-over-HTTPS inside the browser engine. " +
                  "It does not route non-browser device traffic or mask your IP address like a full WireGuard VPN tunnel.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }

  if (showAllowlistDialog) {
    DomainSetEditorDialog(
      title = "Allowlist Exceptions",
      subtitle = "Ads & trackers will not be blocked on these domains.",
      domains = settings.adBlockAllowlist,
      onAdd = onAddAllowlist,
      onRemove = onRemoveAllowlist,
      onDismiss = { showAllowlistDialog = false },
    )
  }

  if (showCustomBlockDialog) {
    DomainSetEditorDialog(
      title = "Custom Blocklist",
      subtitle = "Add domains to block inside Joy Browser.",
      domains = settings.customBlocklist,
      onAdd = onAddCustomBlock,
      onRemove = onRemoveCustomBlock,
      onDismiss = { showCustomBlockDialog = false },
    )
  }

  if (showAiRulesDialog) {
    AlertDialog(
      onDismissRequest = { showAiRulesDialog = false },
      title = { Text("AI-Learned Ad Rules") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            "Domains (${settings.aiBlockedDomains.size}) and CSS selectors (${settings.aiCosmeticSelectors.size}) learned by AI Shield.",
            style = MaterialTheme.typography.bodyMedium,
          )
          if (settings.aiBlockedDomains.isEmpty() && settings.aiCosmeticSelectors.isEmpty()) {
            Text(
              "No AI rules learned yet. Open any webpage and tap 'AI Scan & Auto-Block Ads' inside Joy Shield.",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(max = 260.dp)
                  .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              settings.aiBlockedDomains.sorted().forEach { dom ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                  Text(dom, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                  IconButton(onClick = { onRemoveAiDomain(dom) }) {
                    Icon(Icons.Default.Close, contentDescription = "Remove AI domain", modifier = Modifier.size(18.dp))
                  }
                }
              }
              settings.aiCosmeticSelectors.sorted().take(30).forEach { sel ->
                Text(
                  text = "CSS: $sel",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      },
      dismissButton = {
        if (settings.aiBlockedDomains.isNotEmpty() || settings.aiCosmeticSelectors.isNotEmpty()) {
          TextButton(
            onClick = {
              onClearAiRules()
              showAiRulesDialog = false
            },
          ) { Text("Clear All", color = MaterialTheme.colorScheme.error) }
        }
      },
      confirmButton = {
        TextButton(onClick = { showAiRulesDialog = false }) { Text("Done") }
      },
    )
  }
}

@Composable
private fun DomainSetEditorDialog(
  title: String,
  subtitle: String,
  domains: Set<String>,
  onAdd: (String) -> Unit,
  onRemove: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var input by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = { Text("example.com") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = {
              if (input.isNotBlank()) {
                onAdd(input)
                input = ""
              }
            }
          ) {
            Icon(Icons.Default.Add, contentDescription = "Add domain")
          }
        }
        if (domains.isEmpty()) {
          Text(
            "No custom domains added.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(max = 240.dp)
                .verticalScroll(rememberScrollState()),
          ) {
            domains.sorted().forEach { dom ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(dom, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { onRemove(dom) }) {
                  Icon(Icons.Default.Close, contentDescription = "Remove domain", modifier = Modifier.size(18.dp))
                }
              }
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
  )
}
