package com.heysiri.assistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heysiri.assistant.data.AssistantState
import com.heysiri.assistant.data.ConversationMessage
import com.heysiri.assistant.ui.components.PermissionCard
import com.heysiri.assistant.ui.components.QuickAnswerCard
import com.heysiri.assistant.ui.components.SiriBottomOverlay
import com.heysiri.assistant.ui.components.SiriOrb
import com.heysiri.assistant.ui.components.VoiceWaveform
import com.heysiri.assistant.ui.theme.ObsidianBg
import com.heysiri.assistant.ui.theme.SiriCyan
import com.heysiri.assistant.ui.theme.SiriMagenta
import com.heysiri.assistant.ui.theme.SiriMint
import com.heysiri.assistant.ui.theme.SiriViolet
import com.heysiri.assistant.ui.theme.TextMuted
import com.heysiri.assistant.ui.theme.TextPrimary
import com.heysiri.assistant.ui.theme.TextSecondary

private val QuickSuggestions = listOf(
    "Open YouTube",
    "Turn on flashlight",
    "Set an alarm for 7 AM",
    "Open Wi-Fi settings",
    "Check battery",
    "Call Mom",
    "What is 24 times 15",
    "Tell me a joke"
)

@Composable
fun AssistantScreen(
    viewModel: AssistantViewModel,
    onRequestRuntimePermissions: () -> Unit,
    onRequestOverlayPermission: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val liveTranscript by viewModel.liveTranscript.collectAsStateWithLifecycle()
    val assistantReply by viewModel.assistantReply.collectAsStateWithLifecycle()
    val activeCard by viewModel.activeCard.collectAsStateWithLifecycle()
    val isOverlayVisible by viewModel.isOverlaySheetVisible.collectAsStateWithLifecycle()
    val isWakeWordRunning by viewModel.isWakeWordServiceRunning.collectAsStateWithLifecycle()
    val isFloatingOrbRunning by viewModel.isFloatingOrbRunning.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()

    var showPermissionsCard by remember { mutableStateOf(!permissions.allCoreGranted) }
    var typedText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0E1124),
                        ObsidianBg,
                        Color(0xFF05060B)
                    )
                )
            )
    ) {
        // Ambient iridescent background glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            SiriViolet.copy(alpha = 0.22f),
                            SiriCyan.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
        ) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(SiriCyan, SiriViolet, SiriMagenta))
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "JANVI",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when (state) {
                                AssistantState.WAKE_LISTENING -> "Say \"Janvi\" anytime"
                                AssistantState.LISTENING -> "Listening…"
                                AssistantState.SPEAKING -> "Speaking…"
                                AssistantState.PROCESSING -> "Processing…"
                                else -> "Tap orb or say \"Janvi\""
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state == AssistantState.WAKE_LISTENING) SiriMint else TextMuted
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeaderIconButton(
                        icon = Icons.Rounded.Security,
                        tint = if (permissions.allCoreGranted) SiriMint else SiriCyan,
                        contentDescription = "Permissions",
                        onClick = { showPermissionsCard = !showPermissionsCard }
                    )
                    HeaderIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        tint = TextSecondary,
                        contentDescription = "Clear conversation",
                        onClick = { viewModel.clearHistory() }
                    )
                }
            }

            // Wake-word & Floating Orb control toggles
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                ServiceToggleTile(
                    icon = Icons.Rounded.Hearing,
                    title = "Wake Word",
                    subtitle = if (isWakeWordRunning) "Listening" else "Off",
                    checked = isWakeWordRunning,
                    onCheckedChange = { enabled ->
                        if (!viewModel.toggleWakeWordService(enabled) && enabled) {
                            showPermissionsCard = true
                            onRequestRuntimePermissions()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )

                ServiceToggleTile(
                    icon = Icons.Rounded.Layers,
                    title = "Floating Orb",
                    subtitle = if (isFloatingOrbRunning) "Active" else "Off",
                    checked = isFloatingOrbRunning,
                    onCheckedChange = { enabled ->
                        if (!viewModel.toggleFloatingOrbService(enabled) && enabled) {
                            showPermissionsCard = true
                            onRequestOverlayPermission()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (showPermissionsCard) {
                Spacer(modifier = Modifier.height(10.dp))
                PermissionCard(
                    status = permissions,
                    onRequestRuntimePermissions = onRequestRuntimePermissions,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Conversation feed
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ConversationBubble(
                        message = msg,
                        onCardActionClick = { url -> viewModel.openWebUrl(url) }
                    )
                }
            }

            // Quick command suggestion chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                QuickSuggestions.forEach { suggestion ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                            .clickable { viewModel.submitTypedCommand(suggestion) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                }
            }

            // Ambient waveform + center orb trigger dock
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = typedText,
                        onValueChange = { typedText = it },
                        placeholder = {
                            Text("Type a command or tap orb…", color = TextMuted)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SiriCyan.copy(alpha = 0.6f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                            focusedContainerColor = Color(0xCC121526),
                            unfocusedContainerColor = Color(0xAA101322),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = SiriCyan
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (typedText.isNotBlank()) {
                                    viewModel.submitTypedCommand(typedText)
                                    typedText = ""
                                }
                            }
                        ),
                        trailingIcon = {
                            if (typedText.isNotBlank()) {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = "Send command",
                                    tint = SiriCyan,
                                    modifier = Modifier
                                        .clickable {
                                            viewModel.submitTypedCommand(typedText)
                                            typedText = ""
                                        }
                                        .padding(6.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Speak command",
                                    tint = SiriCyan,
                                    modifier = Modifier
                                        .clickable { viewModel.onOrbClicked() }
                                        .padding(6.dp)
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Box(contentAlignment = Alignment.Center) {
                    VoiceWaveform(
                        state = state,
                        audioLevel = audioLevel,
                        height = 42.dp,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    SiriOrb(
                        state = state,
                        audioLevel = audioLevel,
                        size = 86.dp,
                        onClick = { viewModel.onOrbClicked() }
                    )
                }
            }
        }

        // Translucent dark bottom overlay sheet when actively triggered
        SiriBottomOverlay(
            visible = isOverlayVisible,
            state = state,
            audioLevel = audioLevel,
            liveTranscript = liveTranscript,
            assistantReply = assistantReply,
            activeCard = activeCard,
            onOrbClick = { viewModel.onOrbClicked() },
            onDismiss = { viewModel.dismissOverlay() },
            onCardActionClick = { url -> viewModel.openWebUrl(url) }
        )
    }
}

@Composable
private fun HeaderIconButton(
    icon: ImageVector,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun ServiceToggleTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xC0121526))
            .border(
                width = 1.dp,
                color = if (checked) SiriCyan.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.1f),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (checked) SiriCyan else TextMuted,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (checked) SiriMint else TextMuted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SiriCyan.copy(alpha = 0.65f),
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
            )
        )
    }
}

@Composable
private fun ConversationBubble(
    message: ConversationMessage,
    onCardActionClick: (String) -> Unit
) {
    Column(
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = if (message.isUser) 20.dp else 6.dp,
                        bottomEnd = if (message.isUser) 6.dp else 20.dp
                    )
                )
                .background(
                    if (message.isUser) {
                        Brush.linearGradient(
                            colors = listOf(SiriViolet.copy(alpha = 0.72f), SiriCyan.copy(alpha = 0.55f))
                        )
                    } else {
                        Brush.linearGradient(
                            colors = listOf(Color(0xD9181C32), Color(0xCC121526))
                        )
                    }
                )
                .border(
                    width = 1.dp,
                    color = if (message.isUser) Color.White.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = if (message.isUser) 20.dp else 6.dp,
                        bottomEnd = if (message.isUser) 6.dp else 20.dp
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary
            )
        }

        if (message.card != null) {
            Spacer(modifier = Modifier.height(6.dp))
            QuickAnswerCard(
                card = message.card,
                onActionClick = onCardActionClick,
                modifier = Modifier.fillMaxWidth(0.94f)
            )
        }
    }
}
