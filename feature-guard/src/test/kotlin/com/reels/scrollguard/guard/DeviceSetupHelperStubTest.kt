package com.reels.scrollguard.guard

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DeviceSetupHelperStubTest {

    @Test
    fun `stub DeviceSetupHelper returns safe defaults on SDK 35`() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        assertFalse(DeviceSetupHelper.isAccessibilityGuardEnabled(context))
        assertEquals(LinkHandlingStatus.UNKNOWN, DeviceSetupHelper.getInstagramLinkSelectionState(context))
        assertEquals(LinkHandlingStatus.UNKNOWN, DeviceSetupHelper.getYouTubeLinkSelectionState(context))
        assertEquals(
            "com.reels.scrollguard.ACTION_SHOW_SUGGESTION_PROMPT",
            GuardBroadcasts.ACTION_SHOW_SUGGESTION_PROMPT,
        )
    }
}
