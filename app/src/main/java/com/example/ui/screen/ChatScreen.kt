package com.example.ui.screen

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.ThemeMode
import com.example.model.AiPersona
import com.example.ui.components.AssistantMessageItem
import com.example.ui.components.ChatDrawerContent
import com.example.ui.components.ComposerBar
import com.example.ui.components.PersonaSelectorPill
import com.example.ui.components.PersonaSwitcherSheet
import com.example.ui.components.ThinkingIndicatorItem
import com.example.ui.components.UserMessageBubble
import com.example.ui.components.WelcomeView
import com.example.ui.viewmodel.ChatUiState
import com.example.ui.viewmodel.GenerationState
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    uiState: ChatUiState,
    darkTheme: Boolean,
    snackbarHostState: SnackbarHostState,
    onComposerChange: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onSendPrompt: (String?) -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerate: () -> Unit,
    onSelectPersona: (AiPersona) -> Unit,
    onShowPersonaSheet: (Boolean) -> Unit,
    onNewChat: () -> Unit,
    onSelectConversation: (Long) -> Unit,
    onDeleteConversation: (Long) -> Unit,
    onClearAll: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onAttachImage: (android.net.Uri) -> Unit,
    onRemoveImage: () -> Unit,
    onToggleSpeak: (Long, String) -> Unit,
    onDismissBannerError: () -> Unit,
    onNotify: (String) -> Unit
) {
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttachImage(uri)
        }
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        val drawerContent: @Composable () -> Unit = {
            ChatDrawerContent(
                conversations = uiState.filteredConversations,
                activeConversationId = uiState.activeConversationId,
                searchQuery = uiState.searchQuery,
                themeMode = uiState.themeMode,
                darkTheme = darkTheme,
                selectedPersona = uiState.selectedPersona,
                onSearchChange = onSearchChange,
                onNewChat = {
                    onNewChat()
                    if (!isExpanded) scope.launch { drawerState.close() }
                },
                onSelectConversation = { id ->
                    onSelectConversation(id)
                    if (!isExpanded) scope.launch { drawerState.close() }
                },
                onDeleteConversation = onDeleteConversation,
                onClearAll = onClearAll,
                onSelectThemeMode = onSelectThemeMode
            )
        }

        val mainContent: @Composable () -> Unit = {
            ChatMainPane(
                uiState = uiState,
                darkTheme = darkTheme,
                showMenuButton = !isExpanded,
                snackbarHostState = snackbarHostState,
                onOpenDrawer = { scope.launch { drawerState.open() } },
                onComposerChange = onComposerChange,
                onSendPrompt = onSendPrompt,
                onStopGeneration = onStopGeneration,
                onRegenerate = onRegenerate,
                onSelectPersona = onSelectPersona,
                onShowPersonaSheet = onShowPersonaSheet,
                onNewChat = onNewChat,
                onAttachImageClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onRemoveImage = onRemoveImage,
                onToggleSpeak = onToggleSpeak,
                onDismissBannerError = onDismissBannerError,
                onNotify = onNotify
            )
        }

        if (isExpanded) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        drawerContent()
                    }
                },
                content = mainContent
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        drawerContent()
                    }
                },
                content = mainContent
            )
        }
    }

    if (uiState.isPersonaSheetVisible) {
        PersonaSwitcherSheet(
            selectedPersona = uiState.selectedPersona,
            darkTheme = darkTheme,
            onSelect = onSelectPersona,
            onDismiss = { onShowPersonaSheet(false) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatMainPane(
    uiState: ChatUiState,
    darkTheme: Boolean,
    showMenuButton: Boolean,
    snackbarHostState: SnackbarHostState,
    onOpenDrawer: () -> Unit,
    onComposerChange: (String) -> Unit,
    onSendPrompt: (String?) -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerate: () -> Unit,
    onSelectPersona: (AiPersona) -> Unit,
    onShowPersonaSheet: (Boolean) -> Unit,
    onNewChat: () -> Unit,
    onAttachImageClick: () -> Unit,
    onRemoveImage: () -> Unit,
    onToggleSpeak: (Long, String) -> Unit,
    onDismissBannerError: () -> Unit,
    onNotify: (String) -> Unit
) {
    val listState = rememberLazyListState()
    val copiedMessage = stringResource(R.string.copied_snackbar)
    val copiedCode = stringResource(R.string.code_copied_snackbar)

    val streamLen = (uiState.generationState as? GenerationState.Streaming)?.partialText?.length ?: 0
    LaunchedEffect(uiState.messages.size, uiState.generationState::class, streamLen / 120) {
        val count = uiState.messages.size + if (uiState.isGenerating) 1 else 0
        if (count > 0) {
            listState.animateScrollToItem(count - 1)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                modifier = Modifier.statusBarsPadding(),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    if (showMenuButton) {
                        IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier.testTag("open_drawer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = stringResource(R.string.open_drawer)
                            )
                        }
                    }
                },
                title = {
                    PersonaSelectorPill(
                        persona = uiState.selectedPersona,
                        darkTheme = darkTheme,
                        onClick = { onShowPersonaSheet(true) }
                    )
                },
                actions = {
                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier.testTag("topbar_new_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = stringResource(R.string.new_chat),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            )
        },
        bottomBar = {
            ComposerBar(
                text = uiState.composerText,
                persona = uiState.selectedPersona,
                darkTheme = darkTheme,
                pendingImage = uiState.pendingImage,
                isGenerating = uiState.isGenerating,
                onTextChange = onComposerChange,
                onAttachImage = onAttachImageClick,
                onRemoveImage = onRemoveImage,
                onSend = { onSendPrompt(null) },
                onStop = onStopGeneration
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedVisibility(visible = uiState.transientBannerError != null) {
                uiState.transientBannerError?.let { errorMsg ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissBannerError) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cancel),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.messages.isEmpty() && !uiState.isGenerating) {
                WelcomeView(
                    selectedPersona = uiState.selectedPersona,
                    darkTheme = darkTheme,
                    onSelectPersona = onSelectPersona,
                    onPickPrompt = { prompt -> onSendPrompt(prompt) },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        itemsIndexed(
                            items = uiState.messages,
                            key = { _, msg -> msg.id }
                        ) { index, message ->
                            if (message.role == "user") {
                                UserMessageBubble(message = message)
                            } else {
                                val persona = AiPersona.fromId(message.personaId)
                                AssistantMessageItem(
                                    persona = persona,
                                    text = message.text,
                                    darkTheme = darkTheme,
                                    isError = message.isError,
                                    isLastMessage = index == uiState.messages.lastIndex,
                                    isGenerating = uiState.isGenerating,
                                    isSpeaking = uiState.speakingMessageId == message.id,
                                    onCopy = { onNotify(copiedMessage) },
                                    onCodeCopied = { onNotify(copiedCode) },
                                    onRegenerate = onRegenerate,
                                    onToggleSpeak = { onToggleSpeak(message.id, message.text) }
                                )
                            }
                        }

                        when (val gen = uiState.generationState) {
                            GenerationState.Idle -> Unit
                            is GenerationState.WaitingFirstToken -> {
                                item(key = "thinking_indicator") {
                                    ThinkingIndicatorItem(
                                        persona = gen.persona,
                                        darkTheme = darkTheme
                                    )
                                }
                            }
                            is GenerationState.Streaming -> {
                                item(key = "streaming_bubble") {
                                    AssistantMessageItem(
                                        persona = gen.persona,
                                        text = gen.partialText,
                                        darkTheme = darkTheme,
                                        isError = false,
                                        isLastMessage = true,
                                        isGenerating = true,
                                        isSpeaking = false,
                                        onCopy = {},
                                        onCodeCopied = { onNotify(copiedCode) },
                                        onRegenerate = {},
                                        onToggleSpeak = {}
                                    )
                                }
                            }
                        }

                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.size(6.dp))
                        }
                    }
                }
            }
        }
    }
}
