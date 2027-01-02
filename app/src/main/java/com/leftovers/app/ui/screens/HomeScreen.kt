package com.leftovers.app.ui.screens

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.leftovers.app.R
import com.leftovers.app.data.billsToPay
import com.leftovers.app.data.heldBack
import com.leftovers.app.ui.components.privateAmount
import com.leftovers.app.ui.components.LocalUndo
import androidx.compose.foundation.layout.asPaddingValues
import com.leftovers.app.ui.components.frosted
import com.leftovers.app.ui.components.Haptics
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.TextButton
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import com.leftovers.app.data.billsOn
import com.leftovers.app.data.availableFor
import com.leftovers.app.data.AccountWithBalance
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.leftovers.app.ui.icons.CategoryIcons
import com.leftovers.app.ui.components.pressable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leftovers.app.data.AccountRepository
import com.leftovers.app.data.DailyBudget
import com.leftovers.app.data.GoalWithSaved
import com.leftovers.app.data.PlanningRepository
import com.leftovers.app.data.forecastMonthEnd
import com.leftovers.app.data.openBalances
import com.leftovers.app.data.RecurringItem
import com.leftovers.app.data.SettingsRepository
import com.leftovers.app.data.SmsRepository
import com.leftovers.app.data.SmsSuggestion
import com.leftovers.app.data.TransactionItem
import com.leftovers.app.data.TransactionRepository
import com.leftovers.app.data.TxType
import com.leftovers.app.data.dailyBudget
import com.leftovers.app.data.spentOn
import com.leftovers.app.data.moves
import com.leftovers.app.data.pendingExpenses
import com.leftovers.app.data.totalOf
import com.leftovers.app.ui.AppViewModelProvider
import com.leftovers.app.ui.components.CategoryIcon
import com.leftovers.app.ui.components.DockClearance
import com.leftovers.app.ui.components.EmptyState
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.IconTile
import com.leftovers.app.ui.components.ListRow
import com.leftovers.app.ui.components.LocalHazeState
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.ProgressLine
import com.leftovers.app.ui.components.RollingText
import com.leftovers.app.ui.components.RoundButton
import com.leftovers.app.ui.components.RowDivider
import com.leftovers.app.ui.components.SecondaryButton
import com.leftovers.app.ui.components.SectionHeader
import com.leftovers.app.ui.components.StatTile
import com.leftovers.app.ui.components.appear
import com.leftovers.app.ui.components.sharedContainer
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.LocalMoney
import com.leftovers.app.util.friendlyLabel
import com.leftovers.app.util.label
import com.leftovers.app.util.shortLabel
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlin.math.abs

data class HomeUiState(
    val loaded: Boolean = false,
    val month: YearMonth = YearMonth.now(),
    val budgetSet: Boolean = false,
    val today: DailyBudget? = null,
    val spentToday: Long = 0,
    val daysLeft: Int = 1,
    val monthSpent: Long = 0,
    val monthIncome: Long = 0,
    val upcoming: List<RecurringItem> = emptyList(),
    /** Transfers set to happen soon, every month or once (#97). */
    val upcomingTransfers: List<com.leftovers.app.data.RepeatingTransfer> = emptyList(),
    val goals: List<GoalWithSaved> = emptyList(),
    /** Everyone with money still owed either way, largest first. */
    val owed: List<com.leftovers.app.data.PersonBalance> = emptyList(),
    val recent: List<TransactionItem> = emptyList(),
    /** Money lent, borrowed or paid back among those six, newest first: shown in Recent, never in a total. */
    val recentLoans: List<com.leftovers.app.data.Debt> = emptyList(),
    /** Splits as one bill with their parts under them; off, every entry on its own. */
    val oneBill: Boolean = true,
    /** What people owe for bills split with them, by the entry (your share) each came from. */
    val shares: Map<Long, List<com.leftovers.app.data.Debt>> = emptyMap(),
    /** Entries not paid yet, by the entry: who's still to be paid, or still to pay. */
    val unpaid: Map<Long, com.leftovers.app.data.Debt> = emptyMap(),
    val smsSuggestions: List<SmsSuggestion> = emptyList(),
    /** Last month, when its recap hasn't been seen yet. */
    val recapMonth: YearMonth? = null,
    /** The version whose What's new was closed. */
    val whatsNewSeen: String? = null,
    /** A newer version the last check found, if it's still newer than this one is for the screen to say. */
    val updateFound: String? = null,
    /** The newer version already seen in Notices. */
    val updateSeen: String? = null,
    /** The one-time tip to show now, if any. */
    val tip: com.leftovers.app.data.Tips.Tip? = null,
    /** Whether to point out, over Recent, that an entry can be held to pick several. */
    val pickTip: Boolean = false,
    /** Last month's leftover, while the user hasn't decided whether to carry it over. */
    val carryPrompt: Long? = null,
    /** How much of [carryPrompt] carrying adds: all of it, up to a month's plan. */
    val carryAdds: Long = 0,
    /** The budget month [carryPrompt] would carry into: with a payday start it isn't always the calendar month. */
    val carryInto: YearMonth? = null,
    /** Sum of every account's balance; null until accounts load. */
    val balance: Long? = null,
    val accountCount: Int = 0,
    /** Where [balance] is heading by the end of the month; null early in the month. */
    val forecast: Long? = null,
    /** All accounts, for the picker on the balance card. */
    val accounts: List<AccountWithBalance> = emptyList(),
    /** The account Home is showing, or null for all of them. */
    val selectedAccount: AccountWithBalance? = null,
    /** Over today's allowance: show the new daily limit instead of how much over (#61). */
    val newDailyLimit: Boolean = false,
    /** Subscriptions marked paid by hand (#64) whose day has come, waiting for Paid or Skip. */
    val due: List<DueBill> = emptyList(),
    /** Every subscription, and every entry: to tell a detected payment that's a subscription's, paid late. */
    val recurring: List<RecurringItem> = emptyList(),
    val entries: List<TransactionItem> = emptyList(),
    /** For detected payments: the account they go to when none is named, and the rates last used for other currencies. */
    val defaultAccountId: Long? = null,
    val foreignRates: Map<String, String> = emptyMap(),
)

/** A subscription paid by hand whose day has come: which [month]'s, and its [date]. */
data class DueBill(val item: RecurringItem, val date: LocalDate)

class HomeViewModel(
    private val repository: TransactionRepository,
    private val settings: SettingsRepository,
    private val planning: PlanningRepository,
    private val sms: SmsRepository,
    private val accounts: AccountRepository,
) : ViewModel() {
    val state: StateFlow<HomeUiState> = combine(
        combine(repository.allTransactions, accounts.accounts, ::Pair),
        settings.settings,
        combine(planning.recurring, planning.debts, accounts.repeatingTransfers, ::Triple),
        planning.goals,
        sms.suggestions,
    ) { (all, accountList), s, (recurring, debts, repeating), goals, suggestions ->
        val month = YearMonth.now()
        val todayDate = LocalDate.now()
        val items = all.filter { YearMonth.from(it.date) == month }
        // The budget month, which can start on payday instead of the 1st (#34).
        val cycle = s.plan.cycleOf(todayDate)
        val budgetItems = all.filter { it.date in cycle }
        val budget = s.plan.budgetFor(cycle.month, all)
        val carryLeft = s.plan.pendingCarry(cycle.month, all)
        // Like switching wallets: the balance, spent, income and recent entries follow the chosen account.
        // The budget and safe-to-spend stay for all money together.
        val selected = accountList.firstOrNull { it.id == s.homeAccountId }
        val shownAll = if (selected == null) all else all.filter { it.accountId == selected.id }
        val shownMonth = if (selected == null) items else items.filter { it.accountId == selected.id }
        val recentSix = run {
            val mains = if (!s.splitsAsOneBill) shownAll else shownAll.filter { it.splitOf == null || shownAll.none { m -> m.id == it.splitOf } }
            val loans = debts.moves().filter { selected == null || it.accountId == selected.id }
            val rows = (mains.take(6).map { Triple(it.epochDay, it.createdAt, it as Any) } + loans.take(6).map { Triple(it.epochDay, it.createdAt, it as Any) })
                .sortedWith(compareByDescending<Triple<Long, Long, Any>> { it.first }.thenByDescending { it.second })
                .take(6)
            val kept = rows.mapNotNull { it.third as? TransactionItem }
            val entries = if (!s.splitsAsOneBill) kept else splitOrder(kept + shownAll.filter { p -> p.splitOf != null && kept.any { it.id == p.splitOf } })
            entries to rows.mapNotNull { it.third as? com.leftovers.app.data.Debt }
        }
        HomeUiState(
            loaded = true,
            month = month,
            budgetSet = s.plan.isSet,
            today = dailyBudget(
                budget, budgetItems, if (s.plan.envelope) 0L else recurring.pendingExpenses(cycle), periodEnd = cycle.end,
                billsToday = if (s.plan.envelope) 0L else budgetItems.billsOn(todayDate, recurring),
                // Never more than the accounts hold, or an envelope's own account (#87).
                available = accountList.availableFor(s.plan, debts.heldBack()),
            ),
            // Today's bills were set aside already, so they aren't counted against today (#74).
            // Something bought to last counts only today's share (#106), as in Safe to spend.
            spentToday = budgetItems.filter { !it.outOfBudget }.spentOn(todayDate, cycle.end) -
                (if (s.plan.isSet && !s.plan.envelope) items.billsOn(todayDate, recurring) else 0L),
            daysLeft = cycle.daysLeft(todayDate),
            monthSpent = shownMonth.totalOf(TxType.EXPENSE),
            monthIncome = shownMonth.totalOf(TxType.INCOME),
            // One that's due and waiting to be marked paid is under Due, not here.
            upcoming = recurring.filter { it.active && !(it.manual && it.toRecurring().dueMonth(todayDate) != null) }
                .sortedBy { it.toRecurring().nextChargeDate() }
                .filter { it.toRecurring().nextChargeDate() <= todayDate.plusDays(30) }
                .take(6),
            // Transfers set to happen in the next 30 days (#97), every month or once, soonest first.
            upcomingTransfers = repeating.filter { it.nextDate(todayDate) <= todayDate.plusDays(30) }.sortedBy { it.nextDate(todayDate) },
            goals = goals.filter { !it.reached }.take(5),
            owed = debts.openBalances().filter { it.open },
            // Six, newest first: entries (a split bill counting as one, with its parts under it as in Activity, #36)
            // and money lent, borrowed or paid back, from the account shown.
            recent = recentSix.first,
            recentLoans = recentSix.second,
            oneBill = s.splitsAsOneBill,
            shares = debts.filter { it.splitOf != null && !it.repayment && !it.unpaid }.groupBy { it.splitOf!! },
            unpaid = debts.filter { it.unpaid && !it.settled && it.splitOf != null }.associateBy { it.splitOf!! },
            smsSuggestions = suggestions,
            recapMonth = month.minusMonths(1).takeIf { prev ->
                todayDate.dayOfMonth <= 10 && s.recapSeen != prev.toString() && all.any { YearMonth.from(it.date) == prev }
            },
            carryPrompt = carryLeft,
            carryAdds = carryLeft?.let { s.plan.carryInto(cycle.month, it, all) } ?: 0,
            carryInto = cycle.month,
            whatsNewSeen = s.whatsNewSeen,
            updateFound = s.updateAvailable,
            updateSeen = s.updateSeen,
            balance = selected?.balanceMinor ?: accountList.filterNot { it.outOfTotal }.sumOf { it.balanceMinor },
            accountCount = accountList.size,
            // Bills and salary aren't tied to an account, so the forecast is only for all money together.
            forecast = if (selected == null) forecastMonthEnd(accountList.filterNot { it.outOfTotal }.sumOf { it.balanceMinor } - debts.billsToPay(), all, recurring, todayDate) else null,
            accounts = accountList,
            selectedAccount = selected,
            defaultAccountId = s.defaultAccountId,
            foreignRates = s.foreignRates,
            newDailyLimit = s.showNewDailyLimit,
            due = recurring.filter { it.active && it.manual }.mapNotNull { r ->
                r.toRecurring().dueDate(todayDate)?.let { DueBill(r, it) }
            }.sortedBy { it.date },
            recurring = recurring,
            entries = all,
            tip = com.leftovers.app.data.Tips.next(
                seen = s.tipsSeen,
                entries = all.size,
                planSet = s.plan.isSet,
                owed = debts.any { !it.unpaid },
                accounts = accountList.size,
                detecting = s.smsDetection,
            ),
            pickTip = com.leftovers.app.data.Tips.showPick(s.tipsSeen, all.size),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** The answer is for the month the card asked about: the one before [into], the budget month now. */
    fun answerCarry(into: YearMonth, carry: Boolean) {
        viewModelScope.launch { settings.setCarryChoice(into.minusMonths(1), carry) }
    }

    /** A one-off scheduled for later (#68), added today instead; Undo puts it back as scheduled. */
    fun addScheduledNow(item: RecurringItem, done: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val r = item.toRecurring()
            val id = planning.addScheduledNow(r)
            done {
                repository.getTransaction(id)?.let { repository.removeTransaction(it) }
                planning.saveRecurring(r)
            }
        }
    }

    fun cancelScheduled(item: RecurringItem, done: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val r = item.toRecurring()
            planning.deleteRecurring(r)
            done { planning.saveRecurring(r) }
        }
    }

    fun setSubscriptionActive(item: RecurringItem, active: Boolean) {
        viewModelScope.launch { planning.saveRecurring(item.toRecurring().copy(active = active)) }
    }

    fun settleUp(person: String, amountMinor: Long, accountId: Long?) {
        viewModelScope.launch { planning.settleUp(person, amountMinor, accountId, chosen = true) }
    }

    fun saveDebt(debt: com.leftovers.app.data.Debt) {
        viewModelScope.launch { planning.saveDebt(debt) }
    }

    fun settleDebt(debt: com.leftovers.app.data.Debt) {
        viewModelScope.launch { planning.settleEntry(debt) }
    }

    /** Takes a split bill's person off it, keeping the bill's total; [done] gets the Undo. */
    fun removeFromSplit(debt: com.leftovers.app.data.Debt, spread: Boolean, done: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch { done(planning.removeFromSplit(debt, spread) { repository.saveTransaction(it) }) }
    }

    fun deleteDebt(debt: com.leftovers.app.data.Debt) {
        viewModelScope.launch { planning.deleteDebt(debt) }
    }

    fun closeWhatsNew(version: String) {
        viewModelScope.launch { settings.setWhatsNewSeen(version) }
    }

    fun dismissSms(id: Long) {
        viewModelScope.launch { sms.dismiss(id) }
    }

    /** The category a detected payment would be added with: what was used for that payee before, else "Other". */
    suspend fun guessCategory(s: SmsSuggestion): com.leftovers.app.data.Category? {
        val categories = repository.categories.first()
        val past = repository.getAllTransactions().map { com.leftovers.app.util.MerchantMemory.Past(it.note, it.type, it.categoryId, it.epochDay, it.createdAt) }
        return guessFor(s, past, categories)
    }

    /**
     * The category each detected payment would be added with, by its id, for the icons on its row. Worked out once,
     * away from the screen, whenever the payments or entries change: going through every entry for each row as it
     * was drawn made Home stutter on the way in and when scrolled past.
     */
    val detectedCategories: StateFlow<Map<Long, com.leftovers.app.data.Category>> =
        combine(sms.suggestions, repository.allTransactions, repository.categories) { suggestions, all, categories ->
            if (suggestions.isEmpty()) emptyMap()
            else {
                val past = all.map { com.leftovers.app.util.MerchantMemory.Past(it.note, it.type, it.categoryId, it.epochDay, it.createdAt) }
                suggestions.mapNotNull { s -> guessFor(s, past, categories)?.let { s.id to it } }.toMap()
            }
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private fun guessFor(
        s: SmsSuggestion,
        past: List<com.leftovers.app.util.MerchantMemory.Past>,
        categories: List<com.leftovers.app.data.Category>,
    ): com.leftovers.app.data.Category? {
        val id = if (!s.isIncome) com.leftovers.app.util.AutoAdd.category(s.merchant, past, categories)
        else {
            val usable = categories.filter { it.type == TxType.INCOME && !it.hidden }
            com.leftovers.app.util.MerchantMemory.categoryFor(s.merchant, TxType.INCOME, past)?.takeIf { id -> usable.any { it.id == id } }
                ?: (usable.firstOrNull { it.name.equals("Other", ignoreCase = true) } ?: usable.firstOrNull())?.id
        }
        return categories.firstOrNull { it.id == id }
    }

    /** Review (swiped right): added as it reads, on its own day and account, with its usual category. [onDone] gets the Undo. */
    fun reviewAdd(s: SmsSuggestion, onDone: (suspend () -> Unit) -> Unit) {
        // Money between your own accounts goes in as a transfer.
        state.value.let { st -> com.leftovers.app.util.DetectedMoves.between(s, st.accounts, st.defaultAccountId) }?.let { return addMove(s, it, onDone) }
        viewModelScope.launch {
            val t = addDetected(s) ?: return@launch
            onDone {
                repository.removeTransaction(t)
                sms.putBack(s)
            }
        }
    }

    /**
     * Add all: every one of [list] added as it reads, with its usual category, and one Undo that takes them all back.
     * [onDone] gets how many were added, and the Undo.
     */
    fun addAllDetected(list: List<SmsSuggestion>, onDone: (Int, suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val added = list.mapNotNull { s -> addDetected(s)?.let { it to s } }
            onDone(added.size) {
                added.forEach { (t, s) ->
                    repository.removeTransaction(t)
                    sms.putBack(s)
                }
            }
        }
    }

    /**
     * Money between your own accounts, as a transfer from one to the other, on its own day: neither spending nor
     * income. [onDone] gets the Undo.
     */
    fun addMove(s: SmsSuggestion, between: com.leftovers.app.util.DetectedMoves.Between, onDone: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val t = com.leftovers.app.data.Transfer(
                fromAccountId = between.from.id,
                toAccountId = between.to.id,
                amountMinor = s.amountMinor,
                epochDay = s.epochDay,
                note = s.merchant,
            )
            val id = accounts.addTransfer(t)
            sms.dismiss(s.id)
            onDone {
                accounts.deleteTransfer(t.copy(id = id))
                sms.putBack(s)
            }
        }
    }

    /**
     * A detected payment as an entry, on its own day and account, with the category it had before. One in another
     * currency is added at the rate last used for it, keeping what was paid in that currency; with no rate yet, it
     * isn't added (it opens to be checked instead).
     */
    private suspend fun addDetected(s: SmsSuggestion): com.leftovers.app.data.Transaction? {
        val st = settings.settings.first()
        val amount = com.leftovers.app.util.DetectedMoves.inAppCurrency(s, st.foreignRates) ?: return null
        val category = guessCategory(s) ?: return null
        val account = s.accountId ?: st.defaultAccountId
        val t = com.leftovers.app.data.Transaction(
            amountMinor = amount,
            foreignMinor = s.currency?.let { s.amountMinor },
            foreignCurrency = s.currency,
            type = if (s.isIncome) TxType.INCOME else TxType.EXPENSE,
            categoryId = category.id,
            epochDay = s.epochDay,
            note = s.merchant,
            accountId = account,
        )
        val id = repository.saveTransaction(t)
        sms.dismiss(s.id)
        return t.copy(id = id)
    }

    /** Review (swiped left): not added. [onDone] gets the Undo. */
    fun reviewSkip(s: SmsSuggestion, onDone: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            sms.dismiss(s.id)
            onDone { sms.putBack(s) }
        }
    }

    /**
     * A detected payment that is [match]'s person paying you back (or you paying them): settled against what's
     * open with them instead of becoming income or spending. [onDone] gets the Undo.
     */
    fun paidBack(s: SmsSuggestion, match: com.leftovers.app.util.Payback.Match, onDone: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val undoDebts = planning.recordPayback(match.person, s.amountMinor, s.accountId, s.epochDay)
            sms.dismiss(s.id)
            onDone {
                undoDebts()
                sms.putBack(s)
            }
        }
    }

    /** [d] paid: an entry for what was really paid, and on which day. [onDone] gets the Undo. */
    fun payDue(d: DueBill, amountMinor: Long, epochDay: Long, accountId: Long?, onDone: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val r = d.item.toRecurring()
            val id = planning.payRecurring(r, d.date, amountMinor, epochDay, accountId)
            onDone { planning.unpayRecurring(r, id) }
        }
    }

    /**
     * [item]'s next charge paid before its day (#85): logged now, on [epochDay], and that month counts as done, so it
     * isn't logged again on its day or set aside from the budget. The day it's due stays as it is. [onDone] gets the Undo.
     */
    fun payEarly(item: RecurringItem, amountMinor: Long, epochDay: Long, accountId: Long?, moveTo: Int? = null, onDone: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            onDone(planning.payRecurringEarly(item.toRecurring(), amountMinor, epochDay, accountId, moveTo))
        }
    }

    /** [d] not paid this time: no entry, and it's no longer due. */
    fun skipDue(d: DueBill, onDone: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val r = d.item.toRecurring()
            planning.skipRecurring(r, d.date)
            onDone { planning.unpayRecurring(r, null) }
        }
    }

    /**
     * A detected payment that's [m]'s subscription, paid later or earlier than its day: the entry it logged moves to
     * the real day, with the real amount and account, instead of a second one being added.
     */
    fun movePayment(s: SmsSuggestion, m: com.leftovers.app.data.SubscriptionMatch.Match, onDone: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val before = m.entry.toTransaction()
            repository.saveTransaction(before.copy(epochDay = s.epochDay, amountMinor = s.amountMinor, accountId = s.accountId ?: before.accountId))
            sms.dismiss(s.id)
            onDone {
                repository.saveTransaction(before)
                sms.putBack(s)
            }
        }
    }

    /**
     * A detected payment that's the one [w]'s subscription waits for: logged as that month's, with the real amount,
     * day and account, and the suggestion goes.
     */
    fun linkPayment(s: SmsSuggestion, w: com.leftovers.app.data.SubscriptionMatch.Waiting, onDone: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val r = w.subscription.toRecurring()
            val id = planning.payRecurring(r, w.charge, s.amountMinor, s.epochDay, s.accountId)
            sms.dismiss(s.id)
            onDone {
                planning.unpayRecurring(r, id)
                sms.putBack(s)
            }
        }
    }

    fun showAccount(id: Long?) {
        viewModelScope.launch { settings.setHomeAccount(id) }
    }

    /** A tip closed or followed: it doesn't come back. */
    fun tipSeen(key: String) {
        viewModelScope.launch { settings.tipSeen(key) }
    }
}

@Composable
fun HomeScreen(
    onOpenBudget: () -> Unit,
    /** Opens Activity on spending, income, or everything (null). */
    /** Opens Activity on spending, income or everything (null), for the account Home is showing. */
    onOpenActivity: (type: TxType?, accountId: Long?) -> Unit,
    /** Opens Subscriptions on payments, or on recurring income when true. */
    onOpenSubscriptions: (income: Boolean) -> Unit,
    onOpenGoal: (Long) -> Unit,
    onOpenGoals: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
    /** A transfer, opened on the Transfer page to change or delete it. */
    onEditTransfer: (Long) -> Unit = {},
    /** An entry's bag, opened in Activity (#102). */
    onOpenBag: ((String) -> Unit)? = null,
    onReviewSms: (SmsSuggestion) -> Unit,
    onOpenRecap: (YearMonth) -> Unit,
    onOpenAccounts: () -> Unit,
    /** Opens the add screen's Transfer page, from (or to) the account shown; null for all accounts. */
    onTransfer: (Long?) -> Unit = {},
    onOpenAssistant: () -> Unit,
    onOpenNotices: () -> Unit,
    onOpenDetection: () -> Unit = {},
    onOpenDebts: () -> Unit = {},
    /** Something this person bought you: the add screen, with them as who paid. */
    onPaidFor: (String) -> Unit = {},
    onOpenShopping: () -> Unit = {},
    /** Opens every detected payment, when there are more than Home lists. */
    onOpenDetected: () -> Unit = {},
    /** Opens Subscriptions on this one: its day in the calendar, and its details. */
    onOpenSubscription: (RecurringItem) -> Unit = { onOpenSubscriptions(it.type == TxType.INCOME) },
    viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val shoppingItems by (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.leftovers.app.LeftoversApp)
        .container.shopping.items.collectAsStateWithLifecycle(initialValue = emptyList())
    val toBuy = shoppingItems.any { !it.inCart }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = LocalAppColors.current
    val res = androidx.compose.ui.platform.LocalResources.current
    val versionContext = androidx.compose.ui.platform.LocalContext.current
    val freshInstall = remember { com.leftovers.app.util.WhatsNew.freshInstall(versionContext) }
    val update = remember(state.updateFound) {
        com.leftovers.app.util.UpdateCheck.decode(state.updateFound)
            ?.takeIf { com.leftovers.app.util.UpdateCheck.isNewerThanInstalled(versionContext, it) }
    }
    // What's new pops up once after each update; a fresh install starts without it.
    // Once per feature version, the first time the app opens after updating to it (not again for its pre-releases or
    // Dev builds): after that it's in Updates → Highlights. Seen before this change, the full version was kept.
    // Kept as "highlights:1.10": what the old What's new sheet left ("1.10.0-dev.185") isn't the page having been seen.
    // The page's own version, not the app's: 1.10.1 brought no new page, so it doesn't open again after updating.
    // A new edition of the same version's page (sections added in a pre-release) opens it once more.
    val seenKey = com.leftovers.app.util.WhatsNew.seenKey
    if (state.loaded && state.whatsNewSeen != seenKey && !freshInstall) {
        WhatsNewDialog { viewModel.closeWhatsNew(seenKey) }
    }
    val money = LocalMoney.current
    if (!state.loaded) return
    var owedOpen by remember { mutableStateOf<String?>(null) }
    // The tapped card steps out of the way until its pop-up shrinks back into it.
    var owedHidden by remember { mutableStateOf<String?>(null) }
    var hiddenSubscription by remember { mutableStateOf<Long?>(null) }
    // Where the tapped card was, for the pop-up to grow out of.
    var owedFrom by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var subscriptionFrom by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var editingDebt by remember { mutableStateOf<com.leftovers.app.data.Debt?>(null) }
    var settling by remember { mutableStateOf<String?>(null) }
    val view = androidx.compose.ui.platform.LocalView.current
    var viewingSubscription by remember { mutableStateOf<Long?>(null) }
    val upcomingBounds = remember { mutableMapOf<Long, androidx.compose.ui.geometry.Rect>() }
    // Tapping the balance opens a card with every account, to switch which one Home shows.
    var balanceOpen by remember { mutableStateOf(false) }
    var balanceHidden by remember { mutableStateOf(false) }
    var balanceFrom by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var balanceBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    if (balanceOpen) state.balance?.let { balance ->
        val selected = state.selectedAccount
        MorphCard(from = balanceFrom, onDismiss = { balanceOpen = false; balanceHidden = false }, onReveal = { balanceHidden = false }, onShown = { balanceHidden = true }) { close ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selected != null) CategoryIcon(selected.icon, selected.color, size = 52.dp) else IconTile(Lucide.Wallet, c.textPrimary, size = 52.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(selected?.name ?: stringResource(R.string.hs_total_balance), style = MaterialTheme.typography.titleLarge, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (selected != null) pluralStringResource(R.plurals.hs_one_of_accounts, state.accountCount, state.accountCount)
                        else pluralStringResource(R.plurals.hs_across_accounts, state.accountCount, state.accountCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(c.glass)
                    .border(1.dp, c.glassStrong, RoundedCornerShape(22.dp))
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Text(stringResource(R.string.hs_balance), style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                val own = state.selectedAccount?.takeIf { it.currency != null }
                Text(own?.shownBalance(money) ?: money.format(balance), style = MaterialTheme.typography.displaySmall, maxLines = 1, softWrap = false, autoSize = com.leftovers.app.ui.components.fitTo(MaterialTheme.typography.displaySmall), color = if (own?.shownNegative ?: (balance < 0)) c.negative else c.textPrimary, modifier = Modifier.privateAmount())
                state.forecast?.let { f ->
                    val end = state.month.atEndOfMonth().shortLabel()
                    Text(
                        stringResource(R.string.hs_forecast_by, money.formatWhole(f), end),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (f < 0) c.negative else c.textSecondary,
                        modifier = Modifier.padding(top = 2.dp).privateAmount(),
                    )
                }
            }
            // Which account Home shows; the one showing has a tick.
            if (state.accounts.size > 1) {
                Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                    val rows = listOf<AccountWithBalance?>(null) + state.accounts
                    rows.forEachIndexed { i, a ->
                        if (i > 0) RowDivider(inset = 50.dp)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .pressable({ viewModel.showAccount(a?.id) }, pressedScale = 0.98f)
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (a != null) CategoryIcon(a.icon, a.color, size = 36.dp) else IconTile(Lucide.Wallet, c.textSecondary, size = 36.dp)
                            Spacer(Modifier.width(14.dp))
                            Text(a?.name ?: stringResource(R.string.hs_all_accounts), style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val amount = a?.balanceMinor ?: state.accounts.filterNot { it.outOfTotal }.sumOf { it.balanceMinor }
                            Text(
                                a?.shownBalance(money, whole = true) ?: money.formatWhole(amount),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (a?.shownNegative ?: (amount < 0)) c.negative else c.textPrimary,
                                modifier = Modifier.privateAmount(),
                            )
                            Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterEnd) {
                                if (a?.id == selected?.id) Icon(Lucide.Check, contentDescription = stringResource(R.string.hs_showing_cd), tint = c.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            // Side by side when they fit; with a larger text or display size, Activity gets a line of its own
            // instead of squeezing its label onto two lines.
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val density = androidx.compose.ui.platform.LocalDensity.current
                val tight = maxWidth < (300 * density.fontScale).dp
                // Going to another page: it opens now, as the card goes, instead of after the card has shrunk back.
                fun leave(then: () -> Unit) {
                    balanceOpen = false
                    balanceHidden = false
                    then()
                }
                val accounts: @Composable (Modifier) -> Unit = { m -> SecondaryButton(stringResource(R.string.hs_accounts), { leave(onOpenAccounts) }, m) }
                val transfer: @Composable () -> Unit = {
                    if (state.accounts.size >= 2) RoundButton(Lucide.ArrowRightLeft, stringResource(R.string.hs_transfer_between_accounts_cd), { leave { onTransfer(selected?.id) } }, size = 56.dp)
                }
                val activity: @Composable (Modifier) -> Unit = { m -> PrimaryButton(stringResource(R.string.tab_activity), { leave { onOpenActivity(null, selected?.id) } }, m, icon = Lucide.ArrowUpRight) }
                if (tight) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            accounts(Modifier.weight(1f))
                            transfer()
                        }
                        activity(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        accounts(Modifier.weight(1f))
                        transfer()
                        activity(Modifier.weight(1f))
                    }
                }
            }
        }
    }
    // Tapping an entry opens a card about it; Edit there opens the full editor.
    val peek = rememberTransactionPeek()
    TransactionPeekCard(peek, onEdit = onOpenTransaction, onEditTransfer = onEditTransfer, onOpenBag = onOpenBag)
    // Holding a recent entry picks it, as in Activity: to group, delete or change them together (#102).
    val picking = rememberPicking()
    val pickHaptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val scheduledUndo = LocalUndo.current
    state.upcoming.firstOrNull { it.id == viewingSubscription }?.let { r ->
        SubscriptionCard(
            r,
            from = subscriptionFrom,
            accountName = state.accounts.firstOrNull { it.id == r.accountId }?.name,
            onDismiss = { viewingSubscription = null; hiddenSubscription = null },
            onReveal = { hiddenSubscription = null },
            onShown = { hiddenSubscription = r.id },
            onEdit = {
                viewingSubscription = null
                onOpenSubscription(r)
            },
            onSetActive = { viewModel.setSubscriptionActive(r, it) },
            onAddNow = { viewModel.addScheduledNow(r) { restore -> scheduledUndo.show(res.getString(R.string.hs_undo_added, r.name), restore) } },
            onCancel = { viewModel.cancelScheduled(r) { restore -> scheduledUndo.show(res.getString(R.string.hs_undo_cancelled, r.name), restore) } },
            accounts = state.accounts,
            onPaidEarly = { amount, day, account, moveTo ->
                viewModel.payEarly(r, amount, day, account, moveTo) { restore ->
                    scheduledUndo.show(res.getString(if (r.type == TxType.INCOME) R.string.hs_undo_received_early else R.string.hs_undo_paid_early, r.name), restore)
                }
            },
        )
    }

    // Tapping someone on Money owed: a card in the middle with everything about them, to edit or settle.
    state.owed.firstOrNull { it.person.equals(owedOpen, ignoreCase = true) }?.let { b ->
        val theyOwe = if (b.pendingOnly) b.entries.first().theyOwe else b.netMinor > 0
        val tone = if (theyOwe) c.positive else c.warning
        val entries = b.entries.sortedByDescending { it.epochDay }
        val lent = b.entries.filter { !it.repayment && !it.unpaid && it.amountMinor > 0 }.sumOf { it.amountMinor }
        val borrowed = b.entries.filter { !it.repayment && !it.unpaid && it.amountMinor < 0 }.sumOf { -it.amountMinor }
        // Bills not paid yet and income not received yet, said as what they are rather than as lending.
        val toReceive = b.entries.filter { !it.repayment && it.unpaid && it.amountMinor > 0 }.sumOf { it.amountMinor }
        val toPay = b.entries.filter { !it.repayment && it.unpaid && !it.paidFor && it.amountMinor < 0 }.sumOf { -it.amountMinor }
        // What they paid for you: off what they owe you, or yours to pay back.
        val paidForYou = b.entries.filter { !it.repayment && it.unpaid && it.paidFor }.sumOf { -it.amountMinor }
        val paidBack = b.entries.filter { it.repayment }.sumOf { abs(it.amountMinor) }
        // How it adds up, when there's more than one kind of entry.
        val parts = listOfNotNull(
            if (lent > 0) stringResource(R.string.hs_owed_part_lent, money.format(lent)) else null,
            if (borrowed > 0) stringResource(R.string.hs_owed_part_borrowed, money.format(borrowed)) else null,
            if (toReceive > 0) stringResource(R.string.hs_owed_part_to_receive, money.format(toReceive)) else null,
            if (toPay > 0) stringResource(R.string.hs_owed_part_to_pay, money.format(toPay)) else null,
            if (paidForYou > 0) stringResource(R.string.hs_owed_part_paid_for_you, money.format(paidForYou)) else null,
            if (paidBack > 0) stringResource(R.string.hs_owed_part_paid_back, money.format(paidBack)) else null,
        )
        MorphCard(from = owedFrom, onDismiss = { owedOpen = null; owedHidden = null }, onReveal = { owedHidden = null }, onShown = { owedHidden = owedOpen }) { close ->
                    // Who, and since when.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(52.dp).clip(CircleShape).background(tone.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(b.person.trim().take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = tone)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(b.person, style = MaterialTheme.typography.titleLarge, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                stringResource(
                                    R.string.hs_owed_since_entries,
                                    LocalDate.ofEpochDay(b.entries.minOf { it.epochDay }).friendlyLabel(),
                                    pluralStringResource(R.plurals.hs_entry_count, b.entries.size, b.entries.size),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                            )
                        }
                    }
                    // The balance, on its own tinted panel.
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(tone.copy(alpha = 0.09f))
                            .border(1.dp, tone.copy(alpha = 0.22f), RoundedCornerShape(22.dp))
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                    ) {
                        Text(stringResource(if (theyOwe) R.string.hs_owes_you else R.string.hs_you_owe), style = MaterialTheme.typography.labelLarge, color = tone)
                        if (b.pendingOnly) Text(stringResource(R.string.hs_amount_pending), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                        else Text(money.format(abs(b.netMinor)), style = MaterialTheme.typography.displaySmall, maxLines = 1, softWrap = false, autoSize = com.leftovers.app.ui.components.fitTo(MaterialTheme.typography.displaySmall), color = c.textPrimary)
                        if (parts.size > 1) {
                            Text(
                                parts.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                    // A photo on an entry opens full screen from here.
                    var photo by remember { mutableStateOf<String?>(null) }
                    photo?.let { ReceiptViewer(it, onDismiss = { photo = null }) }
                    // Every entry; tapping one edits it.
                    Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                        entries.forEachIndexed { i, d ->
                            if (i > 0) RowDivider(inset = 44.dp)
                            val out = d.amountMinor > 0
                            val entryKind = stringResource(
                                if (d.repayment) (if (d.amountMinor < 0) R.string.hs_received else if (d.unpaid) R.string.hs_paid else R.string.hs_paid_back)
                                else if (d.unpaid) (if (out) R.string.hs_to_receive else R.string.hs_to_pay)
                                else if (out) R.string.hs_lent else R.string.hs_borrowed,
                            )
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .pressable({ close { editingDebt = d } }, pressedScale = 0.98f)
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier.size(32.dp).clip(CircleShape).background(c.glass),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        if (d.repayment) Lucide.Check else if (out) Lucide.ArrowUpRight else Lucide.ArrowDownLeft,
                                        contentDescription = entryKind,
                                        tint = if (d.repayment) c.textSecondary else if (out) c.positive else c.warning,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        d.note.ifBlank { entryKind },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        listOfNotNull(com.leftovers.app.data.unpaidLabelOf(d).takeIf { d.unpaid && !d.repayment }, stringResource(R.string.hs_split_bill).takeIf { d.splitOf != null && !d.unpaid }, LocalDate.ofEpochDay(d.epochDay).friendlyLabel()).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textSecondary,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(if (d.isPending) stringResource(R.string.hs_pending) else money.format(abs(d.amountMinor)), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                    // Without a note the title already says it, so it isn't said twice (#36).
                                    if (d.note.isNotBlank()) {
                                        Text(
                                            stringResource(
                                                if (d.repayment) (if (d.amountMinor < 0) R.string.hs_received_lower else R.string.hs_paid_back_lower)
                                                else if (out) R.string.hs_lent_lower else R.string.hs_borrowed_lower,
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.textTertiary,
                                        )
                                    }
                                }
                            }
                            if (d.photos.isNotEmpty()) {
                                Row(
                                    Modifier.padding(start = 44.dp, bottom = 10.dp).horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    d.photos.forEach { path -> ReceiptThumb(path, onOpen = { photo = path }, size = 52.dp) }
                                }
                            }
                        }
                    }
                
                // They paid you back in kind: something they bought you, taken off what they owe.
                if (b.netMinor > 0) {
                    Row(
                        Modifier.align(Alignment.CenterHorizontally).pressable({ close { onPaidFor(b.person) } }, pressedScale = 0.97f).padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Lucide.Gift, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.hs_bought_you_something), style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton(stringResource(R.string.common_edit), {
                        // One entry opens right here; several are easier to see on Money owed.
                        close { if (b.entries.size == 1) editingDebt = b.entries[0] else onOpenDebts() }
                    }, Modifier.weight(1f))
                    // Someone who owes you can be reminded, in a message you send from WhatsApp, SMS or any app.
                    if (b.netMinor > 0) {
                        val context = androidx.compose.ui.platform.LocalContext.current
                        val remindScope = androidx.compose.runtime.rememberCoroutineScope()
                        RoundButton(Lucide.Bell, stringResource(R.string.hs_remind_person_cd, b.person), {
                            remindScope.launch { com.leftovers.app.util.DebtReminder.share(context, com.leftovers.app.util.DebtReminder.withLink(context, b, money.currency.currencyCode, money::format), b.person) }
                        }, size = 56.dp)
                    }
                    PrimaryButton(
                        stringResource(
                            if (b.netMinor > 0) R.string.hs_received
                            else if (b.entries.filter { !it.repayment }.all { it.unpaid && !it.paidFor }) R.string.hs_paid
                            else R.string.hs_paid_back,
                        ),
                        { close { settling = b.person } },
                        Modifier.weight(1.4f),
                        icon = Lucide.Check,
                    )
                }
            }
    }
    state.owed.firstOrNull { it.person.equals(settling, ignoreCase = true) }?.let { b ->
        SettleSheet(b, state.accounts, onDismiss = { settling = null }) { amount, account ->
            viewModel.settleUp(b.person, amount, account)
            Haptics.confirm(view)
            settling = null
        }
    }
    editingDebt?.let { debt ->
        DebtEditor(
            initial = debt,
            people = state.owed.map { it.person },
            accounts = state.accounts,
            onDismiss = { editingDebt = null },
            onOpenBill = { editingDebt = null; onOpenTransaction(it) },
            onSave = {
                viewModel.saveDebt(it)
                editingDebt = null
            },
            onDelete = {
                viewModel.deleteDebt(debt)
                editingDebt = null
            },
            onRemoveFromSplit = { spread ->
                viewModel.removeFromSplit(debt, spread) { restore -> scheduledUndo.show(res.getString(R.string.hs_undo_taken_off_bill, debt.person.trim()), restore) }
                editingDebt = null
            },
            onSettle = {
                viewModel.settleDebt(it)
                editingDebt = null
            },
        )
    }

    // Pull down to run every check now (email, subscriptions due, sync, a new version) and reload.
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val refreshScope = androidx.compose.runtime.rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    var refreshNote by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(refreshNote) {
        if (refreshNote != null) {
            kotlinx.coroutines.delay(2200)
            refreshNote = null
        }
    }
    val pull = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            refreshing = true
            refreshScope.launch {
                val note = (appContext as com.leftovers.app.LeftoversApp).container.refreshNow()
                refreshing = false
                refreshNote = note
                Haptics.tick(view)
            }
        },
        state = pull,
        modifier = Modifier.fillMaxSize(),
        indicator = {
            androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(
                state = pull,
                isRefreshing = refreshing,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                color = c.accent,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding(),
            )
        },
    ) {
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier
                .fillMaxSize()
                .hazeSource(LocalHazeState.current, zIndex = 1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = DockClearance),
        ) {
            item {
                Row(
                    Modifier
                        .statusBarsPadding()
                        .padding(top = 12.dp, bottom = 18.dp, start = 4.dp)
                        .appear(0),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // A gap before the buttons: on a narrow phone the month shrinks rather than touching the bell.
                    Column(Modifier.weight(1f).padding(end = 10.dp)) {
                        // On a festival where the user lives, the greeting says so: "Happy Diwali 🪔 · Sun, 8 Nov".
                        val festival = remember(money) { com.leftovers.app.util.Festivals.on(LocalDate.now(), money.currency.currencyCode) }
                        val locale = androidx.compose.ui.text.intl.Locale.current.platformLocale
                        Text((festival?.greeting ?: greeting()) + " · " + LocalDate.now().format(greetingDate.withLocale(locale)), style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, maxLines = 1, softWrap = false, autoSize = com.leftovers.app.ui.components.fitTo(MaterialTheme.typography.bodyMedium))
                        // One line, a little smaller on a narrow phone, instead of breaking the month in two ("Novembe / r").
                        val title = MaterialTheme.typography.headlineLarge
                        Text(
                            state.month.label(), style = title, color = c.textPrimary, maxLines = 1,
                            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = androidx.compose.ui.unit.TextUnit(18f, androidx.compose.ui.unit.TextUnitType.Sp), maxFontSize = title.fontSize),
                        )
                    }
                    // Notices: what's new, and a newer version when there is one. A red dot says one is out, until Notices is opened.
                    Box {
                        RoundButton(Lucide.Bell, stringResource(R.string.hs_notices_cd), onOpenNotices)
                        if (update != null && state.updateFound != state.updateSeen) {
                            Box(Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp).size(10.dp).background(c.negative, CircleShape))
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    RoundButton(Lucide.BotMessageSquare, stringResource(R.string.hs_ai_assistant_cd), onOpenAssistant)
                    Spacer(Modifier.width(8.dp))
                    RoundButton(Lucide.Settings, stringResource(R.string.settings_title), onOpenSettings)
                }
            }

            state.recapMonth?.let { month ->
                item {
                    Glass(Modifier.fillMaxWidth().padding(bottom = 12.dp).appear(1), strong = true, onClick = { onOpenRecap(month) }) {
                        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconTile(Lucide.Sparkles, c.accent, size = 44.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                val locale = androidx.compose.ui.text.intl.Locale.current.platformLocale
                                Text(stringResource(R.string.hs_recap_title, month.month.getDisplayName(java.time.format.TextStyle.FULL, locale)), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                Text(stringResource(R.string.hs_recap_subtitle), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            }
                            Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            state.carryPrompt?.let { left ->
                item {
                    val into = state.carryInto ?: state.month
                    val locale = androidx.compose.ui.text.intl.Locale.current.platformLocale
                    val prev = into.minusMonths(1).month.getDisplayName(java.time.format.TextStyle.FULL, locale).replaceFirstChar { it.titlecase(locale) }
                    val next = into.month.getDisplayName(java.time.format.TextStyle.FULL, locale)
                    Glass(Modifier.fillMaxWidth().padding(bottom = 12.dp).appear(1), strong = true) {
                        Column(Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconTile(Lucide.PiggyBank, c.positive, size = 44.dp)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(R.string.hs_carry_title, prev, money.format(left)), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                    Text(
                                        if (state.carryAdds < left) stringResource(R.string.hs_carry_partial_body, money.format(state.carryAdds), next)
                                        else stringResource(R.string.hs_carry_full_body, next),
                                        style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SecondaryButton(stringResource(R.string.hs_no_thanks), { viewModel.answerCarry(into, false) }, Modifier.weight(1f))
                                PrimaryButton(stringResource(R.string.hs_carry_over), { viewModel.answerCarry(into, true) }, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            item { TodayCard(state, onOpenBudget, Modifier.appear(1)) }
            // One tip at a time, when it first becomes useful; closed or followed, it's gone for good.
            state.tip?.let { tip ->
                item(key = "tip-" + tip.key) {
                    TipCard(
                        tip,
                        onAction = {
                            viewModel.tipSeen(tip.key)
                            when (tip.key) {
                                com.leftovers.app.data.Tips.OWED -> onOpenDebts()
                                com.leftovers.app.data.Tips.BUDGET -> onOpenBudget()
                                com.leftovers.app.data.Tips.ACCOUNTS -> onOpenAccounts()
                                com.leftovers.app.data.Tips.DETECT -> onOpenDetection()
                            }
                        },
                        onClose = { viewModel.tipSeen(tip.key) },
                        modifier = Modifier.padding(top = 14.dp).animateItem().appear(1),
                    )
                }
            }

            state.balance?.let { balance ->
                item {
                    Glass(
                        Modifier
                            .padding(top = 12.dp)
                            .sharedContainer("accounts")
                            .fillMaxWidth()
                            .appear(2)
                            .trackScreenBounds { balanceBounds = it }
                            .graphicsLayer { alpha = if (balanceHidden) 0f else 1f },
                    ) {
                        Column {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .pressable({ balanceFrom = balanceBounds; balanceOpen = true }, pressedScale = 0.98f)
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconTile(Lucide.Wallet, c.textPrimary, size = 44.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(state.selectedAccount?.name ?: stringResource(R.string.hs_total_balance), style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                                val shown = state.selectedAccount?.takeIf { it.currency != null }
                                RollingText(
                                    shown?.shownBalance(money, whole = true) ?: money.formatWhole(balance),
                                    MaterialTheme.typography.headlineSmall,
                                    if (shown?.shownNegative ?: (balance < 0)) c.negative else c.textPrimary,
                                    modifier = Modifier.privateAmount(),
                                )
                                state.forecast?.let { f ->
                                    val end = state.month.atEndOfMonth().shortLabel()
                                    Text(
                                        stringResource(R.string.hs_forecast_by, money.formatWhole(f), end),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (f < 0) c.negative else c.textSecondary,
                                        modifier = Modifier.privateAmount(),
                                    )
                                }
                            }
                            // On narrow phones the balance needs the room.
                            if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 400) {
                                Text(
                                    pluralStringResource(R.plurals.hs_account_count, state.accountCount, state.accountCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
                        }
                        // The month's money out and in, under the balance it changes.
                        Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(c.borderTop.copy(alpha = c.borderTop.alpha * 0.6f)))
                        MonthSplit(state, onOpenActivity)
                        }
                    }
                }
            }

            if (state.smsSuggestions.isNotEmpty()) {
                // The newest five; with more, See all opens every one, with Add all.
                item {
                    SectionHeader(
                        stringResource(R.string.hs_detected_payments), Modifier.appear(2),
                        action = if (state.smsSuggestions.size > HOME_DETECTED) stringResource(R.string.hs_see_all_count, state.smsSuggestions.size) else null,
                        onAction = onOpenDetected,
                    )
                }
                item { DetectedRows(state.smsSuggestions.take(HOME_DETECTED), state, viewModel, onReviewSms, Modifier.appear(2)) }
            }

            // Without a balance to show, the month's money out and in keep their own row.
            if (state.balance == null) item {
                Row(
                    Modifier
                        .padding(top = 12.dp)
                        .appear(2),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatTile(
                        label = stringResource(if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 400) R.string.hs_spent_this_month else R.string.hs_spent),
                        value = money.formatWhole(state.monthSpent),
                        icon = Lucide.ArrowUpRight,
                        iconTint = c.negative,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenActivity(TxType.EXPENSE, state.selectedAccount?.id) },
                        private = true,
                    )
                    StatTile(
                        label = stringResource(R.string.hs_month_income),
                        value = money.formatWhole(state.monthIncome),
                        icon = Lucide.ArrowDownLeft,
                        iconTint = c.positive,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenActivity(TxType.INCOME, state.selectedAccount?.id) },
                        private = true,
                    )
                }
            }

            // Paid by hand (#64): due now, waiting to be marked paid with what was really paid, or skipped.
            if (state.due.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.hs_due), Modifier.appear(3), action = stringResource(R.string.hs_manage), onAction = { onOpenSubscriptions(state.due.first().item.type == TxType.INCOME) }) }
                item {
                    Glass(Modifier.fillMaxWidth().appear(3)) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            state.due.forEachIndexed { i, d ->
                                if (i > 0) RowDivider()
                                DueRow(d, state.accounts, onPaid = { amount, day, account, done -> viewModel.payDue(d, amount, day, account, done) }, onSkip = { done -> viewModel.skipDue(d, done) })
                            }
                        }
                    }
                }
            }

            if (state.upcoming.isNotEmpty() || state.upcomingTransfers.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.hs_upcoming), Modifier.appear(3), action = stringResource(R.string.hs_manage), onAction = { onOpenSubscriptions(false) }) }
                item {
                    // Subscriptions and transfers together, soonest first.
                    val today = LocalDate.now()
                    val cards: List<Any> = remember(state.upcoming, state.upcomingTransfers) {
                        (state.upcoming.map { it to it.toRecurring().nextChargeDate() } + state.upcomingTransfers.map { it to it.nextDate(today) })
                            .sortedBy { it.second }.map { it.first }.take(6)
                    }
                    CardStrip(cards, key = { if (it is RecurringItem) "s${it.id}" else "t${(it as com.leftovers.app.data.RepeatingTransfer).id}" }, modifier = Modifier.appear(3)) { item, size ->
                        if (item is RecurringItem) {
                            UpcomingCard(item, size ?: Modifier.width(156.dp), hidden = hiddenSubscription == item.id, onBounds = { upcomingBounds[item.id] = it }) { subscriptionFrom = upcomingBounds[item.id]; viewingSubscription = item.id }
                        } else {
                            UpcomingTransferCard(item as com.leftovers.app.data.RepeatingTransfer, state.accounts, size ?: Modifier.width(156.dp), onClick = onOpenAccounts)
                        }
                    }
                }
            }

            if (state.owed.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.hs_money_owed), Modifier.appear(3), action = stringResource(R.string.common_see_all), onAction = onOpenDebts) }
                item { OwedSummary(state.owed, Modifier.appear(3), open = owedHidden, onOpen = { person, at -> owedFrom = at; owedOpen = person }, onSeeAll = onOpenDebts) }
            }

            // The shopping list, while there's something on it to buy; tapping the card opens it.
            if (toBuy) {
                item { SectionHeader(stringResource(R.string.hs_shopping_list), Modifier.appear(4)) }
                item { ShoppingCard(onOpenShopping, Modifier.appear(4)) }
            }

            if (state.goals.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.hs_saving_for), Modifier.appear(4), action = stringResource(R.string.hs_all_goals), onAction = onOpenGoals) }
                item {
                    CardStrip(state.goals, key = { it.id }, modifier = Modifier.appear(4)) { g, size -> GoalMiniCard(g, size ?: Modifier.width(200.dp)) { onOpenGoal(g.id) } }
                }
            }

            item { SectionHeader(stringResource(R.string.hs_recent), Modifier.appear(5), action = if (state.recent.isNotEmpty() || state.recentLoans.isNotEmpty()) stringResource(R.string.common_see_all) else null, onAction = { onOpenActivity(null, state.selectedAccount?.id) }) }
            item {
                if (state.recent.isEmpty() && state.recentLoans.isEmpty()) {
                    Glass(Modifier.fillMaxWidth().appear(5)) {
                        EmptyState(Lucide.Wallet, stringResource(R.string.hs_empty_title), stringResource(R.string.hs_empty_body))
                    }
                } else {
                    // Each split bill on a card of its own, as in Activity (#36).
                    Column(Modifier.appear(5), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Once, after the tip about +: entries can be held and picked. Gone once closed or used.
                        if (state.pickTip && state.recent.isNotEmpty()) {
                            androidx.compose.runtime.LaunchedEffect(picking.active) {
                                if (picking.active) viewModel.tipSeen(com.leftovers.app.data.Tips.PICK)
                            }
                            val pickTipPrefix = stringResource(R.string.hs_pick_tip_prefix)
                            val pickTipBody = stringResource(R.string.hs_pick_tip_body)
                            com.leftovers.app.ui.components.TipBubble(
                                androidx.compose.ui.text.buildAnnotatedString {
                                    withStyle(androidx.compose.ui.text.SpanStyle(color = c.accent, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)) { append(pickTipPrefix) }
                                    append(" ")
                                    append(pickTipBody)
                                },
                                description = stringResource(R.string.hs_pick_tip_cd),
                                onClose = { viewModel.tipSeen(com.leftovers.app.data.Tips.PICK) },
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            )
                        }
                        withLoans(billCards(state.recent, state.shares, state.oneBill, state.unpaid), state.recentLoans).forEach { piece ->
                            // Money lent, borrowed or paid back: tapped, it opens to change or settle it.
                            if (piece is RecentPiece.Loans) {
                                Glass(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(vertical = 6.dp)) {
                                        piece.debts.forEachIndexed { i, d ->
                                            if (i > 0) RowDivider(inset = 74.dp)
                                            LoanRow(
                                                d, accountName = state.accounts.takeIf { it.size > 1 }?.firstOrNull { it.id == d.accountId }?.name,
                                                onClick = { if (picking.active) picking.toggleLoan(d.id) else editingDebt = d },
                                                date = LocalDate.ofEpochDay(d.epochDay).friendlyLabel(),
                                                onLongClick = {
                                                    pickHaptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                                    picking.toggleLoan(d.id)
                                                },
                                                selected = d.id in picking.loans,
                                            )
                                        }
                                    }
                                }
                                return@forEach
                            }
                            val card = (piece as RecentPiece.Bills).lines
                            Glass(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(vertical = 6.dp)) {
                                    // A split bill is one row here; where its money went is on its card and in Activity.
                                    card.forEachIndexed { i, line ->
                                        if (line !is BillLine.Entry || line.under()) return@forEachIndexed
                                        if (i > 0) RowDivider(inset = 74.dp)
                                        TransactionRow(
                                            line.item,
                                            onClick = { if (picking.active) picking.toggle(line.item.id) else peek.show(line.item) },
                                            subtitle = billSubtitle(line.item.date.friendlyLabel(), line),
                                            wholeMinor = line.whole(),
                                            modifier = Modifier.peekSource(peek, line.item.id),
                                            onLongClick = {
                                                pickHaptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                                picking.toggle(line.item.id)
                                            },
                                            selected = line.item.id in picking.ids,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // Soft fade under the status bar so scrolling content doesn't collide with the clock.
        Box(
            Modifier
                .fillMaxWidth()
                .height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 10.dp)
                .frosted(fadeBottom = true),
        )
        // What the pull found, for a moment.
        androidx.compose.animation.AnimatedVisibility(
            refreshNote != null,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp),
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.9f),
            exit = androidx.compose.animation.fadeOut(),
        ) {
            Text(
                refreshNote.orEmpty(),
                style = MaterialTheme.typography.labelLarge,
                color = c.textPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, c.borderTop, RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            )
        }
        PickedActions(picking, shown = state.recent, modifier = Modifier.align(Alignment.BottomCenter), shownLoans = state.recentLoans)
    }
    }
}

/** Today next to the greeting: "Sat, 10 Oct". */
private val greetingDate = java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM")

@Composable
private fun greeting(): String = stringResource(
    when (LocalTime.now().hour) {
        in 5..11 -> R.string.hs_greeting_morning
        in 12..16 -> R.string.hs_greeting_afternoon
        in 17..21 -> R.string.hs_greeting_evening
        else -> R.string.hs_greeting_night
    },
)

/** Spent and income this month, side by side; each opens Activity filtered to it. */
@Composable
private fun MonthSplit(state: HomeUiState, onOpenActivity: (TxType?, Long?) -> Unit) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 400
    // The rolling numbers can't be measured ahead, so the divider has a set height rather than matching the row.
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SplitHalf(stringResource(if (wide) R.string.hs_spent_this_month else R.string.hs_spent), money.formatWhole(state.monthSpent), Lucide.ArrowUpRight, c.negative, Modifier.weight(1f)) {
            onOpenActivity(TxType.EXPENSE, state.selectedAccount?.id)
        }
        Box(Modifier.width(1.dp).height(40.dp).background(c.borderTop.copy(alpha = c.borderTop.alpha * 0.6f)))
        SplitHalf(stringResource(R.string.hs_month_income), money.formatWhole(state.monthIncome), Lucide.ArrowDownLeft, c.positive, Modifier.weight(1f)) {
            onOpenActivity(TxType.INCOME, state.selectedAccount?.id)
        }
    }
}

@Composable
private fun SplitHalf(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Column(modifier.pressable(onClick, pressedScale = 0.96f).padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, maxLines = 1)
        }
        Spacer(Modifier.height(6.dp))
        RollingText(value, MaterialTheme.typography.titleLarge, c.textPrimary, modifier = Modifier.privateAmount())
    }
}

@Composable
private fun TodayCard(state: HomeUiState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val budget = state.today
    // The one number that matters most sits large on the background itself, not in a card, so nothing competes with it.
    Box(modifier.sharedContainer("budget").fillMaxWidth().pressable(onClick, pressedScale = 0.98f)) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
            // The month's budget already used up: say so, and by how much, instead of "₹0 of ₹0".
            val usedUp = budget != null && budget.monthUsedUp
            val over = budget != null && (usedUp || budget.leftToday < 0)
            // Chosen in Settings (#61): over today, the new limit for each day left, like starting fresh tomorrow.
            val newLimit = if (over && !usedUp && state.newDailyLimit) budget?.newDailyLimit(state.daysLeft) else null
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        budget == null -> stringResource(R.string.home_spent_today)
                        usedUp -> stringResource(R.string.home_over_budget)
                        newLimit != null -> stringResource(R.string.home_new_daily_limit)
                        over -> stringResource(R.string.home_over_todays_budget)
                        else -> stringResource(R.string.home_safe_to_spend)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = c.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                // Privacy mode (#73): every amount in the app hidden, or shown again.
                val hiddenNow = com.leftovers.app.util.PrivacyMode.hidden
                val eyeView = androidx.compose.ui.platform.LocalView.current
                Icon(
                    if (hiddenNow) Lucide.EyeOff else Lucide.Eye,
                    contentDescription = stringResource(if (hiddenNow) R.string.hs_show_amounts_cd else R.string.hs_hide_amounts_cd),
                    tint = if (hiddenNow) c.accent else c.textTertiary,
                    modifier = Modifier.size(40.dp).clip(CircleShape)
                        .pressable({ com.leftovers.app.ui.components.Haptics.select(eyeView); com.leftovers.app.util.PrivacyMode.toggle() }, pressedScale = 0.85f)
                        .padding(10.dp),
                )
                Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(2.dp))
            val heroText = money.formatWhole(
                when {
                    budget == null -> state.spentToday
                    usedUp -> abs(budget.monthLeft)
                    newLimit != null -> newLimit
                    else -> abs(budget.leftToday)
                },
            )
            // A long amount ("₹10,17,989") shrinks just enough to fit the width instead of running off the screen.
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val full = MaterialTheme.typography.displayLarge
                val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                val width = remember(heroText, full) { measurer.measure(heroText, full).size.width }
                val room = constraints.maxWidth
                val style = if (width > room && width > 0) full.copy(fontSize = full.fontSize * (room.toFloat() / width * 0.97f)) else full
                RollingText(text = heroText, style = style, color = if (over && newLimit == null) c.negative else c.textPrimary)
            }
            Spacer(Modifier.height(14.dp))
            if (budget != null) {
                ProgressLine(budget.usedFraction)
                Spacer(Modifier.height(10.dp))
                Row {
                    Text(
                        if (usedUp) {
                            // Bills still to come take their share too; say so, or "₹20,149 of ₹14,000" makes no sense.
                            val spent = budget.monthlyBudget - budget.monthLeft - budget.reserved
                            if (budget.reserved > 0) stringResource(R.string.hs_budget_spent_with_bills, money.formatWhole(spent), money.formatWhole(budget.reserved), money.formatWhole(budget.monthlyBudget))
                            else stringResource(R.string.hs_budget_of, money.formatWhole(spent), money.formatWhole(budget.monthlyBudget))
                        }
                        else if (newLimit != null) stringResource(R.string.hs_budget_over_today_tomorrow, money.formatWhole(abs(budget.leftToday)))
                        else stringResource(R.string.hs_budget_of, money.formatWhole(state.spentToday), money.formatWhole(budget.dailyLimit)),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (budget.byBalance && !usedUp && newLimit == null) stringResource(R.string.hs_up_to_balance)
                        else if (state.daysLeft == 1) stringResource(R.string.hs_last_day) else pluralStringResource(R.plurals.hs_days_left, state.daysLeft, state.daysLeft),
                        style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
            } else {
                Text(
                    stringResource(R.string.hs_set_budget_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }
        }
    }
}

/**
 * A row of small cards that fills the width: one card spans it, two share it equally, and more scroll
 * sideways at their own size. [content] gets the size to give its card, or null for its usual one; a lone card
 * gets [WideCard], and lays itself out in a row so the width isn't left empty.
 */
/** The size a card gets when it's the only one in its row. */
private val WideCard = Modifier.fillMaxWidth()

@Composable
private fun <T> CardStrip(items: List<T>, key: (T) -> Any, modifier: Modifier = Modifier, content: @Composable (T, Modifier?) -> Unit) {
    when (items.size) {
        1 -> Box(modifier.fillMaxWidth()) { content(items[0], WideCard) }
        2 -> Row(modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items.forEach { item -> Box(Modifier.weight(1f)) { content(item, Modifier.fillMaxWidth().fillMaxHeight()) } }
        }
        else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) {
            items(items, key = key) { item -> content(item, null) }
        }
    }
}

@Composable
private fun UpcomingCard(
    r: RecurringItem,
    size: Modifier = Modifier.width(156.dp),
    hidden: Boolean = false,
    onBounds: (androidx.compose.ui.geometry.Rect) -> Unit = {},
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    Glass(size.trackScreenBounds(onBounds).graphicsLayer { alpha = if (hidden) 0f else 1f }, shape = RoundedCornerShape(24.dp), onClick = onClick) {
        val amount = (if (r.type == TxType.INCOME) "+" else "") + money.format(r.amountMinor)
        val tint = if (r.type == TxType.INCOME) c.positive else c.textPrimary
        if (size === WideCard) {
            // On its own: icon, name and date, and the amount across one row.
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(r.categoryEmoji, r.categoryColor, size = 44.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(r.toRecurring().nextChargeDate().friendlyLabel(), style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1)
                }
                Spacer(Modifier.width(12.dp))
                Text(amount, style = MaterialTheme.typography.titleLarge, color = tint)
            }
        } else {
            Column(Modifier.padding(16.dp)) {
                CategoryIcon(r.categoryEmoji, r.categoryColor, size = 36.dp)
                Spacer(Modifier.height(12.dp))
                Text(r.name, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(r.toRecurring().nextChargeDate().friendlyLabel(), style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1)
                Spacer(Modifier.height(8.dp))
                Text(amount, style = MaterialTheme.typography.titleMedium, color = tint)
            }
        }
    }
}

/** A transfer set to happen soon, among Upcoming: its accounts, its day, and how much (or All of it). Opens Accounts. */
@Composable
private fun UpcomingTransferCard(
    r: com.leftovers.app.data.RepeatingTransfer,
    accounts: List<com.leftovers.app.data.AccountWithBalance>,
    size: Modifier,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val from = accounts.firstOrNull { it.id == r.fromAccountId }?.name ?: "?"
    val to = accounts.firstOrNull { it.id == r.toAccountId }?.name ?: "?"
    val title = r.note.ifBlank { "$from → $to" }
    val sub = r.nextDate().friendlyLabel() + if (r.note.isBlank()) "" else " · $from → $to"
    val amount = if (r.whole) stringResource(R.string.hs_all_of_it) else money.format(r.amountMinor)
    Glass(size, shape = RoundedCornerShape(24.dp), onClick = onClick) {
        if (size === WideCard) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(Lucide.ArrowRightLeft, c.textPrimary, size = 44.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(12.dp))
                Text(amount, style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
            }
        } else {
            Column(Modifier.padding(16.dp)) {
                IconTile(Lucide.ArrowRightLeft, c.textPrimary, size = 36.dp)
                Spacer(Modifier.height(12.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                Text(amount, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            }
        }
    }
}

/**
 * Money owed on Home: the totals, then the people with the biggest balances, each with what their latest entry
 * was for. Tapping someone offers Edit or Settled.
 */
@Composable
private fun OwedSummary(
    owed: List<com.leftovers.app.data.PersonBalance>,
    modifier: Modifier = Modifier,
    open: String? = null,
    onOpen: (String, androidx.compose.ui.geometry.Rect?) -> Unit,
    onSeeAll: () -> Unit,
) {
    val rows = remember { mutableMapOf<String, androidx.compose.ui.geometry.Rect>() }
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val owedToYou = owed.filter { it.netMinor > 0 }.sumOf { it.netMinor }
    val youOwe = owed.filter { it.netMinor < 0 }.sumOf { -it.netMinor }
    val shown = owed.sortedByDescending { abs(it.netMinor) }.take(3)
    Glass(modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
        Column(Modifier.padding(vertical = 6.dp)) {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.hs_youre_owed), style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Text(money.format(owedToYou), style = MaterialTheme.typography.titleLarge, maxLines = 1, softWrap = false, autoSize = com.leftovers.app.ui.components.fitTo(MaterialTheme.typography.titleLarge), color = if (owedToYou > 0) c.positive else c.textPrimary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(stringResource(R.string.hs_you_owe), style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Text(money.format(youOwe), style = MaterialTheme.typography.titleLarge, maxLines = 1, softWrap = false, autoSize = com.leftovers.app.ui.components.fitTo(MaterialTheme.typography.titleLarge), color = c.textPrimary)
                }
            }
            shown.forEach { b ->
                val theyOwe = if (b.pendingOnly) b.entries.first().theyOwe else b.netMinor > 0
                val latest = b.entries.maxByOrNull { it.epochDay }
                RowDivider(inset = 16.dp)
                com.leftovers.app.ui.components.ListRow(
                    b.person,
                    subtitle = latest?.let { d ->
                        listOfNotNull(com.leftovers.app.data.unpaidLabelOf(d).takeIf { d.unpaid && !d.repayment }, stringResource(R.string.hs_split_short).takeIf { d.splitOf != null && !d.unpaid }, d.note.ifBlank { null }, LocalDate.ofEpochDay(d.epochDay).friendlyLabel()).joinToString(" · ") +
                            if (b.entries.size > 1) " · " + stringResource(R.string.hs_plus_more, b.entries.size - 1) else ""
                    },
                    leading = { IconTile(Lucide.HandCoins, if (theyOwe) c.positive else c.warning, size = 38.dp) },
                    trailing = {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(if (b.pendingOnly) stringResource(R.string.hs_pending) else money.format(abs(b.netMinor)), style = MaterialTheme.typography.titleSmall, color = if (theyOwe) c.positive else c.textPrimary)
                            Text(stringResource(if (b.pendingOnly) R.string.hs_amount_to_come else if (theyOwe) R.string.hs_owes_you_lower else R.string.hs_you_owe_lower), style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                        }
                    },
                    onClick = { onOpen(b.person, rows[b.person]) },
                    modifier = Modifier.sharedContainer("owed-${b.person.lowercase()}").trackScreenBounds { rows[b.person] = it }
                        .graphicsLayer { alpha = if (b.person.equals(open, ignoreCase = true)) 0f else 1f },
                )
            }
            if (owed.size > shown.size) {
                RowDivider(inset = 16.dp)
                Text(
                    stringResource(R.string.hs_more_see_all, owed.size - shown.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = c.textSecondary,
                    modifier = Modifier.fillMaxWidth().pressable(onSeeAll, pressedScale = 0.98f).padding(horizontal = 18.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun GoalMiniCard(g: GoalWithSaved, size: Modifier = Modifier.width(200.dp), onClick: () -> Unit) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    Glass(Modifier.sharedContainer("goal-${g.id}").then(size), shape = RoundedCornerShape(24.dp), onClick = onClick) {
        if (size === WideCard) {
            // On its own: the goal on the left, how far along on the right, and the bar under both.
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryIcon(g.emoji, g.color, size = 44.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(g.name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.hs_percent_saved, (g.fraction * 100).toInt()), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(money.format(g.savedMinor), style = MaterialTheme.typography.titleLarge, maxLines = 1, softWrap = false, autoSize = com.leftovers.app.ui.components.fitTo(MaterialTheme.typography.titleLarge), color = c.textPrimary)
                        Text(stringResource(R.string.hs_of_amount, g.money(money).format(g.targetMinor)), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
                Spacer(Modifier.height(14.dp))
                ProgressLine(g.fraction, color = Color(g.color), height = 5.dp)
            }
        } else {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryIcon(g.emoji, g.color, size = 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(g.name, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(14.dp))
                Text(money.format(g.savedMinor), style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false, autoSize = com.leftovers.app.ui.components.fitTo(MaterialTheme.typography.titleMedium), color = c.textPrimary)
                Text(stringResource(R.string.hs_of_amount, g.money(money).format(g.targetMinor)), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                Spacer(Modifier.height(10.dp))
                ProgressLine(g.fraction, color = Color(g.color), height = 5.dp)
            }
        }
    }
}


/**
 * A subscription paid by hand whose day has come (#64): its name, amount and day, with Paid (amount, day and account
 * as they really were) and Skip.
 */
@Composable
private fun DueRow(
    d: DueBill,
    accounts: List<AccountWithBalance>,
    onPaid: (amountMinor: Long, epochDay: Long, accountId: Long?, done: (suspend () -> Unit) -> Unit) -> Unit,
    onSkip: (done: (suspend () -> Unit) -> Unit) -> Unit,
) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val undo = LocalUndo.current
    val res = androidx.compose.ui.platform.LocalResources.current
    var paying by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val income = d.item.type == TxType.INCOME
    val today = LocalDate.now()
    ListRow(
        d.item.name,
        subtitle = stringResource(if (d.date < today) R.string.hs_was_due_subtitle else R.string.hs_due_subtitle, d.date.friendlyLabel(), money.format(d.item.amountMinor)),
        leading = { CategoryIcon(d.item.categoryEmoji, d.item.categoryColor, size = 42.dp) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Paid settles it as it is, today (#64); the rest of the row opens the sheet to change it first.
                com.leftovers.app.ui.components.Chip(stringResource(if (income) R.string.hs_received else R.string.hs_paid), onClick = {
                    onPaid(d.item.amountMinor, today.toEpochDay(), d.item.accountId ?: accounts.firstOrNull()?.id) { restore ->
                        undo.show(res.getString(if (income) R.string.hs_undo_received else R.string.hs_undo_paid, d.item.name), restore)
                    }
                }, icon = Lucide.Check)
                Spacer(Modifier.width(6.dp))
                RoundButton(Lucide.X, stringResource(R.string.hs_skip_this_time_cd), { onSkip { restore -> undo.show(res.getString(R.string.hs_undo_skipped, d.item.name), restore) } }, size = 34.dp, tint = c.textTertiary)
            }
        },
        onClick = { paying = true },
    )
    if (paying) {
        PayBillSheet(d.item, accounts, dueDate = d.date, onDismiss = { paying = false }) { amount, day, account, _ ->
            onPaid(amount, day, account) { restore -> undo.show(res.getString(if (income) R.string.hs_undo_received else R.string.hs_undo_paid, d.item.name), restore) }
        }
    }
}

/** How many detected payments Home lists; more than this, and See all opens every one. */
const val HOME_DETECTED = 5

/**
 * Detected payments as rows: each with its category's icon, ✓ to add it (or settle it, when it looks like someone
 * paying you back or a subscription's payment) and ✕ to dismiss it, both with Undo. Tapping one opens it first.
 */
@Composable
fun DetectedRows(
    items: List<SmsSuggestion>,
    state: HomeUiState,
    viewModel: HomeViewModel,
    onReviewSms: (SmsSuggestion) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val undo = LocalUndo.current
    val res = androidx.compose.ui.platform.LocalResources.current
    val guessed by viewModel.detectedCategories.collectAsStateWithLifecycle()
    // What ✓ does: settled as a payback or a subscription's payment when it looks
    // like one, so it isn't counted as income or spending twice; otherwise added as it reads.
    fun confirm(s: SmsSuggestion) {
        // Money between your own accounts: a transfer. In another currency with no rate yet: opened to add one.
        com.leftovers.app.util.DetectedMoves.between(s, state.accounts, state.defaultAccountId)?.let { b ->
            return viewModel.addMove(s, b) { restore -> undo.show(res.getString(R.string.hs_undo_moved_to, b.to.name), restore) }
        }
        if (com.leftovers.app.util.DetectedMoves.inAppCurrency(s, state.foreignRates) == null) return onReviewSms(s)
        val back = com.leftovers.app.util.Payback.find(s.merchant, s.amountMinor, s.isIncome, state.owed)
        val waits = if (back != null) null else com.leftovers.app.data.SubscriptionMatch.waiting(s.amountMinor, s.isIncome, s.merchant, s.epochDay, state.recurring)
        val late = if (back != null || waits != null) null else com.leftovers.app.data.SubscriptionMatch.find(s.amountMinor, s.isIncome, s.merchant, s.epochDay, state.recurring, state.entries)
        when {
            back != null -> viewModel.paidBack(s, back) { restore -> undo.show(res.getString(if (s.isIncome) R.string.hs_undo_person_paid_back else R.string.hs_undo_paid_person_back, back.person), restore) }
            waits != null -> viewModel.linkPayment(s, waits) { restore -> undo.show(res.getString(if (s.isIncome) R.string.hs_undo_received else R.string.hs_undo_paid, waits.subscription.name), restore) }
            late != null -> viewModel.movePayment(s, late) { restore -> undo.show(res.getString(R.string.hs_undo_moved_to_date, late.subscription.name, java.time.LocalDate.ofEpochDay(s.epochDay).friendlyLabel()), restore) }
            else -> viewModel.reviewAdd(s) { restore -> undo.show(if (s.merchant.isBlank()) res.getString(R.string.hs_undo_payment_added) else res.getString(R.string.hs_undo_added_detected, s.merchant), restore) }
        }
    }
    fun dismiss(s: SmsSuggestion) = viewModel.reviewSkip(s) { restore -> undo.show(if (s.merchant.isBlank()) res.getString(R.string.hs_undo_payment_dismissed) else res.getString(R.string.hs_undo_dismissed_detected, s.merchant), restore) }
    Glass(modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 6.dp)) {
        items.forEachIndexed { i, s ->
        if (i > 0) RowDivider()
        val back = remember(s, state.owed) { com.leftovers.app.util.Payback.find(s.merchant, s.amountMinor, s.isIncome, state.owed) }
        val waits = remember(s, state.recurring) {
            if (back != null) null
            else com.leftovers.app.data.SubscriptionMatch.waiting(s.amountMinor, s.isIncome, s.merchant, s.epochDay, state.recurring)
        }
        val late = remember(s, state.recurring, state.entries) {
            if (back != null || waits != null) null
            else com.leftovers.app.data.SubscriptionMatch.find(s.amountMinor, s.isIncome, s.merchant, s.epochDay, state.recurring, state.entries)
        }
        val where = s.sender.ifBlank {
            stringResource(
                when (s.source) {
                    SmsSuggestion.SOURCE_EMAIL -> R.string.hs_source_email
                    SmsSuggestion.SOURCE_APP -> R.string.hs_source_payment_app
                    else -> R.string.hs_source_bank_sms
                },
            )
        }
        val move = remember(s, state.accounts, state.defaultAccountId) { com.leftovers.app.util.DetectedMoves.between(s, state.accounts, state.defaultAccountId) }
        val converted = remember(s, state.foreignRates) { com.leftovers.app.util.DetectedMoves.inAppCurrency(s, state.foreignRates) }
        ListRow(
            title = s.merchant.ifBlank { stringResource(if (s.isIncome) R.string.hs_money_in else R.string.hs_bank_payment) },
            subtitle = if (move != null) {
                "${move.from.name} → ${move.to.name} · $where"
            } else if (s.currency != null) {
                (if (converted != null) stringResource(R.string.hs_about_amount, money.format(converted)) else stringResource(R.string.hs_foreign_add_rate, s.currency)) + " · " + where
            } else if (back != null) {
                stringResource(if (s.isIncome) R.string.hs_paying_you_back_q else R.string.hs_paying_back_q, back.person) + " · " + where
            } else if (waits != null) {
                stringResource(R.string.hs_your_subscription_q, waits.subscription.name) + " · " + where
            } else if (late != null) {
                stringResource(R.string.hs_your_subscription_logged_q, late.subscription.name, java.time.LocalDate.ofEpochDay(late.entry.epochDay).friendlyLabel())
            } else {
                java.time.LocalDate.ofEpochDay(s.epochDay).friendlyLabel() + " · " + where
            },
            leading = {
                // Its category's icon, as it would be added; where it came from until that's known.
                val cat = guessed[s.id]
                if (cat != null) CategoryIcon(cat.emoji, cat.color, size = 42.dp)
                else IconTile(
                    when (s.source) {
                        SmsSuggestion.SOURCE_EMAIL -> Lucide.Mail
                        SmsSuggestion.SOURCE_APP -> Lucide.Bell
                        else -> Lucide.Smartphone
                    },
                    c.textPrimary,
                    size = 42.dp,
                )
            },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // In the currency it was paid in, when that isn't the app's.
                    val shown = s.currency?.let { com.leftovers.app.util.Money(it, money.exact).format(s.amountMinor) } ?: money.format(s.amountMinor)
                    Text(
                        if (s.isIncome) "+$shown" else shown,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (s.isIncome) c.positive else c.textPrimary,
                    )
                    Spacer(Modifier.width(10.dp))
                    RoundButton(
                        Lucide.Check,
                        when {
                            move != null -> stringResource(R.string.hs_add_as_transfer_cd, move.to.name)
                            converted == null -> stringResource(R.string.hs_add_rate_cd, s.currency.orEmpty())
                            back != null -> stringResource(if (s.isIncome) R.string.hs_undo_person_paid_back else R.string.hs_you_paid_back_cd, back.person)
                            waits != null -> stringResource(R.string.hs_thats_subscription_cd, waits.subscription.name)
                            late != null -> stringResource(R.string.hs_move_subscription_day_cd, late.subscription.name)
                            else -> stringResource(R.string.hs_add_it_cd)
                        },
                        { confirm(s) }, size = 34.dp, tint = c.onAccent, container = c.accent,
                    )
                    Spacer(Modifier.width(6.dp))
                    RoundButton(Lucide.X, stringResource(R.string.common_dismiss), { dismiss(s) }, size = 34.dp, tint = c.textTertiary)
                }
            },
            onClick = { onReviewSms(s) },
        )
        }
        }
    }
}

/** A detected payment that's just spending or income: not a payback or a subscription's payment, which need a look. */
fun plainDetected(s: SmsSuggestion, state: HomeUiState): Boolean =
    s.move == null && s.currency == null &&
    com.leftovers.app.util.Payback.find(s.merchant, s.amountMinor, s.isIncome, state.owed) == null &&
        com.leftovers.app.data.SubscriptionMatch.waiting(s.amountMinor, s.isIncome, s.merchant, s.epochDay, state.recurring) == null &&
        com.leftovers.app.data.SubscriptionMatch.find(s.amountMinor, s.isIncome, s.merchant, s.epochDay, state.recurring, state.entries) == null
