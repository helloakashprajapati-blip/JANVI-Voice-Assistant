package com.heysiri.assistant.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.heysiri.assistant.data.AnswerCardType
import com.heysiri.assistant.data.QuickAnswerCardData
import com.heysiri.assistant.ui.theme.SiriAmber
import com.heysiri.assistant.ui.theme.SiriCyan
import com.heysiri.assistant.ui.theme.SiriError
import com.heysiri.assistant.ui.theme.SiriMagenta
import com.heysiri.assistant.ui.theme.SiriMint
import com.heysiri.assistant.ui.theme.SiriViolet
import com.heysiri.assistant.ui.theme.TextPrimary
import com.heysiri.assistant.ui.theme.TextSecondary

/**
 * Rich frosted card rendered for action confirmations, Q&A answers, and web search results.
 */
@Composable
fun QuickAnswerCard(
    card: QuickAnswerCardData,
    onActionClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val (icon, accentColor) = resolveIconAndAccent(card)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xD9191D33),
                        Color(0xCC111424)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.14f)
                    )
                ),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.18f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = card.title,
                    tint = accentColor,
                    modifier = Modifier.size(21.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = card.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            card.badge?.let { badge ->
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.18f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (card.actionLabel != null && card.actionUrl != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(SiriCyan.copy(alpha = 0.25f), SiriViolet.copy(alpha = 0.25f))
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = SiriCyan.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onActionClick(card.actionUrl) }
                    .padding(vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = SiriCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = card.actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private fun resolveIconAndAccent(card: QuickAnswerCardData): Pair<ImageVector, Color> =
    when (card.type) {
        AnswerCardType.APP_LAUNCH -> Icons.Rounded.Launch to SiriCyan
        AnswerCardType.PHONE_CALL -> Icons.Rounded.Call to SiriMint
        AnswerCardType.FLASHLIGHT -> {
            if (card.isEnabled == true) Icons.Rounded.FlashlightOn to SiriAmber
            else Icons.Rounded.FlashlightOff to TextSecondary
        }
        AnswerCardType.SETTINGS_PANEL -> Icons.Rounded.Settings to SiriViolet
        AnswerCardType.VOLUME -> Icons.Rounded.VolumeUp to SiriCyan
        AnswerCardType.ALARM -> Icons.Rounded.Alarm to SiriAmber
        AnswerCardType.TIMER -> Icons.Rounded.Timer to SiriMagenta
        AnswerCardType.WEB_SEARCH -> Icons.Rounded.Search to SiriCyan
        AnswerCardType.QUICK_ANSWER -> Icons.Rounded.AutoAwesome to SiriViolet
        AnswerCardType.BATTERY -> {
            if (card.isEnabled == true) Icons.Rounded.BatteryChargingFull to SiriMint
            else Icons.Rounded.BatteryStd to SiriAmber
        }
        AnswerCardType.TIME_DATE -> Icons.Rounded.Schedule to SiriCyan
        AnswerCardType.ERROR -> Icons.Rounded.ErrorOutline to SiriError
    }
