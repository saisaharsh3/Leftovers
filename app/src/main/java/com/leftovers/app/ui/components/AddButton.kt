package com.leftovers.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** One of the ways to add, fanned out above the add button. */
data class AddChoice(val icon: ImageVector, val label: String, val onPick: () -> Unit)

/** Where each choice sits on the half circle: left, top, right, in degrees (0 is to the right, 90 straight up). */
private val angles = listOf(158f, 90f, 22f)
private val Radius = 104.dp
private val Bubble = 54.dp

/**
 * The add button (#98). Tapped, it adds. Held, a half circle of choices fans out above it: keep the finger down, glide
 * onto one and let go to pick it; let go anywhere else and it folds away. Sliding up off the button opens it too.
 * With TalkBack, the long press opens it to tap a choice.
 */
@Composable
fun AddButton(onAdd: () -> Unit, choices: List<AddChoice>, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var tapToPick by remember { mutableStateOf(false) }
    var hover by remember { mutableIntStateOf(-1) }
    var pressed by remember { mutableStateOf(false) }
    // 0 folded, 1 out; one per choice, so they spring out one after another.
    val out = remember(choices.size) { List(choices.size) { Animatable(0f) } }
    val fan = remember { Animatable(0f) }
    val press by animateFloatAsState(if (pressed && !open) 0.88f else 1f, spring(dampingRatio = 0.5f, stiffness = 700f), label = "addPress")
    val currentChoices by rememberUpdatedState(choices)
    val currentAdd by rememberUpdatedState(onAdd)

    fun unfold() {
        open = true
        hover = -1
        Haptics.select(view)
        scope.launch { fan.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 380f)) }
        out.forEachIndexed { i, a ->
            scope.launch {
                delay(i * 38L)
                a.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 420f))
            }
        }
    }

    fun fold(then: (() -> Unit)? = null) {
        tapToPick = false
        // What was picked happens now; the fan folds away as the next page comes in.
        then?.invoke()
        scope.launch {
            coroutineScope {
                out.forEach { a -> launch { a.animateTo(0f, spring(dampingRatio = 1f, stiffness = 900f)) } }
                launch { fan.animateTo(0f, spring(dampingRatio = 1f, stiffness = 700f)) }
            }
            open = false
            hover = -1
        }
    }

    /** Which choice a finger at [v] (from the button's centre, in px) is on, or -1 near the button or below it. */
    fun choiceAt(v: Offset): Int {
        val dist = hypot(v.x, v.y)
        if (dist < with(density) { 38.dp.toPx() }) return -1
        val deg = Math.toDegrees(atan2(-v.y, v.x).toDouble()).toFloat()
        if (deg < -15f || deg > 195f) return -1
        return angles.indices.minByOrNull { kotlin.math.abs(angles[it] - deg) } ?: -1
    }

    Box(
        modifier
            .size(54.dp)
            .graphicsLayer {
                scaleX = press
                scaleY = press
            }
            .clip(CircleShape)
            .background(c.accent)
            .semantics {
                contentDescription = "Add entry"
                onClick { currentAdd(); true }
                onLongClick("More ways to add") { tapToPick = true; unfold(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    pressed = true
                    val centre = Offset(size.width / 2f, size.height / 2f)
                    val slop = viewConfiguration.touchSlop
                    val heldAt = down.uptimeMillis + viewConfiguration.longPressTimeoutMillis
                    var last = down.uptimeMillis
                    var fanned = false
                    while (true) {
                        // Held still long enough: no event comes, so the wait runs out and the fan opens on time.
                        val event = if (fanned) awaitPointerEvent()
                        else withTimeoutOrNull((heldAt - last).coerceAtLeast(1)) { awaitPointerEvent() }
                        if (event == null) {
                            fanned = true
                            unfold()
                            continue
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        last = change.uptimeMillis
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        // Held long enough, or slid off the button: the fan opens under the finger.
                        if (!fanned && (change.uptimeMillis >= heldAt || (change.position - down.position).getDistance() > slop * 2)) {
                            fanned = true
                            unfold()
                        }
                        if (fanned) {
                            val now = choiceAt(change.position - centre)
                            if (now != hover) {
                                hover = now
                                if (now >= 0) Haptics.detent(view)
                            }
                            change.consume()
                        }
                    }
                    pressed = false
                    when {
                        // A tap: add, as always.
                        !fanned -> {
                            Sounds.tap()
                            currentAdd()
                        }
                        hover >= 0 -> {
                            val picked = currentChoices[hover]
                            Haptics.confirm(view)
                            fold { picked.onPick() }
                        }
                        else -> fold()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // The plus turns into a cross while the fan is out.
        Icon(
            Lucide.Plus,
            contentDescription = null,
            tint = c.onAccent,
            modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = 45f * fan.value },
        )
        if (open) AddFan(choices, out, fan.value, hover, tapToPick, onPick = { i -> Haptics.confirm(view); fold { choices[i].onPick() } }, onDismiss = { fold() })
    }
}

/** The half circle itself, drawn above the button in its own layer (it reaches past the tab bar). */
@Composable
private fun AddFan(
    choices: List<AddChoice>,
    out: List<Animatable<Float, *>>,
    fan: Float,
    hover: Int,
    tapToPick: Boolean,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalAppColors.current
    val density = LocalDensity.current
    val width = 320.dp
    val height = 200.dp
    // The fan's bottom edge sits on the button's centre.
    val lift = with(density) { (height / 2).roundToPx() }
    Popup(
        alignment = Alignment.Center,
        offset = IntOffset(0, -lift),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = tapToPick, clippingEnabled = false),
    ) {
        Box(Modifier.requiredSize(width, height)) {
            val disc = 150.dp
            Canvas(Modifier.fillMaxSize()) {
                val centre = Offset(size.width / 2f, size.height)
                val r = disc.toPx() * (0.35f + 0.65f * fan)
                val a = fan.coerceIn(0f, 1f)
                // A ring, not a full half disc: the button stays in sight through the hole in the middle.
                val hole = 36.dp.toPx()
                val band = r - hole
                val mid = (r + hole) / 2f
                fun ring(brush: Brush, start: Float, sweep: Float, width: Float = band, at: Float = mid) = drawArc(
                    brush = brush, startAngle = start, sweepAngle = sweep, useCenter = false,
                    topLeft = Offset(centre.x - at, centre.y - at), size = Size(at * 2, at * 2),
                    style = Stroke(width),
                )
                // Dark glass lit from the top in dark mode, near white in light mode, so it reads over anything.
                val top = if (c.isDark) Color(0xFF26262E) else Color.White
                val bottom = if (c.isDark) Color(0xFF121217) else Color(0xFFF1F1F4)
                ring(Brush.verticalGradient(listOf(top.copy(alpha = 0.96f * a), bottom.copy(alpha = 0.96f * a)), startY = centre.y - r, endY = centre.y), 180f, 180f)
                // Bright rims, outside and round the hole, catch the light.
                val rim = Brush.verticalGradient(listOf(c.textPrimary.copy(alpha = 0.22f * a), c.textPrimary.copy(alpha = 0.04f * a)), startY = centre.y - r, endY = centre.y)
                ring(rim, 180f, 180f, 1.dp.toPx(), r)
                ring(rim, 180f, 180f, 1.dp.toPx(), hole)
                // The slice under the finger lights up.
                if (hover >= 0) {
                    val deg = angles[hover]
                    ring(
                        Brush.radialGradient(listOf(c.accent.copy(alpha = 0.05f * a), c.accent.copy(alpha = 0.32f * a)), center = centre, radius = r),
                        -(deg + 28f), 56f,
                    )
                }
            }
            choices.forEachIndexed { i, choice ->
                val p = out[i].value
                val rad = Math.toRadians(angles[i].toDouble())
                val dx = with(density) { (Radius.toPx() * p * cos(rad)).toFloat() }
                val dy = with(density) { (-Radius.toPx() * p * sin(rad)).toFloat() }
                val lit = hover == i
                val grow by animateFloatAsState(if (lit) 1.18f else 1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), label = "lit$i")
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .offset { IntOffset(dx.toInt(), (dy + with(density) { Bubble.toPx() / 2 }).toInt()) }
                        .graphicsLayer {
                            val k = p.coerceIn(0f, 1.2f) * grow
                            scaleX = k
                            scaleY = k
                            alpha = p.coerceIn(0f, 1f)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(Bubble)
                            .clip(CircleShape)
                            .background(if (lit) c.accent else c.accent.copy(alpha = 0.16f))
                            .then(if (tapToPick) Modifier.pressable({ onPick(i) }) else Modifier)
                            .semantics { contentDescription = choice.label },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(choice.icon, contentDescription = null, tint = if (lit) c.onAccent else c.accent, modifier = Modifier.size(24.dp))
                    }
                    Text(
                        choice.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (lit) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (lit) c.textPrimary else c.textSecondary,
                        modifier = Modifier.offset(y = Bubble / 2 + 12.dp),
                    )
                }
            }
        }
    }
}
