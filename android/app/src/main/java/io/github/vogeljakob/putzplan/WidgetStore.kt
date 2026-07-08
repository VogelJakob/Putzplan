package io.github.vogeljakob.putzplan

import android.content.Context
import org.json.JSONArray

/**
 * Hält den letzten von der Web-App gemeldeten Datenstand und berechnet
 * daraus die Ampel-Zähler – exakt gespiegelt zu getStatus() in index.html:
 * gelb ab yellowDays Tagen seit Erledigung, rot ab redDays Tagen.
 */
object WidgetStore {
    private const val PREFS = "putzplan_widget"
    private const val KEY_PLANS = "plans_json"
    private const val KEY_UPDATED = "updated_at"
    private const val DAY_MS = 86_400_000L

    data class Counts(val yellow: Int, val red: Int, val total: Int, val hasData: Boolean)

    fun save(context: Context, plansJson: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_PLANS, plansJson)
            .putLong(KEY_UPDATED, System.currentTimeMillis())
            .apply()
    }

    fun computeCounts(context: Context, now: Long = System.currentTimeMillis()): Counts {
        val json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PLANS, null) ?: return Counts(0, 0, 0, false)
        return try {
            var yellow = 0
            var red = 0
            var total = 0
            val plans = JSONArray(json)
            for (i in 0 until plans.length()) {
                val tasks = plans.getJSONObject(i).optJSONArray("tasks") ?: continue
                for (j in 0 until tasks.length()) {
                    val task = tasks.getJSONObject(j)
                    val lastDone = task.optLong("lastDone", now)
                    val yellowDays = task.optInt("yellowDays", Int.MAX_VALUE)
                    val redDays = task.optInt("redDays", Int.MAX_VALUE)
                    val days = ((now - lastDone).coerceAtLeast(0L) / DAY_MS).toInt()
                    when {
                        days >= redDays -> red++
                        days >= yellowDays -> yellow++
                    }
                    total++
                }
            }
            Counts(yellow, red, total, total > 0)
        } catch (e: Exception) {
            Counts(0, 0, 0, false)
        }
    }
}
