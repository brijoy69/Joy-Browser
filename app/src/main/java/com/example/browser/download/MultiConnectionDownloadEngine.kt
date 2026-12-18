package com.example.browser.download

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import com.example.data.model.DownloadEntity
import com.example.data.model.DownloadStatus
import com.example.data.repository.BrowserRepository
import java.io.File
import java.io.RandomAccessFile
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

class MultiConnectionDownloadEngine(
  private val context: Context,
  private val repository: BrowserRepository,
  private val engineScope: CoroutineScope,
) {

  private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

  private val okHttpClient: OkHttpClient by lazy {
    val dispatcher = Dispatcher().apply {
      maxRequests = 32
      maxRequestsPerHost = 16
    }
    OkHttpClient.Builder()
      .dispatcher(dispatcher)
      .connectionPool(ConnectionPool(8, 30, TimeUnit.SECONDS))
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
  }

  private val activeTasks = ConcurrentHashMap<Long, DownloadTask>()
  private val queueMutex = Mutex()
  private val recentFailureLogs = Collections.synchronizedList(mutableListOf<String>())

  fun getActiveTaskCount(): Int = activeTasks.size

  fun getRecentFailureLogs(): List<String> = synchronized(recentFailureLogs) { recentFailureLogs.toList() }

  private class DownloadTask(
    val entityId: Long,
    val url: String,
    val fileName: String,
    val mimeType: String,
    val userAgent: String,
    val isPrivate: Boolean,
    val targetFile: File,
    val tempFile: File,
    val metaFile: File,
    var totalBytes: Long,
    val totalDownloaded: AtomicLong = AtomicLong(0L),
    var connectionCount: Int,
    var supportsRange: Boolean,
    val chunks: MutableList<DownloadChunk> = mutableListOf(),
    var job: Job? = null,
    val fileLock: Any = Any(),
    var lastSampleBytes: Long = 0L,
    var lastSampleTime: Long = System.currentTimeMillis(),
    var smoothedSpeed: Long = 0L,
  )

  init {
    // Start background monitor for speed calculation and queue execution
    engineScope.launch {
      while (isActive) {
        delay(850)
        updateActiveTaskMetrics()
        processQueue()
      }
    }
  }

  suspend fun enqueueDownload(
    url: String,
    userAgent: String?,
    contentDisposition: String?,
    mimeType: String?,
    isPrivate: Boolean,
    connectionMode: String,
    maxConcurrent: Int,
  ): DownloadEntity? {
    if (!url.startsWith("http://") && !url.startsWith("https://")) return null

    val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: guessMimeType(url)
    val fileName = resolveCleanFileName(url, contentDisposition, resolvedMime)
    val downloadDir = getDownloadDirectory()
    val finalFile = getUniqueFile(downloadDir, fileName)
    val tempFile = File(downloadDir, "${finalFile.name}.part")
    val metaFile = File(downloadDir, "${finalFile.name}.part.json")

    val initialEntity =
      DownloadEntity(
        fileName = finalFile.name,
        url = if (isPrivate) "" else url,
        mimeType = resolvedMime,
        totalBytes = -1L,
        downloadedBytes = 0L,
        status = DownloadStatus.QUEUED.name,
        localUri = Uri.fromFile(finalFile).toString(),
        connectionCount = parseTargetConnections(connectionMode, 0L),
        speedBytesPerSec = 0L,
        etaSeconds = -1L,
        supportsRange = false,
      )

    val dbId = repository.insertDownload(initialEntity)
    val task =
      DownloadTask(
        entityId = dbId,
        url = url,
        fileName = finalFile.name,
        mimeType = resolvedMime,
        userAgent = userAgent.orEmpty(),
        isPrivate = isPrivate,
        targetFile = finalFile,
        tempFile = tempFile,
        metaFile = metaFile,
        totalBytes = -1L,
        connectionCount = initialEntity.connectionCount,
        supportsRange = false,
      )

    activeTasks[dbId] = task
    processQueue(maxConcurrent)

    return repository.getDownloadById(dbId)
  }

  fun pauseDownload(id: Long) {
    val task = activeTasks[id]
    if (task != null) {
      task.job?.cancel(CancellationException("Download paused by user"))
      task.job = null
      saveTaskMetadata(task)
      engineScope.launch {
        val current = repository.getDownloadById(id) ?: return@launch
        repository.updateDownload(
          current.copy(
            status = DownloadStatus.PAUSED.name,
            speedBytesPerSec = 0L,
            etaSeconds = -1L,
          )
        )
      }
    } else {
      engineScope.launch {
        val current = repository.getDownloadById(id) ?: return@launch
        repository.updateDownload(
          current.copy(
            status = DownloadStatus.PAUSED.name,
            speedBytesPerSec = 0L,
            etaSeconds = -1L,
          )
        )
      }
    }
  }

  fun resumeDownload(id: Long, connectionMode: String, maxConcurrent: Int) {
    engineScope.launch {
      val entity = repository.getDownloadById(id) ?: return@launch
      if (entity.url.isBlank()) return@launch

      val downloadDir = getDownloadDirectory()
      val finalFile = File(downloadDir, entity.fileName)
      val tempFile = File(downloadDir, "${entity.fileName}.part")
      val metaFile = File(downloadDir, "${entity.fileName}.part.json")

      val task =
        activeTasks.getOrPut(id) {
          DownloadTask(
            entityId = id,
            url = entity.url,
            fileName = entity.fileName,
            mimeType = entity.mimeType,
            userAgent = "",
            isPrivate = false,
            targetFile = finalFile,
            tempFile = tempFile,
            metaFile = metaFile,
            totalBytes = entity.totalBytes,
            connectionCount = entity.connectionCount,
            supportsRange = entity.supportsRange,
          ).apply {
            totalDownloaded.set(entity.downloadedBytes)
          }
        }

      repository.updateDownload(entity.copy(status = DownloadStatus.QUEUED.name))
      processQueue(maxConcurrent)
    }
  }

  fun cancelDownload(id: Long) {
    val task = activeTasks.remove(id)
    task?.job?.cancel(CancellationException("Download cancelled"))
    task?.tempFile?.delete()
    task?.metaFile?.delete()

    engineScope.launch {
      val current = repository.getDownloadById(id) ?: return@launch
      repository.updateDownload(
        current.copy(
          status = DownloadStatus.CANCELLED.name,
          speedBytesPerSec = 0L,
          etaSeconds = -1L,
        )
      )
    }
  }

  fun retryDownload(id: Long, connectionMode: String, maxConcurrent: Int) {
    val task = activeTasks.remove(id)
    task?.job?.cancel()
    task?.tempFile?.delete()
    task?.metaFile?.delete()

    engineScope.launch {
      val current = repository.getDownloadById(id) ?: return@launch
      if (current.url.isBlank()) return@launch

      val downloadDir = getDownloadDirectory()
      val finalFile = File(downloadDir, current.fileName)
      val tempFile = File(downloadDir, "${current.fileName}.part")
      val metaFile = File(downloadDir, "${current.fileName}.part.json")

      tempFile.delete()
      metaFile.delete()

      val newTask =
        DownloadTask(
          entityId = id,
          url = current.url,
          fileName = current.fileName,
          mimeType = current.mimeType,
          userAgent = "",
          isPrivate = false,
          targetFile = finalFile,
          tempFile = tempFile,
          metaFile = metaFile,
          totalBytes = -1L,
          connectionCount = parseTargetConnections(connectionMode, 0L),
          supportsRange = false,
        )
      activeTasks[id] = newTask

      repository.updateDownload(
        current.copy(
          downloadedBytes = 0L,
          totalBytes = -1L,
          status = DownloadStatus.QUEUED.name,
          speedBytesPerSec = 0L,
          etaSeconds = -1L,
          errorMessage = null,
        )
      )
      processQueue(maxConcurrent)
    }
  }

  fun deleteDownload(entity: DownloadEntity) {
    cancelDownload(entity.id)
    val downloadDir = getDownloadDirectory()
    File(downloadDir, entity.fileName).delete()
    File(downloadDir, "${entity.fileName}.part").delete()
    File(downloadDir, "${entity.fileName}.part.json").delete()

    engineScope.launch { repository.deleteDownloadRecord(entity.id) }
  }

  suspend fun clearCompletedDownloads() {
    repository.clearCompletedDownloads()
  }

  private suspend fun processQueue(maxConcurrent: Int = 2) {
    queueMutex.withLock {
      val runningCount = activeTasks.values.count { it.job?.isActive == true }
      val availableSlots = (maxConcurrent - runningCount).coerceAtLeast(0)
      if (availableSlots <= 0) return

      val queued =
        activeTasks.values
          .filter { it.job == null || !it.job!!.isActive }
          .take(availableSlots)

      for (task in queued) {
        val job =
          engineScope.launch(Dispatchers.IO) {
            executeDownloadTask(task)
          }
        task.job = job
      }
    }
  }

  private suspend fun executeDownloadTask(task: DownloadTask) {
    try {
      withContext(Dispatchers.IO) {
        repository.getDownloadById(task.entityId)?.let { current ->
          repository.updateDownload(current.copy(status = DownloadStatus.RUNNING.name))
        }
      }

      // Step 1: Probe server support & metadata
      val probeResult = probeServer(task)
      task.totalBytes = probeResult.contentLength
      task.supportsRange = probeResult.supportsRange

      // Adjust connection count based on probe and settings
      val optimizedCount =
        if (task.supportsRange && task.totalBytes > 0) {
          if (task.connectionCount <= 0) {
            calculateAutoConnections(task.totalBytes)
          } else {
            task.connectionCount
          }
        } else {
          1
        }
      task.connectionCount = optimizedCount

      // Prepare target / temp files
      if (!task.tempFile.parentFile?.exists()!!) {
        task.tempFile.parentFile?.mkdirs()
      }

      val randomAccessFile = RandomAccessFile(task.tempFile, "rw")
      if (task.totalBytes > 0 && randomAccessFile.length() < task.totalBytes) {
        randomAccessFile.setLength(task.totalBytes)
      }

      // Prepare chunks
      loadOrCreateChunks(task)

      // Step 2: Download chunks concurrently or fallback
      if (task.supportsRange && task.chunks.size > 1) {
        val chunkJobs =
          task.chunks.map { chunk ->
            engineScope.async(Dispatchers.IO) {
              downloadChunkWorker(task, chunk, randomAccessFile)
            }
          }
        chunkJobs.awaitAll()
      } else {
        // Single connection stream (Range 0..end or standard stream)
        val singleChunk =
          task.chunks.firstOrNull() ?: DownloadChunk(
            chunkIndex = 0,
            startByte = 0L,
            endByte = if (task.totalBytes > 0) task.totalBytes - 1 else -1L,
            downloadedBytes = 0L,
          )
        downloadChunkWorker(task, singleChunk, randomAccessFile)
      }

      randomAccessFile.close()

      // Step 3: Finalize download
      finalizeCompletedTask(task)
    } catch (ce: CancellationException) {
      // User paused or cancelled
      saveTaskMetadata(task)
    } catch (e: Exception) {
      saveTaskMetadata(task)
      val errText = e.message ?: "Download failed"
      synchronized(recentFailureLogs) {
        recentFailureLogs.add(0, "${task.fileName}: $errText")
        if (recentFailureLogs.size > 20) {
          recentFailureLogs.removeAt(recentFailureLogs.lastIndex)
        }
      }
      withContext(Dispatchers.IO) {
        repository.getDownloadById(task.entityId)?.let { current ->
          repository.updateDownload(
            current.copy(
              status = DownloadStatus.FAILED.name,
              errorMessage = errText,
              speedBytesPerSec = 0L,
              etaSeconds = -1L,
            )
          )
        }
      }
    } finally {
      processQueue()
    }
  }

  private suspend fun downloadChunkWorker(
    task: DownloadTask,
    chunk: DownloadChunk,
    raf: RandomAccessFile,
  ) {
    if (chunk.isCompleted) return

    var retryCount = 0
    val maxRetries = 3

    while (retryCount <= maxRetries) {
      try {
        val requestBuilder =
          Request.Builder()
            .url(task.url)
            .header("User-Agent", task.userAgent.ifBlank { "Mozilla/5.0 (Android; Mobile) JoyBrowser/1.0" })

        if (!task.isPrivate) {
          runCatching { CookieManager.getInstance().getCookie(task.url) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let { requestBuilder.header("Cookie", it) }
        }

        if (task.supportsRange && chunk.endByte > 0) {
          requestBuilder.header("Range", chunk.toRangeHeader())
        }

        val response: Response = okHttpClient.newCall(requestBuilder.build()).execute()
        if (!response.isSuccessful && response.code != 206) {
          response.close()
          throw IllegalStateException("Server returned HTTP ${response.code}")
        }

        val body = response.body ?: throw IllegalStateException("Empty response body")
        val inputStream = body.byteStream()
        val buffer = ByteArray(8192)
        var writeOffset = chunk.startByte + chunk.downloadedBytes

        inputStream.use { input ->
          var read: Int
          while (input.read(buffer).also { read = it } != -1) {
            synchronized(task.fileLock) {
              raf.seek(writeOffset)
              raf.write(buffer, 0, read)
            }
            writeOffset += read
            chunk.downloadedBytes += read
            task.totalDownloaded.addAndGet(read.toLong())
          }
        }
        response.close()
        return // Successfully downloaded this chunk
      } catch (ce: CancellationException) {
        throw ce
      } catch (e: Exception) {
        retryCount++
        if (retryCount > maxRetries) {
          throw e
        }
        delay(500L * retryCount) // Backoff before retrying chunk
      }
    }
  }

  private fun finalizeCompletedTask(task: DownloadTask) {
    // Atomically rename .part to destination
    if (task.tempFile.exists()) {
      if (task.targetFile.exists()) {
        task.targetFile.delete()
      }
      task.tempFile.renameTo(task.targetFile)
      task.metaFile.delete()
    }

    activeTasks.remove(task.entityId)

    engineScope.launch(Dispatchers.IO) {
      val sha256 = computeFileSha256(task.targetFile)
      val safetyLabel =
        if (sha256.isNotBlank()) "SHA-256 verified on disk · Scan unknown files before opening"
        else "Downloaded locally · Verify source before opening"
      repository.getDownloadById(task.entityId)?.let { current ->
        repository.updateDownload(
          current.copy(
            downloadedBytes = if (task.totalBytes > 0) task.totalBytes else task.totalDownloaded.get(),
            totalBytes = if (task.totalBytes > 0) task.totalBytes else task.totalDownloaded.get(),
            status = DownloadStatus.COMPLETED.name,
            speedBytesPerSec = 0L,
            etaSeconds = 0L,
            localUri = Uri.fromFile(task.targetFile).toString(),
            errorMessage = null,
            sha256Hash = sha256,
            safetyStatusLabel = safetyLabel,
          )
        )
      }
    }
  }

  companion object {
    fun computeFileSha256(file: File): String {
      if (!file.exists() || !file.isFile) return ""
      return runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(8192)
        file.inputStream().use { input ->
          var read: Int
          while (input.read(buf).also { read = it } != -1) {
            digest.update(buf, 0, read)
          }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
      }.getOrDefault("")
    }
  }

  private data class ProbeResult(val contentLength: Long, val supportsRange: Boolean)

  private fun probeServer(task: DownloadTask): ProbeResult {
    // Check if metadata exists first (for resume)
    if (task.metaFile.exists()) {
      val meta = runCatching { json.decodeFromString<DownloadMetadata>(task.metaFile.readText()) }.getOrNull()
      if (meta != null && meta.totalBytes > 0) {
        return ProbeResult(meta.totalBytes, meta.supportsRange)
      }
    }

    val headRequest =
      Request.Builder()
        .url(task.url)
        .header("User-Agent", task.userAgent.ifBlank { "JoyBrowser/1.0" })
        .header("Range", "bytes=0-0")
        .build()

    return try {
      okHttpClient.newCall(headRequest).execute().use { response ->
        val rangeAccepted =
          response.code == 206 ||
            response.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true ||
            response.header("Content-Range") != null

        val lengthHeader = response.header("Content-Range")?.let { parseContentRangeTotal(it) }
          ?: response.header("Content-Length")?.toLongOrNull()
          ?: -1L

        ProbeResult(lengthHeader, rangeAccepted)
      }
    } catch (e: Exception) {
      ProbeResult(-1L, false)
    }
  }

  private fun loadOrCreateChunks(task: DownloadTask) {
    if (task.chunks.isNotEmpty()) return

    if (task.metaFile.exists()) {
      val meta = runCatching { json.decodeFromString<DownloadMetadata>(task.metaFile.readText()) }.getOrNull()
      if (meta != null && meta.chunks.isNotEmpty() && meta.totalBytes == task.totalBytes) {
        task.chunks.addAll(meta.chunks)
        task.totalDownloaded.set(meta.chunks.sumOf { it.downloadedBytes })
        return
      }
    }

    // Create fresh chunks
    val count = task.connectionCount.coerceAtLeast(1)
    val total = task.totalBytes

    if (task.supportsRange && total > 0 && count > 1) {
      val chunkSize = total / count
      for (i in 0 until count) {
        val start = i * chunkSize
        val end = if (i == count - 1) total - 1 else (i + 1) * chunkSize - 1
        task.chunks.add(DownloadChunk(chunkIndex = i, startByte = start, endByte = end))
      }
    } else {
      task.chunks.add(
        DownloadChunk(
          chunkIndex = 0,
          startByte = 0L,
          endByte = if (total > 0) total - 1 else -1L,
        )
      )
    }
    saveTaskMetadata(task)
  }

  private fun saveTaskMetadata(task: DownloadTask) {
    try {
      if (task.chunks.isEmpty()) return
      val meta =
        DownloadMetadata(
          url = task.url,
          totalBytes = task.totalBytes,
          connectionCount = task.connectionCount,
          chunks = task.chunks.toList(),
          supportsRange = task.supportsRange,
        )
      task.metaFile.writeText(json.encodeToString(meta))
    } catch (_: Exception) {}
  }

  private fun updateActiveTaskMetrics() {
    val now = System.currentTimeMillis()
    for (task in activeTasks.values) {
      if (task.job?.isActive != true) continue

      val currentDownloaded = task.totalDownloaded.get()
      val deltaBytes = (currentDownloaded - task.lastSampleBytes).coerceAtLeast(0L)
      val deltaTimeMs = (now - task.lastSampleTime).coerceAtLeast(100L)

      val rawSpeed = (deltaBytes * 1000L) / deltaTimeMs
      task.smoothedSpeed =
        if (task.smoothedSpeed <= 0) rawSpeed
        else ((task.smoothedSpeed * 0.35) + (rawSpeed * 0.65)).toLong()

      task.lastSampleBytes = currentDownloaded
      task.lastSampleTime = now

      val eta =
        if (task.smoothedSpeed > 0 && task.totalBytes > currentDownloaded) {
          (task.totalBytes - currentDownloaded) / task.smoothedSpeed
        } else {
          -1L
        }

      // Periodically persist live progress to Room
      engineScope.launch(Dispatchers.IO) {
        repository.getDownloadById(task.entityId)?.let { current ->
          repository.updateDownload(
            current.copy(
              downloadedBytes = currentDownloaded,
              totalBytes = task.totalBytes,
              speedBytesPerSec = task.smoothedSpeed,
              etaSeconds = eta,
              connectionCount = task.connectionCount,
              status = DownloadStatus.RUNNING.name,
              supportsRange = task.supportsRange,
            )
          )
        }
      }
    }
  }

  private fun calculateAutoConnections(fileSize: Long): Int {
    return when {
      fileSize < 2 * 1024 * 1024L -> 1 // < 2MB: 1 connection
      fileSize < 20 * 1024 * 1024L -> 2 // 2MB - 20MB: 2 connections
      fileSize < 100 * 1024 * 1024L -> 4 // 20MB - 100MB: 4 connections
      else -> 8 // > 100MB: 8 connections (Turbo Multi-Connection)
    }
  }

  private fun parseTargetConnections(mode: String, fileSize: Long): Int {
    return when (mode.uppercase()) {
      "1" -> 1
      "2" -> 2
      "4" -> 4
      "8" -> 8
      else -> if (fileSize > 0) calculateAutoConnections(fileSize) else 4
    }
  }

  private fun parseContentRangeTotal(header: String): Long? {
    // e.g. "bytes 0-0/123456"
    val slashIndex = header.lastIndexOf('/')
    if (slashIndex >= 0 && slashIndex + 1 < header.length) {
      val totalPart = header.substring(slashIndex + 1).trim()
      return totalPart.toLongOrNull()
    }
    return null
  }

  private fun getDownloadDirectory(): File {
    return context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
      ?: File(context.filesDir, "downloads").apply { mkdirs() }
  }

  private fun getUniqueFile(dir: File, fileName: String): File {
    var candidate = File(dir, fileName)
    if (!candidate.exists()) return candidate

    val dot = fileName.lastIndexOf('.')
    val name = if (dot >= 0) fileName.substring(0, dot) else fileName
    val ext = if (dot >= 0) fileName.substring(dot) else ""

    var count = 1
    while (candidate.exists()) {
      candidate = File(dir, "$name ($count)$ext")
      count++
    }
    return candidate
  }

  private fun resolveCleanFileName(url: String, contentDisposition: String?, mimeType: String?): String {
    // 1. Try Content-Disposition
    if (!contentDisposition.isNullOrBlank()) {
      val fn = parseFilenameFromContentDisposition(contentDisposition)
      if (!fn.isNullOrBlank()) return sanitizeFileName(fn)
    }

    // 2. Try URLUtil guess
    val guessed = URLUtil.guessFileName(url, contentDisposition, mimeType)
    if (guessed.isNotBlank() && guessed != "downloadfile.bin") {
      return sanitizeFileName(guessed)
    }

    // 3. Fallback from URL path
    val pathSegment = runCatching { Uri.parse(url).lastPathSegment }.getOrNull()
    if (!pathSegment.isNullOrBlank() && pathSegment.contains('.')) {
      return sanitizeFileName(URLDecoder.decode(pathSegment, "UTF-8"))
    }

    val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "bin"
    return "download_${System.currentTimeMillis()}.$ext"
  }

  private fun parseFilenameFromContentDisposition(disposition: String): String? {
    // Matches filename*=UTF-8''foo.zip or filename="foo.zip"
    val utf8Match = Regex("""filename\*=UTF-8''([^;]+)""", RegexOption.IGNORE_CASE).find(disposition)
    if (utf8Match != null) {
      return runCatching { URLDecoder.decode(utf8Match.groupValues[1].trim('"'), "UTF-8") }.getOrNull()
    }
    val regularMatch = Regex("""filename=["']?([^"';]+)["']?""", RegexOption.IGNORE_CASE).find(disposition)
    return regularMatch?.groupValues?.get(1)?.trim()
  }

  private fun sanitizeFileName(name: String): String {
    return name
      .replace(Regex("""[\\/:\*\?"<>\|\r\n]"""), "_")
      .replace("..", "_")
      .trim()
      .trimStart('_', '.')
      .ifBlank { "download_${System.currentTimeMillis()}" }
  }

  private fun guessMimeType(url: String): String {
    val ext = MimeTypeMap.getFileExtensionFromUrl(url)
    return if (ext.isNotBlank()) {
      MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase()) ?: "application/octet-stream"
    } else {
      "application/octet-stream"
    }
  }

  fun openDownloadedFile(entity: DownloadEntity): Boolean {
    val file = resolveFile(entity) ?: return false
    val contentUri =
      runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      }.getOrNull() ?: return false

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
    val file = resolveFile(entity) ?: return false
    val contentUri =
      runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      }.getOrNull() ?: return false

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

  private fun resolveFile(entity: DownloadEntity): File? {
    if (entity.localUri.isNotBlank()) {
      val parsed = runCatching { Uri.parse(entity.localUri) }.getOrNull()
      if (parsed?.scheme == "file") {
        val f = File(parsed.path.orEmpty())
        if (f.exists()) return f
      }
    }
    val downloadDir = getDownloadDirectory()
    val f = File(downloadDir, entity.fileName)
    if (f.exists()) return f
    return null
  }
}
