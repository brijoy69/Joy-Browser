package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.firebase.DiagnosticCheckStatus
import com.example.firebase.FirebaseDiagnosticsReport
import com.example.ui.components.BentoCard
import com.example.ui.theme.JoySpacing
import com.example.ui.theme.LocalJoyExtraColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirebaseDiagnosticsScreen(
  report: FirebaseDiagnosticsReport?,
  isRunningDiagnostics: Boolean,
  onRunDiagnostics: () -> Unit,
  onCopyRedactedReport: () -> Unit,
  onShareRedactedReport: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val extra = LocalJoyExtraColors.current

  LaunchedEffect(Unit) {
    if (report == null) {
      onRunDiagnostics()
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Firebase Diagnostics", style = MaterialTheme.typography.titleLarge)
            Text(
              report?.overallStatusLabel ?: "Checking backend integrations…",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("firebase_diag_back")) {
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
        item {
          BentoCard(containerColor = extra.bentoCardHighlight) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.CloudQueue, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(8.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Firebase & Joy Shield Inspector",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "Live status checks with sensitive keys & tokens automatically redacted",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              Button(
                onClick = onRunDiagnostics,
                enabled = !isRunningDiagnostics,
                modifier = Modifier.weight(1f).testTag("run_firebase_diagnostics_button"),
              ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isRunningDiagnostics) "Testing…" else "Run Live Test")
              }
              OutlinedButton(
                onClick = onCopyRedactedReport,
                enabled = report != null,
                modifier = Modifier.testTag("copy_firebase_diagnostics_button"),
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Copy")
              }
              OutlinedButton(
                onClick = onShareRedactedReport,
                enabled = report != null,
                modifier = Modifier.testTag("share_firebase_diagnostics_button"),
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Share")
              }
            }
          }
        }

        if (report != null) {
          items(report.checks) { check ->
            BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                val (icon, tint) =
                  when (check.status) {
                    DiagnosticCheckStatus.PASS -> Icons.Default.CheckCircle to MaterialTheme.colorScheme.primary
                    DiagnosticCheckStatus.WARN -> Icons.Default.WarningAmber to MaterialTheme.colorScheme.tertiary
                    DiagnosticCheckStatus.OFFLINE_STANDBY -> Icons.Default.CloudQueue to MaterialTheme.colorScheme.onSurfaceVariant
                    DiagnosticCheckStatus.FAIL -> Icons.Default.ErrorOutline to MaterialTheme.colorScheme.error
                  }
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(check.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                  Text(
                    check.detail,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = check.status.name,
                  style = MaterialTheme.typography.labelSmall,
                  color = tint,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }
    }
  }
}
