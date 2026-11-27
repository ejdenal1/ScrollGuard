package com.reels.scrollguard.guard

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import com.reels.scrollguard.policy.ScreenNodeSnapshot

/** Flattens an accessibility node tree into plain snapshots for the screen classifier. */
internal object NodeSnapshotter {

    fun snapshot(
        root: AccessibilityNodeInfo,
        maxNodes: Int = 2_000,
        maxDepth: Int = 40,
    ): List<ScreenNodeSnapshot> {
        val result = ArrayList<ScreenNodeSnapshot>()
        // Depth-first, pre-order. Every node except the caller-owned root is ours to recycle.
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        while (stack.isNotEmpty()) {
            val (node, depth) = stack.removeLast()
            if (result.size < maxNodes) {
                result.add(node.toSnapshot())
                if (depth < maxDepth) {
                    for (i in node.childCount - 1 downTo 0) {
                        node.getChild(i)?.let { stack.addLast(it to depth + 1) }
                    }
                }
            }
            if (node !== root) recycleCompat(node)
        }
        return result
    }

    fun recycleCompat(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            @Suppress("DEPRECATION")
            node.recycle()
        }
    }

    private fun AccessibilityNodeInfo.toSnapshot() = ScreenNodeSnapshot(
        packageName = packageName?.toString().orEmpty(),
        viewId = viewIdResourceName,
        contentDescription = contentDescription?.toString(),
        text = text?.toString(),
        className = className?.toString(),
        isSelected = isSelected,
        isScrollable = isScrollable,
    )
}
