package com.mylife.efficiency.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 间距与尺寸的唯一来源。禁止在页面里直接写 `.padding(13.dp)` 这类魔法数字，
 * 一律使用这里的刻度，保证视觉节奏一致。
 */
object Spacing {
    /** 2dp：只在文字与图标紧贴的极紧凑场景使用（如统计卡里的数值与标签）。 */
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp

    /** 页面左右安全边距。 */
    val screenHorizontal: Dp = 20.dp

    /** 日期条 / 横向滚动行左右内边距（HabitNow 采样 11dp）。 */
    val stripHorizontal: Dp = 11.dp

    /** 列表项之间的间距。 */
    val itemGap: Dp = sm
}

object Sizes {
    /** Material 最小可点击尺寸，不要低于它。 */
    val minTouchTarget: Dp = 48.dp

    /** 主按钮高度。 */
    val buttonHeight: Dp = 52.dp

    /** 一级页面自定义顶栏高度（参考 App 采样 154px ÷ 3.5）。 */
    val topBarHeight: Dp = 60.dp

    /** 顶栏图标热区（hamburger / 搜索 / 帮助）。 */
    val topBarIcon: Dp = 44.dp

    /** 日期条单格宽高（采样 154×201px）。 */
    val dateChipWidth: Dp = 44.dp
    val dateChipHeight: Dp = 57.dp

    /** 日期条格间距（采样 18px）。 */
    val dateChipGap: Dp = 5.dp

    /** 日期条格子圆角（参考 App 的 14dp；日历页周日期条也用它）。 */
    val dateChipRadius: Dp = 14.dp

    /** 工具行（All / 新建列表 / 筛选…）高度与药丸圆角。 */
    val toolRowHeight: Dp = 48.dp
    val pillRadius: Dp = 24.dp

    /** 列表行左侧圆角方形图标（采样 154px）。 */
    val rowIconBox: Dp = 44.dp
    val rowIconRadius: Dp = 14.dp

    /** 列表行右侧完成圆（采样 98px）。 */
    val rowCheckSize: Dp = 28.dp

    /** 标签药丸高度与字号。 */
    val tagHeight: Dp = 18.dp

    /** 底部栏总高（采样 280px）。 */
    val bottomBarHeight: Dp = 80.dp

    /** 底部栏选中项药丸。 */
    val tabPillWidth: Dp = 64.dp
    val tabPillHeight: Dp = 36.dp

    /** 悬浮添加按钮：圆角方形、无文字（参考 App 的 + 按钮）。 */
    val fabSize: Dp = 56.dp
    val fabRadius: Dp = 18.dp

    /** 侧边栏宽度占屏宽比例。 */
    const val drawerWidthFraction: Float = 0.80f

    /** 空状态插图容器直径。 */
    val emptyStateIconBox: Dp = 72.dp

    /** 空状态插图图标尺寸。 */
    val emptyStateIcon: Dp = 32.dp

    /** 首页时间轴左侧时间列的固定宽度（保证各行任务左边对齐）。 */
    val timelineTimeColumn: Dp = 44.dp

    /** 概览卡里三条统计之间的竖线高度。 */
    val statDividerHeight: Dp = 28.dp

    /** 首页习惯入口里的圆形图标底。 */
    val habitIconBox: Dp = 36.dp

    /** 上述圆形底里的图标尺寸。 */
    val habitIcon: Dp = 18.dp

    /** 习惯打卡按钮的圆形直径（比 48dp 触控区小，外面套 IconButton 保证触控面积）。 */
    val habitCheckSize: Dp = 26.dp

    /** 习惯卡里的 7 日圆圈直径。 */
    val habitDayCircle: Dp = 44.dp

    /** 日历时间轴：每小时的固定行高（周视图与日视图共用，保证两侧对齐）。 */
    val calendarHourHeight: Dp = 56.dp

    /** 日历时间轴左侧时刻列的宽度。 */
    val calendarHourColumn: Dp = 48.dp

    /** 周视图里每一天的列宽（7 列，超出屏幕宽度时可横向容纳）。 */
    val calendarWeekColumn: Dp = 72.dp

    /** 月视图单元格的高度。 */
    val calendarMonthCell: Dp = 52.dp

    /** 月视图单元格里的日程色点直径。 */
    val calendarDot: Dp = 6.dp

    /** 月视图 / 日视图顶部星期行的固定高度。 */
    val calendarWeekHeader: Dp = 44.dp

    /** 日期行里"今天"那颗实心圆/选中描边圈的直径（参考系统日历）。 */
    val calendarDayCircle: Dp = 36.dp

    /** 周视图日程块的圆角（参考系统日历的浅色圆角块）。 */
    val calendarEventRadius: Dp = 10.dp

    /** 日历"选中但非今天"那一天的描边粗细（36dp 圆圈上 2dp 偏笨重，取 1.5dp）。 */
    val calendarRingWidth: Dp = 1.5.dp

    /**
     * 周视图二维表格里一小时的像素高度。
     * 7 列并排后列宽只剩 ~48dp，用 56dp 一小时一屏看不到几行，故单独收一个更矮的刻度。
     */
    val calendarWeekHourHeight: Dp = 44.dp

    /** 工具页卡片：最小高度与圆角。 */
    val toolTileHeight: Dp = 112.dp
    val toolTileRadius: Dp = 20.dp

    /** 分类列表：左侧图标块边长与整行高度（对齐参考 App 的 Categories 页）。 */
    val categoryIconBlock: Dp = 56.dp
    val categoryRowHeight: Dp = 72.dp

    /** 列表行统一高度（首页今天流 / 任务页共用，对齐参考 App 的 72dp 行）。 */
    val rowHeight: Dp = 72.dp

    /**
     * 列表底部为悬浮按钮预留的高度。
     * 不长按、不遮挡最后一行：FAB 高 56dp + 上下各 16dp 呼吸 + 8dp 缓冲。
     */
    val fabClearance: Dp = 96.dp

    /** 说明文字收进"小圆圈问号"时的图标大小（热区仍是 minTouchTarget）。 */
    val infoHintIcon: Dp = 20.dp

    /** 工具卡里居中的图标圆环直径。 */
    val toolCircle: Dp = 52.dp

    /** 工具卡图标边长。 */
    val toolIcon: Dp = 26.dp

    /** 工具卡被长按拖起时的阴影高度（"拿起来"的视觉反馈）。 */
    val toolDragElevation: Dp = 12.dp

    /**
     * 习惯打卡条：左名称列定宽 + 右侧可横向滑动的日期格。
     * 参考 Habits（Loop）的列表：名称列定宽、日期格等宽，横向滑动时所有行一起动。
     */
    val habitStripNameWidth: Dp = 104.dp
    val habitStripCell: Dp = 40.dp
    val habitStripGap: Dp = 8.dp
    val habitStripRowHeight: Dp = 60.dp
    val habitStripHeaderHeight: Dp = 40.dp

    /** 任务列表左滑露出的删除区宽度与其中的图标边长。 */
    val swipeActionWidth: Dp = 88.dp
    val swipeActionIcon: Dp = 22.dp
}
