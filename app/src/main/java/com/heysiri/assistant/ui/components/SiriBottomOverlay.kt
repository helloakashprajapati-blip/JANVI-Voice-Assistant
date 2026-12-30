package com.heysiri.assistant.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heysiri.assistant.data.AssistantState
import com.heysiri.assistant.data.QuickAnswerCardData
import com.heysiri.assistant.ui.theme.SiriCyan
import com.heysiri.assistant.ui.theme.SiriMagenta
import com.heysiri.assistant.ui.theme.SiriViolet
import com.heysiri.assistant.ui.theme.TextMuted
import com.heysiri.assistant.ui.theme.TextPrimary
import com.heysiri.assistant.ui.theme.TextSecondary

/**
 * Translucent dark bottom assistant overlay inspired by iOS Siri.
 * Displays the live spoken transcript, assistant reply, optional rich answer card,
 * reactive waveform, and glowing iridescent orb.
 */
@Composable
fun SiriBottomOverlay(
    visible: Boolean,
    state: AssistantState,
    audioLevel: Float,
    liveTranscript: String,
    assistantReply: String,
    activeCard: QuickAnswerCardData?,
    onOrbClick: () -> Unit,
    onDismiss: () -> Unit,
    onCardActionClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x8803040A))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xE8131628),
                                    Color(0xF50B0D18),
                                    Color(0xFF06070D)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    SiriCyan.copy(alpha = 0.45f),
                                    SiriViolet.copy(alpha = 0.35f),
                                    SiriMagenta.copy(alpha = 0.4f),
                                    Color.Transparent
                                )
                            ),
                            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { /* consume clicks inside sheet */ }
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    // Handle + Close header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StatusPill(state = state)

                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.22f))
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable(onClick = onDismiss)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss assistant",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Live transcript text
                    AnimatedContent(
                        targetState = liveTranscript.ifBlank {
                            when (state) {
                                AssistantState.LISTENING -> "Listening..."
                                AssistantState.PROCESSING -> "Thinking..."
                                AssistantState.ERROR -> "Tap the orb to try again"
                                else -> "How can I help?"
                            }
                        },
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "live_transcript"
                    ) { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 21.sp,
                                lineHeight = 28.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = if (liveTranscript.isBlank()) TextMuted else TextPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                        )
                    }

                    if (assistantReply.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = assistantReply,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                        )
                    }

                    if (activeCard != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        QuickAnswerCard(
                            card = activeCard,
                            onActionClick = onCardActionClick
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Reactive waveform ribbon
                    VoiceWaveform(
                        state = state,
                        audioLevel = audioLevel,
                        height = 48.dp
                    )

                    // Center glowing orb
                    SiriOrb(
                        state = state,
                        audioLevel = audioLevel,
                        size = 114.dp,
                        onClick = onOrbClick
                    )

                    Text(
                        text = when (state) {
                            AssistantState.LISTENING -> "Tap orb when done speaking"
                            AssistantState.SPEAKING -> "Tap orb to interrupt"
                            AssistantState.PROCESSING -> "Working on it…"
                            else -> "Tap orb to speak again"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun StatusPill(state: AssistantState) {
    val (label, dotColor) = when (state) {
        AssistantState.LISTENING -> "Listening" to SiriCyan
        AssistantState.PROCESSING -> "Thinking" to SiriViolet
        AssistantState.SPEAKING -> "Speaking" to SiriMagenta
        AssistantState.WAKE_LISTENING -> "Standby" to Color(0xFF2CE6B5)
        AssistantState.ERROR -> "Retry" to Color(0xFFFF5E78)
        AssistantState.IDLE -> "Ready" to TextMuted
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary
        )
    }
}
