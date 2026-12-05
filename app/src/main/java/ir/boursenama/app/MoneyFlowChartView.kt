package ir.boursenama.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.math.abs
import kotlin.math.max

class MoneyFlowChartView(
    context: Context,
    private val points: List<Pair<String, Float>>
) : View(context) {

    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(75, 88, 104)
        strokeWidth = dp(1f)
    }
    private val positivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(42, 170, 125)
        style = Paint.Style.FILL
    }
    private val negativePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(210, 82, 91)
        style = Paint.Style.FILL
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(145, 158, 174)
        textSize = dp(9f)
        textAlign = Paint.Align.CENTER
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val left = dp(8f)
        val right = width - dp(8f)
        val top = dp(12f)
        val bottom = height - dp(24f)
        if (right <= left || bottom <= top) return

        val zeroY = (top + bottom) / 2f
        canvas.drawLine(left, zeroY, right, zeroY, axisPaint)
        if (points.isEmpty()) return

        val maxAbs = max(1f, points.maxOf { abs(it.second) })
        val slot = (right - left) / points.size.toFloat()
        val barWidth = (slot * 0.58f).coerceAtLeast(dp(3f))
        points.forEachIndexed { index, point ->
            val x = left + slot * (index + 0.5f)
            val barHeight = (abs(point.second) / maxAbs) * ((bottom - top) / 2f - dp(3f))
            val paint = when {
                point.second > 0f -> positivePaint
                point.second < 0f -> negativePaint
                else -> axisPaint
            }
            if (point.second >= 0f) {
                canvas.drawRect(x - barWidth / 2f, zeroY - barHeight,
                    x + barWidth / 2f, zeroY, paint)
            } else {
                canvas.drawRect(x - barWidth / 2f, zeroY,
                    x + barWidth / 2f, zeroY + barHeight, paint)
            }
            if (points.size <= 10 || index == 0 || index == points.lastIndex) {
                val date = point.first.takeLast(5)
                canvas.drawText(date, x, height - dp(7f), labelPaint)
            }
        }
    }

    private fun dp(value: Float): Float =
        value * resources.displayMetrics.density
}
