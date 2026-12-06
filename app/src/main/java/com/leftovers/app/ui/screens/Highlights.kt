package com.leftovers.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.leftovers.app.R
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.util.WhatsNew

/** 0..1 every [millis], looping: for the slowest movements on a page. */
@Composable
fun rememberDrift(millis: Int): Float {
    val loop = rememberInfiniteTransition(label = "drift")
    val t by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing), RepeatMode.Restart), label = "t")
    return t
}

// 1.11's look: night throughout, each section lit by a glow of its own colour, the app's lime for what to tap.
// (1.10 was paper and ink, black and white, with fanned phones and headlines lit word by word. The next version's
// page should look and move differently again.)
private val paper = Color(0xFFF5F5F7)
private val night = Color(0xFF06060A)
private val inkDark = Color(0xFF1D1D1F)
private val greyDark = Color(0xFF6E6E73)
private val inkLight = Color(0xFFF5F5F7)
private val greyLight = Color(0xFF9A9AA2)
private val lime = Color(0xFFCDF46F)
private val onLime = Color(0xFF151A04)

/** The page shows its amounts in US dollars, whatever currency the app is set to. */
private val usd by lazy { com.leftovers.app.util.Money("USD") }

/** Each section's glow, in turn: lime, sky, teal, violet, tangerine, amber, mint, lavender, coral, iris, rose, ice. */
private val glows = listOf(
    Color(0xFFCDF46F), Color(0xFF5AB8FF), Color(0xFF3DD6C6), Color(0xFF9B7BFF), Color(0xFFFF9447), Color(0xFFFFB547),
    Color(0xFF4FE0B0), Color(0xFFC9A7FF), Color(0xFFFF7A6B), Color(0xFF7A6CF0), Color(0xFFFF6FB1), Color(0xFF9FD8FF),
)

/**
 * What's new in 1.11: dark sections, each glowing in its own colour. Later pre-releases add a subscription's charges
 * dropping onto a timeline, a thrown dial slowing to rest, and rings rippling from a speaker. The version's digits drop in one by one over
 * three phones that tilt up into place; each headline sharpens out of a blur as it rises, under a coloured kicker;
 * the screens and cards swing up from a tilt; photos open from a circle. Then the smaller changes as cards, and
 * Continue.
 */
@Composable
fun HighlightsScreen(onClose: () -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val list = rememberLazyListState()
        val h = WhatsNew.headlines
        Box(Modifier.fillMaxSize().background(night)) {
            LazyColumn(Modifier.fillMaxSize(), state = list) {
                item { Opening(list) }
                item { Statement(list, 1, h[0].title, h[0].text, dark = true) { Shot(R.drawable.hl_shot_transfer, Modifier.width(250.dp)) } }
                item { PhotoStatement(list, 2, R.drawable.hl_photo_moon, h[1].title, h[1].text) { RepeatPills() } }
                item { Statement(list, 3, h[2].title, h[2].text, dark = true) { ChargeTimeline(list, 3) } }
                item { Statement(list, 4, h[3].title, h[3].text, dark = false) { Shot(R.drawable.hl_shot_insights, Modifier.width(250.dp)) } }
                item { Statement(list, 5, h[4].title, h[4].text, dark = true) { Flick(list, 5) } }
                item { Statement(list, 6, h[5].title, h[5].text, dark = true) { Basket(list, 6) } }
                item { Statement(list, 7, h[6].title, h[6].text, dark = false) { MessageToEntry(list, 7) } }
                item { Statement(list, 8, h[7].title, h[7].text, dark = true) { Ripples() } }
                item { Statement(list, 9, h[8].title, h[8].text, dark = true) { CountUp(list, 9) } }
                item { Statement(list, 10, h[9].title, h[9].text, dark = false) { Hidden(list, 10) } }
                item { Statement(list, 11, h[10].title, h[10].text, dark = true) { Chat(list, 11) } }
                item { PhotoStatement(list, 12, R.drawable.hl_photo_paper, h[11].title, h[11].text) { SizePills() } }
                item { Statement(list, 13, h[12].title, h[12].text, dark = true) { OwnOwe(list, 13) } }
                item {
                    // Only a build that installs its own updates can say there's no need to leave the app.
                    val u = if (com.leftovers.app.util.SelfUpdate.installer != null) WhatsNew.updatesHeadline else h[13]
                    Statement(list, 14, u.title, u.text, dark = true) { UpdateDrop(list, 14) }
                }
                item { Statement(list, 15, h[14].title, h[14].text, dark = true) { GuideSheet(list, 15) } }
                item { TheRest(onClose) }
            }
            Box(Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(12.dp).align(Alignment.TopEnd)) {
                // Solid, not glass: glass shows the wallpaper through it, streaky against this dark page.
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(Color(0xF22C2C2E)).border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape).pressable(onClose),
                    contentAlignment = Alignment.Center,
                ) { Icon(Lucide.X, contentDescription = "Close", tint = inkLight, modifier = Modifier.size(18.dp)) }
            }
        }
    }
}

// ---- Where things are on the page.

/** 0 as [index] comes up from the bottom edge, 1 once it's well into view. */
@Composable
private fun arrival(list: LazyListState, index: Int): Float {
    val p by remember(list, index) {
        derivedStateOf {
            val info = list.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return@derivedStateOf if (index < list.firstVisibleItemIndex) 1f else 0f
            val view = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
            ((view - item.offset) / (view * 0.6f)).coerceIn(0f, 1f)
        }
    }
    return p
}

/** [index]'s top, in pixels from the top of the screen (0 when it's off screen). */
@Composable
private fun top(list: LazyListState, index: Int): Float {
    val p by remember(list, index) { derivedStateOf { list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.offset?.toFloat() ?: 0f } }
    return p
}

/** Fast at first, settling at the end, like something coming to rest. */
private fun ease(x: Float): Float = 1f - (1f - x.coerceIn(0f, 1f)).let { it * it * it }

/** A soft round glow of [color], behind what a section shows. */
private fun Modifier.glow(color: Color, strength: Float): Modifier = this.background(
    Brush.radialGradient(listOf(color.copy(alpha = 0.32f * strength), color.copy(alpha = 0.10f * strength), Color.Transparent)),
)

// ---- The opening: the number drops in digit by digit, three phones tilt up under it.

@Composable
private fun Opening(list: LazyListState) {
    // The version this page is about, not the one installed: after 1.11.1 it still says 1.11.
    val number = WhatsNew.HIGHLIGHTS
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(120)
        go.animateTo(1f, tween(1400, easing = LinearEasing))
    }
    val scrolled = -top(list, 0)
    val t = go.value
    Column(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF151432), night))).padding(top = 110.dp, bottom = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Leftovers", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 4.sp), color = greyLight,
            modifier = Modifier.graphicsLayer { alpha = ease(t * 3f) })
        // Each digit falls in after the one before, with a little bounce.
        Row(verticalAlignment = Alignment.CenterVertically) {
            number.forEachIndexed { i, ch ->
                val k = ease((t - 0.08f - i * 0.1f) / 0.3f)
                val bounce = if (k < 1f) kotlin.math.sin(k * Math.PI).toFloat() * 0.12f else 0f
                Text(
                    ch.toString(),
                    style = TextStyle(fontSize = 112.sp, lineHeight = 116.sp, letterSpacing = (-4).sp, fontWeight = FontWeight.Black),
                    color = if (ch == '.') lime else inkLight,
                    modifier = Modifier.graphicsLayer {
                        alpha = k
                        translationY = (1f - k) * -160f
                        scaleX = 1f + bounce
                        scaleY = 1f - bounce
                    },
                )
            }
        }
        Text(
            "Moved. Planned. Seen at a glance.",
            style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium), color = greyLight,
            modifier = Modifier.graphicsLayer { val k = ease((t - 0.45f) / 0.3f); alpha = k; translationY = (1f - k) * 20f },
        )
        Spacer(Modifier.height(44.dp))
        // Three screens in a row, each swinging up from lying back, one after another.
        Box(Modifier.fillMaxWidth().height(380.dp).glow(lime, ease((t - 0.5f) / 0.5f)), contentAlignment = Alignment.Center) {
            listOf(Triple(R.drawable.hl_shot_transfer, -118f, 0), Triple(R.drawable.hl_shot_insights, 118f, 2), Triple(R.drawable.hl_shot_home, 0f, 1))
                .forEach { (shot, x, order) ->
                    val k = ease((t - 0.5f - order * 0.08f) / 0.4f)
                    val side = x != 0f
                    Shot(
                        shot,
                        Modifier.width(if (side) 150.dp else 176.dp).graphicsLayer {
                            translationX = x.dp.toPx()
                            translationY = (if (side) 24f else 0f).dp.toPx() + (1f - k) * 220f - scrolled * (if (side) 0.06f else 0.14f)
                            rotationX = (1f - k) * 55f
                            cameraDistance = 14f * density
                            alpha = k
                        },
                    )
                }
        }
    }
}

/** A real screen of the app in a phone: a thin black bezel, rounded as phones are, with a soft shadow. */
@Composable
private fun Shot(@DrawableRes shot: Int, modifier: Modifier = Modifier) {
    val outer = RoundedCornerShape(30.dp)
    Box(
        modifier.aspectRatio(540f / 1200f).shadow(26.dp, outer, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.6f))
            .clip(outer).background(Color(0xFF0B0B0C)).border(1.dp, Color.White.copy(alpha = 0.12f), outer).padding(5.dp),
    ) {
        Image(painterResource(shot), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(25.dp)))
    }
}

// ---- A statement: a coloured kicker, the headline sharpening as it rises, then the thing it's about swinging up.

@Composable
private fun Statement(list: LazyListState, index: Int, headline: String, line: String, @Suppress("UNUSED_PARAMETER") dark: Boolean, show: @Composable () -> Unit) {
    val p = arrival(list, index)
    val color = glows[(index - 1).coerceAtLeast(0) % glows.size]
    Column(
        Modifier.fillMaxWidth().background(night).padding(horizontal = 28.dp, vertical = 88.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val kicker = WhatsNew.headlines.getOrNull(index - 1)?.kicker.orEmpty()
        val a = ease(p * 1.6f)
        Text(
            kicker.uppercase(),
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp),
            color = color,
            modifier = Modifier.graphicsLayer { alpha = a }.clip(CircleShape).background(color.copy(alpha = 0.12f)).padding(horizontal = 14.dp, vertical = 6.dp),
        )
        Spacer(Modifier.height(18.dp))
        val k = ease((p - 0.1f) / 0.55f)
        val sharp = if (android.os.Build.VERSION.SDK_INT >= 31) Modifier.blur(((1f - k) * 16f).dp) else Modifier
        Text(
            headline,
            style = TextStyle(fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-1.2).sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            color = inkLight,
            modifier = Modifier.widthIn(max = 560.dp).graphicsLayer { alpha = k; translationY = (1f - k) * 60f; scaleX = 0.92f + 0.08f * k; scaleY = 0.92f + 0.08f * k }.then(sharp),
        )
        Spacer(Modifier.height(18.dp))
        val q = ease((p - 0.45f) / 0.5f)
        Text(
            line, style = TextStyle(fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center), color = greyLight,
            modifier = Modifier.widthIn(max = 520.dp).graphicsLayer { alpha = q },
        )
        Spacer(Modifier.height(44.dp))
        val r = ease((p - 0.55f) / 0.45f)
        Box(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().glow(color, r).padding(vertical = 16.dp).graphicsLayer {
                alpha = r
                rotationX = (1f - r) * 40f
                translationY = (1f - r) * 90f
                cameraDistance = 14f * density
            },
            contentAlignment = Alignment.Center,
        ) { show() }
    }
}

// ---- A photograph that opens from a circle in the middle as it's scrolled to, with the words over it.

@Composable
private fun PhotoStatement(list: LazyListState, index: Int, @DrawableRes photo: Int, headline: String, line: String, show: @Composable () -> Unit) {
    val p = arrival(list, index)
    val open = ease(p * 1.15f)
    Box(Modifier.fillMaxWidth().height(720.dp).background(night)) {
        Image(
            painterResource(photo), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().drawWithContent {
                val r = (size.maxDimension * 0.75f) * open
                val circle = androidx.compose.ui.graphics.Path().apply {
                    addOval(androidx.compose.ui.geometry.Rect(center = center, radius = r))
                }
                clipPath(circle) { this@drawWithContent.drawContent() }
            },
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, 0.35f to Color.Transparent, 0.6f to Color.Black.copy(alpha = 0.6f), 1f to Color.Black.copy(alpha = 0.92f))))
        Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = 28.dp, vertical = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val k = ease((p - 0.3f) / 0.5f)
            val sharp = if (android.os.Build.VERSION.SDK_INT >= 31) Modifier.blur(((1f - k) * 16f).dp) else Modifier
            Text(
                headline,
                style = TextStyle(fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-1.2).sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                color = inkLight,
                modifier = Modifier.graphicsLayer { alpha = k; translationY = (1f - k) * 50f }.then(sharp),
            )
            Spacer(Modifier.height(14.dp))
            val q = ease((p - 0.5f) / 0.5f)
            Text(
                line, style = TextStyle(fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center), color = Color.White.copy(alpha = 0.82f),
                modifier = Modifier.widthIn(max = 500.dp).graphicsLayer { alpha = q },
            )
            Spacer(Modifier.height(24.dp))
            val r = ease((p - 0.6f) / 0.4f)
            Box(Modifier.widthIn(max = 380.dp).fillMaxWidth().graphicsLayer { alpha = r; scaleX = 0.9f + 0.1f * r; scaleY = 0.9f + 0.1f * r }) { show() }
        }
    }
}

// ---- The things each statement is about, drawn as the app draws them.

/** A transfer that repeats, and when it goes next. */
@Composable
private fun RepeatPills() {
    val m = usd
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Pill("${m.formatWhole(50_000)} to Savings, every month", Lucide.Repeat, filled = true)
        Pill("Next on the 1st", Lucide.Calendar, filled = false)
    }
}

@Composable
private fun Pill(text: String, icon: ImageVector, filled: Boolean) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).background(if (filled) lime else Color.White.copy(alpha = 0.16f))
            .border(1.dp, if (filled) Color.Transparent else Color.White.copy(alpha = 0.35f), RoundedCornerShape(26.dp)).padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (filled) onLime else Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = if (filled) onLime else Color.White)
    }
}

/** The shopping list ticking itself into the basket, then the basket's total. */
@Composable
private fun Basket(list: LazyListState, index: Int) {
    val p = arrival(list, index)
    val m = usd
    val items = listOf(Triple("Milk", "1 gal", 400L), Triple("Rice", "5 lb", 900L), Triple("Eggs", "12", 500L))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF1C1C1E)).padding(18.dp)) {
        items.forEachIndexed { i, (name, much, price) ->
            val k = ease((p - 0.66f - i * 0.08f) / 0.18f)
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(26.dp).clip(CircleShape).background(lerp(Color.Transparent, lime, k)).border(1.5.dp, lerp(greyLight, lime, k), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Lucide.Check, contentDescription = null, tint = onLime.copy(alpha = k), modifier = Modifier.size(14.dp)) }
                Spacer(Modifier.width(12.dp))
                Text(name, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = inkLight, modifier = Modifier.weight(1f))
                Text(much, style = TextStyle(fontSize = 14.sp), color = greyLight)
                Spacer(Modifier.width(14.dp))
                Text(m.formatWhole(price), style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = inkLight)
            }
        }
        Spacer(Modifier.height(12.dp))
        val t = ease((p - 0.9f) / 0.1f)
        Box(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).graphicsLayer { alpha = t }.clip(RoundedCornerShape(24.dp)).background(lime).padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) { Text("Add ${m.formatWhole(items.sumOf { it.third })} to spending", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center), color = onLime) }
    }
}

/** A bank message, then the entry it becomes. */
@Composable
private fun MessageToEntry(list: LazyListState, index: Int) {
    val p = arrival(list, index)
    val m = usd
    val a = ease((p - 0.62f) / 0.16f)
    val b = ease((p - 0.82f) / 0.18f)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().graphicsLayer { alpha = a; translationY = (1f - a) * 20f }.clip(RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp))
                .background(Color(0xFFE9E9EB)).padding(horizontal = 15.dp, vertical = 12.dp),
        ) {
            Text(
                "Card ending 1234: ${m.format(645)} purchase at STARBUCKS on Dec 2.",
                style = TextStyle(fontSize = 15.sp, lineHeight = 21.sp), color = inkDark,
            )
        }
        Icon(Lucide.ChevronDown, contentDescription = null, tint = greyDark.copy(alpha = b), modifier = Modifier.size(22.dp))
        Row(
            Modifier.fillMaxWidth().graphicsLayer { alpha = b; scaleX = 0.94f + 0.06f * b; scaleY = 0.94f + 0.06f * b }.clip(RoundedCornerShape(20.dp)).background(Color.White).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFFFE9DE)), contentAlignment = Alignment.Center) {
                Icon(Lucide.Coffee, contentDescription = null, tint = Color(0xFFE2703A), modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Starbucks", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = inkDark)
                Text("Food & Dining · today", style = TextStyle(fontSize = 13.sp), color = greyDark)
            }
            Text("−${m.format(645)}", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = inkDark)
        }
    }
}

/** Safe to spend, counting up to what's really there once it's in view. */
@Composable
private fun CountUp(list: LazyListState, index: Int) {
    val p = arrival(list, index)
    val n = remember { Animatable(0f) }
    val shown = p > 0.7f
    LaunchedEffect(shown) { if (shown) n.animateTo(145f, tween(1100, easing = FastOutSlowInEasing)) }
    val m = usd
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Safe to spend today", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium), color = greyLight)
        Text(m.formatWhole(n.value.toLong() * 100), style = TextStyle(fontSize = 80.sp, lineHeight = 86.sp, letterSpacing = (-3).sp, fontWeight = FontWeight.Bold), color = inkLight)
        Text("Up to your balance", style = TextStyle(fontSize = 14.sp), color = lime)
    }
}

/** The big totals blurring away as the eye is tapped, then staying hidden. */
@Composable
private fun Hidden(list: LazyListState, index: Int) {
    val p = arrival(list, index)
    val m = usd
    val k = ease((p - 0.72f) / 0.2f)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Total balance", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium), color = greyDark, modifier = Modifier.weight(1f))
            Icon(if (k > 0.5f) Lucide.EyeOff else Lucide.Eye, contentDescription = null, tint = if (k > 0.5f) Color(0xFF7A6CF0) else greyDark, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(6.dp))
        val sharp = Modifier.graphicsLayer { alpha = 1f - 0.55f * k }
        val soft = if (android.os.Build.VERSION.SDK_INT >= 31) Modifier.blur((14 * k).dp) else Modifier
        Text(m.formatWhole(2_478_800), style = TextStyle(fontSize = 40.sp, letterSpacing = (-1).sp, fontWeight = FontWeight.Bold), color = inkDark, modifier = sharp.then(soft))
        Spacer(Modifier.height(12.dp))
        Row {
            listOf("Spent" to 284_000L, "Income" to 750_000L).forEach { (label, v) ->
                Column(Modifier.weight(1f)) {
                    Text(label, style = TextStyle(fontSize = 13.sp), color = greyDark)
                    Text(m.formatWhole(v), style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold), color = inkDark, modifier = sharp.then(soft))
                }
            }
        }
    }
}

/**
 * A subscription every 28 days on three months of days: each charge drops onto its date with a bounce, one after
 * another, January catching two, then what it costs over the average month.
 */
@Composable
private fun ChargeTimeline(list: LazyListState, index: Int) {
    val p = arrival(list, index)
    val m = usd
    // 1 Dec to 28 Feb: 90 days. A charge on the 4th of December, then every 28 days.
    val days = 90
    val charges = listOf(3 to "Dec 4", 31 to "Jan 1", 59 to "Jan 29", 87 to "Feb 26")
    val color = Color(0xFF3DD6C6)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF1C1C1E)).padding(horizontal = 18.dp, vertical = 20.dp)) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height(76.dp)) {
            // Every date is placed on a line inset by half a marker each side, so the first and last markers sit on
            // their dates instead of being pushed in from the card's edges; marks, names and markers share one centre.
            val half = 26.dp
            fun at(d: Int) = half + (maxWidth - half * 2) * (d.toFloat() / (days - 1))
            // The line, with a mark straight under each charge: the dates above say when, so no month names to
            // line up against.
            Box(Modifier.padding(top = 61.dp, start = half, end = half).fillMaxWidth().height(2.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)))
            charges.forEachIndexed { i, (d, _) ->
                val k = ease((p - 0.62f - i * 0.07f) / 0.16f)
                Box(Modifier.padding(start = at(d) - 0.5.dp, top = 56.dp).width(1.dp).height(12.dp).graphicsLayer { alpha = k }.background(color.copy(alpha = 0.7f)))
            }
            charges.forEachIndexed { i, (d, label) ->
                val k = ease((p - 0.62f - i * 0.07f) / 0.16f)
                // Falls from above and squashes a little as it lands.
                val land = if (k in 0.01f..0.99f) kotlin.math.sin(k * Math.PI).toFloat() * 0.25f else 0f
                // The marker sits at the same height whatever the text size; a larger date grows upwards, on one line.
                Box(
                    Modifier.padding(start = at(d) - half).width(half * 2).height(51.dp).graphicsLayer {
                        alpha = k
                        translationY = (1f - k) * -90f
                        scaleX = 1f + land
                        scaleY = 1f - land
                    },
                ) {
                    Text(
                        label, style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = inkLight, maxLines = 1, softWrap = false,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp).wrapContentSize(Alignment.BottomCenter, unbounded = true),
                    )
                    Box(Modifier.align(Alignment.BottomCenter).size(30.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)).border(1.5.dp, color, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Lucide.Repeat, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        val t = ease((p - 0.9f) / 0.1f)
        // $29.99 every 28 days: 13.04 a year, $32.60 over the average month.
        Box(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).graphicsLayer { alpha = t }.clip(RoundedCornerShape(24.dp)).background(lime).padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) { Text("${m.format(2_999)} every 28 days · about ${m.format(3_260)} a month", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center), color = onLime) }
    }
}

/**
 * The amount dial thrown: once it's in view the ruler runs off fast and slows to rest, the needle still, the number
 * climbing with it.
 */
@Composable
private fun Flick(list: LazyListState, index: Int) {
    val p = arrival(list, index)
    val m = usd
    val at = remember { Animatable(0f) }
    val shown = p > 0.72f
    // Slowing as a thrown wheel does: quick at first, easing out over the last of it.
    LaunchedEffect(shown) { if (shown) at.animateTo(42f, tween(2200, easing = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f))) }
    val c = Color(0xFFFF9447)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF1C1C1E)).padding(vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Amount", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium), color = greyLight)
        Text(m.formatWhole(kotlin.math.round(at.value).toLong() * 1_000), style = TextStyle(fontSize = 52.sp, lineHeight = 58.sp, letterSpacing = (-2).sp, fontWeight = FontWeight.Bold), color = inkLight)
        Spacer(Modifier.height(10.dp))
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(58.dp)) {
            val gap = 11.dp.toPx()
            val mid = size.width / 2
            val base = 30.dp.toPx()
            val pos = at.value
            val from = kotlin.math.floor(pos - mid / gap).toInt() - 1
            val to = kotlin.math.ceil(pos + mid / gap).toInt() + 1
            for (i in maxOf(0, from)..to) {
                val x = mid + (i - pos) * gap
                val edge = (1f - kotlin.math.abs(x - mid) / mid).coerceIn(0f, 1f)
                val major = i % 10 == 0
                val h = (if (major) 22 else if (i % 5 == 0) 15 else 9).dp.toPx()
                drawLine(Color.White.copy(alpha = (if (major) 0.75f else 0.3f) * edge), androidx.compose.ui.geometry.Offset(x, base - h), androidx.compose.ui.geometry.Offset(x, base), strokeWidth = (if (major) 2f else 1.5f).dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
            drawLine(c, androidx.compose.ui.geometry.Offset(mid, 2.dp.toPx()), androidx.compose.ui.geometry.Offset(mid, base + 2.dp.toPx()), strokeWidth = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawCircle(c, radius = 4.dp.toPx(), center = androidx.compose.ui.geometry.Offset(mid, 2.dp.toPx()))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("−", "+").forEach { sign ->
                Box(Modifier.size(42.dp).clip(CircleShape).border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape), contentAlignment = Alignment.Center) {
                    Text(sign, style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium), color = inkLight)
                }
            }
        }
    }
}

/**
 * Sound and touch: rings ripple out from a speaker, over and over, and the phone beside it shivers with each one;
 * under them, haptics Low, Medium or High.
 */
@Composable
private fun Ripples() {
    val t = rememberDrift(2400)
    val c = Color(0xFFC9A7FF)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().height(170.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(160.dp), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    repeat(3) { i ->
                        val k = (t + i / 3f) % 1f
                        drawCircle(c.copy(alpha = (1f - k) * 0.55f), radius = size.minDimension / 2 * (0.3f + 0.7f * k), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                    }
                }
                Box(Modifier.size(56.dp).clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
                    Icon(Lucide.Volume2, contentDescription = null, tint = onLime, modifier = Modifier.size(26.dp))
                }
            }
            // A short buzz each time a ring leaves: side to side, dying away.
            val buzz = (t * 3f) % 1f
            Box(
                Modifier.size(64.dp).graphicsLayer { translationX = if (buzz < 0.2f) kotlin.math.sin(buzz * 90f) * 6.dp.toPx() * (1f - buzz / 0.2f) else 0f }
                    .clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.1f)).border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(Lucide.Vibrate, contentDescription = null, tint = inkLight, modifier = Modifier.size(28.dp)) }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("Low", "Medium", "High").forEach { name ->
                val on = name == "Medium"
                Box(
                    Modifier.weight(1f).height(48.dp).clip(CircleShape).background(if (on) lime else Color.White.copy(alpha = 0.16f))
                        .border(1.dp, if (on) Color.Transparent else Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text(name, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = if (on) onLime else Color.White) }
            }
        }
    }
}

/**
 * Own & owe: what you own rises in bars from a line, what you owe hangs down from it, one after another, and net
 * worth counts to what's left between them.
 */
@Composable
private fun OwnOwe(list: LazyListState, index: Int) {
    val p = arrival(list, index)
    val go = remember { Animatable(0f) }
    LaunchedEffect(p > 0.7f) { if (p > 0.7f) go.animateTo(1f, tween(1600, easing = LinearEasing)) }
    val t = go.value
    val m = usd
    val own = listOf(Triple("Bank", 18_400L, Color(0xFF5AB8FF)), Triple("Invest", 9_600L, Color(0xFF3DD6C6)), Triple("Car", 7_000L, Color(0xFFCDF46F)))
    val owe = listOf(Triple("Card", 1_900L, Color(0xFFFF7A6B)), Triple("Loan", 6_300L, Color(0xFFFF9447)))
    val top = own.maxOf { it.second }.toFloat()
    val net = own.sumOf { it.second } - owe.sumOf { it.second }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Net worth", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium), color = greyLight)
        Text(m.formatWhole((net * ease((t - 0.55f) / 0.45f)).toLong() * 100), style = TextStyle(fontSize = 56.sp, lineHeight = 60.sp, letterSpacing = (-2).sp, fontWeight = FontWeight.Bold), color = inkLight)
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().height(174.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            (own + owe).forEachIndexed { i, (name, amount, color) ->
                val owed = i >= own.size
                // Each bar after the one before, overshooting a touch before it settles.
                val k = ((t - i * 0.1f) / 0.35f).coerceIn(0f, 1f)
                val grow = if (k >= 1f) 1f else ease(k) + kotlin.math.sin(k * Math.PI).toFloat() * 0.08f
                val h = 110.dp * (amount / top) * grow
                Column(Modifier.width(48.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.height(120.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        if (!owed) Box(Modifier.width(34.dp).height(h).clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)).background(color))
                    }
                    Box(Modifier.width(48.dp).height(2.dp).background(Color.White.copy(alpha = 0.25f)))
                    Box(Modifier.height(52.dp).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        if (owed) Box(Modifier.width(34.dp).height(h).clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)).background(color.copy(alpha = 0.85f)))
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            (own + owe).forEach { (name, _, color) ->
                Text(name, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center), color = color, modifier = Modifier.width(48.dp))
            }
        }
    }
}

/**
 * New versions: a phone's screen, and a banner dropping in from its top edge on a spring, its download arrow bobbing;
 * then it lifts away and comes again, as one does once for each new version.
 */
@Composable
private fun UpdateDrop(list: LazyListState, index: Int) {
    val p = arrival(list, index)
    val t = rememberDrift(4200)
    val shown = p > 0.6f
    // In for most of the loop, out at the end: a spring-like drop with a small overshoot.
    val k = if (!shown) 0f else when {
        t < 0.18f -> { val x = t / 0.18f; ease(x) + kotlin.math.sin(x * Math.PI).toFloat() * 0.12f }
        t < 0.82f -> 1f
        else -> 1f - ease((t - 0.82f) / 0.18f)
    }
    val bob = kotlin.math.sin(t * Math.PI * 8).toFloat()
    Box(
        Modifier.width(250.dp).height(300.dp).clip(RoundedCornerShape(34.dp)).background(Color(0xFF101018))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(34.dp)),
    ) {
        // The screen under it: Home's first lines, quiet.
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.width(90.dp).height(10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)))
            Box(Modifier.width(150.dp).height(26.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)))
            Box(Modifier.fillMaxWidth().height(70.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.07f)))
            Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.05f)))
        }
        Row(
            Modifier.align(Alignment.TopCenter).padding(top = 18.dp, start = 12.dp, end = 12.dp)
                .graphicsLayer { translationY = (k - 1f) * 120.dp.toPx(); alpha = k.coerceIn(0f, 1f) }
                .clip(CircleShape).background(Color(0xFF26263A)).border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(lime), contentAlignment = Alignment.Center) {
                Icon(Lucide.Download, contentDescription = null, tint = onLime, modifier = Modifier.size(16.dp).graphicsLayer { translationY = bob * 2.dp.toPx() })
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Leftovers 1.11 is out", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = inkLight)
                Text(if (com.leftovers.app.util.SelfUpdate.installer != null) "Tap to install" else "Tap to see what's new", style = TextStyle(fontSize = 12.sp), color = greyLight)
            }
        }
    }
}

/**
 * New here: a page's guide rising as a sheet, its icon springing in, then what you can do ticked off line by line.
 */
@Composable
private fun GuideSheet(list: LazyListState, index: Int) {
    val p = arrival(list, index)
    val go = remember { Animatable(0f) }
    LaunchedEffect(p > 0.65f) { if (p > 0.65f) go.animateTo(1f, tween(1800, easing = LinearEasing)) }
    val t = go.value
    val rise = ease(t / 0.3f)
    val pop = ((t - 0.2f) / 0.2f).coerceIn(0f, 1f).let { if (it >= 1f) 1f else ease(it) + kotlin.math.sin(it * Math.PI).toFloat() * 0.25f }
    val c = Color(0xFF3DD6C6)
    Column(
        Modifier.fillMaxWidth().graphicsLayer { translationY = (1f - rise) * 140.dp.toPx(); alpha = rise }
            .clip(RoundedCornerShape(28.dp)).background(Color(0xFF16161F)).border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(28.dp))
            .padding(20.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)))
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).graphicsLayer { scaleX = pop; scaleY = pop; rotationZ = (1f - pop) * -24f }.clip(RoundedCornerShape(14.dp)).background(c.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Lucide.Target, contentDescription = null, tint = c, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("New here", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = lime)
                Text("Plan", style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold), color = inkLight)
            }
        }
        Spacer(Modifier.height(16.dp))
        listOf("Set a monthly budget", "Keep bills logged for you", "Save for something").forEachIndexed { i, line ->
            val k = ((t - 0.42f - i * 0.16f) / 0.18f).coerceIn(0f, 1f)
            Row(Modifier.padding(vertical = 5.dp).graphicsLayer { alpha = 0.25f + 0.75f * k }, verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(if (k > 0.5f) c else Color.White.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Lucide.Check, contentDescription = null, tint = onLime, modifier = Modifier.size(13.dp).graphicsLayer { scaleX = k; scaleY = k }) }
                Spacer(Modifier.width(12.dp))
                Text(line, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium), color = inkLight)
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().height(46.dp).graphicsLayer { alpha = ease((t - 0.85f) / 0.15f) }.clip(CircleShape).background(lime),
            contentAlignment = Alignment.Center,
        ) { Text("Got it", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = onLime) }
    }
}

/** Large, Standard or Small, as on the phone. */
@Composable
private fun SizePills() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf("Small" to 14.sp, "Standard" to 16.sp, "Large" to 19.sp).forEach { (name, size) ->
            val on = name == "Standard"
            Box(
                Modifier.weight(1f).height(52.dp).clip(CircleShape).background(if (on) lime else Color.White.copy(alpha = 0.16f))
                    .border(1.dp, if (on) Color.Transparent else Color.White.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text(name, style = TextStyle(fontSize = size, fontWeight = FontWeight.SemiBold), color = if (on) onLime else Color.White) }
        }
    }
}

/** A question, then its answer: the answer comes once the question is in. */
@Composable
private fun Chat(list: LazyListState, index: Int) {
    val p = arrival(list, index)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val a = ease((p - 0.66f) / 0.16f)
        val b = ease((p - 0.84f) / 0.16f)
        Bubble("Chart my food spending, and make it an Excel file", mine = true, Modifier.graphicsLayer {
            alpha = a; translationY = (1f - a) * 20f; transformOrigin = TransformOrigin(1f, 1f); scaleX = 0.9f + 0.1f * a; scaleY = 0.9f + 0.1f * a
        })
        val m = usd
        Bubble("Here it is: ${m.formatWhole(31_200)} on food this month, ${m.formatWhole(5_500)} less than last. The chart and Food.xlsx are below, to save.", mine = false, Modifier.graphicsLayer {
            alpha = b; translationY = (1f - b) * 20f; transformOrigin = TransformOrigin(0f, 1f); scaleX = 0.9f + 0.1f * b; scaleY = 0.9f + 0.1f * b
        })
    }
}

@Composable
private fun Bubble(text: String, mine: Boolean, modifier: Modifier) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(
            modifier.widthIn(max = 280.dp).clip(if (mine) RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp))
                .background(if (mine) lime else Color(0xFFE9E9EB)).padding(horizontal = 15.dp, vertical = 11.dp),
        ) { Text(text, style = TextStyle(fontSize = 15.sp, lineHeight = 21.sp), color = if (mine) onLime else inkDark) }
    }
}

// ---- The smaller changes, as cards, then Continue.

@Composable
private fun TheRest(onClose: () -> Unit) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(900)) }
    Column(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(night, Color(0xFF12122A)))).padding(horizontal = 20.dp, vertical = 80.dp)
            .windowInsetsPadding(WindowInsets.navigationBars),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("And more.", style = TextStyle(fontSize = 40.sp, letterSpacing = (-1.2).sp, fontWeight = FontWeight.Bold), color = inkLight)
        Spacer(Modifier.height(28.dp))
        Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            WhatsNew.items.chunked(2).forEachIndexed { row, pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEachIndexed { i, n ->
                        val k = ease((shown.value - (row * 2 + i) * 0.06f) / 0.5f)
                        val color = glows[(row * 2 + i) % glows.size]
                        Column(
                            Modifier.weight(1f).graphicsLayer { alpha = k; translationY = (1f - k) * 30f }
                                .clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.06f))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp)).padding(16.dp),
                        ) {
                            Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                Icon(whatsNewIcon(n.icon), contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(n.title, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = inkLight)
                            Spacer(Modifier.height(4.dp))
                            Text(n.text, style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp), color = greyLight)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(40.dp))
        Box(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().height(54.dp).clip(CircleShape).background(lime).pressable(onClose, pressedScale = 0.97f),
            contentAlignment = Alignment.Center,
        ) { Text("Continue", style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold), color = onLime) }
    }
}
