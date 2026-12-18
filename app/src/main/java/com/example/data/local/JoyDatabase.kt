package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.BookmarkEntity
import com.example.data.model.DownloadEntity
import com.example.data.model.HistoryEntity
import com.example.data.model.ShortcutEntity

@Database(
  entities = [
    BookmarkEntity::class,
    HistoryEntity::class,
    ShortcutEntity::class,
    DownloadEntity::class,
  ],
  version = 4,
  exportSchema = false,
)
abstract class JoyDatabase : RoomDatabase() {
  abstract fun bookmarkDao(): BookmarkDao
  abstract fun historyDao(): HistoryDao
  abstract fun shortcutDao(): ShortcutDao
  abstract fun downloadDao(): DownloadDao

  companion object {
    @Volatile private var INSTANCE: JoyDatabase? = null

    private val MIGRATION_2_3 =
      object : androidx.room.migration.Migration(2, 3) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE bookmarks ADD COLUMN isReadingList INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE bookmarks ADD COLUMN isRead INTEGER NOT NULL DEFAULT 0")
        }
      }

    private val MIGRATION_3_4 =
      object : androidx.room.migration.Migration(3, 4) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE downloads ADD COLUMN sha256Hash TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE downloads ADD COLUMN safetyStatusLabel TEXT NOT NULL DEFAULT ''")
        }
      }

    fun getInstance(context: Context): JoyDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                JoyDatabase::class.java,
                "joy_browser.db",
              )
              .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
              .fallbackToDestructiveMigration()
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}

object DefaultGoogleShortcuts {
  val items: List<ShortcutEntity> =
    listOf(
      ShortcutEntity(title = "Google", url = "https://www.google.com", iconKey = "google", isDefault = true, sortOrder = 0),
      ShortcutEntity(title = "Gmail", url = "https://mail.google.com", iconKey = "gmail", isDefault = true, sortOrder = 1),
      ShortcutEntity(title = "YouTube", url = "https://www.youtube.com", iconKey = "youtube", isDefault = true, sortOrder = 2),
      ShortcutEntity(title = "Maps", url = "https://maps.google.com", iconKey = "maps", isDefault = true, sortOrder = 3),
      ShortcutEntity(title = "Drive", url = "https://drive.google.com", iconKey = "drive", isDefault = true, sortOrder = 4),
      ShortcutEntity(title = "Photos", url = "https://photos.google.com", iconKey = "photos", isDefault = true, sortOrder = 5),
      ShortcutEntity(title = "Translate", url = "https://translate.google.com", iconKey = "translate", isDefault = true, sortOrder = 6),
      ShortcutEntity(title = "Calendar", url = "https://calendar.google.com", iconKey = "calendar", isDefault = true, sortOrder = 7),
      ShortcutEntity(title = "Meet", url = "https://meet.google.com", iconKey = "meet", isDefault = true, sortOrder = 8),
      ShortcutEntity(title = "Gemini", url = "https://gemini.google.com", iconKey = "gemini", isDefault = true, sortOrder = 9),
      ShortcutEntity(title = "News", url = "https://news.google.com", iconKey = "news", isDefault = true, sortOrder = 10),
      ShortcutEntity(title = "Play", url = "https://play.google.com", iconKey = "play", isDefault = true, sortOrder = 11),
    )
}
