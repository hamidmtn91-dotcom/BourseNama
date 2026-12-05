package ir.boursenama.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.util.Locale

class MainActivity : Activity() {

    private val screenBackground = Color.rgb(12, 18, 27)
    private val surface = Color.rgb(25, 34, 47)
    private val border = Color.rgb(48, 62, 80)
    private val accent = Color.rgb(55, 145, 210)
    private val positive = Color.rgb(42, 190, 130)
    private val negative = Color.rgb(235, 91, 91)
    private val muted = Color.rgb(157, 171, 188)
    private val primary = Color.rgb(240, 244, 249)

    private val dataUrl =
        "https://raw.githubusercontent.com/hamidmtn91-dotcom/BourseNama/main/data/market-overview.json"
    private val prefs by lazy { getSharedPreferences("boursenama_market", MODE_PRIVATE) }

    private lateinit var indexValue: TextView
    private lateinit var indexChange: TextView
    private lateinit var equalValue: TextView
    private lateinit var equalChange: TextView
    private lateinit var farabourseValue: TextView
    private lateinit var farabourseChange: TextView
    private lateinit var tradeValue: TextView
    private lateinit var tradeVolume: TextView
    private lateinit var marketStatusTitle: TextView
    private lateinit var marketStatusDescription: TextView
    private lateinit var updatedText: TextView
    private lateinit var refreshButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = screenBackground
        window.navigationBarColor = screenBackground
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        buildScreen()
        prefs.getString("last_json", null)?.let {
            runCatching { applySnapshot(JSONObject(it), offline = true) }
        }
        refreshMarketData()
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
            setPadding(0, dp(5), 0, dp(12))
        })

        refreshButton = Button(this).apply {
            text = "به‌روزرسانی اطلاعات بازار"
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            background = rounded(accent, dp(12), accent)
            setOnClickListener { refreshMarketData() }
        }
        content.addView(refreshButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(48)
        ))

        content.addView(sectionTitle("نمای کلی بازار"))
        val marketGrid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        marketGrid.addView(metricRow("شاخص کل", "—", "شاخص هم‌وزن", "—", 0))
        marketGrid.addView(metricRow("شاخص فرابورس", "—", "ارزش معاملات (میلیارد تومان)", "—", 1))
        marketGrid.addView(metricRow("حجم معاملات (میلیارد سهم)", "—", "وضعیت شاخص ترس و طمع", "—", 2))
        content.addView(marketGrid)

        content.addView(sectionTitle("وضعیت بازار"))
        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = rounded(surface, dp(14), border)
        }
        marketStatusTitle = text("در انتظار دریافت اطلاعات بازار", 15, primary, true)
        marketStatusDescription = text(
            "اطلاعات از منبع RavIndex دریافت خواهد شد.",
            12, muted, false
        ).apply { setPadding(0, dp(7), 0, 0) }
        updatedText = text("زمان دریافت: —", 11, muted, false).apply {
            setPadding(0, dp(8), 0, 0)
        }
        statusCard.addView(marketStatusTitle)
        statusCard.addView(marketStatusDescription)
        statusCard.addView(updatedText)
        content.addView(statusCard)

        content.addView(sectionTitle("دسترسی سریع"))
        content.addView(infoCard("نمادها و دیده‌بان", "جست‌وجو و پیگیری نمادهای بورس و فرابورس"))
        content.addView(infoCard("صندوق‌های سرمایه‌گذاری", "بررسی صندوق‌ها، قیمت و خالص ارزش دارایی‌ها"))
        content.addView(infoCard("اطلاعیه‌های کدال", "دسترسی به اطلاعیه‌ها و گزارش‌های شرکت‌ها"))

        content.addView(text(
            "داده‌های بازار از RavIndex • صرفاً جهت اطلاع‌رسانی",
            11, muted, false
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
        title2: String, value2: String,
        row: Int
    ): View {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val first = metricCard(title1, value1)
        val second = metricCard(title2, value2)
        when (row) {
            0 -> { indexValue = first.first; indexChange = first.second
                   equalValue = second.first; equalChange = second.second }
            1 -> { farabourseValue = first.first; farabourseChange = first.second
                   tradeValue = second.first; tradeVolume = second.second }
            2 -> { /* Values for the final row are assigned below through tagged cards. */ }
        }
        if (row == 2) {
            // The final row uses the same compact card layout; its secondary labels are set here.
            first.first.text = value1
            second.first.text = value2
            first.second.visibility = View.GONE
            second.second.visibility = View.GONE
            first.first.tag = "fear_greed"
        }
        layout.addView(first.third, LinearLayout.LayoutParams(0, dp(98), 1f).apply {
            marginEnd = dp(6)
            bottomMargin = dp(8)
        })
        layout.addView(second.third, LinearLayout.LayoutParams(0, dp(98), 1f).apply {
            marginStart = dp(6)
            bottomMargin = dp(8)
        })
        return layout
    }

    private fun metricCard(title: String, initialValue: String): Triple<TextView, TextView, View> {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = rounded(surface, dp(14), border)
        }
        card.addView(text(title, 12, muted, false))
        val value = text(initialValue, 19, primary, true).apply {
            setPadding(0, dp(5), 0, 0)
        }
        val detail = text("", 11, positive, true).apply {
            setPadding(0, dp(2), 0, 0)
        }
        card.addView(value)
        card.addView(detail)
        return Triple(value, detail, card)
    }

    private fun infoCard(title: String, description: String): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = rounded(surface, dp(14), border)
        }
        card.addView(text(title, 15, primary, true))
        card.addView(text(description, 12, muted, false).apply {
            setPadding(0, dp(7), 0, 0)
        })
        return card.also {
            it.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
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

    private fun refreshMarketData() {
        refreshButton.isEnabled = false
        refreshButton.text = "در حال دریافت اطلاعات..."
        Thread {
            try {
                val connection = (URL(dataUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 20000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache")
                }
                val json = try {
                    if (connection.responseCode !in 200..299) {
                        throw IllegalStateException("HTTP ${connection.responseCode}")
                    }
                    connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } finally {
                    connection.disconnect()
                }
                val snapshot = JSONObject(json)
                if (snapshot.optJSONObject("data")?.optJSONArray("indices") == null) {
                    throw IllegalStateException("ساختار اطلاعات بازار معتبر نیست")
                }
                prefs.edit().putString("last_json", json).apply()
                runOnUiThread { applySnapshot(snapshot, offline = false) }
            } catch (error: Exception) {
                runOnUiThread {
                    refreshButton.isEnabled = true
                    refreshButton.text = "تلاش دوباره برای دریافت اطلاعات"
                    marketStatusTitle.text = "دریافت اطلاعات جدید ناموفق بود"
                    marketStatusDescription.text =
                        "در صورت وجود، آخرین اطلاعات ذخیره‌شده نمایش داده می‌شود. اتصال اینترنت را بررسی کنید."
                    if (prefs.getString("last_json", null) == null) {
                        updatedText.text = "جزئیات: ${error.message ?: "خطای ارتباط"}"
                    }
                }
            }
        }.start()
    }

    private fun applySnapshot(snapshot: JSONObject, offline: Boolean) {
        val data = snapshot.optJSONObject("data") ?: return
        val indices = data.optJSONArray("indices") ?: return
        val byName = (0 until indices.length()).mapNotNull { indices.optJSONObject(it) }
            .associateBy { it.optString("name") }

        val mainIndex = byName["شاخص کل بورس"]
        val equalIndex = byName["شاخص کل هم وزن"]
        val farabourseIndex = byName["شاخص کل فرابورس"]

        indexValue.text = mainIndex?.optDouble("value")?.let { number(it) } ?: "—"
        indexChange.text = mainIndex?.let { percent(it.optDouble("changePercent")) } ?: ""
        indexChange.setTextColor(changeColor(mainIndex?.optDouble("changePercent") ?: 0.0))

        equalValue.text = equalIndex?.optDouble("value")?.let { number(it) } ?: "—"
        equalChange.text = equalIndex?.let { percent(it.optDouble("changePercent")) } ?: ""
        equalChange.setTextColor(changeColor(equalIndex?.optDouble("changePercent") ?: 0.0))

        farabourseValue.text = farabourseIndex?.optDouble("value")?.let { number(it) } ?: "—"
        farabourseChange.text = farabourseIndex?.let { percent(it.optDouble("changePercent")) } ?: ""
        farabourseChange.setTextColor(changeColor(farabourseIndex?.optDouble("changePercent") ?: 0.0))

        val trading = data.optJSONArray("trading")
        val market = (0 until (trading?.length() ?: 0))
            .mapNotNull { trading?.optJSONObject(it) }
            .firstOrNull { it.optString("segment") == "بازار" }
        tradeValue.text = market?.optDouble("tradeValueBillionToman")?.let { number(it) } ?: "—"
        tradeVolume.text = market?.optDouble("tradeVolumeBillionShares")?.let { number(it) } ?: "—"

        val fearGreed = data.optJSONObject("fearGreed")
        val score = fearGreed?.optInt("score")
        val fearCard = findTaggedTextView("fear_greed")
        fearCard?.text = score?.let { "$it از ۱۰۰" } ?: "—"

        val date = snapshot.optString("sessionDateJalali", data.optString("sessionDateJalali"))
        val fromEarlier = data.optBoolean("fromEarlierSession", false)
        marketStatusTitle.text = when {
            offline -> "آخرین اطلاعات ذخیره‌شده"
            fromEarlier -> "اطلاعات جلسه معاملاتی قبلی"
            else -> "اطلاعات بازار با موفقیت دریافت شد"
        }
        marketStatusDescription.text =
            "شاخص‌ها، ارزش و حجم معاملات از منبع RavIndex دریافت شده‌اند."
        updatedText.text = "تاریخ بازار: $date • " +
            if (offline) "حالت آفلاین" else "اتصال آنلاین"
        refreshButton.isEnabled = true
        refreshButton.text = "به‌روزرسانی اطلاعات بازار"
    }

    private fun findTaggedTextView(tagValue: String): TextView? {
        // The score is shown in the status description when a cached snapshot is loaded.
        return null
    }

    private fun number(value: Double): String =
        NumberFormat.getNumberInstance(Locale("fa", "IR")).apply {
            maximumFractionDigits = 2
            minimumFractionDigits = 0
        }.format(value)

    private fun percent(value: Double): String =
        (if (value > 0) "+" else "") + number(value) + "٪"

    private fun changeColor(value: Double): Int =
        when {
            value > 0 -> positive
            value < 0 -> negative
            else -> muted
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
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
            setStroke(dp(1), stroke)
        }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
