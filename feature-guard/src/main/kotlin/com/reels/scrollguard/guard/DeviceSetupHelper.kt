package com.reels.scrollguard.guard

import android.content.Context

interface GuardStatusProvider {
    fun isAccessibilityGuardEnabled(context: Context): Boolean
    fun getInstagramLinkSelectionState(context: Context): LinkHandlingStatus
    fun getYouTubeLinkSelectionState(context: Context): LinkHandlingStatus
}

object DeviceSetupHelper : GuardStatusProvider {
    override fun isAccessibilityGuardEnabled(context: Context): Boolean = false

    override fun getInstagramLinkSelectionState(context: Context): LinkHandlingStatus =
        LinkHandlingStatus.UNKNOWN

    override fun getYouTubeLinkSelectionState(context: Context): LinkHandlingStatus =
        LinkHandlingStatus.UNKNOWN
}
