package com.example.monitra

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat

class TrendChartView(c: Context, a: AttributeSet?) : View(c, a) {

    var values = floatArrayOf(0f, 0f)
        set(value) {
            field = value
            invalidate()
        }
    private val d = resources.displayMetrics.density
    private val green = ContextCompat.getColor(c, R.color.green_primary)
    private val dark = ContextCompat.getColor(c, R.color.text_dark)
    private val grey = ContextCompat.getColor(c, R.color.text_grey)

    private val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Color.parseColor("#DDE3DF"); strokeWidth = d
        pathEffect = DashPathEffect(floatArrayOf(6 * d, 6 * d), 0f)
    }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = green; strokeWidth = 2.5f * d
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = green; strokeWidth = 2 * d
    }
    private val solid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = green }
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12 * d }

    override fun onDraw(canvas: Canvas) {
        if (values.isEmpty()) return

        val left = 48 * d; val right = width - 30 * d
        val top = 28 * d; val bottom = height - 34 * d

        val rawMin = values.minOrNull() ?: 0f
        val rawMax = values.maxOrNull() ?: 100f
        val minY = (((rawMin - 10f).coerceAtLeast(0f)) / 10f).toInt() * 10f
        val maxY = ((((rawMax + 10f).coerceAtMost(100f)) + 9f) / 10f).toInt() * 10f
        val span = (maxY - minY).coerceAtLeast(20f)
        val midY = minY + span / 2f

        fun y(v: Float): Float {
            val clamped = v.coerceIn(minY, maxY)
            return bottom - (clamped - minY) / span * (bottom - top)
        }

        txt.typeface = Typeface.DEFAULT; txt.color = grey; txt.textAlign = Paint.Align.RIGHT
        for (v in listOf(minY, midY, maxY)) {
            canvas.drawLine(left, y(v), right, y(v), grid)
            canvas.drawText("${v.toInt()}", left - 10 * d, y(v) + 4 * d, txt)
        }

        val count = values.size.coerceAtLeast(2)
        val step = (right - left) / (count - 1)
        val xs = FloatArray(values.size) { left + 10 * d + it * (step - 3 * d) }
        val path = Path()
        values.forEachIndexed { i, v ->
            if (i == 0) path.moveTo(xs[i], y(v)) else path.lineTo(xs[i], y(v))
        }
        canvas.drawPath(path, line)

        values.forEachIndexed { i, v ->
            val last = i == values.lastIndex
            canvas.drawCircle(xs[i], y(v), 5 * d, if (last) solid else white)
            if (!last) canvas.drawCircle(xs[i], y(v), 5 * d, ring)

            txt.textAlign = Paint.Align.CENTER
            txt.typeface = Typeface.DEFAULT_BOLD
            txt.color = if (last) green else dark
            canvas.drawText(v.toInt().toString(), xs[i], y(v) - 12 * d, txt)

            txt.typeface = if (last) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            txt.color = if (last) green else grey
            canvas.drawText("Mgg ${i + 1}", xs[i], height - 8 * d, txt)
        }
    }
}