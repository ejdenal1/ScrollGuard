package com.reels.scrollguard.policy

object ContentRuleScripts {
    const val JS_BRIDGE_NAME: String = "ScrollGuardBridge"

    fun instagramFeedScript(): String = """
        (function() {
            'use strict';
            try {
                var STYLE_ID = 'scrollguard-ig-feed-style';
                var CSS = [
                    'a[href="/reels"], a[href="/reels/"], a[href^="/reels/"], a[href$="/reels/"],',
                    'a[href="/explore"], a[href="/explore/"], a[href^="/explore/"],',
                    'svg[aria-label="Reels" i], svg[aria-label="Explore" i],',
                    '[aria-label="Reels" i], [aria-label="Explore" i] {',
                    '  display: none !important;',
                    '  visibility: hidden !important;',
                    '  pointer-events: none !important;',
                    '}'
                ].join('\n');

                function ensureStyle(id, cssText) {
                    var root = document.head || document.documentElement;
                    if (!root) return;
                    var existing = document.getElementById(id);
                    if (existing) {
                        if (existing.textContent !== cssText) {
                            existing.textContent = cssText;
                        }
                        return;
                    }
                    var style = document.createElement('style');
                    style.id = id;
                    style.textContent = cssText;
                    root.appendChild(style);
                }

                function hideElement(el) {
                    if (!el || el.nodeName === 'NAV' || el.nodeName === 'BODY' || el.nodeName === 'HTML') return;
                    el.style.setProperty('display', 'none', 'important');
                    el.setAttribute('aria-hidden', 'true');
                }

                function sweepInstagramFeed() {
                    ensureStyle(STYLE_ID, CSS);
                    var selectors = [
                        'a[href="/reels"]',
                        'a[href="/reels/"]',
                        'a[href^="/reels/"]',
                        'a[href$="/reels/"]',
                        'a[href="/explore"]',
                        'a[href="/explore/"]',
                        'a[href^="/explore/"]',
                        '[aria-label="Reels" i]',
                        '[aria-label="Explore" i]'
                    ];
                    var nodes = document.querySelectorAll(selectors.join(','));
                    for (var i = 0; i < nodes.length; i++) {
                        var el = nodes[i];
                        var wrapper = el.closest ? el.closest('a, [role="link"], [role="tab"]') : null;
                        hideElement(wrapper || el);
                    }

                    var navItems = document.querySelectorAll('nav a, [role="navigation"] a, [role="tablist"] [role="tab"]');
                    for (var j = 0; j < navItems.length; j++) {
                        var item = navItems[j];
                        var label = (item.textContent || '').trim().toLowerCase();
                        if (label === 'reels' || label === 'explore') {
                            hideElement(item);
                        }
                    }

                    var headings = document.querySelectorAll('span, h2, h3, div');
                    for (var k = 0; k < headings.length; k++) {
                        var h = headings[k];
                        if (h.children && h.children.length > 0) continue;
                        var text = (h.textContent || '').trim().toLowerCase();
                        if (text === 'suggested for you' || text === 'suggested reels') {
                            var card = h.closest ? h.closest('article') : null;
                            if (!card && h.closest) {
                                var sec = h.closest('section');
                                if (sec && (!sec.querySelector || (!sec.querySelector('main') && sec.querySelectorAll('article').length <= 1))) {
                                    card = sec;
                                }
                            }
                            hideElement(card || h);
                        }
                    }
                }

                var sweepScheduled = false;
                function scheduleSweep() {
                    if (sweepScheduled) return;
                    sweepScheduled = true;
                    var raf = window.requestAnimationFrame || function(cb) { return window.setTimeout(cb, 16); };
                    raf(function() {
                        sweepScheduled = false;
                        sweepInstagramFeed();
                    });
                }

                sweepInstagramFeed();

                if (!window.__sgIgFeedObserverInstalled) {
                    var target = document.documentElement;
                    if (target && typeof MutationObserver !== 'undefined') {
                        window.__sgIgFeedObserverInstalled = true;
                        var observer = new MutationObserver(function() {
                            scheduleSweep();
                        });
                        observer.observe(target, { childList: true, subtree: true });
                    }
                }

                window.__sgSpaCallbacks = window.__sgSpaCallbacks || {};
                window.__sgSpaCallbacks['ig_feed'] = scheduleSweep;

                if (!window.__sgIgFeedGuardInstalled) {
                    window.__sgIgFeedGuardInstalled = true;
                }

                if (!window.__sgSpaHooked) {
                    window.__sgSpaHooked = true;
                    var lastUrl = window.location.href;
                    var onRoute = function() {
                        if (window.location.href !== lastUrl) {
                            lastUrl = window.location.href;
                            var bridge = window.$JS_BRIDGE_NAME;
                            if (bridge && typeof bridge.onSpaRouteChanged === 'function') {
                                bridge.onSpaRouteChanged(window.location.href);
                            }
                        }
                        var cbs = window.__sgSpaCallbacks || {};
                        for (var key in cbs) {
                            if (Object.prototype.hasOwnProperty.call(cbs, key) && typeof cbs[key] === 'function') {
                                try { cbs[key](); } catch (e) {}
                            }
                        }
                    };
                    window.__sgSpaOnRoute = onRoute;
                    var origPushState = history.pushState;
                    history.pushState = function() {
                        var res = origPushState.apply(this, arguments);
                        onRoute();
                        return res;
                    };
                    var origReplaceState = history.replaceState;
                    history.replaceState = function() {
                        var res = origReplaceState.apply(this, arguments);
                        onRoute();
                        return res;
                    };
                    window.addEventListener('popstate', onRoute);
                    window.addEventListener('hashchange', onRoute);
                }
            } catch (e) {}
        })();
    """.trimIndent()

    fun youtubeFeedScript(): String = """
        (function() {
            'use strict';
            try {
                var STYLE_ID = 'scrollguard-yt-feed-style';
                var CSS = [
                    'ytm-pivot-bar-item-renderer:has(.pivot-shorts),',
                    'ytm-pivot-bar-item-renderer:has(a[href*="/shorts"]),',
                    'ytm-reel-shelf-renderer,',
                    'ytd-reel-shelf-renderer,',
                    'ytm-rich-section-renderer:has(ytm-reel-shelf-renderer),',
                    'ytd-rich-section-renderer:has(ytd-reel-shelf-renderer),',
                    'ytm-rich-item-renderer:has(a[href^="/shorts/"]),',
                    'ytm-video-with-context-renderer:has(a[href^="/shorts/"]),',
                    'ytm-video-with-context-renderer:has([data-style="SHORTS"]),',
                    'ytm-compact-video-renderer:has(a[href^="/shorts/"]),',
                    'ytd-rich-item-renderer:has(a[href^="/shorts/"]),',
                    'ytd-video-renderer:has(a[href^="/shorts/"]),',
                    'yt-chip-cloud-chip-renderer:has([title="Shorts"]),',
                    'a[href="/shorts"], a[href="/shorts/"] {',
                    '  display: none !important;',
                    '  visibility: hidden !important;',
                    '  pointer-events: none !important;',
                    '}'
                ].join('\n');

                function ensureStyle(id, cssText) {
                    var root = document.head || document.documentElement;
                    if (!root) return;
                    var existing = document.getElementById(id);
                    if (existing) {
                        if (existing.textContent !== cssText) {
                            existing.textContent = cssText;
                        }
                        return;
                    }
                    var style = document.createElement('style');
                    style.id = id;
                    style.textContent = cssText;
                    root.appendChild(style);
                }

                function hideAndPause(el) {
                    if (!el) return;
                    el.style.setProperty('display', 'none', 'important');
                    el.setAttribute('aria-hidden', 'true');
                    var videos = el.querySelectorAll ? el.querySelectorAll('video') : [];
                    for (var i = 0; i < videos.length; i++) {
                        try { videos[i].pause(); } catch (e) {}
                    }
                }

                function sweepYouTubeFeed() {
                    ensureStyle(STYLE_ID, CSS);

                    var pivotItems = document.querySelectorAll('ytm-pivot-bar-item-renderer');
                    for (var i = 0; i < pivotItems.length; i++) {
                        var pivot = pivotItems[i];
                        var hasShortsPivot = pivot.querySelector('.pivot-shorts, a[href*="/shorts"]');
                        var label = (pivot.textContent || '').trim().toLowerCase();
                        if (hasShortsPivot || label === 'shorts') {
                            hideAndPause(pivot);
                        }
                    }

                    var shelves = document.querySelectorAll('ytm-reel-shelf-renderer, ytd-reel-shelf-renderer');
                    for (var j = 0; j < shelves.length; j++) {
                        hideAndPause(shelves[j]);
                    }

                    var richSections = document.querySelectorAll('ytm-rich-section-renderer, ytd-rich-section-renderer');
                    for (var r = 0; r < richSections.length; r++) {
                        var section = richSections[r];
                        if (section.querySelector('ytm-reel-shelf-renderer, ytd-reel-shelf-renderer, a[href^="/shorts/"]')) {
                            hideAndPause(section);
                        }
                    }

                    var cards = document.querySelectorAll(
                        'ytm-rich-item-renderer, ytm-video-with-context-renderer, ytm-compact-video-renderer, ytd-rich-item-renderer, ytd-video-renderer'
                    );
                    for (var c = 0; c < cards.length; c++) {
                        var card = cards[c];
                        if (card.querySelector('a[href^="/shorts/"], [data-style="SHORTS"], [overlay-style="SHORTS"]')) {
                            hideAndPause(card);
                        }
                    }

                    var chips = document.querySelectorAll('ytm-chip-cloud-chip-renderer, yt-chip-cloud-chip-renderer');
                    for (var ch = 0; ch < chips.length; ch++) {
                        var chip = chips[ch];
                        var chipText = (chip.textContent || '').trim().toLowerCase();
                        if (chipText === 'shorts' || chip.querySelector('[title="Shorts"]')) {
                            hideAndPause(chip);
                        }
                    }

                    var directLinks = document.querySelectorAll('a[href="/shorts"], a[href="/shorts/"]');
                    for (var d = 0; d < directLinks.length; d++) {
                        hideAndPause(directLinks[d]);
                    }
                }

                var sweepScheduled = false;
                function scheduleSweep() {
                    if (sweepScheduled) return;
                    sweepScheduled = true;
                    var raf = window.requestAnimationFrame || function(cb) { return window.setTimeout(cb, 16); };
                    raf(function() {
                        sweepScheduled = false;
                        sweepYouTubeFeed();
                    });
                }

                sweepYouTubeFeed();

                if (!window.__sgYtFeedObserverInstalled) {
                    var target = document.documentElement;
                    if (target && typeof MutationObserver !== 'undefined') {
                        window.__sgYtFeedObserverInstalled = true;
                        var observer = new MutationObserver(function() {
                            scheduleSweep();
                        });
                        observer.observe(target, { childList: true, subtree: true });
                    }
                }

                window.__sgSpaCallbacks = window.__sgSpaCallbacks || {};
                window.__sgSpaCallbacks['yt_feed'] = scheduleSweep;

                if (!window.__sgYtFeedGuardInstalled) {
                    window.__sgYtFeedGuardInstalled = true;
                }

                if (!window.__sgSpaHooked) {
                    window.__sgSpaHooked = true;
                    var lastUrl = window.location.href;
                    var onRoute = function() {
                        if (window.location.href !== lastUrl) {
                            lastUrl = window.location.href;
                            var bridge = window.$JS_BRIDGE_NAME;
                            if (bridge && typeof bridge.onSpaRouteChanged === 'function') {
                                bridge.onSpaRouteChanged(window.location.href);
                            }
                        }
                        var cbs = window.__sgSpaCallbacks || {};
                        for (var key in cbs) {
                            if (Object.prototype.hasOwnProperty.call(cbs, key) && typeof cbs[key] === 'function') {
                                try { cbs[key](); } catch (e) {}
                            }
                        }
                    };
                    window.__sgSpaOnRoute = onRoute;
                    var origPushState = history.pushState;
                    history.pushState = function() {
                        var res = origPushState.apply(this, arguments);
                        onRoute();
                        return res;
                    };
                    var origReplaceState = history.replaceState;
                    history.replaceState = function() {
                        var res = origReplaceState.apply(this, arguments);
                        onRoute();
                        return res;
                    };
                    window.addEventListener('popstate', onRoute);
                    window.addEventListener('hashchange', onRoute);
                }

                if (!window.__sgYtNavHooked && typeof window.__sgSpaOnRoute === 'function') {
                    window.__sgYtNavHooked = true;
                    window.addEventListener('yt-navigate-start', window.__sgSpaOnRoute);
                    window.addEventListener('yt-navigate-finish', window.__sgSpaOnRoute);
                    window.addEventListener('yt-page-data-updated', window.__sgSpaOnRoute);
                }
            } catch (e) {}
        })();
    """.trimIndent()

    fun singleReelPlayerScript(): String = buildSinglePlayerScript(
        guardFlag = "__sgReelPlayerGuardInstalled",
        observerFlag = "__sgReelObserverInstalled",
        styleId = "scrollguard-single-reel-style",
        surfaceName = "instagram_reel",
        completionCallbackName = "onSingleReelEnded",
        includeYouTubeNavEvents = false,
    )

    fun singleShortPlayerScript(): String = buildSinglePlayerScript(
        guardFlag = "__sgShortPlayerGuardInstalled",
        observerFlag = "__sgShortObserverInstalled",
        styleId = "scrollguard-single-short-style",
        surfaceName = "youtube_short",
        completionCallbackName = "onSingleShortEnded",
        includeYouTubeNavEvents = true,
    )

    private fun buildSinglePlayerScript(
        guardFlag: String,
        observerFlag: String,
        styleId: String,
        surfaceName: String,
        completionCallbackName: String,
        includeYouTubeNavEvents: Boolean,
    ): String {
        val ytEventHooks = if (includeYouTubeNavEvents) {
            """
                if (!window.__sgYtNavHooked && typeof window.__sgSpaOnRoute === 'function') {
                    window.__sgYtNavHooked = true;
                    window.addEventListener('yt-navigate-start', window.__sgSpaOnRoute);
                    window.addEventListener('yt-navigate-finish', window.__sgSpaOnRoute);
                    window.addEventListener('yt-page-data-updated', window.__sgSpaOnRoute);
                }
            """.trimEnd()
        } else {
            ""
        }

        return """
        (function() {
            'use strict';
            try {
                var STYLE_ID = '$styleId';
                var SWIPE_THRESHOLD_PX = 24;
                var CSS = [
                    'html, body {',
                    '  overflow: hidden !important;',
                    '  overscroll-behavior: none !important;',
                    '  touch-action: manipulation !important;',
                    '}',
                    'a[href="/reels"], a[href="/reels/"], a[href="/explore"], a[href="/explore/"],',
                    'ytm-pivot-bar-renderer, #navigation-button-up, #navigation-button-down,',
                    '[aria-label*="Next" i][aria-label*="Short" i],',
                    '[aria-label*="Previous" i][aria-label*="Short" i] {',
                    '  display: none !important;',
                    '  pointer-events: none !important;',
                    '}'
                ].join('\n');

                function ensureStyle(id, cssText) {
                    var root = document.head || document.documentElement;
                    if (!root) return;
                    var existing = document.getElementById(id);
                    if (existing) {
                        if (existing.textContent !== cssText) {
                            existing.textContent = cssText;
                        }
                        return;
                    }
                    var style = document.createElement('style');
                    style.id = id;
                    style.textContent = cssText;
                    root.appendChild(style);
                }

                function installLoopSetterGuard() {
                    if (window.__sgLoopPropertyGuarded) return;
                    window.__sgLoopPropertyGuarded = true;
                    try {
                        if (typeof HTMLMediaElement !== 'undefined' && HTMLMediaElement.prototype) {
                            Object.defineProperty(HTMLMediaElement.prototype, 'loop', {
                                configurable: true,
                                get: function() { return false; },
                                set: function() {
                                    try { this.removeAttribute('loop'); } catch (e) {}
                                }
                            });
                        }
                    } catch (e) {}
                }

                var hookedVideos = typeof WeakSet !== 'undefined' ? new WeakSet() : null;

                function emitCompletion(video) {
                    try { video.pause(); } catch (e) {}
                    var bridge = window.$JS_BRIDGE_NAME;
                    if (bridge && typeof bridge.$completionCallbackName === 'function') {
                        bridge.$completionCallbackName();
                    }
                }

                function attachVideoGuard(video) {
                    if (!video) return;
                    try {
                        video.loop = false;
                        video.removeAttribute('loop');
                    } catch (e) {}

                    if (hookedVideos && hookedVideos.has(video)) return;
                    if (hookedVideos) hookedVideos.add(video);

                    var prevTime = 0;
                    var emitted = false;

                    function completeVideo() {
                        prevTime = 0;
                        emitCompletion(video);
                    }

                    video.addEventListener('seeking', function() {
                        var current = video.currentTime || 0;
                        var minPrev = Math.min(1.0, (video.duration || 2) * 0.6);
                        var atEndLoop = current < 0.35 && prevTime > minPrev && (!video.duration || prevTime >= video.duration - 0.9);
                        if (!atEndLoop) {
                            prevTime = current;
                        }
                    });

                    video.addEventListener('play', function() {
                        if ((video.currentTime || 0) < 0.35) {
                            emitted = false;
                            prevTime = video.currentTime || 0;
                        }
                    });

                    video.addEventListener('ended', function() {
                        prevTime = 0;
                        if (emitted) return;
                        emitted = true;
                        completeVideo();
                    });

                    video.addEventListener('timeupdate', function() {
                        var current = video.currentTime || 0;
                        var threshold = Math.min(1.0, (video.duration || 2.0) * 0.6);
                        if (!video.seeking && prevTime > threshold && current < 0.5) {
                            if (!emitted) {
                                emitted = true;
                                completeVideo();
                                return;
                            }
                        }
                        prevTime = current;
                    });
                }

                function sweepVideosAndUi() {
                    ensureStyle(STYLE_ID, CSS);
                    var videos = document.querySelectorAll('video');
                    for (var i = 0; i < videos.length; i++) {
                        attachVideoGuard(videos[i]);
                    }
                }

                installLoopSetterGuard();
                sweepVideosAndUi();

                if (!window.$observerFlag) {
                    var target = document.documentElement;
                    if (target && typeof MutationObserver !== 'undefined') {
                        window.$observerFlag = true;
                        var observer = new MutationObserver(function(mutations) {
                            for (var i = 0; i < mutations.length; i++) {
                                var m = mutations[i];
                                if (m.type === 'attributes' && m.attributeName === 'loop' && m.target) {
                                    attachVideoGuard(m.target);
                                }
                            }
                            sweepVideosAndUi();
                        });
                        observer.observe(target, {
                            childList: true,
                            subtree: true,
                            attributes: true,
                            attributeFilter: ['loop']
                        });
                    }
                }

                if (!window.$guardFlag) {
                    window.$guardFlag = true;

                    var lastSwipeNotifyMs = 0;
                    function notifySwipeAttempted() {
                        var now = Date.now();
                        if (now - lastSwipeNotifyMs < 400) return;
                        lastSwipeNotifyMs = now;
                        var bridge = window.$JS_BRIDGE_NAME;
                        if (bridge && typeof bridge.onSwipeAttempted === 'function') {
                            bridge.onSwipeAttempted('$surfaceName');
                        }
                    }

                    var startX = 0;
                    var startY = 0;
                    var swipeFired = false;

                    window.addEventListener('touchstart', function(e) {
                        if (!e.touches || e.touches.length === 0) return;
                        startX = e.touches[0].clientX;
                        startY = e.touches[0].clientY;
                        swipeFired = false;
                    }, { capture: true, passive: true });

                    window.addEventListener('touchmove', function(e) {
                        if (!e.touches || e.touches.length === 0) return;
                        var dx = e.touches[0].clientX - startX;
                        var dy = e.touches[0].clientY - startY;
                        if (Math.abs(dy) >= SWIPE_THRESHOLD_PX && Math.abs(dy) > Math.abs(dx)) {
                            e.preventDefault();
                            e.stopImmediatePropagation();
                            if (!swipeFired) {
                                swipeFired = true;
                                notifySwipeAttempted();
                            }
                        }
                    }, { capture: true, passive: false });

                    window.addEventListener('wheel', function(e) {
                        if (Math.abs(e.deltaY) >= 4) {
                            e.preventDefault();
                            e.stopImmediatePropagation();
                            notifySwipeAttempted();
                        }
                    }, { capture: true, passive: false });

                    window.addEventListener('keydown', function(e) {
                        var key = e.key;
                        if (key === 'ArrowUp' || key === 'ArrowDown' || key === 'PageUp' || key === 'PageDown') {
                            e.preventDefault();
                            e.stopImmediatePropagation();
                            notifySwipeAttempted();
                        }
                    }, { capture: true, passive: false });
                }

                window.__sgSpaCallbacks = window.__sgSpaCallbacks || {};
                window.__sgSpaCallbacks['$surfaceName'] = sweepVideosAndUi;

                if (!window.__sgSpaHooked) {
                    window.__sgSpaHooked = true;
                    var lastUrl = window.location.href;
                    var onRoute = function() {
                        if (window.location.href !== lastUrl) {
                            lastUrl = window.location.href;
                            var bridge = window.$JS_BRIDGE_NAME;
                            if (bridge && typeof bridge.onSpaRouteChanged === 'function') {
                                bridge.onSpaRouteChanged(window.location.href);
                            }
                        }
                        var cbs = window.__sgSpaCallbacks || {};
                        for (var key in cbs) {
                            if (Object.prototype.hasOwnProperty.call(cbs, key) && typeof cbs[key] === 'function') {
                                try { cbs[key](); } catch (e) {}
                            }
                        }
                    };
                    window.__sgSpaOnRoute = onRoute;
                    var origPushState = history.pushState;
                    history.pushState = function() {
                        var res = origPushState.apply(this, arguments);
                        onRoute();
                        return res;
                    };
                    var origReplaceState = history.replaceState;
                    history.replaceState = function() {
                        var res = origReplaceState.apply(this, arguments);
                        onRoute();
                        return res;
                    };
                    window.addEventListener('popstate', onRoute);
                    window.addEventListener('hashchange', onRoute);
                }
$ytEventHooks
            } catch (e) {}
        })();
        """.trimIndent()
    }
}
