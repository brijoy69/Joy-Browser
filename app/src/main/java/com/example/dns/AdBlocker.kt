package com.example.dns

import com.example.security.joy_shield.SecurityBlockCategory
import java.net.URI
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class BlockedMimeHint {
  SCRIPT,
  STYLE,
  HTML,
  IMAGE,
  JSON,
  OTHER,
}

data class AdBlockDecision(
  val blocked: Boolean,
  val mimeHint: BlockedMimeHint = BlockedMimeHint.OTHER,
  val blockCategory: SecurityBlockCategory = SecurityBlockCategory.ADS,
)

class AdBlocker {

  private val _blockedCount = MutableStateFlow(0)
  val blockedCount: StateFlow<Int> = _blockedCount.asStateFlow()

  @Volatile private var cloudBlockedDomains: Set<String> = emptySet()
  @Volatile private var cloudTrustedDomains: Set<String> = emptySet()

  fun updateCloudThreatDomains(blockedDomains: Set<String>, trustedDomains: Set<String>) {
    cloudBlockedDomains = blockedDomains
    cloudTrustedDomains = trustedDomains
  }

  private val builtInAdAndTrackerDomains: Set<String> =
    setOf(
      // Google / DoubleClick / YouTube Ads
      "doubleclick.net",
      "googlesyndication.com",
      "googleadservices.com",
      "adservice.google.com",
      "pagead2.googlesyndication.com",
      "tpc.googlesyndication.com",
      "imasdk.googleapis.com",
      "fundingchoicesmessages.google.com",
      "google-analytics.com",
      "analytics.google.com",
      "googletagmanager.com",
      "googletagservices.com",
      "partner.googleadservices.com",
      "ade.googlesyndication.com",
      "adsense.google.com",
      "s0.2mdn.net",
      "pubads.g.doubleclick.net",
      "securepubads.g.doubleclick.net",
      "video-ad-stats.googlesyndication.com",
      "innovid.com",
      "extremereach.io",
      "jivox.com",
      "celtra.com",
      "smartclip.net",
      "brid.tv",
      "vi.ai",
      "jwpltx.com",
      "exosrv.com",
      "magsrv.com",
      "betteradsystem.com",
      "adsco.re",
      "onclickperformance.com",
      // Meta / Social / ByteDance Trackers
      "connect.facebook.net",
      "pixel.facebook.com",
      "an.facebook.com",
      "ads.twitter.com",
      "ads-api.twitter.com",
      "analytics.twitter.com",
      "ads.tiktok.com",
      "analytics.tiktok.com",
      "ads.pinterest.com",
      "ads.linkedin.com",
      "px.ads.linkedin.com",
      "sc-static.net",
      "tr.snapchat.com",
      // Native & Programmatic Ad Networks
      "taboola.com",
      "taboolasyndication.com",
      "outbrain.com",
      "outbrainimg.com",
      "revcontent.com",
      "mgid.com",
      "marketgid.com",
      "adskeeper.com",
      "adkeeper.com",
      "lentainform.com",
      "zergnet.com",
      "criteo.com",
      "criteo.net",
      "pubmatic.com",
      "rubiconproject.com",
      "openx.net",
      "adnxs.com",
      "amazon-adsystem.com",
      "casalemedia.com",
      "smartadserver.com",
      "sharethrough.com",
      "mediavine.com",
      "adthrive.com",
      "raptive.com",
      "teads.tv",
      "kargo.com",
      "33across.com",
      "indexexchange.com",
      "triplelift.com",
      "bidswitch.net",
      "yieldmo.com",
      "sovrn.com",
      "lijit.com",
      "media.net",
      "yieldlab.net",
      "adform.net",
      "adroll.com",
      "zemanta.com",
      "buysellads.com",
      "carbonads.net",
      "adsafeprotected.com",
      "doubleverify.com",
      "moatads.com",
      "3lift.com",
      "bidtheatre.com",
      "adition.com",
      "contextweb.com",
      "spotxchange.com",
      "spotx.tv",
      "springserve.com",
      "lkqd.net",
      "stickyadstv.com",
      "flashtalking.com",
      "sizmek.com",
      "serving-sys.com",
      "turn.com",
      "mathtag.com",
      "crwdcntrl.net",
      "dotomi.com",
      "emxdgt.com",
      "gumgum.com",
      "nativo.com",
      "nativendo.de",
      "seedtag.com",
      "undertone.com",
      "sonobi.com",
      "conversantmedia.com",
      "fastclick.net",
      "snigelweb.com",
      "nitropay.com",
      "playwire.com",
      "primis.tech",
      "vidazoo.com",
      "connatix.com",
      "aniview.com",
      "vdo.ai",
      "freestar.com",
      "ezoic.net",
      "ezojs.com",
      "ezodn.com",
      "setupad.com",
      "optad360.com",
      "pubgalaxy.com",
      "adpushup.com",
      "monetize101.com",
      "adtelligent.com",
      // Stubborn Popunder / Redirect / Push / Malvertising Networks
      "popads.net",
      "popcash.net",
      "propellerads.com",
      "propellerads.net",
      "propellerclick.com",
      "propush.me",
      "monetag.com",
      "alwingulla.com",
      "glizauaf.net",
      "adsterra.com",
      "highperformanceformat.com",
      "topcreativeformat.com",
      "effectivegatecpm.com",
      "profitableratecpm.com",
      "exoclick.com",
      "realsrv.com",
      "juicyads.com",
      "trafficjunky.com",
      "clickadu.com",
      "ad-maven.com",
      "admaven.com",
      "hilltopads.net",
      "galaksion.com",
      "richads.com",
      "evadav.com",
      "onclickads.net",
      "onclkds.com",
      "acint.net",
      "pushame.com",
      "dolohen.com",
      "inpagepush.com",
      "a-ads.com",
      "coinzilla.com",
      "bitmedia.io",
      "adcash.com",
      "acscdn.com",
      "popunderjs.com",
      "adtng.com",
      "trafficstars.com",
      "plugrush.com",
      "ero-advertising.com",
      "adxpansion.com",
      "tsyndicate.com",
      "clickaine.com",
      "kadam.net",
      "yandexadexchange.net",
      "an.yandex.ru",
      "btloader.com",
      "getadmiral.com",
      "blockthrough.com",
      "acceptable.a-ads.com",
      "adserver.org",
      "bidr.io",
      "tremorhub.com",
      "adkernel.com",
      "zeroredirect.com",
      "zeroclick.com",
      "directrev.com",
      "popmyads.com",
      "popunder.net",
      "clicksor.com",
      "yllix.com",
      "bidvertiser.com",
      "revenuehits.com",
      "linkvertise.com",
      "safelink.com",
      "safelinku.com",
      "adf.ly",
      "shorte.st",
      "bc.vc",
      "ouo.io",
      "ouo.press",
      "shrinkme.io",
      "shrinkearn.com",
      "exe.io",
      "cuty.io",
      "clk.sh",
      "za.gl",
      "cdn.bmcdn.site",
      "bmcdn.org",
      "offerimage.com",
      "trckapp.com",
      "trackwilltrk.com",
      "onmarshtompor.com",
      "ahecpm.com",
      "ptp22.com",
      "pushance.com",
      "push-sdk.com",
      "notifadz.com",
      "pushprofit.ru",
      "pushwelcome.com",
      "revrtb.com",
      "trafficforce.com",
      "reporo.net",
      "adreactor.com",
      "zeropark.com",
      "mintegral.com",
      "pangle.io",
      "rayjump.com",
      // Regional / Indonesian & APAC Ad & Tracking Networks
      "innity.com",
      "innity.net",
      "adplus.co.id",
      "sitti.co.id",
      "kumpulblogger.com",
      "kliksay.com",
      "adstars.co.id",
      "pro-market.net",
      "accesstrade.co.id",
      "dable.io",
      "popin.cc",
      "geniee.jp",
      "genieessp.com",
      "adskom.com",
      "freakout.jp",
      // Mobile / In-App Ad & Telemetry SDK Endpoints
      "ads.yahoo.com",
      "gemini.yahoo.com",
      "advertising.com",
      "adcolony.com",
      "applovin.com",
      "unityads.unity3d.com",
      "vungle.com",
      "inmobi.com",
      "mopub.com",
      "flurry.com",
      "crashlytics.com",
      "amobee.com",
      "smaato.net",
      "pubnative.net",
      "fyber.com",
      "chartboost.com",
      "ironsrc.com",
      "scorecardresearch.com",
      "quantserve.com",
      "chartbeat.net",
      "hotjar.com",
      "mixpanel.com",
      "segment.io",
      "api.segment.io",
      "branch.io",
      "appsflyer.com",
      "adjust.com",
      "demdex.net",
      "omtrdc.net",
      "2o7.net",
      "krxd.net",
      "bluekai.com",
      "rlcdn.com",
      "bugsnag.com",
      "newrelic.com",
      "bam.nr-data.net",
      "clarity.ms",
      "mc.yandex.ru",
      "whos.amung.us",
      "histats.com",
      "statcounter.com",
    )

  // First-party or third-party explicit video-ad & ad-break tracking endpoints
  private val videoAdEndpointPatterns: List<String> =
    listOf(
      "/pagead/",
      "/youtubei/v1/player/ad",
      "/get_midroll_info",
      "/api/stats/ads",
      "ptracking?",
      "/gampad/ads",
      "/gampad/live/",
      "/vast.xml",
      "/vmap.xml",
      "&oad=",
      "&adformat=",
      "&ad_type=",
      "/popunder",
      "/adrotate",
    )

  // Aggressive third-party & path substring filters modeled after EasyList / Brave Shields
  private val subresourceUrlPatterns: List<String> =
    listOf(
      "/pagead/",
      "/adsbygoogle",
      "/gpt/pubads",
      "/gampad/ads",
      "/gampad/live/",
      "/adserver",
      "/adservice",
      "/adsystem",
      "/popunder",
      "/pop-under",
      "/popupad",
      "/popads",
      "/pop.js",
      "/pops.js",
      "/prebid",
      "/vast.xml",
      "/vmap.xml",
      "/vast/",
      "/vmap/",
      "/vpaid",
      "/ads/banner",
      "/banners/ads",
      "/banners/",
      "/promo/banner",
      "/wp-content/plugins/adrotate",
      "/api/ad?",
      "/ad_frame",
      "/adiframe",
      "/afc_ads",
      "/google_ads",
      "/youtubei/v1/player/ad",
      "/get_midroll_info",
      "/api/stats/ads",
      "&adformat=",
      "&ad_type=",
      "ptracking?",
      "/pagead/lvz",
      "aclk?sa=",
    )

  // Strict max URL rules targeting stubborn rotating/regional ad paths & scripts
  private val strictMaxSubresourcePatterns: List<String> =
    listOf(
      "/ads.js",
      "/ad.js",
      "/banner.js",
      "/advert/",
      "/advertisement/",
      "/sponsor/",
      "/monetize",
      "/rtb/",
      "/vast",
      "/vpaid",
      "/ima3.js",
      "adsterra",
      "propeller",
      "exoclick",
      "clickadu",
      "juicyads",
      "iklan-",
      "/iklan/",
      "banner-judi",
      "slot-gacor",
      "maxwin",
    )

  // Navigation / redirect URL signatures typical of stubborn popup & hijacked redirects
  private val redirectNavigationSignatures: List<String> =
    listOf(
      "popunder",
      "popads",
      "popcash",
      "propeller",
      "adsterra",
      "effectivegatecpm",
      "profitableratecpm",
      "highperformanceformat",
      "topcreativeformat",
      "clickadu",
      "hilltopads",
      "exoclick",
      "juicyads",
      "trafficjunky",
      "adcash",
      "galaksion",
      "evadav",
      "doubleclick.net/pcs/click",
      "googleadservices.com/pagead/aclk",
      "google.com/aclk",
      "safelinku",
      "linkvertise",
      "/afu.php",
      "slot-gacor",
      "maxwin",
      "judol",
    )

  fun isSiteAllowlisted(pageHost: String?, allowlist: Set<String>): Boolean {
    if (pageHost.isNullOrBlank() || allowlist.isEmpty()) return false
    val cleanPage = pageHost.trim().lowercase().removePrefix("www.")
    return matchesDomainSet(cleanPage, allowlist)
  }

  fun shouldBlock(
    requestHost: String?,
    pageHost: String?,
    enabled: Boolean,
    customBlocklist: Set<String>,
    allowlist: Set<String>,
    aiBlocklist: Set<String> = emptySet(),
  ): Boolean {
    if (!enabled || requestHost.isNullOrBlank()) return false
    val cleanReq = requestHost.trim().lowercase().removePrefix("www.")
    val cleanPage = pageHost?.trim()?.lowercase()?.removePrefix("www.")

    if (matchesDomainSet(cleanReq, allowlist) ||
      matchesDomainSet(cleanReq, cloudTrustedDomains) ||
      (cleanPage != null && matchesDomainSet(cleanPage, allowlist))
    ) {
      return false
    }

    val blocked =
      matchesDomainSet(cleanReq, builtInAdAndTrackerDomains) ||
        matchesDomainSet(cleanReq, cloudBlockedDomains) ||
        matchesDomainSet(cleanReq, customBlocklist) ||
        matchesDomainSet(cleanReq, aiBlocklist)

    if (blocked) {
      _blockedCount.update { it + 1 }
    }
    return blocked
  }

  private val knownTrackerDomains: Set<String> =
    setOf(
      "google-analytics.com",
      "analytics.google.com",
      "googletagmanager.com",
      "connect.facebook.net",
      "pixel.facebook.com",
      "analytics.twitter.com",
      "analytics.tiktok.com",
      "scorecardresearch.com",
      "quantserve.com",
      "chartbeat.net",
      "hotjar.com",
      "mixpanel.com",
      "segment.io",
      "api.segment.io",
      "branch.io",
      "appsflyer.com",
      "adjust.com",
      "demdex.net",
      "omtrdc.net",
      "2o7.net",
      "krxd.net",
      "bluekai.com",
      "rlcdn.com",
      "clarity.ms",
      "mc.yandex.ru",
      "histats.com",
      "statcounter.com",
    )

  fun evaluateSubresource(
    urlString: String,
    requestHost: String?,
    pageHost: String?,
    isMainFrame: Boolean,
    enabled: Boolean,
    aggressiveMode: Boolean,
    strictMaxMode: Boolean = false,
    antiTrackerEnabled: Boolean = true,
    thirdPartyScriptRestriction: Boolean = false,
    customBlocklist: Set<String>,
    allowlist: Set<String>,
    aiBlocklist: Set<String> = emptySet(),
  ): AdBlockDecision {
    if (!enabled || isMainFrame) return AdBlockDecision(blocked = false)

    val cleanReq = requestHost?.trim()?.lowercase()?.removePrefix("www.")
    val cleanPage = pageHost?.trim()?.lowercase()?.removePrefix("www.")

    if ((cleanReq != null && (matchesDomainSet(cleanReq, allowlist) || matchesDomainSet(cleanReq, cloudTrustedDomains))) ||
      (cleanPage != null && matchesDomainSet(cleanPage, allowlist))
    ) {
      return AdBlockDecision(blocked = false)
    }

    val isKnownTracker = cleanReq != null && matchesDomainSet(cleanReq, knownTrackerDomains)
    if (isKnownTracker && !antiTrackerEnabled) {
      // Tracker blocking disabled while ad blocking may remain enabled
      return AdBlockDecision(blocked = false)
    }

    val domainMatched =
      cleanReq != null &&
        (isKnownTracker ||
          matchesDomainSet(cleanReq, builtInAdAndTrackerDomains) ||
          matchesDomainSet(cleanReq, cloudBlockedDomains) ||
          matchesDomainSet(cleanReq, customBlocklist) ||
          matchesDomainSet(cleanReq, aiBlocklist) ||
          (aggressiveMode && looksLikeAdSubdomain(cleanReq)))

    val lowerUrl = urlString.lowercase()
    // Preserve genuine main video stream chunks unless served by a known ad domain
    val pathNoQuery = lowerUrl.substringBefore('?').substringBefore('#')
    val isProtectedVideoPlayback =
      (cleanReq != null && cleanReq.endsWith("googlevideo.com") && lowerUrl.contains("/videoplayback") && !lowerUrl.contains("&oad=")) ||
        (!domainMatched &&
          (pathNoQuery.endsWith(".m3u8") ||
            pathNoQuery.endsWith(".mpd") ||
            pathNoQuery.endsWith(".ts") ||
            pathNoQuery.endsWith(".m4s")) &&
          !lowerUrl.contains("vast") &&
          !lowerUrl.contains("ad_break") &&
          !lowerUrl.contains("doubleclick"))

    if (isProtectedVideoPlayback) {
      return AdBlockDecision(blocked = false)
    }

    val isThirdParty = cleanReq != null && cleanPage != null && !isSameSite(cleanReq, cleanPage)
    val restrictedScriptMatch =
      thirdPartyScriptRestriction &&
        isThirdParty &&
        (pathNoQuery.endsWith(".js") || pathNoQuery.endsWith(".mjs")) &&
        (lowerUrl.contains("track") ||
          lowerUrl.contains("telemetry") ||
          lowerUrl.contains("beacon") ||
          lowerUrl.contains("pixel") ||
          lowerUrl.contains("fingerprint") ||
          lowerUrl.contains("collect"))

    val patternMatched =
      restrictedScriptMatch ||
        (aggressiveMode &&
          (videoAdEndpointPatterns.any { lowerUrl.contains(it) } ||
            (isThirdParty && subresourceUrlPatterns.any { lowerUrl.contains(it) }))) ||
        (strictMaxMode && isThirdParty && strictMaxSubresourcePatterns.any { lowerUrl.contains(it) })

    if (!domainMatched && !patternMatched) {
      return AdBlockDecision(blocked = false)
    }

    _blockedCount.update { it + 1 }
    val category =
      when {
        isKnownTracker || restrictedScriptMatch -> SecurityBlockCategory.TRACKER
        else -> SecurityBlockCategory.ADS
      }
    return AdBlockDecision(blocked = true, mimeHint = inferMimeHint(lowerUrl), blockCategory = category)
  }

  fun shouldBlockNavigation(
    urlString: String,
    requestHost: String?,
    pageHost: String?,
    enabled: Boolean,
    blockPopups: Boolean,
    strictMaxMode: Boolean = false,
    hasUserGesture: Boolean,
    isRedirect: Boolean,
    customBlocklist: Set<String>,
    allowlist: Set<String>,
    aiBlocklist: Set<String> = emptySet(),
  ): Boolean {
    if (!enabled || !blockPopups) return false
    val cleanPage = pageHost?.trim()?.lowercase()?.removePrefix("www.")
    if (cleanPage != null && matchesDomainSet(cleanPage, allowlist)) return false

    val cleanReq = requestHost?.trim()?.lowercase()?.removePrefix("www.")
    if (cleanReq != null && (matchesDomainSet(cleanReq, allowlist) || matchesDomainSet(cleanReq, cloudTrustedDomains))) return false

    if (cleanReq != null &&
      (matchesDomainSet(cleanReq, builtInAdAndTrackerDomains) ||
        matchesDomainSet(cleanReq, cloudBlockedDomains) ||
        matchesDomainSet(cleanReq, customBlocklist) ||
        matchesDomainSet(cleanReq, aiBlocklist) ||
        looksLikeAdSubdomain(cleanReq))
    ) {
      _blockedCount.update { it + 1 }
      return true
    }

    val lowerUrl = urlString.lowercase()
    if (redirectNavigationSignatures.any { lowerUrl.contains(it) }) {
      _blockedCount.update { it + 1 }
      return true
    }

    // Block unsolicited cross-site JS/meta redirects when user didn't initiate a tap
    if (!hasUserGesture && cleanReq != null && cleanPage != null && !isSameSite(cleanReq, cleanPage)) {
      if ((isRedirect && looksLikeSuspiciousRedirectUrl(lowerUrl)) ||
        (strictMaxMode && (isRedirect || looksLikeSuspiciousRedirectUrl(lowerUrl)))
      ) {
        _blockedCount.update { it + 1 }
        return true
      }
    }

    return false
  }

  fun recordCosmeticBlocks(count: Int) {
    if (count > 0) {
      _blockedCount.update { it + count.coerceAtMost(50) }
    }
  }

  fun resetCounter() {
    _blockedCount.value = 0
  }

  private fun inferMimeHint(lowerUrl: String): BlockedMimeHint {
    val pathOnly = lowerUrl.substringBefore('?').substringBefore('#')
    return when {
      pathOnly.endsWith(".js") || pathOnly.endsWith(".mjs") -> BlockedMimeHint.SCRIPT
      pathOnly.endsWith(".css") -> BlockedMimeHint.STYLE
      pathOnly.endsWith(".html") || pathOnly.endsWith(".htm") -> BlockedMimeHint.HTML
      pathOnly.endsWith(".png") ||
        pathOnly.endsWith(".jpg") ||
        pathOnly.endsWith(".jpeg") ||
        pathOnly.endsWith(".gif") ||
        pathOnly.endsWith(".webp") ||
        pathOnly.endsWith(".svg") -> BlockedMimeHint.IMAGE
      pathOnly.endsWith(".json") -> BlockedMimeHint.JSON
      else -> BlockedMimeHint.OTHER
    }
  }

  private fun looksLikeAdSubdomain(cleanHost: String): Boolean {
    return cleanHost.startsWith("ads.") ||
      cleanHost.startsWith("ad.") ||
      cleanHost.startsWith("adx.") ||
      cleanHost.startsWith("adserver.") ||
      cleanHost.startsWith("adservice.") ||
      cleanHost.startsWith("pop.") ||
      cleanHost.startsWith("pops.") ||
      cleanHost.startsWith("trk.") ||
      cleanHost.startsWith("track.") ||
      cleanHost.startsWith("pixel.") ||
      cleanHost.startsWith("banner.")
  }

  private fun looksLikeSuspiciousRedirectUrl(lowerUrl: String): Boolean {
    return lowerUrl.contains("clickid=") ||
      lowerUrl.contains("aff_id=") ||
      lowerUrl.contains("subid=") ||
      lowerUrl.contains("zoneid=") ||
      lowerUrl.contains("bannerid=") ||
      lowerUrl.contains("offer_id=")
  }

  private fun isSameSite(hostA: String, hostB: String): Boolean {
    if (hostA == hostB) return true
    if (hostA.endsWith(".$hostB") || hostB.endsWith(".$hostA")) return true
    val lastDotA = hostA.lastIndexOf('.')
    val lastDotB = hostB.lastIndexOf('.')
    if (lastDotA <= 0 || lastDotB <= 0) return false
    val prevDotA = hostA.lastIndexOf('.', lastDotA - 1)
    val prevDotB = hostB.lastIndexOf('.', lastDotB - 1)
    val startA = if (prevDotA >= 0) prevDotA + 1 else 0
    val startB = if (prevDotB >= 0) prevDotB + 1 else 0
    val lenA = hostA.length - startA
    val lenB = hostB.length - startB
    return lenA == lenB && hostA.regionMatches(startA, hostB, startB, lenA)
  }

  private fun matchesDomainSet(host: String, domains: Set<String>): Boolean {
    if (domains.isEmpty()) return false
    if (host in domains) return true
    var idx = host.indexOf('.')
    while (idx != -1 && idx + 1 < host.length) {
      val parent = host.substring(idx + 1)
      if (parent in domains) return true
      idx = host.indexOf('.', idx + 1)
    }
    return false
  }

  companion object {
    fun normalizeDomain(raw: String): String {
      val trimmed = raw.trim().lowercase()
      val parsedHost =
        if (trimmed.contains("://")) {
          runCatching { URI(trimmed).host }.getOrNull()
            ?: trimmed.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore(':')
        } else {
          trimmed.substringBefore('/').substringBefore('?').substringBefore(':')
        }
      return parsedHost.removePrefix("www.").trim('.')
    }
  }
}
