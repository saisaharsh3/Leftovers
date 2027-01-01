package com.leftovers.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.cos
import kotlin.math.sin
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.leftovers.app.ui.components.GlassScreen
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.luminance
import com.kyant.backdrop.backdrops.layerBackdrop
import com.leftovers.app.ui.components.RoundButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import com.leftovers.app.ui.components.pressable
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.fillMaxSize
import com.leftovers.app.ui.components.Chip
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.IconTile
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.UpdateCheck
import com.leftovers.app.util.WhatsNew

/**
 * What's new in this version, once after an update: a glass sheet, like the app's others, with the version large on
 * top as phones show a new system version, then each change with its icon, title and line, and one button.
 */
@Composable
fun WhatsNewDialog(onClose: () -> Unit) = HighlightsScreen(onClose)

@Composable
private fun WhatsNewNotes() {
    val c = LocalAppColors.current
    WhatsNew.items.forEach { note ->
        Row(verticalAlignment = Alignment.Top) {
            Icon(whatsNewIcon(note.icon), contentDescription = null, tint = c.accent, modifier = Modifier.padding(top = 2.dp).size(30.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(note.title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(note.text, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            }
        }
    }
}

internal fun whatsNewIcon(name: String) = when (name) {
    "palette" -> Lucide.Palette
    "party" -> Lucide.PartyPopper
    "search" -> Lucide.Search
    "receipt" -> Lucide.ReceiptText
    "bot" -> Lucide.BotMessageSquare
    "handcoins" -> Lucide.HandCoins
    "link" -> Lucide.Link
    "zap" -> Lucide.Zap
    "landmark" -> Lucide.Landmark
    "coins" -> Lucide.Coins
    "share" -> Lucide.Share2
    "calendar" -> Lucide.Calendar
    "smartphone" -> Lucide.Smartphone
    "globe" -> Lucide.Globe
    "wallet" -> Lucide.Wallet
    else -> Lucide.Sparkles
}

/** The Notices page's state: a newer version the last check found, and the check itself. */
class NoticesViewModel(private val settings: com.leftovers.app.data.SettingsRepository) : androidx.lifecycle.ViewModel() {
    val settingsState = settings.settings
    val checking = kotlinx.coroutines.flow.MutableStateFlow(false)
    val checkResult = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    /** The newer version shown here has been seen: the bell's dot goes. */
    fun seen(release: UpdateCheck.Release) {
        viewModelScope.launch { settings.setUpdateSeen(UpdateCheck.encode(release)) }
    }

    /** Asks GitHub for a newer version: when asked, or when the page opens with the check turned on. */
    fun checkForUpdate(context: android.content.Context) {
        if (checking.value) return
        checking.value = true
        viewModelScope.launch {
            UpdateCheck.latest(context).fold(
                { release ->
                    if (UpdateCheck.isNewerThanInstalled(context, release)) settings.setUpdateAvailable(UpdateCheck.encode(release))
                    else checkResult.value = "You have the latest version"
                },
                { checkResult.value = "Couldn't check: " + (it.message?.takeIf { m -> m.startsWith("GitHub") } ?: "no connection. Try again when you're online.") },
            )
            checking.value = false
        }
    }

    /** Downloading a new version to install, from 0 to 1; null when not. */
    val downloading = kotlinx.coroutines.flow.MutableStateFlow<Float?>(null)
    /** The version downloaded and ready to install, kept for Install after allowing Leftovers to install apps. */
    val downloaded = kotlinx.coroutines.flow.MutableStateFlow<java.io.File?>(null)
    val installNote = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    /** Downloads [release] and opens Android's installer for it, in the builds that can ([com.leftovers.app.util.SelfUpdate]). */
    fun download(context: android.content.Context, release: UpdateCheck.Release) {
        val installer = com.leftovers.app.util.SelfUpdate.installer ?: return
        if (downloading.value != null) return
        val app = context.applicationContext
        downloading.value = 0f
        installNote.value = null
        viewModelScope.launch {
            runCatching { installer.download(app, release.apk) { downloading.value = it } }.fold(
                { apk ->
                    downloaded.value = apk
                    install(context)
                },
                { installNote.value = it.message?.takeIf { m -> m.startsWith("GitHub") || m.startsWith("That") } ?: "The download stopped. Check your connection and try again." },
            )
            downloading.value = null
        }
    }

    /** Opens Android's installer for the version downloaded. */
    fun install(context: android.content.Context) {
        val apk = downloaded.value ?: return
        val installer = com.leftovers.app.util.SelfUpdate.installer ?: return
        installNote.value = null
        val asked = installer.install(context, apk) { why ->
            installNote.value = why
            downloaded.value = null
        }
        if (!asked) installNote.value = "Allow Leftovers to install apps on the page that opened, then come back and tap Install."
    }
}

/**
 * Updates, from the bell on Home, set out like a receipt rather than a poster: what's installed at the top, in the
 * app's own figures on a quiet ledger grid; a new version, when there is one, as a torn-off slip with its details
 * on dotted lines and one button that fills as it downloads; then Highlights and the release notes as plain rows.
 */
@Composable
fun NoticesScreen(onBack: () -> Unit, viewModel: NoticesViewModel = androidx.lifecycle.viewmodel.compose.viewModel(factory = com.leftovers.app.ui.AppViewModelProvider.Factory)) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val s by viewModel.settingsState.collectAsStateWithLifecycle(null)
    val checking by viewModel.checking.collectAsStateWithLifecycle()
    val checkResult by viewModel.checkResult.collectAsStateWithLifecycle()
    val downloading by viewModel.downloading.collectAsStateWithLifecycle()
    val downloaded by viewModel.downloaded.collectAsStateWithLifecycle()
    val installNote by viewModel.installNote.collectAsStateWithLifecycle()
    val version = remember { WhatsNew.version(context) }
    val update = remember(s?.updateAvailable) { UpdateCheck.decode(s?.updateAvailable)?.takeIf { UpdateCheck.isNewerThanInstalled(context, it) } }
    val checkOn = s?.updateCheck
    var highlights by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(update) {
        update?.let(viewModel::seen)
        // Seen here: its notification goes too.
        UpdateCheck.clearNotification(context)
        // Found before the app could install updates itself, so without the file to download: look again for it.
        if (update != null && update.apk.isEmpty() && com.leftovers.app.util.SelfUpdate.installer != null) viewModel.checkForUpdate(context)
    }
    // Leftovers Dev always looks, as testers want each new build; the app when its setting is on.
    LaunchedEffect(checkOn) { if ((checkOn == true || UpdateCheck.isDevBuild(context)) && update == null && UpdateCheck.autoCheckDue(context)) viewModel.checkForUpdate(context) }
    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    val dev = UpdateCheck.isDevBuild(context)
    // This version's notes: the Dev build's page, or the release's.
    val notesUrl = if (dev) "https://github.com/saisaharsh3/Leftovers/releases/tag/dev-build"
    else "https://github.com/saisaharsh3/Leftovers/releases/tag/v${version.substringBefore("-dev")}"
    val failed = update == null && checkResult?.startsWith("Couldn't check") == true

    // The page's own ground, recorded so the bar at the top frosts it, not the app's wallpaper.
    val ground = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
    val haze = rememberHazeState()
    Box(Modifier.fillMaxSize()) {
        // The ground takes the colour of how things stand: green when up to date, the accent with a new version.
        val tint by androidx.compose.animation.animateColorAsState(
            when {
                update != null -> c.accent
                failed -> c.warning
                else -> c.positive
            },
            androidx.compose.animation.core.tween(600), label = "tint",
        )
        LedgerGrid({ tint }, Modifier.fillMaxSize().hazeSource(haze, zIndex = 0f).layerBackdrop(ground))
        CompositionLocalProvider(
            com.leftovers.app.ui.components.LocalHazeState provides haze,
            com.leftovers.app.ui.components.LocalBackgroundBackdrop provides (if (android.os.Build.VERSION.SDK_INT >= 33) ground else null),
        ) {
        GlassScreen(
            title = "Updates",
            onBack = onBack,
        ) { padding ->
            // Pulling down looks for a newer version, as pulling down Home refreshes it.
            val pull = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
            @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = checking,
                onRefresh = { viewModel.checkForUpdate(context) },
                state = pull,
                modifier = Modifier.fillMaxSize(),
                indicator = {
                    androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(
                        state = pull,
                        isRefreshing = checking,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        color = c.accent,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = padding.calculateTopPadding()),
                    )
                },
            ) {
            // At least as tall as the screen: what's installed at the top, this version's links at the bottom.
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                    .padding(start = 20.dp, end = 20.dp, top = padding.calculateTopPadding() + 28.dp, bottom = padding.calculateBottomPadding() + 24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
            Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
                // What's installed: the number large and left, as a figure on a statement, with how it stands.
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Caption("Installed")
                    Text(
                        version.substringBefore("-"),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp, lineHeight = 66.sp, letterSpacing = (-2.5).sp),
                        color = c.textPrimary,
                    )
                    version.substringAfter("-", "").takeIf { it.isNotEmpty() }?.let { build ->
                        Text(build.replace("-", " · ").replace("dev.", "dev "), style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                    Spacer(Modifier.height(4.dp))
                    StatusLine(
                        when {
                            update != null -> "A newer version is ready"
                            checking -> "Looking for a newer version"
                            failed -> checkResult!!.removePrefix("Couldn't check: ").replaceFirstChar { it.uppercase() }
                            else -> "Up to date"
                        },
                        when {
                            update != null -> c.accent
                            checking -> c.textSecondary
                            failed -> c.warning
                            else -> c.positive
                        },
                        pulsing = checking,
                    )
                }

                if (update != null) {
                    val here = com.leftovers.app.util.SelfUpdate.installer != null && update.apk.isNotEmpty()
                    UpdateSlip(
                        update = update,
                        note = installNote,
                        action = {
                            val progress = downloading
                            when {
                                !here -> FillButton("Download from GitHub", null) { open(update.url) }
                                progress != null -> FillButton("Downloading  ${(progress * 100).toInt()}%", progress) {}
                                downloaded != null -> FillButton("Install", null) { viewModel.install(context) }
                                else -> FillButton("Download and install", null) { viewModel.download(context, update) }
                            }
                        },
                    )
                }

                // With nothing to install, how the checking goes, so the page isn't just a number.
                if (update == null) {
                    val lastChecked = remember(checking, checkResult) { UpdateCheck.lastChecked(context) }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Caption("Checks", Modifier.padding(bottom = 2.dp))
                        LeaderRow("Last checked", if (checking) "Now" else lastChecked.takeIf { it > 0 }?.let(::agoText) ?: "Not yet")
                        LeaderRow("How often", if (dev || checkOn == true) "Each time you open it" else "When you pull down")
                        LeaderRow("Check now", "Pull down")
                        LeaderRow("Follows", if (dev) "Dev builds" else if ('-' in version) "Pre-releases" else "Releases")
                        LeaderRow("From", "GitHub")
                    }
                }
            }

            Column(Modifier.padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Column {
                    Caption("This version", Modifier.padding(start = 4.dp, bottom = 10.dp))
                    val card = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
                    Box(Modifier.fillMaxWidth().clip(card).background(c.background.copy(alpha = 0.78f)).background(c.textPrimary.copy(alpha = 0.05f)).border(1.dp, c.textPrimary.copy(alpha = 0.08f), card)) {
                        Column {
                            LinkRow(Lucide.Sparkles, "Highlights", "What's new in ${version.substringBefore("-").split('.').take(2).joinToString(".")}") { highlights = true }
                            Box(Modifier.padding(start = 66.dp).fillMaxWidth().height(1.dp).background(c.textPrimary.copy(alpha = 0.08f)))
                            LinkRow(Lucide.ReceiptText, "Release notes", "Every change, on GitHub") { open(notesUrl) }
                        }
                    }
                }

                Text(
                    if (com.leftovers.app.util.SelfUpdate.installer != null) "New versions come straight from GitHub. Android checks each one is signed like the Leftovers you have before it installs it."
                    else if (com.leftovers.app.util.UpdateCheck.fromFdroid(LocalContext.current)) "New versions reach GitHub a few days before F-Droid. Download one there and it installs over this one, keeping your data; F-Droid carries on updating it as before."
                    else "New versions are on GitHub. F-Droid and Obtainium update Leftovers for you too.",
                    style = MaterialTheme.typography.bodySmall, color = c.textTertiary, modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            }
            }
            }
        }
        }
    }
    if (highlights) HighlightsScreen { highlights = false }
}

/** How long ago [time] was, in a few words: "Just now", "12 min ago", "3 h ago", or the day. */
private fun agoText(time: Long): String {
    val minutes = (System.currentTimeMillis() - time) / 60_000
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 24 * 60 -> "${minutes / 60} h ago"
        else -> java.time.Instant.ofEpochMilli(time).atZone(java.time.ZoneId.systemDefault())
            .format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.getDefault()))
    }
}

/** A small label over a figure, in capitals spaced out, as on a statement. */
@Composable
private fun Caption(text: String, modifier: Modifier = Modifier) = Text(
    text.uppercase(),
    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
    color = LocalAppColors.current.textTertiary,
    modifier = modifier,
)

/** How things stand, after a dot in its colour; the dot breathes while a check is going. */
@Composable
private fun StatusLine(text: String, color: Color, pulsing: Boolean) {
    val c = LocalAppColors.current
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "status")
    val alpha by pulse.animateFloat(
        initialValue = 1f, targetValue = if (pulsing) 0.25f else 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween<Float>(700), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "dot",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(color.copy(alpha = color.alpha * alpha)))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
    }
}

/**
 * The page's ground: a contour map, thin lines of equal height as on a survey sheet, with every fifth one drawn
 * heavier in the colour of how things stand. Drawn from a fixed landscape, so it's the same every time; it doesn't move.
 */
@Composable
private fun LedgerGrid(tint: () -> Color, modifier: Modifier) {
    val c = LocalAppColors.current
    val strength = if (c.isDark) 1f else 0.7f
    val density = androidx.compose.ui.platform.LocalDensity.current
    // The map's lines are worked out once, away from the screen's thread, and fade in when ready: thousands of
    // little segments, too many to find while the page opens.
    var area by remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val lines by androidx.compose.runtime.produceState<Pair<androidx.compose.ui.graphics.Path, androidx.compose.ui.graphics.Path>?>(null, area) {
        if (area.width > 0 && area.height > 0) {
            val cell = with(density) { 9.dp.toPx() }
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { contours(area.width.toFloat(), area.height.toFloat(), cell, 30) }
        }
    }
    val shown by androidx.compose.animation.core.animateFloatAsState(if (lines != null) 1f else 0f, androidx.compose.animation.core.tween(500), label = "lines")
    androidx.compose.foundation.layout.Box(
        modifier.onSizeChanged { area = it }.drawWithCache {
            val l = lines
            // Drawn once into layers; after that each frame only places them, and the colour is a filter on top, so
            // the page's colour fading in doesn't draw every line again.
            val minorLayer = obtainGraphicsLayer()
            val majorLayer = obtainGraphicsLayer()
            if (l != null) {
                val thin = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8.dp.toPx())
                val thick = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
                minorLayer.record { drawPath(l.first, c.textPrimary.copy(alpha = 0.075f * strength), style = thin) }
                majorLayer.record { drawPath(l.second, Color.White, style = thick) }
            }
            onDrawBehind {
                val t = tint()
                drawRect(c.background)
                // A wash of the tint from the top, behind the number, and a quieter one of the app's own light at the bottom.
                drawRect(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(t.copy(alpha = 0.24f * strength), t.copy(alpha = 0.07f * strength), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.2f, size.height * 0.08f),
                        radius = size.width * 1.15f,
                    ),
                )
                drawRect(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(c.auroraB.copy(alpha = 0.14f * strength), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.9f, size.height * 1.02f),
                        radius = size.width * 0.95f,
                    ),
                )
                if (l != null) {
                    minorLayer.alpha = shown
                    drawLayer(minorLayer)
                    majorLayer.alpha = shown
                    majorLayer.colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(t.copy(alpha = 0.30f * strength), androidx.compose.ui.graphics.BlendMode.SrcIn)
                    drawLayer(majorLayer)
                }
            }
        },
    )
}

/** The height of the made-up land at ([x], [y]): a few long ridges with smaller hills on them. */
private fun land(x: Float, y: Float): Float {
    return sin(x * 0.9f + 1.3f * sin(y * 0.55f)) * cos(y * 0.62f + 0.8f * sin(x * 0.7f)) +
        0.55f * sin((x + y) * 0.48f + 2.1f) +
        0.28f * cos(x * 1.9f - y * 1.3f) * sin(y * 1.1f + 0.5f) +
        0.12f * sin(x * 3.7f + y * 2.9f)
}

/**
 * The lines of equal height across a [w] by [h] area, found square by square ([cell] wide): [levels] heights, each
 * fifth one in the second path. Marching squares, with each crossing placed along the edge by how close it is.
 */
private fun contours(w: Float, h: Float, cell: Float, levels: Int): Pair<androidx.compose.ui.graphics.Path, androidx.compose.ui.graphics.Path> {
    val minor = androidx.compose.ui.graphics.Path()
    val major = androidx.compose.ui.graphics.Path()
    if (w <= 0f || h <= 0f) return minor to major
    val cols = (w / cell).toInt() + 2
    val rows = (h / cell).toInt() + 2
    val scale = 4.6f / w
    val v = Array(rows) { j -> FloatArray(cols) { i -> land(i * cell * scale, j * cell * scale) } }
    var lo = Float.MAX_VALUE
    var hi = -Float.MAX_VALUE
    v.forEach { row -> row.forEach { lo = minOf(lo, it); hi = maxOf(hi, it) } }
    val xs = FloatArray(4)
    val ys = FloatArray(4)
    for (l in 1 until levels) {
        val t = lo + (hi - lo) * l / levels
        val path = if (l % 5 == 0) major else minor
        for (j in 0 until rows - 1) for (i in 0 until cols - 1) {
            val a = v[j][i]; val b = v[j][i + 1]; val d = v[j + 1][i]; val e = v[j + 1][i + 1]
            val x0 = i * cell; val y0 = j * cell
            var n = 0
            if ((a > t) != (b > t)) { xs[n] = x0 + cell * (t - a) / (b - a); ys[n] = y0; n++ }
            if ((b > t) != (e > t)) { xs[n] = x0 + cell; ys[n] = y0 + cell * (t - b) / (e - b); n++ }
            if ((d > t) != (e > t)) { xs[n] = x0 + cell * (t - d) / (e - d); ys[n] = y0 + cell; n++ }
            if ((a > t) != (d > t)) { xs[n] = x0; ys[n] = y0 + cell * (t - a) / (d - a); n++ }
            if (n >= 2) { path.moveTo(xs[0], ys[0]); path.lineTo(xs[1], ys[1]) }
            if (n == 4) { path.moveTo(xs[2], ys[2]); path.lineTo(xs[3], ys[3]) }
        }
    }
    return minor to major
}

/** A slip's outline: rounded at the top, torn in small teeth along the bottom. */
private val TornSlip = androidx.compose.foundation.shape.GenericShape { size, _ ->
    val corner = size.width * 0.06f
    val tooth = size.width / 26f
    val depth = tooth * 0.55f
    moveTo(0f, corner)
    quadraticTo(0f, 0f, corner, 0f)
    lineTo(size.width - corner, 0f)
    quadraticTo(size.width, 0f, size.width, corner)
    lineTo(size.width, size.height - depth)
    var x = size.width
    var down = true
    while (x > 0f) {
        x = (x - tooth / 2).coerceAtLeast(0f)
        lineTo(x, if (down) size.height else size.height - depth)
        down = !down
    }
    close()
}

/** The new version as a torn-off slip: its number, its details on dotted lines, and the one thing to do. */
@Composable
private fun UpdateSlip(update: UpdateCheck.Release, note: String?, action: @Composable () -> Unit) {
    val c = LocalAppColors.current
    val dev = update.version.startsWith("Dev")
    val published = update.publishedAt.takeIf { it > 0 }?.let {
        java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())
            .format(java.time.format.DateTimeFormatter.ofPattern("d MMM, h:mm a", java.util.Locale.getDefault()))
    }
    Column(
        Modifier.fillMaxWidth()
            .clip(TornSlip)
            .background(c.textPrimary.copy(alpha = 0.07f))
            .border(1.dp, c.textPrimary.copy(alpha = 0.1f), TornSlip)
            .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 34.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Caption("New version")
        Text(
            if (dev) "Dev build" else update.version.substringBefore("-"),
            style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = (-1).sp), color = c.textPrimary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LeaderRow("Channel", if (dev) "Dev" else if ('-' in update.version) "Pre-release ${update.version.substringAfter("-")}" else "Release")
            published?.let { LeaderRow("Published", it) }
            LeaderRow("From", "GitHub")
        }
        Spacer(Modifier.height(2.dp))
        action()
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.warning) }
    }
}

/** A label and its value with a dotted line between, as a receipt lines them up. */
@Composable
private fun LeaderRow(label: String, value: String) {
    val c = LocalAppColors.current
    val dots = c.textPrimary.copy(alpha = 0.25f)
    Row(verticalAlignment = Alignment.Bottom) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        androidx.compose.foundation.Canvas(Modifier.weight(1f).padding(horizontal = 8.dp).height(14.dp)) {
            val y = size.height - 3.dp.toPx()
            drawLine(
                dots, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y),
                strokeWidth = 1.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(0.1f, 5.dp.toPx())),
            )
        }
        Text(value, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
    }
}

/** The slip's one button, in the accent; while downloading, the accent fills it from the left as far as it's got. */
@Composable
private fun FillButton(text: String, progress: Float?, onClick: () -> Unit) {
    val c = LocalAppColors.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    val shown by androidx.compose.animation.core.animateFloatAsState(progress ?: 1f, label = "fill")
    Box(
        Modifier.fillMaxWidth().height(54.dp)
            .then(if (progress == null) Modifier.pressable(onClick, pressedScale = 0.98f) else Modifier)
            .clip(shape)
            .background(if (progress == null) c.accent else c.accent.copy(alpha = 0.22f)),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (progress != null) Box(Modifier.fillMaxWidth(shown).height(54.dp).background(c.accent))
        Text(
            text, style = MaterialTheme.typography.titleSmall,
            color = c.onAccent, modifier = Modifier.align(Alignment.Center),
        )
    }
}

/** A row to go somewhere: its icon in a tile, a title and a line, and a chevron. */
@Composable
private fun LinkRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, line: String, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Row(
        Modifier.fillMaxWidth().pressable(onClick, pressedScale = 0.99f).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(11.dp)).background(c.textPrimary.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
            Text(line, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
    }
}
