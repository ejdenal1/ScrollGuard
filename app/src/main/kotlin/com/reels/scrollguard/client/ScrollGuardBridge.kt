package com.reels.scrollguard.client

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface

/**
 * JavaScript interface the content scripts call as `window.ScrollGuardBridge`.
 * WebView invokes these on a background thread; every callback is re-posted to the main thread.
 */
class ScrollGuardBridge(
    private val onRoute: (String) -> Unit,
    private val onEnded: () -> Unit,
    private val onSwipe: (String) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onSpaRouteChanged(url: String) {
        main.post { onRoute(url) }
    }

    @JavascriptInterface
    fun onSingleReelEnded() {
        main.post { onEnded() }
    }

    @JavascriptInterface
    fun onSingleShortEnded() {
        main.post { onEnded() }
    }

    @JavascriptInterface
    fun onSwipeAttempted(surface: String) {
        main.post { onSwipe(surface) }
    }
}
