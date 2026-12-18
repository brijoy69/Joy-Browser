package com.example.data.repository

import android.net.Uri
import com.example.data.local.DefaultGoogleShortcuts
import com.example.data.local.JoyDatabase
import com.example.data.model.BookmarkEntity
import com.example.data.model.DownloadEntity
import com.example.data.model.HistoryEntity
import com.example.data.model.ShortcutEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BrowserRepository(private val db: JoyDatabase) {

  private val bookmarkDao = db.bookmarkDao()
  private val historyDao = db.historyDao()
  private val shortcutDao = db.shortcutDao()
  private val downloadDao = db.downloadDao()

  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
  }

  val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()
  val readingList: Flow<List<BookmarkEntity>> = bookmarkDao.observeReadingList()
  val pinnedBookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.observePinned()
  val history: Flow<List<HistoryEntity>> = historyDao.observeAll()
  val recentHistory: Flow<List<HistoryEntity>> = historyDao.observeRecent(8)
  val shortcuts: Flow<List<ShortcutEntity>> = shortcutDao.observeAll()
  val downloads: Flow<List<DownloadEntity>> = downloadDao.observeAll()

  suspend fun ensureDefaultShortcutsSeeded() {
    if (shortcutDao.count() == 0) {
      shortcutDao.insertAll(DefaultGoogleShortcuts.items)
    }
  }

  suspend fun restoreDefaultShortcuts() {
    shortcutDao.deleteAll()
    shortcutDao.insertAll(DefaultGoogleShortcuts.items)
  }

  suspend fun addShortcut(title: String, url: String) {
    val cleanUrl = normalizeUrlInput(url)
    val count = shortcutDao.count()
    shortcutDao.insert(
      ShortcutEntity(
        title = title.trim().ifBlank { extractDomain(cleanUrl) },
        url = cleanUrl,
        iconKey = "web",
        isDefault = false,
        sortOrder = count,
      )
    )
  }

  suspend fun updateShortcut(shortcut: ShortcutEntity) {
    val cleanUrl = normalizeUrlInput(shortcut.url)
    shortcutDao.update(
      shortcut.copy(
        title = shortcut.title.trim().ifBlank { extractDomain(cleanUrl) },
        url = cleanUrl,
      )
    )
  }

  suspend fun deleteShortcut(id: Long) {
    shortcutDao.deleteById(id)
  }

  suspend fun swapShortcutsOrder(list: List<ShortcutEntity>, fromIndex: Int, toIndex: Int) {
    if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
    val mutable = list.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    val reindexed = mutable.mapIndexed { idx, item -> item.copy(sortOrder = idx) }
    shortcutDao.updateAll(reindexed)
  }

  suspend fun toggleBookmark(title: String, url: String): Boolean {
    val existing = bookmarkDao.findByUrl(url, isReadingList = false)
    return if (existing != null) {
      bookmarkDao.delete(existing)
      false
    } else {
      bookmarkDao.insert(
        BookmarkEntity(
          title = title.ifBlank { extractDomain(url) },
          url = url,
          folder = "General",
          pinnedToHome = false,
          isReadingList = false,
        )
      )
      true
    }
  }

  suspend fun saveToReadingList(title: String, url: String): Boolean {
    val existing = bookmarkDao.findByUrl(url, isReadingList = true)
    return if (existing != null) {
      false
    } else {
      bookmarkDao.insert(
        BookmarkEntity(
          title = title.ifBlank { extractDomain(url) },
          url = url,
          folder = "Reading List",
          pinnedToHome = false,
          isReadingList = true,
          isRead = false,
        )
      )
      true
    }
  }

  suspend fun toggleReadingListRead(item: BookmarkEntity) {
    bookmarkDao.update(item.copy(isRead = !item.isRead))
  }

  suspend fun saveBookmark(bookmark: BookmarkEntity) {
    bookmarkDao.insert(bookmark)
  }

  suspend fun updateBookmark(bookmark: BookmarkEntity) {
    bookmarkDao.update(bookmark)
  }

  suspend fun deleteBookmark(id: Long) {
    bookmarkDao.deleteById(id)
  }

  suspend fun swapBookmarksOrder(list: List<BookmarkEntity>, fromIndex: Int, toIndex: Int) {
    if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
    val mutable = list.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    mutable.forEachIndexed { idx, item -> bookmarkDao.update(item.copy(sortOrder = idx)) }
  }

  suspend fun exportBookmarksJson(): String {
    val all = bookmarkDao.getAllOnce()
    return json.encodeToString(all)
  }

  suspend fun importBookmarksJson(rawJson: String): Int {
    val parsed = json.decodeFromString<List<BookmarkEntity>>(rawJson)
    var imported = 0
    for (item in parsed) {
      if (item.url.startsWith("http://") || item.url.startsWith("https://")) {
        if (bookmarkDao.findByUrl(item.url) == null) {
          bookmarkDao.insert(item.copy(id = 0))
          imported++
        }
      }
    }
    return imported
  }

  suspend fun recordHistory(title: String, url: String) {
    if (!url.startsWith("http://") && !url.startsWith("https://")) return
    val domain = extractDomain(url)
    historyDao.insert(
      HistoryEntity(
        title = title.ifBlank { domain },
        url = url,
        domain = domain,
        visitedAt = System.currentTimeMillis(),
      )
    )
  }

  suspend fun deleteHistoryEntry(id: Long) = historyDao.deleteById(id)

  suspend fun deleteHistoryEntries(ids: List<Long>) {
    if (ids.isNotEmpty()) historyDao.deleteByIds(ids)
  }

  suspend fun clearHistorySince(sinceMillis: Long) = historyDao.deleteSince(sinceMillis)

  suspend fun clearAllHistory() = historyDao.deleteAll()

  suspend fun insertDownload(download: DownloadEntity): Long = downloadDao.insert(download)

  suspend fun updateDownload(download: DownloadEntity) = downloadDao.update(download)

  suspend fun deleteDownloadRecord(id: Long) = downloadDao.deleteById(id)

  suspend fun clearCompletedDownloads() = downloadDao.deleteCompleted()

  suspend fun getDownloadById(id: Long): DownloadEntity? = downloadDao.getById(id)

  suspend fun getActiveDownloads(): List<DownloadEntity> = downloadDao.getActiveDownloads()

  companion object {
    fun extractDomain(url: String): String {
      return runCatching { Uri.parse(url).host?.removePrefix("www.") ?: url }
        .getOrDefault(url)
    }

    fun normalizeUrlInput(input: String): String {
      val trimmed = input.trim()
      if (trimmed.isEmpty()) return "https://www.google.com"
      if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
      val looksLikeDomain =
        !trimmed.contains(' ') &&
          (trimmed.contains('.') || trimmed.startsWith("localhost")) &&
          !trimmed.endsWith('.')
      return if (looksLikeDomain) {
        "https://$trimmed"
      } else {
        "https://www.google.com/search?q=${Uri.encode(trimmed)}"
      }
    }
  }
}
