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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.heysiri.assistant.data.PermissionStatus
import com.heysiri.assistant.ui.theme.SiriCyan
import com.heysiri.assistant.ui.theme.SiriMint
import com.heysiri.assistant.ui.theme.TextMuted
import com.heysiri.assistant.ui.theme.TextPrimary
import com.heysiri.assistant.ui.theme.TextSecondary

/**
 * Compact checklist card showing runtime & special permission states with one-tap grant buttons.
 */
@Composable
fun PermissionCard(
    status: PermissionStatus,
    onRequestRuntimePermissions: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xD9111426))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Text(
                    text = "Permissions",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Grant access for voice, calls, flashlight & overlay",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        PermissionRow("Microphone (STT & wake word)", status.recordAudio, onRequestRuntimePermissions)
        PermissionRow("Camera (Flashlight toggle)", status.camera, onRequestRuntimePermissions)
        PermissionRow("Phone Calls (Direct dialing)", status.callPhone, onRequestRuntimePermissions)
        PermissionRow("Contacts (\"Call Mom\" lookup)", status.readContacts, onRequestRuntimePermissions)
        PermissionRow("Notifications (Foreground service)", status.postNotifications, onRequestRuntimePermissions)
        PermissionRow("Display Over Other Apps (Floating orb)", status.overlayWindow, onRequestOverlayPermission)

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SiriCyan.copy(alpha = 0.2f))
                    .border(1.dp, SiriCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onRequestRuntimePermissions)
                    .padding(vertical = 10.dp)
            ) {
                Text(
                    text = "Grant Permissions",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!status.overlayWindow) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onRequestOverlayPermission)
                        .padding(vertical = 10.dp)
                ) {
                    Text(
                        text = "Allow Overlay",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = !granted, onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (granted) SiriMint else TextMuted,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (granted) TextPrimary else TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (granted) "Allowed" else "Tap",
            style = MaterialTheme.typography.labelSmall,
            color = if (granted) SiriMint else SiriCyan
        )
    }
}
