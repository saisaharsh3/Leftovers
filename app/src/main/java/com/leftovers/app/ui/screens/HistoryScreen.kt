package com.leftovers.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.leftovers.app.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import com.leftovers.app.ui.components.glassBorder
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import com.leftovers.app.data.AccountRepository
import com.leftovers.app.data.PlanningRepository
import com.leftovers.app.data.allTags
import com.leftovers.app.data.cameIn
import com.leftovers.app.data.moves
import com.leftovers.app.data.movedTitle
import com.leftovers.app.data.allBags
import com.leftovers.app.data.bagTotals
import com.leftovers.app.data.allows
import com.leftovers.app.data.toggled
import com.leftovers.app.data.hashtags
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.SecondaryButton
import com.leftovers.app.ui.icons.CategoryIcons
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leftovers.app.data.TransactionItem
import com.leftovers.app.data.TransactionRepository
import com.leftovers.app.data.TxType
import com.leftovers.app.data.totalOf
import com.leftovers.app.ui.AppViewModelProvider
import com.leftovers.app.ui.components.Chip
import com.leftovers.app.ui.components.DockClearance
import com.leftovers.app.ui.components.EmptyState
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.glassSurface
import com.leftovers.app.ui.components.GlassScreen
import com.leftovers.app.ui.components.MonthSwitcher
import com.leftovers.app.ui.components.RollingText
import com.leftovers.app.ui.components.RoundButton
import com.leftovers.app.ui.components.RowDivider
import com.leftovers.app.ui.components.SegmentedToggle
import com.leftovers.app.ui.components.appear
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.AmountInput
import com.leftovers.app.util.LocalMoney
import com.leftovers.app.util.friendlyLabel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

/**
 * Whether [item] is found by a search: every word in [query] is somewhere in its note, category or account
 * ([accountName]), in any order. A word that's a number, "430" or "1,250.50", also finds entries of that amount.
 */
internal fun searchMatches(item: TransactionItem, query: String, accountName: String?): Boolean =
    query.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }.all { word ->
        val amount = AmountInput.toMinor(word.replace(",", ""))
        item.note.contains(word, ignoreCase = true) ||
            item.details.contains(word, ignoreCase = true) ||
            item.categoryName.contains(word, ignoreCase = true) ||
            accountName?.contains(word, ignoreCase = true) == true ||
            (amount != null && item.amountMinor == amount)
    }

enum class TypeFilter(val label: String, @StringRes val labelRes: Int) {
    ALL("All", R.string.common_all),
    EXPENSE("Spent", R.string.hist_filter_spent),
    INCOME("Income", R.string.hist_filter_income),
}

/** A day's entries; with [label], one list in another order (by amount) instead of a day. */
data class DayGroup(
    val date: LocalDate, val items: List<TransactionItem>, val label: String? = null, val transfers: List<TransferLine> = emptyList(),
    /** Money lent, borrowed or paid back that day: like transfers, never spending or income. */
    val loans: List<com.leftovers.app.data.Debt> = emptyList(),
    /** Corrections to a balance that day (#104): they move a balance, and are in no total either. */
    val corrections: List<com.leftovers.app.data.BalanceCorrection> = emptyList(),
)

/** Entries drawn at a time in Activity's list. */
private const val ACTIVITY_PAGE = 100

/**
 * The days holding the first [limit] entries and transfers, whole days at a time; [groups] itself when that's all of
 * them. One long list (by amount) is cut at [limit], keeping a split bill's parts with it.
 */
internal fun firstEntries(groups: List<DayGroup>, limit: Int): List<DayGroup> {
    var count = 0
    val kept = ArrayList<DayGroup>()
    for (g in groups) {
        if (count >= limit) break
        val room = limit - count
        val size = g.items.size + g.transfers.size + g.loans.size + g.corrections.size
        if (size <= room || groups.size > 1) {
            kept += g
            count += size
        } else {
            val items = g.items.take(room).toMutableList()
            val ids = items.map { it.id }.toMutableSet()
            for (t in g.items.drop(room)) {
                if (t.splitOf == null || t.splitOf !in ids) break
                items += t
                ids += t.id
            }
            kept += g.copy(items = items)
            count = limit
        }
    }
    return if (kept.size == groups.size && kept.lastOrNull() === groups.lastOrNull()) groups else kept
}

/** Money moved between two of your accounts that day; [sign] is −1 or +1 for the account Activity is showing, else 0. */
data class TransferLine(val transfer: com.leftovers.app.data.Transfer, val from: String, val to: String, val sign: Int)

/** Narrows the list to one account, one category and/or one #tag. A tag looks across all months. */
/** [allTime]: every entry instead of one month's (#29); it isn't a filter, so it doesn't make the list "filtered". */
data class ActivityFilters(
    /** The accounts shown; none picked shows every account. */
    val accountIds: Set<Long> = emptySet(),
    /** The categories shown; none picked shows every category. */
    val categoryIds: Set<Long> = emptySet(),
    val tag: String? = null,
    val allTime: Boolean = false,
    val sort: ActivitySort = ActivitySort.NEWEST,
    /** Only the entries in this bag (#102), from any month. */
    val bag: String? = null,
) {
    /** One tag or bag: entries from every month, kept together. */
    val grouped get() = tag != null || bag != null
    /** Some entries are left out; a different order alone leaves everything in. */
    val narrows get() = accountIds.isNotEmpty() || categoryIds.isNotEmpty() || grouped
    /** Anything to show as a removable chip. */
    val active get() = narrows || sort != ActivitySort.NEWEST
}

/** The order entries are listed in: by day, newest first, or by amount. */
enum class ActivitySort(val label: String, @StringRes val labelRes: Int) {
    NEWEST("Newest", R.string.hist_sort_newest),
    HIGHEST("Highest", R.string.hist_sort_highest),
    LOWEST("Lowest", R.string.hist_sort_lowest),
}

/** How another screen asks Activity to open: which tab, and optionally one account. */
data class ActivityRequest(val filter: TypeFilter, val accountId: Long? = null, val tag: String? = null, val bag: String? = null)


data class FilterOption(val id: Long, val name: String, val icon: String, val color: Long)

data class HistoryUiState(
    val month: YearMonth = YearMonth.now(),
    /** The day months start on: the budget's (#96), or the 1st. */
    val startDay: Int = 1,
    val filter: TypeFilter = TypeFilter.ALL,
    val query: String = "",
    /** The filters read from the search ("over ₹500 · last month"), to show what was understood; null without any. */
    val search: com.leftovers.app.util.SearchQuery? = null,
    val groups: List<DayGroup> = emptyList(),
    /** Every entry of the month regardless of filter, for the calendar. */
    val monthItems: List<TransactionItem> = emptyList(),
    val income: Long = 0,
    val expense: Long = 0,
    val count: Int = 0,
    val filters: ActivityFilters = ActivityFilters(),
    val accounts: List<FilterOption> = emptyList(),
    val categories: List<FilterOption> = emptyList(),
    val tags: List<String> = emptyList(),
    /** The bags entries are in (#102), the fullest first. */
    val bags: List<String> = emptyList(),
    /** What's in each bag, from every month. */
    val bagTotals: Map<String, com.leftovers.app.data.BagTotals> = emptyMap(),
    /** Splits as one bill with their parts under them; off, every entry on its own. */
    val oneBill: Boolean = true,
    /** What people owe for bills split with them, by the entry (your share) each came from. */
    val shares: Map<Long, List<com.leftovers.app.data.Debt>> = emptyMap(),
    /** Entries not paid yet, by the entry: who's still to be paid, or still to pay. */
    val unpaid: Map<Long, com.leftovers.app.data.Debt> = emptyMap(),
    /** False until the entries have been read, for the first moment after Activity opens. */
    val loaded: Boolean = false,
)

class HistoryViewModel(
    private val repository: TransactionRepository,
    private val accountRepository: AccountRepository,
    planning: PlanningRepository,
    private val settingsRepository: com.leftovers.app.data.SettingsRepository,
) : ViewModel() {
    private val settings = settingsRepository
    private val month = MutableStateFlow(YearMonth.now())
    private val filter = MutableStateFlow(TypeFilter.ALL)
    private val query = MutableStateFlow("")
    private val filters = MutableStateFlow(ActivityFilters())

    init {
        // By month or All time: as it was last left, however long ago (#41).
        viewModelScope.launch {
            filters.value = filters.value.copy(allTime = settings.settings.first().activityAllTime)
        }
        // Activity shows the account Home is showing, however it's opened; all accounts on Home shows them all.
        // It can still be cleared here, until Home switches account again.
        viewModelScope.launch {
            settings.settings.map { it.homeAccountId }.distinctUntilChanged().collect { id ->
                filters.value = filters.value.copy(accountIds = setOfNotNull(id))
            }
        }
    }

    val state: StateFlow<HistoryUiState> =
        combine(
            combine(
                repository.allTransactions, accountRepository.accounts,
                settings.settings.map { it.splitsAsOneBill to com.leftovers.app.data.BudgetMonths.startDayOf(it.plan) }.distinctUntilChanged(),
                planning.debts, combine(accountRepository.transfers, accountRepository.corrections) { t, k -> t to k },
            ) { a, b, c, d, e -> Books(a, b, c.first, d, e.first, c.second, e.second) },
            month, filter, query, filters,
        ) { (all, accountList, oneBill, debts, transfers, sd, corrections), asked, f, q, fl ->
            // Months run from the budget's start day (#96); before it, "this month" is still last month's.
            val m = minOf(asked, com.leftovers.app.data.BudgetMonths.of(LocalDate.now(), sd))
            val monthItems = all.filter { com.leftovers.app.data.BudgetMonths.of(it.date, sd) == m }
            // "food >500 last month": amounts and dates are filters, the words are searched for as before.
            val parsed = com.leftovers.app.util.SearchQuery.parse(q)
            val text = parsed.words.joinToString(" ")
            fun inGroup(it: TransactionItem) = (fl.tag == null || fl.tag in hashtags(it.note)) && (fl.bag == null || it.bag == fl.bag)
            val scoped = if (q.isNotBlank()) {
                val accountNames = accountList.associate { it.id to it.name }
                all.filter { searchMatches(it, text, accountNames[it.accountId]) && parsed.allows(it.amountMinor, it.date) && inGroup(it) }
            } else if (fl.grouped) {
                all.filter(::inGroup)
            } else if (fl.allTime) {
                all
            } else {
                monthItems
            }
            val narrowed = scoped.filter {
                fl.accountIds.allows(it.accountId) && fl.categoryIds.allows(it.categoryId)
            }
            val filtered = when (f) {
                TypeFilter.ALL -> narrowed
                TypeFilter.EXPENSE -> narrowed.filter { it.type == TxType.EXPENSE }
                TypeFilter.INCOME -> narrowed.filter { it.type == TxType.INCOME }
            }
            // Transfers between your own accounts, on their day (#55): not spending or income, so only in the full
            // list by day, never in the totals; filtered to an account, the ones in or out of it.
            val names = accountList.associate { it.id to it.name }
            val words = parsed.words
            val moved = if (fl.sort != ActivitySort.NEWEST || f != TypeFilter.ALL || fl.categoryIds.isNotEmpty() || fl.grouped) emptyList()
            else transfers.asSequence()
                .filter { if (q.isNotBlank() || fl.allTime) true else com.leftovers.app.data.BudgetMonths.of(LocalDate.ofEpochDay(it.epochDay), sd) == m }
                .filter { fl.accountIds.isEmpty() || it.fromAccountId in fl.accountIds || it.toAccountId in fl.accountIds }
                .map { t ->
                    TransferLine(
                        t, names[t.fromAccountId] ?: "?", names[t.toAccountId] ?: "?",
                        com.leftovers.app.data.transferDirection(fl.accountIds, t.fromAccountId, t.toAccountId),
                    )
                }
                .filter { line -> words.all { w -> "transfer transferencia ${line.from} ${line.to} ${line.transfer.note}".lowercase().contains(w) } }
                .filter { line -> q.isBlank() || parsed.allows(line.transfer.amountMinor, LocalDate.ofEpochDay(line.transfer.epochDay)) }
                .sortedByDescending { it.transfer.createdAt }
                .toList()
            // Money lent, borrowed or paid back, on its day, the same way: shown, but in no total.
            val lent = if (fl.sort != ActivitySort.NEWEST || f != TypeFilter.ALL || fl.categoryIds.isNotEmpty() || fl.grouped) emptyList()
            else debts.moves()
                .filter { if (q.isNotBlank() || fl.allTime) true else com.leftovers.app.data.BudgetMonths.of(LocalDate.ofEpochDay(it.epochDay), sd) == m }
                .filter { fl.accountIds.isEmpty() || it.accountId in fl.accountIds }
                .filter { d -> words.all { w -> "money owed lent borrowed paid back deuda deudas prestado pedido devuelto ${d.movedTitle} ${d.note}".lowercase().contains(w) } }
                .filter { d -> q.isBlank() || parsed.allows(kotlin.math.abs(d.amountMinor), LocalDate.ofEpochDay(d.epochDay)) }
            // Corrections to a balance (#104), on their day, the same way.
            val fixed = if (fl.sort != ActivitySort.NEWEST || f != TypeFilter.ALL || fl.categoryIds.isNotEmpty() || fl.grouped) emptyList()
            else corrections
                .filter { if (q.isNotBlank() || fl.allTime) true else com.leftovers.app.data.BudgetMonths.of(LocalDate.ofEpochDay(it.epochDay), sd) == m }
                .filter { fl.accountIds.isEmpty() || it.accountId in fl.accountIds }
                .filter { k -> words.all { w -> "correction corrected balance corrección correccion ajuste saldo ${names[k.accountId].orEmpty()} ${k.note}".lowercase().contains(w) } }
                .filter { k -> q.isBlank() || parsed.allows(kotlin.math.abs(k.amountMinor), LocalDate.ofEpochDay(k.epochDay)) }
            HistoryUiState(
                month = m,
                startDay = sd,
                filter = f,
                query = q,
                search = parsed.takeIf { it.hasFilters },
                groups = if (fl.sort == ActivitySort.NEWEST) {
                    val byDay = filtered.groupBy { it.epochDay }
                    val movedByDay = moved.groupBy { it.transfer.epochDay }
                    val lentByDay = lent.groupBy { it.epochDay }
                    val fixedByDay = fixed.groupBy { it.epochDay }
                    (byDay.keys + movedByDay.keys + lentByDay.keys + fixedByDay.keys).distinct().sortedDescending().map { day ->
                        DayGroup(LocalDate.ofEpochDay(day), byDay[day].orEmpty(), transfers = movedByDay[day].orEmpty(), loans = lentByDay[day].orEmpty(), corrections = fixedByDay[day].orEmpty())
                    }
                } else {
                    // By amount: one list. A split bill counts as its whole amount and keeps its parts under it.
                    val ids = filtered.map { it.id }.toSet()
                    // A bill split with people counts as what you paid in all.
                    val owedFor = debts.filter { it.splitOf != null && !it.repayment && !it.unpaid }.groupBy { it.splitOf!! }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
                    val bills = if (!oneBill) filtered.map { listOf(it) }
                    else filtered.filter { it.splitOf == null || it.splitOf !in ids }
                        .map { main -> listOf(main) + filtered.filter { it.splitOf == main.id } }
                    fun whole(b: List<TransactionItem>) = b.sumOf { it.amountMinor } + if (oneBill) owedFor[b.first().id] ?: 0L else 0L
                    val sorted = if (fl.sort == ActivitySort.HIGHEST) bills.sortedByDescending(::whole) else bills.sortedBy(::whole)
                    if (sorted.isEmpty()) emptyList()
                    else listOf(DayGroup(sorted.first().first().date, sorted.flatten(), if (fl.sort == ActivitySort.HIGHEST) "Highest first" else "Lowest first"))
                },
                monthItems = monthItems,
                income = filtered.totalOf(TxType.INCOME),
                expense = filtered.totalOf(TxType.EXPENSE),
                count = filtered.size,
                filters = fl,
                accounts = if (accountList.size > 1) accountList.map { FilterOption(it.id, it.name, it.icon, it.color) } else emptyList(),
                categories = all.distinctBy { it.categoryId }.sortedBy { it.categoryName }
                    .map { FilterOption(it.categoryId, it.categoryName, it.categoryEmoji, it.categoryColor) },
                tags = all.allTags(),
                bags = all.allBags(),
                bagTotals = all.allBags().associateWith { all.bagTotals(it) },
                oneBill = oneBill,
                shares = debts.filter { it.splitOf != null && !it.repayment && !it.unpaid }.groupBy { it.splitOf!! },
                unpaid = debts.filter { it.unpaid && !it.settled && it.splitOf != null }.associateBy { it.splitOf!! },
                loaded = true,
            )
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun setMonth(value: YearMonth) { month.value = value }
    fun setFilter(value: TypeFilter) { filter.value = value }
    fun setQuery(value: String) { query.value = value }
    private val rates: StateFlow<Map<String, String>> =
        settings.settings.map { it.foreignRates }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** The accounts as they are, for corrections shown in their own currency. */
    val fullAccounts: StateFlow<List<com.leftovers.app.data.AccountWithBalance>> =
        accountRepository.accounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), accountRepository.lastAccounts)

    /** The rate an account in [code] is counted at, for a correction changed in it. */
    fun rateFor(code: String): String? = rates.value[code]

    fun saveCorrection(k: com.leftovers.app.data.BalanceCorrection) {
        viewModelScope.launch { accountRepository.saveCorrection(k) }
    }

    fun deleteCorrection(k: com.leftovers.app.data.BalanceCorrection) {
        viewModelScope.launch { accountRepository.deleteCorrection(k) }
    }

    /** Renames the group being looked at (#102) and keeps looking at it; [done] gets the Undo. */
    fun renameGroup(from: String, to: String, done: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val undo = repository.renameBag(from, to)
            filters.value = filters.value.copy(bag = to)
            done {
                undo()
                filters.value = filters.value.copy(bag = from)
            }
        }
    }

    fun setFilters(value: ActivityFilters) {
        if (value.allTime != filters.value.allTime) viewModelScope.launch { settingsRepository.setActivityAllTime(value.allTime) }
        filters.value = value
    }

    fun delete(item: TransactionItem) {
        viewModelScope.launch { repository.deleteTransaction(item.toTransaction()) }
    }

    /** Puts a deleted entry back. Runs outside this screen, so Undo works after switching tabs. */
    suspend fun restore(item: TransactionItem) = repository.saveTransaction(item.toTransaction())
}

private enum class ActivityView { LIST, CALENDAR }

@Composable
fun HistoryScreen(
    onOpenTransaction: (Long) -> Unit,
    /** A transfer, opened on the Transfer page to change or delete it. */
    onEditTransfer: (Long) -> Unit = {},
    onAddForDay: (LocalDate) -> Unit,
    onOpenSubscriptions: (income: Boolean) -> Unit = {},
    /** Money owed, where a loan is changed or settled. */
    onOpenDebts: () -> Unit = {},
    /** Opens on this month with this filter (e.g. from Home's Spent or Income); null when not asked. */
    requestedFilter: ActivityRequest? = null,
    onRequestHandled: () -> Unit = {},
    viewModel: HistoryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val res = LocalResources.current
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    // What's typed lives here, so every key lands in the field at once; the list follows it.
    var typed by rememberSaveable { mutableStateOf("") }
    fun search(text: String) {
        typed = text
        viewModel.setQuery(text)
    }
    var mode by rememberSaveable { mutableStateOf(ActivityView.LIST) }
    // A long list is drawn a page at a time: the first [ACTIVITY_PAGE] entries, and more as the end comes near, so
    // All time scrolls smoothly however many there are. The totals and Share still count every entry.
    var limit by rememberSaveable(state.filters, state.month, state.filter, state.query) { mutableStateOf(ACTIVITY_PAGE) }
    val paged = remember(state.groups, limit) { firstEntries(state.groups, limit) }
    var selectedDay by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var filterSheet by rememberSaveable { mutableStateOf(false) }
    // Tapping an entry opens a card about it; Edit there opens the full editor.
    val peek = rememberTransactionPeek()
    TransactionPeekCard(peek, onEdit = onOpenTransaction, onEditTransfer = onEditTransfer, onOpenBag = { bag ->
        mode = ActivityView.LIST
        viewModel.setFilters(state.filters.copy(bag = bag))
    })
    // Holding an entry picks it; then a tap picks more, to group, delete or change them together (#102).
    val picking = rememberPicking()
    // The group being looked at, to rename (#102).
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    renaming?.let { group ->
        val undo = com.leftovers.app.ui.components.LocalUndo.current
        RenameGroupSheet(group, state.bags, state.bagTotals, onDismiss = { renaming = null }, onRename = { to ->
            renaming = null
            viewModel.renameGroup(group, to) { back -> undo.show(res.getString(R.string.hist_group_renamed, group, to), Lucide.Pencil, back) }
        })
    }
    // A correction to a balance, opened to change or delete (#104).
    var correctionOpen by remember { mutableStateOf<com.leftovers.app.data.BalanceCorrection?>(null) }
    val fullAccounts by viewModel.fullAccounts.collectAsStateWithLifecycle()
    correctionOpen?.let { k ->
        val undo = com.leftovers.app.ui.components.LocalUndo.current
        val account = fullAccounts.firstOrNull { it.id == k.accountId }
        val app = LocalMoney.current
        val correctionDeletedMsg = stringResource(R.string.hist_correction_deleted)
        CorrectionEditor(
            k, account?.name ?: stringResource(R.string.common_account),
            money = account?.currency?.let { com.leftovers.app.util.Money(it, app.exact) } ?: app,
            rate = account?.currency?.let { viewModel.rateFor(it) },
            onDismiss = { correctionOpen = null },
            onSave = { viewModel.saveCorrection(it); correctionOpen = null },
            onDelete = {
                correctionOpen = null
                viewModel.deleteCorrection(k)
                undo.show(correctionDeletedMsg) { viewModel.saveCorrection(k) }
            },
        )
    }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(requestedFilter) {
        requestedFilter?.let {
            mode = ActivityView.LIST
            searchOpen = false
            search("")
            viewModel.setFilters(ActivityFilters(accountIds = setOfNotNull(it.accountId), tag = it.tag, bag = it.bag))
            viewModel.setMonth(com.leftovers.app.data.BudgetMonths.of(LocalDate.now(), state.startDay))
            viewModel.setFilter(it.filter)
            onRequestHandled()
        }
    }

    GlassScreen(
        title = stringResource(R.string.hist_title),
        onBack = null,
        actions = {
            RoundButton(
                if (mode == ActivityView.LIST) Lucide.Calendar else Lucide.ReceiptText,
                stringResource(if (mode == ActivityView.LIST) R.string.hist_cd_calendar_view else R.string.hist_cd_list_view),
                {
                    mode = if (mode == ActivityView.LIST) ActivityView.CALENDAR else ActivityView.LIST
                    searchOpen = false
                    search("")
                },
            )
            if (mode == ActivityView.LIST) {
                // What's shown, after the month, search and filters: share exactly these.
                val shareContext = androidx.compose.ui.platform.LocalContext.current
                val shareMoney = com.leftovers.app.util.LocalMoney.current
                val shown = state.groups.flatMap { it.items }
                if (shown.isNotEmpty()) RoundButton(Lucide.Share2, stringResource(R.string.hist_cd_share_entries), {
                    com.leftovers.app.util.ShareEntries.open(shareContext, shown, shareMoney)
                })
                RoundButton(Lucide.ListFilter, stringResource(R.string.hist_filter), { filterSheet = true })
                RoundButton(
                    if (searchOpen) Lucide.X else Lucide.Search,
                    stringResource(if (searchOpen) R.string.hist_cd_close_search else R.string.common_search),
                    {
                        searchOpen = !searchOpen
                        if (!searchOpen) search("")
                    },
                )
            }
        },
    ) { padding ->
      Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 12.dp, bottom = DockClearance),
        ) {
            // Everything in the list moves together when rows are removed or come back, so nothing overlaps.
            item(key = "top") {
                Column(Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = listMotion)) {
                if (searchOpen) {
                    GlassTextField(typed, ::search, placeholder = stringResource(R.string.hist_search_placeholder))
                    // What the search understood as filters, so "last month" visibly did something.
                    state.search?.let { describeSearch(it, money::formatWhole) }?.let { understood ->
                        Row(Modifier.padding(start = 6.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Lucide.SlidersHorizontal, contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(understood, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                        }
                    }
                } else if (!state.filters.grouped || mode == ActivityView.CALENDAR) {
                    // One month at a time, or everything (on the list; the calendar is always one month).
                    if (mode == ActivityView.LIST) {
                        val byMonthLabel = stringResource(R.string.hist_by_month)
                        val allTimeLabel = stringResource(R.string.hist_all_time)
                        SegmentedToggle(
                            listOf(false, true),
                            state.filters.allTime,
                            { if (it) allTimeLabel else byMonthLabel },
                            { viewModel.setFilters(state.filters.copy(allTime = it)) },
                            Modifier.fillMaxWidth().padding(bottom = if (state.filters.allTime) 0.dp else 10.dp),
                        )
                    }
                    if (!state.filters.allTime || mode == ActivityView.CALENDAR) {
                        MonthSwitcher(state.month, {
                            viewModel.setMonth(it)
                            val today = LocalDate.now()
                            selectedDay = (if (it == com.leftovers.app.data.BudgetMonths.of(today, state.startDay)) today else com.leftovers.app.data.BudgetMonths.start(it, state.startDay)).toEpochDay()
                        }, startDay = state.startDay)
                    }
                }
                if (state.filters.active && mode == ActivityView.LIST) {
                    ActiveFilters(state, onChange = viewModel::setFilters, modifier = Modifier.padding(top = if (searchOpen || !state.filters.grouped) 10.dp else 0.dp))
                }
                Spacer(Modifier.height(14.dp))
                }
            }

            if (mode == ActivityView.CALENDAR) {
                item {
                    MonthCalendar(
                        start = com.leftovers.app.data.BudgetMonths.start(state.month, state.startDay),
                        end = com.leftovers.app.data.BudgetMonths.end(state.month, state.startDay),
                        items = state.monthItems,
                        selected = LocalDate.ofEpochDay(selectedDay),
                        onSelect = { selectedDay = it.toEpochDay() },
                        modifier = Modifier.appear(0),
                    )
                }
                item {
                    val day = LocalDate.ofEpochDay(selectedDay)
                    DayPanel(day, state.monthItems.filter { it.epochDay == selectedDay }, onAdd = { onAddForDay(day) }, peek = peek)
                }
                return@LazyColumn
            }

            item(key = "summary") {
                val (renameTip, renameTipSeen) = com.leftovers.app.ui.components.rememberOnceTip(com.leftovers.app.data.Tips.RENAME_GROUP)
                Column(Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = listMotion)) {
                Glass(Modifier.fillMaxWidth().appear(0), strong = true, shape = RoundedCornerShape(30.dp)) {
                    Column(Modifier.padding(22.dp)) {
                        // On the Income tab the card leads with income instead of spending.
                        val incomeView = state.filter == TypeFilter.INCOME
                        val label = @Composable { text: String ->
                            Text(text, style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                        }
                        // Looking in a group: its name can be changed from here (#102).
                        val filterBag = state.filters.bag
                        val filterTag = state.filters.tag
                        if (filterBag != null && state.query.isBlank()) Row(
                            Modifier.pressable({ renameTipSeen(); renaming = filterBag }, pressedScale = 0.97f).padding(end = 56.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            label(stringResource(if (incomeView) R.string.hist_income_in_group else R.string.hist_spent_in_group, filterBag))
                            Spacer(Modifier.width(6.dp))
                            androidx.compose.material3.Icon(Lucide.Pencil, contentDescription = stringResource(R.string.hist_cd_rename_group), tint = c.textTertiary, modifier = Modifier.size(14.dp))
                        } else Text(
                            when {
                                state.query.isNotBlank() -> stringResource(if (incomeView) R.string.hist_income_in_results else R.string.hist_spent_in_results)
                                filterBag != null -> stringResource(if (incomeView) R.string.hist_income_in_group else R.string.hist_spent_in_group, filterBag)
                                filterTag != null -> stringResource(if (incomeView) R.string.hist_income_on_tag else R.string.hist_spent_on_tag, filterTag)
                                state.filters.allTime && state.filters.narrows -> stringResource(if (incomeView) R.string.hist_income_all_time_filtered else R.string.hist_spent_all_time_filtered)
                                state.filters.allTime -> stringResource(if (incomeView) R.string.hist_income_all_time else R.string.hist_spent_all_time)
                                state.filters.narrows -> stringResource(if (incomeView) R.string.hist_income_this_month_filtered else R.string.hist_spent_this_month_filtered)
                                else -> stringResource(if (incomeView) R.string.hist_income_this_month else R.string.hist_spent_this_month)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = c.textSecondary,
                        )
                        Spacer(Modifier.height(4.dp))
                        // Keyed on loading: the first real total shows as it is, not rolled up from the ₹0 placeholder.
                        androidx.compose.runtime.key(state.loaded) {
                            RollingText(
                                money.format(if (incomeView) state.income else state.expense),
                                MaterialTheme.typography.displaySmall,
                                if (incomeView) c.positive else c.textPrimary,
                                modifier = Modifier.graphicsLayer { alpha = if (state.loaded) 1f else 0f },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row {
                            Text(
                                pluralStringResource(R.plurals.hist_entries_count, state.count, state.count),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            if (state.income > 0 && state.filter != TypeFilter.INCOME) {
                                Text(stringResource(R.string.hist_income_plus, money.format(state.income)), style = MaterialTheme.typography.bodySmall, color = c.positive)
                            }
                        }
                    }
                    // Looking in a bag: its mark on the card.
                    if (state.filters.bag != null) {
                        com.leftovers.app.ui.components.IconTile(Lucide.Layers, c.accent, size = 44.dp, modifier = Modifier.align(Alignment.TopEnd).padding(18.dp))
                    }
                }
                // Once, in a group: its name can be changed (#102). Gone once closed or the name is tapped.
                if (renameTip && state.filters.bag != null && state.query.isBlank()) {
                    Spacer(Modifier.height(10.dp))
                    com.leftovers.app.ui.components.OnceTipBubble(stringResource(R.string.hist_rename_tip_title), stringResource(R.string.hist_rename_tip_body), renameTipSeen, Modifier.align(Alignment.CenterHorizontally))
                }
                Spacer(Modifier.height(12.dp))
                val typeLabels = TypeFilter.entries.associateWith { stringResource(it.labelRes) }
                SegmentedToggle(TypeFilter.entries, state.filter, { typeLabels.getValue(it) }, viewModel::setFilter, Modifier.fillMaxWidth())
                }
            }

            if (state.loaded && state.groups.isEmpty()) {
                item {
                    if (state.query.isNotBlank() || state.filters.narrows) {
                        EmptyState(
                            Lucide.Search,
                            stringResource(R.string.hist_empty_no_matches_title),
                            stringResource(if (state.filters.narrows) R.string.hist_empty_filters_body else R.string.hist_empty_search_body),
                        )
                    } else {
                        if (state.filters.allTime) EmptyState(Lucide.ReceiptText, stringResource(R.string.hist_empty_all_time_title), stringResource(R.string.hist_empty_all_time_body))
                        else EmptyState(Lucide.ReceiptText, stringResource(R.string.hist_empty_month_title), stringResource(R.string.hist_empty_month_body))
                    }
                }
            }

            // Each entry is its own list item (drawn to look like one card per day), so deleting one, or
            // bringing it back with Undo, animates: it fades and the rest of the list glides into place.
            paged.forEachIndexed { groupIndex, group ->
                item(key = "header-${group.date}") {
                    val spent = group.items.filter { it.type == TxType.EXPENSE }.sumOf { it.amountMinor }
                    val headerText = when {
                        group.label == null -> group.date.friendlyLabel()
                        state.filters.sort == ActivitySort.HIGHEST -> stringResource(R.string.hist_sort_highest_first)
                        state.filters.sort == ActivitySort.LOWEST -> stringResource(R.string.hist_sort_lowest_first)
                        else -> group.label
                    }
                    Row(
                        Modifier
                            .animateItem(fadeInSpec = tween(220), placementSpec = listMotion, fadeOutSpec = tween(160))
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 6.dp, top = 22.dp, bottom = 8.dp)
                            .appear(groupIndex + 1),
                    ) {
                        Text(headerText, style = MaterialTheme.typography.labelLarge, color = c.textSecondary, modifier = Modifier.weight(1f))
                        if (spent > 0) Text(money.format(spent), style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                    }
                }
                // Each split bill on a card of its own: the entry, its parts, and who owes for it (#36).
                val cards = billCards(group.items, state.shares, state.oneBill, state.unpaid)
                cards.forEachIndexed { cardIndex, card ->
                    // A split bill is its row and where its money went; its parts and shares aren't rows of their own.
                    val bill = card.drop(1).any { it.under() }
                    card.forEachIndexed { i, line ->
                        if (line !is BillLine.Entry || line.under()) return@forEachIndexed
                        item(key = "tx-${line.item.id}") {
                            CardSlice(
                                first = i == 0,
                                last = card.drop(i + 1).all { it.under() },
                                modifier = Modifier
                                    .animateItem(fadeInSpec = tween(220), placementSpec = listMotion, fadeOutSpec = tween(160))
                                    .padding(top = if (i == 0 && cardIndex > 0) 10.dp else 0.dp)
                                    .appear(groupIndex + 1),
                            ) {
                                if (i > 0) RowDivider(inset = 74.dp)
                                // No swipe actions: they fired by accident. A tap opens the entry, where it can be edited or deleted.
                                TransactionRow(
                                    line.item,
                                    onClick = { if (picking.active) picking.toggle(line.item.id) else peek.show(line.item) },
                                    modifier = Modifier.peekSource(peek, line.item.id),
                                    subtitle = billSubtitle(if (group.label != null) line.item.date.friendlyLabel() else line.item.timeLabel(), line),
                                    wholeMinor = line.whole(),
                                    onLongClick = {
                                        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                        picking.toggle(line.item.id)
                                    },
                                    selected = line.item.id in picking.ids,
                                    showBag = state.filters.bag == null,
                                )
                                if (bill && i == 0) {
                                    BillBreakdown(
                                        line, onPart = { peek.show(it) }, onShare = { peek.share = it },
                                        partModifier = { Modifier.peekSource(peek, it.id) },
                                    )
                                }
                            }
                        }
                    }
                }
                // The day's transfers, on a card of their own after its entries.
                group.transfers.forEachIndexed { i, line ->
                    item(key = "transfer-${line.transfer.id}") {
                        CardSlice(
                            first = i == 0,
                            last = i == group.transfers.lastIndex,
                            modifier = Modifier
                                .animateItem(fadeInSpec = tween(220), placementSpec = listMotion, fadeOutSpec = tween(160))
                                .padding(top = if (i == 0 && cards.isNotEmpty()) 10.dp else 0.dp)
                                .appear(groupIndex + 1),
                        ) {
                            if (i > 0) RowDivider(inset = 74.dp)
                            TransferRow(line, onClick = { peek.show(line) }, modifier = Modifier.peekSource(peek, -line.transfer.id))
                        }
                    }
                }
                // Money lent, borrowed or paid back that day, on a card of its own after those.
                group.loans.forEachIndexed { i, debt ->
                    item(key = "loan-${debt.id}") {
                        CardSlice(
                            first = i == 0,
                            last = i == group.loans.lastIndex,
                            modifier = Modifier
                                .animateItem(fadeInSpec = tween(220), placementSpec = listMotion, fadeOutSpec = tween(160))
                                .padding(top = if (i == 0 && (cards.isNotEmpty() || group.transfers.isNotEmpty())) 10.dp else 0.dp)
                                .appear(groupIndex + 1),
                        ) {
                            if (i > 0) RowDivider(inset = 74.dp)
                            LoanRow(
                                debt, accountName = state.accounts.firstOrNull { it.id == debt.accountId }?.name,
                                onClick = { if (picking.active) picking.toggleLoan(debt.id) else onOpenDebts() },
                                onLongClick = {
                                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    picking.toggleLoan(debt.id)
                                },
                                selected = debt.id in picking.loans,
                            )
                        }
                    }
                }
                // Corrections to a balance that day (#104), last: tapping one opens it to change or delete.
                group.corrections.forEachIndexed { i, k ->
                    item(key = "fix-${k.id}") {
                        CardSlice(
                            first = i == 0,
                            last = i == group.corrections.lastIndex,
                            modifier = Modifier
                                .animateItem(fadeInSpec = tween(220), placementSpec = listMotion, fadeOutSpec = tween(160))
                                .padding(top = if (i == 0 && (cards.isNotEmpty() || group.transfers.isNotEmpty() || group.loans.isNotEmpty())) 10.dp else 0.dp)
                                .appear(groupIndex + 1),
                        ) {
                            if (i > 0) RowDivider(inset = 74.dp)
                            val account = fullAccounts.firstOrNull { it.id == k.accountId }
                            CorrectionRow(k, account, onClick = { if (!picking.active) correctionOpen = k })
                        }
                    }
                }
            }
            // Near the end of what's drawn: the next page. The list composes this just before it scrolls into view.
            if (paged !== state.groups) {
                item(key = "more-$limit") {
                    LaunchedEffect(Unit) { limit += ACTIVITY_PAGE }
                    Box(Modifier.fillMaxWidth().height(48.dp))
                }
            }
        }
        PickedActions(
            picking,
            shown = state.groups.flatMap { it.items },
            modifier = Modifier.align(Alignment.BottomCenter),
            shownLoans = state.groups.flatMap { it.loans },
            onGrouped = { group ->
                // Straight to the group, to see them together and what they came to.
                mode = ActivityView.LIST
                viewModel.setFilters(state.filters.copy(bag = group))
            },
            onGroupUndone = { viewModel.setFilters(state.filters.copy(bag = null)) },
        )
      }
    }

    if (filterSheet) {
        FilterSheet(state, onChange = viewModel::setFilters, onDismiss = { filterSheet = false })
    }
}

/** Picked entries into a bag: a new one by name, or one already there. The entries float over the bag and drop in. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BagSheet(items: List<TransactionItem>, bags: List<String>, totals: Map<String, com.leftovers.app.data.BagTotals>, onPut: (String) -> Unit, onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    val chosen = com.leftovers.app.data.bagName(name, bags)
    // A split bill's parts go in with it, but float as one entry.
    val shown = remember(items) { items.filter { it.splitOf == null || items.none { p -> p.id == it.splitOf } } }
    val floating = shown.take(5)
    val enter = remember(floating.size) { List(floating.size) { androidx.compose.animation.core.Animatable(0f) } }
    val drop = remember { androidx.compose.animation.core.Animatable(0f) }
    val bagScale = remember { androidx.compose.animation.core.Animatable(0.6f) }
    var dropping by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        launch { bagScale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 380f)) }
        enter.forEachIndexed { i, a ->
            launch {
                kotlinx.coroutines.delay(140L + 70L * i)
                a.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 260f))
            }
        }
    }
    fun put(bag: String) {
        if (dropping) return
        dropping = true
        scope.launch {
            drop.animateTo(1f, androidx.compose.animation.core.tween(460, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
            bagScale.animateTo(1.16f, spring(stiffness = 900f))
            bagScale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
            onPut(bag)
        }
    }
    val spent = items.totalOf(TxType.EXPENSE)
    val received = items.totalOf(TxType.INCOME)

    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // The bag, with what's going in it floating over it.
            Box(Modifier.fillMaxWidth().height(176.dp)) {
                val density = androidx.compose.ui.platform.LocalDensity.current
                Box(
                    Modifier.align(Alignment.BottomCenter).size(190.dp, 120.dp).drawBehind {
                        drawCircle(
                            androidx.compose.ui.graphics.Brush.radialGradient(listOf(c.accent.copy(alpha = 0.32f), Color.Transparent), center = center.copy(y = size.height * 0.62f), radius = size.width * 0.5f),
                            radius = size.width * 0.5f, center = center.copy(y = size.height * 0.62f),
                        )
                    },
                )
                Box(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).size(88.dp)
                        .graphicsLayer { scaleX = bagScale.value; scaleY = bagScale.value }
                        .clip(RoundedCornerShape(30.dp))
                        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(c.accent, c.accent.copy(alpha = 0.78f)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Lucide.Layers, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(40.dp))
                }
                // How many, on the bag's corner.
                Box(
                    Modifier.align(Alignment.BottomCenter).offset(x = 40.dp, y = (-80).dp)
                        .graphicsLayer { scaleX = bagScale.value; scaleY = bagScale.value }
                        .clip(androidx.compose.foundation.shape.CircleShape).background(c.textPrimary)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text("${shown.size}", style = MaterialTheme.typography.labelLarge, color = c.background)
                }
                val mid = (floating.size - 1) / 2f
                floating.forEachIndexed { i, item ->
                    val spread = i - mid
                    val restX = with(density) { (spread * 50).dp.toPx() }
                    val restY = with(density) { (-44 + kotlin.math.abs(spread) * 12).dp.toPx() }
                    val bagY = with(density) { 46.dp.toPx() }
                    val lift = with(density) { 36.dp.toPx() }
                    Box(
                        Modifier.align(Alignment.Center).graphicsLayer {
                            val e = enter[i].value
                            // Each lets go a moment after the one before.
                            val d = ((drop.value * 1.3f) - i * 0.06f).coerceIn(0f, 1f)
                            translationX = restX * (1 - d)
                            translationY = (restY - (1 - e) * lift) * (1 - d) + bagY * d
                            rotationZ = spread * 9f * (1 - d)
                            val s = 1f - 0.62f * d
                            scaleX = s; scaleY = s
                            alpha = e.coerceIn(0f, 1f) * (1f - d * d)
                        },
                    ) {
                        com.leftovers.app.ui.components.CategoryIcon(item.categoryEmoji, item.categoryColor, size = 44.dp)
                    }
                }
            }
            // What they come to.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (spent > 0 || received == 0L) money.format(spent) else "+" + money.format(received),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (spent > 0 || received == 0L) c.textPrimary else c.positive,
                )
                Text(
                    listOfNotNull(
                        pluralStringResource(R.plurals.hist_entries_going_in, shown.size, shown.size),
                        received.takeIf { it > 0 && spent > 0 }?.let { stringResource(R.string.hist_amount_in_plus, money.format(it)) },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }
            GlassTextField(
                name, { name = it }, placeholder = stringResource(R.string.hist_bag_name_placeholder),
                textStyle = MaterialTheme.typography.titleLarge,
                onDone = { chosen?.let(::put) },
            )
            // A few names to start from, until something's typed.
            val ideas = listOf(
                stringResource(R.string.hist_bag_idea_trip),
                stringResource(R.string.hist_bag_idea_party),
                stringResource(R.string.hist_bag_idea_wedding),
                stringResource(R.string.hist_bag_idea_moving),
                stringResource(R.string.hist_bag_idea_festival),
            ).filter { idea -> bags.none { it.equals(idea, ignoreCase = true) } }.take(4)
            androidx.compose.animation.AnimatedVisibility(name.isBlank() && ideas.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ideas.forEach { idea -> Chip(idea, { name = idea }) }
                }
            }
            PrimaryButton(
                chosen?.let { stringResource(R.string.hist_bag_group_as, it) } ?: stringResource(R.string.hist_bag_group_them),
                { chosen?.let(::put) },
                Modifier.fillMaxWidth(),
                icon = Lucide.Layers,
                enabled = chosen != null && !dropping,
            )
            // Bags already there, with what's in them: a tap adds these.
            if (bags.isNotEmpty()) {
                com.leftovers.app.ui.components.FormLabel(stringResource(R.string.hist_bag_add_existing))
                Glass(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column {
                        bags.forEachIndexed { i, b ->
                            if (i > 0) RowDivider(inset = 66.dp)
                            val t = totals[b]
                            Row(
                                Modifier.fillMaxWidth().pressable({ put(b) }, pressedScale = 0.98f).padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                com.leftovers.app.ui.components.IconTile(Lucide.Layers, c.accent, size = 38.dp)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(b, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (t != null) {
                                        Text(
                                            listOfNotNull(
                                                pluralStringResource(R.plurals.hist_entries_count, t.count, t.count),
                                                t.spent.takeIf { it > 0 }?.let { money.format(it) },
                                                t.received.takeIf { it > 0 }?.let { "+${money.format(it)}" },
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.textSecondary,
                                        )
                                    }
                                }
                                Icon(Lucide.Plus, contentDescription = stringResource(R.string.hist_cd_add_to_group, b), tint = c.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The filters in use, each removable with a tap. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveFilters(state: HistoryUiState, onChange: (ActivityFilters) -> Unit, modifier: Modifier = Modifier) {
    val f = state.filters
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.accounts.filter { it.id in f.accountIds }.forEach { a -> Chip(a.name, { onChange(f.copy(accountIds = f.accountIds - a.id)) }, icon = Lucide.X, selected = true) }
        state.categories.filter { it.id in f.categoryIds }.forEach { cat -> Chip(cat.name, { onChange(f.copy(categoryIds = f.categoryIds - cat.id)) }, icon = Lucide.X, selected = true) }
        f.tag?.let { Chip("#$it", { onChange(f.copy(tag = null)) }, icon = Lucide.X, selected = true) }
        f.bag?.let { Chip(it, { onChange(f.copy(bag = null)) }, icon = Lucide.X, selected = true) }
        if (f.sort != ActivitySort.NEWEST) Chip(stringResource(f.sort.labelRes), { onChange(f.copy(sort = ActivitySort.NEWEST)) }, icon = Lucide.X, selected = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(state: HistoryUiState, onChange: (ActivityFilters) -> Unit, onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    val f = state.filters
    val sortLabels = ActivitySort.entries.associateWith { stringResource(it.labelRes) }
    val allTagsLabel = stringResource(R.string.hist_all_tags)
    val allGroupsLabel = stringResource(R.string.hist_all_groups)
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.hist_filter), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            // Each a rail, with All first to stop filtering by it.
            com.leftovers.app.ui.components.FormLabel(stringResource(R.string.hist_sort))
            com.leftovers.app.ui.components.ChoiceRail(
                ActivitySort.entries, f.sort, { sortLabels.getValue(it) }, { onChange(f.copy(sort = it)) },
                icon = { o -> when (o) { ActivitySort.NEWEST -> Lucide.Calendar; ActivitySort.HIGHEST -> Lucide.TrendingUp; ActivitySort.LOWEST -> Lucide.TrendingDown } },
            )
            // Accounts as cards and categories on the wheel, as when adding a subscription, each with All first.
            if (state.accounts.isNotEmpty()) {
                com.leftovers.app.ui.components.FormLabel(stringResource(R.string.common_account))
                com.leftovers.app.ui.components.AccountCards(
                    listOf(com.leftovers.app.ui.components.AccountChoice(null, stringResource(R.string.hist_all_accounts), Lucide.LayoutGrid, c.textSecondary, null)) +
                        state.accounts.map { com.leftovers.app.ui.components.AccountChoice(it.id, it.name, CategoryIcons[it.icon], Color(it.color), null) },
                    f.accountIds,
                    { id -> onChange(f.copy(accountIds = if (id == null) emptySet() else f.accountIds.toggled(id))) },
                )
            }
            // Categories as chips, so several can be picked at once; All lets go of them.
            com.leftovers.app.ui.components.FormLabel(
                if (f.categoryIds.isEmpty()) stringResource(R.string.common_category)
                else pluralStringResource(R.plurals.hist_category_picked, f.categoryIds.size, f.categoryIds.size),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(stringResource(R.string.hist_all_categories), { onChange(f.copy(categoryIds = emptySet())) }, icon = Lucide.LayoutGrid, selected = f.categoryIds.isEmpty())
                state.categories.forEach { cat ->
                    Chip(cat.name, { onChange(f.copy(categoryIds = f.categoryIds.toggled(cat.id))) }, icon = CategoryIcons[cat.icon], iconTint = Color(cat.color), selected = cat.id in f.categoryIds)
                }
            }
            com.leftovers.app.ui.components.FormLabel(stringResource(R.string.hist_tag))
            if (state.tags.isEmpty()) {
                Text(
                    stringResource(R.string.hist_tags_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textTertiary,
                    modifier = Modifier.padding(start = 6.dp),
                )
            } else {
                com.leftovers.app.ui.components.ChoiceRail(listOf<String?>(null) + state.tags, f.tag, { it?.let { t -> "#$t" } ?: allTagsLabel }, { onChange(f.copy(tag = it)) })
            }
            // Bags (#102), once there are any: entries put together by holding them.
            if (state.bags.isNotEmpty()) {
                com.leftovers.app.ui.components.FormLabel(stringResource(R.string.hist_group))
                com.leftovers.app.ui.components.ChoiceRail(
                    listOf<String?>(null) + state.bags, f.bag, { it ?: allGroupsLabel }, { onChange(f.copy(bag = it)) },
                    icon = { if (it == null) Lucide.LayoutGrid else Lucide.Layers },
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(stringResource(R.string.common_clear), { onChange(ActivityFilters()) }, Modifier.weight(1f))
                PrimaryButton(stringResource(R.string.common_done), onDismiss, Modifier.weight(1f))
            }
        }
    }
}

/** How rows glide into place when one is removed or comes back: smooth, no bounce. */
private val listMotion = spring<IntOffset>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

/**
 * One row of a day's card. Rows are separate list items so they can animate on their own, but together they
 * draw as one rounded glass card: the first rounds the top, the last the bottom, and the outline only runs
 * along the outside.
 */
@Composable
private fun CardSlice(first: Boolean, last: Boolean, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalAppColors.current
    val r = 28.dp
    val shape = RoundedCornerShape(
        topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp,
        bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp,
    )
    Column(
        modifier
            .fillMaxWidth()
            .glassSurface(shape, lens = false)
            .clip(shape)
            .drawWithContent {
                drawContent()
                val w = 1.dp.toPx()
                val outline = shape.createOutline(size, layoutDirection, this)
                // Leave out the edges shared with the rows above and below.
                clipRect(top = if (first) 0f else w, bottom = if (last) size.height else size.height - w) {
                    drawOutline(outline, if (first) glassBorder(c) else SolidColor(c.borderBottom), style = Stroke(w * 2))
                }
            }
            .padding(top = if (first) 4.dp else 0.dp, bottom = if (last) 4.dp else 0.dp),
        content = content,
    )
}

/** Month grid showing how much was spent each day, from [start] to [end] (#96). Future days are disabled. */
@Composable
private fun MonthCalendar(
    start: LocalDate,
    end: LocalDate,
    items: List<TransactionItem>,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    val today = LocalDate.now()
    val spentByDay = items.filter { it.type == TxType.EXPENSE }.groupBy { it.epochDay }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
    val incomeDays = items.filter { it.type == TxType.INCOME }.map { it.epochDay }.toSet()
    val leading = start.dayOfWeek.value - 1
    val cells: List<Long?> = List(leading) { null } + (start.toEpochDay()..end.toEpochDay()).toList()
    val shape = RoundedCornerShape(14.dp)

    Glass(modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row {
                listOf(
                    R.string.hist_day_mon,
                    R.string.hist_day_tue,
                    R.string.hist_day_wed,
                    R.string.hist_day_thu,
                    R.string.hist_day_fri,
                    R.string.hist_day_sat,
                    R.string.hist_day_sun,
                ).forEach {
                    Text(stringResource(it), style = MaterialTheme.typography.labelSmall, color = c.textTertiary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            cells.chunked(7).forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (i in 0 until 7) {
                        val day = week.getOrNull(i)
                        Box(Modifier.weight(1f).aspectRatio(0.82f)) {
                            if (day == null) return@Box
                            val date = LocalDate.ofEpochDay(day)
                            val future = date > today
                            val isSelected = date == selected
                            val spent = spentByDay[day] ?: 0L
                            val bg by animateColorAsState(
                                when {
                                    isSelected -> c.accent
                                    spent > 0 -> c.glassStrong
                                    else -> Color.Transparent
                                },
                                label = "calBg",
                            )
                            val fg = when {
                                isSelected -> c.onAccent
                                future -> c.textTertiary.copy(alpha = 0.5f)
                                else -> c.textPrimary
                            }
                            Column(
                                Modifier
                                    .matchParentSize()
                                    .pressable({ onSelect(date) }, pressedScale = 0.9f, enabled = !future)
                                    .clip(shape)
                                    .background(bg)
                                    .then(if (date == today && !isSelected) Modifier.border(1.dp, c.textSecondary, shape) else Modifier),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.labelLarge, color = fg)
                                if (spent > 0) {
                                    Text(
                                        compact(spent),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) c.onAccent.copy(alpha = 0.75f) else c.textSecondary,
                                        maxLines = 1,
                                    )
                                } else if (day in incomeDays) {
                                    Box(
                                        Modifier
                                            .padding(top = 4.dp)
                                            .size(5.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(if (isSelected) c.onAccent else c.positive),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayPanel(day: LocalDate, items: List<TransactionItem>, onAdd: () -> Unit, peek: TransactionPeek) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val spent = items.filter { it.type == TxType.EXPENSE }.sumOf { it.amountMinor }
    AnimatedContent(targetState = day, transitionSpec = { fadeIn().togetherWith(fadeOut()) }, label = "dayPanel") { d ->
        Column(Modifier.padding(top = 18.dp)) {
            Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(d.friendlyLabel(), style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Text(
                        if (spent > 0) stringResource(R.string.hist_day_spent, money.format(spent)) else stringResource(R.string.hist_day_nothing_spent),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
                Chip(stringResource(R.string.hist_add_for_day), onClick = onAdd, icon = Lucide.Plus, selected = true)
            }
            Spacer(Modifier.height(12.dp))
            Glass(Modifier.fillMaxWidth()) {
                if (items.isNotEmpty()) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        items.forEachIndexed { i, item ->
                            if (i > 0) RowDivider()
                            TransactionRow(item, onClick = { peek.show(item) }, modifier = Modifier.peekSource(peek, item.id))
                        }
                    }
                } else {
                    Text(
                        stringResource(R.string.hist_day_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        }
    }
}

/** 1250 → "1.2k", 125000 → "125k" (amounts are in minor units). */
private fun compact(minor: Long): String {
    val v = minor / 100.0
    return when {
        v >= 10_000_000 -> "%.0fM".format(v / 1_000_000)
        v >= 1_000_000 -> "%.1fM".format(v / 1_000_000)
        v >= 10_000 -> "%.0fk".format(v / 1000)
        v >= 1000 -> "%.1fk".format(v / 1000)
        else -> "%.0f".format(v)
    }
}

/** [items] with each split bill's parts right after the entry they were split from. */
internal fun splitOrder(items: List<TransactionItem>): List<TransactionItem> {
    val ids = items.map { it.id }.toSet()
    val partsOf = items.filter { it.splitOf != null && it.splitOf in ids }.groupBy { it.splitOf }
    return items.filter { it.splitOf == null || it.splitOf !in ids }.flatMap { listOf(it) + partsOf[it.id].orEmpty() }
}

/** What Activity is made from, before its filters. */
private data class Books(
    val all: List<TransactionItem>,
    val accounts: List<com.leftovers.app.data.AccountWithBalance>,
    val oneBill: Boolean,
    val debts: List<com.leftovers.app.data.Debt>,
    val transfers: List<com.leftovers.app.data.Transfer>,
    val startDay: Int,
    val corrections: List<com.leftovers.app.data.BalanceCorrection> = emptyList(),
)

@Composable
private fun describeSearch(search: com.leftovers.app.util.SearchQuery, format: (Long) -> String): String? {
    if (!search.hasFilters) return null
    val parts = buildList {
        search.min?.let {
            add(stringResource(if (search.minStrict) R.string.hist_search_over else R.string.hist_search_at_least, format(it)))
        }
        search.max?.let {
            add(stringResource(if (search.maxStrict) R.string.hist_search_under else R.string.hist_search_up_to, format(it)))
        }
        search.dateLabel?.let { raw ->
            val lastDaysMatch = Regex("""^last (\d+) days$""").matchEntire(raw)
            val localized = when {
                raw == "today" -> stringResource(R.string.common_today).lowercase()
                raw == "yesterday" -> stringResource(R.string.common_yesterday).lowercase()
                raw == "this week" -> stringResource(R.string.hist_search_this_week)
                raw == "last week" -> stringResource(R.string.hist_search_last_week)
                raw == "this month" -> stringResource(R.string.hist_search_this_month)
                raw == "last month" -> stringResource(R.string.hist_search_last_month)
                raw == "this year" -> stringResource(R.string.hist_search_this_year)
                raw == "last year" -> stringResource(R.string.hist_search_last_year)
                lastDaysMatch != null -> {
                    val n = lastDaysMatch.groupValues[1].toInt()
                    pluralStringResource(R.plurals.hist_search_last_days, n, n)
                }
                else -> raw
            }
            add(localized)
        }
    }
    return parts.joinToString(" · ").replaceFirstChar { it.titlecase() }
}

/** A correction to an account's balance (#104): neutral like a transfer, with + or − for what it did to it. */
@Composable
fun CorrectionRow(correction: com.leftovers.app.data.BalanceCorrection, account: com.leftovers.app.data.AccountWithBalance?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val app = LocalMoney.current
    val money = account?.currency?.let { com.leftovers.app.util.Money(it, app.exact) } ?: app
    val amount = correction.nativeMinor ?: correction.amountMinor
    com.leftovers.app.ui.components.ListRow(
        title = account?.name?.let { stringResource(R.string.hist_account_corrected, it) } ?: stringResource(R.string.hist_balance_corrected),
        modifier = modifier,
        onClick = onClick,
        subtitle = listOf(stringResource(R.string.hist_correction), correction.note).filter { it.isNotBlank() }.joinToString(" · "),
        leading = { com.leftovers.app.ui.components.IconTile(Lucide.SlidersHorizontal, c.textSecondary, size = 42.dp) },
        trailing = {
            Text((if (amount < 0) "−" else "+") + money.format(kotlin.math.abs(amount)), style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
        },
    )
}

/**
 * Money lent, borrowed or paid back, in Activity and Home's Recent: neither spending nor income, so it's shown in a
 * quiet colour like a transfer, with − when it left you and + when it came to you. Opens Money owed.
 */
@Composable
fun LoanRow(
    debt: com.leftovers.app.data.Debt,
    accountName: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    date: String? = null,
    /** Held: picks it, as entries are (#102). */
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false,
) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val who = debt.person.trim()
    val titleText = when {
        debt.repayment && debt.cameIn -> stringResource(R.string.hist_loan_paid_you_back, who)
        debt.repayment -> stringResource(R.string.hist_loan_paid_back, who)
        debt.cameIn -> stringResource(R.string.hist_loan_borrowed_from, who)
        else -> stringResource(R.string.hist_loan_lent_to, who)
    }
    com.leftovers.app.ui.components.ListRow(
        title = titleText,
        modifier = modifier,
        onClick = onClick,
        onLongClick = onLongClick,
        subtitle = listOfNotNull(date, stringResource(R.string.hist_money_owed), accountName, debt.note.takeIf { it.isNotBlank() && it != "Paid back" }).joinToString(" · "),
        leading = {
            androidx.compose.animation.Crossfade(selected, label = "picked") { on ->
                if (on) {
                    Box(Modifier.size(42.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                        Icon(Lucide.Check, contentDescription = stringResource(R.string.hist_cd_picked), tint = c.onAccent, modifier = Modifier.size(22.dp))
                    }
                } else {
                    com.leftovers.app.ui.components.IconTile(Lucide.HandCoins, c.textSecondary, size = 42.dp)
                }
            }
        },
        trailing = {
            Text((if (debt.cameIn) "+" else "−") + money.format(kotlin.math.abs(debt.amountMinor)), style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
        },
    )
}

/** A transfer in Activity: neutral, neither spending nor income; signed only when one account is shown. */
@Composable
private fun TransferRow(line: TransferLine, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    com.leftovers.app.ui.components.ListRow(
        title = "${line.from} → ${line.to}",
        modifier = modifier,
        onClick = onClick,
        subtitle = listOf(stringResource(R.string.common_transfer), line.transfer.note).filter { it.isNotBlank() }.joinToString(" · "),
        leading = { com.leftovers.app.ui.components.IconTile(Lucide.Repeat, c.textSecondary, size = 42.dp) },
        trailing = {
            val sign = when (line.sign) { -1 -> "−"; 1 -> "+"; else -> "" }
            Text(sign + money.format(line.transfer.amountMinor), style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
        },
    )
}
