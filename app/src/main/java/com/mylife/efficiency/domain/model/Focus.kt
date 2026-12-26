package com.mylife.efficiency.domain.model

import java.time.Duration
import java.time.Instant

/**
 * 专注会话状态。
 *
 * PAUSED 是阶段 7 新增的：暂停期间有效时长停止增长，
 * 恢复后从新的时间戳继续——真实经过时间永远由时间戳算，不靠 UI 回调累加。
 */
enum class FocusStatus {
    /** 正在计时。 */
    RUNNING,

    /** 计时被暂停，有效时长停止增长。 */
    PAUSED,

    /** 正常结束（包含达到目标时长后的自动结束）。 */
    COMPLETED,

    /** 主动放弃，时长按已累计的有效时长记录。 */
    ABORTED,
}

/**
 * 一次专注计时。
 *
 * [elapsedSeconds] 是已经结算的有效秒数，[segmentStartedAt] 是当前这一段的起点。
 * 有效时长 = elapsedSeconds + (now - segmentStartedAt)（只有 RUNNING 时后者非零），
 * 所以进程被杀、App 进后台、设备休眠都不会让计时失真：恢复时重新读时间戳即可。
 */
data class FocusSession(
    val id: Long = 0L,
    val taskId: Long? = null,
    val startedAt: Instant,
    val endedAt: Instant? = null,
    val plannedSeconds: Int? = null,
    val status: FocusStatus = FocusStatus.RUNNING,
    val note: String = "",
    val elapsedSeconds: Long = 0L,
    val segmentStartedAt: Instant? = null,
) {
    /** 是否还占着"进行中"的位置（RUNNING 或 PAUSED）。 */
    val isActive: Boolean
        get() = status == FocusStatus.RUNNING || status == FocusStatus.PAUSED

    /** 有效专注秒数；暂停与已结束时只返回已结算的部分。 */
    fun elapsedAt(now: Instant = Instant.now()): Long {
        val running = if (status == FocusStatus.RUNNING && segmentStartedAt != null) {
            Duration.between(segmentStartedAt, now).seconds.coerceAtLeast(0L)
        } else {
            0L
        }
        return elapsedSeconds + running
    }

    /** 距离目标时长还剩多少秒；没设目标时返回 null。 */
    fun remainingSeconds(now: Instant = Instant.now()): Long? {
        val planned = plannedSeconds ?: return null
        return (planned - elapsedAt(now)).coerceAtLeast(0L)
    }

    /** 是否已经达到目标时长（没设目标时永远 false）。 */
    fun isTargetReached(now: Instant = Instant.now()): Boolean {
        val planned = plannedSeconds ?: return false
        return elapsedAt(now) >= planned
    }

    /** 兼容阶段 6 的旧口径：实际时长，未结束时按 now 补算。 */
    fun durationSeconds(now: Instant = Instant.now()): Long = elapsedAt(now)
}