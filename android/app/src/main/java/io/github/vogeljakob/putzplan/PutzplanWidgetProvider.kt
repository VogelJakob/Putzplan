package io.github.vogeljakob.putzplan

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class PutzplanWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        update(context, manager, ids)
    }

    override fun onEnabled(context: Context) {
        // Auch ohne App-Start regelmäßig neu berechnen (Aufgaben werden
        // mit der Zeit gelb/rot, ohne dass sich die Daten ändern).
        WidgetUpdateWorker.schedule(context)
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, PutzplanWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) update(context, manager, ids)
        }

        private fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val counts = WidgetStore.computeCounts(context)
            val res = context.resources

            val statusColor = when {
                !counts.hasData -> res.getColor(R.color.widget_gray, null)
                counts.red > 0 -> res.getColor(R.color.status_red, null)
                counts.yellow > 0 -> res.getColor(R.color.status_yellow, null)
                else -> res.getColor(R.color.status_green, null)
            }
            val text = when {
                !counts.hasData -> context.getString(R.string.widget_no_data)
                counts.red == 0 && counts.yellow == 0 -> context.getString(R.string.widget_all_green)
                else -> context.getString(R.string.widget_counts, counts.yellow, counts.red)
            }

            val pending = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_putzplan)
                views.setInt(R.id.widgetDot, "setColorFilter", statusColor)
                views.setTextViewText(R.id.widgetText, text)
                views.setOnClickPendingIntent(R.id.widgetRoot, pending)
                manager.updateAppWidget(id, views)
            }
        }
    }
}
