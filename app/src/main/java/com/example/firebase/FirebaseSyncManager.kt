package com.example.firebase

import android.content.Context
import com.example.data.model.BookmarkEntity
import com.example.data.repository.BrowserSettings
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CloudSyncedSettingsPayload(
  val themeId: String,
  val themeMode: String,
  val fontScale: Float,
  val showGreeting: Boolean,
  val showRecentBookmarks: Boolean,
  val showRecentlyVisited: Boolean,
  val searchSuggestionsEnabled: Boolean,
  val voiceSearchEnabled: Boolean,
  val doNotTrackEnabled: Boolean,
  val ultraLightRamMode: Boolean,
  val autoSleepOnBackground: Boolean,
  val refreshRateMode: String,
  val eyeComfortEnabled: Boolean,
  val eyeComfortWarmth: Float,
  val highContrastEnabled: Boolean,
  val reducedMotionEnabled: Boolean,
  val compactDensityEnabled: Boolean,
)

@Serializable
data class CloudSyncedShieldPayload(
  val dnsEnabled: Boolean,
  val dnsProviderId: String,
  val adBlockEnabled: Boolean,
  val aggressiveAdBlockEnabled: Boolean,
  val strictMaxShieldEnabled: Boolean,
  val blockPopupsEnabled: Boolean,
  val antiJudolEnabled: Boolean,
  val antiScamEnabled: Boolean,
  val antiPhishingEnabled: Boolean,
  val antiTrackerEnabled: Boolean,
  val antiRedirectEnabled: Boolean,
  val downloadProtectionEnabled: Boolean,
  val joyShieldAutoUpdateEnabled: Boolean,
)

data class CloudSyncSummary(
  val isSyncing: Boolean = false,
  val lastSyncAtMs: Long = 0L,
  val lastSyncResultLabel: String = "Standby (Local Only)",
  val syncedBookmarksCount: Int = 0,
  val pulledBookmarksCount: Int = 0,
  val lastError: String? = null,
)

class FirebaseSyncManager(
  private val context: Context,
  private val authManager: FirebaseAuthManager,
) {
  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = false
  }

  private val _syncSummary = MutableStateFlow(CloudSyncSummary())
  val syncSummary: StateFlow<CloudSyncSummary> = _syncSummary.asStateFlow()

  private val db by lazy { FirebaseInitializer.getNamedFirestore(context) }

  /**
   * Synchronizes allowed non-sensitive user data (bookmarks, theme/settings, Joy Shield prefs)
   * strictly when signed in and enabled. Never syncs browsing history, private tabs, passwords, or OTPs.
   */
  suspend fun syncAllAllowedUserData(
    settings: BrowserSettings,
    localBookmarks: List<BookmarkEntity>,
    onRemoteSettingsPulled: suspend (CloudSyncedSettingsPayload) -> Unit = {},
    onRemoteShieldPulled: suspend (CloudSyncedShieldPayload) -> Unit = {},
    onMergeRemoteBookmark: suspend (BookmarkEntity) -> Unit = {},
  ): Result<CloudSyncSummary> {
    val user = authManager.currentUser.value
      ?: return Result.failure(IllegalStateException("Google Sign-In required for Joy Cloud sync"))

    if (!FirebaseInitializer.isOnline(context)) {
      _syncSummary.value = _syncSummary.value.copy(
        isSyncing = false,
        lastSyncResultLabel = "Offline (Changes kept locally)",
      )
      return Result.failure(IllegalStateException("Offline mode"))
    }

    val trace = FirebaseInitializer.startPerfTrace("joy_cloud_sync", settings.performanceMonitoringEnabled)
    _syncSummary.value = _syncSummary.value.copy(isSyncing = true, lastError = null)

    return runCatching {
      val uid = user.uid
      // 1. Ensure user profile doc exists (never exposes raw credentials)
      val profilePath = "users/$uid"
      try {
        db.document(profilePath).set(
          mapOf(
            "uid" to uid,
            "displayName" to user.displayName.take(120),
            "email" to user.emailMasked.take(200),
            "cloudSyncEnabled" to settings.joyCloudSyncEnabled,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
          SetOptions.merge(),
        ).await()
      } catch (e: Exception) {
        throw FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, profilePath)
      }

      // 2. Sync general settings & theme (if opted in)
      if (settings.joyCloudSyncSettings) {
        val settingsDocPath = "users/$uid/sync_docs/settings"
        val payload = CloudSyncedSettingsPayload(
          themeId = settings.themeId.name,
          themeMode = settings.themeMode.name,
          fontScale = settings.fontScale,
          showGreeting = settings.showGreeting,
          showRecentBookmarks = settings.showRecentBookmarks,
          showRecentlyVisited = settings.showRecentlyVisited,
          searchSuggestionsEnabled = settings.searchSuggestionsEnabled,
          voiceSearchEnabled = settings.voiceSearchEnabled,
          doNotTrackEnabled = settings.doNotTrackEnabled,
          ultraLightRamMode = settings.ultraLightRamMode,
          autoSleepOnBackground = settings.autoSleepOnBackground,
          refreshRateMode = settings.refreshRateMode.name,
          eyeComfortEnabled = settings.eyeComfortEnabled,
          eyeComfortWarmth = settings.eyeComfortWarmth,
          highContrastEnabled = settings.highContrastEnabled,
          reducedMotionEnabled = settings.reducedMotionEnabled,
          compactDensityEnabled = settings.compactDensityEnabled,
        )
        val payloadStr = json.encodeToString(payload)
        try {
          db.document(settingsDocPath).set(
            mapOf(
              "docType" to "settings",
              "payloadJson" to payloadStr,
              "schemaVersion" to 1,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
            SetOptions.merge(),
          ).await()
        } catch (e: Exception) {
          throw FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, settingsDocPath)
        }
      } else {
        // Pull remote settings if user wants read-sync
        val settingsDocPath = "users/$uid/sync_docs/settings"
        val snap = runCatching { db.document(settingsDocPath).get().await() }.getOrNull()
        val raw = snap?.getString("payloadJson")
        if (!raw.isNullOrBlank()) {
          runCatching { json.decodeFromString<CloudSyncedSettingsPayload>(raw) }
            .onSuccess { onRemoteSettingsPulled(it) }
        }
      }

      // 3. Sync Joy Shield preferences
      if (settings.joyCloudSyncShieldPrefs) {
        val shieldPath = "users/$uid/sync_docs/joy_shield_prefs"
        val shieldPayload = CloudSyncedShieldPayload(
          dnsEnabled = settings.dnsEnabled,
          dnsProviderId = settings.dnsProviderId,
          adBlockEnabled = settings.adBlockEnabled,
          aggressiveAdBlockEnabled = settings.aggressiveAdBlockEnabled,
          strictMaxShieldEnabled = settings.strictMaxShieldEnabled,
          blockPopupsEnabled = settings.blockPopupsEnabled,
          antiJudolEnabled = settings.antiJudolEnabled,
          antiScamEnabled = settings.antiScamEnabled,
          antiPhishingEnabled = settings.antiPhishingEnabled,
          antiTrackerEnabled = settings.antiTrackerEnabled,
          antiRedirectEnabled = settings.antiRedirectEnabled,
          downloadProtectionEnabled = settings.downloadProtectionEnabled,
          joyShieldAutoUpdateEnabled = settings.joyShieldAutoUpdateEnabled,
        )
        try {
          db.document(shieldPath).set(
            mapOf(
              "docType" to "joy_shield_prefs",
              "payloadJson" to json.encodeToString(shieldPayload),
              "schemaVersion" to 1,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
            SetOptions.merge(),
          ).await()
        } catch (e: Exception) {
          throw FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, shieldPath)
        }
      } else {
        val shieldPath = "users/$uid/sync_docs/joy_shield_prefs"
        val snap = runCatching { db.document(shieldPath).get().await() }.getOrNull()
        val raw = snap?.getString("payloadJson")
        if (!raw.isNullOrBlank()) {
          runCatching { json.decodeFromString<CloudSyncedShieldPayload>(raw) }
            .onSuccess { onRemoteShieldPulled(it) }
        }
      }

      // 4. Sync Bookmarks (http/https only; never private items)
      var pushedCount = 0
      var pulledCount = 0
      if (settings.joyCloudSyncBookmarks) {
        val bookmarksCol = "users/$uid/bookmarks"
        val httpBookmarks = localBookmarks.filter {
          it.url.startsWith("http://") || it.url.startsWith("https://")
        }
        val batch = db.batch()
        httpBookmarks.take(150).forEach { bm ->
          val docId = deterministicBookmarkId(bm.url, bm.isReadingList)
          val docRef = db.collection(bookmarksCol).document(docId)
          batch.set(
            docRef,
            mapOf(
              "id" to docId,
              "title" to bm.title.take(240),
              "url" to bm.url.take(2048),
              "folder" to bm.folder.ifBlank { "General" }.take(64),
              "pinnedToHome" to bm.pinnedToHome,
              "isReadingList" to bm.isReadingList,
              "isRead" to bm.isRead,
              "sortOrder" to bm.sortOrder.coerceIn(0, 100000),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
            SetOptions.merge(),
          )
          pushedCount++
        }
        try {
          batch.commit().await()
        } catch (e: Exception) {
          throw FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, bookmarksCol)
        }

        // Pull any missing bookmarks saved from another device
        val remoteDocs = try {
          db.collection(bookmarksCol).get().await()
        } catch (e: Exception) {
          throw FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, bookmarksCol)
        }
        val localUrls = localBookmarks.map { "${it.isReadingList}:${it.url}" }.toSet()
        for (doc in remoteDocs.documents) {
          val url = doc.getString("url") ?: continue
          val isReading = doc.getBoolean("isReadingList") ?: false
          if ("$isReading:$url" !in localUrls && (url.startsWith("http://") || url.startsWith("https://"))) {
            onMergeRemoteBookmark(
              BookmarkEntity(
                title = doc.getString("title") ?: url,
                url = url,
                folder = doc.getString("folder") ?: "General",
                pinnedToHome = doc.getBoolean("pinnedToHome") ?: false,
                isReadingList = isReading,
                isRead = doc.getBoolean("isRead") ?: false,
                sortOrder = (doc.getLong("sortOrder") ?: 0L).toInt(),
              ),
            )
            pulledCount++
          }
        }
      }

      val summary = CloudSyncSummary(
        isSyncing = false,
        lastSyncAtMs = System.currentTimeMillis(),
        lastSyncResultLabel = "Synced",
        syncedBookmarksCount = pushedCount,
        pulledBookmarksCount = pulledCount,
        lastError = null,
      )
      _syncSummary.value = summary
      FirebaseInitializer.stopPerfTrace(trace, mapOf("status" to "ok", "pushed" to pushedCount.toString()))
      summary
    }.onFailure { err ->
      FirebaseInitializer.recordNonFatalSafeError("cloud_sync", err, settings.crashlyticsEnabled)
      FirebaseInitializer.stopPerfTrace(trace, mapOf("status" to "error"))
      _syncSummary.value = _syncSummary.value.copy(
        isSyncing = false,
        lastSyncResultLabel = "Sync Failed",
        lastError = err.message ?: "Sync failed",
      )
    }
  }

  private fun deterministicBookmarkId(url: String, isReadingList: Boolean): String {
    val input = "${if (isReadingList) "rl" else "bm"}:$url"
    return MessageDigest.getInstance("SHA-256")
      .digest(input.toByteArray())
      .take(16)
      .joinToString("") { "%02x".format(it) }
  }
}
