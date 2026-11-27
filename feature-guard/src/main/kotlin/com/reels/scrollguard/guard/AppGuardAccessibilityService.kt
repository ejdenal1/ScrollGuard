package com.reels.scrollguard.guard

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import com.reels.scrollguard.policy.GuardDecision
import com.reels.scrollguard.policy.GuardDecisionEngine
import com.reels.scrollguard.policy.OfficialAppScreenClassifier
import com.reels.scrollguard.policy.PlatformSurface

/**
 * Watches the official Instagram and YouTube apps. When the Reels/Shorts tab or player is on
 * screen it presses Back, counts the block and shows an activity suggestion.
 * Screen content is only read on the device to classify it; nothing is stored or sent.
 */
class AppGuardAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val engine = GuardDecisionEngine()
    private val prefs by lazy { GuardPreferences(this) }
    private var evaluationPending = false

    private val evaluate = Runnable {
        evaluationPending = false
        evaluateActiveWindow()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg !in WATCHED_PACKAGES || evaluationPending) return
        evaluationPending = true
        handler.postDelayed(evaluate, DEBOUNCE_MS)
    }

    private fun evaluateActiveWindow() {
        val root = rootInActiveWindow ?: return
        try {
            val pkg = root.packageName?.toString() ?: return
            if (pkg !in WATCHED_PACKAGES) return
            val classification = OfficialAppScreenClassifier.classify(pkg, NodeSnapshotter.snapshot(root))
            val decision = engine.decide(pkg, classification, prefs.settings(), SystemClock.elapsedRealtime())
            if (decision is GuardDecision.Block) block(decision)
        } finally {
            NodeSnapshotter.recycleCompat(root)
        }
    }

    private fun block(decision: GuardDecision.Block) {
        performGlobalAction(GLOBAL_ACTION_BACK)
        prefs.recordBlock()
        val reason = if (decision.surface == PlatformSurface.YOUTUBE) {
            PromptReason.YOUTUBE_SHORTS
        } else {
            PromptReason.INSTAGRAM_REELS
        }
        // Let Back land in the official app before our prompt takes the foreground.
        handler.postDelayed({
            runCatching { startActivity(GuardPromptActivity.intent(this, reason)) }
        }, PROMPT_DELAY_MS)
    }

    override fun onInterrupt() {
        handler.removeCallbacksAndMessages(null)
        evaluationPending = false
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private companion object {
        val WATCHED_PACKAGES = setOf(
            OfficialAppScreenClassifier.INSTAGRAM_PACKAGE,
            OfficialAppScreenClassifier.YOUTUBE_PACKAGE,
        )
        const val DEBOUNCE_MS = 250L
        const val PROMPT_DELAY_MS = 200L
    }
}
