package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.BookmarkEntity
import com.example.data.model.HistoryEntity
import com.example.data.model.ShortcutEntity
import com.example.data.repository.BrowserSettings
import com.example.dns.DnsProxyStatus
import com.example.ui.components.BentoCard
import com.example.ui.components.GoogleShortcutTile
import com.example.ui.components.JoyLogoMark
import com.example.ui.components.JoySearchBar
import com.example.ui.theme.JoyRadius
import com.example.ui.theme.JoySpacing
import com.example.ui.theme.LocalJoyExtraColors
import com.example.ui.theme.PrivatePalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
  settings: BrowserSettings,
  shortcuts: List<ShortcutEntity>,
  pinnedBookmarks: List<BookmarkEntity>,
  recentHistory: List<HistoryEntity>,
  dnsStatus: DnsProxyStatus,
  blockedCount: Int,
  searchSuggestions: List<String>,
  onSearchQueryChange: (String) -> Unit,
  onNavigateUrl: (String) -> Unit,
  onVoiceSearchClick: () -> Unit,
  onOpenNewTab: () -> Unit,
  onOpenPrivateTab: () -> Unit,
  onOpenBookmarks: () -> Unit,
  onOpenHistory: () -> Unit,
  onOpenDownloads: () -> Unit,
  onOpenDnsProtection: () -> Unit,
  onOpenThemeSelector: () -> Unit,
  onOpenSettings: () -> Unit = {},

  onAddShortcut: (title: String, url: String) -> Unit,
  onUpdateShortcut: (ShortcutEntity) -> Unit,
  onDeleteShortcut: (Long) -> Unit,
  onMoveShortcut: (Int, Int) -> Unit,
  onRestoreDefaultShortcuts: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val extra = LocalJoyExtraColors.current
  var query by remember { mutableStateOf("") }
  var clipboardText by remember { mutableStateOf<String?>(null) }
  var showAddShortcutDialog by remember { mutableStateOf(false) }
  var editingShortcut by remember { mutableStateOf<ShortcutEntity?>(null) }
  var editingIndex by remember { mutableStateOf(-1) }

  fun readClipboardBannerText(): String? {
    return runCatching {
      val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
      val raw = cb?.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
      if (!raw.isNullOrBlank() && raw.length <= 240 && (raw.contains(".") || raw.startsWith("http"))) {
        raw
      } else null
    }.getOrNull()
  }

  DisposableEffect(lifecycleOwner) {
    clipboardText = readClipboardBannerText()
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        clipboardText = readClipboardBannerText()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val greetingText = remember {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    when {
      hour < 12 -> "Good morning"
      hour < 17 -> "Good afternoon"
      else -> "Good evening"
    }
  }
  val dateText = remember {
    SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date())
  }

  val cardSpacing = if (settings.compactDensityEnabled) JoySpacing.MD else JoySpacing.LG

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    val isWideLayout = maxWidth >= 600.dp
    val maxContentWidth = if (isWideLayout) 920.dp else 640.dp
    val shortcutColumns = if (isWideLayout) 6 else 4

    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = maxContentWidth),
      contentPadding = PaddingValues(horizontal = JoySpacing.LG, vertical = JoySpacing.MD),
      verticalArrangement = Arrangement.spacedBy(cardSpacing),
    ) {
      // 1. Minimalist Brand Header + Theme Chip + Settings Action
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(top = JoySpacing.XS),
        ) {
          JoyLogoMark(size = 40.dp)
          Spacer(modifier = Modifier.width(JoySpacing.MD))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            if (settings.showGreeting) {
              Text(
                text = "$greetingText · $dateText",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.clickable(onClick = onOpenThemeSelector).testTag("home_theme_chip"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Palette,
                contentDescription = "Themes",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = settings.themeId.displayName,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Spacer(modifier = Modifier.width(4.dp))
          IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag("home_settings_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Settings,
              contentDescription = stringResource(R.string.nav_settings),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // 2. Unified Omnibar Search + Clipboard Paste & Go
      item {
        JoySearchBar(
          query = query,
          onQueryChange = {
            query = it
            onSearchQueryChange(it)
          },
          onSubmit = { submitted ->
            query = ""
            onNavigateUrl(submitted)
          },
          suggestions = searchSuggestions,
          onSuggestionClick = { suggestion ->
            query = ""
            onNavigateUrl(suggestion)
          },
          voiceSearchEnabled = settings.voiceSearchEnabled,
          onVoiceSearchClick = onVoiceSearchClick,
          placeholder = stringResource(R.string.search_placeholder),
          clipboardText = clipboardText,
          onPasteAndGo = { pasted ->
            query = ""
            onNavigateUrl(pasted)
          },
        )
      }

      // 3. Golden Ratio (1.618 : 1) Bento Status Row: DNS Protection + Private Tab
      item {
        Row(
          horizontalArrangement = Arrangement.spacedBy(JoySpacing.MD),
          modifier = Modifier.fillMaxWidth(),
        ) {
          BentoCard(
            containerColor = extra.bentoCardHighlight,
            onClick = onOpenDnsProtection,
            modifier = Modifier.weight(1.618f).height(136.dp).testTag("bento_dns_card"),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(34.dp)
                    .clip(CircleShape)
                    .background(
                      if (dnsStatus.isDohEnabled) extra.shieldActive.copy(alpha = 0.16f)
                      else MaterialTheme.colorScheme.surfaceVariant
                    ),
              ) {
                Icon(
                  imageVector = Icons.Default.Shield,
                  contentDescription = stringResource(R.string.cd_dns_shield),
                  tint =
                    if (dnsStatus.isDohEnabled) extra.shieldActive
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
              Spacer(modifier = Modifier.width(JoySpacing.SM))
              Text(
                text = if (dnsStatus.isDohEnabled) "DNS Protected" else "System DNS",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
              text = dnsStatus.activeProviderName,
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
            )
            Text(
              text =
                if (settings.adBlockEnabled) "$blockedCount trackers blocked"
                else "DoH tap to configure",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Surface(
            shape = RoundedCornerShape(JoyRadius.Card),
            color = PrivatePalette.Surface,
            border = BorderStroke(1.dp, PrivatePalette.Primary.copy(alpha = 0.45f)),
            modifier =
              Modifier.weight(1f)
                .height(136.dp)
                .clickable(onClick = onOpenPrivateTab)
                .testTag("bento_private_tab_card"),
          ) {
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    Brush.linearGradient(
                      listOf(PrivatePalette.Surface, PrivatePalette.SurfaceElevated)
                    )
                  )
                  .padding(14.dp)
            ) {
              Column(modifier = Modifier.fillMaxSize()) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(34.dp)
                      .clip(CircleShape)
                      .background(PrivatePalette.PrimaryContainer),
                ) {
                  Icon(
                    imageVector = Icons.Default.VisibilityOff,
                    contentDescription = stringResource(R.string.cd_private_mode),
                    tint = PrivatePalette.Primary,
                    modifier = Modifier.size(18.dp),
                  )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                  text = "Private",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = PrivatePalette.OnBackground,
                )
                Text(
                  text = "Isolated Tab",
                  style = MaterialTheme.typography.labelSmall,
                  color = PrivatePalette.OnSurfaceVariant,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }

      // 4. Quick Tools Strip (<= 2 taps to every core function + FiaAI)
      item {
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(JoySpacing.SM),
          modifier = Modifier.fillMaxWidth(),
        ) {

          item {
            QuickActionPill(
              icon = Icons.Default.Add,
              label = "New Tab",
              onClick = onOpenNewTab,
              testTag = "quick_action_new_tab",
            )
          }
          item {
            QuickActionPill(
              icon = Icons.Default.VisibilityOff,
              label = "Private",
              onClick = onOpenPrivateTab,
              testTag = "quick_action_private",
            )
          }
          item {
            QuickActionPill(
              icon = Icons.Default.Bookmark,
              label = "Bookmarks",
              onClick = onOpenBookmarks,
              testTag = "quick_action_bookmarks",
            )
          }
          item {
            QuickActionPill(
              icon = Icons.Default.History,
              label = "History",
              onClick = onOpenHistory,
              testTag = "quick_action_history",
            )
          }
          item {
            QuickActionPill(
              icon = Icons.Default.Download,
              label = "Downloads",
              onClick = onOpenDownloads,
              testTag = "quick_action_downloads",
            )
          }
          item {
            QuickActionPill(
              icon = Icons.Default.Shield,
              label = "DNS",
              onClick = onOpenDnsProtection,
              testTag = "quick_action_dns",
            )
          }
          item {
            QuickActionPill(
              icon = Icons.Default.Palette,
              label = "Themes",
              onClick = onOpenThemeSelector,
              testTag = "quick_action_themes",
            )
          }
        }
      }

      // 5. Google Services & Custom Shortcuts Bento Card
      item {
        BentoCard(
          containerColor = MaterialTheme.colorScheme.surface,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Google Services & Shortcuts",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            IconButton(
              onClick = { showAddShortcutDialog = true },
              modifier = Modifier.testTag("add_shortcut_button"),
            ) {
              Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Add shortcut",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
            IconButton(
              onClick = onRestoreDefaultShortcuts,
              modifier = Modifier.testTag("restore_shortcuts_button"),
            ) {
              Icon(
                imageVector = Icons.Default.Restore,
                contentDescription = "Restore default shortcuts",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Text(
            text = "Tap to open · Long press any tile to reorder or edit",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(10.dp))

          val rows = shortcuts.chunked(shortcutColumns)
          Column(verticalArrangement = Arrangement.spacedBy(JoySpacing.SM)) {
            rows.forEachIndexed { rowIdx, rowItems ->
              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                rowItems.forEachIndexed { colIdx, shortcut ->
                  val globalIndex = rowIdx * shortcutColumns + colIdx
                  GoogleShortcutTile(
                    shortcut = shortcut,
                    onClick = { onNavigateUrl(shortcut.url) },
                    onLongClick = {
                      editingShortcut = shortcut
                      editingIndex = globalIndex
                    },
                    modifier = Modifier.weight(1f),
                  )
                }
                repeat(shortcutColumns - rowItems.size) {
                  Spacer(modifier = Modifier.weight(1f))
                }
              }
            }
          }
        }
      }

      // 6 & 7. Pinned Bookmarks & Recently Visited (Responsive 2-column Bento on Tablets/Foldables)
      val showPinned = settings.showRecentBookmarks && pinnedBookmarks.isNotEmpty()
      val showRecent = settings.showRecentlyVisited && recentHistory.isNotEmpty()

      if (isWideLayout && (showPinned || showRecent)) {
        item {
          Row(
            horizontalArrangement = Arrangement.spacedBy(JoySpacing.MD),
            modifier = Modifier.fillMaxWidth(),
          ) {
            if (showPinned) {
              PinnedBookmarksBento(
                pinnedBookmarks = pinnedBookmarks,
                containerColor = extra.bentoCardAlt,
                onNavigateUrl = onNavigateUrl,
                onOpenBookmarks = onOpenBookmarks,
                modifier = Modifier.weight(1f),
              )
            }
            if (showRecent) {
              RecentlyVisitedBento(
                recentHistory = recentHistory,
                onNavigateUrl = onNavigateUrl,
                onOpenHistory = onOpenHistory,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      } else {
        if (showPinned) {
          item {
            PinnedBookmarksBento(
              pinnedBookmarks = pinnedBookmarks,
              containerColor = extra.bentoCardAlt,
              onNavigateUrl = onNavigateUrl,
              onOpenBookmarks = onOpenBookmarks,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
        if (showRecent) {
          item {
            RecentlyVisitedBento(
              recentHistory = recentHistory,
              onNavigateUrl = onNavigateUrl,
              onOpenHistory = onOpenHistory,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      item { Spacer(modifier = Modifier.height(JoySpacing.MD)) }
    }
  }

  if (showAddShortcutDialog) {
    AddOrEditShortcutDialog(
      initialTitle = "",
      initialUrl = "",
      isEdit = false,
      onDismiss = { showAddShortcutDialog = false },
      onSave = { title, url ->
        onAddShortcut(title, url)
        showAddShortcutDialog = false
      },
    )
  }

  editingShortcut?.let { sc ->
    ShortcutManageDialog(
      shortcut = sc,
      canMoveLeft = editingIndex > 0,
      canMoveRight = editingIndex in 0 until shortcuts.lastIndex,
      onMoveLeft = {
        if (editingIndex > 0) {
          onMoveShortcut(editingIndex, editingIndex - 1)
          editingIndex -= 1
        }
      },
      onMoveRight = {
        if (editingIndex in 0 until shortcuts.lastIndex) {
          onMoveShortcut(editingIndex, editingIndex + 1)
          editingIndex += 1
        }
      },
      onSave = { newTitle, newUrl ->
        onUpdateShortcut(sc.copy(title = newTitle, url = newUrl))
        editingShortcut = null
      },
      onDelete = {
        onDeleteShortcut(sc.id)
        editingShortcut = null
      },
      onDismiss = { editingShortcut = null },
    )
  }
}

@Composable
private fun PinnedBookmarksBento(
  pinnedBookmarks: List<BookmarkEntity>,
  containerColor: androidx.compose.ui.graphics.Color,
  onNavigateUrl: (String) -> Unit,
  onOpenBookmarks: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BentoCard(
    containerColor = containerColor,
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = "Pinned Bookmarks",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.weight(1f),
      )
      TextButton(onClick = onOpenBookmarks) { Text("See all") }
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(JoySpacing.SM)) {
      items(pinnedBookmarks.take(8), key = { it.id }) { bm ->
        Surface(
          shape = RoundedCornerShape(JoyRadius.SmallButton),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
          modifier = Modifier.clickable { onNavigateUrl(bm.url) },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Bookmark,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = bm.title,
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.widthIn(max = 130.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RecentlyVisitedBento(
  recentHistory: List<HistoryEntity>,
  onNavigateUrl: (String) -> Unit,
  onOpenHistory: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BentoCard(
    containerColor = MaterialTheme.colorScheme.surface,
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = "Recently Visited",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.weight(1f),
      )
      TextButton(onClick = onOpenHistory) { Text("History") }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      recentHistory.take(4).forEach { entry ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(JoyRadius.SmallButton))
              .clickable { onNavigateUrl(entry.url) }
              .padding(vertical = 8.dp, horizontal = 6.dp),
        ) {
          Icon(
            imageVector = Icons.Default.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = entry.title,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = entry.domain,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun QuickActionPill(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(JoyRadius.SearchBar),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    modifier = Modifier.clickable(onClick = onClick).testTag(testTag),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun AddOrEditShortcutDialog(
  initialTitle: String,
  initialUrl: String,
  isEdit: Boolean,
  onDismiss: () -> Unit,
  onSave: (String, String) -> Unit,
) {
  var title by remember { mutableStateOf(initialTitle) }
  var url by remember { mutableStateOf(initialUrl) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (isEdit) "Edit Shortcut" else "Add Website Shortcut") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = url,
          onValueChange = { url = it },
          label = { Text("Website URL (e.g. wikipedia.org)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { if (url.isNotBlank()) onSave(title.ifBlank { url }, url) },
      ) { Text("Save") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun ShortcutManageDialog(
  shortcut: ShortcutEntity,
  canMoveLeft: Boolean,
  canMoveRight: Boolean,
  onMoveLeft: () -> Unit,
  onMoveRight: () -> Unit,
  onSave: (String, String) -> Unit,
  onDelete: () -> Unit,
  onDismiss: () -> Unit,
) {
  var title by remember(shortcut.id, shortcut.title) { mutableStateOf(shortcut.title) }
  var url by remember(shortcut.id, shortcut.url) { mutableStateOf(shortcut.url) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Manage Shortcut") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(onClick = onMoveLeft, enabled = canMoveLeft, modifier = Modifier.weight(1f)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Earlier")
          }
          OutlinedButton(onClick = onMoveRight, enabled = canMoveRight, modifier = Modifier.weight(1f)) {
            Text("Later")
            Spacer(modifier = Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
          }
        }
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = url,
          onValueChange = { url = it },
          label = { Text("URL") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = onDelete) {
          Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Remove Shortcut", color = MaterialTheme.colorScheme.error)
        }
      }
    },
    confirmButton = {
      Button(onClick = { if (url.isNotBlank()) onSave(title, url) }) { Text("Save") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
  )
}
