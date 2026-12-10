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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LevelCatalog
import com.example.model.LevelDefinition
import com.example.model.PondTheme
import com.example.ui.theme.MutedLavenderGlow
import com.example.ui.theme.MutedMistText
import com.example.ui.theme.PaleCyanGlow
import com.example.ui.theme.PondCardBorder
import com.example.ui.theme.PondCardSurface
import com.example.ui.theme.SoftLotusPink
import com.example.ui.theme.SoftMistText
import com.example.ui.theme.WarmGoldAccent
import com.example.viewmodel.RippleGardenUiState

@Immutable
private data class ChapterSpec(
    val key: String,
    val title: String,
    val subtitle: String,
    val levels: List<LevelDefinition>,
    val accent: Color,
    val isFreeChapter: Boolean
)

@Composable
fun LevelSelectScreen(
    uiState: RippleGardenUiState,
    onBack: () -> Unit,
    onSelectLevel: (Int) -> Unit,
    onOpenStore: () -> Unit,
    onOpenJournal: () -> Unit
) {
    BackHandler(onBack = onBack)

    val chapters = remember {
        listOf(
            ChapterSpec(
                key = "MORNING",
                title = PondTheme.MORNING.displayName,
                subtitle = PondTheme.MORNING.subtitle,
                levels = LevelCatalog.levels.filter { it.id in 1..10 },
                accent = WarmGoldAccent,
                isFreeChapter = true
            ),
            ChapterSpec(
                key = "TWILIGHT",
                title = PondTheme.TWILIGHT.displayName,
                subtitle = PondTheme.TWILIGHT.subtitle,
                levels = LevelCatalog.levels.filter { it.id in 11..20 },
                accent = MutedLavenderGlow,
                isFreeChapter = false
            ),
            ChapterSpec(
                key = "MOONLIT",
                title = PondTheme.MOONLIT.displayName,
                subtitle = PondTheme.MOONLIT.subtitle,
                levels = LevelCatalog.levels.filter { it.id in 21..30 },
                accent = PaleCyanGlow,
                isFreeChapter = false
            ),
            ChapterSpec(
                key = "SANCTUARY",
                title = "Starlight Sanctuary",
                subtitle = "Golden resonance bells & synchronized echo waves",
                levels = LevelCatalog.levels.filter { it.id in 31..45 },
                accent = SoftLotusPink,
                isFreeChapter = false
            ),
            ChapterSpec(
                key = "LANTERNS",
                title = "Whispering Lanterns",
                subtitle = "Swirling eddies, orbital arcs & grand zen ponds",
                levels = LevelCatalog.levels.filter { it.id in 46..60 },
                accent = WarmGoldAccent,
                isFreeChapter = false
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF173342),
                        Color(0xFF0E212E),
                        Color(0xFF08141E)
                    )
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
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = PondCardSurface,
                    border = BorderStroke(1.dp, PondCardBorder),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("level_select_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.btn_back),
                            tint = SoftMistText
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.btn_puzzle_garden),
                        style = MaterialTheme.typography.headlineMedium,
                        color = SoftMistText
                    )
                    Text(
                        text = "${uiState.progress.completedLevels.size} of 60 ponds complete",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedMistText
                    )
                }

                Surface(
                    onClick = onOpenJournal,
                    shape = CircleShape,
                    color = PondCardSurface,
                    border = BorderStroke(1.dp, WarmGoldAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("level_select_journal_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFlorist,
                            contentDescription = "Open Garden Journal",
                            tint = WarmGoldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${uiState.progress.totalPetals}",
                            style = MaterialTheme.typography.labelLarge,
                            color = SoftMistText
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                chapters.forEach { chapter ->
                    val requiresFullUnlock = !chapter.isFreeChapter && !uiState.entitlements.hasFullGarden
                    item(key = chapter.key) {
                        ChapterSection(
                            title = chapter.title,
                            subtitle = chapter.subtitle,
                            levels = chapter.levels,
                            accent = chapter.accent,
                            completedMap = uiState.progress.completedLevels,
                            highestUnlocked = uiState.progress.highestUnlockedLevel,
                            requiresFullUnlock = requiresFullUnlock,
                            onSelectLevel = onSelectLevel,
                            onUnlockChapter = onOpenStore
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterSection(
    title: String,
    subtitle: String,
    levels: List<LevelDefinition>,
    accent: Color,
    completedMap: Map<Int, Int>,
    highestUnlocked: Int,
    requiresFullUnlock: Boolean,
    onSelectLevel: (Int) -> Unit,
    onUnlockChapter: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = PondCardSurface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, if (requiresFullUnlock) accent.copy(alpha = 0.35f) else PondCardBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = SoftMistText
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedMistText
                    )
                }
                if (requiresFullUnlock) {
                    Surface(
                        onClick = onUnlockChapter,
                        shape = CircleShape,
                        color = WarmGoldAccent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, WarmGoldAccent.copy(alpha = 0.50f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = WarmGoldAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Unlock",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmGoldAccent
                            )
                        }
                    }
                } else {
                    val chapterPetals = levels.sumOf { completedMap[it.id] ?: 0 }
                    Text(
                        text = "$chapterPetals / ${levels.size * 3}",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val rows = levels.chunked(5)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowLevels ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowLevels.forEach { level ->
                            val petals = completedMap[level.id] ?: 0
                            val progressionUnlocked = level.id <= highestUnlocked ||
                                level.id == 1 || level.id == 11 || level.id == 21 || level.id == 31 || level.id == 46
                            val isPlayable = !requiresFullUnlock && progressionUnlocked
                            LevelTile(
                                levelId = level.id,
                                petals = petals,
                                unlocked = isPlayable,
                                accent = accent,
                                onClick = {
                                    if (requiresFullUnlock) onUnlockChapter()
                                    else if (isPlayable) onSelectLevel(level.id)
                                },
                                forceClickable = requiresFullUnlock,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelTile(
    levelId: Int,
    petals: Int,
    unlocked: Boolean,
    accent: Color,
    onClick: () -> Unit,
    forceClickable: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = unlocked || forceClickable,
        shape = RoundedCornerShape(16.dp),
        color = when {
            petals > 0 -> accent.copy(alpha = 0.16f)
            unlocked -> Color(0x22FFFFFF)
            else -> Color(0x0EFFFFFF)
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                petals > 0 -> accent.copy(alpha = 0.55f)
                unlocked -> PondCardBorder
                else -> Color(0x16FFFFFF)
            }
        ),
        modifier = modifier
            .aspectRatio(0.92f)
            .testTag("level_tile_$levelId")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (!unlocked) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Locked pond $levelId",
                    tint = Color(0x55CFE3E8),
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = "$levelId",
                    style = MaterialTheme.typography.titleMedium,
                    color = SoftMistText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (p in 1..3) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFlorist,
                            contentDescription = null,
                            tint = if (p <= petals) {
                                if (p == 2) SoftLotusPink else WarmGoldAccent
                            } else {
                                Color(0x30FFFFFF)
                            },
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }
    }
}
