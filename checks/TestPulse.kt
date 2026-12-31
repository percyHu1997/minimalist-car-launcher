import com.minimalist.carlauncher.monitor.MotionPulse

fun main() {
    val pulse = MotionPulse()
    val samples = listOf(
        0 to false, 32 to false, 39 to false, 40 to true, 55 to true, 35 to true,
        30 to true, 29 to false, 39 to false, 50 to true
    )
    for ((kmh, expected) in samples) check(pulse.sample(kmh / 3.6f) == expected)
    check(!pulse.sample(null))
    check(!pulse.sample(35 / 3.6f))
    check(!pulse.sample(Float.NaN))
    check(MotionPulse.PERIOD_MS == 5000L)
    check(MotionPulse.alpha(MotionPulse.strength(0)) == 255)
    check(MotionPulse.alpha(MotionPulse.strength(2500)) == 140)
    check(MotionPulse.radius(MotionPulse.strength(0)) == 28f)
    check(MotionPulse.radius(MotionPulse.strength(2500)) == 20f)
    for (ms in 0L..5000L) {
        val now = MotionPulse.strength(ms)
        check(now in 0f..1f && now == MotionPulse.strength(ms + 5000L))
        val next = MotionPulse.strength(ms + 1)
        if (ms < 2500L) check(next <= now)
        else if (ms < 5000L) check(next >= now)
    }
    println("Pulse thresholds, hysteresis, signal loss, opacity, radius and 5 s cycle passed")
}
