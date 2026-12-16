package com.example.browser.download

import kotlinx.serialization.Serializable

@Serializable
data class DownloadChunk(
  val chunkIndex: Int,
  val startByte: Long,
  val endByte: Long,
  var downloadedBytes: Long = 0L,
) {
  val totalChunkBytes: Long get() = (endByte - startByte + 1).coerceAtLeast(0L)
  val isCompleted: Boolean get() = downloadedBytes >= totalChunkBytes

  fun toRangeHeader(): String {
    val currentStart = startByte + downloadedBytes
    return "bytes=$currentStart-$endByte"
  }
}

@Serializable
data class DownloadMetadata(
  val url: String,
  val totalBytes: Long,
  val connectionCount: Int,
  val chunks: List<DownloadChunk>,
  val supportsRange: Boolean,
  val lastModified: String? = null,
  val eTag: String? = null,
)
