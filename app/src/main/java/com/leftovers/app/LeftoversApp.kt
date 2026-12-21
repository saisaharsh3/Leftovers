package com.leftovers.app

import android.app.Application
import android.content.Context
import androidx.glance.appwidget.updateAll
import com.leftovers.app.data.AccountRepository
import com.leftovers.app.data.AppDatabase
import com.leftovers.app.data.SeedCategories
import com.leftovers.app.data.ShoppingRepository
import com.leftovers.app.data.PlanningRepository
import com.leftovers.app.data.SettingsRepository
import com.leftovers.app.data.SmsRepository
import com.leftovers.app.data.TransactionRepository
import com.leftovers.app.data.TxType
import com.leftovers.app.util.BackupManager
import com.leftovers.app.util.BudgetAlertManager
import com.leftovers.app.ai.AssistantSettings
import com.leftovers.app.util.AutoBackup
import com.leftovers.app.util.BillReminders
import com.leftovers.app.util.Reminders
import com.leftovers.app.widget.MonthBudgetWidget
import com.leftovers.app.widget.SafeToSpendWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import java.time.LocalDate

class LeftoversApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        // Leftovers Dev sends links to its own page, so they open Leftovers Dev and the real app's open the real one.
        com.leftovers.app.util.SharedOwed.devBuild = packageName.endsWith(".dev")
        super.onCreate()
        // A crash leaves a short report the app offers to send next time; nothing is sent by itself.
        com.leftovers.app.util.CrashReports.install(this)
        container = AppContainer(this)
        container.budgetAlerts.createChannel()
        Reminders.createChannel(this)
        BillReminders.createChannel(this)
        com.leftovers.app.util.Greetings.createChannel(this)
        com.leftovers.app.util.UpdateCheck.createChannel(this)
        container.start()
    }
}

/** Simple manual dependency container shared by the whole app. */
class AppContainer(private val context: Context) {
    /** The app's context, for work that makes files to share (the assistant's PDF and CSV). */
    val appContext: Context get() = context

    private companion object {
        /** How long start-up housekeeping (rescheduling, clean-up) waits for the first screen. */
        const val STARTUP_QUIET_MS = 2_000L
        /** How long pulling down on Home waits for email, sync and updates before letting go. */
        const val REFRESH_WAIT_MS = 4_000L
    }

    private val database = AppDatabase.build(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings = SettingsRepository(context)
    /** Entries deleted or changed here, which Sync between devices removes on the other phones. */
    val syncRemoved = com.leftovers.app.util.SyncRemoved(java.io.File(context.filesDir, "sync-removed.json"))
    val repository = TransactionRepository(
        database.transactionDao(), database.categoryDao(), database.recurringDao(), database.deletedDao(), syncRemoved,
        settings.settings.map { it.plan }.distinctUntilChanged(),
        database.debtDao(),
    )
    val planning = PlanningRepository(database, settings.settings.map { it.foreignRates }.distinctUntilChanged())
    val shopping = ShoppingRepository(database.shoppingDao(), repository)
    val accounts = AccountRepository(
        database.accountDao(), database.transferDao(), database.transactionDao(), database.debtDao(),
        settings.settings.map { it.foreignRates }.distinctUntilChanged(),
    )
    val sms = SmsRepository(database.smsDao(), database.transactionDao(), database.recurringDao())
    /** The WebDAV server's password, for Sync between devices. */
    val syncLogin = com.leftovers.app.util.SyncLogin(context)
    val backup = BackupManager(context, database, settings, com.leftovers.app.util.BackupPassword(context))
    /** App lock's own PIN or password, when it doesn't use the phone's screen lock. */
    val passcode = com.leftovers.app.util.AppPasscode(context)
    /** Which apps' notifications are read for payments, and the account each one goes to. */
    val paymentApps = com.leftovers.app.util.PaymentAppPrefs(context)
    val budgetAlerts = BudgetAlertManager(context, repository, settings)
    val assistant = AssistantSettings(context)
    val emailAccount = com.leftovers.app.util.EmailAccount(context)

    /**
     * Wipes everything back to a fresh install: all data and photos, settings, the connected AI and email,
     * and the backup password. The app then shows the welcome screen.
     */
    suspend fun resetEverything() = withContext(Dispatchers.IO) {
        AutoBackup.schedule(context, false)
        com.leftovers.app.util.EmailSync.schedule(context, false)
        database.clearAllTables()
        SeedCategories.onCreate(database.openHelper.writableDatabase)
        java.io.File(context.filesDir, "receipts").deleteRecursively()
        emailAccount.clear()
        assistant.disconnect()
        backup.password.set(null)
        passcode.clear()
        paymentApps.clear()
        com.leftovers.app.util.DetectionLog.clear(context)
        settings.clearAll()
    }

    /** Looks for a newer version on GitHub; one found goes to the bell and Notices. Returns it, or null. */
    private suspend fun lookForUpdate(): com.leftovers.app.util.UpdateCheck.Release? =
        com.leftovers.app.util.UpdateCheck.latest(context).getOrNull()
            ?.takeIf { com.leftovers.app.util.UpdateCheck.isNewerThanInstalled(context, it) }
            ?.also { settings.setUpdateAvailable(com.leftovers.app.util.UpdateCheck.encode(it)) }

    /**
     * The automatic look for a newer version, when the app opens, comes back from the background, and every hour
     * while it stays open: always for Leftovers Dev, for the app when "Tell me about new versions" is on. One small
     * request off the main thread, never twice in ten minutes. One found lights the bell's dot and shows the banner.
     */
    suspend fun autoUpdateCheck() {
        if ((com.leftovers.app.util.UpdateCheck.isDevBuild(context) || settings.settings.first().updateCheck) &&
            com.leftovers.app.util.UpdateCheck.autoCheckDue(context)
        ) lookForUpdate()
    }

    fun start() {
        // A newer version, when the app opens: always for Leftovers Dev (testers get it from GitHub, and a new build
        // comes out most days), and for the app when "Tell me about new versions" is on. Otherwise only when asked.
        scope.launch {
            delay(STARTUP_QUIET_MS)
            autoUpdateCheck()
        }
        // Housekeeping waits until the first screen is up, so it doesn't compete with drawing it.
        scope.launch {
            delay(STARTUP_QUIET_MS)
            sms.scrubRawBodies()
            sms.forgetOldSeen()
        }
        // Keep the home-screen widget in step with the data.
        scope.launch {
            // Accounts too: Safe to spend is never more than they hold (#87).
            combine(repository.allTransactions, settings.settings, planning.recurring, accounts.accounts) { _, _, _, _ -> Unit }
                // Not at launch: nothing has changed yet, and the widgets already show the last values.
                .drop(1)
                .collectLatest {
                    delay(600)
                    runCatching { SafeToSpendWidget().updateAll(context) }
                    runCatching { MonthBudgetWidget().updateAll(context) }
                    runCatching { com.leftovers.app.widget.QuickAddWidget().updateAll(context) }
                }
        }
        // Clear deleted entries older than the user's chosen keep period.
        scope.launch {
            delay(STARTUP_QUIET_MS)
            settings.settings.map { it.deletedKeepDays }
                .distinctUntilChanged()
                .collect { repository.purgeDeleted(it) }
        }
        scope.launch {
            delay(STARTUP_QUIET_MS)
            emailAccount.connection.map { it != null }
                .distinctUntilChanged()
                .collect { com.leftovers.app.util.EmailSync.schedule(context, it) }
        }
        scope.launch {
            delay(STARTUP_QUIET_MS)
            settings.settings.map { (it.autoBackupDir != null) to it.autoBackupDays }
                .distinctUntilChanged()
                .collect { (on, days) -> AutoBackup.schedule(context, on, days) }
        }
        scope.launch {
            delay(STARTUP_QUIET_MS)
            settings.settings.map { it.updateCheck }
                .distinctUntilChanged()
                .collect { com.leftovers.app.util.UpdateCheck.schedule(context, it || com.leftovers.app.util.UpdateCheck.isDevBuild(context)) }
        }
        scope.launch {
            delay(STARTUP_QUIET_MS)
            settings.settings.map { it.autoRates }
                .distinctUntilChanged()
                .collect { com.leftovers.app.util.ExchangeRates.schedule(context, it) }
        }
        // An automatic backup that's due is made when the app opens too, in case the phone never ran the job.
        scope.launch {
            delay(STARTUP_QUIET_MS * 3)
            com.leftovers.app.util.AutoBackup.runIfDue(context)
        }
        // Sync between devices: every few hours, and once each time the app starts.
        scope.launch {
            delay(STARTUP_QUIET_MS)
            settings.settings.map { it.syncDir != null || it.syncServer != null }
                .distinctUntilChanged()
                .collect { on ->
                    com.leftovers.app.util.DeviceSync.schedule(context, on)
                    if (on) com.leftovers.app.util.DeviceSync.runIfOn(context)
                }
        }
        // Festival greetings and the Sunday note come with notifications; no switches of their own (Android's
        // notification settings turn them off, by their channel).
        scope.launch {
            delay(STARTUP_QUIET_MS)
            com.leftovers.app.util.Greetings.schedule(context, festivals = true, weekly = true)
        }
        scope.launch {
            delay(STARTUP_QUIET_MS)
            settings.settings.map { it.billReminders }
                .distinctUntilChanged()
                .collect { BillReminders.schedule(context, it) }
        }
        // Reschedule the reminder whenever its settings change.
        scope.launch {
            delay(STARTUP_QUIET_MS)
            settings.settings.map { it.reminderEnabled to it.reminderMinutes }
                .distinctUntilChanged()
                .collect { (enabled, minutes) -> Reminders.schedule(context, enabled, minutes) }
        }
    }

    /**
     * Home's pull to refresh: every check that can run on demand (subscriptions that have come due, the email
     * account if one is connected, Sync between devices if it's on), and a few words on what it found.
     */
    suspend fun refreshNow(): String {
        // The checks run in the app's own scope: the pull waits a few seconds at most, and a slow server
        // finishes in the background instead of holding the spinner (anything it finds still shows up).
        val email = scope.async {
            if (emailAccount.connection.value == null) null else com.leftovers.app.util.EmailChecker.check(context)
        }
        val sync = scope.async { com.leftovers.app.util.DeviceSync.runIfOn(context) }
        // A newer version too: pulling down is asking, so it looks whatever the setting. Found, it shows on the bell
        // in Home and in Notices.
        val update = scope.async { lookForUpdate() }
        syncRecurring()
        val waitUntil = System.currentTimeMillis() + REFRESH_WAIT_MS
        suspend fun <T> kotlinx.coroutines.Deferred<T>.soon(): T? =
            kotlinx.coroutines.withTimeoutOrNull((waitUntil - System.currentTimeMillis()).coerceAtLeast(1)) { await() }
        val slow = listOf(email, sync, update)
        val parts = buildList {
            email.soon()?.fold(
                { found -> if (found > 0) add("$found new ${if (found == 1) "payment" else "payments"} from email") },
                { add("Couldn't check email") },
            )
            sync.soon()?.fold(
                { o ->
                    val changed = o.added + o.removed
                    if (changed > 0) add("$changed ${if (changed == 1) "change" else "changes"} from your other phones")
                },
                { add("Couldn't sync") },
            )
            update.soon()?.let { add(if (com.leftovers.app.util.UpdateCheck.isDevBuild(context)) "A new Dev build is out" else "Leftovers ${it.version} is out") }
        }
        return parts.joinToString(" · ").ifEmpty { if (slow.any { it.isActive }) "Still checking in the background" else "Up to date" }
    }

    /** Logs subscriptions/recurring income that have come due, then checks budgets. */
    suspend fun syncRecurring() {
        settings.ensureCarryStart()
        val account = settings.settings.first().defaultAccountId
        planning.postDueRecurring(account)
            .filter { it.type == TxType.EXPENSE }
            .forEach { budgetAlerts.checkAfterExpense(LocalDate.ofEpochDay(it.epochDay), it.categoryId) }
        // Transfers that repeat, such as savings on payday: they move money, so no budget to check.
        accounts.postDueTransfers()
    }
}