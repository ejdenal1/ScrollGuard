package com.reels.scrollguard.policy

data class GuardSettings(
    val instagramEnabled: Boolean,
    val youtubeEnabled: Boolean,
)

sealed interface GuardDecision {
    data object None : GuardDecision
    data class Block(
        val surface: PlatformSurface,
        val classification: OfficialScreenClassification,
    ) : GuardDecision
}

/**
 * Decides whether the accessibility guard should act on a classified screen.
 *
 * A per-package cooldown keeps the guard from pressing Back repeatedly while the
 * official app keeps emitting content-changed events for the same screen.
 */
class GuardDecisionEngine(private val cooldownMs: Long = 2_000L) {

    private val lastBlockAt = mutableMapOf<String, Long>()

    fun decide(
        packageName: String,
        classification: OfficialScreenClassification,
        settings: GuardSettings,
        nowMs: Long,
    ): GuardDecision {
        val surface = surfaceOf(classification) ?: return GuardDecision.None
        val enabled = when (surface) {
            PlatformSurface.INSTAGRAM -> settings.instagramEnabled
            PlatformSurface.YOUTUBE -> settings.youtubeEnabled
            PlatformSurface.OTHER -> false
        }
        if (!enabled) return GuardDecision.None

        val last = lastBlockAt[packageName]
        if (last != null && nowMs - last < cooldownMs) return GuardDecision.None

        lastBlockAt[packageName] = nowMs
        return GuardDecision.Block(surface, classification)
    }

    /**
     * Only the full-screen player is blocked. TAB_OR_FEED also matches a Shorts shelf on YouTube
     * Home or a Reels grid on a profile, and pressing Back there would throw the user out of the
     * app. The Reels/Shorts tab always shows the player, so it is still caught.
     */
    private fun surfaceOf(classification: OfficialScreenClassification): PlatformSurface? =
        when (classification) {
            OfficialScreenClassification.INSTAGRAM_REELS_PLAYER -> PlatformSurface.INSTAGRAM
            OfficialScreenClassification.YOUTUBE_SHORTS_PLAYER -> PlatformSurface.YOUTUBE
            OfficialScreenClassification.ALLOWED,
            OfficialScreenClassification.INSTAGRAM_REELS_TAB_OR_FEED,
            OfficialScreenClassification.YOUTUBE_SHORTS_TAB_OR_FEED -> null
        }
}
