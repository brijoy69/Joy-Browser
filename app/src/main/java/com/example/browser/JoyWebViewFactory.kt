package com.example.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.ProfileStore
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.dns.AdBlocker
import com.example.dns.BlockedMimeHint
import com.example.dns.CosmeticFilterEngine
import com.example.security.joy_shield.SecurityBlockCategory
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

data class WebViewCallbacks(
  val onPageStarted: (tabId: String, url: String) -> Unit,
  val onPageFinished: (tabId: String, url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
  val onProgressChanged: (tabId: String, progress: Int) -> Unit,
  val onTitleReceived: (tabId: String, title: String) -> Unit,
  val onPageVisited: (tabId: String, title: String, url: String) -> Unit,
  val onPageError: (tabId: String, message: String) -> Unit,
  val onExternalLink: (url: String) -> Unit,
  val onLongPressLink: (url: String, isPrivate: Boolean) -> Unit,
  val onDownloadRequested: (url: String, userAgent: String, contentDisposition: String, mimeType: String, isPrivate: Boolean) -> Unit,
  val onFileChooser: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams) -> Boolean,
  val onRendererGone: (tabId: String, didCrash: Boolean) -> Unit,
  val onAdBlocked: (tabId: String, delta: Int) -> Unit,
  val onPopupBlocked: (tabId: String, blockedUrl: String) -> Unit,
  val onShowCustomView: (tabId: String, view: android.view.View, callback: WebChromeClient.CustomViewCallback) -> Unit,
  val onHideCustomView: (tabId: String) -> Unit,
  val onTrackerBlocked: (tabId: String, host: String, isPrivate: Boolean) -> Unit = { _, _, _ -> },
  val onNotificationBlocked: (tabId: String, host: String, isPrivate: Boolean) -> Unit = { _, _, _ -> },
  val onRedirectBlocked: (tabId: String, url: String, isPrivate: Boolean) -> Unit = { _, _, _ -> },
  val onShouldBlockMainNavigation: (tabId: String, url: String, isPrivate: Boolean) -> Boolean = { _, _, _ -> false },
  val onCriticalSslError: (tabId: String, url: String, detail: String, isPrivate: Boolean) -> Unit = { _, _, _, _ -> },
  val onConsoleMessage: (level: String, message: String, isPrivate: Boolean) -> Unit = { _, _, _ -> },
  val onFailedResource: (url: String, detail: String, isPrivate: Boolean) -> Unit = { _, _, _ -> },
  val onRedirectHop: (fromUrl: String, toUrl: String, isPrivate: Boolean) -> Unit = { _, _, _ -> },
  val onPageTimingMeasured: (url: String, loadMs: Long, domReadyMs: Long, isPrivate: Boolean) -> Unit = { _, _, _, _ -> },
)

object JoyWebViewFactory {

  // 1x1 transparent GIF for blocked tracking pixels & banner images
  private val TRANSPARENT_GIF =
    byteArrayOf(
      0x47, 0x49, 0x46, 0x38, 0x39, 0x61, 0x01, 0x00, 0x01, 0x00,
      0x80.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0xFF.toByte(), 0xFF.toByte(),
      0xFF.toByte(), 0x21, 0xF9.toByte(), 0x04, 0x01, 0x00, 0x00, 0x00, 0x00,
      0x2C, 0x00, 0x00, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00, 0x02, 0x01,
      0x44, 0x00, 0x3B,
    )

  private fun buildEmptyResponse(hint: BlockedMimeHint): WebResourceResponse {
    val headers = mapOf("Access-Control-Allow-Origin" to "*")
    return when (hint) {
      BlockedMimeHint.SCRIPT ->
        WebResourceResponse(
          "application/javascript",
          "utf-8",
          200,
          "OK",
          headers,
          ByteArrayInputStream("/* Joy Shield blocked */".toByteArray()),
        )
      BlockedMimeHint.STYLE ->
        WebResourceResponse(
          "text/css",
          "utf-8",
          200,
          "OK",
          headers,
          ByteArrayInputStream(ByteArray(0)),
        )
      BlockedMimeHint.HTML ->
        WebResourceResponse(
          "text/html",
          "utf-8",
          200,
          "OK",
          headers,
          ByteArrayInputStream("<!doctype html><html><body></body></html>".toByteArray()),
        )
      BlockedMimeHint.IMAGE ->
        WebResourceResponse(
          "image/gif",
          null,
          200,
          "OK",
          headers,
          ByteArrayInputStream(TRANSPARENT_GIF),
        )
      BlockedMimeHint.JSON ->
        WebResourceResponse(
          "application/json",
          "utf-8",
          200,
          "OK",
          headers,
          ByteArrayInputStream("{}".toByteArray()),
        )
      BlockedMimeHint.OTHER ->
        WebResourceResponse(
          "text/plain",
          "utf-8",
          200,
          "OK",
          headers,
          ByteArrayInputStream(ByteArray(0)),
        )
    }
  }

  private class JoyShieldJsBridge(
    private val onBlocked: (Int) -> Unit,
    private val onPopup: (String) -> Unit,
    private val onNotification: (String) -> Unit,
  ) {
    @JavascriptInterface
    fun onBlockedElements(count: Int) {
      if (count in 1..50) {
        onBlocked(count)
      }
    }

    @JavascriptInterface
    fun onPopupBlocked(url: String?) {
      onPopup(url.orEmpty())
    }

    @JavascriptInterface
    fun onNotificationBlocked(host: String?) {
      onNotification(host.orEmpty())
    }
  }

  @SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
  fun createWebView(
    context: Context,
    tab: BrowserTab,
    adBlocker: AdBlocker,
    adBlockEnabledProvider: () -> Boolean,
    aggressiveAdBlockProvider: () -> Boolean,
    strictMaxModeProvider: () -> Boolean,
    blockPopupsProvider: () -> Boolean,
    antiTrackerProvider: () -> Boolean = { true },
    antiRedirectProvider: () -> Boolean = { true },
    notificationProtectionProvider: () -> Boolean = { true },
    notificationAllowedSitesProvider: () -> Set<String> = { emptySet() },
    thirdPartyScriptRestrictionProvider: () -> Boolean = { false },
    enhancedFingerprintingProvider: () -> Boolean = { false },
    customBlocklistProvider: () -> Set<String>,
    allowlistProvider: () -> Set<String>,
    aiBlocklistProvider: () -> Set<String>,
    aiSelectorsProvider: () -> Set<String>,
    thirdPartyCookiesProvider: () -> Boolean,
    textZoomProvider: () -> Int,
    darkWebContentProvider: () -> Boolean,
    dataSaverProvider: () -> Boolean = { false },
    backgroundAudioProvider: () -> Boolean = { true },
    callbacks: WebViewCallbacks,
  ): WebView {
    val webView = WebView(context)

    if (tab.isPrivate && WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
      runCatching {
        val profile = ProfileStore.getInstance().getOrCreateProfile(PrivateSessionCleanup.PRIVATE_PROFILE_NAME)
        WebViewCompat.setProfile(webView, profile.name)
        profile.cookieManager.setAcceptCookie(true)
        profile.cookieManager.setAcceptThirdPartyCookies(webView, false)
      }
    } else {
      val cm = CookieManager.getInstance()
      cm.setAcceptCookie(true)
      cm.setAcceptThirdPartyCookies(webView, !tab.isPrivate && thirdPartyCookiesProvider())
    }

    webView.settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = true
      javaScriptCanOpenWindowsAutomatically = false
      setSupportMultipleWindows(false)
      useWideViewPort = true
      loadWithOverviewMode = true
      setSupportZoom(true)
      builtInZoomControls = true
      displayZoomControls = false
      allowFileAccess = false
      allowContentAccess = false
      @Suppress("DEPRECATION")
      allowFileAccessFromFileURLs = false
      @Suppress("DEPRECATION")
      allowUniversalAccessFromFileURLs = false
      mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
      textZoom = textZoomProvider()
      val isDataSaver = dataSaverProvider()
      loadsImagesAutomatically = !isDataSaver
      blockNetworkImage = isDataSaver
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        offscreenPreRaster = false
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        safeBrowsingEnabled = true
      }
      if (tab.isPrivate) {
        @Suppress("DEPRECATION")
        saveFormData = false
        cacheMode = WebSettings.LOAD_NO_CACHE
        setGeolocationEnabled(false)
      } else {
        cacheMode = WebSettings.LOAD_DEFAULT
      }
      setNeedInitialFocus(false)
      mediaPlaybackRequiresUserGesture = !backgroundAudioProvider()
      userAgentString =
        if (tab.desktopMode) {
          "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        } else {
          WebSettings.getDefaultUserAgent(context)
        }
    }

    webView.setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
    }

    applyDarkModeIfSupported(webView, tab.isPrivate || darkWebContentProvider())

    val currentPageHost = AtomicReference(runCatching { Uri.parse(tab.url).host }.getOrNull())
    val lastNavUrl = AtomicReference(tab.url)
    val pageStartMs = AtomicLong(0L)

    webView.addJavascriptInterface(
      JoyShieldJsBridge(
        onBlocked = { delta ->
          if (adBlockEnabledProvider() && !adBlocker.isSiteAllowlisted(currentPageHost.get(), allowlistProvider())) {
            adBlocker.recordCosmeticBlocks(delta)
            callbacks.onAdBlocked(tab.id, delta)
          }
        },
        onPopup = { blockedUrl ->
          val host = currentPageHost.get().orEmpty()
          if (!adBlocker.isSiteAllowlisted(host, allowlistProvider())) {
            callbacks.onPopupBlocked(tab.id, blockedUrl)
          }
        },
        onNotification = { host ->
          val pageHost = host.ifBlank { currentPageHost.get().orEmpty() }
          callbacks.onNotificationBlocked(tab.id, pageHost, tab.isPrivate)
        },
      ),
      "JoyShieldBridge",
    )

    fun injectCosmeticShieldIfActive(targetView: WebView?) {
      if (targetView == null) return
      val pageHost = currentPageHost.get()
      val isAllowlisted = adBlocker.isSiteAllowlisted(pageHost, allowlistProvider())
      val isNotifAllowed = adBlocker.isSiteAllowlisted(pageHost, notificationAllowedSitesProvider())
      if (!adBlockEnabledProvider() && !notificationProtectionProvider()) return
      if (isAllowlisted && isNotifAllowed) return
      val domainSelectors =
        aiBlocklistProvider()
          .take(40)
          .flatMap { dom -> listOf("iframe[src*=\"$dom\"]", "a[href*=\"$dom\"]") }
      val script =
        CosmeticFilterEngine.buildShieldScript(
          aggressiveMode = !isAllowlisted && adBlockEnabledProvider() && aggressiveAdBlockProvider(),
          strictMaxMode = !isAllowlisted && adBlockEnabledProvider() && strictMaxModeProvider(),
          blockPopups = !isAllowlisted && adBlockEnabledProvider() && blockPopupsProvider(),
          aiSelectors = if (!isAllowlisted && adBlockEnabledProvider()) aiSelectorsProvider() + domainSelectors else emptySet(),
          notificationProtection = notificationProtectionProvider(),
          notificationAllowed = isNotifAllowed,
          fingerprintingProtection = !isAllowlisted && enhancedFingerprintingProvider(),
        )
      targetView.evaluateJavascript(script, null)
    }

    webView.webViewClient =
      object : WebViewClient() {
        override fun shouldInterceptRequest(
          view: WebView?,
          request: WebResourceRequest?,
        ): WebResourceResponse? {
          val reqUrl = request?.url ?: return null
          val reqHost = reqUrl.host
          val pageHost =
            currentPageHost.get()
              ?: request.requestHeaders?.get("Referer")?.let { ref -> runCatching { Uri.parse(ref).host }.getOrNull() }
          val decision =
            adBlocker.evaluateSubresource(
              urlString = reqUrl.toString(),
              requestHost = reqHost,
              pageHost = pageHost,
              isMainFrame = request.isForMainFrame,
              enabled = adBlockEnabledProvider(),
              aggressiveMode = aggressiveAdBlockProvider(),
              strictMaxMode = strictMaxModeProvider(),
              antiTrackerEnabled = antiTrackerProvider(),
              thirdPartyScriptRestriction = thirdPartyScriptRestrictionProvider(),
              customBlocklist = customBlocklistProvider(),
              allowlist = allowlistProvider(),
              aiBlocklist = aiBlocklistProvider(),
            )
          if (decision.blocked) {
            if (decision.blockCategory == SecurityBlockCategory.TRACKER) {
              callbacks.onTrackerBlocked(tab.id, reqHost.orEmpty(), tab.isPrivate)
            } else {
              callbacks.onAdBlocked(tab.id, 1)
            }
            return buildEmptyResponse(decision.mimeHint)
          }
          return super.shouldInterceptRequest(view, request)
        }

        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
          val uri = request?.url ?: return false
          val scheme = uri.scheme?.lowercase() ?: return false
          val urlString = uri.toString()
          val pageHost = currentPageHost.get()

          if (scheme == "http" || scheme == "https") {
            val prevUrl = lastNavUrl.get().orEmpty()
            if (request.isRedirect && prevUrl.isNotBlank() && prevUrl != urlString) {
              callbacks.onRedirectHop(prevUrl, urlString, tab.isPrivate)
            }
            lastNavUrl.set(urlString)

            if (request.isForMainFrame && callbacks.onShouldBlockMainNavigation(tab.id, urlString, tab.isPrivate)) {
              return true
            }

            val blockNav =
              adBlocker.shouldBlockNavigation(
                urlString = urlString,
                requestHost = uri.host,
                pageHost = pageHost,
                enabled = adBlockEnabledProvider(),
                blockPopups = blockPopupsProvider() || antiRedirectProvider(),
                strictMaxMode = strictMaxModeProvider(),
                hasUserGesture = request.hasGesture(),
                isRedirect = request.isRedirect,
                customBlocklist = customBlocklistProvider(),
                allowlist = allowlistProvider(),
                aiBlocklist = aiBlocklistProvider(),
              )
            if (blockNav) {
              callbacks.onAdBlocked(tab.id, 1)
              if (request.isRedirect) {
                callbacks.onRedirectBlocked(tab.id, urlString, tab.isPrivate)
              } else {
                callbacks.onPopupBlocked(tab.id, urlString)
              }
              return true
            }
            return false
          }

          if (urlString == "about:blank") return false

          if (scheme == "file" || scheme == "javascript" || scheme == "data" || scheme == "about") {
            return true
          }

          // Block unsolicited intent:// or market:// ad hijacks triggered without a user tap (or store ad redirects in strict max mode)
          val lowerScheme = scheme.lowercase()
          val isStoreOrAdIntent =
            strictMaxModeProvider() &&
              (lowerScheme == "market" || (lowerScheme == "intent" && urlString.contains("market", ignoreCase = true)))
          if (adBlockEnabledProvider() &&
            (blockPopupsProvider() || antiRedirectProvider()) &&
            !adBlocker.isSiteAllowlisted(pageHost, allowlistProvider()) &&
            (!request.hasGesture() || isStoreOrAdIntent)
          ) {
            adBlocker.recordCosmeticBlocks(1)
            callbacks.onAdBlocked(tab.id, 1)
            callbacks.onPopupBlocked(tab.id, urlString)
            return true
          }

          callbacks.onExternalLink(urlString)
          return true
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
          val safeUrl = url ?: return
          pageStartMs.set(System.currentTimeMillis())
          lastNavUrl.set(safeUrl)
          currentPageHost.set(runCatching { Uri.parse(safeUrl).host }.getOrNull())
          callbacks.onPageStarted(tab.id, safeUrl)
          injectCosmeticShieldIfActive(view)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
          val safeUrl = url ?: return
          if (safeUrl == "about:blank") return
          currentPageHost.set(runCatching { Uri.parse(safeUrl).host }.getOrNull())
          injectCosmeticShieldIfActive(view)
          val loadElapsed =
            pageStartMs.get().let { started ->
              if (started > 0L) (System.currentTimeMillis() - started).coerceAtLeast(1L) else 0L
            }
          if (view != null) {
            view.evaluateJavascript(
              "(function(){try{var t=performance.timing;if(t&&t.navigationStart>0&&t.domContentLoadedEventEnd>0){return String(t.domContentLoadedEventEnd-t.navigationStart);}return '0';}catch(e){return '0';}})()",
            ) { raw ->
              val domReady = raw?.trim('"', ' ')?.toLongOrNull() ?: 0L
              callbacks.onPageTimingMeasured(safeUrl, loadElapsed, domReady, tab.isPrivate)
            }
          }
          val title = view?.title?.takeIf { it.isNotBlank() } ?: safeUrl
          callbacks.onPageFinished(
            tab.id,
            safeUrl,
            title,
            view?.canGoBack() ?: false,
            view?.canGoForward() ?: false,
          )
          if (!tab.isPrivate) {
            callbacks.onPageVisited(tab.id, title, safeUrl)
          }
        }

        override fun onReceivedError(
          view: WebView?,
          request: WebResourceRequest?,
          error: WebResourceError?,
        ) {
          val desc = error?.description?.toString() ?: "Failed to load"
          if (request?.isForMainFrame == true) {
            if (desc.contains("ERR_ABORTED", ignoreCase = true)) return
            callbacks.onPageError(tab.id, desc)
          } else if (request != null) {
            callbacks.onFailedResource(request.url.toString(), desc, tab.isPrivate)
          }
        }

        override fun onReceivedHttpError(
          view: WebView?,
          request: WebResourceRequest?,
          errorResponse: WebResourceResponse?,
        ) {
          if (request != null && errorResponse != null && errorResponse.statusCode >= 400) {
            callbacks.onFailedResource(
              request.url.toString(),
              "HTTP ${errorResponse.statusCode}",
              tab.isPrivate,
            )
          }
        }

        override fun onReceivedSslError(
          view: WebView?,
          handler: SslErrorHandler?,
          error: SslError?,
        ) {
          // Strict security: never bypass SSL certificate errors
          handler?.cancel()
          val failedUrl = error?.url ?: view?.url ?: ""
          val detail =
            when (error?.primaryError) {
              SslError.SSL_EXPIRED -> "SSL certificate expired"
              SslError.SSL_IDMISMATCH -> "Hostname mismatch on SSL certificate"
              SslError.SSL_UNTRUSTED -> "Untrusted certificate authority"
              SslError.SSL_NOTYETVALID -> "Certificate validity date is in the future"
              else -> "SSL Certificate validation failed"
            }
          callbacks.onCriticalSslError(tab.id, failedUrl, detail, tab.isPrivate)
        }

        override fun onRenderProcessGone(
          view: WebView?,
          detail: RenderProcessGoneDetail?,
        ): Boolean {
          callbacks.onRendererGone(tab.id, detail?.didCrash() ?: false)
          return true
        }
      }

    webView.webChromeClient =
      object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
          callbacks.onProgressChanged(tab.id, newProgress)
          if (newProgress in 15..25 || newProgress in 45..55 || newProgress >= 90) {
            injectCosmeticShieldIfActive(view)
          }
        }

        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
          if (consoleMessage != null &&
            (consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR ||
              consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.WARNING)
          ) {
            callbacks.onConsoleMessage(
              consoleMessage.messageLevel().name,
              consoleMessage.message().orEmpty(),
              tab.isPrivate,
            )
          }
          return false
        }

        override fun onShowCustomView(view: android.view.View?, callback: CustomViewCallback?) {
          if (view != null && callback != null) {
            callbacks.onShowCustomView(tab.id, view, callback)
          }
        }

        override fun onHideCustomView() {
          callbacks.onHideCustomView(tab.id)
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
          if (!title.isNullOrBlank()) {
            callbacks.onTitleReceived(tab.id, title)
          }
        }

        override fun onShowFileChooser(
          webView: WebView?,
          filePathCallback: ValueCallback<Array<Uri>>?,
          fileChooserParams: FileChooserParams?,
        ): Boolean {
          if (filePathCallback == null || fileChooserParams == null) return false
          return callbacks.onFileChooser(filePathCallback, fileChooserParams)
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
          // Strict least-privilege: deny sensitive hardware capture prompts silently
          request?.deny()
        }
      }

    webView.setDownloadListener(
      DownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
        callbacks.onDownloadRequested(
          url,
          userAgent ?: "",
          contentDisposition ?: "",
          mimetype ?: "application/octet-stream",
          tab.isPrivate,
        )
      }
    )

    webView.setOnLongClickListener { view ->
      val hit = (view as? WebView)?.hitTestResult
      if (hit != null &&
        (hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
          hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE)
      ) {
        val extra = hit.extra
        if (!extra.isNullOrBlank() && (extra.startsWith("http://") || extra.startsWith("https://"))) {
          callbacks.onLongPressLink(extra, tab.isPrivate)
          return@setOnLongClickListener true
        }
      }
      false
    }

    return webView
  }

  fun applyDarkModeIfSupported(webView: WebView, enableDark: Boolean) {
    if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
      runCatching {
        WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, enableDark)
      }
    }
  }

  fun disposeWebView(webView: WebView) {
    runCatching {
      webView.stopLoading()
      webView.onPause()
      webView.clearCache(false)
      webView.removeJavascriptInterface("JoyShieldBridge")
      webView.webChromeClient = null
      webView.setDownloadListener(null)
      webView.setOnLongClickListener(null)
      (webView.parent as? android.view.ViewGroup)?.removeView(webView)
      webView.removeAllViews()
      webView.destroy()
    }
  }
}
