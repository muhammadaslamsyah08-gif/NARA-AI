package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.appcheck.configureAppCheck
import com.example.data.preferences.ThemeMode
import com.example.ui.screen.ChatScreen
import com.example.ui.theme.NaraAiTheme
import com.example.ui.viewmodel.ChatViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val viewModel: ChatViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(Unit) {
                viewModel.snackbarEvents.collect { msg ->
                    snackbarHostState.showSnackbar(msg)
                }
            }

            val darkTheme = when (uiState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            NaraAiTheme(darkTheme = darkTheme) {
                ChatScreen(
                    uiState = uiState,
                    darkTheme = darkTheme,
                    snackbarHostState = snackbarHostState,
                    onComposerChange = viewModel::updateComposerText,
                    onSearchChange = viewModel::updateSearchQuery,
                    onSendPrompt = viewModel::sendPrompt,
                    onStopGeneration = viewModel::stopGeneration,
                    onRegenerate = viewModel::regenerateLastResponse,
                    onSelectPersona = viewModel::selectPersona,
                    onShowPersonaSheet = viewModel::showPersonaSheet,
                    onNewChat = { viewModel.startNewChat() },
                    onSelectConversation = viewModel::openConversation,
                    onDeleteConversation = viewModel::deleteConversation,
                    onClearAll = viewModel::clearAllConversations,
                    onSelectThemeMode = viewModel::setThemeMode,
                    onAttachImage = viewModel::attachImage,
                    onRemoveImage = viewModel::clearPendingImage,
                    onToggleSpeak = viewModel::toggleSpeakMessage,
                    onDismissBannerError = viewModel::dismissBannerError,
                    onNotify = viewModel::emitSnackbar
                )
            }
        }
    }
}
