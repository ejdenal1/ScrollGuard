package com.reels.scrollguard.guard

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.reels.scrollguard.guard.ui.ScrollGuardTheme
import com.reels.scrollguard.guard.ui.SuggestionCard
import com.reels.scrollguard.policy.ProductiveActivity
import com.reels.scrollguard.policy.SuggestionRepository

enum class PromptReason { INSTAGRAM_REELS, YOUTUBE_SHORTS, TEST }

/** Shown after the guard sends the user back from Reels/Shorts: suggests something better to do. */
class GuardPromptActivity : ComponentActivity() {

    private val repository = SuggestionRepository()
    private var reason by mutableStateOf(PromptReason.TEST)
    private var suggestion by mutableStateOf<ProductiveActivity?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        reason = reasonFrom(intent)
        suggestion = repository.nextSuggestion()
        setContent {
            ScrollGuardTheme {
                PromptContent(
                    reason = reason,
                    suggestion = suggestion ?: repository.nextSuggestion(),
                    onDoIt = ::goHome,
                    onAnother = { suggestion = repository.nextSuggestion() },
                    onClose = ::finish,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        reason = reasonFrom(intent)
        suggestion = repository.nextSuggestion()
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finish()
    }

    companion object {
        const val EXTRA_REASON = "com.reels.scrollguard.extra.REASON"

        fun intent(context: Context, reason: PromptReason): Intent =
            Intent(context, GuardPromptActivity::class.java)
                .setAction(GuardBroadcasts.ACTION_SHOW_SUGGESTION_PROMPT)
                .putExtra(EXTRA_REASON, reason.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        private fun reasonFrom(intent: Intent?): PromptReason =
            intent?.getStringExtra(EXTRA_REASON)
                ?.let { name -> PromptReason.entries.firstOrNull { it.name == name } }
                ?: PromptReason.TEST
    }
}

@Composable
private fun PromptContent(
    reason: PromptReason,
    suggestion: ProductiveActivity,
    onDoIt: () -> Unit,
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
                Text(
                    text = stringResource(
                        when (reason) {
                            PromptReason.INSTAGRAM_REELS -> R.string.prompt_title_instagram
                            PromptReason.YOUTUBE_SHORTS -> R.string.prompt_title_youtube
                            PromptReason.TEST -> R.string.prompt_title_test
                        },
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = stringResource(R.string.prompt_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                )
                SuggestionCard(activity = suggestion)
                Button(onClick = onDoIt, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.prompt_do_it))
                }
                OutlinedButton(onClick = onAnother, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.prompt_another))
                }
                TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.prompt_close))
                }
            }
        }
    }
}
