package com.leftovers.app.ui.screens

import com.leftovers.app.ui.components.privateAmount
import com.leftovers.app.ui.components.toggleHaptic
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.draw.rotate
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.data.Trend
import com.leftovers.app.data.spendingTrends
import com.leftovers.app.util.Money
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextAlign
import com.leftovers.app.ui.components.RowDivider
import com.leftovers.app.util.friendlyLabel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.rotate as rotateDraw
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leftovers.app.R
import com.leftovers.app.data.CategoryTotal
import com.leftovers.app.data.SettingsRepository
import com.leftovers.app.data.TransactionItem
import com.leftovers.app.data.TransactionRepository
import com.leftovers.app.data.TxType
import com.leftovers.app.data.allows
import com.leftovers.app.data.rangeKey
import com.leftovers.app.data.toggled
import com.leftovers.app.data.categoryTotals
import com.leftovers.app.data.totalOf
import com.leftovers.app.ui.AppViewModelProvider
import com.leftovers.app.ui.components.CategoryIcon
import com.leftovers.app.ui.components.ChartSlice
import com.leftovers.app.ui.components.DockClearance
import com.leftovers.app.ui.components.DonutChart
import com.leftovers.app.ui.components.EmptyState
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.GlassScreen
import com.leftovers.app.ui.components.ProgressLine
import com.leftovers.app.ui.components.RollingText
import com.leftovers.app.ui.components.RoundButton
import com.leftovers.app.ui.components.SectionHeader
import com.leftovers.app.ui.components.SegmentedToggle
import com.leftovers.app.ui.components.SpendingCalendar
import com.leftovers.app.ui.components.StatTile
import com.leftovers.app.ui.components.appear
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.LocalMoney
import com.leftovers.app.util.shortLabel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import com.leftovers.app.data.BalancePoint
import com.leftovers.app.data.InsightsPeriod
import com.leftovers.app.data.MonthInOut
import com.leftovers.app.data.PeriodKind
import com.leftovers.app.data.balanceHistory
import com.leftovers.app.data.monthlyInOut
import com.leftovers.app.data.openBalances
import com.leftovers.app.ui.components.PairBars
import com.leftovers.app.ui.components.TrendLine
import com.leftovers.app.ui.components.ColumnChart
import androidx.compose.foundation.border
import com.leftovers.app.util.label
import androidx.compose.animation.togetherWith
import java.time.temporal.ChronoUnit
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class StatsUiState(
    val loaded: Boolean = false,
    val period: InsightsPeriod = InsightsPeriod(),
    /** The accounts shown; empty for all of them. */
    val accountIds: Set<Long> = emptySet(),
    val accounts: List<com.leftovers.app.data.AccountWithBalance> = emptyList(),
    /** The day of the oldest entry, where "All time" starts. */
    val oldest: LocalDate? = null,
    val type: TxType = TxType.EXPENSE,
    val total: Long = 0,
    /** The same length of time before; null when there's nothing to compare with (all time, or no entries then). */
    val previousTotal: Long? = null,
    val budget: Long = 0,
    val categories: List<CategoryTotal> = emptyList(),
    /** For a month, its days (for the calendar); empty for other periods. */
    val daily: List<Long> = emptyList(),
    /** The bars under the total: one a day, or one a month for longer periods ([barsByMonth]). */
    val bars: List<Long> = emptyList(),
    val barsByMonth: Boolean = false,
    val count: Int = 0,
    val days: Long = 1,
    val max: TransactionItem? = null,
    /** The period's entries of the chosen type, newest first. */
    val items: List<TransactionItem> = emptyList(),
    val trends: List<Trend> = emptyList(),
    val balance: List<BalancePoint> = emptyList(),
    val inOut: List<MonthInOut> = emptyList(),
    /** The financial health score for the period (#73); null with a category picked, or nothing to judge. */
    val health: com.leftovers.app.data.FinancialHealth.Health? = null,
    /** The score the period before, to show the change, and what that period is called ("October"). */
    val healthBefore: Int? = null,
    val healthBeforeLabel: String = "",
    /** The categories shown, all of one kind; empty for all of them. The ones with entries, most used first, to pick from. */
    val categoryIds: Set<Long> = emptySet(),
    val categoryOptions: List<CategoryOption> = emptyList(),
) {
    val month: YearMonth get() = period.anchor
    val isMonth: Boolean get() = period.kind == PeriodKind.MONTH
    val start: LocalDate get() = period.start(oldest)
    /** The one account shown, when it's just one. */
    val accountId: Long? get() = accountIds.singleOrNull()
    /** What's shown, said in a few words ("Cash", "Cash and Bank", "3 accounts"); null for all of them. */
    val accountName: String? get() = names(accounts.filter { it.id in accountIds }.map { it.name }, "accounts")
    val categoryName: String? get() = names(categoryOptions.filter { it.id in categoryIds }.map { it.name }, "categories")

    private fun names(list: List<String>, many: String): String? = when (list.size) {
        0 -> null
        1 -> list[0]
        2 -> "${list[0]} and ${list[1]}"
        else -> "${list.size} $many"
    }
}

/** A category that has entries, for the Show sheet. */
data class CategoryOption(val id: Long, val name: String, val emoji: String, val color: Long, val type: TxType, val uses: Int)

/** What Insights is showing: the period, the account, and spending or income. */
private data class StatsFilter(
    val period: InsightsPeriod = InsightsPeriod(),
    val accountIds: Set<Long> = emptySet(),
    val type: TxType = TxType.EXPENSE,
    val categoryIds: Set<Long> = emptySet(),
)

class StatsViewModel(
    private val repository: TransactionRepository,
    private val settings: SettingsRepository,
    private val planning: com.leftovers.app.data.PlanningRepository,
    accounts: com.leftovers.app.data.AccountRepository,
) : ViewModel() {
    private val filter = MutableStateFlow(StatsFilter())
    private val money = combine(accounts.accounts, accounts.transfers, planning.debts, planning.recurring, accounts.corrections) { a, t, d, r, k -> Books(a, t, d, r, k) }

    private data class Books(
        val accounts: List<com.leftovers.app.data.AccountWithBalance>,
        val transfers: List<com.leftovers.app.data.Transfer>,
        val debts: List<com.leftovers.app.data.Debt>,
        val recurring: List<com.leftovers.app.data.RecurringItem>,
        val corrections: List<com.leftovers.app.data.BalanceCorrection>,
    )

    val state: StateFlow<StatsUiState> =
        combine(repository.allTransactions, settings.settings, filter, money) { everything, s, f, (accountList, transfers, debts, recurring, corrections) ->
            val today = LocalDate.now()
            // Months start on the budget's start day (#96), so Insights and Plan count the same days.
            val sd = com.leftovers.app.data.BudgetMonths.startDayOf(s.plan)
            val p = f.period.startingOn(sd, today)
            // Bars and in-and-out by month: budget months for months, calendar months for a year, all time or dates.
            val msd = p.barStartDay
            // Accounts that are gone are let go of; none left shows everything again.
            val accountIds = f.accountIds.filter { id -> accountList.any { it.id == id } }.toSet()
            val options = everything.groupBy { it.categoryId }.map { (id, list) ->
                val one = list.first()
                CategoryOption(id, one.categoryName, one.categoryEmoji, one.categoryColor, one.type, list.size)
            }.sortedByDescending { it.uses }
            // Categories picked: their kind (spending or income) is what's shown, and they're all of it.
            val picked = options.filter { it.id in f.categoryIds }
            val type = picked.firstOrNull()?.type ?: f.type
            val categoryIds = picked.filter { it.type == type }.map { it.id }.toSet()
            val all = everything.filter { accountIds.allows(it.accountId) && categoryIds.allows(it.categoryId) }
            val oldest = everything.minOfOrNull { it.epochDay }?.let(LocalDate::ofEpochDay)
            val start = p.start(oldest)
            val end = p.end()
            val current = all.filter { it.date >= start && it.date <= end }
            val ofType = current.filter { it.type == type }
            val byMonth = p.byMonth(oldest)
            val bars = if (byMonth) {
                fun monthOf(d: LocalDate) = com.leftovers.app.data.BudgetMonths.of(d, msd)
                val first = monthOf(start)
                val months = (ChronoUnit.MONTHS.between(first, monthOf(end)) + 1).toInt().coerceAtLeast(1)
                LongArray(months).also { a -> ofType.forEach { a[ChronoUnit.MONTHS.between(first, monthOf(it.date)).toInt().coerceIn(0, months - 1)] += it.amountMinor } }
            } else {
                LongArray((ChronoUnit.DAYS.between(start, end) + 1).toInt()).also { a -> ofType.forEach { a[ChronoUnit.DAYS.between(start, it.date).toInt()] += it.amountMinor } }
            }.toList()
            val before = p.previous()?.let { prev -> all.filter { prev.contains(it.date) }.takeIf { it.isNotEmpty() }?.totalOf(type) }
            // In and out by month: the period's months, or the six up to it when it's shorter.
            fun monthOf(d: LocalDate) = com.leftovers.app.data.BudgetMonths.of(d, msd)
            val lastMonth = minOf(monthOf(end), monthOf(today))
            // Never from before the first entry, so there are no empty months at the start.
            val firstMonth = maxOf(if (byMonth) monthOf(start) else lastMonth.minusMonths(5), oldest?.let(::monthOf) ?: lastMonth)
            // The balance of what's shown: the accounts picked, or those counted in the total.
            val counted = accountList.filter { if (accountIds.isEmpty()) !it.outOfTotal else it.id in accountIds }.associate { it.id to it.balanceMinor }
            // The health score's cushion, as it has always been: with accounts picked, every account's balance.
            val healthBalance = accountList.filter { accountIds.isNotEmpty() || !it.outOfTotal }.sumOf { it.balanceMinor }
            val m = p.anchor
            val monthBudget = if (p.kind == PeriodKind.MONTH && accountIds.isEmpty() && categoryIds.isEmpty()) s.plan.budgetForMonthFrom(m, sd, everything) else 0L
            // Financial health (#73): for the money as a whole, so not for one category.
            val owe = debts.openBalances().filter { it.netMinor < 0 }.sumOf { -it.netMinor }
            val thisMonth = com.leftovers.app.data.BudgetMonths.of(today, sd)
            // The six whole months before this one, so a month half gone doesn't look like a drop.
            val incomes = monthlyInOut(all, thisMonth.minusMonths(6), thisMonth.minusMonths(1), sd).map { it.inMinor }
            val health = if (categoryIds.isNotEmpty()) null else com.leftovers.app.data.FinancialHealth.of(
                income = current.totalOf(TxType.INCOME),
                spent = current.totalOf(TxType.EXPENSE),
                months = p.daysSoFar(today, oldest) / 30.44,
                budget = monthBudget.takeIf { it > 0 },
                owe = owe,
                balance = healthBalance,
                monthlyIncomes = incomes,
                format = Money(s.currencyCode)::formatWhole,
                // This month, still going: judged by where it's heading, not by the days gone so far.
                // Its forecast is for calendar months, so only for those.
                projected = if (p.kind == PeriodKind.MONTH && m == thisMonth && sd == 1 && accountIds.isEmpty()) com.leftovers.app.data.projectedMonthSpend(current, recurring, today) else null,
            )
            // The period before, for the change: its own in and out, and the balance as it was at its end.
            val prev = p.previous()
            val healthBefore = if (health == null || prev == null) null else {
                val inPrev = all.filter { prev.contains(it.date) }
                if (inPrev.isEmpty()) null else {
                    val since = all.filter { it.date > prev.end() && it.date <= today }
                    val prevMonth = prev.anchor
                    val prevBudget = if (prev.kind == PeriodKind.MONTH && accountIds.isEmpty()) s.plan.budgetForMonthFrom(prevMonth, sd, everything) else 0L
                    com.leftovers.app.data.FinancialHealth.of(
                        income = inPrev.totalOf(TxType.INCOME),
                        spent = inPrev.totalOf(TxType.EXPENSE),
                        months = prev.daysSoFar(today, oldest) / 30.44,
                        budget = prevBudget.takeIf { it > 0 },
                        owe = owe,
                        balance = healthBalance - since.totalOf(TxType.INCOME) + since.totalOf(TxType.EXPENSE),
                        monthlyIncomes = incomes,
                        format = Money(s.currencyCode)::formatWhole,
                    )?.score
                }
            }
            StatsUiState(
                loaded = true,
                period = p,
                accountIds = accountIds,
                accounts = accountList,
                oldest = oldest,
                type = type,
                total = current.totalOf(type),
                previousTotal = before,
                budget = monthBudget,
                categories = current.categoryTotals(type),
                daily = if (p.kind == PeriodKind.MONTH) bars else emptyList(),
                bars = bars,
                barsByMonth = byMonth,
                count = ofType.size,
                days = p.daysSoFar(today, oldest),
                max = ofType.maxByOrNull { it.amountMinor },
                items = ofType,
                trends = if (p.kind == PeriodKind.MONTH && categoryIds.isEmpty()) spendingTrends(all, m, type, Money(s.currencyCode)::formatWhole, today, sd) else emptyList(),
                balance = balanceHistory(counted, everything, transfers, debts, maxOf(start, oldest ?: start), end, today = today, corrections = corrections),
                inOut = monthlyInOut(all, firstMonth, lastMonth, msd),
                categoryIds = categoryIds,
                categoryOptions = options,
                health = health,
                healthBefore = healthBefore,
                healthBeforeLabel = prev?.let { if (it.kind == PeriodKind.MONTH) it.anchor.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) else it.label() } ?: "",
            )
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    /** Changes how long is shown, and keeps it for next time (#100). */
    fun setPeriod(value: InsightsPeriod) {
        filter.update { it.copy(period = value) }
        viewModelScope.launch { settings.setInsightsRange(value.rangeKey()) }
    }

    init {
        // Opens on the range picked last time (#100), unless one's been chosen already.
        viewModelScope.launch {
            val kept = com.leftovers.app.data.insightsPeriodFrom(settings.settings.first().insightsRange)
            filter.update { if (it.period == StatsFilter().period) it.copy(period = kept) else it }
        }
    }
    /** Picks or lets go of an account; null shows them all. */
    fun setAccount(id: Long?) = filter.update { it.copy(accountIds = if (id == null) emptySet() else it.accountIds.toggled(id)) }
    // Switching between spending and income lets go of categories of the other kind.
    fun setType(value: TxType) = filter.update { it.copy(type = value, categoryIds = if (value == it.type) it.categoryIds else emptySet()) }
    /** Picks or lets go of a category; null shows them all. One of the other kind starts again with just it. */
    fun setCategory(id: Long?) = filter.update { f ->
        if (id == null) return@update f.copy(categoryIds = emptySet())
        val kind = state.value.categoryOptions.firstOrNull { it.id == id }?.type
        val others = state.value.categoryOptions.filter { it.id in f.categoryIds }.map { it.type }
        f.copy(categoryIds = if (kind != null && others.any { it != kind }) setOf(id) else f.categoryIds.toggled(id))
    }


    /** Makes the PDF statement for the month shown, or its whole year, and hands back the file to share. */
    fun makeStatement(context: android.content.Context, chosen: YearMonth, yearly: Boolean, notes: Boolean, entries: Boolean, onReady: (android.net.Uri, String) -> Unit) {
        viewModelScope.launch {
            val all = repository.allTransactions.first()
            val s = settings.settings.first()
            val m = chosen
            val statement = kotlinx.coroutines.withContext(Dispatchers.Default) {
                com.leftovers.app.util.StatementPdf.build(if (yearly) null else m, m.year, all, s.plan, planning.recurring.first(), debts = planning.debts.first())
            }
            val uri = com.leftovers.app.util.StatementPdf.write(context, statement, Money(s.currencyCode), notes, entries)
            onReady(uri, statement.title)
        }
    }
}

@Composable
fun StatsScreen(
    onOpenRecap: (YearMonth) -> Unit,
    onOpenYear: (Int) -> Unit = {},
    onOpenTransaction: (Long) -> Unit,
    /** A transfer, opened on the Transfer page to change or delete it. */
    onEditTransfer: (Long) -> Unit = {},
    /** An entry's bag, opened in Activity (#102). */
    onOpenBag: ((String) -> Unit)? = null,
    /** Opens the assistant with this question; the row only shows when an AI is connected. */
    onAskAi: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    viewModel: StatsViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val isExpense = state.type == TxType.EXPENSE
    val label = state.period.localizedLabel()
    val monthName = state.month.month.getDisplayName(TextStyle.FULL, currentLocale())
    val context = androidx.compose.ui.platform.LocalContext.current
    val aiConfig by (context.applicationContext as com.leftovers.app.LeftoversApp).container.assistant.config.collectAsStateWithLifecycle()
    val aiConnected = aiConfig != null
    // Tapping an entry opens a card about it; Edit there opens the full editor.
    val peek = rememberTransactionPeek()
    TransactionPeekCard(peek, onEdit = onOpenTransaction, onEditTransfer = onEditTransfer, onOpenBag = onOpenBag)
    var showStatement by rememberSaveable { mutableStateOf(false) }
    if (showStatement) {
        StatementSheet(
            start = state.month,
            onDismiss = { showStatement = false },
            onMake = { chosen, yearly, notes, entries ->
                viewModel.makeStatement(context, chosen, yearly, notes, entries) { uri, title ->
                    showStatement = false
                    context.startActivity(com.leftovers.app.util.StatementPdf.shareIntent(uri, title))
                }
            },
        )
    }

    GlassScreen(
        title = stringResource(R.string.stats_title),
        onBack = null,
        actions = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // This month's recap, one tap from the top (the year's is further down).
                RoundButton(Lucide.Sparkles, stringResource(R.string.stats_monthly_recap_cd), { onOpenRecap(state.month) })
                RoundButton(Lucide.Download, stringResource(R.string.stats_pdf_statement_cd), { showStatement = true })
                RoundButton(Lucide.Settings, stringResource(R.string.stats_settings_cd), onOpenSettings)
            }
        },
    ) { padding ->
        if (!state.loaded) return@GlassScreen
        // Sideways swipes switch tabs here like everywhere else; the arrows change the period.
        // Top to bottom: what's shown, the money as a whole, then spending or income in detail.
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 12.dp, bottom = DockClearance),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { PeriodBar(state, viewModel::setPeriod) }
            item { FilterBar(state, viewModel::setPeriod, viewModel::setAccount, viewModel::setCategory) }
            // Balance, and in and out: they don't depend on Spending or Income, so they come before that choice.
            // They're about accounts, so they step aside while one category is shown.
            if (state.categoryIds.isEmpty()) item { MoneyCard(state) }
            state.health?.let { h -> item { HealthCard(h, state.healthBefore, state.healthBeforeLabel) } }
            item {
                val spendingLabel = stringResource(R.string.stats_tab_spending)
                val incomeLabel = stringResource(R.string.stats_tab_income)
                SegmentedToggle(
                    TxType.entries, state.type,
                    { if (it == TxType.EXPENSE) spendingLabel else incomeLabel },
                    viewModel::setType, Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            item { TotalCard(state) }
            item { NoticedCard(state, aiConnected, onAskAi) }

            if (state.total == 0L) {
                item {
                    EmptyState(
                        Lucide.ChartPie,
                        if (isExpense) stringResource(R.string.stats_empty_spending, label) else stringResource(R.string.stats_empty_income, label),
                        stringResource(R.string.stats_empty_subtitle),
                    )
                }
            } else {
                // One category: its entries. Several: how they share it, as for all of them.
                if (state.categoryIds.size != 1) item { CategoryCard(state, peek) } else item { EntriesCard(state, peek) }
                if (state.isMonth) item { CalendarCard(state, peek) }
            }

            // The month and the year as a story.
            item {
                val year = state.month.year
                Glass(Modifier.fillMaxWidth().appear(4)) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        com.leftovers.app.ui.components.ListRow(
                            stringResource(R.string.stats_month_recap_title, monthName),
                            subtitle = stringResource(R.string.stats_month_recap_subtitle),
                            leading = { com.leftovers.app.ui.components.IconTile(Lucide.Sparkles, c.accent, size = 38.dp) },
                            trailing = { Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary) },
                            onClick = { onOpenRecap(state.month) },
                        )
                        RowDivider()
                        com.leftovers.app.ui.components.ListRow(
                            if (year == LocalDate.now().year) stringResource(R.string.stats_year_so_far, year) else stringResource(R.string.stats_year_in_review, year),
                            subtitle = stringResource(R.string.stats_year_recap_subtitle),
                            leading = { com.leftovers.app.ui.components.IconTile(Lucide.Calendar, c.accent, size = 38.dp) },
                            trailing = { Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary) },
                            onClick = { onOpenYear(year) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun currentLocale(): Locale = androidx.compose.ui.text.intl.Locale.current.platformLocale

@Composable
private fun InsightsPeriod.localizedLabel(): String =
    if (kind == PeriodKind.ALL) stringResource(R.string.stats_all_time) else label()

@Composable
private fun StatsUiState.localizedAccountName(): String? {
    val list = accounts.filter { it.id in accountIds }.map { it.name }
    return when (list.size) {
        0 -> null
        1 -> list[0]
        2 -> stringResource(R.string.stats_two_names, list[0], list[1])
        else -> pluralStringResource(R.plurals.stats_accounts_count, list.size, list.size)
    }
}

@Composable
private fun StatsUiState.localizedCategoryName(): String? {
    val list = categoryOptions.filter { it.id in categoryIds }.map { it.name }
    return when (list.size) {
        0 -> null
        1 -> list[0]
        2 -> stringResource(R.string.stats_two_names, list[0], list[1])
        else -> pluralStringResource(R.plurals.stats_categories_count, list.size, list.size)
    }
}

/** A card's own title, with something small on the right when there's more to say. */
@Composable
private fun CardTitle(title: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    val c = LocalAppColors.current
    // At least 32dp, and taller when the phone's text is large, so the switch beside the title isn't cut off.
    Row(modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, modifier = Modifier.weight(1f), maxLines = 1)
        trailing?.invoke()
    }
}

/** A small figure with its caption, for the foot of a card. */
@Composable
private fun Figure(label: String, value: String, modifier: Modifier = Modifier, footnote: String? = null) {
    val c = LocalAppColors.current
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1)
        if (footnote != null) Text(footnote, style = MaterialTheme.typography.labelSmall, color = c.textTertiary, maxLines = 1)
    }
}

/** How the total card draws its period: a bar a day (or month), or the running total as a line. */
private enum class TotalChart { BARS, LINE }

/**
 * What was spent or earned: the total, how it compares, its chart (bars, or a line adding up to the total, with the
 * budget as a dashed level), and the daily average and biggest at its foot.
 */
@Composable
private fun TotalCard(state: StatsUiState) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val isExpense = state.type == TxType.EXPENSE
    val monthName = state.month.month.getDisplayName(TextStyle.FULL, currentLocale())
    val categoryLabel = state.localizedCategoryName()
    var chart by rememberSaveable { mutableStateOf(TotalChart.BARS) }
    Glass(Modifier.fillMaxWidth().appear(1), strong = true, shape = RoundedCornerShape(32.dp)) {
        Column(Modifier.padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val header = when {
                    categoryLabel != null ->
                        if (isExpense) stringResource(R.string.stats_spent_on, categoryLabel)
                        else stringResource(R.string.stats_earned_on, categoryLabel)
                    state.period.kind == PeriodKind.ALL ->
                        if (isExpense) stringResource(R.string.stats_spent_all)
                        else stringResource(R.string.stats_earned_all)
                    // A month from the budget's start day isn't December itself: its dates are just above.
                    state.isMonth && state.period.startDay > 1 -> {
                        if (LocalDate.now() <= state.period.end()) {
                            val sinceDate = state.start.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))
                            if (isExpense) stringResource(R.string.stats_spent_since, sinceDate)
                            else stringResource(R.string.stats_earned_since, sinceDate)
                        } else {
                            val periodLabel = state.period.localizedLabel()
                            if (isExpense) stringResource(R.string.stats_spent_period, periodLabel)
                            else stringResource(R.string.stats_earned_period, periodLabel)
                        }
                    }
                    state.isMonth ->
                        if (isExpense) stringResource(R.string.stats_spent_in_month, monthName)
                        else stringResource(R.string.stats_earned_in_month, monthName)
                    else ->
                        if (isExpense) stringResource(R.string.stats_spent)
                        else stringResource(R.string.stats_earned)
                }
                Text(
                    header,
                    style = MaterialTheme.typography.labelLarge,
                    color = c.textSecondary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                IconTabs(
                    listOf(
                        Lucide.ChartColumn to stringResource(R.string.stats_chart_bars_cd),
                        Lucide.ChartLine to stringResource(R.string.stats_chart_running_total_cd),
                    ),
                    chart.ordinal,
                ) { chart = TotalChart.entries[it] }
            }
            RollingText(money.format(state.total), MaterialTheme.typography.displaySmall, c.textPrimary)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ComparisonChip(state)
                if (isExpense && state.budget > 0) {
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.stats_pct_of_budget, (state.total * 100 / state.budget).toInt()), style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                }
            }
            Spacer(Modifier.height(14.dp))
            val today = LocalDate.now()
            val start = state.start
            val monthFmt = remember { java.time.format.DateTimeFormatter.ofPattern("MMM") }
            val dayFmt = remember { java.time.format.DateTimeFormatter.ofPattern("d MMM") }
            val todayIndex = when {
                state.barsByMonth -> ChronoUnit.MONTHS.between(YearMonth.from(start), com.leftovers.app.data.BudgetMonths.of(today, state.period.barStartDay)).toInt()
                else -> ChronoUnit.DAYS.between(start, today).toInt()
            }.takeIf { it in state.bars.indices }
            val axis: (Int) -> String? = when {
                state.barsByMonth -> { i ->
                    val m = YearMonth.from(start).plusMonths(i.toLong())
                    val every = ((state.bars.size + 5) / 6).coerceAtLeast(1)
                    if (i % every == 0) (if (m.monthValue == 1 || i == 0) "${m.format(monthFmt)} ${m.year % 100}" else m.format(monthFmt)) else null
                }
                state.isMonth && state.period.startDay <= 1 -> { i -> val d = i + 1; if (d == 1 || d % 5 == 0 && d <= 25) d.toString() else null }
                else -> { i ->
                    val d = start.plusDays(i.toLong())
                    if (i == 0 || d.dayOfMonth == 1) d.format(dayFmt) else if (d.dayOfMonth % 5 == 0 && d.dayOfMonth < 30) d.dayOfMonth.toString() else null
                }
            }
            fun titleOf(i: Int) = if (state.barsByMonth) YearMonth.from(start).plusMonths(i.toLong()).label() else start.plusDays(i.toLong()).format(dayFmt)
            val budgetRefLabel = stringResource(R.string.stats_chart_budget_ref)
            AnimatedContent(chart, transitionSpec = { fadeIn(androidx.compose.animation.core.tween(200)).togetherWith(fadeOut(androidx.compose.animation.core.tween(120))) }, label = "totalChart") { kind ->
                if (kind == TotalChart.BARS) {
                    ColumnChart(
                        values = state.bars,
                        highlight = todayIndex,
                        modifier = Modifier.fillMaxWidth().height(170.dp),
                        axis = axis,
                        title = ::titleOf,
                        value = { i -> money.format(state.bars.getOrElse(i) { 0L }) },
                        scale = money::compact,
                    )
                } else {
                    // The total as it built up, stopping at today in a period that's still going.
                    val running = remember(state.bars) { state.bars.runningReduce { a, b -> a + b } }
                    val upTo = (todayIndex ?: running.lastIndex).coerceAtLeast(1)
                    val shown = running.take(upTo + 1)
                    val budget = state.budget.takeIf { isExpense && it > 0 && state.isMonth }
                    TrendLine(
                        values = if (shown.size >= 2) shown else running,
                        color = c.accent,
                        modifier = Modifier.fillMaxWidth().height(170.dp),
                        axis = axis,
                        title = ::titleOf,
                        value = { i -> money.format(running.getOrElse(i) { 0L }) },
                        scale = money::compact,
                        reference = budget,
                        referenceLabel = budget?.let { budgetRefLabel },
                        span = running.size,
                    )
                }
            }
            if (state.total > 0) {
                Spacer(Modifier.height(14.dp))
                RowDivider(inset = 0.dp)
                Spacer(Modifier.height(14.dp))
                Row {
                    Figure(
                        if (isExpense) stringResource(R.string.stats_daily_average_spend) else stringResource(R.string.stats_daily_average_income),
                        money.formatWhole(state.total / state.days),
                        Modifier.weight(1f),
                    )
                    Figure(
                        if (isExpense) stringResource(R.string.stats_biggest_spend) else stringResource(R.string.stats_biggest_income),
                        money.format(state.max?.amountMinor ?: 0),
                        Modifier.weight(1f),
                        footnote = state.max?.let { if (state.categoryIds.size == 1) it.date.shortLabel() else "${it.categoryName} · ${it.date.shortLabel()}" },
                    )
                }
            }
        }
    }
}

/** Small icon choices side by side, the picked one raised; for how a chart is drawn. */
@Composable
private fun IconTabs(options: List<Pair<androidx.compose.ui.graphics.vector.ImageVector, String>>, selected: Int, onSelect: (Int) -> Unit) {
    val c = LocalAppColors.current
    val view = androidx.compose.ui.platform.LocalView.current
    Row(Modifier.clip(CircleShape).background(c.glass).padding(3.dp)) {
        options.forEachIndexed { i, (icon, name) ->
            val on = i == selected
            val bg by androidx.compose.animation.animateColorAsState(if (on) c.glassStrong else Color.Transparent, label = "iconTab")
            Box(
                Modifier.size(width = 38.dp, height = 30.dp).clip(CircleShape)
                    .pressable({ if (!on) { com.leftovers.app.ui.components.Haptics.select(view); onSelect(i) } }, pressedScale = 0.92f)
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = name, tint = if (on) c.textPrimary else c.textTertiary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** One category's entries, newest first, when Insights is narrowed to it. */
@Composable
private fun EntriesCard(state: StatsUiState, peek: TransactionPeek) {
    val c = LocalAppColors.current
    var all by rememberSaveable(state.categoryIds.toList(), state.period) { mutableStateOf(false) }
    val shown = if (all) state.items else state.items.take(8)
    Glass(Modifier.fillMaxWidth().appear(2)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 14.dp)) {
            CardTitle(stringResource(R.string.stats_entries_title), Modifier.padding(horizontal = 8.dp)) {
                Text("${state.items.size}", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
            }
            shown.forEach { item ->
                TransactionRow(item, onClick = { peek.show(item) }, subtitle = item.date.friendlyLabel(), modifier = Modifier.peekSource(peek, item.id))
            }
            if (state.items.size > shown.size) {
                Text(
                    stringResource(R.string.stats_show_all_count, state.items.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = c.accent,
                    modifier = Modifier.padding(horizontal = 8.dp).clip(RoundedCornerShape(10.dp)).pressable({ all = true }).padding(vertical = 10.dp),
                )
            }
        }
    }
}

/** The categories: a ring with what most went on, then each one, tapped to list its entries. */
@Composable
private fun CategoryCard(state: StatsUiState, peek: TransactionPeek) {
    val c = LocalAppColors.current
    Glass(Modifier.fillMaxWidth().appear(2)) {
        Column(Modifier.padding(20.dp)) {
            val top = state.categories.firstOrNull()
            Row(verticalAlignment = Alignment.CenterVertically) {
                DonutChart(
                    slices = state.categories.map { ChartSlice(it.totalMinor.toFloat(), Color(it.color)) },
                    modifier = Modifier.size(96.dp),
                ) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${state.categories.size}", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.stats_by_category), style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Text(pluralStringResource(R.plurals.stats_entries_count, state.count, state.count), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    if (top != null && state.total > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.stats_most_on_category, top.name, (top.totalMinor * 100f / state.total).roundToInt()),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(top.color),
                            maxLines = 2,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            var openCategory by rememberSaveable(state.period, state.type, state.accountIds.toList()) { mutableStateOf<Long?>(null) }
            state.categories.forEach { cat ->
                val open = openCategory == cat.categoryId
                CategoryShare(cat, state.total, open) { openCategory = if (open) null else cat.categoryId }
                AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column(Modifier.padding(start = 30.dp, bottom = 6.dp)) {
                        state.items.filter { it.categoryId == cat.categoryId }.forEach { item ->
                            TransactionRow(item, onClick = { peek.show(item) }, subtitle = item.date.friendlyLabel(), modifier = Modifier.peekSource(peek, item.id))
                        }
                    }
                }
            }
        }
    }
}

/** The period with arrows either side. */
@Composable
private fun PeriodBar(state: StatsUiState, onChange: (InsightsPeriod) -> Unit) {
    val c = LocalAppColors.current
    val p = state.period
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(Lucide.ChevronLeft, stringResource(R.string.stats_period_earlier_cd), { onChange(p.shift(-1)) }, size = 40.dp, enabled = p.steps, tint = if (p.steps) c.textPrimary else c.textTertiary)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(
                p,
                transitionSpec = {
                    val forward = targetState.start() > initialState.start()
                    (androidx.compose.animation.slideInVertically { if (forward) it / 2 else -it / 2 } + fadeIn())
                        .togetherWith(androidx.compose.animation.slideOutVertically { if (forward) -it / 2 else it / 2 } + fadeOut())
                },
                label = "period",
            ) { shown ->
                Text(shown.localizedLabel(), style = MaterialTheme.typography.titleMedium, color = c.textPrimary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        val next = p.hasNext()
        RoundButton(Lucide.ChevronRight, stringResource(R.string.stats_period_later_cd), { onChange(p.shift(1)) }, size = 40.dp, enabled = next, tint = if (next) c.textPrimary else c.textTertiary)
    }
}

/**
 * What Insights shows, on the page: a strip for how long, and two small menus for the account and category. Each
 * change applies at once; Clear lets go of the account and category.
 */
@Composable
private fun FilterBar(
    state: StatsUiState,
    onPeriod: (InsightsPeriod) -> Unit,
    onAccount: (Long?) -> Unit,
    onCategory: (Long?) -> Unit,
) {
    val c = LocalAppColors.current
    val p = state.period
    var pickDates by rememberSaveable { mutableStateOf(false) }
    if (pickDates) {
        RangeCalendarDialog(
            from = state.start,
            to = minOf(p.end(), LocalDate.now()),
            title = stringResource(R.string.stats_pick_dates),
            onDone = { a, b -> pickDates = false; onPeriod(InsightsPeriod(PeriodKind.DATES, YearMonth.from(b), a, b)) },
            onDismiss = { pickDates = false },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RangeStrip(p.kind) { kind ->
            if (kind == PeriodKind.DATES) pickDates = true
            else if (kind != p.kind) {
                // Keeps to the month or year being looked at, never past this one.
                val anchor = minOf(p.anchor, YearMonth.now())
                onPeriod(InsightsPeriod(kind, if (kind == PeriodKind.ALL) YearMonth.now() else anchor))
            }
        }
        val categories = state.categoryOptions.filter { it.type == state.type }
        val showAccounts = state.accounts.size > 1
        val showCategories = categories.size > 1 || state.categoryIds.isNotEmpty()
        if (showAccounts || showCategories) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (showAccounts) {
                    val picked = state.accounts.filter { it.id in state.accountIds }
                    val allAccountsLabel = stringResource(R.string.stats_all_accounts)
                    MenuChip(
                        icon = picked.singleOrNull()?.let { com.leftovers.app.ui.icons.CategoryIcons[it.icon] } ?: Lucide.Wallet,
                        text = state.localizedAccountName() ?: allAccountsLabel,
                        active = picked.isNotEmpty(),
                        modifier = Modifier.weight(1f, fill = false),
                    ) { close ->
                        // Tap as many as wanted; the menu stays open until All or a tap outside.
                        MenuItem(allAccountsLabel, state.accountIds.isEmpty(), Lucide.Wallet, c.textSecondary) { onAccount(null); close() }
                        state.accounts.forEach { a ->
                            MenuItem(a.name, a.id in state.accountIds, com.leftovers.app.ui.icons.CategoryIcons[a.icon], Color(a.color)) { onAccount(a.id) }
                        }
                    }
                }
                if (showCategories) {
                    val picked = state.categoryOptions.filter { it.id in state.categoryIds }
                    val allCategoriesLabel = stringResource(R.string.stats_all_categories)
                    MenuChip(
                        icon = picked.singleOrNull()?.let { com.leftovers.app.ui.icons.CategoryIcons[it.emoji] } ?: Lucide.Tag,
                        text = state.localizedCategoryName() ?: allCategoriesLabel,
                        active = picked.isNotEmpty(),
                        modifier = Modifier.weight(1f, fill = false),
                    ) { close ->
                        // Many categories: a search box first. Most used come first either way, with how many entries each has.
                        var query by remember { mutableStateOf("") }
                        if (categories.size > SEARCH_FROM) MenuSearch(query) { query = it }
                        val found = if (query.isBlank()) categories else categories.filter { it.name.contains(query.trim(), ignoreCase = true) }
                        if (query.isBlank()) MenuItem(allCategoriesLabel, state.categoryIds.isEmpty(), Lucide.Tag, c.textSecondary) { onCategory(null); close() }
                        found.forEach { cat ->
                            MenuItem(cat.name, cat.id in state.categoryIds, com.leftovers.app.ui.icons.CategoryIcons[cat.emoji], Color(cat.color), detail = "${cat.uses}") { onCategory(cat.id) }
                        }
                        if (found.isEmpty()) {
                            Text(
                                stringResource(R.string.stats_no_category_found, query.trim()),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textTertiary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            )
                        }
                    }
                }
                if (state.accountIds.isNotEmpty() || state.categoryIds.isNotEmpty()) {
                    Text(
                        stringResource(R.string.common_clear),
                        style = MaterialTheme.typography.labelLarge,
                        color = c.accent,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).pressable({ onAccount(null); onCategory(null) }, pressedScale = 0.94f).padding(horizontal = 8.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

/** Short names for the strip, so all six fit across a phone. */
@Composable
private fun PeriodKind.localizedShort(): String = when (this) {
    PeriodKind.MONTH -> stringResource(R.string.stats_range_month)
    PeriodKind.THREE_MONTHS -> stringResource(R.string.stats_range_3m)
    PeriodKind.SIX_MONTHS -> stringResource(R.string.stats_range_6m)
    PeriodKind.YEAR -> stringResource(R.string.stats_range_year)
    PeriodKind.ALL -> stringResource(R.string.stats_range_all)
    PeriodKind.DATES -> stringResource(R.string.stats_range_dates)
}

/** How long, as one slim strip; the raised marker slides to the one picked, like a range switch on a chart. */
@Composable
private fun RangeStrip(selected: PeriodKind, onSelect: (PeriodKind) -> Unit) {
    val c = LocalAppColors.current
    val view = androidx.compose.ui.platform.LocalView.current
    val kinds = PeriodKind.entries
    var width by remember { mutableStateOf(0) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val slot = with(density) { (width / kinds.size).toDp() }
    val offset by androidx.compose.animation.core.animateDpAsState(
        slot * selected.ordinal,
        androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 500f),
        label = "rangeMarker",
    )
    Box(
        Modifier.fillMaxWidth().height(40.dp).clip(CircleShape).background(c.glass)
            .border(1.dp, c.textTertiary.copy(alpha = 0.14f), CircleShape)
            .padding(3.dp)
            .onSizeChanged { width = it.width },
    ) {
        if (width > 0) {
            Box(Modifier.offset(x = offset).width(slot).fillMaxHeight().clip(CircleShape).background(c.glassStrong))
        }
        Row(Modifier.fillMaxSize()) {
            kinds.forEach { kind ->
                val on = kind == selected
                Row(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                        .pressable({ com.leftovers.app.ui.components.Haptics.select(view); onSelect(kind) }, pressedScale = 0.94f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (kind == PeriodKind.DATES) {
                        Icon(Lucide.Calendar, contentDescription = null, tint = if (on) c.textPrimary else c.textTertiary, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(kind.localizedShort(), style = MaterialTheme.typography.labelMedium, color = if (on) c.textPrimary else c.textSecondary, maxLines = 1)
                }
            }
        }
    }
}

/** A small chip that opens a menu right under it; tinted and outlined once it narrows the page. */
@Composable
private fun MenuChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    items: @Composable androidx.compose.foundation.layout.ColumnScope.(close: () -> Unit) -> Unit,
) {
    val c = LocalAppColors.current
    var open by remember { mutableStateOf(false) }
    val bg by androidx.compose.animation.animateColorAsState(if (active) c.accent.copy(alpha = 0.14f) else c.glass, label = "menuChipBg")
    val edge by androidx.compose.animation.animateColorAsState(if (active) c.accent.copy(alpha = 0.6f) else c.textTertiary.copy(alpha = 0.14f), label = "menuChipEdge")
    Box(modifier) {
        Row(
            Modifier.height(38.dp).clip(CircleShape)
                .pressable({ open = true }, pressedScale = 0.96f)
                .background(bg)
                .border(1.dp, edge, CircleShape)
                .padding(start = 12.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = if (active) c.accent else c.textSecondary, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(7.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, color = c.textPrimary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(4.dp))
            Icon(Lucide.ChevronDown, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(14.dp))
        }
        androidx.compose.material3.DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.width(272.dp).heightIn(max = 420.dp),
        ) { items { open = false } }
    }
}

/** From how many choices a menu gets a search box. */
private const val SEARCH_FROM = 8

/**
 * One choice in a [MenuChip]'s menu: its icon, its name (cut short when long), a small [detail] like how many
 * entries it has, and a tick on the one in use.
 */
@Composable
private fun MenuItem(
    text: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    detail: String? = null,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current
    androidx.compose.material3.DropdownMenuItem(
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text, color = c.textPrimary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (detail != null) Text(detail, style = MaterialTheme.typography.labelMedium, color = c.textTertiary, modifier = Modifier.padding(start = 8.dp))
            }
        },
        leadingIcon = { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) },
        trailingIcon = {
            // Always the same room, so the counts line up whether or not this one is ticked.
            Box(Modifier.size(18.dp)) {
                if (selected) Icon(Lucide.Check, contentDescription = stringResource(R.string.stats_selected_cd), tint = c.accent, modifier = Modifier.size(18.dp))
            }
        },
        onClick = onClick,
    )
}

/** A search box at the top of a long menu; it takes the keyboard as soon as the menu opens. */
@Composable
private fun MenuSearch(query: String, onChange: (String) -> Unit) {
    val c = LocalAppColors.current
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(
        Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().height(40.dp)
            .clip(RoundedCornerShape(12.dp)).background(c.glass).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Lucide.Search, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(stringResource(R.string.stats_search_categories), style = MaterialTheme.typography.bodyMedium, color = c.textTertiary)
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.textPrimary),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        if (query.isNotEmpty()) {
            Icon(Lucide.X, contentDescription = stringResource(R.string.stats_clear_search_cd), tint = c.textTertiary, modifier = Modifier.size(16.dp).clip(CircleShape).pressable({ onChange("") }))
        }
    }
}

/** What's worth knowing: the trends spotted, then asking the AI about it and the phone's own AI summing up a month. */
@Composable
private fun NoticedCard(state: StatsUiState, aiConnected: Boolean, onAskAi: (String) -> Unit) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val isExpense = state.type == TxType.EXPENSE
    val label = state.period.localizedLabel()
    val accountLabel = state.localizedAccountName()
    var ready by remember { mutableStateOf(false) }
    if (com.leftovers.app.ai.OnDevice.inBuild && isExpense && state.isMonth) {
        LaunchedEffect(Unit) { ready = com.leftovers.app.ai.OnDevice.status() == com.leftovers.app.ai.LocalStatus.READY }
    }
    val summarise = ready && isExpense && state.isMonth && state.count > 0
    val ask = aiConnected && state.count > 0
    if (!ask && !summarise && state.trends.isEmpty()) return
    Glass(Modifier.fillMaxWidth().appear(2)) {
        Column(Modifier.padding(vertical = 6.dp)) {
            if (state.trends.isNotEmpty()) {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.trends.forEach { t ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                if (t.down) Lucide.TrendingDown else Lucide.TrendingUp,
                                contentDescription = null,
                                tint = when (t.good) {
                                    true -> c.positive
                                    false -> c.warning
                                    null -> c.accent
                                },
                                modifier = Modifier.padding(top = 2.dp).size(16.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(t.text, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                        }
                    }
                }
                if (ask || summarise) RowDivider(inset = 18.dp)
            }
            if (ask) {
                val periodEnd = minOf(state.period.end(), LocalDate.now()).toString()
                val periodStart = state.start.toString()
                val locale = currentLocale()
                val question = when {
                    state.period.kind == PeriodKind.MONTH && isExpense -> {
                        val previous = state.month.minusMonths(1).month.getDisplayName(TextStyle.FULL, locale)
                        stringResource(R.string.stats_ai_q_month_expense, label, previous)
                    }
                    isExpense && accountLabel != null ->
                        pluralStringResource(R.plurals.stats_ai_q_period_expense_account, state.accountIds.size, label, periodStart, periodEnd, accountLabel)
                    isExpense ->
                        stringResource(R.string.stats_ai_q_period_expense, label, periodStart, periodEnd)
                    else ->
                        stringResource(R.string.stats_ai_q_income, label, periodStart, periodEnd)
                }
                com.leftovers.app.ui.components.ListRow(
                    stringResource(R.string.stats_ask_ai_title, label),
                    subtitle = if (isExpense) stringResource(R.string.stats_ask_ai_expense_subtitle) else stringResource(R.string.stats_ask_ai_income_subtitle),
                    leading = { com.leftovers.app.ui.components.IconTile(Lucide.BotMessageSquare, c.accent, size = 38.dp) },
                    trailing = { Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary) },
                    onClick = { onAskAi(question) },
                )
            }
            // On a tap, not on its own, as Android limits how often an app can use the phone's AI.
            if (summarise) {
                if (ask) RowDivider()
                var summary by remember(state.period) { mutableStateOf<String?>(null) }
                var writing by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()
                val sumUpError = stringResource(R.string.stats_sum_up_error)
                val facts = buildString {
                    append("Month: $label\n")
                    append("Spent: ${money.format(state.total)} in ${state.count} entries\n")
                    state.previousTotal?.let { append("Spent the month before: ${money.format(it)}\n") }
                    if (state.budget > 0) append("Budget: ${money.format(state.budget)}\n")
                    append("Biggest categories: " + state.categories.take(3).joinToString { "${it.name} ${money.format(it.totalMinor)}" } + "\n")
                    state.max?.let { append("Biggest single spend: ${money.format(it.amountMinor)} on ${it.categoryName}\n") }
                }
                com.leftovers.app.ui.components.ListRow(
                    stringResource(R.string.stats_sum_up_month, state.month.month.getDisplayName(TextStyle.FULL, currentLocale())),
                    subtitle = summary ?: if (writing) stringResource(R.string.stats_sum_up_writing) else stringResource(R.string.stats_sum_up_subtitle),
                    leading = { com.leftovers.app.ui.components.IconTile(Lucide.Sparkles, c.accent, size = 38.dp) },
                    onClick = {
                        if (!writing) {
                            writing = true
                            scope.launch {
                                summary = com.leftovers.app.ai.OnDevice.summarise(facts) ?: sumUpError
                                writing = false
                            }
                        }
                    },
                )
            }
        }
    }
}

/** The month as a calendar, shaded by how heavy each day was; folded to a row until it's opened. */
@Composable
private fun CalendarCard(state: StatsUiState, peek: TransactionPeek) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    var open by rememberSaveable { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 90f else 0f, label = "calendarChevron")
    val heaviest = state.daily.withIndex().maxByOrNull { it.value }?.takeIf { it.value > 0 }
    // No-spend days: only for spending as a whole, since a day without one category's spending isn't one.
    val noSpendFrom = if (state.type == TxType.EXPENSE && state.categoryIds.isEmpty()) state.oldest else null
    val noSpend = if (noSpendFrom == null) 0 else state.daily.indices.count { i -> com.leftovers.app.ui.components.noSpendDay(state.start.plusDays(i.toLong()), state.daily[i], noSpendFrom) }
    Glass(Modifier.fillMaxWidth().appear(3)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Row(
                Modifier.fillMaxWidth().pressable({ open = !open }, pressedScale = 0.98f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.stats_calendar_title), style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    heaviest?.let {
                        val dayDate = state.start.plusDays(it.index.toLong()).shortLabel()
                        val amountText = money.formatWhole(it.value)
                        val base = if (state.type == TxType.EXPENSE) {
                            stringResource(R.string.stats_calendar_heaviest_day, dayDate, amountText)
                        } else {
                            stringResource(R.string.stats_calendar_best_day, dayDate, amountText)
                        }
                        Text(
                            if (noSpend > 0) pluralStringResource(R.plurals.stats_calendar_no_spend_suffix, noSpend, base, noSpend) else base,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                        )
                    }
                }
                Icon(
                    Lucide.ChevronRight,
                    contentDescription = if (open) stringResource(R.string.stats_calendar_hide_cd) else stringResource(R.string.stats_calendar_show_cd),
                    tint = c.textTertiary,
                    modifier = Modifier.size(18.dp).rotate(turn),
                )
            }
            AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(Modifier.padding(top = 14.dp)) {
                    var selectedDay by rememberSaveable(state.month) { mutableStateOf<Int?>(null) }
                    SpendingCalendar(
                        state.start,
                        state.daily,
                        selected = selectedDay,
                        onSelect = { selectedDay = if (selectedDay == it) null else it },
                        noSpendFrom = noSpendFrom,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Legend(c.positive, stringResource(R.string.stats_calendar_legend_lighter))
                        Legend(c.warning, stringResource(R.string.stats_calendar_legend_typical))
                        Legend(c.negative, stringResource(R.string.stats_calendar_legend_heavier))
                    }
                    if (noSpend > 0) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(5.dp).clip(CircleShape).background(c.positive))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.stats_calendar_no_spend_day), style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                        }
                    }
                    AnimatedContent(selectedDay, label = "dayDetail") { day ->
                        if (day == null) {
                            Text(
                                if (state.type == TxType.EXPENSE) stringResource(R.string.stats_calendar_tap_spent) else stringResource(R.string.stats_calendar_tap_received),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textTertiary,
                                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            val date = state.start.plusDays(day - 1L)
                            val entries = state.items.filter { it.date == date }
                            Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                                RowDivider(inset = 0.dp)
                                Row(Modifier.padding(top = 12.dp, bottom = 4.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(date.friendlyLabel(), style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.weight(1f))
                                    Text(
                                        money.format(entries.sumOf { it.amountMinor }),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (state.type == TxType.INCOME) c.positive else c.textPrimary,
                                    )
                                }
                                if (entries.isEmpty()) {
                                    Text(
                                        if (state.type == TxType.EXPENSE) stringResource(R.string.stats_calendar_no_spending_day) else stringResource(R.string.stats_calendar_no_income_day),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textTertiary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                    )
                                } else {
                                    entries.forEach { item ->
                                        TransactionRow(item, onClick = { peek.show(item) }, modifier = Modifier.peekSource(peek, item.id))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The money as a whole over the period: the balance (#72), or what came in and went out. One card with a switch,
 * so the page doesn't grow by two charts; each view is a big number, a line saying what it means, and its chart.
 */
@Composable
private fun MoneyCard(state: StatsUiState) {
    val c = LocalAppColors.current
    val hasBalance = state.balance.size >= 2
    val hasFlow = state.inOut.any { it.inMinor > 0 || it.outMinor > 0 }
    if (!hasBalance && !hasFlow) return
    var tab by rememberSaveable { mutableStateOf(0) }
    val shown = when {
        !hasBalance -> 1
        !hasFlow -> 0
        else -> tab
    }
    Glass(Modifier.fillMaxWidth().appear(0)) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 18.dp)) {
            CardTitle(stringResource(R.string.stats_your_money), trailing = if (hasBalance && hasFlow) {
                {
                    PillTabs(
                        listOf(stringResource(R.string.stats_tab_balance), stringResource(R.string.stats_tab_in_out)),
                        shown,
                    ) { tab = it }
                }
            } else null)
            Spacer(Modifier.height(10.dp))
            AnimatedContent(
                shown,
                transitionSpec = {
                    (fadeIn(androidx.compose.animation.core.tween(220, delayMillis = 60))).togetherWith(fadeOut(androidx.compose.animation.core.tween(120)))
                        .using(androidx.compose.animation.SizeTransform(clip = false))
                },
                label = "moneyView",
            ) { view -> if (view == 0) BalanceView(state) else FlowView(state) }
        }
    }
}

/**
 * Financial health (#73): a score out of 100 in a ring, what it means, and, on a tap, how it's worked out: each
 * measure with a bar and a plain sentence. Measures without enough to go on say so and aren't counted.
 */
@Composable
private fun HealthCard(h: com.leftovers.app.data.FinancialHealth.Health, before: Int?, beforeLabel: String) {
    val c = LocalAppColors.current
    var open by rememberSaveable { mutableStateOf(false) }
    fun tone(score: Float) = when {
        score >= 0.8f -> c.positive
        score >= 0.6f -> c.accent
        score >= 0.4f -> c.warning
        else -> c.negative
    }
    val color = tone(h.score / 100f)
    val sweep by animateFloatAsState(h.score / 100f, androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "healthRing")
    val turn by animateFloatAsState(if (open) 90f else 0f, label = "healthChevron")
    Glass(Modifier.fillMaxWidth().appear(0)) {
        Column(Modifier.padding(20.dp)) {
            CardTitle(stringResource(R.string.stats_health_title))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(116.dp), contentAlignment = Alignment.Center) {
                    val track = c.glassStrong
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        // A soft glow of the score's colour behind the ring, so the card takes on its mood.
                        drawCircle(
                            androidx.compose.ui.graphics.Brush.radialGradient(
                                listOf(color.copy(alpha = 0.22f), Color.Transparent),
                                center = center, radius = size.minDimension * 0.85f,
                            ),
                            radius = size.minDimension * 0.85f,
                        )
                        val stroke = 11.dp.toPx()
                        val inset = stroke / 2
                        val arc = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                        val tl = androidx.compose.ui.geometry.Offset(inset, inset)
                        val style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        drawArc(track, 135f, 270f, false, tl, arc, style = style)
                        // Where Fair, Good and Great begin, as small gaps in the track.
                        listOf(0.4f, 0.6f, 0.8f).forEach { at ->
                            if (at > sweep) {
                                val ta = Math.toRadians((135f + 270f * at).toDouble())
                                val tr = (size.minDimension - stroke) / 2
                                drawCircle(
                                    c.textTertiary.copy(alpha = 0.55f), stroke * 0.16f,
                                    androidx.compose.ui.geometry.Offset(center.x + tr * kotlin.math.cos(ta).toFloat(), center.y + tr * kotlin.math.sin(ta).toFloat()),
                                )
                            }
                        }
                        if (sweep > 0.005f) {
                            // The arc deepens toward the score, faint where it starts and full where it ends.
                            rotateDraw(135f) {
                                drawArc(
                                    androidx.compose.ui.graphics.Brush.sweepGradient(
                                        0f to color.copy(alpha = 0.35f),
                                        0.75f * sweep to color,
                                        1f to color.copy(alpha = 0.35f),
                                        center = center,
                                    ),
                                    0f, 270f * sweep, false, tl, arc, style = style,
                                )
                            }
                            // A bright bead where the score sits.
                            val a = Math.toRadians((135f + 270f * sweep).toDouble())
                            val r = (size.minDimension - stroke) / 2
                            val at = androidx.compose.ui.geometry.Offset(center.x + r * kotlin.math.cos(a).toFloat(), center.y + r * kotlin.math.sin(a).toFloat())
                            drawCircle(color.copy(alpha = 0.3f), stroke * 0.95f, at)
                            drawCircle(Color.White, stroke * 0.32f, at)
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        // Counts up with the ring as it fills.
                        Text(
                            "${Math.round(sweep * 100)}",
                            style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = (-1).sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                            color = c.textPrimary,
                        )
                        Text(stringResource(R.string.stats_health_of_100), style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                    }
                }
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val healthLabel = when {
                        h.score >= 80 -> stringResource(R.string.stats_health_great)
                        h.score >= 60 -> stringResource(R.string.stats_health_good)
                        h.score >= 40 -> stringResource(R.string.stats_health_fair)
                        else -> stringResource(R.string.stats_health_needs_attention)
                    }
                    Row(
                        Modifier.clip(CircleShape).background(color.copy(alpha = 0.14f)).padding(start = 10.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
                        Spacer(Modifier.width(7.dp))
                        Text(healthLabel, style = MaterialTheme.typography.labelLarge, color = color)
                    }
                    before?.let { b ->
                        val d = h.score - b
                        Text(
                            when {
                                d > 0 -> stringResource(R.string.stats_health_up_since, d, beforeLabel)
                                d < 0 -> stringResource(R.string.stats_health_down_since, -d, beforeLabel)
                                else -> stringResource(R.string.stats_health_same_as, beforeLabel)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                d > 0 -> c.positive
                                d < 0 -> c.negative
                                else -> c.textTertiary
                            },
                        )
                    }
                    Text(localizedHealthSummary(h.summary), style = MaterialTheme.typography.bodyMedium.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Heading), color = c.textPrimary.copy(alpha = 0.85f))
                }
            }
            Spacer(Modifier.height(18.dp))
            // The five measures at a glance: each as wide as it counts, filled as far as it's doing.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                h.parts.forEach { part ->
                    Column(Modifier.weight(1f)) {
                        Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(c.glassStrong)) {
                            part.score?.let { f ->
                                Box(Modifier.fillMaxHeight().fillMaxWidth(f.coerceAtLeast(0.04f)).clip(CircleShape).background(tone(f)))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            localizedHealthShort(part.short),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (part.score == null) c.textTertiary.copy(alpha = 0.6f) else c.textTertiary,
                            maxLines = 1,
                            softWrap = false,
                            // Shrinks to fit a narrow phone or a large font instead of being cut off.
                            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = MaterialTheme.typography.labelSmall.fontSize),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).pressable({ open = !open }, pressedScale = 0.98f).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.stats_health_how_calculated), style = MaterialTheme.typography.labelLarge, color = c.textSecondary, modifier = Modifier.weight(1f))
                Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(16.dp).rotate(turn))
            }
            AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    h.parts.forEach { part ->
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(localizedHealthPartName(part.name), style = MaterialTheme.typography.titleSmall, color = if (part.score == null) c.textTertiary else c.textPrimary, modifier = Modifier.weight(1f))
                                Text(
                                    part.score?.let { stringResource(R.string.stats_health_part_score, Math.round(it * part.weight), part.weight) } ?: stringResource(R.string.stats_health_not_counted),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textTertiary,
                                )
                            }
                            Text(localizedHealthDetail(part.detail), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            if (part.score != null) {
                                Spacer(Modifier.height(6.dp))
                                ProgressLine(part.score, Modifier.fillMaxWidth(), color = tone(part.score), height = 5.dp)
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.stats_health_disclaimer),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textTertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun localizedHealthShort(short: String): String = when (short) {
    "Saving" -> stringResource(R.string.stats_health_short_saving)
    "Spending" -> stringResource(R.string.stats_health_short_spending)
    "Owing" -> stringResource(R.string.stats_health_short_owing)
    "Cushion" -> stringResource(R.string.stats_health_short_cushion)
    "Income" -> stringResource(R.string.stats_health_short_income)
    else -> short
}

@Composable
private fun localizedHealthPartName(name: String): String = when (name) {
    "Saving" -> stringResource(R.string.stats_health_part_saving)
    "Spending" -> stringResource(R.string.stats_health_part_spending)
    "Money you owe" -> stringResource(R.string.stats_health_part_owing)
    "Cushion" -> stringResource(R.string.stats_health_part_cushion)
    "Steady income" -> stringResource(R.string.stats_health_part_income)
    else -> name
}

@Composable
private fun localizedHealthSummary(summary: String): String = when (summary) {
    "You're in good shape. Keep it up." -> stringResource(R.string.stats_health_summary_great)
    "Steady. A little more saved each month would lift it." -> stringResource(R.string.stats_health_summary_steady)
    "Try to keep a fifth of what comes in." -> stringResource(R.string.stats_health_tip_saving)
    "Slowing down for the rest of the month lifts this most." -> stringResource(R.string.stats_health_tip_spending_ahead)
    "Bringing spending back within budget lifts this most." -> stringResource(R.string.stats_health_tip_spending_over)
    "Spending under 80% of what comes in lifts this most." -> stringResource(R.string.stats_health_tip_spending_income)
    "Start a cushion: six months of spending put by is the aim." -> stringResource(R.string.stats_health_tip_cushion_zero)
    "Your income moves a lot. A bigger cushion helps in lean months." -> stringResource(R.string.stats_health_tip_income_volatile)
    else -> summary
}

@Composable
private fun localizedHealthDetail(detail: String): String = when (detail) {
    "No income in this period yet" -> stringResource(R.string.stats_health_detail_no_income)
    "Set a budget or log income to see this" -> stringResource(R.string.stats_health_detail_set_budget)
    "You don't owe anyone" -> stringResource(R.string.stats_health_detail_no_debt)
    "Nothing put by for a rainy day yet" -> stringResource(R.string.stats_health_detail_no_cushion)
    "No spending to measure against yet" -> stringResource(R.string.stats_health_detail_no_spending)
    "Your income is steady month to month" -> stringResource(R.string.stats_health_detail_steady_income)
    "Needs three months with income" -> stringResource(R.string.stats_health_detail_needs_3_months)
    else -> detail
}

/** Two small choices side by side, the picked one raised. */
@Composable
private fun PillTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = LocalAppColors.current
    val view = androidx.compose.ui.platform.LocalView.current
    Row(Modifier.clip(CircleShape).background(c.glass).padding(3.dp)) {
        options.forEachIndexed { i, text ->
            val on = i == selected
            val bg by androidx.compose.animation.animateColorAsState(if (on) c.glassStrong else Color.Transparent, label = "pill")
            Box(
                Modifier.clip(CircleShape)
                    .pressable({ if (!on) { com.leftovers.app.ui.components.Haptics.select(view); onSelect(i) } }, pressedScale = 0.95f)
                    .background(bg)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(text, style = MaterialTheme.typography.labelMedium, color = if (on) c.textPrimary else c.textSecondary, maxLines = 1)
            }
        }
    }
}

@Composable
private fun BalanceView(state: StatsUiState) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val points = state.balance
    val first = points.first()
    val last = points.last()
    val change = last.balanceMinor - first.balanceMinor
    val color = state.accountId?.let { id -> state.accounts.find { it.id == id }?.color }?.let { Color(it) } ?: c.accent
    val spansYears = first.day.year != last.day.year
    val day = remember { java.time.format.DateTimeFormatter.ofPattern("d MMM") }
    val dayYear = remember { java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy") }
    val since = first.day.format(if (spansYears) dayYear else day)
    val accountLabel = state.localizedAccountName() ?: stringResource(R.string.stats_all_accounts)
    val hiddenLabel = stringResource(R.string.stats_hidden)
    Column {
        RollingText(money.format(last.balanceMinor), MaterialTheme.typography.headlineMedium, if (last.balanceMinor < 0) c.negative else c.textPrimary, modifier = Modifier.privateAmount())
        Text(
            when {
                change == 0L -> stringResource(R.string.stats_balance_no_change, accountLabel, since)
                change > 0 -> stringResource(R.string.stats_balance_up, accountLabel, money.format(change), since)
                else -> stringResource(R.string.stats_balance_down, accountLabel, money.format(-change), since)
            },
            style = MaterialTheme.typography.labelMedium,
            color = if (change == 0L) c.textSecondary else if (change > 0) c.positive else c.negative,
            maxLines = 1,
            modifier = Modifier.privateAmount(),
        )
        Spacer(Modifier.height(8.dp))
        // Four dates along the bottom, evenly apart.
        val marks = (0..3).map { (it * points.lastIndex / 3f).roundToInt() }.toSet()
        TrendLine(
            values = points.map { it.balanceMinor },
            color = color,
            modifier = Modifier.fillMaxWidth().height(170.dp),
            axis = { i -> if (i in marks) points[i].day.format(if (spansYears) java.time.format.DateTimeFormatter.ofPattern("MMM yy") else day) else null },
            title = { i -> points[i].day.format(if (spansYears) dayYear else day) },
            value = { i -> if (com.leftovers.app.util.PrivacyMode.hidden) hiddenLabel else money.format(points[i].balanceMinor) },
            scale = { v -> if (com.leftovers.app.util.PrivacyMode.hidden) "" else money.compact(v) },
        )
    }
}

@Composable
private fun FlowView(state: StatsUiState) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val months = state.inOut
    val saved = months.sumOf { it.savedMinor }
    val over = if (months.size == 1) months.first().month.label() else "${months.first().month.label()} – ${months.last().month.label()}"
    // Out is kept neutral, so it doesn't read as a second kind of good.
    val outColor = c.textSecondary
    val inLabel = stringResource(R.string.stats_flow_in)
    val outLabel = stringResource(R.string.stats_flow_out)
    Column {
        RollingText(money.formatWhole(kotlin.math.abs(saved)), MaterialTheme.typography.headlineMedium, c.textPrimary, modifier = Modifier.privateAmount())
        Text(
            if (saved >= 0) stringResource(R.string.stats_flow_saved, over) else stringResource(R.string.stats_flow_more_out, over),
            style = MaterialTheme.typography.labelMedium,
            color = if (saved >= 0) c.positive else c.negative,
            maxLines = 1,
        )
        Spacer(Modifier.height(14.dp))
        if (months.size == 1) {
            // One month: two bars across, which say more than two lone columns.
            val m = months.first()
            val max = maxOf(m.inMinor, m.outMinor).coerceAtLeast(1L).toFloat()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowBar(inLabel, m.inMinor, m.inMinor / max, c.positive)
                FlowBar(outLabel, m.outMinor, m.outMinor / max, outColor)
            }
            Spacer(Modifier.height(4.dp))
        } else {
            val short = remember { java.time.format.DateTimeFormatter.ofPattern("MMM") }
            val pairValues = months.map { m ->
                stringResource(R.string.stats_flow_pair_value, money.formatWhole(m.inMinor), money.formatWhole(m.outMinor))
            }
            PairBars(
                pairs = months.map { it.inMinor to it.outMinor },
                first = c.positive,
                second = outColor,
                modifier = Modifier.fillMaxWidth().height(160.dp),
                axis = { i -> months[i].month.format(short) },
                title = { i -> months[i].month.format(short) },
                value = { i -> pairValues[i] },
                scale = money::compact,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Legend(c.positive, inLabel)
                Legend(outColor, outLabel)
            }
        }
    }
}

/** One row of the single-month view: a label, a bar as long as its share, and the amount. */
@Composable
private fun FlowBar(label: String, amount: Long, fraction: Float, color: Color) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val grow by animateFloatAsState(fraction, androidx.compose.animation.core.tween(700, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "flowBar")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = c.textSecondary, maxLines = 1, modifier = Modifier.width(48.dp))
        Box(Modifier.weight(1f).height(12.dp).clip(CircleShape).background(c.glass)) {
            Box(Modifier.fillMaxWidth(grow.coerceIn(0.02f, 1f)).fillMaxHeight().clip(CircleShape).background(color))
        }
        Spacer(Modifier.width(12.dp))
        Text(money.formatWhole(amount), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
    }
}

@Composable
private fun Legend(color: Color, text: String) {
    val c = LocalAppColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
    }
}

@Composable
private fun CategoryShare(cat: CategoryTotal, total: Long, open: Boolean, onClick: () -> Unit) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val share = if (total > 0) cat.totalMinor.toFloat() / total else 0f
    val turn by animateFloatAsState(if (open) 90f else 0f, label = "chevron")
    Row(Modifier.fillMaxWidth().pressable(onClick, pressedScale = 0.98f).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        CategoryIcon(cat.emoji, cat.color, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row {
                Text(cat.name, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.weight(1f), maxLines = 1)
                Text(money.format(cat.totalMinor), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressLine(share, Modifier.weight(1f), color = Color(cat.color), height = 4.dp)
                Spacer(Modifier.width(10.dp))
                Text("${(share * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            Lucide.ChevronRight,
            contentDescription = if (open) stringResource(R.string.stats_hide_entries_cd) else stringResource(R.string.stats_show_entries_cd),
            tint = c.textTertiary,
            modifier = Modifier.size(16.dp).rotate(turn),
        )
    }
}

@Composable
private fun ComparisonChip(state: StatsUiState) {
    val c = LocalAppColors.current
    val before = state.previousTotal
    if (before == null || before <= 0) {
        if (state.period.steps) {
            Text(
                if (state.isMonth) stringResource(R.string.stats_no_entries_last_month) else stringResource(R.string.stats_nothing_to_compare),
                style = MaterialTheme.typography.labelMedium,
                color = c.textTertiary,
            )
        }
        return
    }
    val change = (state.total - before).toFloat() / before * 100
    val pct = abs(change).roundToInt()
    val good = if (state.type == TxType.EXPENSE) change <= 0 else change >= 0
    val tint = if (good) c.positive else c.negative
    val text = when (state.period.kind) {
        PeriodKind.MONTH -> stringResource(R.string.stats_vs_last_month, pct)
        PeriodKind.THREE_MONTHS -> stringResource(R.string.stats_vs_3_months, pct)
        PeriodKind.SIX_MONTHS -> stringResource(R.string.stats_vs_6_months, pct)
        PeriodKind.YEAR -> stringResource(R.string.stats_vs_last_year, pct)
        PeriodKind.ALL -> "$pct%"
        PeriodKind.DATES -> {
            val days = (ChronoUnit.DAYS.between(state.period.start(), state.period.end()) + 1).toInt()
            pluralStringResource(R.plurals.stats_vs_days_before, days, pct, days)
        }
    }
    Row(
        Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (change <= 0) Lucide.TrendingDown else Lucide.TrendingUp, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

/** Choices for the PDF statement: the month shown or its whole year, and what goes in it. */
@Composable
private fun StatementSheet(start: YearMonth, onDismiss: () -> Unit, onMake: (month: YearMonth, yearly: Boolean, notes: Boolean, entries: Boolean) -> Unit) {
    val c = LocalAppColors.current
    var yearly by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    // Starts on the month Insights is showing; the arrows pick any other month, or year.
    var chosen by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(start.toString()) }
    val month = YearMonth.parse(chosen)
    val now = YearMonth.now()
    val canGoForward = if (yearly) month.year < now.year else month < now
    var notes by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var entries by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var making by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val yearlyLabel = stringResource(R.string.stats_statement_yearly)
    val monthlyLabel = stringResource(R.string.stats_statement_monthly)
    GlassSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.stats_statement_title), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            com.leftovers.app.ui.components.SegmentedToggle(
                options = listOf(false, true),
                selected = yearly,
                label = { if (it) yearlyLabel else monthlyLabel },
                onSelect = { yearly = it },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundButton(
                    Lucide.ChevronLeft,
                    if (yearly) stringResource(R.string.stats_prev_year_cd) else stringResource(R.string.stats_prev_month_cd),
                    { chosen = (if (yearly) month.minusYears(1) else month.minusMonths(1)).toString() },
                )
                val locale = currentLocale()
                Text(
                    if (yearly) "${month.year}" else "${month.month.getDisplayName(TextStyle.FULL, locale).replaceFirstChar { it.titlecase(locale) }} ${month.year}",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                RoundButton(
                    Lucide.ChevronRight,
                    if (yearly) stringResource(R.string.stats_next_year_cd) else stringResource(R.string.stats_next_month_cd),
                    { chosen = (if (yearly) month.plusYears(1) else month.plusMonths(1)).toString() },
                    enabled = canGoForward,
                    tint = if (canGoForward) c.textPrimary else c.textTertiary,
                )
            }
            Text(
                if (yearly) stringResource(R.string.stats_statement_desc_yearly) else stringResource(R.string.stats_statement_desc_monthly),
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            Glass(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    StatementSwitch(stringResource(R.string.stats_statement_include_notes), stringResource(R.string.stats_statement_include_notes_sub), notes) { notes = it }
                    com.leftovers.app.ui.components.RowDivider()
                    StatementSwitch(stringResource(R.string.stats_statement_list_entries), stringResource(R.string.stats_statement_list_entries_sub), entries) { entries = it }
                }
            }
            com.leftovers.app.ui.components.PrimaryButton(
                if (making) stringResource(R.string.stats_statement_making) else stringResource(R.string.stats_statement_share_pdf),
                {
                    making = true
                    // A future year can't be picked, but its later months could be from going back and switching to yearly.
                    onMake(if (month > now) now else month, yearly, notes, entries)
                },
                Modifier.fillMaxWidth(),
                enabled = !making,
                icon = Lucide.Share2,
            )
        }
    }
}

@Composable
private fun StatementSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalAppColors.current
    val flip = toggleHaptic(onChange)
    com.leftovers.app.ui.components.ListRow(
        title,
        subtitle = subtitle,
        trailing = {
            androidx.compose.material3.Switch(
                checked = checked,
                onCheckedChange = flip,
                colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent),
            )
        },
        modifier = Modifier.pressable({ flip(!checked) }, pressedScale = 0.99f),
    )
}
