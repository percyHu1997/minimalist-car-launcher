package com.minimalist.carlauncher.timer

import android.os.Handler
import android.os.Looper

/**
 * 主线程 30 秒无操作倒计时。
 * 所有操作都是 removeCallbacks + postDelayed，不持有 Activity 引用以外的对象，也不产生后台线程。
 */
class InactivityTimer(
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
    private val onTimeout: () -> Unit
) {

    private val handler = Handler(Looper.getMainLooper())

    private val timeoutRunnable = Runnable {
        isRunning = false
        onTimeout()
    }

    var isRunning: Boolean = false
        private set

    /** 启动（或重新启动）计时，重复调用等价于 reset */
    fun start() {
        handler.removeCallbacks(timeoutRunnable)
        handler.postDelayed(timeoutRunnable, timeoutMillis)
        isRunning = true
    }

    /** 任意触摸后重置计时 */
    fun reset() {
        start()
    }

    /** 进入后台、切到锁屏页或启动第三方应用时立即停止 */
    fun stop() {
        handler.removeCallbacks(timeoutRunnable)
        isRunning = false
    }

    companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 30_000L
    }
}
