package com.reels.scrollguard.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlPolicyRouterTest {

    @Test
    fun `instagram root and home variants redirect to following feed`() {
        val urls = listOf(
            "https://www.instagram.com/",
            "https://instagram.com",
            "http://m.instagram.com/?variant=home",
            "https://www.instagram.com/?utm_source=ig_web_copy_link",
        )
        for (url in urls) {
            val decision = UrlPolicyRouter.classify(url)
            assertTrue("Expected RedirectFeed for $url, got $decision", decision is UrlRouteDecision.RedirectFeed)
            val redirect = decision as UrlRouteDecision.RedirectFeed
            assertEquals(UrlPolicyRouter.INSTAGRAM_FOLLOWING_URL, redirect.targetUrl)
            assertEquals(PlatformSurface.INSTAGRAM, redirect.surface)
        }
    }

    @Test
    fun `instagram following feed with extra query params is allowed`() {
        val decision = UrlPolicyRouter.classify("https://www.instagram.com/?variant=following&hl=en")
        assertTrue(decision is UrlRouteDecision.AllowFeed)
        val allow = decision as UrlRouteDecision.AllowFeed
        assertEquals(PlatformSurface.INSTAGRAM, allow.surface)
        assertEquals("https://www.instagram.com/?variant=following&hl=en", allow.url)
    }

    @Test
    fun `instagram auth cdn and facebook oauth are allowed as auth or asset`() {
        val authUrls = listOf(
            "https://www.instagram.com/accounts/login/",
            "https://www.instagram.com/challenge/123/",
            "https://www.instagram.com/oauth/authorize",
            "https://accounts.instagram.com/accounts/login/",
            "https://scontent-iad3-1.cdninstagram.com/v/t51.2885-15/img.jpg",
            "https://video.fbcdn.net/v/t42.1790-2/clip.mp4",
            "https://www.facebook.com/v19.0/dialog/oauth?client_id=123",
            "https://m.facebook.com/login.php",
        )
        for (url in authUrls) {
            val decision = UrlPolicyRouter.classify(url)
            assertTrue("Expected AllowAuthOrAsset for $url, got $decision", decision is UrlRouteDecision.AllowAuthOrAsset)
            assertEquals(PlatformSurface.INSTAGRAM, (decision as UrlRouteDecision.AllowAuthOrAsset).surface)
        }
    }

    @Test
    fun `instagram stories posts dms and profiles are allowed feeds`() {
        val allowed = listOf(
            "https://www.instagram.com/stories/friend_user/123456/",
            "https://www.instagram.com/p/C8xYz_1-2/",
            "https://www.instagram.com/direct/inbox/",
            "https://www.instagram.com/natgeo/",
        )
        for (url in allowed) {
            val decision = UrlPolicyRouter.classify(url)
            assertTrue("Expected AllowFeed for $url, got $decision", decision is UrlRouteDecision.AllowFeed)
            assertEquals(PlatformSurface.INSTAGRAM, (decision as UrlRouteDecision.AllowFeed).surface)
        }
    }

    @Test
    fun `instagram single reel variants allow single reel and preserve shortcode case`() {
        val cases = listOf(
            "https://www.instagram.com/reel/C8xYz_1-Ab/" to "C8xYz_1-Ab",
            "https://www.instagram.com/reels/AbC_987/" to "AbC_987",
            "https://www.instagram.com/some.user/reel/XyZ123/?igsh=abc" to "XyZ123",
        )
        for ((url, expectedCode) in cases) {
            val decision = UrlPolicyRouter.classify(url)
            assertTrue("Expected AllowSingleReel for $url, got $decision", decision is UrlRouteDecision.AllowSingleReel)
            assertEquals(expectedCode, (decision as UrlRouteDecision.AllowSingleReel).shortcode)
        }
    }

    @Test
    fun `instagram reels feeds explore and profile reels tab are blocked`() {
        val blocked = listOf(
            "https://www.instagram.com/reels",
            "https://www.instagram.com/reels/",
            "https://www.instagram.com/reel/",
            "https://www.instagram.com/reels/videos/",
            "https://www.instagram.com/reels/audio/12345/",
            "https://www.instagram.com/explore/",
            "https://www.instagram.com/explore/tags/travel/",
            "https://www.instagram.com/natgeo/reels/",
        )
        for (url in blocked) {
            val decision = UrlPolicyRouter.classify(url)
            assertTrue("Expected BlockSurface for $url, got $decision", decision is UrlRouteDecision.BlockSurface)
            val block = decision as UrlRouteDecision.BlockSurface
            assertEquals(PlatformSurface.INSTAGRAM, block.surface)
            assertEquals(UrlPolicyRouter.INSTAGRAM_FOLLOWING_URL, block.fallbackUrl)
        }
    }

    @Test
    fun `l instagram link shim unwraps valid target blocks unsafe or blocked target`() {
        val unwrapped = UrlPolicyRouter.classify(
            "https://l.instagram.com/?u=https%3A%2F%2Fwww.instagram.com%2Freel%2FXYZ123%2F&e=AT123",
        )
        assertEquals(
            UrlRouteDecision.UnwrapRedirect("https://www.instagram.com/reel/XYZ123/"),
            unwrapped,
        )

        val blocked = UrlPolicyRouter.classify(
            "https://l.instagram.com/?u=https%3A%2F%2Fwww.instagram.com%2Freels%2F",
        )
        assertTrue(blocked is UrlRouteDecision.BlockSurface)

        val unsafe = UrlPolicyRouter.classify("https://l.instagram.com/?u=javascript%3Aalert(1)")
        assertTrue(unsafe is UrlRouteDecision.BlockSurface)

        val missing = UrlPolicyRouter.classify("https://l.instagram.com/")
        assertTrue(missing is UrlRouteDecision.RedirectFeed)
    }

    @Test
    fun `intent and custom scheme uris unwrap safely or block reels and shorts feeds`() {
        val intentFallbackAllowed = UrlPolicyRouter.classify(
            "intent://www.instagram.com/reel/Abc123/#Intent;scheme=https;package=com.instagram.android;S.browser_fallback_url=https%3A%2F%2Fwww.instagram.com%2Freel%2FAbc123%2F;end",
        )
        assertEquals(
            UrlRouteDecision.UnwrapRedirect("https://www.instagram.com/reel/Abc123/"),
            intentFallbackAllowed,
        )

        val intentFallbackBlocked = UrlPolicyRouter.classify(
            "intent://www.instagram.com/reels/#Intent;scheme=https;package=com.instagram.android;S.browser_fallback_url=https%3A%2F%2Fwww.instagram.com%2Freels%2F;end",
        )
        assertTrue(intentFallbackBlocked is UrlRouteDecision.BlockSurface)

        val intentNoFallback = UrlPolicyRouter.classify(
            "intent://www.instagram.com/reel/NoFb1/#Intent;scheme=https;package=com.instagram.android;end",
        )
        assertEquals(
            UrlRouteDecision.UnwrapRedirect("https://www.instagram.com/reel/NoFb1/"),
            intentNoFallback,
        )

        assertTrue(UrlPolicyRouter.classify("instagram://reels_home") is UrlRouteDecision.BlockSurface)
        assertEquals(
            UrlRouteDecision.UnwrapRedirect("https://www.instagram.com/reel/Deep99/"),
            UrlPolicyRouter.classify("instagram://reel/Deep99"),
        )
        assertTrue(UrlPolicyRouter.classify("instagram://feed") is UrlRouteDecision.RedirectFeed)

        assertTrue(UrlPolicyRouter.classify("vnd.youtube://shorts") is UrlRouteDecision.BlockSurface)
        assertEquals(
            UrlRouteDecision.UnwrapRedirect("https://m.youtube.com/shorts/ShortId1"),
            UrlPolicyRouter.classify("vnd.youtube://shorts/ShortId1"),
        )
        assertEquals(
            UrlRouteDecision.UnwrapRedirect("https://m.youtube.com/watch?v=dQw4w9WgXcQ"),
            UrlPolicyRouter.classify("vnd.youtube://dQw4w9WgXcQ"),
        )
    }

    @Test
    fun `youtube feeds auth cdn shorts blocking and single short routing`() {
        val allowedFeeds = listOf(
            "https://m.youtube.com/feed/subscriptions",
            "https://www.youtube.com/",
            "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://m.youtube.com/results?search_query=kotlin",
            "https://www.youtube.com/@AndroidDevelopers",
            "https://www.youtube.com/channel/UCVHFbqXqoYvEWM1Ddxl0QDg",
        )
        for (url in allowedFeeds) {
            val decision = UrlPolicyRouter.classify(url)
            assertTrue("Expected AllowFeed for $url, got $decision", decision is UrlRouteDecision.AllowFeed)
            assertEquals(PlatformSurface.YOUTUBE, (decision as UrlRouteDecision.AllowFeed).surface)
        }

        val authAndAssets = listOf(
            "https://accounts.google.com/v3/signin/identifier",
            "https://consent.youtube.com/m?continue=https://m.youtube.com/",
            "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
            "https://rr3---sn-4g5e6nsz.googlevideo.com/videoplayback",
        )
        for (url in authAndAssets) {
            val decision = UrlPolicyRouter.classify(url)
            assertTrue("Expected AllowAuthOrAsset for $url, got $decision", decision is UrlRouteDecision.AllowAuthOrAsset)
            assertEquals(PlatformSurface.YOUTUBE, (decision as UrlRouteDecision.AllowAuthOrAsset).surface)
        }

        val blockedShorts = listOf(
            "https://m.youtube.com/shorts",
            "https://www.youtube.com/shorts/?feature=share",
            "https://m.youtube.com/feed/shorts",
            "https://www.youtube.com/@SomeCreator/shorts",
            "https://www.youtube.com/channel/UC123/shorts/",
        )
        for (url in blockedShorts) {
            val decision = UrlPolicyRouter.classify(url)
            assertTrue("Expected BlockSurface for $url, got $decision", decision is UrlRouteDecision.BlockSurface)
            val block = decision as UrlRouteDecision.BlockSurface
            assertEquals(PlatformSurface.YOUTUBE, block.surface)
            assertEquals(UrlPolicyRouter.YOUTUBE_SUBSCRIPTIONS_URL, block.fallbackUrl)
        }

        val singleShort = UrlPolicyRouter.classify("https://m.youtube.com/shorts/AbCdEf123_-?si=share")
        assertTrue(singleShort is UrlRouteDecision.AllowSingleShort)
        assertEquals("AbCdEf123_-", (singleShort as UrlRouteDecision.AllowSingleShort).videoId)

        val youtuBe = UrlPolicyRouter.classify("https://youtu.be/dQw4w9WgXcQ?si=xyz")
        assertTrue(youtuBe is UrlRouteDecision.AllowSingleShort)
        assertEquals("dQw4w9WgXcQ", (youtuBe as UrlRouteDecision.AllowSingleShort).videoId)

        val emptyYoutuBe = UrlPolicyRouter.classify("https://youtu.be/")
        assertTrue(emptyYoutuBe is UrlRouteDecision.RedirectFeed)

        val ytRedirect = UrlPolicyRouter.classify(
            "https://www.youtube.com/redirect?q=https%3A%2F%2Fexample.com%2Fdocs",
        )
        assertEquals(UrlRouteDecision.UnwrapRedirect("https://example.com/docs"), ytRedirect)

        val ytRedirectBlocked = UrlPolicyRouter.classify(
            "https://www.youtube.com/redirect?q=https%3A%2F%2Fm.youtube.com%2Fshorts",
        )
        assertTrue(ytRedirectBlocked is UrlRouteDecision.BlockSurface)
    }

    @Test
    fun `malformed empty and non-http urls fall back to ExternalUrl without throwing`() {
        val externals = listOf(
            "",
            "   ",
            "not a url",
            "http://[invalid",
            "mailto:user@example.com",
            "javascript:alert(1)",
            "https://example.com/article",
        )
        for (url in externals) {
            val decision = UrlPolicyRouter.classify(url)
            assertTrue("Expected ExternalUrl for '$url', got $decision", decision is UrlRouteDecision.ExternalUrl)
        }
    }

    @Test
    fun `extractShareUrl handles null blank noisy text trailing punctuation and preference`() {
        assertNull(UrlPolicyRouter.extractShareUrl(null))
        assertNull(UrlPolicyRouter.extractShareUrl("   "))
        assertNull(UrlPolicyRouter.extractShareUrl("No links in this message"))

        assertEquals(
            "https://www.instagram.com/reel/C9abc123/?igsh=1",
            UrlPolicyRouter.extractShareUrl("Watch this (https://www.instagram.com/reel/C9abc123/?igsh=1)!"),
        )

        assertEquals(
            "https://youtu.be/dQw4w9WgXcQ?si=xyz",
            UrlPolicyRouter.extractShareUrl(
                "Read https://example.com/blog or check https://youtu.be/dQw4w9WgXcQ?si=xyz.",
            ),
        )
    }

    @Test
    fun `path normalization blocks percent encoded dot segment and matrix parameter bypasses`() {
        val blocked = listOf(
            "https://www.instagram.com/%72eels/",
            "https://m.youtube.com/%73horts",
            "https://www.instagram.com/foo/../reels/",
            "https://www.instagram.com/reels;v=1/",
            "https://www.instagram.com/reel/videos/",
            "https://www.instagram.com/reel/audio/",
            "https://www.instagram.com/reel/effects/",
            "https://www.instagram.com/reel/trending/",
        )
        for (url in blocked) {
            val decision = UrlPolicyRouter.classify(url)
            assertTrue("Expected BlockSurface for $url, got $decision", decision is UrlRouteDecision.BlockSurface)
        }

        val singleReel = UrlPolicyRouter.classify("https://www.instagram.com/%72eel/Abc123/")
        assertTrue("Expected AllowSingleReel, got $singleReel", singleReel is UrlRouteDecision.AllowSingleReel)
        assertEquals("Abc123", (singleReel as UrlRouteDecision.AllowSingleReel).shortcode)
    }

    @Test
    fun `case insensitive route keywords preserve shortcode and videoId case`() {
        val reel1 = UrlPolicyRouter.classify("HTTPS://WWW.INSTAGRAM.COM/REEL/Abc123/")
        assertTrue("Expected AllowSingleReel, got $reel1", reel1 is UrlRouteDecision.AllowSingleReel)
        assertEquals("Abc123", (reel1 as UrlRouteDecision.AllowSingleReel).shortcode)

        val reel2 = UrlPolicyRouter.classify("HTTPS://WWW.INSTAGRAM.COM/REELS/Abc123/")
        assertTrue("Expected AllowSingleReel, got $reel2", reel2 is UrlRouteDecision.AllowSingleReel)
        assertEquals("Abc123", (reel2 as UrlRouteDecision.AllowSingleReel).shortcode)

        val userReel = UrlPolicyRouter.classify("HTTPS://WWW.INSTAGRAM.COM/natgeo/REEL/Abc123/")
        assertTrue("Expected AllowSingleReel, got $userReel", userReel is UrlRouteDecision.AllowSingleReel)
        assertEquals("Abc123", (userReel as UrlRouteDecision.AllowSingleReel).shortcode)

        val userReelsBlocked = UrlPolicyRouter.classify("HTTPS://WWW.INSTAGRAM.COM/natgeo/REELS/Abc123/")
        assertTrue("Expected BlockSurface for profile /reels/ path, got $userReelsBlocked", userReelsBlocked is UrlRouteDecision.BlockSurface)

        val short1 = UrlPolicyRouter.classify("HTTPS://M.YOUTUBE.COM/SHORTS/Abc123")
        assertTrue("Expected AllowSingleShort, got $short1", short1 is UrlRouteDecision.AllowSingleShort)
        assertEquals("Abc123", (short1 as UrlRouteDecision.AllowSingleShort).videoId)
    }

    @Test
    fun `custom schemes multi hop redirects unsafe q params intent precedence and youtu be shorts are enforced`() {
        val blockedCustomAndRedirects = listOf(
            "instagram://user?username=reels",
            "instagram://user?username=natgeo/reels",
            "instagram://reel/Abc123/extra",
            "youtube://channel/UC123/shorts",
            "youtube://shorts/foo/bar",
            "https://www.youtube.com/redirect?q=javascript%3Aalert(1)",
            "https://www.youtube.com/redirect?q=http%3A%2F%2F%5Binvalid",
            "intent://www.instagram.com/reels/#Intent;scheme=https;package=com.instagram.android;S.browser_fallback_url=https%3A%2F%2Fevil.com;end",
            "https://youtu.be/shorts",
        )
        for (url in blockedCustomAndRedirects) {
            val decision = UrlPolicyRouter.classify(url)
            assertTrue("Expected BlockSurface for $url, got $decision", decision is UrlRouteDecision.BlockSurface)
        }

        // 4-hop l.instagram.com chain wrapping /reels/ must return BlockSurface
        val enc = { s: String -> java.net.URLEncoder.encode(s, "UTF-8") }
        val hop0 = "https://www.instagram.com/reels/"
        val hop1 = "https://l.instagram.com/?u=${enc(hop0)}"
        val hop2 = "https://l.instagram.com/?u=${enc(hop1)}"
        val hop3 = "https://l.instagram.com/?u=${enc(hop2)}"
        val hop4 = "https://l.instagram.com/?u=${enc(hop3)}"
        val multiHopDecision = UrlPolicyRouter.classify(hop4)
        assertTrue("Expected BlockSurface for 4-hop l.instagram.com, got $multiHopDecision", multiHopDecision is UrlRouteDecision.BlockSurface)

        // Allowed custom scheme and youtu.be/{id} still work
        assertEquals(
            UrlRouteDecision.UnwrapRedirect("https://www.instagram.com/reel/Abc123/"),
            UrlPolicyRouter.classify("instagram://reel?id=Abc123"),
        )
        val youtuBeId = UrlPolicyRouter.classify("https://youtu.be/Abc123_xyz")
        assertTrue(youtuBeId is UrlRouteDecision.AllowSingleShort)
        assertEquals("Abc123_xyz", (youtuBeId as UrlRouteDecision.AllowSingleShort).videoId)
    }

    @Test
    fun `intent authority port userinfo fallback precedence channel shorts profile reels canonical idempotency and duplicate variant`() {
        val blockedIntents = listOf(
            "intent://www.instagram.com:443/reels/#Intent;scheme=https;end",
            "intent://www.youtube.com:443/shorts#Intent;scheme=https;end",
            "intent://www.instagram.com:443/reels/trending/#Intent;scheme=https;package=com.instagram.android;end",
            "intent://user@www.instagram.com/reels/#Intent;scheme=https;end",
            "intent://www.instagram.com/reel/Abc123/#Intent;scheme=https;package=com.instagram.android;S.browser_fallback_url=https%3A%2F%2Fwww.instagram.com%2Freels%2F;end",
        )
        for (url in blockedIntents) {
            val decision = UrlPolicyRouter.classify(url)
            assertTrue("Expected BlockSurface for $url, got $decision", decision is UrlRouteDecision.BlockSurface)
        }

        assertEquals(
            UrlRouteDecision.UnwrapRedirect("https://www.instagram.com/reel/Abc123/"),
            UrlPolicyRouter.classify(
                "intent://www.instagram.com/reel/Abc123/#Intent;scheme=https;package=com.instagram.android;S.browser_fallback_url=https%3A%2F%2Fevil.com%2F;end",
            ),
        )
        assertEquals(
            UrlRouteDecision.UnwrapRedirect("https://www.youtube.com/shorts/Abc123"),
            UrlPolicyRouter.classify(
                "intent://www.youtube.com/shorts/Abc123#Intent;scheme=https;package=com.google.android.youtube;S.browser_fallback_url=https%3A%2F%2Fevil.com%2F;end",
            ),
        )

        val blockedChannelAndProfileRoutes = listOf(
            "https://www.youtube.com/mkbhd/shorts",
            "https://www.youtube.com/@SomeCreator/shorts/featured",
            "https://www.youtube.com/channel/UC123/shorts/featured",
            "https://www.youtube.com/c/SomeCreator/shorts",
            "https://www.youtube.com/user/SomeCreator/shorts/videos",
            "https://www.instagram.com/natgeo/reel/",
            "https://www.instagram.com/natgeo/reels/all/",
            "https://www.instagram.com/natgeo/reels/foo/bar/",
        )
        for (url in blockedChannelAndProfileRoutes) {
            val decision = UrlPolicyRouter.classify(url)
            assertTrue("Expected BlockSurface for $url, got $decision", decision is UrlRouteDecision.BlockSurface)
        }

        val idempotentCases = listOf(
            "https://www.instagram.com/%2572eels/",
            "https://www.instagram.com/%2Freels/",
            "https://www.instagram.com/reels%3Bv=1/",
        )
        for (url in idempotentCases) {
            val first = UrlPolicyRouter.classify(url)
            assertEquals(UrlRouteDecision.AllowFeed(url, PlatformSurface.INSTAGRAM), first)
            assertEquals(first, UrlPolicyRouter.classify((first as UrlRouteDecision.AllowFeed).url))
        }

        val duplicateVariant1 = UrlPolicyRouter.classify("https://www.instagram.com/?variant=following&variant=home")
        assertTrue(duplicateVariant1 is UrlRouteDecision.RedirectFeed)
        assertEquals(UrlPolicyRouter.INSTAGRAM_FOLLOWING_URL, (duplicateVariant1 as UrlRouteDecision.RedirectFeed).targetUrl)

        val duplicateVariant2 = UrlPolicyRouter.classify("https://www.instagram.com/?variant=home&variant=following")
        assertTrue(duplicateVariant2 is UrlRouteDecision.RedirectFeed)
        assertEquals(UrlPolicyRouter.INSTAGRAM_FOLLOWING_URL, (duplicateVariant2 as UrlRouteDecision.RedirectFeed).targetUrl)
    }
}
