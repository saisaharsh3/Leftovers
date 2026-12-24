package com.leftovers.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.leftovers.app.data.BagTotals
import com.leftovers.app.data.bagName
import com.leftovers.app.ui.components.Chip
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.LocalMoney
import kotlinx.coroutines.launch

/**
 * A new name for a group (#102), in the look of the sheet that made it: the group's mark with how many are in it,
 * and its name under it as it's typed, the old one crossed out above. Other groups are listed to join it to; a name
 * one of them has joins them too, and the button says so.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RenameGroupSheet(group: String, others: List<String>, totals: Map<String, BagTotals>, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val scope = rememberCoroutineScope()
    // The name as it is, all of it picked, so typing starts a new one.
    var field by remember { mutableStateOf(TextFieldValue(group, TextRange(0, group.length))) }
    val focus = remember { FocusRequester() }
    val rest = others.filter { it != group }
    val chosen = bagName(field.text, rest)
    val same = chosen == null || chosen == group
    val joins = !same && rest.any { it == chosen }
    val mine = totals[group]
    val pop = remember { Animatable(0.6f) }
    var going by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 380f))
        runCatching { focus.requestFocus() }
    }
    // A nudge each time the name changes, as if it's being written on.
    LaunchedEffect(chosen) {
        if (pop.value >= 0.99f) {
            pop.animateTo(1.06f, spring(stiffness = 1400f))
            pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 600f))
        }
    }
    fun rename(to: String) {
        if (going || to == group) return
        going = true
        scope.launch {
            pop.animateTo(1.16f, spring(stiffness = 900f))
            pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
            onRename(to)
        }
    }

    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // The group's mark, with how many are in it on its corner.
            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.BottomCenter) {
                Box(
                    Modifier.size(190.dp, 110.dp).drawBehind {
                        drawCircle(
                            Brush.radialGradient(listOf(c.accent.copy(alpha = 0.3f), Color.Transparent), center = center.copy(y = size.height * 0.62f), radius = size.width * 0.5f),
                            radius = size.width * 0.5f, center = center.copy(y = size.height * 0.62f),
                        )
                    },
                )
                Box(
                    Modifier.padding(bottom = 6.dp).size(88.dp)
                        .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                        .clip(RoundedCornerShape(30.dp))
                        .background(Brush.verticalGradient(listOf(c.accent, c.accent.copy(alpha = 0.78f)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Lucide.Layers, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(40.dp))
                }
                if (mine != null) {
                    Box(
                        Modifier.offset(x = 40.dp, y = (-80).dp)
                            .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                            .clip(CircleShape).background(c.textPrimary)
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text("${mine.count}", style = MaterialTheme.typography.labelLarge, color = c.background)
                    }
                }
            }
            // Its name as it will be, with the old one crossed out once it's changed.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedVisibility(!same) {
                    Text(
                        group,
                        style = MaterialTheme.typography.bodyMedium.copy(textDecoration = TextDecoration.LineThrough),
                        color = c.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    chosen ?: group,
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (chosen == null) c.textTertiary else c.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (mine != null) {
                    Text(
                        listOfNotNull(
                            if (mine.count == 1) "1 entry" else "${mine.count} entries",
                            mine.spent.takeIf { it > 0 }?.let { "${money.format(it)} spent" },
                            mine.received.takeIf { it > 0 }?.let { "+${money.format(it)} in" },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
            }
            GlassTextField(field, { field = it.copy(text = it.text.take(40)) }, placeholder = "Name the group", textStyle = MaterialTheme.typography.titleLarge, focusRequester = focus)
            // A few names to start from, once it's cleared.
            val ideas = listOf("Trip", "Party", "Wedding", "Moving house", "Festival").filter { idea -> (rest + group).none { it.equals(idea, ignoreCase = true) } }.take(4)
            AnimatedVisibility(field.text.isBlank() && ideas.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ideas.forEach { idea -> Chip(idea, { field = TextFieldValue(idea, TextRange(idea.length)) }) }
                }
            }
            PrimaryButton(
                when {
                    same -> "Rename"
                    joins -> "Join with $chosen"
                    else -> "Rename to $chosen"
                },
                { chosen?.takeUnless { same }?.let(::rename) },
                Modifier.fillMaxWidth(),
                icon = if (joins) Lucide.Layers else Lucide.Check,
                enabled = !same && !going,
            )
            // The other groups: a tap puts this one's entries in with theirs.
            if (rest.isNotEmpty()) {
                com.leftovers.app.ui.components.FormLabel("Or join it to a group you have")
                Glass(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column {
                        rest.forEachIndexed { i, b ->
                            if (i > 0) com.leftovers.app.ui.components.RowDivider(inset = 66.dp)
                            val t = totals[b]
                            Row(
                                Modifier.fillMaxWidth().pressable({ rename(b) }, pressedScale = 0.98f).padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                com.leftovers.app.ui.components.IconTile(Lucide.Layers, c.accent, size = 38.dp)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(b, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (t != null) {
                                        Text(
                                            listOfNotNull(
                                                if (t.count == 1) "1 entry" else "${t.count} entries",
                                                t.spent.takeIf { it > 0 }?.let { money.format(it) },
                                                t.received.takeIf { it > 0 }?.let { "+${money.format(it)}" },
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.textSecondary,
                                        )
                                    }
                                }
                                Icon(Lucide.Plus, contentDescription = "Join with $b", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
