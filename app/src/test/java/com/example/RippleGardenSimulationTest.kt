package com.example

import com.example.data.DailyPondGenerator
import com.example.data.EndlessGenerator
import com.example.data.GameRepository
import com.example.data.LevelCatalog
import com.example.engine.CaptureState
import com.example.engine.PondSimulation
import com.example.model.CurrentZoneConfig
import com.example.model.Entitlements
import com.example.model.FlowerConfig
import com.example.model.GameMode
import com.example.model.KoiStyle
import com.example.model.LevelDefinition
import com.example.model.PondTheme
import com.example.model.ResonanceBellConfig
import com.example.model.SeedColor
import com.example.model.SeedConfig
import com.example.model.SimulationEvent
import com.example.model.SoundscapeStyle
import com.example.model.StoneConfig
import com.example.model.StoreProduct
import com.example.security.SecurityIntegrityHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class RippleGardenSimulationTest {

    @Test
    fun allSixtyLevelsAreValidAndWellSpaced() {
        assertEquals(60, LevelCatalog.levels.size)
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

        val encoded = GameRepository.encodeCompletedLevels(mapOf(1 to 3, 2 to 2, 60 to 1))
        val decoded = GameRepository.decodeCompletedLevels(encoded)
        assertEquals(mapOf(1 to 3, 2 to 2, 60 to 1), decoded)

        val corrupted = GameRepository.decodeCompletedLevels("bad:data,1:3,999:5,61:2,abc")
        assertEquals(mapOf(1 to 3), corrupted)

        val oversized = "1:3," + "a".repeat(4000)
        assertEquals(mapOf(1 to 3), GameRepository.decodeCompletedLevels(oversized))
    }

    @Test
    fun entitlementsGateChaptersAndSeasonalPacksCorrectly() {
        val freeUser = Entitlements()
        assertFalse(freeUser.hasFullGarden)
        assertFalse(freeUser.hasEndlessGarden)
        assertTrue(freeUser.isLevelUnlockedByPurchase(1))
        assertTrue(freeUser.isLevelUnlockedByPurchase(10))
        assertFalse(freeUser.isLevelUnlockedByPurchase(11))
        assertFalse(freeUser.isLevelUnlockedByPurchase(60))
        assertTrue(freeUser.isThemeOwned(PondTheme.MORNING))
        assertTrue(freeUser.isThemeOwned(PondTheme.MOONLIT))
        assertFalse(freeUser.isThemeOwned(PondTheme.SAKURA_SPRING))
        assertFalse(freeUser.isThemeOwned(PondTheme.AUTUMN_MAPLE))
        assertFalse(freeUser.isThemeOwned(PondTheme.WINTER_LANTERNS))
        assertTrue(freeUser.isKoiStyleOwned(KoiStyle.CLASSIC_POND))
        assertFalse(freeUser.isKoiStyleOwned(KoiStyle.IMPERIAL_CALICO))
        assertTrue(freeUser.isSoundscapeOwned(SoundscapeStyle.TRANQUIL_POND))
        assertFalse(freeUser.isSoundscapeOwned(SoundscapeStyle.SPRING_RAIN))

        val endlessOnly = Entitlements(
            ownedProductIds = setOf(StoreProduct.ENDLESS_GARDEN.productId)
        )
        assertTrue(endlessOnly.hasEndlessGarden)
        assertTrue(endlessOnly.owns(StoreProduct.ENDLESS_GARDEN))
        assertFalse(endlessOnly.hasFullGarden)
        assertFalse(endlessOnly.isLevelUnlockedByPurchase(11))

        val fullUnlock = Entitlements(
            ownedProductIds = setOf(StoreProduct.FULL_GARDEN_UNLOCK.productId)
        )
        assertTrue(fullUnlock.hasFullGarden)
        assertTrue(fullUnlock.hasEndlessGarden)
        assertTrue(fullUnlock.isLevelUnlockedByPurchase(11))
        assertTrue(fullUnlock.isLevelUnlockedByPurchase(60))
        assertFalse(fullUnlock.hasSakuraPack)
        assertFalse(fullUnlock.isThemeOwned(PondTheme.SAKURA_SPRING))

        val sakuraOnly = Entitlements(
            ownedProductIds = setOf(StoreProduct.SAKURA_SPRING_PACK.productId)
        )
        assertFalse(sakuraOnly.hasFullGarden)
        assertFalse(sakuraOnly.hasEndlessGarden)
        assertTrue(sakuraOnly.hasSakuraPack)
        assertTrue(sakuraOnly.isThemeOwned(PondTheme.SAKURA_SPRING))
        assertTrue(sakuraOnly.isKoiStyleOwned(KoiStyle.IMPERIAL_CALICO))
        assertTrue(sakuraOnly.isSoundscapeOwned(SoundscapeStyle.SPRING_RAIN))
        assertFalse(sakuraOnly.isThemeOwned(PondTheme.AUTUMN_MAPLE))

        val bundleOwner = Entitlements(
            ownedProductIds = setOf(StoreProduct.COMPLETE_SANCTUARY.productId)
        )
        assertTrue(bundleOwner.hasCompleteBundle)
        assertTrue(bundleOwner.hasFullGarden)
        assertTrue(bundleOwner.hasEndlessGarden)
        assertTrue(bundleOwner.isLevelUnlockedByPurchase(60))
        assertTrue(bundleOwner.isThemeOwned(PondTheme.SAKURA_SPRING))
        assertTrue(bundleOwner.isThemeOwned(PondTheme.AUTUMN_MAPLE))
        assertTrue(bundleOwner.isThemeOwned(PondTheme.WINTER_LANTERNS))
        assertTrue(bundleOwner.isKoiStyleOwned(KoiStyle.CELESTIAL_SILVER))
        assertTrue(bundleOwner.isSoundscapeOwned(SoundscapeStyle.FROST_HARP))
    }

    @Test
    fun chargedRippleDeliversStrongerImpulseThanQuickTap() {
        val level = LevelDefinition(
            id = 501,
            title = "Charge Test",
            theme = PondTheme.MORNING,
            recommendedRipples = 2,
            seeds = listOf(SeedConfig(1, 0.50f, 0.90f, SeedColor.WARM_GOLD, 1)),
            flowers = listOf(FlowerConfig(1, 0.50f, 0.25f, SeedColor.WARM_GOLD))
        )

        val simQuick = PondSimulation()
        simQuick.loadLevel(level, GameMode.PUZZLE)
        simQuick.spawnRipple(0.50f, 1.05f, power = 0f)
        repeat(90) { simQuick.step(1f / 60f) }

        val simCharged = PondSimulation()
        simCharged.loadLevel(level, GameMode.PUZZLE)
        simCharged.spawnRipple(0.50f, 1.05f, power = 1f)
        repeat(90) { simCharged.step(1f / 60f) }

        assertTrue(
            "Charged ripple should propel seed further upward than quick tap",
            simCharged.seeds[0].y < simQuick.seeds[0].y - 0.04f
        )
    }

    @Test
    fun resonanceBellEmitsEchoWaveAndChimeEvent() {
        val level = LevelDefinition(
            id = 502,
            title = "Bell Echo Test",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 2,
            seeds = listOf(SeedConfig(1, 0.50f, 0.65f, SeedColor.WARM_GOLD, 1)),
            flowers = listOf(FlowerConfig(1, 0.50f, 0.25f, SeedColor.WARM_GOLD)),
            bells = listOf(ResonanceBellConfig(0.50f, 0.90f, pitchIndex = 2))
        )
        val sim = PondSimulation()
        sim.loadLevel(level, GameMode.PUZZLE)
        sim.spawnRipple(0.50f, 1.15f)

        var chimeCount = 0
        repeat(150) {
            for (e in sim.step(1f / 60f)) {
                if (e is SimulationEvent.BellChimed) chimeCount++
            }
        }

        assertEquals("Bell should chime once without infinite echo loop", 1, chimeCount)
        assertTrue("Echo wave should push seed upward", sim.seeds[0].y < 0.62f)
    }

    @Test
    fun swirlingEddyCurvesSeedTangentially() {
        val level = LevelDefinition(
            id = 503,
            title = "Eddy Test",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 2,
            seeds = listOf(SeedConfig(1, 0.50f, 0.68f, SeedColor.WARM_GOLD, 1)),
            flowers = listOf(FlowerConfig(1, 0.85f, 0.30f, SeedColor.WARM_GOLD)),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.80f, radius = 0.24f, dirX = 0f, dirY = 0f, strength = 0.30f, swirl = 1f)
            )
        )
        val sim = PondSimulation()
        sim.loadLevel(level, GameMode.PUZZLE)
        repeat(60) { sim.step(1f / 60f) }

        // Seed starts directly above eddy center; clockwise swirl (+1f) pushes it rightward (+x)
        assertTrue("Clockwise eddy should sweep seed above center toward +X", sim.seeds[0].x > 0.53f)
    }

    @Test
    fun harmonicBloomChainTriggersWhenTwoFlowersBloomInRhythm() {
        val level = LevelDefinition(
            id = 504,
            title = "Harmonic Test",
            theme = PondTheme.MORNING,
            recommendedRipples = 2,
            seeds = listOf(
                SeedConfig(1, 0.35f, 0.72f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.65f, 0.72f, SeedColor.SOFT_PINK, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.35f, 0.60f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.65f, 0.60f, SeedColor.SOFT_PINK)
            )
        )
        val sim = PondSimulation()
        sim.loadLevel(level, GameMode.PUZZLE)
        sim.spawnRipple(0.50f, 0.86f, power = 0.5f)

        var maxChainSeen = 0
        repeat(180) {
            for (e in sim.step(1f / 60f)) {
                if (e is SimulationEvent.FlowerBloomed && e.harmonicChain > maxChainSeen) {
                    maxChainSeen = e.harmonicChain
                }
            }
        }
        assertTrue("Twin flowers blooming together should trigger Harmonic Bloom x2", maxChainSeen >= 2)
    }

    @Test
    fun dailyPondGeneratorIsDeterministicAndCalculatesYesterdayKey() {
        val dayA1 = DailyPondGenerator.generateForDateKey("2026-12-10")
        val dayA2 = DailyPondGenerator.generateForDateKey("2026-12-10")
        val dayB = DailyPondGenerator.generateForDateKey("2026-12-11")

        assertEquals(dayA1.title, dayA2.title)
        assertEquals(dayA1.seeds.size, dayA2.seeds.size)
        assertEquals(dayA1.bells.size, dayA2.bells.size)
        assertTrue("Daily pond must include at least one resonance bell", dayA1.bells.isNotEmpty())
        assertTrue("Daily pond must have matching seeds and flowers", dayB.seeds.size == dayB.flowers.size)

        assertEquals("2026-12-09", DailyPondGenerator.yesterdayKey("2026-12-10"))
        assertEquals("2026-02-28", DailyPondGenerator.yesterdayKey("2026-03-01"))
        assertEquals("2024-02-29", DailyPondGenerator.yesterdayKey("2024-03-01"))
    }

    @Test
    fun securityIntegrityHelperDetectsEntitlementTamperingAndSanitizesInputs() {
        val helper = SecurityIntegrityHelper(
            appPackageName = "com.aistudio.ripplegarden.qwrtxz",
            testKeyOverride = "unit-test-hmac-key-material".toByteArray()
        )
        val owned = setOf(
            StoreProduct.FULL_GARDEN_UNLOCK.productId,
            "injected_fake_product_id"
        )
        val envelope = helper.signEntitlements(owned)
        val verified = helper.verifyEntitlements(envelope)

        assertNotNull("Valid signed envelope must verify", verified)
        assertEquals(setOf(StoreProduct.FULL_GARDEN_UNLOCK.productId), verified)

        // Tampering with payload must fail verification
        val tamperedPayload = envelope.replace(
            StoreProduct.FULL_GARDEN_UNLOCK.productId,
            StoreProduct.COMPLETE_SANCTUARY.productId
        )
        assertNull("Tampered product payload must be rejected", helper.verifyEntitlements(tamperedPayload))

        // Tampering with signature must fail verification
        val lastChar = if (envelope.endsWith("0")) "1" else "0"
        val tamperedSig = envelope.dropLast(1) + lastChar
        assertNull("Tampered HMAC tag must be rejected", helper.verifyEntitlements(tamperedSig))

        // Cross-package replay must fail verification
        val otherPkgHelper = SecurityIntegrityHelper(
            appPackageName = "com.evil.clone",
            testKeyOverride = "unit-test-hmac-key-material".toByteArray()
        )
        assertNull("Envelope bound to different package must be rejected", otherPkgHelper.verifyEntitlements(envelope))

        // Date key validation
        assertTrue(SecurityIntegrityHelper.isValidDateKey("2026-12-10"))
        assertFalse(SecurityIntegrityHelper.isValidDateKey("2026-12-10; DROP TABLE"))
        assertFalse(SecurityIntegrityHelper.isValidDateKey("not-a-date"))
    }

    @Test
    fun creatureInteractionsEmitMusicalEventsAndPreservePuzzleIntegrity() {
        val sim = PondSimulation()
        sim.loadFreePond()

        // 1. Direct gentle tap on a Koi triggers playful greeting + RippleCreated on step()
        val koi = sim.koiList.first()
        sim.spawnRipple(koi.x, koi.y, countTowardScore = false, power = 0.1f)
        val firstFrameEvents = sim.step(1f / 60f)

        assertTrue(
            "RippleCreated must be delivered on the step following spawnRipple",
            firstFrameEvents.any { it is SimulationEvent.RippleCreated }
        )
        val koiEvent = firstFrameEvents.filterIsInstance<SimulationEvent.KoiInteracted>().firstOrNull()
        assertNotNull("Direct tap on Koi should emit KoiInteracted", koiEvent)
        assertTrue("Gentle tap on Koi should be playful", koiEvent!!.isPlayful)
        assertTrue("Koi shimmer glow should activate", koi.shimmerGlow > 0.5f)

        // 2. Finger skim nearby invites curious koi investigation
        val skimX = (koi.x + 0.25f).coerceIn(0.20f, 0.80f)
        val skimY = (koi.y + 0.10f).coerceIn(0.25f, 1.30f)
        sim.spawnSkimRipple(skimX, skimY)
        assertTrue("Skimming near Koi should spark curiosity", sim.koiList.any { it.curiousTimer > 0f })

        // 3. Direct tap on visible Dragonfly triggers joyful flutter hop instead of disappearing
        sim.dragonfly.awayTimer = 0f
        sim.dragonfly.presenceAlpha = 1f
        sim.dragonfly.interactCooldown = 0f
        sim.dragonfly.x = 0.45f
        sim.dragonfly.y = 0.65f
        sim.dragonfly.restTimer = 2.0f

        sim.spawnRipple(0.46f, 0.66f, countTowardScore = false, power = 0f)
        val dfEvents = sim.step(1f / 60f)
        assertTrue(
            "Direct tap on visible Dragonfly should emit DragonflyFluttered",
            dfEvents.any { it is SimulationEvent.DragonflyFluttered }
        )
        assertTrue("Dragonfly shimmer glow should illuminate", sim.dragonfly.shimmerGlow > 0.5f)
        assertEquals("Dragonfly should immediately take wing on greeting", 0f, sim.dragonfly.restTimer, 0.001f)
    }

    @Test
    fun adaptiveMusicTelemetryRespondsToRipplesSeedMotionAndBlooms() {
        val level = LevelDefinition(
            id = 505,
            title = "Adaptive Music Test",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 2,
            seeds = listOf(SeedConfig(1, 0.50f, 0.80f, SeedColor.WARM_GOLD, 1)),
            flowers = listOf(FlowerConfig(1, 0.50f, 0.58f, SeedColor.WARM_GOLD))
        )
        val sim = PondSimulation()
        sim.loadLevel(level, GameMode.PUZZLE)

        assertEquals(0f, sim.bloomProgressRatio, 0.001f)
        assertEquals(0f, sim.currentMusicActivity, 0.001f)

        // Spawn ripple and step: activity must rise as wave & seed glide
        sim.spawnRipple(0.50f, 0.90f, power = 0.4f)
        var peakActivity = 0f
        var sawBloomFlash = false
        repeat(180) {
            sim.step(1f / 60f)
            if (sim.currentMusicActivity > peakActivity) peakActivity = sim.currentMusicActivity
            if (sim.bloomFlashIntensity > 0.2f) sawBloomFlash = true
        }

        assertTrue("Music activity should rise during active ripples and seed glide", peakActivity > 0.15f)
        assertEquals("Bloom progress ratio should reach 1.0 when all flowers bloom", 1.0f, sim.bloomProgressRatio, 0.001f)
        assertTrue("Bloom radiance wash should trigger on flower bloom", sawBloomFlash)
    }

    @Test
    fun billingUiStateReturnsOnlyLiveLocalizedPrices() {
        val offlineState = com.example.model.BillingUiState()
        StoreProduct.entries.forEach { product ->
            assertNull(
                "Offline BillingUiState must not return hardcoded fallback price for ${product.productId}",
                offlineState.localizedPriceFor(product)
            )
        }

        val liveState = com.example.model.BillingUiState(
            isPlayStoreConnected = true,
            hasLoadedCatalog = true,
            localizedPrices = mapOf(
                StoreProduct.COMPLETE_SANCTUARY.productId to "€4.99",
                StoreProduct.FULL_GARDEN_UNLOCK.productId to "€2.99"
            )
        )
        assertEquals("€4.99", liveState.localizedPriceFor(StoreProduct.COMPLETE_SANCTUARY))
        assertEquals("€2.99", liveState.localizedPriceFor(StoreProduct.FULL_GARDEN_UNLOCK))
        assertNull(liveState.localizedPriceFor(StoreProduct.SAKURA_SPRING_PACK))
    }

    @Test
    fun sealedVaultPreservesExactSixtyLevelsAndRejectsTampering() {
        // Exact SHA-256 fingerprint of the original 60 handcrafted ponds
        assertEquals(
            "048626dfe5624c4661cea1743dbd7fc7f66470713f4e3a1573e56919e4489bbe",
            com.example.security.PondVaultCodec.fingerprintLevels(LevelCatalog.levels)
        )
        assertEquals("First Ripple", LevelCatalog.getLevel(1).title)
        assertEquals("First Echo", LevelCatalog.getLevel(31).title)
        assertEquals("Whispering Lanterns", LevelCatalog.getLevel(60).title)

        // Physics tuning vault unpacks cleanly
        val profile = com.example.security.PondTuningVault.profile
        assertEquals(0.66f, profile.rippleBaseStrength, 0.0001f)
        assertEquals(1.16f, profile.rippleFalloffExponent, 0.0001f)
        assertEquals(2.6f, profile.harmonicChainWindow, 0.0001f)

        // Tampering with a single byte of a sealed vault must throw SecurityException
        val sealed = com.example.security.PondVaultCodec.encodePhysicsProfile(profile)
        val flippedChar = if (sealed[10] == 'A') 'B' else 'A'
        val tampered = sealed.substring(0, 10) + flippedChar + sealed.substring(11)
        var rejected = false
        try {
            com.example.security.PondVaultCodec.decodePhysicsProfile(tampered)
        } catch (_: SecurityException) {
            rejected = true
        }
        assertTrue("Tampered vault payload must be rejected", rejected)

        // Package identity guard accepts authentic applicationId and rejects clones
        assertTrue(SecurityIntegrityHelper.verifyPackageIdentity("com.aistudio.ripplegarden.qwrtxz"))
        assertFalse(SecurityIntegrityHelper.verifyPackageIdentity("com.clone.ripplegarden.fake00"))
        assertFalse(SecurityIntegrityHelper.verifyPackageIdentity("com.example"))
    }

    @Test
    fun appIntegrityGuardBlocksClonesDebuggableTamperingAndResignedApks() {
        val officialPkg = "com.aistudio.ripplegarden.qwrtxz"
        val officialCert = "A1B2C3D4E5F60718293A4B5C6D7E8F90A1B2C3D4E5F60718293A4B5C6D7E8F90"
        val formattedPin = "a1:b2:c3:d4:e5:f6:07:18:29:3a:4b:5c:6d:7e:8f:90:a1:b2:c3:d4:e5:f6:07:18:29:3a:4b:5c:6d:7e:8f:90"
        val attackerCert = "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF"

        // 1. Authentic Play Store release with pinned certificate passes
        val authentic = com.example.security.AppIntegrityGuard.evaluateSignals(
            runtimePackageName = officialPkg,
            isReleaseBuild = true,
            isManifestDebuggable = false,
            certSha256s = setOf(officialCert),
            pinnedReleaseCertSha256 = formattedPin,
            installerPackageName = "com.android.vending"
        )
        assertTrue(authentic.isTrusted)
        assertTrue(authentic.isPlayStoreInstall)

        // 2. Repackaged clone with modified packageName fails
        val cloned = com.example.security.AppIntegrityGuard.evaluateSignals(
            runtimePackageName = "com.cloner.fakegarden.abcdef",
            isReleaseBuild = true,
            isManifestDebuggable = false,
            certSha256s = setOf(officialCert),
            pinnedReleaseCertSha256 = formattedPin,
            installerPackageName = "com.android.vending"
        )
        assertFalse(cloned.isTrusted)
        assertFalse(cloned.isPackageAuthentic)

        // 3. Release APK tampered with android:debuggable="true" fails
        val debugTampered = com.example.security.AppIntegrityGuard.evaluateSignals(
            runtimePackageName = officialPkg,
            isReleaseBuild = true,
            isManifestDebuggable = true,
            certSha256s = setOf(officialCert),
            pinnedReleaseCertSha256 = formattedPin,
            installerPackageName = "com.android.vending"
        )
        assertFalse(debugTampered.isTrusted)
        assertFalse(debugTampered.isDebuggableTamperFree)

        // 4. Re-signed APK with attacker signing key fails when pinned
        val resigned = com.example.security.AppIntegrityGuard.evaluateSignals(
            runtimePackageName = officialPkg,
            isReleaseBuild = true,
            isManifestDebuggable = false,
            certSha256s = setOf(attackerCert),
            pinnedReleaseCertSha256 = formattedPin,
            installerPackageName = "com.android.vending"
        )
        assertFalse(resigned.isTrusted)
        assertFalse(resigned.isSigningCertificateValid)

        // 5. Entitlement envelope signed under official certificate cannot be replayed under attacker certificate
        val officialSigner = SecurityIntegrityHelper(
            appPackageName = officialPkg,
            testKeyOverride = "shared-key".toByteArray(),
            signingCertSha256 = officialCert
        )
        val attackerSigner = SecurityIntegrityHelper(
            appPackageName = officialPkg,
            testKeyOverride = "shared-key".toByteArray(),
            signingCertSha256 = attackerCert
        )
        val envelope = officialSigner.signEntitlements(setOf(StoreProduct.FULL_GARDEN_UNLOCK.productId))
        assertEquals(
            setOf(StoreProduct.FULL_GARDEN_UNLOCK.productId),
            officialSigner.verifyEntitlements(envelope)
        )
        assertNull(
            "Entitlement signed with official cert must fail on re-signed APK",
            attackerSigner.verifyEntitlements(envelope)
        )
    }
}
