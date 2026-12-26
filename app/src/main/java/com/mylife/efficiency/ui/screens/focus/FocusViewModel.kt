package com.mylife.efficiency.ui.screens.focus

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.notification.FocusNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import com.mylife.efficiency.R
import com.mylife.efficiency.di.AppContainer
import com.mylife.efficiency.domain.model.AppSettings
import com.mylife.efficiency.domain.model.FocusSession
import com.mylife.efficiency.domain.model.FocusStatus
import com.mylife.efficiency.domain.model.Task
import com.mylife.efficiency.domain.repository.FocusRepository
import com.mylife.efficiency.domain.repository.TaskRepository
import com.mylife.efficiency.domain.settings.SettingsRepository
import com.mylife.efficiency.domain.model.currentOccurrence
import java.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 一次性提示，界面弹完就清空（避免旋转屏幕后重复弹）。 */
data class FocusToast(
    @param:StringRes val messageRes: Int,
    val arg: String? = null,
)

data class FocusUiState(
    val loaded: Boolean = false,
    val phase: FocusPhase = FocusPhase.IDLE,
    val session: FocusSession? = null,
    val elapsedSeconds: Long = 0,
    val plannedSeconds: Int? = null,
    val remainingSeconds: Long? = null,
    val progress: Float = 0f,
    val tasks: List<Task> = emptyList(),
    val selectedTaskId: Long? = null,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val countUp: Boolean = false,
    val breakRemainingSeconds: Long? = null,
    val toast: FocusToast? = null,
) {
    val isActive: Boolean get() = phase != FocusPhase.IDLE
    val selectedTask: Task? get() = tasks.firstOrNull { it.id == selectedTaskId }
    val breaking: Boolean get() = breakRemainingSeconds != null
}

/**
 * 专注计时。
 *
 * 三条硬约束（阶段 7 要求）：
 * 1. **不用 tick 累加时间**：界面要的是"现在多少秒"，一律用
 *    [FocusSession.elapsedAt] 从时间戳现算，所以进后台、锁屏、进程被杀都不影响结果；
 * 2. 暂停必须真的停下来：暂停时把已走的时间结算进 `elapsedSeconds`、清空 `segmentStartedAt`，
 *    恢复时重新开一段，跨进程都能对上；
 * 3. 冷启动恢复：init 里读一次 `repository.active()`，有未结束的会话就直接接着显示，
 *    不再像阶段 2 那样在启动时把所有 RUNNING 一律判死（那是丢数据）。
 *
 * 休息计时是**内存态**：只记录"休息开始时刻"，不做持久化，进程被回收就没了。
 * 这是有意的取舍（休息只是过渡，不该污染专注记录），已写进 KNOWN_ISSUES。
 */
class FocusViewModel : ViewModel {
    private val timer: FocusController

    constructor(container: AppContainer) : super() {
        timer = container.focusTimer
    }

    internal constructor(clock: Clock, repository: FocusRepository, taskRepository: TaskRepository,
        settingsRepository: SettingsRepository) : super() {
        timer = FocusController(clock, repository, taskRepository, settingsRepository, viewModelScope)
    }

    val uiState get() = timer.uiState
    fun selectTask(id: Long?) = timer.selectTask(id)
    fun setCountUp(value: Boolean) = timer.setCountUp(value)
    fun setFocusMinutes(minutes: Int, sessionId: Long?) = timer.setFocusMinutes(minutes, sessionId)
    fun setBreakMinutes(minutes: Int) = timer.setBreakMinutes(minutes)
    fun start() { timer.start() }
    fun pause() { timer.pause() }
    fun resume() { timer.resume() }
    fun finish() { timer.finish() }
    fun skipBreak() = timer.skipBreak()
    fun startBreak() = timer.startBreak()
    fun consumeToast() = timer.consumeToast()
    fun refresh() = timer.refresh()
}

/** 界面和广播共用一份会话，用同一把锁处理暂停和到点竞态。 */
internal class FocusController(
    private val clock: Clock,
    private val repository: FocusRepository,
    private val taskRepository: TaskRepository,
    private val settingsRepository: SettingsRepository,
    private val scope: CoroutineScope,
    private val signals: FocusNotifications? = null,
) {
    private val session = MutableStateFlow<FocusSession?>(null)
    val hasSession = session.map { it != null }.distinctUntilChanged()
    private val selectedTaskId = MutableStateFlow<Long?>(null)
    private val now = MutableStateFlow(clock.instant())
    private val toast = MutableStateFlow<FocusToast?>(null)
    private val breakStart = MutableStateFlow<Instant?>(null)
    private val countUp = MutableStateFlow(false)
    private val changes = Mutex()
    private var countdownTarget: Int? = null
    private var starting = false
    private val loaded = MutableStateFlow(false)

    private val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(scope, SharingStarted.Eagerly, AppSettings())

    init {
        scope.launch {
            val initial = settingsRepository.settings.first()
            val active = runCatching { repository.active() }.getOrNull()
            session.value = active
            if (active != null) countUp.value = active.plannedSeconds == null
            selectedTaskId.value = active?.taskId
            tick(initial.breakMinutes)
            loaded.value = true
            if (signals != null) {
                combine(session, settings) { active, options -> active to options.remindersEnabled }
                    .distinctUntilChanged().collect { (active, enabled) -> signals.render(active, enabled) }
            }
        }
        // UI 离开后由系统计时通知和到点闹钟接管，避免应用在后台逐秒轮询。
        scope.launch {
            combine(session, breakStart, now.subscriptionCount) { active, rest, observers ->
                (signals == null || observers > 0) && (active?.status == FocusStatus.RUNNING || rest != null)
            }.collectLatest { running ->
                if (running) while (true) {
                    if (loaded.value) tick()
                    delay(1_000L)
                }
            }
        }
    }

    private suspend fun tick(restMinutes: Int = settings.value.breakMinutes) = changes.withLock {
        val at = clock.instant()
        try {
            session.value?.let { settleIfDue(it, at, restMinutes) }
            val rest = breakStart.value
            if (rest != null && !at.isBefore(rest.plusSeconds(restMinutes * 60L))) {
                breakStart.value = null
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 保留活动会话，下次 tick 重试。
            toast.value = FocusToast(R.string.ruler_update_failed)
        }
        now.value = at
    }

    private suspend fun settleIfDue(
        current: FocusSession,
        at: Instant,
        restMinutes: Int = settings.value.breakMinutes,
    ): Boolean {
        val end = current.deadline() ?: return false
        if (end > at) return false
        repository.finish(current.id, FocusStatus.COMPLETED, end, requireNotNull(current.plannedSeconds).toLong())
        session.value = null
        breakStart.value = end.takeIf { at < end.plusSeconds(restMinutes * 60L) }
        toast.value = null
        if (settings.value.remindersEnabled) signals?.completed(requireNotNull(current.plannedSeconds), restMinutes, end)
        return true
    }

    val uiState: StateFlow<FocusUiState> = combine(
        session,
        combine(taskRepository.observeAll(), now.map { it.atZone(clock.zone).toLocalDate() }.distinctUntilChanged()) { rows, date ->
            rows.mapNotNull { it.currentOccurrence(date, clock.zone) }.filterNot { it.isCompleted }
        },
        now,
        toast,
        combine(countUp, selectedTaskId, breakStart, loaded, settings, ::Options),
    ) { current, taskList, currentTime, currentToast, extra ->
        val elapsed = current?.elapsedAt(currentTime)?.coerceAtMost(current.plannedSeconds?.toLong() ?: Long.MAX_VALUE) ?: 0L
        val settingsValue = extra.settings
        val planned = focusTarget(current, extra.countUp, settingsValue.focusMinutes)
        val breakRemaining = extra.breakStart?.let { start ->
            val passed = Duration.between(start, currentTime).seconds.coerceAtLeast(0)
            (settingsValue.breakMinutes * 60L - passed).coerceAtLeast(0)
        }
        FocusUiState(
            loaded = extra.loaded,
            phase = focusPhaseOf(current, elapsed),
            session = current,
            elapsedSeconds = elapsed,
            plannedSeconds = planned,
            remainingSeconds = focusRemaining(elapsed, planned),
            progress = focusProgress(elapsed, planned),
            tasks = taskList,
            selectedTaskId = current?.taskId ?: extra.taskId,
            focusMinutes = settingsValue.focusMinutes,
            breakMinutes = settingsValue.breakMinutes,
            countUp = planned == null,
            breakRemainingSeconds = breakRemaining,
            toast = currentToast,
        )
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), FocusUiState())

    private data class Options(
        val countUp: Boolean,
        val taskId: Long?,
        val breakStart: Instant?,
        val loaded: Boolean,
        val settings: AppSettings,
    )

    /** 关联任务只允许在开始之前选：进行中改关联会让这一轮的归属变得说不清。 */
    fun selectTask(taskId: Long?) {
        if (session.value != null) return
        selectedTaskId.value = taskId
    }

    fun setCountUp(value: Boolean) {
        if (!loaded.value || starting) return
        val active = session.value
        if (active == null) {
            countUp.value = value
            return
        }
        editActive { current ->
            if (value == (current.plannedSeconds == null)) return@editActive
            val target = if (value) null else countdownTarget ?: settings.value.focusMinutes * 60
            updateTarget(current, target)
        }
    }

    private suspend fun updateTarget(current: FocusSession, seconds: Int?) {
        check(repository.updateTarget(current.id, seconds))
        countdownTarget = seconds ?: current.plannedSeconds
        countUp.value = seconds == null
        session.value = current.copy(plannedSeconds = seconds)
        now.value = clock.instant()
    }

    fun setFocusMinutes(minutes: Int, sessionId: Long?) {
        if (minutes !in AppSettings.MIN_FOCUS_MINUTES..AppSettings.MAX_FOCUS_MINUTES) return
        if (sessionId == null) {
            saveDuration { settingsRepository.setFocusMinutes(minutes) }
        } else {
            editActive { current ->
                if (current.id == sessionId && current.plannedSeconds != null) updateTarget(current, minutes * 60)
            }
        }
    }

    fun setBreakMinutes(minutes: Int) {
        if (minutes !in AppSettings.MIN_BREAK_MINUTES..AppSettings.MAX_BREAK_MINUTES) return
        saveDuration { settingsRepository.setBreakMinutes(minutes) }
    }

    private fun saveDuration(write: suspend () -> Unit): Job {
        return scope.launch {
            try {
                write()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                toast.value = FocusToast(R.string.ruler_update_failed)
            }
        }
    }

    fun start(): Job? {
        if (!loaded.value || session.value != null || starting) return null
        starting = true
        val job = scope.launch {
            countdownTarget = null
            val startedAt = clock.instant()
            val target = focusTarget(null, countUp.value, settings.value.focusMinutes)
            val id = runCatching {
                repository.start(
                    FocusSession(
                        taskId = selectedTaskId.value,
                        startedAt = startedAt,
                        plannedSeconds = target,
                        status = FocusStatus.RUNNING,
                        segmentStartedAt = startedAt,
                    ),
                )
            }.getOrNull() ?: return@launch
            breakStart.value = null
            session.value = runCatching { repository.get(id) }.getOrNull()
            now.value = startedAt
            toast.value = FocusToast(R.string.focus_toast_started)
        }
        job.invokeOnCompletion { starting = false }
        return job
    }

    /** 快速切换、暂停和结束按点击顺序写入，避免旧的会话快照覆盖新状态。 */
    private fun editActive(change: suspend (FocusSession) -> Unit): Job? {
        val id = session.value?.id ?: return null
        return saveDuration {
            changes.withLock {
                val current = session.value ?: return@withLock
                if (current.id == id && !settleIfDue(current, clock.instant())) {
                    change(current)
                    session.value?.let { settleIfDue(it, clock.instant()) }
                }
            }
        }
    }

    fun pause() = editActive { current ->
        if (current.status != FocusStatus.RUNNING) return@editActive
        val at = clock.instant()
        if (settleIfDue(current, at)) return@editActive
        val elapsed = current.elapsedAt(at)
        repository.updateProgress(current.id, FocusStatus.PAUSED, elapsed, null)
        session.value = current.copy(status = FocusStatus.PAUSED, elapsedSeconds = elapsed, segmentStartedAt = null)
        now.value = at
        toast.value = FocusToast(R.string.focus_toast_paused)
    }

    fun resume() = editActive { current ->
        if (current.status != FocusStatus.PAUSED) return@editActive
        val at = clock.instant()
        repository.updateProgress(current.id, FocusStatus.RUNNING, current.elapsedSeconds, at)
        session.value = current.copy(status = FocusStatus.RUNNING, segmentStartedAt = at)
        now.value = at
    }

    fun finish() = editActive { current ->
        val at = clock.instant()
        if (settleIfDue(current, at)) return@editActive
        val elapsed = current.elapsedAt(at)
        repository.finish(current.id, FocusStatus.COMPLETED, at, elapsed)
        session.value = null
        now.value = at
        breakStart.value = at
        toast.value = FocusToast(R.string.focus_toast_finished, formatClock(elapsed))
    }

    fun skipBreak() {
        breakStart.value = null
    }

    fun startBreak() {
        if (session.value == null) breakStart.value = clock.instant()
    }

    fun consumeToast() {
        toast.value = null
    }

    suspend fun handle(action: String, id: Long? = null) {
        loaded.first { it }
        val job = when {
            action == "startFocus" && id != null && session.value == null -> {
                selectTask(id)
                start()
            }
            id == null || id != session.value?.id -> null
            action == "pause" -> pause()
            action == "resume" -> resume()
            action == "finish" -> finish()
            else -> null
        }
        job?.join()
        tick()
        signals?.render(session.value, settings.value.remindersEnabled)
    }

    fun refresh() {
        scope.launch { if (loaded.value) tick() }
    }
}
