package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AcousticEnsemble
import com.example.model.AudioMode
import com.example.ui.theme.MutedMistText
import com.example.ui.theme.PaleCyanGlow
import com.example.ui.theme.PondCardBorder
import com.example.ui.theme.PondCardSurface
import com.example.ui.theme.SoftLotusPink
import com.example.ui.theme.SoftMistText
import com.example.ui.theme.WarmGoldAccent
import com.example.viewmodel.RippleGardenUiState
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundSanctuaryOverlay(
    uiState: RippleGardenUiState,
    audioPulseProvider: () -> Float,
    onDismiss: () -> Unit,
    onAudioModeChange: (AudioMode) -> Unit,
    onEnsembleChange: (AcousticEnsemble) -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onAmbientVolumeChange: (Float) -> Unit,
    onVolumeCommit: () -> Unit,
    onPreviewChord: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val settings = uiState.settings
    val isSilent = settings.audioMode == AudioMode.SILENT

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x90050E15))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
            color = Color(0xF00E2330),
            border = BorderStroke(1.dp, PondCardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 20.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(
                                    Brush.radialGradient(
                                        listOf(PaleCyanGlow.copy(alpha = 0.28f), Color.Transparent)
                                    ),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = PaleCyanGlow,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.sound_sanctuary_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = SoftMistText
                            )
                            Text(
                                text = if (isSilent) "Silent Sanctuary" else uiState.currentKeyLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmGoldAccent.copy(alpha = 0.90f)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("sound_sanctuary_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Sound Sanctuary",
                            tint = MutedMistText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Live Harmonic Wave & Active Chord Pill
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PondCardSurface.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, PondCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        HarmonicWaveRibbon(
                            isSilent = isSilent,
                            audioPulseProvider = audioPulseProvider,
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Surface(
                            shape = CircleShape,
                            color = WarmGoldAccent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, WarmGoldAccent.copy(alpha = 0.42f))
                        ) {
                            Text(
                                text = if (isSilent) "Muted" else uiState.currentChordName,
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmGoldAccent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Acoustic Ensemble Selector
                Text(
                    text = stringResource(R.string.settings_acoustic_ensemble),
                    style = MaterialTheme.typography.labelLarge,
                    color = MutedMistText
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AcousticEnsemble.entries.forEach { ensemble ->
                        val selected = settings.acousticEnsemble == ensemble
                        val icon: ImageVector = when (ensemble) {
                            AcousticEnsemble.FELT_PIANO -> Icons.Rounded.Piano
                            AcousticEnsemble.WATER_HARP -> Icons.Rounded.Waves
                            AcousticEnsemble.SINGING_BOWLS -> Icons.Rounded.SelfImprovement
                        }
                        Surface(
                            onClick = { onEnsembleChange(ensemble) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) PaleCyanGlow.copy(alpha = 0.22f) else PondCardSurface.copy(alpha = 0.55f),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) PaleCyanGlow.copy(alpha = 0.78f) else PondCardBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ensemble_card_${ensemble.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = ensemble.displayName,
                                    tint = if (selected) PaleCyanGlow else MutedMistText,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = ensemble.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) SoftMistText else MutedMistText,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Audio Mode Chips
                Text(
                    text = stringResource(R.string.settings_audio_mode),
                    style = MaterialTheme.typography.labelLarge,
                    color = MutedMistText
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AudioMode.entries.forEach { mode ->
                        val label = when (mode) {
                            AudioMode.MUSIC_AND_EFFECTS -> stringResource(R.string.audio_mode_all)
                            AudioMode.AMBIENT_ONLY -> stringResource(R.string.audio_mode_ambient)
                            AudioMode.SILENT -> stringResource(R.string.audio_mode_silent)
                        }
                        FilterChip(
                            selected = settings.audioMode == mode,
                            onClick = { onAudioModeChange(mode) },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag("sanctuary_mode_${mode.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PaleCyanGlow.copy(alpha = 0.24f),
                                selectedLabelColor = SoftMistText,
                                labelColor = MutedMistText
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Live Balance Sliders
                SanctuaryVolumeSlider(
                    label = stringResource(R.string.settings_music_volume),
                    value = settings.musicVolume,
                    enabled = settings.audioMode == AudioMode.MUSIC_AND_EFFECTS,
                    onValueChange = onMusicVolumeChange,
                    onValueChangeFinished = onVolumeCommit
                )
                SanctuaryVolumeSlider(
                    label = stringResource(R.string.settings_sfx_volume),
                    value = settings.sfxVolume,
                    enabled = settings.audioMode == AudioMode.MUSIC_AND_EFFECTS,
                    onValueChange = onSfxVolumeChange,
                    onValueChangeFinished = onVolumeCommit
                )
                SanctuaryVolumeSlider(
                    label = stringResource(R.string.settings_ambient_volume),
                    value = settings.ambientVolume,
                    enabled = settings.audioMode != AudioMode.SILENT,
                    onValueChange = onAmbientVolumeChange,
                    onValueChangeFinished = onVolumeCommit
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onPreviewChord,
                    enabled = !isSilent,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, WarmGoldAccent.copy(alpha = if (isSilent) 0.22f else 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sound_sanctuary_preview_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = if (isSilent) MutedMistText.copy(alpha = 0.4f) else WarmGoldAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.btn_preview_harmony),
                        color = if (isSilent) MutedMistText.copy(alpha = 0.4f) else WarmGoldAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun HarmonicWaveRibbon(
    isSilent: Boolean,
    audioPulseProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "harmonic_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    val path1 = remember { Path() }
    val path2 = remember { Path() }

    Canvas(modifier = modifier) {
        val midY = size.height * 0.5f
        val pulse = if (isSilent) 0.04f else (0.18f + audioPulseProvider().coerceIn(0f, 1f) * 0.78f)
        val amp = size.height * 0.36f * pulse
        val steps = 36

        path1.reset()
        path2.reset()
        for (i in 0..steps) {
            val frac = i.toFloat() / steps
            val x = frac * size.width
            // Windowed sine so edges taper smoothly to zero
            val window = sin(frac * PI.toFloat())
            val y1 = midY + sin(frac * 4f * PI.toFloat() + phase) * amp * window
            val y2 = midY + sin(frac * 3f * PI.toFloat() - phase * 0.8f + 1.1f) * amp * 0.65f * window
            if (i == 0) {
                path1.moveTo(x, y1)
                path2.moveTo(x, y2)
            } else {
                path1.lineTo(x, y1)
                path2.lineTo(x, y2)
            }
        }
        drawPath(
            path = path2,
            color = SoftLotusPink.copy(alpha = if (isSilent) 0.22f else 0.45f),
            style = Stroke(width = 2.2f, cap = StrokeCap.Round)
        )
        drawPath(
            path = path1,
            color = PaleCyanGlow.copy(alpha = if (isSilent) 0.30f else 0.85f),
            style = Stroke(width = 2.8f, cap = StrokeCap.Round)
        )
        drawCircle(
            color = WarmGoldAccent.copy(alpha = if (isSilent) 0.2f else 0.7f),
            radius = 2.6f,
            center = Offset(size.width * 0.5f, midY)
        )
    }
}

@Composable
private fun SanctuaryVolumeSlider(
    label: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) SoftMistText else MutedMistText.copy(alpha = 0.45f)
            )
            Text(
                text = "${(value * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) PaleCyanGlow else MutedMistText.copy(alpha = 0.45f)
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = PaleCyanGlow,
                activeTrackColor = PaleCyanGlow.copy(alpha = 0.78f),
                inactiveTrackColor = Color(0x30FFFFFF)
            )
        )
    }
}
