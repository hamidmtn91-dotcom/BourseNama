package ir.boursenama.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

class BourseMarketWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { updateWidget(context, manager, it) }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, BourseMarketWidget::class.java)
            manager.getAppWidgetIds(component).forEach { updateWidget(context, manager, it) }
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_market_summary)
            val prefs = context.getSharedPreferences("boursenama_market", Context.MODE_PRIVATE)
            val raw = prefs.getString("last_json", null)
            val snapshot = runCatching { JSONObject(raw ?: "") }.getOrNull()
            val data = snapshot?.optJSONObject("data")
            val indices = data?.optJSONArray("indices")
            val byName = (0 until (indices?.length() ?: 0))
                .mapNotNull { indices?.optJSONObject(it) }
                .associateBy { it.optString("name") }

            setIndex(views, R.id.widget_index_value, R.id.widget_index_change, byName["شاخص کل بورس"])
            setIndex(views, R.id.widget_equal_value, R.id.widget_equal_change, byName["شاخص کل هم وزن"])
            setIndex(views, R.id.widget_fara_value, R.id.widget_fara_change, byName["شاخص کل فرابورس"])

            val date = snapshot?.optString("sessionDateJalali", "").orEmpty()
            val earlier = data?.optBoolean("fromEarlierSession", false) == true
            val status = when {
                snapshot == null -> "برای دریافت اطلاعات، برنامه را باز کنید"
                earlier -> "داده جلسه قبلی • $date"
                date.isNotBlank() -> "آخرین داده بازار • $date"
                else -> "آخرین داده ذخیره‌شده"
            }
            views.setContentDescription(R.id.widget_root, status)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                context, 7101, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(widgetId, views)
        }

        private fun setIndex(
            views: RemoteViews,
            valueId: Int,
            changeId: Int,
            item: JSONObject?
        ) {
            if (item == null || !item.has("value")) {
                views.setTextViewText(valueId, "—")
                views.setTextViewText(changeId, "—")
                views.setTextColor(changeId, Color.LTGRAY)
                return
            }
            val formatter = NumberFormat.getNumberInstance(Locale("fa", "IR")).apply {
                maximumFractionDigits = 2
                minimumFractionDigits = 0
            }
            val value = item.optDouble("value", Double.NaN)
            val change = item.optDouble("changePercent", Double.NaN)
            views.setTextViewText(valueId, if (value.isFinite()) formatter.format(value) else "—")
            views.setTextViewText(
                changeId,
                if (change.isFinite()) {
                    (if (change > 0) "+" else "") + formatter.format(change) + "%"
                } else "—"
            )
            val color = when {
                !change.isFinite() || change == 0.0 -> Color.LTGRAY
                change > 0 -> Color.rgb(70, 205, 145)
                else -> Color.rgb(245, 105, 105)
            }
            views.setTextColor(changeId, color)
        }
    }
}
