package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DownloadEntity
import com.example.data.model.DownloadStatus
import com.example.data.model.HistoryEntity
import com.example.data.repository.BrowserSettings
import com.example.ui.HistoryClearRange
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
  history: List<HistoryEntity>,
  onOpenUrl: (String) -> Unit,
  onDeleteEntry: (Long) -> Unit,
  onDeleteEntries: (List<Long>) -> Unit,
  onClearRange: (HistoryClearRange) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  var searchQuery by remember { mutableStateOf("") }
  var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
  var showClearDialog by remember { mutableStateOf(false) }

  val filtered =
    remember(history, searchQuery) {
      val q = searchQuery.trim()
      if (q.isEmpty()) history
      else history.filter {
        it.title.contains(q, ignoreCase = true) ||
          it.domain.contains(q, ignoreCase = true) ||
          it.url.contains(q, ignoreCase = true)
      }
    }

  val formatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
  val fullFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
  val groupedHistory =
    remember(filtered) {
      val cal = java.util.Calendar.getInstance()
      cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
      cal.set(java.util.Calendar.MINUTE, 0)
      cal.set(java.util.Calendar.SECOND, 0)
      cal.set(java.util.Calendar.MILLISECOND, 0)
      val todayStart = cal.timeInMillis
      val yesterdayStart = todayStart - 86_400_000L

      val today = filtered.filter { it.visitedAt >= todayStart }
      val yesterday = filtered.filter { it.visitedAt in yesterdayStart until todayStart }
      val earlier = filtered.filter { it.visitedAt < yesterdayStart }
      listOf(
        "Today" to today,
        "Yesterday" to yesterday,
        "Earlier" to earlier,
      ).filter { it.second.isNotEmpty() }
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            if (selectedIds.isEmpty()) "History"
            else "${selectedIds.size} selected"
          )
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (selectedIds.isNotEmpty()) {
            IconButton(
              onClick = {
                onDeleteEntries(selectedIds.toList())
                selectedIds = emptySet()
              }
            ) {
              Icon(Icons.Default.Delete, contentDescription = "Delete selected")
            }
          } else if (history.isNotEmpty()) {
            IconButton(onClick = { showClearDialog = true }) {
              Icon(Icons.Default.DeleteSweep, contentDescription = "Clear history")
            }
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
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 640.dp).padding(horizontal = 16.dp)) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search by title or domain") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          singleLine = true,
          shape = MaterialTheme.shapes.large,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (filtered.isEmpty()) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().weight(1f)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(
                Icons.Default.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text("No browsing history", style = MaterialTheme.typography.titleMedium)
              Text(
                "Private Tab activity is never saved here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        } else {
          LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.fillMaxWidth().weight(1f),
          ) {
            groupedHistory.forEach { (sectionLabel, sectionEntries) ->
              item(key = "header_$sectionLabel") {
                Text(
                  text = sectionLabel.uppercase(),
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp),
                )
              }
              items(sectionEntries, key = { it.id }) { entry ->
                val isSelected = entry.id in selectedIds
                val timeText =
                  if (sectionLabel == "Earlier") fullFormatter.format(Date(entry.visitedAt))
                  else formatter.format(Date(entry.visitedAt))
                Surface(
                  shape = MaterialTheme.shapes.medium,
                  color =
                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                  modifier =
                    Modifier.fillMaxWidth().clickable {
                      if (selectedIds.isNotEmpty()) {
                        selectedIds =
                          if (isSelected) selectedIds - entry.id else selectedIds + entry.id
                      } else {
                        onOpenUrl(entry.url)
                      }
                    },
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(start = 6.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                  ) {
                    IconButton(
                      onClick = {
                        selectedIds =
                          if (isSelected) selectedIds - entry.id else selectedIds + entry.id
                      }
                    ) {
                      Icon(
                        imageVector =
                          if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                        contentDescription = "Select entry",
                        tint =
                          if (isSelected) MaterialTheme.colorScheme.primary
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${entry.domain} · $timeText",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    IconButton(onClick = { onDeleteEntry(entry.id) }) {
                      Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete history entry",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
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
  }

  if (showClearDialog) {
    AlertDialog(
      onDismissRequest = { showClearDialog = false },
      title = { Text("Clear Browsing History") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          HistoryClearRange.entries.forEach { range ->
            TextButton(
              onClick = {
                onClearRange(range)
                showClearDialog = false
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(range.label, modifier = Modifier.fillMaxWidth())
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = { TextButton(onClick = { showClearDialog = false }) { Text("Cancel") } },
    )
  }
}

private enum class DownloadTabFilter(val label: String) {
  ALL("All"),
  ACTIVE("Active"),
  QUEUE("Queue"),
  COMPLETED("Completed"),
  FAILED("Failed"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
  downloads: List<DownloadEntity>,
  settings: BrowserSettings = BrowserSettings(),
  onOpenDownload: (DownloadEntity) -> Unit = {},
  onShareDownload: (DownloadEntity) -> Unit = {},
  onCancelDownload: (DownloadEntity) -> Unit = {},
  onRetryDownload: (DownloadEntity) -> Unit = {},
  onDeleteDownload: (DownloadEntity) -> Unit = {},
  onPauseDownload: (Long) -> Unit = {},
  onResumeDownload: (Long) -> Unit = {},
  onClearCompleted: () -> Unit = {},
  onUpdateDownloadSettings: (String?, Int?, Boolean?) -> Unit = { _, _, _ -> },
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  var activeFilter by remember { mutableStateOf(DownloadTabFilter.ALL) }
  var showSettingsSheet by remember { mutableStateOf(false) }

  // Compute Bento Statistics
  val runningList = remember(downloads) { downloads.filter { it.status == DownloadStatus.RUNNING.name } }
  val queuedList = remember(downloads) { downloads.filter { it.status == DownloadStatus.QUEUED.name } }
  val completedList = remember(downloads) { downloads.filter { it.status == DownloadStatus.COMPLETED.name } }
  val failedList = remember(downloads) {
    downloads.filter { it.status == DownloadStatus.FAILED.name || it.status == DownloadStatus.CANCELLED.name }
  }

  val totalAggregatedSpeed = remember(runningList) { runningList.sumOf { it.speedBytesPerSec } }
  val totalDownloadedBytes = remember(completedList) { completedList.sumOf { it.downloadedBytes } }

  val filteredDownloads =
    remember(downloads, activeFilter) {
      when (activeFilter) {
        DownloadTabFilter.ALL -> downloads
        DownloadTabFilter.ACTIVE -> downloads.filter { it.status == DownloadStatus.RUNNING.name || it.status == DownloadStatus.PAUSED.name }
        DownloadTabFilter.QUEUE -> queuedList
        DownloadTabFilter.COMPLETED -> completedList
        DownloadTabFilter.FAILED -> failedList
      }
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Download Manager", style = MaterialTheme.typography.titleLarge)
            Text(
              if (runningList.isNotEmpty()) "Turbo Multi-Connection Active (${runningList.size} running)"
              else "Turbo Engine Standby",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (runningList.isNotEmpty()) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (completedList.isNotEmpty()) {
            IconButton(onClick = onClearCompleted) {
              Icon(Icons.Default.DeleteSweep, contentDescription = "Clear completed downloads")
            }
          }
          IconButton(onClick = { showSettingsSheet = true }) {
            Icon(Icons.Default.Tune, contentDescription = "Download Engine Settings")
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
      Column(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 640.dp)
            .padding(horizontal = 16.dp),
      ) {
        // --- BENTO GRID HEADER (Statistics & Engine Status) ---
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Bento Block 1: Live Speed & Turbo Engine Status (Golden Ratio ~60%)
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.weight(1.35f).height(94.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxSize().padding(12.dp),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    Icons.Default.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    "TURBO ENGINE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                if (runningList.isNotEmpty()) {
                  Box(
                    modifier =
                      Modifier.size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                  )
                }
              }

              Text(
                text =
                  if (totalAggregatedSpeed > 0) formatSpeed(totalAggregatedSpeed)
                  else if (runningList.isNotEmpty()) "Starting..."
                  else "Idle",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )

              Text(
                text = "Mode: ${settings.downloadConnectionsMode} · Max: ${settings.maxConcurrentDownloads}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
              )
            }
          }

          // Bento Block 2: Total Finished Files & Volume (~40%)
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier.weight(0.95f).height(94.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxSize().padding(12.dp),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  Icons.Default.CheckCircle,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  "DOWNLOADED",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.secondary,
                )
              }

              Text(
                text = formatBytes(totalDownloadedBytes),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              Text(
                text = "${completedList.size} files finished",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // --- FILTER CHIPS ROW ---
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          DownloadTabFilter.entries.forEach { filter ->
            val count =
              when (filter) {
                DownloadTabFilter.ALL -> downloads.size
                DownloadTabFilter.ACTIVE -> runningList.size
                DownloadTabFilter.QUEUE -> queuedList.size
                DownloadTabFilter.COMPLETED -> completedList.size
                DownloadTabFilter.FAILED -> failedList.size
              }
            FilterChip(
              selected = activeFilter == filter,
              onClick = { activeFilter = filter },
              label = { Text("${filter.label} ($count)") },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // --- DOWNLOAD ITEMS LIST ---
        if (filteredDownloads.isEmpty()) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().weight(1f)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(
                Icons.Default.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(52.dp),
              )
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                when (activeFilter) {
                  DownloadTabFilter.ALL -> "No downloads recorded"
                  DownloadTabFilter.ACTIVE -> "No active downloads"
                  DownloadTabFilter.QUEUE -> "Download queue is empty"
                  DownloadTabFilter.COMPLETED -> "No completed downloads"
                  DownloadTabFilter.FAILED -> "No failed downloads"
                },
                style = MaterialTheme.typography.titleMedium,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                "Files download via Multi-Connection Engine into your device storage.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        } else {
          LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            modifier = Modifier.fillMaxWidth().weight(1f),
          ) {
            items(filteredDownloads, key = { it.id }) { item ->
              DownloadCardItem(
                item = item,
                modifier = Modifier.animateItem(),
                onPause = { onPauseDownload(item.id) },
                onResume = { onResumeDownload(item.id) },
                onCancel = { onCancelDownload(item) },
                onRetry = { onRetryDownload(item) },
                onOpen = { onOpenDownload(item) },
                onShare = { onShareDownload(item) },
                onDelete = { onDeleteDownload(item) },
              )
            }
          }
        }
      }
    }
  }

  // --- DOWNLOAD SETTINGS BOTTOM SHEET ---
  if (showSettingsSheet) {
    ModalBottomSheet(
      onDismissRequest = { showSettingsSheet = false },
      sheetState = rememberModalBottomSheetState(),
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 36.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            Icons.Default.Tune,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            "Download Engine Settings",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          "Configures parallel HTTP Range chunking inspired by UC Browser accelerator engine.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Connection Mode Selection
        Text(
          "HTTP Range Parallel Connections",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf("AUTO", "1", "2", "4", "8").forEach { mode ->
            val isSelected = settings.downloadConnectionsMode.equals(mode, ignoreCase = true)
            FilterChip(
              selected = isSelected,
              onClick = { onUpdateDownloadSettings(mode, null, null) },
              label = {
                Text(
                  if (mode == "AUTO") "Auto-Optimize"
                  else "$mode Conns"
                )
              },
              leadingIcon =
                if (isSelected) {
                  { Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null,
            )
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Max Concurrent Downloads
        Text(
          "Simultaneous Downloads Limit: ${settings.maxConcurrentDownloads}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Slider(
          value = settings.maxConcurrentDownloads.toFloat(),
          onValueChange = { onUpdateDownloadSettings(null, it.toInt(), null) },
          valueRange = 1f..5f,
          steps = 3,
          modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Turbo Acceleration Switch
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Smart Turbo Acceleration", style = MaterialTheme.typography.titleSmall)
              Text(
                "Detects range support & dynamically optimizes chunk size to prevent RAM bloat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = settings.turboAccelerationEnabled,
              onCheckedChange = { onUpdateDownloadSettings(null, null, it) },
            )
          }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
          onClick = { showSettingsSheet = false },
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text("Done")
        }
      }
    }
  }
}

@Composable
private fun DownloadCardItem(
  item: DownloadEntity,
  modifier: Modifier = Modifier,
  onPause: () -> Unit,
  onResume: () -> Unit,
  onCancel: () -> Unit,
  onRetry: () -> Unit,
  onOpen: () -> Unit,
  onShare: () -> Unit,
  onDelete: () -> Unit,
) {
  val status =
    runCatching { DownloadStatus.valueOf(item.status) }.getOrDefault(DownloadStatus.RUNNING)

  val fileExt = remember(item.fileName) { getFileExtension(item.fileName) }

  val progressFraction =
    remember(item.downloadedBytes, item.totalBytes) {
      if (item.totalBytes > 0) {
        (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
      } else {
        0f
      }
    }

  val animatedProgress by
    animateFloatAsState(targetValue = progressFraction, label = "downloadProgress")

  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      // Header: File type badge + File name + Status chip
      Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color =
            when (status) {
              DownloadStatus.COMPLETED -> MaterialTheme.colorScheme.primaryContainer
              DownloadStatus.RUNNING -> MaterialTheme.colorScheme.tertiaryContainer
              DownloadStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
              else -> MaterialTheme.colorScheme.surfaceVariant
            },
          modifier = Modifier.size(36.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = fileExt,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
              fontSize = 10.sp,
              color =
                when (status) {
                  DownloadStatus.COMPLETED -> MaterialTheme.colorScheme.onPrimaryContainer
                  DownloadStatus.RUNNING -> MaterialTheme.colorScheme.onTertiaryContainer
                  DownloadStatus.FAILED -> MaterialTheme.colorScheme.onErrorContainer
                  else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
          }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = item.fileName,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text =
                when (status) {
                  DownloadStatus.RUNNING -> "Downloading · ${item.connectionCount}x Conns"
                  DownloadStatus.PAUSED -> "Paused"
                  DownloadStatus.QUEUED -> "Queued"
                  DownloadStatus.COMPLETED -> "Completed · ${formatBytes(item.downloadedBytes)}"
                  DownloadStatus.FAILED -> "Failed"
                  DownloadStatus.CANCELLED -> "Cancelled"
                },
              style = MaterialTheme.typography.bodySmall,
              color =
                when (status) {
                  DownloadStatus.RUNNING -> MaterialTheme.colorScheme.primary
                  DownloadStatus.COMPLETED -> MaterialTheme.colorScheme.secondary
                  DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
                  else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (item.supportsRange && status == DownloadStatus.RUNNING) {
              Spacer(modifier = Modifier.width(6.dp))
              Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
              ) {
                Text(
                  text = "RANGE",
                  style = MaterialTheme.typography.labelSmall,
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
              }
            }
          }
        }

        // Action Buttons Row (meet 48dp target)
        Row(verticalAlignment = Alignment.CenterVertically) {
          when (status) {
            DownloadStatus.RUNNING -> {
              IconButton(onClick = onPause) {
                Icon(Icons.Default.Pause, contentDescription = "Pause download")
              }
              IconButton(onClick = onCancel) {
                Icon(Icons.Default.Cancel, contentDescription = "Cancel download")
              }
            }
            DownloadStatus.PAUSED -> {
              IconButton(onClick = onResume) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Resume download")
              }
              IconButton(onClick = onCancel) {
                Icon(Icons.Default.Cancel, contentDescription = "Cancel download")
              }
            }
            DownloadStatus.QUEUED -> {
              IconButton(onClick = onCancel) {
                Icon(Icons.Default.Cancel, contentDescription = "Cancel queued download")
              }
            }
            DownloadStatus.COMPLETED -> {
              IconButton(onClick = onOpen) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open file")
              }
              IconButton(onClick = onShare) {
                Icon(Icons.Default.Share, contentDescription = "Share file")
              }
            }
            DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
              IconButton(onClick = onRetry) {
                Icon(Icons.Default.Refresh, contentDescription = "Retry download")
              }
            }
          }
          IconButton(onClick = onDelete) {
            Icon(
              Icons.Default.Delete,
              contentDescription = "Delete download record",
              tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }

      // Progress bar and detailed speed/ETA info
      if (status == DownloadStatus.RUNNING || status == DownloadStatus.PAUSED || status == DownloadStatus.QUEUED) {
        Spacer(modifier = Modifier.height(10.dp))
        if (item.totalBytes > 0) {
          LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
          )
        } else {
          LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
          )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          val percent = if (item.totalBytes > 0) (animatedProgress * 100).toInt() else 0
          Text(
            text =
              if (item.totalBytes > 0) "${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)} ($percent%)"
              else formatBytes(item.downloadedBytes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          if (status == DownloadStatus.RUNNING) {
            val speedText = formatSpeed(item.speedBytesPerSec)
            val etaText = formatEta(item.etaSeconds)
            Text(
              text = listOf(speedText, etaText).filter { it.isNotBlank() }.joinToString(" · ETA: "),
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      if (status == DownloadStatus.COMPLETED && (item.sha256Hash.isNotBlank() || item.safetyStatusLabel.isNotBlank())) {
        Spacer(modifier = Modifier.height(6.dp))
        if (item.sha256Hash.isNotBlank()) {
          Text(
            text = "SHA-256: ${item.sha256Hash.take(24)}…",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (item.safetyStatusLabel.isNotBlank()) {
          Text(
            text = item.safetyStatusLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (status == DownloadStatus.FAILED && !item.errorMessage.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Error: ${item.errorMessage}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

private fun formatBytes(bytes: Long): String {
  if (bytes <= 0) return "0 B"
  return when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024 * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    else -> String.format(Locale.US, "%.2f GB", bytes / (1024f * 1024f * 1024f))
  }
}

private fun formatSpeed(speedBytesPerSec: Long): String {
  if (speedBytesPerSec <= 0) return ""
  return when {
    speedBytesPerSec < 1024 -> "$speedBytesPerSec B/s"
    speedBytesPerSec < 1024 * 1024 -> String.format(Locale.US, "%.1f KB/s", speedBytesPerSec / 1024f)
    else -> String.format(Locale.US, "%.2f MB/s", speedBytesPerSec / (1024f * 1024f))
  }
}

private fun formatEta(seconds: Long): String {
  if (seconds <= 0) return ""
  return when {
    seconds < 60 -> "${seconds}s"
    seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
    else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
  }
}

private fun getFileExtension(name: String): String {
  val dot = name.lastIndexOf('.')
  return if (dot >= 0 && dot < name.length - 1) {
    name.substring(dot + 1).uppercase(Locale.ROOT).take(4)
  } else {
    "FILE"
  }
}

