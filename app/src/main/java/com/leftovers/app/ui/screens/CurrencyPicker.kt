package com.leftovers.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.leftovers.app.R
import com.leftovers.app.ui.components.Chip
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.SecondaryButton
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.CurrencyOption
import com.leftovers.app.util.currencyOptions
import kotlinx.coroutines.launch
import java.util.Currency
import java.util.Locale

private fun CurrencyOption.localizedName(locale: Locale): String =
    runCatching { Currency.getInstance(code).getDisplayName(locale) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
        ?.replaceFirstChar { it.titlecase(locale) }
        ?: name

/** Searchable list of currencies, shared by onboarding and settings. */
@Composable
fun CurrencyList(selected: String, onSelect: (CurrencyOption) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
    val localizedNames = remember(locale) {
        currencyOptions.associate { it.code to it.localizedName(locale) }
    }
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = currencyOptions.filter {
        val display = localizedNames[it.code] ?: it.name
        query.isBlank() || it.code.contains(query, true) || it.name.contains(query, true) || display.contains(query, true)
    }
    Column(modifier) {
        GlassTextField(query, { query = it }, placeholder = stringResource(R.string.cur_search_placeholder))
        LazyColumn(Modifier.padding(top = 8.dp)) {
            items(filtered, key = { it.code }) { option ->
                val displayName = localizedNames[option.code] ?: option.name
                Row(
                    Modifier
                        .fillMaxWidth()
                        .pressable({ onSelect(option) }, pressedScale = 0.98f)
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(option.symbol, style = MaterialTheme.typography.titleMedium, color = c.textPrimary, modifier = Modifier.width(52.dp), maxLines = 1)
                    Column(Modifier.weight(1f)) {
                        Text(displayName, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        // The code is already on the left when a currency has no symbol of its own.
                        if (!option.symbol.equals(option.code, ignoreCase = true)) {
                            Text(option.code, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                    }
                    if (option.code == selected) {
                        Spacer(Modifier.width(8.dp))
                        Icon(Lucide.Check, contentDescription = stringResource(R.string.cur_selected_cd), tint = c.accent, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun CurrencyPickerSheet(selected: String, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    GlassSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(stringResource(R.string.cur_title), style = MaterialTheme.typography.headlineSmall, color = LocalAppColors.current.textPrimary, modifier = Modifier.padding(bottom = 14.dp))
            CurrencyList(selected, { onSelect(it.code) }, Modifier.heightIn(max = 520.dp))
        }
    }
}

/** The rates kept for other currencies: code to one unit in the app's currency ("83.2"). */
@Composable
fun rememberRates(): Map<String, String> {
    val settings = (LocalContext.current.applicationContext as com.leftovers.app.LeftoversApp).container.settings
    val s by settings.settings.collectAsState(initial = null)
    return s?.foreignRates.orEmpty()
}

/**
 * The currency something is priced in (#101), for a savings goal or a shopping item: the app's, or another one with
 * its rate, which is what totals and savings count it at. The rate is remembered for every price in that currency, and
 * Get today's rate looks it up only when tapped.
 */
@Composable
fun PriceCurrencySheet(title: String, blurb: String, current: String?, onDismiss: () -> Unit, onDone: (String?) -> Unit) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val home = com.leftovers.app.util.LocalMoney.current
    val homeCode = home.currency.currencyCode
    val settings = (context.applicationContext as com.leftovers.app.LeftoversApp).container.settings
    val rates = rememberRates()
    var code by rememberSaveable { mutableStateOf(current?.takeIf { it != homeCode }) }
    var rate by rememberSaveable { mutableStateOf(current?.let { rates[it] }.orEmpty()) }
    var picking by rememberSaveable { mutableStateOf(code == null) }
    var fetching by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val valid = rate.toBigDecimalOrNull()?.let { it.signum() > 0 } == true

    GlassSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            val chosen = code
            if (picking || chosen == null) {
                Text(blurb, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                CurrencyList(chosen ?: current ?: homeCode, { option ->
                    if (option.code == homeCode) {
                        onDone(null)
                    } else {
                        code = option.code
                        rate = rates[option.code].orEmpty()
                        note = null
                        picking = false
                    }
                }, Modifier.heightIn(max = 420.dp))
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.cur_rate_prefix, chosen), style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Spacer(Modifier.width(10.dp))
                    GlassTextField(
                        rate,
                        { raw -> if (raw.length <= 12 && raw.all { it.isDigit() || it == '.' } && raw.count { it == '.' } <= 1) { rate = raw; note = null } },
                        placeholder = "0",
                        prefix = home.symbol,
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    note ?: stringResource(R.string.cur_rate_info, chosen, homeCode),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                val noRateMsg = stringResource(R.string.cur_no_rate, chosen)
                val rateFailedMsg = stringResource(R.string.cur_rate_failed)
                Chip(if (fetching) stringResource(R.string.cur_getting_rate) else stringResource(R.string.cur_get_rate), {
                    if (fetching) return@Chip
                    fetching = true
                    note = null
                    scope.launch {
                        com.leftovers.app.util.ExchangeRates.fetch(homeCode, listOf(chosen))
                            .onSuccess { found ->
                                found[chosen]?.let { rate = it } ?: run {
                                    note = noRateMsg
                                }
                            }
                            .onFailure { note = rateFailedMsg }
                        fetching = false
                    }
                }, icon = Lucide.RotateCcw)
                PrimaryButton(stringResource(R.string.cur_price_in, chosen), {
                    val r = rate.trim()
                    scope.launch { settings.setForeignRate(chosen, r) }
                    onDone(chosen)
                }, Modifier.fillMaxWidth(), enabled = valid)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton(stringResource(R.string.cur_other_currency), { picking = true }, Modifier.weight(1f))
                    SecondaryButton(stringResource(R.string.cur_back_to, homeCode), { onDone(null) }, Modifier.weight(1f))
                }
            }
        }
    }
}
