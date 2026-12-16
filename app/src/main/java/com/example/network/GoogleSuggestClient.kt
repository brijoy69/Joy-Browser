package com.example.network

import android.net.Uri
import com.example.dns.DohResolver
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray

class GoogleSuggestClient(dohResolver: DohResolver) {

  private val client =
    dohResolver.sharedClientBuilder()
      .dns(dohResolver.okHttpDns)
      .connectTimeout(3, TimeUnit.SECONDS)
      .readTimeout(3, TimeUnit.SECONDS)
      .build()

  suspend fun fetchSuggestions(query: String): List<String> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim()
      if (trimmed.length < 2) return@withContext emptyList()
      if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return@withContext emptyList()

      val url =
        "https://suggestqueries.google.com/complete/search?client=firefox&q=${Uri.encode(trimmed)}"
      runCatching {
        val req = Request.Builder().url(url).build()
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@withContext emptyList()
          val body = resp.body?.string() ?: return@withContext emptyList()
          val root = JSONArray(body)
          val arr = root.optJSONArray(1) ?: return@withContext emptyList()
          buildList {
            for (i in 0 until minOf(arr.length(), 6)) {
              val item = arr.optString(i)
              if (item.isNotBlank()) add(item)
            }
          }
        }
      }.getOrDefault(emptyList())
    }
}
