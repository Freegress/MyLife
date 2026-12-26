package com.mylife.efficiency.ui.util

import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/** 重新订阅时立即更新，前台跨过本地午夜也会切日。 */
internal fun localDates(clock: Clock) = flow {
    while (true) {
        val today = LocalDate.now(clock)
        emit(today)
        val midnight = today.plusDays(1).atStartOfDay(clock.zone).toInstant()
        delay(Duration.between(clock.instant(), midnight).toMillis().coerceIn(1L, 60_000L))
    }
}.distinctUntilChanged()
