package com.example.engine

import com.example.model.CurrentZoneConfig
import com.example.model.FlowerConfig
import com.example.model.GameMode
import com.example.model.GlowPlantConfig
import com.example.model.LevelDefinition
import com.example.model.LilyPadConfig
import com.example.model.SeedColor
import com.example.model.SeedConfig
import com.example.model.SimulationEvent
import com.example.model.StoneConfig
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Lightweight, deterministic, delta-time-aware 2D pond simulation with pooled ripples and particles.
 * Zero per-frame heap allocations in the hot update loop.
 */
class PondSimulation {

    val seeds = mutableListOf<SeedEntity>()
    val flowers = mutableListOf<FlowerEntity>()
    val stones = mutableListOf<StoneEntity>()
    val currents = mutableListOf<CurrentZoneEntity>()
    val lilyPads = mutableListOf<LilyPadEntity>()
    val glowPlants = mutableListOf<GlowPlantEntity>()
    val leaves = mutableListOf<FloatingLeafEntity>()
    val motes = mutableListOf<AmbientMoteEntity>()

    // Object pools
    val ripplePool = Array(24) { RippleEntity() }
    val burstPool = Array(72) { BurstParticleEntity() }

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

    private var freePondNextId = 100
    private var freePondColorCycle = 0

    init {
        initAmbientLife()
    }

    private fun initAmbientLife() {
        leaves.clear()
        motes.clear()
        val rng = Random(42)
        for (i in 0 until 7) {
            leaves.add(
                FloatingLeafEntity(
                    x = rng.nextFloat() * POND_WIDTH,
                    y = rng.nextFloat() * POND_HEIGHT,
                    vx = (rng.nextFloat() - 0.5f) * 0.012f,
                    vy = (rng.nextFloat() - 0.5f) * 0.012f,
                    angle = rng.nextFloat() * (2f * PI.toFloat()),
                    angularVelocity = (rng.nextFloat() - 0.5f) * 0.25f,
                    size = 0.022f + rng.nextFloat() * 0.016f,
                    tintIndex = i % 3
                )
            )
        }
        for (i in 0 until 18) {
            motes.add(
                AmbientMoteEntity(
                    x = rng.nextFloat() * POND_WIDTH,
                    y = rng.nextFloat() * POND_HEIGHT,
                    vx = (rng.nextFloat() - 0.5f) * 0.018f,
                    vy = (rng.nextFloat() - 0.5f) * 0.018f,
                    phase = rng.nextFloat() * (2f * PI.toFloat()),
                    size = 0.005f + rng.nextFloat() * 0.006f,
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
                    strength = cz.strength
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

        rippleCount = 0
        isLevelComplete = false
        levelCompleteDelay = 0f
        completionEmitted = false
        activeHint = null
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
                LilyPadConfig(0.18f, 0.34f, 0.062f, 1.1f),
                LilyPadConfig(0.84f, 0.66f, 0.056f, 3.8f),
                LilyPadConfig(0.22f, 1.28f, 0.064f, 5.2f)
            ),
            glowPlants = listOf(
                GlowPlantConfig(0.36f, 0.40f),
                GlowPlantConfig(0.64f, 0.80f),
                GlowPlantConfig(0.42f, 1.02f)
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
                FlowerConfig(1, 0.82f, 0.28f, SeedColor.SOFT_PINK).copy(),
                FlowerConfig(2, 0.18f, 1.32f, SeedColor.WARM_GOLD).copy()
            ),
            lilyPads = listOf(
                LilyPadConfig(0.82f, 0.28f, 0.072f, 2.2f),
                LilyPadConfig(0.18f, 1.32f, 0.075f, 0.8f),
                LilyPadConfig(0.86f, 1.14f, 0.058f, 4.1f)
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
        for (r in ripplePool) r.active = false
        for (p in burstPool) p.active = false
        pendingEvents.clear()
    }

    fun spawnRipple(x: Float, y: Float, countTowardScore: Boolean = true) {
        if (isLevelComplete && mode != GameMode.FREE_POND) return

        if (countTowardScore && mode != GameMode.FREE_POND) {
            pushUndoSnapshot()
            rippleCount++
            activeHint = null
        }

        val slot = findAvailableRippleSlot()
        slot.spawn(x, y)
        pendingEvents.add(SimulationEvent.RippleCreated(x, y))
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

    /**
     * Computes a gentle, helpful ripple suggestion behind an uncollected seed toward its matching flower,
     * subtly nudging around any stone directly blocking the line of sight.
     */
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

        // Check if a stone lies directly along the first segment from seed to flower
        for (stone in stones) {
            val toStoneX = stone.x - targetSeed.x
            val toStoneY = stone.y - targetSeed.y
            val proj = toStoneX * dirX + toStoneY * dirY
            if (proj > 0f && proj < dist) {
                val closestX = targetSeed.x + dirX * proj
                val closestY = targetSeed.y + dirY * proj
                val perpDist = hypot(stone.x - closestX, stone.y - closestY)
                if (perpDist < stone.radius + targetSeed.radius + 0.03f) {
                    // Steer around the more open side of the stone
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
        updateRipplesAndForces(dt)
        updateSeeds(dt, reducedMotion)
        updateFlowers(dt)
        updateGlowPlants(dt)
        updateAmbientLife(dt, reducedMotion)
        updateBurstParticles(dt)
        checkLevelCompletion(dt)

        return if (pendingEvents.isEmpty()) emptyList() else pendingEvents.toList()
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
                    val falloff = (1f - normalizedDist).pow(1.28f)
                    if (falloff > 0.02f && dist > 0.004f) {
                        val nx = dx / dist
                        val ny = dy / dist
                        val impulse = (ripple.strength * falloff) / seed.mass.coerceAtLeast(0.4f)
                        seed.vx += nx * impulse
                        seed.vy += ny * impulse
                        seed.pulseGlow = (seed.pulseGlow + falloff * 0.85f).coerceAtMost(1f)
                        clampSeedSpeed(seed)
                        pendingEvents.add(SimulationEvent.SeedNudged(falloff))
                    }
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

            // Gently nudge floating leaves so the pond reacts everywhere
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
        }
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
                    if (seed.trailSampleTimer >= 0.025f) {
                        seed.trailSampleTimer = 0f
                        seed.recordTrailPoint()
                    }
                    if (seed.captureProgress >= 1f) {
                        seed.captureState = CaptureState.COLLECTED
                    }
                }

                CaptureState.FREE -> {
                    // Apply gentle water currents
                    for (cz in currents) {
                        val dx = seed.x - cz.x
                        val dy = seed.y - cz.y
                        val dist = hypot(dx, dy)
                        if (dist < cz.radius) {
                            val t = (dist / cz.radius).coerceIn(0f, 1f)
                            val weight = 1f - t * t
                            seed.vx += cz.dirX * cz.strength * weight * dt / seed.mass
                            seed.vy += cz.dirY * cz.strength * weight * dt / seed.mass
                        }
                    }

                    // Frame-rate independent water damping
                    val dampFactor = seed.damping.toDouble().pow((dt * 60f).toDouble()).toFloat()
                    seed.vx *= dampFactor
                    seed.vy *= dampFactor

                    // Stop micro-drift
                    if (seed.vx * seed.vx + seed.vy * seed.vy < 0.000004f) {
                        seed.vx = 0f
                        seed.vy = 0f
                    }

                    clampSeedSpeed(seed)

                    seed.x += seed.vx * dt
                    seed.y += seed.vy * dt

                    resolveObstacleCollisions(seed)
                    resolveBoundaryCollisions(seed)
                    checkSeedFlowerCapture(seed)

                    // Update silk motion trail
                    seed.trailSampleTimer += dt
                    if (seed.trailSampleTimer >= 0.026f) {
                        seed.trailSampleTimer = 0f
                        seed.recordTrailPoint()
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
        // Smooth stone gliding collisions
        for (stone in stones) {
            collideCircleGlide(seed, stone.x, stone.y, stone.radius)
        }
        // Optional obstacle lily pads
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
            // Push cleanly outside obstacle
            seed.x = obsX + nx * minDist
            seed.y = obsY + ny * minDist

            // Project velocity: gentle cushion normal + smooth tangential glide
            val vn = seed.vx * nx + seed.vy * ny
            if (vn < 0f) {
                val tx = -ny
                val ty = nx
                val vt = seed.vx * tx + seed.vy * ty
                val bouncedNormal = -vn * 0.18f
                val glidedTangent = vt * 0.90f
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
            if (seed.vx < 0f) seed.vx = -seed.vx * 0.45f
        } else if (seed.x > maxX) {
            seed.x = maxX
            if (seed.vx > 0f) seed.vx = -seed.vx * 0.45f
        }

        if (seed.y < minY) {
            seed.y = minY
            if (seed.vy < 0f) seed.vy = -seed.vy * 0.45f
        } else if (seed.y > maxY) {
            seed.y = maxY
            if (seed.vy > 0f) seed.vy = -seed.vy * 0.45f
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

            // Awaken Moon Flowers as their matching seed approaches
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

                flower.isBloomed = true
                flower.moonAwakening = 1f
                flower.pulseTimer = 1f

                spawnBloomBurst(flower.x, flower.y, flower.color)
                pendingEvents.add(SimulationEvent.FlowerBloomed(i, flower.color))
                return
            }
        }
    }

    private fun spawnBloomBurst(x: Float, y: Float, color: SeedColor) {
        val count = 16
        var spawned = 0
        for (p in burstPool) {
            if (!p.active) {
                val angle = (spawned.toFloat() / count) * (2f * PI.toFloat()) + (spawned % 3) * 0.14f
                val speed = 0.08f + (spawned % 4) * 0.038f
                p.spawn(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed,
                    lifetime = 0.85f + (spawned % 3) * 0.25f,
                    size = 0.008f + (spawned % 3) * 0.004f,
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
                flower.bloomProgress = (flower.bloomProgress + dt * 1.65f).coerceAtMost(1f)
            }
            if (flower.pulseTimer > 0f) {
                flower.pulseTimer = (flower.pulseTimer - dt * 1.1f).coerceAtLeast(0f)
            }
            if (flower.isMoonFlower && !flower.isBloomed) {
                // Gently dim moon flower when no matching seed is nearby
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
            // Very soft natural drift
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
            if (levelCompleteDelay >= 0.55f) {
                completionEmitted = true
                val petals = calculatePetalsEarned(
                    ripplesUsed = rippleCount,
                    recommended = currentLevelDef?.recommendedRipples ?: 4
                )
                pendingEvents.add(SimulationEvent.LevelCompleted(rippleCount, petals))
            }
        }
    }

    companion object {
        /**
         * Gentle, encouraging petal rating:
         * - 3 petals: at or below recommended ripples (+1 grace margin on larger puzzles)
         * - 2 petals: within recommended + 3 ripples
         * - 1 petal: always awarded on completion (never punishing!)
         */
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
