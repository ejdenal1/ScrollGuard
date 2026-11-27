package com.reels.scrollguard.policy

import com.reels.scrollguard.policy.OfficialScreenClassification.ALLOWED
import com.reels.scrollguard.policy.OfficialScreenClassification.INSTAGRAM_REELS_PLAYER
import com.reels.scrollguard.policy.OfficialScreenClassification.INSTAGRAM_REELS_TAB_OR_FEED
import com.reels.scrollguard.policy.OfficialScreenClassification.YOUTUBE_SHORTS_PLAYER
import com.reels.scrollguard.policy.OfficialScreenClassification.YOUTUBE_SHORTS_TAB_OR_FEED
import org.junit.Assert.assertEquals
import org.junit.Test

class GuardDecisionEngineTest {

    private val on = GuardSettings(instagramEnabled = true, youtubeEnabled = true)
    private val ig = OfficialAppScreenClassifier.INSTAGRAM_PACKAGE
    private val yt = OfficialAppScreenClassifier.YOUTUBE_PACKAGE

    @Test
    fun `allowed screen never blocks`() {
        assertEquals(GuardDecision.None, GuardDecisionEngine().decide(ig, ALLOWED, on, 0))
    }

    @Test
    fun `instagram reels player blocks when instagram guard is on`() {
        assertEquals(
            GuardDecision.Block(PlatformSurface.INSTAGRAM, INSTAGRAM_REELS_PLAYER),
            GuardDecisionEngine().decide(ig, INSTAGRAM_REELS_PLAYER, on, 0),
        )
    }

    @Test
    fun `youtube shorts player blocks as youtube surface`() {
        assertEquals(
            GuardDecision.Block(PlatformSurface.YOUTUBE, YOUTUBE_SHORTS_PLAYER),
            GuardDecisionEngine().decide(yt, YOUTUBE_SHORTS_PLAYER, on, 0),
        )
    }

    @Test
    fun `tab or feed matches alone never block`() {
        // A Shorts shelf on YouTube Home or a Reels grid on a profile must not trigger Back.
        val engine = GuardDecisionEngine()
        assertEquals(GuardDecision.None, engine.decide(yt, YOUTUBE_SHORTS_TAB_OR_FEED, on, 0))
        assertEquals(GuardDecision.None, engine.decide(ig, INSTAGRAM_REELS_TAB_OR_FEED, on, 0))
    }

    @Test
    fun `disabled platform is not blocked`() {
        val engine = GuardDecisionEngine()
        val igOff = GuardSettings(instagramEnabled = false, youtubeEnabled = true)
        assertEquals(GuardDecision.None, engine.decide(ig, INSTAGRAM_REELS_PLAYER, igOff, 0))
        assertEquals(
            GuardDecision.Block(PlatformSurface.YOUTUBE, YOUTUBE_SHORTS_PLAYER),
            engine.decide(yt, YOUTUBE_SHORTS_PLAYER, igOff, 0),
        )
    }

    @Test
    fun `second block within cooldown is suppressed`() {
        val engine = GuardDecisionEngine()
        val block = GuardDecision.Block(PlatformSurface.INSTAGRAM, INSTAGRAM_REELS_PLAYER)
        assertEquals(block, engine.decide(ig, INSTAGRAM_REELS_PLAYER, on, 0))
        assertEquals(GuardDecision.None, engine.decide(ig, INSTAGRAM_REELS_PLAYER, on, 1_999))
        assertEquals(block, engine.decide(ig, INSTAGRAM_REELS_PLAYER, on, 2_000))
    }

    @Test
    fun `cooldown is tracked per package`() {
        val engine = GuardDecisionEngine()
        assertEquals(
            GuardDecision.Block(PlatformSurface.INSTAGRAM, INSTAGRAM_REELS_PLAYER),
            engine.decide(ig, INSTAGRAM_REELS_PLAYER, on, 0),
        )
        assertEquals(
            GuardDecision.Block(PlatformSurface.YOUTUBE, YOUTUBE_SHORTS_PLAYER),
            engine.decide(yt, YOUTUBE_SHORTS_PLAYER, on, 500),
        )
    }
}
