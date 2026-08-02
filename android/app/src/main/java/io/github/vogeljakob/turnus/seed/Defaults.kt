package io.github.vogeljakob.turnus.seed

import io.github.vogeljakob.turnus.data.AreaEntity
import io.github.vogeljakob.turnus.data.PlanEntity
import io.github.vogeljakob.turnus.data.TaskEntity
import io.github.vogeljakob.turnus.data.TurnusDao
import java.util.UUID

/** Bereich + Aufgaben, wie sie beim allerersten Start angelegt werden. */
private data class SeedTask(val name: String, val yellowDays: Int, val redDays: Int)

private val SEED: List<Pair<String, List<SeedTask>>> = listOf(
    "Küche" to listOf(
        SeedTask("Spüle & Wasserhahn putzen/entkalken", 3, 6),
        SeedTask("Herdplatte abwischen", 3, 6),
        SeedTask("Arbeitsfläche freiräumen und wischen", 2, 4),
        SeedTask("Kühlschrank: ein Fach reinigen", 14, 30),
        SeedTask("Spülmaschine ein-/ausräumen", 1, 2),
        SeedTask("Mülleimer leeren + neue Tüte", 2, 4),
        SeedTask("Schränke außen abwischen", 14, 30),
        SeedTask("Toaster/Wasserkocher + Krümelfach", 7, 14),
    ),
    "Bad" to listOf(
        SeedTask("Waschbecken + Armatur", 3, 6),
        SeedTask("Toilette (innen + außen)", 3, 6),
        SeedTask("Spiegel putzen", 5, 10),
        SeedTask("Duschkabine/Wanne abziehen", 4, 8),
        SeedTask("Handtücher wechseln", 5, 9),
        SeedTask("Ablagen/Regal aufräumen", 7, 14),
        SeedTask("Mülleimer leeren", 4, 8),
        SeedTask("Fenster/Fensterbank", 21, 45),
    ),
    "Flur" to listOf(
        SeedTask("Schuhe sortieren", 10, 21),
        SeedTask("Garderobe/Kleiderhaken aufräumen", 10, 21),
        SeedTask("Boden saugen/wischen", 5, 10),
        SeedTask("Spiegel putzen", 10, 21),
        SeedTask("Post/Zettel-Stapel sortieren", 5, 10),
        SeedTask("Schlüsselbrett/Ablage aufräumen", 10, 21),
    ),
    "Zimmer" to listOf(
        SeedTask("Schreibtisch freiräumen", 3, 6),
        SeedTask("Nachttisch aufräumen", 5, 10),
        SeedTask("Bett frisch beziehen", 7, 14),
        SeedTask("Wäsche zusammenlegen", 3, 6),
        SeedTask("Kabelsalat am Schreibtisch ordnen", 14, 30),
        SeedTask("Eine Schublade ausmisten", 21, 45),
        SeedTask("Fensterbank/Fenster putzen", 14, 30),
        SeedTask("Bücher-/Ablagestapel sortieren", 10, 21),
    ),
)

object Seeder {

    /** Legt den Startplan an, solange noch überhaupt kein Plan existiert. */
    suspend fun seedIfEmpty(dao: TurnusDao) {
        if (dao.planCount() > 0) return

        val now = System.currentTimeMillis()
        val plan = PlanEntity(id = newId(), name = "Wohnung", position = 0)
        val areas = mutableListOf<AreaEntity>()
        val tasks = mutableListOf<TaskEntity>()

        SEED.forEachIndexed { index, (areaName, seedTasks) ->
            val area = AreaEntity(
                id = newId(),
                planId = plan.id,
                name = areaName,
                position = index,
            )
            areas += area
            seedTasks.forEach { seed ->
                tasks += TaskEntity(
                    id = newId(),
                    planId = plan.id,
                    areaId = area.id,
                    name = seed.name,
                    yellowDays = seed.yellowDays,
                    redDays = seed.redDays,
                    lastDone = now,
                )
            }
        }

        dao.insertPlanWithContent(plan, areas, tasks)
    }
}

fun newId(): String = UUID.randomUUID().toString()
