package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.BrowserSettings
import com.example.perf.DisplayRefreshInfo
import com.example.perf.MemoryMonitor
import com.example.perf.MemorySnapshot
import com.example.perf.RefreshRateMode
import com.example.perf.TaskCategory
import com.example.perf.TaskProcessEntry
import com.example.perf.TaskStatus
import com.example.ui.components.BentoCard
import com.example.ui.theme.LocalJoyExtraColors
import kotlin.math.ceil
import kotlin.math.roundToInt

private enum class TaskSortMode(val label: String) {
  MEMORY_DESC("Memory ↓"),
  NAME_ASC("Name A-Z"),
  STATUS("Status"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskManagerScreen(
  snapshot: MemorySnapshot,
  displayRefreshInfo: DisplayRefreshInfo,
  processes: List<TaskProcessEntry>,
  settings: BrowserSettings,
  activeWebViewsCount: Int,
  sleepingTabsCount: Int,
  onStartMonitor: () -> Unit,
  onStopMonitor: () -> Unit,
  onOptimizeMemory: () -> Unit,
  onHibernateAllInactive: () -> Unit,
  onHibernateTab: (String) -> Unit,
  onSwitchToTab: (String) -> Unit,
  onEndTask: (TaskProcessEntry) -> Unit,
  onToggleUltraLightRam: (Boolean) -> Unit,
  onToggleAutoSleepBackground: (Boolean) -> Unit,
  onSelectRefreshRateMode: (RefreshRateMode) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  DisposableEffect(Unit) {
    onStartMonitor()
    onDispose { onStopMonitor() }
  }

  val extra = LocalJoyExtraColors.current
  var selectedSection by remember { mutableIntStateOf(0) }
  var selectedCategory by remember { mutableStateOf<TaskCategory?>(null) }
  var sortMode by remember { mutableStateOf(TaskSortMode.MEMORY_DESC) }

  val filteredProcesses =
    remember(processes, selectedCategory, sortMode) {
      val base =
        if (selectedCategory == null) processes
        else processes.filter { it.category == selectedCategory }
      when (sortMode) {
        TaskSortMode.MEMORY_DESC -> base.sortedByDescending { it.memoryMb }
        TaskSortMode.NAME_ASC -> base.sortedBy { it.name.lowercase() }
        TaskSortMode.STATUS -> base.sortedBy { it.status.ordinal }
      }
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Live Task Manager", maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
              text =
                "${MemoryMonitor.formatMb(snapshot.appTotalPssMb)} · ${displayRefreshInfo.activeHz.roundToInt()}Hz (${displayRefreshInfo.liveMeasuredFps} FPS)",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("tm_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          FilledTonalButton(
            onClick = onOptimizeMemory,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.padding(end = 8.dp).testTag("tm_topbar_optimize_button"),
          ) {
            Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Free RAM")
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
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
        // KPI Header Strip
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
          BentoCard(
            containerColor = extra.bentoCardHighlight,
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier.weight(1f),
          ) {
            Text(
              text = "JOY BROWSER RAM",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = MemoryMonitor.formatMb(snapshot.appTotalPssMb),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text =
                buildString {
                  append("Peak ")
                  append(MemoryMonitor.formatMb(snapshot.peakAppPssMb))
                  snapshot.lastFreedMb?.takeIf { it >= 0.5f }?.let { freed ->
                    append(" · -")
                    append(MemoryMonitor.formatMb(freed))
                  }
                },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          BentoCard(
            containerColor =
              if (snapshot.isDeviceLowMemory) MaterialTheme.colorScheme.errorContainer
              else MaterialTheme.colorScheme.surface,
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier.weight(1f),
          ) {
            Text(
              text = if (snapshot.isDeviceLowMemory) "LOW DEVICE RAM" else "DEVICE MEMORY",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (snapshot.isDeviceLowMemory) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "${snapshot.deviceUsedPercent}% Used",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
              progress = { (snapshot.deviceUsedPercent / 100f).coerceIn(0f, 1f) },
              color =
                if (snapshot.deviceUsedPercent >= 85 || snapshot.isDeviceLowMemory) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
              modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "${snapshot.deviceAvailRamMb} MB free of ${snapshot.deviceTotalRamMb} MB",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        // Windows-style Tab Bar: Processes / Performance / Memory Saver
        PrimaryTabRow(
          selectedTabIndex = selectedSection,
          containerColor = MaterialTheme.colorScheme.background,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Tab(
            selected = selectedSection == 0,
            onClick = { selectedSection = 0 },
            text = { Text("Processes (${processes.size})") },
            modifier = Modifier.testTag("tm_tab_processes"),
          )
          Tab(
            selected = selectedSection == 1,
            onClick = { selectedSection = 1 },
            text = { Text("Performance") },
            modifier = Modifier.testTag("tm_tab_performance"),
          )
          Tab(
            selected = selectedSection == 2,
            onClick = { selectedSection = 2 },
            text = { Text("Memory Saver") },
            modifier = Modifier.testTag("tm_tab_memory_saver"),
          )
        }

        when (selectedSection) {
          0 ->
            ProcessesSection(
              processes = filteredProcesses,
              selectedCategory = selectedCategory,
              sortMode = sortMode,
              onSelectCategory = { cat -> selectedCategory = if (selectedCategory == cat) null else cat },
              onSelectSort = { sortMode = it },
              onOptimizeMemory = onOptimizeMemory,
              onHibernateAllInactive = onHibernateAllInactive,
              onHibernateTab = onHibernateTab,
              onSwitchToTab = onSwitchToTab,
              onEndTask = onEndTask,
            )

          1 ->
            PerformanceSection(
              snapshot = snapshot,
              displayRefreshInfo = displayRefreshInfo,
              activeWebViewsCount = activeWebViewsCount,
              maxWebViewsAllowed = if (settings.ultraLightRamMode) 1 else 3,
              sleepingTabsCount = sleepingTabsCount,
            )

          2 ->
            MemorySaverSection(
              settings = settings,
              snapshot = snapshot,
              displayRefreshInfo = displayRefreshInfo,
              activeWebViewsCount = activeWebViewsCount,
              sleepingTabsCount = sleepingTabsCount,
              onToggleUltraLightRam = onToggleUltraLightRam,
              onToggleAutoSleepBackground = onToggleAutoSleepBackground,
              onSelectRefreshRateMode = onSelectRefreshRateMode,
              onHibernateAllInactive = onHibernateAllInactive,
              onOptimizeMemory = onOptimizeMemory,
            )
        }
      }
    }
  }
}

@Composable
private fun ProcessesSection(
  processes: List<TaskProcessEntry>,
  selectedCategory: TaskCategory?,
  sortMode: TaskSortMode,
  onSelectCategory: (TaskCategory) -> Unit,
  onSelectSort: (TaskSortMode) -> Unit,
  onOptimizeMemory: () -> Unit,
  onHibernateAllInactive: () -> Unit,
  onHibernateTab: (String) -> Unit,
  onSwitchToTab: (String) -> Unit,
  onEndTask: (TaskProcessEntry) -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    // Quick Controls Bar
    item {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Button(
          onClick = onOptimizeMemory,
          modifier = Modifier.weight(1f).testTag("tm_free_ram_button"),
        ) {
          Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Trim RAM", maxLines = 1)
        }
        OutlinedButton(
          onClick = onHibernateAllInactive,
          modifier = Modifier.weight(1f).testTag("tm_sleep_tabs_button"),
        ) {
          Icon(Icons.Default.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Sleep Tabs", maxLines = 1)
        }
      }
    }

    // Sort + Category Filters
    item {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(TaskSortMode.entries) { mode ->
            FilterChip(
              selected = sortMode == mode,
              onClick = { onSelectSort(mode) },
              label = { Text(mode.label) },
            )
          }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(TaskCategory.entries) { category ->
            FilterChip(
              selected = selectedCategory == category,
              onClick = { onSelectCategory(category) },
              label = { Text(category.label) },
            )
          }
        }
      }
    }

    items(processes, key = { it.id }) { entry ->
      TaskProcessRowCard(
        entry = entry,
        onHibernateTab = onHibernateTab,
        onSwitchToTab = onSwitchToTab,
        onEndTask = onEndTask,
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }
  }
}

@Composable
private fun TaskProcessRowCard(
  entry: TaskProcessEntry,
  onHibernateTab: (String) -> Unit,
  onSwitchToTab: (String) -> Unit,
  onEndTask: (TaskProcessEntry) -> Unit,
) {
  val extra = LocalJoyExtraColors.current
  val icon: ImageVector =
    when (entry.category) {
      TaskCategory.CORE -> Icons.Default.Memory
      TaskCategory.TAB -> Icons.Default.Tab
      TaskCategory.NETWORK -> Icons.Default.Dns
      TaskCategory.SHIELD -> Icons.Default.Shield
      TaskCategory.AI -> Icons.Default.AutoAwesome
      TaskCategory.STORAGE -> Icons.Default.Storage
    }

  val statusColor =
    when (entry.status) {
      TaskStatus.RUNNING -> extra.shieldActive
      TaskStatus.BACKGROUND -> extra.shieldWarning
      TaskStatus.SLEEPING -> MaterialTheme.colorScheme.primary
      TaskStatus.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
      TaskStatus.PAUSED -> MaterialTheme.colorScheme.onSurfaceVariant
      TaskStatus.STOPPED -> MaterialTheme.colorScheme.error
    }

  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
    modifier =
      Modifier.fillMaxWidth()
        .then(
          if (entry.tabId != null) Modifier.clickable { onSwitchToTab(entry.tabId) }
          else Modifier
        ),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, bottom = 10.dp, end = 6.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(36.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = entry.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = entry.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 8.dp)) {
          Text(
            text = MemoryMonitor.formatMb(entry.memoryMb),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          StatusBadgePill(label = entry.status.label, color = statusColor)
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "${entry.category.label} · ${entry.detailStat}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )

        if (entry.tabId != null) {
          IconButton(onClick = { onSwitchToTab(entry.tabId) }) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.OpenInNew,
              contentDescription = "Open tab",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        if (entry.canSleep && entry.tabId != null) {
          IconButton(onClick = { onHibernateTab(entry.tabId) }) {
            Icon(
              imageVector = Icons.Default.Bedtime,
              contentDescription = "Sleep tab to save RAM",
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        if (entry.canEndTask) {
          IconButton(onClick = { onEndTask(entry) }) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "End task",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(18.dp),
            )
          }
        } else if (entry.canPurgeOrRestart) {
          IconButton(onClick = { onEndTask(entry) }) {
            Icon(
              imageVector = Icons.Default.CleaningServices,
              contentDescription = "Clean or reset task memory",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StatusBadgePill(label: String, color: Color) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.clip(CircleShape)
        .background(color.copy(alpha = 0.14f))
        .padding(horizontal = 7.dp, vertical = 2.dp),
  ) {
    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = color,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

@Composable
private fun PerformanceSection(
  snapshot: MemorySnapshot,
  displayRefreshInfo: DisplayRefreshInfo,
  activeWebViewsCount: Int,
  maxWebViewsAllowed: Int,
  sleepingTabsCount: Int,
) {
  val primaryColor = MaterialTheme.colorScheme.primary
  val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
  val rawPeak = (snapshot.historyMb.maxOrNull() ?: snapshot.appTotalPssMb).coerceAtLeast(32f)
  val chartCeilingMb = (ceil((rawPeak * 1.25f) / 16f) * 16f).coerceAtLeast(64f)

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    // 1. Live Windows-Style Line Chart Card
    item {
      BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Memory Usage Graph (Live)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "36-second rolling PSS footprint",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = MemoryMonitor.formatMb(snapshot.appTotalPssMb),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = primaryColor,
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(164.dp)
              .clip(MaterialTheme.shapes.medium)
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
              .padding(8.dp),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

            // Windows Task Manager Grid
            for (i in 1..3) {
              val y = h * (i / 4f)
              drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dash,
              )
            }
            for (i in 1..5) {
              val x = w * (i / 6f)
              drawLine(
                color = gridColor,
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dash,
              )
            }

            val samples =
              if (snapshot.historyMb.isEmpty()) listOf(snapshot.appTotalPssMb)
              else snapshot.historyMb

            val totalSlots = 35f
            val startOffset = (totalSlots - (samples.size - 1)).coerceAtLeast(0f)

            if (samples.size == 1) {
              val y = h - ((samples.first() / chartCeilingMb).coerceIn(0f, 1f) * h)
              drawCircle(color = primaryColor, radius = 4.dp.toPx(), center = Offset(w, y))
            } else {
              val linePath = Path()
              val fillPath = Path()
              var lastX = 0f
              var lastY = h

              samples.forEachIndexed { index, value ->
                val x = ((startOffset + index) / totalSlots) * w
                val y = h - ((value / chartCeilingMb).coerceIn(0f, 1f) * h)
                if (index == 0) {
                  linePath.moveTo(x, y)
                  fillPath.moveTo(x, h)
                  fillPath.lineTo(x, y)
                } else {
                  linePath.lineTo(x, y)
                  fillPath.lineTo(x, y)
                }
                lastX = x
                lastY = y
              }
              fillPath.lineTo(lastX, h)
              fillPath.close()

              drawPath(
                path = fillPath,
                brush =
                  Brush.verticalGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.34f), primaryColor.copy(alpha = 0.02f)),
                    startY = 0f,
                    endY = h,
                  ),
              )
              drawPath(
                path = linePath,
                color = primaryColor,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
              )
              drawCircle(color = primaryColor, radius = 4.dp.toPx(), center = Offset(lastX, lastY))
            }
          }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("36s ago", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(
            "Scale: 0 – ${chartCeilingMb.toInt()} MB",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text("Now", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
      }
    }

    // 2. Memory Composition Breakdown
    item {
      val totalSafe = snapshot.appTotalPssMb.coerceAtLeast(1f)
      BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
        Text(
          text = "Memory Composition",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        MemoryBreakdownBarRow(
          label = "Java / ART Heap (Limit ${snapshot.javaHeapMaxMb.toInt()} MB)",
          valueMb = snapshot.javaHeapUsedMb,
          fraction = (snapshot.javaHeapUsedMb / totalSafe).coerceIn(0f, 1f),
        )
        MemoryBreakdownBarRow(
          label = "Chromium Native C++ Heap",
          valueMb = snapshot.nativeHeapMb,
          fraction = (snapshot.nativeHeapMb / totalSafe).coerceIn(0f, 1f),
        )
        MemoryBreakdownBarRow(
          label = "Graphics & GPU Surfaces",
          valueMb = snapshot.graphicsMb,
          fraction = (snapshot.graphicsMb / totalSafe).coerceIn(0f, 1f),
        )
        MemoryBreakdownBarRow(
          label = "Code & Shared Assets",
          valueMb = snapshot.codeMb,
          fraction = (snapshot.codeMb / totalSafe).coerceIn(0f, 1f),
        )
        MemoryBreakdownBarRow(
          label = "System & Stack",
          valueMb = snapshot.systemOtherMb,
          fraction = (snapshot.systemOtherMb / totalSafe).coerceIn(0f, 1f),
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("Disk & WebView Cache", style = MaterialTheme.typography.bodyMedium)
          Text(
            MemoryMonitor.formatMb(snapshot.cacheSizeMb),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }

    // 3. Runtime Telemetry Grid
    item {
      BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
        Text(
          text = "Runtime Telemetry",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          TelemetryTile(
            label = "Threads",
            value = "${snapshot.threadCount}",
            modifier = Modifier.weight(1f),
          )
          TelemetryTile(
            label = "Uptime",
            value = MemoryMonitor.formatDuration(snapshot.uptimeSeconds),
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          TelemetryTile(
            label = "Live WebViews",
            value = "$activeWebViewsCount / $maxWebViewsAllowed",
            modifier = Modifier.weight(1f),
          )
          TelemetryTile(
            label = "Display Refresh",
            value = "${displayRefreshInfo.activeHz.roundToInt()} Hz (${displayRefreshInfo.liveMeasuredFps} FPS)",
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          TelemetryTile(
            label = "Panel Range",
            value = "${displayRefreshInfo.minSupportedHz.roundToInt()}–${displayRefreshInfo.maxSupportedHz.roundToInt()} Hz",
            modifier = Modifier.weight(1f),
          )
          TelemetryTile(
            label = "Live WebViews",
            value = "$activeWebViewsCount / $maxWebViewsAllowed ($sleepingTabsCount sleep)",
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun MemoryBreakdownBarRow(
  label: String,
  valueMb: Float,
  fraction: Float,
) {
  Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(MemoryMonitor.formatMb(valueMb), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
    Spacer(modifier = Modifier.height(4.dp))
    LinearProgressIndicator(
      progress = { fraction },
      modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
    )
  }
}

@Composable
private fun TelemetryTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Spacer(modifier = Modifier.height(2.dp))
      Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
private fun MemorySaverSection(
  settings: BrowserSettings,
  snapshot: MemorySnapshot,
  displayRefreshInfo: DisplayRefreshInfo,
  activeWebViewsCount: Int,
  sleepingTabsCount: Int,
  onToggleUltraLightRam: (Boolean) -> Unit,
  onToggleAutoSleepBackground: (Boolean) -> Unit,
  onSelectRefreshRateMode: (RefreshRateMode) -> Unit,
  onHibernateAllInactive: () -> Unit,
  onOptimizeMemory: () -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "RAM Optimization Controls",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
        Spacer(modifier = Modifier.height(8.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clickable { onToggleUltraLightRam(!settings.ultraLightRamMode) }
              .padding(vertical = 8.dp),
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text("Ultra-Light RAM Mode (1 Active Tab)", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
              "Immediately hibernate background tabs and keep max 1 live WebView renderer in memory",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = settings.ultraLightRamMode,
            onCheckedChange = onToggleUltraLightRam,
            modifier = Modifier.testTag("tm_switch_ultra_light"),
          )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clickable { onToggleAutoSleepBackground(!settings.autoSleepOnBackground) }
              .padding(vertical = 8.dp),
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text("Auto-Sleep & Trim in Background", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
              "Pause WebView timers, evict idle sockets, and trim caches whenever leaving Joy Browser",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = settings.autoSleepOnBackground,
            onCheckedChange = onToggleAutoSleepBackground,
            modifier = Modifier.testTag("tm_switch_auto_sleep"),
          )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Automatic Refresh Rate (1Hz–180Hz)",
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.Medium,
        )
        Text(
          text =
            "Active: ${displayRefreshInfo.activeHz.roundToInt()} Hz · Panel max: ${displayRefreshInfo.maxSupportedHz.roundToInt()} Hz" +
              if (displayRefreshInfo.isAdaptiveArrSupported) " · LTPO ARR Ready" else "",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        RefreshRateMode.entries.forEach { mode ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .clickable { onSelectRefreshRateMode(mode) }
                .padding(vertical = 6.dp),
          ) {
            androidx.compose.material3.RadioButton(
              selected = settings.refreshRateMode == mode,
              onClick = { onSelectRefreshRateMode(mode) },
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(mode.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
              Text(mode.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    }

    item {
      BentoCard(containerColor = MaterialTheme.colorScheme.surface) {
        Text(
          text = "Manual Actions",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text =
            "Currently $activeWebViewsCount live WebView renderer(s) and $sleepingTabsCount sleeping tab(s). " +
              "Current App PSS: ${MemoryMonitor.formatMb(snapshot.appTotalPssMb)}.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
          onClick = onOptimizeMemory,
          modifier = Modifier.fillMaxWidth().testTag("tm_saver_optimize_button"),
        ) {
          Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Purge Cache & Trim RAM Now")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
          onClick = onHibernateAllInactive,
          modifier = Modifier.fillMaxWidth().testTag("tm_saver_sleep_button"),
        ) {
          Icon(Icons.Default.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Sleep All Inactive Tabs")
        }
      }
    }
  }
}
