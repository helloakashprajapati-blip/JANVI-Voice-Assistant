package com.heysiri.assistant.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.heysiri.assistant.data.AssistantState
import com.heysiri.assistant.ui.theme.SiriCyan
import com.heysiri.assistant.ui.theme.SiriMagenta
import com.heysiri.assistant.ui.theme.SiriViolet

/**
 * Compact floating glowing orb button used both in-app and by [com.heysiri.assistant.service.FloatingOverlayService].
 */
@Composable
fun FloatingOrbButton(
    state: AssistantState,
    audioLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .shadow(elevation = 14.dp, shape = CircleShape, spotColor = SiriCyan.copy(alpha = 0.55f))
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xEE181B2E), Color(0xE00A0D18))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        SiriCyan.copy(alpha = 0.7f),
                        SiriViolet.copy(alpha = 0.5f),
                        SiriMagenta.copy(alpha = 0.6f)
                    )
                ),
                shape = CircleShape
            )
    ) {
        SiriOrb(
            state = state,
            audioLevel = audioLevel,
            size = size * 0.92f,
            onClick = onClick
        )
    }
}
