package com.example.browser

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import com.example.data.model.DownloadEntity
import com.example.data.model.DownloadStatus
import java.io.File

class AndroidDownloadHelper(private val context: Context) {

  private val downloadManager =
    context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

  fun enqueueDownload(
    url: String,
    userAgent: String?,
    contentDisposition: String?,
    mimeType: String?,
    isPrivate: Boolean,
  ): DownloadEntity? {
    if (!url.startsWith("http://") && !url.startsWith("https://")) return null

    val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
    val fileName =
      URLUtil.guessFileName(url, contentDisposition, resolvedMime)
        .ifBlank { "download_${System.currentTimeMillis()}" }

    val request =
      DownloadManager.Request(Uri.parse(url)).apply {
        setTitle(fileName)
        setDescription(if (isPrivate) "Joy Browser Private Download" else "Downloading via Joy Browser")
        setMimeType(resolvedMime)
        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
        if (!isPrivate) {
          val cookies = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
          if (!cookies.isNullOrBlank()) {
            addRequestHeader("Cookie", cookies)
          }
        }
        if (!userAgent.isNullOrBlank()) {
          addRequestHeader("User-Agent", userAgent)
        }
      }

    val sysId = runCatching { downloadManager.enqueue(request) }.getOrDefault(-1L)
    if (sysId <= 0L) return null

    return DownloadEntity(
      systemDownloadId = sysId,
      fileName = fileName,
      url = if (isPrivate) "" else url, // Do not persist private download URLs
      mimeType = resolvedMime,
      totalBytes = -1L,
      downloadedBytes = 0L,
      status = DownloadStatus.RUNNING.name,
      localUri = "",
    )
  }

  fun querySystemDownload(entity: DownloadEntity): DownloadEntity {
    if (entity.systemDownloadId <= 0L) return entity
    val query = DownloadManager.Query().setFilterById(entity.systemDownloadId)
    downloadManager.query(query)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
        val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
        val soFarIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
        val uriIdx = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)

        val sysStatus = if (statusIdx >= 0) cursor.getInt(statusIdx) else DownloadManager.STATUS_RUNNING
        val totalBytes = if (totalIdx >= 0) cursor.getLong(totalIdx) else entity.totalBytes
        val downloadedBytes = if (soFarIdx >= 0) cursor.getLong(soFarIdx) else entity.downloadedBytes
        val localUri = if (uriIdx >= 0) cursor.getString(uriIdx) ?: entity.localUri else entity.localUri

        val mappedStatus =
          when (sysStatus) {
            DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.COMPLETED.name
            DownloadManager.STATUS_FAILED -> DownloadStatus.FAILED.name
            DownloadManager.STATUS_PAUSED -> DownloadStatus.PAUSED.name
            else -> DownloadStatus.RUNNING.name
          }

        return entity.copy(
          totalBytes = totalBytes,
          downloadedBytes = downloadedBytes,
          status = mappedStatus,
          localUri = localUri,
        )
      }
    }
    return entity
  }

  fun cancelSystemDownload(systemDownloadId: Long) {
    if (systemDownloadId > 0L) {
      runCatching { downloadManager.remove(systemDownloadId) }
    }
  }

  fun openDownloadedFile(entity: DownloadEntity): Boolean {
    val contentUri = resolveAccessibleUri(entity) ?: return false
    val intent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(contentUri, entity.mimeType.ifBlank { "*/*" })
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  fun shareDownloadedFile(entity: DownloadEntity): Boolean {
    val contentUri = resolveAccessibleUri(entity) ?: return false
    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = entity.mimeType.ifBlank { "*/*" }
        putExtra(Intent.EXTRA_STREAM, contentUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    val chooser =
      Intent.createChooser(shareIntent, "Share ${entity.fileName}").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
      context.startActivity(chooser)
      true
    }.getOrDefault(false)
  }

  private fun resolveAccessibleUri(entity: DownloadEntity): Uri? {
    if (entity.systemDownloadId > 0L) {
      val dmUri = runCatching { downloadManager.getUriForDownloadedFile(entity.systemDownloadId) }.getOrNull()
      if (dmUri != null) return dmUri
    }
    if (entity.localUri.startsWith("file://")) {
      val path = Uri.parse(entity.localUri).path ?: return null
      val file = File(path)
      if (file.exists()) {
        return runCatching {
          FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
      }
    }
    return null
  }
}
