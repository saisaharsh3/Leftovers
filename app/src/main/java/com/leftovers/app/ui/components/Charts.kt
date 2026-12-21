package com.leftovers.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.sp
import com.leftovers.app.ui.theme.LocalAppColors
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

data class ChartSlice(val value: Float, val color: Color)

/** Ring of rounded segments separated by small gaps. */
@Composable
fun DonutChart(
    slices: List<ChartSlice>,
    modifier: Modifier = Modifier,
    thickness: Dp = 14.dp,
    center: @Composable BoxScope.() -> Unit = {},
) {
    val c = LocalAppColors.current
    val progress = remember(slices) { Animatable(0f) }
    LaunchedEffect(slices) { progress.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = thickness.toPx()
            val d = size.minDimension - stroke
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            drawArc(c.glassStrong, 0f, 360f, false, topLeft, Size(d, d), style = Stroke(stroke))
            val total = slices.sumOf { it.value.toDouble() }.toFloat()
            if (total <= 0f) return@Canvas
            // Gap measured in degrees so round caps never touch.
            val gap = if (slices.size > 1) (stroke / (d / 2f)) * 57.3f + 3f else 0f
            var start = -90f
            slices.forEach { s ->
                val sweep = 360f * (s.value / total) * progress.value
                if (sweep > gap + 0.5f) {
                    drawArc(s.color, start + gap / 2, sweep - gap, false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
                }
                start += sweep
            }
        }
        center()
    }
}

/** 240° arc gauge used for budgets. [fraction] is the part used. */
@Composable
fun Gauge(
    fraction: Float,
    modifier: Modifier = Modifier,
    thickness: Dp = 14.dp,
    /** How far through the budget's days today is: a small mark where spending would be at an even pace. */
    pace: Float? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val c = LocalAppColors.current
    val color = budgetColor(fraction)
    val mark = c.textPrimary
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), spring(dampingRatio = 0.85f, stiffness = 40f), label = "gauge")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = thickness.toPx()
            val d = size.minDimension - stroke
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            val start = 150f
            val sweep = 240f
            drawArc(c.glassStrong, start, sweep, false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
            if (animated > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(color.copy(alpha = 0.55f), color, color.copy(alpha = 0.55f)), center = center),
                    startAngle = start,
                    sweepAngle = sweep * animated,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(d, d),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            pace?.let { p ->
                // A short line across the ring at today's point, with a dark edge so it reads over any colour.
                val a = Math.toRadians((start + sweep * p.coerceIn(0f, 1f)).toDouble())
                val r = d / 2
                val dir = Offset(kotlin.math.cos(a).toFloat(), kotlin.math.sin(a).toFloat())
                val inner = center + dir * (r - stroke * 0.85f)
                val outer = center + dir * (r + stroke * 0.85f)
                drawLine(Color.Black.copy(alpha = 0.25f), inner, outer, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
                drawLine(mark, inner, outer, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        content()
    }
}

/** A day that's over, since [from], with nothing spent. Today doesn't count yet: it isn't over. */
fun noSpendDay(date: LocalDate, spent: Long, from: LocalDate?, today: LocalDate = LocalDate.now()): Boolean =
    from != null && spent == 0L && !date.isBefore(from) && date.isBefore(today)

/**
 * Calendar tinted by how each day compares with the average spending day. Days can be tapped. It runs from [start]
 * for [daily]'s days, so a month from the budget's start day (10 Dec to 9 Jan) shows just those; [selected] and
 * [onSelect] count days from 1 at [start].
 */
@Composable
fun SpendingCalendar(
    start: LocalDate,
    daily: List<Long>,
    modifier: Modifier = Modifier,
    selected: Int? = null,
    onSelect: ((Int) -> Unit)? = null,
    /** From when days with no spending get a soft dot: the first entry. Null leaves them plain. */
    noSpendFrom: LocalDate? = null,
) {
    val c = LocalAppColors.current
    val today = LocalDate.now()
    val spendDays = daily.filter { it > 0 }
    val average = if (spendDays.isEmpty()) 0L else spendDays.sum() / spendDays.size
    val leading = start.dayOfWeek.value - 1
    val cells: List<Int?> = List(leading) { null } + (1..daily.size).toList()
    val shape = RoundedCornerShape(10.dp)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall, color = c.textTertiary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until 7) {
                    val day = week.getOrNull(i)
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (day == null) return@Box
                        val spent = daily.getOrElse(day - 1) { 0L }
                        val tone = when {
                            spent == 0L -> null
                            spent <= average * 3 / 4 -> c.positive
                            spent <= average * 5 / 4 -> c.warning
                            else -> c.negative
                        }
                        val date = start.plusDays(day - 1L)
                        val isToday = date == today
                        val isSelected = day == selected
                        Box(
                            Modifier
                                .matchParentSize()
                                .then(if (onSelect != null) Modifier.pressable({ onSelect(day) }, pressedScale = 0.9f) else Modifier)
                                .clip(shape)
                                .background(
                                    when {
                                        isSelected -> c.accent.copy(alpha = 0.9f)
                                        else -> tone?.copy(alpha = 0.22f) ?: Color.Transparent
                                    },
                                )
                                .then(if (isToday && !isSelected) Modifier.border(1.5.dp, c.textPrimary, shape) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.labelMedium, color = if (isSelected) c.onAccent else tone ?: c.textTertiary)
                            // A day gone by with nothing spent: a small dot, a quiet well done.
                            if (noSpendDay(date, spent, noSpendFrom, today) && !isSelected) {
                                Box(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 4.dp)
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(c.positive),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
