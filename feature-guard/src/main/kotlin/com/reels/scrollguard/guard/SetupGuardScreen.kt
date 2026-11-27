package com.reels.scrollguard.guard

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

data class SetupState(
    val accessibilityEnabled: Boolean,
    val instagramGuardEnabled: Boolean,
    val youtubeGuardEnabled: Boolean,
    val instagramLinks: LinkHandlingStatus,
    val youtubeLinks: LinkHandlingStatus,
    val blockedToday: Int,
    val totalBlocked: Int,
)

data class SetupActions(
    val onOpenAccessibilitySettings: () -> Unit,
    val onOpenAppInfo: () -> Unit,
    val onToggleInstagramGuard: (Boolean) -> Unit,
    val onToggleYouTubeGuard: (Boolean) -> Unit,
    val onOpenLinkSettings: () -> Unit,
    val onOpenInstagramAppLinkSettings: () -> Unit,
    val onOpenYouTubeAppLinkSettings: () -> Unit,
    val onOpenInstagram: () -> Unit,
    val onOpenYouTube: () -> Unit,
    val onOpenPastedLink: (String) -> Unit,
    val onTestReelsBlock: () -> Unit,
    val onTestShortsBlock: () -> Unit,
    val onTestSuggestionPrompt: () -> Unit,
)

@Composable
fun SetupGuardScreen(
    state: SetupState,
    actions: SetupActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = stringResource(R.string.setup_title), style = MaterialTheme.typography.titleLarge)
        Text(text = stringResource(R.string.setup_tagline), style = MaterialTheme.typography.bodyMedium)

        SectionCard(R.string.guard_card_title) {
            Text(
                text = stringResource(if (state.accessibilityEnabled) R.string.status_active else R.string.status_off),
                style = MaterialTheme.typography.labelLarge,
                color = if (state.accessibilityEnabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
            if (!state.accessibilityEnabled) {
                Button(onClick = actions.onOpenAccessibilitySettings, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.guard_enable))
                }
                Text(text = stringResource(R.string.guard_restricted_hint), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = actions.onOpenAppInfo, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.open_app_info))
                }
            }
            ToggleRow(R.string.toggle_instagram, state.instagramGuardEnabled, actions.onToggleInstagramGuard)
            ToggleRow(R.string.toggle_youtube, state.youtubeGuardEnabled, actions.onToggleYouTubeGuard)
        }

        SectionCard(R.string.links_card_title) {
            Text(stringResource(R.string.links_instagram, linkStatusLabel(state.instagramLinks)))
            Text(stringResource(R.string.links_youtube, linkStatusLabel(state.youtubeLinks)))
            Text(text = stringResource(R.string.links_hint), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = actions.onOpenLinkSettings, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.links_open_ours))
            }
            OutlinedButton(onClick = actions.onOpenInstagramAppLinkSettings, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.links_open_instagram))
            }
            OutlinedButton(onClick = actions.onOpenYouTubeAppLinkSettings, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.links_open_youtube))
            }
        }

        SectionCard(R.string.browser_card_title) {
            Button(onClick = actions.onOpenInstagram, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.browser_instagram))
            }
            Button(onClick = actions.onOpenYouTube, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.browser_youtube))
            }
            var pasted by rememberSaveable { mutableStateOf("") }
            OutlinedTextField(
                value = pasted,
                onValueChange = { pasted = it },
                label = { Text(stringResource(R.string.paste_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = { actions.onOpenPastedLink(pasted) },
                enabled = pasted.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.paste_open))
            }
        }

        SectionCard(R.string.stats_card_title) {
            Text(stringResource(R.string.stats_today, state.blockedToday), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.stats_total, state.totalBlocked))
        }

        SectionCard(R.string.diag_title) {
            OutlinedButton(onClick = actions.onTestReelsBlock, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.diag_reels))
            }
            OutlinedButton(onClick = actions.onTestShortsBlock, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.diag_shorts))
            }
            OutlinedButton(onClick = actions.onTestSuggestionPrompt, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.diag_prompt))
            }
        }
    }
}

@Composable
private fun SectionCard(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = stringResource(title), style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ToggleRow(@StringRes label: Int, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = stringResource(label), modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun linkStatusLabel(status: LinkHandlingStatus): String = stringResource(
    when (status) {
        LinkHandlingStatus.VERIFIED -> R.string.link_status_verified
        LinkHandlingStatus.SELECTED -> R.string.link_status_selected
        LinkHandlingStatus.NONE -> R.string.link_status_none
        LinkHandlingStatus.DISABLED_BY_USER -> R.string.link_status_disabled
        LinkHandlingStatus.UNKNOWN -> R.string.link_status_unknown
    },
)
