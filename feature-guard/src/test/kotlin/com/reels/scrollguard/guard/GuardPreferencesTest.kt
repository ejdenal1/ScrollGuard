package com.reels.scrollguard.guard

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.reels.scrollguard.policy.GuardSettings
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class GuardPreferencesTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private var day = LocalDate.of(2026, 11, 27)
    private fun prefs() = GuardPreferences(context) { day }

    @Test
    fun `defaults are guards on and zero counts`() {
        val prefs = prefs()
        assertTrue(prefs.instagramGuardEnabled)
        assertTrue(prefs.youtubeGuardEnabled)
        assertEquals(0, prefs.blockedToday())
        assertEquals(0, prefs.totalBlocked())
    }

    @Test
    fun `recordBlock counts today and total`() {
        val prefs = prefs()
        prefs.recordBlock()
        prefs.recordBlock()
        assertEquals(2, prefs.blockedToday())
        assertEquals(2, prefs.totalBlocked())
    }

    @Test
    fun `new day resets today but keeps total`() {
        val prefs = prefs()
        prefs.recordBlock()
        prefs.recordBlock()
        day = day.plusDays(1)
        assertEquals(0, prefs.blockedToday())
        assertEquals(2, prefs.totalBlocked())
        prefs.recordBlock()
        assertEquals(1, prefs.blockedToday())
        assertEquals(3, prefs.totalBlocked())
    }

    @Test
    fun `settings reflect toggles`() {
        val prefs = prefs()
        prefs.instagramGuardEnabled = false
        assertEquals(GuardSettings(instagramEnabled = false, youtubeEnabled = true), prefs().settings())
    }
}
