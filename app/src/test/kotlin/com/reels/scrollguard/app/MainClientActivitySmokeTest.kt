package com.reels.scrollguard.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.reels.scrollguard.MainClientActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class MainClientActivitySmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainClientActivity>()

    @Test
    fun setupGuardScreenRendersInsideMainClientActivity() {
        composeRule.onNodeWithText("ScrollGuard Setup & Diagnostics").assertIsDisplayed()
        composeRule.onNodeWithText("Open Sample Reel").assertIsDisplayed()
        composeRule.onNodeWithText("Open Sample Short").assertIsDisplayed()
        composeRule.onNodeWithText("Test Suggestion Prompt").assertIsDisplayed()
    }
}
