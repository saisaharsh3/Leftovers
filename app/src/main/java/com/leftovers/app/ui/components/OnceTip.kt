package com.leftovers.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.leftovers.app.LeftoversApp
import com.leftovers.app.ui.theme.LocalAppColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Saves a tip as seen even if the screen it was on has closed by then. */
private val tipScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/**
 * A one-time tip about something new, where it's used: whether to show it still, and a call that puts it away for
 * good, for when it's closed or what it points at is used. Starts as seen, so it never flashes up while loading.
 */
@Composable
fun rememberOnceTip(key: String): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    val settings = remember { (context.applicationContext as LeftoversApp).container.settings }
    val flow = remember(key) { settings.settings.map { key !in it.tipsSeen } }
    val show by flow.collectAsState(false)
    return show to { tipScope.launch { settings.tipSeen(key) } }
}

/** The tip itself: [lead] picked out in the accent, then [rest]. Tapping it puts it away for good. */
@Composable
fun OnceTipBubble(lead: String, rest: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    TipBubble(
        buildAnnotatedString {
            withStyle(SpanStyle(color = c.accent, fontWeight = FontWeight.SemiBold)) { append(lead) }
            append(" ")
            append(rest)
        },
        description = "Tip: $lead $rest. Tap to close.".replace("\n", " "),
        onClose = onClose,
        modifier = modifier,
    )
}
