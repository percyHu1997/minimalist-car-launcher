package android.os
object SystemClock {
    var time = 10000L
    fun elapsedRealtime() = time
}
object Looper { fun getMainLooper() = Looper }
class Bundle
class Handler(looper:Looper) {
    fun postDelayed(job:Runnable,duration:Long) { tasks[job] = SystemClock.time + duration }
    fun removeCallbacks(job:Runnable) { tasks.remove(job) }
    companion object {
        val tasks = mutableMapOf<Runnable,Long>()
        fun advance(ms:Long) {
            SystemClock.time += ms
            tasks.filter { it.value <= SystemClock.time }.keys.forEach { tasks.remove(it); it.run() }
        }
    }
}
