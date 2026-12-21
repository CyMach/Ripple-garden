package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.multiplayer.BarSlotInfo
import com.example.multiplayer.MultiplayerBarPalette
import com.example.multiplayer.MutualAchievement
import com.example.multiplayer.PlayerProfileSummary
import com.example.ui.theme.LocalWorldStyle

@Composable
fun PlayerProfileScreen(
    profile: PlayerProfileSummary?,
    barSlots: List<BarSlotInfo>,
    achievements: List<MutualAchievement>,
    statusBanner: String? = null,
    onBack: () -> Unit,
    onRequestPlayTogether: (peerId: String, displayName: String) -> Unit,
    onBlockAccount: (peerId: String, displayName: String) -> Unit
) {
    BackHandler(onBack = onBack)
    val style = LocalWorldStyle.current
    var showBlockConfirm by remember { mutableStateOf(false) }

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("mp_profile_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.btn_back),
                        tint = style.textPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.mp_profile_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = style.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (statusBanner != null) {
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
                        text = statusBanner,
                        style = MaterialTheme.typography.bodyMedium,
                        color = style.textPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            if (profile == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Loading player profile…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = style.textMuted
                    )
                }
            } else {
                val ownedBarIndex = (profile.assignedBarIndex ?: 0).coerceIn(0, (barSlots.size - 1).coerceAtLeast(0))
                val ownedSlot = barSlots.getOrNull(ownedBarIndex)
                val barColor = MultiplayerBarPalette.colorForBar(ownedBarIndex)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .widthIn(max = 600.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Hero profile header
                    item(key = "hero") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = style.cardSurface,
                            border = BorderStroke(1.dp, barColor.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .background(barColor.copy(alpha = 0.25f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = profile.displayName.take(1).uppercase(),
                                        style = MaterialTheme.typography.displayMedium,
                                        color = style.textPrimary
                                    )
                                }
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = style.textPrimary
                                )
                                Text(
                                    text = "${profile.totalCoopSessions} shared games • ${profile.totalSharedMinutes} min in harmony",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = style.textMuted
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Button(
                                    onClick = { onRequestPlayTogether(profile.peerId, profile.displayName) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = style.ctaContainer,
                                        contentColor = style.ctaContent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("mp_profile_invite_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.mp_btn_invite_play),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }

                                OutlinedButton(
                                    onClick = { showBlockConfirm = true },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color(0xFFE07A7A).copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("mp_profile_block_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = null,
                                        tint = Color(0xFFF29C9C),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.mp_btn_block),
                                        color = Color(0xFFF29C9C),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }

                    // Dynamic Musical Bar & Reverse Recency Strip
                    item(key = "dynamic_bar") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = style.cardSurface,
                            border = BorderStroke(1.dp, style.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = barColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.mp_owned_bar_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = style.textPrimary
                                        )
                                        Text(
                                            text = stringResource(R.string.mp_owned_bar_subtitle),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = style.textMuted
                                        )
                                    }
                                }

                                ownedSlot?.let { slot ->
                                    Text(
                                        text = "${slot.label} • ${slot.instrumentLabel}",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = barColor
                                    )
                                }

                                // Deterministic bar strip showing owned bar slot
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    barSlots.forEach { slot ->
                                        val isOwned = slot.barIndex == ownedBarIndex
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(if (isOwned) 34.dp else 22.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (isOwned) slot.color
                                                    else slot.color.copy(alpha = 0.2f)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${slot.barIndex + 1}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isOwned) Color(0xFF0A1622) else style.textMuted
                                            )
                                        }
                                    }
                                }

                                if (profile.barRecency.isNotEmpty()) {
                                    val recencySummary = profile.barRecency
                                        .sortedByDescending { it.lastPlayedEpochMs }
                                        .take(4)
                                        .mapIndexed { idx, rec -> "#${idx + 1}: Bar ${rec.barIndex + 1}" }
                                        .joinToString("  →  ")
                                    Text(
                                        text = "Recent order: $recencySummary",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = style.textMuted
                                    )
                                }
                            }
                        }
                    }

                    // Mutual Achievements header
                    item(key = "achievements_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = style.highlightAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.mp_mutual_achievements_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = style.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.mp_mutual_achievements_subtitle),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = style.textMuted
                                )
                            }
                        }
                    }

                    items(achievements, key = { it.id }) { ach ->
                        MutualAchievementCard(achievement = ach)
                    }

                    item { Spacer(modifier = Modifier.height(20.dp)) }
                }
            }
        }
    }

    if (showBlockConfirm && profile != null) {
        AlertDialog(
            onDismissRequest = { showBlockConfirm = false },
            title = { Text(stringResource(R.string.mp_block_confirm_title, profile.displayName)) },
            text = { Text(stringResource(R.string.mp_block_confirm_body, profile.displayName)) },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockConfirm = false
                        onBlockAccount(profile.peerId, profile.displayName)
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD65A5A),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("mp_confirm_block_button")
                ) {
                    Text(stringResource(R.string.mp_btn_confirm_block))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirm = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }
}

@Composable
private fun MutualAchievementCard(achievement: MutualAchievement) {
    val style = LocalWorldStyle.current
    val accent = if (achievement.unlocked) style.highlightAccent else style.primaryAccent
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = style.cardSurface,
        border = BorderStroke(
            1.dp,
            if (achievement.unlocked) style.highlightAccent.copy(alpha = 0.6f) else style.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mp_achievement_${achievement.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (achievement.unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = achievement.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = style.textPrimary
                    )
                    Text(
                        text = achievement.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = style.textMuted
                    )
                }
                Text(
                    text = "${achievement.progressCurrent}/${achievement.progressTarget}",
                    style = MaterialTheme.typography.labelLarge,
                    color = accent
                )
            }

            LinearProgressIndicator(
                progress = { achievement.progressFraction },
                color = accent,
                trackColor = Color.White.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            // Individual contribution split row (both players' credits)
            val totalContrib = (achievement.selfContributionValue + achievement.partnerContributionValue).coerceAtLeast(1)
            val selfWeight = achievement.selfContributionValue.toFloat() / totalContrib
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = achievement.selfContributionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = style.primaryAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = achievement.partnerContributionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = style.secondaryAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (achievement.selfContributionValue > 0 || achievement.partnerContributionValue > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .weight(selfWeight.coerceAtLeast(0.05f))
                            .fillMaxSize()
                            .background(style.primaryAccent)
                    )
                    Box(
                        modifier = Modifier
                            .weight((1f - selfWeight).coerceAtLeast(0.05f))
                            .fillMaxSize()
                            .background(style.secondaryAccent)
                    )
                }
            }
        }
    }
}
