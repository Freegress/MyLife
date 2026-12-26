package com.mylife.efficiency.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * 专注计时的时长口径。
 *
 * 阶段 7 起有效时长不再用 `ended_at - started_at` 倒推，
 * 而是「已结算的 elapsedSeconds + 当前这一段」，这样才能支持暂停，
 * 也才能在进程被杀后按时间戳恢复。
 */
class FocusSessionTest {

    private val start = Instant.ofEpochSecond(1_793_260_800L)

    @Test
    fun `finished session reports its own duration`() {
        val session = FocusSession(
            startedAt = start,
            endedAt = start.plusSeconds(1500),
            status = FocusStatus.COMPLETED,
            elapsedSeconds = 1500L,
        )
        assertEquals(1500L, session.durationSeconds())
    }

    @Test
    fun `running session counts up to now`() {
        val session = FocusSession(
            startedAt = start,
            status = FocusStatus.RUNNING,
            segmentStartedAt = start,
        )
        assertEquals(600L, session.durationSeconds(now = start.plusSeconds(600)))
    }

    @Test
    fun `paused session stops growing`() {
        val session = FocusSession(
            startedAt = start,
            status = FocusStatus.PAUSED,
            elapsedSeconds = 300L,
        )
        assertEquals(300L, session.durationSeconds(now = start.plusSeconds(600)))
    }

    @Test
    fun `resumed session adds the new segment to the settled total`() {
        val session = FocusSession(
            startedAt = start,
            status = FocusStatus.RUNNING,
            elapsedSeconds = 300L,
            segmentStartedAt = start.plusSeconds(600),
        )
        assertEquals(600L, session.durationSeconds(now = start.plusSeconds(900)))
    }

    @Test
    fun `aborted session does not run backwards`() {
        val session = FocusSession(startedAt = start, status = FocusStatus.ABORTED)
        assertEquals(0L, session.durationSeconds(now = start.plusSeconds(100)))
    }

    @Test
    fun `remaining seconds shrink while running`() {
        val session = FocusSession(
            startedAt = start,
            plannedSeconds = 1500,
            status = FocusStatus.RUNNING,
            segmentStartedAt = start,
        )
        assertEquals(1200L, session.remainingSeconds(now = start.plusSeconds(300)))
    }

    @Test
    fun `remaining seconds never go negative`() {
        val session = FocusSession(
            startedAt = start,
            plannedSeconds = 1500,
            status = FocusStatus.RUNNING,
            segmentStartedAt = start,
        )
        assertEquals(0L, session.remainingSeconds(now = start.plusSeconds(2000)))
        assertTrue(session.isTargetReached(now = start.plusSeconds(2000)))
    }

    @Test
    fun `session without target has no remaining time`() {
        val session = FocusSession(startedAt = start, segmentStartedAt = start)
        assertNull(session.remainingSeconds(now = start.plusSeconds(60)))
        assertFalse(session.isTargetReached(now = start.plusSeconds(60)))
    }
}