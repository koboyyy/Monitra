package com.example.monitra

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.min

class RadarChartView(c: Context, a: AttributeSet?) : View(c, a) {

    // urutan: atas, kanan, bawah, kiri
    var values = floatArrayOf(0f, 0f, 0f, 0f)
        set(value) {
            field = value
            invalidate()
        }
    private val labels = listOf(
        listOf("Ibadah Harian (30%)"),
        listOf("Kehadiran", "(25%)"),
        listOf("Tahfidz (20%)"),
        listOf("Kedisiplinan", "(25%)")
    )
    private val green = ContextCompat.getColor(c, R.color.green_primary)
    private val d = resources.displayMetrics.density

    private val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Color.parseColor("#DDE3DF"); strokeWidth = d
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = green; alpha = 50 }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = green; strokeWidth = 2 * d
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = green }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(c, R.color.text_dark)
        textSize = 12 * d
        typeface = Typeface.DEFAULT_BOLD
    }

    private fun poly(cx: Float, cy: Float, r: FloatArray) = Path().apply {
        val p = listOf(cx to cy - r[0], cx + r[1] to cy, cx to cy + r[2], cx - r[3] to cy)
        moveTo(p[0].first, p[0].second)
        for (i in 1..3) lineTo(p[i].first, p[i].second)
        close()
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width * 0.25f, height / 2f - 40 * d)

        for (f in listOf(0.33f, 0.66f, 1f)) canvas.drawPath(poly(cx, cy, FloatArray(4) { r * f }), grid)
        canvas.drawLine(cx, cy - r, cx, cy + r, grid)
        canvas.drawLine(cx - r, cy, cx + r, cy, grid)

        val rv = FloatArray(4) { values[it] / 100f * r }
        val path = poly(cx, cy, rv)
        canvas.drawPath(path, fill)
        canvas.drawPath(path, line)
        val pts = listOf(cx to cy - rv[0], cx + rv[1] to cy, cx to cy + rv[2], cx - rv[3] to cy)
        pts.forEach { canvas.drawCircle(it.first, it.second, 4 * d, dot) }

        // label
        text.textAlign = Paint.Align.CENTER
        canvas.drawText(labels[0][0], cx, cy - r - 14 * d, text)
        canvas.drawText(labels[2][0], cx, cy + r + 24 * d, text)
        text.textAlign = Paint.Align.LEFT
        labels[1].forEachIndexed { i, s -> canvas.drawText(s, cx + r + 10 * d, cy - 2 * d + i * 15 * d, text) }
        text.textAlign = Paint.Align.RIGHT
        labels[3].forEachIndexed { i, s -> canvas.drawText(s, cx - r - 10 * d, cy - 2 * d + i * 15 * d, text) }
    }
}