package io.github.vogeljakob.turnus.domain

/**
 * Die Ampel-Logik der App – die einzige Stelle, an der sie definiert ist.
 * App-UI und Homescreen-Widget rechnen beide hierüber, damit sie nicht
 * auseinanderlaufen können.
 */
enum class Status { GREEN, YELLOW, RED }

const val DAY_MS = 86_400_000L

/** Ganze Tage seit der letzten Erledigung, nie negativ. */
fun daysSince(lastDone: Long, now: Long = System.currentTimeMillis()): Int =
    ((now - lastDone).coerceAtLeast(0L) / DAY_MS).toInt()

/**
 * Grün, solange weniger als [yellowDays] Tage vergangen sind, danach gelb,
 * ab [redDays] Tagen rot.
 */
fun statusOf(
    yellowDays: Int,
    redDays: Int,
    lastDone: Long,
    now: Long = System.currentTimeMillis(),
): Status {
    val days = daysSince(lastDone, now)
    return when {
        days < yellowDays -> Status.GREEN
        days < redDays -> Status.YELLOW
        else -> Status.RED
    }
}
