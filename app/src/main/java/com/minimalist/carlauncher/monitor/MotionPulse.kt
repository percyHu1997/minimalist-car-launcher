package com.minimalist.carlauncher.monitor

import kotlin.math.cos
import kotlin.math.roundToInt

/** Hysteresis prevents stop/go traffic and small GNSS speed errors from toggling the glow. */
class MotionPulse {
    companion object {
        const val PERIOD_MS = 5000L
        const val REST_RADIUS = 24f

        // Compute one smooth envelope per draw. No frame objects or regenerated gradients.
        fun strength(elapsedMs: Long): Float =
            (0.5 + 0.5 * cos((elapsedMs % PERIOD_MS) * 2.0 * Math.PI / PERIOD_MS)).toFloat()

        fun radius(strength: Float) = 20f + 8f * strength
        fun alpha(strength: Float) = 140 + (115f * strength).roundToInt()
    }

    private var movingFast = false

    fun sample(metresPerSecond: Float?): Boolean {
        movingFast = when {
            metresPerSecond == null || !metresPerSecond.isFinite() -> false
            movingFast -> metresPerSecond >= 30f / 3.6f
            else -> metresPerSecond >= 40f / 3.6f
        }
        return movingFast
    }
}
