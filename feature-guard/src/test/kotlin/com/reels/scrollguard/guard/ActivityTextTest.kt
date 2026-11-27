package com.reels.scrollguard.guard

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.reels.scrollguard.policy.BuiltInActivities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ActivityTextTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `every built-in activity has string resources`() {
        for (activity in BuiltInActivities.ALL) {
            assertNotNull("missing resources for ${activity.id}", ActivityText.resourcesFor(activity.id))
        }
    }

    @Test
    fun `english resources match core-policy text`() {
        for (activity in BuiltInActivities.ALL) {
            assertEquals(activity.title, ActivityText.title(context, activity))
            assertEquals(activity.description, ActivityText.description(context, activity))
        }
    }

    @Test
    @Config(qualifiers = "tr")
    fun `turkish titles are translated`() {
        val stretch = BuiltInActivities.ALL.first { it.id == "stretch-break" }
        val title = ActivityText.title(context, stretch)
        assertTrue(title.isNotBlank())
        assertNotEquals("5-Minute Full-Body Stretch", title)
    }
}
