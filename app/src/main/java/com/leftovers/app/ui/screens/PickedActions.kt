package com.leftovers.app.ui.screens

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

/** Entries picked by holding one (#102): which, by id. */
class Picking {
    var ids by mutableStateOf(emptySet<Long>())
    val active: Boolean get() = ids.isNotEmpty()
    fun toggle(id: Long) { ids = if (id in ids) ids - id else ids + id }
    fun clear() { ids = emptySet() }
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

    fun delete(items: List<TransactionItem>, done: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch { done(changes.delete(items)) }
    }

    fun change(items: List<TransactionItem>, edit: (Transaction) -> Transaction, done: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch { done(changes.change(items, edit)) }
    }
}

/** What's done to picked entries, each returning how to undo it. */
class PickedChanges(private val repository: TransactionRepository, private val planning: PlanningRepository) {
    suspend fun setGroup(ids: List<Long>, group: String?, was: Map<Long, String?>): suspend () -> Unit {
        repository.setBag(ids, group)
        return { was.entries.groupBy({ it.value }, { it.key }).forEach { (g, back) -> repository.setBag(back, g) } }
    }

    /** Deletes them, with what people owe for any split bill among them; Undo brings all of it back. */
    suspend fun delete(items: List<TransactionItem>): suspend () -> Unit {
        val ids = items.map { it.id }.toSet()
        val owed = planning.debts.first().filter { it.splitOf in ids && !it.repayment }
        items.forEach { repository.deleteTransaction(it.toTransaction()) }
        owed.forEach { planning.deleteDebt(it) }
        return {
            items.forEach { repository.saveTransaction(it.toTransaction()) }
            owed.forEach { planning.saveDebt(it) }
        }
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
            count = n,
            type = sharedType(rows),
            canMove = accounts.count { it.id !in otherCurrency } > 1 && movableEntries(items, otherCurrency).isNotEmpty(),
            grouped = items.any { it.bag != null },
            moreToPick = pickableRows(shown).size - n,
            onCategory = { step = PickStep.CATEGORY },
            onAccount = { step = PickStep.ACCOUNT },
            onDate = { step = PickStep.DATE },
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
    PickedBar(
        count = n,
        onGroup = { groupSheet = true },
        onDelete = {
            val gone = items
            finish()
            viewModel.delete(gone) { restore -> undo.show(if (n == 1) "Entry deleted" else "$n entries deleted") { restore() } }
        },
        onShare = { com.leftovers.app.util.ShareEntries.open(context, items, money) },
        onMore = { step = PickStep.MORE },
        onCancel = { picking.clear() },
        modifier = modifier,
    )
}

/** While entries are picked: how many (tap to stop), then Delete, Share, More and Group. Rises over the tab bar. */
@Composable
private fun PickedBar(count: Int, onGroup: () -> Unit, onDelete: () -> Unit, onShare: () -> Unit, onMore: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    // The last count stays while the bar sinks away.
    var shown by remember { mutableStateOf(count) }
    if (count > 0) shown = count
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 400
    val round = if (narrow) 40.dp else 44.dp
    AnimatedVisibility(
        count > 0,
        modifier.padding(start = 16.dp, end = 16.dp, bottom = 104.dp),
        enter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = 500f)) { it } + fadeIn(),
        exit = slideOutVertically(spring(stiffness = 600f)) { it } + fadeOut(),
    ) {
        Glass(Modifier.fillMaxWidth(), strong = true, shape = RoundedCornerShape(32.dp)) {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (narrow) 4.dp else 6.dp)) {
                // How many are picked, and a tap to stop picking.
                Row(
                    Modifier.pressable(onCancel).padding(start = 10.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Lucide.X, contentDescription = "Stop picking", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    androidx.compose.animation.AnimatedContent(shown, label = "count") { n ->
                        Text("$n", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    }
                }
                Spacer(Modifier.weight(1f))
                RoundButton(Lucide.Trash2, "Delete", onDelete, size = round)
                RoundButton(Lucide.Share2, "Share", onShare, size = round)
                RoundButton(Lucide.Ellipsis, "More", onMore, size = round)
                PrimaryButton("Group", onGroup, Modifier.widthIn(min = if (narrow) 96.dp else 108.dp), icon = Lucide.Layers)
            }
        }
    }
}

/** More for picked entries: their category, account or date, out of their group, or pick everything shown. */
@Composable
private fun MoreSheet(
    count: Int,
    type: TxType?,
    canMove: Boolean,
    grouped: Boolean,
    moreToPick: Int,
    onCategory: () -> Unit,
    onAccount: () -> Unit,
    onDate: () -> Unit,
    onUngroup: () -> Unit,
    onPickAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalAppColors.current
    GlassSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (count == 1) "1 picked" else "$count picked", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            Glass(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column {
                    val rows = buildList<@Composable () -> Unit> {
                        add {
                            ListRow(
                                "Change the category",
                                subtitle = if (type == null) "Pick only spending, or only income" else null,
                                leading = { IconTile(Lucide.Tag, if (type == null) c.textTertiary else c.accent, size = 38.dp) },
                                onClick = if (type == null) null else onCategory,
                            )
                        }
                        if (canMove) add { ListRow("Move to another account", leading = { IconTile(Lucide.Wallet, c.accent, size = 38.dp) }, onClick = onAccount) }
                        add { ListRow("Change the date", leading = { IconTile(Lucide.Calendar, c.accent, size = 38.dp) }, onClick = onDate) }
                        if (grouped) add { ListRow("Take out of their group", leading = { IconTile(Lucide.Layers, c.accent, size = 38.dp) }, onClick = onUngroup) }
                        if (moreToPick > 0) add { ListRow("Pick all shown", subtitle = "$moreToPick more", leading = { IconTile(Lucide.ListChecks, c.accent, size = 38.dp) }, onClick = onPickAll) }
                    }
                    rows.forEachIndexed { i, row ->
                        if (i > 0) RowDivider(inset = 68.dp)
                        row()
                    }
                }
            }
        }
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
