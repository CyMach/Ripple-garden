package com.example.ui.canvas

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.engine.CaptureState
import com.example.engine.DragonflyEntity
import com.example.engine.FlowerEntity
import com.example.engine.GlowPlantEntity
import com.example.engine.KoiEntity
import com.example.engine.LilyPadEntity
import com.example.engine.PondSimulation
import com.example.engine.ResonanceBellEntity
import com.example.engine.RippleEntity
import com.example.engine.SeedEntity
import com.example.engine.StoneEntity
import com.example.model.GameWorld
import com.example.ui.theme.PondVisualPalette
import com.example.ui.theme.seedPaletteForWorld
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

private val pixelDashEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)
private val sonarDashEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 10f), 0f)

internal fun DrawScope.drawArcadeWorldBackdropDetails(
    world: GameWorld,
    palette: PondVisualPalette,
    time: Float,
    reducedMotion: Boolean,
    audioPulse: Float,
    path: Path
) {
    val speed = if (reducedMotion) 0.1f else 1f
    when (world) {
        GameWorld.ROCKET_TOYBOX -> {
            // Playful dotted adventure-map wave arcs + bright ocean sparkles
            val spacingY = size.height / 7f
            for (row in 1..6) {
                val yBase = row * spacingY
                val drift = sin(time * 0.7f * speed + row * 1.3f) * 14f
                for (col in 0..4) {
                    val cx = size.width * (0.12f + col * 0.20f) + drift
                    drawArc(
                        color = Color(0x2899F6FF),
                        startAngle = 200f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(cx - 28f, yBase - 12f),
                        size = Size(56f, 24f),
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                    )
                }
            }
            // Cheerful soft rainbow-sun ring shimmer top-right
            val sunCenter = Offset(size.width * 0.85f, size.height * 0.12f)
            drawCircle(
                color = Color(0x26FFE066),
                radius = size.minDimension * (0.28f + audioPulse * 0.04f),
                center = sunCenter
            )
            drawCircle(
                color = Color(0x1EFFFFFF),
                radius = size.minDimension * 0.15f,
                center = sunCenter
            )
        }

        GameWorld.RETRO_CAVERN -> {
            // Classic 16-bit dungeon stone tile grid
            val cell = (size.minDimension / 11f).coerceAtLeast(32f)
            val cols = (size.width / cell).toInt() + 1
            val rows = (size.height / cell).toInt() + 1
            for (c in 0..cols) {
                val x = c * cell
                drawLine(
                    color = Color(0x183E5699),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1.5f
                )
            }
            for (r in 0..rows) {
                val y = r * cell
                drawLine(
                    color = Color(0x183E5699),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.5f
                )
            }
            // Iconic red brick border strips along left & right dungeon walls
            val wallW = (size.width * 0.036f).coerceIn(10f, 20f)
            val brickH = 26f
            val brickCount = (size.height / brickH).toInt() + 1
            for (i in 0..brickCount) {
                val y = i * brickH
                val offset = if (i % 2 == 0) 0f else 4f
                drawRect(
                    color = Color(0x5A992B1F),
                    topLeft = Offset(0f, y + 1f),
                    size = Size(wallW - offset * 0.4f, brickH - 3f)
                )
                drawRect(
                    color = Color(0x5A992B1F),
                    topLeft = Offset(size.width - wallW + offset * 0.4f, y + 1f),
                    size = Size(wallW, brickH - 3f)
                )
            }
            // Warm flickering torch halos at upper corners
            val flicker = 0.85f + sin(time * 7.5f * speed) * 0.15f + audioPulse * 0.18f
            val torchR = size.minDimension * 0.24f * flicker
            drawCircle(color = Color(0x20FF8822), radius = torchR, center = Offset(size.width * 0.10f, size.height * 0.16f))
            drawCircle(color = Color(0x20FF8822), radius = torchR, center = Offset(size.width * 0.90f, size.height * 0.16f))
        }

        GameWorld.NIGHT_OWL -> {
            // Tactical midnight rooftop blueprint grid
            val gridStep = (size.minDimension / 9f).coerceAtLeast(38f)
            var gx = 0f
            while (gx < size.width) {
                drawLine(Color(0x1238D9FF), Offset(gx, 0f), Offset(gx, size.height), 1f)
                gx += gridStep
            }
            var gy = 0f
            while (gy < size.height) {
                drawLine(Color(0x1238D9FF), Offset(0f, gy), Offset(size.width, gy), 1f)
                gy += gridStep
            }

            // Sweeping golden clocktower searchlight cone across the night sky
            val sweep1 = sin(time * 0.35f * speed) * size.width * 0.26f
            val origin1 = Offset(size.width * 0.16f, size.height * 1.04f)
            val target1 = Offset(size.width * 0.52f + sweep1, size.height * 0.16f)
            path.reset()
            path.moveTo(origin1.x, origin1.y)
            path.lineTo(target1.x - size.width * 0.14f, target1.y)
            path.lineTo(target1.x + size.width * 0.14f, target1.y)
            path.close()
            drawPath(path, color = Color(0x16FFD600))
            drawCircle(
                color = Color(0x20FFD600),
                radius = size.minDimension * (0.19f + audioPulse * 0.03f),
                center = target1
            )
            // Subtle night-owl emblem shadow inside the spotlight disk
            drawOwlSilhouette(target1, size.minDimension * 0.075f, Color(0x28080B12), path)

            // Diagonal midnight city rain streaks
            if (!reducedMotion) {
                for (i in 0 until 14) {
                    val rx = ((i * 97f + time * 85f) % (size.width + 60f)) - 30f
                    val ry = ((i * 151f + time * 420f) % (size.height + 80f)) - 40f
                    drawLine(
                        color = Color(0x18A8D8FF),
                        start = Offset(rx, ry),
                        end = Offset(rx - 8f, ry + 26f),
                        strokeWidth = 1.4f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        GameWorld.SPACE_PINBALL -> {
            // Retro Cosmic Pinball synthwave grid & glowing neon rails
            val railW = 6f
            drawLine(
                color = Color(0x5500F5FF),
                start = Offset(railW, 0f),
                end = Offset(railW, size.height),
                strokeWidth = 3f
            )
            drawLine(
                color = Color(0x55FF2E93),
                start = Offset(size.width - railW, 0f),
                end = Offset(size.width - railW, size.height),
                strokeWidth = 3f
            )
            // Concentric cosmic radar rings in the table center
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            for (ring in 1..4) {
                drawCircle(
                    color = if (ring % 2 == 0) Color(0x16FF2E93) else Color(0x1600F5FF),
                    radius = size.minDimension * (0.18f * ring),
                    center = center,
                    style = Stroke(width = 1.6f)
                )
            }
            // Subtle neon diagonal lane lines
            val laneScroll = if (reducedMotion) 0f else (time * 24f) % 72f
            var y = -72f + laneScroll
            while (y < size.height + 72f) {
                drawLine(
                    color = Color(0x1200F5FF),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.2f
                )
                y += 72f
            }
        }

        GameWorld.CLASSIC_GARDEN -> Unit
    }
}

internal fun DrawScope.drawArcadeBackgroundCruiser(
    koi: KoiEntity,
    world: GameWorld,
    scale: Float,
    path: Path,
    toScreen: (Float, Float) -> Offset
) {
    val head = toScreen(koi.spineX[0], koi.spineY[0])
    val neck = toScreen(koi.spineX[1], koi.spineY[1])
    val tail = toScreen(koi.spineX[koi.segmentCount - 1], koi.spineY[koi.segmentCount - 1])
    val angleDeg = Math.toDegrees(atan2((head.y - neck.y).toDouble(), (head.x - neck.x).toDouble())).toFloat()
    val len = koi.size * 0.95f * scale
    val alpha = (0.48f + koi.shimmerGlow * 0.25f).coerceAtMost(0.82f)

    when (world) {
        GameWorld.ROCKET_TOYBOX -> {
            // Adorable yellow/blue Toy Submarine cruising underwater with bubble wake!
            val subColor = when (koi.variant % 3) {
                0 -> Color(0xFFFFD43B)
                1 -> Color(0xFFFF6B3D)
                else -> Color(0xFF4BE8FF)
            }
            drawCircle(Color(0x30FFFFFF), radius = len * 0.08f, center = tail)
            drawCircle(Color(0x22FFFFFF), radius = len * 0.12f, center = Offset(tail.x + 8f, tail.y + 5f))
            rotate(degrees = angleDeg, pivot = neck) {
                // Hull
                drawOval(
                    color = subColor.copy(alpha = alpha),
                    topLeft = Offset(neck.x - len * 0.48f, neck.y - len * 0.22f),
                    size = Size(len * 0.96f, len * 0.44f)
                )
                // Conning tower
                drawRoundRect(
                    color = subColor.copy(alpha = alpha),
                    topLeft = Offset(neck.x - len * 0.08f, neck.y - len * 0.34f),
                    size = Size(len * 0.24f, len * 0.18f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                // Bright porthole windows
                for (p in -1..1) {
                    drawCircle(
                        color = Color(0xFF0A2E5C).copy(alpha = alpha * 0.9f),
                        radius = len * 0.075f,
                        center = Offset(neck.x + p * len * 0.20f, neck.y)
                    )
                    drawCircle(
                        color = Color(0xFF8EF4FF).copy(alpha = alpha),
                        radius = len * 0.048f,
                        center = Offset(neck.x + p * len * 0.20f, neck.y)
                    )
                }
                // Propeller tail
                drawRect(
                    color = Color(0xFFFF5A36).copy(alpha = alpha),
                    topLeft = Offset(neck.x - len * 0.56f, neck.y - len * 0.14f),
                    size = Size(len * 0.09f, len * 0.28f)
                )
            }
        }

        GameWorld.RETRO_CAVERN -> {
            // Chunky 8-bit Pixel Dungeon Slime / Cave Cruiser made of crisp blocks
            val primary = when (koi.variant % 3) {
                0 -> Color(0xFFFF4242)
                1 -> Color(0xFF00E5FF)
                else -> Color(0xFF47FF69)
            }
            val px = (len * 0.16f).coerceAtLeast(5f)
            for (s in koi.segmentCount - 1 downTo 0) {
                val pt = toScreen(koi.spineX[s], koi.spineY[s])
                val block = px * (1.25f - s * 0.11f)
                drawRect(
                    color = primary.copy(alpha = alpha * 0.72f),
                    topLeft = Offset(pt.x - block * 0.5f, pt.y - block * 0.5f),
                    size = Size(block, block)
                )
            }
            // Bright pixel eye
            drawRect(
                color = Color(0xFFFFFFB3).copy(alpha = alpha),
                topLeft = Offset(head.x - px * 0.22f, head.y - px * 0.22f),
                size = Size(px * 0.44f, px * 0.44f)
            )
        }

        GameWorld.NIGHT_OWL -> {
            // Sleek Stealth Owl-Glider cruising beneath the rooftops
            rotate(degrees = angleDeg, pivot = neck) {
                // Cyan afterburner trail
                drawLine(
                    color = Color(0xFF38D9FF).copy(alpha = alpha * 0.55f),
                    start = Offset(neck.x - len * 0.36f, neck.y),
                    end = Offset(neck.x - len * 0.82f, neck.y),
                    strokeWidth = len * 0.11f,
                    cap = StrokeCap.Round
                )
                // Swept stealth wings
                path.reset()
                path.moveTo(neck.x + len * 0.48f, neck.y)
                path.lineTo(neck.x - len * 0.16f, neck.y - len * 0.46f)
                path.lineTo(neck.x - len * 0.36f, neck.y - len * 0.14f)
                path.lineTo(neck.x - len * 0.26f, neck.y)
                path.lineTo(neck.x - len * 0.36f, neck.y + len * 0.14f)
                path.lineTo(neck.x - len * 0.16f, neck.y + len * 0.46f)
                path.close()
                drawPath(path, color = Color(0xFF1F2B40).copy(alpha = alpha * 0.95f))
                drawPath(path, color = Color(0xFFFFD600).copy(alpha = alpha * 0.65f), style = Stroke(width = 1.6f))
                // Twin glowing golden cockpit/headlights
                drawCircle(
                    color = Color(0xFFFFD600).copy(alpha = alpha),
                    radius = len * 0.06f,
                    center = Offset(neck.x + len * 0.18f, neck.y)
                )
            }
        }

        GameWorld.SPACE_PINBALL -> {
            // Retro Starfighter cruising with twin neon ion streams
            val jetColor = if (koi.variant % 2 == 0) Color(0xFF00F5FF) else Color(0xFFFF2E93)
            rotate(degrees = angleDeg, pivot = neck) {
                drawLine(
                    color = jetColor.copy(alpha = alpha * 0.50f),
                    start = Offset(neck.x - len * 0.30f, neck.y - len * 0.12f),
                    end = Offset(neck.x - len * 0.78f, neck.y - len * 0.12f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = jetColor.copy(alpha = alpha * 0.50f),
                    start = Offset(neck.x - len * 0.30f, neck.y + len * 0.12f),
                    end = Offset(neck.x - len * 0.78f, neck.y + len * 0.12f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
                path.reset()
                path.moveTo(neck.x + len * 0.50f, neck.y)
                path.lineTo(neck.x - len * 0.34f, neck.y - len * 0.38f)
                path.lineTo(neck.x - len * 0.20f, neck.y)
                path.lineTo(neck.x - len * 0.34f, neck.y + len * 0.38f)
                path.close()
                drawPath(path, color = Color(0xFF332D6B).copy(alpha = alpha))
                drawPath(path, color = jetColor.copy(alpha = alpha * 0.85f), style = Stroke(width = 1.8f))
            }
        }

        GameWorld.CLASSIC_GARDEN -> Unit
    }
}

internal fun DrawScope.drawArcadeObstacle(
    stone: StoneEntity,
    world: GameWorld,
    palette: PondVisualPalette,
    scale: Float,
    path: Path,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(stone.x, stone.y)
    val r = stone.radius * scale
    val shimmer = stone.shimmerIntensity

    when (world) {
        GameWorld.ROCKET_TOYBOX -> {
            // Colorful chunky Toy Building Block with 4 glossy raised studs!
            val blockColor = when (((stone.seedAngle * 10f).toInt().mod(3))) {
                0 -> Color(0xFFFF5938) // Bright toy red-orange
                1 -> Color(0xFF2CC94E) // Toy brick green
                else -> Color(0xFFFFB81C) // Toy brick yellow
            }
            val darkRim = Color(0xFF1A2844)
            // Soft shadow
            drawRoundRect(
                color = Color(0x45041024),
                topLeft = Offset(center.x - r * 0.88f + 5f, center.y - r * 0.88f + 7f),
                size = Size(r * 1.76f, r * 1.76f),
                cornerRadius = CornerRadius(r * 0.34f, r * 0.34f)
            )
            // Outer flash ring when splashed
            if (shimmer > 0.04f) {
                drawRoundRect(
                    color = Color(0xFF66F4FF).copy(alpha = shimmer * 0.72f),
                    topLeft = Offset(center.x - r * 0.98f, center.y - r * 0.98f),
                    size = Size(r * 1.96f, r * 1.96f),
                    cornerRadius = CornerRadius(r * 0.38f, r * 0.38f),
                    style = Stroke(width = 3.2f)
                )
            }
            drawRoundRect(
                color = blockColor,
                topLeft = Offset(center.x - r * 0.88f, center.y - r * 0.88f),
                size = Size(r * 1.76f, r * 1.76f),
                cornerRadius = CornerRadius(r * 0.34f, r * 0.34f)
            )
            drawRoundRect(
                color = darkRim.copy(alpha = 0.25f),
                topLeft = Offset(center.x - r * 0.88f, center.y - r * 0.88f),
                size = Size(r * 1.76f, r * 1.76f),
                cornerRadius = CornerRadius(r * 0.34f, r * 0.34f),
                style = Stroke(width = 2.5f)
            )
            // 4 iconic toy brick studs
            val studOff = r * 0.36f
            val studR = r * 0.22f
            for (sx in -1..1 step 2) {
                for (sy in -1..1 step 2) {
                    val sc = Offset(center.x + sx * studOff, center.y + sy * studOff)
                    drawCircle(Color(0x30000000), studR, Offset(sc.x + 2f, sc.y + 3f))
                    drawCircle(blockColor, studR, sc)
                    drawCircle(Color(0x55FFFFFF), studR * 0.55f, Offset(sc.x - studR * 0.2f, sc.y - studR * 0.2f))
                }
            }
        }

        GameWorld.RETRO_CAVERN -> {
            // Classic Retro Red Brick Block with crisp mortar lines!
            val half = r * 0.92f
            drawRect(
                color = Color(0x66000000),
                topLeft = Offset(center.x - half + 5f, center.y - half + 6f),
                size = Size(half * 2f, half * 2f)
            )
            drawRect(
                color = Color(0xFF42120E),
                topLeft = Offset(center.x - half, center.y - half),
                size = Size(half * 2f, half * 2f)
            )
            val brickColor = Color(0xFFC43D29)
            val hiColor = Color(0xFFFF7A52)
            val pad = 3f
            val rowH = (half * 2f - pad * 3f) * 0.5f
            // Top two bricks
            drawRect(brickColor, Offset(center.x - half + pad, center.y - half + pad), Size(half - pad * 1.5f, rowH))
            drawRect(brickColor, Offset(center.x + pad * 0.5f, center.y - half + pad), Size(half - pad * 1.5f, rowH))
            // Bottom offset brick
            drawRect(brickColor, Offset(center.x - half + pad, center.y + pad * 0.5f), Size(half * 2f - pad * 2f, rowH))
            // Pixel top bevels
            drawLine(hiColor, Offset(center.x - half + pad, center.y - half + pad + 1f), Offset(center.x + half - pad, center.y - half + pad + 1f), 2.5f)
            drawRect(
                color = if (shimmer > 0.05f) Color(0xFF00F0FF).copy(alpha = 0.45f + shimmer * 0.55f) else Color(0x55FFCC00),
                topLeft = Offset(center.x - half, center.y - half),
                size = Size(half * 2f, half * 2f),
                style = Stroke(width = 2.2f + shimmer * 2f)
            )
        }

        GameWorld.NIGHT_OWL -> {
            // Octagonal Armored Art-Deco Rooftop Pillar with yellow tactical chevrons
            path.reset()
            for (i in 0 until 8) {
                val a = (i * 45f + 22.5f) * (PI.toFloat() / 180f)
                val px = center.x + cos(a) * r
                val py = center.y + sin(a) * r
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, color = Color(0xFF192233))
            drawPath(
                path,
                color = if (shimmer > 0.05f) Color(0xFF38D9FF).copy(alpha = 0.55f + shimmer * 0.45f) else Color(0x88FFD600),
                style = Stroke(width = 2.6f + shimmer * 1.8f)
            )
            drawCircle(color = Color(0xFF28354D), radius = r * 0.62f, center = center)
            drawCircle(
                color = Color(0xFFFFD600).copy(alpha = 0.35f + shimmer * 0.5f),
                radius = r * 0.28f,
                center = center,
                style = Stroke(width = 2.2f)
            )
        }

        GameWorld.SPACE_PINBALL -> {
            // Metallic Chrome Pinball Post Bumper with electric neon halo!
            drawCircle(Color(0x55000000), r * 1.06f, Offset(center.x + 4f, center.y + 6f))
            drawCircle(
                color = Color(0xFFFF2E93).copy(alpha = 0.25f + shimmer * 0.55f),
                radius = r * (1.22f + shimmer * 0.16f),
                center = center
            )
            drawCircle(Color(0xFF281F54), r, center)
            drawCircle(
                color = Color(0xFFFF2E93),
                radius = r * 0.92f,
                center = center,
                style = Stroke(width = 3.2f)
            )
            drawCircle(Color(0xFF7D78B8), r * 0.58f, center)
            drawCircle(Color(0xFFE6EEFF), r * 0.28f, Offset(center.x - r * 0.14f, center.y - r * 0.14f))
        }

        GameWorld.CLASSIC_GARDEN -> Unit
    }
}

internal fun DrawScope.drawArcadePlatform(
    pad: LilyPadEntity,
    world: GameWorld,
    palette: PondVisualPalette,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(pad.x, pad.y)
    val bobScale = 1f + sin(pad.rippleBob * PI.toFloat()) * 0.055f
    val r = pad.radius * scale * bobScale

    when (world) {
        GameWorld.ROCKET_TOYBOX -> {
            // Inflatable striped beach/pool float ring!
            drawCircle(Color(0x38041024), r * 1.06f, Offset(center.x + 4f, center.y + 6f))
            drawCircle(Color(0xFFFFD43B), r, center)
            for (seg in 0 until 4) {
                drawArc(
                    color = Color(0xFFFF5A36),
                    startAngle = seg * 90f + Math.toDegrees(pad.notchAngle.toDouble()).toFloat(),
                    sweepAngle = 42f,
                    useCenter = true,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = Size(r * 2f, r * 2f)
                )
            }
            drawCircle(palette.waterMid, r * 0.44f, center)
            drawCircle(Color(0x66FFFFFF), r * 0.85f, center, style = Stroke(width = 2.2f))
        }

        GameWorld.RETRO_CAVERN -> {
            // Wooden Dungeon Crate Platform
            val half = r * 0.86f
            drawRect(Color(0xFF5A3719), Offset(center.x - half, center.y - half), Size(half * 2f, half * 2f))
            drawRect(Color(0xFFA66B32), Offset(center.x - half + 4f, center.y - half + 4f), Size(half * 2f - 8f, half * 2f - 8f))
            drawLine(Color(0xFF5A3719), Offset(center.x - half + 4f, center.y - half + 4f), Offset(center.x + half - 4f, center.y + half - 4f), 3f)
            drawLine(Color(0xFF5A3719), Offset(center.x + half - 4f, center.y - half + 4f), Offset(center.x - half + 4f, center.y + half - 4f), 3f)
        }

        GameWorld.NIGHT_OWL -> {
            // Tactical Rooftop Helipad Shield
            drawCircle(Color(0xFF1F2B40), r, center)
            drawCircle(Color(0xAAFFD600), r * 0.92f, center, style = Stroke(width = 2.4f))
            drawCircle(Color(0x4438D9FF), r * 0.62f, center, style = Stroke(width = 1.6f))
            drawLine(Color(0x88FFD600), Offset(center.x - r * 0.28f, center.y - r * 0.34f), Offset(center.x - r * 0.28f, center.y + r * 0.34f), 3f)
            drawLine(Color(0x88FFD600), Offset(center.x + r * 0.28f, center.y - r * 0.34f), Offset(center.x + r * 0.28f, center.y + r * 0.34f), 3f)
            drawLine(Color(0x88FFD600), Offset(center.x - r * 0.28f, center.y), Offset(center.x + r * 0.28f, center.y), 3f)
        }

        GameWorld.SPACE_PINBALL -> {
            // Neon Deflector Pad
            drawCircle(Color(0xFF1E1A4D), r, center)
            drawCircle(Color(0xAA00F5FF), r * 0.92f, center, style = Stroke(width = 2.6f))
            drawCircle(Color(0x88FF2E93), r * 0.56f, center, style = Stroke(width = 2.0f))
        }

        GameWorld.CLASSIC_GARDEN -> Unit
    }
}

internal fun DrawScope.drawArcadeTarget(
    flower: FlowerEntity,
    world: GameWorld,
    highContrast: Boolean,
    time: Float,
    scale: Float,
    path: Path,
    symbolPath: Path,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(flower.x, flower.y)
    val captureR = flower.captureRadius * scale
    val sp = seedPaletteForWorld(flower.color, world)
    val rawBloom = flower.bloomProgress.coerceIn(0f, 1f)
    val bloom = 1f - (1f - rawBloom).pow(3f)
    val awaken = flower.moonAwakening.coerceIn(0.32f, 1f)

    // Outer capture target ring or victory burst aura
    if (!flower.isBloomed) {
        val breathe = 1f + sin(time * 2.6f + flower.id) * 0.055f
        drawCircle(color = sp.halo.copy(alpha = 0.16f * awaken), radius = captureR * 1.14f, center = center)
        drawCircle(
            color = sp.halo.copy(alpha = 0.65f * awaken),
            radius = captureR * breathe,
            center = center,
            style = Stroke(
                width = 2.8f,
                pathEffect = if (world == GameWorld.RETRO_CAVERN) pixelDashEffect else null
            )
        )
    } else {
        val auraR = captureR * (1.42f + bloom * 0.72f + flower.pulseTimer * 0.55f)
        drawCircle(color = sp.halo.copy(alpha = 0.24f * bloom), radius = auraR, center = center)
        drawCircle(color = sp.core.copy(alpha = 0.34f * bloom), radius = auraR * 0.58f, center = center)
    }

    when (world) {
        GameWorld.ROCKET_TOYBOX -> {
            // Star Launchpad Hoop with chunky 5-point cartoon star!
            drawCircle(Color(0xFF0D2B54), captureR * 0.78f, center)
            drawCircle(sp.petalOuter.copy(alpha = 0.90f * awaken), captureR * 0.78f, center, style = Stroke(width = 4.2f))
            val starR = captureR * (0.48f + bloom * 0.34f)
            rotate(degrees = if (flower.isBloomed) time * 34f else sin(time * 1.8f + flower.id) * 8f, pivot = center) {
                buildStarPath(path, center, starR, starR * 0.48f, 5)
                drawPath(path, color = sp.petalInner.copy(alpha = (0.85f + bloom * 0.15f) * awaken))
                drawPath(path, color = Color.White.copy(alpha = 0.85f * awaken), style = Stroke(width = 2.0f))
            }
            drawCircle(Color.White.copy(alpha = 0.92f), captureR * 0.12f, center)
        }

        GameWorld.RETRO_CAVERN -> {
            // Iconic Golden Pixel Trophy Chalice inside arcade frame!
            val boxR = captureR * 0.76f
            drawRect(
                color = Color(0xFF151936),
                topLeft = Offset(center.x - boxR, center.y - boxR),
                size = Size(boxR * 2f, boxR * 2f)
            )
            drawRect(
                color = sp.halo.copy(alpha = (0.70f + bloom * 0.30f) * awaken),
                topLeft = Offset(center.x - boxR, center.y - boxR),
                size = Size(boxR * 2f, boxR * 2f),
                style = Stroke(width = 3.0f)
            )
            // Pixel Trophy Cup silhouette
            val s = captureR * (0.58f + bloom * 0.24f)
            val cupColor = if (flower.isBloomed) Color(0xFFFFD600) else sp.petalInner.copy(alpha = 0.92f * awaken)
            // Cup bowl
            drawRect(cupColor, Offset(center.x - s * 0.56f, center.y - s * 0.60f), Size(s * 1.12f, s * 0.58f))
            // Handles
            drawRect(cupColor, Offset(center.x - s * 0.80f, center.y - s * 0.48f), Size(s * 0.24f, s * 0.32f), style = Stroke(width = 3f))
            drawRect(cupColor, Offset(center.x + s * 0.56f, center.y - s * 0.48f), Size(s * 0.24f, s * 0.32f), style = Stroke(width = 3f))
            // Stem & base
            drawRect(cupColor, Offset(center.x - s * 0.16f, center.y - s * 0.02f), Size(s * 0.32f, s * 0.34f))
            drawRect(cupColor, Offset(center.x - s * 0.46f, center.y + s * 0.32f), Size(s * 0.92f, s * 0.24f))
            // Pixel shine
            drawRect(Color.White.copy(alpha = 0.88f), Offset(center.x - s * 0.34f, center.y - s * 0.46f), Size(s * 0.18f, s * 0.24f))
        }

        GameWorld.NIGHT_OWL -> {
            // Clocktower Owl-Signal Beacon Landing Pad!
            drawCircle(Color(0xFF0C1220), captureR * 0.84f, center)
            drawCircle(
                color = sp.halo.copy(alpha = (0.78f + bloom * 0.22f) * awaken),
                radius = captureR * 0.84f,
                center = center,
                style = Stroke(width = 3.2f)
            )
            // Illuminated yellow/colored spotlight core when active
            drawCircle(
                color = sp.petalInner.copy(alpha = (0.28f + bloom * 0.68f) * awaken),
                radius = captureR * (0.64f + bloom * 0.12f),
                center = center
            )
            // Bold stylized Night Owl emblem silhouette in the center!
            drawOwlSilhouette(
                center = center,
                radius = captureR * (0.48f + bloom * 0.14f),
                color = if (flower.isBloomed) Color(0xFF0B0E14) else sp.core.copy(alpha = 0.94f * awaken),
                path = path,
                eyeColor = if (flower.isBloomed) sp.halo else Color(0xFF0B0E14)
            )
        }

        GameWorld.SPACE_PINBALL -> {
            // Glowing Concentric Neon Pinball Bumper Target!
            drawCircle(Color(0xFF140E38), captureR * 0.86f, center)
            drawCircle(
                color = sp.petalOuter.copy(alpha = 0.95f * awaken),
                radius = captureR * (0.76f + bloom * 0.14f),
                center = center,
                style = Stroke(width = 5.5f)
            )
            drawCircle(
                color = sp.halo.copy(alpha = (0.35f + bloom * 0.55f) * awaken),
                radius = captureR * (0.56f + bloom * 0.12f),
                center = center
            )
            // Rotating neon arcade star/crosshair inside bumper
            rotate(degrees = time * (if (flower.isBloomed) 90f else 28f), pivot = center) {
                buildStarPath(path, center, captureR * (0.44f + bloom * 0.18f), captureR * 0.22f, 4)
                drawPath(path, color = Color.White.copy(alpha = 0.95f * awaken))
            }
        }

        GameWorld.CLASSIC_GARDEN -> Unit
    }

    if (highContrast && !flower.isBloomed) {
        drawArcadeHighContrastSymbol(center, captureR * 0.24f, flower.color.symbolIndex, Color(0xFF050B14), symbolPath)
    }
}

internal fun DrawScope.drawArcadeOrb(
    seed: SeedEntity,
    world: GameWorld,
    highContrast: Boolean,
    reducedMotion: Boolean,
    time: Float,
    scale: Float,
    path: Path,
    symbolPath: Path,
    toScreen: (Float, Float) -> Offset
) {
    val sp = seedPaletteForWorld(seed.color, world)
    val bobOffset = if (reducedMotion || seed.captureState != CaptureState.FREE) {
        0f
    } else {
        sin(seed.bobPhase * 1.4f) * 0.0055f * scale
    }
    val captureFade = if (seed.captureState == CaptureState.CAPTURING) {
        (1f - seed.captureProgress).coerceIn(0f, 1f)
    } else {
        1f
    }

    val rawPos = toScreen(seed.x, seed.y)
    val pos = Offset(rawPos.x, rawPos.y + bobOffset)

    // Magnetic capture tractor beam / tether when approaching matching goal
    if (seed.captureState == CaptureState.FREE && seed.attractStrength > 0.08f) {
        val fPos = toScreen(seed.attractFlowerX, seed.attractFlowerY)
        val sStr = seed.attractStrength
        drawLine(sp.halo.copy(alpha = sStr * 0.42f), pos, fPos, 7.5f, StrokeCap.Round)
        drawLine(Color.White.copy(alpha = sStr * 0.78f), pos, fPos, 2.5f, StrokeCap.Round)
    }

    // Vibrant arcade motion trail
    val count = seed.trailCapacity
    for (i in 0 until count - 1) {
        val idxA = (seed.trailHead - i + count) % count
        val idxB = (seed.trailHead - i - 1 + count) % count
        val a = toScreen(seed.trailX[idxA], seed.trailY[idxA])
        val b = toScreen(seed.trailX[idxB], seed.trailY[idxB])
        val frac = 1f - (i.toFloat() / count)
        if (world == GameWorld.RETRO_CAVERN) {
            if (i % 2 == 0) {
                val sq = (seed.radius * scale * 0.62f * frac).coerceAtLeast(3f)
                drawRect(
                    color = sp.halo.copy(alpha = frac * frac * 0.72f * captureFade),
                    topLeft = Offset(a.x - sq * 0.5f, a.y - sq * 0.5f),
                    size = Size(sq, sq)
                )
            }
        } else {
            drawLine(
                color = sp.halo.copy(alpha = frac * frac * 0.58f * captureFade),
                start = a,
                end = b,
                strokeWidth = (seed.radius * scale * 0.96f * frac).coerceAtLeast(2f),
                cap = StrokeCap.Round
            )
        }
    }

    val r = seed.radius * scale * (0.90f + 0.14f * captureFade)
    val speedMag = hypot(seed.vx, seed.vy)
    val headingDeg = if (speedMag > 0.03f) {
        Math.toDegrees(atan2(seed.vy.toDouble(), seed.vx.toDouble())).toFloat()
    } else {
        -45f
    }

    // Outer glow aura
    drawCircle(sp.halo.copy(alpha = (0.26f + seed.pulseGlow * 0.16f) * captureFade), r * 2.25f, pos)

    when (world) {
        GameWorld.ROCKET_TOYBOX -> {
            // Adorable Mini Toy Rocket pointing in flight direction!
            rotate(degrees = headingDeg, pivot = pos) {
                // Flame puff when moving
                if (speedMag > 0.04f) {
                    drawCircle(
                        color = Color(0xFFFFD43B).copy(alpha = 0.85f * captureFade),
                        radius = r * 0.52f,
                        center = Offset(pos.x - r * 0.95f, pos.y)
                    )
                    drawCircle(
                        color = Color(0xFFFF5A36).copy(alpha = 0.75f * captureFade),
                        radius = r * 0.34f,
                        center = Offset(pos.x - r * 1.15f, pos.y)
                    )
                }
                // Rocket fins
                path.reset()
                path.moveTo(pos.x - r * 0.25f, pos.y)
                path.lineTo(pos.x - r * 0.90f, pos.y - r * 0.82f)
                path.lineTo(pos.x - r * 0.85f, pos.y + r * 0.82f)
                path.close()
                drawPath(path, color = sp.petalOuter.copy(alpha = captureFade))
                // Rocket chunky fuselage
                drawOval(
                    color = Color.White.copy(alpha = 0.96f * captureFade),
                    topLeft = Offset(pos.x - r * 0.82f, pos.y - r * 0.56f),
                    size = Size(r * 1.65f, r * 1.12f)
                )
                // Colored nose cone
                path.reset()
                path.moveTo(pos.x + r * 1.12f, pos.y)
                path.lineTo(pos.x + r * 0.35f, pos.y - r * 0.50f)
                path.lineTo(pos.x + r * 0.35f, pos.y + r * 0.50f)
                path.close()
                drawPath(path, color = sp.halo.copy(alpha = captureFade))
                // Porthole window
                drawCircle(sp.petalOuter.copy(alpha = captureFade), r * 0.30f, Offset(pos.x + r * 0.05f, pos.y))
                drawCircle(Color(0xFFCCFAFF).copy(alpha = captureFade), r * 0.16f, Offset(pos.x + r * 0.08f, pos.y - r * 0.05f))
            }
        }

        GameWorld.RETRO_CAVERN -> {
            // Sparkling Faceted Pixel Diamond (classic retro cavern collectible!)
            val d = r * 1.12f
            path.reset()
            path.moveTo(pos.x, pos.y - d)
            path.lineTo(pos.x + d * 0.92f, pos.y)
            path.lineTo(pos.x, pos.y + d)
            path.lineTo(pos.x - d * 0.92f, pos.y)
            path.close()
            drawPath(path, color = sp.petalOuter.copy(alpha = captureFade))
            // Inner bright facet
            path.reset()
            path.moveTo(pos.x, pos.y - d * 0.72f)
            path.lineTo(pos.x + d * 0.62f, pos.y)
            path.lineTo(pos.x, pos.y + d * 0.72f)
            path.lineTo(pos.x - d * 0.62f, pos.y)
            path.close()
            drawPath(path, color = sp.petalInner.copy(alpha = captureFade))
            drawPath(path, color = Color.White.copy(alpha = 0.85f * captureFade), style = Stroke(width = 2.0f))
            // Crisp pixel glint square
            drawRect(
                color = Color.White.copy(alpha = 0.95f * captureFade),
                topLeft = Offset(pos.x - d * 0.24f, pos.y - d * 0.38f),
                size = Size(d * 0.26f, d * 0.26f)
            )
        }

        GameWorld.NIGHT_OWL -> {
            // Spinning Glowing Owl-Tech Sonar Core Disc!
            val spinDeg = time * 130f + seed.id * 45f
            drawCircle(Color(0xFF0E1624).copy(alpha = 0.94f * captureFade), r * 0.96f, pos)
            drawCircle(sp.halo.copy(alpha = 0.95f * captureFade), r * 0.96f, pos, style = Stroke(width = 3.0f))
            rotate(degrees = spinDeg, pivot = pos) {
                drawOwlSilhouette(pos, r * 0.72f, sp.core.copy(alpha = 0.96f * captureFade), path)
            }
            drawCircle(Color.White.copy(alpha = 0.92f * captureFade), r * 0.22f, pos)
        }

        GameWorld.SPACE_PINBALL -> {
            // High-Gloss Chrome Pinball Energy Sphere with Neon Core Ring!
            drawCircle(sp.petalOuter.copy(alpha = 0.95f * captureFade), r * 1.02f, pos)
            drawCircle(Color(0xFFDDE8FF).copy(alpha = 0.95f * captureFade), r * 0.80f, pos)
            drawCircle(sp.halo.copy(alpha = 0.92f * captureFade), r * 0.86f, pos, style = Stroke(width = 2.4f))
            drawCircle(
                color = Color.White.copy(alpha = 0.98f * captureFade),
                radius = r * 0.34f,
                center = Offset(pos.x - r * 0.22f, pos.y - r * 0.22f)
            )
        }

        GameWorld.CLASSIC_GARDEN -> Unit
    }

    if (highContrast) {
        drawArcadeHighContrastSymbol(pos, r * 0.44f, seed.color.symbolIndex, Color(0xFF050B14), symbolPath)
    }
}

internal fun DrawScope.drawArcadeWave(
    ripple: RippleEntity,
    world: GameWorld,
    palette: PondVisualPalette,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(ripple.originX, ripple.originY)
    val r = ripple.radius * scale
    val alpha = ripple.alpha
    if (alpha <= 0.005f || r <= 1f) return

    val ringColor = ripple.tintColor?.let { seedPaletteForWorld(it, world).halo } ?: palette.rippleColor

    when (world) {
        GameWorld.ROCKET_TOYBOX -> {
            // Bouncy cartoon double splash ring with sunny sparkles
            drawCircle(ringColor.copy(alpha = alpha * 0.78f), r, center, style = Stroke(width = 4.2f * (0.5f + alpha * 0.5f)))
            if (r > 18f) {
                drawCircle(Color(0xFFFFD43B).copy(alpha = alpha * 0.45f), r * 0.76f, center, style = Stroke(width = 2.4f))
            }
            // Cute splash droplets around ring crest
            for (i in 0 until 6) {
                val a = i * (PI.toFloat() / 3f) + r * 0.01f
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.80f),
                    radius = 3.2f,
                    center = Offset(center.x + cos(a) * r, center.y + sin(a) * r)
                )
            }
        }

        GameWorld.RETRO_CAVERN -> {
            // Crisp 8-bit Segmented Arcade Shockwave Ring
            drawCircle(
                color = ringColor.copy(alpha = alpha * 0.85f),
                radius = r,
                center = center,
                style = Stroke(width = 4.0f, pathEffect = pixelDashEffect)
            )
            if (r > 16f) {
                drawCircle(
                    color = Color(0xFFFFCC00).copy(alpha = alpha * 0.52f),
                    radius = r * 0.78f,
                    center = center,
                    style = Stroke(width = 2.2f, pathEffect = pixelDashEffect)
                )
            }
        }

        GameWorld.NIGHT_OWL -> {
            // Tactical Sonar Ping Ring with radar crosshair ticks
            drawCircle(
                color = ringColor.copy(alpha = alpha * 0.78f),
                radius = r,
                center = center,
                style = Stroke(width = 3.0f, pathEffect = sonarDashEffect)
            )
            drawCircle(
                color = Color(0xFFFFD600).copy(alpha = alpha * 0.45f),
                radius = r * 0.86f,
                center = center,
                style = Stroke(width = 1.6f)
            )
            // 4 cardinal radar ping ticks
            val tick = 7f
            for (k in 0 until 4) {
                val a = k * (PI.toFloat() * 0.5f)
                val sx = center.x + cos(a) * (r - tick)
                val sy = center.y + sin(a) * (r - tick)
                val ex = center.x + cos(a) * (r + tick)
                val ey = center.y + sin(a) * (r + tick)
                drawLine(Color(0xFFFFD600).copy(alpha = alpha * 0.85f), Offset(sx, sy), Offset(ex, ey), 2.4f)
            }
        }

        GameWorld.SPACE_PINBALL -> {
            // Dual-band Electric Cyan + Neon Magenta Plasma Shockwave
            drawCircle(ringColor.copy(alpha = alpha * 0.84f), r, center, style = Stroke(width = 3.6f))
            if (r > 14f) {
                drawCircle(Color(0xFFFF2E93).copy(alpha = alpha * 0.56f), r * 0.82f, center, style = Stroke(width = 2.4f))
            }
            drawArc(
                color = Color.White.copy(alpha = alpha * 0.80f),
                startAngle = 210f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 3.0f, cap = StrokeCap.Round)
            )
        }

        GameWorld.CLASSIC_GARDEN -> Unit
    }
}

internal fun DrawScope.drawArcadeFlyer(
    dragonfly: DragonflyEntity,
    world: GameWorld,
    scale: Float,
    path: Path,
    toScreen: (Float, Float) -> Offset
) {
    val pos = toScreen(dragonfly.x, dragonfly.y)
    val a = dragonfly.presenceAlpha.coerceIn(0f, 1f)
    val bodyLen = 0.052f * scale
    val deg = Math.toDegrees(dragonfly.heading.toDouble()).toFloat()

    when (world) {
        GameWorld.ROCKET_TOYBOX -> {
            // Cheerful Paper Airplane gliding across the playmat!
            rotate(degrees = deg, pivot = pos) {
                path.reset()
                path.moveTo(pos.x + bodyLen * 0.65f, pos.y)
                path.lineTo(pos.x - bodyLen * 0.55f, pos.y - bodyLen * 0.45f)
                path.lineTo(pos.x - bodyLen * 0.30f, pos.y)
                path.lineTo(pos.x - bodyLen * 0.55f, pos.y + bodyLen * 0.45f)
                path.close()
                drawPath(path, color = Color.White.copy(alpha = a * 0.95f))
                drawLine(
                    color = Color(0xFFFF5A36).copy(alpha = a * 0.85f),
                    start = Offset(pos.x + bodyLen * 0.60f, pos.y),
                    end = Offset(pos.x - bodyLen * 0.30f, pos.y),
                    strokeWidth = 2.5f
                )
            }
        }

        GameWorld.RETRO_CAVERN -> {
            // Flapping 8-bit Pixel Cave Firefly Sprite!
            val flap = sin(dragonfly.wingPhase * 0.7f) * bodyLen * 0.25f
            val px = (bodyLen * 0.20f).coerceAtLeast(4f)
            drawRect(Color(0xFF9F5CFF).copy(alpha = a * 0.92f), Offset(pos.x - px * 0.5f, pos.y - px * 0.5f), Size(px, px))
            drawRect(Color(0xFF7033CC).copy(alpha = a * 0.92f), Offset(pos.x - px * 1.9f, pos.y - px * 0.4f + flap), Size(px * 1.3f, px * 0.8f))
            drawRect(Color(0xFF7033CC).copy(alpha = a * 0.92f), Offset(pos.x + px * 0.6f, pos.y - px * 0.4f + flap), Size(px * 1.3f, px * 0.8f))
            drawRect(Color(0xFFFFD600).copy(alpha = a), Offset(pos.x - px * 0.25f, pos.y - px * 0.2f), Size(px * 0.2f, px * 0.2f))
            drawRect(Color(0xFFFFD600).copy(alpha = a), Offset(pos.x + px * 0.08f, pos.y - px * 0.2f), Size(px * 0.2f, px * 0.2f))
        }

        GameWorld.NIGHT_OWL -> {
            // Dramatic Swooping Night Owl Scout!
            rotate(degrees = deg + 90f, pivot = pos) {
                drawOwlSilhouette(pos, bodyLen * 0.62f, Color(0xFF0A0F1A).copy(alpha = a * 0.95f), path, eyeColor = Color(0xFFFFD600).copy(alpha = a))
                drawOwlSilhouette(pos, bodyLen * 0.62f, Color(0xFFFFD600).copy(alpha = a * 0.55f), path, strokeOnly = true)
            }
        }

        GameWorld.SPACE_PINBALL -> {
            // Glowing Mini UFO Saucer!
            drawOval(
                color = Color(0xFF9EA8FF).copy(alpha = a * 0.92f),
                topLeft = Offset(pos.x - bodyLen * 0.58f, pos.y - bodyLen * 0.22f),
                size = Size(bodyLen * 1.16f, bodyLen * 0.44f)
            )
            drawCircle(Color(0xFF00F5FF).copy(alpha = a * 0.92f), bodyLen * 0.26f, Offset(pos.x, pos.y - bodyLen * 0.10f))
            for (lamp in -1..1) {
                drawCircle(
                    color = if (lamp == 0) Color(0xFFFFE64D).copy(alpha = a) else Color(0xFFFF2E93).copy(alpha = a),
                    radius = 3.2f,
                    center = Offset(pos.x + lamp * bodyLen * 0.30f, pos.y + bodyLen * 0.04f)
                )
            }
        }

        GameWorld.CLASSIC_GARDEN -> Unit
    }
}

internal fun DrawScope.drawArcadeBell(
    bell: ResonanceBellEntity,
    world: GameWorld,
    time: Float,
    scale: Float,
    path: Path,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(bell.x, bell.y)
    val r = bell.radius * scale
    val ring = bell.ringIntensity.coerceIn(0f, 1f)
    val accent = when (world) {
        GameWorld.ROCKET_TOYBOX -> Color(0xFFFFD43B)
        GameWorld.RETRO_CAVERN -> Color(0xFFFFCC00)
        GameWorld.NIGHT_OWL -> Color(0xFF38D9FF)
        GameWorld.SPACE_PINBALL -> Color(0xFFFF2E93)
        GameWorld.CLASSIC_GARDEN -> Color(0xFFFFE49E)
    }

    drawCircle(accent.copy(alpha = 0.20f + ring * 0.35f), r * (1.85f + ring * 1.2f), center)
    drawCircle(Color(0xFF10192E), r * 0.92f, center)
    drawCircle(accent, r * 0.92f, center, style = Stroke(width = 3.0f + ring * 1.8f))

    if (world == GameWorld.RETRO_CAVERN) {
        // Classic Arcade Gold Coin slot
        drawCircle(Color(0xFFFFCC00), r * 0.68f, center)
        drawRect(Color(0xFF996600), Offset(center.x - r * 0.11f, center.y - r * 0.36f), Size(r * 0.22f, r * 0.72f))
    } else {
        rotate(degrees = time * 40f, pivot = center) {
            buildStarPath(path, center, r * (0.58f + ring * 0.18f), r * 0.26f, 5)
            drawPath(path, color = Color.White.copy(alpha = 0.94f))
        }
    }
}

internal fun DrawScope.drawArcadeGlowNode(
    gp: GlowPlantEntity,
    world: GameWorld,
    palette: PondVisualPalette,
    time: Float,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val center = toScreen(gp.x, gp.y)
    val r = gp.radius * scale
    val intensity = gp.glowIntensity.coerceIn(0.22f, 1f)
    val coreColor = palette.glowPlantCore
    drawCircle(coreColor.copy(alpha = 0.18f * intensity), r * (2.1f + intensity), center)
    drawCircle(coreColor.copy(alpha = 0.42f * intensity), r * 0.95f, center)
    drawCircle(Color.White.copy(alpha = 0.90f), r * (0.36f + sin(time * 4f) * 0.06f), center)
    drawCircle(coreColor.copy(alpha = 0.85f), r * 1.05f, center, style = Stroke(width = 2.2f))
}

internal fun DrawScope.drawArcadeAmbientParticles(
    simulation: PondSimulation,
    world: GameWorld,
    palette: PondVisualPalette,
    time: Float,
    reducedMotion: Boolean,
    scale: Float,
    toScreen: (Float, Float) -> Offset
) {
    val count = if (reducedMotion) simulation.motes.size / 2 else simulation.motes.size
    for (i in 0 until count) {
        val m = simulation.motes[i]
        val pos = toScreen(m.x, m.y)
        val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(time * 2.1f + m.phase))
        val r = m.size * scale
        val tint = palette.leafTints[i % palette.leafTints.size]

        when (world) {
            GameWorld.RETRO_CAVERN -> {
                val sq = (r * 1.9f).coerceAtLeast(3f)
                drawRect(
                    color = tint.copy(alpha = twinkle * 0.85f),
                    topLeft = Offset(pos.x - sq * 0.5f, pos.y - sq * 0.5f),
                    size = Size(sq, sq)
                )
            }
            GameWorld.ROCKET_TOYBOX -> {
                drawCircle(tint.copy(alpha = twinkle * 0.28f), r * 2.4f, pos)
                drawCircle(tint.copy(alpha = twinkle * 0.92f), r * 1.2f, pos)
            }
            GameWorld.NIGHT_OWL -> {
                drawCircle(tint.copy(alpha = twinkle * 0.25f), r * 2.2f, pos)
                drawCircle(Color(0xFFFFE45C).copy(alpha = twinkle * 0.80f), r * 0.9f, pos)
            }
            GameWorld.SPACE_PINBALL -> {
                drawCircle(tint.copy(alpha = twinkle * 0.28f), r * 2.4f, pos)
                drawLine(Color.White.copy(alpha = twinkle * 0.90f), Offset(pos.x - r * 2.2f, pos.y), Offset(pos.x + r * 2.2f, pos.y), 1.5f)
                drawLine(Color.White.copy(alpha = twinkle * 0.90f), Offset(pos.x, pos.y - r * 2.2f), Offset(pos.x, pos.y + r * 2.2f), 1.5f)
            }
            GameWorld.CLASSIC_GARDEN -> Unit
        }
    }
}

private fun DrawScope.drawOwlSilhouette(
    center: Offset,
    radius: Float,
    color: Color,
    path: Path,
    strokeOnly: Boolean = false,
    eyeColor: Color? = null
) {
    val w = radius * 1.22f
    val h = radius * 0.84f
    path.reset()
    // Rounded owl crown with angled feather tufts
    path.moveTo(center.x, center.y - h * 0.52f)
    path.lineTo(center.x + w * 0.20f, center.y - h * 0.72f)
    path.lineTo(center.x + w * 0.26f, center.y - h * 0.36f)
    // Right arched feathered owl wing
    path.quadraticTo(center.x + w * 0.70f, center.y - h * 0.66f, center.x + w, center.y - h * 0.14f)
    path.lineTo(center.x + w * 0.74f, center.y + h * 0.22f)
    path.lineTo(center.x + w * 0.44f, center.y + h * 0.36f)
    // Fan tail feathers
    path.lineTo(center.x + w * 0.22f, center.y + h * 0.70f)
    path.lineTo(center.x, center.y + h * 0.58f)
    path.lineTo(center.x - w * 0.22f, center.y + h * 0.70f)
    // Left arched feathered owl wing (mirrored)
    path.lineTo(center.x - w * 0.44f, center.y + h * 0.36f)
    path.lineTo(center.x - w * 0.74f, center.y + h * 0.22f)
    path.lineTo(center.x - w, center.y - h * 0.14f)
    path.quadraticTo(center.x - w * 0.70f, center.y - h * 0.66f, center.x - w * 0.26f, center.y - h * 0.36f)
    path.lineTo(center.x - w * 0.20f, center.y - h * 0.72f)
    path.close()
    if (strokeOnly) {
        drawPath(path, color = color, style = Stroke(width = 1.8f))
    } else {
        drawPath(path, color = color)
        if (eyeColor != null) {
            val eyeR = (radius * 0.13f).coerceAtLeast(1.8f)
            drawCircle(eyeColor, eyeR, Offset(center.x - w * 0.13f, center.y - h * 0.18f))
            drawCircle(eyeColor, eyeR, Offset(center.x + w * 0.13f, center.y - h * 0.18f))
        }
    }
}

private fun buildStarPath(path: Path, center: Offset, outerR: Float, innerR: Float, points: Int) {
    path.reset()
    val total = points * 2
    for (i in 0 until total) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = (i * PI.toFloat() / points) - (PI.toFloat() / 2f)
        val x = center.x + cos(angle) * r
        val y = center.y + sin(angle) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
}

private fun DrawScope.drawArcadeHighContrastSymbol(
    center: Offset,
    radius: Float,
    symbolIndex: Int,
    color: Color,
    path: Path
) {
    when (symbolIndex % 4) {
        0 -> drawCircle(color = color, radius = radius * 0.75f, center = center, style = Stroke(width = 2.6f))
        1 -> {
            path.reset()
            path.moveTo(center.x, center.y - radius)
            path.lineTo(center.x + radius, center.y)
            path.lineTo(center.x, center.y + radius)
            path.lineTo(center.x - radius, center.y)
            path.close()
            drawPath(path, color = color, style = Stroke(width = 2.6f))
        }
        2 -> {
            path.reset()
            path.moveTo(center.x, center.y - radius)
            path.lineTo(center.x + radius * 0.92f, center.y + radius * 0.78f)
            path.lineTo(center.x - radius * 0.92f, center.y + radius * 0.78f)
            path.close()
            drawPath(path, color = color, style = Stroke(width = 2.6f))
        }
        else -> {
            drawLine(color, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 2.6f, StrokeCap.Round)
            drawLine(color, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), 2.6f, StrokeCap.Round)
        }
    }
}
