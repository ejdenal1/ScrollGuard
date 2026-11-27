package com.reels.scrollguard.client

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.reels.scrollguard.R
import com.reels.scrollguard.guard.ui.ScrollGuardTheme
import com.reels.scrollguard.guard.ui.SuggestionCard
import com.reels.scrollguard.policy.ClientMode
import com.reels.scrollguard.policy.ContentScript
import com.reels.scrollguard.policy.ContentRuleScripts
import com.reels.scrollguard.policy.LaunchUrlResolver
import com.reels.scrollguard.policy.NavigationAction
import com.reels.scrollguard.policy.Notice
import com.reels.scrollguard.policy.PlatformSurface
import com.reels.scrollguard.policy.ProductiveActivity
import com.reels.scrollguard.policy.SuggestionRepository
import com.reels.scrollguard.policy.WebClientNavigator
import com.reels.scrollguard.policy.scriptSource
import org.json.JSONObject

/**
 * Scroll-free WebView client for instagram.com and m.youtube.com. Every navigation goes through
 * [WebClientNavigator]; the content scripts hide Reels/Explore/Shorts and lock single items.
 */
class WebClientActivity : ComponentActivity() {

    private val navigator = WebClientNavigator()
    private val suggestions = SuggestionRepository()
    private lateinit var webView: WebView
    private var webViewDestroyed = false

    /** Script for the page currently shown (null on login/consent pages in single mode). */
    private var pageScript: ContentScript? = null

    private var mode by mutableStateOf<ClientMode?>(null)
    private var endedSuggestion by mutableStateOf<ProductiveActivity?>(null)
    private var lastSwipeNoticeAt = 0L

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private val backCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            when {
                customView != null -> exitFullscreen()
                endedSuggestion != null -> endedSuggestion = null
                webView.canGoBack() -> webView.goBack()
                else -> finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra(EXTRA_URL)
            ?: LaunchUrlResolver.resolve(intent.action, intent.dataString, intent.getStringExtra(Intent.EXTRA_TEXT))
        val first = url?.let { navigator.start(it) }
        when (first) {
            is NavigationAction.Load -> Unit
            is NavigationAction.OpenExternal -> {
                openExternal(first.url)
                finish()
                return
            }
            else -> {
                toast(R.string.toast_no_link)
                finish()
                return
            }
        }

        enableEdgeToEdge()
        webView = createWebView()
        onBackPressedDispatcher.addCallback(this, backCallback)
        setContent {
            ScrollGuardTheme {
                ClientScreen(
                    mode = mode,
                    endedSuggestion = endedSuggestion,
                    webView = webView,
                    onFeed = { perform(navigator.goToFeed()) },
                    onClose = ::finish,
                    onReplay = { navigator.replay()?.let(::perform) },
                    onAnotherSuggestion = { endedSuggestion = suggestions.nextSuggestion() },
                )
            }
        }
        perform(first)
    }

    override fun onDestroy() {
        if (::webView.isInitialized) destroyWebView()
        super.onDestroy()
    }

    private fun destroyWebView() {
        if (webViewDestroyed) return
        webViewDestroyed = true
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(): WebView = WebView(this).apply {
        val view = this
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(view, true)
        }
        addJavascriptInterface(
            ScrollGuardBridge(
                onRoute = { perform(navigator.onSpaRouteChanged(it)) },
                onEnded = ::onItemEnded,
                onSwipe = { onSwipeAttempted() },
            ),
            ContentRuleScripts.JS_BRIDGE_NAME,
        )
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame) return false
                return when (val action = navigator.onMainFrameNavigation(request.url.toString())) {
                    is NavigationAction.Allow, NavigationAction.Ignore -> {
                        mode = navigator.mode
                        false
                    }
                    else -> {
                        perform(action)
                        true
                    }
                }
            }

            override fun onPageCommitVisible(view: WebView, url: String) {
                perform(navigator.onPageLoaded(url))
            }

            override fun onPageFinished(view: WebView, url: String) {
                injectPageScript()
            }

            // A crashed or killed renderer would otherwise take the whole process down,
            // including the accessibility guard.
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                destroyWebView()
                finish()
                return true
            }
        }
        webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                enterFullscreen(view, callback)
            }

            override fun onHideCustomView() {
                exitFullscreen()
            }
        }
    }

    private fun perform(action: NavigationAction) {
        if (webViewDestroyed) return
        when (action) {
            is NavigationAction.Load -> {
                endedSuggestion = null
                pageScript = action.script
                if (action.replace) {
                    // Swap the current history entry so Back never lands on the blocked page.
                    webView.evaluateJavascript("location.replace(${JSONObject.quote(action.url)})", null)
                } else {
                    webView.loadUrl(action.url)
                }
                showNotice(action.notice)
            }
            is NavigationAction.Allow -> {
                pageScript = action.script
                injectPageScript()
            }
            is NavigationAction.Cancel -> showNotice(action.notice)
            is NavigationAction.OpenExternal -> openExternal(action.url)
            NavigationAction.Ignore -> Unit
        }
        mode = navigator.mode
    }

    private fun injectPageScript() {
        if (webViewDestroyed) return
        val script = pageScript ?: return
        webView.evaluateJavascript(scriptSource(script), null)
    }

    private fun onItemEnded() {
        if (navigator.mode is ClientMode.Single) endedSuggestion = suggestions.nextSuggestion()
    }

    private fun onSwipeAttempted() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastSwipeNoticeAt < SWIPE_NOTICE_INTERVAL_MS) return
        lastSwipeNoticeAt = now
        toast(R.string.notice_swipe_off)
    }

    private fun showNotice(notice: Notice?) {
        when (notice) {
            Notice.SURFACE_BLOCKED -> toast(R.string.notice_surface_blocked)
            Notice.ONE_ITEM_AT_A_TIME -> toast(R.string.notice_one_item)
            null -> Unit
        }
    }

    private fun openExternal(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            toast(R.string.toast_app_missing)
        }
    }

    private fun enterFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (customView != null) {
            callback.onCustomViewHidden()
            return
        }
        customView = view
        customViewCallback = callback
        (window.decorView as FrameLayout).addView(
            view,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun exitFullscreen() {
        val view = customView ?: return
        (window.decorView as FrameLayout).removeView(view)
        WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
        customViewCallback?.onCustomViewHidden()
        customView = null
        customViewCallback = null
    }

    private fun toast(@StringRes message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val EXTRA_URL = "com.reels.scrollguard.extra.URL"
        private const val SWIPE_NOTICE_INTERVAL_MS = 3_000L

        fun intent(context: Context, url: String): Intent =
            Intent(context, WebClientActivity::class.java).putExtra(EXTRA_URL, url)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClientScreen(
    mode: ClientMode?,
    endedSuggestion: ProductiveActivity?,
    webView: WebView,
    onFeed: () -> Unit,
    onClose: () -> Unit,
    onReplay: () -> Unit,
    onAnotherSuggestion: () -> Unit,
) {
    val surface = when (mode) {
        is ClientMode.Feed -> mode.surface
        is ClientMode.Single -> mode.surface
        null -> PlatformSurface.OTHER
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            when (surface) {
                                PlatformSurface.INSTAGRAM -> "Instagram"
                                PlatformSurface.YOUTUBE -> "YouTube"
                                PlatformSurface.OTHER -> "ScrollGuard"
                            },
                        )
                        if (mode is ClientMode.Single) {
                            SuggestionChip(onClick = {}, label = { Text(stringResource(R.string.client_single_mode)) })
                        }
                    }
                },
                actions = {
                    TextButton(onClick = onFeed) { Text(stringResource(R.string.client_feed)) }
                    TextButton(onClick = onClose) { Text(stringResource(R.string.client_close)) }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .fillMaxSize(),
        ) {
            AndroidView(
                factory = {
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    webView
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (endedSuggestion != null) {
                EndedOverlay(
                    suggestion = endedSuggestion,
                    onReplay = onReplay,
                    onFeed = onFeed,
                    onAnother = onAnotherSuggestion,
                    onClose = onClose,
                )
            }
        }
    }
}

@Composable
private fun EndedOverlay(
    suggestion: ProductiveActivity,
    onReplay: () -> Unit,
    onFeed: () -> Unit,
    onAnother: () -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(modifier = Modifier.widthIn(max = 480.dp)) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.client_ended_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(com.reels.scrollguard.guard.R.string.prompt_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                )
                SuggestionCard(activity = suggestion)
                OutlinedButton(onClick = onAnother, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(com.reels.scrollguard.guard.R.string.prompt_another))
                }
                Button(onClick = onFeed, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.client_go_feed))
                }
                OutlinedButton(onClick = onReplay, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.client_replay))
                }
                TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.client_close))
                }
            }
        }
    }
}
