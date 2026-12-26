package com.mylife.efficiency.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.mylife.efficiency.domain.model.Priority

internal val Ink = Color(0xFF111110)
internal val Paper = Color(0xFFF5F4EF)
internal val LocalHighlight = staticCompositionLocalOf { Color(0xFFF06B40) }

@Composable
internal fun highlightBrush(): Brush {
    val color = LocalHighlight.current
    return Brush.verticalGradient(listOf(lerp(color, Paper, 0.38f), color))
}

@Composable
internal fun espressoBrush(): Brush = Brush.linearGradient(
    listOf(Ink, Ink, lerp(Ink, LocalHighlight.current, 0.26f)),
)

internal fun Priority.badgeColor(neutral: Color) = when (this) {
    Priority.LOW -> Color(0xFF8BEBCD)
    Priority.MEDIUM -> neutral
    Priority.HIGH -> Color(0xFFFFC362)
    Priority.URGENT -> Color(0xFFFF8595)
}
