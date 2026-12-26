package com.mylife.efficiency.domain.model

/**
 * 分类图标的**键**（存数据库的字符串），不是 Compose 的 ImageVector。
 *
 * 这样做的原因：图标选择属于数据，domain 层不应该 import androidx.compose；
 * UI 层用一个映射表把键翻译成 material-icons-core 里的图标，
 * 遇到未知键就回落到 [STAR]，保证旧数据不会导致崩溃。
 */
object CategoryIconKeys {

    const val STAR: String = "star"
    const val HEART: String = "heart"
    const val HOME: String = "home"
    const val BUILD: String = "build"
    const val CART: String = "cart"
    const val PERSON: String = "person"
    const val PLACE: String = "place"
    const val MAIL: String = "mail"
    const val CALL: String = "call"
    const val CALENDAR: String = "calendar"
    const val BELL: String = "bell"
    const val LIST: String = "list"

    /** 选择器里展示的顺序。 */
    val all: List<String> = listOf(STAR, HEART, HOME, BUILD, CART, PERSON, PLACE, MAIL, CALL, CALENDAR, BELL, LIST)

    /** 未知键的兜底。 */
    const val fallback: String = STAR
}
