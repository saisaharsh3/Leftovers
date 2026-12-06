package com.leftovers.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.leftovers.app.ui.components.IconTile
import com.leftovers.app.ui.components.appear
import com.leftovers.app.R
import com.leftovers.app.util.PageIntros
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.leftovers.app.ui.components.EmptyState
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.GlassScreen
import com.leftovers.app.ui.components.RowDivider
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.HelpGuide

/**
 * Help & features: the assistant, which knows the whole app; each main page step by step, with a picture of it;
 * then every feature in a line or two, where it is, and a way to open it. A search finds one by any word, so
 * "transfer" or "pdf" goes straight to the answer. [focus], a page's intro key, opens on that page's steps.
 */
@Composable
fun HelpScreen(onBack: () -> Unit, focus: String = "", onAsk: () -> Unit = {}, onOpen: (HelpGuide.Place) -> Unit) {
    val c = LocalAppColors.current
    var query by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf(focus) }
    val found = HelpGuide.search(query)
    val list = rememberLazyListState()
    LaunchedEffect(focus) {
        val at = PageIntros.all.indexOfFirst { it.key == focus }
        if (at >= 0) list.animateScrollToItem(3 + at) // search, assistant, heading, then the pages
    }
    GlassScreen(title = "Help & features", onBack = onBack) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "search") {
                GlassTextField(query, { query = it.take(60) }, placeholder = "Search, e.g. transfer, PDF, backup")
            }
            if (query.isBlank()) {
                item(key = "ask") { AskCard(onAsk) }
                item(key = "h-pages") {
                    Text("Step by step", style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 6.dp, top = 8.dp))
                }
                items(PageIntros.all, key = { "g-" + it.key }) { intro ->
                    PageGuide(intro, expanded = open == intro.key, onToggle = { open = if (open == intro.key) "" else intro.key }, onOpen = { onOpen(intro.place) })
                }
                item(key = "h-all") {
                    Text("Every feature", style = MaterialTheme.typography.titleMedium, color = c.textPrimary, modifier = Modifier.padding(start = 6.dp, top = 16.dp))
                }
            }
            if (found.isEmpty()) {
                item(key = "none") { EmptyState(Lucide.Search, "Nothing found", "Try another word, or ask on GitHub from Settings.") }
            }
            found.groupBy { it.section }.forEach { (section, list) ->
                item(key = "h-$section") {
                    Text(section, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 6.dp, top = 8.dp))
                }
                item(key = "s-$section") {
                    Glass(Modifier.fillMaxWidth()) {
                        Column {
                            list.forEachIndexed { i, item ->
                                if (i > 0) RowDivider()
                                HelpRow(item, onOpen)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpRow(item: HelpGuide.Item, onOpen: (HelpGuide.Place) -> Unit) {
    val c = LocalAppColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(item.title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
        Text(item.text, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(item.where, style = MaterialTheme.typography.labelMedium, color = c.accent, modifier = Modifier.weight(1f))
            item.place?.let { place ->
                Spacer(Modifier.width(8.dp))
                Text(
                    "Open ›",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.textPrimary,
                    modifier = Modifier.pressable({
                        if (place == HelpGuide.Place.SETTINGS) SettingsJump.open(item.where)
                        onOpen(place)
                    }, pressedScale = 0.95f).padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** The assistant, offered first: it has the whole guide and can open any page. */
@Composable
private fun AskCard(onAsk: () -> Unit) {
    val c = LocalAppColors.current
    Glass(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), onClick = onAsk) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(Lucide.BotMessageSquare, c.accent, size = 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Ask the assistant", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text("It knows every part of Leftovers. Ask how to do anything, in your own words.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            Spacer(Modifier.width(8.dp))
            Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
        }
    }
}

/** One page, step by step: closed, its name and what it is; open, a picture of it, what it can do and how. */
@Composable
private fun PageGuide(intro: PageIntros.Intro, expanded: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    val c = LocalAppColors.current
    val turn by animateFloatAsState(if (expanded) 90f else 0f, spring(dampingRatio = 0.7f, stiffness = 500f), label = "guideChevron")
    Glass(Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.85f, stiffness = 400f)), shape = RoundedCornerShape(24.dp)) {
        Column {
            Row(
                Modifier.fillMaxWidth().pressable(onToggle, pressedScale = 0.98f).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(pageIcon(intro.key), if (expanded) c.accent else c.textSecondary, size = 40.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(intro.title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                    Text(intro.what, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
                Icon(Lucide.ChevronRight, contentDescription = if (expanded) "Close" else "Show steps", tint = c.textTertiary, modifier = Modifier.size(18.dp).rotate(turn))
            }
            if (expanded) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    guideShot(intro.key)?.let { shot ->
                        Image(
                            painterResource(shot), contentDescription = "The ${intro.title} page",
                            contentScale = ContentScale.FillWidth, alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp).clip(RoundedCornerShape(18.dp)).appear(0),
                        )
                    }
                    Text("What you can do", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                    intro.canDo.forEach { line ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Lucide.Check, contentDescription = null, tint = c.positive, modifier = Modifier.padding(top = 2.dp).size(15.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(line, style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
                        }
                    }
                    Text("How", style = MaterialTheme.typography.labelLarge, color = c.textPrimary, modifier = Modifier.padding(top = 4.dp))
                    intro.how.forEachIndexed { i, step ->
                        Row(verticalAlignment = Alignment.Top) {
                            Box(Modifier.size(20.dp).clip(CircleShape).background(c.accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                                Text("${i + 1}", style = MaterialTheme.typography.labelSmall, color = c.accent)
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(step, style = MaterialTheme.typography.bodySmall, color = c.textPrimary, modifier = Modifier.padding(top = 1.dp))
                        }
                    }
                    Text(
                        "Open ${intro.title} ›",
                        style = MaterialTheme.typography.labelLarge, color = c.accent,
                        modifier = Modifier.align(Alignment.End).pressable(onOpen, pressedScale = 0.95f).padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

/** A picture of each page, taken with made-up money. */
@DrawableRes
private fun guideShot(key: String): Int? = when (key) {
    "home" -> R.drawable.guide_home
    "activity" -> R.drawable.guide_activity
    "insights" -> R.drawable.guide_insights
    "plan" -> R.drawable.guide_plan
    "accounts" -> R.drawable.guide_accounts
    "debts" -> R.drawable.guide_debts
    "subscriptions" -> R.drawable.guide_subscriptions
    "goals" -> R.drawable.guide_goals
    "shopping" -> R.drawable.guide_shopping
    else -> null
}
