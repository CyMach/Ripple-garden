package com.example.data

import com.example.engine.POND_HEIGHT
import com.example.engine.POND_WIDTH
import com.example.model.CurrentZoneConfig
import com.example.model.FlowerConfig
import com.example.model.GlowPlantConfig
import com.example.model.LevelDefinition
import com.example.model.LilyPadConfig
import com.example.model.PondTheme
import com.example.model.ResonanceBellConfig
import com.example.model.SeedColor
import com.example.model.SeedConfig
import com.example.model.StoneConfig
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% offline deterministic Daily Pond generator.
 * Every player receives the same freshly composed pond for a given calendar date,
 * including a gentle Resonance Bell so free players can also experience echo chimes.
 */
object DailyPondGenerator {

    private val dailyTitles = listOf(
        "Morning Dew",
        "Quiet Lantern",
        "Willow Reflection",
        "Golden Ripple",
        "Soft Current",
        "Lotus Echo",
        "Evening Stillness",
        "Silver Mist",
        "Mossy Brook",
        "Starlit Calm",
        "Temple Breeze",
        "Amber Drift"
    )

    fun todayKey(): String {
        val cal = Calendar.getInstance()
        return formatCalendar(cal)
    }

    fun yesterdayKey(dateKey: String): String? {
        val parts = dateKey.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        val cal = Calendar.getInstance().apply {
            isLenient = false
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m - 1)
            set(Calendar.DAY_OF_MONTH, d)
            add(Calendar.DAY_OF_MONTH, -1)
        }
        return runCatching { formatCalendar(cal) }.getOrNull()
    }

    private fun formatCalendar(cal: Calendar): String {
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun generateForDateKey(dateKey: String = todayKey()): LevelDefinition {
        val hashSeed = dateKey.fold(1125899906842597L) { acc, ch -> acc * 31L + ch.code }
        val rng = Random(hashSeed)

        val baseThemes = listOf(PondTheme.MORNING, PondTheme.TWILIGHT, PondTheme.MOONLIT)
        val theme = baseThemes[rng.nextInt(baseThemes.size)]
        val title = dailyTitles[rng.nextInt(dailyTitles.size)]

        val seedCount = 2 + rng.nextInt(2) // 2 or 3 seeds
        val stoneCount = 1 + rng.nextInt(2) // 1 or 2 stones
        val includeCurrent = rng.nextBoolean()
        val bellCount = 1 + rng.nextInt(2) // 1 or 2 resonance bells

        val occupied = mutableListOf<Triple<Float, Float, Float>>()

        fun findSpot(clearance: Float, minY: Float = 0.26f, maxY: Float = POND_HEIGHT - 0.24f): Pair<Float, Float> {
            repeat(60) {
                val x = 0.18f + rng.nextFloat() * (POND_WIDTH - 0.36f)
                val y = minY + rng.nextFloat() * (maxY - minY)
                if (occupied.all { (ox, oy, orad) -> hypot(x - ox, y - oy) >= clearance + orad }) {
                    occupied.add(Triple(x, y, clearance))
                    return x to y
                }
            }
            val fx = 0.24f + (occupied.size % 3) * 0.26f
            val fy = 0.34f + (occupied.size / 3) * 0.32f
            occupied.add(Triple(fx, fy, clearance))
            return fx to fy
        }

        val stones = List(stoneCount) {
            val r = 0.068f + rng.nextFloat() * 0.022f
            val (sx, sy) = findSpot(r + 0.09f, minY = 0.50f, maxY = 1.06f)
            StoneConfig(sx, sy, r, rng.nextFloat() * 6.28f)
        }

        val bells = List(bellCount) { idx ->
            val (bx, by) = findSpot(0.11f, minY = 0.46f, maxY = 1.12f)
            ResonanceBellConfig(bx, by, pitchIndex = (idx * 3 + rng.nextInt(4)) % 8)
        }

        val colors = SeedColor.entries.shuffled(rng)
        val seeds = mutableListOf<SeedConfig>()
        val flowers = mutableListOf<FlowerConfig>()

        for (i in 0 until seedCount) {
            val color = colors[i % colors.size]
            val id = i + 1
            val flowerTop = (i % 2 == 0)
            val (fx, fy) = findSpot(
                clearance = 0.14f,
                minY = if (flowerTop) 0.24f else 0.98f,
                maxY = if (flowerTop) 0.54f else 1.32f
            )
            val (sx, sy) = findSpot(
                clearance = 0.13f,
                minY = if (flowerTop) 0.98f else 0.24f,
                maxY = if (flowerTop) 1.32f else 0.56f
            )
            flowers.add(
                FlowerConfig(
                    id = id,
                    x = fx,
                    y = fy,
                    color = color,
                    isMoonFlower = theme == PondTheme.MOONLIT && i == 0
                )
            )
            seeds.add(
                SeedConfig(
                    id = id,
                    x = sx,
                    y = sy,
                    color = color,
                    targetFlowerId = id
                )
            )
        }

        val currents = if (includeCurrent) {
            val angle = rng.nextFloat() * (2f * PI.toFloat())
            val isSwirlEddy = rng.nextFloat() < 0.45f
            listOf(
                CurrentZoneConfig(
                    x = 0.30f + rng.nextFloat() * 0.40f,
                    y = 0.58f + rng.nextFloat() * 0.38f,
                    radius = if (isSwirlEddy) 0.18f else 0.16f,
                    dirX = cos(angle),
                    dirY = sin(angle),
                    strength = if (isSwirlEddy) 0.24f else 0.18f,
                    swirl = if (isSwirlEddy) (if (rng.nextBoolean()) 1f else -1f) else 0f
                )
            )
        } else {
            emptyList()
        }

        val lilyPads = List(2) { idx ->
            LilyPadConfig(
                x = if (idx == 0) 0.14f else 0.86f,
                y = 0.34f + rng.nextFloat() * 0.86f,
                radius = 0.056f + rng.nextFloat() * 0.012f,
                notchAngle = rng.nextFloat() * 6.28f
            )
        }

        val glowPlants = List(2) {
            GlowPlantConfig(
                x = 0.22f + rng.nextFloat() * 0.56f,
                y = 0.38f + rng.nextFloat() * 0.80f
            )
        }

        return LevelDefinition(
            id = 2000,
            title = "Daily • $title",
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
