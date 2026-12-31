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

/** 生命周期由锁屏可见性控制。仅保留一组有效坐标，缓存不参与航向与速度计算。 */
class GpsCourseMonitor(
    private val context: Context,
    private val display: (Float?, Boolean) -> Unit,
    private val position: (Double, Double, Boolean, Boolean) -> Unit,
    private val stale: () -> Unit
) : LocationListener {
    private val cache by lazy { context.getSharedPreferences("last_gps_fix", Context.MODE_PRIVATE) }
    private val manager = context.getSystemService(LocationManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val course = Course()
    private val pulse = MotionPulse()
    private var anchor: Location? = null
    private var listening = false
    private var lastFix = 0L
    private val expire = Runnable { markStale() }

    fun start() {
        if (listening) return
        if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED) return
        // Restore before requesting updates, including when the GPS provider is off.
        val lon = Double.fromBits(cache.getLong("lon", Double.NaN.toBits()))
        val lat = Double.fromBits(cache.getLong("lat", Double.NaN.toBits()))
        if (valid(lon, lat)) position(lon, lat, false, true)
        if (manager == null) return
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
        markStale(showCached = false)
    }

    private fun markStale(showCached: Boolean = true) {
        handler.removeCallbacks(expire)
        anchor = null
        pulse.sample(null)
        if (showCached) stale()
        display(course.degrees, false)
    }

    private fun valid(lon: Double, lat: Double) =
        lon in -180.0..180.0 && lat in -90.0..90.0 && (lon != 0.0 || lat != 0.0)

    override fun onLocationChanged(location: Location) {
        if (!listening) return
        val now = SystemClock.elapsedRealtime()
        val time = location.elapsedRealtimeNanos / 1_000_000L
        if (time <= lastFix || now - time !in 0L..4000L) return
        if (!location.hasAccuracy() || location.accuracy !in 0f..40f) return
        val lon = location.longitude
        val lat = location.latitude
        if (!valid(lon, lat)) return
        // Commit the pair together. apply() updates memory immediately and queues disk IO.
        if (lon.toBits() != cache.getLong("lon", Long.MIN_VALUE) ||
            lat.toBits() != cache.getLong("lat", Long.MIN_VALUE)) {
            cache.edit().putLong("lon", lon.toBits()).putLong("lat", lat.toBits()).apply()
        }
        lastFix = time
        val speed = if (location.hasSpeed()) location.speed else null
        position(lon, lat, pulse.sample(speed), false)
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
