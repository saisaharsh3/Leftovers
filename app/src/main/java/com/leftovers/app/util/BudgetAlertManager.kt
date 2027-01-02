package com.leftovers.app.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.leftovers.app.MainActivity
import com.leftovers.app.R
import com.leftovers.app.data.SettingsRepository
import com.leftovers.app.data.TransactionRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.YearMonth

/** Sends a notification the first time spending crosses 80% and 100% of a budget each month. */
class BudgetAlertManager(
    context: Context,
    private val repository: TransactionRepository,
    private val settings: SettingsRepository,
) {
    private val context = context.applicationContext

    fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, context.getString(R.string.sh_budget_alert_channel_name), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = context.getString(R.string.sh_budget_alert_channel_desc)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    suspend fun checkAfterExpense(date: LocalDate, categoryId: Long) {
        val s = settings.settings.first()
        if (!s.budgetAlerts) return
        val month = YearMonth.from(date)
        if (month != YearMonth.now()) return
        val money = Money(s.currencyCode)

        // The whole budget follows the budget month, which can start on payday (#34).
        val cycle = s.plan.cycleOf(java.time.LocalDate.now())
        val all = repository.getAllTransactions()
        val monthBudget = if (s.plan.isSet && date in cycle) s.plan.budgetFor(cycle.month, all) else 0L
        if (monthBudget > 0) {
            maybeNotify(
                key = "${cycle.month}-all",
                label = context.getString(R.string.sh_budget_alert_monthly_label),
                spent = all.filter { it.type == com.leftovers.app.data.TxType.EXPENSE && !it.outOfBudget && it.date in cycle }.sumOf { it.amountMinor },
                budget = monthBudget,
                money = money,
                notificationId = 1,
            )
        }

        val category = repository.getCategory(categoryId) ?: return
        val budget = category.budgetMinor ?: return
        if (budget > 0) {
            maybeNotify(
                key = "$month-cat${category.id}",
                label = context.getString(R.string.sh_budget_alert_category_label, category.emoji, category.name),
                spent = repository.expenseTotal(month, category.id),
                budget = budget,
                money = money,
                notificationId = 1000 + category.id.toInt(),
            )
        }
    }

    private suspend fun maybeNotify(
        key: String,
        label: String,
        spent: Long,
        budget: Long,
        money: Money,
        notificationId: Int,
    ) {
        val level = when {
            spent >= budget -> 100
            spent * 100 >= budget * 80 -> 80
            else -> return
        }
        if (!settings.markAlertSent("$key-$level")) return

        val title: String
        val text: String
        if (level == 100) {
            title = context.getString(R.string.sh_budget_alert_over_title, label)
            text = context.getString(R.string.sh_budget_alert_over_text, money.format(spent), money.format(budget), money.format(spent - budget))
        } else {
            title = context.getString(R.string.sh_budget_alert_80_title, label)
            text = context.getString(R.string.sh_budget_alert_80_text, money.format(spent), money.format(budget), money.format(budget - spent))
        }
        post(notificationId, title, text)
    }

    private fun post(id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_wallet)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            // Amounts stay hidden on the lock screen; only this neutral version shows there.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_wallet)
                    .setContentTitle(context.getString(R.string.sh_budget_alert_private_title))
                    .setContentText(context.getString(R.string.sh_budget_alert_private_text))
                    .build(),
            )
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    private companion object {
        const val CHANNEL_ID = "budget_alerts"
    }
}
