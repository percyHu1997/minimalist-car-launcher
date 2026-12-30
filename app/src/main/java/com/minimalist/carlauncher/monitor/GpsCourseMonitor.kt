package com.minimalist.carlauncher.monitor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/** 生命周期由锁屏可见性控制。坐标只用于兼容未上报 bearing 的车机。 */
class GpsCourseMonitor(
    private val context: Context,
    private val display: (Float?, Boolean) -> Unit
) : LocationListener {
    private val manager = context.getSystemService(LocationManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val course = Course()
    private var anchor: Location? = null
    private var listening = false
    private var lastFix = 0L
    private val expire = Runnable { markStale() }

    fun start() {
        if (listening || manager == null) return
        if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED) return
        try {
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper())
            listening = true
        } catch (_: SecurityException) {
            markStale()
        } catch (_: IllegalArgumentException) {
            // 部分车机未提供 GPS_PROVIDER。
            markStale()
        }
    }

    fun stop() {
        if (listening) {
            listening = false
            try {
                manager?.removeUpdates(this)
            } catch (_: SecurityException) {
                // 定位权限可能已被系统撤销。
            }
        }
        markStale()
    }

    private fun markStale() {
        handler.removeCallbacks(expire)
        anchor = null
        display(course.degrees, false)
    }

    override fun onLocationChanged(location: Location) {
        if (!listening) return
        val now = SystemClock.elapsedRealtime()
        val time = location.elapsedRealtimeNanos / 1_000_000L
        if (time <= lastFix || now - time !in 0L..4000L) return
        if (!location.hasAccuracy() || location.accuracy !in 0f..40f) return
        lastFix = time
        val speed = if (location.hasSpeed()) location.speed else null
        val bearing = if (location.hasBearing()) location.bearing else null
        val error = if (location.hasBearingAccuracy()) location.bearingAccuracyDegrees else null
        var accepted = course.accept(speed, bearing, error)
        val previous = anchor
        if (accepted || previous == null || (speed != null && speed < 5f / 3.6f)) {
            anchor = location
        } else if (speed == null || bearing == null) {
            val seconds = (location.elapsedRealtimeNanos - previous.elapsedRealtimeNanos) / 1e9f
            val distance = previous.distanceTo(location)
            // 缺少速度或航向时，位移必须明显大于两次定位的误差。
            if (seconds > 12f) {
                anchor = location
            } else if (seconds >= 1f && distance >= maxOf(12f, previous.accuracy + location.accuracy)) {
                accepted = course.accept(distance / seconds, previous.bearingTo(location), null)
                anchor = location
            }
        }
        // 低速、停车或航向不可靠时仅保留历史刻度，隐藏实时指针。
        display(course.degrees, accepted)
        handler.removeCallbacks(expire)
        handler.postDelayed(expire, 8000L - (now - time))
    }

    override fun onProviderDisabled(provider: String) = markStale()
    override fun onProviderEnabled(provider: String) {}
    @Deprecated("Android 10 兼容")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
}
