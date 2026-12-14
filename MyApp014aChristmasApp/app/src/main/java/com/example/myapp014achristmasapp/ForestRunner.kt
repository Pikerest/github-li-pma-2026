package com.example.myapp014achristmasapp

import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.random.Random

enum class ObstacleKind(val radius: Float) {
    PINE(5.5f), STUMP(4.5f), SNOWBALL(4f)
}

data class RunnerObstacle(val x: Float, val y: Float, val kind: ObstacleKind)

data class RunnerFrame(
    val playerX: Float,
    val chaserX: Float,
    val gap: Float,
    val distance: Float,
    val running: Boolean,
    val hitFlash: Boolean,
    val obstacles: List<RunnerObstacle>
)

class ForestRunner(private val random: Random = Random.Default) {

    private data class Hazard(
        val baseX: Float,
        var y: Float,
        val kind: ObstacleKind,
        val phase: Float,
        var hit: Boolean = false
    ) {
        fun x(time: Float): Float = if (kind == ObstacleKind.SNOWBALL) {
            (baseX + sin(time * 2.4f + phase) * 7f).coerceIn(9f, 91f)
        } else {
            baseX
        }
    }

    private val hazards = mutableListOf(Hazard(50f, 41f, ObstacleKind.PINE, 0f))
    private var playerX = 50f
    private var targetX = 50f
    private var chaserX = 50f
    private var time = 0f
    private var distance = 0f
    private var nextWave = 22f
    private var hitAt = -10f
    private var lastFrame: Long? = null

    var started = false
        private set
    var gap = 1f
        private set
    var lastHit: ObstacleKind? = null
        private set

    val caught get() = gap <= 0f
    val elapsedMillis get() = (time * 1000).roundToLong()
    val hitFlash get() = time - hitAt < 0.6f

    val frame get() = RunnerFrame(
        playerX, chaserX, gap, distance, started && !caught, hitFlash,
        hazards.map { RunnerObstacle(it.x(time), it.y, it.kind) }
    )

    fun steer(fraction: Float) {
        if (caught) return
        targetX = (fraction * 100f).coerceIn(10f, 90f)
        started = true
    }

    fun pause() {
        lastFrame = null
    }

    fun tick(frameNanos: Long) {
        val previous = lastFrame
        lastFrame = frameNanos
        if (previous == null || !started || caught) return

        var remaining = ((frameNanos - previous) / 1_000_000_000f).coerceIn(0f, 0.1f)
        while (remaining > 0.0001f && !caught) {
            val step = minOf(remaining, 0.02f)
            advance(step)
            remaining -= step
        }
    }

    private fun advance(step: Float) {
        time += step
        val speed = (31f + time * 0.85f).coerceAtMost(76f)
        val scroll = speed * step
        distance += scroll
        playerX += (targetX - playerX).coerceIn(-74f * step, 74f * step)
        chaserX += (playerX - chaserX) * (step * 4f).coerceAtMost(1f)
        if (time - hitAt > 1.65f) gap = (gap + step * 0.055f).coerceAtMost(1f)

        for (hazard in hazards) {
            hazard.y += scroll
            if (!hazard.hit && abs(hazard.y - PLAYER_Y) < 7f &&
                abs(hazard.x(time) - playerX) < hazard.kind.radius + 3f
            ) {
                hazard.hit = true
                if (!hitFlash) {
                    gap = (gap - 0.36f).coerceAtLeast(0f)
                    hitAt = time
                    lastHit = hazard.kind
                }
            }
        }
        hazards.removeAll { it.y > 174f }
        if (distance >= nextWave) {
            addWave()
            nextWave += random.nextFloat() * 9f + 36f
        }
    }

    private fun addWave() {
        val kind = ObstacleKind.entries.random(random)
        val center = random.nextFloat() * 58f + 21f
        hazards += Hazard(center, -11f, kind, random.nextFloat() * 6f)
        if (time > 9f && kind != ObstacleKind.SNOWBALL && random.nextBoolean()) {
            val otherSide = if (center < 50f) 83f else 17f
            hazards += Hazard(otherSide, -15f, ObstacleKind.STUMP, 0f)
        }
    }

    companion object {
        private const val PLAYER_Y = 124f
    }
}
