package com.leftovers.app.ui.screens

import com.leftovers.app.ui.components.Haptics
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.leftovers.app.util.ReceiptStore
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leftovers.app.data.Debt
import com.leftovers.app.data.MAX_DEBT_PHOTOS
import com.leftovers.app.data.photosToPath
import com.leftovers.app.data.PersonBalance
import com.leftovers.app.data.PlanningRepository
import com.leftovers.app.data.openBalances
import com.leftovers.app.data.settledUps
import com.leftovers.app.data.settledWith
import com.leftovers.app.ui.AppViewModelProvider
import com.leftovers.app.ui.components.sharedContainer
import com.leftovers.app.ui.components.Chip
import com.leftovers.app.ui.components.RoundButton
import com.leftovers.app.ui.components.SecondaryButton
import com.leftovers.app.ui.components.EmptyState
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.GlassScreen
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.RowDivider
import com.leftovers.app.ui.components.SegmentedToggle
import com.leftovers.app.ui.components.appear
import com.leftovers.app.ui.components.frosted
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.AmountInput
import com.leftovers.app.util.LocalMoney
import com.leftovers.app.util.friendlyLabel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

class DebtsViewModel(
    private val repository: com.leftovers.app.data.TransactionRepository,
    private val planning: PlanningRepository,
    accountRepository: com.leftovers.app.data.AccountRepository,
    private val settings: com.leftovers.app.data.SettingsRepository,
) : ViewModel() {
    /** How friends can pay you back, put in your reminders. */
    val pay: StateFlow<com.leftovers.app.util.SharedOwed.Pay?> =
        settings.payDetailsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun setPay(pay: com.leftovers.app.util.SharedOwed.Pay) = viewModelScope.launch { settings.setPayDetails(com.leftovers.app.util.SharedOwed.clean(pay)) }

    val accounts: StateFlow<List<com.leftovers.app.data.AccountWithBalance>> =
        accountRepository.accounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val defaultAccountId: StateFlow<Long?> =
        settings.settings.map<com.leftovers.app.data.AppSettings, Long?> { it.defaultAccountId }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Null until loaded, so the screen doesn't flash "All square" first. */
    val balances: StateFlow<List<PersonBalance>?> =
        planning.debts.map { it.openBalances() }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Everyone ever recorded, for quick picking. */
    val people: StateFlow<List<String>> =
        planning.debts.map { all -> all.map { it.person.trim() }.distinctBy { it.lowercase() } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(debt: Debt) = viewModelScope.launch { planning.saveDebt(debt) }
    fun delete(debt: Debt) = viewModelScope.launch { planning.deleteDebt(debt) }

    /** Takes a split bill's person off it, keeping the bill's total; [done] gets the Undo. */
    fun removeFromSplit(debt: Debt, spread: Boolean, done: (suspend () -> Unit) -> Unit) = viewModelScope.launch {
        done(planning.removeFromSplit(debt, spread) { repository.saveTransaction(it) })
    }
    /** Settled by mistake is easily put right (#109): [done] gets the Undo. */
    fun settleEntry(debt: Debt, done: (suspend () -> Unit) -> Unit) = viewModelScope.launch { done(planning.settleEntryUndoable(debt)) }
    fun settle(person: String) = viewModelScope.launch { planning.settle(person) }
    fun settleUp(person: String, amountMinor: Long, accountId: Long?, done: (suspend () -> Unit) -> Unit) =
        viewModelScope.launch { done(planning.settleUpUndoable(person, amountMinor, accountId, chosen = true)) }
    /** Not really paid back: open again (#109); [done] gets the Undo. */
    fun reopen(debt: Debt, done: (suspend () -> Unit) -> Unit) = viewModelScope.launch { planning.reopen(debt)?.let(done) }

    /** What's been settled, each settle-up with its steps (#109). */
    val settled: StateFlow<List<com.leftovers.app.data.SettledUp>> =
        planning.debts.map { it.settledUps() }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

/** Money lent to and borrowed from people. It never counts as spending or income. */
@Composable
fun DebtsScreen(
    onBack: () -> Unit,
    onOpenBill: (Long) -> Unit = {},
    /** Something this person bought you: the add screen, with them as who paid. */
    onPaidFor: (String) -> Unit = {},
    viewModel: DebtsViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val loadedBalances by viewModel.balances.collectAsStateWithLifecycle()
    val balances = loadedBalances.orEmpty()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val defaultAccountId by viewModel.defaultAccountId.collectAsStateWithLifecycle()
    val c = LocalAppColors.current
    val money = LocalMoney.current
    var editing by remember { mutableStateOf<Debt?>(null) }
    var settling by remember { mutableStateOf<String?>(null) }
    val pay by viewModel.pay.collectAsStateWithLifecycle()
    var editingPay by remember { mutableStateOf(false) }
    val view = androidx.compose.ui.platform.LocalView.current
    val owedToYou = balances.filter { it.netMinor > 0 }.sumOf { it.netMinor }
    val youOwe = balances.filter { it.netMinor < 0 }.sumOf { -it.netMinor }
    val settled by viewModel.settled.collectAsStateWithLifecycle()
    var showingSettled by remember { mutableStateOf<com.leftovers.app.data.SettledUp?>(null) }
    var allSettled by rememberSaveable { mutableStateOf(false) }
    val undoBar = com.leftovers.app.ui.components.LocalUndo.current
    // Settled up, all of it or in parts: each settle-up with its steps, to look back on or reopen (#109).
    val history: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        if (settled.isNotEmpty()) item(key = "settled") {
            Column(Modifier.appear(2), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Settled", style = MaterialTheme.typography.labelLarge, color = c.textSecondary, modifier = Modifier.padding(start = 6.dp, top = 8.dp))
                val (reopenTip, reopenTipSeen) = com.leftovers.app.ui.components.rememberOnceTip(com.leftovers.app.data.Tips.REOPEN)
                if (reopenTip) {
                    com.leftovers.app.ui.components.OnceTipBubble("New:", "every step of a settle-up is kept here.\nSettled by mistake? Open it and Reopen", reopenTipSeen, Modifier.align(Alignment.CenterHorizontally))
                }
                Glass(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        val shown = if (allSettled) settled else settled.take(SETTLED_SHOWN)
                        shown.forEachIndexed { i, s ->
                            if (i > 0) RowDivider(inset = 16.dp)
                            com.leftovers.app.ui.components.ListRow(
                                s.person,
                                subtitle = listOfNotNull(
                                    settledAmountLabel(s, money::format),
                                    s.entries.count { it.repayment }.takeIf { it > 1 }?.let { "in $it parts" },
                                    s.day?.let { LocalDate.ofEpochDay(it).friendlyLabel() },
                                ).joinToString(" · "),
                                trailing = { Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp)) },
                                onClick = { showingSettled = s; if (reopenTip) reopenTipSeen() },
                            )
                        }
                        if (settled.size > SETTLED_SHOWN) {
                            RowDivider(inset = 16.dp)
                            Text(
                                if (allSettled) "Show fewer" else "Show all ${settled.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.accent,
                                modifier = Modifier.fillMaxWidth().pressable({ allSettled = !allSettled }, pressedScale = 0.98f).padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    GlassScreen(
        title = "Money owed",
        subtitle = "Lent and borrowed · kept out of your budget",
        onBack = onBack,
        bottomBar = {
            Box(Modifier.frosted(fadeTop = true).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 26.dp, bottom = 16.dp)) {
                PrimaryButton("Add", { editing = Debt(person = "", amountMinor = 0) }, Modifier.fillMaxWidth(), icon = Lucide.Plus)
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 12.dp, bottom = padding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (loadedBalances == null) return@LazyColumn
            if (balances.isEmpty()) {
                item {
                    Glass(Modifier.fillMaxWidth().appear(0)) {
                        EmptyState(
                            Lucide.HandCoins,
                            "All square",
                            "Note down money you lend or borrow, like splitting a dinner. Settle up when it's paid back.",
                        )
                    }
                }
                history()
                return@LazyColumn
            }
            item {
                Glass(Modifier.fillMaxWidth().appear(0), strong = true, shape = RoundedCornerShape(32.dp)) {
                    Row(Modifier.padding(22.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("You're owed", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                            Text(money.format(owedToYou), style = MaterialTheme.typography.headlineSmall, maxLines = 1, softWrap = false, autoSize = com.leftovers.app.ui.components.fitTo(MaterialTheme.typography.headlineSmall), color = c.positive)
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("You owe", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                            Text(money.format(youOwe), style = MaterialTheme.typography.headlineSmall, maxLines = 1, softWrap = false, autoSize = com.leftovers.app.ui.components.fitTo(MaterialTheme.typography.headlineSmall), color = c.textPrimary)
                        }
                    }
                }
            }
            // Someone owes you: your UPI ID or payment link can go in the reminder, so paying you back is one tap for them.
            if (owedToYou > 0 && pay != null) {
                item(key = "pay") {
                    val p = pay!!
                    Glass(Modifier.fillMaxWidth().appear(1), shape = RoundedCornerShape(26.dp)) {
                        com.leftovers.app.ui.components.ListRow(
                            if (p.isEmpty) "Get paid back in one tap" else "Reminders say how to pay you",
                            subtitle = if (p.isEmpty) "Add your UPI ID or a payment link" else listOf(p.upi, p.linkHost).filter { it.isNotBlank() }.joinToString(" · "),
                            leading = { com.leftovers.app.ui.components.IconTile(Lucide.Wallet, c.positive, size = 38.dp) },
                            trailing = { androidx.compose.material3.Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp)) },
                            onClick = { editingPay = true },
                        )
                    }
                }
            }
            items(balances, key = { it.person.lowercase() }) { b ->
                Glass(Modifier.sharedContainer("owed-${b.person.lowercase()}").fillMaxWidth().appear(1), shape = RoundedCornerShape(26.dp)) {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(b.person, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Text(
                                    when {
                                        b.netMinor > 0 -> "Owes you ${money.format(b.netMinor)}"
                                        b.netMinor < 0 -> "You owe ${money.format(-b.netMinor)}"
                                        b.pendingOnly -> "Amount pending"
                                        else -> "Even"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (b.netMinor > 0) c.positive else c.textSecondary,
                                )
                            }
                            // Someone who owes you can be reminded, in a message you send from WhatsApp, SMS or any app.
                            if (b.netMinor > 0) {
                                val context = androidx.compose.ui.platform.LocalContext.current
                                Spacer(Modifier.padding(start = 12.dp))
                                val remindScope = rememberCoroutineScope()
                                RoundButton(Lucide.Bell, "Remind ${b.person}", {
                                    remindScope.launch { com.leftovers.app.util.DebtReminder.share(context, com.leftovers.app.util.DebtReminder.withLink(context, b, money.currency.currencyCode, money::format), b.person) }
                                })
                                Spacer(Modifier.padding(start = 8.dp))
                            }
                            // Nothing to pay back until an amount is in.
                            // A bill not paid yet is paid, not paid back; income not received yet is received.
                            // Something a friend paid for you is paid back, like a loan.
                            val bill = b.entries.filter { !it.repayment }.all { it.unpaid && !it.paidFor }
                            if (!b.pendingOnly) Chip(if (b.netMinor > 0) "Received" else if (bill) "Paid" else "Paid back", { settling = b.person }, icon = Lucide.Check)
                        }
                        // They paid you back in kind: something they bought you, taken off what they owe.
                        if (b.netMinor > 0) {
                            Row(
                                Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp).pressable({ onPaidFor(b.person) }, pressedScale = 0.97f).padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Lucide.Gift, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Bought you something? Take it off", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                            }
                        }
                        b.entries.forEach { d ->
                            RowDivider(inset = 16.dp)
                            Row(
                                Modifier.fillMaxWidth().pressable({ editing = d }, pressedScale = 0.985f).padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    listOfNotNull(// The amount already says it was paid for you.
                                    com.leftovers.app.data.unpaidLabelOf(d).takeIf { d.unpaid && !d.repayment && !d.paidFor }, "Split".takeIf { d.splitOf != null && !d.unpaid }, d.note.ifBlank { null }, LocalDate.ofEpochDay(d.epochDay).friendlyLabel()).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                if (d.photos.isNotEmpty()) {
                                    Icon(Lucide.Camera, contentDescription = if (d.photos.size == 1) "Has a photo" else "Has ${d.photos.size} photos", tint = c.textTertiary, modifier = Modifier.padding(end = 8.dp).size(14.dp))
                                }
                                Text(
                                    debtAmountLabel(d, money::format),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.textPrimary,
                                )
                                // Like other rows that open something, it ends in a chevron.
                                Icon(Lucide.ChevronRight, contentDescription = "Edit", tint = c.textTertiary, modifier = Modifier.padding(start = 6.dp).size(18.dp))
                            }
                        }
                    }
                }
            }
            history()
        }
    }

    showingSettled?.let { s ->
        SettledSheet(s, onDismiss = { showingSettled = null }, onOpen = { showingSettled = null; editing = it }, onReopen = s.day?.let {
            {
                viewModel.reopen(s.entries.first()) { restore -> undoBar.show("${s.person} reopened", com.leftovers.app.ui.icons.Lucide.RotateCcw, restore) }
                Haptics.confirm(view)
                showingSettled = null
            }
        })
    }

    balances.firstOrNull { it.person.equals(settling, ignoreCase = true) }?.let { b ->
        SettleSheet(b, accounts, onDismiss = { settling = null }) { amount, account ->
            viewModel.settleUp(b.person, amount, account) { restore -> undoBar.show(settledMessage(b, amount), com.leftovers.app.ui.icons.Lucide.Check, restore) }
            Haptics.confirm(view)
            settling = null
        }
    }

    if (editingPay) PayDetailsSheet(pay ?: com.leftovers.app.util.SharedOwed.Pay(), onSave = { viewModel.setPay(it); editingPay = false }, onDismiss = { editingPay = false })
    editing?.let { debt ->
        DebtEditor(
            initial = debt,
            people = people,
            accounts = accounts,
            defaultAccountId = defaultAccountId,
            onDismiss = { editing = null },
            onSave = {
                viewModel.save(it)
                editing = null
            },
            onOpenBill = { editing = null; onOpenBill(it) },
            onRemoveFromSplit = { spread ->
                viewModel.removeFromSplit(debt, spread) { restore -> undoBar.show("${debt.person.trim()} taken off the bill", restore) }
                editing = null
            },
            onDelete = if (debt.id != 0L) {
                {
                    viewModel.delete(debt)
                    editing = null
                }
            } else {
                null
            },
            onSettle = {
                viewModel.settleEntry(it) { restore -> undoBar.show("${debt.person.trim()} settled", com.leftovers.app.ui.icons.Lucide.Check, restore) }
                editing = null
            },
            onReopen = {
                viewModel.reopen(debt) { restore -> undoBar.show("${debt.person.trim()} reopened", com.leftovers.app.ui.icons.Lucide.RotateCcw, restore) }
                editing = null
            },
        )
    }
}

/** Settle-ups shown before Show all. */
private const val SETTLED_SHOWN = 5

/** For the Undo bar after settling: what was paid, and by whom. */
fun settledMessage(b: com.leftovers.app.data.PersonBalance, amountMinor: Long): String =
    if (amountMinor >= abs(b.netMinor)) "Settled with ${b.person}" else "Part paid back, with ${b.person}"

/** What a settle-up came to: "Received ₹1,000", "Paid back ₹400", or "Evened out". */
private fun settledAmountLabel(s: com.leftovers.app.data.SettledUp, format: (Long) -> String): String {
    val bill = s.entries.filter { !it.repayment }.all { it.unpaid && !it.paidFor }
    return when {
        s.paidMinor > 0 -> "Received ${format(s.paidMinor)}"
        s.paidMinor < 0 -> (if (bill) "Paid " else "Paid back ") + format(-s.paidMinor)
        else -> "Evened out"
    }
}

/** An entry's line in Money owed: "Lent ₹500", "Paid back ₹200", "To pay ₹400". */
private fun debtAmountLabel(d: Debt, format: (Long) -> String): String =
    if (d.isPending) (if (d.theyOwe) "Lent · amount pending" else "Borrowed · amount pending")
    else when {
        d.repayment && d.amountMinor < 0 -> "Received "
        d.repayment -> if (d.unpaid) "Paid " else "Paid back "
        d.unpaid && d.paidFor -> "Paid for you "
        d.unpaid -> if (d.amountMinor > 0) "To receive " else "To pay "
        d.amountMinor > 0 -> "Lent "
        else -> "Borrowed "
    } + format(abs(d.amountMinor))

/**
 * A settle-up step by step (#109): what was lent or borrowed, and each part paid back, in order. Reopen takes back
 * the payment that settled it, so what it settled is owed again; earlier parts stay paid.
 */
@Composable
private fun SettledSheet(s: com.leftovers.app.data.SettledUp, onDismiss: () -> Unit, onOpen: (Debt) -> Unit, onReopen: (() -> Unit)?) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text(s.person, style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                Text(
                    listOfNotNull(settledAmountLabel(s, money::format), s.day?.let { "settled " + LocalDate.ofEpochDay(it).friendlyLabel() }).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.positive,
                )
            }
            Glass(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    s.entries.forEachIndexed { i, d ->
                        if (i > 0) RowDivider(inset = 16.dp)
                        // Each step opens, with its photos (#109): proof stays with what it was for.
                        Row(Modifier.fillMaxWidth().pressable({ onOpen(d) }, pressedScale = 0.985f).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (d.repayment) Lucide.Check else Lucide.HandCoins,
                                contentDescription = null,
                                tint = if (d.repayment) c.positive else c.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                // A payment's own note ("Paid back") only repeats its amount's label.
                                listOfNotNull(LocalDate.ofEpochDay(d.epochDay).friendlyLabel(), d.note.ifBlank { null }?.takeUnless { d.repayment && it in setOf("Paid back", "Received", "Paid") }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            if (d.photos.isNotEmpty()) {
                                Icon(Lucide.Camera, contentDescription = if (d.photos.size == 1) "Has a photo" else "Has ${d.photos.size} photos", tint = c.textTertiary, modifier = Modifier.padding(end = 8.dp).size(14.dp))
                            }
                            Text(debtAmountLabel(d, money::format), style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                            Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.padding(start = 6.dp).size(18.dp))
                        }
                    }
                }
            }
            if (onReopen != null) {
                SecondaryButton("Reopen", onReopen, Modifier.fillMaxWidth(), icon = Lucide.RotateCcw)
                val last = s.last
                Text(
                    if (last != null) "Not really paid? The last payment, ${money.format(abs(last.amountMinor))}, is taken back, and that's owed again."
                    else "Not really even? It's all open again.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textTertiary,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

/** A settled entry's story: what it was, when it was lent or borrowed and paid back, the account, and where it came from. */
@Composable
private fun SettledDetails(d: Debt, accounts: List<com.leftovers.app.data.AccountWithBalance>) {
    val c = LocalAppColors.current
    val money = com.leftovers.app.util.LocalMoney.current
    val lent = d.theyOwe
    val rows = listOfNotNull(
        (if (lent) "Lent" else "Borrowed") to money.format(abs(d.amountMinor)),
        "On" to LocalDate.ofEpochDay(d.epochDay).friendlyLabel(),
        "Settled" to (d.settledOn?.let { LocalDate.ofEpochDay(it).friendlyLabel() } ?: "Paid back"),
        (if (lent) "Paid from" else "Received into") to (accounts.firstOrNull { it.id == d.accountId }?.name ?: "No account"),
        ("From" to "A split bill").takeIf { d.splitOf != null && !d.unpaid },
        "Added" to java.time.Instant.ofEpochMilli(d.createdAt).atZone(java.time.ZoneId.systemDefault()).let {
            it.toLocalDate().friendlyLabel() + " · " + it.toLocalTime().format(java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT))
        },
    )
    com.leftovers.app.ui.components.Glass(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Lucide.Check, contentDescription = null, tint = c.positive, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (lent) "Received · settled" else "Paid back · settled", style = MaterialTheme.typography.titleSmall, color = c.positive)
            }
            rows.forEach { (label, value) ->
                Row {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                    Text(value, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DebtEditor(
    initial: Debt,
    people: List<String>,
    onDismiss: () -> Unit,
    onSave: (Debt) -> Unit,
    onDelete: (() -> Unit)?,
    /** This entry paid back in full, with any changes made here: Received for money lent, Paid back for borrowed. */
    onSettle: ((Debt) -> Unit)? = null,
    accounts: List<com.leftovers.app.data.AccountWithBalance> = emptyList(),
    defaultAccountId: Long? = null,
    /** For a share of a split bill: take its person off the bill, sharing their amount out or taking it on. */
    onRemoveFromSplit: ((spread: Boolean) -> Unit)? = null,
    /** For a share of a split bill: opens the bill itself, to change its total and everyone's shares at once. */
    onOpenBill: ((billId: Long) -> Unit)? = null,
    /** Settled, but not really paid back (#109): open again, with the payment that settled it taken back. */
    onReopen: (() -> Unit)? = null,
) {
    val c = LocalAppColors.current
    // New entries start on the default account; older ones made before this keep no account until one is picked.
    val known = accounts.map { it.id }
    var accountId by rememberSaveable {
        mutableStateOf(
            if (initial.id == 0L) initial.accountId ?: defaultAccountId?.takeIf { it in known } ?: known.firstOrNull()
            else initial.accountId,
        )
    }
    var lent by rememberSaveable { mutableStateOf(initial.id == 0L && initial.amountMinor == 0L || initial.theyOwe) }
    var person by rememberSaveable { mutableStateOf(initial.person) }
    var amountText by rememberSaveable { mutableStateOf(if (initial.amountMinor != 0L) AmountInput.fromMinor(abs(initial.amountMinor)) else "") }
    var note by rememberSaveable { mutableStateOf(initial.note) }
    // Paths, one per line, so the list survives rotation like the other fields.
    var photoText by rememberSaveable { mutableStateOf(initial.receiptPath.orEmpty()) }
    val photos = photoText.split('\n').filter { it.isNotBlank() }
    val original = initial.photos
    var viewing by remember { mutableStateOf<String?>(null) }
    var viewingProof by remember { mutableStateOf<String?>(null) }
    var cameraFile by remember { mutableStateOf<java.io.File?>(null) }
    val amount = AmountInput.toMinor(amountText) ?: 0L
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun attach(uris: List<Uri>, cleanup: () -> Unit = {}) {
        scope.launch {
            val added = uris.mapNotNull { ReceiptStore.import(context, it) }
            cleanup()
            val all = photoText.split('\n').filter { it.isNotBlank() } + added
            all.drop(MAX_DEBT_PHOTOS).forEach { if (it !in original) ReceiptStore.delete(it) }
            photoText = all.take(MAX_DEBT_PHOTOS).joinToString("\n")
        }
    }
    val pickImages = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_DEBT_PHOTOS)) { uris ->
        if (uris.isNotEmpty()) attach(uris)
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = cameraFile
        if (ok && file != null) attach(listOf(Uri.fromFile(file))) { file.delete() } else file?.delete()
    }
    // Photos added but not saved are thrown away.
    val close = {
        photos.filter { it !in original }.forEach { ReceiptStore.delete(it) }
        onDismiss()
    }

    GlassSheet(close) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(if (initial.id == 0L) "Lent or borrowed" else initial.person, style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            // Paid back already: what it was, when, and through which account, before anything to change.
            if (initial.settled && !initial.repayment) SettledDetails(initial, accounts)
            // Settled: the photos of everything settled with it, like the bill behind a payment back (#109).
            if (initial.settled && initial.settledOn != null) {
                val container = remember { (context.applicationContext as com.leftovers.app.LeftoversApp).container }
                val together by remember(initial.id) { container.planning.debts.map { all -> all.settledWith(initial).filter { it.id != initial.id } } }
                    .collectAsStateWithLifecycle(emptyList())
                val proof = together.flatMap { it.photos }
                if (proof.isNotEmpty()) {
                    com.leftovers.app.ui.components.FormLabel("Photos from this settle-up")
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        proof.forEach { p -> ReceiptThumb(p, onOpen = { viewingProof = p }, size = 64.dp) }
                    }
                }
            }
            viewingProof?.let { p -> ReceiptViewer(p, onDismiss = { viewingProof = null }) }
            if (onReopen != null && initial.settled && initial.settledOn != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Settled by mistake?", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                    Chip("Reopen", onReopen, icon = Lucide.RotateCcw)
                }
            }
            // One share of a split bill: the whole bill, its total and everyone's shares, is changed on the bill.
            val bill = initial.splitOf.takeIf { !initial.unpaid && !initial.repayment }
            if (bill != null && onOpenBill != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Their share of a split bill", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                    Chip("Edit the whole bill", { onOpenBill(bill) }, icon = Lucide.Split)
                }
            }
            SegmentedToggle(listOf(true, false), lent, { if (it) "I lent" else "I borrowed" }, { lent = it }, Modifier.fillMaxWidth())
            GlassTextField(person, { person = it.take(30) }, placeholder = "e.g. Nick", label = if (lent) "To" else "From")
            val matches = people.filter { it.contains(person.trim(), ignoreCase = true) && !it.equals(person.trim(), ignoreCase = true) }.take(6)
            if (matches.isNotEmpty()) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    matches.forEach { Chip(it, { person = it }) }
                }
            }
            MoneyDial(
                amountText, { amountText = it },
                modifier = Modifier.padding(vertical = 6.dp),
                label = if (lent) "How much you lent" else "How much you borrowed",
                hint = if (amount > 0) null else "Leave it at 0 if you don't know yet",
            )
            // Lending takes the money out of this account until it's paid back; borrowing puts it in.
            if (accounts.size > 1 || (accounts.isNotEmpty() && accountId == null)) {
                com.leftovers.app.ui.components.FormLabel(if (lent) "Paid from" else "Received into")
                val none = if (initial.accountId == null && initial.id != 0L) {
                    listOf(com.leftovers.app.ui.components.AccountChoice(null, "No account", null, c.textTertiary, null))
                } else emptyList()
                com.leftovers.app.ui.components.AccountCards(accountChoices(accounts) + none, accountId, { accountId = it })
            }
            GlassTextField(note, { note = it.take(60) }, placeholder = "e.g. Dinner at Toit", label = "Note")
            // Photos of the bill, chat screenshots or payment receipts. Everything wraps on narrow phones.
            if (photos.isNotEmpty()) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    photos.forEach { p ->
                        ReceiptThumb(p, onOpen = { viewing = p }, size = 64.dp)
                    }
                }
            }
            if (photos.size < MAX_DEBT_PHOTOS) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Photo", {
                        val (uri, file) = ReceiptStore.newCameraUri(context)
                        cameraFile = file
                        takePhoto.launch(uri)
                    }, icon = Lucide.Camera)
                    Chip(if (photos.isEmpty()) "Screenshots" else "Add more", {
                        pickImages.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, icon = Lucide.ReceiptText)
                }
            }
            Spacer(Modifier.height(2.dp))
            fun edited(): Debt {
                // Photos removed while editing are deleted once the change is saved.
                original.filter { it !in photos }.forEach { ReceiptStore.delete(it) }
                // No amount yet: kept as a reminder, which way it will go, until it's filled in (#36).
                return initial.copy(
                    person = person.trim(), amountMinor = if (lent) amount else -amount, note = note.trim(), receiptPath = photosToPath(photos),
                    accountId = accountId, pending = if (amount > 0) 0 else if (lent) 1 else -1,
                )
            }
            val ready = person.isNotBlank()
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // An open entry can be paid back on its own, apart from the rest with this person.
                if (onSettle != null && initial.id != 0L && !initial.settled && !initial.repayment && amount > 0) {
                    SecondaryButton(
                        if (lent) "Received" else "Paid back",
                        { if (ready) onSettle(edited()) },
                        Modifier.weight(1f),
                        icon = Lucide.Check,
                    )
                }
                PrimaryButton("Save", { onSave(edited()) }, Modifier.weight(1f), enabled = ready)
            }
            viewing?.let { p ->
                ReceiptViewer(p, onDismiss = { viewing = null }, onRemove = {
                    if (p !in original) ReceiptStore.delete(p)
                    photoText = photos.filter { it != p }.joinToString("\n")
                })
            }
            if (onDelete != null) {
                // Asked first: it can't be undone (its photos go with it).
                var askDelete by remember { mutableStateOf(false) }
                Text(
                    "Delete",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.negative,
                    modifier = Modifier.align(Alignment.CenterHorizontally).pressable({ askDelete = true }),
                )
                val splitShare = onRemoveFromSplit != null && initial.splitOf != null && !initial.repayment && initial.amountMinor > 0
                if (askDelete && splitShare) {
                    // Off a split bill: the bill keeps its total, so their share goes somewhere.
                    val money = com.leftovers.app.util.LocalMoney.current
                    GlassAlertDialog(
                        onDismissRequest = { askDelete = false },
                        title = { Text("Take ${initial.person.trim()} off this bill?") },
                        text = {
                            Text(
                                "The bill stays the same. Their ${money.format(initial.amountMinor)} can be shared out between you and the others, or added to your share.",
                                color = c.textSecondary,
                            )
                        },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = { askDelete = false; onRemoveFromSplit!!(true) }) { Text("Share it out", color = c.textPrimary) }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = { askDelete = false; onRemoveFromSplit!!(false) }) { Text("I'll pay it", color = c.textSecondary) }
                        },
                    )
                } else if (askDelete) {
                    GlassAlertDialog(
                        onDismissRequest = { askDelete = false },
                        title = { Text("Delete this entry?") },
                        text = { Text("It can't be brought back${if (photos.isNotEmpty()) ", and its photos go with it" else ""}.", color = c.textSecondary) },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = { askDelete = false; onDelete() }) { Text("Delete", color = c.negative) }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = { askDelete = false }) { Text("Cancel", color = c.textSecondary) }
                        },
                    )
                }
            }
        }
    }
}

/**
 * Paying back, all of it or part (#20): the amount starts at everything owed, and the account it went into
 * or came out of starts at the one their latest entry used. Entries from before accounts were tracked have
 * none, so their repayment starts with none too and balances stay as they were.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettleSheet(
    balance: com.leftovers.app.data.PersonBalance,
    accounts: List<com.leftovers.app.data.AccountWithBalance>,
    onDismiss: () -> Unit,
    onSettle: (amountMinor: Long, accountId: Long?) -> Unit,
) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val owed = abs(balance.netMinor)
    val theyPay = balance.netMinor > 0
    var amountText by rememberSaveable { mutableStateOf(AmountInput.fromMinor(owed)) }
    // A bill not paid yet (or income still to come) is paid from, or into, an account now: there's no "No account".
    val unpaid = balance.entries.any { it.unpaid }
    val noAccountYet = balance.entries.all { it.accountId == null } && !unpaid
    var accountId by rememberSaveable { mutableStateOf(balance.entries.firstNotNullOfOrNull { it.accountId } ?: accounts.firstOrNull()?.id?.takeIf { unpaid }) }
    val amount = AmountInput.toMinor(amountText) ?: 0L
    val all = amount >= owed
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                when {
                    unpaid && theyPay -> "${balance.person} paid you"
                    unpaid && balance.entries.none { it.paidFor } -> "You paid ${balance.person}"
                    theyPay -> "${balance.person} paid you back"
                    else -> "You paid ${balance.person} back"
                },
                style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            Text(
                if (theyPay) "They owe you ${money.format(owed)}. Change the amount if they paid part of it." else "You owe ${money.format(owed)}. Change the amount if you paid part of it.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary,
            )
            MoneyDial(amountText, { amountText = it }, label = "Amount")
            if (accounts.size > 1 || noAccountYet || (unpaid && accounts.isNotEmpty())) {
                com.leftovers.app.ui.components.FormLabel(if (theyPay) "Received into" else "Paid from")
                com.leftovers.app.ui.components.AccountCards(
                    accountChoices(accounts) + listOfNotNull(com.leftovers.app.ui.components.AccountChoice(null, "No account", null, LocalAppColors.current.textTertiary, null).takeIf { noAccountYet }),
                    accountId,
                    { accountId = it },
                )
            }
            Spacer(Modifier.height(2.dp))
            PrimaryButton(
                if (all) "Settle up" else "Save ${money.format(amount)} ${if (theyPay) "received" else "paid back"}",
                { onSettle(minOf(amount, owed), accountId) },
                Modifier.fillMaxWidth(),
                enabled = amount > 0,
                icon = Lucide.Check,
            )
            Text(
                if (all) "Everything with ${balance.person} is then settled." else "${money.format(owed - amount)} stays open.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textTertiary,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}
