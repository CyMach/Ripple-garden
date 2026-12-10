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
    val damping: Float = 0.972f,
    val maxSpeed: Float = 0.64f,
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
    var pulseGlow: Float = 0f
) {
    // Fixed-size trail ring buffer for zero per-frame allocations
    val trailCapacity = 14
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
    val seedAngle: Float
)

class CurrentZoneEntity(
    val x: Float,
    val y: Float,
    val radius: Float,
    val dirX: Float,
    val dirY: Float,
    val strength: Float,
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
    var phase: Float = (baseX * 5f + baseY * 3f)
)

class GlowPlantEntity(
    val x: Float,
    val y: Float,
    val radius: Float = 0.042f,
    var glowIntensity: Float = 0.15f
)

class RippleEntity {
    var active: Boolean = false
    var originX: Float = 0f
    var originY: Float = 0f
    var radius: Float = 0f
    var maxRadius: Float = 0.68f
    var expansionSpeed: Float = 0.68f
    var lifetime: Float = 1.35f
    var age: Float = 0f
    var strength: Float = 0.62f
    var affectedSeedMask: Long = 0L
    var affectedGlowMask: Long = 0L
    var affectedLeafMask: Long = 0L

    val alpha: Float
        get() {
            if (!active || lifetime <= 0f) return 0f
            val progress = (age / lifetime).coerceIn(0f, 1f)
            val fadeIn = (progress / 0.08f).coerceIn(0f, 1f)
            val fadeOut = (1f - progress) * (1f - progress)
            return fadeIn * fadeOut
        }

    fun spawn(x: Float, y: Float, strength: Float = 0.62f, maxRadius: Float = 0.68f) {
        active = true
        originX = x
        originY = y
        radius = 0.015f
        this.maxRadius = maxRadius
        expansionSpeed = maxRadius / 1.0f
        lifetime = 1.35f
        age = 0f
        this.strength = strength
        affectedSeedMask = 0L
        affectedGlowMask = 0L
        affectedLeafMask = 0L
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
