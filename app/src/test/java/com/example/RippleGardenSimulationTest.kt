package com.example

import com.example.data.EndlessGenerator
import com.example.data.GameRepository
import com.example.data.LevelCatalog
import com.example.engine.CaptureState
import com.example.engine.PondSimulation
import com.example.model.FlowerConfig
import com.example.model.GameMode
import com.example.model.LevelDefinition
import com.example.model.PondTheme
import com.example.model.SeedColor
import com.example.model.SeedConfig
import com.example.model.SimulationEvent
import com.example.model.StoneConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class RippleGardenSimulationTest {

    @Test
    fun allThirtyLevelsAreValidAndWellSpaced() {
        assertEquals(30, LevelCatalog.levels.size)
        LevelCatalog.levels.forEachIndexed { index, level ->
            assertEquals(index + 1, level.id)
            assertTrue("Level ${level.id} must have seeds", level.seeds.isNotEmpty())
            assertEquals("Level ${level.id} seeds match flowers", level.seeds.size, level.flowers.size)
            for (seed in level.seeds) {
                val matchingFlower = level.flowers.firstOrNull { it.id == seed.targetFlowerId }
                assertNotNull("Level ${level.id} seed ${seed.id} missing target flower", matchingFlower)
                assertEquals(seed.color, matchingFlower!!.color)
                for (stone in level.stones) {
                    val dist = hypot(seed.x - stone.x, seed.y - stone.y)
                    assertTrue(
                        "Level ${level.id} seed ${seed.id} overlaps stone",
                        dist > stone.radius + 0.035f
                    )
                }
            }
        }
    }

    @Test
    fun ripplePushesSeedOnceAndGuidesItIntoMatchingFlower() {
        val sim = PondSimulation()
        val testLevel = LevelDefinition(
            id = 1,
            title = "Test",
            theme = PondTheme.MORNING,
            recommendedRipples = 2,
            seeds = listOf(SeedConfig(1, 0.50f, 0.85f, SeedColor.WARM_GOLD, 1)),
            flowers = listOf(FlowerConfig(1, 0.50f, 0.55f, SeedColor.WARM_GOLD))
        )
        sim.loadLevel(testLevel, GameMode.PUZZLE)

        // Tap behind the seed (below it) to push upward toward the flower
        sim.spawnRipple(0.50f, 0.96f)
        assertEquals(1, sim.rippleCount)

        var nudgedCount = 0
        var bloomed = false
        var completedEvent: SimulationEvent.LevelCompleted? = null

        repeat(180) {
            val events = sim.step(1f / 60f)
            for (e in events) {
                if (e is SimulationEvent.SeedNudged) nudgedCount++
                if (e is SimulationEvent.FlowerBloomed) bloomed = true
                if (e is SimulationEvent.LevelCompleted) completedEvent = e
            }
        }

        // Ripple must affect the seed exactly once
        assertEquals(1, nudgedCount)
        assertTrue("Seed should have moved upward toward flower", sim.seeds[0].y < 0.80f)

        // If not yet captured in 1 ripple, nudge once more right behind it
        if (!bloomed) {
            val s = sim.seeds[0]
            sim.spawnRipple(s.x, s.y + 0.10f)
            repeat(180) {
                val events = sim.step(1f / 60f)
                for (e in events) {
                    if (e is SimulationEvent.FlowerBloomed) bloomed = true
                    if (e is SimulationEvent.LevelCompleted) completedEvent = e
                }
            }
        }

        assertTrue("Flower should bloom when seed arrives", bloomed)
        assertEquals(CaptureState.COLLECTED, sim.seeds[0].captureState)
        assertNotNull("Level completion event should emit", completedEvent)
        assertEquals(3, completedEvent!!.petalsEarned)
    }

    @Test
    fun wrongFlowerDoesNotHarmSeedAndUndoRestoresState() {
        val sim = PondSimulation()
        val level = LevelDefinition(
            id = 99,
            title = "Safe Wrong Flower",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 2,
            seeds = listOf(SeedConfig(1, 0.50f, 0.80f, SeedColor.WARM_GOLD, 1)),
            flowers = listOf(
                FlowerConfig(2, 0.50f, 0.65f, SeedColor.SOFT_PINK),
                FlowerConfig(1, 0.50f, 0.35f, SeedColor.WARM_GOLD)
            ),
            stones = listOf(StoneConfig(0.80f, 0.80f, 0.08f))
        )
        sim.loadLevel(level, GameMode.PUZZLE)
        sim.spawnRipple(0.50f, 0.90f)
        repeat(60) { sim.step(1f / 60f) }

        // Wrong flower must NOT capture or destroy the gold seed
        assertEquals(CaptureState.FREE, sim.seeds[0].captureState)
        assertFalse(sim.flowers[0].isBloomed)

        // Undo restores initial seed position and ripple count
        assertTrue(sim.undoLastRipple())
        assertEquals(0, sim.rippleCount)
        assertEquals(0.80f, sim.seeds[0].y, 0.001f)
    }

    @Test
    fun endlessGeneratorProducesValidStagesAndSaveCodecHandlesCorruption() {
        for (stage in 1..15) {
            val def = EndlessGenerator.generateStage(stage)
            assertTrue(def.seeds.isNotEmpty())
            assertEquals(def.seeds.size, def.flowers.size)
        }

        val encoded = GameRepository.encodeCompletedLevels(mapOf(1 to 3, 2 to 2, 15 to 1))
        val decoded = GameRepository.decodeCompletedLevels(encoded)
        assertEquals(mapOf(1 to 3, 2 to 2, 15 to 1), decoded)

        val corrupted = GameRepository.decodeCompletedLevels("bad:data,1:3,999:5,abc")
        assertEquals(mapOf(1 to 3), corrupted)
    }

    @Test
    fun entitlementsGateChaptersAndSeasonalPacksCorrectly() {
        val freeUser = com.example.model.Entitlements()
        assertFalse(freeUser.hasFullGarden)
        assertTrue(freeUser.isLevelUnlockedByPurchase(1))
        assertTrue(freeUser.isLevelUnlockedByPurchase(10))
        assertFalse(freeUser.isLevelUnlockedByPurchase(11))
        assertFalse(freeUser.isLevelUnlockedByPurchase(30))
        assertTrue(freeUser.isThemeOwned(PondTheme.MORNING))
        assertTrue(freeUser.isThemeOwned(PondTheme.MOONLIT))
        assertFalse(freeUser.isThemeOwned(PondTheme.SAKURA_SPRING))
        assertFalse(freeUser.isThemeOwned(PondTheme.AUTUMN_MAPLE))
        assertFalse(freeUser.isThemeOwned(PondTheme.WINTER_LANTERNS))
        assertTrue(freeUser.isKoiStyleOwned(com.example.model.KoiStyle.CLASSIC_POND))
        assertFalse(freeUser.isKoiStyleOwned(com.example.model.KoiStyle.IMPERIAL_CALICO))
        assertTrue(freeUser.isSoundscapeOwned(com.example.model.SoundscapeStyle.TRANQUIL_POND))
        assertFalse(freeUser.isSoundscapeOwned(com.example.model.SoundscapeStyle.SPRING_RAIN))

        val fullUnlock = com.example.model.Entitlements(
            ownedProductIds = setOf(com.example.model.StoreProduct.FULL_GARDEN_UNLOCK.productId)
        )
        assertTrue(fullUnlock.hasFullGarden)
        assertTrue(fullUnlock.isLevelUnlockedByPurchase(11))
        assertTrue(fullUnlock.isLevelUnlockedByPurchase(30))
        assertFalse(fullUnlock.hasSakuraPack)
        assertFalse(fullUnlock.isThemeOwned(PondTheme.SAKURA_SPRING))

        val sakuraOnly = com.example.model.Entitlements(
            ownedProductIds = setOf(com.example.model.StoreProduct.SAKURA_SPRING_PACK.productId)
        )
        assertFalse(sakuraOnly.hasFullGarden)
        assertTrue(sakuraOnly.hasSakuraPack)
        assertTrue(sakuraOnly.isThemeOwned(PondTheme.SAKURA_SPRING))
        assertTrue(sakuraOnly.isKoiStyleOwned(com.example.model.KoiStyle.IMPERIAL_CALICO))
        assertTrue(sakuraOnly.isSoundscapeOwned(com.example.model.SoundscapeStyle.SPRING_RAIN))
        assertFalse(sakuraOnly.isThemeOwned(PondTheme.AUTUMN_MAPLE))

        val bundleOwner = com.example.model.Entitlements(
            ownedProductIds = setOf(com.example.model.StoreProduct.COMPLETE_SANCTUARY.productId)
        )
        assertTrue(bundleOwner.hasCompleteBundle)
        assertTrue(bundleOwner.hasFullGarden)
        assertTrue(bundleOwner.isLevelUnlockedByPurchase(30))
        assertTrue(bundleOwner.isThemeOwned(PondTheme.SAKURA_SPRING))
        assertTrue(bundleOwner.isThemeOwned(PondTheme.AUTUMN_MAPLE))
        assertTrue(bundleOwner.isThemeOwned(PondTheme.WINTER_LANTERNS))
        assertTrue(bundleOwner.isKoiStyleOwned(com.example.model.KoiStyle.CELESTIAL_SILVER))
        assertTrue(bundleOwner.isSoundscapeOwned(com.example.model.SoundscapeStyle.FROST_HARP))
    }
}
