package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.browser.BrowserTab
import com.example.ui.theme.JoyRadius
import com.example.ui.theme.JoySpacing
import com.example.ui.theme.PrivatePalette

@Composable
fun TabsScreen(
  tabs: List<BrowserTab>,
  activeTabId: String?,
  recentlyClosedTab: BrowserTab?,
  recentlyClosedTabs: List<com.example.browser.ClosedTabRecord> = emptyList(),
  isPrivateLocked: Boolean = false,
  onSelectTab: (String) -> Unit,
  onCloseTab: (String) -> Unit,
  onCloseOtherTabs: (String) -> Unit,
  onNewStandardTab: () -> Unit,
  onNewPrivateTab: () -> Unit,
  onReopenClosedTab: () -> Unit,
  onRestoreClosedRecord: (com.example.browser.ClosedTabRecord) -> Unit = {},
  onCloseAllStandardTabs: () -> Unit,
  onRequestCloseAllPrivateTabs: () -> Unit,
  onDuplicateTab: (String) -> Unit = {},
  onUpdateTabGroup: (String, String) -> Unit = { _, _ -> },
  onRequestUnlockPrivate: () -> Unit = {},
) {
  val context = LocalContext.current
  var showPrivateSection by remember(tabs.any { it.isPrivate && it.id == activeTabId }) {
    mutableStateOf(tabs.firstOrNull { it.id == activeTabId }?.isPrivate == true)
  }
  var useGridView by remember { mutableStateOf(true) }
  var selectedGroupTag by remember { mutableStateOf("All") }
  var showRecentlyClosedDialog by remember { mutableStateOf(false) }
  var tabToEditGroup by remember { mutableStateOf<BrowserTab?>(null) }

  val standardTabs = remember(tabs) { tabs.filter { !it.isPrivate } }
  val privateTabs = remember(tabs) { tabs.filter { it.isPrivate } }

  val groupTags = remember(tabs) {
    listOf("All") + tabs.map { it.groupTag }.distinct().sorted()
  }

  val baseVisibleTabs = if (showPrivateSection) privateTabs else standardTabs
  val visibleTabs = remember(baseVisibleTabs, selectedGroupTag) {
    if (selectedGroupTag == "All") baseVisibleTabs
    else baseVisibleTabs.filter { it.groupTag.equals(selectedGroupTag, ignoreCase = true) }
  }

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .background(
          if (showPrivateSection) PrivatePalette.Background
          else MaterialTheme.colorScheme.background
        ),
    contentAlignment = Alignment.TopCenter,
  ) {
    val isWide = maxWidth >= 600.dp
    val maxContainerWidth = if (isWide) 920.dp else 640.dp
    val gridColumns =
      when {
        isWide && useGridView -> 3
        useGridView -> 2
        else -> 1
      }

    Column(modifier = Modifier.fillMaxSize().widthIn(max = maxContainerWidth).padding(horizontal = JoySpacing.LG)) {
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
        if (!showPrivateSection && recentlyClosedTabs.isNotEmpty()) {
          TextButton(onClick = { showRecentlyClosedDialog = true }) {
            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Closed (${recentlyClosedTabs.size})")
          }
        } else if (!showPrivateSection && recentlyClosedTab != null) {
          TextButton(onClick = onReopenClosedTab) {
            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Reopen")
          }
        }
        IconButton(
          onClick = { useGridView = !useGridView },
          modifier = Modifier.testTag("tabs_toggle_layout"),
        ) {
          Icon(
            imageVector = if (useGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
            contentDescription = if (useGridView) "List view" else "Grid view",
            tint =
              if (showPrivateSection) PrivatePalette.OnBackground
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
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
          onClick = {
            if (isPrivateLocked) {
              onRequestUnlockPrivate()
            }
            showPrivateSection = true
          },
          label = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text("Private (${privateTabs.size})")
              if (isPrivateLocked) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Default.Lock, contentDescription = "Locked", modifier = Modifier.size(14.dp))
              }
            }
          },
          leadingIcon = {
            Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          modifier = Modifier.testTag("tabs_filter_private"),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Tab Groups bar
      if (!showPrivateSection && groupTags.size > 1) {
        androidx.compose.foundation.lazy.LazyRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          items(groupTags.size) { idx ->
            val tag = groupTags[idx]
            FilterChip(
              selected = selectedGroupTag.equals(tag, ignoreCase = true),
              onClick = { selectedGroupTag = tag },
              label = { Text(tag) },
            )
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
      }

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

      if (showPrivateSection && isPrivateLocked) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = PrivatePalette.Primary.copy(alpha = 0.2f),
              modifier = Modifier.size(72.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Default.Lock,
                  contentDescription = null,
                  tint = PrivatePalette.Primary,
                  modifier = Modifier.size(36.dp),
                )
              }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
              text = "Tab Privat Terkunci",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = PrivatePalette.OnBackground,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "Masukkan PIN untuk membuka sesi browsing privat.",
              style = MaterialTheme.typography.bodyMedium,
              color = PrivatePalette.OnSurfaceVariant,
              textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
              onClick = onRequestUnlockPrivate,
              colors = ButtonDefaults.buttonColors(
                containerColor = PrivatePalette.Primary,
                contentColor = PrivatePalette.OnPrimary,
              ),
              modifier = Modifier.testTag("unlock_private_tabs_button"),
            ) {
              Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Buka Kunci PIN")
            }
          }
        }
      } else if (visibleTabs.isEmpty()) {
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
        LazyVerticalGrid(
          columns = GridCells.Fixed(gridColumns),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(bottom = 18.dp),
          modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
          items(visibleTabs, key = { it.id }) { tab ->
            val isActive = tab.id == activeTabId
            Surface(
              shape = RoundedCornerShape(JoyRadius.Card),
              color =
                when {
                  tab.isPrivate -> PrivatePalette.Surface
                  isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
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
              if (gridColumns > 1) {
                // Compact Grid Tab Card
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier =
                        Modifier.size(30.dp)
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
                        modifier = Modifier.size(16.dp),
                      )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    if (isActive || tab.isHibernated) {
                      Surface(
                        shape = RoundedCornerShape(8.dp),
                        color =
                          if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                          else MaterialTheme.colorScheme.surfaceVariant,
                      ) {
                        Text(
                          text = if (isActive) "Active" else "Sleeping",
                          style = MaterialTheme.typography.labelSmall,
                          color =
                            if (isActive) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                      }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = { onCloseTab(tab.id) }) {
                      Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close tab",
                        tint =
                          if (tab.isPrivate) PrivatePalette.OnSurfaceVariant
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = tab.title.ifBlank { "New Tab" },
                    style = MaterialTheme.typography.titleMedium,
                    color =
                      if (tab.isPrivate) PrivatePalette.OnBackground
                      else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = if (tab.isHomePage) "Joy Browser Home" else tab.url,
                    style = MaterialTheme.typography.bodySmall,
                    color =
                      if (tab.isPrivate) PrivatePalette.OnSurfaceVariant
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    IconButton(onClick = { onDuplicateTab(tab.id) }) {
                      Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Duplicate tab",
                        tint =
                          if (tab.isPrivate) PrivatePalette.OnSurfaceVariant
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                    if (!tab.isHomePage) {
                      IconButton(
                        onClick = {
                          val send =
                            Intent(Intent.ACTION_SEND).apply {
                              type = "text/plain"
                              putExtra(Intent.EXTRA_SUBJECT, tab.title)
                              putExtra(Intent.EXTRA_TEXT, tab.url)
                            }
                          context.startActivity(Intent.createChooser(send, "Share Tab"))
                        },
                      ) {
                        Icon(
                          imageVector = Icons.Default.Share,
                          contentDescription = "Share tab",
                          tint =
                            if (tab.isPrivate) PrivatePalette.OnSurfaceVariant
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.size(16.dp),
                        )
                      }
                    }
                  }
                }
              } else {
                // Detailed List Tab Row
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
                  IconButton(onClick = { onDuplicateTab(tab.id) }) {
                    Icon(
                      imageVector = Icons.Default.ContentCopy,
                      contentDescription = "Duplicate tab",
                      tint =
                        if (tab.isPrivate) PrivatePalette.OnSurfaceVariant
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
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

  // Recently Closed Tabs Dialog
  if (showRecentlyClosedDialog) {
    AlertDialog(
      onDismissRequest = { showRecentlyClosedDialog = false },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Tab yang Baru Ditutup")
        }
      },
      text = {
        if (recentlyClosedTabs.isEmpty()) {
          Text("Tidak ada riwayat tab yang baru saja ditutup.")
        } else {
          Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            recentlyClosedTabs.forEach { record ->
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth().clickable {
                  onRestoreClosedRecord(record)
                  showRecentlyClosedDialog = false
                },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    if (record.isPrivate) Icons.Default.VisibilityOff else Icons.Default.Language,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = record.title.ifBlank { "Untitled" },
                      style = MaterialTheme.typography.titleSmall,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = record.url,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  IconButton(onClick = {
                    onRestoreClosedRecord(record)
                    showRecentlyClosedDialog = false
                  }) {
                    Icon(Icons.Default.Restore, contentDescription = "Buka Kembali", modifier = Modifier.size(18.dp))
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showRecentlyClosedDialog = false }) {
          Text("Tutup")
        }
      },
    )
  }

  // Edit Tab Group Dialog
  if (tabToEditGroup != null) {
    var groupInput by remember { mutableStateOf(tabToEditGroup!!.groupTag) }
    val presetGroups = listOf("General", "Work", "Reading", "Social", "Shopping", "Entertainment")
    AlertDialog(
      onDismissRequest = { tabToEditGroup = null },
      title = { Text("Kelompokkan Tab") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Pilih atau ketik nama grup untuk tab ini:")
          androidx.compose.foundation.lazy.LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            items(presetGroups.size) { idx ->
              val g = presetGroups[idx]
              FilterChip(
                selected = groupInput.equals(g, ignoreCase = true),
                onClick = { groupInput = g },
                label = { Text(g, fontSize = 11.sp) },
              )
            }
          }
          androidx.compose.material3.OutlinedTextField(
            value = groupInput,
            onValueChange = { groupInput = it },
            label = { Text("Nama Grup") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val trimmed = groupInput.trim().ifBlank { "General" }
            onUpdateTabGroup(tabToEditGroup!!.id, trimmed)
            tabToEditGroup = null
          },
        ) {
          Text("Simpan")
        }
      },
      dismissButton = {
        TextButton(onClick = { tabToEditGroup = null }) {
          Text("Batal")
        }
      },
    )
  }
}
