package com.example.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.engine.CaptureState
import com.example.engine.CurrentZoneEntity
import com.example.engine.FlowerEntity
import com.example.engine.GlowPlantEntity
import com.example.engine.HintTarget
import com.example.engine.LilyPadEntity
import com.example.engine.POND_HEIGHT
import com.example.engine.POND_WIDTH
import com.example.engine.PondSimulation
import com.example.engine.RippleEntity
import com.example.engine.SeedEntity
import com.example.engine.StoneEntity
import com.example.model.FlowerStyle
import com.example.model.ParticleStyle
import com.example.model.PondTheme
import com.example.ui.theme.PondVisualPalette
import com.example.ui.theme.pondPaletteFor
import com.example.ui.theme.seedPaletteFor
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Full-bleed layered interactive 2D pond Canvas.
 * Handles responsive mapping between normalized pond coordinates and screen pixels,
 * rendering all 9 visual layers smoothly without per-frame Path churn.
 */
@Composable
fun PondCanvas(
    simulation: PondSimulation,
    frameTick: Long,
    theme: PondTheme,
    flowerStyle: FlowerStyle,
    particleStyle: ParticleStyle,
    reducedMotion: Boolean,
    highContrast: Boolean,
    onPondTap: (pondX: Float, pondY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = pondPaletteFor(theme)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Interactive Ripple Garden pond surface" }
            .pointerInput(onPondTap) {
                detectTapGestures { tapOffset ->
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    val height = size.height.toFloat().coerceAtLeast(1f)
                    val scale = min(width / POND_WIDTH, height / POND_HEIGHT)
                    val offsetX = (width - POND_WIDTH * scale) * 0.5f
                    val offsetY = (height - POND_HEIGHT * scale) * 0.5f
                    val pondX = (tapOffset.x - offsetX) / scale
                    val pondY = (tapOffset.y - offsetY) / scale
                    onPondTap(pondX, pondY)
                }
            }
    ) {
        // Read frameTick so Compose invalidates draw pass cleanly on each simulation step
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val scale = min(size.width / POND_WIDTH, size.height / POND_HEIGHT)
        val offsetX = (size.width - POND_WIDTH * scale) * 0.5f
        val offsetY = (size.height - POND_HEIGHT * scale) * 0.5f
        val t = simulation.elapsedTime

        fun toScreen(px: Float, py: Float) = Offset(offsetX + px * scale, offsetY + py * scale)

        // LAYER 1 & 2: Deep water gradient & slowly breathing atmospheric light
        drawWaterBackdrop(palette, t, reducedMotion)

        // LAYER 3: Subtle animated water caustics & highlights
        drawWaterCaustics(palette, t, reducedMotion)

        // LAYER 4: Gentle water current zones
        for (cz in simulation.currents) {
            drawCurrentZone(cz, palette, scale, ::toScreen)
        }

        // LAYER 5A: Submerged glow plants
        for (gp in simulation.glowPlants) {
            drawGlowPlant(gp, palette, scale, ::toScreen)
        }

        // LAYER 5B: Lily pads (soft shadows + notched organic pads + veins)
        for (pad in simulation.lilyPads) {
            drawLilyPad(pad, palette, scale, ::toScreen)
        }

        // LAYER 5C: Smooth river stones
        for (stone in simulation.stones) {
            drawStone(stone, palette, scale, ::toScreen)
        }

        // LAYER 6A: Flowers (blooming lotus / starlight lily / water camellia)
        for (flower in simulation.flowers) {
            drawFlower(
                flower = flower,
                style = flowerStyle,
                highContrast = highContrast,
                time = t,
                scale = scale,
                toScreen = ::toScreen
            )
        }

        // LAYER 7: Expanding concentric translucent ripples
        for (ripple in simulation.ripplePool) {
            if (ripple.active) {
                drawRipple(ripple, palette, scale, ::toScreen)
            }
        }

        // LAYER 6B: Floating bioluminescent seeds with silk motion trails
        for (seed in simulation.seeds) {
            if (seed.captureState != CaptureState.COLLECTED) {
                drawSeed(
                    seed = seed,
                    highContrast = highContrast,
                    reducedMotion = reducedMotion,
                    scale = scale,
                    toScreen = ::toScreen
                )
            }
        }

        // LAYER 8A: Drifting floating leaves
        for (leaf in simulation.leaves) {
            val pos = toScreen(leaf.x, leaf.y)
            val tint = palette.leafTints[leaf.tintIndex % palette.leafTints.size]
            drawFloatingLeaf(pos, leaf.size * scale, leaf.angle, tint)
        }

        // LAYER 8B: Bloom particle bursts
        for (p in simulation.burstPool) {
            if (!p.active) continue
            val progress = (p.age / p.lifetime).coerceIn(0f, 1f)
            val alpha = (1f - progress) * (1f - progress)
            val sp = seedPaletteFor(p.color)
            val pos = toScreen(p.x, p.y)
            val r = p.size * scale * (1f - progress * 0.4f)
            drawCircle(
                color = sp.halo.copy(alpha = alpha * 0.45f),
                radius = r * 2.2f,
                center = pos
            )
            drawCircle(
                color = sp.core.copy(alpha = alpha * 0.92f),
                radius = r,
                center = pos
            )
        }

        // LAYER 8C: Ambient motes / fireflies / drifting petals
        drawAmbientMotes(simulation, palette, particleStyle, t, reducedMotion, scale, ::toScreen)

        // Optional subtle pulsing hint ring
        val hint = simulation.activeHint
        if (hint != null && hint.active) {
            drawHintIndicator(hint, palette, t, scale, ::toScreen)
        }
    }
}

private fun DrawScope.drawWaterBackdrop(
    palette: PondVisualPalette,
    time: Float,
    reducedMotion: Boolean
) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(palette.waterTop, palette.waterMid, palette.waterDeep)
        )
    )

    val drift = if (reducedMotion) 0f else sin(time * 0.22f) * size.width * 0.08f
    val driftY = if (reducedMotion) 0f else cos(time * 0.17f) * size.height * 0.04f
    val glowCenter = Offset(size.width * 0.72f + drift, size.height * 0.18f + driftY)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(palette.atmosphericGlow, Color.Transparent),
            center = glowCenter,
            radius = size.maxDimension * 0.78f
        )
    )

    // Soft vignette around outer pond rim for depth
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0x45030A10)),
            center = Offset(size.width * 0.5f, size.height * 0.5f),
            radius = size.maxDimension * 0.75f
        )
    )
}

private fun DrawScope.drawWaterCaustics(
    palette: PondVisualPalette,
    time: Float,
    reducedMotion: Boolean
) {
    val speed = if (reducedMotion) 0.06f else 0.28f
    for (i in 0 until 5) {
        val phase = time * speed + i * 1.45f
        val cx = size.width * (0.15f + (i * 0.19f) + sin(phase * 0.7f) * 0.06f)
        val cy = size.height * (0.14f + (i * 0.18f) + cos(phase * 0.6f) * 0.05f)
        val rx = size.width * (0.24f + (i % 2) * 0.10f)
        val ry = rx * 0.45f
        drawOval(
            color = palette.causticHighlight,
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f)
        )
    }
}

private fun DrawScope.drawCurrentZone(
    cz: CurrentZoneEntity,
    palette: PondVisualPalette,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(cz.x, cz.y)
    val radiusPx = cz.radius * scale

    // Soft translucent flow basin
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.currentTint.copy(alpha = 0.20f), Color.Transparent),
            center = center,
            radius = radiusPx
        ),
        radius = radiusPx,
        center = center
    )

    // Animated streamlines showing gentle flow direction
    val perpX = -cz.dirY
    val perpY = cz.dirX
    val streamCount = 3
    for (lane in -1..1) {
        val laneOffset = lane * radiusPx * 0.36f
        val laneCenterX = center.x + perpX * laneOffset
        val laneCenterY = center.y + perpY * laneOffset

        for (seg in 0 until 2) {
            val progress = (cz.flowPhase + seg * 0.5f + (lane + 1) * 0.16f) % 1f
            val alpha = sin(progress * PI.toFloat()).coerceIn(0f, 1f) * 0.52f
            val along = (progress - 0.5f) * radiusPx * 1.25f
            val segLen = radiusPx * 0.32f
            val start = Offset(
                laneCenterX + cz.dirX * (along - segLen * 0.5f),
                laneCenterY + cz.dirY * (along - segLen * 0.5f)
            )
            val end = Offset(
                laneCenterX + cz.dirX * (along + segLen * 0.5f),
                laneCenterY + cz.dirY * (along + segLen * 0.5f)
            )
            drawLine(
                color = palette.currentTint.copy(alpha = alpha),
                start = start,
                end = end,
                strokeWidth = 2.6f,
                cap = StrokeCap.Round
            )
            // Small soft directional tip
            val tipBack = radiusPx * 0.08f
            val wing = radiusPx * 0.06f
            drawLine(
                color = palette.currentTint.copy(alpha = alpha * 0.9f),
                start = end,
                end = Offset(end.x - cz.dirX * tipBack + perpX * wing, end.y - cz.dirY * tipBack + perpY * wing),
                strokeWidth = 2.2f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = palette.currentTint.copy(alpha = alpha * 0.9f),
                start = end,
                end = Offset(end.x - cz.dirX * tipBack - perpX * wing, end.y - cz.dirY * tipBack - perpY * wing),
                strokeWidth = 2.2f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawGlowPlant(
    gp: GlowPlantEntity,
    palette: PondVisualPalette,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(gp.x, gp.y)
    val radiusPx = gp.radius * scale
    val intensity = gp.glowIntensity.coerceIn(0.15f, 1f)

    // Soft underwater bioluminescent bloom halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                palette.glowPlantCore.copy(alpha = 0.42f * intensity),
                palette.glowPlantCore.copy(alpha = 0.10f * intensity),
                Color.Transparent
            ),
            center = center,
            radius = radiusPx * (2.2f + intensity * 1.4f)
        ),
        radius = radiusPx * (2.2f + intensity * 1.4f),
        center = center
    )

    // Delicate 5-frond submerged star-reed
    for (i in 0 until 5) {
        val angle = i * (2f * PI.toFloat() / 5f) + 0.3f
        val tip = Offset(
            center.x + cos(angle) * radiusPx * 0.9f,
            center.y + sin(angle) * radiusPx * 0.9f
        )
        drawLine(
            color = palette.glowPlantCore.copy(alpha = 0.35f + intensity * 0.45f),
            start = center,
            end = tip,
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = palette.glowPlantCore.copy(alpha = 0.45f + intensity * 0.55f),
            radius = radiusPx * 0.16f,
            center = tip
        )
    }
}

private fun DrawScope.drawLilyPad(
    pad: LilyPadEntity,
    palette: PondVisualPalette,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(pad.x, pad.y)
    val r = pad.radius * scale
    val startDeg = Math.toDegrees(pad.notchAngle.toDouble()).toFloat()

    // Soft underwater shadow
    drawCircle(
        color = Color(0x3602080E),
        radius = r * 1.04f,
        center = Offset(center.x + r * 0.10f, center.y + r * 0.14f)
    )

    // Notched lily pad disc
    drawArc(
        brush = Brush.radialGradient(
            colors = listOf(palette.lilyPadVein.copy(alpha = 0.88f), palette.lilyPadBase),
            center = Offset(center.x - r * 0.2f, center.y - r * 0.2f),
            radius = r * 1.3f
        ),
        startAngle = startDeg + 16f,
        sweepAngle = 328f,
        useCenter = true,
        topLeft = Offset(center.x - r, center.y - r),
        size = Size(r * 2f, r * 2f)
    )

    // Subtle veins
    for (i in 1..6) {
        val a = Math.toRadians((startDeg + 35f + i * 48f).toDouble())
        drawLine(
            color = palette.lilyPadVein.copy(alpha = 0.32f),
            start = center,
            end = Offset(center.x + cos(a).toFloat() * r * 0.80f, center.y + sin(a).toFloat() * r * 0.80f),
            strokeWidth = 1.6f
        )
    }

    // Subtle luminous rim if this lily pad is a gentle moving obstacle
    if (pad.isObstacle) {
        drawArc(
            color = palette.rippleColor.copy(alpha = 0.28f),
            startAngle = startDeg + 16f,
            sweepAngle = 328f,
            useCenter = false,
            topLeft = Offset(center.x - r, center.y - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = 2.2f)
        )
    }
}

private fun DrawScope.drawStone(
    stone: StoneEntity,
    palette: PondVisualPalette,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(stone.x, stone.y)
    val r = stone.radius * scale

    // Submerged water contact shadow & gentle waterline rim
    drawCircle(
        color = Color(0x5202080E),
        radius = r * 1.12f,
        center = Offset(center.x + r * 0.08f, center.y + r * 0.14f)
    )
    drawCircle(
        color = palette.rippleColor.copy(alpha = 0.14f),
        radius = r * 1.07f,
        center = center,
        style = Stroke(width = 2.2f)
    )

    // Smooth organic river stone body
    rotate(degrees = Math.toDegrees(stone.seedAngle.toDouble()).toFloat(), pivot = center) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(palette.stoneHighlight, palette.stoneMid, palette.stoneDark),
                center = Offset(center.x - r * 0.28f, center.y - r * 0.28f),
                radius = r * 1.35f
            ),
            topLeft = Offset(center.x - r, center.y - r * 0.94f),
            size = Size(r * 2f, r * 1.88f)
        )

        // Subtle wet specular sheen on upper-left shoulder
        drawOval(
            color = Color(0x28FFFFFF),
            topLeft = Offset(center.x - r * 0.56f, center.y - r * 0.58f),
            size = Size(r * 0.62f, r * 0.34f)
        )
    }
}

private fun DrawScope.drawFlower(
    flower: FlowerEntity,
    style: FlowerStyle,
    highContrast: Boolean,
    time: Float,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(flower.x, flower.y)
    val captureR = flower.captureRadius * scale
    val sp = seedPaletteFor(flower.color)
    val bloom = flower.bloomProgress.coerceIn(0f, 1f)
    val awaken = flower.moonAwakening.coerceIn(0.25f, 1f)

    // Gentle inviting capture ring around waiting flowers
    if (!flower.isBloomed) {
        val breathe = 1f + sin(time * 2.1f + flower.id) * 0.045f
        drawCircle(
            color = sp.halo.copy(alpha = 0.18f * awaken),
            radius = captureR * breathe,
            center = center,
            style = Stroke(width = 2.2f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(sp.halo.copy(alpha = 0.22f * awaken), Color.Transparent),
                center = center,
                radius = captureR * 1.1f
            ),
            radius = captureR * 1.1f,
            center = center
        )
    } else {
        // Luminous bloom aura when flower has received its seed
        val auraR = captureR * (1.25f + bloom * 0.55f + flower.pulseTimer * 0.45f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    sp.core.copy(alpha = 0.42f * bloom),
                    sp.halo.copy(alpha = 0.22f * bloom),
                    Color.Transparent
                ),
                center = center,
                radius = auraR
            ),
            radius = auraR,
            center = center
        )
    }

    // Small supporting sepal pad underneath flower
    val baseRadius = captureR * (0.48f + bloom * 0.26f)
    drawCircle(
        color = Color(0x45143534),
        radius = baseRadius * 1.08f,
        center = Offset(center.x + 2f, center.y + 4f)
    )

    val petalCount = when (style) {
        FlowerStyle.LOTUS -> 8
        FlowerStyle.STARLIGHT_LILY -> 6
        FlowerStyle.WATER_CAMELLIA -> 10
    }
    val petalSpread = captureR * (0.36f + bloom * 0.44f)
    val petalWidth = when (style) {
        FlowerStyle.LOTUS -> petalSpread * 0.54f
        FlowerStyle.STARLIGHT_LILY -> petalSpread * 0.36f
        FlowerStyle.WATER_CAMELLIA -> petalSpread * 0.62f
    }

    // Outer layer of petals
    for (i in 0 until petalCount) {
        val deg = (i * 360f / petalCount) + Math.toDegrees(flower.rotationOffset.toDouble()).toFloat() + bloom * 18f
        rotate(degrees = deg, pivot = center) {
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        sp.petalInner.copy(alpha = (0.72f + bloom * 0.25f) * awaken),
                        sp.petalOuter.copy(alpha = (0.58f + bloom * 0.35f) * awaken)
                    ),
                    startY = center.y - petalSpread,
                    endY = center.y
                ),
                topLeft = Offset(center.x - petalWidth * 0.5f, center.y - petalSpread),
                size = Size(petalWidth, petalSpread * 0.96f)
            )
        }
    }

    // Inner unfurling petals
    val innerSpread = petalSpread * (0.58f + bloom * 0.18f)
    for (i in 0 until petalCount) {
        val deg = (i * 360f / petalCount) + (180f / petalCount) + Math.toDegrees(flower.rotationOffset.toDouble()).toFloat()
        rotate(degrees = deg, pivot = center) {
            drawOval(
                color = sp.petalInner.copy(alpha = (0.55f + bloom * 0.42f) * awaken),
                topLeft = Offset(center.x - petalWidth * 0.36f, center.y - innerSpread),
                size = Size(petalWidth * 0.72f, innerSpread * 0.92f)
            )
        }
    }

    // Warm flower stamen center
    drawCircle(
        color = sp.core.copy(alpha = (0.75f + bloom * 0.25f) * awaken),
        radius = captureR * (0.16f + bloom * 0.08f),
        center = center
    )

    // Moon Flower silver crescent indicator before awakening
    if (flower.isMoonFlower && !flower.isBloomed) {
        drawCircle(
            color = Color(0xA8E0F0FF),
            radius = captureR * 0.68f,
            center = center,
            style = Stroke(width = 1.6f)
        )
    }

    // High Contrast matching symbol inside flower center
    if (highContrast && !flower.isBloomed) {
        drawHighContrastSymbol(
            center = center,
            radius = captureR * 0.22f,
            symbolIndex = flower.color.symbolIndex,
            color = Color(0xFF0A1D26)
        )
    }
}

private fun DrawScope.drawSeed(
    seed: SeedEntity,
    highContrast: Boolean,
    reducedMotion: Boolean,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val sp = seedPaletteFor(seed.color)
    val bobOffset = if (reducedMotion || seed.captureState != CaptureState.FREE) {
        0f
    } else {
        sin(seed.bobPhase) * 0.0055f * scale
    }
    val captureFade = if (seed.captureState == CaptureState.CAPTURING) {
        (1f - seed.captureProgress).coerceIn(0f, 1f)
    } else {
        1f
    }

    // Silky fading motion trail
    val count = seed.trailCapacity
    for (i in 0 until count - 1) {
        val idxA = (seed.trailHead - i + count) % count
        val idxB = (seed.trailHead - i - 1 + count) % count
        val a = toScreen(seed.trailX[idxA], seed.trailY[idxA])
        val b = toScreen(seed.trailX[idxB], seed.trailY[idxB])
        val t = 1f - (i.toFloat() / count)
        drawLine(
            color = sp.halo.copy(alpha = t * t * 0.38f * captureFade),
            start = a,
            end = b,
            strokeWidth = (seed.radius * scale * 0.9f * t).coerceAtLeast(1.5f),
            cap = StrokeCap.Round
        )
    }

    val rawPos = toScreen(seed.x, seed.y)
    val pos = Offset(rawPos.x, rawPos.y + bobOffset)
    val r = seed.radius * scale * (0.85f + 0.15f * captureFade)
    val glowRadius = r * (2.6f + seed.pulseGlow * 1.1f)

    // Soft bioluminescent aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                sp.halo.copy(alpha = (0.58f + seed.pulseGlow * 0.28f) * captureFade),
                sp.halo.copy(alpha = 0.14f * captureFade),
                Color.Transparent
            ),
            center = pos,
            radius = glowRadius
        ),
        radius = glowRadius,
        center = pos
    )

    // Outer seed shell
    drawCircle(
        color = sp.petalInner.copy(alpha = 0.88f * captureFade),
        radius = r * 0.72f,
        center = pos
    )

    // Luminous inner light core
    drawCircle(
        color = sp.core.copy(alpha = 0.98f * captureFade),
        radius = r * 0.45f,
        center = pos
    )

    // Subtle weight ring indicator if seed is extra-light or heavier
    if (seed.mass < 0.9f) {
        drawCircle(
            color = Color.White.copy(alpha = 0.40f * captureFade),
            radius = r * 1.05f,
            center = pos,
            style = Stroke(width = 1.4f)
        )
    } else if (seed.mass > 1.15f) {
        drawCircle(
            color = sp.petalOuter.copy(alpha = 0.65f * captureFade),
            radius = r * 0.92f,
            center = pos,
            style = Stroke(width = 2.8f)
        )
    }

    if (highContrast) {
        drawHighContrastSymbol(
            center = pos,
            radius = r * 0.42f,
            symbolIndex = seed.color.symbolIndex,
            color = Color(0xFF0A1D26)
        )
    }
}

private fun DrawScope.drawHighContrastSymbol(
    center: Offset,
    radius: Float,
    symbolIndex: Int,
    color: Color
) {
    when (symbolIndex % 4) {
        0 -> { // Crisp ring
            drawCircle(color = color, radius = radius * 0.75f, center = center, style = Stroke(width = 2.4f))
        }
        1 -> { // Diamond
            val path = Path().apply {
                moveTo(center.x, center.y - radius)
                lineTo(center.x + radius, center.y)
                lineTo(center.x, center.y + radius)
                lineTo(center.x - radius, center.y)
                close()
            }
            drawPath(path, color = color, style = Stroke(width = 2.4f))
        }
        2 -> { // Triangle
            val path = Path().apply {
                moveTo(center.x, center.y - radius)
                lineTo(center.x + radius * 0.92f, center.y + radius * 0.78f)
                lineTo(center.x - radius * 0.92f, center.y + radius * 0.78f)
                close()
            }
            drawPath(path, color = color, style = Stroke(width = 2.4f))
        }
        else -> { // Plus / star cross
            drawLine(
                color = color,
                start = Offset(center.x - radius, center.y),
                end = Offset(center.x + radius, center.y),
                strokeWidth = 2.4f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(center.x, center.y - radius),
                end = Offset(center.x, center.y + radius),
                strokeWidth = 2.4f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawRipple(
    ripple: RippleEntity,
    palette: PondVisualPalette,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(ripple.originX, ripple.originY)
    val r = ripple.radius * scale
    val alpha = ripple.alpha
    if (alpha <= 0.005f || r <= 1f) return

    // Primary expanding crest
    drawCircle(
        color = palette.rippleColor.copy(alpha = alpha * 0.58f),
        radius = r,
        center = center,
        style = Stroke(width = 3.2f * (0.4f + alpha * 0.6f))
    )

    // Delicate inner trailing echo ring
    if (r > 18f) {
        drawCircle(
            color = palette.rippleColor.copy(alpha = alpha * 0.28f),
            radius = r * 0.76f,
            center = center,
            style = Stroke(width = 1.8f)
        )
    }

    // Soft bright specular arc along upper-left edge
    drawArc(
        color = Color.White.copy(alpha = alpha * 0.36f),
        startAngle = 205f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(center.x - r, center.y - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = 2.6f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawFloatingLeaf(
    center: Offset,
    sizePx: Float,
    angleRad: Float,
    tint: Color
) {
    rotate(degrees = Math.toDegrees(angleRad.toDouble()).toFloat(), pivot = center) {
        drawOval(
            color = Color(0x2802080E),
            topLeft = Offset(center.x - sizePx + 2f, center.y - sizePx * 0.42f + 4f),
            size = Size(sizePx * 2f, sizePx * 0.84f)
        )
        drawOval(
            color = tint.copy(alpha = 0.68f),
            topLeft = Offset(center.x - sizePx, center.y - sizePx * 0.42f),
            size = Size(sizePx * 2f, sizePx * 0.84f)
        )
        drawLine(
            color = Color.White.copy(alpha = 0.22f),
            start = Offset(center.x - sizePx * 0.8f, center.y),
            end = Offset(center.x + sizePx * 0.8f, center.y),
            strokeWidth = 1.1f
        )
    }
}

private fun DrawScope.drawAmbientMotes(
    simulation: PondSimulation,
    palette: PondVisualPalette,
    particleStyle: ParticleStyle,
    time: Float,
    reducedMotion: Boolean,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val count = if (reducedMotion) simulation.motes.size / 2 else simulation.motes.size
    for (i in 0 until count) {
        val m = simulation.motes[i]
        val pos = toScreen(m.x, m.y)
        val twinkle = 0.30f + 0.55f * (0.5f + 0.5f * sin(time * 1.4f + m.phase))
        val r = m.size * scale

        when (particleStyle) {
            ParticleStyle.FIREFLIES -> {
                drawCircle(
                    color = palette.moteColor.copy(alpha = twinkle * 0.25f),
                    radius = r * 3.0f,
                    center = pos
                )
                drawCircle(
                    color = palette.moteColor.copy(alpha = twinkle * 0.85f),
                    radius = r,
                    center = pos
                )
            }
            ParticleStyle.BLOSSOM_PETALS -> {
                rotate(degrees = Math.toDegrees((m.phase * 0.6f).toDouble()).toFloat(), pivot = pos) {
                    drawOval(
                        color = Color(0xFFF6C2D4).copy(alpha = twinkle * 0.65f),
                        topLeft = Offset(pos.x - r * 1.5f, pos.y - r * 0.85f),
                        size = Size(r * 3.0f, r * 1.7f)
                    )
                }
            }
            ParticleStyle.STARLIGHT_MOTES -> {
                drawCircle(
                    color = Color(0xFFDDF5FF).copy(alpha = twinkle * 0.30f),
                    radius = r * 2.4f,
                    center = pos
                )
                drawLine(
                    color = Color.White.copy(alpha = twinkle * 0.8f),
                    start = Offset(pos.x - r * 1.8f, pos.y),
                    end = Offset(pos.x + r * 1.8f, pos.y),
                    strokeWidth = 1.4f
                )
                drawLine(
                    color = Color.White.copy(alpha = twinkle * 0.8f),
                    start = Offset(pos.x, pos.y - r * 1.8f),
                    end = Offset(pos.x, pos.y + r * 1.8f),
                    strokeWidth = 1.4f
                )
            }
        }
    }
}

private fun DrawScope.drawHintIndicator(
    hint: HintTarget,
    palette: PondVisualPalette,
    time: Float,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val tapPos = toScreen(hint.ripplePoint.x, hint.ripplePoint.y)
    val seedPos = toScreen(hint.seedPoint.x, hint.seedPoint.y)
    val pulse = (time * 0.9f) % 1f
    val ringR = (0.025f + pulse * 0.065f) * scale
    val alpha = (1f - pulse) * 0.72f

    // Subtle directional line from suggested tap point toward the seed
    val angle = atan2(seedPos.y - tapPos.y, seedPos.x - tapPos.x)
    val arrowEnd = Offset(
        tapPos.x + cos(angle) * 0.075f * scale,
        tapPos.y + sin(angle) * 0.075f * scale
    )
    drawLine(
        color = Color(0x88FFF0C2),
        start = tapPos,
        end = arrowEnd,
        strokeWidth = 2.4f,
        cap = StrokeCap.Round
    )

    drawCircle(
        color = Color(0xFFFFF0C2).copy(alpha = alpha),
        radius = ringR,
        center = tapPos,
        style = Stroke(width = 2.8f)
    )
    drawCircle(
        color = palette.rippleColor.copy(alpha = 0.78f),
        radius = 0.014f * scale,
        center = tapPos
    )
}
