package com.reels.scrollguard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.reels.scrollguard.guard.SetupGuardScreen
import com.reels.scrollguard.guard.ui.ScrollGuardTheme

class MainClientActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScrollGuardTheme {
                Scaffold { innerPadding ->
                    SetupGuardScreen(
                        onOpenSampleReel = {},
                        onOpenSampleShort = {},
                        onTestSuggestionPrompt = {},
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }
}
