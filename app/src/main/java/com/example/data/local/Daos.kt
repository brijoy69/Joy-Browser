package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.BookmarkEntity
import com.example.data.model.DownloadEntity
import com.example.data.model.HistoryEntity
import com.example.data.model.ShortcutEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
  @Query("SELECT * FROM bookmarks WHERE isReadingList = 0 ORDER BY sortOrder ASC, createdAt DESC")
  fun observeAll(): Flow<List<BookmarkEntity>>

  @Query("SELECT * FROM bookmarks WHERE isReadingList = 1 ORDER BY isRead ASC, createdAt DESC")
  fun observeReadingList(): Flow<List<BookmarkEntity>>

  @Query("SELECT * FROM bookmarks WHERE pinnedToHome = 1 AND isReadingList = 0 ORDER BY sortOrder ASC, createdAt DESC")
  fun observePinned(): Flow<List<BookmarkEntity>>

  @Query("SELECT * FROM bookmarks ORDER BY sortOrder ASC, createdAt DESC")
  suspend fun getAllOnce(): List<BookmarkEntity>

  @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE url = :url AND isReadingList = 0)")
  fun observeIsBookmarked(url: String): Flow<Boolean>

  @Query("SELECT * FROM bookmarks WHERE url = :url AND isReadingList = :isReadingList LIMIT 1")
  suspend fun findByUrl(url: String, isReadingList: Boolean = false): BookmarkEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(bookmark: BookmarkEntity): Long

  @Update
  suspend fun update(bookmark: BookmarkEntity)

  @Delete
  suspend fun delete(bookmark: BookmarkEntity)

  @Query("DELETE FROM bookmarks WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM bookmarks")
  suspend fun deleteAll()
}

@Dao
interface HistoryDao {
  @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 500")
  fun observeAll(): Flow<List<HistoryEntity>>

  @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT :limit")
  fun observeRecent(limit: Int): Flow<List<HistoryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entry: HistoryEntity): Long

  @Query("DELETE FROM history WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM history WHERE id IN (:ids)")
  suspend fun deleteByIds(ids: List<Long>)

  @Query("DELETE FROM history WHERE visitedAt >= :sinceTimestamp")
  suspend fun deleteSince(sinceTimestamp: Long)

  @Query("DELETE FROM history")
  suspend fun deleteAll()
}

@Dao
interface ShortcutDao {
  @Query("SELECT * FROM shortcuts ORDER BY sortOrder ASC, id ASC")
  fun observeAll(): Flow<List<ShortcutEntity>>

  @Query("SELECT COUNT(*) FROM shortcuts")
  suspend fun count(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(shortcut: ShortcutEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(shortcuts: List<ShortcutEntity>)

  @Update
  suspend fun update(shortcut: ShortcutEntity)

  @Update
  suspend fun updateAll(shortcuts: List<ShortcutEntity>)

  @Query("DELETE FROM shortcuts WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM shortcuts")
  suspend fun deleteAll()
}

@Dao
interface DownloadDao {
  @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<DownloadEntity>>

  @Query("SELECT * FROM downloads WHERE status = 'RUNNING' OR status = 'PAUSED'")
  suspend fun getActiveDownloads(): List<DownloadEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(download: DownloadEntity): Long

  @Update
  suspend fun update(download: DownloadEntity)

  @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): DownloadEntity?

  @Query("DELETE FROM downloads WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM downloads WHERE status = 'COMPLETED'")
  suspend fun deleteCompleted()
}
