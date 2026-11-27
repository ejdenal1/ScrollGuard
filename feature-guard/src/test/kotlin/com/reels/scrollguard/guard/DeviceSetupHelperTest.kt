package com.reels.scrollguard.guard

import android.app.Application
import android.content.ComponentName
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DeviceSetupHelperTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val appComponent = ComponentName(
        "com.reels.scrollguard",
        "com.reels.scrollguard.guard.AppGuardAccessibilityService",
    )

    @Test
    fun `service list matches full and short component names`() {
        assertTrue(
            DeviceSetupHelper.isServiceInList(
                "a.b/.X:com.reels.scrollguard/com.reels.scrollguard.guard.AppGuardAccessibilityService",
                appComponent,
            ),
        )
        assertTrue(
            DeviceSetupHelper.isServiceInList("com.reels.scrollguard/.guard.AppGuardAccessibilityService", appComponent),
        )
    }

    @Test
    fun `service list rejects null empty and other services`() {
        assertFalse(DeviceSetupHelper.isServiceInList(null, appComponent))
        assertFalse(DeviceSetupHelper.isServiceInList("", appComponent))
        assertFalse(DeviceSetupHelper.isServiceInList("com.other/.Service:garbage", appComponent))
    }

    @Test
    fun `accessibility enabled reads secure settings`() {
        assertFalse(DeviceSetupHelper.isAccessibilityGuardEnabled(context))
        Settings.Secure.putString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ComponentName(context, AppGuardAccessibilityService::class.java).flattenToString(),
        )
        assertTrue(DeviceSetupHelper.isAccessibilityGuardEnabled(context))
    }

    @Test
    fun `link status aggregation`() {
        val hosts = DeviceSetupHelper.INSTAGRAM_HOSTS
        fun all(state: Int) = hosts.associateWith { state }

        assertEquals(LinkHandlingStatus.DISABLED_BY_USER, DeviceSetupHelper.aggregateLinkStatus(false, all(1), hosts))
        assertEquals(LinkHandlingStatus.VERIFIED, DeviceSetupHelper.aggregateLinkStatus(true, all(2), hosts))
        assertEquals(
            LinkHandlingStatus.SELECTED,
            DeviceSetupHelper.aggregateLinkStatus(true, all(1) + (hosts.first() to 2), hosts),
        )
        assertEquals(
            LinkHandlingStatus.NONE,
            DeviceSetupHelper.aggregateLinkStatus(true, all(1) + (hosts.first() to 0), hosts),
        )
        assertEquals(LinkHandlingStatus.NONE, DeviceSetupHelper.aggregateLinkStatus(true, mapOf("other.com" to 1), hosts))
    }

    @Test
    fun `link status lookup never throws`() {
        assertNotNull(DeviceSetupHelper.getInstagramLinkSelectionState(context))
        assertNotNull(DeviceSetupHelper.getYouTubeLinkSelectionState(context))
    }

    @Test
    fun `broadcast action constant is unchanged`() {
        assertEquals(
            "com.reels.scrollguard.ACTION_SHOW_SUGGESTION_PROMPT",
            GuardBroadcasts.ACTION_SHOW_SUGGESTION_PROMPT,
        )
    }
}
