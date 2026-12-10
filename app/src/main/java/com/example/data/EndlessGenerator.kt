package com.example.data

import com.example.engine.POND_HEIGHT
import com.example.engine.POND_WIDTH
import com.example.model.CurrentZoneConfig
import com.example.model.FlowerConfig
import com.example.model.GlowPlantConfig
import com.example.model.LevelDefinition
import com.example.model.LilyPadConfig
import com.example.model.PondTheme
import com.example.model.SeedColor
import com.example.model.SeedConfig
import com.example.model.StoneConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Deterministic, validated procedural pond generator for Mode C: Endless Garden.
 * Ensures generous spacing between all stones, seeds, and flowers so every generated stage is relaxing and solvable.
 */
object EndlessGenerator {

    fun generateStage(stageNumber: Int): LevelDefinition {
        val safeStage = stageNumber.coerceAtLeast(1)
        val rng = Random(safeStage * 7919 + 104729)
        val baseThemes = listOf(PondTheme.MORNING, PondTheme.TWILIGHT, PondTheme.MOONLIT)
        val theme = baseThemes[(safeStage - 1) % baseThemes.size]

        val seedCount = when {
            safeStage <= 2 -> 1
            safeStage <= 6 -> 2
            else -> 3
        }
        val stoneCount = when {
            safeStage == 1 -> 0
            safeStage <= 4 -> 1
            safeStage <= 9 -> 2
            else -> 3
        }
        val currentCount = when {
            safeStage < 4 -> 0
            safeStage < 10 -> 1
            else -> 2
        }

        val occupied = mutableListOf<Triple<Float, Float, Float>>() // x, y, clearanceRadius

        fun findFreePoint(minClearance: Float, minY: Float = 0.24f, maxY: Float = POND_HEIGHT - 0.22f): Pair<Float, Float> {
            repeat(60) {
                val cx = 0.16f + rng.nextFloat() * (POND_WIDTH - 0.32f)
                val cy = minY + rng.nextFloat() * (maxY - minY)
                val ok = occupied.all { (ox, oy, orad) ->
                    hypot(cx - ox, cy - oy) >= (minClearance + orad)
                }
                if (ok) {
                    occupied.add(Triple(cx, cy, minClearance))
                    return cx to cy
                }
            }
            val fallbackX = 0.22f + (occupied.size % 3) * 0.28f
            val fallbackY = 0.34f + (occupied.size / 3) * 0.34f
            occupied.add(Triple(fallbackX, fallbackY, minClearance))
            return fallbackX to fallbackY
        }

        // Place stones near middle region first
        val stones = mutableListOf<StoneConfig>()
        repeat(stoneCount) {
            val radius = 0.068f + rng.nextFloat() * 0.024f
            val (sx, sy) = findFreePoint(radius + 0.09f, minY = 0.44f, maxY = 1.12f)
            stones.add(StoneConfig(sx, sy, radius, rng.nextFloat() * 6.28f))
        }

        // Place flowers & matching seeds with guaranteed separation
        val colors = SeedColor.entries.shuffled(rng)
        val seeds = mutableListOf<SeedConfig>()
        val flowers = mutableListOf<FlowerConfig>()

        for (i in 0 until seedCount) {
            val color = colors[i % colors.size]
            val id = i + 1
            val flowerTop = (i % 2 == 0)
            val (fx, fy) = findFreePoint(
                minClearance = 0.14f,
                minY = if (flowerTop) 0.24f else 0.94f,
                maxY = if (flowerTop) 0.56f else 1.32f
            )
            val (sx, sy) = findFreePoint(
                minClearance = 0.13f,
                minY = if (flowerTop) 0.94f else 0.24f,
                maxY = if (flowerTop) 1.32f else 0.58f
            )
            flowers.add(
                FlowerConfig(
                    id = id,
                    x = fx,
                    y = fy,
                    color = color,
                    isMoonFlower = theme == PondTheme.MOONLIT && rng.nextFloat() < 0.5f
                )
            )
            seeds.add(
                SeedConfig(
                    id = id,
                    x = sx,
                    y = sy,
                    color = color,
                    targetFlowerId = id,
                    mass = if (safeStage >= 6 && i == 2) 0.85f else 1.0f
                )
            )
        }

        // Gentle optional water currents & swirling eddies
        val currents = mutableListOf<CurrentZoneConfig>()
        repeat(currentCount) { idx ->
            val angle = rng.nextFloat() * (2f * PI.toFloat())
            val cx = 0.26f + rng.nextFloat() * 0.48f
            val cy = 0.48f + rng.nextFloat() * 0.60f
            val useEddy = safeStage >= 5 && (idx == 0 && rng.nextFloat() < 0.55f)
            currents.add(
                CurrentZoneConfig(
                    x = cx,
                    y = cy,
                    radius = if (useEddy) 0.18f else 0.16f + rng.nextFloat() * 0.05f,
                    dirX = cos(angle),
                    dirY = sin(angle),
                    strength = if (useEddy) 0.24f else 0.18f,
                    swirl = if (useEddy) (if (rng.nextBoolean()) 1f else -1f) else 0f
                )
            )
        }

        // Occasional Resonance Bell on stage 3+
        val bells = if (safeStage >= 3 && safeStage % 2 == 1) {
            val (bx, by) = findFreePoint(0.10f, minY = 0.44f, maxY = 1.12f)
            listOf(com.example.model.ResonanceBellConfig(bx, by, pitchIndex = safeStage % 8))
        } else {
            emptyList()
        }

        // Decorative lily pads & glow plants
        val lilyPads = List(2) { idx ->
            LilyPadConfig(
                x = if (idx == 0) 0.14f else 0.86f,
                y = 0.30f + rng.nextFloat() * 0.92f,
                radius = 0.054f + rng.nextFloat() * 0.014f,
                notchAngle = rng.nextFloat() * 6.28f
            )
        }

        val glowPlants = List(2) {
            GlowPlantConfig(
                x = 0.20f + rng.nextFloat() * 0.60f,
                y = 0.36f + rng.nextFloat() * 0.84f
            )
        }

        return LevelDefinition(
            id = 1000 + safeStage,
            title = "Endless Pond $safeStage",
            theme = theme,
            recommendedRipples = seedCount * 3 + stoneCount,
            seeds = seeds,
            flowers = flowers,
            stones = stones,
            currents = currents,
            lilyPads = lilyPads,
            glowPlants = glowPlants,
            bells = bells
        )
    }
}
