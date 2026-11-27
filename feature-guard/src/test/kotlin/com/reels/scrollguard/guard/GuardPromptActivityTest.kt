package com.reels.scrollguard.guard

import android.app.Application
import android.content.ComponentName
import android.content.pm.ActivityInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class GuardPromptActivityTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<GuardPromptActivity>()

    @Test
    fun `default prompt shows test title and three actions`() {
        composeRule.onNodeWithText("ScrollGuard Activity Suggestion").assertIsDisplayed()
        composeRule.onNodeWithText("I'll do it").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Another one").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Close").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `close finishes the prompt`() {
        val activity = composeRule.activity
        composeRule.onNodeWithText("Close").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(activity.isFinishing)
    }

    @Test
    fun `prompt activity runs in its own task and is excluded from recents`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val info = context.packageManager.getActivityInfo(ComponentName(context, GuardPromptActivity::class.java), 0)
        assertTrue("taskAffinity was ${info.taskAffinity}", info.taskAffinity.isNullOrEmpty())
        assertTrue((info.flags and ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS) != 0)
    }
}
