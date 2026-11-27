package com.reels.scrollguard.client

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.reels.scrollguard.guard.DeviceSetupHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class WebClientActivityTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `launch without a supported link finishes`() {
        val activity = Robolectric.buildActivity(
            WebClientActivity::class.java,
            Intent(context, WebClientActivity::class.java),
        ).create().get()
        assertTrue(activity.isFinishing)
    }

    @Test
    fun `launch with single reel shows single video chip`() {
        ActivityScenario.launch<WebClientActivity>(
            WebClientActivity.intent(context, "https://www.instagram.com/reel/ABC123/"),
        ).use {
            composeRule.onNodeWithText("Single video").assertIsDisplayed()
        }
    }

    @Test
    fun `renderer crash closes the client instead of the app`() {
        val activity = Robolectric.buildActivity(
            WebClientActivity::class.java,
            WebClientActivity.intent(context, "https://www.instagram.com/reel/ABC123/"),
        ).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        val webView = findWebView(activity.window.decorView)
            ?: throw AssertionError("WebView not found in the activity")
        val client = shadowOf(webView).webViewClient
        val handled = client.onRenderProcessGone(
            webView,
            object : RenderProcessGoneDetail() {
                override fun didCrash() = true
                override fun rendererPriorityAtExit() = 0
            },
        )
        assertTrue(handled)
        assertTrue(activity.isFinishing)
    }

    private fun findWebView(view: View): WebView? {
        if (view is WebView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) findWebView(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    @Test
    fun `bridge callbacks run on the main thread`() {
        var recorded: String? = null
        var thread: Thread? = null
        val bridge = ScrollGuardBridge(
            onRoute = {
                recorded = it
                thread = Thread.currentThread()
            },
            onEnded = {},
            onSwipe = {},
        )
        Thread { bridge.onSpaRouteChanged("u") }.apply { start(); join() }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("u", recorded)
        assertSame(Looper.getMainLooper().thread, thread)
    }

    @Test
    fun `every declared host resolves to the web client`() {
        for (host in DeviceSetupHelper.INSTAGRAM_HOSTS + DeviceSetupHelper.YOUTUBE_HOSTS) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://$host/some/path"))
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setPackage(context.packageName)
            val matches = context.packageManager.queryIntentActivities(intent, 0)
            assertTrue(
                "$host does not open WebClientActivity",
                matches.any { it.activityInfo.name == WebClientActivity::class.java.name },
            )
        }
    }

    @Test
    fun `shared text opens the web client`() {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(context.packageName)
        val matches = context.packageManager.queryIntentActivities(intent, 0)
        assertTrue(matches.any { it.activityInfo.name == WebClientActivity::class.java.name })
    }
}
