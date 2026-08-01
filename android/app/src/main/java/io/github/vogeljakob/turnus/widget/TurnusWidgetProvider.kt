package io.github.vogeljakob.turnus.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.github.vogeljakob.turnus.MainActivity
import io.github.vogeljakob.turnus.R
import io.github.vogeljakob.turnus.data.TurnusDatabase
import io.github.vogeljakob.turnus.domain.Status
import io.github.vogeljakob.turnus.domain.statusOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TurnusWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // Der Datenbankzugriff darf nicht auf dem Main-Thread laufen, also
        // hält goAsync() den Broadcast offen, bis die Coroutine fertig ist.
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                refresh(appContext)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        // Auch ohne App-Start regelmäßig neu berechnen: Aufgaben werden mit
        // der Zeit gelb und rot, ohne dass sich die Daten ändern.
        WidgetUpdateWorker.schedule(context)
    }

    companion object {

        /** Liest die Ampel-Zähler über alle Pläne und zeichnet alle Widgets neu. */
        suspend fun refresh(context: Context) {
            val tasks = TurnusDatabase.get(context).dao().allTasks()
            val now = System.currentTimeMillis()

            var yellow = 0
            var red = 0
            tasks.forEach { task ->
                when (statusOf(task.yellowDays, task.redDays, task.lastDone, now)) {
                    Status.YELLOW -> yellow++
                    Status.RED -> red++
                    Status.GREEN -> Unit
                }
            }

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, TurnusWidgetProvider::class.java),
            )
            if (ids.isEmpty()) return

            val res = context.resources
            val hasData = tasks.isNotEmpty()
            val statusColor = when {
                !hasData -> res.getColor(R.color.widget_gray, null)
                red > 0 -> res.getColor(R.color.status_red, null)
                yellow > 0 -> res.getColor(R.color.status_yellow, null)
                else -> res.getColor(R.color.status_green, null)
            }
            val text = when {
                !hasData -> context.getString(R.string.widget_no_data)
                red == 0 && yellow == 0 -> context.getString(R.string.widget_all_green)
                else -> context.getString(R.string.widget_counts, yellow, red)
            }

            val pending = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_turnus)
                views.setInt(R.id.widgetDot, "setColorFilter", statusColor)
                views.setTextViewText(R.id.widgetText, text)
                views.setOnClickPendingIntent(R.id.widgetRoot, pending)
                manager.updateAppWidget(id, views)
            }
        }
    }
}
