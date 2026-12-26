package com.mylife.efficiency.ui.screens.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.mylife.efficiency.domain.model.Reminder
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.Anniversary
import com.mylife.efficiency.domain.model.AnniversaryIcon
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.*
import com.mylife.efficiency.ui.theme.*
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.launch

private val fullDate = DateTimeFormatter.ofPattern("yyyy年M月d日")

private fun AnniversaryIcon.symbol() = when (this) {
    AnniversaryIcon.STAR -> SoftIcons.Star
    AnniversaryIcon.HEART -> SoftIcons.Heart
    AnniversaryIcon.BIRTHDAY -> SoftIcons.Cake
}

@Composable
internal fun AnniversariesScreen(
    viewModel: PlannerViewModel = viewModel(factory = AppViewModelFactory.factory),
) {
    val state by viewModel.dates.collectAsStateWithLifecycle()
    AnniversaryContent(state, viewModel::save, viewModel::delete)
}

@Composable
internal fun AnniversaryContent(
    state: AnniversaryList,
    save: suspend (Anniversary) -> Unit,
    delete: suspend (String) -> Unit,
) {
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val newItem = { editingId = "" }
    Box(Modifier.fillMaxSize()) {
        if (state.items.isEmpty()) {
            Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(SoftIcons.Heart, null, Modifier.size(48.dp), tint = LocalHighlight.current)
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.anniversary_empty), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.anniversary_intro), modifier = Modifier.padding(top = 5.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.items, key = { it.id }) { item ->
                    AnniversaryRow(item, state.today, Modifier.animateItem()) { editingId = item.id }
                }
            }
        }
        AddFab(newItem, stringResource(R.string.anniversary_add), Modifier.align(Alignment.BottomEnd).padding(20.dp))
    }
    editingId?.let { id ->
        val original = state.items.firstOrNull { it.id == id }
        if (id.isEmpty() || original != null) {
            AnniversaryEditor(original, state.today, { editingId = null }, save, delete)
        }
    }
}

@Composable
internal fun AnniversaryRow(item: Anniversary, today: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val days = item.daysFrom(today)
    val accent = lerp(LocalHighlight.current, scheme.onSurface, if (LocalIsDarkTheme.current) 0.18f else 0.33f)
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(scheme.surfaceContainerLowest)
            .clickable(onClick = onClick).padding(horizontal = 15.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp).background(highlightBrush(), CircleShape), contentAlignment = Alignment.Center) {
            Icon(item.icon.symbol(), null, Modifier.size(23.dp), tint = readableOn(LocalHighlight.current))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(item.title, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(item.date.format(fullDate), fontSize = 12.sp, lineHeight = 18.sp, color = scheme.onSurfaceVariant)
            item.reminderDaysBefore?.let { lead ->
                val whenText = if (lead == 0) "当天" else "提前${lead}天"
                Text("$whenText ${Reminder.timeOf(item.reminderMinutes)} 提醒",
                    fontSize = 12.sp, lineHeight = 18.sp, color = accent)
            }
        }
        if (days == 0L) {
            Text(stringResource(R.string.task_filter_today), fontSize = 19.sp, color = accent)
        } else {
            Column(horizontalAlignment = Alignment.End) {
                Text(abs(days).toString(), fontSize = 29.sp, lineHeight = 33.sp,
                    color = if (days > 0) accent else scheme.onSurfaceVariant)
                Text(stringResource(if (days > 0) R.string.anniversary_left else R.string.anniversary_elapsed),
                    color = scheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
    }
}

private enum class DatePanel { DATE, ICON, REMINDER, NOTES, DELETE }

@Composable
private fun AnniversaryEditor(
    original: Anniversary?,
    today: LocalDate,
    dismiss: () -> Unit,
    save: suspend (Anniversary) -> Unit,
    delete: suspend (String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(original?.title.orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(original?.notes.orEmpty()) }
    var date by rememberSaveable { mutableStateOf(original?.date ?: today) }
    var icon by rememberSaveable { mutableStateOf(original?.icon ?: AnniversaryIcon.STAR) }
    var lead by rememberSaveable { mutableStateOf(original?.reminderDaysBefore) }
    var minutes by rememberSaveable { mutableIntStateOf(original?.reminderMinutes ?: 540) }
    var panel by rememberSaveable { mutableStateOf<DatePanel?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val close = { panel = null }
    fun commit(block: suspend () -> Unit) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                block()
                dismiss()
            } catch (_: IOException) {
                error = R.string.anniversary_write_error
            } finally {
                saving = false
            }
        }
    }
    val delta = date.toEpochDay() - today.toEpochDay()
    val countdown = when {
        delta > 0 -> stringResource(R.string.anniversary_days, delta)
        delta < 0 -> stringResource(R.string.anniversary_past, -delta)
        else -> stringResource(R.string.task_filter_today)
    }
    val elapsed = lead?.let { date.minusDays(it.toLong()).atTime(Reminder.timeOf(minutes))
        .isBefore(java.time.LocalDateTime.now()) } == true
    val reminderLabel = lead?.let { if (it == 0) "当天" else "提前${it}天" }
    Dialog(onDismissRequest = { if (!saving) dismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        FloatingEditorCard(
            header = stringResource(if (original == null) R.string.anniversary_add else R.string.anniversary_edit),
            title = title, titleLabel = stringResource(R.string.anniversary_title),
            placeholder = stringResource(R.string.anniversary_title),
            subtitle = date.format(fullDate) + "  ·  " + countdown + (reminderLabel?.let { "  ·  $it ${Reminder.timeOf(minutes)}" } ?: ""),
            onTitle = { title = it; error = null },
            onSubtitle = { panel = DatePanel.DATE },
            onNotes = { panel = DatePanel.NOTES }, hasNotes = notes.isNotBlank(),
            onSave = {
                if (title.isBlank()) {
                    error = R.string.anniversary_title_error
                } else {
                    val item = Anniversary(title.trim(), date.toEpochDay(), icon, notes, original?.id ?: UUID.randomUUID().toString(),
                        reminderDaysBefore = lead, reminderMinutes = minutes)
                    commit { save(item) }
                }
            },
            onCancel = dismiss, saving = saving, error = error?.let { stringResource(it) } ?: if (elapsed) "提醒时间已过，保存后不会补发" else null,
            onDelete = if (original != null) ({ panel = DatePanel.DELETE }) else null,
        ) { palette ->
            EditorAction(SoftIcons.Calendar, stringResource(R.string.anniversary_date), palette.glass) {
                panel = DatePanel.DATE
            }
            EditorAction(icon.symbol(), "图标", palette.glass) { panel = DatePanel.ICON }
            EditorAction(SoftIcons.Bell, reminderLabel ?: "提醒",
                if (lead != null) palette.content else palette.glass) { panel = DatePanel.REMINDER }
            EditorAction(SoftIcons.Note, "备注", if (notes.isNotBlank()) palette.content else palette.glass) {
                panel = DatePanel.NOTES
            }
        }
    }
    when (panel) {
        DatePanel.ICON -> CardSheet("纪念日图标", close, close) {
            AnniversaryIcon.entries.forEach { option ->
                val label = when (option) {
                    AnniversaryIcon.STAR -> R.string.anniversary_star
                    AnniversaryIcon.HEART -> R.string.anniversary_heart
                    AnniversaryIcon.BIRTHDAY -> R.string.anniversary_birthday
                }
                TextButton(onClick = { icon = option; close() }) {
                    Icon(option.symbol(), null)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(label))
                }
            }
        }
        DatePanel.REMINDER -> {
            var draft by rememberSaveable { mutableIntStateOf(lead ?: 0) }
            AppTimePickerDialog(initial = Reminder.timeOf(minutes), onDismiss = close,
                title = "纪念日提醒 · " + date.minusDays(draft.toLong()).format(fullDate),
                onConfirm = { minutes = Reminder.minutesOf(it); lead = draft; close() },
                dateActions = {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        RulerChip("不提醒") { lead = null; close() }
                        listOf(0, 1, 3, 7).forEach { days ->
                            RulerChip(if (days == 0) "当天" else "提前${days}天", draft == days) { draft = days }
                        }
                    }
                })
        }
        DatePanel.DATE -> AppDatePickerDialog(date, close) { date = it; close() }
        DatePanel.NOTES -> EditorNotesSheet(notes, close) { notes = it; close() }
        DatePanel.DELETE -> if (original != null) ConfirmDialog(
            title = stringResource(R.string.anniversary_delete),
            message = stringResource(R.string.anniversary_confirm_delete, original.title),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = { close(); commit { delete(original.id) } }, onDismiss = close, destructive = true,
        )
        null -> Unit
    }
}
