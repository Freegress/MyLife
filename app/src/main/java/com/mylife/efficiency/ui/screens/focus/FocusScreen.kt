package com.mylife.efficiency.ui.screens.focus

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.domain.model.AppSettings
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.LocalSnackbarHost
import com.mylife.efficiency.ui.components.MinutePickerSheet
import com.mylife.efficiency.ui.components.SectionHeader
import com.mylife.efficiency.ui.components.showMessage
import com.mylife.efficiency.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlinx.coroutines.launch

/**
 * 专注计时页。
 *
 * 界面上只做两件事：把 [FocusUiState] 画出来、把点击翻译成 ViewModel 动作。
 * 时间的算法全在 [FocusTimer]，因此这里的刷新频率只影响"看起来多流畅"，
 * 不影响记录准确。
 */
@Composable
fun FocusScreen(
    modifier: Modifier = Modifier,
    viewModel: FocusViewModel = viewModel(factory = AppViewModelFactory.factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHost = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var editingFocus by rememberSaveable { mutableStateOf(false) }
    var editingBreak by rememberSaveable { mutableStateOf(false) }

    // 回到前台时重算一次"现在"，避免在后台待了几小时后界面还停在旧秒数上。
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    LaunchedEffect(state.toast) {
        val toast = state.toast ?: return@LaunchedEffect
        val message = if (toast.arg != null) {
            context.getString(toast.messageRes, toast.arg)
        } else {
            context.getString(toast.messageRes)
        }
        viewModel.consumeToast()
        scope.launch { snackbarHost?.showMessage(message) }
    }

    Column(
        modifier = modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()),
    ) {
        FocusModes(state, viewModel::setCountUp)
        FocusClockCard(state, onEditFocus = { editingFocus = true }, onEditBreak = { editingBreak = true })
        Column(Modifier.padding(horizontal = Spacing.screenHorizontal)) {
            Spacer(Modifier.height(14.dp))
            val paused = state.phase == FocusPhase.PAUSED
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.isActive) {
                    OutlinedIconButton(
                        onClick = viewModel::finish,
                        border = BorderStroke(1.dp, Paper.copy(alpha = 0.6f)),
                        modifier = Modifier.size(60.dp),
                    ) {
                        Icon(SoftIcons.Stop, stringResource(R.string.focus_finish), Modifier.size(30.dp), tint = Paper)
                    }
                }
                Button(
                    onClick = when {
                        state.breaking -> viewModel::skipBreak
                        !state.isActive -> viewModel::start
                        paused -> viewModel::resume
                        else -> viewModel::pause
                    },
                    enabled = state.loaded,
                    modifier = Modifier.weight(1f).height(60.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Paper, contentColor = Ink),
                ) {
                    Icon(if (state.isActive && !paused) SoftIcons.Pause else SoftIcons.Focus, null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(when {
                            state.breaking -> R.string.focus_break_skip
                            !state.isActive -> R.string.focus_start
                            paused -> R.string.focus_resume
                            else -> R.string.focus_pause
                        }),
                        fontSize = 16.sp,
                    )
                    if (state.isActive && !state.countUp) {
                        Spacer(Modifier.width(14.dp))
                        Text(formatClock(state.elapsedSeconds), fontSize = 15.sp)
                    }
                }
            }
            if (state.isActive) {
                state.selectedTask?.let { task ->
                    Text(stringResource(R.string.focus_linked_task, task.title),
                        color = Paper, modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall)
                }
            }

            if (!state.isActive && state.tasks.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                SectionHeader(
                    title = stringResource(R.string.focus_pick_task), titleColor = Paper,
                    hint = stringResource(R.string.focus_pick_task_hint),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    item {
                        FilterChip(
                            selected = state.selectedTaskId == null,
                            onClick = { viewModel.selectTask(null) },
                            label = { Text(stringResource(R.string.focus_task_none)) },
                        )
                    }
                    items(state.tasks, key = { it.id }) { task ->
                        FilterChip(
                            selected = state.selectedTaskId == task.id,
                            onClick = { viewModel.selectTask(task.id) },
                            label = { Text(task.title) },
                        )
                    }
                }
            }
        }
    }

    if (editingFocus && state.loaded && (!state.countUp || state.breaking)) {
        val active = state.session
        MinutePickerSheet(
            title = stringResource(if (active == null) R.string.more_focus_minutes else R.string.ruler_session),
            initial = active?.plannedSeconds?.div(60) ?: state.focusMinutes,
            limits = AppSettings.MIN_FOCUS_MINUTES..AppSettings.MAX_FOCUS_MINUTES,
            hint = if (active != null) stringResource(R.string.ruler_session_hint, formatClock(state.elapsedSeconds)) else null,
            asTimer = true,
            onDismiss = { editingFocus = false },
            onConfirm = {
                editingFocus = false
                viewModel.setFocusMinutes(it, active?.id)
            },
        )
    }
    if (editingBreak) {
        MinutePickerSheet(
            title = stringResource(R.string.more_break_minutes), initial = state.breakMinutes,
            limits = AppSettings.MIN_BREAK_MINUTES..AppSettings.MAX_BREAK_MINUTES,
            asTimer = true, onDismiss = { editingBreak = false },
            onConfirm = {
                editingBreak = false
                viewModel.setBreakMinutes(it)
            },
        )
    }
}

@Composable
internal fun FocusModes(state: FocusUiState, onSelect: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Row(
            Modifier.background(Paper.copy(alpha = 0.11f), CircleShape).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            for (countUp in listOf(false, true)) {
                val selected = state.countUp == countUp
                val tint = if (selected) readableOn(LocalHighlight.current) else Paper.copy(alpha = 0.82f)
                Row(
                    Modifier.clip(CircleShape)
                        .then(if (selected) Modifier.background(highlightBrush()) else Modifier)
                        .selectable(selected, enabled = state.loaded, role = Role.Tab) { onSelect(countUp) }
                        .padding(horizontal = 17.dp).heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(if (countUp) SoftIcons.Stopwatch else SoftIcons.Hourglass, null, Modifier.size(19.dp), tint)
                    Text(stringResource(if (countUp) R.string.focus_count_up else R.string.focus_count_down),
                        color = tint, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun FocusClockCard(
    state: FocusUiState,
    onEditFocus: () -> Unit = {},
    onEditBreak: () -> Unit = {},
) {
    val editLabel = stringResource(R.string.ruler_edit,
        stringResource(if (state.breaking) R.string.more_break_minutes else R.string.more_focus_minutes))
    val editClock = if (state.breaking) onEditBreak else onEditFocus
    val editTarget = state.isActive && !state.countUp
    val seconds = state.breakRemainingSeconds ?: state.remainingSeconds ?: state.elapsedSeconds
    val clock = formatClock(seconds)
    val caption = if (state.breaking) stringResource(R.string.focus_break_title) else when (state.phase) {
        FocusPhase.IDLE -> if (state.countUp) stringResource(R.string.focus_free)
            else stringResource(R.string.focus_target, state.focusMinutes)
        FocusPhase.RUNNING -> stringResource(R.string.focus_phase_running)
        FocusPhase.PAUSED -> stringResource(R.string.focus_phase_paused)
        FocusPhase.REACHED -> stringResource(R.string.focus_phase_reached)
    }
    Box(Modifier.fillMaxWidth().heightIn(max = 258.dp).aspectRatio(2.12f)) {
        Image(
            painterResource(R.drawable.focus_portrait), null,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to Color.Black, 0.14f to Color.Transparent, 0.72f to Color.Transparent, 1f to Color.Black,
        )))
    }
    Column(Modifier.padding(horizontal = Spacing.screenHorizontal)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val font = (maxWidth.value / (clock.length * 0.506f)).coerceAtMost(136f) /
                LocalDensity.current.fontScale.coerceAtLeast(1f)
            Text(
                clock, color = Paper, fontWeight = FontWeight.Light,
                fontSize = font.sp, lineHeight = font.sp, letterSpacing = (-font * 0.046f).sp, maxLines = 1,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                    .then(if (state.loaded && !state.countUp) Modifier.clickable(
                        role = Role.Button, onClickLabel = editLabel, onClick = editClock,
                    ) else Modifier),
            )
        }
        FocusWave(when {
            state.breaking -> 1f - seconds / (state.breakMinutes * 60f)
            state.countUp -> (state.elapsedSeconds % 60) / 60f
            else -> state.progress
        })
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                caption, color = LocalHighlight.current, fontSize = 13.sp,
                modifier = Modifier.then(if (state.countUp && !state.breaking) Modifier else Modifier.clickable(onClick = editClock)).padding(vertical = 4.dp),
            )
            Row(
                modifier = Modifier.clickable(onClick = if (editTarget) onEditFocus else onEditBreak)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (editTarget) stringResource(R.string.focus_target, (state.plannedSeconds ?: 0) / 60)
                    else stringResource(R.string.focus_recess, state.breakMinutes),
                    color = Paper.copy(alpha = 0.8f), fontSize = 13.sp,
                )
                Spacer(Modifier.width(5.dp))
                Icon(SoftIcons.Edit, null, modifier = Modifier.size(13.dp), tint = LocalHighlight.current)
            }
        }
    }
}

@Composable
private fun FocusWave(progress: Float) {
    val accent = LocalHighlight.current
    Canvas(Modifier.fillMaxWidth().height(48.dp)) {
        val inset = 5.dp.toPx()
        val width = size.width - inset * 2
        val x = inset + progress.coerceIn(0f, 1f) * width
        fun y(t: Float) = size.height * (0.5f + 0.38f * cos(2 * PI * t * 18).toFloat())
        val path = Path()
        path.moveTo(inset, y(0f))
        for (i in 1..720) {
            val t = i / 720f
            path.lineTo(inset + t * width, y(t))
        }
        drawPath(path, Paper.copy(alpha = 0.55f), style = Stroke(width = 1.1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5.dp.toPx(), 2.5.dp.toPx()))))
        clipRect(left = 0f, right = x) {
            drawPath(path, Paper, style = Stroke(width = 1.5.dp.toPx()))
        }
        drawCircle(accent, inset, Offset(x, y(progress)))
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun FocusScreenPreview() {
    EfficiencyTheme {
        Column(modifier = Modifier.padding(Spacing.lg)) {
            FocusClockCard(state = FocusUiState(elapsedSeconds = 615, plannedSeconds = 1500, progress = 0.41f))
        }
    }
}
