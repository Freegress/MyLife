package com.mylife.efficiency.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.*
import com.mylife.efficiency.ui.screens.calendar.defaultEventStart
import com.mylife.efficiency.ui.screens.calendar.weekDaysOf
import com.mylife.efficiency.ui.screens.habits.HabitDayCell
import com.mylife.efficiency.ui.screens.habits.rememberHabitCheckIn
import com.mylife.efficiency.ui.screens.tasks.PlanFilters
import com.mylife.efficiency.ui.screens.tools.AnniversaryRow
import com.mylife.efficiency.ui.screens.tasks.TaskFilter
import com.mylife.efficiency.ui.theme.*
import com.mylife.efficiency.ui.util.DateTimeFormat
import com.mylife.efficiency.domain.model.Task
import kotlinx.coroutines.delay
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

@Composable
fun HomeScreen(
    onCreateTask: (LocalDate?) -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenHabit: (Long) -> Unit,
    onOpenEvent: (Long) -> Unit,
    onOpenAnniversaries: () -> Unit,
    modifier: Modifier = Modifier,
    creationOpen: Boolean = false,
    onDismissCreate: () -> Unit = {},
    onCreateHabit: () -> Unit = {},
    onCreateEvent: (Instant) -> Unit = {},
    viewModel: HomeViewModel = viewModel(factory = AppViewModelFactory.factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val checkIn = rememberHabitCheckIn(viewModel.recorder)
    Agenda(
        state, onSelect = viewModel::selectDate, onOpenAnniversaries = onOpenAnniversaries,
        onOpen = { entry ->
            when (entry) {
                is HomeTaskEntry -> onOpenTask(entry.task.id)
                is HomeHabitEntry -> onOpenHabit(entry.habit.id)
                is HomeEventEntry -> onOpenEvent(entry.event.id)
            }
        },
        onCheck = { date, entry ->
            when (entry) {
                is HomeTaskEntry -> viewModel.setDone(entry.task, !entry.done)
                is HomeHabitEntry -> if (date == state.today) {
                    checkIn(entry.habit, HabitDayCell(date, entry.state, true, true, entry.record?.value))
                }
                is HomeEventEntry -> Unit
            }
        },
        onMove = viewModel::move,
        clock = viewModel.clock,
        onAdd = { onCreateTask(state.selected.takeUnless { it == state.today }) },
        modifier = modifier,
    )
    if (creationOpen) {
        CreationDialog(onDismissCreate) { kind ->
            onDismissCreate()
            when (kind) {
                HomeEntryKind.TASK -> onCreateTask(state.selected.takeUnless { it == state.today })
                HomeEntryKind.HABIT -> onCreateHabit()
                HomeEntryKind.EVENT -> onCreateEvent(defaultEventStart(state.selected, viewModel.clock.instant(), state.zone))
            }
        }
    }
}

@Composable
internal fun Agenda(
    state: HomeUiState,
    onSelect: (LocalDate?) -> Unit,
    onOpen: (HomeDayEntry) -> Unit,
    onCheck: (LocalDate, HomeDayEntry) -> Unit,
    onOpenAnniversaries: () -> Unit,
    modifier: Modifier = Modifier,
    onMove: (Task, Instant) -> Unit = { _, _ -> },
    onAdd: () -> Unit = {},
    clock: Clock = Clock.systemDefaultZone(),
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf<TaskFilter?>(TaskFilter.TODAY) }
    val now by produceState(clock.instant(), clock) {
        while (true) {
            value = clock.instant()
            delay(60_000L - value.toEpochMilli() % 60_000L)
        }
    }
    val dates = remember(expanded, state.selected, state.firstDay) {
        if (expanded) homeDateRange(state.selected, state.firstDay)
        else weekDaysOf(state.selected, state.firstDay)
    }
    val acrossDates = filter == TaskFilter.ALL || filter == TaskFilter.UNDONE || filter == TaskFilter.DONE
    val groups = remember(state, filter) {
        val source = if (acrossDates) state.allEntries else state.entries
        agendaDates(state.selected, state.today, state.firstDay, filter, source.keys).associateWith {
            applyHomeFilter(source[it].orEmpty(), filter)
        }.filterValues { it.isNotEmpty() }
    }

    val paper = MaterialTheme.colorScheme.surfaceContainerLowest
    val edge = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
        item("dates") {
            DateStrip(
                dates, state.selected, state.today, expanded, onExpand = { expanded = it },
                onSelect = { day ->
                    onSelect(day)
                    filter = if (day == state.today) TaskFilter.TODAY else null
                },
            ) { day ->
                if (expanded && day in state.anniversaries) {
                    Icon(SoftIcons.Heart, stringResource(R.string.tools_anniversaries),
                        Modifier.size(10.dp), tint = LocalHighlight.current)
                } else {
                    AgendaMarkers(state.entries[day].orEmpty(), state.categories, expanded)
                }
            }
        }
        if (expanded) {
            itemsIndexed(state.anniversaries[state.selected].orEmpty(), key = { _, date -> date.id }) { _, date ->
                AnniversaryRow(date, state.today, edge.padding(bottom = 8.dp), onOpenAnniversaries)
            }
        }
        item("filters") {
            Box(edge.background(paper, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).padding(top = 7.dp)) {
                PlanFilters(filter) {
                    onSelect(null)
                    filter = it
                }
            }
        }
        if (groups.isEmpty()) {
            item("empty") {
                Column(edge.background(paper).padding(vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val accent = LocalHighlight.current
                    Box(Modifier.size(52.dp).background(accent.copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center) {
                        Icon(SoftIcons.Calendar, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(
                        stringResource(if (filter == TaskFilter.DONE || filter == TaskFilter.UNDONE)
                            R.string.home_filter_empty_title else R.string.daily_empty),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (filter != TaskFilter.DONE) {
                        FilledTonalButton(onClick = onAdd, colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.onSurface, contentColor = MaterialTheme.colorScheme.surface,
                        )) {
                            Icon(SoftIcons.Add, null, Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(stringResource(R.string.task_new_title))
                        }
                    }
                }
            }
        }
        groups.forEach { (date, entries) ->
            if (filter == TaskFilter.WEEK || acrossDates) {
                item("date-$date") {
                    Text(DateTimeFormat.monthDayWeekOf(date),
                        modifier = edge.background(paper).padding(start = 18.dp, top = 10.dp, bottom = 2.dp),
                        style = MaterialTheme.typography.titleSmall)
                }
            }
            val marker = if (date == state.today && filter != TaskFilter.DONE)
                entries.indexOfFirst { it.startAt?.isAfter(now) != false }.let { if (it == -1) entries.size else it }
            else -1
            itemsIndexed(entries, key = { _, entry -> "$date-${entry.key}" }) { index, entry ->
                if (index == marker) NowLine(now, state.zone, edge.background(paper))
                TimelineRow(
                    entry, state.categories[entry.categoryId], state.zone,
                    first = index == 0, last = index == entries.lastIndex,
                    onOpen = { onOpen(entry) },
                    onCheck = when {
                        entry is HomeEventEntry -> null
                        entry is HomeHabitEntry && date != state.today -> null
                        else -> ({ onCheck(date, entry) })
                    },
                    modifier = edge.background(paper),
                    onMove = onMove,
                )
            }
            if (marker == entries.size) {
                item("now-$date") { NowLine(now, state.zone, edge.background(paper)) }
            }
        }
        item("end") {
            Spacer(edge.height(18.dp).background(paper, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)))
        }
    }
}

private fun HomeEntryKind.icon() = when (this) {
    HomeEntryKind.TASK -> SoftIcons.Task
    HomeEntryKind.HABIT -> SoftIcons.Bolt
    HomeEntryKind.EVENT -> SoftIcons.Calendar
}

@Composable
private fun CreationDialog(onDismiss: () -> Unit, onSelect: (HomeEntryKind) -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.daily_create), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(SoftIcons.Close, stringResource(R.string.home_filter_close)) }
                }
                HomeEntryKind.entries.forEach { kind ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(CircleShape).clickable { onSelect(kind) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(42.dp).background(if (kind == HomeEntryKind.HABIT) LocalHighlight.current else Ink, CircleShape),
                            contentAlignment = Alignment.Center) {
                            Icon(kind.icon(), null, tint = if (kind == HomeEntryKind.HABIT) Ink else Paper)
                        }
                        val label = when (kind) {
                            HomeEntryKind.TASK -> R.string.task_new_title
                            HomeEntryKind.HABIT -> R.string.habit_new_title
                            HomeEntryKind.EVENT -> R.string.event_new_title
                        }
                        Text(stringResource(label), Modifier.weight(1f).padding(start = 12.dp))
                        Icon(SoftIcons.Outward, null, Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
