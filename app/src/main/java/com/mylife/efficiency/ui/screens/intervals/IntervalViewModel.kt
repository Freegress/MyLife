package com.mylife.efficiency.ui.screens.intervals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.efficiency.domain.model.IntervalReminder
import com.mylife.efficiency.domain.reminder.IntervalRules
import com.mylife.efficiency.domain.repository.IntervalReminderRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant

/** 列表里的一行：原始数据 + 按"现在"算好的下一次提醒时刻。 */
data class IntervalItemUi(
    val id: Long,
    val title: String,
    val note: String,
    val intervalMinutes: Int,
    val enabled: Boolean,
    val nextTriggerAt: Instant,
)

data class IntervalUiState(
    val items: List<IntervalItemUi> = emptyList(),
    val now: Instant = Instant.EPOCH,
    val loading: Boolean = true,
)

/**
 * 新建 / 编辑表单的草稿。
 *
 * [id] = 0 表示新建；编辑时只带用户改得动的字段，
 * [anchorAt] / [createdAt] 这类"相位与出身"由 ViewModel 从库里原样取回，
 * 免得界面改一次标题就把提醒相位重置成"从现在开始"。
 */
data class IntervalDraft(
    val id: Long = 0L,
    val title: String,
    val note: String = "",
    val intervalMinutes: Int,
    val enabled: Boolean = true,
)

/**
 * 定时提醒（间隔循环）。
 *
 * 只负责读写与"下一次是什么时候"的计算；真正排系统闹钟的是
 * `IntervalSync`——它观察仓库变化后自己重新对齐，所以这里写完不用再做什么。
 *
 * 界面需要"下一次提醒"随时间推移保持正确，因此把仓库流与一个 30 秒节拍流
 * combine 起来：既不会像 pure state 那样永远停在打开页面的那一刻，
 * 也不需要界面自己起定时器。
 */
class IntervalViewModel(
    private val repository: IntervalReminderRepository,
    private val clock: Clock,
) : ViewModel() {

    private val ticker: Flow<Instant> = flow {
        while (true) {
            emit(clock.instant())
            delay(NOW_REFRESH_MILLIS)
        }
    }

    val uiState: StateFlow<IntervalUiState> = combine(
        repository.observeAll(),
        ticker,
    ) { reminders, now ->
        IntervalUiState(
            items = reminders
                // 开着的排前面，同组按标题——关闭的提醒仍然留在列表里，
                // 用户只是暂时不想被打扰，不是删掉它。
                .sortedWith(compareBy({ !it.enabled }, { it.title }))
                .map { reminder ->
                    IntervalItemUi(
                        id = reminder.id,
                        title = reminder.title,
                        note = reminder.note,
                        intervalMinutes = reminder.intervalMinutes,
                        enabled = reminder.enabled,
                        nextTriggerAt = IntervalRules.nextTrigger(
                            anchor = reminder.anchorAt,
                            intervalMinutes = reminder.intervalMinutes,
                            now = now,
                        ),
                    )
                },
            now = now,
            loading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = IntervalUiState(),
    )

    /**
     * 新建或更新。
     *
     * 越界不是"夹一下继续写"：界面已经拦过一次，这里再拦一次是为了
     * 以后有别的入口（快捷方式、导入）时，非法值也不会进库。
     */
    fun save(draft: IntervalDraft) {
        val title = draft.title.trim()
        if (title.isEmpty()) return
        if (draft.intervalMinutes != IntervalRules.coerceIntervalMinutes(draft.intervalMinutes)) return

        viewModelScope.launch {
            val existing = if (draft.id != 0L) repository.findById(draft.id) else null
            val now = clock.instant()
            repository.upsert(
                IntervalReminder(
                    id = existing?.id ?: 0L,
                    title = title,
                    note = draft.note.trim(),
                    intervalMinutes = IntervalRules.coerceIntervalMinutes(draft.intervalMinutes),
                    // 新建：现在就是相位起点；编辑：相位沿用，避免"改个标题就从现在重新数"。
                    anchorAt = existing?.anchorAt ?: now,
                    enabled = existing?.enabled ?: draft.enabled,
                    createdAt = existing?.createdAt ?: now,
                ),
            )
        }
    }

    fun setEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            val current = repository.findById(id) ?: return@launch
            if (current.enabled == enabled) return@launch
            repository.upsert(current.copy(enabled = enabled))
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }

    private companion object {
        /** 下一次提醒的展示刷新间隔：比"每分钟"更平滑，又不至于每秒重组一次列表。 */
        const val NOW_REFRESH_MILLIS = 30_000L
    }
}