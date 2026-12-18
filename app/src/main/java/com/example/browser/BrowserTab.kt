package com.example.browser

import java.util.UUID

data class BrowserTab(
  val id: String = UUID.randomUUID().toString(),
  val url: String = "joy://home",
  val title: String = "New Tab",
  val isPrivate: Boolean = false,
  val isLoading: Boolean = false,
  val progress: Int = 0,
  val canGoBack: Boolean = false,
  val canGoForward: Boolean = false,
  val isSecureHttps: Boolean = false,
  val desktopMode: Boolean = false,
  val errorMessage: String? = null,
  val blockedAdsCount: Int = 0,
  val isHibernated: Boolean = false,
  val lastActiveAt: Long = System.currentTimeMillis(),
  val groupTag: String = "General",
) {
  val isHomePage: Boolean
    get() = url == "joy://home" || url.isBlank()
}

data class ClosedTabRecord(
  val url: String,
  val title: String,
  val isPrivate: Boolean = false,
  val closedAt: Long = System.currentTimeMillis(),
)

data class PendingExternalLink(
  val url: String,
  val displayLabel: String,
)

data class PendingContextLink(
  val url: String,
  val isPrivateOrigin: Boolean,
)

data class PendingPrivateDownloadNotice(
  val fileName: String,
)
