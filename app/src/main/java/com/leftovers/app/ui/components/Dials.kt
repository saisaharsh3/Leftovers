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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.horizontalScroll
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
 * A ruler under the finger, like a tape measure: drag it sideways to move from mark to mark, flick it to run on and
 * slow down, and it settles on a mark. Each mark passed is felt as a light tick, the phone's own for moving through
 * choices. [position] is where the value sits, in marks (between two when it was typed); [onMark] gets the mark it
 * comes to, from [first] to [last]. Every [majorEvery]th mark is taller and can carry a [label].
 */
@Composable
fun ValueTape(
    position: Float,
    onMark: (Long) -> Unit,
    modifier: Modifier = Modifier,
    first: Long = 0,
    last: Long,
    majorEvery: Int = 10,
    label: ((Long) -> String)? = null,
    tint: Color = LocalAppColors.current.accent,
    onGrab: () -> Unit = {},
) {
    val c = LocalAppColors.current
    val view = LocalView.current
    val density = LocalDensity.current
    val gap = with(density) { 11.dp.toPx() }
    val latest by rememberUpdatedState(onMark)
    // Where the tape is, in marks: fractional while it moves, whole when it rests.
    val pos = remember { Animatable(position) }
    var dragging by remember { mutableStateOf(false) }
    // Under the finger the tape follows it directly, not through queued animation steps that would land after the
    // release and stop the roll a flick starts.
    var held by remember { mutableStateOf(false) }
    var heldAt by remember { androidx.compose.runtime.mutableFloatStateOf(position) }
    var mark by remember { mutableStateOf(kotlin.math.round(position).toLong()) }
    val lo = first.toFloat()
    val hi = last.toFloat()
    // Changed from outside (typed, or a −/+ button): the tape glides there, ticking as each mark passes.
    LaunchedEffect(position) {
        if (!dragging) {
            if (kotlin.math.abs(pos.value - position) > 0.001f) {
                pos.animateTo(position, spring(dampingRatio = 1f, stiffness = 700f)) {
                    val m = kotlin.math.round(value).toLong()
                    if (m != mark) {
                        mark = m
                        Haptics.detent(view)
                    }
                }
            }
            mark = kotlin.math.round(position).toLong()
        }
    }
    fun report(at: Float) {
        val m = kotlin.math.round(at.coerceIn(lo, hi)).toLong()
        if (m != mark) {
            mark = m
            Haptics.detent(view)
            latest(m)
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
                    if (held) {
                        heldAt = (heldAt - dx / gap).coerceIn(lo, hi)
                        report(heldAt)
                    }
                },
                onDragStarted = {
                    // Grabbed, even mid-roll: it stops where it is and follows the finger from there.
                    pos.stop()
                    heldAt = pos.value
                    dragging = true
                    held = true
                    onGrab()
                },
                onDragStopped = { velocity ->
                    // Thrown: it rolls on and slows gradually, ticking as it goes, then rests on the nearest mark.
                    // However it ends, even grabbed again mid-roll, it follows what's typed afterwards.
                    try {
                        pos.snapTo(heldAt)
                        held = false
                        pos.updateBounds(lo, hi)
                        pos.animateDecay(-velocity / gap, exponentialDecay(frictionMultiplier = 0.35f)) { report(this.value) }
                        val rest = kotlin.math.round(pos.value)
                        pos.animateTo(rest, spring(dampingRatio = 0.9f, stiffness = 600f)) { report(this.value) }
                        report(rest)
                    } finally {
                        held = false
                        dragging = false
                    }
                },
            )
            // Marks fade out towards both ends, so the tape seems to run on past the edges.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        Canvas(Modifier.matchParentSize()) {
            val mid = size.width / 2
            val at = if (held) heldAt else pos.value
            val from = maxOf(first, kotlin.math.floor(at - mid / gap).toLong() - 1)
            val to = minOf(last, kotlin.math.ceil(at + mid / gap).toLong() + 1)
            val baseline = with(density) { 30.dp.toPx() }
            for (i in from..to) {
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
                    val m = measurer.measure(label(i), labelStyle)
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

/*
 * The amount ruler. Every mark is the same distance apart, but what a mark is worth grows with the amount, so one
 * drag goes from ₹10 to lakhs and every stop is a round number: ₹10 a mark up to ₹1,000, ₹100 up to ₹10,000, ₹500 up
 * to ₹1 lakh, ₹5,000 up to ₹10 lakh, ₹50,000 up to ₹1 crore and ₹5 lakh after. Amounts are in minor units.
 */
private val tierStart = longArrayOf(0, 1_000_00, 10_000_00, 1_00_000_00, 10_00_000_00, 1_00_00_000_00)
private val tierStep = longArrayOf(10_00, 100_00, 500_00, 5_000_00, 50_000_00, 5_00_000_00)

/** Most an amount can be when typed: nine whole digits. */
private const val MAX_AMOUNT = 999_999_999_00L

/** The amount at a [mark] of the ruler. */
internal fun amountAt(mark: Long): Long {
    var left = mark.coerceAtLeast(0)
    for (t in tierStart.indices) {
        val marks = if (t + 1 < tierStart.size) (tierStart[t + 1] - tierStart[t]) / tierStep[t] else Long.MAX_VALUE
        if (left <= marks) return tierStart[t] + left * tierStep[t]
        left -= marks
    }
    error("unreachable")
}

/** Where [minor] sits on the ruler, in marks: between two when it isn't on one. */
internal fun amountMark(minor: Long): Double {
    val v = minor.coerceAtLeast(0)
    var base = 0L
    for (t in tierStart.indices) {
        val end = if (t + 1 < tierStart.size) tierStart[t + 1] else Long.MAX_VALUE
        if (v < end) return base + (v - tierStart[t]).toDouble() / tierStep[t]
        base += (end - tierStart[t]) / tierStep[t]
    }
    error("unreachable")
}

/** The ruler's last mark: the biggest amount on it that can still be typed. */
internal val lastAmountMark: Long = kotlin.math.floor(amountMark(MAX_AMOUNT)).toLong()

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
    markLabel: ((Long) -> String)? = null,
) {
    val c = LocalAppColors.current
    val view = LocalView.current
    val minor = toMinor(text) ?: 0L
    val grouping = remember(group) { Grouping(group) }
    val at = amountMark(minor)
    // Typing ends when the keyboard goes away, or the dial or a button is used: the cursor goes with it.
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    var typing by remember { mutableStateOf(false) }
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    val keyboard = androidx.compose.foundation.layout.WindowInsets.isImeVisible
    LaunchedEffect(keyboard) { if (!keyboard && typing) focus.clearFocus() }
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
                modifier = Modifier
                    .width(IntrinsicWidthOf(group(text)))
                    .onFocusChanged { typing = it.isFocused },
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
            NudgeButton(Lucide.Minus, "Less", onPress = { focus.clearFocus() }) {
                onTextChange(fromMinor(amountAt((kotlin.math.ceil(at).toLong() - 1).coerceAtLeast(0))))
            }
            ValueTape(
                position = at.toFloat(),
                onMark = { onTextChange(fromMinor(amountAt(it))) },
                last = lastAmountMark,
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                majorEvery = 10,
                label = markLabel?.let { f -> { m: Long -> f(amountAt(m)) } },
                tint = tint,
                onGrab = { focus.clearFocus() },
            )
            NudgeButton(Lucide.Plus, "More", onPress = { focus.clearFocus() }) {
                onTextChange(fromMinor(amountAt((kotlin.math.floor(at).toLong() + 1).coerceAtMost(lastAmountMark))))
            }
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

/**
 * − or +: a tap is one step; held, it keeps stepping, faster and faster, until let go. [onStep] is read fresh each
 * time, so every step goes on from where the last one left the amount.
 */
@Composable
private fun NudgeButton(icon: ImageVector, description: String, onPress: () -> Unit = {}, onStep: () -> Unit) {
    val c = LocalAppColors.current
    val step by rememberUpdatedState(onStep)
    val scope = rememberCoroutineScope()
    var held by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (held) 0.88f else 1f, spring(dampingRatio = 0.6f, stiffness = 600f), label = "nudge")
    Box(
        Modifier
            .size(40.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(c.glass)
            .border(1.dp, glassBorder(c), CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    held = true
                    onPress()
                    val repeat = scope.launch {
                        step()
                        kotlinx.coroutines.delay(350)
                        var wait = 140L
                        while (true) {
                            step()
                            kotlinx.coroutines.delay(wait)
                            wait = (wait * 0.8).toLong().coerceAtLeast(16)
                        }
                    }
                    tryAwaitRelease()
                    repeat.cancel()
                    held = false
                })
            }
            .semantics {
                role = androidx.compose.ui.semantics.Role.Button
                contentDescription = description
                onClick { step(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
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
    /** What's counted, as one and as more: months by default, or days or weeks. */
    unit: Pair<String, String> = "month" to "months",
    markLabel: (Long) -> String = { m -> if (m % 12 == 0L) "${m / 12}y" else "${m}m" },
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
            Text(if (months == 1) unit.first else unit.second, style = MaterialTheme.typography.titleMedium, color = c.textSecondary, modifier = Modifier.padding(bottom = 8.dp))
        }
        if (caption != null) Text(caption, style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
        Spacer(Modifier.height(8.dp))
        ValueTape(
            position = months.toFloat(),
            onMark = { onChange(it.toInt()) },
            first = range.first.toLong(),
            last = range.last.toLong(),
            majorEvery = labelEvery,
            label = markLabel,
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
    // Room around the row, so the chosen card's lift and edge aren't cut off at the ends.
    LazyRow(
        modifier,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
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

/**
 * [AccountCards] where several can be chosen, for filtering: the one with a null id (All) is chosen when [selected] is
 * empty, the rest when they're in it.
 */
@Composable
fun AccountCards(choices: List<AccountChoice>, selected: Set<Long>, onToggle: (Long?) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val view = LocalView.current
    LazyRow(
        modifier,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(choices, key = { it.id ?: -1L }) { a ->
            val on = if (a.id == null) selected.isEmpty() else a.id in selected
            val lift by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 500f), label = "lift")
            val edge by animateColorAsState(if (on) c.accent else Color.Transparent, label = "edge")
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier
                    .width(132.dp)
                    .graphicsLayer { scaleX = 1f + 0.03f * lift; scaleY = 1f + 0.03f * lift }
                    .pressable({ Haptics.select(view); onToggle(a.id) }, pressedScale = 0.95f)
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

/** The wheel's heading, and the search beside it that turns the wheel to the first category whose name matches. */
@Composable
private fun WheelSearch(label: String, choices: List<CategoryChoice>, onSelect: (Long) -> Unit) {
    val c = LocalAppColors.current
    val view = LocalView.current
    var open by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val match = if (query.isBlank()) null else {
        val q = query.trim()
        choices.firstOrNull { it.name.startsWith(q, ignoreCase = true) } ?: choices.firstOrNull { it.name.contains(q, ignoreCase = true) }
    }
    LaunchedEffect(match?.id) { match?.let { onSelect(it.id) } }
    LaunchedEffect(open) { if (open) focus.requestFocus() }
    Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.animation.AnimatedContent(open, Modifier.weight(1f), label = "search") { searching ->
            if (!searching) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) { FormLabel(label) }
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.glass)
                        .border(1.dp, glassBorder(c), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text("Search categories", style = MaterialTheme.typography.bodyMedium, color = c.textTertiary)
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it.take(24) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.textPrimary),
                            cursorBrush = SolidColor(c.accent),
                            keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { focusManager.clearFocus() }),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                    }
                    if (query.isNotBlank() && match == null) {
                        Text("No match", style = MaterialTheme.typography.labelMedium, color = c.textTertiary)
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (open) c.accent.copy(alpha = 0.16f) else c.glass)
                .border(1.dp, glassBorder(c), CircleShape)
                .pressable({
                    Haptics.select(view)
                    if (open) { query = ""; focusManager.clearFocus() }
                    open = !open
                }, pressedScale = 0.88f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (open) Lucide.X else Lucide.Search, contentDescription = if (open) "Close search" else "Search categories", tint = if (open) c.accent else c.textSecondary, modifier = Modifier.size(17.dp))
        }
    }
}

/** A category to choose. */
data class CategoryChoice(val id: Long, val name: String, val icon: ImageVector, val color: Color)

/**
 * Categories on a wheel, like the amount's ruler: one row however many there are. Swipe it and the one that comes to
 * rest under the lens in the middle is chosen, with a tick you feel as each passes; tap one and it glides to the
 * middle. The chosen one fills with its colour, the others shrink and fade with distance, and its name shows below.
 * Given a [label], it heads the wheel with a search beside it: type part of a name and the wheel turns to it.
 */
@Composable
fun CategoryWheel(choices: List<CategoryChoice>, selected: Long?, onSelect: (Long) -> Unit, modifier: Modifier = Modifier, label: String? = null) {
    if (label != null) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WheelSearch(label, choices, onSelect)
            CategoryWheel(choices, selected, onSelect)
        }
        return
    }
    val c = LocalAppColors.current
    val view = LocalView.current
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(onSelect)
    val chosen by rememberUpdatedState(selected)
    val itemWidth = 72.dp
    val centered by remember {
        androidx.compose.runtime.derivedStateOf {
            val info = state.layoutInfo
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { kotlin.math.abs(it.offset + it.size / 2 - mid) }?.index ?: -1
        }
    }
    // Gliding to a choice made by a tap, a search or elsewhere: those it passes tick but aren't chosen.
    var gliding by remember { mutableStateOf(false) }
    // Opens on the chosen one; later, follows a choice made elsewhere (such as switching Payment and Income).
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(selected, choices) {
        val i = choices.indexOfFirst { it.id == selected }
        if (!opened) {
            opened = true
            if (i >= 0) state.scrollToItem(i)
        } else if (i >= 0 && i != centered && (gliding || !state.isScrollInProgress)) {
            gliding = true
            try { state.animateScrollToItem(i) } finally { gliding = false }
        }
    }
    // Moved by a swipe or a fling: what passes under the lens is chosen, with a tick.
    LaunchedEffect(centered) {
        val id = choices.getOrNull(centered)?.id ?: return@LaunchedEffect
        if (gliding) {
            if (id != chosen) Haptics.detent(view)
        } else if (state.isScrollInProgress && id != chosen) {
            Haptics.detent(view)
            latest(id)
        }
    }
    val current = choices.firstOrNull { it.id == selected }
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth()) {
        val side = (maxWidth - itemWidth) / 2
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(84.dp), contentAlignment = Alignment.Center) {
                // The lens: where the choice sits, in its colour.
                val lens by animateColorAsState(current?.color ?: c.textTertiary, label = "lens")
                val lensShape = RoundedCornerShape(24.dp)
                Box(
                    Modifier
                        .size(70.dp)
                        .clip(lensShape)
                        .background(lens.copy(alpha = 0.14f))
                        .border(1.5.dp, lens.copy(alpha = if (current != null) 0.85f else 0.3f), lensShape),
                )
                androidx.compose.foundation.lazy.LazyRow(
                    state = state,
                    flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(state),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = side),
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                Brush.horizontalGradient(0f to Color.Transparent, 0.2f to Color.Black, 0.8f to Color.Black, 1f to Color.Transparent),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                ) {
                    itemsIndexed(choices, key = { _, it -> it.id }) { i, cat ->
                        val on = cat.id == selected
                        val fill by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "fill")
                        Box(
                            Modifier
                                .width(itemWidth)
                                .height(84.dp)
                                // Smaller and fainter the further from the middle.
                                .graphicsLayer {
                                    val info = state.layoutInfo
                                    val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                                    val item = info.visibleItemsInfo.firstOrNull { it.index == i }
                                    val d = if (item == null) 2.5f else (kotlin.math.abs(item.offset + item.size / 2f - mid) / item.size).coerceAtMost(2.5f)
                                    val scale = 1f - 0.13f * d
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = 1f - 0.28f * d
                                }
                                .pressable({ if (cat.id != chosen) latest(cat.id) else scope.launch { state.animateScrollToItem(i) } }, pressedScale = 0.9f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(androidx.compose.ui.graphics.lerp(cat.color.copy(alpha = 0.16f), cat.color, fill.coerceIn(0f, 1f))),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(cat.icon, contentDescription = cat.name, tint = androidx.compose.ui.graphics.lerp(cat.color, Color(0xFF101010), fill.coerceIn(0f, 1f)), modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                }
            }
            androidx.compose.animation.AnimatedContent(
                current?.name ?: "Swipe to choose",
                transitionSpec = {
                    (androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.92f)) togetherWith androidx.compose.animation.fadeOut()
                },
                label = "name",
            ) { name ->
                Text(name, style = MaterialTheme.typography.titleSmall, color = if (current != null) c.textPrimary else c.textTertiary)
            }
            val at = choices.indexOfFirst { it.id == selected }
            Text(
                if (at >= 0) "${at + 1} of ${choices.size}" else "${choices.size} categories",
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
            )
        }
    }
}

/**
 * One choice of a few. When they all fit across, a rail: the chosen one under an accent pill that slides from the old
 * choice to the new. When they don't, a wheel like the amount's dial: swipe it and the one that comes to rest in the
 * middle is chosen, filled in the accent, the others fading away to the sides; tap one and it glides to the middle.
 * A tick you feel at each change either way. [selected] not among [options] (a name typed in, say) chooses none.
 */
@Composable
fun <T> ChoiceRail(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: (T) -> ImageVector? = { null },
    iconTint: (T) -> Color? = { null },
) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth()) {
        // Each option's width as the rail draws it: its text, 16dp either side, and its icon if it has one.
        val widths = options.map { o ->
            with(density) { measurer.measure(label(o), style).size.width.toDp() } + 36.dp + (if (icon(o) != null) 23.dp else 0.dp)
        }
        val fits = widths.fold(8.dp) { a, b -> a + b } <= maxWidth
        if (fits) PillRail(options, selected, label, onSelect, Modifier.fillMaxWidth(), icon, iconTint)
        else ChoiceWheel(options, selected, label, onSelect, widths, maxWidth, icon, iconTint)
    }
}

@Composable
private fun <T> ChoiceWheel(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    widths: List<androidx.compose.ui.unit.Dp>,
    width: androidx.compose.ui.unit.Dp,
    icon: (T) -> ImageVector?,
    iconTint: (T) -> Color?,
) {
    val c = LocalAppColors.current
    val view = LocalView.current
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(onSelect)
    val chosen by rememberUpdatedState(selected)
    val at = options.indexOf(selected)
    val centered by remember {
        androidx.compose.runtime.derivedStateOf {
            val info = state.layoutInfo
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { kotlin.math.abs(it.offset + it.size / 2 - mid) }?.index ?: -1
        }
    }
    // Brings option [i] to the middle: straight there when opening, gliding after.
    suspend fun centre(i: Int, glide: Boolean) {
        if (state.layoutInfo.visibleItemsInfo.none { it.index == i }) state.scrollToItem(i)
        val info = state.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == i } ?: return
        val delta = item.offset + item.size / 2f - (info.viewportStartOffset + info.viewportEndOffset) / 2f
        if (glide) state.animateScrollBy(delta, spring(dampingRatio = 0.85f, stiffness = 380f)) else state.scrollBy(delta)
    }
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(at, options) {
        val i = if (at >= 0) at else 0
        if (!opened) {
            opened = true
            centre(i, glide = false)
        } else if (at >= 0 && at != centered && !state.isScrollInProgress) centre(at, glide = true)
    }
    LaunchedEffect(centered) {
        val option = options.getOrNull(centered) ?: return@LaunchedEffect
        if (state.isScrollInProgress && option != chosen) {
            Haptics.detent(view)
            latest(option)
        }
    }
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.glass)
            .border(1.dp, glassBorder(c), shape)
            .padding(vertical = 4.dp),
    ) {
        androidx.compose.foundation.lazy.LazyRow(
            state = state,
            flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(
                state, snapPosition = androidx.compose.foundation.gestures.snapping.SnapPosition.Center,
            ),
            // The first and last can come to the middle too.
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = ((width - widths.first()) / 2).coerceAtLeast(0.dp),
                end = ((width - widths.last()) / 2).coerceAtLeast(0.dp),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.horizontalGradient(0f to Color.Transparent, 0.18f to Color.Black, 0.82f to Color.Black, 1f to Color.Transparent),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            itemsIndexed(options) { i, option ->
                val on = i == at
                val fill by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 500f), label = "wheelFill")
                Row(
                    Modifier
                        .width(widths[i])
                        // Fainter and smaller the further from the middle.
                        .graphicsLayer {
                            val info = state.layoutInfo
                            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                            val item = info.visibleItemsInfo.firstOrNull { it.index == i }
                            val d = if (item == null) 1f else (kotlin.math.abs(item.offset + item.size / 2f - mid) / (size.width * 1.6f)).coerceIn(0f, 1f)
                            val scale = 1f - 0.12f * d
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - 0.55f * d
                        }
                        .clip(shape)
                        .background(c.accent.copy(alpha = fill.coerceIn(0f, 1f)))
                        .pressable({ scope.launch { centre(i, glide = true) } }, pressedScale = 0.94f)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    val tint = androidx.compose.ui.graphics.lerp(iconTint(option) ?: c.textSecondary, c.onAccent, fill.coerceIn(0f, 1f))
                    icon(option)?.let {
                        Icon(it, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(7.dp))
                    }
                    Text(
                        label(option),
                        style = MaterialTheme.typography.labelLarge,
                        color = androidx.compose.ui.graphics.lerp(c.textPrimary, c.onAccent, fill.coerceIn(0f, 1f)),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/** The options in a row, the chosen one under an accent pill that slides from the old choice to the new. */
@Composable
private fun <T> PillRail(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: (T) -> ImageVector? = { null },
    iconTint: (T) -> Color? = { null },
) {
    val c = LocalAppColors.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scroll = androidx.compose.foundation.rememberScrollState()
    // Where each option sits in the row, in px: its left edge and width.
    val spots = remember { androidx.compose.runtime.mutableStateMapOf<Int, Pair<Float, Float>>() }
    val at = options.indexOf(selected)
    val spot = spots[at]
    val x by animateFloatAsState(spot?.first ?: 0f, spring(dampingRatio = 0.78f, stiffness = 420f), label = "pillX")
    val w by animateFloatAsState(spot?.second ?: 0f, spring(dampingRatio = 0.78f, stiffness = 420f), label = "pillW")
    val shown by animateFloatAsState(if (spot != null) 1f else 0f, label = "pill")
    // The choice kept in view, near the middle.
    LaunchedEffect(at, spot) {
        if (spot != null && scroll.maxValue > 0) {
            scroll.animateScrollTo((spot.first + spot.second / 2 - scroll.viewportSize / 2f).toInt().coerceIn(0, scroll.maxValue))
        }
    }
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .fillMaxWidth()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                // Faded ends only where there's more to scroll to.
                val edge = with(density) { 24.dp.toPx() } / size.width
                if (scroll.value > 0 || scroll.value < scroll.maxValue) {
                    drawRect(
                        Brush.horizontalGradient(
                            0f to (if (scroll.value > 0) Color.Transparent else Color.Black),
                            edge to Color.Black,
                            1f - edge to Color.Black,
                            1f to (if (scroll.value < scroll.maxValue) Color.Transparent else Color.Black),
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .horizontalScroll(scroll)
                .clip(shape)
                .background(c.glass)
                .border(1.dp, glassBorder(c), shape)
                .padding(4.dp)
                .drawBehind {
                    if (shown > 0f && w > 0f) {
                        drawRoundRect(
                            c.accent.copy(alpha = shown),
                            topLeft = Offset(x, 0f),
                            size = androidx.compose.ui.geometry.Size(w, size.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                        )
                    }
                },
        ) {
            options.forEachIndexed { i, option ->
                val on = i == at
                val text by animateColorAsState(if (on) c.onAccent else c.textPrimary, label = "railText")
                Row(
                    Modifier
                        .onPlaced { spots[i] = it.positionInParent().x to it.size.width.toFloat() }
                        .clip(shape)
                        .pressable({ if (!on) Haptics.select(view); onSelect(option) }, pressedScale = 0.94f)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    icon(option)?.let {
                        Icon(it, contentDescription = null, tint = if (on) c.onAccent else (iconTint(option) ?: c.textSecondary), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(7.dp))
                    }
                    Text(label(option), style = MaterialTheme.typography.labelLarge, color = text, maxLines = 1)
                }
            }
        }
    }
}
