package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.multiplayer.BlockedPeerEntity
import com.example.multiplayer.MultiplayerBarPalette
import com.example.multiplayer.MultiplayerUiState
import com.example.multiplayer.NearbyConnectionsManager
import com.example.multiplayer.NearbyPeer
import com.example.multiplayer.PendingGameInvite
import com.example.multiplayer.PlayerProfileSummary
import com.example.ui.theme.LocalWorldStyle

@Composable
fun MultiplayerHubScreen(
    mpState: MultiplayerUiState,
    onBack: () -> Unit,
    onPermissionsUpdated: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onAddManualPlayer: (String) -> Unit,
    onAddNearbyPlayer: (NearbyPeer) -> Unit,
    onOpenProfile: (String) -> Unit,
    onDeletePlayer: (String) -> Unit,
    onAcceptInvite: (PendingGameInvite) -> Unit,
    onDeclineInvite: (PendingGameInvite) -> Unit,
    onUnblockPlayer: (String) -> Unit,
    onStartSharedSession: () -> Unit
) {
    BackHandler(onBack = onBack)
    val style = LocalWorldStyle.current

    var showAddDialog by remember { mutableStateOf(false) }
    var newPlayerName by remember { mutableStateOf("") }
    var pendingDeletePlayer by remember { mutableStateOf<PlayerProfileSummary?>(null) }
    var showBlockedSection by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        onPermissionsUpdated()
        if (results.values.all { it }) {
            onStartScan()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0E2030), Color(0xFF0A1725), Color(0xFF07111C))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("mp_hub_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.btn_back),
                        tint = style.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.mp_hub_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = style.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.mp_hub_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = style.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = style.cardSurface,
                    border = BorderStroke(1.dp, style.highlightAccent.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = style.highlightAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        val activeCount = (mpState.nearbyPeers.size + 1).coerceAtMost(mpState.maxPlayersForWorld)
                        Text(
                            text = stringResource(
                                R.string.mp_bars_capacity_format,
                                activeCount,
                                mpState.maxPlayersForWorld
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = style.textPrimary
                        )
                    }
                }
            }

            AnimatedVisibility(visible = mpState.statusBanner != null) {
                mpState.statusBanner?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = style.primaryAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, style.primaryAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 580.dp)
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = style.textPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Permission prompt card if Nearby permissions aren't granted yet
                if (!mpState.hasPermissions) {
                    item(key = "permissions_card") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = style.cardSurface,
                            border = BorderStroke(1.dp, style.highlightAccent.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.WifiTethering,
                                        contentDescription = null,
                                        tint = style.highlightAccent
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.mp_permissions_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = style.textPrimary
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.mp_permissions_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = style.textMuted
                                )
                                Button(
                                    onClick = {
                                        permissionLauncher.launch(NearbyConnectionsManager.requiredPermissions())
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("mp_grant_permissions_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = style.ctaContainer,
                                        contentColor = style.ctaContent
                                    )
                                ) {
                                    Text(text = stringResource(R.string.mp_btn_grant_permissions))
                                }
                            }
                        }
                    }
                }

                // Primary Action Controls (Scan + Add Player + Launch Ensemble)
                item(key = "primary_actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!mpState.hasPermissions) {
                                    permissionLauncher.launch(NearbyConnectionsManager.requiredPermissions())
                                } else if (mpState.isScanning) {
                                    onStopScan()
                                } else {
                                    onStartScan()
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (mpState.isScanning) {
                                    style.secondaryAccent.copy(alpha = 0.25f)
                                } else {
                                    style.ctaContainer
                                },
                                contentColor = if (mpState.isScanning) style.textPrimary else style.ctaContent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("mp_scan_button")
                        ) {
                            Icon(
                                imageVector = if (mpState.isScanning) Icons.Rounded.Stop else Icons.Rounded.Radar,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (mpState.isScanning) R.string.mp_btn_stop_scan else R.string.mp_btn_scan
                                ),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        OutlinedButton(
                            onClick = { showAddDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, style.cardBorder),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("mp_add_player_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = null,
                                tint = style.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.mp_add_player),
                                color = style.textPrimary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        onClick = onStartSharedSession,
                        shape = RoundedCornerShape(18.dp),
                        color = style.cardSurface,
                        border = BorderStroke(1.dp, style.highlightAccent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mp_start_session_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(style.highlightAccent.copy(alpha = 0.18f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = style.highlightAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enter Shared Pond",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = style.textPrimary
                                )
                                Text(
                                    text = "${mpState.activeWorld.displayName} • ${mpState.maxPlayersForWorld} deterministic bars ready",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = style.textMuted
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = style.textMuted
                            )
                        }
                    }
                }

                // Incoming Invites
                if (mpState.incomingInvites.isNotEmpty()) {
                    item(key = "invites_header") {
                        SectionLabel(
                            text = stringResource(R.string.mp_requests_section),
                            accent = style.highlightAccent
                        )
                    }
                    items(mpState.incomingInvites, key = { "invite_${it.inviteId}" }) { invite ->
                        IncomingInviteCard(
                            invite = invite,
                            onAccept = { onAcceptInvite(invite) },
                            onDecline = { onDeclineInvite(invite) }
                        )
                    }
                }

                // Nearby Discovered Players
                item(key = "nearby_header") {
                    SectionLabel(
                        text = "${stringResource(R.string.mp_nearby_section)} (${mpState.nearbyPeers.size})",
                        accent = style.primaryAccent
                    )
                }
                if (mpState.nearbyPeers.isEmpty()) {
                    item(key = "nearby_empty") {
                        EmptyHintCard(text = stringResource(R.string.mp_empty_nearby))
                    }
                } else {
                    items(mpState.nearbyPeers, key = { "nearby_${it.endpointId}" }) { peer ->
                        NearbyPeerRow(
                            peer = peer,
                            onAddAndConnect = { onAddNearbyPlayer(peer) }
                        )
                    }
                }

                // Saved Players Roster
                item(key = "roster_header") {
                    SectionLabel(
                        text = "${stringResource(R.string.mp_roster_section)} (${mpState.savedPlayers.size})",
                        accent = style.secondaryAccent
                    )
                }
                if (mpState.savedPlayers.isEmpty()) {
                    item(key = "roster_empty") {
                        EmptyHintCard(text = stringResource(R.string.mp_empty_roster))
                    }
                } else {
                    items(mpState.savedPlayers, key = { "player_${it.peerId}" }) { player ->
                        SavedPlayerCard(
                            player = player,
                            onClick = { onOpenProfile(player.peerId) },
                            onDelete = { pendingDeletePlayer = player }
                        )
                    }
                }

                // Blocked Accounts collapsible section
                if (mpState.blockedPeers.isNotEmpty()) {
                    item(key = "blocked_toggle") {
                        Surface(
                            onClick = { showBlockedSection = !showBlockedSection },
                            shape = RoundedCornerShape(14.dp),
                            color = style.cardSurface.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, style.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mp_blocked_section_toggle")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = style.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${stringResource(R.string.mp_blocked_section)} (${mpState.blockedPeers.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = style.textMuted,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (showBlockedSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = style.textMuted
                                )
                            }
                        }
                    }
                    if (showBlockedSection) {
                        items(mpState.blockedPeers, key = { "blocked_${it.peerId}" }) { blocked ->
                            BlockedPeerRow(
                                blocked = blocked,
                                onUnblock = { onUnblockPlayer(blocked.peerId) }
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(20.dp)) }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.mp_add_player)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Add a friend to track their dynamic musical bar and mutual achievements locally.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = newPlayerName,
                        onValueChange = { newPlayerName = it },
                        singleLine = true,
                        label = { Text("Player name") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mp_add_player_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddManualPlayer(newPlayerName)
                        newPlayerName = ""
                        showAddDialog = false
                    },
                    modifier = Modifier.testTag("mp_confirm_add_player_button")
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }

    pendingDeletePlayer?.let { player ->
        AlertDialog(
            onDismissRequest = { pendingDeletePlayer = null },
            title = { Text(stringResource(R.string.mp_delete_confirm_title)) },
            text = { Text(stringResource(R.string.mp_delete_confirm_body, player.displayName)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlayer(player.peerId)
                        pendingDeletePlayer = null
                    },
                    modifier = Modifier.testTag("mp_confirm_delete_player_button")
                ) {
                    Text(stringResource(R.string.mp_btn_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePlayer = null }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String, accent: Color) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = accent,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
    )
}

@Composable
private fun EmptyHintCard(text: String) {
    val style = LocalWorldStyle.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = style.cardSurface.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, style.cardBorder.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Groups,
                contentDescription = null,
                tint = style.textMuted.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = style.textMuted
            )
        }
    }
}

@Composable
private fun IncomingInviteCard(
    invite: PendingGameInvite,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val style = LocalWorldStyle.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = style.highlightAccent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, style.highlightAccent.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mp_invite_card_${invite.fromPeerId}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "${invite.fromDisplayName} invited you to play",
                style = MaterialTheme.typography.titleMedium,
                color = style.textPrimary
            )
            Text(
                text = "${invite.gameWorld.displayName} • ${invite.theme.displayName}",
                style = MaterialTheme.typography.bodyMedium,
                color = style.textMuted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onAccept,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = style.ctaContainer,
                        contentColor = style.ctaContent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("mp_invite_accept_${invite.fromPeerId}")
                ) {
                    Text(stringResource(R.string.mp_btn_accept))
                }
                OutlinedButton(
                    onClick = onDecline,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("mp_invite_decline_${invite.fromPeerId}")
                ) {
                    Text(stringResource(R.string.mp_btn_decline), color = style.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun NearbyPeerRow(
    peer: NearbyPeer,
    onAddAndConnect: () -> Unit
) {
    val style = LocalWorldStyle.current
    Surface(
        onClick = onAddAndConnect,
        shape = RoundedCornerShape(16.dp),
        color = style.cardSurface,
        border = BorderStroke(1.dp, style.primaryAccent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mp_nearby_peer_${peer.peerId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(style.primaryAccent.copy(alpha = 0.22f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = peer.displayName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = style.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = peer.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = style.textPrimary
                )
                Text(
                    text = "Nearby via Google Play Services",
                    style = MaterialTheme.typography.labelMedium,
                    color = style.primaryAccent
                )
            }
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add nearby player",
                tint = style.primaryAccent
            )
        }
    }
}

@Composable
private fun SavedPlayerCard(
    player: PlayerProfileSummary,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val style = LocalWorldStyle.current
    val barColor = MultiplayerBarPalette.colorForBar(
        player.assignedBarIndex ?: (player.peerId.hashCode().and(Int.MAX_VALUE))
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = style.cardSurface,
        border = BorderStroke(
            1.dp,
            if (player.isOnlineNearby) style.primaryAccent.copy(alpha = 0.55f) else style.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("mp_player_card_${player.peerId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(barColor.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = player.displayName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = style.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = player.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = style.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val statusText = when {
                    player.isConnectedInSession -> "In session"
                    player.isOnlineNearby -> "Nearby • Ready"
                    player.totalCoopSessions > 0 -> "${player.totalCoopSessions} shared games • ${player.totalSharedMinutes} min"
                    else -> "Tap to view profile & achievements"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (player.isOnlineNearby) style.primaryAccent else style.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("mp_delete_player_${player.peerId}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.mp_delete_player),
                    tint = style.textMuted
                )
            }
        }
    }
}

@Composable
private fun BlockedPeerRow(
    blocked: BlockedPeerEntity,
    onUnblock: () -> Unit
) {
    val style = LocalWorldStyle.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = style.cardSurface.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, style.cardBorder.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = blocked.displayName,
                style = MaterialTheme.typography.bodyLarge,
                color = style.textMuted,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onUnblock,
                modifier = Modifier.testTag("mp_unblock_${blocked.peerId}")
            ) {
                Text(text = stringResource(R.string.mp_btn_unblock), color = style.primaryAccent)
            }
        }
    }
}
