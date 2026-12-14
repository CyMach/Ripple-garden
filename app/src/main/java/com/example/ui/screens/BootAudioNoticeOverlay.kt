package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalWorldStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val BOOT_NOTICE_DURATION_MS = 3400
private const val BOOT_NOTICE_REDUCED_DURATION_MS = 2600

@Composable
fun BootAudioNoticeOverlay(
    reducedMotion: Boolean,
    audioPulseProvider: () -> Float,
    onAutoDismiss: () -> Unit,
    onUserDismiss: () -> Unit
) {
    BackHandler(onBack = onUserDismiss)

    val style = LocalWorldStyle.current
    val revealProgress = remember { Animatable(0f) }
    val bootProgress = remember { Animatable(0f) }

    LaunchedEffect(reducedMotion) {
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (reducedMotion) 200 else 650,
                easing = FastOutSlowInEasing
            )
        )
    }

    LaunchedEffect(reducedMotion) {
        val durationMs = if (reducedMotion) BOOT_NOTICE_REDUCED_DURATION_MS else BOOT_NOTICE_DURATION_MS
        bootProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs,
                easing = LinearEasing
            )
        )
        onAutoDismiss()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "boot_audio_ripples")
    val ripplePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple_phase"
    )
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_phase"
    )

    val contentAlpha = revealProgress.value

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        style.screenBgTop.copy(alpha = 0.96f),
                        style.screenBgMid.copy(alpha = 0.94f),
                        style.screenBgBottom.copy(alpha = 0.98f)
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = stringResource(R.string.boot_earphone_skip_hint),
                onClick = onUserDismiss
            )
            .testTag("boot_earphone_overlay")
    ) {
        // Soft atmospheric halo behind the centerpiece
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            style.primaryAccent.copy(alpha = 0.14f * contentAlpha),
                            style.highlightAccent.copy(alpha = 0.05f * contentAlpha),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Subtle app crest at the top
            Row(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .alpha(contentAlpha * 0.92f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = style.emblemIcon,
                    contentDescription = null,
                    tint = style.highlightAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.4.sp),
                    color = style.textMuted
                )
            }

            // Centerpiece: Concentric water-soundwave rings + headphones medallion + message
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .alpha(contentAlpha),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(196.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        val maxRadius = size.minDimension * 0.48f
                        val minRadius = size.minDimension * 0.21f
                        val pulse = if (reducedMotion) 0f else audioPulseProvider().coerceIn(0f, 1f)

                        // Three gently expanding concentric water-soundwave ripples
                        val ringCount = 3
                        for (i in 0 until ringCount) {
                            val t = if (reducedMotion) {
                                (i + 1).toFloat() / (ringCount + 0.4f)
                            } else {
                                (ripplePhase + i.toFloat() / ringCount) % 1f
                            }
                            val radius = minRadius + (maxRadius - minRadius) * t + pulse * 6.dp.toPx() * (1f - t)
                            val fadeIn = (t / 0.18f).coerceAtMost(1f)
                            val fadeOut = (1f - t)
                            val ringAlpha = if (reducedMotion) {
                                0.24f * (1f - t * 0.55f)
                            } else {
                                0.52f * fadeIn * fadeOut * (0.85f + pulse * 0.35f)
                            }
                            val ringColor = if (i % 2 == 0) style.primaryAccent else style.highlightAccent
                            drawCircle(
                                color = ringColor.copy(alpha = ringAlpha.coerceIn(0f, 0.7f)),
                                radius = radius,
                                center = center,
                                style = Stroke(width = (1.8f - t * 0.9f).dp.toPx())
                            )
                        }

                        // Delicate floating acoustic motes along the outer ripple halo
                        if (!reducedMotion) {
                            val moteAngles = listOf(0.4f, 2.35f, 4.15f, 5.5f)
                            moteAngles.forEachIndexed { idx, baseAngle ->
                                val angle = baseAngle + shimmerPhase * if (idx % 2 == 0) 0.16f else -0.12f
                                val orbit = maxRadius * (0.68f + 0.14f * sin(shimmerPhase + idx))
                                val motePos = Offset(
                                    x = center.x + cos(angle) * orbit,
                                    y = center.y + sin(angle) * orbit
                                )
                                val moteAlpha = (0.35f + 0.3f * sin(shimmerPhase * 1.4f + idx * 1.7f)).coerceIn(0.1f, 0.75f)
                                drawCircle(
                                    color = style.highlightAccent.copy(alpha = moteAlpha),
                                    radius = (2.1f + (idx % 2) * 0.8f).dp.toPx(),
                                    center = motePos
                                )
                            }
                        }
                    }

                    // Frosted luminous circular medallion
                    Surface(
                        shape = CircleShape,
                        color = style.cardSurface,
                        border = BorderStroke(
                            width = 1.25.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    style.primaryAccent.copy(alpha = 0.70f),
                                    style.highlightAccent.copy(alpha = 0.45f)
                                )
                            )
                        ),
                        shadowElevation = 0.dp,
                        modifier = Modifier.size(84.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            style.primaryAccent.copy(alpha = 0.22f),
                                            Color.Transparent
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = stringResource(R.string.boot_earphone_icon_desc),
                                tint = style.primaryAccent,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.boot_earphone_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = style.textPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.boot_earphone_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = style.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 300.dp)
                )
            }

            // Bottom subtle progress line & tap-to-enter cue
            Column(
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .alpha(contentAlpha),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(style.cardBorder)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = bootProgress.value.coerceIn(0f, 1f))
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        style.primaryAccent.copy(alpha = 0.85f),
                                        style.highlightAccent.copy(alpha = 0.90f)
                                    )
                                )
                            )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(
                            role = Role.Button,
                            onClick = onUserDismiss
                        )
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .testTag("boot_earphone_continue_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.boot_earphone_skip_hint),
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.6.sp),
                        color = style.textMuted.copy(alpha = 0.80f)
                    )
                }
            }
        }
    }
}
