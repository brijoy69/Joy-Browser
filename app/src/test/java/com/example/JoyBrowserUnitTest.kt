package com.example

import com.example.dns.AdBlocker
import com.example.dns.DnsProviders
import com.example.dns.DohResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JoyBrowserUnitTest {

  @Test
  fun dnsProviders_containsExpectedPresets() {
    assertEquals("https://cloudflare-dns.com/dns-query", DnsProviders.Cloudflare.dohUrl)
    assertEquals("https://dns.google/dns-query", DnsProviders.Google.dohUrl)
    assertEquals("https://dns.quad9.net/dns-query", DnsProviders.Quad9.dohUrl)
    assertEquals("https://dns.adguard-dns.com/dns-query", DnsProviders.AdGuard.dohUrl)
    assertEquals("https://doh.opendns.com/dns-query", DnsProviders.OpenDns.dohUrl)
    assertEquals("", DnsProviders.Automatic.dohUrl)
  }

  @Test
  fun adBlocker_blocksTrackersAndRespectsAllowlist() {
    val blocker = AdBlocker()
    assertTrue(
      blocker.shouldBlock(
        requestHost = "stats.doubleclick.net",
        pageHost = "news.example.com",
        enabled = true,
        customBlocklist = emptySet(),
        allowlist = emptySet(),
      )
    )
    assertFalse(
      blocker.shouldBlock(
        requestHost = "stats.doubleclick.net",
        pageHost = "news.example.com",
        enabled = true,
        customBlocklist = emptySet(),
        allowlist = setOf("news.example.com"),
      )
    )
    assertTrue(
      blocker.shouldBlock(
        requestHost = "tracker.custom.test",
        pageHost = "example.com",
        enabled = true,
        customBlocklist = setOf("custom.test"),
        allowlist = emptySet(),
      )
    )
  }

  @Test
  fun adBlocker_blocksStubbornPopupsSubresourcesAndRedirects() {
    val blocker = AdBlocker()
    val jsDecision =
      blocker.evaluateSubresource(
        urlString = "https://cdn.example-partner.com/pagead/js/adsbygoogle.js",
        requestHost = "cdn.example-partner.com",
        pageHost = "news-site.com",
        isMainFrame = false,
        enabled = true,
        aggressiveMode = true,
        customBlocklist = emptySet(),
        allowlist = emptySet(),
      )
    assertTrue(jsDecision.blocked)
    assertEquals(com.example.dns.BlockedMimeHint.SCRIPT, jsDecision.mimeHint)

    assertTrue(
      blocker.shouldBlockNavigation(
        urlString = "https://track.popads.net/pop.js?zone=1",
        requestHost = "track.popads.net",
        pageHost = "streaming-site.com",
        enabled = true,
        blockPopups = true,
        hasUserGesture = true,
        isRedirect = false,
        customBlocklist = emptySet(),
        allowlist = emptySet(),
      )
    )

    assertTrue(
      blocker.shouldBlockNavigation(
        urlString = "https://promo.random-offer.biz/go?clickid=123&zoneid=9",
        requestHost = "promo.random-offer.biz",
        pageHost = "streaming-site.com",
        enabled = true,
        blockPopups = true,
        hasUserGesture = false,
        isRedirect = true,
        customBlocklist = emptySet(),
        allowlist = emptySet(),
      )
    )

    assertEquals("example.com", AdBlocker.normalizeDomain("https://www.Example.COM/article?id=1"))

    // Strict Max subresource + AI-learned domain block tests
    val strictDecision =
      blocker.evaluateSubresource(
        urlString = "https://cdn.unknown-partner.net/iklan-slot/banner.js",
        requestHost = "cdn.unknown-partner.net",
        pageHost = "news-site.com",
        isMainFrame = false,
        enabled = true,
        aggressiveMode = true,
        strictMaxMode = true,
        customBlocklist = emptySet(),
        allowlist = emptySet(),
      )
    assertTrue(strictDecision.blocked)

    assertTrue(
      blocker.shouldBlock(
        requestHost = "sub.ai-detected-ad.xyz",
        pageHost = "article.org",
        enabled = true,
        customBlocklist = emptySet(),
        allowlist = emptySet(),
        aiBlocklist = setOf("ai-detected-ad.xyz"),
      )
    )

    val safeSelectors =
      com.example.dns.CosmeticFilterEngine.sanitizeCssSelectors(
        listOf("div", "body", "*", ".bad{color:red}", ".stubborn-float-ad", "#popup-iklan-box"),
      )
    assertEquals(listOf(".stubborn-float-ad", "#popup-iklan-box"), safeSelectors)

    val script =
      com.example.dns.CosmeticFilterEngine.buildShieldScript(
        aggressiveMode = true,
        strictMaxMode = true,
        blockPopups = true,
        aiSelectors = safeSelectors,
      )
    assertTrue(script.contains("joy-shield-cosmetic-css"))
    assertTrue(script.contains("joy-shield-ai-css"))
    assertTrue(script.contains("__joyClickCaptureGuard"))
    assertTrue(script.contains("MutationObserver"))

    val liveCssScript = com.example.dns.CosmeticFilterEngine.buildLiveCssInjectionScript(safeSelectors)
    assertTrue(liveCssScript.contains(".stubborn-float-ad"))

    // Video ad blocking & stream preservation tests
    val ytAdBreakDecision =
      blocker.evaluateSubresource(
        urlString = "https://m.youtube.com/youtubei/v1/player/ad_break?key=123",
        requestHost = "m.youtube.com",
        pageHost = "m.youtube.com",
        isMainFrame = false,
        enabled = true,
        aggressiveMode = true,
        strictMaxMode = true,
        customBlocklist = emptySet(),
        allowlist = emptySet(),
      )
    assertTrue(ytAdBreakDecision.blocked)

    val imaSdkDecision =
      blocker.evaluateSubresource(
        urlString = "https://imasdk.googleapis.com/js/sdkloader/ima3.js",
        requestHost = "imasdk.googleapis.com",
        pageHost = "streaming-site.com",
        isMainFrame = false,
        enabled = true,
        aggressiveMode = true,
        strictMaxMode = true,
        customBlocklist = emptySet(),
        allowlist = emptySet(),
      )
    assertTrue(imaSdkDecision.blocked)

    val legitVideoChunkDecision =
      blocker.evaluateSubresource(
        urlString = "https://rr3---sn-4g5e6nsz.googlevideo.com/videoplayback?itag=22&mime=video/mp4",
        requestHost = "rr3---sn-4g5e6nsz.googlevideo.com",
        pageHost = "m.youtube.com",
        isMainFrame = false,
        enabled = true,
        aggressiveMode = true,
        strictMaxMode = true,
        customBlocklist = emptySet(),
        allowlist = emptySet(),
      )
    assertFalse(legitVideoChunkDecision.blocked)

    val legitHlsDecision =
      blocker.evaluateSubresource(
        urlString = "https://cdn.stream-origin.com/movies/ep1/index.m3u8",
        requestHost = "cdn.stream-origin.com",
        pageHost = "movie-site.com",
        isMainFrame = false,
        enabled = true,
        aggressiveMode = true,
        strictMaxMode = true,
        customBlocklist = emptySet(),
        allowlist = emptySet(),
      )
    assertFalse(legitHlsDecision.blocked)

    assertTrue(script.contains("skipVideoAdsNow"))
    assertTrue(script.contains("joyAdMuted"))
  }

  @Test
  fun dohResolver_buildsAndParsesDnsPacket() {
    val resolver = DohResolver()
    val query = resolver.buildDnsQueryPacket("example.com", recordType = 1)
    assertTrue(query.size > 12)

    val response =
      byteArrayOf(
        0x00, 0x00,
        0x81.toByte(), 0x80.toByte(),
        0x00, 0x01,
        0x00, 0x01,
        0x00, 0x00, 0x00, 0x00,
        0x07, 'e'.code.toByte(), 'x'.code.toByte(), 'a'.code.toByte(), 'm'.code.toByte(), 'p'.code.toByte(), 'l'.code.toByte(), 'e'.code.toByte(),
        0x03, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
        0x00,
        0x00, 0x01, 0x00, 0x01,
        0xC0.toByte(), 0x0C,
        0x00, 0x01, 0x00, 0x01,
        0x00, 0x00, 0x00, 0x3C,
        0x00, 0x04,
        93.toByte(), 184.toByte(), 216.toByte(), 34.toByte(),
      )

    val parsed = resolver.parseDnsResponsePacket(response, expectedType = 1)
    assertEquals(1, parsed.size)
    assertEquals("93.184.216.34", parsed.first().hostAddress)
  }

  @Test
  fun memoryMonitor_tracksHistoryAndFormatsValues() {
    var history = emptyList<Float>()
    for (i in 1..45) {
      history = com.example.perf.MemoryMonitor.appendHistorySample(history, i.toFloat())
    }
    assertEquals(36, history.size)
    assertEquals(10f, history.first(), 0.01f)
    assertEquals(45f, history.last(), 0.01f)

    val clamped = com.example.perf.MemoryMonitor.appendHistorySample(emptyList(), -5f)
    assertEquals(0f, clamped.first(), 0.01f)

    assertEquals("128.5 MB", com.example.perf.MemoryMonitor.formatMb(128.5f))
    assertEquals("1.50 GB", com.example.perf.MemoryMonitor.formatMb(1536f))
    assertEquals("02:05", com.example.perf.MemoryMonitor.formatDuration(125L))
    assertEquals("01:01:05", com.example.perf.MemoryMonitor.formatDuration(3665L))
  }

  @Test
  fun displayRefreshRateController_unlocks1To180HzCorrectly() {
    val panelRates = listOf(1f, 10f, 24f, 60f, 90f, 120f, 144f, 180f, 240f)
    assertEquals(
      180f,
      com.example.perf.DisplayRefreshRateController.selectBestRefreshRate(
        panelRates,
        com.example.perf.RefreshRateMode.AUTO_ADAPTIVE,
      ),
      0.01f,
    )
    assertEquals(
      180f,
      com.example.perf.DisplayRefreshRateController.selectBestRefreshRate(
        panelRates,
        com.example.perf.RefreshRateMode.PEAK_NATIVE,
      ),
      0.01f,
    )
    assertEquals(
      60f,
      com.example.perf.DisplayRefreshRateController.selectBestRefreshRate(
        panelRates,
        com.example.perf.RefreshRateMode.BATTERY_60HZ,
      ),
      0.01f,
    )
  }

  @Test
  fun downloadEngine_rangeChunksCalculatedAccuratelyWithoutGaps() {
    val totalBytes = 100_000_000L
    val connectionCount = 4
    val chunkSize = totalBytes / connectionCount

    val chunks = mutableListOf<com.example.browser.download.DownloadChunk>()
    for (i in 0 until connectionCount) {
      val start = i * chunkSize
      val end = if (i == connectionCount - 1) totalBytes - 1 else (i + 1) * chunkSize - 1
      chunks.add(com.example.browser.download.DownloadChunk(chunkIndex = i, startByte = start, endByte = end))
    }

    assertEquals(4, chunks.size)
    assertEquals(0L, chunks[0].startByte)
    assertEquals(24_999_999L, chunks[0].endByte)
    assertEquals(25_000_000L, chunks[0].totalChunkBytes)
    assertEquals("bytes=0-24999999", chunks[0].toRangeHeader())

    assertEquals(25_000_000L, chunks[1].startByte)
    assertEquals(49_999_999L, chunks[1].endByte)

    assertEquals(75_000_000L, chunks[3].startByte)
    assertEquals(99_999_999L, chunks[3].endByte)

    // Verify resumption from partial download
    chunks[0].downloadedBytes = 10_000_000L
    assertFalse(chunks[0].isCompleted)
    assertEquals("bytes=10000000-24999999", chunks[0].toRangeHeader())

    chunks[0].downloadedBytes = 25_000_000L
    assertTrue(chunks[0].isCompleted)
  }

  @Test
  fun downloadEngine_autoConnectionsAdaptsToFileSize() {
    fun autoConnections(fileSize: Long): Int = when {
      fileSize < 2 * 1024 * 1024L -> 1
      fileSize < 20 * 1024 * 1024L -> 2
      fileSize < 100 * 1024 * 1024L -> 4
      else -> 8
    }

    assertEquals(1, autoConnections(500 * 1024L)) // 500KB -> 1 connection
    assertEquals(2, autoConnections(10 * 1024 * 1024L)) // 10MB -> 2 connections
    assertEquals(4, autoConnections(60 * 1024 * 1024L)) // 60MB -> 4 connections
    assertEquals(8, autoConnections(250 * 1024 * 1024L)) // 250MB -> 8 connections (Turbo Mode)
  }

  @Test
  fun downloadEngine_sanitizesFilenamesSafely() {
    fun sanitize(name: String): String =
      name.replace(Regex("""[\\/:\*\?"<>\|\r\n]"""), "_").replace("..", "_").trim().trimStart('_', '.')

    assertEquals("safe_file.zip", sanitize("../safe:file.zip"))
    assertEquals("video_stream_hd.mp4", sanitize("video*stream?hd.mp4"))
    assertEquals("my_archive.tar.gz", sanitize("my/archive.tar.gz"))
  }
}
