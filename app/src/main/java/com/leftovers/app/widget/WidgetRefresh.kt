package com.leftovers.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

/** Draws every home-screen widget again with the latest numbers. */
internal suspend fun refreshWidgets(context: Context) {
    runCatching { SafeToSpendWidget().updateAll(context) }
    runCatching { MonthBudgetWidget().updateAll(context) }
    runCatching { QuickAddWidget().updateAll(context) }
    runCatching { SubscriptionsWidget().updateAll(context) }
}
