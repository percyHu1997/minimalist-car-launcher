import com.minimalist.carlauncher.monitor.Course

fun main() {
    val c = Course()
    check(c.degrees == null)
    check(!c.accept(null, 12f, null))
    check(!c.accept(9f, null, null))
    check(!c.accept(9f, Float.NaN, 1f))
    check(!c.accept(Float.NaN, 33f, null))
    check(c.accept(5f / 3.6f, 45f, 10f))
    check(!c.accept(1.38f, 96f, null))
    check(!c.accept(2f, 190f, 31f))
    check(c.degrees == 45f)
    check(c.accept(20f, -1f, null))
    check(c.degrees == 359f)
    check(Course.delta(359f, 1f) == 2f)
    check(Course.delta(1f, 359f) == -2f)
    check(Course.sector(337.5f) == 0)
    check(Course.sector(22.5f) == 1)
    for (a in 0..359) {
        check(Course.sector(a.toFloat()) == ((a + 22) / 45) % 8)
        for (b in 0..359) {
            val delta = Course.delta(a.toFloat(), b.toFloat())
            check(delta in -180f..180f)
            check((a + delta + 360) % 360 == b.toFloat())
        }
    }
    println("OK: cold start, low speed, poor bearing, 8 sectors, 129600 angle pairs")
}
