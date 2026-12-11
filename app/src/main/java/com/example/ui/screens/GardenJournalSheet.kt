package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FlowerStyle
import com.example.model.ParticleStyle
import com.example.ui.theme.LocalWorldStyle
import com.example.ui.theme.MutedLavenderGlow
import com.example.ui.theme.MutedMistText
import com.example.ui.theme.PaleCyanGlow
import com.example.ui.theme.PondCardBorder
import com.example.ui.theme.PondCardSurface
import com.example.ui.theme.SoftLotusPink
import com.example.ui.theme.SoftMistText
import com.example.ui.theme.WarmGoldAccent
import com.example.viewmodel.RippleGardenUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GardenJournalOverlay(
    uiState: RippleGardenUiState,
    onDismiss: () -> Unit,
    onSelectFlowerStyle: (FlowerStyle) -> Unit,
    onSelectParticleStyle: (ParticleStyle) -> Unit
) {
    BackHandler(onBack = onDismiss)

    val progress = uiState.progress
    val settings = uiState.settings
    val totalPetals = progress.totalPetals
    val worldStyle = LocalWorldStyle.current
    val copy = worldStyle.copy

    // Find next upcoming milestone for gentle motivation
    val nextMilestone = remember(totalPetals) {
        val milestones = buildList {
            FlowerStyle.entries.forEach { if (it.unlockPetalsRequired > totalPetals) add(it.unlockPetalsRequired to it.displayName) }
            ParticleStyle.entries.forEach { if (it.unlockPetalsRequired > totalPetals) add(it.unlockPetalsRequired to it.displayName) }
        }
        milestones.minByOrNull { it.first }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA6050E15))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(worldStyle.cardRadius),
            color = worldStyle.cardSurface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, worldStyle.highlightAccent.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {} // swallow taps inside card
                )
                .testTag("garden_journal_sheet")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = copy.journalTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = worldStyle.textPrimary
                        )
                        Text(
                            text = copy.journalSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = worldStyle.textMuted
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = worldStyle.cardSurface,
                        border = BorderStroke(1.dp, worldStyle.cardBorder),
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("journal_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close ${copy.journalTitle}",
                                tint = worldStyle.textPrimary
                            )
                        }
                    }
                }

                // Stats 2x3 grid
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        JournalStatTile(
                            icon = worldStyle.emblemIcon,
                            label = "${copy.unitPlural.replaceFirstChar { it.uppercase() }} Cleared",
                            value = "${progress.completedLevels.size} / 60",
                            accent = worldStyle.primaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                        JournalStatTile(
                            icon = worldStyle.rewardIcon,
                            label = "${copy.rewardUnit} Earned",
                            value = "$totalPetals / 180",
                            accent = worldStyle.highlightAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        JournalStatTile(
                            icon = Icons.Rounded.LocalFireDepartment,
                            label = "Daily Streak",
                            value = if (progress.dailyStreak == 1) "1 day" else "${progress.dailyStreak} days",
                            accent = SoftLotusPink,
                            modifier = Modifier.weight(1f)
                        )
                        JournalStatTile(
                            icon = Icons.Rounded.AutoAwesome,
                            label = "Harmonic Chains",
                            value = "${progress.harmonicBloomsCount}",
                            accent = MutedLavenderGlow,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        JournalStatTile(
                            icon = Icons.Rounded.WbSunny,
                            label = "Daily Rituals",
                            value = "${progress.totalDailyBlooms}",
                            accent = WarmGoldAccent,
                            modifier = Modifier.weight(1f)
                        )
                        JournalStatTile(
                            icon = Icons.Rounded.AllInclusive,
                            label = "Endless Best",
                            value = if (progress.highestEndlessStage > 0) "Stage ${progress.highestEndlessStage}" else "—",
                            accent = PaleCyanGlow,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Next petal milestone bar
                if (nextMilestone != null) {
                    val (targetPetals, unlockName) = nextMilestone
                    val ratio = (totalPetals.toFloat() / targetPetals.coerceAtLeast(1)).coerceIn(0f, 1f)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = PondCardSurface.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, PondCardBorder)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Next unlock: $unlockName",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SoftMistText
                                )
                                Text(
                                    text = "$totalPetals / $targetPetals",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WarmGoldAccent
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = WarmGoldAccent,
                                trackColor = Color(0x28FFFFFF)
                            )
                        }
                    }
                }

                // Flower blossom collection (quick-equip right from Journal)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Blossom Designs (Earned with Petals)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MutedMistText
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FlowerStyle.entries.forEach { style ->
                            val unlocked = totalPetals >= style.unlockPetalsRequired
                            val selected = settings.flowerStyle == style
                            FilterChip(
                                selected = selected,
                                enabled = unlocked,
                                onClick = { onSelectFlowerStyle(style) },
                                leadingIcon = {
                                    when {
                                        selected -> Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                        !unlocked -> Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                                        else -> null
                                    }
                                },
                                label = {
                                    Text(
                                        text = if (unlocked) style.displayName else "${style.displayName} (${style.unlockPetalsRequired})",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SoftLotusPink.copy(alpha = 0.24f),
                                    selectedLabelColor = SoftMistText,
                                    labelColor = MutedMistText
                                )
                            )
                        }
                    }
                }

                // Ambient particle collection
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Pond Motes & Lanterns",
                        style = MaterialTheme.typography.labelLarge,
                        color = MutedMistText
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ParticleStyle.entries.forEach { style ->
                            val unlocked = totalPetals >= style.unlockPetalsRequired
                            val selected = settings.particleStyle == style
                            FilterChip(
                                selected = selected,
                                enabled = unlocked,
                                onClick = { onSelectParticleStyle(style) },
                                leadingIcon = {
                                    when {
                                        selected -> Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                        !unlocked -> Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                                        else -> null
                                    }
                                },
                                label = {
                                    Text(
                                        text = if (unlocked) style.displayName else "${style.displayName} (${style.unlockPetalsRequired})",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PaleCyanGlow.copy(alpha = 0.24f),
                                    selectedLabelColor = SoftMistText,
                                    labelColor = MutedMistText
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = PondCardSurface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, PondCardBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(accent.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    color = SoftMistText
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedMistText
                )
            }
        }
    }
}
