package com.leftovers.app.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.composed
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.AmountSum
import kotlinx.coroutines.delay

/**
 * A sum on the keypad, as pieces to touch: each number is a chip, and tapping one makes it the number the keypad
 * types (it lights up, and the big amount shows it), so a number part way along can be changed without erasing
 * back to it. Tapping an operator turns it into the next. Pieces glide in and come into focus as they're added, a
 * long sum wraps onto more lines, and the total underneath rolls digit by digit as it changes.
 *
 * [total] is the sum's value in minor units, below zero when it comes to less than nothing, or null while it can't
 * be worked out (a gap, or ÷ 0).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SumTape(
    parts: AmountSum.Parts,
    total: Long?,
    /** Why there's no total, when there isn't one: said in words, so the line never shows just a dash. */
    problem: AmountSum.Problem? = null,
    number: (String) -> String,
    money: (Long) -> String,
    onNumber: (Int) -> Unit,
    onOperator: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    val layout = remember(parts) { AmountSum.layout(parts) }
    // Pieces already there when the strip appears come in one after another; anything added later comes in at once.
    val born = remember { layout.numbers.size * 2 - 1 }
    val scroll = rememberScrollState()
    val viewport = remember { mutableIntStateOf(0) }
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.maxValue }.collect { scroll.animateScrollTo(it, spring(dampingRatio = 1f, stiffness = 500f)) }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        FlowRow(
            Modifier
                .fillMaxWidth()
                // Two lines at most, so a long sum never crowds the amount and the rows below it.
                .heightIn(max = 76.dp)
                // A line partly out of view melts away at the edge instead of being cut off: the top fades while
                // there's more above, the bottom while there's more below, each easing in as it's needed.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val fade = 22.dp.toPx()
                    val top = (scroll.value / fade).coerceIn(0f, 1f)
                    val bottom = ((scroll.maxValue - scroll.value) / fade).coerceIn(0f, 1f)
                    if (top > 0f || bottom > 0f) {
                        val h = size.height
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 1f - top),
                                (fade / h).coerceAtMost(0.5f) to Color.Black,
                                (1f - fade / h).coerceAtLeast(0.5f) to Color.Black,
                                1f to Color.Black.copy(alpha = 1f - bottom),
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                }
                .onSizeChanged { viewport.intValue = it.height }
                .verticalScroll(scroll),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            layout.numbers.forEachIndexed { i, n ->
                key("n$i") {
                    NumberChip(
                        text = if (n.isEmpty()) "" else number(n),
                        active = i == layout.active,
                        onClick = { onNumber(i) },
                        modifier = Modifier.arrive(lag = if (i * 2 < born) i * 2 * 50L else 0L).melt(scroll) { viewport.intValue },
                    )
                }
                if (i < layout.ops.size) {
                    key("o$i") {
                        OperatorChip(
                            layout.ops[i],
                            onClick = { onOperator(i) },
                            modifier = Modifier.arrive(lag = if (i * 2 + 1 < born) (i * 2 + 1) * 50L else 0L, turn = true).melt(scroll) { viewport.intValue },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.arrive(lag = born * 50L)) {
            val below = total != null && total < 0
            val why = when (problem) {
                AmountSum.Problem.TOO_BIG -> "too big for one amount"
                AmountSum.Problem.DIVIDE_BY_ZERO -> "can't divide by 0"
                else -> null
            }
            val tint by animateColorAsState(if (below || why != null) c.warning else c.textPrimary, label = "totalTint")
            Text("=", style = MaterialTheme.typography.titleLarge, color = c.textTertiary)
            Spacer(Modifier.width(8.dp))
            if (why != null) {
                Text(why, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium), color = tint)
                return@Row
            }
            RollingText(
                text = when {
                    total == null -> "…"
                    below -> "−" + money(-total)
                    else -> money(total)
                },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = tint,
            )
            if (below) {
                Spacer(Modifier.width(8.dp))
                Text("below zero", style = MaterialTheme.typography.labelMedium, color = c.warning)
            }
        }
    }
}

/** A number in the sum. Lit with the accent while it's the one being typed; empty, a soft beating caret. */
@Composable
private fun NumberChip(text: String, active: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = LocalAppColors.current
    val fill by animateColorAsState(if (active) c.accent.copy(alpha = 0.16f) else c.textPrimary.copy(alpha = 0.06f), spring(stiffness = 500f), label = "chipFill")
    val edge by animateColorAsState(if (active) c.accent.copy(alpha = 0.7f) else c.textPrimary.copy(alpha = 0f), spring(stiffness = 500f), label = "chipEdge")
    val ink by animateColorAsState(if (active) c.textPrimary else c.textSecondary, spring(stiffness = 500f), label = "chipInk")
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .heightIn(min = 32.dp)
            .widthIn(min = 32.dp)
            .clip(shape)
            .background(fill)
            .border(1.dp, edge, shape)
            .pressable(onClick, pressedScale = 0.9f)
            .semantics {
                role = Role.Button
                contentDescription = if (text.isEmpty()) "Number being typed" else if (active) "$text, being typed" else "Change $text"
            }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (text.isEmpty()) {
            val beat by rememberInfiniteTransition(label = "caret").animateFloat(
                0.25f, 1f, infiniteRepeatable(tween(560), RepeatMode.Reverse), label = "caretBeat",
            )
            Box(Modifier.size(width = 3.dp, height = 18.dp).graphicsLayer { alpha = beat }.clip(CircleShape).background(c.accent))
        } else {
            RollingText(text, MaterialTheme.typography.titleMedium.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium), ink)
        }
    }
}

/** An operator in a ring of the accent; tapped, it turns into the next, the old one shrinking as the new springs up. */
@Composable
private fun OperatorChip(op: Char, onClick: () -> Unit, modifier: Modifier) {
    val c = LocalAppColors.current
    val name = when (op) { '+' -> "plus"; '−' -> "minus"; '×' -> "times"; else -> "divided by" }
    Box(
        modifier
            .padding(horizontal = 2.dp)
            .size(28.dp)
            .clip(CircleShape)
            .background(c.accent.copy(alpha = 0.16f))
            .pressable(onClick, pressedScale = 0.85f)
            .semantics {
                role = Role.Button
                contentDescription = "$name, tap to change"
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            op,
            transitionSpec = {
                (scaleIn(spring(dampingRatio = 0.5f, stiffness = 500f), initialScale = 0.3f) + fadeIn(tween(120)))
                    .togetherWith(scaleOut(tween(120), targetScale = 0.3f) + fadeOut(tween(100)))
            },
            label = "operator",
        ) { o -> Text(o.toString(), style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = c.accent) }
    }
}

/**
 * Melts away as it slides past the top or bottom of the strip: blurs, fades and shrinks a little the further out
 * it goes, so a line half out of view is a soft haze rather than a cut. Sharp everywhere in view.
 */
private fun Modifier.melt(scroll: androidx.compose.foundation.ScrollState, viewport: () -> Int): Modifier = composed {
    var y by remember { mutableFloatStateOf(0f) }
    var h by remember { mutableFloatStateOf(1f) }
    onPlaced {
        y = it.positionInParent().y
        h = it.size.height.toFloat().coerceAtLeast(1f)
    }.graphicsLayer {
        val view = viewport()
        if (view <= 0) return@graphicsLayer
        val top = y - scroll.value
        val outAbove = (-top / (h * 0.9f)).coerceIn(0f, 1f)
        val outBelow = ((top + h - view) / (h * 0.9f)).coerceIn(0f, 1f)
        val k = maxOf(outAbove, outBelow)
        alpha = 1f - 0.9f * k
        val s = 1f - 0.1f * k
        scaleX = s
        scaleY = s
        val blur = k * 7.dp.toPx()
        renderEffect = if (Build.VERSION.SDK_INT >= 31 && blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
    }
}

/**
 * Arrives once: rises a little, grows to size and comes out of a blur on a soft spring, after [lag] milliseconds.
 * [turn] also swings it in from a quarter turn, for operators.
 */
@Composable
private fun Modifier.arrive(lag: Long, turn: Boolean = false): Modifier {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (lag > 0) delay(lag)
        p.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 340f))
    }
    return graphicsLayer {
        val v = p.value
        alpha = v.coerceIn(0f, 1f)
        translationY = (1f - v) * 14.dp.toPx()
        val s = 0.82f + 0.18f * v
        scaleX = s
        scaleY = s
        if (turn) rotationZ = (1f - v) * -90f
        val blur = (1f - v).coerceIn(0f, 1f) * 8.dp.toPx()
        renderEffect = if (Build.VERSION.SDK_INT >= 31 && blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
    }
}
