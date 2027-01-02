package com.leftovers.app.ui.screens

import com.leftovers.app.ui.components.privateAmount
import com.leftovers.app.ui.components.LocalUndo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import com.leftovers.app.data.TxType
import com.leftovers.app.data.TransactionItem
import com.leftovers.app.data.TransactionRepository
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leftovers.app.data.Account
import com.leftovers.app.data.AccountRepository
import com.leftovers.app.data.AccountWithBalance
import com.leftovers.app.data.Palette
import com.leftovers.app.data.openBalances
import com.leftovers.app.data.SettingsRepository
import com.leftovers.app.data.Transfer
import com.leftovers.app.ui.AppViewModelProvider
import com.leftovers.app.ui.components.sharedContainer
import com.leftovers.app.ui.components.CategoryIcon
import com.leftovers.app.ui.components.Chip
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.GlassScreen
import com.leftovers.app.ui.components.ListRow
import com.leftovers.app.ui.components.RoundButton
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.RollingText
import com.leftovers.app.ui.components.RowDivider
import com.leftovers.app.ui.components.SecondaryButton
import com.leftovers.app.ui.components.SectionHeader
import com.leftovers.app.ui.components.appear
import com.leftovers.app.ui.components.frosted
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.CategoryIcons
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.AmountInput
import com.leftovers.app.util.LocalMoney
import com.leftovers.app.util.friendlyLabel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Where an account's balance comes from, so a surprising number can be traced. */
data class BalanceBreakdown(
    val opening: Long,
    val income: Long,
    val spent: Long,
    val transfersIn: Long,
    val transfersOut: Long,
    /** Still open: money lent out of this account, and money borrowed into it. */
    val lent: Long = 0,
    val borrowed: Long = 0,
    /**
     * Settled through this account: bills logged as not paid yet and paid from it, income that came in later, and
     * money paid back for entries that had no account. Out is positive. Money lent and paid back through the same
     * account evens out and isn't here.
     */
    val settled: Long = 0,
    /** Corrections to the balance (#104): what they add, less than nothing when they take away. */
    val corrected: Long = 0,
    val entries: Int,
    /** Entries dated before the account was added, whose effect the opening balance may already include. */
    val olderCount: Int,
    val olderNet: Long,
) {
    val balance: Long get() = opening + income - spent + transfersIn - transfersOut - lent + borrowed - settled + corrected
}

/** Where [account]'s balance comes from: the same sums the balance itself is made of (see AccountDao). */
fun balanceBreakdown(
    account: Account,
    items: List<TransactionItem>,
    transferList: List<Transfer>,
    debtList: List<com.leftovers.app.data.Debt>,
    corrections: List<com.leftovers.app.data.BalanceCorrection> = emptyList(),
): BalanceBreakdown {
    val mine = items.filter { it.accountId == account.id }
    val here = debtList.filter { it.accountId == account.id }
    // Still open with someone, as lent or borrowed; a part paid on a bill not paid yet is settling, not lending.
    val open = here.filter { !it.settled && !(it.repayment && it.unpaid) }
    val addedOn = java.time.Instant.ofEpochMilli(account.createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
    val older = mine.filter { it.epochDay < addedOn }
    return BalanceBreakdown(
        opening = account.openingMinor,
        income = mine.filter { it.type == TxType.INCOME }.sumOf { it.amountMinor },
        spent = mine.filter { it.type == TxType.EXPENSE }.sumOf { it.amountMinor },
        transfersIn = transferList.filter { it.toAccountId == account.id }.sumOf { it.amountMinor },
        transfersOut = transferList.filter { it.fromAccountId == account.id }.sumOf { it.amountMinor },
        lent = open.filter { it.amountMinor > 0 }.sumOf { it.amountMinor },
        borrowed = open.filter { it.amountMinor < 0 }.sumOf { -it.amountMinor },
        settled = (here - open.toSet()).sumOf { it.amountMinor },
        corrected = corrections.filter { it.accountId == account.id }.sumOf { it.amountMinor },
        entries = mine.size,
        olderCount = older.size,
        olderNet = older.sumOf { if (it.type == TxType.INCOME) it.amountMinor else -it.amountMinor },
    )
}

class AccountsViewModel(
    private val repository: AccountRepository,
    private val settings: SettingsRepository,
    transactions: TransactionRepository,
    private val planning: com.leftovers.app.data.PlanningRepository,
) : ViewModel() {
    /** Paid (or received) [amountMinor] of what's open with [person], out of or into [accountId]. */
    fun settleUp(person: String, amountMinor: Long, accountId: Long?, done: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch { done(planning.settleUpUndoable(person, amountMinor, accountId, chosen = true)) }
    }

    /** The accounts in this order, as they were dragged (#47). */
    fun reorder(ids: List<Long>) {
        viewModelScope.launch { repository.reorder(ids) }
    }

    val debts: StateFlow<List<com.leftovers.app.data.Debt>> =
        planning.debts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allTransactions: StateFlow<List<TransactionItem>> =
        transactions.allTransactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun breakdown(account: Account, items: List<TransactionItem>, transferList: List<Transfer>, debtList: List<com.leftovers.app.data.Debt> = debts.value): BalanceBreakdown =
        balanceBreakdown(account, items, transferList, debtList, corrections.value)

    /** Corrections to balances (#104). */
    val corrections: StateFlow<List<com.leftovers.app.data.BalanceCorrection>> =
        repository.corrections.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Keeps [correction]; [onDone] gets the Undo, which takes it back. */
    fun correct(correction: com.leftovers.app.data.BalanceCorrection, onDone: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val id = repository.saveCorrection(correction)
            val saved = correction.copy(id = if (correction.id == 0L) id else correction.id)
            onDone { repository.deleteCorrection(saved) }
        }
    }

    // Starts with the accounts Home already has, so the page's first frame is the real one, not an empty list.
    val accounts: StateFlow<List<AccountWithBalance>> =
        repository.accounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), repository.lastAccounts)
    val transfers: StateFlow<List<Transfer>> =
        repository.transfers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val repeating: StateFlow<List<com.leftovers.app.data.RepeatingTransfer>> =
        repository.repeatingTransfers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Stops it repeating; what it already moved stays. */
    fun stopRepeating(r: com.leftovers.app.data.RepeatingTransfer) {
        viewModelScope.launch { repository.deleteRepeating(r) }
    }

    /** How often it goes or when it ends, changed (#83, #97); one ended by it is done at once. */
    fun updateRepeating(r: com.leftovers.app.data.RepeatingTransfer) {
        viewModelScope.launch {
            repository.saveRepeating(r)
            repository.postDueTransfers()
        }
    }
    /** The app's currency and the rates set for others, for accounts in their own currency. */
    val appCurrency: StateFlow<String> =
        settings.settings.map { it.currencyCode }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "INR")
    val rates: StateFlow<Map<String, String>> =
        settings.settings.map { it.foreignRates }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())
    val autoRates: StateFlow<Boolean> =
        settings.settings.map { it.autoRates }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setAutoRates(enabled: Boolean) {
        viewModelScope.launch { settings.setAutoRates(enabled) }
    }

    /** Today's rate for [code], once, when the user taps for it. */
    fun todaysRate(code: String, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val base = settings.settings.first().currencyCode
            onResult(com.leftovers.app.util.ExchangeRates.fetch(base, listOf(code)).mapCatching { it[code] ?: error("No rate for $code today") })
        }
    }

    /** What each account's bank last said its balance was, from an SMS (#59). */
    val bankBalances: StateFlow<Map<Long, com.leftovers.app.data.BankFigure>> =
        settings.settings.map { it.bankBalances }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /**
     * Sets [account]'s balance to what its bank said, with a correction for the difference (#104), so it's clear
     * later why the balance changed; entries stay as they are. [onDone] gets the Undo.
     */
    fun matchBank(account: AccountWithBalance, bankMinor: Long, onDone: (suspend () -> Unit) -> Unit) {
        val fix = com.leftovers.app.data.correctionTo(account, bankMinor, java.time.LocalDate.now().toEpochDay(), "Matched the bank") ?: return
        correct(fix, onDone)
    }

    val defaultAccountId: StateFlow<Long> =
        settings.settings.map { it.defaultAccountId }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1L)

    fun save(account: Account, makeDefault: Boolean, rate: String? = null) {
        viewModelScope.launch {
            val code = account.currency
            if (code != null && !rate.isNullOrBlank()) settings.setForeignRate(code, rate)
            val newId = repository.saveAccount(account)
            val id = if (account.id == 0L) newId else account.id
            if (makeDefault && id > 0) settings.setDefaultAccount(id)
        }
    }

    fun delete(account: Account, onBlocked: (AccountRepository.InUse) -> Unit) {
        viewModelScope.launch {
            val used = repository.deleteAccount(account)
            if (used.total > 0) onBlocked(used)
        }
    }

    fun moveEntries(from: Long, to: Long, onDone: (AccountRepository.Moved) -> Unit) {
        viewModelScope.launch { onDone(repository.moveEntries(from, to)) }
    }

    fun undoMove(ids: AccountRepository.Moved, backTo: Long) {
        viewModelScope.launch { repository.setAccount(ids, backTo) }
    }

    fun deleteTransfer(transfer: Transfer) {
        viewModelScope.launch { repository.deleteTransfer(transfer) }
    }
}

/** What an account is, when it isn't a plain cash or bank account, before the rest of its line. */
private fun accountLine(a: AccountWithBalance, rest: String?): String? {
    // Not when the name says it already ("HDFC credit card").
    val kind = com.leftovers.app.data.AccountKind.label(a.kind).takeIf { a.kind != com.leftovers.app.data.AccountKind.CASH && !a.name.contains(it, ignoreCase = true) }
    return listOfNotNull(kind, rest).joinToString(" · ").ifEmpty { null }
}

/** What's owed on a card or loan, as a plain amount (its balance is below zero by that much). */
private fun AccountWithBalance.owedText(appMoney: com.leftovers.app.util.Money): String {
    val m = currency?.let { com.leftovers.app.util.Money(it, appMoney.exact) } ?: appMoney
    return m.format(-(if (currency != null) nativeMinor ?: 0L else balanceMinor))
}

/** One row per person with what's open with them; [onOpen] settles it. */
@Composable
private fun PeopleRows(list: List<com.leftovers.app.data.PersonBalance>, first: Boolean, onOpen: (com.leftovers.app.data.PersonBalance) -> Unit) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    list.forEachIndexed { i, b ->
        if (i > 0 || !first) RowDivider()
        val unpaid = b.entries.filter { it.unpaid && !it.repayment }
        val owesYou = b.netMinor > 0
        ListRow(
            title = b.person,
            subtitle = when {
                unpaid.isNotEmpty() -> (if (owesYou) "Not received yet" else if (unpaid.all { it.paidFor }) "Paid for you" else "Not paid yet") + (unpaid.firstOrNull()?.note?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
                owesYou -> "Lent"
                else -> "Borrowed"
            },
            leading = {
                Box(Modifier.size(42.dp).clip(CircleShape).background(c.glass), contentAlignment = Alignment.Center) {
                    Icon(if (unpaid.isNotEmpty()) Lucide.CalendarClock else Lucide.HandCoins, contentDescription = null, tint = if (owesYou) c.positive else c.warning, modifier = Modifier.size(20.dp))
                }
            },
            trailing = { Text(money.format(kotlin.math.abs(b.netMinor)), style = MaterialTheme.typography.titleSmall, color = if (owesYou) c.positive else c.textPrimary, modifier = Modifier.privateAmount()) },
            onClick = { onOpen(b) },
        )
    }
}

/** Six dots to hold a row by while reordering. */
@Composable
internal fun GripHandle(color: androidx.compose.ui.graphics.Color) {
    androidx.compose.foundation.Canvas(Modifier.size(width = 22.dp, height = 22.dp)) {
        val r = 1.6.dp.toPx()
        for (x in listOf(size.width * 0.35f, size.width * 0.65f)) for (y in listOf(size.height * 0.25f, size.height * 0.5f, size.height * 0.75f)) {
            drawCircle(color, r, androidx.compose.ui.geometry.Offset(x, y))
        }
    }
}

/** A kind of account as a tile: its icon over a short name, tinted with the account's colour when chosen. */
@Composable
private fun KindTile(kind: String, selected: Boolean, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalAppColors.current
    val bg by animateColorAsState(if (selected) accent.copy(alpha = 0.20f) else c.glass, androidx.compose.animation.core.tween(160), label = "kindBg")
    val edge by animateColorAsState(if (selected) accent else c.borderBottom, androidx.compose.animation.core.tween(160), label = "kindEdge")
    val tint by animateColorAsState(if (selected) accent else c.textSecondary, androidx.compose.animation.core.tween(160), label = "kindTint")
    Column(
        modifier
            .pressable(onClick, pressedScale = 0.94f)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(if (selected) 1.5.dp else 1.dp, edge, RoundedCornerShape(18.dp))
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(CategoryIcons[kindIcons[kind] ?: "wallet"], contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(
            kindShort(kind),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) c.textPrimary else c.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun kindShort(kind: String) = when (kind) {
    com.leftovers.app.data.AccountKind.INVEST -> "Invest"
    com.leftovers.app.data.AccountKind.THING -> "Things"
    com.leftovers.app.data.AccountKind.CARD -> "Card"
    com.leftovers.app.data.AccountKind.LOAN -> "Loan"
    else -> "Money"
}

private fun kindHint(kind: String) = when (kind) {
    com.leftovers.app.data.AccountKind.INVEST -> "Demat, mutual funds, PPF, FD, RD. Money moved in is a transfer, not spending."
    com.leftovers.app.data.AccountKind.THING -> "A bike, gold, a laptop, at what it's worth. Change its value any time."
    com.leftovers.app.data.AccountKind.CARD -> "Spending on it adds to what you owe; paying the bill is a transfer."
    com.leftovers.app.data.AccountKind.LOAN -> "What's left to pay. Each payment from your bank is a transfer to it."
    else -> "Cash, a bank account or a wallet: money you spend from."
}

/** The icon a new account gets for what it is, until one's picked. */
private val kindIcons = mapOf(
    com.leftovers.app.data.AccountKind.CASH to "wallet",
    com.leftovers.app.data.AccountKind.INVEST to "trending-up",
    com.leftovers.app.data.AccountKind.THING to "gem",
    com.leftovers.app.data.AccountKind.CARD to "credit-card",
    com.leftovers.app.data.AccountKind.LOAN to "landmark",
)

private val accountIcons = listOf(
    "banknote", "landmark", "wallet", "credit-card", "smartphone", "piggy-bank", "coins", "building", "briefcase", "trending-up",
    "hand-coins", "gem", "shield", "house", "globe", "plane", "laptop", "store", "shopping-bag", "gift", "graduation-cap", "heart-pulse",
)

@Composable
fun AccountsScreen(
    onBack: () -> Unit,
    /** Opens an entry to change it. */
    onOpenTransaction: (Long) -> Unit = {},
    /** Opens the add screen's Transfer page, from (or to) this account; null for none in particular. */
    onTransfer: (Long?) -> Unit = {},
    /** Opens Money owed: everything lent and borrowed, settled or not. */
    onOpenDebts: () -> Unit = {},
    viewModel: AccountsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val transfers by viewModel.transfers.collectAsStateWithLifecycle()
    val repeating by viewModel.repeating.collectAsStateWithLifecycle()
    var stopping by remember { mutableStateOf<com.leftovers.app.data.RepeatingTransfer?>(null) }
    // A repeating one, open to change how often it goes and when it ends, or to stop it.
    var managingId by rememberSaveable { mutableStateOf<Long?>(null) }
    repeating.firstOrNull { it.id == managingId }?.let { r ->
        RepeatingSheet(
            r,
            from = accounts.find { it.id == r.fromAccountId }?.name ?: "?",
            to = accounts.find { it.id == r.toAccountId }?.name ?: "?",
            amount = if (r.whole) "All of it" else LocalMoney.current.format(r.amountMinor),
            onChange = viewModel::updateRepeating,
            onStop = { managingId = null; stopping = r },
            onDismiss = { managingId = null },
        )
    }
    stopping?.let { r ->
        GlassAlertDialog(
            onDismissRequest = { stopping = null },
            title = { Text(if (r.once) "Cancel this transfer?" else "Stop this transfer?") },
            text = { Text(if (r.once) "It won't happen." else "It won't happen again. The transfers it already made stay as they are.", color = LocalAppColors.current.textSecondary) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { viewModel.stopRepeating(r); stopping = null }) { Text(if (r.once) "Cancel it" else "Stop", color = LocalAppColors.current.negative) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { stopping = null }) { Text("Keep", color = LocalAppColors.current.textSecondary) } },
        )
    }
    val bank by viewModel.bankBalances.collectAsStateWithLifecycle()
    val defaultId by viewModel.defaultAccountId.collectAsStateWithLifecycle()
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Account?>(null) }
    var transferring by rememberSaveable { mutableStateOf(false) }
    var moving by remember { mutableStateOf<Account?>(null) }
    // Tapping an account opens a card with its balance and latest entries; Edit there opens the editor.
    var viewing by remember { mutableStateOf<Long?>(null) }
    // The account whose balance is being corrected (#104).
    var correcting by remember { mutableStateOf<Long?>(null) }
    // Moving accounts up and down instead of opening them (#47).
    var arranging by remember { mutableStateOf(false) }
    var hidden by remember { mutableStateOf<Long?>(null) }
    var viewingFrom by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val rowBounds = remember { mutableMapOf<Long, androidx.compose.ui.geometry.Rect>() }
    val debtList by viewModel.debts.collectAsStateWithLifecycle()
    val people = remember(debtList) { debtList.openBalances() }
    val sheet = remember(accounts, people) { com.leftovers.app.data.ownAndOwe(accounts, people) }
    val owning = accounts.filterNot { com.leftovers.app.data.AccountKind.owes(it.kind) }
    val owing = accounts.filter { com.leftovers.app.data.AccountKind.owes(it.kind) }
    var settling by remember { mutableStateOf<com.leftovers.app.data.PersonBalance?>(null) }
    val settleUndo = LocalUndo.current
    settling?.let { b ->
        val view = androidx.compose.ui.platform.LocalView.current
        SettleSheet(b, accounts, onDismiss = { settling = null }) { amount, account ->
            viewModel.settleUp(b.person, amount, account) { restore -> settleUndo.show(settledMessage(b, amount), com.leftovers.app.ui.icons.Lucide.Check, restore) }
            com.leftovers.app.ui.components.Haptics.confirm(view)
            settling = null
        }
    }

    GlassScreen(
        title = "Accounts",
        onBack = onBack,
        snackbar = snackbar,
        bottomBar = {
            Row(
                Modifier.frosted(fadeTop = true).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 26.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SecondaryButton("Transfer", { if (accounts.size >= 2) onTransfer(null) else transferring = true }, Modifier.weight(1f), icon = Lucide.ArrowRightLeft)
                PrimaryButton(
                    "New account",
                    { editing = Account(name = "", icon = "wallet", color = Palette.IRIS) },
                    Modifier.weight(1f),
                    icon = Lucide.Plus,
                )
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 12.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        ) {
            item {
                Glass(Modifier.sharedContainer("accounts").fillMaxWidth().appear(0), strong = true, shape = RoundedCornerShape(32.dp)) {
                    Column(Modifier.padding(22.dp)) {
                        // What you own less what you owe: every account, and what people owe you or you owe them.
                        Text("Net worth", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        // Not until the accounts are in: from ₹0, it would roll up to the real figure on every visit.
                        if (accounts.isEmpty()) Text(" ", style = MaterialTheme.typography.displaySmall)
                        else RollingText(money.format(sheet.netWorthMinor), MaterialTheme.typography.displaySmall, if (sheet.netWorthMinor < 0) c.negative else c.textPrimary, modifier = Modifier.privateAmount())
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            Column {
                                Text("Own", style = MaterialTheme.typography.labelMedium, color = c.textTertiary)
                                Text(money.formatWhole(sheet.ownMinor), style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.privateAmount())
                            }
                            Column {
                                Text("Owe", style = MaterialTheme.typography.labelMedium, color = c.textTertiary)
                                Text(money.formatWhole(sheet.oweMinor), style = MaterialTheme.typography.titleSmall, color = if (sheet.oweMinor > 0) c.negative else c.textPrimary, modifier = Modifier.privateAmount())
                            }
                            Column {
                                Text("On Home", style = MaterialTheme.typography.labelMedium, color = c.textTertiary)
                                Text(money.formatWhole(accounts.filterNot { it.outOfTotal }.sumOf { it.balanceMinor }), style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.privateAmount())
                            }
                        }
                    }
                }
            }
            // Just the first account so far: what adding the rest is for, with the button for it.
            // (Not while they're still loading: there's always at least one account.)
            if (accounts.size == 1 && people.isEmpty()) item {
                Glass(Modifier.fillMaxWidth().padding(top = 14.dp).appear(1), shape = RoundedCornerShape(24.dp)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        com.leftovers.app.ui.components.IconTile(Lucide.Landmark, c.accent, size = 40.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Add your bank, cards and savings", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            Text("Each one here, and your net worth adds them up.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            Modifier.clip(CircleShape).background(c.accent)
                                .pressable({ editing = Account(name = "", icon = "wallet", color = Palette.IRIS) }, pressedScale = 0.94f)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) { Text("Add", style = MaterialTheme.typography.labelLarge, color = c.onAccent) }
                    }
                }
            }
            item {
                SectionHeader(
                    "What you own", Modifier.appear(1),
                    action = if (owning.size > 1) (if (arranging) "Done" else "Reorder") else null,
                    onAction = { arranging = !arranging },
                )
            }
            item {
                Glass(Modifier.fillMaxWidth().appear(1)) {
                    // While reordering, a row is held and dragged up or down; otherwise it opens the account.
                    Column {
                    com.leftovers.app.ui.components.DragReorderColumn(
                        owning, key = { it.id }, enabled = arranging,
                        // What you own first, then what you owe, as everywhere accounts are listed.
                        onOrder = { list -> viewModel.reorder(list.map { it.id } + owing.map { it.id }) },
                        modifier = Modifier.padding(vertical = 6.dp),
                    ) { a, i, lifted ->
                        // Lifted, it sits on a solid card: see-through, the shadow under it showed as a light outline.
                        Column(Modifier.background(if (lifted) androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh else androidx.compose.ui.graphics.Color.Transparent)) {
                            if (i > 0 && !lifted) RowDivider()
                            ListRow(
                                title = a.name,
                                modifier = Modifier
                                    .trackScreenBounds { rowBounds[a.id] = it }
                                    .then(if (hidden == a.id) Modifier.graphicsLayer { alpha = 0f } else Modifier),
                                subtitle = accountLine(a, bankLine(a, bank[a.id], money) ?: if (a.id == defaultId) "Default for new entries" else null),
                                leading = { CategoryIcon(a.icon, a.color, size = 42.dp) },
                                trailing = {
                                    if (arranging) GripHandle(c.textTertiary)
                                    else Text(
                                        a.shownBalance(money),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (a.shownNegative) c.negative else c.textPrimary,
                                        modifier = Modifier.privateAmount(),
                                    )
                                },
                                onClick = if (arranging) null else ({ viewingFrom = rowBounds[a.id]; viewing = a.id }),
                            )
                        }
                    }
                    // People (or a client) who owe you: tap to mark it received.
                    PeopleRows(people.filter { it.netMinor > 0 }, first = owning.isEmpty()) { settling = it }
                    }
                }
            }
            val owedPeople = people.filter { it.netMinor < 0 }
            if (owing.isNotEmpty() || owedPeople.isNotEmpty()) {
                item { SectionHeader("What you owe", Modifier.appear(2)) }
                item {
                    Glass(Modifier.fillMaxWidth().appear(2)) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            owing.forEachIndexed { i, a ->
                                if (i > 0) RowDivider()
                                ListRow(
                                    title = a.name,
                                    modifier = Modifier.trackScreenBounds { rowBounds[a.id] = it }.then(if (hidden == a.id) Modifier.graphicsLayer { alpha = 0f } else Modifier),
                                    subtitle = accountLine(a, null),
                                    leading = { CategoryIcon(a.icon, a.color, size = 42.dp) },
                                    trailing = { Text(a.owedText(money), style = MaterialTheme.typography.titleSmall, color = if (a.balanceMinor < 0) c.negative else c.textPrimary, modifier = Modifier.privateAmount()) },
                                    onClick = { viewingFrom = rowBounds[a.id]; viewing = a.id },
                                )
                            }
                            // Bills not paid yet, and money borrowed: tap to mark it paid, from an account.
                            PeopleRows(owedPeople, first = owing.isEmpty()) { settling = it }
                        }
                    }
                }
            }
            if (debtList.isNotEmpty()) {
                item {
                    Text(
                        "Everything lent and borrowed is in Money owed",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.accent,
                        modifier = Modifier.padding(top = 12.dp, start = 6.dp).pressable(onOpenDebts, pressedScale = 0.97f).padding(vertical = 6.dp),
                    )
                }
            }
            // Transfers that happen every month (savings on payday) or once on a later day (an FD maturing, #97), with
            // when each goes next and when it last moved money; tap one to stop it.
            if (repeating.isNotEmpty()) {
                item { SectionHeader(if (repeating.all { it.once }) "Scheduled transfers" else "Repeating and scheduled transfers", Modifier.appear(2)) }
                item {
                    Glass(Modifier.fillMaxWidth().appear(2)) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            repeating.forEachIndexed { i, r ->
                                if (i > 0) RowDivider(inset = 16.dp)
                                val from = accounts.find { it.id == r.fromAccountId }?.name ?: "?"
                                val to = accounts.find { it.id == r.toAccountId }?.name ?: "?"
                                ListRow(
                                    title = "$from → $to",
                                    subtitle = listOfNotNull(
                                        if (r.once) "Once, ${r.nextDate().friendlyLabel()}" else "${everyText(r.everyMonths).replaceFirstChar { it.uppercase() }} · next ${r.nextDate().friendlyLabel()}",
                                        r.endDate?.let { "until ${untilText(it)}" },
                                        r.lastDate()?.let { "last moved ${it.friendlyLabel()}" },
                                        r.note,
                                    ).filter { it.isNotBlank() }.joinToString(" · "),
                                    onClick = { if (r.once) stopping = r else managingId = r.id },
                                    trailing = { Text(if (r.whole) "All of it" else money.format(r.amountMinor), style = MaterialTheme.typography.titleSmall, color = c.textPrimary) },
                                )
                            }
                        }
                    }
                }
            }
            if (transfers.isNotEmpty()) {
                item { SectionHeader("Recent transfers", Modifier.appear(2)) }
                item {
                    Glass(Modifier.fillMaxWidth().appear(2)) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            transfers.take(10).forEachIndexed { i, t ->
                                if (i > 0) RowDivider(inset = 16.dp)
                                val from = accounts.find { it.id == t.fromAccountId }?.name ?: "?"
                                val to = accounts.find { it.id == t.toAccountId }?.name ?: "?"
                                ListRow(
                                    title = "$from → $to",
                                    subtitle = listOf(LocalDate.ofEpochDay(t.epochDay).friendlyLabel(), t.note).filter { it.isNotBlank() }.joinToString(" · "),
                                    trailing = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(money.format(t.amountMinor), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                            Icon(
                                                Lucide.X, contentDescription = "Delete transfer", tint = c.textTertiary,
                                                modifier = Modifier.padding(start = 10.dp).size(18.dp).pressable({ viewModel.deleteTransfer(t) }),
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    accounts.firstOrNull { it.id == viewing }?.let { a ->
        val all by viewModel.allTransactions.collectAsStateWithLifecycle()
        val debts by viewModel.debts.collectAsStateWithLifecycle()
        val b = viewModel.breakdown(a.toAccount(), all, transfers, debts)
        val figure = bank[a.id]?.takeIf { a.currency == null }
        // The bank's figure is behind the app's when something was added to this account after that message.
        val changedSince = figure != null && (
            all.any { it.accountId == a.id && it.createdAt > figure.at } ||
                transfers.any { (it.fromAccountId == a.id || it.toAccountId == a.id) && it.createdAt > figure.at } ||
                debts.any { it.accountId == a.id && it.createdAt > figure.at }
            )
        val undo = LocalUndo.current
        val latest = all.filter { it.accountId == a.id }.sortedWith(compareByDescending<TransactionItem> { it.epochDay }.thenByDescending { it.createdAt }).take(4)
        MorphCard(from = viewingFrom, onDismiss = { viewing = null; hidden = null }, onReveal = { hidden = null }, onShown = { hidden = viewing }) { close ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(a.icon, a.color, size = 52.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.name, style = MaterialTheme.typography.titleLarge, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull("Default".takeIf { a.id == defaultId }, if (b.entries == 1) "1 entry" else "${b.entries} entries").joinToString(" · "),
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
                val owes = com.leftovers.app.data.AccountKind.owes(a.kind)
                Text(
                    when {
                        owes -> "Owed"
                        a.kind == com.leftovers.app.data.AccountKind.INVEST || a.kind == com.leftovers.app.data.AccountKind.THING -> "Worth"
                        else -> "Balance"
                    },
                    style = MaterialTheme.typography.labelLarge, color = c.textSecondary,
                )
                Text(if (owes) a.owedText(money) else a.shownBalance(money), style = MaterialTheme.typography.displaySmall, maxLines = 1, softWrap = false, autoSize = com.leftovers.app.ui.components.fitTo(MaterialTheme.typography.displaySmall), color = if (a.shownNegative) c.negative else c.textPrimary, modifier = Modifier.privateAmount())
                if (a.currency != null) {
                    Text("About ${money.formatWhole(a.balanceMinor)} converted. In and out below are in ${money.symbol}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.privateAmount())
                }
                Text(
                    "In ${money.formatWhole(b.income + b.transfersIn + b.borrowed + maxOf(0, -b.settled) + maxOf(0, b.corrected))} · Out ${money.formatWhole(b.spent + b.transfersOut + b.lent + maxOf(0, b.settled) + maxOf(0, -b.corrected))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            // What the bank's last message said (#59), and a way to make the app agree when it doesn't.
            if (figure != null) {
                val apart = figure.minor - a.balanceMinor
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Your bank said ${money.format(figure.minor)} ${bankWhen(figure.at)}" + when {
                            apart == 0L -> ", the same as here."
                            changedSince -> ". You've added to this account since, so it may not match."
                            else -> ", ${money.format(kotlin.math.abs(apart))} ${if (apart > 0) "more" else "less"} than here."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                    if (apart != 0L && !changedSince) {
                        SecondaryButton("Match the bank: ${money.format(figure.minor)}", {
                            viewModel.matchBank(a, figure.minor) { restore -> undo.show("${a.name} matches the bank", restore) }
                        }, Modifier.fillMaxWidth(), icon = Lucide.Check)
                    }
                }
            }
            if (latest.isNotEmpty()) {
                Column {
                    Text("Latest", style = MaterialTheme.typography.labelLarge, color = c.textSecondary, modifier = Modifier.padding(bottom = 4.dp))
                    latest.forEachIndexed { i, item ->
                        if (i > 0) RowDivider(inset = 50.dp)
                        // Like the rest of the app, an entry opens to change it.
                        Row(
                            Modifier.fillMaxWidth().pressable({ close { onOpenTransaction(item.id) } }, pressedScale = 0.98f).padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CategoryIcon(item.categoryEmoji, item.categoryColor, size = 36.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(com.leftovers.app.data.noteText(item.note).ifBlank { item.categoryName }, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.date.friendlyLabel(), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            }
                            Text(
                                // In the account's own currency when it was entered in it.
                                item.foreignCurrency?.takeIf { it == a.currency && item.foreignMinor != null }
                                    ?.let { com.leftovers.app.util.Money(it).signed(item.foreignMinor!!, item.type) }
                                    ?: money.signed(item.amountMinor, item.type),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (item.type == TxType.INCOME) c.positive else c.textPrimary,
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (accounts.size >= 2) SecondaryButton("Transfer", { close { onTransfer(a.id) } }, Modifier.weight(1f), icon = Lucide.ArrowRightLeft)
                PrimaryButton("Edit", { close { editing = a.toAccount() } }, Modifier.weight(1.4f), icon = Lucide.Pencil)
            }
            // Off from the bank (#104): set it right without counting it as spending or income.
            val (correctTip, correctTipSeen) = com.leftovers.app.ui.components.rememberOnceTip(com.leftovers.app.data.Tips.CORRECT)
            if (correctTip) {
                com.leftovers.app.ui.components.OnceTipBubble(
                    "New:", "set a balance to what your bank shows,\nwithout counting it as spending", correctTipSeen,
                    Modifier.align(Alignment.CenterHorizontally),
                )
            }
            Text(
                "Balance off? Correct it",
                style = MaterialTheme.typography.labelLarge,
                color = c.textSecondary,
                modifier = Modifier.align(Alignment.CenterHorizontally).pressable({ correctTipSeen(); close { correcting = a.id } }).padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }

    accounts.firstOrNull { it.id == correcting }?.let { a ->
        val undo = LocalUndo.current
        val rates by viewModel.rates.collectAsStateWithLifecycle()
        CorrectBalanceSheet(a, a.currency?.let { rates[it] }, onDismiss = { correcting = null }) { fix ->
            correcting = null
            viewModel.correct(fix) { restore -> undo.show("${a.name} corrected", Lucide.Check) { restore() } }
        }
    }

    editing?.let { account ->
        val all by viewModel.allTransactions.collectAsStateWithLifecycle()
        val debts by viewModel.debts.collectAsStateWithLifecycle()
        AccountEditor(
            initial = account,
            breakdown = if (account.id != 0L) viewModel.breakdown(account, all, transfers, debts) else null,
            isDefault = account.id == defaultId,
            onDismiss = { editing = null },
            appCurrency = viewModel.appCurrency.collectAsStateWithLifecycle().value,
            rates = viewModel.rates.collectAsStateWithLifecycle().value,
            autoRates = viewModel.autoRates.collectAsStateWithLifecycle().value,
            onAutoRates = viewModel::setAutoRates,
            onTodaysRate = viewModel::todaysRate,
            onSave = { a, makeDefault, rate ->
                viewModel.save(a, makeDefault, rate)
                editing = null
            },
            onMoveEntries = if (account.id != 0L && accounts.size >= 2) {
                {
                    moving = account
                    editing = null
                }
            } else {
                null
            },
            onDelete = if (account.id != 0L && account.id != defaultId) {
                {
                    viewModel.delete(account) { used ->
                        scope.launch { snackbar.showSnackbar(cantDeleteMessage(account.name, used.entries, used.transfers)) }
                    }
                    editing = null
                }
            } else {
                null
            },
        )
    }

    moving?.let { source ->
        MoveEntriesSheet(
            source = source,
            targets = accounts.filter { it.id != source.id },
            onDismiss = { moving = null },
        ) { target ->
            moving = null
            viewModel.moveEntries(source.id, target.id) { ids ->
                scope.launch {
                    if (ids.isEmpty()) {
                        snackbar.showSnackbar("${source.name} had no entries to move")
                    } else {
                        val result = snackbar.showSnackbar(
                            "Moved ${ids.size} ${if (ids.size == 1) "entry" else "entries"} to ${target.name}",
                            actionLabel = "Undo",
                            duration = SnackbarDuration.Long,
                        )
                        if (result == SnackbarResult.ActionPerformed) viewModel.undoMove(ids, source.id)
                    }
                }
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(transferring, accounts.size) {
        if (transferring && accounts.size < 2) {
            transferring = false
            snackbar.showSnackbar("Add a second account to transfer between them")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountEditor(
    initial: Account,
    breakdown: BalanceBreakdown?,
    isDefault: Boolean,
    appCurrency: String,
    rates: Map<String, String>,
    autoRates: Boolean,
    onAutoRates: (Boolean) -> Unit,
    onTodaysRate: (String, (Result<String>) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Account, Boolean, String?) -> Unit,
    onMoveEntries: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val c = LocalAppColors.current
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var icon by rememberSaveable { mutableStateOf(initial.icon) }
    var color by rememberSaveable { mutableStateOf(initial.color) }
    // An account in its own currency is opened, entered and shown in it (#30).
    var currency by rememberSaveable { mutableStateOf(initial.currency) }
    var rate by rememberSaveable { mutableStateOf(initial.currency?.let { rates[it] }.orEmpty()) }
    var pickCurrency by rememberSaveable { mutableStateOf(false) }
    var fetchingRate by remember { mutableStateOf(false) }
    var rateProblem by remember { mutableStateOf<String?>(null) }
    // An account in its own currency needs its rate, or its entries couldn't be counted (#30).
    val rateOk = currency == null || (rate.toBigDecimalOrNull()?.signum() ?: 0) > 0
    // Cash and bank, investments, things you own, or a card or loan you owe on.
    var kind by rememberSaveable { mutableStateOf(initial.kind) }
    // A card or loan is entered as what's owed on it; it's kept below zero.
    val startOpening = com.leftovers.app.data.typedOpening(initial.kind, if (initial.currency != null) initial.openingNative ?: 0L else initial.openingMinor)
    var opening by rememberSaveable { mutableStateOf(if (startOpening != 0L) AmountInput.fromMinor(startOpening) else "") }
    var makeDefault by rememberSaveable { mutableStateOf(isDefault) }
    var inBudget by rememberSaveable { mutableStateOf(!initial.outOfBudget) }
    var inTotal by rememberSaveable { mutableStateOf(!initial.outOfTotal) }
    var digits by rememberSaveable { mutableStateOf(initial.smsDigits.orEmpty()) }

    if (pickCurrency) {
        CurrencyPickerSheet(currency ?: appCurrency, onDismiss = { pickCurrency = false }) { code ->
            currency = code.takeIf { it != appCurrency }
            if (currency != null && rate.isBlank()) rate = rates[code].orEmpty()
            pickCurrency = false
        }
    }
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(icon, color, size = 52.dp)
                Spacer(Modifier.width(14.dp))
                Text(if (initial.id == 0L) "New account" else "Edit account", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            }
            GlassTextField(
                name, { name = it.take(24) },
                placeholder = when (kind) {
                    com.leftovers.app.data.AccountKind.INVEST -> "e.g. Zerodha, PPF, Mutual funds"
                    com.leftovers.app.data.AccountKind.THING -> "e.g. Bike, Gold, Laptop"
                    com.leftovers.app.data.AccountKind.CARD -> "e.g. HDFC credit card"
                    com.leftovers.app.data.AccountKind.LOAN -> "e.g. Home loan, Bike loan"
                    else -> "e.g. HDFC, GPay, Cash"
                },
                label = "Name",
            )
            com.leftovers.app.ui.components.FormLabel("What it is")
            // Five tiles in one row, an icon over a short name, with what the chosen one means under them.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.leftovers.app.data.AccountKind.all.forEach { k ->
                    KindTile(k, selected = k == kind, accent = Color(color), modifier = Modifier.weight(1f), onClick = {
                        if (k != kind && initial.id == 0L) {
                            // A new account starts in or out of Home's balance and the budget by what it is, and
                            // with an icon to match; both can still be changed.
                            val spend = com.leftovers.app.data.AccountKind.spendable(k)
                            inBudget = spend
                            inTotal = spend
                            if (icon in kindIcons.values || icon == "wallet") icon = kindIcons[k] ?: icon
                        }
                        // The same starting amount, read the new way: a balance, or what's owed on a card or loan.
                        val kept = com.leftovers.app.data.openingFor(kind, AmountInput.toMinor(opening) ?: 0L)
                        val shown = com.leftovers.app.data.typedOpening(k, kept)
                        opening = if (shown != 0L) AmountInput.fromMinor(shown) else ""
                        kind = k
                    })
                }
            }
            Text(
                kindHint(kind),
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                modifier = Modifier.padding(start = 6.dp).animateContentSize(),
            )
            ListRow(
                "Currency",
                subtitle = currency?.let { code -> com.leftovers.app.util.currencyOptions.firstOrNull { it.code == code }?.let { "${it.name} (${it.code})" } ?: code }
                    ?: "Same as the app ($appCurrency)",
                leading = { com.leftovers.app.ui.components.IconTile(Lucide.Coins, c.textPrimary, size = 38.dp) },
                trailing = { Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp)) },
                onClick = { pickCurrency = true },
            )
            if (currency != null) {
                GlassTextField(
                    rate,
                    { v -> rate = v.filter { it.isDigit() || it == '.' }.take(12); rateProblem = null },
                    placeholder = "e.g. 83.2",
                    label = "1 $currency in ${com.leftovers.app.util.Money(appCurrency).symbol}",
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                )
                // Today's rate on request, and daily if the user wants (#30).
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Chip(if (fetchingRate) "Getting today's rate…" else "Get today's rate", {
                        val code = currency ?: return@Chip
                        fetchingRate = true
                        onTodaysRate(code) { result ->
                            fetchingRate = false
                            result.fold({ rate = it; rateProblem = null }, { rateProblem = "Couldn't get today's rate: ${com.leftovers.app.util.WebDavPlace.problem(it)}" })
                        }
                    }, icon = Lucide.Download)
                }
                rateProblem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.negative, modifier = Modifier.padding(start = 6.dp)) }
                ListRow(
                    "Keep rates up to date",
                    subtitle = "Fetches today's rates once a day from currency-api, a free and open service",
                    trailing = {
                        androidx.compose.material3.Switch(
                            checked = autoRates,
                            onCheckedChange = com.leftovers.app.ui.components.toggleHaptic(onAutoRates),
                            colors = androidx.compose.material3.SwitchDefaults.colors(
                                checkedTrackColor = c.accent,
                                checkedThumbColor = c.onAccent,
                                uncheckedTrackColor = c.glass,
                                uncheckedBorderColor = c.borderTop,
                                uncheckedThumbColor = c.textSecondary,
                            ),
                        )
                    },
                )
                Text(
                    "Entries in this account are entered and shown in $currency. Totals, budgets and charts count them in $appCurrency at this rate.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textTertiary,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            MoneyDial(
                opening,
                { opening = it },
                label = if (initial.id != 0L) openingLabel(kind) else when (kind) {
                    com.leftovers.app.data.AccountKind.INVEST -> "What it's worth now"
                    com.leftovers.app.data.AccountKind.THING -> "What it's worth"
                    com.leftovers.app.data.AccountKind.CARD -> "Owed on it now"
                    com.leftovers.app.data.AccountKind.LOAN -> "Left to pay now"
                    else -> "Current balance when you start tracking"
                },
                symbol = currency?.let { com.leftovers.app.util.Money(it).symbol },
            )
            if (kind == com.leftovers.app.data.AccountKind.CASH || kind == com.leftovers.app.data.AccountKind.CARD) GlassTextField(
                digits,
                { v -> digits = v.filter(Char::isDigit).take(4) },
                placeholder = "e.g. 1234",
                label = "Account or card ending (for SMS)",
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
            )
            if (kind == com.leftovers.app.data.AccountKind.CASH || kind == com.leftovers.app.data.AccountKind.CARD) Text(
                "Bank SMS that mention these last digits are added to this account.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textTertiary,
                modifier = Modifier.padding(start = 6.dp),
            )
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // First: an icon from a picture of your own, such as your bank's logo.
                OwnIcons(icon, color) { icon = it }
                accountIcons.forEach { key ->
                    val selected = key == icon
                    val bg by animateColorAsState(if (selected) Color(color).copy(alpha = 0.22f) else c.glass, label = "accIcon")
                    Box(
                        Modifier.size(46.dp).pressable({ icon = key }, pressedScale = 0.9f).clip(RoundedCornerShape(15.dp)).background(bg)
                            .border(1.dp, if (selected) Color(color) else c.borderBottom, RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(CategoryIcons[key], contentDescription = key, tint = if (selected) Color(color) else c.textSecondary, modifier = Modifier.size(22.dp)) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Palette.all.take(8).forEach { col ->
                    Box(
                        Modifier.size(28.dp).pressable({ color = col }, pressedScale = 0.85f).clip(CircleShape).background(Color(col))
                            .then(if (col == color) Modifier.border(2.dp, c.textPrimary, CircleShape) else Modifier),
                    )
                }
            }
            // A savings account, say, can be left out of the budget and of the total (#33).
            @Composable
            fun Toggle(title: String, subtitle: String, on: Boolean, onChange: (Boolean) -> Unit) = ListRow(
                title,
                subtitle = subtitle,
                trailing = {
                    androidx.compose.material3.Switch(
                        checked = on,
                        onCheckedChange = com.leftovers.app.ui.components.toggleHaptic(onChange),
                        colors = androidx.compose.material3.SwitchDefaults.colors(
                            checkedTrackColor = c.accent,
                            checkedThumbColor = c.onAccent,
                            uncheckedTrackColor = c.glass,
                            uncheckedBorderColor = c.borderTop,
                            uncheckedThumbColor = c.textSecondary,
                        ),
                    )
                },
            )
            Toggle("Count in Safe to spend", if (inBudget) "Its spending uses up your budget" else "Its spending doesn't use up your budget", inBudget) { inBudget = it }
            Toggle("Count in All accounts", if (inTotal) "Its balance is in the total on Home" else "Its balance is left out of the total", inTotal) { inTotal = it }
            Chip(
                if (makeDefault) "Default for new entries" else "Make this the default",
                onClick = { makeDefault = !makeDefault },
                icon = if (makeDefault) Lucide.CircleCheck else Lucide.Plus,
                selected = makeDefault,
            )
            PrimaryButton(
                "Save",
                {
                    val typed = com.leftovers.app.data.openingFor(kind, AmountInput.toMinor(opening) ?: 0L)
                    onSave(
                        initial.copy(
                            kind = kind,
                            name = name.trim(), icon = icon, color = color, smsDigits = digits.ifBlank { null },
                            currency = currency,
                            outOfBudget = !inBudget,
                            outOfTotal = !inTotal,
                            openingNative = if (currency != null) typed else null,
                            openingMinor = if (currency != null) com.leftovers.app.data.toAppCurrency(typed, rate) else typed,
                        ),
                        makeDefault,
                        rate.takeIf { currency != null },
                    )
                },
                Modifier.fillMaxWidth(),
                enabled = name.isNotBlank() && rateOk,
            )
            if (breakdown != null) BalanceBreakdownCard(breakdown, initial.createdAt)
            if (onMoveEntries != null) {
                SecondaryButton("Move its entries to another account", onMoveEntries, Modifier.fillMaxWidth(), icon = Lucide.Repeat)
            }
            if (onDelete != null) {
                Text("Delete account", style = MaterialTheme.typography.labelLarge, color = c.negative, modifier = Modifier.align(Alignment.CenterHorizontally).pressable(onDelete))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TransferSheet(
    accounts: List<AccountWithBalance>,
    onDismiss: () -> Unit,
    /** A transfer being changed; null for a new one. */
    initial: Transfer? = null,
    onSave: (Long, Long, Long, String, LocalDate) -> Unit,
) {
    val c = LocalAppColors.current
    val start = initial
    var from by rememberSaveable { mutableStateOf(start?.fromAccountId ?: accounts[0].id) }
    // The day it happened: today unless it's being caught up on later (#54).
    var day by rememberSaveable { mutableStateOf(start?.epochDay ?: LocalDate.now().toEpochDay()) }
    var picking by remember { mutableStateOf(false) }
    var to by rememberSaveable { mutableStateOf(start?.toAccountId ?: accounts[1].id) }
    var amount by rememberSaveable { mutableStateOf(start?.amountMinor?.takeIf { it > 0 }?.let(AmountInput::fromMinor) ?: "") }
    var note by rememberSaveable { mutableStateOf(start?.note.orEmpty()) }
    val minor = AmountInput.toMinor(amount) ?: 0L

    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(if (initial == null) "Move money" else "Edit transfer", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            Text("Transfers between your own accounts don't count as spending or income.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            com.leftovers.app.ui.components.FormLabel("From")
            com.leftovers.app.ui.components.AccountCards(accountChoices(accounts), from, { id -> id?.let { from = it; if (to == it) to = accounts.first { a -> a.id != it }.id } })
            com.leftovers.app.ui.components.FormLabel("To")
            com.leftovers.app.ui.components.AccountCards(accountChoices(accounts.filter { it.id != from }), to, { id -> id?.let { to = it } })
            MoneyDial(amount, { amount = it }, label = "Amount")
            Chip(LocalDate.ofEpochDay(day).friendlyLabel(), onClick = { picking = true }, icon = com.leftovers.app.ui.icons.Lucide.Calendar)
            GlassTextField(note, { note = it.take(60) }, placeholder = "e.g. ATM withdrawal", label = "Note (optional)")
            PrimaryButton(if (initial == null) "Transfer" else "Save", { onSave(from, to, minor, note.trim(), LocalDate.ofEpochDay(day)) }, Modifier.fillMaxWidth(), enabled = minor > 0 && from != to)
        }
    }
    if (picking) {
        val utc = java.time.ZoneOffset.UTC
        val todayUtc = LocalDate.now().atStartOfDay(utc).toInstant().toEpochMilli()
        val state = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(day).atStartOfDay(utc).toInstant().toEpochMilli(),
            // A transfer that hasn't happened yet would move a balance early, so up to today only.
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayUtc
            },
        )
        GlassDatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    state.selectedDateMillis?.let { day = java.time.Instant.ofEpochMilli(it).atZone(utc).toLocalDate().toEpochDay() }
                    picking = false
                }) { Text("Done", color = c.textPrimary) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { picking = false }) { Text("Cancel", color = c.textSecondary) } },
        ) { androidx.compose.material3.DatePicker(state) }
    }
}

/** Picks where every entry of [source] should go, e.g. before deleting an account. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveEntriesSheet(
    source: Account,
    targets: List<AccountWithBalance>,
    onDismiss: () -> Unit,
    onMove: (AccountWithBalance) -> Unit,
) {
    val c = LocalAppColors.current
    var to by rememberSaveable { mutableStateOf(targets.first().id) }
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Move entries from ${source.name}", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            Text(
                "Every expense and income logged in ${source.name} moves to the account you pick, and both balances update. Transfers stay as they are.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            com.leftovers.app.ui.components.FormLabel("Move to")
            com.leftovers.app.ui.components.AccountCards(accountChoices(targets), to, { id -> id?.let { to = it } })
            PrimaryButton("Move entries", { targets.find { it.id == to }?.let(onMove) }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun BalanceBreakdownCard(b: BalanceBreakdown, createdAt: Long) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    @Composable
    fun line(label: String, amount: Long, sign: String, color: Color = c.textPrimary) {
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
            Text("$sign${money.format(amount)}", style = MaterialTheme.typography.bodyMedium, color = color)
        }
    }
    Glass(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("How this balance adds up", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
            Spacer(Modifier.height(8.dp))
            line("Opening balance", b.opening, "")
            line("Income (${b.entries} entries in total)", b.income, "+ ", c.positive)
            line("Spending", b.spent, "− ", c.negative)
            if (b.transfersIn > 0) line("Transfers in", b.transfersIn, "+ ")
            if (b.transfersOut > 0) line("Transfers out", b.transfersOut, "− ")
            if (b.lent > 0) line("Lent, not paid back yet", b.lent, "− ")
            if (b.borrowed > 0) line("Borrowed, not paid back yet", b.borrowed, "+ ")
            // Bills paid later, income that came in later, and money paid back into another account.
            if (b.settled > 0) line("Settled with people", b.settled, "− ")
            if (b.settled < 0) line("Settled with people", -b.settled, "+ ")
            if (b.corrected > 0) line("Corrections", b.corrected, "+ ")
            if (b.corrected < 0) line("Corrections", -b.corrected, "− ")
            RowDivider(inset = 0.dp)
            Spacer(Modifier.height(4.dp))
            line("Balance", b.balance, "")
            if (b.olderCount > 0) {
                val added = java.time.Instant.ofEpochMilli(createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().friendlyLabel()
                Spacer(Modifier.height(8.dp))
                Text(
                    "${b.olderCount} ${if (b.olderCount == 1) "entry is" else "entries are"} dated before you added this account ($added), " +
                        "changing it by ${money.format(b.olderNet)}. If the opening balance you typed already included ${if (b.olderCount == 1) "it" else "them"}, " +
                        "${if (b.olderCount == 1) "it is" else "they are"} counted twice: set the opening balance to what the account held before ${if (b.olderCount == 1) "it" else "them"}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.warning,
                )
            }
        }
    }
}

/** "Bank: ₹12,000 · today" under an account, when its bank has said; null otherwise. */
private fun bankLine(a: AccountWithBalance, figure: com.leftovers.app.data.BankFigure?, money: com.leftovers.app.util.Money): String? {
    if (figure == null || a.currency != null) return null
    return "Bank: ${money.format(figure.minor)} · ${bankWhen(figure.at)}"
}

/** When a bank message came: "today at 9:42 AM", "yesterday", or its date. */
private fun bankWhen(at: Long): String {
    val zone = java.time.ZoneId.systemDefault()
    val time = java.time.Instant.ofEpochMilli(at).atZone(zone)
    val day = time.toLocalDate()
    val today = LocalDate.now()
    return when (day) {
        today -> "today at " + time.toLocalTime().format(java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT))
        today.minusDays(1) -> "yesterday"
        else -> "on " + day.friendlyLabel()
    }
}

/**
 * A repeating transfer (#83, #97): how often it goes, when it ends (an RD's last instalment) with how many are left,
 * or stop it. A new cycle starts from its next transfer, so none is skipped or doubled.
 */
@Composable
private fun RepeatingSheet(
    r: com.leftovers.app.data.RepeatingTransfer,
    from: String,
    to: String,
    amount: String,
    onChange: (com.leftovers.app.data.RepeatingTransfer) -> Unit,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalAppColors.current
    var pickingEnd by rememberSaveable { mutableStateOf(false) }
    val next = r.nextDate()
    GlassSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column {
                Text("$from → $to", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                Text("$amount · next ${next.friendlyLabel()}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            com.leftovers.app.ui.components.FormLabel("Repeats")
            com.leftovers.app.ui.components.ChoiceRail(
                listOf(1, 3, 6, 12),
                r.everyMonths.takeIf { it in listOf(1, 3, 6, 12) } ?: 1,
                { when (it) { 1 -> "Monthly"; 12 -> "Yearly"; else -> "$it months" } },
                { every -> if (every != r.everyMonths) onChange(r.copy(everyMonths = every, startMonth = java.time.YearMonth.from(next).toString())) },
            )
            val end = r.endDate
            com.leftovers.app.ui.components.FormLabel("Ends")
            com.leftovers.app.ui.components.ChoiceRail(
                listOf(false, true),
                end != null,
                { if (it) end?.let(::untilText) ?: "On a day" else "Never" },
                { on -> if (on) pickingEnd = true else onChange(r.copy(endsOn = null)) },
                icon = { if (it) Lucide.Calendar else null },
            )
            if (end != null) {
                // From its next one to the end.
                val left = generateSequence(java.time.YearMonth.from(next)) { it.plusMonths(1) }
                    .takeWhile { it <= java.time.YearMonth.from(end) }.filter { r.isDueIn(it) }.map { r.chargeDate(it) }.toList()
                Text(
                    when (left.size) {
                        0 -> "Nothing more before then"
                        1 -> "One more, on ${left.single().friendlyLabel()}, then it's done"
                        else -> "${left.size} more, the last on ${untilText(left.last())}, then it's done"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            Text(
                "Stop it · what it already moved stays",
                style = MaterialTheme.typography.labelLarge,
                color = c.negative,
                modifier = Modifier.align(Alignment.CenterHorizontally).pressable(onStop),
            )
        }
    }
    if (pickingEnd) {
        DayPickerDialog(
            r.endDate ?: next.plusYears(1),
            "Last day",
            onPick = { d -> onChange(r.copy(endsOn = d.toString())) },
            onDismiss = { pickingEnd = false },
            latest = null,
        )
    }
}

/**
 * What an account's amount dial is, once the account is in use: what it held when tracking started, not what it
 * holds now, which its entries and transfers have moved since. Typing today's balance here would count them twice;
 * Balance off? Correct it is for that.
 */
internal fun openingLabel(kind: String): String = when (kind) {
    com.leftovers.app.data.AccountKind.INVEST, com.leftovers.app.data.AccountKind.THING -> "What it was worth when you started tracking"
    com.leftovers.app.data.AccountKind.CARD -> "Owed on it when you started tracking"
    com.leftovers.app.data.AccountKind.LOAN -> "Left to pay when you started tracking"
    else -> "Balance when you started tracking"
}

/** Why [name] can't be deleted yet, and what to do first: its entries can be moved, its transfers deleted. */
internal fun cantDeleteMessage(name: String, entries: Int, transfers: Int): String {
    fun count(n: Int, one: String, many: String) = if (n == 1) "1 $one" else "$n $many"
    val what = listOfNotNull(
        count(entries, "entry", "entries").takeIf { entries > 0 },
        count(transfers, "transfer", "transfers").takeIf { transfers > 0 },
    ).joinToString(" and ")
    val first = when {
        entries > 0 && transfers > 0 -> "Move its entries to another account and delete the ${if (transfers == 1) "transfer" else "transfers"} in Activity first"
        entries > 0 -> "Move ${if (entries == 1) "it" else "them"} to another account first"
        else -> "Delete ${if (transfers == 1) "it" else "them"} in Activity first"
    }
    return "$name has $what, so it can't be deleted. $first"
}
