package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.model.AcousticEnsemble
import com.example.model.AudioMode
import com.example.model.FlowerStyle
import com.example.model.GameWorld
import com.example.model.KoiStyle
import com.example.model.ParticleStyle
import com.example.model.PondTheme
import com.example.model.PurchaseHistoryItem
import com.example.model.PurchaseStatus
import com.example.model.SoundscapeStyle
import com.example.model.StoreProduct
import com.example.model.SyncStatus
import com.example.ui.theme.LocalWorldStyle
import com.example.ui.theme.MutedMistText
import com.example.ui.theme.PaleCyanGlow
import com.example.ui.theme.PondCardBorder
import com.example.ui.theme.PondCardSurface
import com.example.ui.theme.SoftLotusPink
import com.example.ui.theme.SoftMistText
import com.example.ui.theme.WarmGoldAccent
import com.example.viewmodel.RippleGardenUiState
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: RippleGardenUiState,
    onBack: () -> Unit,
    onGameWorldChange: (GameWorld) -> Unit = {},
    onOpenWorldsHub: () -> Unit = {},
    onAudioModeChange: (AudioMode) -> Unit,
    onAcousticEnsembleChange: (AcousticEnsemble) -> Unit = {},
    onPreviewHarmony: () -> Unit = {},
    onMusicVolumeChange: (Float) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onAmbientVolumeChange: (Float) -> Unit,
    onVolumeCommit: () -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onHighContrastChange: (Boolean) -> Unit,
    onBatterySaverChange: (Boolean) -> Unit,
    onThemeChange: (PondTheme) -> Unit,
    onFlowerStyleChange: (FlowerStyle) -> Unit,
    onParticleStyleChange: (ParticleStyle) -> Unit,
    onKoiStyleChange: (KoiStyle) -> Unit,
    onSoundscapeStyleChange: (SoundscapeStyle) -> Unit,
    onOpenStore: () -> Unit,
    onResetProgress: () -> Unit,
    onSyncNow: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onToggleDebugPreviewProduct: (StoreProduct, Boolean) -> Unit = { _, _ -> },
    onClearDebugPreviewProducts: () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    var showResetDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    val settings = uiState.settings
    val entitlements = uiState.entitlements
    val account = uiState.account
    val totalPetals = uiState.progress.totalPetals
    val worldStyle = LocalWorldStyle.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(worldStyle.screenBgTop, worldStyle.screenBgMid, worldStyle.screenBgBottom)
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
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = PondCardSurface,
                    border = BorderStroke(1.dp, PondCardBorder),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.btn_back),
                            tint = SoftMistText
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = SoftMistText
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 0. Google Account & Cloud Sync
                item {
                    SettingsCard(title = stringResource(R.string.settings_account_section)) {
                        val initials = remember(account.displayName, account.email) {
                            val src = account.displayName.ifBlank { account.email }.trim()
                            src.firstOrNull()?.uppercaseChar()?.toString() ?: "G"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .background(PaleCyanGlow.copy(alpha = 0.22f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PaleCyanGlow
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = account.displayName.ifBlank { "Google Account" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SoftMistText
                                )
                                if (account.email.isNotBlank()) {
                                    Text(
                                        text = account.email,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedMistText,
                                        modifier = Modifier.testTag("settings_account_email")
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val (syncLabel, syncColor) = when (account.syncStatus) {
                            SyncStatus.SYNCED -> "Synced to Google Cloud" to PaleCyanGlow
                            SyncStatus.SYNCING -> "Syncing…" to WarmGoldAccent
                            SyncStatus.OFFLINE -> "Offline — cached locally" to WarmGoldAccent
                            SyncStatus.ERROR -> "Sync paused — tap to retry" to SoftLotusPink
                            SyncStatus.IDLE -> "Ready to sync" to MutedMistText
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = syncColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, syncColor.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                when (account.syncStatus) {
                                    SyncStatus.SYNCING -> CircularProgressIndicator(
                                        color = syncColor,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    SyncStatus.SYNCED -> Icon(
                                        imageVector = Icons.Rounded.CloudDone,
                                        contentDescription = null,
                                        tint = syncColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    else -> Icon(
                                        imageVector = Icons.Rounded.CloudOff,
                                        contentDescription = null,
                                        tint = syncColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = account.syncError ?: syncLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = syncColor,
                                    modifier = Modifier.testTag("settings_sync_status")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSyncNow,
                                enabled = account.syncStatus != SyncStatus.SYNCING,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, PaleCyanGlow.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_sync_now_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = null,
                                    tint = PaleCyanGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_sync_now), color = PaleCyanGlow)
                            }

                            OutlinedButton(
                                onClick = { showSignOutDialog = true },
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, SoftLotusPink.copy(alpha = 0.48f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    tint = SoftLotusPink,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_sign_out), color = SoftLotusPink)
                            }
                        }
                    }
                }

                // 0b. Synced In-App Purchase History
                item {
                    SettingsCard(title = stringResource(R.string.settings_purchase_history_section)) {
                        if (account.purchaseHistory.isEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ReceiptLong,
                                    contentDescription = null,
                                    tint = MutedMistText.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.settings_purchase_history_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedMistText
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                account.purchaseHistory.forEach { item ->
                                    PurchaseHistoryRow(item = item)
                                }
                            }
                        }
                    }
                }

                // 0c. Game World Theme Selector (hidden in v1.0; planned for v1.1 expansion)
                if (GameWorld.ENABLE_EXTRA_WORLDS) {
                    item {
                        SettingsCard(title = "Game World Theme") {
                            Text(
                                text = "Switch between playful arcade worlds or the original Classic Garden anytime — your progress and gameplay stay identical.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = worldStyle.textMuted
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GameWorld.entries.forEach { worldOption ->
                                    AudioModeChip(
                                        label = worldOption.displayName,
                                        selected = settings.gameWorld == worldOption,
                                        testTag = "settings_world_${worldOption.name.lowercase()}",
                                        onClick = { onGameWorldChange(worldOption) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onOpenWorldsHub,
                                shape = RoundedCornerShape(worldStyle.buttonRadius),
                                border = BorderStroke(1.dp, worldStyle.highlightAccent.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_open_worlds_button")
                            ) {
                                Text("Open Visual Worlds Gallery", color = worldStyle.highlightAccent)
                            }
                        }
                    }
                }

                // 1. Audio Section
                item {
                    SettingsCard(title = stringResource(R.string.settings_audio_section)) {
                        Text(
                            text = stringResource(R.string.settings_audio_mode),
                            style = MaterialTheme.typography.labelLarge,
                            color = MutedMistText
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AudioModeChip(
                                label = stringResource(R.string.audio_mode_all),
                                selected = settings.audioMode == AudioMode.MUSIC_AND_EFFECTS,
                                testTag = "audio_mode_all",
                                onClick = { onAudioModeChange(AudioMode.MUSIC_AND_EFFECTS) }
                            )
                            AudioModeChip(
                                label = stringResource(R.string.audio_mode_ambient),
                                selected = settings.audioMode == AudioMode.AMBIENT_ONLY,
                                testTag = "audio_mode_ambient",
                                onClick = { onAudioModeChange(AudioMode.AMBIENT_ONLY) }
                            )
                            AudioModeChip(
                                label = stringResource(R.string.audio_mode_silent),
                                selected = settings.audioMode == AudioMode.SILENT,
                                testTag = "audio_mode_silent",
                                onClick = { onAudioModeChange(AudioMode.SILENT) }
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.settings_acoustic_ensemble),
                            style = MaterialTheme.typography.labelLarge,
                            color = MutedMistText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AcousticEnsemble.entries.forEach { ensemble ->
                                AudioModeChip(
                                    label = ensemble.displayName,
                                    selected = settings.acousticEnsemble == ensemble,
                                    testTag = "settings_ensemble_${ensemble.name.lowercase()}",
                                    onClick = { onAcousticEnsembleChange(ensemble) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        VolumeRow(
                            label = stringResource(R.string.settings_music_volume),
                            value = settings.musicVolume,
                            enabled = settings.audioMode == AudioMode.MUSIC_AND_EFFECTS,
                            onValueChange = onMusicVolumeChange,
                            onValueChangeFinished = onVolumeCommit
                        )
                        VolumeRow(
                            label = stringResource(R.string.settings_sfx_volume),
                            value = settings.sfxVolume,
                            enabled = settings.audioMode == AudioMode.MUSIC_AND_EFFECTS,
                            onValueChange = onSfxVolumeChange,
                            onValueChangeFinished = onVolumeCommit
                        )
                        VolumeRow(
                            label = stringResource(R.string.settings_ambient_volume),
                            value = settings.ambientVolume,
                            enabled = settings.audioMode != AudioMode.SILENT,
                            onValueChange = onAmbientVolumeChange,
                            onValueChangeFinished = onVolumeCommit
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onPreviewHarmony,
                            enabled = settings.audioMode != AudioMode.SILENT,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                1.dp,
                                WarmGoldAccent.copy(alpha = if (settings.audioMode == AudioMode.SILENT) 0.22f else 0.50f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_preview_harmony_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = if (settings.audioMode == AudioMode.SILENT) MutedMistText.copy(alpha = 0.45f) else WarmGoldAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.btn_preview_harmony),
                                color = if (settings.audioMode == AudioMode.SILENT) MutedMistText.copy(alpha = 0.45f) else WarmGoldAccent
                            )
                        }
                    }
                }

                // 2. Comfort & Accessibility
                item {
                    SettingsCard(title = stringResource(R.string.settings_comfort_section)) {
                        ToggleRow(
                            title = stringResource(R.string.settings_haptics),
                            subtitle = stringResource(R.string.settings_haptics_desc),
                            checked = settings.hapticsEnabled,
                            testTag = "toggle_haptics",
                            onCheckedChange = onHapticsChange
                        )
                        ToggleRow(
                            title = stringResource(R.string.settings_reduced_motion),
                            subtitle = stringResource(R.string.settings_reduced_motion_desc),
                            checked = settings.reducedMotion,
                            testTag = "toggle_reduced_motion",
                            onCheckedChange = onReducedMotionChange
                        )
                        ToggleRow(
                            title = stringResource(R.string.settings_high_contrast),
                            subtitle = stringResource(R.string.settings_high_contrast_desc),
                            checked = settings.highContrast,
                            testTag = "toggle_high_contrast",
                            onCheckedChange = onHighContrastChange
                        )
                        ToggleRow(
                            title = stringResource(R.string.settings_battery_saver),
                            subtitle = stringResource(R.string.settings_battery_saver_desc),
                            checked = settings.batterySaver30Fps,
                            testTag = "toggle_battery_saver",
                            onCheckedChange = onBatterySaverChange
                        )
                    }
                }

                // 3. Garden Customization (petal unlocks + seasonal packs)
                item {
                    SettingsCard(title = stringResource(R.string.settings_styles_section)) {
                        Text(
                            text = "Pond Atmosphere",
                            style = MaterialTheme.typography.labelLarge,
                            color = MutedMistText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.settings_atmosphere_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedMistText.copy(alpha = 0.78f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PondTheme.entries.forEach { theme ->
                                val locked = !entitlements.isThemeOwned(theme)
                                StyleChip(
                                    label = theme.displayName,
                                    selected = settings.preferredTheme == theme,
                                    locked = locked,
                                    allowClickWhenLocked = true,
                                    onClick = { onThemeChange(theme) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Underwater Koi",
                            style = MaterialTheme.typography.labelLarge,
                            color = MutedMistText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KoiStyle.entries.forEach { koi ->
                                val locked = !entitlements.isKoiStyleOwned(koi)
                                StyleChip(
                                    label = koi.displayName,
                                    selected = settings.koiStyle == koi,
                                    locked = locked,
                                    allowClickWhenLocked = true,
                                    onClick = { onKoiStyleChange(koi) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Ambient Soundscape",
                            style = MaterialTheme.typography.labelLarge,
                            color = MutedMistText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SoundscapeStyle.entries.forEach { sound ->
                                val locked = !entitlements.isSoundscapeOwned(sound)
                                StyleChip(
                                    label = sound.displayName,
                                    selected = settings.soundscapeStyle == sound,
                                    locked = locked,
                                    allowClickWhenLocked = true,
                                    onClick = { onSoundscapeStyleChange(sound) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Flower Blossom Design",
                            style = MaterialTheme.typography.labelLarge,
                            color = MutedMistText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlowerStyle.entries.forEach { style ->
                                val locked = totalPetals < style.unlockPetalsRequired
                                StyleChip(
                                    label = if (locked) "${style.displayName} (${style.unlockPetalsRequired} petals)" else style.displayName,
                                    selected = settings.flowerStyle == style,
                                    locked = locked,
                                    onClick = { onFlowerStyleChange(style) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Ambient Pond Particles",
                            style = MaterialTheme.typography.labelLarge,
                            color = MutedMistText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ParticleStyle.entries.forEach { style ->
                                val locked = totalPetals < style.unlockPetalsRequired
                                StyleChip(
                                    label = if (locked) "${style.displayName} (${style.unlockPetalsRequired} petals)" else style.displayName,
                                    selected = settings.particleStyle == style,
                                    locked = locked,
                                    onClick = { onParticleStyleChange(style) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = onOpenStore,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, WarmGoldAccent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_open_store_button")
                        ) {
                            Text("Explore Sanctuary Packs & Unlocks", color = WarmGoldAccent)
                        }
                    }
                }

                // 4. Local Saved Progress
                item {
                    SettingsCard(title = stringResource(R.string.settings_data_section)) {
                        Text(
                            text = stringResource(R.string.settings_cloud_data_summary),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedMistText
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { showResetDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SoftLotusPink.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_reset_progress_button")
                        ) {
                            Text(
                                text = stringResource(R.string.settings_reset_progress),
                                color = SoftLotusPink
                            )
                        }
                    }
                }

                // 5. About & Privacy
                item {
                    SettingsCard(title = stringResource(R.string.settings_about_section)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                color = SoftMistText
                            )
                            Text(
                                text = stringResource(
                                    R.string.settings_version_format,
                                    BuildConfig.VERSION_NAME,
                                    BuildConfig.VERSION_CODE
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = PaleCyanGlow,
                                modifier = Modifier.testTag("settings_app_version")
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.settings_about_summary),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedMistText
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { showPrivacyDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, PaleCyanGlow.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_privacy_policy_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PrivacyTip,
                                contentDescription = null,
                                tint = PaleCyanGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_privacy_policy),
                                color = PaleCyanGlow
                            )
                        }
                    }
                }

                // 6. Debug-only Tester Mode (automatically excluded from release builds)
                if (BuildConfig.DEBUG) {
                    item {
                        SettingsCard(title = "Tester Mode (Debug Build)") {
                            Text(
                                text = "Preview paid chapters, seasonal pond themes, koi varieties, and soundscapes locally without Google Play. Automatically hidden in release builds.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedMistText
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            StoreProduct.entries.forEach { product ->
                                val isPreviewEnabled = product.productId in uiState.debugPreviewProductIds
                                ToggleRow(
                                    title = product.title,
                                    subtitle = product.subtitle,
                                    checked = isPreviewEnabled,
                                    testTag = "debug_toggle_${product.productId}",
                                    onCheckedChange = { enabled ->
                                        onToggleDebugPreviewProduct(product, enabled)
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onClearDebugPreviewProducts,
                                enabled = uiState.debugPreviewProductIds.isNotEmpty(),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, PaleCyanGlow.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("debug_lock_all_button")
                            ) {
                                Text(
                                    text = "Lock All Previews (Test Free Tier)",
                                    color = if (uiState.debugPreviewProductIds.isNotEmpty()) PaleCyanGlow else MutedMistText
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = Color(0xFF122836),
            title = {
                Text(
                    text = stringResource(R.string.settings_reset_confirm_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = SoftMistText
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_reset_confirm_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedMistText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetProgress()
                    }
                ) {
                    Text(stringResource(R.string.btn_confirm_reset), color = SoftLotusPink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.btn_cancel), color = PaleCyanGlow)
                }
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = Color(0xFF122836),
            title = {
                Text(
                    text = stringResource(R.string.settings_sign_out_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = SoftMistText
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_sign_out_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedMistText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("settings_confirm_sign_out_button")
                ) {
                    Text(stringResource(R.string.settings_sign_out), color = SoftLotusPink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(stringResource(R.string.btn_cancel), color = PaleCyanGlow)
                }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = Color(0xFF122836),
            title = {
                Text(
                    text = stringResource(R.string.privacy_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = SoftMistText
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = stringResource(R.string.privacy_dialog_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedMistText
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showPrivacyDialog = false },
                    modifier = Modifier.testTag("privacy_dialog_close_button")
                ) {
                    Text(stringResource(R.string.btn_close), color = PaleCyanGlow)
                }
            }
        )
    }
}

@Composable
private fun PurchaseHistoryRow(item: PurchaseHistoryItem) {
    val dateText = remember(item.purchasedAtMillis) {
        val millis = item.purchasedAtMillis
        if (millis != null && millis > 0L) {
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))
        } else {
            "Verified"
        }
    }
    val statusColor = when (item.status) {
        PurchaseStatus.PURCHASED, PurchaseStatus.RESTORED -> PaleCyanGlow
        PurchaseStatus.PENDING -> WarmGoldAccent
        PurchaseStatus.REVOKED -> SoftLotusPink
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0x400A1B26),
        border = BorderStroke(1.dp, PondCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("purchase_history_${item.productId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.productTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = SoftMistText
                )
                Text(
                    text = buildString {
                        append(dateText)
                        append(" • ")
                        append(item.status.name.lowercase().replaceFirstChar { it.uppercase() })
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedMistText
                )
            }
            if (!item.priceDisplay.isNullOrBlank()) {
                Text(
                    text = item.priceDisplay,
                    style = MaterialTheme.typography.labelLarge,
                    color = WarmGoldAccent
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = PondCardSurface.copy(alpha = 0.80f),
        border = BorderStroke(1.dp, PondCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = WarmGoldAccent
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun AudioModeChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        modifier = Modifier.testTag(testTag),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = PaleCyanGlow.copy(alpha = 0.24f),
            selectedLabelColor = SoftMistText,
            labelColor = MutedMistText
        )
    )
}

@Composable
private fun StyleChip(
    label: String,
    selected: Boolean,
    locked: Boolean,
    allowClickWhenLocked: Boolean = false,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        enabled = !locked || allowClickWhenLocked,
        onClick = onClick,
        leadingIcon = if (locked) {
            { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp)) }
        } else {
            null
        },
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = PaleCyanGlow.copy(alpha = 0.24f),
            selectedLabelColor = SoftMistText,
            labelColor = if (locked) MutedMistText.copy(alpha = 0.72f) else MutedMistText
        )
    )
}

@Composable
private fun VolumeRow(
    label: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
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

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = SoftMistText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedMistText
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF0A242B),
                checkedTrackColor = PaleCyanGlow
            )
        )
    }
}
