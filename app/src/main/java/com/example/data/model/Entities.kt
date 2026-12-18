package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "bookmarks")
data class BookmarkEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val url: String,
  val folder: String = "General",
  val pinnedToHome: Boolean = false,
  val isReadingList: Boolean = false,
  val isRead: Boolean = false,
  val sortOrder: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "history")
data class HistoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val url: String,
  val domain: String,
  val visitedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "shortcuts")
data class ShortcutEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val url: String,
  val iconKey: String = "web",
  val isDefault: Boolean = false,
  val sortOrder: Int = 0,
)

enum class DownloadStatus {
  QUEUED,
  RUNNING,
  PAUSED,
  COMPLETED,
  FAILED,
  CANCELLED,
}

@Entity(tableName = "downloads")
data class DownloadEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val systemDownloadId: Long = -1L,
  val fileName: String,
  val url: String,
  val mimeType: String = "application/octet-stream",
  val totalBytes: Long = -1L,
  val downloadedBytes: Long = 0L,
  val status: String = DownloadStatus.RUNNING.name,
  val localUri: String = "",
  val createdAt: Long = System.currentTimeMillis(),
  val connectionCount: Int = 1,
  val speedBytesPerSec: Long = 0L,
  val etaSeconds: Long = -1L,
  val errorMessage: String? = null,
  val supportsRange: Boolean = false,
  val sha256Hash: String = "",
  val safetyStatusLabel: String = "",
  val filePath: String = "",
)

@Serializable
data class SavedTabSnapshot(
  val id: String,
  val url: String,
  val title: String,
)
