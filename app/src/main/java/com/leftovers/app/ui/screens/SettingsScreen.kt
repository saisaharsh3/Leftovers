package com.leftovers.app.ui.screens

import androidx.compose.ui.res.stringResource
import com.leftovers.app.R
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.leftovers.app.ui.components.toggleHaptic
import com.leftovers.app.ui.components.pressable
import androidx.compose.foundation.layout.Box
import com.leftovers.app.ui.components.SecondaryButton
import com.leftovers.app.ui.components.PrimaryButton
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.leftovers.app.util.BackupPasswordException
import kotlinx.coroutines.Dispatchers
import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leftovers.app.data.AppSettings
import com.leftovers.app.data.SettingsRepository
import com.leftovers.app.data.ThemeMode
import com.leftovers.app.data.TransactionRepository
import com.leftovers.app.ui.AppViewModelProvider
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.GlassScreen
import com.leftovers.app.ui.components.IconTile
import com.leftovers.app.ui.components.ListRow
import com.leftovers.app.ui.components.RowDivider
import com.leftovers.app.ui.components.SectionHeader
import com.leftovers.app.ui.components.SegmentedToggle
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.AutoBackup
import com.leftovers.app.util.DeviceSync
import com.leftovers.app.util.WebDavPlace
import com.leftovers.app.util.BackupManager
import com.leftovers.app.util.friendlyLabel
import com.leftovers.app.util.CsvExporter
import com.leftovers.app.util.Reminders
import com.leftovers.app.util.Money
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val backup: BackupManager,
    val assistant: com.leftovers.app.ai.AssistantSettings,
    private val planning: com.leftovers.app.data.PlanningRepository,
    private val accounts: com.leftovers.app.data.AccountRepository,
    private val resetEverything: suspend () -> Unit,
) : ViewModel() {

    /** A CSV file read and waiting for the user to confirm: what would be added, and what's skipped. */
    /** [newCategories] are made on import; entries waiting for one carry its name in [pendingCategory] (by position in [toAdd]). */
    data class CsvPreview(
        val toAdd: List<com.leftovers.app.data.Transaction>, val duplicates: Int, val unreadable: Int, val noCategory: Int, val transfers: Int = 0,
        val newCategories: List<Pair<com.leftovers.app.data.TxType, String>> = emptyList(),
        val pendingCategory: Map<Int, Pair<com.leftovers.app.data.TxType, String>> = emptyMap(),
    )

    var csvPreview by mutableStateOf<CsvPreview?>(null)
        private set

    /** Reads [uri] (CSV, Excel or a bank's statement file) and prepares the entries; nothing is saved until [confirmCsvImport]. */
    fun readCsv(
        context: android.content.Context,
        uri: android.net.Uri,
        password: String? = null,
        onNeedPassword: (wrong: Boolean) -> Unit = {},
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                    ?.let(com.leftovers.app.util.StatementFile::read)
            }
            val parsed = when (file) {
                null -> {
                    onError(context.getString(R.string.set_err_open_file))
                    return@launch
                }
                is com.leftovers.app.util.StatementFile.Result.Unsupported -> {
                    onError(file.message)
                    return@launch
                }
                is com.leftovers.app.util.StatementFile.Result.Text -> com.leftovers.app.util.CsvImporter.parse(file.text)
                is com.leftovers.app.util.StatementFile.Result.Table -> com.leftovers.app.util.CsvImporter.parseTable(file.rows)
                is com.leftovers.app.util.StatementFile.Result.Pdf -> {
                    // Most bank e-statements have a password (often a date of birth or customer ID).
                    val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { com.leftovers.app.util.PdfStatement.text(context, file.bytes, password) }
                    }
                    text.exceptionOrNull()?.let {
                        if (it is com.leftovers.app.util.PdfStatement.PasswordNeeded) onNeedPassword(it.wrong) else onError(context.getString(R.string.set_err_read_pdf))
                        return@launch
                    }
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { com.leftovers.app.util.PdfStatement.parse(text.getOrThrow()) }
                }
            }
            parsed.error?.let {
                onError(it)
                return@launch
            }
            val cats = repository.categories.first()
            val accountList = accounts.accounts.first()
            val defaultAccount = settingsRepository.settings.first().defaultAccountId
            // A category is matched by name; one you don't have yet is made on import, as the other app had it.
            // Entries with no category at all go to the type's "Other" category.
            fun fallback(type: com.leftovers.app.data.TxType) = cats.filter { it.type == type }.let { list ->
                list.firstOrNull { it.name.lowercase() in setOf("other", "others", "miscellaneous", "misc", "general") } ?: list.firstOrNull()
            }
            // Already in the app, counted: a file with two real payments alike (₹80 at the same shop twice a day)
            // keeps both, and only as many as the app already has are skipped as duplicates.
            val existing = repository.getAllTransactions().groupingBy { Triple(it.epochDay, it.amountMinor, it.type to it.note.trim().lowercase()) }
                .eachCount().toMutableMap()
            var duplicates = 0
            var noCategory = 0
            val newCategories = linkedMapOf<Pair<com.leftovers.app.data.TxType, String>, String>()
            val pending = mutableMapOf<Int, Pair<com.leftovers.app.data.TxType, String>>()
            val toAdd = mutableListOf<com.leftovers.app.data.Transaction>()
            parsed.rows.forEach { row ->
                val key = Triple(row.date.toEpochDay(), row.amountMinor, row.type to row.note.trim().lowercase())
                val left = existing[key] ?: 0
                if (left > 0) {
                    existing[key] = left - 1
                    duplicates++
                    return@forEach
                }
                val wanted = row.category?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
                val match = wanted?.let { name -> cats.firstOrNull { it.type == row.type && it.name.equals(name, ignoreCase = true) } }
                val toMake = if (match == null && wanted != null) (row.type to wanted.lowercase()).also { newCategories.putIfAbsent(it, wanted) } else null
                val category = match ?: fallback(row.type).also { if (wanted == null) noCategory++ } ?: return@forEach
                if (toMake != null) pending[toAdd.size] = toMake
                val account = row.account?.let { name -> accountList.firstOrNull { it.name.equals(name, ignoreCase = true) }?.id } ?: defaultAccount
                toAdd += com.leftovers.app.data.Transaction(
                    amountMinor = row.amountMinor,
                    type = row.type,
                    categoryId = category.id,
                    epochDay = row.date.toEpochDay(),
                    note = row.note,
                    details = row.details,
                    accountId = account,
                )
            }
            csvPreview = CsvPreview(
                toAdd, duplicates, parsed.unreadable, noCategory, parsed.transfers,
                newCategories = newCategories.map { (k, name) -> k.first to name },
                pendingCategory = pending.mapValues { (_, k) -> k.first to newCategories.getValue(k) },
            )
        }
    }

    fun cancelCsvImport() {
        csvPreview = null
    }

    fun confirmCsvImport(onDone: (Int, Long) -> Unit) {
        val preview = csvPreview ?: return
        csvPreview = null
        viewModelScope.launch {
            val have = repository.categories.first()
            preview.newCategories.forEachIndexed { i, (type, name) ->
                if (have.none { it.type == type && it.name.equals(name, ignoreCase = true) }) {
                    repository.saveCategory(
                        com.leftovers.app.data.Category(
                            name = name, emoji = com.leftovers.app.util.CategoryGuess.icon(name, type),
                            color = com.leftovers.app.data.Palette.all[(have.size + i) % com.leftovers.app.data.Palette.all.size],
                            type = type, addsToBudget = type == com.leftovers.app.data.TxType.INCOME,
                        ),
                    )
                }
            }
            val cats = repository.categories.first()
            val at = System.currentTimeMillis()
            val entries = preview.toAdd.mapIndexed { i, t0 ->
                val t = t0.copy(createdAt = at)
                val (type, name) = preview.pendingCategory[i] ?: return@mapIndexed t
                cats.firstOrNull { it.type == type && it.name.equals(name, ignoreCase = true) }?.let { t.copy(categoryId = it.id) } ?: t
            }
            repository.addTransactions(entries)
            onDone(entries.size, at)
        }
    }

    /** Files imported before, newest first, to take one back if it came in wrong. */
    val imports: StateFlow<List<com.leftovers.app.util.ImportBatches.Batch>> = repository.allTransactions
        .map { com.leftovers.app.util.ImportBatches.find(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Takes an import back: its entries go to Deleted entries, so they can still be restored. */
    fun removeImport(batch: com.leftovers.app.util.ImportBatches.Batch, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val ids = repository.getAllTransactions().filter { com.leftovers.app.util.ImportBatches.inBatch(it, batch) }.map { it.id }
            ids.forEach { id -> repository.getTransaction(id)?.let { repository.deleteTransaction(it) } }
            onDone(ids.size)
        }
    }

    /** Back to a fresh install: every entry, setting, connection and photo is removed. */
    fun resetApp() {
        viewModelScope.launch { resetEverything() }
    }
    val settings: StateFlow<AppSettings?> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val backupPasswordSet: StateFlow<Boolean> = backup.password.isSet

    fun setBackupPassword(password: String?) {
        viewModelScope.launch(Dispatchers.IO) { backup.password.set(password) }
    }

    fun setCurrency(code: String) {
        viewModelScope.launch { settingsRepository.setCurrency(code) }
    }

    fun setTimeFormat(format: com.leftovers.app.data.TimeFormat) {
        viewModelScope.launch { settingsRepository.setTimeFormat(format) }
    }

    fun setWidgetStyle(style: com.leftovers.app.data.WidgetStyle) {
        viewModelScope.launch { settingsRepository.setWidgetStyle(style) }
    }

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }
    }

    fun setGlassEffects(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setGlassEffects(enabled) }
    }

    fun setPureBlack(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPureBlack(enabled) }
    }

    fun setLiquidGlass(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLiquidGlass(enabled) }
    }

    fun setBackdrop(b: com.leftovers.app.ui.theme.Backdrop) {
        viewModelScope.launch { settingsRepository.setBackdrop(b.name) }
    }

    fun setPhotoDim(value: Float) {
        viewModelScope.launch { settingsRepository.setPhotoDim(value) }
    }

    fun setPhotoBlur(value: Float) {
        viewModelScope.launch { settingsRepository.setPhotoBlur(value) }
    }

    fun setPhotoText(value: String) {
        viewModelScope.launch { settingsRepository.setPhotoText(value) }
    }

    fun setAccentColor(argb: Long) {
        viewModelScope.launch { settingsRepository.setAccentColor(argb) }
    }

    /** Keeps a copy of the chosen picture as the background; [onFailed] when it can't be read. */
    fun setBackgroundPhoto(context: Context, uri: android.net.Uri, onFailed: () -> Unit) {
        viewModelScope.launch {
            val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.leftovers.app.ui.theme.BackgroundPhoto.save(context, uri) }
            if (saved) settingsRepository.photoChanged() else onFailed()
        }
    }

    fun setBudgetAlerts(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBudgetAlerts(enabled) }
    }

    fun setAppSize(size: com.leftovers.app.data.AppSize) {
        viewModelScope.launch { settingsRepository.setAppSize(size) }
    }

    fun setSounds(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSounds(enabled) }
    }

    fun setSoundLevel(level: Int) {
        viewModelScope.launch { settingsRepository.setSoundLevel(level) }
    }

    fun setHaptics(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHaptics(enabled) }
    }

    fun setHapticLevel(level: Int) {
        viewModelScope.launch { settingsRepository.setHapticLevel(level) }
    }

    fun setExactAmounts(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setExactAmounts(enabled) }
    }

    fun setSplitsAsOneBill(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSplitsAsOneBill(enabled) }
    }

    fun setReminder(enabled: Boolean, minutes: Int) {
        viewModelScope.launch { settingsRepository.setReminder(enabled, minutes) }
    }

    fun setHideAmountsOnOpen(enabled: Boolean) = viewModelScope.launch { settingsRepository.setHideAmountsOnOpen(enabled) }

    fun setAppLock(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAppLock(enabled) }
    }

    fun setBlockScreenshots(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBlockScreenshots(enabled) }
    }

    fun setBlockScreenshotsLocked(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBlockScreenshotsLocked(enabled) }
    }

    fun setLockAfter(seconds: Int) {
        viewModelScope.launch { settingsRepository.setLockAfter(seconds) }
    }

    fun setLockFingerprint(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLockFingerprint(enabled) }
    }

    fun setAutoBackupDays(days: Int) {
        viewModelScope.launch { settingsRepository.setAutoBackupDays(days) }
    }

    fun setAutoBackupKeep(count: Int) {
        viewModelScope.launch { settingsRepository.setAutoBackupKeep(count) }
    }

    fun setBackupPhotos(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBackupPhotos(enabled) }
    }

    fun setDetectionKeywords(words: Set<String>) {
        viewModelScope.launch { settingsRepository.setDetectionKeywords(words) }
    }

    fun setBillReminders(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBillReminders(enabled) }
    }

    fun setFestivalGreetings(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setFestivalGreetings(enabled) }
    }

    fun setWeeklyNotes(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setWeeklyNotes(enabled) }
    }

    /** Remembers [tree] for weekly backups and makes the first one straight away. */
    fun enableAutoBackup(context: Context, tree: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            settingsRepository.setAutoBackupDir(tree.toString())
            // Into the folder just chosen: reading it back from settings straight away could still give the old one.
            AutoBackup.backUp(context, tree, settingsRepository.settings.first().autoBackupKeep).fold(
                { onResult(context.getString(if (it == 1) R.string.set_backed_up_one else R.string.set_backed_up_many, it)) },
                { onResult(context.getString(R.string.set_err_backup, AutoBackup.problem(it))) },
            )
        }
    }

    /** Makes the automatic backup now, into the chosen folder. */
    fun backUpNow(context: Context, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val s = settingsRepository.settings.first()
            val dir = s.autoBackupDir ?: return@launch
            AutoBackup.backUp(context, Uri.parse(dir), s.autoBackupKeep).fold(
                { onResult(context.getString(if (it == 1) R.string.set_backed_up_one else R.string.set_backed_up_many, it)) },
                { onResult(context.getString(R.string.set_err_backup, AutoBackup.problem(it))) },
            )
        }
    }

    /** Remembers [tree] as the folder shared with the user's other phones, and syncs straight away. */
    fun enableSync(context: Context, tree: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            settingsRepository.setSyncServer(null, null)
            settingsRepository.setSyncDir(tree.toString())
            syncNow(context, onResult)
        }
    }

    fun syncNow(context: Context, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val result = DeviceSync.runIfOn(context) ?: return@launch
            result.fold({ onResult(DeviceSync.describe(it)) }, { onResult(context.getString(R.string.set_err_sync, WebDavPlace.problem(it))) })
        }
    }

    /** Tries the server first, and keeps it only when a sync works; [onResult] gets null on success, or what went wrong. */
    fun enableServerSync(context: Context, url: String, user: String, password: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val place = runCatching { WebDavPlace(url, user, password) }.getOrElse { onResult(it.message); return@launch }
            DeviceSync.runNow(context, place).fold(
                { outcome ->
                    (context.applicationContext as com.leftovers.app.LeftoversApp).container.syncLogin.set(password)
                    settingsRepository.setSyncDir(null)
                    settingsRepository.setSyncServer(url.trim().trimEnd('/'), user)
                    onResult(null)
                    android.widget.Toast.makeText(context, DeviceSync.describe(outcome), android.widget.Toast.LENGTH_LONG).show()
                },
                { onResult(WebDavPlace.problem(it)) },
            )
        }
    }

    fun setUpdateCheck(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setUpdateCheck(enabled) }
    }

    /** Asks GitHub now; [onResult] says what it found. */
    fun checkForUpdate(context: Context, onResult: (String) -> Unit) {
        viewModelScope.launch {
            com.leftovers.app.util.UpdateCheck.latest(context).fold(
                { release ->
                    if (com.leftovers.app.util.UpdateCheck.isNewerThanInstalled(context, release)) {
                        onResult(context.getString(R.string.update_banner_release, release.version))
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } else {
                        onResult(context.getString(R.string.set_update_latest))
                    }
                },
                { onResult(context.getString(R.string.set_err_check_update, WebDavPlace.problem(it))) },
            )
        }
    }

    fun disableSync(context: Context, dir: String?) {
        viewModelScope.launch {
            settingsRepository.setSyncDir(null)
            settingsRepository.setSyncServer(null, null)
            (context.applicationContext as com.leftovers.app.LeftoversApp).container.syncLogin.set(null)
            // Backups may use the same folder; it stays for them.
            com.leftovers.app.util.FolderAccess.release(context, dir, listOf(settingsRepository.settings.first().autoBackupDir))
        }
    }

    fun disableAutoBackup(context: Context, dir: String?) {
        viewModelScope.launch {
            settingsRepository.setAutoBackupDir(null)
            // Sync may use the same folder; it stays for it.
            com.leftovers.app.util.FolderAccess.release(context, dir, listOf(settingsRepository.settings.first().syncDir))
        }
    }

    fun setSmsDetection(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSmsDetection(enabled) }
    }

    fun setSmsAutoAdd(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSmsAutoAdd(enabled) }
    }

    fun setSmsAutoMax(minor: Long) {
        viewModelScope.launch { settingsRepository.setSmsAutoMax(minor) }
    }

    fun setShowNewDailyLimit(on: Boolean) {
        viewModelScope.launch { settingsRepository.setShowNewDailyLimit(on) }
    }

    /** How friends can pay you back, for the reminders sent from Money owed. */
    val pay: StateFlow<com.leftovers.app.util.SharedOwed.Pay> =
        settingsRepository.payDetailsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.leftovers.app.util.SharedOwed.Pay())
    val payShare: StateFlow<Boolean> = settingsRepository.payShareFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    fun setPay(pay: com.leftovers.app.util.SharedOwed.Pay) {
        viewModelScope.launch { settingsRepository.setPayDetails(com.leftovers.app.util.SharedOwed.clean(pay)) }
    }
    val reminderLink: StateFlow<Boolean> = settingsRepository.reminderLinkFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    fun setReminderLink(on: Boolean) {
        viewModelScope.launch { settingsRepository.setReminderLink(on) }
    }

    fun setPayShare(on: Boolean) {
        viewModelScope.launch { settingsRepository.setPayShare(on) }
    }

    fun setAppNotifications(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAppNotifications(enabled) }
    }

    fun backupTo(context: Context, uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            backup.export(uri).fold(
                { onResult(context.getString(if (it == 1) R.string.set_backed_up_one else R.string.set_backed_up_many, it)) },
                { onResult(context.getString(R.string.set_err_backup_detail, it.message.orEmpty())) },
            )
        }
    }

    /** [onNeedPassword] is called when the backup is protected and no saved or typed password opens it. */
    fun restoreFrom(
        context: Context,
        uri: Uri,
        password: String? = null,
        keep: Boolean = false,
        onNeedPassword: (wrong: Boolean) -> Unit,
        onNotBackup: () -> Unit = {},
        onResult: (String) -> Unit,
    ) {
        viewModelScope.launch {
            backup.import(uri, password, keep).fold(
                {
                    onResult(
                        when {
                            !keep -> context.getString(if (it.entries == 1) R.string.set_restored_one else R.string.set_restored_many, it.entries)
                            it.alreadyHere > 0 -> context.getString(R.string.set_restore_added_with_dups, it.entries, it.alreadyHere)
                            else -> context.getString(if (it.entries == 1) R.string.set_restore_added_one else R.string.set_restore_added_many, it.entries)
                        },
                    )
                },
                {
                    when (it) {
                        is BackupPasswordException -> onNeedPassword(password != null)
                        is com.leftovers.app.util.NotABackupException -> onNotBackup()
                        else -> onResult(context.getString(R.string.set_err_restore, it.message.orEmpty()))
                    }
                },
            )
        }
    }

    fun export(context: Context, onEmpty: () -> Unit) {
        viewModelScope.launch {
            val items = repository.getAllTransactions()
            if (items.isEmpty()) {
                onEmpty()
                return@launch
            }
            val uri = CsvExporter.writeCsv(context, items)
            context.startActivity(CsvExporter.shareIntent(uri))
        }
    }

    fun deleteAll(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllData()
            planning.deleteAllDebts()
            settingsRepository.clearBudgetData()
            onDone()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onManageCategories: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenDeleted: () -> Unit,
    onOpenHelp: () -> Unit = {},
    /** A page to open at, like Payment detection from Home's tip; null for the main page. */
    startPage: String? = null,
    viewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val c = LocalAppColors.current
    val context = LocalContext.current
    // Payment apps' notifications need notification access, given in the phone's settings; checked again on return.
    var notificationAccess by remember { mutableStateOf(com.leftovers.app.util.PaymentApps.accessGranted(context)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        notificationAccess = com.leftovers.app.util.PaymentApps.accessGranted(context)
        onPauseOrDispose { }
    }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCurrency by rememberSaveable { mutableStateOf(false) }
    var showLanguage by rememberSaveable { mutableStateOf(false) }
    var confirmWipe by rememberSaveable { mutableStateOf(false) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var showTime by rememberSaveable { mutableStateOf(false) }
    var showAssistant by rememberSaveable { mutableStateOf(false) }
    var showEmail by rememberSaveable { mutableStateOf(false) }
    var showKeywords by rememberSaveable { mutableStateOf(false) }
    val deletedCount by (LocalContext.current.applicationContext as com.leftovers.app.LeftoversApp).container.repository.deletedCount.collectAsStateWithLifecycle(0)
    val emailConnection by (LocalContext.current.applicationContext as com.leftovers.app.LeftoversApp).container.emailAccount.connection.collectAsStateWithLifecycle()
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }
    // A protected backup waiting for its password; the flag says the last try was wrong.
    var lockedRestore by remember { mutableStateOf<Pair<Uri, Boolean>?>(null) }
    var lockedPdf by remember { mutableStateOf<Pair<Uri, Boolean>?>(null) }
    // Whether the restore being done keeps what's already in the app (true) or replaces it.
    var restoreKeeps by remember { mutableStateOf(true) }
    var setPassword by rememberSaveable { mutableStateOf(false) }
    var chooseSync by rememberSaveable { mutableStateOf(false) }
    var syncServerForm by rememberSaveable { mutableStateOf(false) }
    val passwordSet by viewModel.backupPasswordSet.collectAsStateWithLifecycle()
    fun toast(text: String) = scope.launch { snackbar.showSnackbar(text) }

    val folderAccessErr = stringResource(R.string.set_err_folder_access)
    val smsPermissionErr = stringResource(R.string.set_err_sms_permission)
    val lockPinSetMsg = stringResource(R.string.set_lock_pin_set)
    val lockPasswordSetMsg = stringResource(R.string.set_lock_password_set)
    val lockPhoneUnlocksMsg = stringResource(R.string.set_lock_phone_unlocks)
    val openPhotoErr = stringResource(R.string.set_err_open_photo)
    val exportEmptyMsg = stringResource(R.string.set_export_empty)
    val backupPassEnabledMsg = stringResource(R.string.set_backup_pass_enabled)
    val wipeDoneMsg = stringResource(R.string.set_wipe_done)
    val undoLabel = stringResource(R.string.common_undo)
    val resources = androidx.compose.ui.platform.LocalResources.current

    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.backupTo(context, uri) { toast(it) }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingRestore = uri }
    val openCsv = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.readCsv(context, uri, onNeedPassword = { wrong -> lockedPdf = uri to wrong }) { message -> scope.launch { snackbar.showSnackbar(message) } }
    }
    val pickBackupFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) {
            // Android has to let the app keep the folder, or the next backup would fail (#41).
            if (com.leftovers.app.util.FolderAccess.keep(context, tree, listOf(settings?.syncDir))) viewModel.enableAutoBackup(context, tree) { toast(it) }
            else toast(folderAccessErr)
        }
    }
    val pickSyncFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) {
            if (com.leftovers.app.util.FolderAccess.keep(context, tree, listOf(settings?.autoBackupDir))) viewModel.enableSync(context, tree) { toast(it) }
            else toast(folderAccessErr)
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val smsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setSmsDetection(granted)
        if (!granted) toast(smsPermissionErr)
    }

    // A category's page, or null for the main page; Back leaves the page before it leaves Settings.
    var page by rememberSaveable { mutableStateOf(startPage) }
    var query by rememberSaveable { mutableStateOf("") }
    androidx.activity.compose.BackHandler(enabled = page != null) { page = null }
    val screenTitle = page?.let { key ->
        SettingsIndex.pages.firstOrNull { it.title == key }?.let { stringResource(it.titleRes) } ?: key
    } ?: stringResource(R.string.settings_title)
    GlassScreen(title = screenTitle, onBack = { if (page != null) page = null else onBack() }, snackbar = snackbar) { padding ->
        val s = settings ?: return@GlassScreen
        val passcode = (context.applicationContext as com.leftovers.app.LeftoversApp).container.passcode
        val passcodeKind by passcode.kind.collectAsStateWithLifecycle()
        var showLockOptions by rememberSaveable { mutableStateOf(false) }
    var showPaymentApps by rememberSaveable { mutableStateOf(false) }
    if (showPaymentApps) PaymentAppsSheet(onDismiss = { showPaymentApps = false })
        // App lock was switched on with no phone screen lock: it turns on once an app PIN or password is saved.
        var enableLockAfterCode by rememberSaveable { mutableStateOf(false) }
        if (showLockOptions) {
            LockOptionsSheet(
                kind = passcodeKind,
                phoneLock = canLock(context),
                lockAfter = s.lockAfterSeconds,
                fingerprint = s.lockFingerprint,
                onSaveCode = { code, kind ->
                    // Read now: closing the sheet clears the flag before the save below finishes.
                    val turnOn = enableLockAfterCode
                    scope.launch {
                        passcode.set(code, kind)
                        if (turnOn) viewModel.setAppLock(true)
                        enableLockAfterCode = false
                        snackbar.showSnackbar(
                            if (kind == com.leftovers.app.util.AppPasscode.Kind.PIN) lockPinSetMsg
                            else lockPasswordSetMsg,
                        )
                    }
                },
                onUsePhoneLock = {
                    passcode.clear()
                    scope.launch { snackbar.showSnackbar(lockPhoneUnlocksMsg) }
                },
                onLockAfter = viewModel::setLockAfter,
                onFingerprint = viewModel::setLockFingerprint,
                onDismiss = {
                    showLockOptions = false
                    enableLockAfterCode = false
                },
            )
        }
        val money = Money(s.currencyCode)
        val focus = androidx.compose.ui.platform.LocalFocusManager.current
        val scrolls = remember { mutableMapOf<String?, androidx.compose.foundation.lazy.LazyListState>() }
        fun scrollOf(of: String?) = scrolls.getOrPut(of) { androidx.compose.foundation.lazy.LazyListState() }
        val density = androidx.compose.ui.platform.LocalDensity.current
        // Opened from Help or the search on one setting: its page, then the row itself into view, lit up for a moment.
        LaunchedEffect(SettingsJump.section) {
            val section = SettingsJump.section ?: return@LaunchedEffect
            // The page the setting is on; the AI assistant's settings are a sheet of their own.
            val target = SettingsIndex.pageFor(section, SettingsJump.row)
            if (target == SettingsIndex.AI) {
                showAssistant = true
                SettingsJump.section = null
                SettingsJump.row = null
                return@LaunchedEffect
            }
            page = target
            val listState = scrollOf(target)
            // After the page has slid in, so the row is found where it will stay.
            kotlinx.coroutines.delay(320)
            listState.scrollToItem(0)
            val row = SettingsJump.row
            if (row != null) {
                // Where the row is after that scroll, not before it: wait for the list to lay out there first.
                repeat(2) { androidx.compose.runtime.withFrameNanos { } }
                val top = SettingsJump.rowTop ?: kotlinx.coroutines.withTimeoutOrNull(800) {
                    androidx.compose.runtime.snapshotFlow { SettingsJump.rowTop }.first { it != null }
                }
                if (top != null) listState.animateScrollBy(top - with(density) { 200.dp.toPx() })
                SettingsJump.flash = row
            }
            SettingsJump.section = null
            SettingsJump.row = null
            SettingsJump.rowTop = null
        }
        // The lit row fades on its own clock: clearing the section above restarts that effect, which would cancel a
        // wait inside it and leave the row lit for good.
        LaunchedEffect(SettingsJump.flash) {
            if (SettingsJump.flash == null) return@LaunchedEffect
            kotlinx.coroutines.delay(1600)
            SettingsJump.flash = null
        }
        // Like a phone's Settings: a page slides in from the right and back out to the right, on a spring with no bounce,
        // the page below easing back a little and dimming as it does.
        androidx.compose.animation.AnimatedContent(
            targetState = page,
            transitionSpec = {
                val slide = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(
                    dampingRatio = 1f,
                    stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
                )
                val fade = androidx.compose.animation.core.tween<Float>(220)
                val forward = targetState != null
                if (forward) {
                    (androidx.compose.animation.slideInHorizontally(slide) { it / 3 } + androidx.compose.animation.fadeIn(fade)) togetherWith
                        (androidx.compose.animation.slideOutHorizontally(slide) { -it / 8 } + androidx.compose.animation.fadeOut(fade))
                } else {
                    (androidx.compose.animation.slideInHorizontally(slide) { -it / 8 } + androidx.compose.animation.fadeIn(fade)) togetherWith
                        (androidx.compose.animation.slideOutHorizontally(slide) { it / 3 } + androidx.compose.animation.fadeOut(fade))
                }.using(androidx.compose.animation.SizeTransform(clip = false))
            },
            label = "settingsPage",
        ) { shown ->
            LazyColumn(
                Modifier.fillMaxSize(),
                state = scrollOf(shown),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = 48.dp),
            ) {
                // Like a phone's Settings: a search, Help, and the categories, each opening a page of its own.
                if (shown == null) {
                    item(key = "search") {
                        SettingsSearch(query, { query = it.take(40) }, onSearch = { focus.clearFocus() }, modifier = Modifier.padding(top = 8.dp))
                    }
                    if (query.isNotBlank()) {
                        val found = SettingsIndex.search(query)
                        if (found.isEmpty()) {
                            item(key = "none") {
                                Text(
                                    stringResource(R.string.set_search_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.textSecondary,
                                    modifier = Modifier.padding(start = 8.dp, top = 16.dp),
                                )
                            }
                        } else {
                            item(key = "found") {
                                Glass(Modifier.fillMaxWidth().padding(top = 12.dp).animateContentSize(androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow))) {
                                    Column(Modifier.padding(vertical = 6.dp)) {
                                        found.forEachIndexed { i, entry ->
                                            if (i > 0) RowDivider()
                                            val pageTitle = SettingsIndex.pages.firstOrNull { it.title == entry.page }?.let { stringResource(it.titleRes) } ?: entry.page
                                            PageRow(entry.icon, stringResource(entry.titleRes), pageTitle, Color(SettingsIndex.colorOf(entry.page))) {
                                                // The search stays: Back from the page comes back to these results.
                                                focus.clearFocus()
                                                if (entry.page == SettingsIndex.AI) showAssistant = true
                                                else { page = entry.page; SettingsJump.row = entry.title.takeIf { entry.row }; SettingsJump.section = entry.page }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Help first, where someone new opening Settings finds it.
                        item(key = "help") {
                            Glass(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                                Column(Modifier.padding(vertical = 6.dp)) {
                                    NavRow(Lucide.BookOpen, stringResource(R.string.set_help_title), stringResource(R.string.set_help_subtitle), onClick = onOpenHelp)
                                }
                            }
                        }
                        SettingsIndex.groups.forEachIndexed { g, group ->
                            item(key = "group$g") {
                                val assistant by viewModel.assistant.config.collectAsStateWithLifecycle()
                                Glass(Modifier.fillMaxWidth().padding(top = if (g == 0) 20.dp else 14.dp)) {
                                    Column(Modifier.padding(vertical = 6.dp)) {
                                        group.forEachIndexed { i, pg ->
                                            if (i > 0) RowDivider()
                                            PageRow(
                                                pg.icon,
                                                stringResource(pg.titleRes),
                                                if (pg.title == SettingsIndex.AI) {
                                                    assistant?.let { stringResource(R.string.set_ai_connected, it.provider.label) }
                                                        ?: stringResource(R.string.set_ai_not_connected)
                                                } else {
                                                    stringResource(pg.summaryRes)
                                                },
                                                Color(pg.color),
                                            ) {
                                                if (pg.title == SettingsIndex.AI) showAssistant = true else page = pg.title
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (shown == SettingsIndex.APPEARANCE) {
                item {
                    Glass(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            val themeDarkLabel = stringResource(R.string.set_theme_dark)
                            val themeLightLabel = stringResource(R.string.set_theme_light)
                            val themeAutoLabel = stringResource(R.string.set_theme_auto)
                            SegmentedToggle(
                                listOf(ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.SYSTEM),
                                s.themeMode,
                                {
                                    when (it) {
                                        ThemeMode.DARK -> themeDarkLabel
                                        ThemeMode.LIGHT -> themeLightLabel
                                        ThemeMode.SYSTEM -> themeAutoLabel
                                    }
                                },
                                viewModel::setTheme,
                                Modifier.fillMaxWidth(),
                            )
                            // How big everything is drawn, on its own page with a preview, like the phone's Display size.
                            var sizing by rememberSaveable { mutableStateOf(false) }
                            Spacer(Modifier.height(8.dp))
                            NavRow(Lucide.SlidersHorizontal, stringResource(R.string.set_row_display_size), appSizeLabel(s.appSize), jumpKey = "Display size") { sizing = true }
                            if (sizing) DisplaySizeSheet(s.appSize, viewModel::setAppSize, onDismiss = { sizing = false })
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Spacer(Modifier.height(8.dp))
                                ToggleRow(Lucide.Palette, stringResource(R.string.set_row_accent_wallpaper), s.dynamicColor, viewModel::setDynamicColor, inset = false, jumpKey = "Accent from wallpaper")
                            }
                            // Over a photo, cards are always glass and the photo is the background, so these two are hidden.
                            val photoBackground = s.backdrop == com.leftovers.app.ui.theme.Backdrop.PHOTO.name
                            // Off: solid bars, cards, dialogs and sheets, with no blur (also a little easier on the battery).
                            if (!photoBackground) ToggleRow(Lucide.Droplet, stringResource(R.string.set_row_glass_effects), s.glassEffects, viewModel::setGlassEffects, inset = false, jumpKey = "Glass effects")
                            // Over a photo, in its place: which glass. Liquid bends the photo (Android 13 and newer); frosted
                            // is lighter, for smooth scrolling on any phone.
                            if (photoBackground && Build.VERSION.SDK_INT >= 33) {
                                Spacer(Modifier.height(8.dp))
                                // Switching to liquid asks first: it's the heavier of the two.
                                var askLiquid by remember { mutableStateOf(false) }
                                val liquidLabel = stringResource(R.string.set_glass_liquid)
                                val frostedLabel = stringResource(R.string.set_glass_frosted)
                                SegmentedToggle(
                                    listOf(true, false), s.liquidGlass, { if (it) liquidLabel else frostedLabel },
                                    { liquid -> if (liquid && !s.liquidGlass) askLiquid = true else viewModel.setLiquidGlass(liquid) },
                                    Modifier.fillMaxWidth(),
                                )
                                if (askLiquid) {
                                    GlassAlertDialog(
                                        onDismissRequest = { askLiquid = false },
                                        text = {
                                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                                com.leftovers.app.ui.components.IconTile(Lucide.Droplet, c.accent, size = 56.dp)
                                                Spacer(Modifier.height(16.dp))
                                                Text(stringResource(R.string.set_glass_liquid), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                                                Spacer(Modifier.height(8.dp))
                                                Text(
                                                    stringResource(R.string.set_glass_liquid_desc),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = c.textSecondary,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                )
                                                Spacer(Modifier.height(20.dp))
                                                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                    LiquidCost(Lucide.BatteryMedium, stringResource(R.string.set_glass_liquid_battery))
                                                    LiquidCost(Lucide.Zap, stringResource(R.string.set_glass_liquid_perf))
                                                }
                                            }
                                        },
                                        confirmButton = {
                                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                com.leftovers.app.ui.components.PrimaryButton(stringResource(R.string.set_glass_use_liquid), { askLiquid = false; viewModel.setLiquidGlass(true) }, Modifier.fillMaxWidth())
                                                com.leftovers.app.ui.components.SecondaryButton(stringResource(R.string.set_glass_keep_frosted), { askLiquid = false }, Modifier.fillMaxWidth())
                                            }
                                        },
                                    )
                                }
                                if (s.liquidGlass) {
                                    Text(
                                        stringResource(R.string.set_glass_liquid_note),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textSecondary,
                                        modifier = Modifier.padding(start = 6.dp, top = 6.dp),
                                    )
                                }
                            }
                            // Only means something with the dark theme, so it's hidden when the app is always light.
                            if (s.themeMode != ThemeMode.LIGHT && !photoBackground) {
                                ToggleRow(Lucide.Moon, stringResource(R.string.set_row_pure_black), s.pureBlack, viewModel::setPureBlack, inset = false, jumpKey = "Pure black (AMOLED)")
                            }
                            Spacer(Modifier.height(12.dp))
                            LooksPicker(
                                s,
                                onBackdrop = viewModel::setBackdrop,
                                onPhoto = { uri -> viewModel.setBackgroundPhoto(context, uri) { toast(openPhotoErr) } },
                                onDim = viewModel::setPhotoDim,
                                onBlur = viewModel::setPhotoBlur,
                                onText = viewModel::setPhotoText,
                                onAccent = viewModel::setAccentColor,
                            )
                            Spacer(Modifier.height(10.dp))
                            val timeTitle = stringResource(R.string.set_row_time)
                            Text(timeTitle, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.jumpTarget("Time", timeTitle).padding(start = 4.dp, bottom = 8.dp))
                            val timePhoneLabel = stringResource(R.string.set_time_phone)
                            val time12Label = stringResource(R.string.set_time_12h)
                            val time24Label = stringResource(R.string.set_time_24h)
                            SegmentedToggle(
                                com.leftovers.app.data.TimeFormat.entries,
                                s.timeFormat,
                                {
                                    when (it) {
                                        com.leftovers.app.data.TimeFormat.PHONE -> timePhoneLabel
                                        com.leftovers.app.data.TimeFormat.H12 -> time12Label
                                        com.leftovers.app.data.TimeFormat.H24 -> time24Label
                                    }
                                },
                                viewModel::setTimeFormat,
                                Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(10.dp))
                            val widgetsTitle = stringResource(R.string.set_row_widgets)
                            Text(widgetsTitle, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.jumpTarget("Home screen widgets", widgetsTitle).padding(start = 4.dp, bottom = 8.dp))
                            val widgetGlassLabel = stringResource(R.string.set_widget_style_glass)
                            val widgetDarkLabel = stringResource(R.string.set_widget_style_dark)
                            val widgetLightLabel = stringResource(R.string.set_widget_style_light)
                            SegmentedToggle(
                                com.leftovers.app.data.WidgetStyle.entries,
                                s.widgetStyle,
                                {
                                    when (it) {
                                        com.leftovers.app.data.WidgetStyle.GLASS -> widgetGlassLabel
                                        com.leftovers.app.data.WidgetStyle.DARK -> widgetDarkLabel
                                        com.leftovers.app.data.WidgetStyle.LIGHT -> widgetLightLabel
                                    }
                                },
                                viewModel::setWidgetStyle,
                                Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                }
                if (shown == SettingsIndex.SECURITY) {
                item {
                    Glass(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            ToggleRow(
                                Lucide.EyeOff, stringResource(R.string.set_row_hide_amounts), s.hideAmountsOnOpen, { viewModel.setHideAmountsOnOpen(it) },
                                detail = stringResource(R.string.set_row_hide_amounts_detail),
                                jumpKey = "Hide amounts when the app opens",
                            )
                            RowDivider()
                            ToggleRow(Lucide.Lock, stringResource(R.string.set_row_app_lock), s.appLock, { on ->
                                // Without a phone screen lock, an app PIN or password is the way to lock it.
                                if (on && !canLock(context) && passcodeKind == null) {
                                    enableLockAfterCode = true
                                    showLockOptions = true
                                } else {
                                    viewModel.setAppLock(on)
                                }
                            }, jumpKey = "App lock")
                            if (s.appLock) {
                                RowDivider()
                                NavRow(
                                    Lucide.Shield,
                                    stringResource(R.string.set_row_lock_options),
                                    when (passcodeKind) {
                                        com.leftovers.app.util.AppPasscode.Kind.PIN -> stringResource(R.string.set_lock_method_pin)
                                        com.leftovers.app.util.AppPasscode.Kind.PASSWORD -> stringResource(R.string.set_lock_method_password)
                                        null -> stringResource(R.string.set_lock_method_phone)
                                    } + " · " + lockAfterLabel(s.lockAfterSeconds).lowercase(),
                                    jumpKey = "Lock options",
                                ) { showLockOptions = true }
                                // With app lock they're blocked unless this is turned off; the Recents preview stays
                                // blank either way where Android allows it.
                                RowDivider()
                                ToggleRow(
                                    Lucide.Camera, stringResource(R.string.set_row_block_screenshots), s.blockScreenshotsLocked, viewModel::setBlockScreenshotsLocked,
                                    detail = if (s.blockScreenshotsLocked) {
                                        stringResource(R.string.set_block_screenshots_on)
                                    } else if (android.os.Build.VERSION.SDK_INT < 33) {
                                        stringResource(R.string.set_block_screenshots_off_legacy)
                                    } else {
                                        stringResource(R.string.set_block_screenshots_off)
                                    },
                                    jumpKey = "Block screenshots",
                                )
                            } else {
                                RowDivider()
                                ToggleRow(Lucide.Camera, stringResource(R.string.set_row_block_screenshots), s.blockScreenshots, viewModel::setBlockScreenshots, jumpKey = "Block screenshots")
                            }
                        }
                    }
                }
                }
                // Getting paid: UPI for India, other ways for everyone else, and what's safe to share.
                if (shown == SettingsIndex.PAID) {
                    item {
                        val pay by viewModel.pay.collectAsStateWithLifecycle()
                        val share by viewModel.payShare.collectAsStateWithLifecycle()
                        var editingPay by rememberSaveable { mutableStateOf(false) }
                        if (editingPay) PayDetailsSheet(pay, onSave = { viewModel.setPay(it); editingPay = false }, onDismiss = { editingPay = false })
                        Column {
                            Text(
                                stringResource(R.string.set_paid_intro),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textSecondary,
                                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 12.dp),
                            )
                            SectionHeader(stringResource(R.string.set_paid_section_upi))
                            Glass(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(vertical = 6.dp)) {
                                    NavRow(Lucide.Wallet, stringResource(R.string.set_row_upi_id), pay.upi.ifBlank { stringResource(R.string.set_not_added) }, jumpKey = "UPI ID") { editingPay = true }
                                    if (pay.upi.isNotBlank()) {
                                        RowDivider()
                                        NavRow(Lucide.Users, stringResource(R.string.set_row_upi_name), pay.name.ifBlank { pay.upi.substringBefore('@') }, jumpKey = "Name on it") { editingPay = true }
                                    }
                                }
                            }
                            SectionHeader(stringResource(R.string.set_paid_section_other), Modifier.padding(top = 8.dp))
                            Text(
                                stringResource(R.string.set_paid_other_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textTertiary,
                                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 10.dp),
                            )
                            Glass(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(vertical = 6.dp)) {
                                    // One row: both are how someone without UPI pays you, and set in the same place.
                                    val bankDetailsLabel = stringResource(R.string.set_paid_bank_details)
                                    NavRow(
                                        Lucide.ExternalLink,
                                        stringResource(R.string.set_row_pay_link_bank),
                                        listOfNotNull(pay.linkHost.takeIf { it.isNotBlank() }, bankDetailsLabel.takeIf { pay.bank.isNotBlank() })
                                            .joinToString(" + ").replaceFirstChar { it.uppercase() }.ifBlank { stringResource(R.string.set_not_added) },
                                        jumpKey = "Payment link or bank details",
                                    ) { editingPay = true }
                                }
                            }
                            // With more than one way set up: which one friends see first. The others stay, for anyone
                            // who doesn't use it.
                            if (pay.count >= 2) {
                                val ways = listOfNotNull(
                                    com.leftovers.app.util.SharedOwed.Pay.UPI.takeIf { pay.upi.isNotBlank() },
                                    com.leftovers.app.util.SharedOwed.Pay.LINK.takeIf { pay.link.isNotBlank() },
                                    com.leftovers.app.util.SharedOwed.Pay.BANK.takeIf { pay.bank.isNotBlank() },
                                )
                                SectionHeader(stringResource(R.string.set_paid_section_first), Modifier.padding(top = 8.dp))
                                val optUpi = stringResource(R.string.set_paid_opt_upi)
                                val optLink = stringResource(R.string.set_paid_opt_link)
                                val optBank = stringResource(R.string.set_paid_opt_bank)
                                com.leftovers.app.ui.components.SegmentedToggle(
                                    ways, pay.first.takeIf { it in ways } ?: ways.first(),
                                    { when (it) { com.leftovers.app.util.SharedOwed.Pay.UPI -> optUpi; com.leftovers.app.util.SharedOwed.Pay.LINK -> optLink; else -> optBank } },
                                    { viewModel.setPay(pay.copy(first = it)) },
                                    Modifier.fillMaxWidth(),
                                )
                                Text(
                                    stringResource(R.string.set_paid_first_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textTertiary,
                                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 2.dp),
                                )
                            }
                            SectionHeader(stringResource(R.string.set_paid_section_reminders), Modifier.padding(top = 8.dp))
                            Glass(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(vertical = 6.dp)) {
                                    ToggleRow(
                                        Lucide.Wallet, stringResource(R.string.set_row_add_how_to_pay), share && !pay.isEmpty,
                                        { on -> if (pay.isEmpty) editingPay = true else viewModel.setPayShare(on) },
                                        detail = if (pay.isEmpty) stringResource(R.string.set_paid_share_empty)
                                        else stringResource(R.string.set_paid_share_detail),
                                        jumpKey = "Add how to pay me",
                                    )
                                    RowDivider()
                                    val link by viewModel.reminderLink.collectAsStateWithLifecycle()
                                    ToggleRow(
                                        Lucide.Link, stringResource(R.string.set_row_add_app_link), link, viewModel::setReminderLink,
                                        detail = stringResource(R.string.set_paid_app_link_detail),
                                        jumpKey = "Add app link",
                                    )
                                }
                            }
                            SectionHeader(stringResource(R.string.set_paid_section_safe), Modifier.padding(top = 8.dp))
                            Glass(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    LiquidCost(Lucide.Shield, stringResource(R.string.set_paid_safe_1))
                                    LiquidCost(Lucide.Lock, stringResource(R.string.set_paid_safe_2))
                                    LiquidCost(Lucide.CircleCheck, stringResource(R.string.set_paid_safe_3))
                                    LiquidCost(Lucide.Link, stringResource(R.string.set_paid_safe_4))
                                }
                            }
                        }
                    }
                }
                if (shown == SettingsIndex.REMINDERS) {
                item {
                    Glass(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            ToggleRow(Lucide.Repeat, stringResource(R.string.set_row_bill_reminders), s.billReminders, { on ->
                                if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                viewModel.setBillReminders(on)
                            }, jumpKey = "Remind me before bills")
                            RowDivider()
                            ToggleRow(Lucide.Bell, stringResource(R.string.set_row_daily_reminder), s.reminderEnabled, { on ->
                                if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                viewModel.setReminder(on, s.reminderMinutes)
                            }, jumpKey = "Daily reminder")
                            if (s.reminderEnabled) {
                                RowDivider()
                                NavRow(Lucide.CalendarClock, stringResource(R.string.set_row_remind_at), Reminders.label(s.reminderMinutes, com.leftovers.app.util.LocalUse24Hour.current), jumpKey = "Remind me at") { showTime = true }
                            }
                            RowDivider()
                            ToggleRow(Lucide.Bell, stringResource(R.string.set_row_budget_alerts), s.budgetAlerts, viewModel::setBudgetAlerts, jumpKey = "Budget alerts")
                        }
                    }
                }
                }
                if (shown == SettingsIndex.DETECTION) {
                item {
                    Glass(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            // Before Android asks for SMS access: what is read, what is kept, and that none of it leaves the phone.
                            var smsDisclosure by rememberSaveable { mutableStateOf(false) }
                            ToggleRow(Lucide.Smartphone, stringResource(R.string.set_row_detect_sms), s.smsDetection, { on ->
                                when {
                                    !on -> viewModel.setSmsDetection(false)
                                    androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED -> viewModel.setSmsDetection(true)
                                    else -> smsDisclosure = true
                                }
                            }, jumpKey = "Detect bank SMS")
                            if (smsDisclosure) {
                                GlassAlertDialog(
                                    onDismissRequest = { smsDisclosure = false },
                                    title = { Text(stringResource(R.string.set_sms_dialog_title)) },
                                    text = {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(stringResource(R.string.set_sms_dialog_body1), color = c.textSecondary)
                                            Text(stringResource(R.string.set_sms_dialog_body2), color = c.textSecondary)
                                            Text(stringResource(R.string.set_sms_dialog_body3), color = c.textSecondary)
                                        }
                                    },
                                    confirmButton = {
                                        TextButton(onClick = { smsDisclosure = false; smsPermission.launch(Manifest.permission.RECEIVE_SMS) }) {
                                            Text(stringResource(R.string.common_continue), color = c.textPrimary)
                                        }
                                    },
                                    dismissButton = { TextButton(onClick = { smsDisclosure = false }) { Text(stringResource(R.string.common_not_now), color = c.textSecondary) } },
                                )
                            }
                            // With bank SMS read: small spending can go straight in, up to an amount of the user's choosing.
                            if (s.smsDetection) {
                                RowDivider()
                                ToggleRow(Lucide.Zap, stringResource(R.string.set_row_sms_auto_add), s.smsAutoAdd, viewModel::setSmsAutoAdd, jumpKey = "Add small payments automatically")
                                if (s.smsAutoAdd) {
                                    var editingMax by rememberSaveable { mutableStateOf(false) }
                                    RowDivider()
                                    NavRow(Lucide.Coins, stringResource(R.string.set_row_sms_up_to), money.format(s.smsAutoMaxMinor), jumpKey = "Up to") { editingMax = true }
                                    if (editingMax) {
                                        // Empty, with the amount now in its label: typing replaces it rather than adding to its front.
                                        var typed by rememberSaveable { mutableStateOf("") }
                                        val minor = com.leftovers.app.util.AmountInput.toMinor(typed) ?: 0L
                                        GlassAlertDialog(
                                            onDismissRequest = { editingMax = false },
                                            title = { Text(stringResource(R.string.set_sms_max_title)) },
                                            text = {
                                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                    Text(stringResource(R.string.set_sms_max_body), color = c.textSecondary)
                                                    MoneyField(typed, { typed = it }, label = stringResource(R.string.set_sms_max_label, money.format(s.smsAutoMaxMinor)))
                                                }
                                            },
                                            confirmButton = {
                                                TextButton(enabled = minor > 0, onClick = { viewModel.setSmsAutoMax(minor); editingMax = false }) {
                                                    Text(stringResource(R.string.common_save), color = if (minor > 0) c.textPrimary else c.textTertiary)
                                                }
                                            },
                                            dismissButton = { TextButton(onClick = { editingMax = false }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
                                        )
                                    }
                                }
                            }
                            RowDivider()
                            ToggleRow(Lucide.Bell, stringResource(R.string.set_row_detect_apps), s.appNotifications && notificationAccess, { on ->
                                viewModel.setAppNotifications(on)
                                if (on && !notificationAccess) {
                                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                        android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                                            .putExtra(android.provider.Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, com.leftovers.app.util.PaymentApps.component(context).flattenToString())
                                    } else {
                                        android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                    }
                                    runCatching { context.startActivity(intent) }
                                        .onFailure { runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
                                }
                            }, jumpKey = "Detect payment apps")
                            if (s.appNotifications && notificationAccess) {
                                RowDivider()
                                val apps by (context.applicationContext as com.leftovers.app.LeftoversApp).container.paymentApps.apps.collectAsStateWithLifecycle()
                                val reading = apps.count { it.read }
                                NavRow(
                                    Lucide.Smartphone,
                                    stringResource(R.string.set_row_payment_apps),
                                    stringResource(if (reading == 1) R.string.set_apps_count_one else R.string.set_apps_count_many, reading),
                                    jumpKey = "Payment apps",
                                ) { showPaymentApps = true }
                            }
                            RowDivider()
                            NavRow(Lucide.Mail, stringResource(R.string.set_row_detect_email), emailConnection?.address ?: stringResource(R.string.set_off), jumpKey = "Detect payments in email") { showEmail = true }
                            // Whatever reads payments, bank messages, payment apps or email, uses the keywords (#103).
                            if (s.smsDetection || s.appNotifications || emailConnection != null) {
                                RowDivider()
                                NavRow(
                                    Lucide.Tag,
                                    stringResource(R.string.set_row_detection_keywords),
                                    if (s.detectionKeywords.isEmpty()) stringResource(R.string.set_keywords_test)
                                    else stringResource(R.string.set_keywords_added, s.detectionKeywords.size),
                                    jumpKey = "Detection keywords",
                                ) { showKeywords = true }
                            }
                        }
                    }
                    if (s.appNotifications) {
                        Text(
                            if (notificationAccess) {
                                stringResource(R.string.set_detect_apps_note_on, com.leftovers.app.util.PaymentApps.names.values.joinToString(", "))
                            } else {
                                stringResource(R.string.set_detect_apps_note_off)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp),
                        )
                    }
                    if (s.smsDetection) {
                        Text(
                            if (s.smsAutoAdd) stringResource(R.string.set_detect_sms_note_auto, money.format(s.smsAutoMaxMinor))
                            else stringResource(R.string.set_detect_sms_note_manual),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textTertiary,
                            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp),
                        )
                    }
                }

                }
                if (shown == SettingsIndex.GENERAL) {
                item {
                    Glass(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
                            val currentLang = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                val lm = context.getSystemService(android.app.LocaleManager::class.java)
                                val locales = lm?.applicationLocales
                                if (locales == null || locales.isEmpty) "" else locales[0].language
                            } else {
                                locale.language
                            }
                            NavRow(
                                Lucide.Globe,
                                stringResource(R.string.settings_language_title),
                                when (currentLang) {
                                    "es" -> stringResource(R.string.settings_language_es)
                                    "en" -> stringResource(R.string.settings_language_en)
                                    else -> stringResource(R.string.settings_language_system)
                                },
                                jumpKey = "Language",
                            ) { showLanguage = true }
                            RowDivider()
                            val currencyDisplayName = money.currency.getDisplayName(locale).replaceFirstChar { it.titlecase(locale) }
                            NavRow(Lucide.Coins, stringResource(R.string.set_row_currency), "$currencyDisplayName (${money.symbol})", jumpKey = "Currency") { showCurrency = true }
                            RowDivider()
                            // Balances, totals and Safe to spend are rounded to whole units unless this is on (#88).
                            ToggleRow(Lucide.Banknote, stringResource(R.string.set_row_exact_amounts), s.exactAmounts, viewModel::setExactAmounts, jumpKey = "Show exact amounts")
                            RowDivider()
                            ToggleRow(Lucide.Split, stringResource(R.string.set_row_split_bill), s.splitsAsOneBill, viewModel::setSplitsAsOneBill, jumpKey = "Show a split bill as one entry")
                            RowDivider()
                            // A tap for every button, clicks as dials turn, a chime when saved; never with the ringer off.
                            ToggleRow(Lucide.Volume2, stringResource(R.string.set_row_sounds), s.sounds, viewModel::setSounds, detail = stringResource(R.string.set_row_sounds_detail), jumpKey = "Sounds")
                            androidx.compose.animation.AnimatedVisibility(s.sounds) {
                                val soundLevels = listOf(
                                    stringResource(R.string.set_sound_quiet),
                                    stringResource(R.string.set_sound_normal),
                                    stringResource(R.string.set_sound_loud),
                                )
                                com.leftovers.app.ui.components.ChoiceRail(
                                    listOf(0, 1, 2),
                                    s.soundLevel,
                                    { soundLevels[it] },
                                    { level ->
                                        viewModel.setSoundLevel(level)
                                        // A moment later, the save's chime at the new level, so the choice can be heard.
                                        com.leftovers.app.ui.components.Sounds.level = level
                                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                            com.leftovers.app.ui.components.Sounds.play(com.leftovers.app.ui.components.Sounds.Kind.CONFIRM)
                                        }, 220)
                                    },
                                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                                )
                            }
                            RowDivider()
                            ToggleRow(Lucide.Vibrate, stringResource(R.string.set_row_haptics), s.haptics, viewModel::setHaptics, detail = stringResource(R.string.set_row_haptics_detail), jumpKey = "Haptic feedback")
                            androidx.compose.animation.AnimatedVisibility(s.haptics) {
                                val view = androidx.compose.ui.platform.LocalView.current
                                val hapticLevels = listOf(
                                    stringResource(R.string.set_haptic_low),
                                    stringResource(R.string.set_haptic_medium),
                                    stringResource(R.string.set_haptic_high),
                                )
                                com.leftovers.app.ui.components.ChoiceRail(
                                    listOf(0, 1, 2),
                                    s.hapticLevel,
                                    { hapticLevels[it] },
                                    { level ->
                                        viewModel.setHapticLevel(level)
                                        // A moment later, a sample at the new strength, so the choice can be judged.
                                        com.leftovers.app.ui.components.Haptics.level = level
                                        view.postDelayed({
                                            com.leftovers.app.ui.components.Haptics.feel(view, android.view.HapticFeedbackConstants.CONTEXT_CLICK, com.leftovers.app.ui.components.Haptics.Feel.DOUBLE)
                                        }, 220)
                                    },
                                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                                )
                            }

                            RowDivider()
                            NavRow(Lucide.Tag, stringResource(R.string.set_row_categories), null, jumpKey = "Categories", onClick = onManageCategories)
                            RowDivider()
                            NavRow(Lucide.Wallet, stringResource(R.string.set_row_accounts), stringResource(R.string.set_row_accounts_value), jumpKey = "Accounts", onClick = onOpenAccounts)
                        }
                    }
                }

                }
                if (shown == SettingsIndex.DATA) {
                item {
                    Glass(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            NavRow(Lucide.Download, stringResource(R.string.set_row_backup), stringResource(R.string.set_row_backup_value), jumpKey = "Back up") {
                                createBackup.launch("leftovers-backup-${java.time.LocalDate.now()}.json")
                            }
                            RowDivider()
                            NavRow(Lucide.Repeat, stringResource(R.string.set_row_restore), stringResource(R.string.set_row_restore_value), jumpKey = "Restore") { openBackup.launch(arrayOf("application/json", "*/*")) }
                            RowDivider()
                            NavRow(Lucide.History, stringResource(R.string.set_row_deleted), if (deletedCount == 0) stringResource(R.string.common_none) else "$deletedCount", jumpKey = "Deleted entries", onClick = onOpenDeleted)
                            RowDivider()
                            ToggleRow(Lucide.CalendarClock, stringResource(R.string.set_row_auto_backup), s.autoBackupDir != null, { on ->
                                if (on) pickBackupFolder.launch(null) else viewModel.disableAutoBackup(context, s.autoBackupDir)
                            }, jumpKey = "Automatic backup")
                            if (s.autoBackupDir != null) {
                                val freqDaily = stringResource(R.string.set_freq_daily)
                                val freqWeekly = stringResource(R.string.set_freq_weekly)
                                val freqMonthly = stringResource(R.string.set_freq_monthly)
                                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SegmentedToggle(listOf(1, 7, 30), s.autoBackupDays, { if (it == 1) freqDaily else if (it == 7) freqWeekly else freqMonthly }, { viewModel.setAutoBackupDays(it) }, Modifier.fillMaxWidth())
                                    Text(stringResource(R.string.set_backup_files_keep), style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 6.dp))
                                    SegmentedToggle(listOf(1, 2, 3, 4, 5), s.autoBackupKeep, { it.toString() }, { viewModel.setAutoBackupKeep(it) }, Modifier.fillMaxWidth())
                                    // The last try failed: say why, until a backup works again.
                                    s.autoBackupError?.let { problem ->
                                        Text(stringResource(R.string.set_auto_backup_failed, problem), style = MaterialTheme.typography.bodySmall, color = c.negative, modifier = Modifier.padding(start = 6.dp))
                                    }
                                }
                            }
                            if (s.autoBackupDir != null) {
                                RowDivider()
                                NavRow(Lucide.Download, stringResource(R.string.set_row_backup_now), stringResource(R.string.set_row_backup_now_value), jumpKey = "Back up now") { viewModel.backUpNow(context) { toast(it) } }
                            }
                            RowDivider()
                            ToggleRow(Lucide.Camera, stringResource(R.string.set_row_backup_photos), s.backupPhotos, { viewModel.setBackupPhotos(it) }, jumpKey = "Include photos in backups")
                            RowDivider()
                            ToggleRow(Lucide.Lock, stringResource(R.string.set_row_backup_password), passwordSet, { on ->
                                if (on) setPassword = true else viewModel.setBackupPassword(null)
                            }, jumpKey = "Password-protect backups")
                            RowDivider()
                            NavRow(Lucide.ReceiptText, stringResource(R.string.set_row_export_csv), stringResource(R.string.set_row_export_csv_value), jumpKey = "Export to CSV") {
                                viewModel.export(context) { scope.launch { snackbar.showSnackbar(exportEmptyMsg) } }
                            }
                            RowDivider()
                            NavRow(Lucide.Download, stringResource(R.string.set_row_import), stringResource(R.string.set_row_import_value), jumpKey = "Import entries") {
                                openCsv.launch(
                                    arrayOf(
                                        "text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream",
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/pdf",
                                        "application/json", "application/zip",
                                    ),
                                )
                            }
                            // Files imported before, to take one back if it came in wrong.
                            val imports by viewModel.imports.collectAsStateWithLifecycle()
                            var removing by remember { mutableStateOf<com.leftovers.app.util.ImportBatches.Batch?>(null) }
                            imports.take(5).forEach { b ->
                                RowDivider()
                                val whenText = java.time.Instant.ofEpochMilli(b.from).atZone(java.time.ZoneId.systemDefault()).let {
                                    it.toLocalDate().friendlyLabel() + " · " + it.toLocalTime().format(java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT))
                                }
                                ListRow(
                                    stringResource(R.string.set_imported_when, whenText),
                                    subtitle = if (b.received > 0) {
                                        stringResource(R.string.set_imported_subtitle_both, b.count, money.format(b.spent), money.format(b.received))
                                    } else {
                                        stringResource(R.string.set_imported_subtitle_spent, b.count, money.format(b.spent))
                                    },
                                    leading = { IconTile(Lucide.History, c.textSecondary, size = 38.dp) },
                                    trailing = { Text(stringResource(R.string.common_remove), style = MaterialTheme.typography.labelLarge, color = c.negative) },
                                    onClick = { removing = b },
                                )
                            }
                            removing?.let { b ->
                                GlassAlertDialog(
                                    onDismissRequest = { removing = null },
                                    title = { Text(stringResource(R.string.set_remove_import_title)) },
                                    text = { Text(stringResource(R.string.set_remove_import_body, b.count), color = c.textSecondary) },
                                    confirmButton = {
                                        androidx.compose.material3.TextButton(onClick = {
                                            removing = null
                                            viewModel.removeImport(b) { n ->
                                                scope.launch {
                                                    snackbar.showSnackbar(resources.getString(if (n == 1) R.string.set_removed_entries_one else R.string.set_removed_entries_many, n))
                                                }
                                            }
                                        }) { Text(stringResource(R.string.common_remove), color = c.negative) }
                                    },
                                    dismissButton = { androidx.compose.material3.TextButton(onClick = { removing = null }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
                                )
                            }
                            RowDivider()
                            ListRow(
                                stringResource(R.string.set_row_delete_all),
                                leading = { IconTile(Lucide.Trash2, c.negative, size = 38.dp) },
                                onClick = { confirmWipe = true },
                            )
                            RowDivider()
                            ListRow(
                                stringResource(R.string.set_row_reset_app),
                                subtitle = stringResource(R.string.set_row_reset_app_subtitle),
                                leading = { IconTile(Lucide.RotateCcw, c.negative, size = 38.dp) },
                                onClick = { confirmReset = true },
                            )
                        }
                    }
                    if (s.autoBackupDir != null || passwordSet || s.backupPhotos) {
                        val every = when (s.autoBackupDays) {
                            1 -> stringResource(R.string.set_every_day)
                            30 -> stringResource(R.string.set_every_month)
                            else -> stringResource(R.string.set_every_week)
                        }
                        val kept = if (s.autoBackupKeep == 1) stringResource(R.string.set_keep_latest) else stringResource(R.string.set_keep_last_n, s.autoBackupKeep)
                        val autoNote = if (s.autoBackupDir == null) null else {
                            val base = stringResource(R.string.set_auto_backup_note, every, kept)
                            if (s.autoBackupLast > 0) {
                                val at = java.time.Instant.ofEpochMilli(s.autoBackupLast).atZone(java.time.ZoneId.systemDefault())
                                val formattedTime = at.toLocalTime().format(java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT))
                                base + " " + stringResource(R.string.set_auto_backup_last, at.toLocalDate().friendlyLabel(), formattedTime)
                            } else {
                                base
                            }
                        }
                        Text(
                            listOfNotNull(
                                autoNote,
                                if (s.backupPhotos) stringResource(R.string.set_backup_photos_note) else null,
                                if (passwordSet) stringResource(R.string.set_backup_password_note) else null,
                            ).joinToString(" "),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textTertiary,
                            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp),
                        )
                    }
                }

                }
                if (shown == SettingsIndex.SYNC) {
                item {
                    Glass(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            val syncOn = s.syncDir != null || s.syncServer != null
                            ToggleRow(Lucide.Smartphone, stringResource(R.string.set_row_sync), syncOn, { on ->
                                if (on) chooseSync = true else viewModel.disableSync(context, s.syncDir)
                            }, jumpKey = "Sync between devices")
                            if (syncOn) {
                                RowDivider()
                                NavRow(
                                    if (s.syncServer != null) Lucide.Globe else Lucide.Folder,
                                    if (s.syncServer != null) stringResource(R.string.set_sync_server) else stringResource(R.string.set_sync_folder),
                                    s.syncServer?.removePrefix("https://")?.substringBefore('/') ?: stringResource(R.string.set_sync_chosen_folder),
                                ) { chooseSync = true }
                                RowDivider()
                                NavRow(
                                    Lucide.Repeat,
                                    stringResource(R.string.set_row_sync_now),
                                    if (s.syncLast > 0) {
                                        val at = java.time.Instant.ofEpochMilli(s.syncLast).atZone(java.time.ZoneId.systemDefault())
                                        "${at.toLocalDate().friendlyLabel()}, ${at.toLocalTime().format(java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT))}"
                                    } else stringResource(R.string.set_sync_not_yet),
                                    jumpKey = "Sync now",
                                ) { viewModel.syncNow(context) { toast(it) } }
                            }
                        }
                    }
                    Text(
                        if (s.syncDir == null && s.syncServer == null) {
                            stringResource(R.string.set_sync_note_off)
                        } else {
                            stringResource(R.string.set_sync_note_on) + " " +
                                if (passwordSet) stringResource(R.string.set_sync_note_encrypted)
                                else stringResource(R.string.set_sync_note_unencrypted)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textTertiary,
                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp),
                    )
                }

                }
                if (shown == SettingsIndex.ABOUT) {
                item {
                    val uriHandler = LocalUriHandler.current
                    Glass(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            // Opens GitHub's issue forms (bug report or feature request) in the browser.
                            NavRow(Lucide.MessageCircle, stringResource(R.string.set_row_report_bug), "GitHub", jumpKey = "Report a problem or suggest an idea") {
                                uriHandler.openUri("https://github.com/saisaharsh3/Leftovers/issues/new/choose")
                            }
                            RowDivider()
                            // Off unless turned on: F-Droid and Obtainium already update the app.
                            ToggleRow(Lucide.Bell, stringResource(R.string.set_row_update_notify), s.updateCheck, { on ->
                                viewModel.setUpdateCheck(on)
                                if (on && android.os.Build.VERSION.SDK_INT >= 33) notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            }, jumpKey = "Tell me about new versions")
                            RowDivider()
                            NavRow(Lucide.Download, stringResource(R.string.set_row_check_update), null, jumpKey = "Check for a new version") { viewModel.checkForUpdate(context) { toast(it) } }
                        }
                    }
                }
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Lucide.Lock, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
                        val where = if (s.syncDir != null || s.syncServer != null) stringResource(R.string.set_about_stored_devices) else stringResource(R.string.set_about_stored_device)
                        Text(stringResource(R.string.set_about_footer, where, version), style = MaterialTheme.typography.bodySmall, color = c.textTertiary, textAlign = TextAlign.Center)
                    }
                }
                item {
                    val uriHandler = LocalUriHandler.current
                    Text(
                        stringResource(R.string.set_about_made_by),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textTertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clickable { uriHandler.openUri("https://github.com/saisaharsh3") }
                            .padding(vertical = 8.dp),
                    )
                }
                }
            }
        }

        if (showAssistant) AssistantSetupSheet(onDismiss = { showAssistant = false })
        if (showEmail) EmailSetupSheet(onDismiss = { showEmail = false })
        if (showKeywords) DetectionSheet(s.detectionKeywords, viewModel::setDetectionKeywords, onDismiss = { showKeywords = false })

        if (showLanguage) {
            LanguagePickerSheet(
                context = context,
                onDismiss = { showLanguage = false },
            )
        }

        if (showCurrency) {
            CurrencyPickerSheet(
                selected = s.currencyCode,
                onDismiss = { showCurrency = false },
                onSelect = {
                    viewModel.setCurrency(it)
                    showCurrency = false
                },
            )
        }

        pendingRestore?.let { uri ->
            GlassAlertDialog(
                onDismissRequest = { pendingRestore = null },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(30.dp),
                title = { Text(stringResource(R.string.set_restore_dialog_title)) },
                text = {
                    fun restore(keep: Boolean) {
                        pendingRestore = null
                        restoreKeeps = keep
                        viewModel.restoreFrom(
                            context,
                            uri,
                            keep = keep,
                            onNeedPassword = { wrong -> lockedRestore = uri to wrong },
                            // Not a backup, but maybe a statement or another app's export: offer its entries instead.
                            onNotBackup = {
                                viewModel.readCsv(context, uri, onNeedPassword = { wrong -> lockedPdf = uri to wrong }) { message ->
                                    toast(resources.getString(R.string.set_err_not_backup, message))
                                }
                            },
                        ) { toast(it) }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            stringResource(R.string.set_restore_dialog_body),
                            color = c.textSecondary,
                        )
                        PrimaryButton(stringResource(R.string.set_restore_keep_and_add), { restore(keep = true) }, Modifier.fillMaxWidth())
                        SecondaryButton(stringResource(R.string.set_restore_replace_all), { restore(keep = false) }, Modifier.fillMaxWidth())
                        Text(
                            stringResource(R.string.set_restore_replace_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textTertiary,
                        )
                    }
                },
                confirmButton = {},
                dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
            )
        }

        lockedPdf?.let { (uri, wrong) ->
            var typed by remember(uri, wrong) { mutableStateOf("") }
            GlassAlertDialog(
                onDismissRequest = { lockedPdf = null },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(30.dp),
                title = { Text(stringResource(R.string.set_pdf_password_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.set_pdf_password_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary,
                        )
                        GlassTextField(typed, { typed = it }, placeholder = stringResource(R.string.set_password_placeholder), password = true)
                        if (wrong) Text(stringResource(R.string.set_password_wrong), style = MaterialTheme.typography.bodySmall, color = c.negative)
                    }
                },
                confirmButton = {
                    TextButton(enabled = typed.isNotEmpty(), onClick = {
                        lockedPdf = null
                        viewModel.readCsv(context, uri, typed, onNeedPassword = { w -> lockedPdf = uri to w }) { toast(it) }
                    }) { Text(stringResource(R.string.set_open), color = c.textPrimary) }
                },
                dismissButton = { TextButton(onClick = { lockedPdf = null }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
            )
        }

        lockedRestore?.let { (uri, wrong) ->
            var typed by remember(uri, wrong) { mutableStateOf("") }
            GlassAlertDialog(
                onDismissRequest = { lockedRestore = null },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(30.dp),
                title = { Text(stringResource(R.string.set_backup_locked_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassTextField(typed, { typed = it }, placeholder = stringResource(R.string.set_password_placeholder), password = true)
                        if (wrong) Text(stringResource(R.string.set_password_wrong), style = MaterialTheme.typography.bodySmall, color = c.negative)
                    }
                },
                confirmButton = {
                    TextButton(enabled = typed.isNotEmpty(), onClick = {
                        lockedRestore = null
                        viewModel.restoreFrom(context, uri, typed, keep = restoreKeeps, onNeedPassword = { w -> lockedRestore = uri to w }) { toast(it) }
                    }) { Text(stringResource(R.string.set_row_restore), color = c.textPrimary) }
                },
                dismissButton = { TextButton(onClick = { lockedRestore = null }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
            )
        }

        if (chooseSync) {
            GlassAlertDialog(
                onDismissRequest = { chooseSync = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(30.dp),
                title = { Text(stringResource(R.string.set_sync_through_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ListRow(stringResource(R.string.set_sync_opt_folder), subtitle = stringResource(R.string.set_sync_opt_folder_sub), leading = { IconTile(Lucide.Folder, c.textPrimary, size = 38.dp) }) {
                            chooseSync = false
                            pickSyncFolder.launch(null)
                        }
                        ListRow(stringResource(R.string.set_sync_opt_webdav), subtitle = stringResource(R.string.set_sync_opt_webdav_sub), leading = { IconTile(Lucide.Globe, c.textPrimary, size = 38.dp) }) {
                            chooseSync = false
                            syncServerForm = true
                        }
                    }
                },
                confirmButton = {},
                dismissButton = { TextButton(onClick = { chooseSync = false }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
            )
        }

        if (syncServerForm) {
            var url by rememberSaveable { mutableStateOf(s.syncServer ?: "https://") }
            var user by rememberSaveable { mutableStateOf(s.syncUser.orEmpty()) }
            var pass by remember { mutableStateOf("") }
            var busy by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf<String?>(null) }
            val ok = url.length > "https://".length && user.isNotBlank() && pass.isNotEmpty() && !busy
            GlassSheet({ if (!busy) syncServerForm = false }) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(stringResource(R.string.set_webdav_title), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                    GlassTextField(url, { url = it.trim(); error = null }, placeholder = "https://", label = stringResource(R.string.set_webdav_folder_label), keyboardType = KeyboardType.Uri)
                    Text(
                        stringResource(R.string.set_webdav_nextcloud_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textTertiary,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                    GlassTextField(user, { user = it.trim(); error = null }, placeholder = stringResource(R.string.set_webdav_user_placeholder), label = stringResource(R.string.set_webdav_user_label), keyboardType = KeyboardType.Email)
                    GlassTextField(pass, { pass = it; error = null }, placeholder = stringResource(R.string.set_password_placeholder), label = stringResource(R.string.set_password_placeholder), password = true)
                    Text(
                        stringResource(R.string.set_webdav_app_pass_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textTertiary,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                    error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.negative, modifier = Modifier.padding(start = 6.dp)) }
                    PrimaryButton(
                        if (busy) stringResource(R.string.set_webdav_connecting) else stringResource(R.string.set_webdav_connect),
                        {
                            busy = true
                            viewModel.enableServerSync(context, url, user.trim(), pass) { problem ->
                                busy = false
                                if (problem == null) syncServerForm = false else error = problem
                            }
                        },
                        Modifier.fillMaxWidth(),
                        enabled = ok,
                    )
                }
            }
        }

        if (setPassword) {
            var first by remember { mutableStateOf("") }
            var second by remember { mutableStateOf("") }
            val ok = first.length >= 6 && first == second
            GlassAlertDialog(
                onDismissRequest = { setPassword = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(30.dp),
                title = { Text(stringResource(R.string.set_backup_pass_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            stringResource(R.string.set_backup_pass_body),
                            color = c.textSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        GlassTextField(first, { first = it }, placeholder = stringResource(R.string.set_backup_pass_min), password = true)
                        GlassTextField(second, { second = it }, placeholder = stringResource(R.string.set_backup_pass_again), password = true)
                        if (second.isNotEmpty() && first != second) Text(stringResource(R.string.set_backup_pass_mismatch), style = MaterialTheme.typography.bodySmall, color = c.negative)
                    }
                },
                confirmButton = {
                    TextButton(enabled = ok, onClick = {
                        viewModel.setBackupPassword(first)
                        setPassword = false
                        toast(backupPassEnabledMsg)
                    }) { Text(stringResource(R.string.set_turn_on), color = if (ok) c.textPrimary else c.textTertiary) }
                },
                dismissButton = { TextButton(onClick = { setPassword = false }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
            )
        }

        if (showTime) {
            val state = rememberTimePickerState(s.reminderMinutes / 60, s.reminderMinutes % 60, is24Hour = com.leftovers.app.util.LocalUse24Hour.current)
            GlassAlertDialog(
                onDismissRequest = { showTime = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(30.dp),
                title = { Text(stringResource(R.string.set_row_remind_at)) },
                text = { TimePicker(state) },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.setReminder(true, state.hour * 60 + state.minute)
                        showTime = false
                    }) { Text(stringResource(R.string.common_done), color = c.textPrimary) }
                },
                dismissButton = { TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
            )
        }

        if (confirmReset) {
            var typed by remember { mutableStateOf("") }
            GlassAlertDialog(
                onDismissRequest = { confirmReset = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(30.dp),
                title = { Text(stringResource(R.string.set_reset_dialog_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            stringResource(R.string.set_reset_dialog_body),
                            color = c.textSecondary,
                        )
                        GlassTextField(typed, { typed = it.take(10) }, placeholder = stringResource(R.string.set_reset_type_placeholder))
                    }
                },
                confirmButton = {
                    val ok = typed.trim().equals("RESET", ignoreCase = true)
                    TextButton(enabled = ok, onClick = {
                        confirmReset = false
                        viewModel.resetApp()
                    }) { Text(stringResource(R.string.common_reset), color = if (ok) c.negative else c.textTertiary) }
                },
                dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
            )
        }

        viewModel.csvPreview?.let { preview ->
            val adding = preview.toAdd.size
            GlassAlertDialog(
                onDismissRequest = viewModel::cancelCsvImport,
                title = {
                    Text(
                        when {
                            adding == 1 -> stringResource(R.string.set_import_title_one, adding)
                            adding > 1 -> stringResource(R.string.set_import_title_many, adding)
                            else -> stringResource(R.string.set_import_title_none)
                        },
                    )
                },
                text = {
                    val datePart = if (adding > 0) {
                        val days = preview.toAdd.map { it.epochDay }
                        val from = java.time.LocalDate.ofEpochDay(days.min()).friendlyLabel()
                        val to = java.time.LocalDate.ofEpochDay(days.max()).friendlyLabel()
                        if (from == to) stringResource(R.string.set_import_from_single, from)
                        else stringResource(R.string.set_import_from_range, from, to)
                    } else null
                    val totalPart = if (adding > 0) {
                        val spent = preview.toAdd.filter { it.type == com.leftovers.app.data.TxType.EXPENSE }.sumOf { it.amountMinor }
                        val earned = preview.toAdd.filter { it.type == com.leftovers.app.data.TxType.INCOME }.sumOf { it.amountMinor }
                        val spentStr = if (spent > 0) stringResource(R.string.set_import_spent, money.format(spent)) else null
                        val earnedStr = if (earned > 0) stringResource(R.string.set_import_income, money.format(earned)) else null
                        when {
                            spentStr != null && earnedStr != null -> stringResource(R.string.set_import_total_both, spentStr, earnedStr)
                            spentStr != null -> stringResource(R.string.set_import_total_one, spentStr)
                            earnedStr != null -> stringResource(R.string.set_import_total_one, earnedStr)
                            else -> null
                        }
                    } else null
                    val dupsPart = if (preview.duplicates > 0) {
                        stringResource(if (preview.duplicates == 1) R.string.set_import_dups_one else R.string.set_import_dups_many, preview.duplicates)
                    } else null
                    val noCatPart = if (preview.noCategory > 0) {
                        when {
                            preview.noCategory == 1 -> stringResource(R.string.set_import_nocat_one)
                            preview.noCategory == adding -> stringResource(R.string.set_import_nocat_all)
                            else -> stringResource(R.string.set_import_nocat_some, preview.noCategory)
                        }
                    } else null
                    val newCatsPart = preview.newCategories.takeIf { it.isNotEmpty() }?.let { list ->
                        val names = list.map { it.second }
                        val shownNames = if (names.size > 4) {
                            stringResource(R.string.set_import_newcats_more, names.take(3).joinToString(", "), names.size - 3)
                        } else if (names.size == 1) {
                            names.first()
                        } else {
                            stringResource(R.string.set_import_and, names.dropLast(1).joinToString(", "), names.last())
                        }
                        if (names.size == 1) stringResource(R.string.set_import_newcats_one, shownNames)
                        else stringResource(R.string.set_import_newcats_many, names.size, shownNames)
                    }
                    val unreadablePart = if (preview.unreadable > 0) {
                        stringResource(if (preview.unreadable == 1) R.string.set_import_unreadable_one else R.string.set_import_unreadable_many, preview.unreadable)
                    } else null
                    val transfersPart = if (preview.transfers > 0) {
                        stringResource(if (preview.transfers == 1) R.string.set_import_transfers_one else R.string.set_import_transfers_many, preview.transfers)
                    } else null
                    Text(listOfNotNull(datePart, totalPart, dupsPart, noCatPart, newCatsPart, unreadablePart, transfersPart).joinToString(" "))
                },
                confirmButton = {
                    if (adding > 0) {
                        TextButton(onClick = {
                            viewModel.confirmCsvImport { n, at ->
                                scope.launch {
                                    val importedMsg = resources.getString(if (n == 1) R.string.set_imported_one else R.string.set_imported_many, n)
                                    val r = snackbar.showSnackbar(importedMsg, actionLabel = undoLabel, duration = androidx.compose.material3.SnackbarDuration.Long)
                                    // Undo: the import's entries go to Deleted entries, like removing it from the list.
                                    if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                        viewModel.removeImport(com.leftovers.app.util.ImportBatches.Batch(at, at, n, 0, 0)) { m ->
                                            scope.launch {
                                                snackbar.showSnackbar(resources.getString(if (m == 1) R.string.set_removed_entries_one else R.string.set_removed_entries_many, m))
                                            }
                                        }
                                    }
                                }
                            }
                        }) { Text(stringResource(R.string.set_import_action), color = c.textPrimary) }
                    } else {
                        TextButton(onClick = viewModel::cancelCsvImport) { Text(stringResource(R.string.common_ok), color = c.textPrimary) }
                    }
                },
                dismissButton = if (adding > 0) {
                    { TextButton(onClick = viewModel::cancelCsvImport) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } }
                } else null,
            )
        }

        if (confirmWipe) {
            GlassAlertDialog(
                onDismissRequest = { confirmWipe = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(30.dp),
                title = { Text(stringResource(R.string.set_wipe_title)) },
                text = { Text(stringResource(R.string.set_wipe_body), color = c.textSecondary) },
                confirmButton = {
                    TextButton(onClick = {
                        confirmWipe = false
                        viewModel.deleteAll { scope.launch { snackbar.showSnackbar(wipeDoneMsg) } }
                    }) { Text(stringResource(R.string.common_delete), color = c.negative) }
                },
                dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
            )
        }
    }
}

@Composable
private fun appSizeLabel(size: com.leftovers.app.data.AppSize): String = when (size) {
    com.leftovers.app.data.AppSize.SMALL -> stringResource(R.string.set_size_small)
    com.leftovers.app.data.AppSize.MEDIUM -> stringResource(R.string.set_size_standard)
    com.leftovers.app.data.AppSize.LARGE -> stringResource(R.string.set_size_large)
}

@Composable
private fun NavRow(icon: ImageVector, title: String, value: String?, jumpKey: String = title, onClick: () -> Unit) {
    val c = LocalAppColors.current
    ListRow(
        title,
        modifier = Modifier.jumpTarget(jumpKey, title),
        leading = { IconTile(icon, c.textPrimary, size = 38.dp) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (value != null) {
                    // Capped, so a long value shortens itself and the row's title always shows in full.
                    Text(value, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 150.dp).padding(end = 6.dp))
                }
                Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
            }
        },
        onClick = onClick,
    )
}

/** The search at the top of Settings: a magnifier, the words, and a clear button once something's typed. */
@Composable
private fun SettingsSearch(query: String, onChange: (String) -> Unit, onSearch: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Glass(modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.padding(start = 16.dp, end = 6.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.Search, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text(stringResource(R.string.set_search_placeholder), style = MaterialTheme.typography.bodyLarge, color = c.textTertiary)
                androidx.compose.foundation.text.BasicTextField(
                    value = query,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.textPrimary),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { onSearch() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            androidx.compose.animation.AnimatedVisibility(
                query.isNotEmpty(),
                enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.6f),
                exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.6f),
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .clickable { onChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Lucide.X, contentDescription = stringResource(R.string.common_clear), tint = c.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** A category on Settings' main page (or a search result): its name, with what's in it underneath, like a phone's. */
@Composable
private fun PageRow(icon: ImageVector, title: String, summary: String, tint: Color, onClick: () -> Unit) {
    val c = LocalAppColors.current
    ListRow(
        title,
        subtitle = summary,
        leading = { IconTile(icon, tint, size = 38.dp) },
        trailing = { Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(18.dp)) },
        onClick = onClick,
    )
}

@Composable
private fun ToggleRow(icon: ImageVector, title: String, checked: Boolean, onChange: (Boolean) -> Unit, inset: Boolean = true, detail: String? = null, jumpKey: String = title) {
    val c = LocalAppColors.current
    val flip = toggleHaptic(onChange)
    ListRow(
        title,
        subtitle = detail,
        subtitleLines = 4,
        modifier = (if (inset) Modifier else Modifier.padding(horizontal = (0).dp)).jumpTarget(jumpKey, title),
        leading = { IconTile(icon, c.textPrimary, size = 38.dp) },
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = flip,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = c.accent,
                    checkedThumbColor = c.onAccent,
                    uncheckedTrackColor = c.glass,
                    uncheckedBorderColor = c.borderTop,
                    uncheckedThumbColor = c.textSecondary,
                ),
            )
        },
        onClick = { flip(!checked) },
    )
}

private fun canLock(context: Context): Boolean {
    val manager = BiometricManager.from(context)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS
    } else {
        context.getSystemService(android.app.KeyguardManager::class.java).isDeviceSecure
    }
}

@Composable
private fun lockAfterLabel(seconds: Int): String = when (seconds) {
    0 -> stringResource(R.string.set_lock_after_immediately)
    30 -> stringResource(R.string.set_lock_after_30s)
    else -> stringResource(R.string.set_lock_after_min, seconds / 60)
}

/** How app lock unlocks (the phone's lock, an app PIN or a password) and how soon it locks after leaving. */
@Composable
private fun LockOptionsSheet(
    kind: com.leftovers.app.util.AppPasscode.Kind?,
    phoneLock: Boolean,
    lockAfter: Int,
    fingerprint: Boolean,
    onSaveCode: (String, com.leftovers.app.util.AppPasscode.Kind) -> Unit,
    onUsePhoneLock: () -> Unit,
    onLockAfter: (Int) -> Unit,
    onFingerprint: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    // null is the phone's lock; it can't be picked when the phone has none.
    var method by rememberSaveable { mutableStateOf(kind?.name ?: if (phoneLock) "PHONE" else com.leftovers.app.util.AppPasscode.Kind.PIN.name) }
    var first by rememberSaveable { mutableStateOf("") }
    var again by rememberSaveable { mutableStateOf("") }
    val choosing = method != "PHONE" && method != kind?.name
    val pin = method == com.leftovers.app.util.AppPasscode.Kind.PIN.name
    val hasBiometric = androidx.biometric.BiometricManager.from(context)
        .canAuthenticate(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK) == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
    val phoneLockLabel = stringResource(R.string.set_lock_method_phone)
    val appPinLabel = stringResource(R.string.set_lock_method_pin)
    val passwordLabel = stringResource(R.string.set_lock_method_password)
    val after0Label = stringResource(R.string.set_lock_after_immediately)
    val after30Label = stringResource(R.string.set_lock_after_30s)
    val after5mLabel = stringResource(R.string.set_lock_after_min, 5)
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.set_row_lock_options), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            com.leftovers.app.ui.components.FormLabel(stringResource(R.string.set_lock_unlock_with))
            SegmentedToggle(
                options = listOfNotNull("PHONE".takeIf { phoneLock }, "PIN", "PASSWORD"),
                selected = method,
                label = { when (it) { "PHONE" -> phoneLockLabel; "PIN" -> appPinLabel; else -> passwordLabel } },
                onSelect = { next ->
                    method = next
                    first = ""
                    again = ""
                    if (next == "PHONE" && kind != null) onUsePhoneLock()
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                when (method) {
                    "PHONE" -> stringResource(R.string.set_lock_desc_phone)
                    "PIN" -> stringResource(
                        if (phoneLock) R.string.set_lock_desc_pin else R.string.set_lock_desc_pin_no_phone,
                        com.leftovers.app.util.AppPasscode.MIN_PIN,
                        com.leftovers.app.util.AppPasscode.MAX_PIN,
                    )
                    else -> stringResource(
                        if (phoneLock) R.string.set_lock_desc_password else R.string.set_lock_desc_password_no_phone,
                        com.leftovers.app.util.AppPasscode.MIN_PASSWORD,
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            if (method != "PHONE") {
                if (choosing || kind == null) {
                    val valid = if (pin) first.length in com.leftovers.app.util.AppPasscode.MIN_PIN..com.leftovers.app.util.AppPasscode.MAX_PIN else first.length >= com.leftovers.app.util.AppPasscode.MIN_PASSWORD
                    GlassTextField(
                        first,
                        { first = if (pin) it.filter(Char::isDigit).take(com.leftovers.app.util.AppPasscode.MAX_PIN) else it.take(64) },
                        placeholder = stringResource(if (pin) R.string.set_lock_new_pin else R.string.set_lock_new_password),
                        keyboardType = if (pin) KeyboardType.NumberPassword else KeyboardType.Text,
                        password = true,
                    )
                    GlassTextField(
                        again,
                        { again = if (pin) it.filter(Char::isDigit).take(com.leftovers.app.util.AppPasscode.MAX_PIN) else it.take(64) },
                        placeholder = stringResource(if (pin) R.string.set_lock_repeat_pin else R.string.set_lock_repeat_password),
                        keyboardType = if (pin) KeyboardType.NumberPassword else KeyboardType.Text,
                        password = true,
                    )
                    if (again.isNotEmpty() && again != first) {
                        Text(stringResource(R.string.set_lock_mismatch), style = MaterialTheme.typography.bodySmall, color = c.negative, modifier = Modifier.padding(start = 4.dp))
                    }
                    PrimaryButton(
                        stringResource(if (pin) R.string.set_lock_save_pin else R.string.set_lock_save_password),
                        {
                            onSaveCode(first, if (pin) com.leftovers.app.util.AppPasscode.Kind.PIN else com.leftovers.app.util.AppPasscode.Kind.PASSWORD)
                            onDismiss()
                        },
                        Modifier.fillMaxWidth(),
                        enabled = valid && first == again,
                    )
                } else {
                    SecondaryButton(stringResource(if (pin) R.string.set_lock_change_pin else R.string.set_lock_change_password), {
                        method = ""
                        method = if (pin) "PIN" else "PASSWORD"
                        first = " "
                        first = ""
                    }, Modifier.fillMaxWidth())
                }
                if (hasBiometric && kind != null && !choosing) {
                    Glass(Modifier.fillMaxWidth()) {
                        ToggleRow(Lucide.Lock, stringResource(R.string.set_lock_also_biometric), fingerprint, onFingerprint)
                    }
                }
            }
            Text(stringResource(R.string.set_lock_after_label), style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            SegmentedToggle(
                options = listOf(0, 30, 300),
                selected = if (lockAfter in listOf(0, 30, 300)) lockAfter else 0,
                label = { when (it) { 0 -> after0Label; 30 -> after30Label; else -> after5mLabel } },
                onSelect = onLockAfter,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(R.string.set_lock_after_note),
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
        }
    }
}

/**
 * Which apps' notifications are read for payments: the built-in payment apps, and any app that has sent a
 * notification recently (a bank's own app, say). Each can put its payments in a chosen account.
 */
@Composable
private fun PaymentAppsSheet(onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    val container = (LocalContext.current.applicationContext as com.leftovers.app.LeftoversApp).container
    val apps by container.paymentApps.apps.collectAsStateWithLifecycle()
    val accounts by container.accounts.accounts.collectAsStateWithLifecycle(emptyList())
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.set_row_payment_apps), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            Text(
                stringResource(R.string.set_payment_apps_intro),
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            Glass(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    apps.forEachIndexed { i, app ->
                        if (i > 0) RowDivider()
                        var choosing by remember { mutableStateOf(false) }
                        val account = accounts.firstOrNull { it.id == app.accountId }
                        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(app.name, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                if (app.read && accounts.size > 1) {
                                    Box {
                                        Row(
                                            Modifier.padding(top = 2.dp).pressable({ choosing = true }, pressedScale = 0.96f),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                account?.let { stringResource(R.string.set_payment_apps_goes_to, it.name) } ?: stringResource(R.string.set_payment_apps_from_msg),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = c.accent,
                                            )
                                            Icon(Lucide.ChevronDown, contentDescription = stringResource(R.string.set_payment_apps_choose_cd), tint = c.accent, modifier = Modifier.size(14.dp))
                                        }
                                        androidx.compose.material3.DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                                            androidx.compose.material3.DropdownMenuItem(
                                                text = { Text(stringResource(R.string.set_payment_apps_from_msg)) },
                                                onClick = { container.paymentApps.setAccount(app.pkg, null); choosing = false },
                                            )
                                            accounts.forEach { a ->
                                                androidx.compose.material3.DropdownMenuItem(
                                                    text = { Text(a.name) },
                                                    onClick = { container.paymentApps.setAccount(app.pkg, a.id); choosing = false },
                                                )
                                            }
                                        }
                                    }
                                } else if (!app.read && app.pkg !in com.leftovers.app.util.PaymentApps.names) {
                                    Text(stringResource(R.string.set_payment_apps_recent), style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
                                }
                            }
                            // An app that isn't read can be taken off the list (#17).
                            if (!app.read) {
                                androidx.compose.material3.IconButton(onClick = { container.paymentApps.hide(app.pkg) }) {
                                    Icon(Lucide.X, contentDescription = stringResource(R.string.set_payment_apps_hide_cd, app.name), tint = c.textTertiary, modifier = Modifier.size(18.dp))
                                }
                            }
                            Switch(
                                checked = app.read,
                                onCheckedChange = toggleHaptic({ container.paymentApps.setRead(app.pkg, it) }),
                                colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent),
                            )
                        }
                    }
                }
            }
            val hiddenCount by container.paymentApps.hiddenCount.collectAsStateWithLifecycle()
            if (hiddenCount > 0) {
                Text(
                    stringResource(if (hiddenCount == 1) R.string.set_payment_apps_show_hidden_one else R.string.set_payment_apps_show_hidden_many, hiddenCount),
                    style = MaterialTheme.typography.labelLarge,
                    color = c.accent,
                    modifier = Modifier.pressable({ container.paymentApps.showHidden() }).padding(vertical = 4.dp, horizontal = 6.dp),
                )
            }
            Text(
                stringResource(R.string.set_payment_apps_footnote),
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
        }
    }
}

/** One thing liquid glass costs, as a line with its icon. */
@Composable
private fun LiquidCost(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    val c = LocalAppColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
    }
}

/** Where Help asked Settings to open, by the titles in its path ("Settings → Backup & data → Import entries"). */
object SettingsJump {
    var section by mutableStateOf<String?>(null)
    var row by mutableStateOf<String?>(null)
    /** Where the asked-for row is on the screen, once drawn. */
    var rowTop by mutableStateOf<Float?>(null)
    /** The row lit up for a moment after arriving. */
    var flash by mutableStateOf<String?>(null)

    fun open(where: String) {
        val parts = where.split(" → ")
        section = parts.getOrNull(1) ?: "bottom"
        row = parts.getOrNull(2)
        rowTop = null
    }
}

/** A row Help can point at: reports where it is when asked for, and glows briefly once there. */
@Composable
private fun Modifier.jumpTarget(key: String, displayTitle: String = key): Modifier {
    val c = LocalAppColors.current
    val matchesFlash = SettingsJump.flash == key || SettingsJump.flash == displayTitle
    val matchesRow = SettingsJump.row == key || SettingsJump.row == displayTitle
    val glow by androidx.compose.animation.animateColorAsState(
        if (matchesFlash) c.accent.copy(alpha = 0.2f) else Color.Transparent,
        androidx.compose.animation.core.tween(450),
        label = "jumpGlow",
    )
    return this
        .then(if (matchesRow) Modifier.onGloballyPositioned { SettingsJump.rowTop = it.positionInRoot().y } else Modifier)
        .background(glow, RoundedCornerShape(16.dp))
}

/**
 * Display size: Large, Standard or Small, as on the phone's own settings. The app is drawn at the new size straight
 * away, this sheet and its preview too, so what's picked is what's seen.
 */
@Composable
private fun DisplaySizeSheet(current: com.leftovers.app.data.AppSize, onPick: (com.leftovers.app.data.AppSize) -> Unit, onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    val money = com.leftovers.app.util.LocalMoney.current
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.set_row_display_size), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            // A bit of Home, as it looks at this size.
            Glass(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.home_safe_to_spend), style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    Text(money.format(1_250_00), style = MaterialTheme.typography.displaySmall, color = c.textPrimary)
                    com.leftovers.app.ui.components.ProgressLine(0.35f)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        com.leftovers.app.ui.components.IconTile(Lucide.Coffee, c.textSecondary, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.set_size_preview_coffee), style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                            Text(stringResource(R.string.common_today), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                        Text(money.format(180_00), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                    }
                }
            }
            Glass(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    // Largest first, as on the phone.
                    listOf(com.leftovers.app.data.AppSize.LARGE, com.leftovers.app.data.AppSize.MEDIUM, com.leftovers.app.data.AppSize.SMALL).forEachIndexed { i, size ->
                        if (i > 0) RowDivider(inset = 16.dp)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .pressable({ onPick(size) }, pressedScale = 0.985f)
                                .padding(start = 18.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(appSizeLabel(size), style = MaterialTheme.typography.bodyLarge, color = c.textPrimary, modifier = Modifier.weight(1f))
                            androidx.compose.material3.RadioButton(
                                selected = size == current,
                                onClick = { onPick(size) },
                                colors = androidx.compose.material3.RadioButtonDefaults.colors(selectedColor = c.accent, unselectedColor = c.textTertiary),
                            )
                        }
                    }
                }
            }
            Text(
                stringResource(R.string.set_size_explanation),
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

@Composable
private fun LanguagePickerSheet(context: Context, onDismiss: () -> Unit) {
    val fallbackLang = androidx.compose.ui.platform.LocalLocale.current.platformLocale.language
    val currentTag = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        val lm = context.getSystemService(android.app.LocaleManager::class.java)
        val locales = lm?.applicationLocales
        if (locales == null || locales.isEmpty) "" else locales[0].language
    } else {
        fallbackLang
    }

    val systemLabel = stringResource(R.string.settings_language_system)
    val enLabel = stringResource(R.string.settings_language_en)
    val esLabel = stringResource(R.string.settings_language_es)
    val labels = listOf(systemLabel, enLabel, esLabel)

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(30.dp),
        title = { Text(stringResource(R.string.settings_language_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.settings_language_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalAppColors.current.textSecondary,
                )
                com.leftovers.app.ui.components.ChoiceRail(
                    listOf(0, 1, 2),
                    when (currentTag) {
                        "en" -> 1
                        "es" -> 2
                        else -> 0
                    },
                    { index -> labels.getOrElse(index) { systemLabel } },
                    { choice ->
                        val targetTag = when (choice) {
                            1 -> "en"
                            2 -> "es"
                            else -> ""
                        }
                        val appContext = context.applicationContext
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            val lm = context.getSystemService(android.app.LocaleManager::class.java)
                            val localeList = if (targetTag.isEmpty()) {
                                android.os.LocaleList.getEmptyLocaleList()
                            } else {
                                android.os.LocaleList.forLanguageTags(targetTag)
                            }
                            lm?.applicationLocales = localeList
                        } else {
                            val locale = if (targetTag.isEmpty()) java.util.Locale.getDefault() else java.util.Locale.forLanguageTag(targetTag)
                            java.util.Locale.setDefault(locale)
                            val config = context.resources.configuration
                            config.setLocale(locale)
                            @Suppress("DEPRECATION")
                            context.resources.updateConfiguration(config, context.resources.displayMetrics)
                        }
                        // Refresh dynamic shortcuts and home screen widgets with the newly selected locale.
                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO).launch {
                            kotlinx.coroutines.delay(250)
                            com.leftovers.app.util.AppShortcuts.publish(appContext)
                            com.leftovers.app.widget.refreshWidgets(appContext)
                        }
                        onDismiss()
                    },
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}
