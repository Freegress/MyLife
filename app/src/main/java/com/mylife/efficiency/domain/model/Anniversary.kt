package com.mylife.efficiency.domain.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.serialization.Serializable

@Serializable
enum class AnniversaryIcon { STAR, HEART, BIRTHDAY }

/** 目标是本地日历日，使用 epochDay 存储，时区和夏令时变化不改变设定的日期。 */
@Serializable
data class Anniversary(
    val title: String,
    val epochDay: Long,
    val icon: AnniversaryIcon = AnniversaryIcon.STAR,
    val notes: String = "",
    val id: String = UUID.randomUUID().toString(),
    val reminderDaysBefore: Int? = null,
    val reminderMinutes: Int = 9 * 60,
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)
    fun daysFrom(today: LocalDate): Long = ChronoUnit.DAYS.between(today, date)
}

internal fun List<Anniversary>.byProximity(today: LocalDate) = sortedWith(
    compareBy<Anniversary> { it.date < today }
        .thenBy { kotlin.math.abs(it.daysFrom(today)) }
        .thenBy { it.title },
)
