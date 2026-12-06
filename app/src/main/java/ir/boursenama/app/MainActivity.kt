package ir.boursenama.app

import android.app.Activity
import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.util.Locale

class MainActivity : Activity() {

    // Premium fintech palette: deep navy, graphite surfaces and restrained champagne gold.
    private val screenBackground = Color.rgb(9, 14, 23)
    private val surface = Color.rgb(22, 30, 43)
    private val border = Color.rgb(57, 68, 84)
    private val accent = Color.rgb(211, 174, 103)
    private val positive = Color.rgb(54, 194, 139)
    private val negative = Color.rgb(239, 104, 108)
    private val muted = Color.rgb(166, 178, 194)
    private val primary = Color.rgb(247, 245, 239)

    private val dataUrl =
        "https://raw.githubusercontent.com/hamidmtn91-dotcom/BourseNama/main/data/market-overview.json"
    private val prefs by lazy { getSharedPreferences("boursenama_market", MODE_PRIVATE) }

    private lateinit var indexValue: TextView
    private lateinit var indexChange: TextView
    private lateinit var equalValue: TextView
    private lateinit var equalChange: TextView
    private lateinit var farabourseValue: TextView
    private lateinit var farabourseChange: TextView
    private lateinit var indexCard: View
    private lateinit var equalCard: View
    private lateinit var farabourseCard: View
    private lateinit var pageContent: LinearLayout
    private val pageHistory = java.util.ArrayDeque<String>()
    private var restoringPage = false
    private var currentPage: String = "market"
        set(value) {
            if (field != value && !restoringPage) {
                pageHistory.addLast(field)
                while (pageHistory.size > 20) pageHistory.removeFirst()
            }
            field = value
        }
    private lateinit var tradeValue: TextView
    private lateinit var tradeValueDetail: TextView
    private lateinit var tradeVolume: TextView
    private lateinit var tradeVolumeDetail: TextView
    private lateinit var fearGreedValue: TextView
    private lateinit var fearGreedDetail: TextView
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
        if (prefs.getBoolean("auto_refresh_on_open", true)) refreshMarketData()
    }

    override fun onBackPressed() {
        // Dialogs keep their native Back behavior. For app pages, restore the
        // previous screen instead of letting Android finish the Activity.
        if (pageHistory.isEmpty()) {
            if (currentPage != "market") {
                showMarketPage()
            } else {
                super.onBackPressed()
            }
            return
        }

        val destination = pageHistory.removeLast()
        restoringPage = true
        try {
            when (destination) {
                "market" -> showMarketPage()
                "symbols" -> showSymbolsPage()
                "funds", "fund_detail" -> showFundsPage()
                "settings" -> showSettingsPage()
                "history" -> showHistoryPage()
                "industries" -> showIndustriesPage()
                "rankings" -> showRankingsPage()
                "portfolio" -> showPortfolioPage()
                "currency_board" -> showCurrencyBoardPage()
                "alerts" -> showPriceAlertsPage()
                else -> showMarketPage()
            }
        } finally {
            restoringPage = false
        }
        updateBottomBarSelection()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(screenBackground)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            // Keep the bottom navigation above Android's gesture/navigation area.
            setPadding(0, 0, 0, dp(32))
            fitsSystemWindows = true
        }

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val brandHeader = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = rounded(Color.rgb(25, 34, 47), dp(22), Color.rgb(111, 91, 59))
            elevation = dp(3).toFloat()
        }
        brandHeader.addView(text("بورس‌نما", 31, primary, true).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
        })
        brandHeader.addView(text("مرکز هوشمند رصد بازار سرمایه ایران", 14, muted, false).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(0, dp(5), 0, dp(8))
        })
        brandHeader.addView(text("PREMIUM MARKET MONITOR  •  IRAN", 10, accent, true).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
        })
        content.addView(brandHeader, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(14)
        })

        refreshButton = Button(this).apply {
            text = "به‌روزرسانی اطلاعات بازار"
            isAllCaps = false
            textSize = 18f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.rgb(20, 24, 31))
            background = rounded(accent, dp(16), Color.rgb(232, 202, 145))
            elevation = dp(2).toFloat()
            minHeight = dp(54)
            setOnClickListener { refreshMarketData() }
        }
        content.addView(refreshButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(54)
        ))

        content.addView(sectionTitle("نمای کلی بازار"))
        val marketGrid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        marketGrid.addView(metricRow("شاخص کل", "—", "شاخص هم‌وزن", "—", 0))
        marketGrid.addView(metricRow("شاخص فرابورس", "—", "ارزش معاملات (میلیارد تومان)", "—", 1))
        marketGrid.addView(metricRow("حجم معاملات (میلیارد سهم)", "—", "وضعیت شاخص ترس و طمع", "—", 2))
        content.addView(marketGrid)

        content.addView(sectionTitle("دسترسی سریع"))
        content.addView(clickableInfoCard("نمادها و دیده‌بان", "جست‌وجو و پیگیری نمادهای بورس و فرابورس") { showSymbolsPage() })
        content.addView(clickableInfoCard("سبد مجازی من", "ثبت دارایی و محاسبه تقریبی ارزش روز و سود و زیان") { showPortfolioPage() })
        content.addView(clickableInfoCard("نمودار و تاریخچه شاخص‌ها", "روند ثبت‌شده شاخص کل، هم‌وزن و فرابورس") { showHistoryPage() })
        content.addView(clickableInfoCard("صندوق‌های سرمایه‌گذاری", "بررسی صندوق‌ها، قیمت، NAV و حباب") { showFundsPage() })
        content.addView(clickableInfoCard("جریان پول صنایع", "صنایع با بیشترین ورود و خروج پول حقیقی") { showIndustriesPage() })
        content.addView(clickableInfoCard("صف‌های خرید و فروش", "صف خرید، صف فروش و ورود پول حقیقی نمادها") { showRankingsPage("buy-queue") })
        content.addView(clickableInfoCard("تابلو قیمت ارز و سکه", "نمایش دلار، طلا، سکه، تتر، بیت‌کوین و نقره") { showCurrencyBoardPage() })
        content.addView(clickableInfoCard("هشدار قیمت نمادها", "ثبت قیمت هدف و دریافت اعلان هنگام عبور قیمت از محدوده تعیین‌شده") { showPriceAlertsPage() })

        content.addView(text(
            "داده‌های بازار از RavIndex • صرفاً جهت اطلاع‌رسانی",
            11, muted, false
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        })

        // Market status is intentionally the final section of the home page.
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

        pageContent = content
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(bottomBar(), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(98)
        ).apply {
            leftMargin = dp(4)
            rightMargin = dp(4)
            bottomMargin = dp(4)
        })
        setContentView(root)
    }

    private fun sectionTitle(title: String): TextView =
        text(title, 19, primary, true).apply {
            setPadding(0, dp(22), 0, dp(12))
        }

    private fun setIndexCard(valueView: TextView, changeView: TextView, card: View, item: JSONObject?) {
        val change = item?.optDouble("changePercent") ?: 0.0
        valueView.text = if (item != null && item.has("value")) number(item.optDouble("value")) else "—"
        changeView.text = if (item != null && item.has("changePercent")) percent(change) else ""
        val bg = when { item == null || !item.has("changePercent") || change == 0.0 -> Color.rgb(39,47,59); change > 0 -> Color.rgb(22,57,48); else -> Color.rgb(63,39,45) }
        val edge = when { item == null || !item.has("changePercent") || change == 0.0 -> muted; change > 0 -> positive; else -> negative }
        card.background = rounded(bg, dp(14), edge)
        changeView.setTextColor(if (item == null) muted else changeColor(change))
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
            0 -> { indexValue = first.first; indexChange = first.second; indexCard = first.third
                   equalValue = second.first; equalChange = second.second; equalCard = second.third }
            1 -> { farabourseValue = first.first; farabourseChange = first.second; farabourseCard = first.third
                   tradeValue = second.first; tradeValueDetail = second.second }
            2 -> { tradeVolume = first.first; tradeVolumeDetail = first.second
                   fearGreedValue = second.first; fearGreedDetail = second.second }
        }
        layout.addView(first.third, LinearLayout.LayoutParams(0, dp(112), 1f).apply {
            marginEnd = dp(6)
            bottomMargin = dp(8)
        })
        layout.addView(second.third, LinearLayout.LayoutParams(0, dp(112), 1f).apply {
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
        card.addView(text(title, 13, muted, false))
        val value = text(initialValue, 22, primary, true).apply {
            setPadding(0, dp(7), 0, 0)
        }
        val detail = text("", 12, positive, true).apply {
            setPadding(0, dp(2), 0, 0)
        }
        card.addView(value)
        card.addView(detail)
        return Triple(value, detail, card)
    }

    private fun clickableInfoCard(title: String, description: String, action: () -> Unit): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(15), dp(15), dp(15), dp(15))
            background = rounded(Color.rgb(24, 33, 47), dp(18), border)
            elevation = dp(1).toFloat()
            isClickable = true
            isFocusable = true
        }
        val marker = text("✦", 19, accent, true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(52, 45, 34), dp(12), Color.rgb(104, 86, 57))
        }
        card.addView(marker, LinearLayout.LayoutParams(dp(42), dp(42)).apply {
            marginEnd = dp(12)
        })
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(text(title, 16, primary, true))
        labels.addView(text(description, 12, muted, false).apply {
            setPadding(0, dp(5), 0, 0)
        })
        card.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(text("‹", 27, accent, true).apply { gravity = Gravity.CENTER })
        card.setOnClickListener { action() }
        return card.also {
            it.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(10)
            }
        }
    }

    private fun bottomBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = rounded(Color.rgb(17, 24, 36), dp(20), Color.rgb(54, 65, 81))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            elevation = dp(8).toFloat()
        }
        val labels = listOf("بازار", "نمادها", "صندوق‌ها", "تنظیمات")
        val icons = listOf("⌂", "◈", "▤", "⚙")
        val selected = when (currentPage) {
            "symbols", "detail" -> 1
            "funds", "fund_detail" -> 2
            "settings" -> 3
            else -> 0
        }
        labels.forEachIndexed { index, label ->
            val active = index == selected
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(3), dp(2), dp(3), dp(2))
                background = if (active) rounded(Color.rgb(58, 49, 35), dp(14), Color.rgb(116, 94, 59))
                    else rounded(Color.TRANSPARENT, dp(14), Color.TRANSPARENT)
                tag = index
                setOnClickListener {
                    if (index == 0) showMarketPage() else if (index == 1) showSymbolsPage()
                    else if (index == 2) showFundsPage() else showSettingsPage()
                    updateBottomBarSelection()
                }
            }
            item.addView(text(icons[index], 21, if (active) accent else muted, true).apply {
                tag = "nav_icon"
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
            })
            item.addView(text(label, 13, if (active) accent else muted, active).apply {
                tag = "nav_label"
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setPadding(0, dp(3), 0, 0)
            })
            bar.addView(item, LinearLayout.LayoutParams(0, dp(86), 1f).apply {
                marginStart = dp(3); marginEnd = dp(3)
            })
        }
        return bar
    }

    // The navigation bar stays mounted while pageContent changes; refresh its active
    // state explicitly after a tab tap so the gold indicator follows the current page.
    private fun updateBottomBarSelection() {
        val root = window.decorView
        fun visit(view: View) {
            if (view is ViewGroup) {
                val index = view.tag as? Int
                if (index != null && index in 0..3 && view.childCount >= 2) {
                    val activeIndex = when (currentPage) {
                        "symbols", "detail" -> 1
                        "funds", "fund_detail" -> 2
                        "settings" -> 3
                        else -> 0
                    }
                    val active = index == activeIndex
                    view.background = if (active)
                        rounded(Color.rgb(58, 49, 35), dp(14), Color.rgb(116, 94, 59))
                    else rounded(Color.TRANSPARENT, dp(14), Color.TRANSPARENT)
                    (view.getChildAt(0) as? TextView)?.setTextColor(if (active) accent else muted)
                    (view.getChildAt(1) as? TextView)?.apply {
                        setTextColor(if (active) accent else muted)
                        typeface = if (active) Typeface.create("sans-serif-medium", Typeface.NORMAL)
                            else Typeface.create("sans-serif", Typeface.NORMAL)
                    }
                }
                for (i in 0 until view.childCount) visit(view.getChildAt(i))
            }
        }
        visit(root)
    }

    private fun showMarketPage() { currentPage = "market"; buildScreen(); updateBottomBarSelection(); refreshMarketData() }

    private fun showSymbolsPage() {
        currentPage = "symbols"
        pageContent.removeAllViews()
        pageContent.addView(text("نمادها و دیده‌بان", 24, primary, true))
        pageContent.addView(text("نام شرکت یا نماد را جست‌وجو کنید", 13, muted, false))
        val input = android.widget.EditText(this).apply {
            hint = "مثلاً فولاد یا فملی"; textSize = 17f; setTextColor(primary); setHintTextColor(muted)
            setSingleLine(true); gravity = Gravity.RIGHT; setPadding(dp(12), 0, dp(12), 0)
            background = rounded(surface, dp(12), border)
        }
        pageContent.addView(input, LinearLayout.LayoutParams(-1, dp(50)))
        pageContent.addView(button("جست‌وجوی نماد") { searchSymbols(input.text.toString().trim()) }, LinearLayout.LayoutParams(-1, dp(48)))
        pageContent.addView(sectionTitle("نتایج جست‌وجو"))
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; tag = "symbol_results" }
        pageContent.addView(results)
        pageContent.addView(sectionTitle("دیده‌بان من"))
        val sortRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        listOf("alphabetical" to "الفبایی", "gainers" to "بیشترین رشد", "losers" to "بیشترین افت").forEach { (key, label) ->
            sortRow.addView(Button(this).apply {
                text = label
                isAllCaps = false
                textSize = 12f
                val selected = prefs.getString("watchlist_sort", "alphabetical") == key
                setTextColor(if (selected) Color.rgb(20, 24, 31) else muted)
                background = rounded(if (selected) accent else surface, dp(9), border)
                setOnClickListener {
                    prefs.edit().putString("watchlist_sort", key).apply()
                    pageContent.findViewWithTag<LinearLayout>("watchlist_box")?.let { renderWatchlist(it) }
                }
            }, LinearLayout.LayoutParams(0, dp(50), 1f).apply {
                marginStart = dp(3); marginEnd = dp(3)
            })
        }
        pageContent.addView(sortRow)
        val watchlistBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            tag = "watchlist_box"
        }
        pageContent.addView(watchlistBox)
        pageContent.addView(button("به‌روزرسانی قیمت‌های دیده‌بان") { refreshWatchlist() },
            LinearLayout.LayoutParams(-1, dp(46)))
        renderWatchlist(watchlistBox)
        refreshWatchlist()
    }

    private fun renderWatchlist(box: LinearLayout) {
        box.removeAllViews()
        val saved = prefs.getStringSet("watchlist", emptySet())?.toList() ?: emptyList()
        if (saved.isEmpty()) {
            box.addView(text("هنوز نمادی ذخیره نشده است. از صفحه جزئیات هر نماد، آن را به دیده‌بان اضافه کنید.", 12, muted, false))
            return
        }
        val cached = runCatching { JSONObject(prefs.getString("watchlist_quotes", "{}") ?: "{}") }
            .getOrElse { JSONObject() }
        val sort = prefs.getString("watchlist_sort", "alphabetical")
        val ordered = when (sort) {
            "gainers" -> saved.sortedByDescending { cached.optJSONObject(it)?.optDouble("change", -999999.0) ?: -999999.0 }
            "losers" -> saved.sortedBy { cached.optJSONObject(it)?.optDouble("change", 999999.0) ?: 999999.0 }
            else -> saved.sorted()
        }
        ordered.forEach { symbol ->
            val quote = cached.optJSONObject(symbol)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(surface, dp(12), border)
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) }
            }
            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(5), dp(3), dp(5), dp(3))
                setOnClickListener { loadSymbol(symbol) }
            }
            info.addView(text(symbol, 15, primary, true))
            val price = quote?.optString("price", "—") ?: "—"
            val changeText = if (quote != null && quote.has("change")) percent(quote.optDouble("change")) else "—"
            info.addView(text(if (price == "—") "هنوز قیمت دریافت نشده است" else "پایانی: $price تومان • $changeText",
                12, if (quote == null) muted else changeColor(quote.optDouble("change")), false))
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(button("حذف") {
                val updated = (prefs.getStringSet("watchlist", emptySet()) ?: emptySet()).toMutableSet()
                updated.remove(symbol)
                prefs.edit().putStringSet("watchlist", updated).apply()
                renderWatchlist(box)
            }, LinearLayout.LayoutParams(dp(64), dp(40)))
            box.addView(row)
        }
        if (sort != "alphabetical") {
            box.addView(text("ترتیب بر اساس آخرین تغییر ثبت‌شده است؛ برای تازه‌سازی رتبه‌ها، قیمت‌ها را به‌روزرسانی کنید.",
                10, muted, false).apply { setPadding(0, dp(3), 0, dp(6)) })
        }
    }

    private fun refreshWatchlist() {
        val box = pageContent.findViewWithTag<LinearLayout>("watchlist_box") ?: return
        val saved = prefs.getStringSet("watchlist", emptySet())?.toList()?.sorted() ?: emptyList()
        if (saved.isEmpty()) {
            renderWatchlist(box)
            return
        }
        box.removeAllViews()
        box.addView(text("در حال دریافت قیمت نمادهای دیده‌بان...", 12, muted, false)
            .apply { setPadding(0, dp(8), 0, dp(8)) })
        Thread {
            val cached = runCatching { JSONObject(prefs.getString("watchlist_quotes", "{}") ?: "{}") }
                .getOrElse { JSONObject() }
            saved.forEach { symbol ->
                runCatching {
                    val data = callMcp("get_symbol", JSONObject().put("symbol", symbol))
                    val quote = data.optJSONObject("quote") ?: JSONObject()
                    val change = if (quote.has("closingPriceChangePercent") && !quote.isNull("closingPriceChangePercent"))
                        quote.optDouble("closingPriceChangePercent") else Double.NaN
                    val price = rialToman(quote, "closingPriceRial")
                    val closingRial = quote.optDouble("closingPriceRial", Double.NaN)
                    val priceToman = if (closingRial.isFinite()) closingRial / 10.0 else Double.NaN
                    if (!change.isNaN()) cached.put(symbol, JSONObject().put("change", change).put("price", price).put("priceToman", priceToman))
                    if (priceToman.isFinite()) evaluatePriceAlerts(symbol, priceToman)
                }
            }
            prefs.edit().putString("watchlist_quotes", cached.toString()).apply()
            runOnUiThread {
                if (currentPage == "symbols") {
                    pageContent.findViewWithTag<LinearLayout>("watchlist_box")?.let { renderWatchlist(it) }
                }
            }
        }.start()
    }

    private fun loadPriceAlerts(): JSONArray = runCatching { JSONArray(prefs.getString("price_alerts", "[]") ?: "[]") }.getOrElse { JSONArray() }
    private fun savePriceAlerts(items: JSONArray) { prefs.edit().putString("price_alerts", items.toString()).apply() }

    private fun showAddPriceAlertDialog(symbol: String) {
        val input = android.widget.EditText(this).apply { hint = "قیمت هدف به تومان"; inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL; setTextColor(primary); setHintTextColor(muted) }
        val direction = android.widget.RadioGroup(this).apply {
            orientation = android.widget.RadioGroup.HORIZONTAL
            addView(android.widget.RadioButton(this@MainActivity).apply { text = "رسیدن به بالا"; id = 1; setTextColor(primary); isChecked = true })
            addView(android.widget.RadioButton(this@MainActivity).apply { text = "رسیدن به پایین"; id = 2; setTextColor(primary) })
        }
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0); addView(text("نماد: $symbol", 14, primary, true)); addView(input, LinearLayout.LayoutParams(-1, dp(52))); addView(direction) }
        val dialog = AlertDialog.Builder(this).setTitle("هشدار قیمت").setView(layout).setNegativeButton("انصراف", null).setPositiveButton("ثبت هشدار", null).create()
        dialog.setOnShowListener { dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val target = input.text.toString().replace(",", "").trim().toDoubleOrNull()
            if (target == null || target <= 0.0) { input.error = "قیمت معتبر وارد کنید"; return@setOnClickListener }
            val items = loadPriceAlerts()
            items.put(JSONObject().put("id", System.currentTimeMillis().toString()).put("symbol", symbol).put("target", target).put("direction", if (direction.checkedRadioButtonId == 1) "above" else "below").put("enabled", true).put("triggered", false))
            savePriceAlerts(items); dialog.dismiss(); requestAlertNotificationPermission(); showPriceAlertsPage()
        } }
        dialog.show()
    }

    private fun showPriceAlertsPage() {
        currentPage = "alerts"; pageContent.removeAllViews()
        pageContent.addView(text("هشدار قیمت نمادها", 23, primary, true))
        pageContent.addView(text("هشدارها هنگام تازه‌سازی قیمت‌های دیده‌بان بررسی می‌شوند؛ نماد باید در دیده‌بان باشد.", 12, muted, false))
        pageContent.addView(button("رفتن به نمادها") { showSymbolsPage() }, LinearLayout.LayoutParams(-1, dp(46)))
        val items = loadPriceAlerts()
        if (items.length() == 0) pageContent.addView(text("هنوز هشداری ثبت نشده است.", 13, muted, false))
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val id = item.optString("id"); val symbol = item.optString("symbol"); val target = item.optDouble("target"); val enabled = item.optBoolean("enabled", true)
            val directionLabel = if (item.optString("direction") == "above") "عبور به بالا" else "عبور به پایین"
            val state = if (item.optBoolean("triggered")) "اعلان ارسال شده" else if (enabled) "فعال" else "غیرفعال"
            val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(13), dp(11), dp(13), dp(11)); background = rounded(surface, dp(12), border); layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) } }
            card.addView(text("$symbol • $directionLabel", 15, primary, true))
            card.addView(text("قیمت هدف: ${number(target)} تومان • $state", 12, muted, false))
            val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            actions.addView(button(if (enabled) "غیرفعال‌کردن" else "فعال‌کردن") { val current = loadPriceAlerts(); for (j in 0 until current.length()) { val x=current.optJSONObject(j); if (x?.optString("id")==id) x.put("enabled", !enabled) }; savePriceAlerts(current); showPriceAlertsPage() }, LinearLayout.LayoutParams(0, dp(50), 1f).apply { marginEnd = dp(4) })
            actions.addView(button("حذف") { val current=loadPriceAlerts(); val kept=JSONArray(); for (j in 0 until current.length()) { val x=current.optJSONObject(j); if (x?.optString("id")!=id && x!=null) kept.put(x) }; savePriceAlerts(kept); showPriceAlertsPage() }, LinearLayout.LayoutParams(0, dp(50), 1f).apply { marginStart = dp(4) })
            card.addView(actions); pageContent.addView(card)
        }
        pageContent.addView(button("بازگشت به بازار") { showMarketPage() }, LinearLayout.LayoutParams(-1, dp(46)))
    }

    private fun evaluatePriceAlerts(symbol: String, priceToman: Double) {
        val items = loadPriceAlerts(); var changed = false
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            if (!item.optBoolean("enabled", true) || item.optBoolean("triggered") || item.optString("symbol") != symbol) continue
            val target = item.optDouble("target", Double.NaN)
            val reached = if (item.optString("direction") == "above") priceToman >= target else priceToman <= target
            if (target.isFinite() && reached) { item.put("triggered", true); changed = true; sendPriceAlertNotification(symbol, target) }
        }
        if (changed) savePriceAlerts(items)
    }

    private fun requestAlertNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7401)
    }

    private fun sendPriceAlertNotification(symbol: String, target: Double) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel("price_alerts", "هشدار قیمت", NotificationManager.IMPORTANCE_DEFAULT))
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "price_alerts") else Notification.Builder(this)
        builder.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("هشدار قیمت بورس‌نما").setContentText("قیمت نماد $symbol به محدوده هدف ${number(target)} تومان رسیده است.").setAutoCancel(true)
        manager.notify((symbol + target).hashCode(), builder.build())
    }

    private fun showFundsPage(group: String = "gold", sortBy: String = "return_month") {
        currentPage = "funds"
        pageContent.removeAllViews()
        pageContent.addView(text("صندوق‌های سرمایه‌گذاری", 23, primary, true))
        pageContent.addView(text("قیمت، NAV، حباب و بازده دوره‌ای • منبع: RavIndex", 12, muted, false))
        val groups = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val choices = listOf(
            "gold" to "طلا", "fixedIncome" to "درآمد ثابت",
            "equity" to "سهامی", "leveraged" to "اهرمـی",
            "silver" to "نقره", "other" to "سایر"
        )
        choices.forEach { (key, title) ->
            val b = Button(this).apply {
                text = title
                isAllCaps = false
                textSize = 13f
                setTextColor(if (key == group) Color.rgb(20, 24, 31) else muted)
                background = rounded(if (key == group) accent else surface, dp(10), border)
                setOnClickListener { showFundsPage(key, sortBy) }
            }
            groups.addView(b, LinearLayout.LayoutParams(0, dp(50), 1f).apply {
                marginEnd = dp(3); marginStart = dp(3)
            })
        }
        pageContent.addView(groups)
        pageContent.addView(sectionTitle("مرتب‌سازی فهرست"))
        val sortRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        listOf(
            "return_month" to "بیشترین بازده ماهانه",
            "bubble" to "کمترین حباب"
        ).forEach { (key, label) ->
            sortRow.addView(Button(this).apply {
                text = label
                isAllCaps = false
                textSize = 13f
                setTextColor(if (key == sortBy) Color.rgb(20, 24, 31) else muted)
                background = rounded(if (key == sortBy) accent else surface, dp(10), border)
                setOnClickListener { showFundsPage(group, key) }
            }, LinearLayout.LayoutParams(0, dp(50), 1f).apply {
                marginStart = dp(3); marginEnd = dp(3)
            })
        }
        pageContent.addView(sortRow)
        pageContent.addView(button("به‌روزرسانی فهرست صندوق‌ها") { loadFunds(group, sortBy) },
            LinearLayout.LayoutParams(-1, dp(46)))
        pageContent.addView(sectionTitle("فهرست صندوق‌ها"))
        val results = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            tag = "fund_results"
        }
        pageContent.addView(results)
        loadFunds(group, sortBy)
    }

    private fun loadFunds(group: String, sortBy: String = "return_month") {
        val box = pageContent.findViewWithTag<LinearLayout>("fund_results") ?: return
        box.removeAllViews()
        box.addView(text("در حال دریافت فهرست صندوق‌ها...", 13, muted, false))
        Thread {
            try {
                val response = callMcp("list_funds",
                    JSONObject().put("group", group).put("sort_by", sortBy)
                        .put("order", if (sortBy == "bubble") "asc" else "desc").put("limit", 40))
                runOnUiThread {
                    if (currentPage == "funds") renderFunds(response, group)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (currentPage == "funds") {
                        box.removeAllViews()
                        box.addView(text("دریافت فهرست صندوق‌ها ناموفق بود: " +
                            (e.message ?: "خطای ارتباط"), 13, negative, false))
                    }
                }
            }
        }.start()
    }

    private fun renderFunds(response: JSONObject, group: String) {
        val box = pageContent.findViewWithTag<LinearLayout>("fund_results") ?: return
        box.removeAllViews()
        val funds = response.optJSONArray("funds") ?: JSONArray()
        if (funds.length() == 0) {
            box.addView(text("برای این گروه صندوقی دریافت نشد.", 13, muted, false))
            return
        }
        val asOf = response.optString("returnsAsOfJalali", "")
        box.addView(text("تعداد: ${response.optInt("matchedCount", funds.length())}  •  تاریخ داده: $asOf",
            11, muted, false).apply { setPadding(0, 0, 0, dp(8)) })
        for (i in 0 until funds.length()) {
            val fund = funds.optJSONObject(i) ?: continue
            val symbol = fund.optString("symbol", "—")
            val dayChange = fund.optDouble("dayChangePercent", 0.0)
            val cardColor = when {
                dayChange > 0 -> Color.rgb(22, 57, 48)
                dayChange < 0 -> Color.rgb(63, 39, 45)
                else -> surface
            }
            val edge = changeColor(dayChange)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(13), dp(12), dp(13), dp(12))
                background = rounded(cardColor, dp(13), edge)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(8)
                }
                setOnClickListener { showFundDetail(fund, group) }
            }
            card.addView(text("$symbol  •  ${fund.optString("name", "")}", 14, primary, true))
            card.addView(text(
                "قیمت: ${rialToToman(fund.optDouble("priceRial"))} تومان   |   NAV: ${rialToToman(fund.optDouble("navRial"))} تومان",
                12, primary, false
            ).apply { setPadding(0, dp(7), 0, 0) })
            val returns = fund.optJSONObject("returnsPercent") ?: JSONObject()
            card.addView(text(
                "تغییر روزانه: ${percent(dayChange)}   •   حباب: ${percent(fund.optDouble("bubblePercent"))}",
                12, changeColor(dayChange), true
            ).apply { setPadding(0, dp(6), 0, 0) })
            card.addView(text(
                "بازده ماهانه: ${optionalPercent(returns, "month")}   •   سه‌ماهه: ${optionalPercent(returns, "threeMonths")}",
                11, muted, false
            ).apply { setPadding(0, dp(5), 0, 0) })
            box.addView(card)
        }
    }

    private fun showFundDetail(fund: JSONObject, group: String) {
        currentPage = "fund_detail"
        pageContent.removeAllViews()
        val symbol = fund.optString("symbol", "—")
        pageContent.addView(text(symbol, 23, primary, true))
        pageContent.addView(text(fund.optString("name", ""), 13, muted, false))
        pageContent.addView(sectionTitle("اطلاعات صندوق"))
        val rows = listOf(
            "قیمت پایانی" to "${rialToToman(fund.optDouble("priceRial"))} تومان",
            "خالص ارزش دارایی (NAV)" to "${rialToToman(fund.optDouble("navRial"))} تومان",
            "حباب" to percent(fund.optDouble("bubblePercent")),
            "تغییر روزانه" to percent(fund.optDouble("dayChangePercent")),
            "ارزش خالص دارایی‌ها" to rialToToman(fund.optDouble("netAssetRial")) + " تومان",
            "ورود پول حقیقی هفتگی" to rialToToman(fund.optJSONObject("realMoneyInflowRial")?.optDouble("week") ?: 0.0) + " تومان",
            "ورود پول حقیقی ماهانه" to rialToToman(fund.optJSONObject("realMoneyInflowRial")?.optDouble("month") ?: 0.0) + " تومان",
            "تاریخ آخرین معامله" to fund.optString("lastTradeDateJalali", "—"),
            "تاریخ NAV" to fund.optString("navDateJalali", "—")
        )
        rows.forEach { pageContent.addView(detailRow(it.first, it.second)) }
        val fundWatchlist = (prefs.getStringSet("watchlist", emptySet()) ?: emptySet()).toMutableSet()
        val isFundSaved = fundWatchlist.contains(symbol)
        pageContent.addView(button(if (isFundSaved) "حذف صندوق از دیده‌بان" else "افزودن صندوق به دیده‌بان") {
            val updated = (prefs.getStringSet("watchlist", emptySet()) ?: emptySet()).toMutableSet()
            if (updated.contains(symbol)) updated.remove(symbol) else updated.add(symbol)
            prefs.edit().putStringSet("watchlist", updated).apply()
            showFundDetail(fund, group)
        }, LinearLayout.LayoutParams(-1, dp(48)))
        val returns = fund.optJSONObject("returnsPercent") ?: JSONObject()
        pageContent.addView(sectionTitle("بازده دوره‌ای"))
        listOf(
            "هفتگی" to "week", "ماهانه" to "month", "سه‌ماهه" to "threeMonths",
            "شش‌ماهه" to "sixMonths", "یک‌ساله" to "year"
        ).forEach { (label, key) ->
            pageContent.addView(detailRow(label, optionalPercent(returns, key)))
        }
        pageContent.addView(button("بازگشت به فهرست صندوق‌ها") { showFundsPage(group) },
            LinearLayout.LayoutParams(-1, dp(46)))
        pageContent.addView(text("اطلاعات صرفاً جهت اطلاع‌رسانی است و توصیه خرید یا فروش نیست.",
            11, muted, false).apply { setPadding(0, dp(10), 0, 0) })
    }

    private fun rialToToman(value: Double): String = number(value / 10.0)

    private fun optionalPercent(obj: JSONObject, key: String): String =
        if (obj.has(key) && !obj.isNull(key)) percent(obj.optDouble(key)) else "—"



    private fun showHistoryPage() {
        currentPage = "history"
        pageContent.removeAllViews()
        pageContent.addView(text("نمودار و تاریخچه شاخص‌ها", 22, primary, true))
        pageContent.addView(text(
            "روندها بر اساس مشاهدات واقعی ذخیره‌شده از بازار نمایش داده می‌شوند.",
            12, muted, false
        ).apply { setPadding(0, dp(6), 0, dp(12)) })
        val status = text("در حال دریافت سوابق بازار...", 13, muted, false)
        pageContent.addView(status)
        Thread {
            try {
                val url = "https://raw.githubusercontent.com/hamidmtn91-dotcom/BourseNama/main/data/market-history.json"
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 20000
                    setRequestProperty("Cache-Control", "no-cache")
                }
                val raw = try {
                    if (connection.responseCode !in 200..299) {
                        throw IllegalStateException("HTTP ${connection.responseCode}")
                    }
                    connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } finally {
                    connection.disconnect()
                }
                val history = JSONObject(raw)
                val points = history.optJSONArray("history") ?: JSONArray()
                runOnUiThread {
                    if (currentPage == "history") renderHistory(points, "week")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (currentPage == "history") {
                        pageContent.removeAllViews()
                        pageContent.addView(text(
                            "دریافت تاریخچه ناموفق بود: ${e.message ?: "خطای ارتباط"}",
                            13, negative, false
                        ))
                        pageContent.addView(button("تلاش دوباره") { showHistoryPage() },
                            LinearLayout.LayoutParams(-1, dp(46)))
                    }
                }
            }
        }.start()
    }

    private fun renderHistory(points: JSONArray, selectedRange: String) {
        if (currentPage != "history") return
        pageContent.removeAllViews()
        pageContent.addView(text("نمودار و تاریخچه شاخص‌ها", 22, primary, true))
        pageContent.addView(text(
            "تعداد کل مشاهدات ذخیره‌شده: ${points.length()}",
            12, muted, false
        ).apply { setPadding(0, dp(6), 0, dp(10)) })

        val ranges = listOf(
            Triple("session", "یک جلسه", 24),
            Triple("week", "۱ هفته", 120),
            Triple("month", "۱ ماه", 500),
            Triple("quarter", "۳ ماه", 1500)
        )
        val rangeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        ranges.forEach { (key, label, _) ->
            val selected = key == selectedRange
            rangeRow.addView(Button(this).apply {
                text = label
                isAllCaps = false
                textSize = 13f
                setTextColor(if (selected) Color.rgb(20, 24, 31) else muted)
                background = rounded(if (selected) accent else surface, dp(9), border)
                setOnClickListener { renderHistory(points, key) }
            }, LinearLayout.LayoutParams(0, dp(50), 1f).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            })
        }
        pageContent.addView(rangeRow)
        pageContent.addView(text(
            "بازه‌ها بر اساس تعداد تقریبی ثبت‌ها هستند؛ هر ثبت یک دریافت موفق از منبع است.",
            10, muted, false
        ).apply { setPadding(0, dp(5), 0, dp(12)) })

        val limit = ranges.first { it.first == selectedRange }.third
        val definitions = listOf(
            "شاخص کل بورس" to "شاخص کل",
            "شاخص کل هم وزن" to "شاخص هم‌وزن",
            "شاخص کل فرابورس" to "شاخص فرابورس"
        )
        definitions.forEach { (key, label) ->
            val allValues = ArrayList<Float>()
            var latest = "—"
            var latestDate = "—"
            for (i in 0 until points.length()) {
                val point = points.optJSONObject(i) ?: continue
                val indices = point.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    val item = indices.optJSONObject(j) ?: continue
                    if (item.optString("name") == key && item.has("value")) {
                        val value = item.optDouble("value")
                        if (value.isFinite()) allValues.add(value.toFloat())
                        latest = number(value)
                        latestDate = point.optString(
                            "sessionDateJalali",
                            point.optString("sessionDate", "—")
                        )
                        break
                    }
                }
            }
            val values = allValues.takeLast(limit)
            val changeText = if (values.size >= 2 && values.first() != 0f) {
                val change = ((values.last() - values.first()) / values.first()) * 100f
                "تغییر در بازه: ${if (change > 0) "+" else ""}${number(change.toDouble())}٪"
            } else {
                "برای محاسبه تغییر بازه، حداقل دو ثبت لازم است."
            }
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(13), dp(12), dp(13), dp(12))
                background = rounded(surface, dp(13), border)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(10)
                }
            }
            card.addView(text(label, 15, primary, true))
            card.addView(text("آخرین مقدار: $latest", 13, muted, false)
                .apply { setPadding(0, dp(5), 0, dp(3)) })
            card.addView(MarketHistoryChartView(this, values).apply {
                layoutParams = LinearLayout.LayoutParams(-1, dp(155))
            })
            card.addView(text(changeText, 11,
                if (values.size >= 2) changeColor(
                    (((values.last() - values.first()) / values.first()) * 100f).toDouble()
                ) else muted, true).apply { setPadding(0, dp(5), 0, dp(2)) })
            card.addView(text(
                "تعداد نقاط در این بازه: ${values.size} • آخرین تاریخ: $latestDate",
                10, muted, false
            ))
            pageContent.addView(card)
        }

        // Aggregate the rolling daily money-flow arrays by date so repeated
        // snapshots do not duplicate the same trading day.
        val flowByDate = linkedMapOf<String, JSONObject>()
        for (i in 0 until points.length()) {
            val point = points.optJSONObject(i) ?: continue
            val dailyFlows = point.optJSONArray("sharesRealMoneyByDay") ?: continue
            for (j in 0 until dailyFlows.length()) {
                val flow = dailyFlows.optJSONObject(j) ?: continue
                val date = flow.optString("date")
                if (date.isNotBlank()) flowByDate[date] = flow
            }
        }
        val flowLimit = when (selectedRange) {
            "session" -> 1
            "week" -> 7
            "month" -> 30
            else -> 90
        }
        val flowPoints = flowByDate.values.toList().takeLast(flowLimit).mapNotNull { flow ->
            val value = flow.optDouble("netRealInflowBillionToman", Double.NaN)
            if (!value.isFinite()) null else Pair(
                flow.optString("dateJalali", flow.optString("date", "—")),
                value.toFloat()
            )
        }
        val flowCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(12), dp(13), dp(12))
            background = rounded(surface, dp(13), border)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(10)
            }
        }
        flowCard.addView(text("ورود و خروج پول حقیقی", 15, primary, true))
        flowCard.addView(text(
            "واحد: میلیارد تومان • مثبت: ورود پول • منفی: خروج پول",
            10, muted, false
        ).apply { setPadding(0, dp(4), 0, dp(7)) })
        flowCard.addView(MoneyFlowChartView(this, flowPoints).apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(155))
        })
        if (flowPoints.isNotEmpty()) {
            val latestFlow = flowPoints.last()
            val flowColor = if (latestFlow.second > 0f) positive
                else if (latestFlow.second < 0f) negative else muted
            val flowLabel = if (latestFlow.second > 0f) "ورود پول"
                else if (latestFlow.second < 0f) "خروج پول" else "بدون تغییر"
            flowCard.addView(text(
                "آخرین روز: ${latestFlow.first} • $flowLabel: ${number(kotlin.math.abs(latestFlow.second).toDouble())} میلیارد تومان",
                11, flowColor, true
            ).apply { setPadding(0, dp(6), 0, dp(2)) })
            flowCard.addView(text(
                "تعداد روزهای نمایش‌داده‌شده: ${flowPoints.size}",
                10, muted, false
            ))
        } else {
            flowCard.addView(text(
                "هنوز داده‌ای برای ورود و خروج پول حقیقی دریافت نشده است.",
                11, muted, false
            ))
        }
        pageContent.addView(flowCard)

        if (points.length() < 2) {
            pageContent.addView(text(
                "هنوز فقط یک مشاهده ثبت شده است. با اجرای دریافت‌های دوره‌ای، نمودارها به‌تدریج کامل می‌شوند.",
                12, muted, false
            ).apply { setPadding(0, dp(4), 0, dp(10)) })
        }
        pageContent.addView(button("بازگشت به بازار") { showMarketPage() },
            LinearLayout.LayoutParams(-1, dp(46)))
    }

    private fun showIndustriesPage() {
        currentPage = "industries"
        pageContent.removeAllViews()
        pageContent.addView(text("جریان پول صنایع", 23, primary, true))
        pageContent.addView(text(
            "رتبه‌بندی صنایع بر اساس خالص ورود و خروج پول حقیقی • واحد: میلیارد تومان",
            12, muted, false
        ).apply { setPadding(0, dp(6), 0, dp(12)) })

        val cached = prefs.getString("last_json", null)
        if (!cached.isNullOrBlank()) {
            runCatching { renderIndustries(JSONObject(cached)) }
                .onFailure { showIndustryError(it.message ?: "ساختار داده نامعتبر است") }
            return
        }

        pageContent.addView(text("در حال دریافت اطلاعات صنایع...", 13, muted, false))
        Thread {
            try {
                val connection = (URL(dataUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 20000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache")
                }
                val rawJson = try {
                    if (connection.responseCode !in 200..299) {
                        throw IllegalStateException("HTTP ${connection.responseCode}")
                    }
                    connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } finally {
                    connection.disconnect()
                }
                val snapshot = JSONObject(rawJson)
                prefs.edit().putString("last_json", rawJson).apply()
                runOnUiThread {
                    if (currentPage == "industries") renderIndustries(snapshot)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (currentPage == "industries") showIndustryError(e.message ?: "خطای ارتباط")
                }
            }
        }.start()
    }

    private fun renderIndustries(snapshot: JSONObject) {
        if (currentPage != "industries") return
        pageContent.removeAllViews()
        pageContent.addView(text("جریان پول صنایع", 23, primary, true))
        val data = snapshot.optJSONObject("data") ?: JSONObject()
        val industries = data.optJSONObject("industries") ?: JSONObject()
        val date = snapshot.optString("sessionDateJalali",
            data.optString("sessionDateJalali", "—"))
        pageContent.addView(text(
            "تاریخ داده: $date • واحد: میلیارد تومان",
            11, muted, false
        ).apply { setPadding(0, dp(5), 0, dp(12)) })

        addIndustryRanking("بیشترین ورود پول حقیقی", industries.optJSONArray("mostRealMoneyIn"))
        addIndustryRanking("بیشترین خروج پول حقیقی", industries.optJSONArray("mostRealMoneyOut"))

        pageContent.addView(text(
            "مقادیر از داده منتشرشده توسط RavIndex دریافت شده‌اند؛ مثبت به معنی ورود خالص و منفی به معنی خروج خالص پول حقیقی است.",
            11, muted, false
        ).apply { setPadding(0, dp(8), 0, dp(10)) })
        pageContent.addView(button("بازگشت به بازار") { showMarketPage() },
            LinearLayout.LayoutParams(-1, dp(46)))
    }

    private fun addIndustryRanking(title: String, items: JSONArray?) {
        pageContent.addView(sectionTitle(title))
        if (items == null || items.length() == 0) {
            pageContent.addView(text("اطلاعاتی برای این بخش دریافت نشد.", 12, muted, false))
            return
        }
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val name = item.optString("industry", "صنعت نامشخص")
            val value = item.optDouble("netRealInflowBillionToman", Double.NaN)
            if (!value.isFinite()) continue
            val color = when {
                value > 0 -> positive
                value < 0 -> negative
                else -> muted
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(11), dp(12), dp(11))
                background = rounded(surface, dp(11), border)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(6)
                }
            }
            row.addView(text("${i + 1}. $name", 12, primary, true),
                LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(text((if (value > 0) "+" else "") + number(value), 12, color, true))
            pageContent.addView(row)
        }
    }

    private fun showIndustryError(message: String) {
        pageContent.removeAllViews()
        pageContent.addView(text("دریافت اطلاعات صنایع ناموفق بود: $message", 13, negative, false))
        pageContent.addView(button("تلاش دوباره") { showIndustriesPage() },
            LinearLayout.LayoutParams(-1, dp(46)))
    }


    private fun showRankingsPage(initialList: String = "buy-queue") {
        currentPage = "rankings"
        pageContent.removeAllViews()
        pageContent.addView(text("رتبه‌بندی و صف‌های بازار", 22, primary, true))
        pageContent.addView(text("فهرست نمادها بر اساس آخرین داده ثبت‌شده در RavIndex", 12, muted, false).apply {
            setPadding(0, dp(5), 0, dp(12))
        })
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val choices = listOf(
            "buy-queue" to "صف خرید",
            "sell-queue" to "صف فروش",
            "top-real-inflow" to "ورود پول حقیقی",
            "top-gainers" to "بیشترین رشد",
            "top-losers" to "بیشترین افت",
            "top-value" to "بیشترین ارزش"
        )
        choices.chunked(3).forEach { rowChoices ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            rowChoices.forEach { choice ->
                val tab = button(choice.second) { loadMarketRanking(choice.first) }
                row.addView(tab, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                    marginEnd = dp(3); marginStart = dp(3)
                })
            }
            tabs.addView(row, LinearLayout.LayoutParams(-1, dp(48)).apply {
                bottomMargin = dp(3)
            })
        }
        pageContent.addView(tabs)
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; tag = "ranking_results" }
        pageContent.addView(results)
        pageContent.addView(text("قیمت‌ها از ریال به تومان تبدیل شده‌اند. ارزش معاملات و ورود پول با واحد میلیارد تومان نمایش داده می‌شوند.", 10, muted, false).apply {
            setPadding(0, dp(10), 0, dp(8))
        })
        pageContent.addView(button("بازگشت به بازار") { buildScreen(); refreshMarketData() },
            LinearLayout.LayoutParams(-1, dp(44)))
        loadMarketRanking(initialList)
    }

    private fun loadMarketRanking(list: String) {
        val box = pageContent.findViewWithTag<LinearLayout>("ranking_results") ?: return
        box.removeAllViews()
        box.addView(text("در حال دریافت فهرست بازار...", 13, muted, false).apply {
            setPadding(0, dp(12), 0, dp(12))
        })
        Thread {
            try {
                val data = callMcp("get_market_ranking", JSONObject().put("list", list).put("limit", 30))
                runOnUiThread { if (currentPage == "rankings") renderMarketRanking(data) }
            } catch (e: Exception) {
                runOnUiThread {
                    if (currentPage == "rankings") {
                        box.removeAllViews()
                        box.addView(text("دریافت فهرست ناموفق بود: " + (e.message ?: "خطای ارتباط"), 12, negative, false))
                        box.addView(button("تلاش دوباره") { loadMarketRanking(list) })
                    }
                }
            }
        }.start()
    }

    private fun renderMarketRanking(data: JSONObject) {
        val box = pageContent.findViewWithTag<LinearLayout>("ranking_results") ?: return
        box.removeAllViews()
        val title = data.optString("title", "رتبه‌بندی بازار")
        val date = data.optString("sessionDateJalali", data.optString("sessionDate", ""))
        box.addView(text(title + if (date.isNotBlank()) " • $date" else "", 15, primary, true).apply {
            setPadding(0, dp(12), 0, dp(8))
        })
        val symbols = data.optJSONArray("symbols") ?: JSONArray()
        if (symbols.length() == 0) {
            box.addView(text("در این فهرست داده‌ای ثبت نشده است.", 12, muted, false))
            return
        }
        for (i in 0 until symbols.length()) {
            val item = symbols.optJSONObject(i) ?: continue
            val ticker = item.optString("symbol", "—")
            val company = item.optString("companyName", "")
            val change = if (item.has("lastTradeChangePercent") && !item.isNull("lastTradeChangePercent")) item.optDouble("lastTradeChangePercent") else Double.NaN
            val price = if (item.has("lastTradePriceRial") && !item.isNull("lastTradePriceRial")) number(item.optDouble("lastTradePriceRial") / 10.0) + " تومان" else "—"
            val value = if (item.has("tradeValueRial") && !item.isNull("tradeValueRial")) number(item.optDouble("tradeValueRial") / 10_000_000_000.0) + " میلیارد تومان" else "—"
            val inflowValue = if (item.has("netRealInflowBillionToman") && !item.isNull("netRealInflowBillionToman")) item.optDouble("netRealInflowBillionToman") else Double.NaN
            val inflow = if (inflowValue.isNaN()) "—" else number(inflowValue) + " میلیارد تومان"
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(11), dp(12), dp(11))
                background = rounded(surface, dp(11), border)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) }
            }
            val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            top.addView(text("${i + 1}. $ticker", 15, primary, true), LinearLayout.LayoutParams(0, -2, 1f))
            top.addView(text(if (change.isNaN()) "—" else percent(change), 13, if (change.isNaN()) muted else changeColor(change), true))
            card.addView(top)
            if (company.isNotBlank()) card.addView(text(company, 11, muted, false).apply { setPadding(0, dp(4), 0, dp(7)) })
            card.addView(text("آخرین معامله: $price", 12, primary, false))
            card.addView(text("ارزش معاملات: $value", 11, muted, false).apply { setPadding(0, dp(3), 0, 0) })
            card.addView(text("خالص ورود پول حقیقی: $inflow", 11,
                if (inflowValue.isNaN()) muted else if (inflowValue >= 0) positive else negative, true
            ).apply { setPadding(0, dp(3), 0, 0) })
            card.setOnClickListener { loadSymbol(ticker) }
            box.addView(card)
        }
        box.addView(text("منبع: ${data.optString("source", "RavIndex")} • زمان بروزرسانی: ${data.optString("updatedAt", "—")}", 10, muted, false))
        box.addView(text(data.optString("note", "اطلاعات صرفاً جهت اطلاع‌رسانی است."), 10, muted, false).apply { setPadding(0, dp(5), 0, 0) })
    }

    private fun readPortfolio(): JSONObject =
        runCatching { JSONObject(prefs.getString("virtual_portfolio", "{}") ?: "{}") }.getOrElse { JSONObject() }

    private fun showPortfolioEditor(symbol: String) {
        val existing = readPortfolio().optJSONObject(symbol)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(12), dp(20), dp(4)) }
        val quantity = android.widget.EditText(this).apply {
            hint = "تعداد سهم"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setSingleLine(true); setText(existing?.optString("quantity", "") ?: "")
        }
        val cost = android.widget.EditText(this).apply {
            hint = "میانگین بهای خرید هر سهم (تومان)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setSingleLine(true); setText(existing?.optString("avgCost", "") ?: "")
        }
        layout.addView(quantity, LinearLayout.LayoutParams(-1, dp(50)))
        layout.addView(cost, LinearLayout.LayoutParams(-1, dp(50)))
        val dialog = AlertDialog.Builder(this).setTitle("سبد مجازی • " + symbol)
            .setMessage("اطلاعات را دستی وارد کن. این بخش فقط برای پیگیری است و سفارشی ثبت نمی‌کند.")
            .setView(layout).setNegativeButton("انصراف", null).setPositiveButton("ذخیره", null)
            .setNeutralButton(if (existing != null) "حذف از سبد" else "بستن", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val qty = quantity.text.toString().trim().replace(',', '.').toDoubleOrNull()
                val avg = cost.text.toString().trim().replace(',', '.').toDoubleOrNull()
                if (qty == null || avg == null || qty <= 0.0 || avg <= 0.0) {
                    android.widget.Toast.makeText(this, "تعداد و بهای خرید باید عددی بزرگ‌تر از صفر باشند.", android.widget.Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val data = readPortfolio().put(symbol, JSONObject().put("quantity", qty).put("avgCost", avg))
                prefs.edit().putString("virtual_portfolio", data.toString()).apply()
                dialog.dismiss(); showPortfolioPage()
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                if (existing != null) {
                    val data = readPortfolio(); data.remove(symbol)
                    prefs.edit().putString("virtual_portfolio", data.toString()).apply()
                    dialog.dismiss(); showPortfolioPage()
                } else dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun showPortfolioPage() {
        currentPage = "portfolio"; pageContent.removeAllViews()
        pageContent.addView(text("سبد مجازی من", 23, primary, true))
        pageContent.addView(text("محاسبه تقریبی ارزش روز و سود و زیان با آخرین قیمت پایانی دریافتی",
            12, muted, false).apply { setPadding(0, dp(5), 0, dp(12)) })
        val summary = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(surface, dp(12), border)
            setPadding(dp(13), dp(12), dp(13), dp(12))
        }
        summary.addView(text("در حال محاسبه...", 13, muted, false)); pageContent.addView(summary)
        val holdings = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        pageContent.addView(sectionTitle("دارایی‌های ثبت‌شده")); pageContent.addView(holdings)
        pageContent.addView(button("بازگشت به بازار") { showMarketPage() }, LinearLayout.LayoutParams(-1, dp(46)))
        val portfolio = readPortfolio(); val symbols = mutableListOf<String>(); val keys = portfolio.keys()
        while (keys.hasNext()) symbols.add(keys.next())
        if (symbols.isEmpty()) {
            summary.removeAllViews()
            summary.addView(text("هنوز دارایی ثبت نشده است. از جزئیات هر نماد، گزینه ثبت در سبد مجازی را انتخاب کن.", 12, muted, false))
            return
        }
        holdings.addView(text("در حال دریافت قیمت نمادها...", 12, muted, false))
        Thread {
            var costTotal = 0.0; var valueTotal = 0.0; var valid = 0
            val rows = ArrayList<JSONObject>()
            symbols.forEach { ticker ->
                val h = portfolio.optJSONObject(ticker) ?: JSONObject()
                val qty = h.optDouble("quantity"); val avg = h.optDouble("avgCost")
                val price = runCatching {
                    val q = callMcp("get_symbol", JSONObject().put("symbol", ticker)).optJSONObject("quote") ?: JSONObject()
                    if (q.has("closingPriceRial") && !q.isNull("closingPriceRial")) q.optDouble("closingPriceRial") / 10.0 else Double.NaN
                }.getOrDefault(Double.NaN)
                val cost = qty * avg; val value = if (price.isFinite()) qty * price else Double.NaN
                costTotal += cost
                if (value.isFinite()) { valueTotal += value; valid++ }
                rows.add(JSONObject().put("symbol", ticker).put("qty", qty).put("avg", avg).put("price", price).put("cost", cost).put("value", value))
            }
            runOnUiThread {
                if (currentPage != "portfolio") return@runOnUiThread
                summary.removeAllViews(); val complete = valid == rows.size
                summary.addView(text("بهای تمام‌شده: " + number(costTotal) + " تومان", 13, primary, false))
                summary.addView(text("ارزش روز: " + if (complete) number(valueTotal) + " تومان" else "بخشی از قیمت‌ها ناموجود است",
                    13, primary, true).apply { setPadding(0, dp(6), 0, dp(6)) })
                val profit = valueTotal - costTotal
                summary.addView(text("سود/زیان تقریبی: " + if (complete) number(profit) + " تومان" else "نامشخص",
                    14, if (!complete) muted else if (profit > 0) positive else if (profit < 0) negative else muted, true))
                holdings.removeAllViews()
                rows.forEach { item ->
                    val ticker = item.optString("symbol"); val value = item.optDouble("value", Double.NaN)
                    val pnl = value - item.optDouble("cost")
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL; background = rounded(surface, dp(11), border)
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) }
                    }
                    card.addView(text(ticker, 15, primary, true))
                    card.addView(text("تعداد: " + number(item.optDouble("qty")) + " • میانگین خرید: " + number(item.optDouble("avg")) + " تومان",
                        11, muted, false).apply { setPadding(0, dp(4), 0, dp(4)) })
                    val price = item.optDouble("price", Double.NaN)
                    card.addView(text("قیمت پایانی: " + if (price.isFinite()) number(price) + " تومان" else "ناموجود", 12, primary, false))
                    card.addView(text("سود/زیان: " + if (value.isFinite()) number(pnl) + " تومان" else "نامشخص",
                        12, if (!value.isFinite()) muted else if (pnl > 0) positive else if (pnl < 0) negative else muted, true))
                    card.addView(button("ویرایش / حذف") { showPortfolioEditor(ticker) }, LinearLayout.LayoutParams(-1, dp(40)))
                    holdings.addView(card)
                }
            }
        }.start()
    }

    private data class BoardRate(
        val id: String,
        val title: String,
        val price: Double?,
        val unit: String,
        val change: Double?,
        val stale: Boolean,
        val updated: String
    )

    private fun showCurrencyBoardPage() {
        currentPage = "currency_board"
        pageContent.removeAllViews()
        pageContent.addView(text("تابلو قیمت ارز و سکه", 23, primary, true))
        pageContent.addView(text("آخرین نرخ‌های ثبت‌شده • واحد قیمت‌ها مطابق منبع", 12, muted, false)
            .apply { setPadding(0, dp(5), 0, dp(12)) })
        pageContent.addView(button("به‌روزرسانی قیمت‌ها") { loadCurrencyBoard() },
            LinearLayout.LayoutParams(-1, dp(46)))
        val status = text("در حال دریافت قیمت‌ها...", 11, muted, false).apply {
            tag = "currency_board_status"
            setPadding(0, dp(8), 0, dp(8))
        }
        pageContent.addView(status)
        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            tag = "currency_board_grid"
        }
        pageContent.addView(grid)
        val cached = prefs.getString("currency_board_snapshot", null)
        if (!cached.isNullOrBlank()) {
            runCatching { renderCurrencyBoard(JSONObject(cached), true) }
        }
        pageContent.addView(text("منبع ۹ نرخ: NerkhAra • زمان دریافت در کنار تابلو نمایش داده می‌شود.",
            10, muted, false).apply {
            setPadding(0, dp(10), 0, dp(4))
            setOnClickListener {
                startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://nerkhara.com/en/api/")))
            }
        })
        pageContent.addView(text("قیمت مس طبق تنظیم قبلی باید از منبع کاریزما دریافت شود؛ تا اتصال منبع، عددی حدس زده نمی‌شود.",
            10, muted, false).apply { setPadding(0, dp(3), 0, dp(8)) })
        pageContent.addView(button("بازگشت به بازار") { showMarketPage() },
            LinearLayout.LayoutParams(-1, dp(44)))
        loadCurrencyBoard()
    }

    private fun loadCurrencyBoard() {
        val status = pageContent.findViewWithTag<TextView>("currency_board_status")
        status?.text = "در حال دریافت آخرین نرخ‌ها از NerkhAra..."
        Thread {
            try {
                val connection = (java.net.URL("https://nerkhara.com/api/v1/latest.json")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 20000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "BourseNama-Android/1.0")
                }
                val response = try {
                    if (connection.responseCode !in 200..299) throw IllegalStateException("HTTP " + connection.responseCode)
                    connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } finally { connection.disconnect() }
                val json = JSONObject(response)
                if (json.optJSONArray("items") == null) throw IllegalStateException("ساختار پاسخ قیمت‌ها معتبر نیست")
                prefs.edit().putString("currency_board_snapshot", json.toString()).apply()
                runOnUiThread {
                    if (currentPage == "currency_board") renderCurrencyBoard(json, false)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (currentPage == "currency_board") {
                        val label = pageContent.findViewWithTag<TextView>("currency_board_status")
                        label?.text = "دریافت جدید ناموفق بود؛ در صورت وجود، آخرین اطلاعات ذخیره‌شده نمایش داده می‌شود."
                    }
                }
            }
        }.start()
    }

    private fun renderCurrencyBoard(json: JSONObject, offline: Boolean) {
        val grid = pageContent.findViewWithTag<LinearLayout>("currency_board_grid") ?: return
        val status = pageContent.findViewWithTag<TextView>("currency_board_status")
        grid.removeAllViews()
        val items = json.optJSONArray("items") ?: JSONArray()
        val found = HashMap<String, JSONObject>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            found[item.optString("id")] = item
        }
        val definitions = listOf(
            Triple("usd", "دلار آزاد", "تومان"),
            Triple("xau", "انس جهانی طلا", "دلار / اونس"),
            Triple("gold-18k", "طلای ۱۸ عیار", "تومان / گرم"),
            Triple("coin-emami", "سکه امامی", "تومان"),
            Triple("coin-half", "نیم‌سکه", "تومان"),
            Triple("coin-quarter", "ربع‌سکه", "تومان"),
            Triple("usdt", "تتر", "تومان"),
            Triple("btc", "بیت‌کوین", "تومان یا USDT"),
            Triple("silver-999", "نقره ۹۹۹", "تومان / گرم")
        )
        val cards = ArrayList<View>()
        definitions.forEach { (id, title, defaultUnit) ->
            val item = found[id]
            val rawPrice = item?.optDouble("price", Double.NaN) ?: Double.NaN
            val priceIrt = if (item != null && item.has("price_irt") && !item.isNull("price_irt"))
                item.optDouble("price_irt") else Double.NaN
            val useIrt = id == "btc" && priceIrt.isFinite()
            val price = if (useIrt) priceIrt else rawPrice
            val unitCode = item?.optString("unit", "") ?: ""
            val unit = when {
                useIrt -> "تومان"
                id == "xau" -> "دلار / اونس"
                id == "silver-999" -> "تومان / گرم"
                id == "gold-18k" -> "تومان / گرم"
                id.startsWith("coin-") -> "تومان"
                unitCode == "IRT" -> "تومان"
                unitCode == "USD" -> "دلار"
                unitCode == "USDT" -> "تتر"
                else -> defaultUnit
            }
            val change = if (item != null && item.has("change_pct") && !item.isNull("change_pct"))
                item.optDouble("change_pct") else Double.NaN
            val isStale = item?.optBoolean("stale", false) ?: false
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(surface, dp(13), border)
                setPadding(dp(11), dp(10), dp(11), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, dp(112), 1f).apply {
                    marginStart = dp(4); marginEnd = dp(4); bottomMargin = dp(8)
                }
            }
            card.addView(text(title, 13, primary, true))
            card.addView(text(if (price.isFinite()) number(price) else "دریافت نشد",
                18, if (price.isFinite()) primary else muted, true).apply {
                setPadding(0, dp(5), 0, dp(2))
            })
            card.addView(text(unit, 10, muted, false))
            val changeText = if (change.isFinite()) percent(change) else "تغییر: —"
            card.addView(text(changeText + if (isStale) " • قدیمی" else "",
                11, if (change.isFinite()) changeColor(change) else muted, true)
                .apply { setPadding(0, dp(3), 0, 0) })
            card.addView(text(changeText + if (isStale) " • قدیمی" else "",
                11, if (change.isFinite()) changeColor(change) else muted, true)
                .apply { setPadding(0, dp(3), 0, 0) })
            val itemUpdated = item?.optString("updated_utc", "").orEmpty()
            if (itemUpdated.isNotBlank()) {
                card.addView(text("ثبت: " + itemUpdated.replace("T", " "), 8, muted, false)
                    .apply { setPadding(0, dp(2), 0, 0) })
            }
            cards.add(card)
        }
        // Copper is deliberately not populated until its previously requested Charisma source is connected.
        val copper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(surface, dp(13), border)
            setPadding(dp(11), dp(10), dp(11), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, dp(112), 1f).apply {
                marginStart = dp(4); marginEnd = dp(4); bottomMargin = dp(8)
            }
        }
        copper.addView(text("مس", 13, primary, true))
        copper.addView(text("در انتظار اتصال منبع", 15, muted, true).apply { setPadding(0, dp(8), 0, dp(3)) })
        copper.addView(text("کاریزما", 10, muted, false))
        cards.add(copper)
        cards.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            pair.forEach { row.addView(it) }
            if (pair.size == 1) row.addView(View(this), LinearLayout.LayoutParams(0, dp(112), 1f))
            grid.addView(row)
        }
        val generated = json.optString("generated_utc", "—")
        status?.text = (if (offline) "آخرین اطلاعات ذخیره‌شده • " else "دریافت موفق • ") +
            "زمان منبع: $generated" + if (offline) " • حالت آفلاین" else ""
    }

    private fun showSettingsPage() {
        currentPage = "settings"
        pageContent.removeAllViews()
        pageContent.addView(text("تنظیمات بورس‌نما", 23, primary, true))
        pageContent.addView(text(
            "مدیریت دریافت اطلاعات و داده‌های ذخیره‌شده برنامه",
            12, muted, false
        ).apply { setPadding(0, dp(6), 0, dp(14)) })

        val autoRefresh = CheckBox(this).apply {
            text = "به‌روزرسانی خودکار هنگام باز شدن برنامه"
            textSize = 18f
            setTextColor(primary)
            buttonTintList = android.content.res.ColorStateList.valueOf(accent)
            isChecked = prefs.getBoolean("auto_refresh_on_open", true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("auto_refresh_on_open", checked).apply()
            }
        }
        val autoCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(surface, dp(12), border)
            addView(autoRefresh)
            addView(text(
                "در صورت غیرفعال‌سازی، اطلاعات ذخیره‌شده نمایش داده می‌شود و دریافت جدید فقط با درخواست دستی انجام خواهد شد.",
                11, muted, false
            ).apply { setPadding(dp(4), dp(4), dp(4), 0) })
        }
        pageContent.addView(autoCard)

        pageContent.addView(sectionTitle("منبع داده"))
        pageContent.addView(detailRow("ارائه‌دهنده اطلاعات", "RavIndex"))
        pageContent.addView(detailRow("روش دریافت", "اتصال امن HTTPS"))
        pageContent.addView(detailRow("به‌روزرسانی خودکار منبع", "تقریباً هر ۱۵ دقیقه در بازه فعال بازار"))
        pageContent.addView(text(
            "زمان‌بندی دریافت منبع ممکن است با تأخیر اجرای GitHub Actions همراه باشد؛ بنابراین داده‌ها لزوماً لحظه‌ای نیستند.",
            10, muted, false
        ).apply { setPadding(dp(2), dp(4), dp(2), dp(10)) })

        pageContent.addView(sectionTitle("مدیریت اطلاعات"))
        pageContent.addView(button("بازگشت به بازار و به‌روزرسانی دستی") {
            showMarketPage()
        }, LinearLayout.LayoutParams(-1, dp(46)))
        pageContent.addView(button("پاک‌کردن نسخه ذخیره‌شده بازار") {
            AlertDialog.Builder(this)
                .setTitle("پاک‌کردن اطلاعات ذخیره‌شده")
                .setMessage("آخرین نسخه آفلاین اطلاعات بازار حذف می‌شود. نمادهای دیده‌بان شما حفظ خواهند شد.")
                .setNegativeButton("انصراف", null)
                .setPositiveButton("پاک کن") { _, _ ->
                    prefs.edit().remove("last_json").apply()
                    if (currentPage == "settings") {
                        pageContent.addView(text("اطلاعات ذخیره‌شده بازار پاک شد.", 12, positive, false)
                            .apply { setPadding(0, dp(8), 0, 0) })
                    }
                }
                .show()
        }, LinearLayout.LayoutParams(-1, dp(46)))
        pageContent.addView(button("بازگشت به صفحه بازار") { showMarketPage() },
            LinearLayout.LayoutParams(-1, dp(46)))

        pageContent.addView(sectionTitle("درباره برنامه"))
        val designerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(surface, dp(14), border)
        }
        designerCard.addView(text("طراح و توسعه‌دهنده", 13, muted, false))
        designerCard.addView(text("حمید رشیدی", 19, accent, true).apply {
            setPadding(0, dp(6), 0, 0)
        })
        pageContent.addView(designerCard)
        pageContent.addView(text(
            "بورس‌نما • ابزار اطلاع‌رسانی و بررسی بازار، نه سامانه ثبت سفارش",
            10, muted, false
        ).apply { setPadding(0, dp(16), 0, 0) })
    }

    private fun showComingSoon(title: String) {
        currentPage = "other"; pageContent.removeAllViews()
        pageContent.addView(text(title, 22, primary, true))
        pageContent.addView(text("این بخش در نسخه بعدی فعال می‌شود.", 13, muted, false))
    }

    private fun searchSymbols(query: String) {
        if (query.isBlank()) return
        val box = pageContent.findViewWithTag<LinearLayout>("symbol_results") ?: return
        box.removeAllViews(); box.addView(text("در حال جست‌وجو...", 12, muted, false))
        Thread {
            try {
                val result = callMcp("search", JSONObject().put("query", query)).optJSONArray("results") ?: JSONArray()
                runOnUiThread {
                    if (currentPage != "symbols") return@runOnUiThread
                    box.removeAllViews()
                    for (i in 0 until result.length()) {
                        val item = result.optJSONObject(i) ?: continue
                        val id = item.optString("id")
                        if (id.startsWith("symbol:")) box.addView(clickableInfoCard(item.optString("title", id), "نمایش اطلاعات و قیمت") { loadSymbol(id.removePrefix("symbol:")) })
                    }
                    if (box.childCount == 0) box.addView(text("نمادی پیدا نشد.", 12, muted, false))
                }
            } catch (e: Exception) { runOnUiThread { if (currentPage == "symbols") { box.removeAllViews(); box.addView(text("خطا: " + (e.message ?: "ارتباط ناموفق"), 12, negative, false)) } } }
        }.start()
    }

    private fun loadSymbol(symbol: String) {
        currentPage = "detail"; pageContent.removeAllViews()
        pageContent.addView(text("در حال دریافت اطلاعات " + symbol + "...", 15, muted, false))
        Thread {
            try {
                val data = callMcp("get_symbol", JSONObject().put("symbol", symbol))
                runOnUiThread { if (currentPage == "detail") renderSymbol(data) }
            } catch (e: Exception) { runOnUiThread { pageContent.removeAllViews(); pageContent.addView(text("خطا در دریافت اطلاعات: " + (e.message ?: "نامشخص"), 14, negative, false)) } }
        }.start()
    }

    private fun renderSymbol(data: JSONObject) {
        pageContent.removeAllViews()
        val symbol = data.optString("symbol")
        val q = data.optJSONObject("quote") ?: JSONObject()
        pageContent.addView(text(symbol + " — " + data.optString("companyName"), 20, primary, true))
        pageContent.addView(text(data.optString("market") + " • " + data.optString("industry"), 12, muted, false))
        pageContent.addView(sectionTitle("قیمت و معاملات"))
        val fields = listOf(
            "آخرین معامله (تومان)" to rialToman(q, "lastTradePriceRial"),
            "تغییر آخرین معامله" to pct(q, "lastTradeChangePercent"),
            "قیمت پایانی (تومان)" to rialToman(q, "closingPriceRial"),
            "تغییر قیمت پایانی" to pct(q, "closingPriceChangePercent"),
            "بیشترین / کمترین" to (rialToman(q, "dayHighRial") + " / " + rialToman(q, "dayLowRial")),
            "حجم معاملات" to num(q, "tradeVolumeShares"),
            "ارزش معاملات (تومان)" to rialToman(q, "tradeValueRial"),
            "تعداد معاملات" to num(q, "tradeCount"),
            "EPS" to num(q, "epsRial"), "P/E" to num(q, "pe"),
            "قدرت خریدار" to num(q, "buyerPower"),
            "خالص ورود پول حقیقی (میلیارد تومان)" to num(q, "netRealInflowBillionToman"),
            "سرانه خرید حقیقی (میلیون تومان)" to num(q, "perCapitaRealBuyMillionToman"),
            "سرانه فروش حقیقی (میلیون تومان)" to num(q, "perCapitaRealSellMillionToman")
        )
        fields.forEach { pageContent.addView(detailRow(it.first, it.second)) }
        addBuyerSellerStrength(q)
        val state = when { q.optBoolean("halted") -> "متوقف"; q.optBoolean("isBuyQueue") -> "صف خرید"; q.optBoolean("isSellQueue") -> "صف فروش"; else -> "بدون صف گزارش‌شده" }
        pageContent.addView(detailRow("وضعیت نماد", state))
        pageContent.addView(button(if ((prefs.getStringSet("watchlist", emptySet()) ?: emptySet()).contains(symbol)) "حذف از دیده‌بان" else "افزودن به دیده‌بان") {
            val set = (prefs.getStringSet("watchlist", emptySet()) ?: emptySet()).toMutableSet()
            if (!set.add(symbol)) set.remove(symbol)
            prefs.edit().putStringSet("watchlist", set).apply(); renderSymbol(data)
        }, LinearLayout.LayoutParams(-1, dp(48)))
        pageContent.addView(button("تنظیم هشدار قیمت این نماد") { showAddPriceAlertDialog(symbol) }, LinearLayout.LayoutParams(-1, dp(48)))
        pageContent.addView(button("ثبت یا ویرایش در سبد مجازی") { showPortfolioEditor(symbol) }, LinearLayout.LayoutParams(-1, dp(48)))
        pageContent.addView(button("بازگشت به نمادها") { showSymbolsPage() }, LinearLayout.LayoutParams(-1, dp(46)))
        pageContent.addView(text("منبع: RavIndex • صرفاً جهت اطلاع‌رسانی", 11, muted, false))
    }

    private fun addBuyerSellerStrength(q: JSONObject) {
        pageContent.addView(sectionTitle("قدرت خریدار و فروشنده حقیقی"))

        val buyerPower = if (q.has("buyerPower") && !q.isNull("buyerPower"))
            q.optDouble("buyerPower", Double.NaN) else Double.NaN
        val buyPercent = if (q.has("realBuyPercentOfVolume") && !q.isNull("realBuyPercentOfVolume"))
            q.optDouble("realBuyPercentOfVolume", Double.NaN) else Double.NaN
        val sellPercent = if (q.has("realSellPercentOfVolume") && !q.isNull("realSellPercentOfVolume"))
            q.optDouble("realSellPercentOfVolume", Double.NaN) else Double.NaN

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(12), dp(13), dp(12))
            background = rounded(surface, dp(12), border)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(8)
            }
        }

        val interpretation = when {
            buyerPower.isNaN() -> "اطلاعات قدرت خریدار در دسترس نیست"
            buyerPower > 1.0 -> "قدرت خریدار حقیقی بیشتر است"
            buyerPower < 1.0 -> "قدرت فروشنده حقیقی بیشتر است"
            else -> "قدرت خریدار و فروشنده برابر است"
        }
        val emphasis = when {
            buyerPower.isNaN() -> muted
            buyerPower > 1.0 -> positive
            buyerPower < 1.0 -> negative
            else -> muted
        }

        card.addView(text(
            if (buyerPower.isNaN()) "نسبت قدرت: —" else "نسبت قدرت خریدار به فروشنده: ${number(buyerPower)}",
            14, emphasis, true
        ))
        card.addView(text(interpretation, 12, emphasis, true).apply {
            setPadding(0, dp(5), 0, dp(10))
        })

        if (!buyPercent.isNaN() && !sellPercent.isNaN()) {
            card.addView(text(
                "سهم خرید حقیقی: ${number(buyPercent)}٪    •    سهم فروش حقیقی: ${number(sellPercent)}٪",
                11, primary, false
            ).apply { setPadding(0, 0, 0, dp(8)) })

            val total = (buyPercent + sellPercent).coerceAtLeast(0.0)
            if (total > 0.0) {
                val bar = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutDirection = View.LAYOUT_DIRECTION_LTR
                    background = rounded(border, dp(6), border)
                    clipToOutline = true
                }
                val buyWeight = (buyPercent.coerceAtLeast(0.0) / total).toFloat().coerceIn(0f, 1f)
                val sellWeight = 1f - buyWeight
                if (buyWeight > 0f) bar.addView(View(this).apply {
                    setBackgroundColor(positive)
                }, LinearLayout.LayoutParams(0, dp(10), buyWeight))
                if (sellWeight > 0f) bar.addView(View(this).apply {
                    setBackgroundColor(negative)
                }, LinearLayout.LayoutParams(0, dp(10), sellWeight))
                card.addView(bar)
            }
        } else {
            card.addView(text("درصد خرید و فروش حقیقی در دسترس نیست.", 11, muted, false))
        }
        pageContent.addView(card)
        pageContent.addView(text(
            "این نسبت از سرانه خرید و فروش حقیقی محاسبه می‌شود و نماینده حجم صف یا عمق سفارش‌ها نیست.",
            10, muted, false
        ).apply { setPadding(0, 0, 0, dp(8)) })
    }

    private fun detailRow(label: String, value: String): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(10), dp(10), dp(10), dp(10)); background = rounded(surface, dp(9), border) }
        row.addView(text(label, 12, muted, false), LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(text(value, 12, primary, true))
        row.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) }
        return row
    }

    private fun rialToman(obj: JSONObject, key: String) = if (obj.has(key) && !obj.isNull(key)) number(obj.optDouble(key) / 10.0) else "—"
    private fun num(obj: JSONObject, key: String) = if (obj.has(key) && !obj.isNull(key)) number(obj.optDouble(key)) else "—"
    private fun pct(obj: JSONObject, key: String) = if (obj.has(key) && !obj.isNull(key)) percent(obj.optDouble(key)) else "—"

    private fun callMcp(name: String, args: JSONObject): JSONObject {
        val init = mcpPost(JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", "initialize")
            .put("params", JSONObject().put("protocolVersion", "2025-03-26").put("capabilities", JSONObject())
                .put("clientInfo", JSONObject().put("name", "BourseNama-Android").put("version", "1.1"))), null)
        val session = init.second
        mcpPost(JSONObject().put("jsonrpc", "2.0").put("method", "notifications/initialized"), session)
        val response = mcpPost(JSONObject().put("jsonrpc", "2.0").put("id", 2).put("method", "tools/call")
            .put("params", JSONObject().put("name", name).put("arguments", args)), session).first
        if (response.has("error")) throw IllegalStateException(response.optJSONObject("error")?.optString("message"))
        val result = response.optJSONObject("result") ?: throw IllegalStateException("پاسخ خالی از RavIndex")
        if (result.optBoolean("isError")) throw IllegalStateException(result.optJSONArray("content")?.optJSONObject(0)?.optString("text") ?: "خطای منبع")
        result.optJSONObject("structuredContent")?.let { return it }
        val txt = result.optJSONArray("content")?.optJSONObject(0)?.optString("text")
        if (!txt.isNullOrBlank()) return JSONObject(txt)
        throw IllegalStateException("ساختار پاسخ قابل شناسایی نیست")
    }

    private fun mcpPost(body: JSONObject, session: String?): Pair<JSONObject, String?> {
        val conn = (URL("https://mcp.ravindex.workers.dev/").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 20000; readTimeout = 30000; doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json, text/event-stream")
            if (!session.isNullOrBlank()) setRequestProperty("Mcp-Session-Id", session)
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP " + conn.responseCode)
            val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val sid = conn.getHeaderField("Mcp-Session-Id") ?: session
            if (raw.isBlank()) return Pair(JSONObject(), sid)
            val payload = if (raw.contains("data:")) raw.lineSequence().firstOrNull { it.startsWith("data:") }?.removePrefix("data:")?.trim() ?: raw else raw
            return Pair(JSONObject(payload), sid)
        } finally { conn.disconnect() }
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 17f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(Color.rgb(20, 24, 31))
        background = rounded(accent, dp(15), Color.rgb(232, 202, 145))
        elevation = dp(2).toFloat()
        minHeight = dp(50)
        setOnClickListener { action() }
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

        setIndexCard(indexValue, indexChange, indexCard, mainIndex)
        setIndexCard(equalValue, equalChange, equalCard, equalIndex)
        setIndexCard(farabourseValue, farabourseChange, farabourseCard, farabourseIndex)

        val trading = data.optJSONArray("trading")
        val market = (0 until (trading?.length() ?: 0))
            .mapNotNull { trading?.optJSONObject(it) }
            .firstOrNull { it.optString("segment") == "بازار" }
        tradeValue.text = market?.optDouble("tradeValueBillionToman")?.let { number(it) } ?: "—"
        tradeValueDetail.text = "میلیارد تومان"
        tradeVolume.text = market?.optDouble("tradeVolumeBillionShares")?.let { number(it) } ?: "—"
        tradeVolumeDetail.text = "میلیارد سهم"

        val fearGreed = data.optJSONObject("fearGreed")
        val score = fearGreed?.optInt("score")
        fearGreedValue.text = score?.let { "$it از ۱۰۰" } ?: "—"
        fearGreedDetail.text = fearGreed?.optString("labelFa", "") ?: ""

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
        BourseMarketWidget.updateAll(this)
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
            textSize = size * 1.25f
            setTextColor(color)
            setLineSpacing(dp(2).toFloat(), 1.0f)
            typeface = if (bold) Typeface.create("sans-serif-medium", Typeface.NORMAL)
                else Typeface.create("sans-serif", Typeface.NORMAL)
            if (bold) letterSpacing = 0.01f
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