package ir.boursenama.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.max
import kotlin.math.min

class MarketHistoryChartView(
    context: Context,
    private val values: List<Float>
) : View(context) {

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(55, 190, 145)
        strokeWidth = dp(2f)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(55, 68, 84)
        strokeWidth = dp(1f)
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(55, 190, 145)
        style = Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val left = dp(8f)
        val right = width - dp(8f)
        val top = dp(14f)
        val bottom = height - dp(14f)
        if (right <= left || bottom <= top) return

        for (i in 0..3) {
            val y = top + (bottom - top) * i / 3f
            canvas.drawLine(left, y, right, y, gridPaint)
        }
        if (values.isEmpty()) return

        val minValue = values.minOrNull() ?: 0f
        val maxValue = values.maxOrNull() ?: minValue
        val range = max(1f, maxValue - minValue)
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = if (values.size == 1) (left + right) / 2f
                else left + (right - left) * index / (values.size - 1).toFloat()
            val y = bottom - ((value - minValue) / range) * (bottom - top)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            if (values.size == 1 || index == values.lastIndex) {
                canvas.drawCircle(x, y, dp(4f), dotPaint)
            }
        }
        canvas.drawPath(path, linePaint)
    }

    private fun dp(value: Float): Float =
        value * resources.displayMetrics.density
}
