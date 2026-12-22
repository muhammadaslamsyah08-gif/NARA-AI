package com.example.ui.viewmodel

import android.graphics.Bitmap
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.preferences.ThemeMode
import com.example.model.AiPersona

sealed interface GenerationState {
    data object Idle : GenerationState
    data class WaitingFirstToken(val persona: AiPersona) : GenerationState
    data class Streaming(val persona: AiPersona, val partialText: String) : GenerationState
}

data class PendingImage(
    val bitmap: Bitmap,
    val label: String
)

data class ChatUiState(
    val conversations: List<ConversationEntity> = emptyList(),
    val searchQuery: String = "",
    val activeConversationId: Long? = null,
    val messages: List<MessageEntity> = emptyList(),
    val selectedPersona: AiPersona = AiPersona.GEMINI,
    val composerText: String = "",
    val pendingImage: PendingImage? = null,
    val generationState: GenerationState = GenerationState.Idle,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val speakingMessageId: Long? = null,
    val isPersonaSheetVisible: Boolean = false,
    val transientBannerError: String? = null
) {
    val isGenerating: Boolean
        get() = generationState !is GenerationState.Idle

    val filteredConversations: List<ConversationEntity>
        get() {
            val q = searchQuery.trim()
            return if (q.isEmpty()) conversations
            else conversations.filter { it.title.contains(q, ignoreCase = true) }
        }
}
