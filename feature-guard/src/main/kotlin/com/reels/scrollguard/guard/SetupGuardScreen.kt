package com.reels.scrollguard.guard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SetupGuardScreen(
    onOpenSampleReel: () -> Unit,
    onOpenSampleShort: () -> Unit,
    onTestSuggestionPrompt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "ScrollGuard Setup & Diagnostics",
            style = MaterialTheme.typography.titleLarge,
        )
        Button(onClick = onOpenSampleReel) {
            Text("Open Sample Reel")
        }
        Button(onClick = onOpenSampleShort) {
            Text("Open Sample Short")
        }
        Button(onClick = onTestSuggestionPrompt) {
            Text("Test Suggestion Prompt")
        }
    }
}
