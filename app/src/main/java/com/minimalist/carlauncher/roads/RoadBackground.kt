package com.minimalist.carlauncher.roads

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Process
import android.os.SystemClock
import android.util.AttributeSet
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.util.TypedValue
import android.view.Gravity
import java.util.concurrent.Executors
import com.minimalist.carlauncher.monitor.MotionPulse
import kotlin.math.min

/** Two separate display lists: immutable map and a small marker. Neither intercepts touch. */
class RoadBackground(context: Context, attrs: AttributeSet) : FrameLayout(context, attrs) {
    private val map = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_XY }
    private val dot = LocationDot(context)
    private val locality = TextView(context).apply {
        gravity = Gravity.CENTER
        maxLines = 1
        includeFontPadding = false
        letterSpacing = .04f
        setTextColor(0xffa8afba.toInt())
    }
    private var session: Session? = null
    private var last: Fix? = null
    private data class Fix(val lon: Double, val lat: Double, val pulse: Boolean, val cached: Boolean)

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        addView(map, LayoutParams(-1, -1))
        addView(dot, LayoutParams(60, 60))
        addView(locality)
        dot.visibility = INVISIBLE
    }

    fun fix(lon: Double, lat: Double, pulse: Boolean, cached: Boolean) {
        if (!lon.isFinite() || !lat.isFinite()) return
        // A restored position must never delay the first live city or county match.
        val immediate = cached || last?.cached == true
        last = Fix(lon, lat, pulse, cached)
        dot.alpha = if (cached) .60f else 1f
        dot.pulse(pulse && !cached)
        if (width <= 0 || height <= 0) return
        val s = session ?: Session(width, height).also { session = it }
        s.update(lon, lat, immediate)
    }

    fun stale() {
        val point = last ?: return
        if (!point.cached) fix(point.lon, point.lat, false, true)
    }

    fun stop() {
        session?.worker?.shutdownNow()
        session = null
        last = null
        locality.text = ""
        dot.pulse(false)
        dot.visibility = INVISIBLE
        map.setImageDrawable(null)
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w,h,oldw,oldh)
        val recent = last
        stop()
        val size = (60f * h / 720).toInt().coerceAtLeast(2)
        dot.layoutParams = LayoutParams(size,size)
        locality.layoutParams = LayoutParams(w/2, (h * 50f / 720).toInt()).apply {
            topMargin = (h * 560f / 720).toInt()
        }
        if (h > 0) locality.setAutoSizeTextTypeUniformWithConfiguration(
            (h * 11f / 720).toInt().coerceAtLeast(1),
            (h * 25f / 720).toInt().coerceAtLeast(2), 1, TypedValue.COMPLEX_UNIT_PX
        )
        if (recent != null) fix(recent.lon,recent.lat,recent.pulse,recent.cached)
    }

    private fun marker(frame: MapFrame?) {
        val point = last
        if (point == null || frame == null || !frame.contains(point.lon,point.lat)) {
            dot.visibility = INVISIBLE
            return
        }
        val scale = min(width / 1280f, height / 720f)
        val radius = dot.layoutParams.width * .5f
        dot.translationX = width*.5f + (frame.x(point.lon)-640f)*scale - radius
        dot.translationY = height*.5f + (frame.y(point.lat)-360f)*scale - radius
        dot.visibility = VISIBLE
    }

    /** Only the worker reads the index and decodes the selected asset. No retained route. */
    private inner class Session(val w: Int,val h: Int) {
        val worker = Executors.newSingleThreadExecutor { job ->
            Thread({
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                job.run()
            }, "RoadMap")
        }
        private val selector by lazy { FrameSelector(Atlas { context.assets.open(it) }) }
        private var loaded: MapFrame? = null
        private var failed = false

        fun update(lon: Double, lat: Double, immediate: Boolean) {
            worker.execute {
                if (failed) return@execute
                try {
                    val frame = selector.select(lon,lat,immediate)
                    val place = selector.label
                    val changed = frame != loaded
                    val image: Bitmap? = if (frame != null && changed) {
                        context.assets.open(frame.asset).use { RoadRenderer.render(it,w,h) }
                    } else null
                    loaded = frame
                    post {
                        if (session === this@Session) {
                            if (changed) map.setImageBitmap(image)
                            if (last != null && locality.text != place) locality.text = place
                            marker(frame)
                        }
                    }
                } catch (_: InterruptedException) {
                    // Lock screen was dismissed during decoding.
                } catch (e: Exception) {
                    failed = true
                    Log.w("RoadMap", "Map unavailable", e)
                    post {
                        if (session === this@Session) {
                            map.setImageDrawable(null)
                            locality.text = ""
                            dot.visibility = INVISIBLE
                        }
                    }
                }
            }
        }
    }
}

private class LocationDot(context: Context) : View(context) {
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f,0f,MotionPulse.REST_RADIUS,
            intArrayOf(0xfff2fcff.toInt(),0xe8ccebff.toInt(),0x6997d2ff,0x1c70b5ff,0x0069adff),
            floatArrayOf(0f,.14f,.32f,.62f,1f), Shader.TileMode.CLAMP)
    }
    private var started: Long? = null

    fun pulse(on: Boolean) {
        if ((started != null) == on) return
        started = if (on) SystemClock.uptimeMillis() else null
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val r = width / 2f
        canvas.translate(r,r)
        canvas.scale(r/30,r/30)
        val since = started
        // Scale only the halo. The white center and the cached marker remain steady.
        canvas.save()
        if (since != null) {
            val strength = MotionPulse.strength(SystemClock.uptimeMillis() - since)
            val scale = MotionPulse.radius(strength) / MotionPulse.REST_RADIUS
            canvas.scale(scale,scale)
            glow.alpha = MotionPulse.alpha(strength)
        } else {
            glow.alpha = 255
        }
        canvas.drawCircle(0f,0f,MotionPulse.REST_RADIUS,glow)
        canvas.restore()
        canvas.drawCircle(0f,0f,3.45f,white)
        if (since != null && isShown) postInvalidateDelayed(83L)
    }
}
