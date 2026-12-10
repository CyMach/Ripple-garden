package com.example.engine

import com.example.model.CurrentZoneConfig
import com.example.model.FlowerConfig
import com.example.model.GameMode
import com.example.model.GlowPlantConfig
import com.example.model.LevelDefinition
import com.example.model.LilyPadConfig
import com.example.model.ResonanceBellConfig
import com.example.model.SeedColor
import com.example.model.SeedConfig
import com.example.model.SimulationEvent
import com.example.model.StoneConfig
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Lightweight, deterministic, delta-time-aware 2D pond simulation with pooled ripples,
 * articulated underwater koi, sunken riverbed pebbles, and blossom shockwaves.
 */
class PondSimulation {

    val seeds = mutableListOf<SeedEntity>()
    val flowers = mutableListOf<FlowerEntity>()
    val stones = mutableListOf<StoneEntity>()
    val currents = mutableListOf<CurrentZoneEntity>()
    val lilyPads = mutableListOf<LilyPadEntity>()
    val glowPlants = mutableListOf<GlowPlantEntity>()
    val bells = mutableListOf<ResonanceBellEntity>()
    val leaves = mutableListOf<FloatingLeafEntity>()
    val motes = mutableListOf<AmbientMoteEntity>()
    val koiList = mutableListOf<KoiEntity>()
    val bedPebbles = mutableListOf<BedPebbleEntity>()
    val dragonfly = DragonflyEntity()

    // Object pools
    val ripplePool = Array(32) { RippleEntity() }
    val burstPool = Array(84) { BurstParticleEntity() }
    val harmonicArcPool = Array(6) { HarmonicArcEntity() }

    private val undoStack = ArrayDeque<PondSnapshot>()
    private val pendingEvents = mutableListOf<SimulationEvent>()

    var mode: GameMode = GameMode.PUZZLE
        private set
    var currentLevelDef: LevelDefinition? = null
        private set
    var elapsedTime: Float = 0f
        private set
    var rippleCount: Int = 0
        private set
    var isLevelComplete: Boolean = false
        private set
    var levelCompleteDelay: Float = 0f
        private set
    var completionEmitted: Boolean = false
        private set
    var activeHint: HintTarget? = null
        private set

    var canUndo: Boolean = false
        private set

    // Harmonic Bloom combo tracking (when multiple flowers bloom in rhythm)
    var harmonicChainCount: Int = 0
        private set
    var maxHarmonicChain: Int = 1
        private set
    private var harmonicChainTimer: Float = 0f
    private var lastBloomedX: Float = 0f
    private var lastBloomedY: Float = 0f

    // Free Pond gentle ambient rain weather toggle
    var softRainEnabled: Boolean = false
    private var rainDropTimer: Float = 0.8f
    private var rainRng = Random(2026)

    private var freePondNextId = 100
    private var freePondColorCycle = 0

    init {
        initAmbientLife()
    }

    private fun initAmbientLife() {
        leaves.clear()
        motes.clear()
        koiList.clear()
        bedPebbles.clear()

        val rng = Random(42)

        // Subtle deeply submerged riverbed stones for aquatic depth
        for (i in 0 until 14) {
            bedPebbles.add(
                BedPebbleEntity(
                    x = rng.nextFloat() * POND_WIDTH,
                    y = rng.nextFloat() * POND_HEIGHT,
                    radiusX = 0.04f + rng.nextFloat() * 0.065f,
                    radiusY = 0.03f + rng.nextFloat() * 0.048f,
                    angle = rng.nextFloat() * (2f * PI.toFloat()),
                    shadeIndex = i % 3
                )
            )
        }

        // Three graceful underwater koi fish gliding lazily beneath the pond surface
        val koiStarts = listOf(
            Triple(0.24f, 0.52f, 0.35f),
            Triple(0.76f, 1.02f, 3.45f),
            Triple(0.48f, 1.32f, -1.25f)
        )
        koiStarts.forEachIndexed { idx, (kx, ky, heading) ->
            val baseSpd = 0.042f + idx * 0.008f
            val koi = KoiEntity(
                x = kx,
                y = ky,
                heading = heading,
                speed = baseSpd,
                baseSpeed = baseSpd,
                size = 0.088f + (idx % 2) * 0.018f,
                variant = idx,
                swimPhase = idx * 2.1f,
                turnTimer = 2.5f + idx * 1.4f
            )
            koi.initSpine()
            koiList.add(koi)
        }

        for (i in 0 until 8) {
            leaves.add(
                FloatingLeafEntity(
                    x = rng.nextFloat() * POND_WIDTH,
                    y = rng.nextFloat() * POND_HEIGHT,
                    vx = (rng.nextFloat() - 0.5f) * 0.012f,
                    vy = (rng.nextFloat() - 0.5f) * 0.012f,
                    angle = rng.nextFloat() * (2f * PI.toFloat()),
                    angularVelocity = (rng.nextFloat() - 0.5f) * 0.22f,
                    size = 0.024f + rng.nextFloat() * 0.016f,
                    tintIndex = i % 3
                )
            )
        }
        for (i in 0 until 20) {
            motes.add(
                AmbientMoteEntity(
                    x = rng.nextFloat() * POND_WIDTH,
                    y = rng.nextFloat() * POND_HEIGHT,
                    vx = (rng.nextFloat() - 0.5f) * 0.018f,
                    vy = (rng.nextFloat() - 0.5f) * 0.018f,
                    phase = rng.nextFloat() * (2f * PI.toFloat()),
                    size = 0.0045f + rng.nextFloat() * 0.0055f,
                    speedFactor = 0.6f + rng.nextFloat() * 0.8f
                )
            )
        }
    }

    fun loadLevel(definition: LevelDefinition, gameMode: GameMode) {
        mode = gameMode
        currentLevelDef = definition
        clearDynamicEntities()

        definition.seeds.forEachIndexed { idx, sc ->
            seeds.add(
                SeedEntity(
                    index = idx,
                    id = sc.id,
                    x = sc.x,
                    y = sc.y,
                    mass = sc.mass,
                    damping = sc.damping,
                    maxSpeed = sc.maxSpeed,
                    color = sc.color,
                    targetFlowerId = sc.targetFlowerId
                )
            )
        }

        definition.flowers.forEach { fc ->
            flowers.add(
                FlowerEntity(
                    id = fc.id,
                    x = fc.x,
                    y = fc.y,
                    color = fc.color,
                    captureRadius = fc.captureRadius,
                    isMoonFlower = fc.isMoonFlower
                )
            )
        }

        definition.stones.forEach { st ->
            stones.add(StoneEntity(st.x, st.y, st.radius, st.seedAngle))
        }

        definition.currents.forEach { cz ->
            val len = hypot(cz.dirX, cz.dirY).coerceAtLeast(0.001f)
            currents.add(
                CurrentZoneEntity(
                    x = cz.x,
                    y = cz.y,
                    radius = cz.radius,
                    dirX = cz.dirX / len,
                    dirY = cz.dirY / len,
                    strength = cz.strength,
                    swirl = cz.swirl
                )
            )
        }

        definition.lilyPads.forEach { lp ->
            lilyPads.add(
                LilyPadEntity(
                    baseX = lp.x,
                    baseY = lp.y,
                    radius = lp.radius,
                    notchAngle = lp.notchAngle,
                    moveRangeX = lp.moveRangeX,
                    moveRangeY = lp.moveRangeY,
                    moveSpeed = lp.moveSpeed,
                    isObstacle = lp.isObstacle
                )
            )
        }

        definition.glowPlants.forEach { gp ->
            glowPlants.add(GlowPlantEntity(gp.x, gp.y, gp.radius))
        }

        definition.bells.forEach { bc ->
            bells.add(ResonanceBellEntity(bc.x, bc.y, bc.radius, bc.pitchIndex))
        }

        rippleCount = 0
        isLevelComplete = false
        levelCompleteDelay = 0f
        completionEmitted = false
        activeHint = null
        harmonicChainCount = 0
        maxHarmonicChain = 1
        harmonicChainTimer = 0f
        undoStack.clear()
        canUndo = false
    }

    fun loadFreePond() {
        val sandboxDef = LevelDefinition(
            id = 0,
            title = "Free Pond",
            theme = com.example.model.PondTheme.MORNING,
            recommendedRipples = 0,
            seeds = listOf(
                SeedConfig(1, 0.28f, 0.58f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.72f, 0.92f, SeedColor.SOFT_PINK, 2),
                SeedConfig(3, 0.45f, 1.15f, SeedColor.PALE_CYAN, 3)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.74f, 0.42f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.24f, 0.96f, SeedColor.SOFT_PINK),
                FlowerConfig(3, 0.68f, 1.24f, SeedColor.PALE_CYAN)
            ),
            stones = listOf(
                StoneConfig(0.50f, 0.74f, 0.068f, 0.6f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.46f, 0.16f, 0.9f, -0.2f, 0.14f)
            ),
            lilyPads = listOf(
                LilyPadConfig(0.18f, 0.34f, 0.064f, 1.1f),
                LilyPadConfig(0.84f, 0.66f, 0.058f, 3.8f),
                LilyPadConfig(0.22f, 1.28f, 0.066f, 5.2f)
            ),
            glowPlants = listOf(
                GlowPlantConfig(0.36f, 0.40f),
                GlowPlantConfig(0.64f, 0.80f),
                GlowPlantConfig(0.42f, 1.02f)
            ),
            bells = listOf(
                ResonanceBellConfig(0.66f, 0.62f, pitchIndex = 2)
            )
        )
        freePondNextId = 100
        loadLevel(sandboxDef, GameMode.FREE_POND)
    }

    fun loadHomeBackdropPond() {
        val backdrop = LevelDefinition(
            id = -1,
            title = "Home",
            theme = com.example.model.PondTheme.TWILIGHT,
            recommendedRipples = 0,
            seeds = listOf(
                SeedConfig(1, 0.25f, 0.38f, SeedColor.WARM_GOLD, -99),
                SeedConfig(2, 0.78f, 0.62f, SeedColor.SOFT_PINK, -99),
                SeedConfig(3, 0.34f, 1.22f, SeedColor.PALE_CYAN, -99)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.82f, 0.28f, SeedColor.SOFT_PINK),
                FlowerConfig(2, 0.18f, 1.32f, SeedColor.WARM_GOLD)
            ),
            lilyPads = listOf(
                LilyPadConfig(0.82f, 0.28f, 0.074f, 2.2f),
                LilyPadConfig(0.18f, 1.32f, 0.078f, 0.8f),
                LilyPadConfig(0.86f, 1.14f, 0.060f, 4.1f)
            ),
            glowPlants = listOf(
                GlowPlantConfig(0.22f, 0.56f),
                GlowPlantConfig(0.75f, 0.94f)
            )
        )
        loadLevel(backdrop, GameMode.FREE_POND)
        flowers.forEach {
            it.isBloomed = true
            it.bloomProgress = 1f
        }
    }

    fun resetCurrentLevel() {
        val def = currentLevelDef ?: return
        if (mode == GameMode.FREE_POND && def.id == 0) {
            loadFreePond()
        } else {
            loadLevel(def, mode)
        }
    }

    private fun clearDynamicEntities() {
        seeds.clear()
        flowers.clear()
        stones.clear()
        currents.clear()
        lilyPads.clear()
        glowPlants.clear()
        bells.clear()
        for (r in ripplePool) r.active = false
        for (p in burstPool) p.active = false
        for (a in harmonicArcPool) a.active = false
        pendingEvents.clear()
    }

    fun spawnRipple(x: Float, y: Float, countTowardScore: Boolean = true, power: Float = 0f) {
        if (isLevelComplete && mode != GameMode.FREE_POND) return

        if (countTowardScore && mode != GameMode.FREE_POND) {
            pushUndoSnapshot()
            rippleCount++
            activeHint = null
        }

        val p = power.coerceIn(0f, 1f)
        val slot = findAvailableRippleSlot()
        slot.spawn(
            x = x,
            y = y,
            strength = 0.66f + p * 0.38f,
            maxRadius = 0.72f + p * 0.24f,
            lifetime = 1.35f + p * 0.35f,
            affectsSeeds = true,
            echoDepth = 0
        )
        pendingEvents.add(SimulationEvent.RippleCreated(x, y, p))
    }

    /**
     * Gentle finger-drag water wake for Free Pond and Home backdrop.
     * Creates delicate smaller ripples that gently stir seeds, leaves, and koi without heavy impulse.
     */
    fun spawnSkimRipple(x: Float, y: Float) {
        val slot = findAvailableRippleSlot()
        slot.spawn(
            x = x,
            y = y,
            strength = 0.26f,
            maxRadius = 0.34f,
            lifetime = 0.95f,
            affectsSeeds = true
        )
    }

    private fun spawnBloomWave(x: Float, y: Float, color: SeedColor) {
        val slot = findAvailableRippleSlot()
        slot.spawn(
            x = x,
            y = y,
            strength = 0.35f,
            maxRadius = 0.52f,
            lifetime = 1.45f,
            affectsSeeds = false, // Pure visual & ambient wave so it never disrupts other puzzle seeds
            tintColor = color
        )
    }

    private fun findAvailableRippleSlot(): RippleEntity {
        var oldest = ripplePool[0]
        for (r in ripplePool) {
            if (!r.active) return r
            if (r.age > oldest.age) oldest = r
        }
        return oldest
    }

    // Free Pond interactive sandbox placement tools
    fun placeFreePondSeed(x: Float, y: Float) {
        if (seeds.size >= 14) {
            seeds.removeAt(0)
        }
        val color = SeedColor.entries[freePondColorCycle % SeedColor.entries.size]
        freePondColorCycle++
        val id = freePondNextId++
        val idx = seeds.size
        seeds.add(
            SeedEntity(
                index = idx,
                id = id,
                x = x.coerceIn(POND_MARGIN_X, POND_WIDTH - POND_MARGIN_X),
                y = y.coerceIn(POND_MARGIN_TOP, POND_HEIGHT - POND_MARGIN_BOTTOM),
                color = color,
                targetFlowerId = -1
            )
        )
        spawnRipple(x, y, countTowardScore = false)
    }

    fun placeFreePondFlower(x: Float, y: Float) {
        if (flowers.size >= 10) {
            flowers.removeAt(0)
        }
        val color = SeedColor.entries[freePondColorCycle % SeedColor.entries.size]
        freePondColorCycle++
        val id = freePondNextId++
        flowers.add(
            FlowerEntity(
                id = id,
                x = x.coerceIn(POND_MARGIN_X + 0.04f, POND_WIDTH - POND_MARGIN_X - 0.04f),
                y = y.coerceIn(POND_MARGIN_TOP + 0.04f, POND_HEIGHT - POND_MARGIN_BOTTOM - 0.04f),
                color = color
            )
        )
        spawnRipple(x, y, countTowardScore = false)
    }

    fun placeFreePondStone(x: Float, y: Float) {
        if (stones.size >= 10) {
            stones.removeAt(0)
        }
        stones.add(
            StoneEntity(
                x = x.coerceIn(0.10f, 0.90f),
                y = y.coerceIn(0.16f, POND_HEIGHT - 0.14f),
                radius = 0.056f + (freePondNextId % 3) * 0.008f,
                seedAngle = (freePondNextId * 0.9f) % 6.28f
            )
        )
        freePondNextId++
        spawnRipple(x, y, countTowardScore = false)
    }

    fun placeFreePondCurrent(x: Float, y: Float) {
        if (currents.size >= 5) {
            currents.removeAt(0)
        }
        val angle = (freePondNextId * 1.15f) % (2f * PI.toFloat())
        currents.add(
            CurrentZoneEntity(
                x = x.coerceIn(0.15f, 0.85f),
                y = y.coerceIn(0.20f, POND_HEIGHT - 0.20f),
                radius = 0.15f,
                dirX = cos(angle),
                dirY = sin(angle),
                strength = 0.20f
            )
        )
        freePondNextId++
        spawnRipple(x, y, countTowardScore = false)
    }

    fun placeFreePondEddy(x: Float, y: Float) {
        if (currents.size >= 5) {
            currents.removeAt(0)
        }
        val swirlDir = if (freePondNextId % 2 == 0) 1f else -1f
        currents.add(
            CurrentZoneEntity(
                x = x.coerceIn(0.16f, 0.84f),
                y = y.coerceIn(0.22f, POND_HEIGHT - 0.22f),
                radius = 0.16f,
                dirX = 1f,
                dirY = 0f,
                strength = 0.24f,
                swirl = swirlDir
            )
        )
        freePondNextId++
        spawnRipple(x, y, countTowardScore = false)
    }

    fun placeFreePondGlowPlant(x: Float, y: Float) {
        if (glowPlants.size >= 12) {
            glowPlants.removeAt(0)
        }
        glowPlants.add(
            GlowPlantEntity(
                x = x.coerceIn(0.08f, 0.92f),
                y = y.coerceIn(0.14f, POND_HEIGHT - 0.12f),
                glowIntensity = 0.9f
            )
        )
        spawnRipple(x, y, countTowardScore = false)
    }

    fun placeFreePondBell(x: Float, y: Float) {
        if (bells.size >= 6) {
            bells.removeAt(0)
        }
        val pitch = freePondNextId % 8
        freePondNextId++
        bells.add(
            ResonanceBellEntity(
                x = x.coerceIn(0.12f, 0.88f),
                y = y.coerceIn(0.18f, POND_HEIGHT - 0.16f),
                pitchIndex = pitch,
                ringIntensity = 0.85f,
                cooldown = 0.45f
            )
        )
        pendingEvents.add(SimulationEvent.BellChimed(x, y, pitch))
        spawnRipple(x, y, countTowardScore = false)
    }

    private fun pushUndoSnapshot() {
        if (undoStack.size >= 25) {
            undoStack.removeFirst()
        }
        undoStack.addLast(
            PondSnapshot(
                seedStates = seeds.map {
                    SeedSnapshot(it.x, it.y, it.vx, it.vy, it.captureState, it.captureProgress)
                },
                flowerBloomFlags = flowers.map { it.isBloomed },
                rippleCount = rippleCount
            )
        )
        canUndo = true
    }

    fun undoLastRipple(): Boolean {
        val snap = undoStack.removeLastOrNull() ?: return false
        seeds.forEachIndexed { idx, seed ->
            val ss = snap.seedStates.getOrNull(idx) ?: return@forEachIndexed
            seed.x = ss.x
            seed.y = ss.y
            seed.vx = ss.vx
            seed.vy = ss.vy
            seed.captureState = ss.captureState
            seed.captureProgress = ss.captureProgress
            seed.resetTrail()
        }
        flowers.forEachIndexed { idx, flower ->
            val wasBloomed = snap.flowerBloomFlags.getOrNull(idx) ?: false
            flower.isBloomed = wasBloomed
            flower.bloomProgress = if (wasBloomed) 1f else 0f
        }
        rippleCount = snap.rippleCount
        isLevelComplete = false
        levelCompleteDelay = 0f
        completionEmitted = false
        for (r in ripplePool) r.active = false
        canUndo = undoStack.isNotEmpty()
        return true
    }

    fun computeHint(): HintTarget? {
        val targetSeed = seeds.firstOrNull { it.captureState == CaptureState.FREE } ?: return null
        val targetFlower = flowers.firstOrNull {
            !it.isBloomed && (it.id == targetSeed.targetFlowerId || it.color == targetSeed.color)
        } ?: return null

        var dirX = targetFlower.x - targetSeed.x
        var dirY = targetFlower.y - targetSeed.y
        val dist = hypot(dirX, dirY).coerceAtLeast(0.001f)
        dirX /= dist
        dirY /= dist

        for (stone in stones) {
            val toStoneX = stone.x - targetSeed.x
            val toStoneY = stone.y - targetSeed.y
            val proj = toStoneX * dirX + toStoneY * dirY
            if (proj > 0f && proj < dist) {
                val closestX = targetSeed.x + dirX * proj
                val closestY = targetSeed.y + dirY * proj
                val perpDist = hypot(stone.x - closestX, stone.y - closestY)
                if (perpDist < stone.radius + targetSeed.radius + 0.03f) {
                    val sideX = -dirY
                    val sideY = dirX
                    val testPosX = stone.x + sideX * (stone.radius + 0.10f)
                    val sign = if (testPosX in 0.14f..0.86f) 1f else -1f
                    dirX = (dirX * 0.55f + sideX * sign * 0.85f)
                    dirY = (dirY * 0.55f + sideY * sign * 0.85f)
                    val newLen = hypot(dirX, dirY).coerceAtLeast(0.001f)
                    dirX /= newLen
                    dirY /= newLen
                    break
                }
            }
        }

        val tapDist = 0.115f
        val hintX = (targetSeed.x - dirX * tapDist).coerceIn(0.05f, POND_WIDTH - 0.05f)
        val hintY = (targetSeed.y - dirY * tapDist).coerceIn(0.10f, POND_HEIGHT - 0.08f)

        val hint = HintTarget(
            ripplePoint = Vec2(hintX, hintY),
            seedPoint = Vec2(targetSeed.x, targetSeed.y),
            flowerPoint = Vec2(targetFlower.x, targetFlower.y),
            active = true
        )
        activeHint = hint
        return hint
    }

    fun clearHint() {
        activeHint = null
    }

    fun step(rawDt: Float, reducedMotion: Boolean = false): List<SimulationEvent> {
        val dt = rawDt.coerceIn(0.0001f, 0.05f)
        elapsedTime += dt
        pendingEvents.clear()

        updateMovingLilyPads(dt, reducedMotion)
        updateCurrentZones(dt, reducedMotion)
        updateSoftRain(dt)
        updateRipplesAndForces(dt)
        updateSeeds(dt, reducedMotion)
        updateFlowers(dt)
        updateGlowPlants(dt)
        updateResonanceBells(dt)
        updateStones(dt)
        updateHarmonicArcs(dt)
        updateKoiFish(dt, reducedMotion)
        updateDragonfly(dt, reducedMotion)
        updateAmbientLife(dt, reducedMotion)
        updateBurstParticles(dt)
        checkLevelCompletion(dt)

        return if (pendingEvents.isEmpty()) emptyList() else pendingEvents.toList()
    }

    private fun updateSoftRain(dt: Float) {
        if (!softRainEnabled || mode != GameMode.FREE_POND) return
        rainDropTimer -= dt
        if (rainDropTimer <= 0f) {
            rainDropTimer = 0.72f + rainRng.nextFloat() * 1.15f
            val rx = 0.10f + rainRng.nextFloat() * (POND_WIDTH - 0.20f)
            val ry = 0.16f + rainRng.nextFloat() * (POND_HEIGHT - 0.30f)
            val slot = findAvailableRippleSlot()
            slot.spawn(
                x = rx,
                y = ry,
                strength = 0.12f,
                maxRadius = 0.24f,
                lifetime = 1.05f,
                affectsSeeds = false
            )
            pendingEvents.add(SimulationEvent.SoftRaindrop(rx, ry))
        }
    }

    private fun updateStones(dt: Float) {
        for (stone in stones) {
            if (stone.shimmerIntensity > 0f) {
                stone.shimmerIntensity = (stone.shimmerIntensity - dt * 1.3f).coerceAtLeast(0f)
            }
        }
    }

    private fun updateHarmonicArcs(dt: Float) {
        if (harmonicChainTimer > 0f) {
            harmonicChainTimer = (harmonicChainTimer - dt).coerceAtLeast(0f)
            if (harmonicChainTimer <= 0f) {
                harmonicChainCount = 0
            }
        }
        for (arc in harmonicArcPool) {
            if (!arc.active) continue
            arc.age += dt
            if (arc.age >= arc.lifetime) {
                arc.active = false
            }
        }
    }

    private fun updateMovingLilyPads(dt: Float, reducedMotion: Boolean) {
        val motionScale = if (reducedMotion) 0.45f else 1f
        for (pad in lilyPads) {
            pad.phase += dt * pad.moveSpeed * motionScale
            if (pad.moveRangeX != 0f || pad.moveRangeY != 0f) {
                pad.x = pad.baseX + sin(pad.phase) * pad.moveRangeX
                pad.y = pad.baseY + cos(pad.phase * 0.8f) * pad.moveRangeY
            }
        }
    }

    private fun updateCurrentZones(dt: Float, reducedMotion: Boolean) {
        val flowScale = if (reducedMotion) 0.35f else 1f
        for (cz in currents) {
            cz.flowPhase = (cz.flowPhase + dt * 0.55f * flowScale) % 1f
        }
    }

    private fun updateRipplesAndForces(dt: Float) {
        for (ripple in ripplePool) {
            if (!ripple.active) continue
            ripple.age += dt
            if (ripple.age >= ripple.lifetime) {
                ripple.active = false
                continue
            }
            ripple.radius = (ripple.radius + ripple.expansionSpeed * dt).coerceAtMost(ripple.maxRadius)

            // Apply single-pass impulse to each seed as ripple wave front reaches it
            if (ripple.affectsSeeds) {
                for (seed in seeds) {
                    if (seed.captureState != CaptureState.FREE) continue
                    val maskBit = 1L shl (seed.index % 62)
                    if ((ripple.affectedSeedMask and maskBit) != 0L) continue

                    val dx = seed.x - ripple.originX
                    val dy = seed.y - ripple.originY
                    val dist = hypot(dx, dy)
                    if (dist <= ripple.maxRadius && ripple.radius >= dist - seed.radius) {
                        ripple.affectedSeedMask = ripple.affectedSeedMask or maskBit
                        val normalizedDist = (dist / ripple.maxRadius).coerceIn(0f, 1f)
                        val falloff = (1f - normalizedDist).pow(1.16f)
                        if (falloff > 0.02f && dist > 0.004f) {
                            val nx = dx / dist
                            val ny = dy / dist
                            val impulse = (ripple.strength * falloff) / seed.mass.coerceAtLeast(0.4f)
                            seed.vx += nx * impulse
                            seed.vy += ny * impulse
                            seed.pulseGlow = (seed.pulseGlow + falloff * 0.90f).coerceAtMost(1f)
                            clampSeedSpeed(seed)
                            pendingEvents.add(SimulationEvent.SeedNudged(falloff))
                        }
                    }
                }
            }

            // Wet waterline shimmer as ripples wash past river stones
            for (i in stones.indices) {
                val bit = 1L shl (i % 62)
                if ((ripple.affectedStoneMask and bit) != 0L) continue
                val st = stones[i]
                val dist = hypot(st.x - ripple.originX, st.y - ripple.originY)
                if (dist <= ripple.maxRadius && ripple.radius >= dist - st.radius) {
                    ripple.affectedStoneMask = ripple.affectedStoneMask or bit
                    st.shimmerIntensity = 1.0f
                }
            }

            // Wake up glow plants when ripple crosses them
            for (i in glowPlants.indices) {
                val bit = 1L shl (i % 62)
                if ((ripple.affectedGlowMask and bit) != 0L) continue
                val gp = glowPlants[i]
                val dist = hypot(gp.x - ripple.originX, gp.y - ripple.originY)
                if (dist <= ripple.maxRadius && ripple.radius >= dist - gp.radius) {
                    ripple.affectedGlowMask = ripple.affectedGlowMask or bit
                    gp.glowIntensity = 1.0f
                    pendingEvents.add(SimulationEvent.GlowPlantPulsed(gp.x, gp.y))
                }
            }

            // Gently nudge floating leaves
            for (i in leaves.indices) {
                val bit = 1L shl (i % 62)
                if ((ripple.affectedLeafMask and bit) != 0L) continue
                val leaf = leaves[i]
                val dx = leaf.x - ripple.originX
                val dy = leaf.y - ripple.originY
                val dist = hypot(dx, dy)
                if (dist <= ripple.maxRadius && ripple.radius >= dist && dist > 0.005f) {
                    ripple.affectedLeafMask = ripple.affectedLeafMask or bit
                    val falloff = (1f - (dist / ripple.maxRadius).coerceIn(0f, 1f)).pow(1.4f)
                    leaf.vx += (dx / dist) * 0.14f * falloff
                    leaf.vy += (dy / dist) * 0.14f * falloff
                    leaf.angularVelocity += (if (dx >= 0f) 1f else -1f) * 1.4f * falloff
                }
            }

            // Ring Resonance Bells when ripple front crosses them and emit synchronized echo ripple
            if (ripple.affectsSeeds && ripple.echoDepth < 2 && bells.isNotEmpty()) {
                for (i in bells.indices) {
                    val bit = 1L shl (i % 62)
                    if ((ripple.affectedBellMask and bit) != 0L) continue
                    val bell = bells[i]
                    if (bell.cooldown > 0f) continue
                    val dist = hypot(bell.x - ripple.originX, bell.y - ripple.originY)
                    // Avoid re-triggering the exact bell that emitted this echo
                    if (dist > 0.02f && dist <= ripple.maxRadius && ripple.radius >= dist - bell.radius) {
                        ripple.affectedBellMask = ripple.affectedBellMask or bit
                        bell.ringIntensity = 1.0f
                        bell.cooldown = 0.85f
                        val echoSlot = findAvailableRippleSlot()
                        echoSlot.spawn(
                            x = bell.x,
                            y = bell.y,
                            strength = 0.54f,
                            maxRadius = 0.56f,
                            lifetime = 1.25f,
                            affectsSeeds = true,
                            echoDepth = ripple.echoDepth + 1,
                            tintColor = SeedColor.WARM_GOLD
                        )
                        // Prevent echo from immediately re-hitting the same bell
                        echoSlot.affectedBellMask = echoSlot.affectedBellMask or bit
                        pendingEvents.add(SimulationEvent.BellChimed(bell.x, bell.y, bell.pitchIndex))
                    }
                }
            }

            // Gently startle nearby underwater koi so they swish peacefully away from ripples
            for (i in koiList.indices) {
                val bit = 1L shl (i % 62)
                if ((ripple.affectedKoiMask and bit) != 0L) continue
                val koi = koiList[i]
                val dx = koi.x - ripple.originX
                val dy = koi.y - ripple.originY
                val dist = hypot(dx, dy)
                if (dist <= ripple.maxRadius * 0.75f && ripple.radius >= dist && dist > 0.01f) {
                    ripple.affectedKoiMask = ripple.affectedKoiMask or bit
                    val awayAngle = atan2(dy, dx)
                    val diff = wrapAngle(awayAngle - koi.heading)
                    koi.heading += diff * 0.42f
                    koi.speed = (koi.baseSpeed * 2.25f).coerceAtMost(0.15f)
                    koi.shimmerGlow = 1.0f
                }
            }
        }
    }

    private fun updateResonanceBells(dt: Float) {
        for (bell in bells) {
            if (bell.ringIntensity > 0f) {
                bell.ringIntensity = (bell.ringIntensity - dt * 0.85f).coerceAtLeast(0f)
            }
            if (bell.cooldown > 0f) {
                bell.cooldown = (bell.cooldown - dt).coerceAtLeast(0f)
            }
        }
    }

    private fun updateDragonfly(dt: Float, reducedMotion: Boolean) {
        if (reducedMotion) {
            dragonfly.presenceAlpha = (dragonfly.presenceAlpha - dt * 1.5f).coerceAtLeast(0f)
            return
        }
        dragonfly.wingPhase += dt * (if (dragonfly.restTimer > 0f) 6f else 48f)

        if (dragonfly.awayTimer > 0f) {
            dragonfly.awayTimer -= dt
            dragonfly.presenceAlpha = (dragonfly.presenceAlpha - dt * 1.2f).coerceAtLeast(0f)
            if (dragonfly.awayTimer <= 0f) {
                // Re-enter from pond edge toward a lily pad or calm quadrant
                val fromLeft = ((elapsedTime * 7f).toInt() % 2 == 0)
                dragonfly.x = if (fromLeft) -0.10f else POND_WIDTH + 0.10f
                dragonfly.y = 0.28f + ((elapsedTime * 0.37f) % 0.90f)
                val pad = lilyPads.firstOrNull { !it.isObstacle }
                if (pad != null) {
                    dragonfly.targetX = pad.x
                    dragonfly.targetY = pad.y
                } else {
                    dragonfly.targetX = 0.28f + ((elapsedTime * 0.29f) % 0.46f)
                    dragonfly.targetY = 0.36f + ((elapsedTime * 0.43f) % 0.72f)
                }
            }
            return
        }

        dragonfly.presenceAlpha = (dragonfly.presenceAlpha + dt * 1.4f).coerceAtMost(1f)

        // Check if any active ripple startles the resting dragonfly
        for (r in ripplePool) {
            if (!r.active) continue
            val d = hypot(dragonfly.x - r.originX, dragonfly.y - r.originY)
            if (d < r.radius + 0.08f && d < 0.36f) {
                dragonfly.restTimer = 0f
                dragonfly.targetX = if (dragonfly.x < 0.5f) -0.22f else POND_WIDTH + 0.22f
                dragonfly.targetY = (dragonfly.y - 0.18f).coerceIn(0.10f, POND_HEIGHT - 0.10f)
                break
            }
        }

        if (dragonfly.restTimer > 0f) {
            dragonfly.restTimer -= dt
            if (dragonfly.restTimer <= 0f) {
                // Gracefully depart past pond edge
                dragonfly.targetX = if (dragonfly.x < 0.5f) POND_WIDTH + 0.22f else -0.22f
                dragonfly.targetY = 0.22f + ((elapsedTime * 0.51f) % 0.96f)
            }
            return
        }

        val dx = dragonfly.targetX - dragonfly.x
        val dy = dragonfly.targetY - dragonfly.y
        val dist = hypot(dx, dy)
        if (dist < 0.025f) {
            if (dragonfly.targetX < 0f || dragonfly.targetX > POND_WIDTH) {
                dragonfly.awayTimer = 7.5f + ((elapsedTime * 1.3f) % 6.0f)
            } else {
                dragonfly.restTimer = 3.2f + ((elapsedTime * 0.7f) % 2.4f)
            }
        } else {
            val desiredHeading = atan2(dy, dx)
            dragonfly.heading = wrapAngle(dragonfly.heading + wrapAngle(desiredHeading - dragonfly.heading) * (dt * 6.5f).coerceAtMost(1f))
            val speed = (0.14f + dist * 0.42f).coerceIn(0.14f, 0.48f)
            dragonfly.x += cos(dragonfly.heading) * speed * dt
            dragonfly.y += sin(dragonfly.heading) * speed * dt
        }
    }

    private fun updateKoiFish(dt: Float, reducedMotion: Boolean) {
        val pace = if (reducedMotion) 0.35f else 1.0f
        for (koi in koiList) {
            // Relax boosted speed smoothly back to leisurely cruise speed
            koi.speed += (koi.baseSpeed - koi.speed) * (dt * 1.4f).coerceAtMost(1f)
            if (koi.shimmerGlow > 0f) {
                koi.shimmerGlow = (koi.shimmerGlow - dt * 0.9f).coerceAtLeast(0f)
            }

            // Gentle wandering turns + soft steer back toward pond interior
            koi.turnTimer -= dt
            if (koi.turnTimer <= 0f) {
                koi.turnTimer = 2.6f + (koi.variant * 0.9f)
                koi.turnTargetOffset = sin(elapsedTime * 0.7f + koi.variant * 2.3f) * 0.45f
            }

            var steer = koi.turnTargetOffset * dt * 0.65f
            if (koi.x < 0.16f || koi.x > POND_WIDTH - 0.16f || koi.y < 0.22f || koi.y > POND_HEIGHT - 0.22f) {
                val toCenter = atan2(POND_HEIGHT * 0.5f - koi.y, POND_WIDTH * 0.5f - koi.x)
                steer += wrapAngle(toCenter - koi.heading) * dt * 0.95f
            }

            koi.heading = wrapAngle(koi.heading + steer * pace)
            val effectiveSpeed = koi.speed * pace
            koi.swimPhase += dt * (4.0f + (koi.speed / koi.baseSpeed) * 3.8f) * pace

            // Subtle natural head sway as the koi swims
            val swimHeading = koi.heading + sin(koi.swimPhase) * 0.08f
            koi.x += cos(swimHeading) * effectiveSpeed * dt
            koi.y += sin(swimHeading) * effectiveSpeed * dt

            // Articulated follow-the-leader spine segments
            koi.spineX[0] = koi.x
            koi.spineY[0] = koi.y
            val segSpacing = koi.size * 0.26f
            for (s in 1 until koi.segmentCount) {
                val prevX = koi.spineX[s - 1]
                val prevY = koi.spineY[s - 1]
                val dx = koi.spineX[s] - prevX
                val dy = koi.spineY[s] - prevY
                val d = hypot(dx, dy).coerceAtLeast(0.0001f)
                // Add subtle lateral tail undulation toward rear segments
                val tailWave = sin(koi.swimPhase - s * 0.72f) * 0.0018f * s * pace
                val nx = dx / d
                val ny = dy / d
                koi.spineX[s] = prevX + nx * segSpacing - ny * tailWave
                koi.spineY[s] = prevY + ny * segSpacing + nx * tailWave
            }
        }
    }

    private fun wrapAngle(a: Float): Float {
        var r = a
        val twoPi = (2.0 * PI).toFloat()
        val pi = PI.toFloat()
        while (r > pi) r -= twoPi
        while (r < -pi) r += twoPi
        return r
    }

    private fun updateSeeds(dt: Float, reducedMotion: Boolean) {
        val bobRate = if (reducedMotion) 0.8f else 2.2f
        for (seed in seeds) {
            seed.bobPhase += dt * bobRate
            seed.pulseGlow = (seed.pulseGlow - dt * 1.4f).coerceAtLeast(0f)

            when (seed.captureState) {
                CaptureState.COLLECTED -> continue

                CaptureState.CAPTURING -> {
                    seed.captureProgress = (seed.captureProgress + dt / 0.48f).coerceAtMost(1f)
                    val eased = 1f - (1f - seed.captureProgress).pow(3f)
                    seed.x = seed.captureStartX + (seed.captureTargetX - seed.captureStartX) * eased
                    seed.y = seed.captureStartY + (seed.captureTargetY - seed.captureStartY) * eased
                    seed.trailSampleTimer += dt
                    if (seed.trailSampleTimer >= 0.022f) {
                        seed.trailSampleTimer = 0f
                        seed.recordTrailPoint()
                    }
                    if (seed.captureProgress >= 1f) {
                        seed.captureState = CaptureState.COLLECTED
                    }
                }

                CaptureState.FREE -> {
                    for (cz in currents) {
                        val dx = seed.x - cz.x
                        val dy = seed.y - cz.y
                        val dist = hypot(dx, dy)
                        if (dist < cz.radius) {
                            val t = (dist / cz.radius).coerceIn(0f, 1f)
                            val weight = 1f - t * t
                            if (cz.swirl != 0f && dist > 0.008f) {
                                // Smooth swirling eddy: tangential orbital glide + subtle gentle centering
                                val invD = 1f / dist
                                val tx = -dy * invD * cz.swirl
                                val ty = dx * invD * cz.swirl
                                val radialPull = if (t > 0.42f) -0.18f else 0.12f
                                val fx = tx + (dx * invD) * radialPull
                                val fy = ty + (dy * invD) * radialPull
                                seed.vx += fx * cz.strength * weight * dt / seed.mass
                                seed.vy += fy * cz.strength * weight * dt / seed.mass
                            } else {
                                seed.vx += cz.dirX * cz.strength * weight * dt / seed.mass
                                seed.vy += cz.dirY * cz.strength * weight * dt / seed.mass
                            }
                        }
                    }

                    // Anti-stick shore meniscus: if a seed rests flush against an edge, gently buoy it inward
                    applyShoreAntiStickCushion(seed, dt)

                    // Gentle flower surface-tension pull when a matching seed nears its blossom
                    applyFlowerSurfaceTension(seed, dt)

                    val dampFactor = seed.damping.toDouble().pow((dt * 60f).toDouble()).toFloat()
                    seed.vx *= dampFactor
                    seed.vy *= dampFactor

                    if (seed.vx * seed.vx + seed.vy * seed.vy < 0.0000025f) {
                        seed.vx = 0f
                        seed.vy = 0f
                    }

                    clampSeedSpeed(seed)

                    seed.x += seed.vx * dt
                    seed.y += seed.vy * dt

                    resolveObstacleCollisions(seed)
                    resolveBoundaryCollisions(seed)
                    checkSeedFlowerCapture(seed)

                    seed.trailSampleTimer += dt
                    if (seed.trailSampleTimer >= 0.020f) {
                        seed.trailSampleTimer = 0f
                        seed.recordTrailPoint()
                    }
                }
            }
        }

        // Soft elastic seed-to-seed cushion so seeds glide past each other instead of overlapping
        resolveSeedToSeedCollisions()
    }

    private fun applyShoreAntiStickCushion(seed: SeedEntity, dt: Float) {
        val marginBand = 0.032f
        val minX = POND_MARGIN_X + marginBand
        val maxX = POND_WIDTH - POND_MARGIN_X - marginBand
        val minY = POND_MARGIN_TOP + marginBand
        val maxY = POND_HEIGHT - POND_MARGIN_BOTTOM - marginBand
        val push = 0.09f

        if (seed.x < minX) {
            val depth = ((minX - seed.x) / marginBand).coerceIn(0f, 1f)
            seed.vx += push * depth * dt
        } else if (seed.x > maxX) {
            val depth = ((seed.x - maxX) / marginBand).coerceIn(0f, 1f)
            seed.vx -= push * depth * dt
        }

        if (seed.y < minY) {
            val depth = ((minY - seed.y) / marginBand).coerceIn(0f, 1f)
            seed.vy += push * depth * dt
        } else if (seed.y > maxY) {
            val depth = ((seed.y - maxY) / marginBand).coerceIn(0f, 1f)
            seed.vy -= push * depth * dt
        }
    }

    private fun applyFlowerSurfaceTension(seed: SeedEntity, dt: Float) {
        seed.attractStrength = 0f
        for (flower in flowers) {
            val matches = if (mode == GameMode.FREE_POND) {
                flower.color == seed.color && !flower.isBloomed && seed.targetFlowerId != -99
            } else {
                !flower.isBloomed && (flower.id == seed.targetFlowerId ||
                    (seed.targetFlowerId < 0 && flower.color == seed.color))
            }
            if (!matches) continue

            val dx = flower.x - seed.x
            val dy = flower.y - seed.y
            val dist = hypot(dx, dy)
            val pullRange = flower.captureRadius * 1.65f
            if (dist > flower.captureRadius && dist < pullRange && dist > 0.002f) {
                val closeness = 1f - ((dist - flower.captureRadius) / (pullRange - flower.captureRadius)).coerceIn(0f, 1f)
                val pullAccel = 0.34f * closeness * closeness
                seed.vx += (dx / dist) * pullAccel * dt
                seed.vy += (dy / dist) * pullAccel * dt
                seed.attractFlowerX = flower.x
                seed.attractFlowerY = flower.y
                seed.attractStrength = closeness
                break
            }
        }
    }

    private fun resolveSeedToSeedCollisions() {
        val count = seeds.size
        if (count < 2) return
        for (i in 0 until count) {
            val a = seeds[i]
            if (a.captureState != CaptureState.FREE) continue
            for (j in i + 1 until count) {
                val b = seeds[j]
                if (b.captureState != CaptureState.FREE) continue
                val dx = b.x - a.x
                val dy = b.y - a.y
                val minDist = (a.radius + b.radius) * 0.92f
                val distSq = dx * dx + dy * dy
                if (distSq < minDist * minDist && distSq > 0.000001f) {
                    val dist = sqrt(distSq)
                    val nx = dx / dist
                    val ny = dy / dist
                    val overlap = (minDist - dist) * 0.5f
                    a.x -= nx * overlap
                    a.y -= ny * overlap
                    b.x += nx * overlap
                    b.y += ny * overlap

                    val relVn = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny
                    if (relVn < 0f) {
                        val jImp = -0.65f * relVn
                        a.vx -= nx * jImp
                        a.vy -= ny * jImp
                        b.vx += nx * jImp
                        b.vy += ny * jImp
                        a.pulseGlow = (a.pulseGlow + 0.35f).coerceAtMost(1f)
                        b.pulseGlow = (b.pulseGlow + 0.35f).coerceAtMost(1f)
                    }
                }
            }
        }
    }

    private fun clampSeedSpeed(seed: SeedEntity) {
        val speedSq = seed.vx * seed.vx + seed.vy * seed.vy
        val maxSq = seed.maxSpeed * seed.maxSpeed
        if (speedSq > maxSq) {
            val scale = seed.maxSpeed / sqrt(speedSq)
            seed.vx *= scale
            seed.vy *= scale
        }
    }

    private fun resolveObstacleCollisions(seed: SeedEntity) {
        for (stone in stones) {
            collideCircleGlide(seed, stone.x, stone.y, stone.radius)
        }
        for (pad in lilyPads) {
            if (pad.isObstacle) {
                collideCircleGlide(seed, pad.x, pad.y, pad.radius * 0.9f)
            }
        }
    }

    private fun collideCircleGlide(seed: SeedEntity, obsX: Float, obsY: Float, obsRadius: Float) {
        val dx = seed.x - obsX
        val dy = seed.y - obsY
        val minDist = obsRadius + seed.radius
        val distSq = dx * dx + dy * dy
        if (distSq < minDist * minDist && distSq > 0.0000001f) {
            val dist = sqrt(distSq)
            val nx = dx / dist
            val ny = dy / dist
            seed.x = obsX + nx * (minDist + 0.0015f)
            seed.y = obsY + ny * (minDist + 0.0015f)

            val vn = seed.vx * nx + seed.vy * ny
            if (vn < 0f) {
                val tx = -ny
                val ty = nx
                val vt = seed.vx * tx + seed.vy * ty
                // Crisp elastic stone cushion + smooth tangential glide so seeds never stick to rocks
                val bouncedNormal = -vn * 0.38f
                val glidedTangent = vt * 0.94f
                seed.vx = nx * bouncedNormal + tx * glidedTangent
                seed.vy = ny * bouncedNormal + ty * glidedTangent
            }
        }
    }

    private fun resolveBoundaryCollisions(seed: SeedEntity) {
        val minX = POND_MARGIN_X
        val maxX = POND_WIDTH - POND_MARGIN_X
        val minY = POND_MARGIN_TOP
        val maxY = POND_HEIGHT - POND_MARGIN_BOTTOM

        if (seed.x < minX) {
            seed.x = minX
            if (seed.vx < 0f) seed.vx = -seed.vx * 0.58f
        } else if (seed.x > maxX) {
            seed.x = maxX
            if (seed.vx > 0f) seed.vx = -seed.vx * 0.58f
        }

        if (seed.y < minY) {
            seed.y = minY
            if (seed.vy < 0f) seed.vy = -seed.vy * 0.58f
        } else if (seed.y > maxY) {
            seed.y = maxY
            if (seed.vy > 0f) seed.vy = -seed.vy * 0.58f
        }
    }

    private fun checkSeedFlowerCapture(seed: SeedEntity) {
        for (i in flowers.indices) {
            val flower = flowers[i]
            val matches = if (mode == GameMode.FREE_POND) {
                flower.color == seed.color && !flower.isBloomed && seed.targetFlowerId != -99
            } else {
                !flower.isBloomed && (flower.id == seed.targetFlowerId ||
                    (seed.targetFlowerId < 0 && flower.color == seed.color))
            }
            if (!matches) continue

            val dist = hypot(flower.x - seed.x, flower.y - seed.y)

            if (flower.isMoonFlower && dist < flower.captureRadius * 2.8f) {
                flower.moonAwakening = (flower.moonAwakening + 0.08f).coerceAtMost(1f)
            }

            if (dist <= flower.captureRadius) {
                seed.captureState = CaptureState.CAPTURING
                seed.captureProgress = 0f
                seed.captureStartX = seed.x
                seed.captureStartY = seed.y
                seed.captureTargetX = flower.x
                seed.captureTargetY = flower.y
                seed.vx = 0f
                seed.vy = 0f
                seed.attractStrength = 0f

                flower.isBloomed = true
                flower.moonAwakening = 1f
                flower.pulseTimer = 1f

                // Track Harmonic Bloom Chains when multiple flowers bloom in rhythm
                if (harmonicChainTimer > 0f) {
                    harmonicChainCount++
                    if (harmonicChainCount > maxHarmonicChain) {
                        maxHarmonicChain = harmonicChainCount
                    }
                    spawnHarmonicArc(lastBloomedX, lastBloomedY, flower.x, flower.y, flower.color)
                } else {
                    harmonicChainCount = 1
                }
                harmonicChainTimer = 2.6f
                lastBloomedX = flower.x
                lastBloomedY = flower.y

                spawnBloomBurst(flower.x, flower.y, flower.color)
                spawnBloomWave(flower.x, flower.y, flower.color)
                pendingEvents.add(SimulationEvent.FlowerBloomed(i, flower.color, harmonicChainCount))
                return
            }
        }
    }

    private fun spawnHarmonicArc(x1: Float, y1: Float, x2: Float, y2: Float, color: SeedColor) {
        var slot = harmonicArcPool[0]
        for (arc in harmonicArcPool) {
            if (!arc.active) {
                slot = arc
                break
            }
            if (arc.age > slot.age) slot = arc
        }
        slot.spawn(x1, y1, x2, y2, color)
    }

    private fun spawnBloomBurst(x: Float, y: Float, color: SeedColor) {
        val count = 20
        var spawned = 0
        for (p in burstPool) {
            if (!p.active) {
                val angle = (spawned.toFloat() / count) * (2f * PI.toFloat()) + (spawned % 3) * 0.14f
                val speed = 0.075f + (spawned % 5) * 0.036f
                p.spawn(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed,
                    lifetime = 0.90f + (spawned % 4) * 0.24f,
                    size = 0.007f + (spawned % 3) * 0.0045f,
                    color = color
                )
                spawned++
                if (spawned >= count) break
            }
        }
    }

    private fun updateFlowers(dt: Float) {
        for (flower in flowers) {
            if (flower.isBloomed && flower.bloomProgress < 1f) {
                flower.bloomProgress = (flower.bloomProgress + dt * 1.55f).coerceAtMost(1f)
            }
            if (flower.pulseTimer > 0f) {
                flower.pulseTimer = (flower.pulseTimer - dt * 1.0f).coerceAtLeast(0f)
            }
            if (flower.isMoonFlower && !flower.isBloomed) {
                var near = false
                for (seed in seeds) {
                    if (seed.captureState == CaptureState.FREE &&
                        (seed.targetFlowerId == flower.id || seed.color == flower.color)
                    ) {
                        val d = hypot(seed.x - flower.x, seed.y - flower.y)
                        if (d < flower.captureRadius * 2.8f) {
                            near = true
                            flower.moonAwakening = (flower.moonAwakening + dt * 2.4f).coerceAtMost(1f)
                        }
                    }
                }
                if (!near) {
                    flower.moonAwakening = (flower.moonAwakening - dt * 0.7f).coerceAtLeast(0.18f)
                }
            }
        }
    }

    private fun updateGlowPlants(dt: Float) {
        for (gp in glowPlants) {
            if (gp.glowIntensity > 0.16f) {
                gp.glowIntensity = (gp.glowIntensity - dt * 0.42f).coerceAtLeast(0.16f)
            }
        }
    }

    private fun updateAmbientLife(dt: Float, reducedMotion: Boolean) {
        val speedScale = if (reducedMotion) 0.25f else 1f
        val leafDamp = 0.965.pow((dt * 60f).toDouble()).toFloat()
        for (leaf in leaves) {
            leaf.vx = leaf.vx * leafDamp + sin(elapsedTime * 0.3f + leaf.tintIndex) * 0.0004f * speedScale
            leaf.vy = leaf.vy * leafDamp + cos(elapsedTime * 0.25f + leaf.tintIndex) * 0.0004f * speedScale
            leaf.x += leaf.vx * dt
            leaf.y += leaf.vy * dt
            leaf.angle += leaf.angularVelocity * dt * speedScale
            leaf.angularVelocity *= leafDamp

            if (leaf.x < -0.05f) leaf.x = POND_WIDTH + 0.05f
            if (leaf.x > POND_WIDTH + 0.05f) leaf.x = -0.05f
            if (leaf.y < -0.05f) leaf.y = POND_HEIGHT + 0.05f
            if (leaf.y > POND_HEIGHT + 0.05f) leaf.y = -0.05f
        }

        for (mote in motes) {
            mote.phase += dt * mote.speedFactor * speedScale
            mote.x += (mote.vx + sin(mote.phase) * 0.008f) * dt * speedScale
            mote.y += (mote.vy + cos(mote.phase * 0.7f) * 0.008f) * dt * speedScale

            if (mote.x < -0.04f) mote.x = POND_WIDTH + 0.04f
            if (mote.x > POND_WIDTH + 0.04f) mote.x = -0.04f
            if (mote.y < -0.04f) mote.y = POND_HEIGHT + 0.04f
            if (mote.y > POND_HEIGHT + 0.04f) mote.y = -0.04f
        }
    }

    private fun updateBurstParticles(dt: Float) {
        val damp = 0.94.pow((dt * 60f).toDouble()).toFloat()
        for (p in burstPool) {
            if (!p.active) continue
            p.age += dt
            if (p.age >= p.lifetime) {
                p.active = false
                continue
            }
            p.vx *= damp
            p.vy *= damp
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
    }

    private fun checkLevelCompletion(dt: Float) {
        if (mode == GameMode.FREE_POND || seeds.isEmpty()) return

        if (!isLevelComplete) {
            val allDone = seeds.all { it.captureState == CaptureState.COLLECTED }
            if (allDone) {
                isLevelComplete = true
                levelCompleteDelay = 0f
                activeHint = null
            }
        } else if (!completionEmitted) {
            levelCompleteDelay += dt
            if (levelCompleteDelay >= 0.65f) {
                completionEmitted = true
                val petals = calculatePetalsEarned(
                    ripplesUsed = rippleCount,
                    recommended = currentLevelDef?.recommendedRipples ?: 4
                )
                pendingEvents.add(SimulationEvent.LevelCompleted(rippleCount, petals, maxHarmonicChain))
            }
        }
    }

    companion object {
        fun calculatePetalsEarned(ripplesUsed: Int, recommended: Int): Int {
            if (recommended <= 0) return 3
            return when {
                ripplesUsed <= recommended -> 3
                ripplesUsed <= recommended + 3 -> 2
                else -> 1
            }
        }
    }
}
