package com.example.dns

import android.util.Log
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class DnsProxyStatus(
  val isDohEnabled: Boolean = true,
  val isWebViewProxyActive: Boolean = false,
  val activeProviderName: String = "Cloudflare",
  val detailMessage: String = "DoH active",
)

class LocalDohProxy(
  private val dohResolver: DohResolver,
  private val adBlocker: AdBlocker,
) {
  private var scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val proxyExecutor by lazy {
    Executors.newSingleThreadExecutor { runnable ->
      Thread(runnable, "joy-doh-proxy").apply { isDaemon = true }
    }
  }
  private val connectionSemaphore = Semaphore(20)

  private var serverSocket: ServerSocket? = null
  @Volatile private var running = false
  @Volatile private var lastAppliedKey: String? = null
  @Volatile private var webViewProxyInitialized = false

  fun activePort(): Int = serverSocket?.localPort ?: 0
  fun isProxyRunning(): Boolean = running && serverSocket?.isClosed == false
  @Volatile private var adBlockEnabled = true
  @Volatile private var customBlocklist: Set<String> = emptySet()
  @Volatile private var allowlist: Set<String> = emptySet()
  @Volatile private var aiBlocklist: Set<String> = emptySet()

  private val _status = MutableStateFlow(DnsProxyStatus())
  val status: StateFlow<DnsProxyStatus> = _status.asStateFlow()

  fun updateAdBlockRules(
    enabled: Boolean,
    customBlock: Set<String>,
    allow: Set<String>,
    aiBlock: Set<String> = emptySet(),
  ) {
    adBlockEnabled = enabled
    customBlocklist = customBlock
    allowlist = allow
    aiBlocklist = aiBlock
  }

  private fun ensureScope(): CoroutineScope {
    if (!scope.isActive) {
      scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
    return scope
  }

  @Synchronized
  fun applyDnsConfig(
    enabled: Boolean,
    provider: DnsProviderPreset,
    customDohUrl: String,
    bindWebViewProxy: Boolean = webViewProxyInitialized,
  ) {
    dohResolver.configure(enabled, provider, customDohUrl)

    val effectiveDoh =
      enabled &&
        provider.id != "automatic" &&
        (provider.id != "custom" || customDohUrl.trim().startsWith("https://"))

    if (!bindWebViewProxy) {
      _status.value =
        DnsProxyStatus(
          isDohEnabled = effectiveDoh,
          isWebViewProxyActive = false,
          activeProviderName = provider.name,
          detailMessage =
            when {
              !enabled -> "DNS Protection disabled"
              provider.id == "automatic" -> "Using System DNS"
              else -> "Encrypted DoH via ${provider.name} ready (0 MB idle)"
            },
        )
      return
    }

    webViewProxyInitialized = true
    val configKey = "$effectiveDoh|${provider.id}|${customDohUrl.trim()}"
    val proxyAlive = !effectiveDoh || (running && serverSocket?.isClosed == false)
    if (configKey == lastAppliedKey && proxyAlive) return
    lastAppliedKey = configKey

    if (!effectiveDoh) {
      stopProxyAndClearWebViewOverride()
      _status.value =
        DnsProxyStatus(
          isDohEnabled = false,
          isWebViewProxyActive = false,
          activeProviderName = provider.name,
          detailMessage =
            if (provider.id == "automatic") "Using System DNS" else "DNS Protection disabled",
        )
      return
    }

    val proxySupported =
      runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE) }.getOrDefault(false)
    if (!proxySupported) {
      stopServerOnly()
      _status.value =
        DnsProxyStatus(
          isDohEnabled = true,
          isWebViewProxyActive = false,
          activeProviderName = provider.name,
          detailMessage = "DoH active for app network; WebView proxy override unsupported on this OS WebView.",
        )
      return
    }

    ensureProxyStarted()
    val port = serverSocket?.localPort ?: 0
    if (port > 0) {
      val config =
        ProxyConfig.Builder()
          .addProxyRule("127.0.0.1:$port")
          .addDirect()
          .build()
      runCatching {
        ProxyController.getInstance().setProxyOverride(config, proxyExecutor) {
          Log.d(TAG, "WebView ProxyOverride applied on 127.0.0.1:$port")
        }
      }.onFailure { err ->
        Log.e(TAG, "Failed to apply ProxyOverride", err)
      }
      _status.value =
        DnsProxyStatus(
          isDohEnabled = true,
          isWebViewProxyActive = true,
          activeProviderName = provider.name,
          detailMessage = "Encrypted DoH via ${provider.name} active for WebView",
        )
    }
  }

  private fun ensureProxyStarted() {
    if (running && serverSocket != null && serverSocket?.isClosed == false) return
    runCatching {
      val ss = ServerSocket(0, 32, InetAddress.getByName("127.0.0.1"))
      serverSocket = ss
      running = true
      ensureScope().launch { acceptLoop(ss) }
    }.onFailure { err ->
      Log.e(TAG, "Failed to start local DoH proxy", err)
      running = false
    }
  }

  private fun stopProxyAndClearWebViewOverride() {
    if (webViewProxyInitialized) {
      runCatching {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
          ProxyController.getInstance().clearProxyOverride(proxyExecutor) {}
        }
      }
    }
    stopServerOnly()
  }

  private fun stopServerOnly() {
    running = false
    runCatching { serverSocket?.close() }
    serverSocket = null
  }

  fun purgeAndReset() {
    lastAppliedKey = null
    stopServerOnly()
    _status.value =
      _status.value.copy(
        isWebViewProxyActive = false,
        detailMessage = "Proxy stopped · will auto-resume on next page load",
      )
  }

  fun shutdown() {
    lastAppliedKey = null
    stopProxyAndClearWebViewOverride()
    scope.cancel()
    runCatching { proxyExecutor.shutdown() }
  }

  private fun acceptLoop(ss: ServerSocket) {
    while (running && !ss.isClosed) {
      val clientSocket =
        runCatching { ss.accept() }.getOrNull() ?: break
      ensureScope().launch {
        connectionSemaphore.withPermit {
          handleClient(clientSocket)
        }
      }
    }
  }

  private suspend fun handleClient(client: Socket) {
    client.use { clientSock ->
      runCatching {
        clientSock.tcpNoDelay = true
        clientSock.soTimeout = 15_000
        val input = BufferedInputStream(clientSock.getInputStream())
        val output = BufferedOutputStream(clientSock.getOutputStream())

        val headerBytes = readHttpHeader(input) ?: return
        val headerStr = headerBytes.toString(Charsets.ISO_8859_1)
        val lines = headerStr.split("\r\n")
        if (lines.isEmpty()) return

        val requestLine = lines[0].trim().split(Regex("\\s+"))
        if (requestLine.size < 3) return
        val method = requestLine[0].uppercase()
        val target = requestLine[1]

        if (method == "CONNECT") {
          val (host, port) = parseHostAndPort(target, defaultPort = 443)
          if (host.isBlank()) return

          if (adBlocker.shouldBlock(host, null, adBlockEnabled, customBlocklist, allowlist, aiBlocklist)) {
            output.write("HTTP/1.1 403 Forbidden\r\nConnection: close\r\n\r\n".toByteArray())
            output.flush()
            return
          }

          val upstream = connectWithFallback(host, port)
          if (upstream == null) {
            output.write("HTTP/1.1 502 Bad Gateway\r\nConnection: close\r\n\r\n".toByteArray())
            output.flush()
            return
          }

          upstream.use { remoteSock ->
            // Long idle timeout for streaming video & paused tabs while keeping connect snappy
            clientSock.soTimeout = 300_000
            remoteSock.soTimeout = 300_000
            remoteSock.tcpNoDelay = true
            output.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
            output.flush()

            coroutineScope {
              launch(Dispatchers.IO) {
                pipeStreams(input, remoteSock.getOutputStream())
                runCatching { remoteSock.shutdownOutput() }
              }
              launch(Dispatchers.IO) {
                pipeStreams(remoteSock.getInputStream(), output)
                runCatching { clientSock.shutdownOutput() }
              }
            }
          }
        } else {
          // Plain HTTP proxy request
          val uri = runCatching { URI(target) }.getOrNull() ?: return
          val host = uri.host ?: return
          val port = if (uri.port > 0) uri.port else 80

          if (adBlocker.shouldBlock(host, null, adBlockEnabled, customBlocklist, allowlist, aiBlocklist)) {
            output.write("HTTP/1.1 403 Forbidden\r\nConnection: close\r\n\r\n".toByteArray())
            output.flush()
            return
          }

          val upstream = connectWithFallback(host, port)
          if (upstream == null) {
            output.write("HTTP/1.1 502 Bad Gateway\r\nConnection: close\r\n\r\n".toByteArray())
            output.flush()
            return
          }

          val path =
            (uri.rawPath?.ifEmpty { "/" } ?: "/") +
              (uri.rawQuery?.let { "?$it" } ?: "")

          upstream.use { remoteSock ->
            clientSock.soTimeout = 300_000
            remoteSock.soTimeout = 300_000
            remoteSock.tcpNoDelay = true
            val upstreamOut = BufferedOutputStream(remoteSock.getOutputStream())
            val rebuiltHeaders = buildString {
              append("$method $path ${requestLine[2]}\r\n")
              for (i in 1 until lines.size) {
                val line = lines[i]
                if (line.isBlank()) continue
                if (!line.startsWith("Proxy-Connection:", ignoreCase = true)) {
                  append(line).append("\r\n")
                }
              }
              append("\r\n")
            }
            upstreamOut.write(rebuiltHeaders.toByteArray(Charsets.ISO_8859_1))
            upstreamOut.flush()

            coroutineScope {
              launch(Dispatchers.IO) {
                pipeStreams(input, upstreamOut)
                runCatching { remoteSock.shutdownOutput() }
              }
              launch(Dispatchers.IO) {
                pipeStreams(remoteSock.getInputStream(), output)
                runCatching { clientSock.shutdownOutput() }
              }
            }
          }
        }
      }
    }
  }

  private fun parseHostAndPort(target: String, defaultPort: Int): Pair<String, Int> {
    val trimmed = target.trim()
    if (trimmed.startsWith("[")) {
      val closeBracket = trimmed.indexOf(']')
      if (closeBracket > 1) {
        val host = trimmed.substring(1, closeBracket)
        val after = trimmed.substring(closeBracket + 1)
        val port = if (after.startsWith(":")) after.substring(1).toIntOrNull() ?: defaultPort else defaultPort
        return host to port
      }
    }
    val colonIdx = trimmed.lastIndexOf(':')
    return if (colonIdx > 0) {
      val host = trimmed.substring(0, colonIdx)
      val port = trimmed.substring(colonIdx + 1).toIntOrNull() ?: defaultPort
      host to port
    } else {
      trimmed to defaultPort
    }
  }

  private fun connectWithFallback(host: String, port: Int): Socket? {
    val candidates = dohResolver.resolveSafe(host)
    connectFirstReachable(candidates, port)?.let { return it }
    // Cached IP might be unreachable or stale; clear host cache and retry via system DNS
    dohResolver.clearHostCache(host)
    val fallbackCandidates = runCatching { InetAddress.getAllByName(host).toList() }.getOrDefault(emptyList())
    return connectFirstReachable(fallbackCandidates, port)
  }

  private fun connectFirstReachable(candidates: List<InetAddress>, port: Int): Socket? {
    for (addr in candidates) {
      val sock = Socket()
      val connected =
        runCatching {
          sock.connect(InetSocketAddress(addr, port), 6_000)
          true
        }.getOrDefault(false)
      if (connected) return sock
      runCatching { sock.close() }
    }
    return null
  }

  private fun readHttpHeader(input: InputStream): ByteArray? {
    val buffer = ByteArrayOutputStream()
    var prev3 = -1
    var prev2 = -1
    var prev1 = -1
    while (buffer.size() < 16_384) {
      val b = input.read()
      if (b == -1) return if (buffer.size() == 0) null else buffer.toByteArray()
      buffer.write(b)
      if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
        return buffer.toByteArray()
      }
      prev3 = prev2
      prev2 = prev1
      prev1 = b
    }
    return buffer.toByteArray()
  }

  private fun pipeStreams(source: InputStream, dest: OutputStream) {
    val buf = ByteArray(8192)
    runCatching {
      while (true) {
        val read = source.read(buf)
        if (read <= 0) break
        dest.write(buf, 0, read)
        if (source.available() == 0) {
          dest.flush()
        }
      }
      dest.flush()
    }
  }

  companion object {
    private const val TAG = "LocalDohProxy"
  }
}
