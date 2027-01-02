package com.leftovers.app.ui.screens

import com.leftovers.app.data.billsToPay
import com.leftovers.app.data.heldBack
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leftovers.app.R
import com.leftovers.app.data.availableFor
import com.leftovers.app.data.billsOn
import com.leftovers.app.data.BudgetMode
import com.leftovers.app.data.BudgetPlan
import com.leftovers.app.data.GoalWithSaved
import com.leftovers.app.data.PlanningRepository
import com.leftovers.app.data.YearSplit
import com.leftovers.app.data.openBalances
import com.leftovers.app.data.RecurringItem
import com.leftovers.app.data.SettingsRepository
import com.leftovers.app.data.TransactionRepository
import com.leftovers.app.data.TxType
import com.leftovers.app.data.dailyBudget
import com.leftovers.app.data.pendingExpenses
import com.leftovers.app.data.totalOf
import com.leftovers.app.ui.AppViewModelProvider
import com.leftovers.app.ui.components.CategoryIcon
import com.leftovers.app.ui.components.DockClearance
import com.leftovers.app.ui.components.Gauge
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.GlassScreen
import com.leftovers.app.ui.components.IconTile
import com.leftovers.app.ui.components.ListRow
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.ProgressLine
import com.leftovers.app.ui.components.RollingText
import com.leftovers.app.ui.components.RowDivider
import com.leftovers.app.ui.components.SectionHeader
import com.leftovers.app.ui.components.appear
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.LocalMoney
import com.leftovers.app.util.friendlyLabel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import kotlin.math.abs

data class PlanUiState(
    val loaded: Boolean = false,
    val plan: BudgetPlan = BudgetPlan(),
    val budget: Long = 0,
    val spent: Long = 0,
    val dailyLimit: Long = 0,
    /** The money there is to spend ([availableFor]), or null when the balances aren't kept. */
    val available: Long? = null,
    /** How much of the budget's days have gone, today included: where spending would be at an even pace. */
    val pace: Float? = null,
    val recurring: List<RecurringItem> = emptyList(),
    val goals: List<GoalWithSaved> = emptyList(),
    val owedToYou: Long = 0,
    val youOwe: Long = 0,
)

class PlanViewModel(
    repository: TransactionRepository,
    settings: SettingsRepository,
    planning: PlanningRepository,
    accounts: com.leftovers.app.data.AccountRepository,
) : ViewModel() {
    val state: StateFlow<PlanUiState> = combine(
        repository.allTransactions,
        settings.settings,
        planning.recurring,
        planning.goals,
        combine(planning.debts, accounts.accounts, ::Pair),
    ) { all, s, recurring, goals, (debts, accountList) ->
        val open = debts.openBalances()
        val cycle = s.plan.cycleOf(java.time.LocalDate.now())
        val items = all.filter { it.date in cycle }
        val budget = s.plan.budgetFor(cycle.month, all)
        val available = accountList.availableFor(s.plan, debts.heldBack())
        PlanUiState(
            loaded = true,
            available = available,
            plan = s.plan,
            budget = budget,
            spent = items.filter { !it.outOfBudget }.totalOf(TxType.EXPENSE),
            dailyLimit = dailyBudget(
                budget, items, if (s.plan.envelope) 0L else recurring.pendingExpenses(cycle), periodEnd = cycle.end,
                billsToday = if (s.plan.envelope) 0L else items.billsOn(java.time.LocalDate.now(), recurring),
                // The same as Home: never more than the money there is (#87).
                available = available,
            )?.dailyLimit ?: 0,
            pace = run {
                val days = (cycle.end.toEpochDay() - cycle.start.toEpochDay() + 1).toFloat()
                val gone = (java.time.LocalDate.now().toEpochDay() - cycle.start.toEpochDay() + 1).toFloat()
                (gone / days).takeIf { days > 0 }?.coerceIn(0f, 1f)
            },
            // Scheduled one-offs (#68) are on Home, not counted as subscriptions here.
            recurring = recurring.filterNot { it.once },
            goals = goals,
            owedToYou = open.filter { it.netMinor > 0 }.sumOf { it.netMinor },
            youOwe = open.filter { it.netMinor < 0 }.sumOf { -it.netMinor },
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanUiState())
}

@Composable
fun PlanScreen(
    onOpenBudget: () -> Unit,
    onEditPlan: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenGoal: (Long) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenDebts: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenShopping: () -> Unit = {},
    viewModel: PlanViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = LocalAppColors.current
    val money = LocalMoney.current

    GlassScreen(
        title = stringResource(R.string.plan_title),
        onBack = null,
        actions = { com.leftovers.app.ui.components.RoundButton(Lucide.Settings, stringResource(R.string.plan_settings_cd), onOpenSettings) },
    ) { padding ->
        if (!state.loaded) return@GlassScreen
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 12.dp, bottom = DockClearance),
        ) {
            item {
                if (state.plan.isSet) {
                    BudgetHero(state, onOpenBudget, Modifier.appear(0))
                } else {
                    Glass(Modifier.fillMaxWidth().appear(0), strong = true, shape = RoundedCornerShape(32.dp)) {
                        Column(Modifier.padding(24.dp)) {
                            IconTile(Lucide.Target, c.accent, size = 48.dp)
                            Spacer(Modifier.height(16.dp))
                            Text(stringResource(R.string.plan_set_budget_title), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                stringResource(R.string.plan_set_budget_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textSecondary,
                            )
                            Spacer(Modifier.height(20.dp))
                            PrimaryButton(stringResource(R.string.plan_create_budget), onEditPlan, Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.plan_section_subscriptions), Modifier.appear(1)) }
            item {
                // Payments and recurring income both count; yearly ones as their monthly share, like the Subscriptions screen.
                val active = state.recurring.filter { it.active }
                val out = active.filter { it.type == TxType.EXPENSE }.sumOf { it.toRecurring().monthlyShareMinor }
                val incoming = active.filter { it.type == TxType.INCOME }.sumOf { it.toRecurring().monthlyShareMinor }
                Glass(Modifier.fillMaxWidth().appear(1), onClick = { onOpenSubscriptions() }) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        ListRow(
                            title = when {
                                active.isEmpty() -> stringResource(R.string.plan_subs_empty_title)
                                out > 0 -> stringResource(R.string.plan_subs_out_monthly, money.formatWhole(out))
                                else -> stringResource(R.string.plan_subs_in_monthly, money.formatWhole(incoming))
                            },
                            subtitle = when {
                                active.isEmpty() -> stringResource(R.string.plan_subs_empty_subtitle)
                                out > 0 && incoming > 0 -> pluralStringResource(R.plurals.plan_subs_active_with_income, active.size, active.size, money.formatWhole(incoming))
                                else -> pluralStringResource(R.plurals.plan_subs_active, active.size, active.size)
                            },
                            leading = { IconTile(Lucide.Repeat, c.textPrimary, size = 42.dp) },
                            trailing = { Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp)) },
                        )
                        active.sortedBy { it.toRecurring().nextChargeDate() }.take(3).forEach { r ->
                            val income = r.type == TxType.INCOME
                            RowDivider()
                            ListRow(
                                title = r.name,
                                subtitle = stringResource(R.string.plan_subs_next_date, r.toRecurring().nextChargeDate().friendlyLabel()),
                                leading = { CategoryIcon(r.categoryEmoji, r.categoryColor, size = 42.dp) },
                                trailing = {
                                    Text(
                                        (if (income) "+" else "") + money.format(r.amountMinor),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (income) c.positive else c.textPrimary,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // What's left to buy, between what's planned to pay (subscriptions) and what's saved for (goals).
            item { SectionHeader(stringResource(R.string.plan_section_shopping), Modifier.appear(2)) }
            item { ShoppingCard(onOpenShopping, Modifier.appear(2)) }

            item { SectionHeader(stringResource(R.string.plan_section_goals), Modifier.appear(2), action = if (state.goals.isEmpty()) null else stringResource(R.string.plan_goals_all), onAction = onOpenGoals) }
            if (state.goals.isEmpty()) {
                item {
                    Glass(Modifier.fillMaxWidth().appear(2), onClick = onOpenGoals) {
                        ListRow(
                            title = stringResource(R.string.plan_goals_empty_title),
                            subtitle = stringResource(R.string.plan_goals_empty_subtitle),
                            leading = { IconTile(Lucide.PiggyBank, c.textPrimary, size = 42.dp) },
                            trailing = { Icon(Lucide.Plus, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(20.dp)) },
                        )
                    }
                }
            } else {
                item {
                    Glass(Modifier.fillMaxWidth().appear(2)) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            state.goals.forEachIndexed { i, g ->
                                if (i > 0) RowDivider()
                                GoalRow(g) { onOpenGoal(g.id) }
                            }
                        }
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.plan_section_more), Modifier.appear(3)) }
            item {
                Glass(Modifier.fillMaxWidth().appear(3)) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        ListRow(
                            stringResource(R.string.plan_debts_title),
                            subtitle = when {
                                state.owedToYou > 0 && state.youOwe > 0 -> stringResource(R.string.plan_debts_both, money.format(state.owedToYou), money.format(state.youOwe))
                                state.owedToYou > 0 -> stringResource(R.string.plan_debts_owed_to_you, money.format(state.owedToYou))
                                state.youOwe > 0 -> stringResource(R.string.plan_debts_you_owe, money.format(state.youOwe))
                                else -> stringResource(R.string.plan_debts_empty_subtitle)
                            },
                            leading = { IconTile(Lucide.HandCoins, c.textPrimary, size = 42.dp) },
                            trailing = { Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp)) },
                            onClick = onOpenDebts,
                        )
                        RowDivider()
                        ListRow(
                            stringResource(R.string.plan_categories_title),
                            subtitle = stringResource(R.string.plan_categories_subtitle),
                            leading = { IconTile(Lucide.Tag, c.textPrimary, size = 42.dp) },
                            trailing = { Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp)) },
                            onClick = onOpenCategories,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun localizedPeriodName(days: Int): String = when {
    days == 7 -> stringResource(R.string.plan_period_every_week)
    days % 7 == 0 -> pluralStringResource(R.plurals.plan_period_every_n_weeks, days / 7, days / 7)
    days == 1 -> stringResource(R.string.plan_period_every_day)
    else -> pluralStringResource(R.plurals.plan_period_every_n_days, days, days)
}

@Composable
private fun localizedSplitTitle(split: YearSplit): String = when (split) {
    YearSplit.EVEN -> stringResource(R.string.plan_split_even)
    YearSplit.SMART -> stringResource(R.string.plan_split_smart)
    YearSplit.CUSTOM -> stringResource(R.string.plan_split_custom)
}

@Composable
private fun planSummary(plan: BudgetPlan): String {
    val money = LocalMoney.current
    return when {
        !plan.isSet -> stringResource(R.string.plan_budget_not_set)
        plan.mode == BudgetMode.MONTHLY -> stringResource(R.string.plan_budget_monthly_summary, money.format(plan.monthlyMinor))
        plan.mode == BudgetMode.PERIOD -> stringResource(R.string.plan_budget_period_summary, money.format(plan.periodMinor), localizedPeriodName(plan.periodDays))
        plan.mode == BudgetMode.RANGE -> {
            val until = plan.rangeTo?.format(java.time.format.DateTimeFormatter.ofPattern("d MMM")) ?: ""
            val tag = plan.rangeTag
            if (tag != null) {
                stringResource(R.string.plan_budget_range_tagged_summary, tag, money.format(plan.rangeMinor), until)
            } else {
                stringResource(R.string.plan_budget_range_summary, money.format(plan.rangeMinor), until)
            }
        }
        else -> stringResource(R.string.plan_budget_yearly_summary, money.format(plan.yearlyMinor), localizedSplitTitle(plan.split))
    }
}

@Composable
private fun BudgetHero(state: PlanUiState, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val left = com.leftovers.app.data.leftToShow(state.budget, state.spent, state.available)
    val byBalance = left < state.budget - state.spent
    val used = if (state.budget > 0) state.spent.toFloat() / state.budget else 1f
    Glass(modifier.fillMaxWidth(), strong = true, shape = RoundedCornerShape(32.dp), onClick = onOpen) {
        Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Gauge(used, Modifier.size(220.dp), pace = state.pace?.takeIf { state.budget > 0 }) {
                Column(Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (left < 0) stringResource(R.string.plan_over_budget)
                        else if (state.plan.mode == BudgetMode.MONTHLY || state.plan.mode == BudgetMode.YEARLY) stringResource(R.string.plan_left_this_month)
                        else stringResource(R.string.plan_left_to_spend),
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textSecondary,
                    )
                    RollingText(money.format(abs(left)), MaterialTheme.typography.headlineLarge, if (left >= 0) c.textPrimary else c.negative)
                    Text(if (byBalance) stringResource(R.string.plan_up_to_balance) else stringResource(R.string.plan_of_budget, money.format(state.budget)), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    if (state.plan.mode != BudgetMode.MONTHLY) Text(planSummary(state.plan), style = MaterialTheme.typography.labelSmall, color = c.textTertiary, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.plan_daily_allowance), style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Text(money.formatWhole(state.dailyLimit), style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false, autoSize = com.leftovers.app.ui.components.fitTo(MaterialTheme.typography.titleMedium), color = c.textPrimary)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(stringResource(R.string.plan_used), style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Text("${(used * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = c.textPrimary, textAlign = TextAlign.End)
                    // What the mark on the ring means: ahead of it is spending faster than the days are going.
                    state.pace?.takeIf { state.budget > 0 }?.let { p ->
                        val ahead = used > p + 0.03f
                        Text(
                            if (ahead) stringResource(R.string.plan_pace_fast) else stringResource(R.string.plan_pace_on_track),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ahead) c.warning else c.positive,
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GoalRow(g: GoalWithSaved, onClick: () -> Unit) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    Column(
        Modifier
            .fillMaxWidth()
            .pressable(onClick, pressedScale = 0.985f)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(g.emoji, g.color, size = 42.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(g.name, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1)
                Text(
                    if (g.reached) stringResource(R.string.plan_goal_reached) else stringResource(R.string.plan_goal_monthly_needed, money.format(g.monthlyNeeded())),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    maxLines = 1,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(money.format(g.savedMinor), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text("${(g.fraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
            }
        }
        Spacer(Modifier.height(10.dp))
        ProgressLine(g.fraction, Modifier.padding(start = 56.dp), color = Color(g.color), height = 4.dp)
    }
}