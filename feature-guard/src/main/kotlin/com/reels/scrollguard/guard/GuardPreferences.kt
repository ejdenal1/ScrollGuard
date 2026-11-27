package com.reels.scrollguard.guard

import android.content.Context
import com.reels.scrollguard.policy.GuardSettings
import java.time.LocalDate

/** Guard toggles and block counters, shared by the setup screen and the accessibility service. */
class GuardPreferences(
    context: Context,
    private val today: () -> LocalDate = LocalDate::now,
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var instagramGuardEnabled: Boolean
        get() = prefs.getBoolean(KEY_INSTAGRAM, true)
        set(value) = prefs.edit().putBoolean(KEY_INSTAGRAM, value).apply()

    var youtubeGuardEnabled: Boolean
        get() = prefs.getBoolean(KEY_YOUTUBE, true)
        set(value) = prefs.edit().putBoolean(KEY_YOUTUBE, value).apply()

    fun blockedToday(): Int =
        if (prefs.getString(KEY_DAY, null) == today().toString()) prefs.getInt(KEY_TODAY, 0) else 0

    fun totalBlocked(): Int = prefs.getInt(KEY_TOTAL, 0)

    fun recordBlock() {
        prefs.edit()
            .putString(KEY_DAY, today().toString())
            .putInt(KEY_TODAY, blockedToday() + 1)
            .putInt(KEY_TOTAL, totalBlocked() + 1)
            .apply()
    }

    fun settings(): GuardSettings = GuardSettings(
        instagramEnabled = instagramGuardEnabled,
        youtubeEnabled = youtubeGuardEnabled,
    )

    private companion object {
        const val PREFS_NAME = "scrollguard_guard"
        const val KEY_INSTAGRAM = "instagram_enabled"
        const val KEY_YOUTUBE = "youtube_enabled"
        const val KEY_DAY = "blocked_day"
        const val KEY_TODAY = "blocked_today"
        const val KEY_TOTAL = "blocked_total"
    }
}
