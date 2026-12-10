package com.example.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.engine.BedPebbleEntity
import com.example.engine.CaptureState
import com.example.engine.CurrentZoneEntity
import com.example.engine.DragonflyEntity
import com.example.engine.FlowerEntity
import com.example.engine.GlowPlantEntity
import com.example.engine.HintTarget
import com.example.engine.KoiEntity
import com.example.engine.LilyPadEntity
import com.example.engine.POND_HEIGHT
import com.example.engine.POND_WIDTH
import com.example.engine.PondSimulation
import com.example.engine.ResonanceBellEntity
import com.example.engine.RippleEntity
import com.example.engine.SeedEntity
import com.example.engine.StoneEntity
import com.example.model.FlowerStyle
import com.example.model.KoiStyle
import com.example.model.ParticleStyle
import com.example.model.PondTheme
import com.example.ui.theme.PondVisualPalette
import com.example.ui.theme.pondPaletteFor
import com.example.ui.theme.seedPaletteFor
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Boutique painterly 2D pond Canvas renderer with pre-allocated Path buffers for 60 FPS smoothness.
 * Layers:
 * 1. Deep pond gradient & submerged riverbed pebbles
 * 2. Articulated underwater koi silhouettes + aquatic depth veil
 * 3. Shimmering caustic light ribbons & gentle current streams
 * 4. Submerged luminous glow plants, dewdrop lily pads & organic mossy river stones
 * 5. Sculpted 3-tier Bezier lotus/lily/camellia flowers with golden pollen stamens
 * 6. Refracted multi-ring capillary ripples & pastel bloom waves
 * 7. Bioluminescent glowing seeds with silky motion ribbons
 * 8. Curved willow leaves, burst particles, fireflies/petals & subtle hint ring
 */
@Composable
fun PondCanvas(
    simulation: PondSimulation,
    frameTick: Long,
    theme: PondTheme,
    flowerStyle: FlowerStyle,
    particleStyle: ParticleStyle,
    koiStyle: KoiStyle = KoiStyle.CLASSIC_POND,
    reducedMotion: Boolean,
    highContrast: Boolean,
    enableChargeRipple: Boolean = true,
    onPondTap: (pondX: Float, pondY: Float, power: Float) -> Unit,
    onPondSkim: ((pondX: Float, pondY: Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = pondPaletteFor(theme)
    // Reusable Path objects to avoid any per-frame GC allocations
    val scratchPath = remember { Path() }
    val scratchPath2 = remember { Path() }

    val latestTap by rememberUpdatedState(onPondTap)
    val latestSkim by rememberUpdatedState(onPondSkim)
    val latestChargeEnabled by rememberUpdatedState(enableChargeRipple)

    var isCharging by remember { mutableStateOf(false) }
    var chargePondX by remember { mutableFloatStateOf(0f) }
    var chargePondY by remember { mutableFloatStateOf(0f) }
    var chargeStartNanos by remember { mutableLongStateOf(0L) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Interactive Ripple Garden pond surface" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    val height = size.height.toFloat().coerceAtLeast(1f)
                    val scale = min(width / POND_WIDTH, height / POND_HEIGHT)
                    val offsetX = (width - POND_WIDTH * scale) * 0.5f
                    val offsetY = (height - POND_HEIGHT * scale) * 0.5f

                    val startPx = (down.position.x - offsetX) / scale
                    val startPy = (down.position.y - offsetY) / scale
                    val downNanos = System.nanoTime()

                    var skimming = false
                    var lastSkimX = startPx
                    var lastSkimY = startPy
                    var releasePx = startPx
                    var releasePy = startPy

                    if (latestChargeEnabled) {
                        chargePondX = startPx
                        chargePondY = startPy
                        chargeStartNanos = downNanos
                        isCharging = true
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val curPx = (change.position.x - offsetX) / scale
                        val curPy = (change.position.y - offsetY) / scale
                        releasePx = curPx
                        releasePy = curPy

                        val dragDistPx = hypot(change.position.x - down.position.x, change.position.y - down.position.y)
                        val skimCallback = latestSkim
                        if (!skimming && skimCallback != null && dragDistPx > 28f) {
                            skimming = true
                            isCharging = false
                        }

                        if (skimming && skimCallback != null) {
                            if (hypot(curPx - lastSkimX, curPy - lastSkimY) >= 0.085f) {
                                lastSkimX = curPx
                                lastSkimY = curPy
                                skimCallback(curPx, curPy)
                            }
                        } else if (isCharging) {
                            chargePondX = curPx
                            chargePondY = curPy
                        }

                        if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                            if (!skimming) {
                                val holdSec = (System.nanoTime() - downNanos) / 1_000_000_000f
                                val power = if (latestChargeEnabled && holdSec > 0.14f) {
                                    ((holdSec - 0.14f) / 0.72f).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                latestTap(releasePx, releasePy, power)
                            }
                            isCharging = false
                            break
                        }
                    }
                    isCharging = false
                }
            }
    ) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val scale = min(size.width / POND_WIDTH, size.height / POND_HEIGHT)
        val offsetX = (size.width - POND_WIDTH * scale) * 0.5f
        val offsetY = (size.height - POND_HEIGHT * scale) * 0.5f
        val t = simulation.elapsedTime

        fun toScreen(px: Float, py: Float) = Offset(offsetX + px * scale, offsetY + py * scale)

        // LAYER 1: Deep pond basin & faint submerged riverbed pebbles
        drawWaterBackdrop(palette, t, reducedMotion)
        for (pebble in simulation.bedPebbles) {
            drawSubmergedBedPebble(pebble, palette, scale, ::toScreen)
        }

        // LAYER 2: Graceful underwater articulated koi + subtle aquatic depth veil
        for (koi in simulation.koiList) {
            drawUnderwaterKoi(koi, theme, koiStyle, scale, scratchPath, ::toScreen)
        }
        // Soft water-depth tint over koi & bed so surface objects read crisply
        drawRect(color = palette.waterMid.copy(alpha = 0.24f))

        // LAYER 3: Organic shimmering caustic light bands & water currents
        drawWaterCaustics(palette, t, reducedMotion, scratchPath)
        for (cz in simulation.currents) {
            drawCurrentZone(cz, palette, scale, ::toScreen)
        }

        // LAYER 4A: Submerged luminous glow plants
        for (gp in simulation.glowPlants) {
            drawGlowPlant(gp, palette, t, scale, ::toScreen)
        }

        // LAYER 4B: Sculpted lily pads with dewdrops
        for (pad in simulation.lilyPads) {
            drawLilyPad(pad, palette, scale, ::toScreen)
        }

        // LAYER 4C: Sculpted organic river stones with moss & waterline meniscus
        for (stone in simulation.stones) {
            drawOrganicStone(stone, palette, scale, scratchPath, ::toScreen)
        }

        // LAYER 4D: Golden Resonance Bells (Lotus Chimes)
        for (bell in simulation.bells) {
            drawResonanceBell(bell, t, scale, ::toScreen)
        }

        // LAYER 5: Sculpted 3-tier Bezier flowers (Lotus, Starlight Lily, Water Camellia)
        for (flower in simulation.flowers) {
            drawSculptedFlower(
                flower = flower,
                style = flowerStyle,
                highContrast = highContrast,
                time = t,
                scale = scale,
                petalPath = scratchPath,
                symbolPath = scratchPath2,
                toScreen = ::toScreen
            )
        }

        // LAYER 6: Refracted multi-ring capillary ripples & blossom shockwaves
        for (ripple in simulation.ripplePool) {
            if (ripple.active) {
                drawCapillaryRipple(ripple, palette, scale, ::toScreen)
            }
        }

        // LAYER 7: Bioluminescent floating seeds with continuous glowing silk trails
        for (seed in simulation.seeds) {
            if (seed.captureState != CaptureState.COLLECTED) {
                drawSeed(
                    seed = seed,
                    highContrast = highContrast,
                    reducedMotion = reducedMotion,
                    scale = scale,
                    symbolPath = scratchPath2,
                    toScreen = ::toScreen
                )
            }
        }

        // LAYER 8: Sculpted willow leaves, bloom bursts & ambient motes
        for (leaf in simulation.leaves) {
            val pos = toScreen(leaf.x, leaf.y)
            val tint = palette.leafTints[leaf.tintIndex % palette.leafTints.size]
            drawSculptedLeaf(pos, leaf.size * scale, leaf.angle, tint, scratchPath)
        }

        for (p in simulation.burstPool) {
            if (!p.active) continue
            val progress = (p.age / p.lifetime).coerceIn(0f, 1f)
            val alpha = (1f - progress) * (1f - progress)
            val sp = seedPaletteFor(p.color)
            val pos = toScreen(p.x, p.y)
            val r = p.size * scale * (1f - progress * 0.35f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(sp.halo.copy(alpha = alpha * 0.55f), Color.Transparent),
                    center = pos,
                    radius = r * 2.8f
                ),
                radius = r * 2.8f,
                center = pos
            )
            drawCircle(
                color = sp.core.copy(alpha = alpha * 0.95f),
                radius = r,
                center = pos
            )
        }

        drawAmbientMotes(simulation, palette, particleStyle, t, reducedMotion, scale, scratchPath, ::toScreen)

        // Delicate translucent dragonfly gliding above the pond
        if (simulation.dragonfly.presenceAlpha > 0.01f) {
            drawDragonfly(simulation.dragonfly, scale, ::toScreen)
        }

        // Live press-and-hold charged ripple preview ring
        if (isCharging && enableChargeRipple) {
            val holdSec = (System.nanoTime() - chargeStartNanos) / 1_000_000_000f
            if (holdSec > 0.14f) {
                val power = ((holdSec - 0.14f) / 0.72f).coerceIn(0f, 1f)
                drawChargePreviewRing(chargePondX, chargePondY, power, palette, scale, ::toScreen)
            }
        }

        // Subtle pulsing hint ring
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

    // Slow breathing sunlight/moonlight canopy reflection
    val driftX = if (reducedMotion) 0f else sin(time * 0.19f) * size.width * 0.09f
    val driftY = if (reducedMotion) 0f else cos(time * 0.14f) * size.height * 0.045f
    val glowCenter = Offset(size.width * 0.72f + driftX, size.height * 0.16f + driftY)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(palette.atmosphericGlow, Color.Transparent),
            center = glowCenter,
            radius = size.maxDimension * 0.82f
        )
    )

    // Secondary soft counter-light reflection in lower left for depth
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(palette.causticHighlight.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(size.width * 0.18f - driftX * 0.5f, size.height * 0.84f),
            radius = size.maxDimension * 0.55f
        )
    )

    // Soft painterly basin vignette
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0x5202080E)),
            center = Offset(size.width * 0.5f, size.height * 0.5f),
            radius = size.maxDimension * 0.76f
        )
    )
}

private fun DrawScope.drawSubmergedBedPebble(
    pebble: BedPebbleEntity,
    palette: PondVisualPalette,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val pos = toScreen(pebble.x, pebble.y)
    val rx = pebble.radiusX * scale
    val ry = pebble.radiusY * scale
    val shade = when (pebble.shadeIndex) {
        0 -> palette.waterDeep
        1 -> palette.stoneDark
        else -> Color(0xFF0A1B24)
    }
    rotate(degrees = Math.toDegrees(pebble.angle.toDouble()).toFloat(), pivot = pos) {
        drawOval(
            color = shade.copy(alpha = 0.24f),
            topLeft = Offset(pos.x - rx, pos.y - ry),
            size = Size(rx * 2f, ry * 2f)
        )
    }
}

private fun DrawScope.drawUnderwaterKoi(
    koi: KoiEntity,
    theme: PondTheme,
    koiStyle: KoiStyle,
    scale: Float,
    path: Path,
    toScreen: (Float, Float) -> Offset
) {
    val (bodyColor, spotColor) = when (koiStyle) {
        KoiStyle.CLASSIC_POND -> when (koi.variant % 3) {
            0 -> (if (theme == PondTheme.MOONLIT) Color(0xFF8CA8C4) else Color(0xFFE09F84)) to Color(0xFFD96B52)
            1 -> (if (theme == PondTheme.MOONLIT) Color(0xFFC8DDF0) else Color(0xFFE8CA8C)) to Color(0xFFF5E6C8)
            else -> Color(0xFFBBD6DE) to Color(0xFF7B9EB2)
        }
        KoiStyle.IMPERIAL_CALICO -> when (koi.variant % 3) {
            0 -> Color(0xFFFFF2F4) to Color(0xFFE6534B)
            1 -> Color(0xFFFDF0E6) to Color(0xFF393E4A)
            else -> Color(0xFFFFE4EC) to Color(0xFFE8736B)
        }
        KoiStyle.GOLDEN_MONARCH -> when (koi.variant % 3) {
            0 -> Color(0xFFF4C563) to Color(0xFFD8792A)
            1 -> Color(0xFFFBE29A) to Color(0xFFC98B2B)
            else -> Color(0xFFE8A54B) to Color(0xFFFFF0C2)
        }
        KoiStyle.CELESTIAL_SILVER -> when (koi.variant % 3) {
            0 -> Color(0xFFDCEEF8) to Color(0xFF8AC8DC)
            1 -> Color(0xFFEAF7FA) to Color(0xFFA7DED5)
            else -> Color(0xFFC5DCEB) to Color(0xFFFFFFFF)
        }
    }
    val koiAlpha = when (theme) {
        PondTheme.MORNING, PondTheme.SAKURA_SPRING -> 0.36f
        PondTheme.TWILIGHT, PondTheme.AUTUMN_MAPLE -> 0.31f
        PondTheme.MOONLIT, PondTheme.WINTER_LANTERNS -> 0.28f
    }

    val n = koi.segmentCount
    val widthProfile = floatArrayOf(0.18f, 0.23f, 0.21f, 0.16f, 0.11f, 0.065f, 0.03f)

    // Draw soft underwater shadow offset beneath koi
    for (s in 0 until n) {
        val pt = toScreen(koi.spineX[s], koi.spineY[s])
        val r = koi.size * widthProfile[s] * scale
        drawCircle(
            color = Color(0x1E02070C),
            radius = r * 1.1f,
            center = Offset(pt.x + 8f, pt.y + 12f)
        )
    }

    // Translucent sweeping pectoral fins on segment 1
    val finCenter = toScreen(koi.spineX[1], koi.spineY[1])
    val headPt = toScreen(koi.spineX[0], koi.spineY[0])
    val bodyAngle = atan2(headPt.y - finCenter.y, headPt.x - finCenter.x)
    val finLength = koi.size * 0.42f * scale
    val finSway = sin(koi.swimPhase * 0.9f) * 10f
    for (side in listOf(-1f, 1f)) {
        val deg = Math.toDegrees(bodyAngle.toDouble()).toFloat() + side * (112f + finSway)
        rotate(degrees = deg, pivot = finCenter) {
            drawOval(
                color = bodyColor.copy(alpha = koiAlpha * 0.65f),
                topLeft = Offset(finCenter.x, finCenter.y - finLength * 0.24f),
                size = Size(finLength, finLength * 0.48f)
            )
        }
    }

    // Flowing forked tail fin trailing behind the last spine segment
    val tailBase = toScreen(koi.spineX[n - 1], koi.spineY[n - 1])
    val prevTail = toScreen(koi.spineX[n - 2], koi.spineY[n - 2])
    val tailDirX = tailBase.x - prevTail.x
    val tailDirY = tailBase.y - prevTail.y
    val tailLen = hypot(tailDirX, tailDirY).coerceAtLeast(1f)
    val tnx = tailDirX / tailLen
    val tny = tailDirY / tailLen
    val tpx = -tny
    val tpy = tnx
    val tailReach = koi.size * 0.44f * scale
    val tailSpread = koi.size * 0.24f * scale

    path.reset()
    path.moveTo(tailBase.x, tailBase.y)
    path.quadraticTo(
        tailBase.x + tnx * tailReach * 0.55f + tpx * tailSpread * 0.7f,
        tailBase.y + tny * tailReach * 0.55f + tpy * tailSpread * 0.7f,
        tailBase.x + tnx * tailReach + tpx * tailSpread,
        tailBase.y + tny * tailReach + tpy * tailSpread
    )
    path.quadraticTo(
        tailBase.x + tnx * tailReach * 0.65f,
        tailBase.y + tny * tailReach * 0.65f,
        tailBase.x + tnx * tailReach - tpx * tailSpread,
        tailBase.y + tny * tailReach - tpy * tailSpread
    )
    path.quadraticTo(
        tailBase.x + tnx * tailReach * 0.55f - tpx * tailSpread * 0.7f,
        tailBase.y + tny * tailReach * 0.55f - tpy * tailSpread * 0.7f,
        tailBase.x,
        tailBase.y
    )
    path.close()
    drawPath(path, color = bodyColor.copy(alpha = koiAlpha * 0.72f))

    // Smooth organic tapered koi body using spine circles & connecting segments
    for (s in n - 1 downTo 0) {
        val pt = toScreen(koi.spineX[s], koi.spineY[s])
        val r = koi.size * widthProfile[s] * scale
        drawCircle(
            color = bodyColor.copy(alpha = koiAlpha),
            radius = r,
            center = pt
        )
    }

    // Delicate dappled koi back markings on segments 1 and 3
    val spot1 = toScreen(koi.spineX[1], koi.spineY[1])
    val spot2 = toScreen(koi.spineX[3], koi.spineY[3])
    drawCircle(
        color = spotColor.copy(alpha = koiAlpha * 0.78f),
        radius = koi.size * 0.14f * scale,
        center = spot1
    )
    drawCircle(
        color = spotColor.copy(alpha = koiAlpha * 0.65f),
        radius = koi.size * 0.09f * scale,
        center = spot2
    )
}

private fun DrawScope.drawWaterCaustics(
    palette: PondVisualPalette,
    time: Float,
    reducedMotion: Boolean,
    path: Path
) {
    val speed = if (reducedMotion) 0.05f else 0.24f
    // Soft undulating caustic light ribbons drifting gracefully across the pond
    for (band in 0 until 4) {
        val phase = time * speed + band * 1.55f
        val baseY = size.height * (0.15f + band * 0.23f)
        path.reset()
        path.moveTo(-20f, baseY + sin(phase) * 28f)
        val steps = 6
        for (i in 1..steps) {
            val frac = i.toFloat() / steps
            val x = -20f + (size.width + 40f) * frac
            val wave = sin(phase + frac * 4.2f) * 26f + cos(phase * 0.7f - frac * 3.1f) * 14f
            path.lineTo(x, baseY + wave)
        }
        drawPath(
            path = path,
            color = palette.causticHighlight.copy(alpha = 0.09f),
            style = Stroke(width = 24f + (band % 2) * 12f, cap = StrokeCap.Round)
        )
        drawPath(
            path = path,
            color = palette.causticHighlight.copy(alpha = 0.07f),
            style = Stroke(width = 5f, cap = StrokeCap.Round)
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

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.currentTint.copy(alpha = 0.18f), Color.Transparent),
            center = center,
            radius = radiusPx
        ),
        radius = radiusPx,
        center = center
    )

    val perpX = -cz.dirY
    val perpY = cz.dirX
    for (lane in -1..1) {
        val laneOffset = lane * radiusPx * 0.35f
        val laneCenterX = center.x + perpX * laneOffset
        val laneCenterY = center.y + perpY * laneOffset

        for (seg in 0 until 2) {
            val progress = (cz.flowPhase + seg * 0.5f + (lane + 1) * 0.16f) % 1f
            val alpha = sin(progress * PI.toFloat()).coerceIn(0f, 1f) * 0.56f
            val along = (progress - 0.5f) * radiusPx * 1.25f
            val segLen = radiusPx * 0.34f
            val start = Offset(
                laneCenterX + cz.dirX * (along - segLen * 0.5f),
                laneCenterY + cz.dirY * (along - segLen * 0.5f)
            )
            val end = Offset(
                laneCenterX + cz.dirX * (along + segLen * 0.5f),
                laneCenterY + cz.dirY * (along + segLen * 0.5f)
            )
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, palette.currentTint.copy(alpha = alpha)),
                    start = start,
                    end = end
                ),
                start = start,
                end = end,
                strokeWidth = 3.0f,
                cap = StrokeCap.Round
            )
            val tipBack = radiusPx * 0.075f
            val wing = radiusPx * 0.055f
            drawLine(
                color = palette.currentTint.copy(alpha = alpha * 0.9f),
                start = end,
                end = Offset(end.x - cz.dirX * tipBack + perpX * wing, end.y - cz.dirY * tipBack + perpY * wing),
                strokeWidth = 2.0f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = palette.currentTint.copy(alpha = alpha * 0.9f),
                start = end,
                end = Offset(end.x - cz.dirX * tipBack - perpX * wing, end.y - cz.dirY * tipBack - perpY * wing),
                strokeWidth = 2.0f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawGlowPlant(
    gp: GlowPlantEntity,
    palette: PondVisualPalette,
    time: Float,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(gp.x, gp.y)
    val radiusPx = gp.radius * scale
    val intensity = gp.glowIntensity.coerceIn(0.16f, 1f)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                palette.glowPlantCore.copy(alpha = 0.45f * intensity),
                palette.glowPlantCore.copy(alpha = 0.12f * intensity),
                Color.Transparent
            ),
            center = center,
            radius = radiusPx * (2.3f + intensity * 1.5f)
        ),
        radius = radiusPx * (2.3f + intensity * 1.5f),
        center = center
    )

    for (i in 0 until 6) {
        val sway = sin(time * 1.2f + i * 1.1f) * 0.08f
        val angle = i * (2f * PI.toFloat() / 6f) + 0.25f + sway
        val tip = Offset(
            center.x + cos(angle) * radiusPx * 0.95f,
            center.y + sin(angle) * radiusPx * 0.95f
        )
        drawLine(
            color = palette.glowPlantCore.copy(alpha = 0.30f + intensity * 0.48f),
            start = center,
            end = tip,
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.35f + intensity * 0.62f),
            radius = radiusPx * (0.12f + intensity * 0.08f),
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

    // Soft deep water shadow
    drawCircle(
        color = Color(0x4202080E),
        radius = r * 1.07f,
        center = Offset(center.x + r * 0.10f, center.y + r * 0.15f)
    )

    // Subtle dark-rimmed chlorophyll gradient pad
    drawArc(
        brush = Brush.radialGradient(
            colors = listOf(
                palette.lilyPadVein.copy(alpha = 0.92f),
                palette.lilyPadBase,
                Color(0xFF143531)
            ),
            center = Offset(center.x - r * 0.18f, center.y - r * 0.18f),
            radius = r * 1.18f
        ),
        startAngle = startDeg + 15f,
        sweepAngle = 330f,
        useCenter = true,
        topLeft = Offset(center.x - r, center.y - r),
        size = Size(r * 2f, r * 2f)
    )

    // Delicate curved veins radiating from the notch stem
    for (i in 1..7) {
        val a = Math.toRadians((startDeg + 32f + i * 42f).toDouble())
        val end = Offset(
            center.x + cos(a).toFloat() * r * 0.84f,
            center.y + sin(a).toFloat() * r * 0.84f
        )
        drawLine(
            color = palette.lilyPadVein.copy(alpha = 0.36f),
            start = center,
            end = end,
            strokeWidth = 1.5f,
            cap = StrokeCap.Round
        )
    }

    // Tiny glistening dewdrop resting near the pad shoulder
    val dewAngle = Math.toRadians((startDeg + 145f).toDouble())
    val dewPos = Offset(
        center.x + cos(dewAngle).toFloat() * r * 0.48f,
        center.y + sin(dewAngle).toFloat() * r * 0.48f
    )
    drawCircle(
        color = Color(0x55C9F7F5),
        radius = r * 0.09f,
        center = dewPos
    )
    drawCircle(
        color = Color(0xAAFFFFFF),
        radius = r * 0.035f,
        center = Offset(dewPos.x - r * 0.025f, dewPos.y - r * 0.025f)
    )

    if (pad.isObstacle) {
        drawArc(
            color = palette.rippleColor.copy(alpha = 0.32f),
            startAngle = startDeg + 15f,
            sweepAngle = 330f,
            useCenter = false,
            topLeft = Offset(center.x - r, center.y - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = 2.0f)
        )
    }
}

private fun DrawScope.drawOrganicStone(
    stone: StoneEntity,
    palette: PondVisualPalette,
    scale: Float,
    path: Path,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(stone.x, stone.y)
    val r = stone.radius * scale

    // Helper to build a smooth organic rounded river-rock contour
    fun buildRockPath(targetPath: Path, cx: Float, cy: Float, radius: Float, seed: Float) {
        targetPath.reset()
        val steps = 28
        for (i in 0..steps) {
            val theta = (i.toFloat() / steps) * (2f * PI.toFloat())
            // Gentle 2nd and 3rd harmonic organic pebble contour (stays close to collision circle!)
            val wobble = 1f + 0.075f * cos(2f * theta + seed) + 0.045f * sin(3f * theta - seed * 1.3f)
            val rr = radius * wobble
            val px = cx + cos(theta) * rr
            val py = cy + sin(theta) * rr
            if (i == 0) targetPath.moveTo(px, py) else targetPath.lineTo(px, py)
        }
        targetPath.close()
    }

    // 1. Deep underwater drop shadow
    buildRockPath(path, center.x + r * 0.11f, center.y + r * 0.16f, r * 1.04f, stone.seedAngle)
    drawPath(path, color = Color(0x5A02080E))

    // 2. Subtle refracted waterline meniscus halo around rock base
    buildRockPath(path, center.x, center.y, r * 1.07f, stone.seedAngle)
    drawPath(path, color = palette.rippleColor.copy(alpha = 0.16f), style = Stroke(width = 2.4f))

    // 3. Sculpted river stone body with sunlit radial shading
    buildRockPath(path, center.x, center.y, r, stone.seedAngle)
    drawPath(
        path = path,
        brush = Brush.radialGradient(
            colors = listOf(palette.stoneHighlight, palette.stoneMid, palette.stoneDark),
            center = Offset(center.x - r * 0.30f, center.y - r * 0.30f),
            radius = r * 1.38f
        )
    )

    // 4. Subtle velvet moss cushion nestled on one rock shoulder
    val mossAngle = stone.seedAngle + 2.3f
    val mossCenter = Offset(
        center.x + cos(mossAngle) * r * 0.42f,
        center.y + sin(mossAngle) * r * 0.42f
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.lilyPadVein.copy(alpha = 0.42f), Color.Transparent),
            center = mossCenter,
            radius = r * 0.46f
        ),
        radius = r * 0.46f,
        center = mossCenter
    )

    // 5. Soft wet mineral specular glint on top-left face
    rotate(degrees = -28f, pivot = Offset(center.x - r * 0.28f, center.y - r * 0.32f)) {
        drawOval(
            color = Color(0x32FFFFFF),
            topLeft = Offset(center.x - r * 0.56f, center.y - r * 0.52f),
            size = Size(r * 0.52f, r * 0.24f)
        )
    }
}

private fun DrawScope.drawSculptedFlower(
    flower: FlowerEntity,
    style: FlowerStyle,
    highContrast: Boolean,
    time: Float,
    scale: Float,
    petalPath: Path,
    symbolPath: Path,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(flower.x, flower.y)
    val captureR = flower.captureRadius * scale
    val sp = seedPaletteFor(flower.color)
    val rawBloom = flower.bloomProgress.coerceIn(0f, 1f)
    // Smooth organic spring-like unfurl curve
    val bloom = 1f - (1f - rawBloom).pow(3f)
    val awaken = flower.moonAwakening.coerceIn(0.28f, 1f)

    // Inviting capture ring or luminous bloom radiance
    if (!flower.isBloomed) {
        val breathe = 1f + sin(time * 2.0f + flower.id) * 0.045f
        drawCircle(
            color = sp.halo.copy(alpha = 0.22f * awaken),
            radius = captureR * breathe,
            center = center,
            style = Stroke(width = 2.0f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(sp.halo.copy(alpha = 0.24f * awaken), Color.Transparent),
                center = center,
                radius = captureR * 1.15f
            ),
            radius = captureR * 1.15f,
            center = center
        )
    } else {
        val auraR = captureR * (1.35f + bloom * 0.65f + flower.pulseTimer * 0.50f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    sp.core.copy(alpha = 0.45f * bloom),
                    sp.halo.copy(alpha = 0.24f * bloom),
                    Color.Transparent
                ),
                center = center,
                radius = auraR
            ),
            radius = auraR,
            center = center
        )
    }

    // Soft underwater blossom shadow
    drawCircle(
        color = Color(0x4602080E),
        radius = captureR * (0.48f + bloom * 0.30f),
        center = Offset(center.x + 3f, center.y + 6f)
    )

    val petalCount = when (style) {
        FlowerStyle.LOTUS -> 8
        FlowerStyle.STARLIGHT_LILY -> 6
        FlowerStyle.WATER_CAMELLIA -> 10
    }
    val widthRatio = when (style) {
        FlowerStyle.LOTUS -> 0.42f
        FlowerStyle.STARLIGHT_LILY -> 0.28f
        FlowerStyle.WATER_CAMELLIA -> 0.50f
    }

    fun buildLotusPetal(length: Float, halfWidth: Float) {
        petalPath.reset()
        petalPath.moveTo(center.x, center.y)
        petalPath.cubicTo(
            center.x - halfWidth, center.y - length * 0.30f,
            center.x - halfWidth * 0.82f, center.y - length * 0.78f,
            center.x, center.y - length
        )
        petalPath.cubicTo(
            center.x + halfWidth * 0.82f, center.y - length * 0.78f,
            center.x + halfWidth, center.y - length * 0.30f,
            center.x, center.y
        )
        petalPath.close()
    }

    val baseRotDeg = Math.toDegrees(flower.rotationOffset.toDouble()).toFloat() + bloom * 16f
    val outerLen = captureR * (0.42f + bloom * 0.50f)
    val outerHalfW = outerLen * widthRatio

    // Tier 1: Guard / outer sweeping petals
    buildLotusPetal(outerLen, outerHalfW)
    for (i in 0 until petalCount) {
        val deg = baseRotDeg + i * (360f / petalCount)
        rotate(degrees = deg, pivot = center) {
            drawPath(
                path = petalPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        sp.petalInner.copy(alpha = (0.76f + bloom * 0.22f) * awaken),
                        sp.petalOuter.copy(alpha = (0.64f + bloom * 0.34f) * awaken)
                    ),
                    startY = center.y - outerLen,
                    endY = center.y
                )
            )
            // Delicate petal tip luminous rim
            drawPath(
                path = petalPath,
                color = sp.core.copy(alpha = (0.24f + bloom * 0.24f) * awaken),
                style = Stroke(width = 1.2f)
            )
        }
    }

    // Tier 2: Mid-layer staggered cupped petals
    val midLen = outerLen * 0.78f
    val midHalfW = midLen * (widthRatio * 0.96f)
    buildLotusPetal(midLen, midHalfW)
    for (i in 0 until petalCount) {
        val deg = baseRotDeg + (180f / petalCount) + i * (360f / petalCount)
        rotate(degrees = deg, pivot = center) {
            drawPath(
                path = petalPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        sp.core.copy(alpha = (0.72f + bloom * 0.26f) * awaken),
                        sp.petalInner.copy(alpha = (0.64f + bloom * 0.32f) * awaken),
                        sp.petalOuter.copy(alpha = (0.55f + bloom * 0.35f) * awaken)
                    ),
                    startY = center.y - midLen,
                    endY = center.y
                )
            )
        }
    }

    // Tier 3: Inner crown petals unfurling around the golden heart
    val innerLen = outerLen * (0.44f + bloom * 0.10f)
    val innerHalfW = innerLen * (widthRatio * 0.85f)
    buildLotusPetal(innerLen, innerHalfW)
    for (i in 0 until (petalCount / 2).coerceAtLeast(4)) {
        val deg = baseRotDeg + i * (360f / (petalCount / 2).coerceAtLeast(4)) + 12f
        rotate(degrees = deg, pivot = center) {
            drawPath(
                path = petalPath,
                color = sp.core.copy(alpha = (0.68f + bloom * 0.30f) * awaken)
            )
        }
    }

    // Beaded golden stamen ring when blooming
    if (bloom > 0.15f) {
        val ringR = captureR * (0.14f + bloom * 0.11f)
        for (dot in 0 until 8) {
            val a = dot * (2f * PI.toFloat() / 8f) + time * 0.12f
            drawCircle(
                color = Color(0xFFFFE59E).copy(alpha = bloom * 0.92f),
                radius = captureR * 0.038f,
                center = Offset(center.x + cos(a) * ringR, center.y + sin(a) * ringR)
            )
        }
    }

    // Warm pearlescent heart
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.95f * awaken), sp.core.copy(alpha = 0.85f * awaken)),
            center = center,
            radius = captureR * (0.15f + bloom * 0.08f)
        ),
        radius = captureR * (0.15f + bloom * 0.08f),
        center = center
    )

    if (flower.isMoonFlower && !flower.isBloomed) {
        drawCircle(
            color = Color(0xB8E0F2FF),
            radius = captureR * 0.72f,
            center = center,
            style = Stroke(width = 1.6f)
        )
    }

    if (highContrast && !flower.isBloomed) {
        drawHighContrastSymbol(
            center = center,
            radius = captureR * 0.22f,
            symbolIndex = flower.color.symbolIndex,
            color = Color(0xFF0A1D26),
            path = symbolPath
        )
    }
}

private fun DrawScope.drawSeed(
    seed: SeedEntity,
    highContrast: Boolean,
    reducedMotion: Boolean,
    scale: Float,
    symbolPath: Path,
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

    // Continuous tapered bioluminescent silk ribbon trail
    val count = seed.trailCapacity
    for (i in 0 until count - 1) {
        val idxA = (seed.trailHead - i + count) % count
        val idxB = (seed.trailHead - i - 1 + count) % count
        val a = toScreen(seed.trailX[idxA], seed.trailY[idxA])
        val b = toScreen(seed.trailX[idxB], seed.trailY[idxB])
        val t = 1f - (i.toFloat() / count)
        drawLine(
            color = sp.halo.copy(alpha = t * t * 0.44f * captureFade),
            start = a,
            end = b,
            strokeWidth = (seed.radius * scale * 0.92f * t).coerceAtLeast(1.5f),
            cap = StrokeCap.Round
        )
    }

    val rawPos = toScreen(seed.x, seed.y)
    val pos = Offset(rawPos.x, rawPos.y + bobOffset)
    val r = seed.radius * scale * (0.85f + 0.15f * captureFade)
    val glowRadius = r * (2.9f + seed.pulseGlow * 1.25f)

    // Soft layered bioluminescent aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                sp.halo.copy(alpha = (0.64f + seed.pulseGlow * 0.28f) * captureFade),
                sp.halo.copy(alpha = 0.16f * captureFade),
                Color.Transparent
            ),
            center = pos,
            radius = glowRadius
        ),
        radius = glowRadius,
        center = pos
    )

    // Translucent outer pearl shell
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(sp.core.copy(alpha = 0.96f * captureFade), sp.petalInner.copy(alpha = 0.88f * captureFade)),
            center = Offset(pos.x - r * 0.16f, pos.y - r * 0.16f),
            radius = r * 0.86f
        ),
        radius = r * 0.74f,
        center = pos
    )

    // Bright specular pearl glint
    drawCircle(
        color = Color.White.copy(alpha = 0.92f * captureFade),
        radius = r * 0.30f,
        center = Offset(pos.x - r * 0.15f, pos.y - r * 0.15f)
    )

    if (seed.mass < 0.9f) {
        drawCircle(
            color = Color.White.copy(alpha = 0.45f * captureFade),
            radius = r * 1.08f,
            center = pos,
            style = Stroke(width = 1.4f)
        )
    } else if (seed.mass > 1.15f) {
        drawCircle(
            color = sp.petalOuter.copy(alpha = 0.72f * captureFade),
            radius = r * 0.94f,
            center = pos,
            style = Stroke(width = 2.8f)
        )
    }

    if (highContrast) {
        drawHighContrastSymbol(
            center = pos,
            radius = r * 0.42f,
            symbolIndex = seed.color.symbolIndex,
            color = Color(0xFF0A1D26),
            path = symbolPath
        )
    }
}

private fun DrawScope.drawHighContrastSymbol(
    center: Offset,
    radius: Float,
    symbolIndex: Int,
    color: Color,
    path: Path
) {
    when (symbolIndex % 4) {
        0 -> drawCircle(color = color, radius = radius * 0.75f, center = center, style = Stroke(width = 2.4f))
        1 -> {
            path.reset()
            path.moveTo(center.x, center.y - radius)
            path.lineTo(center.x + radius, center.y)
            path.lineTo(center.x, center.y + radius)
            path.lineTo(center.x - radius, center.y)
            path.close()
            drawPath(path, color = color, style = Stroke(width = 2.4f))
        }
        2 -> {
            path.reset()
            path.moveTo(center.x, center.y - radius)
            path.lineTo(center.x + radius * 0.92f, center.y + radius * 0.78f)
            path.lineTo(center.x - radius * 0.92f, center.y + radius * 0.78f)
            path.close()
            drawPath(path, color = color, style = Stroke(width = 2.4f))
        }
        else -> {
            drawLine(color, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 2.4f, StrokeCap.Round)
            drawLine(color, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), 2.4f, StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawCapillaryRipple(
    ripple: RippleEntity,
    palette: PondVisualPalette,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(ripple.originX, ripple.originY)
    val r = ripple.radius * scale
    val alpha = ripple.alpha
    if (alpha <= 0.005f || r <= 1f) return

    val ringColor = ripple.tintColor?.let { seedPaletteFor(it).halo } ?: palette.rippleColor

    // Optical refraction trough (dark shadow just inside the leading crest for realistic liquid depth)
    if (r > 10f) {
        drawCircle(
            color = Color(0xFF030B12).copy(alpha = alpha * 0.24f),
            radius = r - 3.2f,
            center = center,
            style = Stroke(width = 3.2f)
        )
    }

    // Primary luminous water crest
    drawCircle(
        color = ringColor.copy(alpha = alpha * 0.62f),
        radius = r,
        center = center,
        style = Stroke(width = 3.0f * (0.45f + alpha * 0.55f))
    )

    // Secondary capillary wave echo ring
    if (r > 18f) {
        drawCircle(
            color = ringColor.copy(alpha = alpha * 0.30f),
            radius = r * 0.78f,
            center = center,
            style = Stroke(width = 1.8f)
        )
    }

    // Delicate third trailing micro-ripple
    if (r > 36f) {
        drawCircle(
            color = ringColor.copy(alpha = alpha * 0.14f),
            radius = r * 0.58f,
            center = center,
            style = Stroke(width = 1.2f)
        )
    }

    // Sunlit/moonlit specular glint arc on upper-left crest
    drawArc(
        color = Color.White.copy(alpha = alpha * 0.42f),
        startAngle = 200f,
        sweepAngle = 76f,
        useCenter = false,
        topLeft = Offset(center.x - r, center.y - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = 2.4f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawSculptedLeaf(
    center: Offset,
    sizePx: Float,
    angleRad: Float,
    tint: Color,
    path: Path
) {
    rotate(degrees = Math.toDegrees(angleRad.toDouble()).toFloat(), pivot = center) {
        // Pointed curved willow-leaf silhouette
        path.reset()
        path.moveTo(center.x - sizePx, center.y)
        path.quadraticTo(center.x - sizePx * 0.1f, center.y - sizePx * 0.58f, center.x + sizePx, center.y - sizePx * 0.08f)
        path.quadraticTo(center.x - sizePx * 0.05f, center.y + sizePx * 0.56f, center.x - sizePx, center.y)
        path.close()

        // Underwater leaf shadow
        drawOval(
            color = Color(0x2A02080E),
            topLeft = Offset(center.x - sizePx + 3f, center.y - sizePx * 0.34f + 5f),
            size = Size(sizePx * 1.9f, sizePx * 0.68f)
        )

        drawPath(path, color = tint.copy(alpha = 0.76f))
        drawLine(
            color = Color.White.copy(alpha = 0.28f),
            start = Offset(center.x - sizePx * 0.85f, center.y),
            end = Offset(center.x + sizePx * 0.82f, center.y - sizePx * 0.06f),
            strokeWidth = 1.2f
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
    path: Path,
    toScreen: (Float, Float) -> Offset
) {
    val count = if (reducedMotion) simulation.motes.size / 2 else simulation.motes.size
    for (i in 0 until count) {
        val m = simulation.motes[i]
        val pos = toScreen(m.x, m.y)
        val twinkle = 0.28f + 0.62f * (0.5f + 0.5f * sin(time * 1.4f + m.phase))
        val r = m.size * scale

        when (particleStyle) {
            ParticleStyle.FIREFLIES -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.moteColor.copy(alpha = twinkle * 0.36f), Color.Transparent),
                        center = pos,
                        radius = r * 3.8f
                    ),
                    radius = r * 3.8f,
                    center = pos
                )
                drawCircle(
                    color = palette.moteColor.copy(alpha = twinkle * 0.90f),
                    radius = r,
                    center = pos
                )
            }
            ParticleStyle.BLOSSOM_PETALS -> {
                drawSculptedLeaf(pos, r * 2.2f, m.phase * 0.5f, Color(0xFFF6C2D4), path)
            }
            ParticleStyle.STARLIGHT_MOTES -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFDDF5FF).copy(alpha = twinkle * 0.35f), Color.Transparent),
                        center = pos,
                        radius = r * 2.8f
                    ),
                    radius = r * 2.8f,
                    center = pos
                )
                drawLine(Color.White.copy(alpha = twinkle * 0.85f), Offset(pos.x - r * 2.0f, pos.y), Offset(pos.x + r * 2.0f, pos.y), 1.4f)
                drawLine(Color.White.copy(alpha = twinkle * 0.85f), Offset(pos.x, pos.y - r * 2.0f), Offset(pos.x, pos.y + r * 2.0f), 1.4f)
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
    val pulse = (time * 0.85f) % 1f
    val ringR = (0.025f + pulse * 0.068f) * scale
    val alpha = (1f - pulse) * 0.78f

    val angle = atan2(seedPos.y - tapPos.y, seedPos.x - tapPos.x)
    val arrowEnd = Offset(
        tapPos.x + cos(angle) * 0.075f * scale,
        tapPos.y + sin(angle) * 0.075f * scale
    )
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xAAFFF0C2), Color.Transparent),
            start = tapPos,
            end = arrowEnd
        ),
        start = tapPos,
        end = arrowEnd,
        strokeWidth = 2.6f,
        cap = StrokeCap.Round
    )

    drawCircle(
        color = Color(0xFFFFF0C2).copy(alpha = alpha),
        radius = ringR,
        center = tapPos,
        style = Stroke(width = 2.8f)
    )
    drawCircle(
        color = palette.rippleColor.copy(alpha = 0.82f),
        radius = 0.014f * scale,
        center = tapPos
    )
}

private fun DrawScope.drawResonanceBell(
    bell: ResonanceBellEntity,
    time: Float,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(bell.x, bell.y)
    val r = bell.radius * scale
    val ring = bell.ringIntensity.coerceIn(0f, 1f)
    val idlePulse = 0.5f + 0.5f * sin(time * 2.1f + bell.pitchIndex)

    // Warm resonant aura
    val auraR = r * (2.1f + ring * 1.8f + idlePulse * 0.25f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFE59E).copy(alpha = 0.26f + ring * 0.45f),
                Color(0xFFF2C97D).copy(alpha = 0.10f + ring * 0.22f),
                Color.Transparent
            ),
            center = center,
            radius = auraR
        ),
        radius = auraR,
        center = center
    )

    // Soft underwater shadow
    drawCircle(
        color = Color(0x4C02080E),
        radius = r * 1.05f,
        center = Offset(center.x + 3f, center.y + 6f)
    )

    // Outer bronze-gold resonant rim
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF2C4),
                Color(0xFFE3B96A),
                Color(0xFF8B6532)
            ),
            center = Offset(center.x - r * 0.22f, center.y - r * 0.22f),
            radius = r * 1.25f
        ),
        radius = r * (0.86f + ring * 0.08f),
        center = center
    )

    // Inner recessed chime bowl
    drawCircle(
        color = Color(0xFF4F3A1E).copy(alpha = 0.72f),
        radius = r * 0.56f,
        center = center
    )

    // Luminous crystal striker core
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFFFFE49E)),
            center = center,
            radius = r * (0.28f + ring * 0.12f)
        ),
        radius = r * (0.28f + ring * 0.12f),
        center = center
    )

    // Concentric harmonic chime rings
    drawCircle(
        color = Color(0xFFFFF3CC).copy(alpha = 0.45f + ring * 0.50f),
        radius = r * (1.16f + ring * 0.28f),
        center = center,
        style = Stroke(width = 1.8f + ring * 1.4f)
    )
}

private fun DrawScope.drawDragonfly(
    dragonfly: DragonflyEntity,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val pos = toScreen(dragonfly.x, dragonfly.y)
    val a = dragonfly.presenceAlpha.coerceIn(0f, 1f)
    val bodyLen = 0.044f * scale
    val deg = Math.toDegrees(dragonfly.heading.toDouble()).toFloat()
    val wingFlap = sin(dragonfly.wingPhase) * 14f

    // Faint floating shadow on water surface below dragonfly
    rotate(degrees = deg, pivot = Offset(pos.x + 6f, pos.y + 12f)) {
        drawOval(
            color = Color(0x2202080E).copy(alpha = a * 0.22f),
            topLeft = Offset(pos.x + 6f - bodyLen * 0.45f, pos.y + 12f - bodyLen * 0.14f),
            size = Size(bodyLen * 0.9f, bodyLen * 0.28f)
        )
    }

    rotate(degrees = deg, pivot = pos) {
        // Two pairs of shimmering translucent wings
        val wingColor = Color(0xFFD8F6FF).copy(alpha = a * 0.48f)
        for (side in listOf(-1f, 1f)) {
            rotate(degrees = side * (66f + wingFlap), pivot = Offset(pos.x + bodyLen * 0.12f, pos.y)) {
                drawOval(
                    color = wingColor,
                    topLeft = Offset(pos.x + bodyLen * 0.12f, pos.y - bodyLen * 0.12f),
                    size = Size(bodyLen * 0.72f, bodyLen * 0.24f)
                )
            }
            rotate(degrees = side * (104f - wingFlap * 0.7f), pivot = Offset(pos.x, pos.y)) {
                drawOval(
                    color = wingColor.copy(alpha = a * 0.36f),
                    topLeft = Offset(pos.x, pos.y - bodyLen * 0.10f),
                    size = Size(bodyLen * 0.58f, bodyLen * 0.20f)
                )
            }
        }

        // Slender iridescent teal-gold body & tail
        drawLine(
            color = Color(0xFF9EE8E5).copy(alpha = a * 0.88f),
            start = Offset(pos.x - bodyLen * 0.58f, pos.y),
            end = Offset(pos.x + bodyLen * 0.26f, pos.y),
            strokeWidth = (bodyLen * 0.12f).coerceAtLeast(2.2f),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color(0xFFFFEAB0).copy(alpha = a * 0.92f),
            radius = (bodyLen * 0.11f).coerceAtLeast(2.4f),
            center = Offset(pos.x + bodyLen * 0.28f, pos.y)
        )
    }
}

private fun DrawScope.drawChargePreviewRing(
    pondX: Float,
    pondY: Float,
    power: Float,
    palette: PondVisualPalette,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(pondX, pondY)
    val baseR = (0.045f + power * 0.125f) * scale
    val glowColor = if (power > 0.65f) Color(0xFFFFE7A8) else palette.rippleColor

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                glowColor.copy(alpha = 0.22f + power * 0.22f),
                Color.Transparent
            ),
            center = center,
            radius = baseR * 1.45f
        ),
        radius = baseR * 1.45f,
        center = center
    )

    // Outer breathing swell ring
    drawCircle(
        color = glowColor.copy(alpha = 0.45f + power * 0.45f),
        radius = baseR,
        center = center,
        style = Stroke(width = 2.4f + power * 2.2f)
    )

    // Subtle inner echo preview ring
    drawCircle(
        color = Color.White.copy(alpha = 0.35f + power * 0.40f),
        radius = baseR * 0.58f,
        center = center,
        style = Stroke(width = 1.5f)
    )
}
