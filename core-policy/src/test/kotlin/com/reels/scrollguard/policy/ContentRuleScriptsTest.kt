package com.reels.scrollguard.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentRuleScriptsTest {

    @Test
    fun `bridge constant matches contract`() {
        assertEquals("ScrollGuardBridge", ContentRuleScripts.JS_BRIDGE_NAME)
    }

    @Test
    fun `all scripts are IIFE wrapped and idempotent with head fallback`() {
        val scripts = listOf(
            ContentRuleScripts.instagramFeedScript(),
            ContentRuleScripts.youtubeFeedScript(),
            ContentRuleScripts.singleReelPlayerScript(),
            ContentRuleScripts.singleShortPlayerScript(),
        )
        for (script in scripts) {
            assertTrue(script.trimStart().startsWith("(function()"))
            assertTrue(script.trimEnd().endsWith("})();"))
            assertTrue(script.contains("document.head || document.documentElement"))
            assertTrue(script.contains("MutationObserver"))
            assertTrue(script.contains("history.pushState"))
            assertTrue(script.contains("history.replaceState"))
            assertTrue(script.contains("popstate"))
            assertTrue(script.contains("onSpaRouteChanged"))
        }
    }

    @Test
    fun `instagram feed script hides reels and explore selectors`() {
        val js = ContentRuleScripts.instagramFeedScript()
        assertTrue(js.contains("scrollguard-ig-feed-style"))
        assertTrue(js.contains("__sgIgFeedGuardInstalled"))
        assertTrue(js.contains("""a[href="/reels"]"""))
        assertTrue(js.contains("""a[href="/reels/"]"""))
        assertTrue(js.contains("""a[href^="/explore/"]"""))
    }

    @Test
    fun `youtube feed script hides shorts tabs shelves cards and listens to yt navigate events`() {
        val js = ContentRuleScripts.youtubeFeedScript()
        assertTrue(js.contains("scrollguard-yt-feed-style"))
        assertTrue(js.contains("__sgYtFeedGuardInstalled"))
        assertTrue(js.contains("ytm-pivot-bar-item-renderer"))
        assertTrue(js.contains("pivot-shorts"))
        assertTrue(js.contains("ytm-reel-shelf-renderer"))
        assertTrue(js.contains("ytm-rich-item-renderer"))
        assertTrue(js.contains("yt-navigate-start"))
        assertTrue(js.contains("yt-navigate-finish"))
    }

    @Test
    fun `single reel and single short player scripts enforce anti-loop swipe block and bridge callbacks`() {
        val reelJs = ContentRuleScripts.singleReelPlayerScript()
        assertTrue(reelJs.contains("__sgReelPlayerGuardInstalled"))
        assertTrue(reelJs.contains("onSingleReelEnded"))
        assertTrue(reelJs.contains("onSwipeAttempted"))
        assertTrue(reelJs.contains("instagram_reel"))
        assertTrue(reelJs.contains("removeAttribute('loop')"))
        assertTrue(reelJs.contains("video.loop = false"))
        assertTrue(reelJs.contains("timeupdate"))
        assertTrue(reelJs.contains("SWIPE_THRESHOLD_PX = 24"))
        assertTrue(reelJs.contains("touchstart"))
        assertTrue(reelJs.contains("touchmove"))
        assertTrue(reelJs.contains("wheel"))
        assertTrue(reelJs.contains("keydown"))

        val shortJs = ContentRuleScripts.singleShortPlayerScript()
        assertTrue(shortJs.contains("__sgShortPlayerGuardInstalled"))
        assertTrue(shortJs.contains("onSingleShortEnded"))
        assertTrue(shortJs.contains("onSwipeAttempted"))
        assertTrue(shortJs.contains("youtube_short"))
        assertTrue(shortJs.contains("yt-navigate-start"))
        assertTrue(shortJs.contains("yt-navigate-finish"))
    }

    @Test
    fun `hardening invariants cover replay prevTime reset separate observer flags article scoping and shared spa callbacks`() {
        val igJs = ContentRuleScripts.instagramFeedScript()
        val ytJs = ContentRuleScripts.youtubeFeedScript()
        val reelJs = ContentRuleScripts.singleReelPlayerScript()
        val shortJs = ContentRuleScripts.singleShortPlayerScript()

        // 1. Replay prevTime reset & seeking end-loop guard
        val replayResetRegex = Regex("""emitted\s*=\s*false;\s*prevTime\s*=\s*video\.currentTime\s*\|\|\s*0;""")
        for (playerJs in listOf(reelJs, shortJs)) {
            assertTrue("Expected play listener to reset both emitted and prevTime", replayResetRegex.containsMatchIn(playerJs))
            assertTrue(playerJs.contains("atEndLoop"))
            assertTrue(playerJs.contains("Math.min(1.0, (video.duration || 2) * 0.6)"))
            assertTrue(playerJs.contains("video.duration - 0.9"))
            assertTrue(playerJs.contains("completeVideo()"))
        }

        // 2. Observer guard flags set only inside documentElement + MutationObserver check
        val observerFlags = listOf(
            igJs to "__sgIgFeedObserverInstalled",
            ytJs to "__sgYtFeedObserverInstalled",
            reelJs to "__sgReelObserverInstalled",
            shortJs to "__sgShortObserverInstalled",
        )
        for ((js, flag) in observerFlags) {
            val observerRegex = Regex("""if\s*\(\s*target\s*&&\s*typeof\s+MutationObserver\s*!==\s*'undefined'\s*\)\s*\{\s*window\.$flag\s*=\s*true;""")
            assertTrue("Expected $flag inside documentElement check", observerRegex.containsMatchIn(js))
        }

        // 3. Instagram feed Suggested hiding avoids unrestricted h.closest('article, section')
        assertTrue(igJs.contains("h.closest('article')"))
        assertTrue(!igJs.contains("h.closest('article, section')"))

        // 4. Shared __sgSpaCallbacks registry across all scripts
        for (js in listOf(igJs, ytJs, reelJs, shortJs)) {
            assertTrue(js.contains("window.__sgSpaCallbacks"))
        }
    }
}
