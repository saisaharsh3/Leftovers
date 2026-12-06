package com.leftovers.app.util

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Privacy mode (#73): the big totals (balances, and the month's spent and income) blurred, for screenshots or when
 * someone's looking. Toggled with the eye on Home, and it stays as it was left, even after Android closes the app
 * or the phone restarts. "Hide amounts" in Settings turns it on each time the app opens.
 */
object PrivacyMode {
    private const val PREFS = "privacy_mode"
    private const val KEY = "hidden"

    var hidden by mutableStateOf(false)
        private set

    private var prefs: android.content.SharedPreferences? = null

    /** Reads how the eye was left. Called once as the app starts, before anything is drawn. */
    fun load(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        hidden = p.getBoolean(KEY, false)
    }

    fun toggle() = set(!hidden)

    fun set(value: Boolean) {
        hidden = value
        prefs?.edit()?.putBoolean(KEY, value)?.apply()
    }
}
