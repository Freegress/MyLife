package com.mylife.efficiency.domain.model

/**
 * 分类可用的颜色（ARGB，Long 形式）。
 *
 * 为什么放在 domain 而不是 ui/theme：颜色对分类来说是**数据**（存进数据库、随备份导出），
 * 不是主题的一部分；把它写进 theme 会让"数据里存的是什么颜色"依赖 UI 层。
 * UI 只负责把这里的 ARGB 转成 Compose 的 Color，不自己发明新颜色。
 */
object CategoryPalette {

    const val MINT: Long = 0xFF6FD3B4
    const val TEAL: Long = 0xFF4DB6AC
    const val BLUE: Long = 0xFF64B5F6
    const val PURPLE: Long = 0xFFBA68C8
    const val AMBER: Long = 0xFFFFB74D
    const val ROSE: Long = 0xFFE57373
    const val SLATE: Long = 0xFF90A4AE
    const val OLIVE: Long = 0xFFAED581

    /** 用户可选的全部颜色，顺序即面板上的顺序。 */
    val all: List<Long> = listOf(MINT, TEAL, BLUE, PURPLE, AMBER, ROSE, SLATE, OLIVE)

    /** 未知/缺失颜色时的兜底。 */
    val fallback: Long = MINT
}
