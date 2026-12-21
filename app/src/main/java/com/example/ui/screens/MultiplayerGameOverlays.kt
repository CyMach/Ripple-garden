package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.multiplayer.ActiveMultiplayerSession
import com.example.multiplayer.ConnectionIssueAlert
import com.example.multiplayer.LinkHealth
import com.example.multiplayer.MultiplayerBarPalette
import com.example.ui.theme.LocalWorldStyle

/**
 * Compact live musical bar indicator shown during Multiplayer mode so every player sees
 * their owned bar slot, active beat sweep, and peer link health without obscuring the water.
 */
@Composable
fun MultiplayerEnsembleBarHud(
    session: ActiveMultiplayerSession,
    modifier: Modifier = Modifier
) {
    val style = LocalWorldStyle.current
    val ownerByBar = session.peers.values.associateBy { it.assignedBarIndex }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = style.cardSurface.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, style.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("mp_ensemble_hud")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        R.string.mp_session_badge_format,
                        session.activePlayerCount,
                        session.maxPlayers
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = style.textPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    session.orderedPeers.take(4).forEach { peer ->
                        val dotColor = when (peer.linkHealth) {
                            LinkHealth.GOOD -> Color(0xFF7BE0A8)
                            LinkHealth.DEGRADED -> Color(0xFFF3D28F)
                            LinkHealth.POOR, LinkHealth.DISCONNECTED -> Color(0xFFF28B82)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(dotColor, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (peer.isLocalSelf) "You" else peer.displayName.take(6),
                                style = MaterialTheme.typography.labelMedium,
                                color = style.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (barIdx in 0 until session.maxPlayers) {
                    val owner = ownerByBar[barIdx]
                    val isActiveBeat = session.activeBeatBarIndex == barIdx
                    val baseColor = MultiplayerBarPalette.colorForBar(barIdx)
                    val bgColor = when {
                        owner != null && isActiveBeat -> baseColor
                        owner != null -> baseColor.copy(alpha = 0.58f)
                        isActiveBeat -> baseColor.copy(alpha = 0.35f)
                        else -> Color.White.copy(alpha = 0.10f)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(if (isActiveBeat) 22.dp else 18.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(bgColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                owner?.isLocalSelf == true -> "★"
                                owner != null -> owner.displayName.take(1).uppercase()
                                else -> "${barIdx + 1}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (owner != null) Color(0xFF0A1725) else style.textMuted.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Serene prompt warning users when transmission degrades between either pair of devices.
 */
@Composable
fun MultiplayerConnectionAlertBanner(
    alert: ConnectionIssueAlert,
    onRetry: () -> Unit,
    onWait: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xEE2B1B1D),
        border = BorderStroke(1.dp, Color(0xFFF28B82).copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("mp_connection_alert_banner")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = null,
                    tint = Color(0xFFF28B82),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.mp_link_warning_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFFFE5E5)
                )
            }
            Text(
                text = alert.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFF6D2D2)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFF28B82),
                        contentColor = Color(0xFF230C0E)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("mp_alert_retry_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.mp_btn_retry_sync))
                }
                OutlinedButton(
                    onClick = onWait,
                    border = BorderStroke(1.dp, Color(0x66FFFFFF)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("mp_alert_wait_button")
                ) {
                    Text(stringResource(R.string.mp_btn_keep_waiting), color = Color.White)
                }
                OutlinedButton(
                    onClick = onLeave,
                    border = BorderStroke(1.dp, Color(0x66FFFFFF)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("mp_alert_leave_button")
                ) {
                    Text(stringResource(R.string.mp_btn_leave_session), color = Color(0xFFFFCACA))
                }
            }
        }
    }
}
