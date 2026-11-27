package com.reels.scrollguard.guard

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class AppGuardAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit
}
