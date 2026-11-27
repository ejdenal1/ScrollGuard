package com.reels.scrollguard.guard

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class SetupGuardScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val state = SetupState(
        accessibilityEnabled = false,
        instagramGuardEnabled = true,
        youtubeGuardEnabled = true,
        instagramLinks = LinkHandlingStatus.NONE,
        youtubeLinks = LinkHandlingStatus.NONE,
        blockedToday = 3,
        totalBlocked = 10,
    )

    private fun actions(
        onToggleInstagramGuard: (Boolean) -> Unit = {},
        onOpenPastedLink: (String) -> Unit = {},
    ) = SetupActions(
        onOpenAccessibilitySettings = {},
        onOpenAppInfo = {},
        onToggleInstagramGuard = onToggleInstagramGuard,
        onToggleYouTubeGuard = {},
        onOpenLinkSettings = {},
        onOpenInstagramAppLinkSettings = {},
        onOpenYouTubeAppLinkSettings = {},
        onOpenInstagram = {},
        onOpenYouTube = {},
        onOpenPastedLink = onOpenPastedLink,
        onTestReelsBlock = {},
        onTestShortsBlock = {},
        onTestSuggestionPrompt = {},
    )

    @Test
    fun `inactive guard shows off status and enable button`() {
        composeRule.setContent { SetupGuardScreen(state, actions()) }
        composeRule.onNodeWithText("Off").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Turn on in Accessibility settings").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `toggle calls back with new value`() {
        var toggled: Boolean? = null
        composeRule.setContent { SetupGuardScreen(state, actions(onToggleInstagramGuard = { toggled = it })) }
        composeRule.onNodeWithText("Block Instagram Reels").performScrollTo().performClick()
        assertEquals(false, toggled)
    }

    @Test
    fun `paste field opens typed link`() {
        var opened: String? = null
        composeRule.setContent { SetupGuardScreen(state, actions(onOpenPastedLink = { opened = it })) }
        composeRule.onNodeWithText("Paste a Reel or Short link").performScrollTo().performTextInput("https://youtu.be/abc")
        composeRule.onNodeWithText("Open").performScrollTo().performClick()
        assertEquals("https://youtu.be/abc", opened)
    }

    @Test
    fun `stats show counts`() {
        composeRule.setContent { SetupGuardScreen(state, actions()) }
        composeRule.onNodeWithText("Blocked today: 3").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Total: 10").performScrollTo().assertIsDisplayed()
    }
}
