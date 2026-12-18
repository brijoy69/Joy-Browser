package com.example.firebase

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.perf.FirebasePerformance
import com.google.firebase.perf.metrics.Trace

object FirebaseInitializer {
  private const val TAG = "FirebaseInitializer"

  const val CHANNEL_SECURITY = "JOY_SECURITY"
  const val CHANNEL_UPDATE = "JOY_UPDATE"
  const val CHANNEL_SYSTEM = "JOY_SYSTEM"
  const val CHANNEL_ACCOUNT = "JOY_ACCOUNT"

  @Volatile private var initialized = false
  @Volatile private var firestoreCacheConfigured = false

  fun ensureInitialized(context: Context) {
    val appContext = context.applicationContext
    if (!initialized) {
      synchronized(this) {
        if (!initialized) {
          runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
              FirebaseApp.initializeApp(appContext)
            }
            createNotificationChannels(appContext)
            initialized = true
          }.onFailure { err ->
            Log.e(TAG, "Failed to initialize Firebase modules cleanly", err)
          }
        }
      }
    }
  }

  fun getNamedFirestore(context: Context): FirebaseFirestore {
    ensureInitialized(context)
    val dbId = context.getString(R.string.firestore_database_id)
    val instance = FirebaseFirestore.getInstance(dbId)
    if (!firestoreCacheConfigured) {
      synchronized(this) {
        if (!firestoreCacheConfigured) {
          runCatching {
            instance.firestoreSettings = firestoreSettings {
              setLocalCacheSettings(
                PersistentCacheSettings.newBuilder()
                  .setSizeBytes(32L * 1024L * 1024L)
                  .build(),
              )
            }
          }
          firestoreCacheConfigured = true
        }
      }
    }
    return instance
  }

  fun configureTelemetryPrivacy(
    context: Context,
    crashlyticsEnabled: Boolean,
    performanceEnabled: Boolean,
    shieldEnabled: Boolean,
    securityDbVersion: Int,
    developerModeEnabled: Boolean,
  ) {
    ensureInitialized(context)
    runCatching {
      val crashlytics = FirebaseCrashlytics.getInstance()
      crashlytics.isCrashlyticsCollectionEnabled = crashlyticsEnabled
      if (crashlyticsEnabled) {
        crashlytics.setCustomKey("browser_version", BuildConfig.VERSION_NAME)
        crashlytics.setCustomKey("browser_engine", "ChromiumWebView+RustHybrid")
        crashlytics.setCustomKey("android_version", Build.VERSION.RELEASE ?: "unknown")
        crashlytics.setCustomKey("shield_enabled", shieldEnabled)
        crashlytics.setCustomKey("security_database_version", securityDbVersion)
        crashlytics.setCustomKey("developer_mode_enabled", developerModeEnabled)
        crashlytics.setCustomKey("network_status", currentNetworkSummary(context))
      }
    }.onFailure { err ->
      Log.w(TAG, "Unable to update Crashlytics telemetry state", err)
    }

    runCatching {
      FirebasePerformance.getInstance().isPerformanceCollectionEnabled = performanceEnabled
    }.onFailure { err ->
      Log.w(TAG, "Unable to update Performance Monitoring state", err)
    }
  }

  fun recordNonFatalSafeError(
    subsystem: String,
    throwable: Throwable,
    enabled: Boolean,
  ) {
    if (!enabled) return
    runCatching {
      val crashlytics = FirebaseCrashlytics.getInstance()
      crashlytics.log("subsystem=$subsystem type=${throwable::class.java.simpleName}")
      crashlytics.recordException(throwable)
    }
  }

  fun startPerfTrace(traceName: String, enabled: Boolean): Trace? {
    if (!enabled) return null
    return runCatching {
      FirebasePerformance.getInstance().newTrace(traceName).apply { start() }
    }.getOrNull()
  }

  fun stopPerfTrace(trace: Trace?, attributes: Map<String, String> = emptyMap()) {
    if (trace == null) return
    runCatching {
      attributes.forEach { (k, v) -> trace.putAttribute(k, v.take(36)) }
      trace.stop()
    }
  }

  fun currentNetworkSummary(context: Context): String {
    return runCatching {
      val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return "unknown"
      val network = cm.activeNetwork ?: return "offline"
      val caps = cm.getNetworkCapabilities(network) ?: return "offline"
      when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
        else -> "connected"
      }
    }.getOrDefault("unknown")
  }

  fun isOnline(context: Context): Boolean = currentNetworkSummary(context) != "offline"

  private fun createNotificationChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    val channels = listOf(
      NotificationChannel(
        CHANNEL_SECURITY,
        "Joy Shield Security Alerts",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply { description = "Threat intelligence update signals and critical advisories" },
      NotificationChannel(
        CHANNEL_UPDATE,
        "Browser & Engine Updates",
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply { description = "New Joy Browser releases and version advisories" },
      NotificationChannel(
        CHANNEL_SYSTEM,
        "System Announcements",
        NotificationManager.IMPORTANCE_LOW,
      ).apply { description = "Service maintenance notices and release announcements" },
      NotificationChannel(
        CHANNEL_ACCOUNT,
        "Joy Cloud Account",
        NotificationManager.IMPORTANCE_LOW,
      ).apply { description = "Optional cloud sync account status notifications" },
    )
    manager.createNotificationChannels(channels)
  }
}
