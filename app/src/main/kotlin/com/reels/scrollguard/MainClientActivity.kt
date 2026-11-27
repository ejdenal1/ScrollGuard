package com.reels.scrollguard

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.reels.scrollguard.client.WebClientActivity
import com.reels.scrollguard.guard.DeviceSetupHelper
import com.reels.scrollguard.guard.GuardPreferences
import com.reels.scrollguard.guard.GuardPromptActivity
import com.reels.scrollguard.guard.PromptReason
import com.reels.scrollguard.guard.SetupActions
import com.reels.scrollguard.guard.SetupGuardScreen
import com.reels.scrollguard.guard.SetupStateLoader
import com.reels.scrollguard.guard.ui.ScrollGuardTheme
import com.reels.scrollguard.policy.LaunchUrlResolver
import com.reels.scrollguard.policy.OfficialAppScreenClassifier
import com.reels.scrollguard.policy.UrlPolicyRouter

class MainClientActivity : ComponentActivity() {

    private val prefs by lazy { GuardPreferences(this) }
    private val loader by lazy { SetupStateLoader(this, prefs) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScrollGuardTheme {
                var state by remember { mutableStateOf(loader.load()) }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { state = loader.load() }

                val actions = remember {
                    SetupActions(
                        onOpenAccessibilitySettings = { launch(DeviceSetupHelper.accessibilitySettingsIntent()) },
                        onOpenAppInfo = { launch(DeviceSetupHelper.appDetailsIntent(this)) },
                        onToggleInstagramGuard = {
                            prefs.instagramGuardEnabled = it
                            state = loader.load()
                        },
                        onToggleYouTubeGuard = {
                            prefs.youtubeGuardEnabled = it
                            state = loader.load()
                        },
                        onOpenLinkSettings = { launch(DeviceSetupHelper.openByDefaultIntent(this)) },
                        onOpenInstagramAppLinkSettings = {
                            launchForApp(OfficialAppScreenClassifier.INSTAGRAM_PACKAGE)
                        },
                        onOpenYouTubeAppLinkSettings = {
                            launchForApp(OfficialAppScreenClassifier.YOUTUBE_PACKAGE)
                        },
                        onOpenInstagram = { openClient(UrlPolicyRouter.INSTAGRAM_FOLLOWING_URL) },
                        onOpenYouTube = { openClient(UrlPolicyRouter.YOUTUBE_SUBSCRIPTIONS_URL) },
                        onOpenPastedLink = { text ->
                            val url = LaunchUrlResolver.fromPastedText(text)
                            if (url == null) toast(R.string.toast_no_link) else openClient(url)
                        },
                        onTestReelsBlock = { openClient(TEST_REELS_URL) },
                        onTestShortsBlock = { openClient(TEST_SHORTS_URL) },
                        onTestSuggestionPrompt = {
                            launch(GuardPromptActivity.intent(this, PromptReason.TEST))
                        },
                    )
                }

                Scaffold { innerPadding ->
                    SetupGuardScreen(
                        state = state,
                        actions = actions,
                        modifier = Modifier
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                            .imePadding(),
                    )
                }
            }
        }
    }

    private fun openClient(url: String) = launch(WebClientActivity.intent(this, url))

    private fun launchForApp(packageName: String) {
        val installed = runCatching { packageManager.getPackageInfo(packageName, 0) }.isSuccess
        if (!installed) {
            toast(R.string.toast_app_missing)
            return
        }
        launch(DeviceSetupHelper.openByDefaultIntent(this, packageName))
    }

    private fun launch(intent: Intent) {
        runCatching { startActivity(intent) }.onFailure { toast(R.string.toast_app_missing) }
    }

    private fun toast(@StringRes message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private companion object {
        // Both are blocked surfaces: the client should land on Following / Subscriptions instead.
        const val TEST_REELS_URL = "https://www.instagram.com/reels/"
        const val TEST_SHORTS_URL = "https://m.youtube.com/shorts"
    }
}
