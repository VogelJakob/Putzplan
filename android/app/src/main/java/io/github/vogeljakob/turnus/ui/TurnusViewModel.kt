package io.github.vogeljakob.turnus.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.vogeljakob.turnus.data.AreaEntity
import io.github.vogeljakob.turnus.data.PlanEntity
import io.github.vogeljakob.turnus.data.TaskEntity
import io.github.vogeljakob.turnus.data.TurnusDatabase
import io.github.vogeljakob.turnus.seed.Seeder
import io.github.vogeljakob.turnus.seed.newId
import io.github.vogeljakob.turnus.domain.Status
import io.github.vogeljakob.turnus.domain.statusOf
import io.github.vogeljakob.turnus.widget.TurnusWidgetProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UiState(
    val plans: List<PlanEntity> = emptyList(),
    val activePlanId: String? = null,
    val areas: List<AreaEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val now: Long = System.currentTimeMillis(),
    val loading: Boolean = true,
) {
    val activePlan: PlanEntity? get() = plans.firstOrNull { it.id == activePlanId }

    fun statusOfTask(task: TaskEntity): Status =
        statusOf(task.yellowDays, task.redDays, task.lastDone, now)

    val yellowCount: Int get() = tasks.count { statusOfTask(it) == Status.YELLOW }
    val redCount: Int get() = tasks.count { statusOfTask(it) == Status.RED }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TurnusViewModel(app: Application) : AndroidViewModel(app) {

    private val appContext: Context = app.applicationContext
    private val dao = TurnusDatabase.get(app).dao()
    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val activePlanId = MutableStateFlow(prefs.getString(KEY_ACTIVE_PLAN, null))

    /** Tickt einmal pro Minute, damit die Ampel ohne Zutun weiterläuft. */
    private val now = MutableStateFlow(System.currentTimeMillis())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private val _highlight = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val highlight = _highlight.asSharedFlow()

    val state: StateFlow<UiState> =
        combine(dao.observePlans(), activePlanId, now) { plans, selected, nowMs ->
            Triple(plans, selected, nowMs)
        }.flatMapLatest { (plans, selected, nowMs) ->
            val resolved = plans.firstOrNull { it.id == selected }?.id ?: plans.firstOrNull()?.id
            if (resolved == null) {
                flowOf(UiState(plans = plans, now = nowMs, loading = false))
            } else {
                combine(dao.observeAreas(resolved), dao.observeTasks(resolved)) { areas, tasks ->
                    UiState(plans, resolved, areas, tasks, nowMs, false)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    init {
        viewModelScope.launch {
            Seeder.seedIfEmpty(dao)
            refreshWidget()
        }
        viewModelScope.launch {
            while (true) {
                delay(60_000)
                now.value = System.currentTimeMillis()
            }
        }
    }

    // ---- Aufgaben ----

    fun markDone(taskId: String) = launchAndRefresh {
        dao.markDone(taskId, System.currentTimeMillis())
        _messages.tryEmit("Als erledigt markiert ✓")
    }

    fun deleteTask(taskId: String) = launchAndRefresh {
        dao.deleteTask(taskId)
    }

    fun updateThresholds(taskId: String, yellowDays: Int, redDays: Int) = launchAndRefresh {
        val yellow = yellowDays.coerceAtLeast(0)
        // Rot muss hinter Gelb liegen, sonst wäre der gelbe Bereich leer.
        val red = redDays.coerceAtLeast(yellow + 1)
        dao.updateThresholds(taskId, yellow, red)
    }

    fun addTask(areaId: String, name: String) = launchAndRefresh {
        val planId = state.value.activePlanId ?: return@launchAndRefresh
        val clean = name.trim()
        if (clean.isEmpty()) {
            _messages.tryEmit("Bitte einen Namen eingeben")
            return@launchAndRefresh
        }
        dao.upsertTask(
            TaskEntity(
                id = newId(),
                planId = planId,
                areaId = areaId,
                name = clean,
                yellowDays = 5,
                redDays = 10,
                lastDone = System.currentTimeMillis(),
            ),
        )
        _messages.tryEmit("Aufgabe hinzugefügt ✓")
    }

    // ---- Bereiche ----

    fun addArea(name: String) = launchAndRefresh {
        val planId = state.value.activePlanId ?: return@launchAndRefresh
        val clean = name.trim()
        if (clean.isEmpty()) {
            _messages.tryEmit("Bitte einen Namen eingeben")
            return@launchAndRefresh
        }
        if (dao.areaNameExists(planId, clean) > 0) {
            _messages.tryEmit("Diesen Bereich gibt es schon")
            return@launchAndRefresh
        }
        dao.upsertArea(
            AreaEntity(
                id = newId(),
                planId = planId,
                name = clean,
                position = dao.nextAreaPosition(planId),
            ),
        )
        _messages.tryEmit("Bereich hinzugefügt ✓")
    }

    fun deleteArea(areaId: String) = launchAndRefresh {
        dao.deleteArea(areaId)
        _messages.tryEmit("Bereich gelöscht")
    }

    // ---- Pläne ----

    fun switchPlan(planId: String) {
        activePlanId.value = planId
        prefs.edit().putString(KEY_ACTIVE_PLAN, planId).apply()
    }

    fun addPlan(name: String) = launchAndRefresh {
        val clean = name.trim()
        if (clean.isEmpty()) {
            _messages.tryEmit("Bitte einen Namen eingeben")
            return@launchAndRefresh
        }
        val plan = PlanEntity(id = newId(), name = clean, position = dao.planCount())
        val area = AreaEntity(id = newId(), planId = plan.id, name = "Allgemein", position = 0)
        dao.insertPlanWithContent(plan, listOf(area), emptyList())
        switchPlan(plan.id)
        _messages.tryEmit("Plan erstellt ✓")
    }

    fun renamePlan(planId: String, name: String) = launchAndRefresh {
        val clean = name.trim()
        if (clean.isEmpty()) {
            _messages.tryEmit("Bitte einen Namen eingeben")
            return@launchAndRefresh
        }
        dao.renamePlan(planId, clean)
    }

    fun deletePlan(planId: String) = launchAndRefresh {
        if (dao.planCount() <= 1) {
            _messages.tryEmit("Der letzte Plan kann nicht gelöscht werden")
            return@launchAndRefresh
        }
        dao.deletePlan(planId)
        dao.plans().firstOrNull()?.let { switchPlan(it.id) }
        _messages.tryEmit("Plan gelöscht")
    }

    // ---- Zufällige Aufgabe ----

    /** Bevorzugt rote, sonst gelbe, sonst irgendeine Aufgabe des aktiven Plans. */
    fun pickRandomTask() {
        val current = state.value
        val tasks = current.tasks
        if (tasks.isEmpty()) {
            _messages.tryEmit("Keine Aufgaben vorhanden")
            return
        }
        val red = tasks.filter { current.statusOfTask(it) == Status.RED }
        val yellow = tasks.filter { current.statusOfTask(it) == Status.YELLOW }
        val pool = red.ifEmpty { yellow.ifEmpty { tasks } }
        _highlight.tryEmit(pool.random().id)
    }

    private fun launchAndRefresh(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            refreshWidget()
        }
    }

    private suspend fun refreshWidget() {
        TurnusWidgetProvider.refresh(appContext)
    }

    private companion object {
        const val PREFS = "turnus"
        const val KEY_ACTIVE_PLAN = "activePlanId"
    }
}
