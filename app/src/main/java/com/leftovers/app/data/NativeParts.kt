package com.leftovers.app.data

import java.math.BigDecimal
import java.math.RoundingMode

/** See [AccountDao.observeNativeParts]. */
data class NativeParts(val accountId: Long, val inCurrency: Long, val inAppCurrency: Long)

/**
 * An account's balance in its own currency: its opening balance, what was entered in that currency, and the
 * rest turned back from the app's currency at [rate] (one unit of the account's currency in the app's, as typed:
 * "83.2"). Without a rate the rest can't be turned back, so only what's in the account's currency counts.
 */
fun nativeBalance(openingNative: Long?, parts: NativeParts?, rate: String?): Long {
    val r = rate?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }
    val rest = parts?.inAppCurrency ?: 0L
    val converted = if (r == null || rest == 0L) 0L else BigDecimal.valueOf(rest).divide(r, 0, RoundingMode.HALF_UP).toLong()
    return (openingNative ?: 0L) + (parts?.inCurrency ?: 0L) + converted
}

/**
 * [minor] priced in [from] as it would be in [to] (null for the app's currency, for either), going through the app's
 * currency at [rates] (code to one unit in the app's currency); null when a rate it needs isn't there.
 */
fun priceIn(minor: Long, from: String?, to: String?, rates: Map<String, String>): Long? {
    if (from == to) return minor
    val home = if (from == null) minor else toAppCurrency(minor, rates[from]).takeIf { it > 0 } ?: return null
    if (to == null) return home
    val r = rates[to]?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: return null
    return BigDecimal.valueOf(home).divide(r, 0, RoundingMode.HALF_UP).toLong()
}

/** [native] (in the account's currency) in the app's currency at [rate]; 0 without a rate. */
fun toAppCurrency(native: Long, rate: String?): Long {
    val r = rate?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: return 0
    return BigDecimal.valueOf(native).multiply(r).setScale(0, RoundingMode.HALF_UP).toLong()
}
