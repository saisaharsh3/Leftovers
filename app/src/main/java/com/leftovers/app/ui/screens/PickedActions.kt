package com.leftovers.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.leftovers.app.ui.components.frosted
import androidx.compose.ui.graphics.graphicsLayer
import com.leftovers.app.data.Debt
import com.leftovers.app.data.totalOf
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leftovers.app.data.AccountRepository
import com.leftovers.app.data.AccountWithBalance
import com.leftovers.app.data.BagTotals
import com.leftovers.app.data.Category
import com.leftovers.app.data.PlanningRepository
import com.leftovers.app.data.Transaction
import com.leftovers.app.data.TransactionItem
import com.leftovers.app.data.TransactionRepository
import com.leftovers.app.data.TxType
import com.leftovers.app.data.allBags
import com.leftovers.app.data.bagTotals
import com.leftovers.app.ui.AppViewModelProvider
import com.leftovers.app.ui.components.Chip
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.util.friendlyLabel
import com.leftovers.app.ui.components.IconTile
import com.leftovers.app.ui.components.ListRow
import com.leftovers.app.ui.components.LocalUndo
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.RoundButton
import com.leftovers.app.ui.components.RowDivider
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.CategoryIcons
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.LocalMoney
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Entries picked by holding one (#102): which, by id; and money lent, borrowed or paid back, by its own id. */
class Picking {
    var ids by mutableStateOf(emptySet<Long>())
    var loans by mutableStateOf(emptySet<Long>())
    val active: Boolean get() = ids.isNotEmpty() || loans.isNotEmpty()
    fun toggle(id: Long) { ids = if (id in ids) ids - id else ids + id }
    fun toggleLoan(id: Long) { loans = if (id in loans) loans - id else loans + id }
    fun clear() { ids = emptySet(); loans = emptySet() }
}

@Composable
fun rememberPicking() = remember { Picking() }

/** What's picked, with a split bill's parts, which go along with it. */
internal fun pickedWithParts(shown: List<TransactionItem>, ids: Set<Long>): List<TransactionItem> =
    shown.filter { it.id in ids || it.splitOf in ids }

/** The rows that can be picked: a split bill's parts go with their bill, so only the bill is picked. */
internal fun pickableRows(shown: List<TransactionItem>): List<Long> {
    val ids = shown.map { it.id }.toSet()
    return shown.filter { it.splitOf == null || it.splitOf !in ids }.map { it.id }
}

/**
 * Which picked entries can go to another account: not ones still to be paid (they have no account yet), and not
 * ones in an account kept in another currency, whose amounts are in that currency.
 */
internal fun movableEntries(items: List<TransactionItem>, otherCurrencyAccounts: Set<Long>): List<TransactionItem> =
    items.filter { it.accountId != null && it.accountId !in otherCurrencyAccounts }

/** The kind all the picked entries are, to change their category; null when spending and income are mixed. */
internal fun sharedType(items: List<TransactionItem>): TxType? = items.map { it.type }.distinct().singleOrNull()

class PickedViewModel(
    private val repository: TransactionRepository,
    accountRepository: AccountRepository,
    private val planning: PlanningRepository,
) : ViewModel() {
    val categories: StateFlow<List<Category>> = repository.categories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val accounts: StateFlow<List<AccountWithBalance>> = accountRepository.accounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    /** The groups entries are in, the fullest first, with what's in each. */
    val groups: StateFlow<Map<String, BagTotals>> = repository.allTransactions
        .map { all -> all.allBags().associateWith { all.bagTotals(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val changes = PickedChanges(repository, planning)

    fun setGroup(ids: List<Long>, group: String?, was: Map<Long, String?>, done: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch { done(changes.setGroup(ids, group, was)) }
    }

    fun delete(items: List<TransactionItem>, loans: List<Debt>, done: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch { done(changes.delete(items, loans)) }
    }

    fun change(items: List<TransactionItem>, edit: (Transaction) -> Transaction, done: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch { done(changes.change(items, edit)) }
    }

    fun reopen(loans: List<Debt>, done: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch { done(changes.reopen(loans)) }
    }
}

/** What's done to picked entries, each returning how to undo it. */
class PickedChanges(private val repository: TransactionRepository, private val planning: PlanningRepository) {
    suspend fun setGroup(ids: List<Long>, group: String?, was: Map<Long, String?>): suspend () -> Unit {
        repository.setBag(ids, group)
        return { was.entries.groupBy({ it.value }, { it.key }).forEach { (g, back) -> repository.setBag(back, g) } }
    }

    /**
     * Deletes them, with what people owe for any split bill among them, and any money lent, borrowed or paid back
     * picked with them; Undo brings all of it back. Loans keep their photos until then, so Undo has them too.
     */
    suspend fun delete(items: List<TransactionItem>, loans: List<Debt> = emptyList()): suspend () -> Unit {
        val ids = items.map { it.id }.toSet()
        val owed = planning.debts.first().filter { it.splitOf in ids && !it.repayment }
        items.forEach { repository.deleteTransaction(it.toTransaction()) }
        owed.forEach { planning.deleteDebt(it) }
        loans.forEach { planning.forgetDebt(it) }
        return {
            items.forEach { repository.saveTransaction(it.toTransaction()) }
            owed.forEach { planning.saveDebt(it) }
            loans.forEach { planning.saveDebt(it) }
        }
    }

    /**
     * Settled, but not really paid back (#109): each settle-up they're from is open again, with the payment that
     * settled it taken back (see [PlanningRepository.reopen]). Undo settles them again.
     */
    suspend fun reopen(loans: List<Debt>): suspend () -> Unit {
        val undos = loans.filter { it.settled && it.settledOn != null }
            .distinctBy { it.person.trim().lowercase() to it.settledOn }
            .mapNotNull { planning.reopen(it) }
        return { undos.asReversed().forEach { it() } }
    }

    /** Changes each of them the same way; Undo puts them back as they were. */
    suspend fun change(items: List<TransactionItem>, edit: (Transaction) -> Transaction): suspend () -> Unit {
        val before = items.map { it.toTransaction() }
        before.forEach { repository.saveTransaction(edit(it)) }
        return { before.forEach { repository.saveTransaction(it) } }
    }
}

private enum class PickStep { MORE, CATEGORY, ACCOUNT, DATE }

/**
 * Everything for picked entries: the bar that rises over the tab bar, Group, Delete, Share, and More (category,
 * account, date, out of its group, pick all). [shown] is what's on screen, to find the picked entries in.
 */
@Composable
fun PickedActions(
    picking: Picking,
    shown: List<TransactionItem>,
    modifier: Modifier = Modifier,
    /** Money lent, borrowed or paid back on screen, which can be picked too: only Delete applies to it. */
    shownLoans: List<Debt> = emptyList(),
    /** Grouped: e.g. Activity opens the group. Undo then calls [onGroupUndone]. */
    onGrouped: (String) -> Unit = {},
    onGroupUndone: () -> Unit = {},
    viewModel: PickedViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val undo = LocalUndo.current
    val money = LocalMoney.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    var groupSheet by remember { mutableStateOf(false) }
    var step by remember { mutableStateOf<PickStep?>(null) }
    androidx.activity.compose.BackHandler(enabled = picking.active && step == null && !groupSheet) { picking.clear() }
    val items = remember(picking.ids, shown) { pickedWithParts(shown, picking.ids) }
    // Only what was picked itself: a split bill's parts keep their own categories.
    val rows = remember(picking.ids, shown) { shown.filter { it.id in picking.ids } }
    val loans = remember(picking.loans, shownLoans) { shownLoans.filter { it.id in picking.loans } }
    val n = rows.size
    val entries = if (n == 1) "1 entry" else "$n entries"

    fun finish() {
        picking.clear()
        step = null
        groupSheet = false
    }
    fun group(name: String?) {
        val was = items.associate { it.id to it.bag }
        val ids = picking.ids.toList()
        val said = if (name != null) "$entries grouped in $name" else "$entries taken out of their group"
        finish()
        if (name != null) onGrouped(name)
        viewModel.setGroup(ids, name, was) { restore ->
            undo.show(said, Lucide.Layers) { restore(); if (name != null) onGroupUndone() }
        }
    }
    fun change(what: String, targets: List<TransactionItem>, edit: (Transaction) -> Transaction) {
        finish()
        viewModel.change(targets, edit) { restore -> undo.show(what, Lucide.Check) { restore() } }
    }

    if (groupSheet) BagSheet(items, groups.keys.toList(), groups, onPut = { group(it) }, onDismiss = { groupSheet = false })
    val otherCurrency = accounts.filter { it.currency != null && it.currency != money.currency.currencyCode }.map { it.id }.toSet()
    when (step) {
        PickStep.MORE -> MoreSheet(
            rows = rows,
            items = items,
            accounts = accounts,
            canMove = accounts.count { it.id !in otherCurrency } > 1 && movableEntries(items, otherCurrency).isNotEmpty(),
            moreToPick = pickableRows(shown).size - n,
            onCategory = { step = PickStep.CATEGORY },
            onAccount = { step = PickStep.ACCOUNT },
            onDate = { step = PickStep.DATE },
            onGroup = { step = null; groupSheet = true },
            onUngroup = { group(null) },
            onPickAll = { picking.ids = pickableRows(shown).toSet(); step = null },
            onDismiss = { step = null },
        )
        PickStep.CATEGORY -> {
            val type = sharedType(rows)
            val choices = categories.filter { it.type == type && (!it.hidden || rows.any { r -> r.categoryId == it.id }) }
            var chosen by remember { mutableStateOf(rows.map { it.categoryId }.distinct().singleOrNull() ?: choices.firstOrNull()?.id) }
            val name = choices.firstOrNull { it.id == chosen }?.name
            PickSheet(
                title = "Category for $entries",
                note = "A split bill's parts keep their own.".takeIf { items.size > rows.size },
                button = name?.let { "Move to $it" } ?: "Move",
                enabled = chosen != null && rows.any { it.categoryId != chosen },
                onConfirm = { chosen?.let { id -> change("$entries moved to $name", rows) { it.copy(categoryId = id) } } },
                onDismiss = { step = null },
            ) {
                com.leftovers.app.ui.components.CategoryWheel(categoryChoices(choices), chosen, { chosen = it }, label = "Category")
            }
        }
        PickStep.ACCOUNT -> {
            val movable = movableEntries(items, otherCurrency)
            val choices = accounts.filter { it.id !in otherCurrency }
            var chosen by remember { mutableStateOf(movable.map { it.accountId }.distinct().singleOrNull()) }
            val name = choices.firstOrNull { it.id == chosen }?.name
            PickSheet(
                title = "Account for $entries",
                note = "Ones not paid yet, or in an account in another currency, stay where they are.".takeIf { movable.size < items.size },
                button = name?.let { "Move to $it" } ?: "Pick an account",
                enabled = chosen != null && movable.any { it.accountId != chosen },
                onConfirm = { chosen?.let { id -> change("$entries moved to $name", movable) { it.copy(accountId = id) } } },
                onDismiss = { step = null },
            ) {
                com.leftovers.app.ui.components.AccountCards(accountChoices(choices), chosen, { chosen = it })
            }
        }
        PickStep.DATE -> DayPickerDialog(
            initial = rows.firstOrNull()?.date ?: LocalDate.now(),
            title = "Date for $entries",
            onPick = { day -> change("$entries moved to ${day.friendlyLabel()}", items) { it.copy(epochDay = day.toEpochDay()) } },
            onDismiss = { step = null },
        )
        null -> Unit
    }
    val all = n + loans.size
    PickedBar(
        count = all,
        // Group, Share and More are for spending and income; a loan has no category or group.
        entries = n > 0,
        onGroup = { groupSheet = true },
        onDelete = {
            val gone = items
            val goneLoans = loans
            finish()
            viewModel.delete(gone, goneLoans) { restore -> undo.show(if (all == 1) "Entry deleted" else "$all entries deleted") { restore() } }
        },
        onShare = { com.leftovers.app.util.ShareEntries.open(context, items, money) },
        // Only money lent, borrowed or paid back, all of it settled: it can be opened again, if it wasn't really paid.
        onReopen = if (n == 0 && loans.isNotEmpty() && loans.all { it.settled && it.settledOn != null }) {
            {
                val picked = loans
                val who = picked.map { it.person.trim() }.distinctBy { it.lowercase() }
                finish()
                viewModel.reopen(picked) { restore -> undo.show(if (who.size == 1) "${who[0]} reopened" else "${who.size} reopened", Lucide.RotateCcw) { restore() } }
            }
        } else {
            null
        },
        onMore = { step = PickStep.MORE },
        onCancel = { picking.clear() },
        modifier = modifier,
    )
}

/** While entries are picked: how many (tap to stop), then Delete, Share, More and Group. Rises over the tab bar. */
@Composable
private fun PickedBar(count: Int, entries: Boolean, onGroup: () -> Unit, onDelete: () -> Unit, onShare: () -> Unit, onMore: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier, onReopen: (() -> Unit)? = null) {
    val c = LocalAppColors.current
    // The last count stays while the bar sinks away.
    var shown by remember { mutableStateOf(count) }
    if (count > 0) shown = count
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 400
    // The same liquid glass as the tab bar, bending the screen behind it. That's drawn with the tab bar, above the
    // screen it bends, so the bar goes there too (as pop-up cards do); elsewhere it's frosted over a solid tint.
    val layer = com.leftovers.app.ui.components.LocalPopupLayer.current
    val liquid = com.leftovers.app.ui.components.LocalScreenBackdrop.current
    val bar: @Composable (Modifier) -> Unit = { place -> AnimatedVisibility(
        count > 0,
        place.padding(start = 16.dp, end = 16.dp),
        enter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = 500f)) { it } + fadeIn(),
        exit = slideOutVertically(spring(stiffness = 600f)) { it } + fadeOut(),
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth().then(
                if (liquid != null) {
                    Modifier.drawBackdrop(
                        backdrop = liquid,
                        shape = { com.kyant.shapes.RoundedRectangle(32.dp) },
                        effects = {
                            vibrancy()
                            blur(6.dp.toPx())
                            lens(18.dp.toPx(), 36.dp.toPx(), chromaticAberration = true)
                        },
                        onDrawSurface = { drawRect(if (c.isDark) Color(0xFF0E0E13).copy(alpha = 0.28f) else Color.White.copy(alpha = 0.32f)) },
                    )
                } else {
                    Modifier
                        .shadow(18.dp, RoundedCornerShape(32.dp), ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(RoundedCornerShape(32.dp))
                        .frosted()
                        .background(c.background.copy(alpha = 0.9f))
                        .border(1.dp, c.borderTop, RoundedCornerShape(32.dp))
                },
            ),
        ) {
            Row(Modifier.padding(start = 10.dp, end = 8.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                // How many are picked; the cross stops picking.
                RoundButton(Lucide.X, "Stop picking", onCancel, size = 44.dp, tint = c.textSecondary)
                Column(Modifier.padding(start = 10.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    androidx.compose.animation.AnimatedContent(shown, label = "count") { n ->
                        Text("$n", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                    }
                    Text("picked", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                }
                BarAction(Lucide.Trash2, "Delete", onDelete, narrow, main = !entries && onReopen == null)
                if (onReopen != null) BarAction(Lucide.RotateCcw, "Reopen", onReopen, narrow, main = true)
                if (entries) {
                    BarAction(Lucide.Share2, "Share", onShare, narrow)
                    BarAction(Lucide.Ellipsis, "More", onMore, narrow)
                    BarAction(Lucide.Layers, "Group", onGroup, narrow, main = true)
                }
            }
        }
    } }
    if (layer != null && liquid != null) {
        val locals = androidx.compose.runtime.currentCompositionLocalContext
        val key = remember { Any() }
        androidx.compose.runtime.SideEffect {
            layer.show(key) {
                androidx.compose.runtime.CompositionLocalProvider(locals) {
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().navigationBarsPadding(), contentAlignment = Alignment.BottomCenter) {
                        // Just above the tab bar.
                        bar(Modifier.padding(bottom = 92.dp))
                    }
                }
            }
        }
        androidx.compose.runtime.DisposableEffect(key) { onDispose { layer.hide(key) } }
    } else {
        bar(modifier.padding(bottom = 104.dp))
    }
}

/** One action on the picked bar: its icon, and its name under it. The main one sits on the accent. */
@Composable
private fun BarAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, narrow: Boolean, main: Boolean = false) {
    val c = LocalAppColors.current
    Column(
        Modifier.width(if (narrow) 54.dp else 60.dp).clip(RoundedCornerShape(18.dp)).pressable(onClick, pressedScale = 0.9f).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(width = 48.dp, height = 36.dp).clip(RoundedCornerShape(18.dp)).background(if (main) c.accent else c.glassStrong),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = if (main) c.onAccent else c.textPrimary, modifier = Modifier.size(20.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (main) c.textPrimary else c.textSecondary, maxLines = 1)
    }
}

/**
 * More for picked entries: what they are, at the top, then a tile for each thing about them that can change, each
 * showing what it is now (their category, account, day, group). Pick all is beside the count.
 */
@Composable
private fun MoreSheet(
    rows: List<TransactionItem>,
    items: List<TransactionItem>,
    accounts: List<AccountWithBalance>,
    canMove: Boolean,
    moreToPick: Int,
    onCategory: () -> Unit,
    onAccount: () -> Unit,
    onDate: () -> Unit,
    onGroup: () -> Unit,
    onUngroup: () -> Unit,
    onPickAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val type = sharedType(rows)
    val spent = items.totalOf(TxType.EXPENSE)
    val received = items.totalOf(TxType.INCOME)
    GlassSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // What's picked: their icons fanned, how many, and what they come to.
            Row(verticalAlignment = Alignment.CenterVertically) {
                val icons = rows.distinctBy { it.categoryId }.take(4)
                androidx.compose.foundation.layout.Box(Modifier.width((40 + 24 * (icons.size - 1).coerceAtLeast(0)).dp).height(40.dp)) {
                    icons.forEachIndexed { i, it ->
                        // On a solid backing with the sheet's edge round it, so overlapping ones read as a stack.
                        androidx.compose.foundation.layout.Box(
                            Modifier.padding(start = (24 * i).dp).graphicsLayer { rotationZ = (i - (icons.size - 1) / 2f) * 7f }
                                .size(40.dp).clip(RoundedCornerShape(14.dp)).background(c.background).border(2.dp, c.background, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            com.leftovers.app.ui.components.CategoryIcon(it.categoryEmoji, it.categoryColor, size = 36.dp)
                        }
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (rows.size == 1) "1 picked" else "${rows.size} picked", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                    Text(
                        listOfNotNull(
                            spent.takeIf { it > 0 }?.let { "${money.format(it)} spent" },
                            received.takeIf { it > 0 }?.let { "+${money.format(it)} in" },
                        ).joinToString(" · ").ifEmpty { money.format(0) },
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
                if (moreToPick > 0) {
                    Text(
                        "Pick all ${rows.size + moreToPick}",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.accent,
                        modifier = Modifier.clip(RoundedCornerShape(50)).pressable(onPickAll).padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
            // Each thing that can change, as it is now.
            val shared = rows.map { it.categoryId }.distinct().singleOrNull()?.let { id -> rows.first { it.categoryId == id } }
            val accountIds = items.mapNotNull { it.accountId }.distinct()
            val account = accounts.firstOrNull { it.id == accountIds.singleOrNull() }
            val days = items.map { it.date }
            val first = days.minOrNull() ?: LocalDate.now()
            val last = days.maxOrNull() ?: first
            val groups = items.mapNotNull { it.bag }.distinct()
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PickTile(
                    label = "Category",
                    value = when {
                        type == null -> "Spending and income"
                        shared != null -> shared.categoryName
                        else -> "${rows.map { it.categoryId }.distinct().size} categories"
                    },
                    enabled = type != null,
                    tint = shared?.let { Color(it.categoryColor) } ?: c.textSecondary,
                    onClick = onCategory,
                    modifier = Modifier.weight(1f),
                ) {
                    if (shared != null) com.leftovers.app.ui.components.CategoryIcon(shared.categoryEmoji, shared.categoryColor, size = 40.dp)
                    else IconTile(Lucide.Tag, c.textSecondary, size = 40.dp)
                }
                PickTile(
                    label = "Account",
                    value = account?.name ?: if (accountIds.isEmpty()) "Not paid yet" else "${accountIds.size} accounts",
                    enabled = canMove,
                    tint = account?.let { Color(it.color) } ?: c.textSecondary,
                    onClick = onAccount,
                    modifier = Modifier.weight(1f),
                ) {
                    IconTile(account?.let { CategoryIcons[it.icon] } ?: Lucide.Wallet, account?.let { Color(it.color) } ?: c.textSecondary, size = 40.dp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PickTile(
                    label = "Date",
                    value = when {
                        first == last -> first.friendlyLabel()
                        first.month == last.month && first.year == last.year -> "${first.dayOfMonth} – ${last.dayOfMonth} ${last.format(java.time.format.DateTimeFormatter.ofPattern("MMM"))}"
                        else -> "${first.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))} – ${last.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))}"
                    },
                    enabled = true,
                    tint = c.accent,
                    onClick = onDate,
                    modifier = Modifier.weight(1f),
                ) { CalendarPage(last) }
                PickTile(
                    label = if (groups.isEmpty()) "Group" else "In ${groups.singleOrNull() ?: "${groups.size} groups"}",
                    value = if (groups.isEmpty()) "Put together" else "Take out",
                    enabled = true,
                    tint = c.accent,
                    onClick = if (groups.isEmpty()) onGroup else onUngroup,
                    modifier = Modifier.weight(1f),
                ) {
                    IconTile(Lucide.Layers, c.accent, size = 40.dp)
                }
            }
        }
    }
}

/** One thing about picked entries, as it is now, to tap and change. */
@Composable
private fun PickTile(label: String, value: String, enabled: Boolean, tint: Color, onClick: () -> Unit, modifier: Modifier = Modifier, art: @Composable () -> Unit) {
    val c = LocalAppColors.current
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(tint.copy(alpha = if (enabled) 0.16f else 0.05f), c.glass)))
            .border(1.dp, if (enabled) tint.copy(alpha = 0.28f) else c.borderBottom, RoundedCornerShape(24.dp))
            .then(if (enabled) Modifier.pressable(onClick, pressedScale = 0.96f) else Modifier)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        art()
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

/** A tear-off calendar page: the month on a coloured strip, the day under it. */
@Composable
private fun CalendarPage(day: LocalDate) {
    val c = LocalAppColors.current
    Column(
        Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(c.glassStrong).border(1.dp, c.borderBottom, RoundedCornerShape(11.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(13.dp).background(c.accent), contentAlignment = Alignment.Center) {
            Text(
                day.format(java.time.format.DateTimeFormatter.ofPattern("MMM")).uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = androidx.compose.ui.unit.TextUnit(8f, androidx.compose.ui.unit.TextUnitType.Sp), letterSpacing = androidx.compose.ui.unit.TextUnit(0.8f, androidx.compose.ui.unit.TextUnitType.Sp)),
                color = c.onAccent,
            )
        }
        Text("${day.dayOfMonth}", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
    }
}

/** A sheet to pick one thing for picked entries, a category or an account, and confirm it. */
@Composable
private fun PickSheet(title: String, note: String?, button: String, enabled: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit, picker: @Composable () -> Unit) {
    val c = LocalAppColors.current
    GlassSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
            }
            Column(Modifier.padding(horizontal = 20.dp)) { picker() }
            PrimaryButton(button, onConfirm, Modifier.fillMaxWidth().padding(horizontal = 20.dp), icon = Lucide.Check, enabled = enabled)
        }
    }
}
