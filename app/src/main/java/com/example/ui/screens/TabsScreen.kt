package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.browser.BrowserTab
import com.example.ui.theme.PrivatePalette

@Composable
fun TabsScreen(
  tabs: List<BrowserTab>,
  activeTabId: String?,
  recentlyClosedTab: BrowserTab?,
  onSelectTab: (String) -> Unit,
  onCloseTab: (String) -> Unit,
  onCloseOtherTabs: (String) -> Unit,
  onNewStandardTab: () -> Unit,
  onNewPrivateTab: () -> Unit,
  onReopenClosedTab: () -> Unit,
  onCloseAllStandardTabs: () -> Unit,
  onRequestCloseAllPrivateTabs: () -> Unit,
) {
  var showPrivateSection by remember(tabs.any { it.isPrivate && it.id == activeTabId }) {
    mutableStateOf(tabs.firstOrNull { it.id == activeTabId }?.isPrivate == true)
  }

  val standardTabs = remember(tabs) { tabs.filter { !it.isPrivate } }
  val privateTabs = remember(tabs) { tabs.filter { it.isPrivate } }
  val visibleTabs = if (showPrivateSection) privateTabs else standardTabs

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          if (showPrivateSection) PrivatePalette.Background
          else MaterialTheme.colorScheme.background
        ),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 640.dp).padding(horizontal = 16.dp)) {
      Spacer(modifier = Modifier.height(14.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Tab Manager",
          style = MaterialTheme.typography.headlineMedium,
          color =
            if (showPrivateSection) PrivatePalette.OnBackground
            else MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.weight(1f),
        )
        if (!showPrivateSection && recentlyClosedTab != null) {
          TextButton(onClick = onReopenClosedTab) {
            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Reopen")
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Standard vs Private switcher chips
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        FilterChip(
          selected = !showPrivateSection,
          onClick = { showPrivateSection = false },
          label = { Text("Standard (${standardTabs.size})") },
          leadingIcon = {
            Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          modifier = Modifier.testTag("tabs_filter_standard"),
        )
        FilterChip(
          selected = showPrivateSection,
          onClick = { showPrivateSection = true },
          label = { Text("Private (${privateTabs.size})") },
          leadingIcon = {
            Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          modifier = Modifier.testTag("tabs_filter_private"),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Action bar
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
          onClick = {
            if (showPrivateSection) onNewPrivateTab() else onNewStandardTab()
          },
          colors =
            if (showPrivateSection) {
              ButtonDefaults.buttonColors(
                containerColor = PrivatePalette.Primary,
                contentColor = PrivatePalette.OnPrimary,
              )
            } else {
              ButtonDefaults.buttonColors()
            },
          modifier = Modifier.weight(1f).testTag("tabs_new_tab_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (showPrivateSection) "New Private Tab" else "New Tab")
        }

        if (showPrivateSection && privateTabs.isNotEmpty()) {
          OutlinedButton(
            onClick = onRequestCloseAllPrivateTabs,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
            modifier = Modifier.testTag("tabs_close_all_private_button"),
          ) {
            Icon(
              Icons.Default.DeleteSweep,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Close All", color = MaterialTheme.colorScheme.error)
          }
        } else if (!showPrivateSection && standardTabs.size > 1) {
          OutlinedButton(onClick = onCloseAllStandardTabs) {
            Text("Close All")
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      if (visibleTabs.isEmpty()) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
              imageVector = if (showPrivateSection) Icons.Default.VisibilityOff else Icons.Default.Language,
              contentDescription = null,
              tint =
                if (showPrivateSection) PrivatePalette.Primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(48.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = if (showPrivateSection) "No Private Tabs Open" else "No Open Tabs",
              style = MaterialTheme.typography.titleMedium,
              color =
                if (showPrivateSection) PrivatePalette.OnBackground
                else MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text =
                if (showPrivateSection) "Tap 'New Private Tab' to browse with isolated ephemeral storage."
                else "Tap 'New Tab' to begin browsing.",
              style = MaterialTheme.typography.bodyMedium,
              color =
                if (showPrivateSection) PrivatePalette.OnSurfaceVariant
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(bottom = 18.dp),
          modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
          items(visibleTabs, key = { it.id }) { tab ->
            val isActive = tab.id == activeTabId
            Surface(
              shape = MaterialTheme.shapes.large,
              color =
                when {
                  tab.isPrivate -> PrivatePalette.Surface
                  isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                  else -> MaterialTheme.colorScheme.surface
                },
              border =
                BorderStroke(
                  width = if (isActive) 2.dp else 1.dp,
                  color =
                    when {
                      isActive && tab.isPrivate -> PrivatePalette.Primary
                      isActive -> MaterialTheme.colorScheme.primary
                      tab.isPrivate -> PrivatePalette.Outline
                      else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                    },
                ),
              modifier = Modifier.fillMaxWidth().animateItem().clickable { onSelectTab(tab.id) },
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(38.dp)
                      .clip(CircleShape)
                      .background(
                        if (tab.isPrivate) PrivatePalette.PrimaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                      ),
                ) {
                  Icon(
                    imageVector =
                      when {
                        tab.isPrivate -> Icons.Default.VisibilityOff
                        tab.isSecureHttps -> Icons.Default.Lock
                        else -> Icons.Default.Language
                      },
                    contentDescription = null,
                    tint =
                      if (tab.isPrivate) PrivatePalette.Primary
                      else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = tab.title.ifBlank { "New Tab" },
                    style = MaterialTheme.typography.titleMedium,
                    color =
                      if (tab.isPrivate) PrivatePalette.OnBackground
                      else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      when {
                        tab.isHomePage -> "Joy Browser Home"
                        tab.isHibernated -> "${tab.url} · Sleeping"
                        else -> tab.url
                      },
                    style = MaterialTheme.typography.bodyMedium,
                    color =
                      if (tab.isPrivate) PrivatePalette.OnSurfaceVariant
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (tabs.size > 1 && isActive) {
                    Text(
                      text = "Active · Tap to close others",
                      style = MaterialTheme.typography.labelSmall,
                      color =
                        if (tab.isPrivate) PrivatePalette.Primary
                        else MaterialTheme.colorScheme.primary,
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clickable { onCloseOtherTabs(tab.id) }
                          .padding(vertical = 6.dp),
                    )
                  }
                }
                IconButton(onClick = { onCloseTab(tab.id) }) {
                  Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close tab",
                    tint =
                      if (tab.isPrivate) PrivatePalette.OnSurfaceVariant
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
