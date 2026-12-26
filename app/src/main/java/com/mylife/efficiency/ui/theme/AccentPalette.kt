package com.mylife.efficiency.ui.theme

import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.mylife.efficiency.R

/**
 * 强调色种子。
 *
 * 约定与 [Color.kt] 相同：**只有本包可以出现 `Color(0xFF...)` 字面量**，
 * 页面与业务代码一律走 `MaterialTheme.colorScheme`。
 *
 * 为什么不引入 Material You 动态取色：动态色依赖壁纸，同一个版本在不同手机上
 * 视觉完全不同，会让"用颜色区分分类"这件事失去稳定性。这里给出固定种子，
 * 用户选一个，深浅两套都由它推导。
 */
internal object AccentPalette {

    data class Seed(
        val key: String,
        @param:StringRes val labelRes: Int,
        val argb: Long,
    )

    val TANGERINE = Seed("tangerine", R.string.accent_tangerine, 0xFFF06B40)
    val MINT = Seed("mint", R.string.accent_mint, 0xFF2E9E6B)
    val TEAL = Seed("teal", R.string.accent_teal, 0xFF219E8E)
    val BLUE = Seed("blue", R.string.accent_blue, 0xFF2C8FC9)
    val PURPLE = Seed("purple", R.string.accent_purple, 0xFF7A54D6)
    val AMBER = Seed("amber", R.string.accent_amber, 0xFFE8B32E)
    val ROSE = Seed("rose", R.string.accent_rose, 0xFFCB3A5B)
    val OLIVE = Seed("olive", R.string.accent_olive, 0xFFB08A22)
    val SLATE = Seed("slate", R.string.accent_slate, 0xFF6D5F86)

    /** 顺序即选择器里的排列顺序。 */
    val all: List<Seed> = listOf(TANGERINE, ROSE, MINT, TEAL, BLUE, PURPLE, AMBER, OLIVE, SLATE)

    val fallback: Seed = TANGERINE

    fun seedOf(key: String?): Seed = all.firstOrNull { it.key == key } ?: fallback

    fun colorOf(key: String?): Color = Color(seedOf(key).argb)
}

/**
 * 把过亮的种子压到能在白底上当文字色（luminance <= 0.18）。
 *
 * 不整体压暗的原因：参考 App 的玫瑰主色本身 luminance 约 0.14，再压就变成酱紫红，
 * 和参考配色对不上；而琥珀 / 橄榄这类浅色种子不压则对比度不足。
 */
internal fun legibleOnLight(seed: Color, maxLuminance: Float = 0.18f): Color {
    var color = seed
    var guard = 0
    while (color.luminance() > maxLuminance && guard < 16) {
        color = lerp(color, Color.Black, 0.12f)
        guard++
    }
    return color
}

/**
 * 按 WCAG 相对亮度在黑白之间挑文字色，取对比度更高的那个。
 *
 * 这样 8 个种子（从浅黄到深蓝）都不需要手工配 onX——
 * 浅种子配黑字、深种子配白字，不会出现"紫底白字看不清"。
 */
internal fun readableOn(background: Color): Color {
    val lum = background.luminance()
    val contrastWithWhite = 1.05f / (lum + 0.05f)
    val contrastWithBlack = (lum + 0.05f) / 0.05f
    return if (contrastWithWhite >= contrastWithBlack) Color.White else Color.Black
}

/**
 * 用种子替换配色方案里的主色调。
 *
 * 只替换 primary 家族：secondary / tertiary / error 保持原样，
 * 它们是"另一套语义"，跟着强调色变化会让错误色、分类色失控。
 */
internal fun ColorScheme.withAccent(seed: Color, dark: Boolean): ColorScheme {
    // 亮色主题不要一律压暗：参考 App（HabitNow）的主色就是种子本身 #CB3A5B。
    // 但 AMBER / OLIVE 这类高亮度种子直接当文字色会看不清，所以只把**过亮**的种子
    // 压到 luminance <= 0.18（对应与白底对比度约 4.5:1），够暗的种子保持原色。
    val primary = if (dark) seed else legibleOnLight(seed)
    val onPrimary = readableOn(primary)
    val primaryContainer = if (dark) {
        lerp(seed, Color.Black, 0.70f)
    } else {
        lerp(seed, Color.White, 0.72f)
    }
    val onPrimaryContainer = if (dark) {
        lerp(seed, Color.White, 0.30f)
    } else {
        lerp(seed, Color.Black, 0.55f)
    }
    return copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = if (dark) lerp(seed, Color.Black, 0.35f) else lerp(seed, Color.White, 0.30f),
    )
}
