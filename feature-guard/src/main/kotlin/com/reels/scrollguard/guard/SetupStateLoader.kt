package com.reels.scrollguard.guard

import android.content.Context

/** Reads everything the setup screen shows; call [load] again after returning from settings. */
class SetupStateLoader(
    context: Context,
    private val prefs: GuardPreferences = GuardPreferences(context),
    private val status: GuardStatusProvider = DeviceSetupHelper,
) {
    private val appContext = context.applicationContext

    fun load(): SetupState = SetupState(
        accessibilityEnabled = status.isAccessibilityGuardEnabled(appContext),
        instagramGuardEnabled = prefs.instagramGuardEnabled,
        youtubeGuardEnabled = prefs.youtubeGuardEnabled,
        instagramLinks = status.getInstagramLinkSelectionState(appContext),
        youtubeLinks = status.getYouTubeLinkSelectionState(appContext),
        blockedToday = prefs.blockedToday(),
        totalBlocked = prefs.totalBlocked(),
    )
}
