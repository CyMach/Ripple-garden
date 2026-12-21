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
import com.example.engine.HarmonicArcEntity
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
import com.example.model.GameWorld
import com.example.model.KoiStyle
import com.example.model.ParticleStyle
import com.example.model.PondTheme
import com.example.ui.theme.PondVisualPalette
import com.example.ui.theme.arcadeCanvasPaletteFor
import com.example.ui.theme.pondPaletteFor
import com.example.ui.theme.seedPaletteFor
import com.example.ui.theme.seedPaletteForWorld
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Cached static backdrop brushes so we never recreate full-screen GPU shaders every frame.
 */
private class CachedBackdropBrushes {
    var lastTheme: PondTheme? = null
    var lastWorld: GameWorld? = null
    var lastWidth: Float = -1f
    var lastHeight: Float = -1f
    var waterGradient: Brush? = null
    var vignetteGradient: Brush? = null
    var counterGlowGradient: Brush? = null

    fun ensure(theme: PondTheme, world: GameWorld, palette: PondVisualPalette, width: Float, height: Float) {
        if (lastTheme == theme && lastWorld == world && lastWidth == width && lastHeight == height && waterGradient != null) {
            return
        }
        lastTheme = theme
        lastWorld = world
        lastWidth = width
        lastHeight = height
        val maxDim = maxOf(width, height).coerceAtLeast(1f)
        waterGradient = Brush.verticalGradient(
            colors = listOf(palette.waterTop, palette.waterMid, palette.waterDeep),
            startY = 0f,
            endY = height
        )
        vignetteGradient = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0x5202080E)),
            center = Offset(width * 0.5f, height * 0.5f),
            radius = maxDim * 0.76f
        )
        counterGlowGradient = Brush.radialGradient(
            colors = listOf(palette.causticHighlight.copy(alpha = 0.11f), Color.Transparent),
            center = Offset(width * 0.18f, height * 0.84f),
            radius = maxDim * 0.55f
        )
    }
}

/**
 * Ultra-smooth 60/120fps painterly 2D pond Canvas renderer.
 * Reads [frameTickProvider] strictly inside DrawScope so UI composables NEVER recompose per frame,
 * and avoids per-frame GPU shader allocations for liquid-smooth motion.
 */
@Composable
fun PondCanvas(
    simulation: PondSimulation,
    frameTickProvider: () -> Long,
    audioPulseProvider: () -> Float = { 0f },
    gameWorld: GameWorld = GameWorld.CLASSIC_GARDEN,
    theme: PondTheme,
    flowerStyle: FlowerStyle,
    particleStyle: ParticleStyle,
    koiStyle: KoiStyle = KoiStyle.CLASSIC_POND,
    reducedMotion: Boolean,
    highContrast: Boolean,
    enableChargeRipple: Boolean = true,
    onPondTap: (pondX: Float, pondY: Float, power: Float) -> Unit,
    onPondSkim: ((pondX: Float, pondY: Float) -> Unit)? = null,
    onTouchContact: ((pondX: Float, pondY: Float) -> Unit)? = null,
    onChargePeak: ((pondX: Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = remember(gameWorld, theme) {
        if (gameWorld == GameWorld.CLASSIC_GARDEN) pondPaletteFor(theme) else arcadeCanvasPaletteFor(gameWorld)
    }
    val scratchPath = remember { Path() }
    val scratchPath2 = remember { Path() }
    val backdropCache = remember { CachedBackdropBrushes() }

    val latestTap by rememberUpdatedState(onPondTap)
    val latestSkim by rememberUpdatedState(onPondSkim)
    val latestTouchContact by rememberUpdatedState(onTouchContact)
    val latestChargePeak by rememberUpdatedState(onChargePeak)
    val latestChargeEnabled by rememberUpdatedState(enableChargeRipple)

    var isPointerDown by remember { mutableStateOf(false) }
    var touchPondX by remember { mutableFloatStateOf(0f) }
    var touchPondY by remember { mutableFloatStateOf(0f) }
    var touchStartNanos by remember { mutableLongStateOf(0L) }
    var chargePeakNotified by remember { mutableStateOf(false) }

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

                    // Instant tactile water meniscus on touch-down (0ms dead latency)
                    touchPondX = startPx
                    touchPondY = startPy
                    touchStartNanos = downNanos
                    chargePeakNotified = false
                    isPointerDown = true
                    latestTouchContact?.invoke(startPx, startPy)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val curPx = (change.position.x - offsetX) / scale
                        val curPy = (change.position.y - offsetY) / scale
                        releasePx = curPx
                        releasePy = curPy

                        val dragDistPx = hypot(change.position.x - down.position.x, change.position.y - down.position.y)
                        val skimCallback = latestSkim
                        if (!skimming && skimCallback != null && dragDistPx > 24f) {
                            skimming = true
                            isPointerDown = false
                        }

                        if (skimming && skimCallback != null) {
                            if (hypot(curPx - lastSkimX, curPy - lastSkimY) >= 0.075f) {
                                lastSkimX = curPx
                                lastSkimY = curPy
                                skimCallback(curPx, curPy)
                            }
                        } else if (isPointerDown) {
                            touchPondX = curPx
                            touchPondY = curPy
                        }

                        if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                            if (!skimming) {
                                val holdSec = (System.nanoTime() - downNanos) / 1_000_000_000f
                                val power = if (latestChargeEnabled && holdSec > 0.13f) {
                                    ((holdSec - 0.13f) / 0.68f).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                latestTap(releasePx, releasePy, power)
                            }
                            isPointerDown = false
                            chargePeakNotified = false
                            break
                        }
                    }
                    isPointerDown = false
                    chargePeakNotified = false
                }
            }
    ) {
        // Reading state here invalidates ONLY the Draw phase — zero Compose tree recompositions!
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTickProvider()
        val audioPulse = if (reducedMotion) 0f else audioPulseProvider().coerceIn(0f, 1f)

        val scale = min(size.width / POND_WIDTH, size.height / POND_HEIGHT)
        val offsetX = (size.width - POND_WIDTH * scale) * 0.5f
        val offsetY = (size.height - POND_HEIGHT * scale) * 0.5f
        val t = simulation.elapsedTime

        fun toScreen(px: Float, py: Float) = Offset(offsetX + px * scale, offsetY + py * scale)

        // LAYER 1: Cached deep basin & world backdrop details
        backdropCache.ensure(theme, gameWorld, palette, size.width, size.height)
        drawWaterBackdrop(backdropCache, palette, t, reducedMotion, audioPulse)
        if (gameWorld == GameWorld.CLASSIC_GARDEN) {
            for (pebble in simulation.bedPebbles) {
                drawSubmergedBedPebble(pebble, palette, scale, ::toScreen)
            }
        } else {
            drawArcadeWorldBackdropDetails(gameWorld, palette, t, reducedMotion, audioPulse, scratchPath)
        }

        // LAYER 2: Graceful underwater koi OR themed arcade cruisers + subtle depth veil
        if (gameWorld == GameWorld.CLASSIC_GARDEN) {
            for (koi in simulation.koiList) {
                drawUnderwaterKoi(koi, theme, koiStyle, scale, scratchPath, ::toScreen)
            }
            drawRect(color = palette.waterMid.copy(alpha = 0.22f))
        } else {
            for (koi in simulation.koiList) {
                drawArcadeBackgroundCruiser(koi, gameWorld, scale, scratchPath, ::toScreen)
            }
            drawRect(color = palette.waterMid.copy(alpha = 0.14f))
        }

        // LAYER 3: Organic shimmering caustic light bands, bloom radiance wash & water currents
        if (gameWorld == GameWorld.CLASSIC_GARDEN) {
            drawWaterCaustics(palette, t, reducedMotion, audioPulse, scratchPath)
        }
        if (simulation.bloomFlashIntensity > 0.01f) {
            val flash = simulation.bloomFlashIntensity
            val flashPos = toScreen(simulation.bloomFlashX, simulation.bloomFlashY)
            val flashColor = seedPaletteForWorld(simulation.bloomFlashColor, gameWorld).halo
            val expand = (1f - flash)
            drawCircle(
                color = flashColor.copy(alpha = flash * 0.16f),
                radius = (0.28f + expand * 0.72f) * scale,
                center = flashPos
            )
            drawCircle(
                color = Color.White.copy(alpha = flash * 0.11f),
                radius = (0.14f + expand * 0.42f) * scale,
                center = flashPos
            )
        }
        for (cz in simulation.currents) {
            drawCurrentZone(cz, palette, t, scale, ::toScreen)
        }

        // LAYER 4A: Submerged luminous glow plants / arcade glow nodes
        for (gp in simulation.glowPlants) {
            if (gameWorld == GameWorld.CLASSIC_GARDEN) {
                drawGlowPlant(gp, palette, t, scale, ::toScreen)
            } else {
                drawArcadeGlowNode(gp, gameWorld, palette, t, scale, ::toScreen)
            }
        }

        // LAYER 4B: Sculpted lily pads OR themed arcade platforms
        for (pad in simulation.lilyPads) {
            if (gameWorld == GameWorld.CLASSIC_GARDEN) {
                drawLilyPad(pad, palette, scale, ::toScreen)
            } else {
                drawArcadePlatform(pad, gameWorld, palette, scale, ::toScreen)
            }
        }

        // LAYER 4C: Precomputed organic river stones OR themed arcade obstacles
        for (stone in simulation.stones) {
            if (gameWorld == GameWorld.CLASSIC_GARDEN) {
                drawOrganicStone(stone, palette, scale, scratchPath, ::toScreen)
            } else {
                drawArcadeObstacle(stone, gameWorld, palette, scale, scratchPath, ::toScreen)
            }
        }

        // LAYER 4D: Golden Resonance Bells OR Arcade Coins / Relays
        for (bell in simulation.bells) {
            if (gameWorld == GameWorld.CLASSIC_GARDEN) {
                drawResonanceBell(bell, t, scale, ::toScreen)
            } else {
                drawArcadeBell(bell, gameWorld, t, scale, scratchPath, ::toScreen)
            }
        }

        // LAYER 5: Sculpted 3-tier Bezier flowers OR Arcade Goal Targets
        for (flower in simulation.flowers) {
            if (gameWorld == GameWorld.CLASSIC_GARDEN) {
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
            } else {
                drawArcadeTarget(
                    flower = flower,
                    world = gameWorld,
                    highContrast = highContrast,
                    time = t,
                    scale = scale,
                    path = scratchPath,
                    symbolPath = scratchPath2,
                    toScreen = ::toScreen
                )
            }
        }

        // LAYER 5B: Harmonic Bloom luminous silk arcs linking goals triggered in rhythm
        for (arc in simulation.harmonicArcPool) {
            if (arc.active) {
                drawHarmonicArc(arc, scale, scratchPath, ::toScreen)
            }
        }

        // LAYER 6: Refracted multi-ring ripples OR themed arcade shockwaves
        for (ripple in simulation.ripplePool) {
            if (ripple.active) {
                if (gameWorld == GameWorld.CLASSIC_GARDEN) {
                    drawCapillaryRipple(ripple, palette, scale, ::toScreen)
                } else {
                    drawArcadeWave(ripple, gameWorld, palette, scale, ::toScreen)
                }
            }
        }

        // LAYER 7: Bioluminescent floating seeds OR Arcade Orbs (Rockets / Gems / Owl Cores / Spheres)
        for (seed in simulation.seeds) {
            if (seed.captureState != CaptureState.COLLECTED) {
                if (gameWorld == GameWorld.CLASSIC_GARDEN) {
                    drawSeed(
                        seed = seed,
                        highContrast = highContrast,
                        reducedMotion = reducedMotion,
                        scale = scale,
                        symbolPath = scratchPath2,
                        toScreen = ::toScreen
                    )
                } else {
                    drawArcadeOrb(
                        seed = seed,
                        world = gameWorld,
                        highContrast = highContrast,
                        reducedMotion = reducedMotion,
                        time = t,
                        scale = scale,
                        path = scratchPath,
                        symbolPath = scratchPath2,
                        toScreen = ::toScreen
                    )
                }
            }
        }

        // LAYER 8: Sculpted willow leaves (Classic only), bloom bursts & ambient motes
        if (gameWorld == GameWorld.CLASSIC_GARDEN) {
            for (leaf in simulation.leaves) {
                val pos = toScreen(leaf.x, leaf.y)
                val tint = palette.leafTints[leaf.tintIndex % palette.leafTints.size]
                drawSculptedLeaf(pos, leaf.size * scale, leaf.angle, tint, scratchPath)
            }
        }

        for (p in simulation.burstPool) {
            if (!p.active) continue
            val progress = (p.age / p.lifetime).coerceIn(0f, 1f)
            val alpha = (1f - progress) * (1f - progress)
            val sp = seedPaletteForWorld(p.color, gameWorld)
            val pos = toScreen(p.x, p.y)
            val r = p.size * scale * (1f - progress * 0.35f)
            drawCircle(
                color = sp.halo.copy(alpha = alpha * 0.28f),
                radius = r * 2.5f,
                center = pos
            )
            drawCircle(
                color = sp.halo.copy(alpha = alpha * 0.50f),
                radius = r * 1.45f,
                center = pos
            )
            drawCircle(
                color = sp.core.copy(alpha = alpha * 0.96f),
                radius = r,
                center = pos
            )
        }

        if (gameWorld == GameWorld.CLASSIC_GARDEN) {
            drawAmbientMotes(simulation, palette, particleStyle, t, reducedMotion, scale, scratchPath, ::toScreen)
        } else {
            drawArcadeAmbientParticles(simulation, gameWorld, palette, t, reducedMotion, scale, ::toScreen)
        }

        // Gliding overhead creature (Dragonfly in Classic; Paper Plane / Pixel Bat / Night Bat / UFO in Arcade)
        if (simulation.dragonfly.presenceAlpha > 0.01f) {
            if (gameWorld == GameWorld.CLASSIC_GARDEN) {
                drawDragonfly(simulation.dragonfly, scale, ::toScreen)
            } else {
                drawArcadeFlyer(simulation.dragonfly, gameWorld, scale, scratchPath, ::toScreen)
            }
        }

        // Instant touch contact meniscus + live charged-ripple swell & predictive seed aim guides
        if (isPointerDown) {
            val holdSec = (System.nanoTime() - touchStartNanos) / 1_000_000_000f
            val power = if (enableChargeRipple && holdSec > 0.13f) {
                ((holdSec - 0.13f) / 0.68f).coerceIn(0f, 1f)
            } else {
                0f
            }
            if (power >= 0.96f && !chargePeakNotified) {
                chargePeakNotified = true
                latestChargePeak?.invoke(touchPondX)
            }
            drawTouchContactAndAim(
                pondX = touchPondX,
                pondY = touchPondY,
                power = power,
                isCharging = enableChargeRipple && holdSec > 0.13f,
                simulation = simulation,
                palette = palette,
                scale = scale,
                toScreen = ::toScreen
            )
        }

        // Subtle pulsing hint ring
        val hint = simulation.activeHint
        if (hint != null && hint.active) {
            drawHintIndicator(hint, palette, t, scale, ::toScreen)
        }
    }
}

private fun DrawScope.drawWaterBackdrop(
    cache: CachedBackdropBrushes,
    palette: PondVisualPalette,
    time: Float,
    reducedMotion: Boolean,
    audioPulse: Float
) {
    cache.waterGradient?.let { drawRect(brush = it) }

    // Breathing sunlight/moonlight canopy reflection gently pulsing with the acoustic soundtrack
    val driftX = if (reducedMotion) 0f else sin(time * 0.19f) * size.width * 0.08f
    val driftY = if (reducedMotion) 0f else cos(time * 0.14f) * size.height * 0.04f
    val glowCenter = Offset(size.width * 0.72f + driftX, size.height * 0.16f + driftY)
    val glowR = size.maxDimension * (0.46f + audioPulse * 0.045f)
    val glowBoost = 1f + audioPulse * 0.24f
    drawCircle(
        color = palette.atmosphericGlow.copy(alpha = (palette.atmosphericGlow.alpha * 0.42f * glowBoost).coerceAtMost(0.65f)),
        radius = glowR,
        center = glowCenter
    )
    drawCircle(
        color = palette.atmosphericGlow.copy(alpha = (palette.atmosphericGlow.alpha * 0.55f * glowBoost).coerceAtMost(0.75f)),
        radius = glowR * 0.52f,
        center = glowCenter
    )

    cache.counterGlowGradient?.let { drawRect(brush = it) }
    cache.vignetteGradient?.let { drawRect(brush = it) }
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
        PondTheme.MORNING, PondTheme.SAKURA_SPRING -> 0.37f
        PondTheme.TWILIGHT, PondTheme.AUTUMN_MAPLE -> 0.32f
        PondTheme.MOONLIT, PondTheme.WINTER_LANTERNS -> 0.29f
    } + koi.shimmerGlow * 0.14f

    val n = koi.segmentCount
    val widthProfile = floatArrayOf(0.18f, 0.23f, 0.21f, 0.16f, 0.11f, 0.065f, 0.03f)

    // Luminous iridescent pearl wake & ripple shimmer when greeted or curiously gliding
    if (koi.shimmerGlow > 0.05f) {
        val wakePt = toScreen(koi.spineX[2], koi.spineY[2])
        val g = koi.shimmerGlow
        drawCircle(
            color = Color(0xFFFFFFFF).copy(alpha = g * 0.15f),
            radius = koi.size * 0.68f * scale,
            center = wakePt
        )
        drawCircle(
            color = spotColor.copy(alpha = g * 0.34f),
            radius = koi.size * (0.55f + (1f - g) * 0.42f) * scale,
            center = wakePt,
            style = Stroke(width = 1.8f)
        )
    }

    for (s in 0 until n) {
        val pt = toScreen(koi.spineX[s], koi.spineY[s])
        val r = koi.size * widthProfile[s] * scale
        drawCircle(
            color = Color(0x1E02070C),
            radius = r * 1.1f,
            center = Offset(pt.x + 8f, pt.y + 12f)
        )
    }

    val finCenter = toScreen(koi.spineX[1], koi.spineY[1])
    val headPt = toScreen(koi.spineX[0], koi.spineY[0])
    val bodyAngle = atan2(headPt.y - finCenter.y, headPt.x - finCenter.x)
    val finLength = koi.size * 0.42f * scale
    val finSway = sin(koi.swimPhase * 0.9f) * 10f
    for (side in -1..1 step 2) {
        val deg = Math.toDegrees(bodyAngle.toDouble()).toFloat() + side * (112f + finSway)
        rotate(degrees = deg, pivot = finCenter) {
            drawOval(
                color = bodyColor.copy(alpha = koiAlpha * 0.65f),
                topLeft = Offset(finCenter.x, finCenter.y - finLength * 0.24f),
                size = Size(finLength, finLength * 0.48f)
            )
        }
    }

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

    for (s in n - 1 downTo 0) {
        val pt = toScreen(koi.spineX[s], koi.spineY[s])
        val r = koi.size * widthProfile[s] * scale
        drawCircle(
            color = bodyColor.copy(alpha = koiAlpha),
            radius = r,
            center = pt
        )
    }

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
    if (koi.shimmerGlow > 0.10f) {
        drawCircle(
            color = Color.White.copy(alpha = koi.shimmerGlow * 0.42f),
            radius = koi.size * 0.09f * scale,
            center = headPt
        )
    }
}

private fun DrawScope.drawWaterCaustics(
    palette: PondVisualPalette,
    time: Float,
    reducedMotion: Boolean,
    audioPulse: Float,
    path: Path
) {
    val speed = if (reducedMotion) 0.05f else 0.24f
    val pulseAlphaBoost = audioPulse * 0.042f
    for (band in 0 until 3) {
        val phase = time * speed + band * 1.85f
        val baseY = size.height * (0.18f + band * 0.30f)
        path.reset()
        path.moveTo(-20f, baseY + sin(phase) * 26f)
        val steps = 6
        for (i in 1..steps) {
            val frac = i.toFloat() / steps
            val x = -20f + (size.width + 40f) * frac
            val wave = sin(phase + frac * 4.2f) * 24f + cos(phase * 0.7f - frac * 3.1f) * 12f
            path.lineTo(x, baseY + wave)
        }
        drawPath(
            path = path,
            color = palette.causticHighlight.copy(alpha = 0.085f + pulseAlphaBoost),
            style = Stroke(width = 24f + (band % 2) * 10f, cap = StrokeCap.Round)
        )
        drawPath(
            path = path,
            color = palette.causticHighlight.copy(alpha = 0.065f + pulseAlphaBoost * 0.7f),
            style = Stroke(width = 4.5f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawCurrentZone(
    cz: CurrentZoneEntity,
    palette: PondVisualPalette,
    time: Float,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(cz.x, cz.y)
    val radiusPx = cz.radius * scale

    // Soft layered current basin tint (no shader allocation)
    drawCircle(
        color = palette.currentTint.copy(alpha = 0.09f),
        radius = radiusPx,
        center = center
    )
    drawCircle(
        color = palette.currentTint.copy(alpha = 0.09f),
        radius = radiusPx * 0.62f,
        center = center
    )

    if (cz.swirl != 0f) {
        // Swirling Eddy: hypnotic rotating spiral water arcs + direction chevrons
        val baseDeg = time * 52f * cz.swirl
        for (ring in 0 until 3) {
            val arcR = radiusPx * (0.34f + ring * 0.25f)
            val startDeg = baseDeg + ring * 118f
            val sweep = 115f * cz.swirl
            drawArc(
                color = palette.currentTint.copy(alpha = 0.42f - ring * 0.08f),
                startAngle = startDeg,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - arcR, center.y - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = 2.6f - ring * 0.35f, cap = StrokeCap.Round)
            )
            // Small directional droplet tip at arc leading edge
            val tipRad = Math.toRadians((startDeg + sweep).toDouble())
            val tipX = center.x + cos(tipRad).toFloat() * arcR
            val tipY = center.y + sin(tipRad).toFloat() * arcR
            drawCircle(
                color = palette.rippleColor.copy(alpha = 0.65f - ring * 0.12f),
                radius = 3.2f,
                center = Offset(tipX, tipY)
            )
        }
        drawCircle(
            color = palette.rippleColor.copy(alpha = 0.38f),
            radius = radiusPx * 0.10f,
            center = center
        )
        return
    }

    // Linear stream lanes
    val perpX = -cz.dirY
    val perpY = cz.dirX
    for (lane in -1..1) {
        val laneOffset = lane * radiusPx * 0.35f
        val laneCenterX = center.x + perpX * laneOffset
        val laneCenterY = center.y + perpY * laneOffset

        for (seg in 0 until 2) {
            val progress = (cz.flowPhase + seg * 0.5f + (lane + 1) * 0.16f) % 1f
            val alpha = sin(progress * PI.toFloat()).coerceIn(0f, 1f) * 0.54f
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
                color = palette.currentTint.copy(alpha = alpha),
                start = start,
                end = end,
                strokeWidth = 2.8f,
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
    val auraR = radiusPx * (2.2f + intensity * 1.4f)

    drawCircle(
        color = palette.glowPlantCore.copy(alpha = 0.14f * intensity),
        radius = auraR,
        center = center
    )
    drawCircle(
        color = palette.glowPlantCore.copy(alpha = 0.28f * intensity),
        radius = auraR * 0.52f,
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
            strokeWidth = 2.5f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.35f + intensity * 0.60f),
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
    val bobScale = 1f + sin(pad.rippleBob * PI.toFloat()) * 0.055f
    val r = pad.radius * scale * bobScale
    val startDeg = Math.toDegrees(pad.notchAngle.toDouble()).toFloat()

    // Soft deep water shadow
    drawCircle(
        color = Color(0x4202080E),
        radius = r * 1.07f,
        center = Offset(center.x + r * 0.10f, center.y + r * 0.15f)
    )

    // Layered dark rim + chlorophyll pad + sunlit inner highlight (zero shader allocations)
    drawArc(
        color = Color(0xFF143531),
        startAngle = startDeg + 15f,
        sweepAngle = 330f,
        useCenter = true,
        topLeft = Offset(center.x - r, center.y - r),
        size = Size(r * 2f, r * 2f)
    )
    val innerR = r * 0.92f
    drawArc(
        color = palette.lilyPadBase,
        startAngle = startDeg + 15f,
        sweepAngle = 330f,
        useCenter = true,
        topLeft = Offset(center.x - innerR, center.y - innerR),
        size = Size(innerR * 2f, innerR * 2f)
    )
    val sheenR = r * 0.56f
    drawArc(
        color = palette.lilyPadVein.copy(alpha = 0.35f),
        startAngle = startDeg + 20f,
        sweepAngle = 320f,
        useCenter = true,
        topLeft = Offset(center.x - sheenR - r * 0.1f, center.y - sheenR - r * 0.1f),
        size = Size(sheenR * 2f, sheenR * 2f)
    )

    for (i in 1..6) {
        val a = Math.toRadians((startDeg + 34f + i * 48f).toDouble())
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

    val dewAngle = Math.toRadians((startDeg + 145f).toDouble())
    val dewPos = Offset(
        center.x + cos(dewAngle).toFloat() * r * 0.48f,
        center.y + sin(dewAngle).toFloat() * r * 0.48f
    )
    drawCircle(color = Color(0x55C9F7F5), radius = r * 0.09f, center = dewPos)
    drawCircle(
        color = Color(0xAAFFFFFF),
        radius = r * 0.035f,
        center = Offset(dewPos.x - r * 0.025f, dewPos.y - r * 0.025f)
    )

    if (pad.isObstacle) {
        drawArc(
            color = palette.rippleColor.copy(alpha = 0.34f),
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

    // Fast path construction using pre-computed unit polygon (zero cos/sin per frame!)
    fun buildRockPath(targetPath: Path, cx: Float, cy: Float, radius: Float) {
        targetPath.reset()
        val steps = stone.contourSteps
        val ux = stone.unitContourX
        val uy = stone.unitContourY
        targetPath.moveTo(cx + ux[0] * radius, cy + uy[0] * radius)
        for (i in 1 until steps) {
            targetPath.lineTo(cx + ux[i] * radius, cy + uy[i] * radius)
        }
        targetPath.close()
    }

    // 1. Deep underwater drop shadow
    buildRockPath(path, center.x + r * 0.11f, center.y + r * 0.16f, r * 1.04f)
    drawPath(path, color = Color(0x5A02080E))

    // 2. Refracted waterline meniscus halo (brightens gracefully when ripples wash past!)
    val shimmer = stone.shimmerIntensity
    buildRockPath(path, center.x, center.y, r * (1.07f + shimmer * 0.06f))
    drawPath(
        path,
        color = palette.rippleColor.copy(alpha = 0.18f + shimmer * 0.42f),
        style = Stroke(width = 2.4f + shimmer * 1.4f)
    )

    // 3. Layered sunlit river stone body (zero shader allocations)
    buildRockPath(path, center.x, center.y, r)
    drawPath(path, color = palette.stoneDark)

    buildRockPath(path, center.x - r * 0.06f, center.y - r * 0.06f, r * 0.88f)
    drawPath(path, color = palette.stoneMid)

    buildRockPath(path, center.x - r * 0.16f, center.y - r * 0.18f, r * 0.56f)
    drawPath(path, color = palette.stoneHighlight.copy(alpha = 0.58f))

    // 4. Soft velvet moss cushion nestled on one rock shoulder
    val mossAngle = stone.seedAngle + 2.3f
    val mossCenter = Offset(
        center.x + cos(mossAngle) * r * 0.42f,
        center.y + sin(mossAngle) * r * 0.42f
    )
    drawCircle(
        color = palette.lilyPadVein.copy(alpha = 0.34f),
        radius = r * 0.36f,
        center = mossCenter
    )

    // 5. Soft wet mineral specular glint on top-left face
    rotate(degrees = -28f, pivot = Offset(center.x - r * 0.28f, center.y - r * 0.32f)) {
        drawOval(
            color = Color(0x36FFFFFF),
            topLeft = Offset(center.x - r * 0.54f, center.y - r * 0.50f),
            size = Size(r * 0.48f, r * 0.22f)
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
    val bloom = 1f - (1f - rawBloom).pow(3f)
    val awaken = flower.moonAwakening.coerceIn(0.28f, 1f)

    // Inviting capture ring or luminous bloom radiance (concentric circles — zero shaders!)
    if (!flower.isBloomed) {
        val breathe = 1f + sin(time * 2.0f + flower.id) * 0.045f
        drawCircle(
            color = sp.halo.copy(alpha = 0.12f * awaken),
            radius = captureR * 1.12f,
            center = center
        )
        drawCircle(
            color = sp.halo.copy(alpha = 0.26f * awaken),
            radius = captureR * breathe,
            center = center,
            style = Stroke(width = 2.0f)
        )
    } else {
        val auraR = captureR * (1.35f + bloom * 0.65f + flower.pulseTimer * 0.50f)
        drawCircle(
            color = sp.halo.copy(alpha = 0.15f * bloom),
            radius = auraR,
            center = center
        )
        drawCircle(
            color = sp.core.copy(alpha = 0.24f * bloom),
            radius = auraR * 0.56f,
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
        FlowerStyle.IMPERIAL_PEONY -> 12
    }
    val widthRatio = when (style) {
        FlowerStyle.LOTUS -> 0.42f
        FlowerStyle.STARLIGHT_LILY -> 0.28f
        FlowerStyle.WATER_CAMELLIA -> 0.50f
        FlowerStyle.IMPERIAL_PEONY -> 0.46f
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

    // Tier 1: Guard / outer sweeping petals (solid painterly fills — zero shader churn!)
    buildLotusPetal(outerLen, outerHalfW)
    val outerColor = sp.petalOuter.copy(alpha = (0.72f + bloom * 0.26f) * awaken)
    val rimColor = sp.core.copy(alpha = (0.28f + bloom * 0.24f) * awaken)
    for (i in 0 until petalCount) {
        val deg = baseRotDeg + i * (360f / petalCount)
        rotate(degrees = deg, pivot = center) {
            drawPath(path = petalPath, color = outerColor)
            drawPath(path = petalPath, color = rimColor, style = Stroke(width = 1.2f))
        }
    }

    // Tier 2: Mid-layer staggered cupped petals
    val midLen = outerLen * 0.78f
    val midHalfW = midLen * (widthRatio * 0.96f)
    buildLotusPetal(midLen, midHalfW)
    val midColor = sp.petalInner.copy(alpha = (0.74f + bloom * 0.24f) * awaken)
    for (i in 0 until petalCount) {
        val deg = baseRotDeg + (180f / petalCount) + i * (360f / petalCount)
        rotate(degrees = deg, pivot = center) {
            drawPath(path = petalPath, color = midColor)
        }
    }

    // Tier 3: Inner crown petals unfurling around the golden heart
    val innerLen = outerLen * (0.46f + bloom * 0.12f)
    val innerHalfW = innerLen * (widthRatio * 0.85f)
    buildLotusPetal(innerLen, innerHalfW)
    val crownCount = (petalCount / 2).coerceAtLeast(4)
    val innerColor = sp.core.copy(alpha = (0.72f + bloom * 0.26f) * awaken)
    for (i in 0 until crownCount) {
        val deg = baseRotDeg + i * (360f / crownCount) + 12f
        rotate(degrees = deg, pivot = center) {
            drawPath(path = petalPath, color = innerColor)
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
        color = sp.core.copy(alpha = 0.88f * awaken),
        radius = captureR * (0.15f + bloom * 0.08f),
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.94f * awaken),
        radius = captureR * (0.085f + bloom * 0.045f),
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

private fun DrawScope.drawHarmonicArc(
    arc: HarmonicArcEntity,
    scale: Float,
    path: Path,
    toScreen: (Float, Float) -> Offset
) {
    val progress = (arc.age / arc.lifetime).coerceIn(0f, 1f)
    val alpha = sin(progress * PI.toFloat()).coerceIn(0f, 1f)
    if (alpha <= 0.01f) return

    val p1 = toScreen(arc.fromX, arc.fromY)
    val p2 = toScreen(arc.toX, arc.toY)
    val midX = (p1.x + p2.x) * 0.5f
    val midY = (p1.y + p2.y) * 0.5f
    val dx = p2.x - p1.x
    val dy = p2.y - p1.y
    val ctrlX = midX - dy * 0.22f
    val ctrlY = midY + dx * 0.22f

    path.reset()
    path.moveTo(p1.x, p1.y)
    path.quadraticTo(ctrlX, ctrlY, p2.x, p2.y)

    val sp = seedPaletteFor(arc.color)
    drawPath(
        path = path,
        color = sp.halo.copy(alpha = alpha * 0.34f),
        style = Stroke(width = 9f, cap = StrokeCap.Round)
    )
    drawPath(
        path = path,
        color = Color(0xFFFFF4D2).copy(alpha = alpha * 0.85f),
        style = Stroke(width = 2.6f, cap = StrokeCap.Round)
    )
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

    val rawPos = toScreen(seed.x, seed.y)
    val pos = Offset(rawPos.x, rawPos.y + bobOffset)

    // Delicate luminous surface-tension tether + welcoming halo when gliding into a matching blossom
    if (seed.captureState == CaptureState.FREE && seed.attractStrength > 0.08f) {
        val fPos = toScreen(seed.attractFlowerX, seed.attractFlowerY)
        val sStr = seed.attractStrength
        drawLine(
            color = sp.halo.copy(alpha = sStr * 0.30f),
            start = pos,
            end = fPos,
            strokeWidth = 6.5f + sStr * 3.5f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White.copy(alpha = sStr * 0.62f),
            start = pos,
            end = fPos,
            strokeWidth = 2.0f + sStr * 1.6f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = sp.core.copy(alpha = sStr * 0.36f),
            radius = (0.048f + (1f - sStr) * 0.045f) * scale,
            center = fPos,
            style = Stroke(width = 2.0f)
        )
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
            color = sp.halo.copy(alpha = t * t * 0.46f * captureFade),
            start = a,
            end = b,
            strokeWidth = (seed.radius * scale * 0.92f * t).coerceAtLeast(1.5f),
            cap = StrokeCap.Round
        )
    }

    val r = seed.radius * scale * (0.85f + 0.15f * captureFade)
    val glowRadius = r * (2.8f + seed.pulseGlow * 1.25f)

    // Layered concentric bioluminescent aura (zero shader allocation)
    drawCircle(
        color = sp.halo.copy(alpha = (0.18f + seed.pulseGlow * 0.12f) * captureFade),
        radius = glowRadius,
        center = pos
    )
    drawCircle(
        color = sp.halo.copy(alpha = (0.36f + seed.pulseGlow * 0.22f) * captureFade),
        radius = glowRadius * 0.56f,
        center = pos
    )

    // Translucent outer pearl shell
    drawCircle(
        color = sp.petalInner.copy(alpha = 0.92f * captureFade),
        radius = r * 0.76f,
        center = pos
    )
    drawCircle(
        color = sp.core.copy(alpha = 0.96f * captureFade),
        radius = r * 0.56f,
        center = Offset(pos.x - r * 0.08f, pos.y - r * 0.08f)
    )

    // Bright specular pearl glint
    drawCircle(
        color = Color.White.copy(alpha = 0.94f * captureFade),
        radius = r * 0.28f,
        center = Offset(pos.x - r * 0.16f, pos.y - r * 0.16f)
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

    val ringColor = ripple.ownerColorArgb?.let { Color(it.toULong()) }
        ?: ripple.tintColor?.let { seedPaletteFor(it).halo }
        ?: palette.rippleColor

    if (r > 10f) {
        drawCircle(
            color = Color(0xFF030B12).copy(alpha = alpha * 0.24f),
            radius = r - 3.2f,
            center = center,
            style = Stroke(width = 3.2f)
        )
    }

    drawCircle(
        color = ringColor.copy(alpha = alpha * 0.64f),
        radius = r,
        center = center,
        style = Stroke(width = 3.0f * (0.45f + alpha * 0.55f))
    )

    if (r > 18f) {
        drawCircle(
            color = ringColor.copy(alpha = alpha * 0.30f),
            radius = r * 0.78f,
            center = center,
            style = Stroke(width = 1.8f)
        )
    }

    if (r > 36f) {
        drawCircle(
            color = ringColor.copy(alpha = alpha * 0.14f),
            radius = r * 0.58f,
            center = center,
            style = Stroke(width = 1.2f)
        )
    }

    drawArc(
        color = Color.White.copy(alpha = alpha * 0.46f),
        startAngle = 200f,
        sweepAngle = 76f,
        useCenter = false,
        topLeft = Offset(center.x - r, center.y - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = 2.4f, cap = StrokeCap.Round)
    )
    // Secondary counter-refracted water crescent glint opposite the sunlit crest
    if (r > 16f) {
        drawArc(
            color = ringColor.copy(alpha = alpha * 0.34f),
            startAngle = 24f,
            sweepAngle = 52f,
            useCenter = false,
            topLeft = Offset(center.x - r * 0.97f, center.y - r * 0.97f),
            size = Size(r * 1.94f, r * 1.94f),
            style = Stroke(width = 1.6f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawSculptedLeaf(
    center: Offset,
    sizePx: Float,
    angleRad: Float,
    tint: Color,
    path: Path
) {
    rotate(degrees = Math.toDegrees(angleRad.toDouble()).toFloat(), pivot = center) {
        path.reset()
        path.moveTo(center.x - sizePx, center.y)
        path.quadraticTo(center.x - sizePx * 0.1f, center.y - sizePx * 0.58f, center.x + sizePx, center.y - sizePx * 0.08f)
        path.quadraticTo(center.x - sizePx * 0.05f, center.y + sizePx * 0.56f, center.x - sizePx, center.y)
        path.close()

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
                    color = palette.moteColor.copy(alpha = twinkle * 0.20f),
                    radius = r * 3.2f,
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
                    color = Color(0xFFDDF5FF).copy(alpha = twinkle * 0.22f),
                    radius = r * 2.6f,
                    center = pos
                )
                drawLine(Color.White.copy(alpha = twinkle * 0.85f), Offset(pos.x - r * 2.0f, pos.y), Offset(pos.x + r * 2.0f, pos.y), 1.4f)
                drawLine(Color.White.copy(alpha = twinkle * 0.85f), Offset(pos.x, pos.y - r * 2.0f), Offset(pos.x, pos.y + r * 2.0f), 1.4f)
            }
            ParticleStyle.LANTERN_SPARKS -> {
                drawCircle(
                    color = Color(0xFFFFB86B).copy(alpha = twinkle * 0.22f),
                    radius = r * 3.4f,
                    center = pos
                )
                drawCircle(
                    color = Color(0xFFFFE4A8).copy(alpha = twinkle * 0.92f),
                    radius = r * 1.15f,
                    center = pos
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
    val pulse = (time * 0.85f) % 1f
    val ringR = (0.025f + pulse * 0.068f) * scale
    val alpha = (1f - pulse) * 0.78f

    val angle = atan2(seedPos.y - tapPos.y, seedPos.x - tapPos.x)
    val arrowEnd = Offset(
        tapPos.x + cos(angle) * 0.075f * scale,
        tapPos.y + sin(angle) * 0.075f * scale
    )
    drawLine(
        color = Color(0xAAFFF0C2),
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

    val auraR = r * (2.1f + ring * 1.8f + idlePulse * 0.25f)
    drawCircle(
        color = Color(0xFFF2C97D).copy(alpha = 0.14f + ring * 0.24f),
        radius = auraR,
        center = center
    )
    drawCircle(
        color = Color(0xFFFFE59E).copy(alpha = 0.24f + ring * 0.34f),
        radius = auraR * 0.55f,
        center = center
    )

    drawCircle(
        color = Color(0x4C02080E),
        radius = r * 1.05f,
        center = Offset(center.x + 3f, center.y + 6f)
    )

    drawCircle(
        color = Color(0xFF9C7239),
        radius = r * (0.86f + ring * 0.08f),
        center = center
    )
    drawCircle(
        color = Color(0xFFE6BE72),
        radius = r * (0.76f + ring * 0.07f),
        center = Offset(center.x - r * 0.05f, center.y - r * 0.05f)
    )
    drawCircle(
        color = Color(0xFF4F3A1E).copy(alpha = 0.72f),
        radius = r * 0.54f,
        center = center
    )
    drawCircle(
        color = Color(0xFFFFE49E),
        radius = r * (0.28f + ring * 0.12f),
        center = center
    )
    drawCircle(
        color = Color.White,
        radius = r * (0.14f + ring * 0.06f),
        center = center
    )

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
    val shimmer = dragonfly.shimmerGlow.coerceIn(0f, 1f)
    val bodyLen = 0.044f * scale
    val deg = Math.toDegrees(dragonfly.heading.toDouble()).toFloat()
    val wingFlap = sin(dragonfly.wingPhase) * 14f

    if (shimmer > 0.05f) {
        drawCircle(
            color = Color(0xFFBDF5FF).copy(alpha = a * shimmer * 0.24f),
            radius = bodyLen * (0.95f + (1f - shimmer) * 0.65f),
            center = pos
        )
        drawCircle(
            color = Color(0xFFFFF4C8).copy(alpha = a * shimmer * 0.48f),
            radius = bodyLen * (0.70f + (1f - shimmer) * 0.55f),
            center = pos,
            style = Stroke(width = 1.6f)
        )
    }

    rotate(degrees = deg, pivot = Offset(pos.x + 6f, pos.y + 12f)) {
        drawOval(
            color = Color(0x2202080E).copy(alpha = a * 0.22f),
            topLeft = Offset(pos.x + 6f - bodyLen * 0.45f, pos.y + 12f - bodyLen * 0.14f),
            size = Size(bodyLen * 0.9f, bodyLen * 0.28f)
        )
    }

    rotate(degrees = deg, pivot = pos) {
        val wingColor = Color(0xFFD8F6FF).copy(alpha = a * (0.50f + shimmer * 0.34f))
        for (side in -1..1 step 2) {
            rotate(degrees = side * (66f + wingFlap), pivot = Offset(pos.x + bodyLen * 0.12f, pos.y)) {
                drawOval(
                    color = wingColor,
                    topLeft = Offset(pos.x + bodyLen * 0.12f, pos.y - bodyLen * 0.12f),
                    size = Size(bodyLen * 0.72f, bodyLen * 0.24f)
                )
            }
            rotate(degrees = side * (104f - wingFlap * 0.7f), pivot = Offset(pos.x, pos.y)) {
                drawOval(
                    color = wingColor.copy(alpha = a * (0.38f + shimmer * 0.28f)),
                    topLeft = Offset(pos.x, pos.y - bodyLen * 0.10f),
                    size = Size(bodyLen * 0.58f, bodyLen * 0.20f)
                )
            }
        }

        drawLine(
            color = Color(0xFF9EE8E5).copy(alpha = a * 0.90f),
            start = Offset(pos.x - bodyLen * 0.58f, pos.y),
            end = Offset(pos.x + bodyLen * 0.26f, pos.y),
            strokeWidth = (bodyLen * 0.12f).coerceAtLeast(2.2f),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color(0xFFFFEAB0).copy(alpha = a * 0.95f),
            radius = (bodyLen * 0.11f).coerceAtLeast(2.4f),
            center = Offset(pos.x + bodyLen * 0.28f, pos.y)
        )
    }
}

/**
 * Draws immediate liquid-surface depression feedback on touch-down (0ms latency),
 * radial charged-wave sweep ring, predictive glide beads on reachable seeds, and bell resonance previews.
 */
private fun DrawScope.drawTouchContactAndAim(
    pondX: Float,
    pondY: Float,
    power: Float,
    isCharging: Boolean,
    simulation: PondSimulation,
    palette: PondVisualPalette,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(pondX, pondY)

    // Instant crisp liquid contact dimple the millisecond finger touches the water
    val baseR = (0.032f + power * 0.135f) * scale
    val glowColor = if (power > 0.62f) Color(0xFFFFE7A8) else palette.rippleColor

    drawCircle(
        color = glowColor.copy(alpha = 0.14f + power * 0.18f),
        radius = baseR * 1.25f,
        center = center
    )
    drawCircle(
        color = glowColor.copy(alpha = 0.44f + power * 0.34f),
        radius = baseR,
        center = center,
        style = Stroke(width = 2.0f + power * 2.2f)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.42f + power * 0.36f),
        radius = baseR * 0.52f,
        center = center,
        style = Stroke(width = 1.4f)
    )

    // Smooth radial charge progress sweep ring when holding a deep swell
    if (isCharging && power > 0.02f) {
        val sweepR = baseR * 1.14f
        drawArc(
            color = Color.White.copy(alpha = 0.72f + power * 0.24f),
            startAngle = -90f,
            sweepAngle = power * 360f,
            useCenter = false,
            topLeft = Offset(center.x - sweepR, center.y - sweepR),
            size = Size(sweepR * 2f, sweepR * 2f),
            style = Stroke(width = 3.0f, cap = StrokeCap.Round)
        )
    }

    // When charging a deep ripple, illuminate predictive dotted glide paths on reachable seeds & bells!
    if (isCharging && power > 0.05f) {
        val reach = 0.72f + power * 0.24f
        for (seed in simulation.seeds) {
            if (seed.captureState != CaptureState.FREE) continue
            val dx = seed.x - pondX
            val dy = seed.y - pondY
            val dist = hypot(dx, dy)
            if (dist > 0.02f && dist < reach * 0.85f) {
                val nx = dx / dist
                val ny = dy / dist
                val falloff = (1f - (dist / reach).coerceIn(0f, 1f)).pow(1.16f)
                val guideLen = (0.060f + falloff * (0.095f + power * 0.095f)) * scale
                val seedScreen = toScreen(seed.x, seed.y)
                val startOffset = Offset(
                    seedScreen.x + nx * (seed.radius * scale * 1.25f),
                    seedScreen.y + ny * (seed.radius * scale * 1.25f)
                )
                val endOffset = Offset(
                    startOffset.x + nx * guideLen,
                    startOffset.y + ny * guideLen
                )
                val sp = seedPaletteFor(seed.color)
                val guideAlpha = (0.30f + falloff * 0.50f) * (0.52f + power * 0.48f)

                drawLine(
                    color = sp.core.copy(alpha = guideAlpha * 0.75f),
                    start = startOffset,
                    end = endOffset,
                    strokeWidth = 2.4f,
                    cap = StrokeCap.Round
                )
                // 3 tapered predictive trajectory pearls showing smooth glide momentum
                for (step in 1..3) {
                    val frac = step / 3f
                    val beadCenter = Offset(
                        startOffset.x + (endOffset.x - startOffset.x) * frac,
                        startOffset.y + (endOffset.y - startOffset.y) * frac
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = guideAlpha * (1.05f - frac * 0.35f)),
                        radius = (3.8f - frac * 1.2f),
                        center = beadCenter
                    )
                }
            }
        }

        // Subtle golden chime preview ring on Resonance Bells within wave reach
        for (bell in simulation.bells) {
            val dist = hypot(bell.x - pondX, bell.y - pondY)
            if (dist > 0.02f && dist < reach) {
                val bellScreen = toScreen(bell.x, bell.y)
                drawCircle(
                    color = Color(0xFFFFE59E).copy(alpha = 0.28f + power * 0.34f),
                    radius = bell.radius * scale * (1.42f + power * 0.25f),
                    center = bellScreen,
                    style = Stroke(width = 2.0f)
                )
            }
        }
    }
}
