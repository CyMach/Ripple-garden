package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.GameWorld
import com.example.ui.theme.LocalWorldStyle
import com.example.ui.theme.worldStyleFor

@Composable
fun WorldsHubScreen(
    activeWorld: GameWorld,
    onBack: () -> Unit,
    onSelectWorld: (GameWorld) -> Unit,
    onSelectAndPlay: (GameWorld) -> Unit
) {
    BackHandler(onBack = onBack)

    val currentStyle = LocalWorldStyle.current
    val worlds = remember { GameWorld.entries }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        currentStyle.screenBgTop,
                        currentStyle.screenBgMid,
                        currentStyle.screenBgBottom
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
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = currentStyle.cardSurface,
                    border = BorderStroke(1.dp, currentStyle.cardBorder),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("worlds_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.btn_back),
                            tint = currentStyle.textPrimary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Arcade Worlds & Themes",
                        style = MaterialTheme.typography.headlineMedium,
                        color = currentStyle.textPrimary
                    )
                    Text(
                        text = "Same ripple gameplay — 5 complete playable worlds",
                        style = MaterialTheme.typography.bodyMedium,
                        color = currentStyle.textMuted
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(worlds, key = { it.name }) { world ->
                    WorldShowcaseCard(
                        world = world,
                        isSelected = world == activeWorld,
                        onSelect = { onSelectWorld(world) },
                        onPlayNow = { onSelectAndPlay(world) }
                    )
                }
                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun WorldShowcaseCard(
    world: GameWorld,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onPlayNow: () -> Unit
) {
    val style = remember(world) { worldStyleFor(world) }

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(style.cardRadius),
        color = style.cardSurface,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) style.highlightAccent else style.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("world_card_${world.name.lowercase()}")
    ) {
        Column {
            // 16:9 illustrated game world artwork banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
                    .clip(RoundedCornerShape(topStart = style.cardRadius, topEnd = style.cardRadius))
            ) {
                Image(
                    painter = painterResource(id = style.bannerRes),
                    contentDescription = "${world.gameTitle} artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x22000000),
                                    Color(0x18000000),
                                    style.cardSurface.copy(alpha = 0.96f)
                                )
                            )
                        )
                )

                // Top badges: category pill + active indicator
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xCC0A1220),
                        border = BorderStroke(1.dp, style.primaryAccent.copy(alpha = 0.72f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = style.emblemIcon,
                                contentDescription = null,
                                tint = style.highlightAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = world.badgeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }

                    if (isSelected) {
                        Surface(
                            shape = CircleShape,
                            color = style.highlightAccent
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Active world",
                                    tint = style.ctaContent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = style.ctaContent
                                )
                            }
                        }
                    }
                }

                // Bottom title overlaid on banner fade
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = world.gameTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = style.textPrimary
                    )
                    Text(
                        text = world.tagline,
                        style = MaterialTheme.typography.labelMedium,
                        color = style.highlightAccent
                    )
                }
            }

            // Description & action row
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = world.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = style.textMuted
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onPlayNow,
                        shape = RoundedCornerShape(style.buttonRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = style.ctaContainer,
                            contentColor = style.ctaContent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("world_play_${world.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSelected) "Play ${world.displayName}" else "Switch & Play",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}
