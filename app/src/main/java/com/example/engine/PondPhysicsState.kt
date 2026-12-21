package com.example.engine

import com.example.model.SeedColor
import com.example.model.Vec2

const val POND_WIDTH = 1.0f
const val POND_HEIGHT = 1.55f
const val POND_MARGIN_X = 0.06f
const val POND_MARGIN_TOP = 0.11f
const val POND_MARGIN_BOTTOM = 0.09f

enum class CaptureState {
    FREE,
    CAPTURING,
    COLLECTED
}

class SeedEntity(
    val index: Int,
    val id: Int,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    val mass: Float = 1f,
    val damping: Float = 0.978f,
    val maxSpeed: Float = 0.68f,
    val radius: Float = 0.032f,
    val color: SeedColor,
    val targetFlowerId: Int,
    var captureState: CaptureState = CaptureState.FREE,
    var captureProgress: Float = 0f,
    var captureStartX: Float = x,
    var captureStartY: Float = y,
    var captureTargetX: Float = x,
    var captureTargetY: Float = y,
    var bobPhase: Float = index * 1.3f,
    var pulseGlow: Float = 0f,
    var attractFlowerX: Float = 0f,
    var attractFlowerY: Float = 0f,
    var attractStrength: Float = 0f,
    var captureSpiralSign: Float = 1f,
    var lastNudgerPeerId: String = "",
    var previousNudgerPeerId: String = ""
) {
    // Fixed-size trail ring buffer for zero per-frame allocations
    val trailCapacity = 16
    val trailX = FloatArray(trailCapacity) { x }
    val trailY = FloatArray(trailCapacity) { y }
    var trailHead = 0
    var trailSampleTimer = 0f

    fun resetTrail() {
        for (i in 0 until trailCapacity) {
            trailX[i] = x
            trailY[i] = y
        }
        trailHead = 0
        trailSampleTimer = 0f
    }

    fun recordTrailPoint() {
        trailHead = (trailHead + 1) % trailCapacity
        trailX[trailHead] = x
        trailY[trailHead] = y
    }
}

class FlowerEntity(
    val id: Int,
    val x: Float,
    val y: Float,
    val color: SeedColor,
    val captureRadius: Float = 0.088f,
    val isMoonFlower: Boolean = false,
    var moonAwakening: Float = if (isMoonFlower) 0f else 1f,
    var bloomProgress: Float = 0f,
    var isBloomed: Boolean = false,
    var rotationOffset: Float = (id * 0.7f) % 6.283f,
    var pulseTimer: Float = 0f
)

class StoneEntity(
    val x: Float,
    val y: Float,
    val radius: Float,
    val seedAngle: Float,
    var shimmerIntensity: Float = 0f
) {
    // Pre-computed unit organic contour vertices (28 steps) — zero per-frame cos/sin!
    val contourSteps = 28
    val unitContourX = FloatArray(contourSteps)
    val unitContourY = FloatArray(contourSteps)

    init {
        val twoPi = (2.0 * kotlin.math.PI).toFloat()
        for (i in 0 until contourSteps) {
            val theta = (i.toFloat() / contourSteps) * twoPi
            val wobble = 1f + 0.075f * kotlin.math.cos(2f * theta + seedAngle) +
                0.045f * kotlin.math.sin(3f * theta - seedAngle * 1.3f)
            unitContourX[i] = kotlin.math.cos(theta) * wobble
            unitContourY[i] = kotlin.math.sin(theta) * wobble
        }
    }
}

class CurrentZoneEntity(
    val x: Float,
    val y: Float,
    val radius: Float,
    val dirX: Float,
    val dirY: Float,
    val strength: Float,
    val swirl: Float = 0f,
    var flowPhase: Float = 0f
)

class LilyPadEntity(
    val baseX: Float,
    val baseY: Float,
    var x: Float = baseX,
    var y: Float = baseY,
    val radius: Float,
    val notchAngle: Float,
    val moveRangeX: Float = 0f,
    val moveRangeY: Float = 0f,
    val moveSpeed: Float = 0.5f,
    val isObstacle: Boolean = false,
    var phase: Float = (baseX * 5f + baseY * 3f),
    var rippleBob: Float = 0f
)

class GlowPlantEntity(
    val x: Float,
    val y: Float,
    val radius: Float = 0.042f,
    var glowIntensity: Float = 0.15f
)

/**
 * Floating bronze-and-crystal lotus bell that rings when a ripple reaches it
 * and emits a synchronized golden echo ripple across the pond.
 */
class ResonanceBellEntity(
    val x: Float,
    val y: Float,
    val radius: Float = 0.044f,
    val pitchIndex: Int = 0,
    var ringIntensity: Float = 0f,
    var cooldown: Float = 0f,
    var lastRingerPeerId: String = ""
)

/**
 * Shimmering golden-pearl harmonic tether briefly linking two flowers that bloom in harmony.
 */
class HarmonicArcEntity {
    var active: Boolean = false
    var fromX: Float = 0f
    var fromY: Float = 0f
    var toX: Float = 0f
    var toY: Float = 0f
    var age: Float = 0f
    var lifetime: Float = 1.45f
    var color: SeedColor = SeedColor.WARM_GOLD

    fun spawn(x1: Float, y1: Float, x2: Float, y2: Float, color: SeedColor) {
        active = true
        fromX = x1
        fromY = y1
        toX = x2
        toY = y2
        age = 0f
        lifetime = 1.55f
        this.color = color
    }
}

class RippleEntity {
    var active: Boolean = false
    var originX: Float = 0f
    var originY: Float = 0f
    var radius: Float = 0f
    var maxRadius: Float = 0.72f
    var expansionSpeed: Float = 0.72f
    var lifetime: Float = 1.35f
    var age: Float = 0f
    var strength: Float = 0.66f
    var affectedSeedMask: Long = 0L
    var affectedGlowMask: Long = 0L
    var affectedLeafMask: Long = 0L
    var affectedKoiMask: Long = 0L
    var affectedBellMask: Long = 0L
    var affectedStoneMask: Long = 0L
    var affectedPadMask: Long = 0L
    var affectedMoteMask: Long = 0L
    var affectsSeeds: Boolean = true
    var echoDepth: Int = 0
    var tintColor: SeedColor? = null
    var ownerBarIndex: Int = -1
    var ownerColorArgb: Long? = null
    var ownerPeerId: String = ""

    val alpha: Float
        get() {
            if (!active || lifetime <= 0f) return 0f
            val progress = (age / lifetime).coerceIn(0f, 1f)
            val fadeIn = (progress / 0.06f).coerceIn(0f, 1f)
            val fadeOut = (1f - progress) * (1f - progress)
            return fadeIn * fadeOut
        }

    fun spawn(
        x: Float,
        y: Float,
        strength: Float = 0.66f,
        maxRadius: Float = 0.72f,
        lifetime: Float = 1.35f,
        affectsSeeds: Boolean = true,
        echoDepth: Int = 0,
        tintColor: SeedColor? = null,
        ownerBarIndex: Int = -1,
        ownerColorArgb: Long? = null,
        ownerPeerId: String = ""
    ) {
        active = true
        originX = x
        originY = y
        radius = 0.015f
        this.maxRadius = maxRadius
        this.expansionSpeed = maxRadius / (lifetime * 0.76f).coerceAtLeast(0.4f)
        this.lifetime = lifetime
        age = 0f
        this.strength = strength
        this.affectsSeeds = affectsSeeds
        this.echoDepth = echoDepth
        this.tintColor = tintColor
        this.ownerBarIndex = ownerBarIndex
        this.ownerColorArgb = ownerColorArgb
        this.ownerPeerId = ownerPeerId
        affectedSeedMask = 0L
        affectedGlowMask = 0L
        affectedLeafMask = 0L
        affectedKoiMask = 0L
        affectedBellMask = 0L
        affectedStoneMask = 0L
        affectedPadMask = 0L
        affectedMoteMask = 0L
    }
}

class FloatingLeafEntity(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    var angularVelocity: Float,
    val size: Float,
    val tintIndex: Int
)

class AmbientMoteEntity(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var phase: Float,
    val size: Float,
    val speedFactor: Float
)

/**
 * Articulated underwater koi silhouette gliding softly beneath the pond surface.
 * Uses fixed-size spine arrays for smooth organic S-curve motion with zero allocations.
 */
class KoiEntity(
    var x: Float,
    var y: Float,
    var heading: Float,
    var speed: Float,
    val baseSpeed: Float,
    val size: Float,
    val variant: Int, // 0 = ivory-vermilion, 1 = soft-gold, 2 = moon-silver
    var swimPhase: Float = 0f,
    var turnTargetOffset: Float = 0f,
    var turnTimer: Float = 2f,
    var shimmerGlow: Float = 0f,
    var curiousTargetX: Float = x,
    var curiousTargetY: Float = y,
    var curiousTimer: Float = 0f,
    var interactCooldown: Float = 0f
) {
    val segmentCount = 7
    val spineX = FloatArray(segmentCount) { x }
    val spineY = FloatArray(segmentCount) { y }

    fun initSpine() {
        val segSpacing = size * 0.28f
        val bx = -kotlin.math.cos(heading)
        val by = -kotlin.math.sin(heading)
        for (i in 0 until segmentCount) {
            spineX[i] = x + bx * segSpacing * i
            spineY[i] = y + by * segSpacing * i
        }
    }
}

/**
 * Faint deeply submerged riverbed pebbles giving aquatic depth & parallax feel.
 */
class BedPebbleEntity(
    val x: Float,
    val y: Float,
    val radiusX: Float,
    val radiusY: Float,
    val angle: Float,
    val shadeIndex: Int
)

/**
 * Delicate iridescent pond dragonfly that glides over the water,
 * perches softly on bloomed flowers and lily pads, and performs joyful flutter hops when greeted.
 */
class DragonflyEntity(
    var x: Float = -0.25f,
    var y: Float = 0.45f,
    var targetX: Float = 0.65f,
    var targetY: Float = 0.55f,
    var heading: Float = 0.2f,
    var wingPhase: Float = 0f,
    var restTimer: Float = 0f,
    var presenceAlpha: Float = 0f,
    var awayTimer: Float = 2.6f,
    var shimmerGlow: Float = 0f,
    var interactCooldown: Float = 0f
)

class BurstParticleEntity {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var age: Float = 0f
    var lifetime: Float = 1f
    var size: Float = 0.012f
    var color: SeedColor = SeedColor.WARM_GOLD

    fun spawn(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        lifetime: Float,
        size: Float,
        color: SeedColor
    ) {
        this.active = true
        this.x = x
        this.y = y
        this.vx = vx
        this.vy = vy
        this.age = 0f
        this.lifetime = lifetime
        this.size = size
        this.color = color
    }
}

data class PondSnapshot(
    val seedStates: List<SeedSnapshot>,
    val flowerBloomFlags: List<Boolean>,
    val rippleCount: Int
)

data class SeedSnapshot(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val captureState: CaptureState,
    val captureProgress: Float
)

data class HintTarget(
    val ripplePoint: Vec2,
    val seedPoint: Vec2,
    val flowerPoint: Vec2,
    val active: Boolean = true
)
