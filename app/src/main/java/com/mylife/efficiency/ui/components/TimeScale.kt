package com.mylife.efficiency.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mylife.efficiency.ui.theme.RulerAmber
import com.mylife.efficiency.ui.theme.RulerLight
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** 指针在中间，向左拉增加。只绘制屏幕内的刻度，大范围也无需创建完整列表。 */
@Composable
internal fun TimeScale(
    value: Int,
    limits: IntRange,
    unit: String,
    cyclic: Boolean = false,
    onChange: (Int) -> Unit,
) {
    val pitch = with(LocalDensity.current) { 12.dp.toPx() }
    val current by rememberUpdatedState(value)
    val send by rememberUpdatedState(onChange)
    var dragging by remember(limits) { mutableStateOf(false) }
    var position by remember(limits) { mutableDoubleStateOf(value.toDouble()) }
    val drag = rememberDraggableState { delta ->
        val proposed = position - delta / pitch
        position = if (cyclic) proposed else proposed.coerceIn(limits.first.toDouble(), limits.last.toDouble())
        val next = limits.tickAt(position.roundToInt(), cyclic)
        if (next != current) send(next)
    }
    val paint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            color = RulerAmber.toArgb()
        }
    }
    Canvas(
        Modifier.fillMaxWidth().height(90.dp)
            .semantics {
                contentDescription = unit
                stateDescription = "$value $unit"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    value.toFloat(), limits.first.toFloat()..limits.last.toFloat(),
                    (limits.last - limits.first - 1).coerceAtLeast(0),
                )
                setProgress { desired ->
                    val next = desired.roundToInt().coerceIn(limits)
                    if (next != current) send(next)
                    next != current
                }
            }
            .draggable(
                state = drag, orientation = Orientation.Horizontal,
                onDragStarted = {
                    position = current.toDouble()
                    dragging = true
                },
                onDragStopped = {
                    send(limits.tickAt(position.roundToInt(), cyclic))
                    dragging = false
                },
            )
            .pointerInput(limits, pitch, cyclic) {
                detectTapGestures { point ->
                    val steps = ((point.x - size.width / 2f) / pitch).roundToInt()
                    send(limits.tickAt(current + steps, cyclic))
                }
            },
    ) {
        val center = size.width / 2f
        val at = if (dragging) position else value.toDouble()
        val radius = ceil(center / pitch).toInt()
        val middle = at.roundToInt()
        val first = if (cyclic) middle - radius else (middle - radius).coerceAtLeast(limits.first)
        val last = if (cyclic) middle + radius else (middle + radius).coerceAtMost(limits.last)
        val labelStep = if (middle >= 10000) 10 else 5
        paint.textSize = 13.sp.toPx().coerceAtMost(16.dp.toPx())
        for (tick in first..last) {
            val label = limits.tickAt(tick, cyclic)
            val x = center + (tick - at).toFloat() * pitch
            val fade = (1f - abs(x - center) / center).coerceIn(0f, 1f)
            val alpha = (0.14f + fade * 1.38f).coerceAtMost(1f)
            val major = label % labelStep == 0
            val mark = when {
                tick == middle -> RulerLight
                tick < middle -> RulerAmber
                else -> RulerAmber.copy(alpha = 0.32f)
            }
            val inset = if (major || tick == middle) 0f else 3.dp.toPx()
            drawLine(
                color = mark.copy(alpha = mark.alpha * alpha),
                start = Offset(x, 32.dp.toPx() + inset),
                end = Offset(x, 65.dp.toPx() - inset),
                strokeWidth = if (tick == middle) 4.5.dp.toPx() else 3.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            if (major) {
                paint.alpha = ((if (tick > middle) 160 else 255) * alpha).roundToInt()
                drawIntoCanvas { it.nativeCanvas.drawText(label.toString(), x, 17.dp.toPx(), paint) }
            }
        }
        val half = 6.dp.toPx()
        val tip = 72.dp.toPx()
        drawPath(Path().apply {
            moveTo(center, tip)
            lineTo(center + half, tip + 9.dp.toPx())
            lineTo(center - half, tip + 9.dp.toPx())
            close()
        }, RulerAmber)
    }
}
