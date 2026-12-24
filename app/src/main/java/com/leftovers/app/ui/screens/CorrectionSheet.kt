package com.leftovers.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.leftovers.app.data.AccountKind
import com.leftovers.app.data.AccountWithBalance
import com.leftovers.app.data.BalanceCorrection
import com.leftovers.app.data.correctionTo
import com.leftovers.app.data.shownAmount
import com.leftovers.app.ui.components.Chip
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.components.SegmentedToggle
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.AmountInput
import com.leftovers.app.util.LocalMoney
import com.leftovers.app.util.Money
import com.leftovers.app.util.friendlyLabel
import java.time.LocalDate
import kotlin.math.abs

/**
 * Sets an account's balance right (#104): the dial starts at what it shows, and is turned to what it really is.
 * The difference is kept as a correction, out of budgets and totals. [rate] counts an account in its own currency.
 */
@Composable
fun CorrectBalanceSheet(account: AccountWithBalance, rate: String?, onDismiss: () -> Unit, onSave: (BalanceCorrection) -> Unit) {
    val c = LocalAppColors.current
    val owes = AccountKind.owes(account.kind)
    val now = shownAmount(account)
    var text by rememberSaveable { mutableStateOf(AmountInput.fromMinor(maxOf(0L, now))) }
    var note by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var picking by remember { mutableStateOf(false) }
    val target = AmountInput.toMinor(text) ?: 0L
    val correction = correctionTo(account, target, day, note, rate)
    val money = account.currency?.let { Money(it, LocalMoney.current.exact) } ?: LocalMoney.current
    // What it does to the balance: more held, or less owed, is money added.
    val change = target - now
    val adds = if (owes) change < 0 else change > 0

    if (picking) DayPickerDialog(LocalDate.ofEpochDay(day), "Corrected on", onPick = { day = it.toEpochDay(); picking = false }, onDismiss = { picking = false })
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Correct ${account.name}", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            Text(
                "For when it's off from your bank, say from entries never logged. It changes the balance only: it isn't " +
                    "spending or income, so budgets and Safe to spend stay as they are.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary,
            )
            androidx.compose.runtime.CompositionLocalProvider(LocalMoney provides money) {
                MoneyDial(
                    text, { text = it },
                    modifier = Modifier.padding(vertical = 6.dp),
                    label = if (owes) "What's really owed" else "What it really holds",
                    hint = null,
                )
            }
            Text(
                if (change == 0L) "The same as now: ${money.format(now)}" else "${if (adds) "Adds" else "Takes away"} ${money.format(abs(change))} · ${if (owes) "owed now" else "now"} ${money.format(now)}",
                style = MaterialTheme.typography.bodyMedium,
                color = if (change == 0L) c.textTertiary else if (adds) c.positive else c.negative,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            GlassTextField(note, { note = it.take(60) }, placeholder = "e.g. Entries I missed", label = "Note")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("On", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                Chip(LocalDate.ofEpochDay(day).friendlyLabel(), { picking = true }, icon = Lucide.Calendar)
            }
            PrimaryButton(
                if (correction == null) "Nothing to correct" else "Correct to ${money.format(target)}",
                { correction?.let(onSave) },
                Modifier.fillMaxWidth(),
                icon = Lucide.Check,
                enabled = correction != null,
            )
        }
    }
}

/**
 * A correction made before, to change or delete (#104): what it added or took away, its note and day. [money] is
 * the account's: in its own currency when it has one.
 */
@Composable
fun CorrectionEditor(
    correction: BalanceCorrection,
    accountName: String,
    money: Money,
    rate: String?,
    onDismiss: () -> Unit,
    onSave: (BalanceCorrection) -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalAppColors.current
    val shown = correction.nativeMinor ?: correction.amountMinor
    var added by rememberSaveable { mutableStateOf(shown >= 0) }
    var text by rememberSaveable { mutableStateOf(AmountInput.fromMinor(abs(shown))) }
    var note by rememberSaveable { mutableStateOf(correction.note) }
    var day by rememberSaveable { mutableStateOf(correction.epochDay) }
    var picking by remember { mutableStateOf(false) }
    val amount = (AmountInput.toMinor(text) ?: 0L).let { if (added) it else -it }

    if (picking) DayPickerDialog(LocalDate.ofEpochDay(day), "Corrected on", onPick = { day = it.toEpochDay(); picking = false }, onDismiss = { picking = false })
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("$accountName corrected", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            Text("A correction to the balance: not spending or income, and in no budget.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            SegmentedToggle(listOf(true, false), added, { if (it) "Added" else "Taken away" }, { added = it }, Modifier.fillMaxWidth())
            androidx.compose.runtime.CompositionLocalProvider(LocalMoney provides money) {
                MoneyDial(text, { text = it }, modifier = Modifier.padding(vertical = 6.dp), label = if (added) "Added to the balance" else "Taken off the balance", hint = null)
            }
            GlassTextField(note, { note = it.take(60) }, placeholder = "e.g. Entries I missed", label = "Note")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("On", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                Chip(LocalDate.ofEpochDay(day).friendlyLabel(), { picking = true }, icon = Lucide.Calendar)
            }
            PrimaryButton(
                "Save",
                {
                    val changed = if (correction.nativeMinor != null) {
                        correction.copy(nativeMinor = amount, amountMinor = com.leftovers.app.data.toAppCurrency(amount, rate).takeIf { rate != null } ?: correction.amountMinor)
                    } else {
                        correction.copy(amountMinor = amount)
                    }
                    onSave(changed.copy(note = note.trim(), epochDay = day))
                },
                Modifier.fillMaxWidth(),
                icon = Lucide.Check,
                enabled = amount != 0L,
            )
            Text(
                "Delete",
                style = MaterialTheme.typography.labelLarge,
                color = c.negative,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp).pressable(onDelete),
            )
        }
    }
}
