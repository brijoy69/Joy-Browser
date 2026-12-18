package com.example.dns

object CosmeticFilterEngine {

  private const val BASE_COSMETIC_CSS =
    """
    ins.adsbygoogle,
    .adsbygoogle,
    [id^="google_ads_iframe"],
    [id^="div-gpt-ad"],
    [data-ad-slot],
    [data-ad-client],
    [data-google-query-id],
    .taboola-container,
    #taboola-below-article-thumbnails,
    [id^="taboola-"],
    [data-widget-id*="taboola"],
    .OUTBRAIN,
    [data-ob-template],
    [id^="outbrain_widget"],
    [id*="mgid"],
    [id^="MarketGid"],
    [id^="ScriptRoot"],
    .mgbox,
    .ad-sticky,
    .sticky-ad,
    .floating-ad,
    .ad-floating,
    .ad-anchor,
    .bottom-ad,
    .top-ad-banner,
    #ad-overlay,
    .ad-overlay,
    .adsbox,
    .ad-banner,
    .banner-ads,
    .banner_ads,
    .iklan-banner,
    .iklan-sticky,
    .iklan-melayang,
    .iklan-popup,
    .floating-banner,
    .popup-iklan,
    .sponsored-widget,
    [aria-label="Advertisement"],
    [aria-label="Ads"],
    iframe[src*="doubleclick.net"],
    iframe[src*="googlesyndication.com"],
    iframe[src*="adsterra"],
    iframe[src*="propeller"],
    iframe[src*="exoclick"],
    iframe[src*="juicyads"],
    iframe[src*="popads"],
    iframe[src*="popcash"],
    iframe[src*="mgid"],
    iframe[src*="taboola"],
    iframe[src*="outbrain"],
    iframe[src*="adcash"],
    iframe[src*="clickadu"],
    iframe[id*="google_ads"],
    .ytp-ad-module,
    .ytp-ad-overlay-container,
    .ytp-ad-player-overlay,
    .ytp-ad-player-overlay-layout,
    .ytp-ad-action-interstitial,
    .ytp-ad-image-overlay,
    .ytp-ad-text-overlay,
    .ytp-suggested-action,
    #player-ads,
    #masthead-ad,
    ytd-ad-slot-renderer,
    ytd-in-feed-ad-layout-renderer,
    ytd-banner-promo-renderer,
    ytd-companion-slot-renderer,
    ytd-player-legacy-desktop-watch-ads-renderer,
    ytd-promoted-sparkles-web-renderer,
    ytd-enforcement-message-view-model,
    ytm-ad-slot-renderer,
    ytm-companion-slot-renderer,
    ytm-mealbar-promo-renderer,
    ytm-promoted-sparkles-web-renderer,
    ytm-promoted-sparkles-text-search-renderer,
    .vjs-ad-playing .vjs-ad-overlay,
    .jw-flag-ads .jw-overlays,
    .ima-ad-container,
    [id^="ima_"],
    .video-ads {
      display: none !important;
      visibility: hidden !important;
      height: 0 !important;
      min-height: 0 !important;
      max-height: 0 !important;
      opacity: 0 !important;
      pointer-events: none !important;
    }
    """

  private const val STRICT_MAX_COSMETIC_CSS =
    """
    a[href*="adsterra"],
    a[href*="effectivegatecpm"],
    a[href*="profitableratecpm"],
    a[href*="highperformanceformat"],
    a[href*="popads"],
    a[href*="popcash"],
    a[href*="propeller"],
    a[href*="exoclick"],
    a[href*="juicyads"],
    a[href*="clickadu"],
    a[href*="safelinku"],
    [class*="iklan"],
    [id*="iklan"],
    [class*="ad-wrapper"],
    [class*="ad-container"],
    [class*="ads-container"],
    [class*="sponsor-banner"],
    [class*="floating-ads"],
    [id*="floating-ads"],
    [class*="sticky-banner"],
    [id*="sticky-banner"],
    [class*="popup-ads"],
    [id*="popup-ads"],
    img[alt*="slot" i],
    img[alt*="gacor" i],
    img[alt*="togel" i],
    img[alt*="judol" i],
    img[src*="banner-iklan" i] {
      display: none !important;
      visibility: hidden !important;
      height: 0 !important;
      max-height: 0 !important;
      opacity: 0 !important;
      pointer-events: none !important;
    }
    """

  fun sanitizeCssSelectors(rawSelectors: Collection<String>): List<String> {
    val forbidden = setOf("*", "html", "body", "head", "main", "article", "section", "div", "a", "p", "span", "img", "video", "iframe")
    return rawSelectors
      .map { it.trim() }
      .filter { sel ->
        sel.isNotBlank() &&
          sel.length in 2..140 &&
          sel.lowercase() !in forbidden &&
          !sel.contains("{") &&
          !sel.contains("}") &&
          !sel.contains(";") &&
          !sel.contains("<") &&
          !sel.contains(">")
      }
      .distinct()
  }

  fun buildLiveCssInjectionScript(aiSelectors: Collection<String>): String {
    val safeSelectors = sanitizeCssSelectors(aiSelectors)
    if (safeSelectors.isEmpty()) return ""
    val cssRule =
      safeSelectors.joinToString(", ") +
        " { display: none !important; visibility: hidden !important; height: 0 !important; max-height: 0 !important; opacity: 0 !important; pointer-events: none !important; }"
    return """
      (function() {
        try {
          if (!document || !document.documentElement) return;
          var el = document.getElementById('joy-shield-ai-css');
          if (!el) {
            el = document.createElement('style');
            el.id = 'joy-shield-ai-css';
            (document.head || document.documentElement).appendChild(el);
          }
          el.textContent = ${jsStringLiteral(cssRule)};
          var matched = document.querySelectorAll(${jsStringLiteral(safeSelectors.joinToString(", "))});
          var count = 0;
          for (var i = 0; i < matched.length; i++) {
            if (!matched[i].dataset.joyBlocked) {
              matched[i].dataset.joyBlocked = '1';
              matched[i].style.setProperty('display', 'none', 'important');
              count++;
            }
          }
          if (count > 0 && window.JoyShieldBridge && window.JoyShieldBridge.onBlockedElements) {
            try { window.JoyShieldBridge.onBlockedElements(count); } catch (e) {}
          }
        } catch (e) {}
      })();
    """.trimIndent()
  }

  fun buildDomTelemetryScript(): String {
    return """
      (function() {
        try {
          var host = location.hostname || '';
          var scripts = [];
          var sEls = document.querySelectorAll('script[src]');
          for (var i = 0; i < sEls.length && scripts.length < 30; i++) {
            var src = sEls[i].src || '';
            if (src && src.indexOf('http') === 0) scripts.push(src.slice(0, 140));
          }
          var iframes = [];
          var fEls = document.querySelectorAll('iframe[src]');
          for (var j = 0; j < fEls.length && iframes.length < 20; j++) {
            var fsrc = fEls[j].src || '';
            if (fsrc && fsrc.indexOf('http') === 0) iframes.push(fsrc.slice(0, 140));
          }
          var candidates = [];
          var allEls = document.querySelectorAll('div, aside, section, a, ins, iframe, img, figure');
          var vw = window.innerWidth || 360;
          var vh = window.innerHeight || 640;
          for (var k = 0; k < allEls.length && candidates.length < 40; k++) {
            var el = allEls[k];
            if (el.dataset && el.dataset.joyBlocked === '1') continue;
            var cs = window.getComputedStyle(el);
            if (!cs || cs.display === 'none' || cs.visibility === 'hidden') continue;
            var rect = el.getBoundingClientRect();
            if (rect.width < 20 || rect.height < 16) continue;
            var id = (el.id || '').trim();
            var cls = (typeof el.className === 'string' ? el.className : '').trim();
            var href = el.getAttribute('href') || '';
            var srcAttr = el.getAttribute('src') || '';
            var alt = el.getAttribute('alt') || '';
            var pos = cs.position || '';
            var z = parseInt(cs.zIndex, 10) || 0;
            var isFloating = (pos === 'fixed' || pos === 'sticky' || (pos === 'absolute' && z >= 50));
            var hasAdSignal = /(ad|ads|iklan|banner|promo|sponsor|popup|pop|slot|gacor|togel|judol|taboola|outbrain|mgid|widget)/i.test(id + ' ' + cls + ' ' + href + ' ' + srcAttr + ' ' + alt);
            if (isFloating || hasAdSignal) {
              candidates.push({
                tag: el.tagName.toLowerCase(),
                id: id.slice(0, 50),
                cls: cls.slice(0, 80),
                pos: pos,
                z: z,
                w: Math.round(rect.width),
                h: Math.round(rect.height),
                href: href.slice(0, 100),
                src: srcAttr.slice(0, 100),
                text: (el.innerText || alt || '').replace(/\s+/g, ' ').trim().slice(0, 60)
              });
            }
          }
          return JSON.stringify({
            url: location.href.slice(0, 160),
            host: host,
            vw: vw,
            vh: vh,
            scripts: scripts,
            iframes: iframes,
            candidates: candidates
          });
        } catch (e) {
          return JSON.stringify({ error: String(e) });
        }
      })();
    """.trimIndent()
  }

  fun buildShieldScript(
    aggressiveMode: Boolean,
    strictMaxMode: Boolean,
    blockPopups: Boolean,
    aiSelectors: Collection<String> = emptySet(),
    notificationProtection: Boolean = true,
    notificationAllowed: Boolean = false,
    fingerprintingProtection: Boolean = false,
  ): String {
    val sanitizedBase = BASE_COSMETIC_CSS.trim().replace("\n", " ").replace(Regex("\\s+"), " ")
    val sanitizedStrict =
      if (strictMaxMode) STRICT_MAX_COSMETIC_CSS.trim().replace("\n", " ").replace(Regex("\\s+"), " ") else ""
    val combinedStaticCss = "$sanitizedBase $sanitizedStrict".trim()

    val safeAiSelectors = sanitizeCssSelectors(aiSelectors)
    val aiCssRule =
      if (safeAiSelectors.isNotEmpty()) {
        safeAiSelectors.joinToString(", ") +
          " { display: none !important; visibility: hidden !important; height: 0 !important; max-height: 0 !important; opacity: 0 !important; pointer-events: none !important; }"
      } else ""

    return """
      (function() {
        try {
          if (!document || !document.documentElement) return;

          var baseStyle = document.getElementById('joy-shield-cosmetic-css');
          if (!baseStyle) {
            baseStyle = document.createElement('style');
            baseStyle.id = 'joy-shield-cosmetic-css';
            (document.head || document.documentElement).appendChild(baseStyle);
          }
          baseStyle.textContent = ${jsStringLiteral(combinedStaticCss)};

          if (${jsStringLiteral(aiCssRule)}.length > 0) {
            var aiStyle = document.getElementById('joy-shield-ai-css');
            if (!aiStyle) {
              aiStyle = document.createElement('style');
              aiStyle.id = 'joy-shield-ai-css';
              (document.head || document.documentElement).appendChild(aiStyle);
            }
            aiStyle.textContent = ${jsStringLiteral(aiCssRule)};
          }

          var reportBlocked = function(count) {
            if (count > 0 && window.JoyShieldBridge && window.JoyShieldBridge.onBlockedElements) {
              try { window.JoyShieldBridge.onBlockedElements(count); } catch (e) {}
            }
          };

          var adUrlRegex = /(popads|popcash|propeller|adsterra|effectivegatecpm|profitableratecpm|highperformanceformat|topcreativeformat|exoclick|juicyads|clickadu|hilltopads|admaven|galaksion|evadav|adcash|doubleclick|googlesyndication|aclk|taboola|outbrain|mgid|shorte\.st|adf\.ly|safelinku|linkvertise|slot-gacor|maxwin|judol|clickid=|zoneid=|\/afu\.php)/i;

          // Pop-up & popunder blocker
          if ($blockPopups && !window.__joyPopupGuard) {
            window.__joyPopupGuard = true;
            var origOpen = window.open;
            window.open = function(url, name, specs) {
              var u = url ? String(url) : '';
              if (!u || u === 'about:blank' || adUrlRegex.test(u) || $strictMaxMode) {
                reportBlocked(1);
                if (window.JoyShieldBridge && window.JoyShieldBridge.onPopupBlocked) {
                  try { window.JoyShieldBridge.onPopupBlocked(u); } catch (e) {}
                }
                return null;
              }
              return origOpen ? origOpen.apply(window, arguments) : null;
            };
          }

          // Notification permission request spam guard (controllable + site allowlist)
          if ($notificationProtection && !$notificationAllowed && !window.__joyNotifyGuard) {
            window.__joyNotifyGuard = true;
            if (window.Notification && window.Notification.requestPermission) {
              try {
                window.Notification.requestPermission = function() {
                  if (window.JoyShieldBridge && window.JoyShieldBridge.onNotificationBlocked) {
                    try { window.JoyShieldBridge.onNotificationBlocked(location.hostname || ''); } catch (e) {}
                  }
                  return Promise.resolve('denied');
                };
              } catch (e) {}
            }
          }

          // Subtle Maximum-mode anti-fingerprinting hardening (hardwareConcurrency / deviceMemory clamp)
          if ($fingerprintingProtection && !window.__joyFingerprintGuard) {
            window.__joyFingerprintGuard = true;
            try {
              if (navigator && Object.defineProperty) {
                Object.defineProperty(navigator, 'hardwareConcurrency', { get: function() { return 4; } });
                if ('deviceMemory' in navigator) {
                  Object.defineProperty(navigator, 'deviceMemory', { get: function() { return 4; } });
                }
              }
            } catch (e) {}
          }

          // Strict click-capture hijack guard (kills invisible overlays, video click-traps & ad redirects)
          if ($strictMaxMode && !window.__joyClickCaptureGuard) {
            window.__joyClickCaptureGuard = true;
            document.addEventListener('click', function(ev) {
              try {
                var target = ev.target;
                if (!target) return;
                var anchor = target.closest ? target.closest('a') : null;
                if (anchor && anchor.href) {
                  var href = String(anchor.href);
                  if (adUrlRegex.test(href)) {
                    ev.preventDefault();
                    ev.stopImmediatePropagation();
                    anchor.style.setProperty('display', 'none', 'important');
                    reportBlocked(1);
                    return false;
                  }
                }
                var cs = window.getComputedStyle(target);
                if (cs && (cs.position === 'fixed' || cs.position === 'absolute') && parseInt(cs.zIndex, 10) >= 20) {
                  var rect = target.getBoundingClientRect();
                  var vw = window.innerWidth || 360;
                  var vh = window.innerHeight || 640;
                  var emptyText = (target.innerText || '').trim().length === 0;
                  var isInvisible = parseFloat(cs.opacity) <= 0.06 || cs.backgroundColor === 'rgba(0, 0, 0, 0)';
                  var noControls = !(target.querySelector && target.querySelector('video, button, input, [role="slider"]'));
                  var coversScreen = rect.width >= vw * 0.68 && rect.height >= vh * 0.55;
                  var overlapsVideo = false;
                  if (!coversScreen && rect.width >= 120 && rect.height >= 80 && noControls && (emptyText || isInvisible)) {
                    var vids = document.querySelectorAll('video, iframe[src]');
                    for (var vi = 0; vi < vids.length; vi++) {
                      var vr = vids[vi].getBoundingClientRect();
                      if (vr.width >= 120 && vr.height >= 80 &&
                          rect.left <= vr.left + 20 && rect.right >= vr.right - 20 &&
                          rect.top <= vr.top + 20 && rect.bottom >= vr.bottom - 20 &&
                          target !== vids[vi] && !vids[vi].contains(target)) {
                        overlapsVideo = true;
                        break;
                      }
                    }
                  }
                  if ((coversScreen && (emptyText || isInvisible) && noControls) || overlapsVideo) {
                    ev.preventDefault();
                    ev.stopImmediatePropagation();
                    target.style.setProperty('display', 'none', 'important');
                    target.style.setProperty('pointer-events', 'none', 'important');
                    reportBlocked(1);
                    return false;
                  }
                }
              } catch (err) {}
            }, true);
          }

          // Active Video Ad Skipper + State Restorer (pre-roll & mid-roll support)
          var skipVideoAdsNow = function() {
            var skipped = 0;
            try {
              // 1. Click any visible Skip Ad button (YouTube, IMA, JWPlayer, Video.js, streaming)
              var skipBtns = document.querySelectorAll(
                '.ytp-ad-skip-button, .ytp-skip-ad-button, .ytp-ad-skip-button-modern, ' +
                '.ytp-ad-skip-button-slot button, .videoAdUiSkipButton, .vast-skip-button, ' +
                'button[class*="skip-ad" i], button[class*="skipAd" i], ' +
                'button[aria-label*="Skip Ad" i], button[aria-label*="Lewati" i]'
              );
              for (var s = 0; s < skipBtns.length; s++) {
                var sb = skipBtns[s];
                if (sb && sb.offsetParent !== null && !sb.disabled) {
                  sb.click();
                  skipped++;
                }
              }

              // 2. Dismiss anti-adblock / YT enforcement popups cleanly
              var enforcement = document.querySelector('ytd-enforcement-message-view-model, tp-yt-paper-dialog:has(ytd-enforcement-message-view-model)');
              if (enforcement && !enforcement.dataset.joyBlocked) {
                enforcement.dataset.joyBlocked = '1';
                enforcement.style.setProperty('display', 'none', 'important');
                skipped++;
              }

              // 3. Fast-forward unskippable video ads & restore normal playback when finished
              var adPlayer = document.querySelector(
                '.html5-video-player.ad-showing, .html5-video-player.ad-interrupting, ' +
                '.jw-flag-ads, .vjs-ad-playing, [class*="ad-showing"]'
              );
              var videos = document.querySelectorAll('video');
              for (var v = 0; v < videos.length; v++) {
                var vid = videos[v];
                var insideAd = !!adPlayer && (adPlayer.contains(vid) || adPlayer === vid);
                if (!insideAd && vid.closest) {
                  insideAd = !!vid.closest('.ad-showing, .ad-interrupting, .jw-flag-ads, .vjs-ad-playing, .ima-ad-container, [id*="ad-container" i]');
                }
                if (insideAd) {
                  if (!vid.dataset.joyAdMuted) {
                    vid.dataset.joyPrevMuted = vid.muted ? '1' : '0';
                    vid.dataset.joyAdMuted = '1';
                  }
                  vid.muted = true;
                  try { vid.playbackRate = 16; } catch (e) {}
                  if (isFinite(vid.duration) && vid.duration > 0.2 && vid.currentTime < vid.duration - 0.1) {
                    vid.currentTime = vid.duration - 0.05;
                  }
                  skipped++;
                } else if (vid.dataset.joyAdMuted === '1') {
                  vid.muted = (vid.dataset.joyPrevMuted === '1');
                  try { vid.playbackRate = 1; } catch (e) {}
                  delete vid.dataset.joyAdMuted;
                  delete vid.dataset.joyPrevMuted;
                }
              }

              // 4. Neutralize invisible overlay shields sitting directly over <video> or embed iframes
              if ($strictMaxMode || $aggressiveMode) {
                var vidsForShield = document.querySelectorAll('video, iframe[src]');
                for (var p = 0; p < vidsForShield.length && p < 8; p++) {
                  var vr = vidsForShield[p].getBoundingClientRect();
                  if (vr.width < 140 || vr.height < 90) continue;
                  var parentBox = vidsForShield[p].parentElement;
                  if (!parentBox) continue;
                  var overlays = parentBox.querySelectorAll(':scope > a, :scope > div, :scope > span');
                  for (var oi = 0; oi < overlays.length; oi++) {
                    var ov = overlays[oi];
                    if (ov === vidsForShield[p] || ov.contains(vidsForShield[p]) || (ov.dataset && ov.dataset.joyBlocked)) continue;
                    var ocs = window.getComputedStyle(ov);
                    if (!ocs || (ocs.position !== 'absolute' && ocs.position !== 'fixed')) continue;
                    if (ov.querySelector && ov.querySelector('button, input, video, [role="slider"], .vjs-control-bar, .jw-controls, .plyr__controls')) continue;
                    var or = ov.getBoundingClientRect();
                    var matchesPlayer = or.width >= vr.width * 0.7 && or.height >= vr.height * 0.65;
                    var looksEmpty = (ov.innerText || '').trim().length === 0 || parseFloat(ocs.opacity) <= 0.08;
                    if (matchesPlayer && (looksEmpty || ov.tagName === 'A')) {
                      ov.dataset.joyBlocked = '1';
                      ov.style.setProperty('display', 'none', 'important');
                      ov.style.setProperty('pointer-events', 'none', 'important');
                      skipped++;
                    }
                  }
                }
              }
            } catch (e) {}
            return skipped;
          };

          if (window.__joyShieldObserverInstalled) {
            reportBlocked(skipVideoAdsNow());
            return;
          }
          window.__joyShieldObserverInstalled = true;

          var aggressive = $aggressiveMode;
          var strictMax = $strictMaxMode;
          var adSelector = [
            'ins.adsbygoogle',
            '[id^="google_ads_iframe"]',
            '[id^="div-gpt-ad"]',
            '[data-ad-slot]',
            '[data-ad-client]',
            '.taboola-container',
            '[id^="taboola-"]',
            '.OUTBRAIN',
            '[id*="mgid"]',
            '.ad-sticky',
            '.sticky-ad',
            '.floating-ad',
            '.ad-floating',
            '.ad-anchor',
            '.bottom-ad',
            '#ad-overlay',
            '.ad-overlay',
            '.iklan-banner',
            '.iklan-sticky',
            '.iklan-melayang',
            '.iklan-popup',
            '.popup-iklan',
            '[class*="iklan"]',
            '[id*="iklan"]',
            'ytd-ad-slot-renderer',
            'ytd-in-feed-ad-layout-renderer',
            'ytd-companion-slot-renderer',
            'ytm-ad-slot-renderer',
            'ytm-companion-slot-renderer',
            'ytm-mealbar-promo-renderer',
            'ytm-promoted-sparkles-web-renderer',
            'ytm-promoted-sparkles-text-search-renderer',
            '.ima-ad-container',
            'iframe[src*="doubleclick"]',
            'iframe[src*="googlesyndication"]',
            'iframe[src*="adsterra"]',
            'iframe[src*="exoclick"]',
            'iframe[src*="popads"]',
            'iframe[src*="mgid"]'
          ].join(',');

          var cleanStubbornAds = function() {
            var blockedNow = 0;

            var nodes = document.querySelectorAll(adSelector);
            for (var i = 0; i < nodes.length; i++) {
              var el = nodes[i];
              if (!el.dataset.joyBlocked) {
                el.dataset.joyBlocked = '1';
                el.style.setProperty('display', 'none', 'important');
                blockedNow++;
              }
            }

            if (aggressive || strictMax) {
              var vw = window.innerWidth || document.documentElement.clientWidth || 360;
              var vh = window.innerHeight || document.documentElement.clientHeight || 640;
              var fixedEls = document.querySelectorAll('div, a, aside, section, iframe, center');
              var maxScan = Math.min(fixedEls.length, 380);
              for (var j = 0; j < maxScan; j++) {
                var item = fixedEls[j];
                if (item.dataset && item.dataset.joyChecked) continue;
                if (item.dataset) item.dataset.joyChecked = '1';
                var cs = window.getComputedStyle(item);
                if (!cs) continue;
                var pos = cs.position;
                if (pos !== 'fixed' && pos !== 'absolute' && pos !== 'sticky') continue;
                var z = parseInt(cs.zIndex, 10);
                if (isNaN(z) || z < (strictMax ? 50 : 999)) continue;

                var rect = item.getBoundingClientRect();
                var coversLargeArea = rect.width >= vw * 0.72 && rect.height >= vh * 0.62;
                var isTransparentClickTrap = (parseFloat(cs.opacity) <= 0.05 || cs.backgroundColor === 'rgba(0, 0, 0, 0)') && (item.tagName === 'A' || (item.innerText || '').trim().length === 0);
                var attrBlob = (item.id || '') + ' ' + (typeof item.className === 'string' ? item.className : '') + ' ' + (item.innerHTML || '').slice(0, 220);
                var hasStickyAdHint = /(ad|iklan|banner|promo|sponsor|popup|popunder|slot|gacor|togel|judol|maxwin|adsterra|mgid)/i.test(attrBlob);
                var isStickyBannerBox = (pos === 'fixed' || pos === 'sticky') && rect.width >= vw * 0.6 && rect.height <= vh * 0.32 && (hasStickyAdHint || (strictMax && item.querySelector && item.querySelector('a > img[src*="http"], iframe')));

                if ((coversLargeArea && isTransparentClickTrap) || isStickyBannerBox) {
                  item.dataset.joyBlocked = '1';
                  item.style.setProperty('display', 'none', 'important');
                  item.style.setProperty('pointer-events', 'none', 'important');
                  blockedNow++;
                }
              }

              blockedNow += skipVideoAdsNow();

              if (document.body && window.getComputedStyle(document.body).overflow === 'hidden') {
                var hiddenAds = document.querySelectorAll('[data-joy-blocked="1"]');
                if (hiddenAds.length > 0) {
                  document.body.style.setProperty('overflow', 'auto', 'important');
                }
              }
            }

            reportBlocked(blockedNow);
          };

          cleanStubbornAds();

          // Lightweight video-ad monitor runs ONLY while a <video> is on the page (catches mid-rolls)
          if (aggressive || strictMax) {
            setInterval(function() {
              if (document.hidden) return;
              if (document.querySelector('video, .ad-showing, .ad-interrupting')) {
                var n = skipVideoAdsNow();
                if (n > 0) reportBlocked(n);
              }
            }, 350);
          }

          var debounceTimer = null;
          var observer = new MutationObserver(function() {
            if (debounceTimer) return;
            debounceTimer = setTimeout(function() {
              debounceTimer = null;
              cleanStubbornAds();
            }, 220);
          });
          observer.observe(document.documentElement, { childList: true, subtree: true });
        } catch (err) {}
      })();
    """.trimIndent()
  }

  private fun jsStringLiteral(raw: String): String {
    val escaped =
      raw
        .replace("\\", "\\\\")
        .replace("'", "\\'")
        .replace("\r", "")
        .replace("\n", " ")
    return "'$escaped'"
  }
}
