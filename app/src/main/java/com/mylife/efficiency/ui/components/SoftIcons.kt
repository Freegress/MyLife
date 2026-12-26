package com.mylife.efficiency.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** 页面图标使用饱满的实心轮廓，细节镂空，线端统一圆头。底部导航独立维护。 */
internal object SoftIcons {
    private fun glyph(name: String, body: String = "", lines: String = "", weight: Float = 2.65f): ImageVector {
        val paint = SolidColor(Color.Black)
        return ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            if (body.isNotEmpty()) addPath(
                pathData = PathParser().parsePathString(body).toNodes(),
                fill = paint, pathFillType = PathFillType.EvenOdd,
            )
            if (lines.isNotEmpty()) addPath(
                pathData = PathParser().parsePathString(lines).toNodes(),
                stroke = paint, strokeLineWidth = weight, strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    private fun disk(x: Float, y: Float, r: Float) =
        "M${x-r} $y a$r $r 0 1 0 ${2*r} 0 a$r $r 0 1 0 ${-2*r} 0Z"

    val Category = glyph("Clover",
        disk(7.1f, 7.1f, 4.75f) + disk(16.9f, 7.1f, 4.75f) +
            disk(7.1f, 16.9f, 4.75f) + disk(16.9f, 16.9f, 4.75f))
    val Home = glyph("Arch", "M3.5 11C3.5 -1 20.5 -1 20.5 11V19Q20.5 21 18.5 21H5.5Q3.5 21 3.5 19Z")
    val Stats = glyph("Trend", lines = "M5 19V8 M12 16V4 M19 20V10", weight = 4.8f)
    val Settings = glyph("Asterisk", lines = "M12 3V21 M3 12H21 M5.6 5.6L18.4 18.4 M5.6 18.4L18.4 5.6", weight = 3.8f)
    val Clock = glyph("Clock", disk(12f, 12f, 10f) +
        "M10.8 6.8C10.8 5.2 13.2 5.2 13.2 6.8V11.3L16.4 13.3C17.9 14.2 16.6 16.3 15.1 15.4L11.5 13.1Q10.8 12.7 10.8 12Z")
    val Calendar = glyph("Calendar", "M2.4 10Q2.4 4 8.4 4H15.6Q21.6 4 21.6 10V15.5Q21.6 21.5 15.6 21.5H8.4Q2.4 21.5 2.4 15.5Z" +
        "M7 9H17C18.5 9 18.5 11 17 11H7C5.5 11 5.5 9 7 9Z" + disk(8.5f, 15.3f, 1.55f) + disk(13f, 15.3f, 1.55f),
        lines = "M8 3V6 M16 3V6")
    val Bell = glyph("Bell",
        "M12 2.2C7 2.2 5 6.2 5 10C5 13 2.8 13.9 2.8 16Q2.8 18 6.1 18H17.9Q21.2 18 21.2 16C21.2 13.9 19 13 19 10C19 6.2 17 2.2 12 2.2Z" +
            "M9 19.5H15C14.7 23 9.3 23 9 19.5Z")
    val Flag = glyph("Flag", "M4 4Q7 1.2 12 3.2Q15 4.6 18.5 3.4Q21 2.5 21 5V13Q21 15 18.5 15.6Q15.5 16.5 12 15Q8 13.2 4 15Z",
        lines = "M5 5V20.5")
    val Task = glyph("Task", "M2 10Q2 2 10 2H14Q22 2 22 10V14Q22 22 14 22H10Q2 22 2 14Z" +
        "M6.7 12.8C5.4 11.6 7.3 9.7 8.6 11L10.6 13L15.6 7.9C16.9 6.6 18.8 8.5 17.5 9.8L11.6 15.9Q10.6 16.9 9.6 15.9Z")
    val Heart = glyph("Heart", "M12 6C7 -1 0 4 2.1 11C3 14.6 7.3 18.3 10.4 20.3Q12 21.4 13.6 20.3C16.7 18.3 21 14.6 21.9 11C24 4 17 -1 12 6Z")
    val Star = glyph("Star", "M10.1 3.2Q12 0 13.9 3.2L16 7L20.2 7.9Q23.9 8.6 21.2 11.6L18.3 14.7L18.7 19Q19.1 22.8 15.7 21.1L12 19.3L8.3 21.1Q4.9 22.8 5.3 19L5.7 14.7L2.8 11.6Q.1 8.6 3.8 7.9L8 7Z")
    val Focus = glyph("Focus", "M7 5.4Q7 1 10.7 3.4L20 9.7Q23.3 12 20 14.3L10.7 20.6Q7 23 7 18.6Z")
    val Pause = glyph("Pause", lines = "M8 5.3V18.7 M16 5.3V18.7", weight = 5f)
    val Stop = glyph("Stop", "M4 10Q4 4 10 4H14Q20 4 20 10V14Q20 20 14 20H10Q4 20 4 14Z")
    val Menu = glyph("Menu", lines = "M4 6H20 M4 12H20 M4 18H15")
    val Add = glyph("Add", lines = "M4 12H20 M12 4V20")
    val Check = glyph("Check", lines = "M4.5 12L9.5 17L19.5 6.8", weight = 3f)
    val Close = glyph("Close", lines = "M5.5 5.5L18.5 18.5 M5.5 18.5L18.5 5.5")
    val Outward = glyph("Outward", lines = "M5 19L18.5 5.5 M7 5.5H18.5V17")
    val Tune = glyph("Tune", disk(8f, 8f, 3.6f) + disk(16f, 16f, 3.6f), "M3.5 8H20.5 M3.5 16H20.5")
    val Search = glyph("Search", disk(10.2f, 10.2f, 8f) + disk(10.2f, 10.2f, 5.3f), "M16 16L21 21", 3.2f)

    val Back get() = Icons.AutoMirrored.Rounded.ArrowBack
    val Help get() = Icons.AutoMirrored.Rounded.HelpOutline
    val Previous get() = Icons.AutoMirrored.Rounded.KeyboardArrowLeft
    val Next get() = Icons.AutoMirrored.Rounded.KeyboardArrowRight
    val Up get() = Icons.Rounded.ExpandLess
    val Down get() = Icons.Rounded.ExpandMore
    val Archive get() = Icons.Rounded.Archive
    val Delete get() = Icons.Rounded.Delete
    val Keyboard get() = Icons.Rounded.Keyboard
    val Ruler get() = Icons.Rounded.Straighten
    val Palette get() = Icons.Rounded.Palette
    val Bolt get() = Icons.Rounded.Bolt
    val Cake get() = Icons.Rounded.Cake
    val Stopwatch get() = Icons.Rounded.Timer
    val Hourglass get() = Icons.Rounded.HourglassFull
    val Quadrants get() = Icons.Rounded.GridView
    val Alarm get() = Icons.Rounded.Alarm
    val Calculator get() = Icons.Rounded.Calculate
    val Note get() = Icons.Rounded.Description
    val Edit get() = Icons.Rounded.Edit
    val Repeat get() = Icons.Rounded.Repeat
    val Build get() = Icons.Rounded.Build
    val Call get() = Icons.Rounded.Call
    val List get() = Icons.AutoMirrored.Rounded.FormatListBulleted
    val Mail get() = Icons.Rounded.Email
    val Person get() = Icons.Rounded.Person
    val Place get() = Icons.Rounded.Place
    val Cart get() = Icons.Rounded.ShoppingCart
}
