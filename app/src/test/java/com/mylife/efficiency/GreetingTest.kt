package com.mylife.efficiency

import com.mylife.efficiency.ui.screens.home.greetingFor
import org.junit.Assert.assertEquals
import org.junit.Test

/** 首页问候语的时段边界。 */
class GreetingTest {

    @Test
    fun greeting_coversWholeDayWithoutGaps() {
        val boundaries = mapOf(
            0 to "夜深了",
            4 to "夜深了",
            5 to "早上好",
            10 to "早上好",
            11 to "中午好",
            13 to "中午好",
            14 to "下午好",
            18 to "下午好",
            19 to "晚上好",
            23 to "晚上好",
        )
        boundaries.forEach { (hour, expected) ->
            assertEquals("hour=" + hour, expected, greetingFor(hour))
        }
    }
}
