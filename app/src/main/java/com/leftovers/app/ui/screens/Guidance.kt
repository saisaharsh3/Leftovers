package com.leftovers.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.leftovers.app.data.Tips
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.IconTile
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.appear
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.PageIntros

/** A one-time tip on Home: what to try next and a button for it, closed with the cross. */
@Composable
fun TipCard(tip: Tips.Tip, onAction: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Glass(modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                IconTile(Lucide.Sparkles, c.accent, size = 36.dp)
                Spacer(Modifier.width(12.dp))
                Text(tip.text, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, modifier = Modifier.weight(1f).padding(top = 2.dp))
                Box(
                    Modifier.size(36.dp).clip(CircleShape).pressable(onClose, pressedScale = 0.85f),
                    contentAlignment = Alignment.Center,
                ) { Icon(Lucide.X, contentDescription = "Close tip", tint = c.textTertiary, modifier = Modifier.size(16.dp)) }
            }
            Box(
                Modifier.padding(start = 48.dp, top = 8.dp).clip(CircleShape).background(c.accent).pressable(onAction, pressedScale = 0.94f)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) { Text(tip.action, style = MaterialTheme.typography.labelLarge, color = c.onAccent) }
        }
    }
}

internal fun pageIcon(key: String): ImageVector = when (key) {
    "home" -> Lucide.House
    "activity" -> Lucide.ReceiptText
    "insights" -> Lucide.ChartPie
    "plan" -> Lucide.Target
    "accounts" -> Lucide.Wallet
    "debts" -> Lucide.HandCoins
    "subscriptions" -> Lucide.Repeat
    "goals" -> Lucide.PiggyBank
    "shopping" -> Lucide.ShoppingBasket
    else -> Lucide.Sparkles
}

/**
 * What a page is, what it can do and how, the first time a new user opens it. Below, the way on for anything still
 * unclear: the full guide with pictures, or the assistant, which knows every part of the app. Closing it any way
 * counts as seen.
 */
@Composable
fun PageIntroSheet(intro: PageIntros.Intro, onDone: () -> Unit, onMore: () -> Unit, onAsk: () -> Unit) {
    val c = LocalAppColors.current
    GlassSheet(onDone) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PoppingIcon(pageIcon(intro.key))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("New here", style = MaterialTheme.typography.labelMedium, color = c.accent)
                    Text(intro.title, style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                }
            }
            Text(intro.what, style = MaterialTheme.typography.bodyLarge, color = c.textSecondary, modifier = Modifier.appear(1))

            Glass(Modifier.fillMaxWidth().appear(2), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("What you can do", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                    intro.canDo.forEachIndexed { i, line ->
                        Row(Modifier.appear(3 + i), verticalAlignment = Alignment.Top) {
                            Icon(Lucide.Check, contentDescription = null, tint = c.positive, modifier = Modifier.padding(top = 2.dp).size(16.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(line, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                        }
                    }
                }
            }
            Glass(Modifier.fillMaxWidth().appear(4), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("How", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                    intro.how.forEachIndexed { i, step ->
                        Row(Modifier.appear(5 + i), verticalAlignment = Alignment.Top) {
                            Box(Modifier.size(22.dp).clip(CircleShape).background(c.accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                                Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = c.accent)
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(step, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, modifier = Modifier.padding(top = 1.dp))
                        }
                    }
                }
            }

            PrimaryButton("Got it", onDone, Modifier.fillMaxWidth())
            Text(
                "Still not sure?",
                style = MaterialTheme.typography.labelLarge, color = c.textTertiary,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            HelpWay(Lucide.BookOpen, "See it step by step", "Every page, with pictures, in Settings → Help", onMore)
            HelpWay(Lucide.BotMessageSquare, "Ask the assistant", "It knows every part of Leftovers. Ask it anything", onAsk)
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** The page's icon, springing in from small with a little overshoot as the sheet rises. */
@Composable
private fun PoppingIcon(icon: ImageVector) {
    val c = LocalAppColors.current
    val scale = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 300f)) }
    IconTile(icon, c.accent, size = 52.dp, modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value; rotationZ = (1f - scale.value) * -24f })
}

@Composable
private fun HelpWay(icon: ImageVector, title: String, line: String, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Glass(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), onClick = onClick) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, c.textSecondary, size = 38.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(line, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
        }
    }
}
