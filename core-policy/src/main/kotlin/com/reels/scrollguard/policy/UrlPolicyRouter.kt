package com.reels.scrollguard.policy

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import com.reels.scrollguard.policy.UrlRouteDecision.*

enum class PlatformSurface {
    INSTAGRAM,
    YOUTUBE,
    OTHER,
}

sealed interface UrlRouteDecision {
    data class AllowFeed(val url: String, val surface: PlatformSurface) : UrlRouteDecision
    data class RedirectFeed(val targetUrl: String, val surface: PlatformSurface, val reason: String) : UrlRouteDecision
    data class AllowSingleReel(val url: String, val shortcode: String) : UrlRouteDecision
    data class AllowSingleShort(val url: String, val videoId: String) : UrlRouteDecision
    data class AllowAuthOrAsset(val url: String, val surface: PlatformSurface) : UrlRouteDecision
    data class UnwrapRedirect(val targetUrl: String) : UrlRouteDecision
    data class BlockSurface(val surface: PlatformSurface, val fallbackUrl: String, val reason: String) : UrlRouteDecision
    data class ExternalUrl(val url: String) : UrlRouteDecision
}

object UrlPolicyRouter {
    const val INSTAGRAM_FOLLOWING_URL = "https://www.instagram.com/?variant=following"
    const val YOUTUBE_SUBSCRIPTIONS_URL = "https://m.youtube.com/feed/subscriptions"

    private const val MAX_UNWRAP_DEPTH = 3

    private val IG_MAIN_HOSTS = setOf(
        "instagram.com",
        "www.instagram.com",
        "m.instagram.com",
    )

    private val IG_AUTH_AND_API_HOSTS = setOf(
        "accounts.instagram.com",
        "i.instagram.com",
        "graph.instagram.com",
    )

    private val FACEBOOK_OAUTH_HOSTS = setOf(
        "facebook.com",
        "www.facebook.com",
        "m.facebook.com",
    )

    private val YT_MAIN_HOSTS = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
    )

    private val YT_AUTH_AND_STATIC_HOSTS = setOf(
        "accounts.google.com",
        "accounts.youtube.com",
        "consent.youtube.com",
        "consent.google.com",
        "myaccount.google.com",
        "yt3.ggpht.com",
        "www.gstatic.com",
        "fonts.googleapis.com",
        "fonts.gstatic.com",
        "gstatic.com",
        "googlevideo.com",
        "ytimg.com",
        "ggpht.com",
    )

    private val IG_AUTH_OR_STATIC_PREFIXES = listOf(
        "/accounts",
        "/challenge",
        "/oauth",
        "/api",
        "/ajax",
        "/graphql",
        "/static",
        "/images",
        "/data",
        "/consent",
        "/privacy",
        "/legal",
        "/fxcal",
        "/two_factor",
        "/login",
    )

    private val YT_AUTH_OR_STATIC_PREFIXES = listOf(
        "/signin",
        "/logout",
        "/accountchooser",
        "/youtubei",
        "/api",
        "/s",
        "/img",
        "/iframe_api",
        "/sw.js",
        "/manifest.webmanifest",
    )

    private val IG_RESERVED_REEL_SEGMENTS = setOf(
        "videos",
        "audio",
        "effects",
        "trending",
    )

    private val SINGLE_REEL_REGEX = Regex("(?i)^/(?:reel|reels)/(?-i:([A-Za-z0-9_-]+))/?$")
    private val USER_SINGLE_REEL_REGEX = Regex("(?i)^/[A-Za-z0-9._-]+/reel/(?-i:([A-Za-z0-9_-]+))/?$")
    private val PROFILE_REEL_INDEX_REGEX = Regex("^/[^/]+/reel/?$")
    private val PROFILE_REELS_TAB_REGEX = Regex("^/[^/]+/reels(?:/.*)?$")
    private val IG_POST_REGEX = Regex("(?i)^/(?:[A-Za-z0-9._-]+/)?p/(?-i:([A-Za-z0-9_-]+))/?$")
    private val FB_VERSIONED_OAUTH_REGEX = Regex("^/v\\d+(?:\\.\\d+)?/dialog/oauth(?:/.*)?$")

    private val SINGLE_SHORT_REGEX = Regex("(?i)^/shorts/(?-i:([A-Za-z0-9_-]+))/?$")
    private val CHANNEL_SHORTS_TAB_REGEX = Regex("^/(?:[^/]+|(?:channel|c|user)/[^/]+)/shorts(?:/.*)?$", RegexOption.IGNORE_CASE)
    private val VALID_ID_REGEX = Regex("^[A-Za-z0-9_-]+$")

    private val URL_EXTRACT_REGEX = Regex("https?://[^\\s<>\"'`]+", RegexOption.IGNORE_CASE)

    fun classify(rawUrl: String): UrlRouteDecision = classifyInternal(rawUrl, depth = 0)

    fun extractShareUrl(sharedText: String?): String? {
        if (sharedText.isNullOrBlank()) return null
        val candidates = URL_EXTRACT_REGEX.findAll(sharedText)
            .mapNotNull { cleanExtractedUrl(it.value) }
            .toList()
        if (candidates.isEmpty()) return null

        val preferred = candidates.firstOrNull { url ->
            when (val decision = classify(url)) {
                is AllowSingleReel,
                is AllowSingleShort,
                is UnwrapRedirect -> true
                is AllowFeed -> decision.surface == PlatformSurface.INSTAGRAM || decision.surface == PlatformSurface.YOUTUBE
                else -> false
            }
        }
        return preferred ?: candidates.first()
    }

    private fun classifyInternal(rawUrl: String, depth: Int): UrlRouteDecision {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ExternalUrl("")
        if (depth > MAX_UNWRAP_DEPTH) return ExternalUrl(trimmed)

        val lowerTrimmed = trimmed.lowercase(Locale.ROOT)
        if (lowerTrimmed.startsWith("intent://")) {
            return parseIntentUri(trimmed, depth)
        }
        if (lowerTrimmed.startsWith("instagram://")) {
            return parseInstagramScheme(trimmed.substring("instagram://".length), depth)
        }
        if (lowerTrimmed.startsWith("vnd.youtube://")) {
            return parseYouTubeScheme(trimmed.substring("vnd.youtube://".length), depth)
        }
        if (lowerTrimmed.startsWith("vnd.youtube:")) {
            return parseYouTubeScheme(trimmed.substring("vnd.youtube:".length), depth)
        }
        if (lowerTrimmed.startsWith("youtube://")) {
            return parseYouTubeScheme(trimmed.substring("youtube://".length), depth)
        }

        val uri = runCatching { URI(trimmed) }.getOrNull()
        if (uri == null || uri.scheme.isNullOrBlank() || uri.host.isNullOrBlank()) {
            return ExternalUrl(trimmed)
        }

        val scheme = uri.scheme.lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") {
            return ExternalUrl(trimmed)
        }

        val host = uri.host.lowercase(Locale.ROOT).trimEnd('.')
        val normalizedPath = normalizePath(uri.rawPath)
        val lowerPath = normalizedPath.lowercase(Locale.ROOT)
        val allQueryParams = parseQueryParamsAll(uri.rawQuery)
        val queryParams = allQueryParams.mapValues { it.value.first() }

        val isIgOrYt = isInstagramRelatedHost(host) || isYouTubeRelatedHost(host)
        val effectivePort = if (isIgOrYt && scheme == "http" && uri.port == 80) -1 else uri.port
        val canonicalPath = (uri.rawPath ?: "/").ifEmpty { "/" }.replace(Regex("/+"), "/")
        val canonicalUrl = buildCanonicalUrl(
            scheme = if (isIgOrYt) "https" else scheme,
            host = host,
            port = effectivePort,
            rawPath = canonicalPath,
            rawQuery = uri.rawQuery,
            rawFragment = uri.rawFragment,
        )

        if (isInstagramRelatedHost(host)) {
            return routeInstagramHost(trimmed, canonicalUrl, host, normalizedPath, lowerPath, queryParams, allQueryParams, depth)
        }

        if (isYouTubeRelatedHost(host)) {
            return routeYouTubeHost(canonicalUrl, host, normalizedPath, lowerPath, queryParams, depth)
        }

        return ExternalUrl(trimmed)
    }

    private fun routeInstagramHost(
        rawUrl: String,
        canonicalUrl: String,
        host: String,
        normalizedPath: String,
        lowerPath: String,
        queryParams: Map<String, String>,
        allQueryParams: Map<String, List<String>>,
        depth: Int,
    ): UrlRouteDecision {
        if (host == "l.instagram.com") {
            val target = queryParams["u"]?.trim()
            if (target.isNullOrBlank()) {
                return RedirectFeed(
                    targetUrl = INSTAGRAM_FOLLOWING_URL,
                    surface = PlatformSurface.INSTAGRAM,
                    reason = "Missing l.instagram.com target",
                )
            }
            val targetUri = if (isHttpOrHttps(target)) runCatching { URI(target) }.getOrNull() else null
            if (targetUri == null || targetUri.host.isNullOrBlank()) {
                return BlockSurface(
                    surface = PlatformSurface.INSTAGRAM,
                    fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                    reason = "Unsafe or malformed l.instagram.com target",
                )
            }
            if (depth >= MAX_UNWRAP_DEPTH) {
                return BlockSurface(
                    surface = PlatformSurface.INSTAGRAM,
                    fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                    reason = "Exceeded maximum l.instagram.com unwrap depth",
                )
            }
            val inner = classifyInternal(target, depth + 1)
            return if (inner is BlockSurface) inner else UnwrapRedirect(target)
        }

        if (isInstagramAuthOrAssetHost(host)) {
            return AllowAuthOrAsset(canonicalUrl, PlatformSurface.INSTAGRAM)
        }

        if (host in FACEBOOK_OAUTH_HOSTS) {
            return if (
                lowerPath.startsWith("/login") ||
                lowerPath.startsWith("/dialog/oauth") ||
                lowerPath.startsWith("/oauth") ||
                lowerPath.startsWith("/checkpoint") ||
                FB_VERSIONED_OAUTH_REGEX.matches(lowerPath)
            ) {
                AllowAuthOrAsset(canonicalUrl, PlatformSurface.INSTAGRAM)
            } else {
                ExternalUrl(rawUrl)
            }
        }

        if (matchesPathPrefix(lowerPath, IG_AUTH_OR_STATIC_PREFIXES)) {
            return AllowAuthOrAsset(canonicalUrl, PlatformSurface.INSTAGRAM)
        }

        if (lowerPath == "/reels" || lowerPath == "/reels/" || lowerPath == "/reel" || lowerPath == "/reel/") {
            return BlockSurface(
                surface = PlatformSurface.INSTAGRAM,
                fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                reason = "Instagram Reels feed is blocked",
            )
        }
        if (IG_RESERVED_REEL_SEGMENTS.any { seg ->
                lowerPath == "/reels/$seg" || lowerPath.startsWith("/reels/$seg/") ||
                    lowerPath == "/reel/$seg" || lowerPath.startsWith("/reel/$seg/")
            }
        ) {
            return BlockSurface(
                surface = PlatformSurface.INSTAGRAM,
                fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                reason = "Instagram Reels feed is blocked",
            )
        }
        if (lowerPath == "/explore" || lowerPath.startsWith("/explore/")) {
            return BlockSurface(
                surface = PlatformSurface.INSTAGRAM,
                fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                reason = "Instagram Explore feed is blocked",
            )
        }
        if (!lowerPath.startsWith("/stories/") && !lowerPath.startsWith("/p/") &&
            (PROFILE_REEL_INDEX_REGEX.matches(lowerPath) || PROFILE_REELS_TAB_REGEX.matches(lowerPath))
        ) {
            return BlockSurface(
                surface = PlatformSurface.INSTAGRAM,
                fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                reason = "Instagram profile Reels tab is blocked",
            )
        }

        val singleReelMatch = SINGLE_REEL_REGEX.matchEntire(normalizedPath) ?: USER_SINGLE_REEL_REGEX.matchEntire(normalizedPath)
        if (singleReelMatch != null) {
            val shortcode = singleReelMatch.groupValues[1]
            if (shortcode.lowercase(Locale.ROOT) in IG_RESERVED_REEL_SEGMENTS) {
                return BlockSurface(
                    surface = PlatformSurface.INSTAGRAM,
                    fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                    reason = "Instagram Reels feed is blocked",
                )
            }
            return AllowSingleReel(canonicalUrl, shortcode)
        }

        if (lowerPath.startsWith("/reel/") || lowerPath.startsWith("/reels/")) {
            return BlockSurface(
                surface = PlatformSurface.INSTAGRAM,
                fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                reason = "Instagram Reels feed is blocked",
            )
        }

        if (lowerPath == "/") {
            val variantValues = allQueryParams["variant"].orEmpty()
            val isFollowing = variantValues.isNotEmpty() &&
                variantValues.all { it.equals("following", ignoreCase = true) }
            return if (isFollowing) {
                AllowFeed(canonicalUrl, PlatformSurface.INSTAGRAM)
            } else {
                RedirectFeed(
                    targetUrl = INSTAGRAM_FOLLOWING_URL,
                    surface = PlatformSurface.INSTAGRAM,
                    reason = "Enforce Following-only Instagram feed",
                )
            }
        }

        if (lowerPath == "/p" || lowerPath == "/p/") {
            return RedirectFeed(
                targetUrl = INSTAGRAM_FOLLOWING_URL,
                surface = PlatformSurface.INSTAGRAM,
                reason = "Incomplete post URL",
            )
        }

        if (lowerPath == "/stories" || lowerPath.startsWith("/stories/") || IG_POST_REGEX.matches(normalizedPath)) {
            return AllowFeed(canonicalUrl, PlatformSurface.INSTAGRAM)
        }

        return AllowFeed(canonicalUrl, PlatformSurface.INSTAGRAM)
    }

    private fun routeYouTubeHost(
        canonicalUrl: String,
        host: String,
        normalizedPath: String,
        lowerPath: String,
        queryParams: Map<String, String>,
        depth: Int,
    ): UrlRouteDecision {
        if (isYouTubeAuthOrStaticHost(host)) {
            return AllowAuthOrAsset(canonicalUrl, PlatformSurface.YOUTUBE)
        }

        if (host == "youtu.be") {
            val trimmedPath = normalizedPath.trim('/')
            if (trimmedPath.isEmpty()) {
                val queryVideoId = queryParams["v"]
                return if (!queryVideoId.isNullOrBlank() && VALID_ID_REGEX.matches(queryVideoId)) {
                    AllowSingleShort(canonicalUrl, queryVideoId)
                } else {
                    RedirectFeed(
                        targetUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                        surface = PlatformSurface.YOUTUBE,
                        reason = "Empty youtu.be link redirected to Subscriptions",
                    )
                }
            }
            if (lowerPath == "/shorts" || lowerPath == "/shorts/") {
                return BlockSurface(
                    surface = PlatformSurface.YOUTUBE,
                    fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                    reason = "YouTube Shorts feed is blocked",
                )
            }
            val shortsMatch = SINGLE_SHORT_REGEX.matchEntire(normalizedPath)
            if (shortsMatch != null) {
                return AllowSingleShort(canonicalUrl, shortsMatch.groupValues[1])
            }
            val firstSegment = trimmedPath.substringBefore('/')
            return if (VALID_ID_REGEX.matches(firstSegment) && !firstSegment.equals("shorts", ignoreCase = true)) {
                AllowSingleShort(canonicalUrl, firstSegment)
            } else {
                BlockSurface(
                    surface = PlatformSurface.YOUTUBE,
                    fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                    reason = "Invalid youtu.be link",
                )
            }
        }

        if (lowerPath == "/redirect") {
            val target = queryParams["q"]?.trim()
            if (target.isNullOrBlank()) {
                return RedirectFeed(
                    targetUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                    surface = PlatformSurface.YOUTUBE,
                    reason = "Missing YouTube /redirect target",
                )
            }
            val targetUri = if (isHttpOrHttps(target)) runCatching { URI(target) }.getOrNull() else null
            if (targetUri == null || targetUri.host.isNullOrBlank()) {
                return BlockSurface(
                    surface = PlatformSurface.YOUTUBE,
                    fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                    reason = "Unsafe or malformed YouTube /redirect target",
                )
            }
            if (depth >= MAX_UNWRAP_DEPTH) {
                return BlockSurface(
                    surface = PlatformSurface.YOUTUBE,
                    fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                    reason = "Exceeded maximum YouTube /redirect unwrap depth",
                )
            }
            val inner = classifyInternal(target, depth + 1)
            return if (inner is BlockSurface) inner else UnwrapRedirect(target)
        }

        if (matchesPathPrefix(lowerPath, YT_AUTH_OR_STATIC_PREFIXES)) {
            return AllowAuthOrAsset(canonicalUrl, PlatformSurface.YOUTUBE)
        }

        if (lowerPath == "/shorts" || lowerPath == "/shorts/") {
            return BlockSurface(
                surface = PlatformSurface.YOUTUBE,
                fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                reason = "YouTube Shorts feed is blocked",
            )
        }
        if (lowerPath == "/feed/shorts" || lowerPath.startsWith("/feed/shorts/")) {
            return BlockSurface(
                surface = PlatformSurface.YOUTUBE,
                fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                reason = "YouTube Shorts feed is blocked",
            )
        }
        if (CHANNEL_SHORTS_TAB_REGEX.matches(lowerPath)) {
            return BlockSurface(
                surface = PlatformSurface.YOUTUBE,
                fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                reason = "Channel Shorts tab is blocked",
            )
        }

        val singleShortMatch = SINGLE_SHORT_REGEX.matchEntire(normalizedPath)
        if (singleShortMatch != null) {
            return AllowSingleShort(canonicalUrl, singleShortMatch.groupValues[1])
        }

        if (lowerPath.startsWith("/shorts/")) {
            return BlockSurface(
                surface = PlatformSurface.YOUTUBE,
                fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                reason = "YouTube Shorts feed is blocked",
            )
        }

        return AllowFeed(canonicalUrl, PlatformSurface.YOUTUBE)
    }

    private fun parseIntentUri(rawIntent: String, depth: Int): UrlRouteDecision {
        val afterPrefix = rawIntent.substring("intent://".length)
        val intentMarkerIndex = afterPrefix.indexOf("#Intent;", ignoreCase = true)
        val dataPart = if (intentMarkerIndex >= 0) {
            afterPrefix.substring(0, intentMarkerIndex)
        } else {
            afterPrefix
        }
        val fragmentPart = if (intentMarkerIndex >= 0) {
            afterPrefix.substring(intentMarkerIndex + "#Intent;".length)
        } else {
            ""
        }

        var intentScheme: String? = null
        var intentPackage: String? = null
        var browserFallbackUrl: String? = null

        fragmentPart.split(';').forEach { token ->
            val trimmedToken = token.trim()
            val eqIndex = trimmedToken.indexOf('=')
            if (eqIndex > 0) {
                val key = trimmedToken.substring(0, eqIndex)
                val value = trimmedToken.substring(eqIndex + 1)
                when (key) {
                    "scheme" -> intentScheme = value.lowercase(Locale.ROOT)
                    "package" -> intentPackage = value.lowercase(Locale.ROOT)
                    "S.browser_fallback_url" -> browserFallbackUrl = decodeUrlComponent(value)
                }
            }
        }

        val cleanData = dataPart.trimStart('/')
        val rawAuthority = cleanData.substringBefore('/').substringBefore('?').substringBefore('#')
        val parsedAuthorityHost = if (rawAuthority.isNotEmpty()) {
            runCatching { URI("https://$rawAuthority").host }.getOrNull()
        } else {
            null
        }
        val dataHost = (parsedAuthorityHost ?: rawAuthority.substringAfterLast('@').substringBefore(':'))
            .lowercase(Locale.ROOT)
            .trimEnd('.')

        val isIgDataHost = dataHost in IG_MAIN_HOSTS || dataHost == "l.instagram.com"
        val isYtDataHost = dataHost in YT_MAIN_HOSTS || dataHost == "youtu.be"
        val isHttpLikeIntentScheme = intentScheme == null || intentScheme == "http" || intentScheme == "https"

        val isInstagramIntent =
            intentScheme == "instagram" ||
                intentPackage == "com.instagram.android" ||
                isIgDataHost

        val isYouTubeIntent =
            intentScheme == "vnd.youtube" ||
                intentScheme == "youtube" ||
                intentPackage == "com.google.android.youtube" ||
                isYtDataHost

        var isSingleItemData = false
        val dataDecision: UrlRouteDecision? = when {
            isInstagramIntent -> {
                if (isIgDataHost) {
                    val httpsTarget = "https://$cleanData"
                    if (depth >= MAX_UNWRAP_DEPTH) {
                        BlockSurface(
                            surface = PlatformSurface.INSTAGRAM,
                            fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                            reason = "Exceeded maximum intent unwrap depth",
                        )
                    } else {
                        when (val inner = classifyInternal(httpsTarget, depth + 1)) {
                            is BlockSurface, is RedirectFeed, is UnwrapRedirect -> inner
                            is AllowSingleReel -> {
                                isSingleItemData = true
                                UnwrapRedirect(inner.url)
                            }
                            is AllowSingleShort -> {
                                isSingleItemData = true
                                UnwrapRedirect(inner.url)
                            }
                            else -> UnwrapRedirect(httpsTarget)
                        }
                    }
                } else {
                    parseInstagramScheme(cleanData, depth)
                }
            }
            isYouTubeIntent -> {
                if (isYtDataHost) {
                    val httpsTarget = "https://$cleanData"
                    if (depth >= MAX_UNWRAP_DEPTH) {
                        BlockSurface(
                            surface = PlatformSurface.YOUTUBE,
                            fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                            reason = "Exceeded maximum intent unwrap depth",
                        )
                    } else {
                        when (val inner = classifyInternal(httpsTarget, depth + 1)) {
                            is BlockSurface, is RedirectFeed, is UnwrapRedirect -> inner
                            is AllowSingleShort -> {
                                isSingleItemData = true
                                UnwrapRedirect(inner.url)
                            }
                            is AllowSingleReel -> {
                                isSingleItemData = true
                                UnwrapRedirect(inner.url)
                            }
                            else -> UnwrapRedirect(httpsTarget)
                        }
                    }
                } else {
                    parseYouTubeScheme(cleanData, depth)
                }
            }
            else -> null
        }

        if (dataDecision is BlockSurface) {
            return dataDecision
        }

        val fallback = browserFallbackUrl?.trim()
        if (!fallback.isNullOrBlank() && isHttpOrHttps(fallback)) {
            val uri = runCatching { URI(fallback) }.getOrNull()
            if (uri != null && !uri.host.isNullOrBlank()) {
                if (depth >= MAX_UNWRAP_DEPTH) {
                    return BlockSurface(
                        surface = if (isYouTubeIntent) PlatformSurface.YOUTUBE else PlatformSurface.INSTAGRAM,
                        fallbackUrl = if (isYouTubeIntent) YOUTUBE_SUBSCRIPTIONS_URL else INSTAGRAM_FOLLOWING_URL,
                        reason = "Exceeded maximum intent fallback unwrap depth",
                    )
                }
                val inner = classifyInternal(fallback, depth + 1)
                if (inner is BlockSurface) {
                    return inner
                }
                if (isSingleItemData && isHttpLikeIntentScheme && (isIgDataHost || isYtDataHost) && dataDecision != null) {
                    return dataDecision
                }
                return UnwrapRedirect(fallback)
            }
        }

        return dataDecision ?: ExternalUrl(rawIntent)
    }

    private fun parseInstagramScheme(remainder: String, depth: Int): UrlRouteDecision {
        val qIdx = remainder.indexOf('?')
        val rawPathPart = (if (qIdx >= 0) remainder.substring(0, qIdx) else remainder).trim('/')
        val rawQueryPart = if (qIdx >= 0) remainder.substring(qIdx + 1) else null
        val pathPart = if (rawPathPart.startsWith("_u/")) rawPathPart.removePrefix("_u/") else rawPathPart
        val lowerPath = pathPart.lowercase(Locale.ROOT)
        val queryParams = parseQueryParams(rawQueryPart)

        if (lowerPath == "reels" || lowerPath == "reels_home" || lowerPath == "reels_tab" ||
            lowerPath == "explore" || lowerPath == "explore_grid" || lowerPath == "clips"
        ) {
            return BlockSurface(
                surface = PlatformSurface.INSTAGRAM,
                fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                reason = "Blocked Instagram Reels/Explore deep link",
            )
        }

        val reelMatch = Regex("(?i)^(?:reel|reels)/(?-i:([A-Za-z0-9_-]+))$").matchEntire(pathPart)
        if (reelMatch != null) {
            val id = reelMatch.groupValues[1]
            if (id.lowercase(Locale.ROOT) in IG_RESERVED_REEL_SEGMENTS) {
                return BlockSurface(
                    surface = PlatformSurface.INSTAGRAM,
                    fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                    reason = "Blocked Instagram Reels deep link",
                )
            }
            return unwrapCustomTarget(
                targetUrl = "https://www.instagram.com/reel/$id/",
                defaultSurface = PlatformSurface.INSTAGRAM,
                fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                depth = depth,
            )
        }

        if (lowerPath.startsWith("reels/") || lowerPath.startsWith("explore/")) {
            return BlockSurface(
                surface = PlatformSurface.INSTAGRAM,
                fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                reason = "Blocked Instagram Reels/Explore deep link",
            )
        }

        if (lowerPath == "reel") {
            val id = queryParams["id"]
            return if (!id.isNullOrBlank() && VALID_ID_REGEX.matches(id)) {
                unwrapCustomTarget(
                    targetUrl = "https://www.instagram.com/reel/$id/",
                    defaultSurface = PlatformSurface.INSTAGRAM,
                    fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                    depth = depth,
                )
            } else {
                BlockSurface(
                    surface = PlatformSurface.INSTAGRAM,
                    fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                    reason = "Blocked Instagram Reels deep link",
                )
            }
        }

        val postMatch = Regex("(?i)^p/(?-i:([A-Za-z0-9_-]+))$").matchEntire(pathPart)
        if (postMatch != null) {
            return unwrapCustomTarget(
                targetUrl = "https://www.instagram.com/p/${postMatch.groupValues[1]}/",
                defaultSurface = PlatformSurface.INSTAGRAM,
                fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                depth = depth,
            )
        }

        if (lowerPath == "user") {
            val username = queryParams["username"]?.trim()?.trim('/')
            if (!username.isNullOrBlank()) {
                return unwrapCustomTarget(
                    targetUrl = "https://www.instagram.com/$username/",
                    defaultSurface = PlatformSurface.INSTAGRAM,
                    fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                    depth = depth,
                )
            }
        }

        if (lowerPath == "stories" || lowerPath.startsWith("stories/")) {
            val querySuffix = if (!rawQueryPart.isNullOrBlank()) "?$rawQueryPart" else ""
            return unwrapCustomTarget(
                targetUrl = "https://www.instagram.com/$pathPart$querySuffix",
                defaultSurface = PlatformSurface.INSTAGRAM,
                fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                depth = depth,
            )
        }

        if (lowerPath.isEmpty() || lowerPath == "feed" || lowerPath == "mainfeed" || lowerPath == "home") {
            return RedirectFeed(
                targetUrl = INSTAGRAM_FOLLOWING_URL,
                surface = PlatformSurface.INSTAGRAM,
                reason = "Mapped Instagram app feed to Following feed",
            )
        }

        val firstSeg = pathPart.substringBefore('/').lowercase(Locale.ROOT)
        if (firstSeg in IG_MAIN_HOSTS) {
            val querySuffix = if (!rawQueryPart.isNullOrBlank()) "?$rawQueryPart" else ""
            return unwrapCustomTarget(
                targetUrl = "https://$pathPart$querySuffix",
                defaultSurface = PlatformSurface.INSTAGRAM,
                fallbackUrl = INSTAGRAM_FOLLOWING_URL,
                depth = depth,
            )
        }

        val querySuffix = if (!rawQueryPart.isNullOrBlank()) "?$rawQueryPart" else ""
        return unwrapCustomTarget(
            targetUrl = "https://www.instagram.com/$pathPart$querySuffix",
            defaultSurface = PlatformSurface.INSTAGRAM,
            fallbackUrl = INSTAGRAM_FOLLOWING_URL,
            depth = depth,
        )
    }

    private fun parseYouTubeScheme(remainder: String, depth: Int): UrlRouteDecision {
        val clean = remainder.trimStart('/')
        val qIdx = clean.indexOf('?')
        val pathPart = (if (qIdx >= 0) clean.substring(0, qIdx) else clean).trim('/')
        val rawQueryPart = if (qIdx >= 0) clean.substring(qIdx + 1) else null
        val lowerPath = pathPart.lowercase(Locale.ROOT)
        val queryParams = parseQueryParams(rawQueryPart)

        val hostCandidate = pathPart.substringBefore('/').lowercase(Locale.ROOT)
        if (hostCandidate in YT_MAIN_HOSTS || hostCandidate == "youtu.be") {
            val querySuffix = if (!rawQueryPart.isNullOrBlank()) "?$rawQueryPart" else ""
            return unwrapCustomTarget(
                targetUrl = "https://$pathPart$querySuffix",
                defaultSurface = PlatformSurface.YOUTUBE,
                fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                depth = depth,
            )
        }

        if (lowerPath == "shorts" || lowerPath == "feed/shorts") {
            return BlockSurface(
                surface = PlatformSurface.YOUTUBE,
                fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                reason = "Blocked YouTube Shorts deep link",
            )
        }

        val shortsMatch = Regex("(?i)^shorts/(?-i:([A-Za-z0-9_-]+))$").matchEntire(pathPart)
        if (shortsMatch != null) {
            return unwrapCustomTarget(
                targetUrl = "https://m.youtube.com/shorts/${shortsMatch.groupValues[1]}",
                defaultSurface = PlatformSurface.YOUTUBE,
                fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                depth = depth,
            )
        }

        if (lowerPath == "watch") {
            val v = queryParams["v"]
            if (!v.isNullOrBlank() && VALID_ID_REGEX.matches(v)) {
                return unwrapCustomTarget(
                    targetUrl = "https://m.youtube.com/watch?v=$v",
                    defaultSurface = PlatformSurface.YOUTUBE,
                    fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                    depth = depth,
                )
            }
        }

        if (pathPart.isEmpty()) {
            val v = queryParams["v"]
            return if (!v.isNullOrBlank() && VALID_ID_REGEX.matches(v)) {
                unwrapCustomTarget(
                    targetUrl = "https://m.youtube.com/watch?v=$v",
                    defaultSurface = PlatformSurface.YOUTUBE,
                    fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                    depth = depth,
                )
            } else {
                RedirectFeed(
                    targetUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                    surface = PlatformSurface.YOUTUBE,
                    reason = "Mapped YouTube app deep link to Subscriptions",
                )
            }
        }

        if (!pathPart.contains('/') && VALID_ID_REGEX.matches(pathPart)) {
            return unwrapCustomTarget(
                targetUrl = "https://m.youtube.com/watch?v=$pathPart",
                defaultSurface = PlatformSurface.YOUTUBE,
                fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
                depth = depth,
            )
        }

        val querySuffix = if (!rawQueryPart.isNullOrBlank()) "?$rawQueryPart" else ""
        return unwrapCustomTarget(
            targetUrl = "https://m.youtube.com/$pathPart$querySuffix",
            defaultSurface = PlatformSurface.YOUTUBE,
            fallbackUrl = YOUTUBE_SUBSCRIPTIONS_URL,
            depth = depth,
        )
    }

    private fun unwrapCustomTarget(
        targetUrl: String,
        defaultSurface: PlatformSurface,
        fallbackUrl: String,
        depth: Int,
    ): UrlRouteDecision {
        if (depth >= MAX_UNWRAP_DEPTH) {
            return BlockSurface(
                surface = defaultSurface,
                fallbackUrl = fallbackUrl,
                reason = "Exceeded maximum custom-scheme unwrap depth",
            )
        }
        return when (val inner = classifyInternal(targetUrl, depth + 1)) {
            is BlockSurface -> inner
            is RedirectFeed -> BlockSurface(
                surface = inner.surface,
                fallbackUrl = inner.targetUrl,
                reason = inner.reason,
            )
            is UnwrapRedirect -> inner
            is ExternalUrl -> BlockSurface(
                surface = defaultSurface,
                fallbackUrl = fallbackUrl,
                reason = "Blocked invalid custom-scheme target",
            )
            else -> UnwrapRedirect(targetUrl)
        }
    }

    private fun normalizePath(rawPath: String?): String {
        val path = rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        val rawSegments = path.split('/')
        val stack = ArrayDeque<String>()
        var endsWithSlash = path.endsWith("/")
        for ((index, rawSeg) in rawSegments.withIndex()) {
            if (rawSeg.isEmpty()) continue
            val withoutMatrix = rawSeg.substringBefore(';')
            val decoded = decodePathSegmentSafely(withoutMatrix)
            when (decoded) {
                ".", "" -> {
                    if (index == rawSegments.lastIndex) endsWithSlash = true
                }
                ".." -> {
                    stack.removeLastOrNull()
                    if (index == rawSegments.lastIndex) endsWithSlash = true
                }
                else -> stack.addLast(decoded)
            }
        }
        if (stack.isEmpty()) return "/"
        return buildString {
            for (seg in stack) {
                append('/').append(seg)
            }
            if (endsWithSlash) append('/')
        }
    }

    private fun decodePathSegmentSafely(segment: String): String {
        if (!segment.contains('%')) return segment
        val out = StringBuilder(segment.length)
        val bytes = ByteArray(segment.length)
        var i = 0
        while (i < segment.length) {
            val ch = segment[i]
            if (ch == '%' && i + 2 < segment.length) {
                var byteCount = 0
                var j = i
                while (j + 2 < segment.length && segment[j] == '%') {
                    val hi = Character.digit(segment[j + 1], 16)
                    val lo = Character.digit(segment[j + 2], 16)
                    if (hi == -1 || lo == -1) break
                    bytes[byteCount++] = ((hi shl 4) or lo).toByte()
                    j += 3
                }
                if (byteCount > 0) {
                    out.append(String(bytes, 0, byteCount, StandardCharsets.UTF_8))
                    i = j
                    continue
                }
            }
            out.append(ch)
            i++
        }
        return out.toString()
    }

    private fun isInstagramRelatedHost(host: String): Boolean =
        host in IG_MAIN_HOSTS ||
            host == "l.instagram.com" ||
            isInstagramAuthOrAssetHost(host) ||
            host in FACEBOOK_OAUTH_HOSTS

    private fun isInstagramAuthOrAssetHost(host: String): Boolean =
        host in IG_AUTH_AND_API_HOSTS ||
            host == "cdninstagram.com" ||
            host.endsWith(".cdninstagram.com") ||
            host == "fbcdn.net" ||
            host.endsWith(".fbcdn.net")

    private fun isYouTubeRelatedHost(host: String): Boolean =
        host in YT_MAIN_HOSTS ||
            host == "youtu.be" ||
            isYouTubeAuthOrStaticHost(host)

    private fun isYouTubeAuthOrStaticHost(host: String): Boolean =
        host in YT_AUTH_AND_STATIC_HOSTS ||
            host.endsWith(".googlevideo.com") ||
            host.endsWith(".ytimg.com") ||
            host.endsWith(".ggpht.com") ||
            host.endsWith(".gstatic.com")

    private fun matchesPathPrefix(lowerPath: String, prefixes: List<String>): Boolean =
        prefixes.any { prefix ->
            lowerPath == prefix || lowerPath.startsWith("$prefix/")
        }

    private fun isHttpOrHttps(url: String): Boolean =
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

    private fun parseQueryParams(rawQuery: String?): Map<String, String> =
        parseQueryParamsAll(rawQuery).mapValues { it.value.first() }

    private fun parseQueryParamsAll(rawQuery: String?): Map<String, List<String>> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<String, MutableList<String>>()
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val eqIdx = pair.indexOf('=')
            val rawKey = if (eqIdx >= 0) pair.substring(0, eqIdx) else pair
            val rawValue = if (eqIdx >= 0) pair.substring(eqIdx + 1) else ""
            val key = decodeUrlComponent(rawKey)
            val value = decodeUrlComponent(rawValue)
            if (key.isNotEmpty()) {
                result.getOrPut(key) { mutableListOf() }.add(value)
            }
        }
        return result
    }

    private fun decodeUrlComponent(value: String): String =
        runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)

    private fun buildCanonicalUrl(
        scheme: String,
        host: String,
        port: Int,
        rawPath: String,
        rawQuery: String?,
        rawFragment: String?,
    ): String = buildString {
        append(scheme)
        append("://")
        append(host)
        if (port != -1 && !(scheme == "https" && port == 443) && !(scheme == "http" && port == 80)) {
            append(':').append(port)
        }
        append(rawPath)
        if (rawQuery != null) {
            append('?').append(rawQuery)
        }
        if (rawFragment != null) {
            append('#').append(rawFragment)
        }
    }

    private fun cleanExtractedUrl(rawCandidate: String): String? {
        var candidate = rawCandidate.trim()
        val trailingPunctuation = setOf('.', ',', '!', '?', ';', ':', '"', '\'', '<', '>', '…')
        while (candidate.isNotEmpty()) {
            val last = candidate.last()
            when {
                last in trailingPunctuation -> candidate = candidate.dropLast(1)
                last == ')' && candidate.count { it == ')' } > candidate.count { it == '(' } ->
                    candidate = candidate.dropLast(1)
                last == ']' && candidate.count { it == ']' } > candidate.count { it == '[' } ->
                    candidate = candidate.dropLast(1)
                last == '}' && candidate.count { it == '}' } > candidate.count { it == '{' } ->
                    candidate = candidate.dropLast(1)
                else -> break
            }
        }
        if (candidate.endsWith("?")) {
            candidate = candidate.dropLast(1)
        }
        val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if ((scheme != "http" && scheme != "https") || uri.host.isNullOrBlank()) {
            return null
        }
        return candidate
    }
}
