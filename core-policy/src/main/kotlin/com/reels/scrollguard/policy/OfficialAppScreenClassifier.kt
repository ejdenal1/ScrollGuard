package com.reels.scrollguard.policy

import java.util.Locale

data class ScreenNodeSnapshot(
    val packageName: String,
    val viewId: String?,
    val contentDescription: String?,
    val text: String?,
    val className: String?,
    val isSelected: Boolean = false,
    val isScrollable: Boolean = false,
)

enum class OfficialScreenClassification {
    ALLOWED,
    INSTAGRAM_REELS_TAB_OR_FEED,
    INSTAGRAM_REELS_PLAYER,
    YOUTUBE_SHORTS_TAB_OR_FEED,
    YOUTUBE_SHORTS_PLAYER,
}

object OfficialAppScreenClassifier {
    const val INSTAGRAM_PACKAGE = "com.instagram.android"
    const val YOUTUBE_PACKAGE = "com.google.android.youtube"

    private val IG_STORIES_VIEW_ID_HINTS = listOf(
        "reels_tray",
        "reel_ring",
        "story_",
    )

    private val IG_PLAYER_VIEW_ID_HINTS = listOf(
        "clips_viewer",
        "clips_swipe_refresh",
        "clips_video",
        "clips_media_component",
        "clips_ufi",
        "reels_viewer",
    )

    private val IG_FEED_VIEW_ID_HINTS = listOf(
        "reels_feed",
        "clips_grid",
        "explore_clips",
    )

    private val IG_PLAYER_DESC_HINTS = listOf(
        "like this reel",
        "comment on this reel",
        "bu reels videosunu beğen",
        "bu reels'i beğen",
        "bu reels videosuna yorum yap",
    )

    private val YT_PLAYER_VIEW_ID_HINTS = listOf(
        "reel_recycler",
        "reel_player",
        "reel_watch",
        "shorts_player",
        "shorts_video",
        "shorts_container",
    )

    private val YT_PLAYER_DESC_HINTS = listOf(
        "like this short",
        "dislike this short",
        "remix this short",
        "comment on this short",
        "bu shorts videosunu beğen",
        "bu short'u beğen",
        "bu short videosunu beğen",
        "bu shorts'u beğen",
    )

    private val YT_FEED_VIEW_ID_HINTS = listOf(
        "shorts_shelf",
        "reel_shelf",
        "shorts_feed",
    )

    fun classify(packageName: String, nodes: List<ScreenNodeSnapshot>): OfficialScreenClassification {
        val scopedNodes = nodes.filter { it.packageName == packageName || it.packageName.isBlank() }
        if (scopedNodes.isEmpty()) return OfficialScreenClassification.ALLOWED

        return when (packageName) {
            INSTAGRAM_PACKAGE -> classifyInstagram(scopedNodes)
            YOUTUBE_PACKAGE -> classifyYouTube(scopedNodes)
            else -> OfficialScreenClassification.ALLOWED
        }
    }

    private fun classifyInstagram(nodes: List<ScreenNodeSnapshot>): OfficialScreenClassification {
        val nonStoryNodes = nodes.filterNot { isInstagramStoryNode(it) }

        val isPlayer = nonStoryNodes.any { node ->
            val viewId = node.viewId?.lowercase(Locale.ROOT).orEmpty()
            val className = node.className?.lowercase(Locale.ROOT).orEmpty()

            val hasPlayerViewId = IG_PLAYER_VIEW_ID_HINTS.any { viewId.contains(it) }
            val isScrollableClipsPager = node.isScrollable &&
                (className.contains("viewpager") || className.contains("recyclerview")) &&
                viewId.contains("clips") &&
                !viewId.contains("clips_tab")
            val hasPlayerDesc = matchesPlayerActionDesc(node, IG_PLAYER_DESC_HINTS)

            hasPlayerViewId || isScrollableClipsPager || hasPlayerDesc
        }
        if (isPlayer) return OfficialScreenClassification.INSTAGRAM_REELS_PLAYER

        val isTabOrFeed = nonStoryNodes.any { node ->
            val viewId = node.viewId?.lowercase(Locale.ROOT).orEmpty()

            val isSelectedReelsTab = node.isSelected && (
                viewId.contains("clips_tab") ||
                    viewId.contains("reels_tab") ||
                    matchesSelectedTabLabel(node.contentDescription, "reels") ||
                    matchesSelectedTabLabel(node.text, "reels")
                )
            val isReelsFeed = IG_FEED_VIEW_ID_HINTS.any { viewId.contains(it) }

            isSelectedReelsTab || isReelsFeed
        }
        if (isTabOrFeed) return OfficialScreenClassification.INSTAGRAM_REELS_TAB_OR_FEED

        return OfficialScreenClassification.ALLOWED
    }

    private fun classifyYouTube(nodes: List<ScreenNodeSnapshot>): OfficialScreenClassification {
        val isPlayer = nodes.any { node ->
            val viewId = node.viewId?.lowercase(Locale.ROOT).orEmpty()

            val hasPlayerViewId = YT_PLAYER_VIEW_ID_HINTS.any { viewId.contains(it) }
            val hasPlayerDesc = matchesPlayerActionDesc(node, YT_PLAYER_DESC_HINTS)
            hasPlayerViewId || hasPlayerDesc
        }
        if (isPlayer) return OfficialScreenClassification.YOUTUBE_SHORTS_PLAYER

        val isTabOrFeed = nodes.any { node ->
            val viewId = node.viewId?.lowercase(Locale.ROOT).orEmpty()

            val isSelectedShortsTab = node.isSelected && (
                matchesSelectedTabLabel(node.contentDescription, "shorts") ||
                    matchesSelectedTabLabel(node.text, "shorts") ||
                    viewId.contains("pivot_shorts") ||
                    viewId.contains("shorts_tab")
                )
            val isShortsShelfOrFeed = YT_FEED_VIEW_ID_HINTS.any { viewId.contains(it) }

            isSelectedShortsTab || isShortsShelfOrFeed
        }
        if (isTabOrFeed) return OfficialScreenClassification.YOUTUBE_SHORTS_TAB_OR_FEED

        return OfficialScreenClassification.ALLOWED
    }

    private fun matchesPlayerActionDesc(node: ScreenNodeSnapshot, hints: List<String>): Boolean {
        if (node.className?.endsWith("TextView", ignoreCase = true) == true) {
            return false
        }
        val desc = node.contentDescription?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return false
        if (desc.contains(" - ") || desc.contains("play video")) {
            return false
        }
        return hints.any { hint ->
            desc == hint ||
                desc.startsWith("$hint,") ||
                desc.startsWith("$hint.") ||
                (desc.startsWith(hint) &&
                    desc.length > hint.length &&
                    desc[hint.length].isWhitespace() &&
                    desc.substring(hint.length).trimStart().firstOrNull()?.isDigit() == true)
        }
    }

    private fun matchesSelectedTabLabel(rawLabel: String?, keyword: String): Boolean {
        val label = rawLabel?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return false
        return label == keyword ||
            label.startsWith("$keyword,") ||
            label == "$keyword sekmesi" ||
            label.startsWith("$keyword sekmesi,") ||
            label == "$keyword tab" ||
            label.startsWith("$keyword tab,")
    }

    private fun isInstagramStoryNode(node: ScreenNodeSnapshot): Boolean {
        val viewId = node.viewId?.lowercase(Locale.ROOT).orEmpty()
        return IG_STORIES_VIEW_ID_HINTS.any { viewId.contains(it) }
    }
}
