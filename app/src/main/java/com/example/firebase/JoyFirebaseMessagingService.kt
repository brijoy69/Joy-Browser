package com.example.firebase

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.SettingsRepository
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

enum class FcmUpdateSignal {
  THREAT_DB_UPDATE,
  REMOTE_CONFIG_REFRESH,
  MAINTENANCE_NOTICE,
}

object JoyFcmCoordinator {
  private val _updateSignals = MutableSharedFlow<FcmUpdateSignal>(extraBufferCapacity = 8)
  val updateSignals: SharedFlow<FcmUpdateSignal> = _updateSignals.asSharedFlow()

  private val _fcmTokenStatus = MutableStateFlow("Not requested")
  val fcmTokenStatus: StateFlow<String> = _fcmTokenStatus.asStateFlow()

  private val _lastSignalReceivedAtMs = MutableStateFlow(0L)
  val lastSignalReceivedAtMs: StateFlow<Long> = _lastSignalReceivedAtMs.asStateFlow()

  fun emitSignal(signal: FcmUpdateSignal) {
    _lastSignalReceivedAtMs.value = System.currentTimeMillis()
    _updateSignals.tryEmit(signal)
  }

  suspend fun refreshRegistrationToken(): Result<String> {
    return runCatching {
      val token = FirebaseMessaging.getInstance().token.await()
      _fcmTokenStatus.value = "Registered (${token.length} chars)"
      // Never return raw token directly to diagnostic UIs without redaction where displayed
      token
    }.onFailure { err ->
      _fcmTokenStatus.value = "Unavailable (${err.message ?: "error"})"
    }
  }

  suspend fun syncTopicSubscriptions(
    securityAlerts: Boolean,
    browserUpdates: Boolean,
    systemAnnouncements: Boolean,
  ) {
    runCatching {
      val fcm = FirebaseMessaging.getInstance()
      if (securityAlerts) fcm.subscribeToTopic("joy_security_updates").await()
      else fcm.unsubscribeFromTopic("joy_security_updates").await()

      if (browserUpdates) fcm.subscribeToTopic("joy_browser_updates").await()
      else fcm.unsubscribeFromTopic("joy_browser_updates").await()

      if (systemAnnouncements) fcm.subscribeToTopic("joy_system_announcements").await()
      else fcm.unsubscribeFromTopic("joy_system_announcements").await()
    }
  }
}

class JoyFirebaseMessagingService : FirebaseMessagingService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onNewToken(token: String) {
    super.onNewToken(token)
    Log.d(TAG, "FCM token refreshed (length=${token.length})")
  }

  override fun onMessageReceived(message: RemoteMessage) {
    super.onMessageReceived(message)
    FirebaseInitializer.ensureInitialized(applicationContext)

    val eventType = message.data["eventType"]?.lowercase().orEmpty()
    val action = message.data["action"]?.lowercase().orEmpty()

    // Trigger verified HTTPS/Firestore fetch on security DB update signal; never transport browsing URLs over FCM.
    when {
      action == "refresh_threat_db" || eventType == "security_db_update" ->
        JoyFcmCoordinator.emitSignal(FcmUpdateSignal.THREAT_DB_UPDATE)
      action == "refresh_remote_config" ->
        JoyFcmCoordinator.emitSignal(FcmUpdateSignal.REMOTE_CONFIG_REFRESH)
      eventType == "maintenance" ->
        JoyFcmCoordinator.emitSignal(FcmUpdateSignal.MAINTENANCE_NOTICE)
    }

    val title = message.notification?.title ?: message.data["title"] ?: return
    val body = message.notification?.body ?: message.data["body"] ?: return

    serviceScope.launch {
      val settings = SettingsRepository(applicationContext).settingsFlow.first()
      val (channelId, allowed) =
        when (eventType) {
          "security", "security_db_update" ->
            FirebaseInitializer.CHANNEL_SECURITY to settings.notifySecurityAlerts
          "update", "browser_update" ->
            FirebaseInitializer.CHANNEL_UPDATE to settings.notifyBrowserUpdates
          "account" ->
            FirebaseInitializer.CHANNEL_ACCOUNT to settings.notifyAccountEvents
          else ->
            FirebaseInitializer.CHANNEL_SYSTEM to settings.notifySystemAnnouncements
        }
      if (!allowed) return@launch

      postLocalNotification(channelId = channelId, title = title, body = body)
    }
  }

  private fun postLocalNotification(channelId: String, title: String, body: String) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        applicationContext,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) return
    }

    val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
      applicationContext,
      channelId.hashCode(),
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(applicationContext, channelId)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(title.take(100))
      .setContentText(body.take(220))
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    runCatching {
      NotificationManagerCompat.from(applicationContext)
        .notify((System.currentTimeMillis() and 0xFFFFFFL).toInt(), notification)
    }
  }

  companion object {
    private const val TAG = "JoyFcmService"
  }
}
