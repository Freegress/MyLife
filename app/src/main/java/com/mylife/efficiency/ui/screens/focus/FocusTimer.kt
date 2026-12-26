package com.mylife.efficiency.ui.screens.focus

import com.mylife.efficiency.domain.model.FocusSession
import com.mylife.efficiency.domain.model.FocusStatus
import java.time.Instant

/**
 * 专注计时里所有"算数"都在这里，页面只负责画。
 *
 * 为什么单独拆一个文件：计时最容易出现的 bug 是"用 UI 的 tick 次数累加时间"，
 * 那样一旦进后台、锁屏或进程被回收，时间就会凭空变少或变多。
 * 这里的每个函数都只吃"时间戳 + 当前时刻"，因此**任何时刻重新算一遍都是同一个答案**，
 * 冷启动恢复、暂停继续、跨零点都不会出现偏差。
 */

/** 界面上的四个阶段。IDLE 表示"还没有这一轮"。 */
enum class FocusPhase { IDLE, RUNNING, PAUSED, REACHED }

/** 把秒数格式化成 mm:ss，超过一小时才显示小时位（04:35 / 1:02:03）。 */
internal fun formatClock(totalSeconds: Long): String {
    val seconds = totalSeconds.coerceAtLeast(0)
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, secs)
    } else {
        "%02d:%02d".format(minutes, secs)
    }
}

/** 进度 0..1。没有目标时返回 0，避免除零。 */
internal fun focusProgress(elapsedSeconds: Long, plannedSeconds: Int?): Float {
    val target = plannedSeconds ?: return 0f
    if (target <= 0) return 0f
    return (elapsedSeconds.toFloat() / target.toFloat()).coerceIn(0f, 1f)
}

/** 剩余秒数；没有目标返回 null（界面显示"自由专注"而不是"还剩 00:00"）。 */
internal fun focusRemaining(elapsedSeconds: Long, plannedSeconds: Int?): Long? {
    val target = plannedSeconds ?: return null
    if (target <= 0) return null
    return (target - elapsedSeconds).coerceAtLeast(0)
}

/**
 * 由会话本身推导阶段。注意 PAUSED 与 REACHED 的优先级：
 * 暂停中即使已经超过目标，也仍然显示"已暂停"——用户按的键要压过算出来的状态，
 * 否则按了暂停却看到"目标达成"，会以为计时器坏了。
 */
internal fun focusPhaseOf(session: FocusSession?, elapsedSeconds: Long): FocusPhase {
    if (session == null) return FocusPhase.IDLE
    return when (session.status) {
        FocusStatus.RUNNING, FocusStatus.PAUSED -> {
            val target = session.plannedSeconds
            val reached = target != null && target > 0 && elapsedSeconds >= target
            when {
                session.status == FocusStatus.PAUSED -> FocusPhase.PAUSED
                reached -> FocusPhase.REACHED
                else -> FocusPhase.RUNNING
            }
        }
        // 已结束的会话不该出现在"当前一轮"里；万一出现就当作没有。
        FocusStatus.COMPLETED, FocusStatus.ABORTED -> FocusPhase.IDLE
    }
}

/** 有会话时以保存的目标为准，null 表示无上限的正计时。 */
internal fun focusTarget(session: FocusSession?, countUp: Boolean, minutes: Int): Int? = when {
    session != null -> session.plannedSeconds
    countUp -> null
    else -> minutes * 60
}

/** 以最后一次继续的时间为基准，回到前台时即使晚了几天也只结算计划时长。 */
internal fun FocusSession.deadline(): Instant? {
    val target = plannedSeconds?.takeIf { it > 0 } ?: return null
    if (status != FocusStatus.RUNNING) return null
    return segmentStartedAt?.plusSeconds((target - elapsedSeconds).coerceAtLeast(0))
}
