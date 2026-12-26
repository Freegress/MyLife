package com.mylife.efficiency.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** 浅色卡片使用深色字，深色卡片使用浅色字。约束渐变最接近文字的那一端。 */
@Immutable
internal class EditorPalette(accent: Color, dark: Boolean) {
    val content = if (dark) Paper else Ink
    val start: Color
    val end: Color
    val glass = Color.White.copy(alpha = if (dark) 0.12f else 0.32f)
    val cancel = Color.White.copy(alpha = if (dark) 0.07f else 0.16f)
    val save = Color.White.copy(alpha = if (dark) 0.18f else 0.44f)

    init {
        if (dark) {
            start = legibleOnLight(lerp(accent, Ink, 0.32f), maxLuminance = 0.105f)
            end = lerp(accent, Ink, 0.74f)
        } else {
            val base = (0..10).firstNotNullOf { step ->
                lerp(accent, Paper, step / 10f).takeIf { it.luminance() >= 0.27f }
            }
            start = lerp(base, Paper, 0.42f)
            end = base
        }
    }
}

@Composable
internal fun editorPalette(): EditorPalette {
    val accent = LocalHighlight.current
    val dark = LocalIsDarkTheme.current
    return remember(accent, dark) { EditorPalette(accent, dark) }
}
