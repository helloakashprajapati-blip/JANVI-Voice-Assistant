package com.heysiri.assistant.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.heysiri.assistant.data.AssistantState
import com.heysiri.assistant.ui.theme.SiriBlue
import com.heysiri.assistant.ui.theme.SiriCoral
import com.heysiri.assistant.ui.theme.SiriCyan
import com.heysiri.assistant.ui.theme.SiriError
import com.heysiri.assistant.ui.theme.SiriMagenta
import com.heysiri.assistant.ui.theme.SiriMint
import com.heysiri.assistant.ui.theme.SiriViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Multi-layer glowing iridescent orb rendered on Jetpack Compose [Canvas].
 * Reacts smoothly to [audioLevel] (0f..1f) and [state] transitions.
 */
@Composable
fun SiriOrb(
    state: AssistantState,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    size: Dp = 128.dp,
    onClick: (() -> Unit)? = null
) {
    val infinite = rememberInfiniteTransition(label = "siri_orb_transition")

    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_rotation"
    )

    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase"
    )

    val breathe by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breathe"
    )

    val smoothedAudio by animateFloatAsState(
        targetValue = when (state) {
            AssistantState.LISTENING -> audioLevel.coerceIn(0.12f, 1f)
            AssistantState.SPEAKING -> audioLevel.coerceIn(0.2f, 1f)
            AssistantState.PROCESSING -> 0.45f
            AssistantState.WAKE_LISTENING -> 0.08f + audioLevel * 0.25f
            AssistantState.ERROR -> 0.25f
            AssistantState.IDLE -> 0.04f
        },
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 260f),
        label = "smoothed_audio"
    )

    val speedMultiplier = when (state) {
        AssistantState.PROCESSING -> 2.4f
        AssistantState.LISTENING -> 1.8f
        AssistantState.SPEAKING -> 1.6f
        AssistantState.WAKE_LISTENING -> 1.15f
        AssistantState.ERROR -> 0.7f
        AssistantState.IDLE -> 0.65f
    }

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                val scale = when (state) {
                    AssistantState.LISTENING, AssistantState.SPEAKING ->
                        0.96f + smoothedAudio * 0.16f
                    AssistantState.PROCESSING -> breathe * 1.03f
                    AssistantState.WAKE_LISTENING -> breathe
                    else -> 0.98f + (breathe - 0.94f) * 0.35f
                }
                scaleX = scale
                scaleY = scale
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .then(clickableModifier)
    ) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val baseRadius = this.size.minDimension * 0.34f
        val energy = smoothedAudio
        val effectiveRot = rotation * speedMultiplier

        // 1. Soft outer ambient halo
        val haloColor1 = when (state) {
            AssistantState.ERROR -> SiriError
            AssistantState.PROCESSING -> SiriViolet
            else -> SiriCyan
        }
        val haloColor2 = when (state) {
            AssistantState.ERROR -> SiriCoral
            else -> SiriMagenta
        }

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    haloColor1.copy(alpha = 0.42f + energy * 0.25f),
                    haloColor2.copy(alpha = 0.22f + energy * 0.18f),
                    Color.Transparent
                ),
                center = center,
                radius = baseRadius * (1.85f + energy * 0.45f)
            ),
            radius = baseRadius * (1.85f + energy * 0.45f),
            center = center
        )

        // 2. Pulsing outer ring for active listening / wake monitoring
        if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING || state == AssistantState.WAKE_LISTENING) {
            val ringRadius = baseRadius * (1.16f + energy * 0.42f + sin(phase) * 0.05f)
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(SiriCyan, SiriViolet, SiriMagenta, SiriCoral, SiriCyan),
                    center = center
                ),
                radius = ringRadius,
                center = center,
                alpha = if (state == AssistantState.WAKE_LISTENING) 0.28f else 0.55f,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }

        // 3. Dark obsidian sphere body so inner ribbons glow intensely
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF1A1538), Color(0xFF0A0C1B)),
                center = center,
                radius = baseRadius
            ),
            radius = baseRadius,
            center = center
        )

        // 4. Layered organic swirling ribbons (screen-blended for silky luminescence)
        if (state == AssistantState.ERROR) {
            drawSwirlPetal(center, baseRadius, effectiveRot, phase, energy, SiriError, SiriCoral, 0.85f)
            drawSwirlPetal(center, baseRadius, -effectiveRot * 0.8f, phase + 1.2f, energy, SiriCoral, SiriMagenta, 0.65f)
        } else {
            drawSwirlPetal(center, baseRadius, effectiveRot, phase, energy, SiriCyan, SiriBlue, 0.85f)
            drawSwirlPetal(center, baseRadius, effectiveRot + 120f, phase + 2.0f, energy, SiriMagenta, SiriViolet, 0.82f)
            drawSwirlPetal(center, baseRadius, -effectiveRot + 240f, phase + 4.1f, energy, SiriMint, SiriCyan, 0.68f)
            drawSwirlPetal(center, baseRadius, -effectiveRot * 1.15f + 60f, phase + 1.1f, energy, SiriCoral, SiriMagenta, 0.62f)
        }

        // 5. Specular rim ring
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.65f),
                    SiriCyan.copy(alpha = 0.45f),
                    SiriMagenta.copy(alpha = 0.45f),
                    Color.White.copy(alpha = 0.2f)
                ),
                start = Offset(center.x - baseRadius, center.y - baseRadius),
                end = Offset(center.x + baseRadius, center.y + baseRadius)
            ),
            radius = baseRadius * (1.0f + energy * 0.08f),
            center = center,
            style = Stroke(width = 1.6.dp.toPx())
        )

        // 6. Luminous center core
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.92f),
                    Color(0xFFD6F7FF).copy(alpha = 0.5f + energy * 0.25f),
                    Color.Transparent
                ),
                center = center,
                radius = baseRadius * (0.48f + energy * 0.2f)
            ),
            radius = baseRadius * (0.48f + energy * 0.2f),
            center = center,
            blendMode = BlendMode.Screen
        )
    }
}

private fun DrawScope.drawSwirlPetal(
    center: Offset,
    radius: Float,
    angleDegrees: Float,
    phase: Float,
    energy: Float,
    colorStart: Color,
    colorEnd: Color,
    alpha: Float
) {
    rotate(degrees = angleDegrees, pivot = center) {
        val path = Path()
        val steps = 48
        val deform = 0.14f + energy * 0.2f
        val rx = radius * (0.86f + energy * 0.14f)
        val ry = radius * (0.62f + energy * 0.12f)

        for (i in 0..steps) {
            val theta = (i.toFloat() / steps) * (2f * PI).toFloat()
            val wobble = 1f + sin(theta * 3f + phase) * deform * 0.5f +
                cos(theta * 2f - phase * 1.3f) * deform * 0.45f
            val x = center.x + cos(theta) * rx * wobble
            val y = center.y + sin(theta) * ry * wobble
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()

        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(
                    colorStart.copy(alpha = alpha),
                    colorEnd.copy(alpha = alpha * 0.55f),
                    Color.White.copy(alpha = alpha * 0.28f)
                ),
                start = Offset(center.x - rx, center.y - ry),
                end = Offset(center.x + rx, center.y + ry)
            ),
            blendMode = BlendMode.Screen
        )
    }
}
