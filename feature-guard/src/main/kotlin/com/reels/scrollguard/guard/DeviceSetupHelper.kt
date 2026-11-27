package com.reels.scrollguard.guard

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.verify.domain.DomainVerificationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

interface GuardStatusProvider {
    fun isAccessibilityGuardEnabled(context: Context): Boolean
    fun getInstagramLinkSelectionState(context: Context): LinkHandlingStatus
    fun getYouTubeLinkSelectionState(context: Context): LinkHandlingStatus
}

object DeviceSetupHelper : GuardStatusProvider {

    /** Hosts declared by the web client's VIEW intent filter (keep in sync with the app manifest). */
    val INSTAGRAM_HOSTS = listOf("instagram.com", "www.instagram.com", "m.instagram.com")
    val YOUTUBE_HOSTS = listOf("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be")

    // DomainVerificationUserState.DOMAIN_STATE_* (API 31).
    private const val DOMAIN_STATE_NONE = 0
    private const val DOMAIN_STATE_SELECTED = 1
    private const val DOMAIN_STATE_VERIFIED = 2

    override fun isAccessibilityGuardEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        )
        return isServiceInList(enabled, ComponentName(context, AppGuardAccessibilityService::class.java))
    }

    override fun getInstagramLinkSelectionState(context: Context): LinkHandlingStatus =
        linkStatus(context, INSTAGRAM_HOSTS)

    override fun getYouTubeLinkSelectionState(context: Context): LinkHandlingStatus =
        linkStatus(context, YOUTUBE_HOSTS)

    internal fun isServiceInList(enabledServices: String?, component: ComponentName): Boolean {
        if (enabledServices.isNullOrBlank()) return false
        return enabledServices.split(':').any { entry ->
            ComponentName.unflattenFromString(entry.trim()) == component
        }
    }

    internal fun aggregateLinkStatus(
        linkHandlingAllowed: Boolean,
        hostStates: Map<String, Int>,
        hosts: List<String>,
    ): LinkHandlingStatus {
        if (!linkHandlingAllowed) return LinkHandlingStatus.DISABLED_BY_USER
        val states = hosts.mapNotNull { hostStates[it] }
        if (states.isEmpty() || states.any { it == DOMAIN_STATE_NONE }) return LinkHandlingStatus.NONE
        return if (states.all { it == DOMAIN_STATE_VERIFIED }) {
            LinkHandlingStatus.VERIFIED
        } else if (states.all { it == DOMAIN_STATE_SELECTED || it == DOMAIN_STATE_VERIFIED }) {
            LinkHandlingStatus.SELECTED
        } else {
            LinkHandlingStatus.NONE
        }
    }

    fun accessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun appDetailsIntent(context: Context, packageName: String = context.packageName): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun openByDefaultIntent(context: Context, packageName: String = context.packageName): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, Uri.parse("package:$packageName"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            appDetailsIntent(context, packageName)
        }

    private fun linkStatus(context: Context, hosts: List<String>): LinkHandlingStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return LinkHandlingStatus.UNKNOWN
        return runCatching {
            val manager = context.getSystemService(DomainVerificationManager::class.java)
                ?: return LinkHandlingStatus.UNKNOWN
            val state = manager.getDomainVerificationUserState(context.packageName)
                ?: return LinkHandlingStatus.UNKNOWN
            aggregateLinkStatus(state.isLinkHandlingAllowed, state.hostToStateMap, hosts)
        }.getOrDefault(LinkHandlingStatus.UNKNOWN)
    }
}
