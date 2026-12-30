package com.minimalist.carlauncher.monitor

/** GPS 航迹角，单位为从真北顺时针的度数。停车时保留最后一次有效值。 */
class Course {
    var degrees: Float? = null
        private set

    fun accept(speedMps: Float?, bearing: Float?, uncertainty: Float?): Boolean {
        if (speedMps == null || !speedMps.isFinite() || speedMps < 5f / 3.6f) return false
        if (bearing == null || !bearing.isFinite()) return false
        if (uncertainty != null && uncertainty !in 0f..30f) return false
        degrees = (bearing % 360f + 360f) % 360f
        return true
    }

    companion object {
        fun delta(from: Float, to: Float) = ((to - from) % 360f + 540f) % 360f - 180f
        fun sector(degrees: Float) = ((degrees + 22.5f) / 45f).toInt() % 8
    }
}
