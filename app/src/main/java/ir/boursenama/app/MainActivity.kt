package ir.boursenama.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private val screenBackground = Color.rgb(12, 18, 27)
    private val surface = Color.rgb(25, 34, 47)
    private val border = Color.rgb(48, 62, 80)
    private val accent = Color.rgb(55, 145, 210)
    private val muted = Color.rgb(157, 171, 188)
    private val primary = Color.rgb(240, 244, 249)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = screenBackground
        window.navigationBarColor = screenBackground
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(screenBackground)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        content.addView(text("بورس‌نما", 28, primary, true))
        content.addView(text("نمای بازار سرمایه ایران", 14, muted, false).apply {
            setPadding(0, dp(5), 0, dp(20))
        })

        content.addView(sectionTitle("نمای کلی بازار"))
        val marketGrid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        marketGrid.addView(metricRow("شاخص کل", "—", "شاخص هم‌وزن", "—"))
        marketGrid.addView(metricRow("ارزش معاملات", "—", "حجم معاملات", "—"))
        content.addView(marketGrid)

        content.addView(sectionTitle("وضعیت بازار"))
        content.addView(infoCard(
            "داده زنده هنوز متصل نشده است",
            "پس از اتصال منبع معتبر بازار، شاخص‌ها و اطلاعات معاملات در این بخش نمایش داده می‌شوند."
        ))

        content.addView(sectionTitle("دسترسی سریع"))
        content.addView(infoCard("نمادها و دیده‌بان", "جست‌وجو و پیگیری نمادهای بورس و فرابورس"))
        content.addView(infoCard("صندوق‌های سرمایه‌گذاری", "بررسی صندوق‌ها، قیمت و خالص ارزش دارایی‌ها"))
        content.addView(infoCard("اطلاعیه‌های کدال", "دسترسی به اطلاعیه‌ها و گزارش‌های شرکت‌ها"))

        content.addView(text(
            "نسخه آغازین • اطلاعات نمایشی تا زمان اتصال منبع داده",
            11,
            muted,
            false
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        })

        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(bottomBar())
        setContentView(root)
    }

    private fun sectionTitle(title: String): TextView =
        text(title, 18, primary, true).apply {
            setPadding(0, dp(18), 0, dp(10))
        }

    private fun metricRow(
        title1: String, value1: String,
        title2: String, value2: String
    ): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        row.addView(metricCard(title1, value1), LinearLayout.LayoutParams(0, dp(94), 1f).apply {
            marginEnd = dp(6)
            bottomMargin = dp(8)
        })
        row.addView(metricCard(title2, value2), LinearLayout.LayoutParams(0, dp(94), 1f).apply {
            marginStart = dp(6)
            bottomMargin = dp(8)
        })
        return row
    }

    private fun metricCard(title: String, value: String): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            screenBackground = rounded(surface, dp(14), border)
        }
        card.addView(text(title, 13, muted, false))
        card.addView(text(value, 23, primary, true).apply {
            setPadding(0, dp(7), 0, 0)
        })
        return card
    }

    private fun infoCard(title: String, description: String): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            screenBackground = rounded(surface, dp(14), border)
        }
        card.addView(text(title, 15, primary, true))
        card.addView(text(description, 12, muted, false).apply {
            setPadding(0, dp(7), 0, 0)
        })
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
        return card.also { it.layoutParams = params }
    }

    private fun bottomBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(12), dp(8), dp(12))
            setBackgroundColor(surface)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        listOf("بازار", "نمادها", "صندوق‌ها", "تنظیمات").forEachIndexed { index, label ->
            val item = text(label, 12, if (index == 0) accent else muted, index == 0)
            item.gravity = Gravity.CENTER
            bar.addView(item, LinearLayout.LayoutParams(0, dp(34), 1f))
        }
        return bar
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
            textDirection = View.TEXT_DIRECTION_RTL
        }

    private fun rounded(color: Int, radius: Int, stroke: Int) =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
            setStroke(dp(1), stroke)
        }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
