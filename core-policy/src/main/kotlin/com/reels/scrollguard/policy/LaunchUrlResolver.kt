package com.reels.scrollguard.policy

/** Picks the URL ScrollGuard should open from an incoming intent or pasted text. */
object LaunchUrlResolver {
    const val ACTION_VIEW = "android.intent.action.VIEW"
    const val ACTION_SEND = "android.intent.action.SEND"

    fun resolve(action: String?, dataString: String?, extraText: String?): String? = when (action) {
        ACTION_VIEW -> dataString?.trim()?.takeIf { it.isNotEmpty() }
        ACTION_SEND -> UrlPolicyRouter.extractShareUrl(extraText)
        else -> null
    }

    fun fromPastedText(text: String?): String? {
        if (text.isNullOrBlank()) return null
        UrlPolicyRouter.extractShareUrl(text)?.let { return it }

        val trimmed = text.trim()
        if (trimmed.any { it.isWhitespace() }) return null
        val hostPart = trimmed.substringBefore('/')
        if (!hostPart.contains('.')) return null
        return "https://$trimmed"
    }
}
