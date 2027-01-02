package com.leftovers.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.stringResource
import com.leftovers.app.R
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** One of the ways to add, fanned out above the add button. */
data class AddChoice(val icon: ImageVector, val label: String, val onPick: () -> Unit)

/**
 * Where each of [n] choices sits on the arc, left to right, in degrees (0 is to the right, 90 straight up): spread
 * evenly, the outer ones high enough that they and their names clear the tab bar.
 */
private fun anglesFor(n: Int): List<Float> =
    if (n <= 1) listOf(90f) else List(n) { i -> 152f - i * (124f / (n - 1)) }
private val Reach = 142.dp
private val Bubble = 60.dp
private val ButtonSize = 54.dp

/**
 * The add button (#98). Tapped, it adds. Held, the ways to add swirl out of it on an arc: keep the finger down,
 * glide onto one and let go to pick it; let go anywhere else and they fold back in. Sliding up off the button opens
 * them too. With TalkBack, the long press opens them to tap.
 */
@Composable
fun AddButton(
    onAdd: () -> Unit,
    choices: List<AddChoice>,
    modifier: Modifier = Modifier,
    /** Point out, once, that the button can be held; [onTipSeen] when it's closed, + is tapped, or the hold is used. */
    tip: Boolean = false,
    onTipSeen: () -> Unit = {},
) {
    val c = LocalAppColors.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var tapToPick by remember { mutableStateOf(false) }
    var hover by remember { mutableIntStateOf(-1) }
    var pressed by remember { mutableStateOf(false) }
    // The finger, from the button's centre, so the choice under it can lean towards it.
    var finger by remember { mutableStateOf(Offset.Zero) }
    // The button's centre in the window: the fan is drawn round it, over the whole screen.
    var centre by remember { mutableStateOf(Offset.Zero) }
    // 0 folded, 1 out; one per choice, so they come out one after another.
    val out = remember(choices.size) { List(choices.size) { Animatable(0f) } }
    val fan = remember { Animatable(0f) }
    val press by animateFloatAsState(if (pressed && !open) 0.88f else 1f, spring(dampingRatio = 0.5f, stiffness = 700f), label = "addPress")
    val currentChoices by rememberUpdatedState(choices)
    val angles = remember(choices.size) { anglesFor(choices.size) }
    val currentAdd by rememberUpdatedState(onAdd)
    val currentTip by rememberUpdatedState(tip)
    // With the tip: two small nudges of the button as the tip rises, once.
    val nudge = remember { Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(tip) {
        if (!tip) return@LaunchedEffect
        delay(900)
        repeat(2) {
            nudge.animateTo(1.12f, spring(dampingRatio = 0.5f, stiffness = 900f))
            nudge.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 400f))
        }
    }
    val currentTipSeen by rememberUpdatedState(onTipSeen)

    fun unfold() {
        if (currentTip) currentTipSeen()
        open = true
        hover = -1
        Haptics.select(view)
        scope.launch { fan.animateTo(1f, spring(dampingRatio = 1f, stiffness = 420f)) }
        out.forEachIndexed { i, a ->
            scope.launch {
                delay(i * 45L)
                a.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 340f))
            }
        }
    }

    fun fold(then: (() -> Unit)? = null) {
        tapToPick = false
        // What was picked happens now; the fan folds away as the next page comes in.
        then?.invoke()
        scope.launch {
            coroutineScope {
                out.forEach { a -> launch { a.animateTo(0f, spring(dampingRatio = 1f, stiffness = 800f)) } }
                launch { fan.animateTo(0f, spring(dampingRatio = 1f, stiffness = 600f)) }
            }
            open = false
            hover = -1
        }
    }

    /** Which choice a finger at [v] (from the button's centre, in px) is on, or -1 near the button or below it. */
    fun choiceAt(v: Offset): Int {
        if (hypot(v.x, v.y) < with(density) { 44.dp.toPx() }) return -1
        val deg = Math.toDegrees(atan2(-v.y, v.x).toDouble()).toFloat()
        if (deg < -20f || deg > 200f) return -1
        return angles.indices.minByOrNull { abs(angles[it] - deg) } ?: -1
    }

    val addEntryCd = stringResource(R.string.add_entry_cd)
    val moreWaysCd = stringResource(R.string.add_more_ways_cd)
    Box(
        modifier
            .size(ButtonSize)
            .onGloballyPositioned { centre = it.positionInWindow() + Offset(it.size.width / 2f, it.size.height / 2f) }
            .graphicsLayer {
                scaleX = press * nudge.value
                scaleY = press * nudge.value
            }
            .clip(CircleShape)
            .background(c.accent)
            .semantics {
                contentDescription = addEntryCd
                onClick { currentAdd(); true }
                onLongClick(moreWaysCd) { tapToPick = true; unfold(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    pressed = true
                    val mid = Offset(size.width / 2f, size.height / 2f)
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
                            finger = change.position - mid
                            val now = choiceAt(finger)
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
                            if (currentTip) currentTipSeen()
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
        Icon(Lucide.Plus, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(26.dp))
        if (tip && !open) HoldTip(onClose = onTipSeen)
        if (open) {
            AddFan(
                choices = choices,
                angles = angles,
                out = out,
                fan = fan.value,
                hover = hover,
                finger = finger,
                centre = centre,
                tapToPick = tapToPick,
                onPick = { i -> Haptics.confirm(view); fold { choices[i].onPick() } },
                onDismiss = { fold() },
            )
        }
    }
}

/** Puts the fan's layer over the whole window, so it can dim the screen round the button. */
private object WholeWindow : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = IntOffset.Zero
}

@Composable
private fun AddFan(
    choices: List<AddChoice>,
    angles: List<Float>,
    out: List<Animatable<Float, *>>,
    fan: Float,
    hover: Int,
    finger: Offset,
    centre: Offset,
    tapToPick: Boolean,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalAppColors.current
    val density = LocalDensity.current
    val reach = with(density) { Reach.toPx() }
    val a = fan.coerceIn(0f, 1f)
    Popup(
        popupPositionProvider = WholeWindow,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = tapToPick, clippingEnabled = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (tapToPick) Modifier.pointerInput(Unit) { detectTapGestures { onDismiss() } } else Modifier)
                .drawBehind {
                    // The screen steps back: a light dim everywhere, deeper round the button, so the choices read
                    // over anything behind them.
                    drawRect(Color.Black.copy(alpha = (if (c.isDark) 0.42f else 0.3f) * a))
                    val r = reach * 2.6f
                    drawCircle(
                        Brush.radialGradient(
                            0f to Color.Black.copy(alpha = 0.62f * a),
                            0.6f to Color.Black.copy(alpha = 0.4f * a),
                            1f to Color.Transparent,
                            center = centre,
                            radius = r,
                        ),
                        radius = r,
                        center = centre,
                    )
                    // A faint dotted guide the choices sit on, drawn out from the top as they come.
                    val sweep = 150f * a
                    drawArc(
                        color = Color.White.copy(alpha = 0.24f * a),
                        startAngle = 270f - sweep / 2f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = centre - Offset(reach, reach),
                        size = Size(reach * 2, reach * 2),
                        style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5.dp.toPx(), 6.dp.toPx()))),
                    )
                },
        ) {
            choices.forEachIndexed { i, choice ->
                Choice(
                    choice = choice,
                    progress = out[i].value,
                    angle = angles[i],
                    lit = hover == i,
                    dim = hover >= 0 && hover != i,
                    finger = finger,
                    centre = centre,
                    reach = reach,
                    tapToPick = tapToPick,
                    onPick = { onPick(i) },
                )
            }
            // The button again, above the dim, its plus turned into a cross.
            val half = with(density) { (ButtonSize / 2).toPx() }
            val closeCd = stringResource(R.string.common_close)
            Box(
                Modifier
                    .offset { IntOffset((centre.x - half).toInt(), (centre.y - half).toInt()) }
                    .size(ButtonSize)
                    .clip(CircleShape)
                    .background(c.accent)
                    .then(if (tapToPick) Modifier.pressable({ onDismiss() }) else Modifier)
                    .semantics { contentDescription = closeCd },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Lucide.Plus, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = 135f * a })
            }
        }
    }
}

@Composable
private fun Choice(
    choice: AddChoice,
    progress: Float,
    angle: Float,
    lit: Boolean,
    dim: Boolean,
    finger: Offset,
    centre: Offset,
    reach: Float,
    tapToPick: Boolean,
    onPick: () -> Unit,
) {
    val c = LocalAppColors.current
    val density = LocalDensity.current
    val glow by animateFloatAsState(if (lit) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 500f), label = "glow")
    val scale by animateFloatAsState(if (lit) 1.14f else if (dim) 0.9f else 1f, spring(dampingRatio = 0.55f, stiffness = 520f), label = "scale")
    // Out along a curve, not a straight line: each starts a little round from where it ends up.
    val swirl = (1f - progress) * (if (angle > 90f) -38f else if (angle < 90f) 38f else 0f)
    val rad = Math.toRadians((angle + swirl).toDouble())
    var at = Offset((reach * progress * cos(rad)).toFloat(), (-reach * progress * sin(rad)).toFloat())
    // The lit one leans a little towards the finger, as if drawn to it.
    if (glow > 0f) {
        val pull = finger - at
        val len = pull.getDistance()
        val most = with(density) { 10.dp.toPx() }
        if (len > 0f) at += pull * (min(len * 0.18f, most) / len) * glow
    }
    val px = with(density) { Bubble.toPx() }
    val labelGap = with(density) { 10.dp.toPx() }
    val shown = progress.coerceIn(0f, 1f)
    Box(
        Modifier
            .offset { IntOffset((centre.x + at.x - px / 2).toInt(), (centre.y + at.y - px / 2).toInt()) }
            .size(Bubble)
            .graphicsLayer {
                val k = progress.coerceAtLeast(0f) * scale
                scaleX = k
                scaleY = k
                alpha = shown * (if (dim) 0.7f else 1f)
                // Faded as it's drawn, not through a layer the size of the bubble: that would cut the glow, which
                // reaches past the bubble, off square while it fades.
                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
            }
            .drawBehind {
                // A soft halo in the accent colour round the one under the finger.
                if (glow > 0.01f) {
                    val r = size.minDimension * 0.95f
                    drawCircle(
                        Brush.radialGradient(0f to c.accent.copy(alpha = 0.45f * glow), 1f to Color.Transparent, center = center, radius = r),
                        radius = r,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Glass: dark and lit from the top, with a bright rim; the accent itself when lit.
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF2E2E36), Color(0xFF17171C))))
                .background(c.accent.copy(alpha = glow))
                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f * (1 - glow)), Color.White.copy(alpha = 0.05f * (1 - glow)))), CircleShape)
                .then(if (tapToPick) Modifier.pressable(onPick) else Modifier)
                .semantics { contentDescription = choice.label },
            contentAlignment = Alignment.Center,
        ) {
            Icon(choice.icon, contentDescription = null, tint = lerp(c.accent, c.onAccent, glow), modifier = Modifier.size(24.dp))
        }
    }
    // The name sits over its bubble, clear of the tab bar,, white over the dim, brighter on the one under the finger.
    Text(
        choice.label,
        style = MaterialTheme.typography.labelMedium.merge(TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), 6f))),
        fontWeight = if (lit) FontWeight.SemiBold else FontWeight.Medium,
        color = Color.White.copy(alpha = (if (lit) 1f else if (dim) 0.55f else 0.85f) * shown),
        modifier = Modifier
            .wrapContentSize(unbounded = true)
            .offset { IntOffset((centre.x + at.x).toInt(), (centre.y + at.y - px / 2 * scale - labelGap).toInt()) }
            .graphicsLayer {
                translationX = -size.width / 2f
                translationY = -size.height.toFloat()
            },
    )
}

/** Above the button: its tip sits over it, centred on it. */
private object AboveButton : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = anchorBounds.center.x - popupContentSize.width / 2
        return IntOffset(x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)), anchorBounds.top - popupContentSize.height)
    }
}

/**
 * The one-time tip that + can be held (#98): a dark bubble just over the button. It rises in a moment after Home
 * settles, as the button nudges twice to draw the eye there. Tapping it closes it for good.
 */
@Composable
private fun HoldTip(onClose: () -> Unit) {
    val c = LocalAppColors.current
    val tipPrefix = stringResource(R.string.add_hold_tip_prefix)
    val tipBody = stringResource(R.string.add_hold_tip_body)
    val tipCd = stringResource(R.string.add_hold_tip_cd)
    Popup(popupPositionProvider = AboveButton, properties = PopupProperties(focusable = false, clippingEnabled = false)) {
        TipBubble(
            androidx.compose.ui.text.buildAnnotatedString {
                withStyle(androidx.compose.ui.text.SpanStyle(color = c.accent, fontWeight = FontWeight.SemiBold)) { append(tipPrefix) }
                append(tipBody)
            },
            description = tipCd,
            onClose = onClose,
            modifier = Modifier.padding(bottom = 10.dp),
        )
    }
}

/**
 * A one-time tip: a dark bubble that rises in a moment after it's first drawn, pointing at what it's about.
 * Tapping it closes it for good. Used over + and over Home's Recent.
 */
@Composable
fun TipBubble(text: androidx.compose.ui.text.AnnotatedString, description: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val rise = remember { Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        delay(700)
        rise.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 300f))
    }
    run {
        val p = rise.value
        Box(
            modifier
                .graphicsLayer {
                    alpha = p.coerceIn(0f, 1f)
                    val k = 0.8f + 0.2f * p
                    scaleX = k
                    scaleY = k
                    translationY = (1f - p) * 14.dp.toPx()
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                Modifier
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF2E2E36), Color(0xFF1B1B21))))
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.04f))), androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                    .pressable(onClose, pressedScale = 0.96f)
                    .semantics { contentDescription = description }
                    .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            ) {
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
                    Icon(Lucide.X, contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
