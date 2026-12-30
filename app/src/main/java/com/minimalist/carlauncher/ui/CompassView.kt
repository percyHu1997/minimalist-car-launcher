package com.minimalist.carlauncher.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import com.minimalist.carlauncher.R
import com.minimalist.carlauncher.monitor.Course
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class CompassView(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val labels = arrayOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")
    private val logo = requireNotNull(context.getDrawable(R.drawable.ic_mercedes_logo)).apply {
        setBounds(-140, -140, 140, 140)
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val pointer = Path().apply {
        moveTo(-8f, -244f)
        lineTo(8f, -244f)
        lineTo(0f, -231f)
        close()
    }
    private var angle = 0f
    private var target: Float? = null
    private var fresh = false
    private val rotationAnimation = ValueAnimator().apply {
        duration = 450
        addUpdateListener {
            angle = it.animatedValue as Float
            invalidate()
        }
    }

    fun display(degrees: Float?, live: Boolean) {
        if (degrees == target && live == fresh) return
        val animate = fresh && live && target != null && degrees != null
        rotationAnimation.cancel()
        target = degrees
        fresh = live
        val direction = degrees?.let { labels[Course.sector(it)] }
        contentDescription = when {
            direction == null -> "等待 GPS 航向"
            !live -> "最近航向，$direction"
            else -> "行驶方向，$direction"
        }
        if (animate && degrees != null) {
            val start = (angle % 360f + 360f) % 360f
            rotationAnimation.setFloatValues(start, start + Course.delta(start, degrees))
            rotationAnimation.start()
        } else {
            angle = degrees ?: 0f
        }
        invalidate()
    }

    override fun onDetachedFromWindow() {
        rotationAnimation.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        val scale = min(height / 720f, width / 520f)
        canvas.scale(scale, scale)
        logo.draw(canvas)
        val known = target != null
        paint.color = Color.WHITE
        canvas.save()
        canvas.rotate(-angle)
        for (tick in 0 until 72) {
            val major = tick % 9 == 0
            val medium = tick % 3 == 0
            val brightness = if (major) 240 else if (medium) 168 else 100
            paint.alpha = if (fresh && known) brightness else brightness / 3
            paint.strokeWidth = if (major) 2.4f else 1.5f
            canvas.drawLine(0f, -158f, 0f, if (major) -175f else if (medium) -170f else -165f, paint)
            canvas.rotate(5f)
        }
        canvas.restore()
        // 方位文字只移动位置，不随刻度倾斜。
        if (known) {
            val current = Course.sector((angle % 360f + 360f) % 360f)
            for (i in labels.indices) {
                val radians = Math.toRadians(i * 45.0 - angle)
                val cardinal = i % 2 == 0
                val selected = i == current && fresh
                paint.textSize = if (selected) 25f else if (cardinal) 23f else 18f
                paint.alpha = if (!fresh) 85 else if (selected) 255 else if (cardinal) 214 else 153
                val x = 204f * sin(radians).toFloat()
                val y = -204f * cos(radians).toFloat()
                canvas.drawText(labels[i], x, y - (paint.ascent() + paint.descent()) / 2, paint)
            }
        }
        if (fresh && known) {
            paint.alpha = 255
            canvas.drawPath(pointer, paint)
        } else {
            paint.alpha = 150
            paint.textSize = 26f
            canvas.drawText("--", 0f, -230f, paint)
        }
        canvas.restore()
    }
}
