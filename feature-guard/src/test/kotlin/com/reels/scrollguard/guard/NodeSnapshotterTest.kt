package com.reels.scrollguard.guard

import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.reels.scrollguard.policy.ScreenNodeSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class NodeSnapshotterTest {

    private fun node(viewId: String): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        packageName = "com.instagram.android"
        viewIdResourceName = viewId
    }

    @Test
    fun `snapshot maps node fields depth first`() {
        val root = node("root")
        val child = node("com.instagram.android:id/clips_viewer").apply {
            contentDescription = "Like this reel"
            className = "android.widget.FrameLayout"
            isSelected = true
            isScrollable = true
        }
        shadowOf(root).addChild(child)

        val nodes = NodeSnapshotter.snapshot(root)

        assertEquals(2, nodes.size)
        assertEquals("root", nodes[0].viewId)
        assertEquals(
            ScreenNodeSnapshot(
                packageName = "com.instagram.android",
                viewId = "com.instagram.android:id/clips_viewer",
                contentDescription = "Like this reel",
                text = null,
                className = "android.widget.FrameLayout",
                isSelected = true,
                isScrollable = true,
            ),
            nodes[1],
        )
    }

    @Test
    fun `snapshot stops at max nodes`() {
        val root = node("root")
        repeat(10) { shadowOf(root).addChild(node("child$it")) }
        assertEquals(5, NodeSnapshotter.snapshot(root, maxNodes = 5).size)
    }

    @Test
    fun `snapshot stops at max depth`() {
        val root = node("d0")
        var parent = root
        for (depth in 1..5) {
            val child = node("d$depth")
            shadowOf(parent).addChild(child)
            parent = child
        }
        assertEquals(listOf("d0", "d1", "d2"), NodeSnapshotter.snapshot(root, maxDepth = 2).map { it.viewId })
    }
}
