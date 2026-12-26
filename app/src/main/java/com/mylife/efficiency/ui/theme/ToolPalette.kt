package com.mylife.efficiency.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * 工具页卡片的配色（参考 Life Companion 的 Tools 网格）。
 *
 * 工具卡是"每张一个色"的信息型卡片：底色浅、图标深，颜色本身承担区分度，
 * 所以它们不属于 Material 的 primary/secondary/tertiary 家族，单独放在这里，
 * 页面只能通过 [ToolPalette.of] 取色，禁止在页面里写死 `Color(0xFF...)`。
 */
class ToolTileColor(
    /** 卡片底色。 */
    val container: Color,
    /** 卡片内圆形底（比卡片再浅/深一档）。 */
    val circle: Color,
    /** 图标与文字色。 */
    val content: Color,
)

private val LightTiles = listOf(
    ToolTileColor(Color(0xFFF9DEE4), Color(0xFFF3C9D4), Color(0xFFB02F4E)),
    ToolTileColor(Color(0xFFFBE3D2), Color(0xFFF6D2B8), Color(0xFFB05F31)),
    ToolTileColor(Color(0xFFDDEEDC), Color(0xFFC9E3C7), Color(0xFF3F7A2E)),
    ToolTileColor(Color(0xFFDCE9F7), Color(0xFFC6DBF2), Color(0xFF2C6FB8)),
    ToolTileColor(Color(0xFFE9DAF3), Color(0xFFDCC6EC), Color(0xFF7B4FBF)),
    ToolTileColor(Color(0xFFFAEECC), Color(0xFFF4E1AC), Color(0xFF9A6E0C)),
    ToolTileColor(Color(0xFFD7EFEA), Color(0xFFBEE4DC), Color(0xFF1F7F72)),
    ToolTileColor(Color(0xFFE0E1F7), Color(0xFFCBCDF0), Color(0xFF4A55B8)),
    ToolTileColor(Color(0xFFEDF3D3), Color(0xFFE0EAB6), Color(0xFF647E16)),
    ToolTileColor(Color(0xFFF8DDEB), Color(0xFFF0C9DE), Color(0xFFAC3B78)),
)

private val DarkTiles = listOf(
    ToolTileColor(Color(0xFF3A1F26), Color(0xFF4A2731), Color(0xFFF6A8BC)),
    ToolTileColor(Color(0xFF3B2A1E), Color(0xFF4B3727), Color(0xFFF0B78C)),
    ToolTileColor(Color(0xFF1F2E1E), Color(0xFF2A3D29), Color(0xFFA8D48F)),
    ToolTileColor(Color(0xFF1C2735), Color(0xFF263547), Color(0xFF9CC4EA)),
    ToolTileColor(Color(0xFF2A2138), Color(0xFF372C49), Color(0xFFCBA6F5)),
    ToolTileColor(Color(0xFF332B17), Color(0xFF453A1F), Color(0xFFE6C979)),
    ToolTileColor(Color(0xFF14302C), Color(0xFF1C403A), Color(0xFF8FD5C6)),
    ToolTileColor(Color(0xFF23253B), Color(0xFF2E3150), Color(0xFFA9AFEE)),
    ToolTileColor(Color(0xFF2A2E17), Color(0xFF383D1F), Color(0xFFC6D68A)),
    ToolTileColor(Color(0xFF35202C), Color(0xFF452A39), Color(0xFFEEA6CC)),
)

object ToolPalette {

    /** 取第 [index] 张卡片（超出配色数量时循环，配色只负责区分度，不是语义）。 */
    @Composable
    @ReadOnlyComposable
    fun of(index: Int): ToolTileColor {
        val tiles = if (LocalIsDarkTheme.current) DarkTiles else LightTiles
        return tiles[((index % tiles.size) + tiles.size) % tiles.size]
    }

    val size: Int get() = LightTiles.size
}