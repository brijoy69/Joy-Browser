package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.security.joy_shield.SecurityWarningSeverity
import com.example.security.joy_shield.SecurityWarningState
import com.example.ui.components.BentoCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SecurityWarningInterstitial(
  warning: SecurityWarningState,
  onGoBack: () -> Unit,
  onContinueAnyway: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showDetails by remember(warning.domain, warning.detectedAtMs) { mutableStateOf(false) }
  var showBypassConfirmDialog by remember { mutableStateOf(false) }
  val isCritical = warning.severity == SecurityWarningSeverity.CRITICAL || !warning.allowContinueAnyway
  val timeText =
    remember(warning.detectedAtMs) {
      SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()).format(Date(warning.detectedAtMs))
    }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .verticalScroll(rememberScrollState())
        .padding(20.dp)
        .testTag("security_warning_interstitial"),
  ) {
    Column(
      horizontalAlignment = Alignment.Start,
      modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(56.dp)
              .clip(CircleShape)
              .background(
                if (isCritical) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.tertiaryContainer,
              ),
        ) {
          Icon(
            imageVector = if (isCritical) Icons.Default.GppBad else Icons.Default.Warning,
            contentDescription = "Security Warning",
            tint =
              if (isCritical) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.size(30.dp),
          )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text =
              if (isCritical) "Dangerous Website Blocked"
              else "Joy Shield Security Warning",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = warning.threatCategory.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color =
              if (isCritical) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.primary,
          )
        }
      }

      BentoCard(
        containerColor =
          if (isCritical) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
          else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
      ) {
        Text(
          text = "BLOCKED DESTINATION",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = warning.domain.ifBlank { warning.blockedUrl },
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = warning.reason,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
              Icon(
                Icons.Default.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = warning.detectionSource,
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
          Text(
            text = timeText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (isCritical) {
        Text(
          text =
            "This page was blocked due to critical security risk (${warning.threatCategory.label}). " +
              "Direct bypass is disabled to protect your credentials, session, and device.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Button(
          onClick = onGoBack,
          modifier = Modifier.weight(1f).testTag("security_warning_go_back"),
        ) {
          Icon(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Go Back")
        }
        OutlinedButton(
          onClick = { showDetails = !showDetails },
          modifier = Modifier.weight(1f).testTag("security_warning_details"),
        ) {
          Text(if (showDetails) "Hide Details" else "View Details")
          Spacer(modifier = Modifier.width(4.dp))
          Icon(
            imageVector = if (showDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      AnimatedVisibility(visible = showDetails) {
        BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
          Text(
            text = "INSPECTION DETAILS",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text =
              "Domain: ${warning.domain}\n" +
                "Category: ${warning.threatCategory.label}\n" +
                "Severity: ${warning.severity.name}\n" +
                "Source: ${warning.detectionSource}\n" +
                "Inspected: $timeText\n" +
                "Safe Bypass Eligible: ${if (warning.allowContinueAnyway) "Yes (with confirmation)" else "Blocked (Critical)"}",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (warning.allowContinueAnyway) {
        TextButton(
          onClick = { showBypassConfirmDialog = true },
          colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.align(Alignment.End).testTag("security_warning_continue_anyway"),
        ) {
          Text("Continue Anyway (Unsafe)")
        }
      }
    }
  }

  if (showBypassConfirmDialog && warning.allowContinueAnyway) {
    AlertDialog(
      onDismissRequest = { showBypassConfirmDialog = false },
      title = { Text("Proceed to Flagged Site?") },
      text = {
        Text(
          "\"${warning.domain}\" was flagged for ${warning.threatCategory.label}. " +
            "Joy Browser cannot guarantee your safety here. Only continue if you trust this destination.",
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showBypassConfirmDialog = false
            onContinueAnyway()
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text("I Understand, Continue")
        }
      },
      dismissButton = {
        TextButton(onClick = { showBypassConfirmDialog = false }) {
          Text("Stay Safe")
        }
      },
    )
  }
}
