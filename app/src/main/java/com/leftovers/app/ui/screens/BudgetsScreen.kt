package com.leftovers.app.ui.screens

import com.leftovers.app.data.billsToPay
import com.leftovers.app.data.heldBack
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leftovers.app.data.availableFor
import com.leftovers.app.data.billsOn
import com.leftovers.app.data.BudgetPlan
import com.leftovers.app.data.Category
import com.leftovers.app.data.DailyBudget
import com.leftovers.app.data.MonthBudget
import com.leftovers.app.data.PlanningRepository
import com.leftovers.app.data.SettingsRepository
import com.leftovers.app.data.TransactionRepository
import com.leftovers.app.data.TxType
import com.leftovers.app.data.dailyBudget
import com.leftovers.app.data.pendingExpenses
import com.leftovers.app.data.totalOf
import com.leftovers.app.ui.AppViewModelProvider
import com.leftovers.app.ui.components.sharedContainer
import com.leftovers.app.ui.components.CategoryIcon
import com.leftovers.app.ui.components.Gauge
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.GlassScreen
import com.leftovers.app.ui.components.IconTile
import com.leftovers.app.ui.components.ListRow
import com.leftovers.app.data.TransactionItem
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.ProgressLine
import com.leftovers.app.ui.components.RollingText
import com.leftovers.app.ui.components.RoundButton
import com.leftovers.app.ui.components.RowDivider
import com.leftovers.app.ui.components.SectionHeader
import com.leftovers.app.ui.components.StatTile
import com.leftovers.app.ui.components.appear
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.LocalMoney
import com.leftovers.app.util.friendlyLabel
import com.leftovers.app.util.label
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

data class CategoryBudgetRow(val category: Category, val spent: Long)

data class BudgetsUiState(
    /** False until the first real values arrive, so nothing is drawn from the empty defaults. */
    val loaded: Boolean = false,
    val month: YearMonth = YearMonth.now(),
    val plan: BudgetPlan = BudgetPlan(),
    val overallBudget: Long = 0,
    val breakdown: MonthBudget = MonthBudget(0, 0, 0),
    val totalSpent: Long = 0,
    /** The money there is to spend ([availableFor]), or null when the balances aren't kept. */
    val available: Long? = null,
    val daysLeft: Int = 1,
    val today: DailyBudget? = null,
    val pendingSubscriptions: Long = 0,
    val goalsMonthly: Long = 0,
    val rows: List<CategoryBudgetRow> = emptyList(),
    /** 50/30/20, when it's on (#39). */
    val buckets: List<com.leftovers.app.data.BucketUse> = emptyList(),
    /** What's used this budget so far (#61), newest first: only what counts in it, as an envelope's own. */
    val entries: List<TransactionItem> = emptyList(),
    val entryCount: Int = 0,
)

class BudgetsViewModel(
    private val repository: TransactionRepository,
    settings: SettingsRepository,
    planning: PlanningRepository,
    accounts: com.leftovers.app.data.AccountRepository,
) : ViewModel() {
    private val month = YearMonth.now()

    val state: StateFlow<BudgetsUiState> = combine(
        settings.settings,
        repository.categories,
        repository.allTransactions,
        combine(planning.recurring, accounts.accounts, planning.debts, ::Triple),
        combine(planning.goals, planning.allDeposits, ::Pair),
    ) { s, categories, all, (recurring, accountList, debts), (goals, deposits) ->
        val cycle = s.plan.cycleOf(LocalDate.now())
        val items = all.filter { it.date in cycle }
        val breakdown = s.plan.breakdownFor(cycle.month, all)
        val budget = breakdown.total
        val pending = if (s.plan.envelope) 0L else recurring.pendingExpenses(cycle)
        val available = accountList.availableFor(s.plan, debts.heldBack())
        val spentByCategory = items.filter { it.type == TxType.EXPENSE }
            .groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
        BudgetsUiState(
            loaded = true,
            month = month,
            plan = s.plan,
            overallBudget = budget,
            breakdown = breakdown,
            // What uses the budget: not accounts left out of it (#33), nor spending outside an envelope (#42).
            totalSpent = items.filter { !it.outOfBudget }.totalOf(TxType.EXPENSE),
            daysLeft = cycle.daysLeft(),
            available = available,
            // The same as Home: never more than the money there is (#87).
            today = dailyBudget(
                budget, items, pending, periodEnd = cycle.end, billsToday = if (s.plan.envelope) 0L else items.billsOn(LocalDate.now(), recurring),
                available = available,
            ),
            pendingSubscriptions = pending,
            goalsMonthly = goals.filter { !it.reached }.sumOf { it.monthlyNeeded() },
            buckets = if (!s.plan.buckets) emptyList() else {
                val income = com.leftovers.app.data.bucketBase(s.plan.bucketIncome, items.totalOf(TxType.INCOME), budget)
                val saved = deposits.filter { it.epochDay in cycle.start.toEpochDay()..cycle.end.toEpochDay() }.sumOf { it.amountMinor }
                com.leftovers.app.data.bucketUse(income, items, categories, saved)
            },
            entries = items.filter { it.type == TxType.EXPENSE && !it.outOfBudget }
                .sortedWith(compareByDescending<TransactionItem> { it.epochDay }.thenByDescending { it.createdAt }).take(5),
            entryCount = items.count { it.type == TxType.EXPENSE && !it.outOfBudget },
            rows = categories.filter { it.type == TxType.EXPENSE }
                .map { CategoryBudgetRow(it, spentByCategory[it.id] ?: 0L) }
                // Categories with a limit first, then the ones you spend most on.
                .sortedWith(compareByDescending<CategoryBudgetRow> { it.category.budgetMinor != null }.thenByDescending { it.spent }),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetsUiState())

    fun setCategoryBudget(categoryId: Long, minor: Long?) {
        viewModelScope.launch { repository.setCategoryBudget(categoryId, minor) }
    }
}

@Composable
fun BudgetsScreen(
    onBack: () -> Unit,
    onEditPlan: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenGoals: () -> Unit,
    /** Opens the add screen, given the note to start with (the envelope's tag, when the budget is one). */
    onAdd: (String) -> Unit = {},
    /** Activity on what this budget counts: spending, or an envelope's tag. */
    onSeeEntries: (tag: String?) -> Unit = {},
    onOpenEntry: (Long) -> Unit = {},
    viewModel: BudgetsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val context = LocalContext.current
    var editing by remember { mutableStateOf<Category?>(null) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun askForNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val envelopeTag = LocalEnvelopeTag.current
    GlassScreen(
        title = "Budget",
        subtitle = state.month.label(),
        onBack = onBack,
        actions = { com.leftovers.app.ui.components.RoundButton(Lucide.Plus, "Add an entry", { onAdd(envelopeTag?.let { "#$it" }.orEmpty()) }) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 12.dp, bottom = 40.dp),
        ) {
            // Until it loads there's nothing to show; drawing the defaults would flash "No budget yet".
            if (!state.loaded) return@LazyColumn
            if (!state.plan.isSet) {
                item {
                    Glass(Modifier.sharedContainer("budget").fillMaxWidth(), strong = true, shape = RoundedCornerShape(32.dp)) {
                        Column(Modifier.padding(24.dp)) {
                            IconTile(Lucide.Target, c.accent, size = 48.dp)
                            Spacer(Modifier.height(16.dp))
                            Text("No budget yet", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                            Spacer(Modifier.height(6.dp))
                            Text("Category limits still work on their own, but a budget gives you a daily allowance.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                            Spacer(Modifier.height(20.dp))
                            PrimaryButton("Create budget", onEditPlan, Modifier.fillMaxWidth())
                        }
                    }
                }
            } else {
                item {
                    val left = com.leftovers.app.data.leftToShow(state.overallBudget, state.totalSpent, state.available)
                    val byBalance = left < state.overallBudget - state.totalSpent
                    val used = if (state.overallBudget > 0) state.totalSpent.toFloat() / state.overallBudget else 1f
                    // Tapping the gauge opens the budget editor.
                    Glass(Modifier.sharedContainer("budget").fillMaxWidth().appear(0), strong = true, shape = RoundedCornerShape(32.dp), onClick = onEditPlan) {
                        // A small pencil says the card opens the budget editor.
                        Icon(
                            Lucide.Pencil,
                            contentDescription = "Edit budget",
                            tint = c.textSecondary,
                            modifier = Modifier.align(Alignment.TopEnd).padding(18.dp).size(18.dp),
                        )
                        Column(Modifier.fillMaxWidth().padding(vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Gauge(used, Modifier.size(240.dp), thickness = 16.dp) {
                                Column(Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(if (left >= 0) "Left" else "Over by", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                                    RollingText(money.format(abs(left)), MaterialTheme.typography.displaySmall, if (left >= 0) c.textPrimary else c.negative)
                                    Text("Spent ${money.format(state.totalSpent)} of ${money.format(state.overallBudget)}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary, textAlign = TextAlign.Center)
                                    if (byBalance) Text("Up to your balance", style = MaterialTheme.typography.labelSmall, color = c.accent, textAlign = TextAlign.Center)
                                }
                            }
                            val b = state.breakdown
                            if (b.income > 0 || b.carried > 0) {
                                Text(
                                    buildString {
                                        append("${money.format(b.planned)} plan")
                                        if (b.income > 0) append(" + ${money.format(b.income)} extra income")
                                        if (b.carried > 0) append(" + ${money.format(b.carried)} carried over")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                )
                            }
                        }
                    }
                }
                item {
                    Row(Modifier.padding(top = 12.dp).appear(1), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val today = state.today
                        StatTile("Daily", money.formatWhole(today?.dailyLimit ?: 0), Modifier.weight(1f))
                        StatTile(
                            if ((today?.leftToday ?: 0) < 0) "Over today" else "Left today",
                            money.formatWhole(abs(today?.leftToday ?: 0)),
                            Modifier.weight(1f),
                        )
                        StatTile("Days left", state.daysLeft.toString(), Modifier.weight(1f))
                    }
                }
            }

            if (state.pendingSubscriptions > 0 || state.goalsMonthly > 0) {
                item { SectionHeader("Set aside", Modifier.appear(2)) }
                item {
                    Glass(Modifier.fillMaxWidth().appear(2)) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            if (state.pendingSubscriptions > 0) {
                                ListRow(
                                    "Bills still due this month",
                                    subtitle = "Already removed from your daily allowance",
                                    leading = { IconTile(Lucide.Repeat, c.textPrimary, size = 42.dp) },
                                    trailing = { Text(money.format(state.pendingSubscriptions), style = MaterialTheme.typography.titleSmall, color = c.textPrimary) },
                                    onClick = onOpenSubscriptions,
                                )
                            }
                            if (state.pendingSubscriptions > 0 && state.goalsMonthly > 0) RowDivider()
                            if (state.goalsMonthly > 0) {
                                ListRow(
                                    "Savings goals",
                                    subtitle = "Leave this unspent to stay on track",
                                    leading = { IconTile(Lucide.PiggyBank, c.textPrimary, size = 42.dp) },
                                    trailing = { Text("${money.format(state.goalsMonthly)}/mo", style = MaterialTheme.typography.titleSmall, color = c.textPrimary) },
                                    onClick = onOpenGoals,
                                )
                            }
                        }
                    }
                }
            }

            if (state.buckets.isNotEmpty()) {
                item { SectionHeader("50/30/20", Modifier.appear(2)) }
                item {
                    Glass(Modifier.fillMaxWidth().appear(2)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            if (state.buckets.all { it.allowed == 0L }) {
                                Text("Log this month's income, or set it in Budget plan, to see your 50/30/20.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            }
                            state.buckets.forEach { b ->
                                val save = b.bucket == com.leftovers.app.data.Bucket.SAVE
                                // Savings is a target to reach; needs and wants are limits not to pass.
                                val over = !save && b.used > b.allowed && b.allowed > 0
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("${b.bucket.label} · ${b.bucket.share}%", style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.weight(1f))
                                        Text(
                                            "${money.formatWhole(b.used)} of ${money.formatWhole(b.allowed)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = when { over -> c.negative; save && b.used >= b.allowed && b.allowed > 0 -> c.positive; else -> c.textSecondary },
                                        )
                                    }
                                    ProgressLine(if (b.allowed > 0) b.used.toFloat() / b.allowed else 0f)
                                }
                            }
                        }
                    }
                }
            }

            // What's used it so far (#61): the latest, with all of them a tap away.
            if (state.plan.isSet && state.entries.isNotEmpty()) {
                item {
                    SectionHeader(
                        if (state.plan.envelope) "In this budget" else "Spent this budget",
                        Modifier.appear(2),
                        action = if (state.entryCount > state.entries.size) "See all ${state.entryCount}" else "See all",
                        onAction = { onSeeEntries(envelopeTag) },
                    )
                }
                item {
                    Glass(Modifier.fillMaxWidth().appear(2)) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            state.entries.forEachIndexed { i, e ->
                                if (i > 0) RowDivider()
                                com.leftovers.app.ui.components.ListRow(
                                    com.leftovers.app.data.noteText(e.note).ifBlank { e.categoryName },
                                    // Named after its category already when it has no note: then only the day.
                                    subtitle = if (com.leftovers.app.data.noteText(e.note).isBlank()) e.date.friendlyLabel() else e.categoryName + " · " + e.date.friendlyLabel(),
                                    leading = { com.leftovers.app.ui.components.CategoryIcon(e.categoryEmoji, e.categoryColor, size = 38.dp) },
                                    trailing = { Text(money.format(e.amountMinor), style = MaterialTheme.typography.titleSmall, color = c.textPrimary) },
                                    onClick = { onOpenEntry(e.id) },
                                )
                            }
                        }
                    }
                }
            }
            item { SectionHeader("Category limits", Modifier.appear(3)) }
            item {
                Glass(Modifier.fillMaxWidth().appear(3)) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        state.rows.forEachIndexed { i, row ->
                            if (i > 0) RowDivider()
                            CategoryLimitRow(row) { editing = row.category }
                        }
                    }
                }
            }
        }
    }

    editing?.let { category ->
        AmountDialog(
            title = category.name,
            initialMinor = category.budgetMinor,
            onDismiss = { editing = null },
            onSave = {
                viewModel.setCategoryBudget(category.id, it)
                if (it != null) askForNotificationsIfNeeded()
                editing = null
            },
        )
    }
}

@Composable
private fun CategoryLimitRow(row: CategoryBudgetRow, onClick: () -> Unit) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val budget = row.category.budgetMinor
    Column(
        Modifier
            .fillMaxWidth()
            .pressable(onClick, pressedScale = 0.985f)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(row.category.emoji, row.category.color, size = 42.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(row.category.name, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1)
                Text(
                    if (budget != null) "${money.format(row.spent)} of ${money.format(budget)}" else "No limit · tap to set",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }
            Text(money.format(row.spent), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
        }
        if (budget != null && budget > 0) {
            Spacer(Modifier.height(10.dp))
            ProgressLine(row.spent.toFloat() / budget, Modifier.padding(start = 56.dp), height = 4.dp)
        }
    }
}
