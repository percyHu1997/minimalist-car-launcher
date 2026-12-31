package com.minimalist.carlauncher.roads

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import java.io.InputStream
import kotlin.math.min
import kotlin.math.roundToInt

/** Render once per frame, off the UI thread. All vignettes are baked into this bitmap. */
object RoadRenderer {
    // Secondary, provincial, arterial, elevated/express and motorway.
    // Retain expressways and motorways. Dim the other classes by 30%, 20%, 10%.
    private val colors = intArrayOf(
        0xff161b21.toInt(), 0xff1e242c.toInt(),
        0xff252b35.toInt(), 0xff333a45.toInt(), 0xff333a45.toInt()
    )
    private val widths = floatArrayOf(.76f, 1.05f, 1.32f, 1.95f, 2.15f)

    fun render(stream: InputStream, width: Int, height: Int): Bitmap {
        val factor = min(1f, min(1280f / width, 768f / height))
        val w = (width * factor).roundToInt().coerceAtLeast(1)
        val h = (height * factor).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.save()
        val unit = min(w / 1280f, h / 720f)
        canvas.translate(w * .5f - 640 * unit, h * .5f - 360 * unit)
        canvas.scale(unit,unit)
        val path = Path()
        readRoads(stream, object : Strokes {
            override fun point(first: Boolean, x: Float, y: Float) {
                if (first) path.moveTo(x, y) else path.lineTo(x, y)
            }
            override fun finish(level: Int) {
                paint.color = colors[level]
                paint.strokeWidth = widths[level] * 1.08f
                canvas.drawPath(path, paint)
                path.rewind()
            }
        })
        canvas.restore()
        paint.style = Paint.Style.FILL
        val clamp = Shader.TileMode.CLAMP
        fun shade(cx: Float, cy: Float, rx: Float, ry: Float, vararg alpha: Int) {
            canvas.save()
            canvas.translate(cx, cy)
            canvas.scale(rx, ry)
            paint.shader = RadialGradient(0f, 0f, 1f, IntArray(alpha.size) { alpha[it] shl 24 },
                floatArrayOf(0f,.38f,.58f,.8f,1f), clamp)
            canvas.drawRect(-cx/rx, -cy/ry, (w-cx)/rx, (h-cy)/ry, paint)
            canvas.restore()
        }
        shade(w/2f,h/2f,w*.6172f,h*.6417f,0,0,15,107,255)
        fun edge(x: Float, y: Float, x2: Float, y2: Float) {
            paint.shader = LinearGradient(x,y,x2,y2,intArrayOf(Color.BLACK,0x61000000,0),
                floatArrayOf(0f,.42f,1f),clamp)
            canvas.drawPaint(paint)
        }
        edge(0f,0f,w*.078f,0f)
        edge(w.toFloat(),0f,w*.922f,0f)
        edge(0f,0f,0f,h*.111f)
        edge(0f,h.toFloat(),0f,h*.889f)
        val u = h / 720f
        shade(w*.25f,h*.5f,333*u,265*u,130,124,104,48,0)
        shade(w*.25f+253*u,398*u,89*u,72*u,140,129,100,42,0)
        shade(w*.25f,524*u,263*u,66*u,133,126,97,40,0)
        shade(w*.25f,585*u,220*u,46*u,149,134,102,41,0)
        shade(w*.75f,h*.5f,286*u,287*u,140,135,119,69,0)
        bitmap.prepareToDraw()
        return bitmap
    }
}
