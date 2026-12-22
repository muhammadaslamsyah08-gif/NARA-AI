package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.NaraDatabase
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.AiChatRepository
import com.example.data.repository.ChatHistoryRepository
import com.example.model.AiPersona
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.max

private const val TAG = "ChatViewModel"
private const val MAX_IMAGE_DIMENSION = 1280

class ChatViewModel(application: Application) : AndroidViewModel(application), TextToSpeech.OnInitListener {
    private val historyRepo: ChatHistoryRepository
    private val aiRepo = AiChatRepository()
    private val themePrefs = ThemePreferences(application)

    private val _uiState = MutableStateFlow(
        ChatUiState(
            selectedPersona = themePrefs.getDefaultPersona(),
            themeMode = themePrefs.getThemeMode()
        )
    )
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var messagesJob: Job? = null
    private var generationJob: Job? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        val dao = NaraDatabase.getInstance(application).chatDao()
        historyRepo = ChatHistoryRepository(dao)
        tts = TextToSpeech(application, this)

        viewModelScope.launch {
            historyRepo.conversations.collect { list ->
                _uiState.update { it.copy(conversations = list) }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val idResult = tts?.setLanguage(Locale("id", "ID"))
            if (idResult == TextToSpeech.LANG_MISSING_DATA || idResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.getDefault())
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) {
                    _uiState.update { it.copy(speakingMessageId = null) }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _uiState.update { it.copy(speakingMessageId = null) }
                }
            })
            ttsReady = true
        }
    }

    override fun onCleared() {
        super.onCleared()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    fun updateComposerText(text: String) {
        _uiState.update { it.copy(composerText = text, transientBannerError = null) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun showPersonaSheet(visible: Boolean) {
        _uiState.update { it.copy(isPersonaSheetVisible = visible) }
    }

    fun setThemeMode(mode: ThemeMode) {
        themePrefs.setThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun selectPersona(persona: AiPersona) {
        themePrefs.setDefaultPersona(persona)
        val activeId = _uiState.value.activeConversationId
        _uiState.update { it.copy(selectedPersona = persona, isPersonaSheetVisible = false) }
        if (activeId != null) {
            viewModelScope.launch {
                historyRepo.updatePersona(activeId, persona.id)
            }
        }
    }

    fun startNewChat(persona: AiPersona = _uiState.value.selectedPersona) {
        stopGeneration()
        stopSpeaking()
        messagesJob?.cancel()
        themePrefs.setDefaultPersona(persona)
        _uiState.update {
            it.copy(
                activeConversationId = null,
                messages = emptyList(),
                selectedPersona = persona,
                composerText = "",
                pendingImage = null,
                transientBannerError = null,
                isPersonaSheetVisible = false
            )
        }
    }

    fun openConversation(conversationId: Long) {
        if (_uiState.value.activeConversationId == conversationId) return
        stopGeneration()
        stopSpeaking()
        messagesJob?.cancel()

        viewModelScope.launch {
            val conv = historyRepo.getConversation(conversationId)
            val persona = conv?.let { AiPersona.fromId(it.personaId) } ?: _uiState.value.selectedPersona
            _uiState.update {
                it.copy(
                    activeConversationId = conversationId,
                    selectedPersona = persona,
                    transientBannerError = null,
                    pendingImage = null
                )
            }
            messagesJob = viewModelScope.launch {
                historyRepo.observeMessages(conversationId).collect { list ->
                    _uiState.update { it.copy(messages = list) }
                }
            }
        }
    }

    fun deleteConversation(conversationId: Long) {
        val wasActive = _uiState.value.activeConversationId == conversationId
        if (wasActive) {
            stopGeneration()
            stopSpeaking()
            messagesJob?.cancel()
        }
        viewModelScope.launch {
            historyRepo.deleteConversation(conversationId)
            if (wasActive) {
                _uiState.update {
                    it.copy(activeConversationId = null, messages = emptyList(), transientBannerError = null)
                }
            }
            _snackbarEvents.tryEmit(getApplication<Application>().getString(R.string.chat_deleted))
        }
    }

    fun clearAllConversations() {
        stopGeneration()
        stopSpeaking()
        messagesJob?.cancel()
        viewModelScope.launch {
            historyRepo.clearAll()
            _uiState.update {
                it.copy(activeConversationId = null, messages = emptyList(), transientBannerError = null)
            }
        }
    }

    fun attachImage(uri: Uri) {
        viewModelScope.launch {
            val decoded = withContext(Dispatchers.IO) { decodeScaledBitmap(uri) }
            if (decoded != null) {
                _uiState.update {
                    it.copy(
                        pendingImage = PendingImage(
                            bitmap = decoded,
                            label = getApplication<Application>().getString(R.string.image_attached_label)
                        ),
                        transientBannerError = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        transientBannerError = getApplication<Application>().getString(R.string.error_image_read)
                    )
                }
            }
        }
    }

    fun clearPendingImage() {
        _uiState.update { it.copy(pendingImage = null) }
    }

    fun dismissBannerError() {
        _uiState.update { it.copy(transientBannerError = null) }
    }

    fun sendPrompt(overrideText: String? = null) {
        val state = _uiState.value
        if (state.isGenerating) return

        val rawText = (overrideText ?: state.composerText).trim()
        val image = if (overrideText == null) state.pendingImage else null
        if (rawText.isEmpty() && image == null) return

        val persona = state.selectedPersona
        val savedPrompt = rawText.ifEmpty {
            getApplication<Application>().getString(R.string.image_sent_tag)
        }

        _uiState.update {
            it.copy(
                composerText = if (overrideText == null) "" else it.composerText,
                pendingImage = null,
                transientBannerError = null
            )
        }

        generationJob = viewModelScope.launch {
            val conversationId = ensureConversation(
                titleSeed = savedPrompt,
                persona = persona
            )
            val priorHistory = historyRepo.getMessagesOnce(conversationId)

            historyRepo.addMessage(
                conversationId = conversationId,
                role = "user",
                text = savedPrompt,
                personaId = persona.id,
                hasImage = image != null,
                isError = false
            )

            executeStreamingReply(
                conversationId = conversationId,
                persona = persona,
                history = priorHistory,
                promptText = rawText,
                imageBitmap = image?.bitmap
            )
        }
    }

    fun regenerateLastResponse() {
        val state = _uiState.value
        val conversationId = state.activeConversationId ?: return
        if (state.isGenerating) return

        val messages = state.messages
        val lastUserIndex = messages.indexOfLast { it.role == "user" }
        if (lastUserIndex == -1) return

        val lastUserMsg = messages[lastUserIndex]
        val messagesAfterUser = messages.drop(lastUserIndex + 1)
        val historyBeforeUser = messages.take(lastUserIndex)
        val persona = state.selectedPersona

        generationJob = viewModelScope.launch {
            messagesAfterUser.forEach { historyRepo.deleteMessage(it.id) }
            executeStreamingReply(
                conversationId = conversationId,
                persona = persona,
                history = historyBeforeUser,
                promptText = lastUserMsg.text,
                imageBitmap = null
            )
        }
    }

    fun stopGeneration() {
        val current = _uiState.value.generationState
        val activeConvId = _uiState.value.activeConversationId
        generationJob?.cancel()
        generationJob = null
        _uiState.update { it.copy(generationState = GenerationState.Idle) }

        if (current is GenerationState.Streaming && current.partialText.isNotBlank() && activeConvId != null) {
            viewModelScope.launch {
                historyRepo.addMessage(
                    conversationId = activeConvId,
                    role = "model",
                    text = current.partialText,
                    personaId = current.persona.id
                )
            }
        }
    }

    fun toggleSpeakMessage(messageId: Long, text: String) {
        if (!ttsReady) {
            _snackbarEvents.tryEmit(
                getApplication<Application>().getString(R.string.error_tts_unavailable)
            )
            return
        }
        if (_uiState.value.speakingMessageId == messageId) {
            stopSpeaking()
            return
        }
        val cleanText = text
            .replace(Regex("```[\\s\\S]*?```"), " [blok kode] ")
            .replace(Regex("[#*`_>]"), "")
            .trim()
        tts?.stop()
        _uiState.update { it.copy(speakingMessageId = messageId) }
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "msg_$messageId")
    }

    fun stopSpeaking() {
        tts?.stop()
        _uiState.update { it.copy(speakingMessageId = null) }
    }

    fun emitSnackbar(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    private suspend fun ensureConversation(titleSeed: String, persona: AiPersona): Long {
        val existingId = _uiState.value.activeConversationId
        if (existingId != null) return existingId

        val compactTitle = titleSeed
            .replace("\n", " ")
            .trim()
            .take(44)
            .let { if (titleSeed.length > 44) "$it…" else it }
            .ifBlank { persona.displayName }

        val newId = historyRepo.createConversation(compactTitle, persona.id)
        _uiState.update { it.copy(activeConversationId = newId) }
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            historyRepo.observeMessages(newId).collect { list ->
                _uiState.update { it.copy(messages = list) }
            }
        }
        return newId
    }

    private suspend fun executeStreamingReply(
        conversationId: Long,
        persona: AiPersona,
        history: List<com.example.data.local.MessageEntity>,
        promptText: String,
        imageBitmap: Bitmap?
    ) {
        _uiState.update {
            it.copy(generationState = GenerationState.WaitingFirstToken(persona))
        }
        try {
            val fullReply = aiRepo.streamReply(
                persona = persona,
                history = history,
                promptText = promptText,
                imageBitmap = imageBitmap,
                onDelta = { accumulated ->
                    _uiState.update {
                        it.copy(generationState = GenerationState.Streaming(persona, accumulated))
                    }
                }
            )
            _uiState.update { it.copy(generationState = GenerationState.Idle) }
            if (fullReply.isNotBlank()) {
                historyRepo.addMessage(
                    conversationId = conversationId,
                    role = "model",
                    text = fullReply,
                    personaId = persona.id
                )
            } else {
                val emptyError = getApplication<Application>().getString(R.string.error_empty_response)
                historyRepo.addMessage(
                    conversationId = conversationId,
                    role = "model",
                    text = emptyError,
                    personaId = persona.id,
                    isError = true
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI generation timed out", e)
            _uiState.update { it.copy(generationState = GenerationState.Idle) }
            historyRepo.addMessage(
                conversationId = conversationId,
                role = "model",
                text = getApplication<Application>().getString(R.string.error_timeout),
                personaId = persona.id,
                isError = true
            )
        } catch (e: CancellationException) {
            _uiState.update { it.copy(generationState = GenerationState.Idle) }
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI generation failed", e)
            _uiState.update { it.copy(generationState = GenerationState.Idle) }
            historyRepo.addMessage(
                conversationId = conversationId,
                role = "model",
                text = e.localizedMessage ?: getApplication<Application>().getString(R.string.error_empty_response),
                personaId = persona.id,
                isError = true
            )
        }
    }

    private fun decodeScaledBitmap(uri: Uri): Bitmap? {
        return try {
            val resolver = getApplication<Application>().contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > MAX_IMAGE_DIMENSION * 2) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return null

            val scale = MAX_IMAGE_DIMENSION.toFloat() / max(decoded.width, decoded.height).toFloat()
            if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode attached image", e)
            null
        }
    }
}
