package com.heysiri.assistant.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.heysiri.assistant.data.AssistantState
import com.heysiri.assistant.ui.theme.SiriCoral
import com.heysiri.assistant.ui.theme.SiriCyan
import com.heysiri.assistant.ui.theme.SiriMagenta
import com.heysiri.assistant.ui.theme.SiriMint
import com.heysiri.assistant.ui.theme.SiriViolet
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Multi-ribbon translucent voice waveform that glides across the bottom overlay
 * in sync with microphone amplitude during listening or simulated cadence while speaking.
 */
@Composable
fun VoiceWaveform(
    state: AssistantState,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp
) {
    val infinite = rememberInfiniteTransition(label = "waveform_transition")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveform_phase"
    )

    val targetAmplitude = when (state) {
        AssistantState.LISTENING -> (0.28f + audioLevel * 0.72f).coerceIn(0f, 1f)
        AssistantState.SPEAKING -> (0.35f + audioLevel * 0.65f).coerceIn(0f, 1f)
        AssistantState.PROCESSING -> 0.28f
        AssistantState.WAKE_LISTENING -> (0.10f + audioLevel * 0.25f).coerceIn(0f, 1f)
        AssistantState.ERROR -> 0.14f
        AssistantState.IDLE -> 0.06f
    }

    val amplitude by animateFloatAsState(
        targetValue = targetAmplitude,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 240f),
        label = "waveform_amp"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val midY = size.height / 2f
        val maxAmp = size.height * 0.44f
        val width = size.width

        val waves = listOf(
            WaveConfig(SiriCyan, 2.2f, 1.0f, 0f, 2.6.dp.toPx(), 0.9f),
            WaveConfig(SiriViolet, 2.8f, 0.85f, 1.4f, 2.2.dp.toPx(), 0.75f),
            WaveConfig(SiriMagenta, 3.4f, 0.72f, 2.7f, 2.0.dp.toPx(), 0.75f),
            WaveConfig(SiriMint, 1.8f, 0.55f, 3.9f, 1.6.dp.toPx(), 0.55f),
            WaveConfig(SiriCoral, 4.1f, 0.45f, 5.1f, 1.5.dp.toPx(), 0.5f)
        )

        val steps = 90
        waves.forEach { wave ->
            val path = Path()
            for (i in 0..steps) {
                val progress = i.toFloat() / steps
                val x = progress * width
                // Bell-curve envelope pins edges gracefully to baseline
                val envelope = sin(progress * PI).toFloat().pow(1.6f)
                val yOffset = sin(progress * wave.frequency * 2f * PI + phase + wave.phaseOffset)
                    .toFloat() * maxAmp * amplitude * wave.scale * envelope
                val y = midY + yOffset
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }

            drawPath(
                path = path,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        wave.color.copy(alpha = wave.alpha),
                        Color.White.copy(alpha = wave.alpha * 0.65f),
                        wave.color.copy(alpha = wave.alpha),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = wave.strokeWidth, cap = StrokeCap.Round),
                blendMode = BlendMode.Screen
            )
        }
    }
}

private data class WaveConfig(
    val color: Color,
    val frequency: Float,
    val scale: Float,
    val phaseOffset: Float,
    val strokeWidth: Float,
    val alpha: Float
)
