package com.example.browser

import android.content.Context
import android.util.Log
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewFeature
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

object PrivateSessionCleanup {

  const val PRIVATE_PROFILE_NAME = "joy_private"

  fun isMultiProfileIsolationSupported(): Boolean {
    return runCatching {
      WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
    }.getOrDefault(false)
  }

  suspend fun destroyAndWipePrivateSession(
    context: Context,
    privateWebViews: List<WebView>,
  ): Boolean =
    withContext(Dispatchers.Main) {
      // 1. Stop loading and destroy every private WebView instance first
      for (wv in privateWebViews) {
        runCatching {
          wv.stopLoading()
          wv.loadUrl("about:blank")
          wv.clearHistory()
          wv.clearFormData()
          wv.clearCache(true)
        }
        JoyWebViewFactory.disposeWebView(wv)
      }

      // 2. Wipe isolated Multi-Profile data if supported
      if (isMultiProfileIsolationSupported()) {
        val store = runCatching { ProfileStore.getInstance() }.getOrNull()
        val profile = runCatching { store?.getProfile(PRIVATE_PROFILE_NAME) }.getOrNull()

        if (profile != null) {
          suspendCancellableCoroutine { cont ->
            runCatching {
              profile.cookieManager.removeAllCookies {
                profile.cookieManager.flush()
                if (cont.isActive) cont.resume(Unit)
              }
            }.onFailure {
              if (cont.isActive) cont.resume(Unit)
            }
          }
          runCatching {
            profile.webStorage.deleteAllData()
            profile.geolocationPermissions.clearAll()
          }
        }

        val deleted = runCatching { store?.deleteProfile(PRIVATE_PROFILE_NAME) ?: false }.getOrDefault(false)
        Log.d("PrivateCleanup", "Deleted private WebView profile=$deleted")
        return@withContext true
      } else {
        // Fallback cleanup when MULTI_PROFILE is unavailable on older system WebView
        suspendCancellableCoroutine { cont ->
          runCatching {
            CookieManager.getInstance().removeSessionCookies {
              CookieManager.getInstance().flush()
              if (cont.isActive) cont.resume(Unit)
            }
          }.onFailure {
            if (cont.isActive) cont.resume(Unit)
          }
        }
        runCatching {
          WebStorage.getInstance().deleteAllData()
          WebViewDatabase.getInstance(context).clearHttpAuthUsernamePassword()
        }
        return@withContext true
      }
    }
}
