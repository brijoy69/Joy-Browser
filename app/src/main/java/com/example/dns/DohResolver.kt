package com.example.dns

import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class DnsTestResult(
  val success: Boolean,
  val providerName: String,
  val endpoint: String,
  val testDomain: String,
  val resolvedIps: List<String>,
  val latencyMs: Long,
  val errorMessage: String? = null,
)

class DohResolver {

  private data class CachedEntry(
    val addresses: List<InetAddress>,
    val expiresAtMillis: Long,
  )

  private val cache = ConcurrentHashMap<String, CachedEntry>()

  @Volatile private var activeEndpoint: String = DnsProviders.Cloudflare.dohUrl
  @Volatile private var activeBootstrapIps: List<String> = DnsProviders.Cloudflare.bootstrapIps
  @Volatile private var dohEnabled: Boolean = true

  private val bootstrapDns =
    object : Dns {
      override fun lookup(hostname: String): List<InetAddress> {
        val currentHost = runCatching { Uri.parse(activeEndpoint).host }.getOrNull()
        if (currentHost != null && hostname.equals(currentHost, ignoreCase = true) && activeBootstrapIps.isNotEmpty()) {
          val mapped = activeBootstrapIps.mapNotNull { ip -> runCatching { InetAddress.getByName(ip) }.getOrNull() }
          if (mapped.isNotEmpty()) return mapped
        }
        return Dns.SYSTEM.lookup(hostname)
      }
    }

  private val connectionPool by lazy { ConnectionPool(1, 15, TimeUnit.SECONDS) }

  private val client: OkHttpClient by lazy {
    val compactDispatcher =
      Dispatcher(
        Executors.newFixedThreadPool(2) { runnable ->
          Thread(runnable, "joy-net").apply { isDaemon = true }
        }
      ).apply {
        maxRequests = 8
        maxRequestsPerHost = 4
      }
    OkHttpClient.Builder()
      .dispatcher(compactDispatcher)
      .connectionPool(connectionPool)
      .dns(bootstrapDns)
      .connectTimeout(5, TimeUnit.SECONDS)
      .readTimeout(5, TimeUnit.SECONDS)
      .writeTimeout(5, TimeUnit.SECONDS)
      .build()
  }

  val okHttpDns: Dns =
    object : Dns {
      override fun lookup(hostname: String): List<InetAddress> {
        return resolveBlocking(hostname)
      }
    }

  fun sharedClientBuilder(): OkHttpClient.Builder = client.newBuilder()

  fun configure(enabled: Boolean, provider: DnsProviderPreset, customDohUrl: String) {
    val targetUrl =
      if (provider.id == "custom") customDohUrl.trim() else provider.dohUrl
    val useDoh = enabled && provider.id != "automatic" && targetUrl.startsWith("https://")
    if (this.dohEnabled != useDoh || this.activeEndpoint != targetUrl) {
      cache.clear()
    }
    this.dohEnabled = useDoh
    this.activeEndpoint = targetUrl
    this.activeBootstrapIps = provider.bootstrapIps
  }

  fun clearCache() {
    cache.clear()
  }

  fun clearHostCache(hostname: String) {
    val trimmed = hostname.trim().lowercase()
    if (trimmed.isNotEmpty()) {
      cache.remove(trimmed)
    }
  }

  fun evictIdleConnections() {
    runCatching { connectionPool.evictAll() }
  }

  fun cacheSize(): Int = cache.size

  fun resolveSafe(hostname: String): List<InetAddress> {
    return runCatching { resolveBlocking(hostname) }.getOrDefault(emptyList())
  }

  fun resolveBlocking(hostname: String): List<InetAddress> {
    val trimmed = hostname.trim().lowercase()
    if (trimmed.isEmpty()) return emptyList()

    // Direct IP address shortcut
    if (isIpLiteral(trimmed)) {
      return listOf(InetAddress.getByName(trimmed))
    }

    if (!dohEnabled || activeEndpoint.isBlank()) {
      return Dns.SYSTEM.lookup(trimmed).sortedBy { if (it is Inet4Address) 0 else 1 }
    }

    val now = System.currentTimeMillis()
    val cached = cache[trimmed]
    if (cached != null && cached.expiresAtMillis > now && cached.addresses.isNotEmpty()) {
      return cached.addresses
    }

    // Query IPv4 (A) first for low latency; fall back to AAAA only if A returns empty
    val ipv4 = runCatching { queryDohWire(activeEndpoint, trimmed, recordType = 1) }.getOrNull().orEmpty()
    val dohResolved =
      if (ipv4.isNotEmpty()) ipv4
      else runCatching { queryDohWire(activeEndpoint, trimmed, recordType = 28) }.getOrNull().orEmpty()

    if (dohResolved.isNotEmpty()) {
      if (cache.size >= 128) {
        val expiredKeys = cache.entries.filter { it.value.expiresAtMillis <= now }.map { it.key }
        expiredKeys.forEach { cache.remove(it) }
        if (cache.size >= 128) cache.clear()
      }
      cache[trimmed] = CachedEntry(dohResolved, now + 120_000L)
      return dohResolved
    }

    // Fallback to system DNS if DoH endpoint is unreachable
    return Dns.SYSTEM.lookup(trimmed).sortedBy { if (it is Inet4Address) 0 else 1 }
  }

  suspend fun testEndpoint(
    provider: DnsProviderPreset,
    customDohUrl: String,
    testDomain: String = "example.com",
  ): DnsTestResult =
    withContext(Dispatchers.IO) {
      val endpoint =
        if (provider.id == "custom") customDohUrl.trim() else provider.dohUrl
      val start = System.currentTimeMillis()

      if (provider.id == "automatic") {
        return@withContext runCatching {
          val ips = Dns.SYSTEM.lookup(testDomain).map { it.hostAddress ?: "" }.filter { it.isNotBlank() }
          DnsTestResult(
            success = ips.isNotEmpty(),
            providerName = provider.name,
            endpoint = "System DNS",
            testDomain = testDomain,
            resolvedIps = ips,
            latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
          )
        }.getOrElse { err ->
          DnsTestResult(
            success = false,
            providerName = provider.name,
            endpoint = "System DNS",
            testDomain = testDomain,
            resolvedIps = emptyList(),
            latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
            errorMessage = err.message ?: "System DNS lookup failed",
          )
        }
      }

      if (!endpoint.startsWith("https://")) {
        return@withContext DnsTestResult(
          success = false,
          providerName = provider.name,
          endpoint = endpoint.ifBlank { "Not configured" },
          testDomain = testDomain,
          resolvedIps = emptyList(),
          latencyMs = 0L,
          errorMessage = "DoH endpoint must start with https://",
        )
      }

      runCatching {
        val testClient =
          if (provider.bootstrapIps.isNotEmpty()) {
            val endpointHost = runCatching { Uri.parse(endpoint).host }.getOrNull()
            client.newBuilder()
              .dns(
                object : Dns {
                  override fun lookup(hostname: String): List<InetAddress> {
                    if (endpointHost != null && hostname.equals(endpointHost, ignoreCase = true)) {
                      val mapped =
                        provider.bootstrapIps.mapNotNull { ip ->
                          runCatching { InetAddress.getByName(ip) }.getOrNull()
                        }
                      if (mapped.isNotEmpty()) return mapped
                    }
                    return Dns.SYSTEM.lookup(hostname)
                  }
                }
              )
              .build()
          } else {
            client
          }
        val queryPacket = buildDnsQueryPacket(testDomain, 1)
        val requestBody = queryPacket.toRequestBody("application/dns-message".toMediaType())
        val request =
          Request.Builder()
            .url(endpoint)
            .header("Accept", "application/dns-message")
            .post(requestBody)
            .build()
        val ips =
          testClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code} from DoH server")
            val bytes = response.body?.bytes() ?: ByteArray(0)
            parseDnsResponsePacket(bytes, 1)
          }
        val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        DnsTestResult(
          success = ips.isNotEmpty(),
          providerName = provider.name,
          endpoint = endpoint,
          testDomain = testDomain,
          resolvedIps = ips.mapNotNull { it.hostAddress },
          latencyMs = latency,
          errorMessage = if (ips.isEmpty()) "No A records returned" else null,
        )
      }.getOrElse { err ->
        DnsTestResult(
          success = false,
          providerName = provider.name,
          endpoint = endpoint,
          testDomain = testDomain,
          resolvedIps = emptyList(),
          latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
          errorMessage = err.message ?: "DoH query failed",
        )
      }
    }

  private fun queryDohWire(endpoint: String, domain: String, recordType: Int): List<InetAddress> {
    val queryPacket = buildDnsQueryPacket(domain, recordType)
    val requestBody = queryPacket.toRequestBody("application/dns-message".toMediaType())
    val request =
      Request.Builder()
        .url(endpoint)
        .header("Accept", "application/dns-message")
        .post(requestBody)
        .build()

    client.newCall(request).execute().use { response ->
      if (!response.isSuccessful) {
        error("HTTP ${response.code} from DoH server")
      }
      val bytes = response.body?.bytes() ?: return emptyList()
      return parseDnsResponsePacket(bytes, recordType)
    }
  }

  internal fun buildDnsQueryPacket(domain: String, recordType: Int): ByteArray {
    val baos = ByteArrayOutputStream()
    val dos = DataOutputStream(baos)
    // Transaction ID (0x0000 recommended by RFC 8484)
    dos.writeShort(0x0000)
    // Flags: standard query with recursion desired (0x0100)
    dos.writeShort(0x0100)
    // QDCOUNT = 1, ANCOUNT = 0, NSCOUNT = 0, ARCOUNT = 0
    dos.writeShort(1)
    dos.writeShort(0)
    dos.writeShort(0)
    dos.writeShort(0)

    val labels = domain.trim('.').split('.')
    for (label in labels) {
      val utf8 = label.toByteArray(Charsets.UTF_8)
      if (utf8.size > 63) continue
      dos.writeByte(utf8.size)
      dos.write(utf8)
    }
    dos.writeByte(0) // Root label
    dos.writeShort(recordType) // QTYPE (1=A, 28=AAAA)
    dos.writeShort(1) // QCLASS (IN)
    dos.flush()
    return baos.toByteArray()
  }

  internal fun parseDnsResponsePacket(packet: ByteArray, expectedType: Int): List<InetAddress> {
    if (packet.size < 12) return emptyList()
    val qdCount = ((packet[4].toInt() and 0xFF) shl 8) or (packet[5].toInt() and 0xFF)
    val anCount = ((packet[6].toInt() and 0xFF) shl 8) or (packet[7].toInt() and 0xFF)

    var offset = 12
    repeat(qdCount) {
      offset = skipDnsName(packet, offset)
      if (offset < 0 || offset + 4 > packet.size) return emptyList()
      offset += 4 // QTYPE + QCLASS
    }

    val results = mutableListOf<InetAddress>()
    repeat(anCount) {
      offset = skipDnsName(packet, offset)
      if (offset < 0 || offset + 10 > packet.size) return results
      val type = ((packet[offset].toInt() and 0xFF) shl 8) or (packet[offset + 1].toInt() and 0xFF)
      val rdLength = ((packet[offset + 8].toInt() and 0xFF) shl 8) or (packet[offset + 9].toInt() and 0xFF)
      offset += 10
      if (offset + rdLength > packet.size) return results

      if (type == expectedType && ((expectedType == 1 && rdLength == 4) || (expectedType == 28 && rdLength == 16))) {
        val addrBytes = packet.copyOfRange(offset, offset + rdLength)
        runCatching { InetAddress.getByAddress(addrBytes) }.getOrNull()?.let { results.add(it) }
      }
      offset += rdLength
    }
    return results
  }

  private fun skipDnsName(packet: ByteArray, startOffset: Int): Int {
    var pos = startOffset
    while (pos < packet.size) {
      val len = packet[pos].toInt() and 0xFF
      if (len == 0) return pos + 1
      if ((len and 0xC0) == 0xC0) {
        return if (pos + 2 <= packet.size) pos + 2 else -1
      }
      pos += 1 + len
    }
    return -1
  }

  private fun isIpLiteral(host: String): Boolean {
    val clean = host.removePrefix("[").removeSuffix("]")
    return clean.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")) || clean.contains(':')
  }
}
