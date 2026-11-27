package com.reels.scrollguard.policy

import org.junit.Assert.assertEquals
import org.junit.Test

class OfficialAppScreenClassifierTest {

    @Test
    fun `empty nodes foreign package and unknown app return ALLOWED`() {
        assertEquals(
            OfficialScreenClassification.ALLOWED,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.INSTAGRAM_PACKAGE, emptyList()),
        )
        assertEquals(
            OfficialScreenClassification.ALLOWED,
            OfficialAppScreenClassifier.classify(
                OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
                listOf(
                    ScreenNodeSnapshot(
                        packageName = "com.android.systemui",
                        viewId = "com.instagram.android:id/clips_viewer_view_pager",
                        contentDescription = "Reels",
                        text = null,
                        className = "androidx.viewpager.widget.ViewPager",
                        isSelected = true,
                        isScrollable = true,
                    ),
                ),
            ),
        )
        assertEquals(
            OfficialScreenClassification.ALLOWED,
            OfficialAppScreenClassifier.classify(
                "com.example.other",
                listOf(
                    ScreenNodeSnapshot(
                        packageName = "com.example.other",
                        viewId = "clips_viewer",
                        contentDescription = "Shorts",
                        text = "Shorts",
                        className = null,
                        isSelected = true,
                    ),
                ),
            ),
        )
    }

    @Test
    fun `instagram home with stories tray and unselected clips tab is ALLOWED`() {
        val nodes = listOf(
            ScreenNodeSnapshot(
                packageName = OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
                viewId = "com.instagram.android:id/reels_tray_container",
                contentDescription = "Stories",
                text = null,
                className = "androidx.recyclerview.widget.RecyclerView",
                isScrollable = true,
            ),
            ScreenNodeSnapshot(
                packageName = OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
                viewId = "com.instagram.android:id/clips_tab",
                contentDescription = "Reels",
                text = null,
                className = "android.widget.FrameLayout",
                isSelected = false,
            ),
        )
        assertEquals(
            OfficialScreenClassification.ALLOWED,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.INSTAGRAM_PACKAGE, nodes),
        )
    }

    @Test
    fun `instagram selected reels tab and full-screen clips viewer classify accurately with player precedence`() {
        val tabNodes = listOf(
            ScreenNodeSnapshot(
                packageName = OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
                viewId = "com.instagram.android:id/clips_tab",
                contentDescription = "Reels, tab 4 of 5",
                text = null,
                className = "android.widget.FrameLayout",
                isSelected = true,
            ),
        )
        assertEquals(
            OfficialScreenClassification.INSTAGRAM_REELS_TAB_OR_FEED,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.INSTAGRAM_PACKAGE, tabNodes),
        )

        val playerPlusTabNodes = tabNodes + ScreenNodeSnapshot(
            packageName = OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
            viewId = "com.instagram.android:id/clips_viewer_view_pager",
            contentDescription = null,
            text = null,
            className = "androidx.viewpager2.widget.ViewPager2",
            isScrollable = true,
        )
        assertEquals(
            OfficialScreenClassification.INSTAGRAM_REELS_PLAYER,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.INSTAGRAM_PACKAGE, playerPlusTabNodes),
        )
    }

    @Test
    fun `youtube home and search title containing shorts with unselected tab are ALLOWED`() {
        val nodes = listOf(
            ScreenNodeSnapshot(
                packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                viewId = null,
                contentDescription = "Shorts",
                text = "Shorts",
                className = "android.view.ViewGroup",
                isSelected = false,
            ),
            ScreenNodeSnapshot(
                packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                viewId = "com.google.android.youtube:id/title",
                contentDescription = null,
                text = "Best Summer Shorts Review",
                className = "android.widget.TextView",
                isSelected = false,
            ),
        )
        assertEquals(
            OfficialScreenClassification.ALLOWED,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.YOUTUBE_PACKAGE, nodes),
        )
    }

    @Test
    fun `youtube selected shorts tab shelf and player nodes classify accurately`() {
        val selectedTab = listOf(
            ScreenNodeSnapshot(
                packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                viewId = null,
                contentDescription = "Shorts",
                text = null,
                className = "android.view.ViewGroup",
                isSelected = true,
            ),
        )
        assertEquals(
            OfficialScreenClassification.YOUTUBE_SHORTS_TAB_OR_FEED,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.YOUTUBE_PACKAGE, selectedTab),
        )

        val shelfNodes = listOf(
            ScreenNodeSnapshot(
                packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                viewId = "com.google.android.youtube:id/shorts_shelf_recycler",
                contentDescription = null,
                text = null,
                className = "androidx.recyclerview.widget.RecyclerView",
            ),
        )
        assertEquals(
            OfficialScreenClassification.YOUTUBE_SHORTS_TAB_OR_FEED,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.YOUTUBE_PACKAGE, shelfNodes),
        )

        val playerNodes = selectedTab + ScreenNodeSnapshot(
            packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
            viewId = "com.google.android.youtube:id/reel_recycler",
            contentDescription = null,
            text = null,
            className = "androidx.recyclerview.widget.RecyclerView",
            isScrollable = true,
        )
        assertEquals(
            OfficialScreenClassification.YOUTUBE_SHORTS_PLAYER,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.YOUTUBE_PACKAGE, playerNodes),
        )

        val lithoPlayerNodes = listOf(
            ScreenNodeSnapshot(
                packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                viewId = null,
                contentDescription = "Like this Short",
                text = null,
                className = "android.view.ViewGroup",
            ),
        )
        assertEquals(
            OfficialScreenClassification.YOUTUBE_SHORTS_PLAYER,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.YOUTUBE_PACKAGE, lithoPlayerNodes),
        )
    }

    @Test
    fun `youtube video card description mentioning short film is ALLOWED while Turkish selected reels tab is detected`() {
        val ytVideoCard = listOf(
            ScreenNodeSnapshot(
                packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                viewId = null,
                contentDescription = "Why I Like This Short Film - 10 minutes - Play video",
                text = "Why I Like This Short Film",
                className = "android.view.ViewGroup",
                isSelected = false,
            ),
        )
        assertEquals(
            OfficialScreenClassification.ALLOWED,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.YOUTUBE_PACKAGE, ytVideoCard),
        )

        val igVideoCard = listOf(
            ScreenNodeSnapshot(
                packageName = OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
                viewId = null,
                contentDescription = "Why I Like This Reel - 5 minutes - Play video",
                text = null,
                className = "android.view.ViewGroup",
                isSelected = false,
            ),
        )
        assertEquals(
            OfficialScreenClassification.ALLOWED,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.INSTAGRAM_PACKAGE, igVideoCard),
        )

        val turkishSelectedReelsTab = listOf(
            ScreenNodeSnapshot(
                packageName = OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
                viewId = null,
                contentDescription = "Reels sekmesi",
                text = null,
                className = "android.widget.FrameLayout",
                isSelected = true,
            ),
        )
        assertEquals(
            OfficialScreenClassification.INSTAGRAM_REELS_TAB_OR_FEED,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.INSTAGRAM_PACKAGE, turkishSelectedReelsTab),
        )

        val turkishUnselectedReelsTab = listOf(
            ScreenNodeSnapshot(
                packageName = OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
                viewId = null,
                contentDescription = "Reels sekmesi",
                text = null,
                className = "android.widget.FrameLayout",
                isSelected = false,
            ),
        )
        assertEquals(
            OfficialScreenClassification.ALLOWED,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.INSTAGRAM_PACKAGE, turkishUnselectedReelsTab),
        )
    }

    @Test
    fun `textview video titles and chip labels are ALLOWED while text Reels tab and Turkish player hints are detected`() {
        val falsePositiveCases = listOf(
            OfficialAppScreenClassifier.YOUTUBE_PACKAGE to listOf(
                ScreenNodeSnapshot(
                    packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                    viewId = "com.google.android.youtube:id/title",
                    contentDescription = "Like This Short Film",
                    text = "Like This Short Film",
                    className = "android.widget.TextView",
                ),
            ),
            OfficialAppScreenClassifier.YOUTUBE_PACKAGE to listOf(
                ScreenNodeSnapshot(
                    packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                    viewId = null,
                    contentDescription = "Like this Short: A Cinematography Essay",
                    text = null,
                    className = "android.widget.TextView",
                ),
            ),
            OfficialAppScreenClassifier.YOUTUBE_PACKAGE to listOf(
                ScreenNodeSnapshot(
                    packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                    viewId = null,
                    contentDescription = "Like this Short: A Cinematography Essay",
                    text = null,
                    className = null,
                ),
            ),
            OfficialAppScreenClassifier.YOUTUBE_PACKAGE to listOf(
                ScreenNodeSnapshot(
                    packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                    viewId = null,
                    contentDescription = "Comment on this short story",
                    text = null,
                    className = "android.widget.TextView",
                ),
            ),
            OfficialAppScreenClassifier.YOUTUBE_PACKAGE to listOf(
                ScreenNodeSnapshot(
                    packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                    viewId = null,
                    contentDescription = "Comment on this short story",
                    text = null,
                    className = null,
                ),
            ),
            OfficialAppScreenClassifier.INSTAGRAM_PACKAGE to listOf(
                ScreenNodeSnapshot(
                    packageName = OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
                    viewId = null,
                    contentDescription = "Like this Reel: Behind the Scenes",
                    text = null,
                    className = "android.widget.TextView",
                ),
            ),
            OfficialAppScreenClassifier.INSTAGRAM_PACKAGE to listOf(
                ScreenNodeSnapshot(
                    packageName = OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
                    viewId = null,
                    contentDescription = "Like this Reel: Behind the Scenes",
                    text = null,
                    className = null,
                ),
            ),
            OfficialAppScreenClassifier.YOUTUBE_PACKAGE to listOf(
                ScreenNodeSnapshot(
                    packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                    viewId = "com.google.android.youtube:id/chip",
                    contentDescription = "Shorts hakkında belgesel",
                    text = "Shorts hakkında belgesel",
                    className = "android.widget.TextView",
                    isSelected = true,
                ),
            ),
        )
        for ((pkg, nodes) in falsePositiveCases) {
            assertEquals(
                OfficialScreenClassification.ALLOWED,
                OfficialAppScreenClassifier.classify(pkg, nodes),
            )
        }

        val textOnlySelectedReelsTab = listOf(
            ScreenNodeSnapshot(
                packageName = OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
                viewId = null,
                contentDescription = null,
                text = "Reels",
                className = "android.widget.TextView",
                isSelected = true,
            ),
        )
        assertEquals(
            OfficialScreenClassification.INSTAGRAM_REELS_TAB_OR_FEED,
            OfficialAppScreenClassifier.classify(OfficialAppScreenClassifier.INSTAGRAM_PACKAGE, textOnlySelectedReelsTab),
        )

        val igTurkishPlayerButtons = listOf(
            "Bu Reels videosunu beğen",
            "Bu Reels'i beğen, 42",
            "Bu Reels videosuna yorum yap",
        )
        for (desc in igTurkishPlayerButtons) {
            assertEquals(
                OfficialScreenClassification.INSTAGRAM_REELS_PLAYER,
                OfficialAppScreenClassifier.classify(
                    OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
                    listOf(
                        ScreenNodeSnapshot(
                            packageName = OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
                            viewId = null,
                            contentDescription = desc,
                            text = null,
                            className = "android.view.ViewGroup",
                        ),
                    ),
                ),
            )
        }

        val ytTurkishPlayerButtons = listOf(
            "Bu Shorts videosunu beğen",
            "Bu Short'u beğen 125",
            "Bu Short videosunu beğen",
            "Bu Shorts'u beğen",
        )
        for (desc in ytTurkishPlayerButtons) {
            assertEquals(
                OfficialScreenClassification.YOUTUBE_SHORTS_PLAYER,
                OfficialAppScreenClassifier.classify(
                    OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                    listOf(
                        ScreenNodeSnapshot(
                            packageName = OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
                            viewId = null,
                            contentDescription = desc,
                            text = null,
                            className = "android.view.ViewGroup",
                        ),
                    ),
                ),
            )
        }
    }
}
