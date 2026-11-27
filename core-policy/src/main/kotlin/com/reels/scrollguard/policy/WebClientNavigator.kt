package com.reels.scrollguard.policy

import java.util.Locale

/** The content script the web client should inject for the current page. */
enum class ContentScript { INSTAGRAM_FEED, YOUTUBE_FEED, SINGLE_REEL, SINGLE_SHORT }

fun scriptSource(script: ContentScript): String = when (script) {
    ContentScript.INSTAGRAM_FEED -> ContentRuleScripts.instagramFeedScript()
    ContentScript.YOUTUBE_FEED -> ContentRuleScripts.youtubeFeedScript()
    ContentScript.SINGLE_REEL -> ContentRuleScripts.singleReelPlayerScript()
    ContentScript.SINGLE_SHORT -> ContentRuleScripts.singleShortPlayerScript()
}

/** A message the UI should show alongside a navigation decision. */
enum class Notice { SURFACE_BLOCKED, ONE_ITEM_AT_A_TIME }

sealed interface ClientMode {
    data class Feed(val surface: PlatformSurface) : ClientMode
    data class Single(val surface: PlatformSurface, val itemId: String, val url: String) : ClientMode
}

sealed interface NavigationAction {
    /**
     * Navigate the WebView to [url] (cancelling whatever it was about to load). With [replace] the
     * current history entry is swapped out, so Back never returns to the page we just blocked.
     */
    data class Load(
        val url: String,
        val script: ContentScript?,
        val notice: Notice? = null,
        val replace: Boolean = false,
    ) : NavigationAction

    /** Let the WebView continue; inject [script] (if any) once the page is ready. */
    data class Allow(val script: ContentScript?) : NavigationAction

    /** Stay on the current page. */
    data class Cancel(val notice: Notice?) : NavigationAction

    /** Hand the link to another app (only ever http/https). */
    data class OpenExternal(val url: String) : NavigationAction

    /** Nothing to do. */
    data object Ignore : NavigationAction
}

/**
 * State machine behind the clean web client. Feed mode keeps Instagram on Following
 * and YouTube on Subscriptions with Reels/Explore/Shorts hidden; Single mode plays one
 * Reel or Short and refuses to move on to another one.
 */
class WebClientNavigator(private val clock: () -> Long = System::currentTimeMillis) {

    var mode: ClientMode? = null
        private set

    private val redirectHistory = mutableMapOf<String, ArrayDeque<Long>>()

    fun start(rawUrl: String): NavigationAction {
        val resolved = resolve(rawUrl) ?: return NavigationAction.Cancel(null)
        return when (val d = resolved.decision) {
            is UrlRouteDecision.AllowSingleReel -> {
                mode = ClientMode.Single(PlatformSurface.INSTAGRAM, d.shortcode, d.url)
                NavigationAction.Load(d.url, ContentScript.SINGLE_REEL)
            }
            is UrlRouteDecision.AllowSingleShort -> {
                mode = ClientMode.Single(PlatformSurface.YOUTUBE, d.videoId, d.url)
                NavigationAction.Load(d.url, ContentScript.SINGLE_SHORT)
            }
            is UrlRouteDecision.AllowFeed -> loadFeed(d.url, d.surface, null)
            is UrlRouteDecision.AllowAuthOrAsset -> loadFeed(d.url, d.surface, null)
            is UrlRouteDecision.RedirectFeed -> loadFeed(d.targetUrl, d.surface, null)
            is UrlRouteDecision.BlockSurface -> loadFeed(d.fallbackUrl, d.surface, Notice.SURFACE_BLOCKED)
            is UrlRouteDecision.ExternalUrl -> external(resolved.url)
            is UrlRouteDecision.UnwrapRedirect -> NavigationAction.Cancel(null)
        }
    }

    fun onMainFrameNavigation(rawUrl: String): NavigationAction {
        val resolved = resolve(rawUrl) ?: return NavigationAction.Cancel(null)
        val action = when (val d = resolved.decision) {
            is UrlRouteDecision.AllowSingleReel ->
                mainFrameSingle(PlatformSurface.INSTAGRAM, d.shortcode, d.url)
            is UrlRouteDecision.AllowSingleShort ->
                mainFrameSingle(PlatformSurface.YOUTUBE, d.videoId, d.url)
            is UrlRouteDecision.AllowFeed -> {
                mode = ClientMode.Feed(d.surface)
                NavigationAction.Allow(currentScript())
            }
            is UrlRouteDecision.AllowAuthOrAsset -> NavigationAction.Allow(authPageScript())
            is UrlRouteDecision.RedirectFeed -> guardedFeedLoad(
                target = d.targetUrl,
                surface = d.surface,
                notice = null,
                onLoop = { NavigationAction.Allow(currentScript()) },
            )
            is UrlRouteDecision.BlockSurface -> guardedFeedLoad(
                target = d.fallbackUrl,
                surface = d.surface,
                notice = Notice.SURFACE_BLOCKED,
                onLoop = { NavigationAction.Cancel(Notice.SURFACE_BLOCKED) },
            )
            is UrlRouteDecision.ExternalUrl -> external(resolved.url)
            is UrlRouteDecision.UnwrapRedirect -> NavigationAction.Cancel(null)
        }
        // The WebView is about to load the wrapper URL; load the unwrapped target instead.
        if (resolved.unwrapped && action is NavigationAction.Allow) {
            return NavigationAction.Load(resolved.url, action.script)
        }
        return action
    }

    fun onSpaRouteChanged(rawUrl: String): NavigationAction =
        when (val d = UrlPolicyRouter.classify(rawUrl)) {
            is UrlRouteDecision.BlockSurface -> guardedFeedLoad(
                target = d.fallbackUrl,
                surface = d.surface,
                notice = Notice.SURFACE_BLOCKED,
                onLoop = { NavigationAction.Ignore },
                replace = true,
            )
            is UrlRouteDecision.AllowSingleReel -> spaSingle(PlatformSurface.INSTAGRAM, d.shortcode, d.url)
            is UrlRouteDecision.AllowSingleShort -> spaSingle(PlatformSurface.YOUTUBE, d.videoId, d.url)
            // Leaving a single item in-page keeps the single-player script (no scrolling) alive,
            // so reload the page as a feed page; otherwise just track the route.
            is UrlRouteDecision.AllowFeed -> spaFeed(d.url, d.surface)
            // Sites rewrite their own URLs (e.g. dropping ?variant=following); redirecting here loops.
            is UrlRouteDecision.RedirectFeed -> spaFeed(d.targetUrl, d.surface)
            // The single-player script locks scrolling; a login/consent page must not keep it.
            is UrlRouteDecision.AllowAuthOrAsset -> if (mode is ClientMode.Single) {
                guarded(d.url, onLoop = { NavigationAction.Ignore }) {
                    NavigationAction.Load(d.url, null, replace = true)
                }
            } else {
                NavigationAction.Allow(currentScript())
            }
            is UrlRouteDecision.UnwrapRedirect,
            is UrlRouteDecision.ExternalUrl -> NavigationAction.Ignore
        }

    /**
     * A page finished committing. Back/forward history navigations never reach
     * [onMainFrameNavigation], so this keeps the mode in sync with what is actually shown.
     */
    fun onPageLoaded(rawUrl: String): NavigationAction =
        when (val d = UrlPolicyRouter.classify(rawUrl)) {
            is UrlRouteDecision.BlockSurface -> guardedFeedLoad(
                target = d.fallbackUrl,
                surface = d.surface,
                notice = Notice.SURFACE_BLOCKED,
                onLoop = { NavigationAction.Ignore },
                replace = true,
            )
            is UrlRouteDecision.AllowSingleReel -> syncSingle(PlatformSurface.INSTAGRAM, d.shortcode, d.url)
            is UrlRouteDecision.AllowSingleShort -> syncSingle(PlatformSurface.YOUTUBE, d.videoId, d.url)
            is UrlRouteDecision.AllowFeed -> {
                mode = ClientMode.Feed(d.surface)
                NavigationAction.Allow(currentScript())
            }
            is UrlRouteDecision.RedirectFeed -> {
                mode = ClientMode.Feed(d.surface)
                NavigationAction.Allow(currentScript())
            }
            is UrlRouteDecision.AllowAuthOrAsset -> NavigationAction.Allow(authPageScript())
            is UrlRouteDecision.UnwrapRedirect,
            is UrlRouteDecision.ExternalUrl -> NavigationAction.Ignore
        }

    fun goToFeed(): NavigationAction {
        val surface = when (val m = mode) {
            is ClientMode.Feed -> m.surface
            is ClientMode.Single -> m.surface
            null -> PlatformSurface.INSTAGRAM
        }.takeIf { it != PlatformSurface.OTHER } ?: PlatformSurface.INSTAGRAM
        val url = if (surface == PlatformSurface.YOUTUBE) {
            UrlPolicyRouter.YOUTUBE_SUBSCRIPTIONS_URL
        } else {
            UrlPolicyRouter.INSTAGRAM_FOLLOWING_URL
        }
        return loadFeed(url, surface, null)
    }

    fun replay(): NavigationAction? {
        val single = mode as? ClientMode.Single ?: return null
        return NavigationAction.Load(single.url, singleScript(single.surface))
    }

    fun currentScript(): ContentScript? = when (val m = mode) {
        is ClientMode.Feed -> feedScript(m.surface)
        is ClientMode.Single -> singleScript(m.surface)
        null -> null
    }

    private fun mainFrameSingle(surface: PlatformSurface, itemId: String, url: String): NavigationAction {
        val current = mode
        if (current is ClientMode.Single) {
            return if (current.itemId == itemId) {
                NavigationAction.Allow(currentScript())
            } else {
                NavigationAction.Cancel(Notice.ONE_ITEM_AT_A_TIME)
            }
        }
        mode = ClientMode.Single(surface, itemId, url)
        return NavigationAction.Allow(currentScript())
    }

    private fun spaSingle(surface: PlatformSurface, itemId: String, url: String): NavigationAction {
        val current = mode
        if (current is ClientMode.Single) {
            if (current.itemId == itemId) return NavigationAction.Allow(currentScript())
            return guarded(current.url, onLoop = { NavigationAction.Ignore }) {
                NavigationAction.Load(
                    url = current.url,
                    script = singleScript(current.surface),
                    notice = Notice.ONE_ITEM_AT_A_TIME,
                    replace = true,
                )
            }
        }
        mode = ClientMode.Single(surface, itemId, url)
        return NavigationAction.Allow(currentScript())
    }

    private fun spaFeed(url: String, surface: PlatformSurface): NavigationAction {
        val leavingSingle = mode is ClientMode.Single
        mode = ClientMode.Feed(surface)
        if (!leavingSingle) return NavigationAction.Allow(currentScript())
        return guarded(url, onLoop = { NavigationAction.Allow(currentScript()) }) {
            NavigationAction.Load(url, currentScript(), replace = true)
        }
    }

    private fun syncSingle(surface: PlatformSurface, itemId: String, url: String): NavigationAction {
        val current = mode
        if (current !is ClientMode.Single || current.itemId != itemId) {
            mode = ClientMode.Single(surface, itemId, url)
        }
        return NavigationAction.Allow(currentScript())
    }

    private fun loadFeed(
        url: String,
        surface: PlatformSurface,
        notice: Notice?,
        replace: Boolean = false,
    ): NavigationAction {
        mode = ClientMode.Feed(surface)
        return NavigationAction.Load(url, currentScript(), notice, replace)
    }

    private fun guardedFeedLoad(
        target: String,
        surface: PlatformSurface,
        notice: Notice?,
        onLoop: () -> NavigationAction,
        replace: Boolean = false,
    ): NavigationAction = guarded(target, onLoop) { loadFeed(target, surface, notice, replace) }

    /** Login/consent/challenge pages: no single-player lock, but feed hiding is harmless. */
    private fun authPageScript(): ContentScript? =
        if (mode is ClientMode.Single) null else currentScript()

    /** Runs [load] unless we already redirected to [target] [LOOP_LIMIT] times within [LOOP_WINDOW_MS]. */
    private fun guarded(target: String, onLoop: () -> NavigationAction, load: () -> NavigationAction): NavigationAction {
        val now = clock()
        val history = redirectHistory.getOrPut(target) { ArrayDeque() }
        while (history.isNotEmpty() && now - history.first() >= LOOP_WINDOW_MS) history.removeFirst()
        if (history.size >= LOOP_LIMIT) return onLoop()
        history.addLast(now)
        return load()
    }

    private fun external(url: String): NavigationAction {
        val lower = url.lowercase(Locale.ROOT)
        return if (lower.startsWith("http://") || lower.startsWith("https://")) {
            NavigationAction.OpenExternal(url)
        } else {
            NavigationAction.Cancel(null)
        }
    }

    private data class Resolved(val url: String, val decision: UrlRouteDecision, val unwrapped: Boolean)

    private fun resolve(rawUrl: String): Resolved? {
        var url = rawUrl.trim()
        var decision = UrlPolicyRouter.classify(url)
        var unwrapped = false
        repeat(MAX_UNWRAPS) {
            val unwrap = decision as? UrlRouteDecision.UnwrapRedirect ?: return Resolved(url, decision, unwrapped)
            url = unwrap.targetUrl
            decision = UrlPolicyRouter.classify(url)
            unwrapped = true
        }
        return if (decision is UrlRouteDecision.UnwrapRedirect) null else Resolved(url, decision, unwrapped)
    }

    private fun feedScript(surface: PlatformSurface): ContentScript? = when (surface) {
        PlatformSurface.INSTAGRAM -> ContentScript.INSTAGRAM_FEED
        PlatformSurface.YOUTUBE -> ContentScript.YOUTUBE_FEED
        PlatformSurface.OTHER -> null
    }

    private fun singleScript(surface: PlatformSurface): ContentScript? = when (surface) {
        PlatformSurface.INSTAGRAM -> ContentScript.SINGLE_REEL
        PlatformSurface.YOUTUBE -> ContentScript.SINGLE_SHORT
        PlatformSurface.OTHER -> null
    }

    private companion object {
        const val MAX_UNWRAPS = 4
        const val LOOP_LIMIT = 3
        const val LOOP_WINDOW_MS = 3_000L
    }
}
