package com.reels.scrollguard.policy

import com.reels.scrollguard.policy.ContentScript.INSTAGRAM_FEED
import com.reels.scrollguard.policy.ContentScript.SINGLE_REEL
import com.reels.scrollguard.policy.ContentScript.SINGLE_SHORT
import com.reels.scrollguard.policy.ContentScript.YOUTUBE_FEED
import com.reels.scrollguard.policy.NavigationAction.Allow
import com.reels.scrollguard.policy.NavigationAction.Cancel
import com.reels.scrollguard.policy.NavigationAction.Load
import com.reels.scrollguard.policy.NavigationAction.OpenExternal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebClientNavigatorTest {

    private var now = 0L
    private val nav = WebClientNavigator(clock = { now })

    private val following = UrlPolicyRouter.INSTAGRAM_FOLLOWING_URL
    private val subscriptions = UrlPolicyRouter.YOUTUBE_SUBSCRIPTIONS_URL
    private val reel = "https://www.instagram.com/reel/ABC123/"
    private val consent = "https://consent.youtube.com/m?continue=https%3A%2F%2Fm.youtube.com%2Fshorts%2Fxyz789"

    @Test
    fun `start with single reel enters single mode and loads it`() {
        assertEquals(Load(reel, SINGLE_REEL), nav.start(reel))
        assertEquals(ClientMode.Single(PlatformSurface.INSTAGRAM, "ABC123", reel), nav.mode)
    }

    @Test
    fun `start with youtube short enters single short mode`() {
        val short = "https://youtube.com/shorts/xyz789"
        assertEquals(Load(short, SINGLE_SHORT), nav.start(short))
        assertEquals(ClientMode.Single(PlatformSurface.YOUTUBE, "xyz789", short), nav.mode)
    }

    @Test
    fun `start with reels feed loads following feed with blocked notice`() {
        assertEquals(
            Load(following, INSTAGRAM_FEED, Notice.SURFACE_BLOCKED),
            nav.start("https://www.instagram.com/reels/"),
        )
        assertEquals(ClientMode.Feed(PlatformSurface.INSTAGRAM), nav.mode)
    }

    @Test
    fun `start with instagram root redirects to following`() {
        assertEquals(Load(following, INSTAGRAM_FEED, null), nav.start("https://www.instagram.com/"))
    }

    @Test
    fun `start with external url opens externally`() {
        assertEquals(OpenExternal("https://example.com/a"), nav.start("https://example.com/a"))
        assertNull(nav.mode)
    }

    @Test
    fun `start unwraps l instagram redirect`() {
        assertEquals(
            Load(reel, SINGLE_REEL),
            nav.start("https://l.instagram.com/?u=https%3A%2F%2Fwww.instagram.com%2Freel%2FABC123%2F"),
        )
    }

    @Test
    fun `main frame navigation to same reel is allowed`() {
        nav.start(reel)
        assertEquals(Allow(SINGLE_REEL), nav.onMainFrameNavigation("https://www.instagram.com/reel/ABC123/?igsh=x"))
    }

    @Test
    fun `main frame navigation to another reel in single mode is cancelled`() {
        nav.start(reel)
        assertEquals(
            Cancel(Notice.ONE_ITEM_AT_A_TIME),
            nav.onMainFrameNavigation("https://www.instagram.com/reel/OTHER9/"),
        )
        assertEquals(ClientMode.Single(PlatformSurface.INSTAGRAM, "ABC123", reel), nav.mode)
    }

    @Test
    fun `spa route to another reel in single mode reloads original`() {
        nav.start(reel)
        assertEquals(
            Load(reel, SINGLE_REEL, Notice.ONE_ITEM_AT_A_TIME, replace = true),
            nav.onSpaRouteChanged("https://www.instagram.com/reel/OTHER9/"),
        )
    }

    @Test
    fun `spa route to reels feed loads fallback`() {
        nav.start(following)
        assertEquals(
            Load(following, INSTAGRAM_FEED, Notice.SURFACE_BLOCKED, replace = true),
            nav.onSpaRouteChanged("https://www.instagram.com/reels/"),
        )
    }

    @Test
    fun `spa route to instagram root without variant does not reload`() {
        nav.start(following)
        assertEquals(Allow(INSTAGRAM_FEED), nav.onSpaRouteChanged("https://www.instagram.com/"))
    }

    @Test
    fun `tapping a reel from the feed enters single mode`() {
        nav.start(following)
        assertEquals(Allow(SINGLE_REEL), nav.onSpaRouteChanged("https://www.instagram.com/reel/XYZ1/"))
        val mode = nav.mode
        assertTrue(mode is ClientMode.Single)
        assertEquals("XYZ1", (mode as ClientMode.Single).itemId)
    }

    @Test
    fun `leaving single item to a profile returns to feed mode`() {
        nav.start(reel)
        assertEquals(Allow(INSTAGRAM_FEED), nav.onMainFrameNavigation("https://www.instagram.com/someuser/"))
        assertEquals(ClientMode.Feed(PlatformSurface.INSTAGRAM), nav.mode)
    }

    @Test
    fun `auth urls are allowed with current script`() {
        nav.start(following)
        assertEquals(Allow(INSTAGRAM_FEED), nav.onMainFrameNavigation("https://www.instagram.com/accounts/login/"))
    }

    @Test
    fun `redirect loop guard lets navigation through after three redirects`() {
        nav.start(following)
        for (t in listOf(0L, 100L, 200L)) {
            now = t
            assertEquals(Load(following, INSTAGRAM_FEED), nav.onMainFrameNavigation("https://www.instagram.com/"))
        }
        now = 300
        assertEquals(Allow(INSTAGRAM_FEED), nav.onMainFrameNavigation("https://www.instagram.com/"))
        now = 5_000
        assertEquals(Load(following, INSTAGRAM_FEED), nav.onMainFrameNavigation("https://www.instagram.com/"))
    }

    @Test
    fun `non http external urls are cancelled`() {
        nav.start(following)
        assertEquals(Cancel(null), nav.onMainFrameNavigation("mailto:a@example.com"))
        assertEquals(Cancel(null), nav.onMainFrameNavigation("intent://example.com#Intent;scheme=foo;end"))
    }

    @Test
    fun `intent with http fallback opens fallback externally`() {
        nav.start(following)
        assertEquals(
            OpenExternal("https://example.com/"),
            nav.onMainFrameNavigation(
                "intent://x#Intent;scheme=foo;S.browser_fallback_url=https%3A%2F%2Fexample.com%2F;end",
            ),
        )
    }

    @Test
    fun `go to feed from single short loads subscriptions`() {
        nav.start("https://youtube.com/shorts/xyz789")
        assertEquals(Load(subscriptions, YOUTUBE_FEED), nav.goToFeed())
        assertEquals(ClientMode.Feed(PlatformSurface.YOUTUBE), nav.mode)
    }

    @Test
    fun `replay reloads the single item and is null in feed mode`() {
        nav.start(reel)
        assertEquals(Load(reel, SINGLE_REEL), nav.replay())
        nav.start(following)
        assertNull(nav.replay())
    }

    @Test
    fun `spa route leaving single item reloads the page as feed`() {
        nav.start(reel)
        assertEquals(
            Load("https://www.instagram.com/someuser/", INSTAGRAM_FEED, replace = true),
            nav.onSpaRouteChanged("https://www.instagram.com/someuser/"),
        )
        assertEquals(ClientMode.Feed(PlatformSurface.INSTAGRAM), nav.mode)
    }

    @Test
    fun `page loaded via history into a reel enters single mode`() {
        nav.start(following)
        assertEquals(Allow(SINGLE_REEL), nav.onPageLoaded(reel))
        assertEquals(ClientMode.Single(PlatformSurface.INSTAGRAM, "ABC123", reel), nav.mode)
    }

    @Test
    fun `page loaded via history into a feed page leaves single mode without reload`() {
        nav.start(reel)
        assertEquals(Allow(INSTAGRAM_FEED), nav.onPageLoaded("https://www.instagram.com/someuser/"))
        assertEquals(ClientMode.Feed(PlatformSurface.INSTAGRAM), nav.mode)
    }

    @Test
    fun `page loaded on a blocked surface loads fallback`() {
        nav.start(following)
        assertEquals(
            Load(following, INSTAGRAM_FEED, Notice.SURFACE_BLOCKED, replace = true),
            nav.onPageLoaded("https://www.instagram.com/reels/"),
        )
    }

    @Test
    fun `auth page in single mode gets no script`() {
        nav.start("https://youtube.com/shorts/xyz789")
        assertEquals(Allow(null), nav.onMainFrameNavigation(consent))
        assertEquals(ClientMode.Single(PlatformSurface.YOUTUBE, "xyz789", "https://youtube.com/shorts/xyz789"), nav.mode)
    }

    @Test
    fun `page loaded on consent page in single mode gets no script`() {
        nav.start("https://youtube.com/shorts/xyz789")
        assertEquals(Allow(null), nav.onPageLoaded(consent))
    }

    @Test
    fun `spa route to login in single mode reloads without script`() {
        nav.start(reel)
        val login = "https://www.instagram.com/accounts/login/?next=%2Freel%2FABC123%2F"
        assertEquals(Load(login, null, replace = true), nav.onSpaRouteChanged(login))
        assertTrue(nav.mode is ClientMode.Single)
    }

    @Test
    fun `script sources map to content rule scripts`() {
        assertEquals(ContentRuleScripts.instagramFeedScript(), scriptSource(INSTAGRAM_FEED))
        assertEquals(ContentRuleScripts.youtubeFeedScript(), scriptSource(YOUTUBE_FEED))
        assertEquals(ContentRuleScripts.singleReelPlayerScript(), scriptSource(SINGLE_REEL))
        assertEquals(ContentRuleScripts.singleShortPlayerScript(), scriptSource(SINGLE_SHORT))
    }
}
