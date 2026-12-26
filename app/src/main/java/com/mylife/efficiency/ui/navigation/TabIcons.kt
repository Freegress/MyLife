package com.mylife.efficiency.ui.navigation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** 在同一套 24 × 24 网格上画轮廓和实心版。选中图标的镂空透出底栏底色。 */
internal object TabIcons {
    val home = Glyph(
        name = "Home",
        outline = "M3 10.6 Q3 9.1 4.2 8.1 L10 3.4 Q12 1.8 14 3.4 L19.8 8.1 " +
            "Q21 9.1 21 10.6 V17.6 Q21 21 17.6 21 H6.4 Q3 21 3 17.6 Z",
        detail = "M9.5 16.8 H14.5",
        cutout = "M9.5 15.8 H14.5 C15.9 15.8 15.9 17.8 14.5 17.8 H9.5 C8.1 17.8 8.1 15.8 9.5 15.8 Z",
    )
    val habits = Glyph(
        name = "Flame",
        outline = "M12 21.5 C6.8 21.5 3.8 18 3.8 13.6 C3.8 10.6 5.3 8.7 7.2 6.9 " +
            "Q7.3 9.1 9 10.4 C11.4 8.1 12.2 5.1 11.8 2.1 C16.7 4.6 20.2 9.4 20.2 13.6 " +
            "C20.2 18.2 16.9 21.5 12 21.5 Z",
        detail = "M8.1 14.4 Q8.5 17 11 17.6",
        cutout = "M12.1 18.8 C8 18.8 7.8 14.6 10.6 12.2 Q10.6 13.5 11.6 14.2 " +
            "Q13.1 12.8 13.5 10.7 C17.4 15.5 15.4 18.8 12.1 18.8 Z",
    )
    val tasks = Glyph(
        name = "Tasks",
        outline = "M9 3 H15 Q21 3 21 9 V15 Q21 21 15 21 H9 Q3 21 3 15 V9 Q3 3 9 3 Z",
        detail = "M7.8 12.1 L10.7 15 L16.3 9.3",
        cutout = "M7 12.8 C6 11.8 7.5 10.3 8.5 11.3 L10.7 13.5 L15.6 8.5 " +
            "C16.6 7.5 18.1 9 17.1 10 L11.5 15.7 Q10.7 16.5 9.9 15.7 Z",
    )
    val tools = Glyph(
        name = "Grid",
        outline = "M5.2 3 H7.8 Q10 3 10 5.2 V7.8 Q10 10 7.8 10 H5.2 Q3 10 3 7.8 V5.2 Q3 3 5.2 3 Z " +
            "M16.2 3 H18.8 Q21 3 21 5.2 V7.8 Q21 10 18.8 10 H16.2 Q14 10 14 7.8 V5.2 Q14 3 16.2 3 Z " +
            "M5.2 14 H7.8 Q10 14 10 16.2 V18.8 Q10 21 7.8 21 H5.2 Q3 21 3 18.8 V16.2 Q3 14 5.2 14 Z " +
            "M16.2 14 H18.8 Q21 14 21 16.2 V18.8 Q21 21 18.8 21 H16.2 Q14 21 14 18.8 V16.2 Q14 14 16.2 14 Z",
    )
    val focus = Glyph(
        name = "Timer",
        outline = "M12 5.5 C23 5.5 23 21.7 12 21.7 C1 21.7 1 5.5 12 5.5 Z",
        detail = "M12 13.6 L15 10.6",
        cutout = "M11.2 12.8 L14.3 9.8 C15.3 8.8 16.8 10.3 15.8 11.3 L12.8 14.4 C11.7 15.5 10.1 13.9 11.2 12.8 Z",
        marks = "M9.7 2 H14.3 M18.1 7.5 L19.6 6",
    )

    class Glyph(
        name: String,
        outline: String,
        detail: String = "",
        cutout: String = "",
        marks: String = "",
    ) {
        val idle = vector(name, outline + detail + marks)
        val active = vector(name + "Selected", marks, outline + cutout)
    }

    private fun vector(name: String, lines: String, body: String = ""): ImageVector {
        val paint = SolidColor(Color.Black)
        return ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            if (body.isNotEmpty()) {
                addPath(
                    pathData = PathParser().parsePathString(body).toNodes(),
                    fill = paint,
                    pathFillType = PathFillType.EvenOdd,
                )
            }
            if (lines.isNotEmpty()) {
                addPath(
                    pathData = PathParser().parsePathString(lines).toNodes(),
                    stroke = paint,
                    strokeLineWidth = 1.75f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
    }
}
