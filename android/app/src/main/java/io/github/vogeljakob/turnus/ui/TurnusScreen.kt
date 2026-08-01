package io.github.vogeljakob.turnus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vogeljakob.turnus.R
import io.github.vogeljakob.turnus.data.AreaEntity
import io.github.vogeljakob.turnus.data.PlanEntity
import io.github.vogeljakob.turnus.data.TaskEntity
import io.github.vogeljakob.turnus.domain.Status
import io.github.vogeljakob.turnus.domain.daysSince
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Die Liste wird flach aufgebaut, damit "Zufällige Aufgabe" den Index der
 * getroffenen Zeile kennt und dorthin scrollen kann.
 */
private sealed interface ListRow {
    data class AreaHeader(val area: AreaEntity, val yellow: Int, val red: Int) : ListRow
    data class AddTask(val area: AreaEntity) : ListRow
    data class TaskItem(val task: TaskEntity, val status: Status, val days: Int) : ListRow
    data object AddArea : ListRow
}

private fun keyOf(row: ListRow): String = when (row) {
    is ListRow.AreaHeader -> "header-${row.area.id}"
    is ListRow.AddTask -> "addtask-${row.area.id}"
    is ListRow.TaskItem -> "task-${row.task.id}"
    ListRow.AddArea -> "addarea"
}

private fun buildRows(state: UiState, expanded: Map<String, Boolean>): List<ListRow> = buildList {
    state.areas.forEach { area ->
        val areaTasks = state.tasks.filter { it.areaId == area.id }
        var yellow = 0
        var red = 0
        areaTasks.forEach {
            when (state.statusOfTask(it)) {
                Status.YELLOW -> yellow++
                Status.RED -> red++
                Status.GREEN -> Unit
            }
        }
        add(ListRow.AreaHeader(area, yellow, red))
        // Bereiche sind standardmäßig aufgeklappt.
        if (expanded[area.id] != false) {
            add(ListRow.AddTask(area))
            areaTasks.forEach {
                add(ListRow.TaskItem(it, state.statusOfTask(it), daysSince(it.lastDone, state.now)))
            }
        }
    }
    add(ListRow.AddArea)
}

private fun metaText(days: Int): String = when {
    days <= 0 -> "heute erledigt"
    days == 1 -> "vor 1 Tag"
    else -> "vor $days Tagen"
}

private fun colorOf(status: Status): Color = when (status) {
    Status.GREEN -> StatusGreen
    Status.YELLOW -> StatusYellow
    Status.RED -> StatusRed
}

@Composable
fun TurnusScreen(vm: TurnusViewModel) {
    val state by vm.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    val drafts = remember { mutableStateMapOf<String, String>() }
    var newAreaDraft by remember { mutableStateOf("") }
    var highlighted by remember { mutableStateOf<String?>(null) }

    var showNewPlan by remember { mutableStateOf(false) }
    var renamePlanTarget by remember { mutableStateOf<PlanEntity?>(null) }
    var deletePlanTarget by remember { mutableStateOf<PlanEntity?>(null) }
    var settingsTask by remember { mutableStateOf<TaskEntity?>(null) }
    var deleteAreaTarget by remember { mutableStateOf<AreaEntity?>(null) }

    val rows = buildRows(state, expanded)
    val currentRows = rememberUpdatedState(rows)

    LaunchedEffect(Unit) {
        vm.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    LaunchedEffect(Unit) {
        vm.highlight.collect { taskId ->
            val task = vm.state.value.tasks.firstOrNull { it.id == taskId } ?: return@collect
            expanded[task.areaId] = true
            highlighted = taskId
            // Warten, bis die aufgeklappte Zeile tatsächlich in der Liste steht.
            val index = withTimeoutOrNull(1_000) {
                snapshotFlow {
                    currentRows.value.indexOfFirst {
                        it is ListRow.TaskItem && it.task.id == taskId
                    }
                }.first { it >= 0 }
            }
            if (index != null) listState.animateScrollToItem(index)
            delay(1_600)
            if (highlighted == taskId) highlighted = null
        }
    }

    Scaffold(
        containerColor = AppBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            Header(state)
            PlanBar(
                state = state,
                onSwitch = vm::switchPlan,
                onNew = { showNewPlan = true },
                onRename = { renamePlanTarget = state.activePlan },
                onDelete = { deletePlanTarget = state.activePlan },
            )
            Button(
                onClick = vm::pickRandomTask,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    "ZUFÄLLIGE AUFGABE",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                )
            }
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 40.dp),
            ) {
                items(rows.size, key = { keyOf(rows[it]) }) { index ->
                    when (val row = rows[index]) {
                        is ListRow.AreaHeader -> AreaHeaderRow(
                            row = row,
                            expanded = expanded[row.area.id] != false,
                            onToggle = {
                                expanded[row.area.id] = expanded[row.area.id] == false
                            },
                            onDelete = { deleteAreaTarget = row.area },
                        )

                        is ListRow.AddTask -> InlineAddRow(
                            value = drafts[row.area.id].orEmpty(),
                            onValueChange = { drafts[row.area.id] = it },
                            placeholder = "Neue Aufgabe …",
                            buttonLabel = "+ Aufgabe",
                            onSubmit = {
                                vm.addTask(row.area.id, drafts[row.area.id].orEmpty())
                                drafts[row.area.id] = ""
                            },
                        )

                        is ListRow.TaskItem -> TaskRow(
                            row = row,
                            highlighted = highlighted == row.task.id,
                            onDone = { vm.markDone(row.task.id) },
                            onSettings = { settingsTask = row.task },
                        )

                        ListRow.AddArea -> InlineAddRow(
                            value = newAreaDraft,
                            onValueChange = { newAreaDraft = it },
                            placeholder = "Neuer Bereich (z. B. Balkon) …",
                            buttonLabel = "+ Bereich",
                            onSubmit = {
                                vm.addArea(newAreaDraft)
                                newAreaDraft = ""
                            },
                            modifier = Modifier.padding(top = 16.dp),
                        )
                    }
                }
            }
        }
    }

    if (showNewPlan) {
        NameDialog(
            title = "Neuer Plan",
            label = "Name",
            initial = "Neuer Plan",
            confirmLabel = "Erstellen",
            onDismiss = { showNewPlan = false },
            onConfirm = {
                vm.addPlan(it)
                showNewPlan = false
            },
        )
    }

    renamePlanTarget?.let { plan ->
        NameDialog(
            title = "Plan umbenennen",
            label = "Name",
            initial = plan.name,
            onDismiss = { renamePlanTarget = null },
            onConfirm = {
                vm.renamePlan(plan.id, it)
                renamePlanTarget = null
            },
        )
    }

    deletePlanTarget?.let { plan ->
        ConfirmDialog(
            title = "Plan löschen",
            message = "\"${plan.name}\" mit allen Bereichen und Aufgaben löschen?",
            onDismiss = { deletePlanTarget = null },
            onConfirm = {
                vm.deletePlan(plan.id)
                deletePlanTarget = null
            },
        )
    }

    deleteAreaTarget?.let { area ->
        ConfirmDialog(
            title = "Bereich löschen",
            message = "\"${area.name}\" mit allen Aufgaben darin löschen?",
            onDismiss = { deleteAreaTarget = null },
            onConfirm = {
                vm.deleteArea(area.id)
                deleteAreaTarget = null
            },
        )
    }

    settingsTask?.let { task ->
        TaskSettingsDialog(
            task = task,
            onDismiss = { settingsTask = null },
            onDelete = {
                vm.deleteTask(task.id)
                settingsTask = null
            },
            onConfirm = { yellow, red ->
                vm.updateThresholds(task.id, yellow, red)
                settingsTask = null
            },
        )
    }
}

@Composable
private fun Header(state: UiState) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp)) {
        Text(
            "STATUS-MONITOR",
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            letterSpacing = 1.6.sp,
            fontWeight = FontWeight.SemiBold,
            color = Accent,
        )
        Text(
            stringResource(R.string.app_name_upper),
            fontFamily = FontFamily.Monospace,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = TextMain,
        )
        Spacer(Modifier.height(4.dp))
        Row {
            Text("${state.yellowCount}", color = StatusYellow, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(" gelb · ", color = TextDim, fontSize = 13.sp)
            Text("${state.redCount}", color = StatusRed, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(" kritisch · ${state.tasks.size} gesamt", color = TextDim, fontSize = 13.sp)
        }
    }
}

@Composable
private fun PlanBar(
    state: UiState,
    onSwitch: (String) -> Unit,
    onNew: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var planMenu by remember { mutableStateOf(false) }
    var actionMenu by remember { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            OutlinedButton(
                onClick = { planMenu = true },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    state.activePlan?.name ?: "Kein Plan",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = TextMain,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text("  ▾", color = TextDim)
            }
            DropdownMenu(expanded = planMenu, onDismissRequest = { planMenu = false }) {
                state.plans.forEach { plan ->
                    DropdownMenuItem(
                        text = { Text(plan.name) },
                        onClick = {
                            onSwitch(plan.id)
                            planMenu = false
                        },
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Box {
            OutlinedButton(
                onClick = { actionMenu = true },
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Text("⋯", color = TextDim, fontSize = 18.sp)
            }
            DropdownMenu(expanded = actionMenu, onDismissRequest = { actionMenu = false }) {
                DropdownMenuItem(
                    text = { Text("Neuer Plan") },
                    onClick = { actionMenu = false; onNew() },
                )
                DropdownMenuItem(
                    text = { Text("Plan umbenennen") },
                    onClick = { actionMenu = false; onRename() },
                )
                DropdownMenuItem(
                    text = { Text("Plan löschen", color = StatusRed) },
                    onClick = { actionMenu = false; onDelete() },
                )
            }
        }
    }
}

@Composable
private fun AreaHeaderRow(
    row: ListRow.AreaHeader,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val countLabel = when {
        row.red > 0 -> "${row.red} kritisch"
        row.yellow > 0 -> "${row.yellow} gelb"
        else -> "alles grün"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp)
            .background(CardBgAlt, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (expanded) "▾" else "▸", color = TextDim, fontSize = 12.sp)
        Spacer(Modifier.width(8.dp))
        Text(
            row.area.name.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            color = TextMain,
            modifier = Modifier.weight(1f),
        )
        Text(countLabel, color = TextDim, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text("✕", color = TextDim, fontSize = 13.sp)
        }
    }
}

@Composable
private fun TaskRow(
    row: ListRow.TaskItem,
    highlighted: Boolean,
    onDone: () -> Unit,
    onSettings: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .background(if (highlighted) Accent.copy(alpha = 0.16f) else CardBg)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(10.dp)
                .background(colorOf(row.status), CircleShape),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(row.task.name, color = TextMain, fontSize = 14.sp)
            Text(
                metaText(row.days),
                color = TextDim,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = onDone,
            shape = RoundedCornerShape(6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = StatusGreen.copy(alpha = 0.14f),
                contentColor = StatusGreen,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text("Erledigt", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        TextButton(onClick = onSettings, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text("⚙", color = TextDim, fontSize = 15.sp)
        }
    }
}

@Composable
private fun InlineAddRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    buttonLabel: String,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .background(CardBg)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, fontSize = 13.sp, color = TextDim) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = onSubmit,
            shape = RoundedCornerShape(6.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            Text(buttonLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}
