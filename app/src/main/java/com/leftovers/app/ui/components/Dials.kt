package com.leftovers.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import kotlinx.coroutines.launch

/**
 * A ruler under the finger, like a tape measure: drag it sideways to change [value] a [step] at a time, flick it to
 * run on and slow down, and it settles on a mark. Each mark passed is felt as a light tick, the phone's own for
 * moving through choices. Every [majorEvery]th mark is taller and can carry a [label]. The value is always a whole
 * number of steps, so dragging lands on round amounts.
 */
@Composable
fun ValueTape(
    value: Long,
    onValueChange: (Long) -> Unit,
    step: Long,
    modifier: Modifier = Modifier,
    min: Long = 0,
    max: Long = Long.MAX_VALUE / 4,
    majorEvery: Int = 10,
    label: ((Long) -> String)? = null,
    tint: Color = LocalAppColors.current.accent,
) {
    val c = LocalAppColors.current
    val view = LocalView.current
    val density = LocalDensity.current
    val gap = with(density) { 11.dp.toPx() }
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(onValueChange)
    // Where the tape is, in steps: fractional while it moves, whole when it rests.
    val pos = remember { Animatable(value.toFloat() / step) }
    var dragging by remember { mutableStateOf(false) }
    var last by remember { mutableStateOf(value) }
    val lo = min.toFloat() / step
    val hi = max.toFloat() / step
    // Changed from outside (typed, or a −/+ button): the tape glides there.
    LaunchedEffect(value, step) {
        if (!dragging && value != last) {
            last = value
            pos.animateTo(value.toFloat() / step, spring(dampingRatio = 1f, stiffness = 300f))
        } else if (!dragging) pos.snapTo(value.toFloat() / step)
    }
    fun report(at: Float) {
        val v = (at.coerceIn(lo, hi).toDouble().let { kotlin.math.round(it) }.toLong() * step).coerceIn(min, max)
        if (v != last) {
            last = v
            Haptics.select(view)
            latest(v)
        }
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = c.textSecondary)
    Box(
        modifier
            .height(if (label != null) 64.dp else 48.dp)
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { dx ->
                    scope.launch {
                        val next = (pos.value - dx / gap).coerceIn(lo, hi)
                        pos.snapTo(next)
                        report(next)
                    }
                },
                onDragStarted = { dragging = true },
                onDragStopped = { velocity ->
                    // Thrown: it runs on and slows, ticking as it goes, then rests on the nearest mark.
                    pos.updateBounds(lo, hi)
                    pos.animateDecay(-velocity / gap, exponentialDecay(frictionMultiplier = 2.2f)) { report(this.value) }
                    val rest = kotlin.math.round(pos.value)
                    pos.animateTo(rest, spring(dampingRatio = 0.9f, stiffness = 600f)) { report(this.value) }
                    report(rest)
                    dragging = false
                },
            )
            // Marks fade out towards both ends, so the tape seems to run on past the edges.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        Canvas(Modifier.matchParentSize()) {
            val mid = size.width / 2
            val at = pos.value
            val first = kotlin.math.floor(at - mid / gap).toLong() - 1
            val last2 = kotlin.math.ceil(at + mid / gap).toLong() + 1
            val baseline = with(density) { 30.dp.toPx() }
            for (i in first..last2) {
                if (i < kotlin.math.ceil(lo) || i > kotlin.math.floor(hi)) continue
                val x = mid + (i - at) * gap
                val major = i % majorEvery == 0L
                val half = majorEvery % 2 == 0 && i % (majorEvery / 2) == 0L && !major
                val h = with(density) { (if (major) 22.dp else if (half) 15.dp else 9.dp).toPx() }
                drawLine(
                    c.textPrimary.copy(alpha = if (major) 0.7f else 0.28f),
                    Offset(x, baseline - h), Offset(x, baseline),
                    strokeWidth = with(density) { (if (major) 2.dp else 1.5.dp).toPx() }, cap = StrokeCap.Round,
                )
                if (major && label != null) {
                    val text = label(i * step)
                    val m = measurer.measure(text, labelStyle)
                    drawText(m, topLeft = Offset(x - m.size.width / 2f, baseline + with(density) { 8.dp.toPx() }))
                }
            }
            // The needle, in the accent, over the middle.
            val needleTop = with(density) { 2.dp.toPx() }
            drawLine(tint, Offset(mid, needleTop), Offset(mid, baseline + with(density) { 2.dp.toPx() }), strokeWidth = with(density) { 3.dp.toPx() }, cap = StrokeCap.Round)
            drawCircle(tint, radius = with(density) { 4.dp.toPx() }, center = Offset(mid, needleTop))
            // The fade at the ends.
            drawRect(
                Brush.horizontalGradient(0f to Color.Transparent, 0.22f to Color.Black, 0.78f to Color.Black, 1f to Color.Transparent),
                blendMode = BlendMode.DstIn,
            )
        }
    }
}

/** A step that keeps amounts round at any size: ₹10 under ₹1,000, then ₹100, ₹500, ₹1,000 and ₹5,000. */
fun amountStep(minor: Long): Long = when {
    minor < 1_000_00 -> 10_00
    minor < 10_000_00 -> 100_00
    minor < 1_00_000_00 -> 500_00
    minor < 10_00_000_00 -> 1_000_00
    else -> 5_000_00
}

/**
 * An amount to set: the number large in the middle, typed when tapped, over a [ValueTape] to drag it in round steps,
 * with − and + to nudge it a step either way. [text] is what's typed, as the app's other money fields keep it.
 */
@Composable
fun AmountDial(
    text: String,
    onTextChange: (String) -> Unit,
    symbol: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    hint: String? = null,
    toMinor: (String) -> Long?,
    fromMinor: (Long) -> String,
    tint: Color = LocalAppColors.current.accent,
    group: (String) -> String = { it },
) {
    val c = LocalAppColors.current
    val view = LocalView.current
    val minor = toMinor(text) ?: 0L
    val grouping = remember(group) { Grouping(group) }
    // The step is chosen when the amount settles, so it doesn't change under the finger.
    var step by remember { mutableStateOf(amountStep(minor)) }
    var lastStep by remember { mutableFloatStateOf(0f) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (label != null) Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            Text(symbol, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium), color = c.textTertiary)
            Spacer(Modifier.width(6.dp))
            BasicTextField(
                value = text,
                onValueChange = { t -> onTextChange(t.filter { it.isDigit() || it == '.' }.take(14)) },
                textStyle = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold, color = c.textPrimary, textAlign = TextAlign.Start, letterSpacing = (-1).sp),
                singleLine = true,
                cursorBrush = SolidColor(tint),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                visualTransformation = grouping,
                modifier = Modifier.width(IntrinsicWidthOf(group(text))),
                decorationBox = { inner ->
                    Box {
                        if (text.isEmpty()) Text("0", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp), color = c.textTertiary)
                        inner()
                    }
                },
            )
        }
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            NudgeButton(Lucide.Minus, "Less") {
                Haptics.select(view)
                onTextChange(fromMinor(((minor - 1) / step * step).coerceAtLeast(0)))
            }
            ValueTape(
                value = (minor / step) * step,
                onValueChange = { onTextChange(fromMinor(it)) },
                step = step,
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                majorEvery = 10,
                tint = tint,
            )
            NudgeButton(Lucide.Plus, "More") {
                Haptics.select(view)
                onTextChange(fromMinor((minor / step + 1) * step))
            }
        }
        // A new size of amount gets steps to match, once the finger is off.
        LaunchedEffect(minor) {
            kotlinx.coroutines.delay(600)
            step = amountStep(minor)
        }
    }
}

/** Wide enough for [text] in the dial's large style, so the amount stays centred as it grows. */
@Composable
private fun IntrinsicWidthOf(text: String): androidx.compose.ui.unit.Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp)
    val px = measurer.measure(text.ifEmpty { "0" }, style).size.width
    return with(LocalDensity.current) { px.toDp() } + 4.dp
}

/**
 * Shows typed digits grouped ("12500" as "12,500") while they stay plain underneath. The cursor keeps its place: each
 * typed character is found in order in the grouped text, which only adds separators.
 */
private class Grouping(private val group: (String) -> String) : androidx.compose.ui.text.input.VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.input.TransformedText {
        val raw = text.text
        val out = group(raw)
        val at = IntArray(raw.length + 1)
        var j = 0
        for (i in raw.indices) {
            while (j < out.length && out[j] != raw[i]) j++
            if (j >= out.length) return androidx.compose.ui.text.input.TransformedText(text, androidx.compose.ui.text.input.OffsetMapping.Identity)
            at[i] = j++
        }
        at[raw.length] = out.length
        val mapping = object : androidx.compose.ui.text.input.OffsetMapping {
            override fun originalToTransformed(offset: Int) = at[offset.coerceIn(0, raw.length)]
            override fun transformedToOriginal(offset: Int) = (0 until raw.length).count { at[it] < offset }
        }
        return androidx.compose.ui.text.input.TransformedText(androidx.compose.ui.text.AnnotatedString(out), mapping)
    }
    override fun equals(other: Any?) = other is Grouping && other.group === group
    override fun hashCode() = group.hashCode()
}

@Composable
private fun NudgeButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Box(
        Modifier
            .size(40.dp)
            .pressable(onClick, pressedScale = 0.88f)
            .clip(CircleShape)
            .background(c.glass)
            .border(1.dp, glassBorder(c), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = c.textPrimary, modifier = Modifier.size(18.dp))
    }
}

/**
 * How many months, on a [ValueTape] marked in months with a label every [labelEvery]: the number large above it,
 * with [caption] under (when that comes to, say).
 */
@Composable
fun MonthDial(
    months: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    range: IntRange = 1..60,
    caption: String? = null,
    labelEvery: Int = 6,
) {
    val c = LocalAppColors.current
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            androidx.compose.animation.AnimatedContent(
                months,
                transitionSpec = {
                    val up = targetState > initialState
                    (androidx.compose.animation.slideInVertically { if (up) it / 2 else -it / 2 } + androidx.compose.animation.fadeIn()) togetherWith
                        (androidx.compose.animation.slideOutVertically { if (up) -it / 2 else it / 2 } + androidx.compose.animation.fadeOut())
                },
                label = "months",
            ) { m ->
                Text("$m", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp), color = c.textPrimary)
            }
            Spacer(Modifier.width(8.dp))
            Text(if (months == 1) "month" else "months", style = MaterialTheme.typography.titleMedium, color = c.textSecondary, modifier = Modifier.padding(bottom = 8.dp))
        }
        if (caption != null) Text(caption, style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
        Spacer(Modifier.height(8.dp))
        ValueTape(
            value = months.toLong(),
            onValueChange = { onChange(it.toInt()) },
            step = 1,
            min = range.first.toLong(),
            max = range.last.toLong(),
            majorEvery = labelEvery,
            label = { m -> if (m % 12 == 0L) "${m / 12}y" else "${m}m" },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** An account to choose, as a small card with its balance. */
data class AccountChoice(val id: Long?, val name: String, val icon: ImageVector?, val color: Color, val balance: String?)

/**
 * Accounts side by side as cards, each with its balance, so where the money goes or comes from is plain. The chosen
 * one lifts, in the accent, with a tick.
 */
@Composable
fun AccountCards(choices: List<AccountChoice>, selected: Long?, onSelect: (Long?) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val view = LocalView.current
    LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(choices, key = { it.id ?: -1L }) { a ->
            val on = a.id == selected
            val lift by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 500f), label = "lift")
            val edge by animateColorAsState(if (on) c.accent else Color.Transparent, label = "edge")
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier
                    .width(132.dp)
                    .graphicsLayer { scaleX = 1f + 0.03f * lift; scaleY = 1f + 0.03f * lift }
                    .pressable({ if (!on) Haptics.select(view); onSelect(a.id) }, pressedScale = 0.95f)
                    .clip(shape)
                    .background(if (on) c.accent.copy(alpha = 0.14f) else c.glass)
                    .border(if (on) 1.5.dp else 1.dp, if (on) SolidColor(edge) else glassBorder(c), shape)
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(a.color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                        if (a.icon != null) Icon(a.icon, contentDescription = null, tint = a.color, modifier = Modifier.size(15.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    if (on) Box(Modifier.size(20.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                        Icon(Lucide.Check, contentDescription = "Chosen", tint = c.onAccent, modifier = Modifier.size(12.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(a.name, style = MaterialTheme.typography.labelLarge, color = c.textPrimary, maxLines = 1)
                if (a.balance != null) Text(a.balance, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1)
            }
        }
    }
}

/** A section's name over its control, small and quiet, so the controls carry the form. */
@Composable
fun FormLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
        color = LocalAppColors.current.textTertiary,
        modifier = modifier.padding(start = 4.dp),
    )
}
