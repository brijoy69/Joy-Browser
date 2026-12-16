package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BookmarkEntity
import com.example.data.repository.BrowserRepository
import kotlinx.coroutines.launch

@Composable
fun BookmarksScreen(
  bookmarks: List<BookmarkEntity>,
  onOpenUrl: (String) -> Unit,
  onSaveBookmark: (BookmarkEntity) -> Unit,
  onUpdateBookmark: (BookmarkEntity) -> Unit,
  onDeleteBookmark: (Long) -> Unit,
  onMoveBookmark: (Int, Int) -> Unit,
  onExportJson: suspend () -> String,
  onImportJson: (String) -> Unit,
  onShowToast: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var searchQuery by remember { mutableStateOf("") }
  var selectedFolder by remember { mutableStateOf("All") }
  var editingBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }
  var showAddDialog by remember { mutableStateOf(false) }

  val folders =
    remember(bookmarks) {
      listOf("All") + bookmarks.map { it.folder.ifBlank { "General" } }.distinct().sorted()
    }

  val filtered =
    remember(bookmarks, searchQuery, selectedFolder) {
      bookmarks.filter { bm ->
        val folderMatch = selectedFolder == "All" || bm.folder.equals(selectedFolder, ignoreCase = true)
        val q = searchQuery.trim()
        val queryMatch =
          q.isEmpty() || bm.title.contains(q, ignoreCase = true) || bm.url.contains(q, ignoreCase = true)
        folderMatch && queryMatch
      }
    }

  val exportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) {
        scope.launch {
          runCatching {
            val content = onExportJson()
            context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
            onShowToast("Bookmarks exported")
          }.onFailure { onShowToast("Export failed") }
        }
      }
    }

  val importLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        scope.launch {
          runCatching {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
            if (content != null) onImportJson(content)
          }.onFailure { onShowToast("Import failed") }
        }
      }
    }

  Scaffold(
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showAddDialog = true },
        modifier = Modifier.testTag("add_bookmark_fab"),
      ) {
        Icon(Icons.Default.Add, contentDescription = "Add Bookmark")
      }
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 640.dp).padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Bookmarks",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }) {
            Icon(Icons.Default.FileDownload, contentDescription = "Import bookmarks")
          }
          IconButton(onClick = { exportLauncher.launch("joy_bookmarks.json") }) {
            Icon(Icons.Default.FileUpload, contentDescription = "Export bookmarks")
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search bookmarks") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          singleLine = true,
          shape = MaterialTheme.shapes.large,
          modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(folders.size) { idx ->
            val folder = folders[idx]
            FilterChip(
              selected = selectedFolder == folder,
              onClick = { selectedFolder = folder },
              label = { Text(folder) },
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        if (filtered.isEmpty()) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().weight(1f)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(
                imageVector = Icons.Default.Bookmark,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = "No bookmarks yet",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "Tap + or star any webpage to save it locally.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        } else {
          LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 84.dp),
            modifier = Modifier.fillMaxWidth().weight(1f),
          ) {
            itemsIndexed(filtered, key = { _, item -> item.id }) { idx, bm ->
              Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth().clickable { onOpenUrl(bm.url) },
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = bm.title,
                      style = MaterialTheme.typography.titleMedium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${bm.folder} · ${BrowserRepository.extractDomain(bm.url)}",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  if (searchQuery.isEmpty() && selectedFolder == "All") {
                    IconButton(
                      onClick = { onMoveBookmark(idx, idx - 1) },
                      enabled = idx > 0,
                    ) {
                      Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                      onClick = { onMoveBookmark(idx, idx + 1) },
                      enabled = idx < filtered.lastIndex,
                    ) {
                      Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                    }
                  }
                  IconButton(
                    onClick = { onUpdateBookmark(bm.copy(pinnedToHome = !bm.pinnedToHome)) },
                  ) {
                    Icon(
                      imageVector = if (bm.pinnedToHome) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                      contentDescription = if (bm.pinnedToHome) "Unpin from Home" else "Pin to Home",
                      tint =
                        if (bm.pinnedToHome) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  IconButton(onClick = { editingBookmark = bm }) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit bookmark", modifier = Modifier.size(18.dp))
                  }
                  IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                    Icon(
                      Icons.Default.Delete,
                      contentDescription = "Delete bookmark",
                      tint = MaterialTheme.colorScheme.error,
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

  if (showAddDialog) {
    BookmarkEditorDialog(
      initial = null,
      onDismiss = { showAddDialog = false },
      onSave = { bm ->
        onSaveBookmark(bm)
        showAddDialog = false
      },
    )
  }

  editingBookmark?.let { current ->
    BookmarkEditorDialog(
      initial = current,
      onDismiss = { editingBookmark = null },
      onSave = { updated ->
        onUpdateBookmark(updated)
        editingBookmark = null
      },
    )
  }
}

@Composable
private fun BookmarkEditorDialog(
  initial: BookmarkEntity?,
  onDismiss: () -> Unit,
  onSave: (BookmarkEntity) -> Unit,
) {
  var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
  var url by remember(initial) { mutableStateOf(initial?.url ?: "") }
  var folder by remember(initial) { mutableStateOf(initial?.folder ?: "General") }
  var pinned by remember(initial) { mutableStateOf(initial?.pinnedToHome ?: false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "Add Bookmark" else "Edit Bookmark") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
        OutlinedTextField(
          value = folder,
          onValueChange = { folder = it },
          label = { Text("Folder") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("Pin to Home Page", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
          Switch(checked = pinned, onCheckedChange = { pinned = it })
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (url.isNotBlank()) {
            val normalized = BrowserRepository.normalizeUrlInput(url)
            onSave(
              (initial ?: BookmarkEntity(title = "", url = "")).copy(
                title = title.ifBlank { BrowserRepository.extractDomain(normalized) },
                url = normalized,
                folder = folder.ifBlank { "General" },
                pinnedToHome = pinned,
              )
            )
          }
        },
      ) { Text("Save") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
