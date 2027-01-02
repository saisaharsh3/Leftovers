package com.leftovers.app.ui.screens

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.leftovers.app.R
import com.leftovers.app.data.matchFor
import com.leftovers.app.data.allBags
import com.leftovers.app.data.openBalances
import com.leftovers.app.ui.components.LocalUndo
import com.leftovers.app.ui.components.Haptics
import com.leftovers.app.ui.components.toggleHaptic
import androidx.compose.foundation.gestures.transformable
import kotlin.math.abs
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.core.Animatable
import com.leftovers.app.data.Debt
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.input.KeyboardType

import com.leftovers.app.data.allTags
import com.leftovers.app.data.RecurringItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.leftovers.app.ui.components.CategoryIcon
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.SecondaryButton
import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import com.leftovers.app.ui.components.privateAmount
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leftovers.app.data.AccountRepository
import com.leftovers.app.data.AccountWithBalance
import com.leftovers.app.data.Category
import com.leftovers.app.data.PlanningRepository
import com.leftovers.app.data.Recurring
import com.leftovers.app.data.SettingsRepository
import com.leftovers.app.data.SmsRepository
import com.leftovers.app.data.Transaction
import com.leftovers.app.data.TransactionItem
import com.leftovers.app.data.TransactionRepository
import com.leftovers.app.data.TxType
import com.leftovers.app.ui.AppViewModelProvider
import com.leftovers.app.ui.components.AmountCursor
import com.leftovers.app.ui.components.AmountEdit
import com.leftovers.app.ui.components.Chip
import com.leftovers.app.ui.components.applyKey
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.Keypad
import com.leftovers.app.ui.components.KeypadKey
import com.leftovers.app.ui.components.RollingText
import com.leftovers.app.ui.components.RoundButton
import com.leftovers.app.ui.components.SegmentedToggle
import com.leftovers.app.ui.components.glassBorder
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.CategoryIcons
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import com.leftovers.app.util.AmountInput
import com.leftovers.app.util.BudgetAlertManager
import com.leftovers.app.util.LocalMoney
import com.leftovers.app.util.ReceiptStore
import com.leftovers.app.util.friendlyLabel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * A slice of a split entry: [amountMinor] goes to [categoryId]; the rest stays with the main category.
 * [note] is the part's own note; empty, it takes the main entry's.
 */
data class SplitPart(val categoryId: Long, val amountMinor: Long, val note: String = "", val id: Long = 0)

/** Where the add screen keeps its draft, in case Android closes the app in the background. */
private const val DRAFT = "editorDraft"

/** Drives the keypad editor for adding a new entry or editing an existing one. */
class EditorViewModel(
    private val savedState: SavedStateHandle,
    private val app: Application,
    private val repository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val settings: SettingsRepository,
    private val sms: SmsRepository,
    private val planning: PlanningRepository,
    private val budgetAlerts: BudgetAlertManager,
    private val assistant: com.leftovers.app.ai.AssistantSettings,
) : ViewModel() {
    /** Whether an AI is connected, for reading a receipt photo into the entry. */
    val aiConfig = assistant.config

    /** 50/30/20 with its picker on: an expense's category is chosen by Needs, Wants or Savings first (#39). */
    val pickByBucket: StateFlow<Boolean> = settings.settings.map { it.plan.buckets && it.plan.bucketPicker }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** What's open with each person, to spot an entry that is really someone paying back. */
    val openOwed: StateFlow<List<com.leftovers.app.data.PersonBalance>> = planning.debts.map { d -> d.openBalances().filter { it.netMinor != 0L } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * This entry as someone paying you back (income) or you paying them (spending): settled in Money owed instead
     * of saved as an entry. [onDone] gets what to say and the Undo.
     */
    fun recordPayback(match: com.leftovers.app.util.Payback.Match, onDone: (String, suspend () -> Unit) -> Unit) {
        val amount = amountMinor
        if (amount <= 0) return
        val income = type == TxType.INCOME
        viewModelScope.launch {
            val undo = planning.recordPayback(match.person, amount, settledAccount(), date.toEpochDay())
            if (smsId > 0) sms.dismiss(smsId)
            onDone(app.getString(if (income) R.string.ed_payback_received else R.string.ed_payback_paid, match.person), undo)
        }
    }

    /** The budget's envelope, when it counts entries by a #tag (#57): with its dates, to offer it only on those days. */
    val envelope: StateFlow<com.leftovers.app.data.BudgetPlan?> = settings.settings.map { it.plan.takeIf { p -> p.envelopeTag != null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Whether this entry counts in the envelope: it carries the envelope's tag. */
    fun inEnvelope(tag: String): Boolean = tag in com.leftovers.app.data.hashtags(note)

    /** Counts this entry in the envelope or takes it out, by adding or removing its tag, so nobody has to type it. */
    fun setInEnvelope(tag: String, on: Boolean) {
        val words = com.leftovers.app.data.noteText(note)
        val others = com.leftovers.app.data.hashtags(note).filter { it != tag }
        note = com.leftovers.app.data.withTags(words, if (on) others + tag else others)
    }
    var readingReceipt by mutableStateOf(false)
        private set
    /** What happened when the photo was read: filled in, or why not. */
    var receiptMessage by mutableStateOf<String?>(null)
        private set
    /** The last read failed (busy service, no connection), so tapping the message tries again. */
    var receiptFailed by mutableStateOf(false)
        private set

    /** Sends the attached photo to the connected AI and fills in the amount, date, category and note it reads. */
    fun fillFromReceipt() {
        val path = receiptPath ?: return
        val config = aiConfig.value ?: return
        if (readingReceipt) return
        readingReceipt = true
        receiptMessage = null
        receiptFailed = false
        viewModelScope.launch {
            runCatching {
                val image = com.leftovers.app.ai.ImagePrep.prepare(app, Uri.fromFile(File(path)))
                val cats = categories.value.filter { !it.hidden }
                com.leftovers.app.ai.ReceiptReader.read(
                    config,
                    image,
                    cats.filter { it.type == TxType.EXPENSE }.map { it.name },
                    cats.filter { it.type == TxType.INCOME }.map { it.name },
                    accounts.value.map { com.leftovers.app.ai.AssistantTools.scrub(it.name) },
                )
            }.onSuccess { r ->
                if (r == null) {
                    receiptMessage = app.getString(R.string.ed_receipt_no_total)
                } else {
                    if (r.isIncome != (type == TxType.INCOME)) onTypeChange(if (r.isIncome) TxType.INCOME else TxType.EXPENSE)
                    amountText = AmountInput.fromMinor(r.amountMinor)
                    cursor = null
                    r.date?.let { date = it }
                    r.category?.let { name ->
                        categories.value.firstOrNull { it.type == type && it.name.equals(name, ignoreCase = true) }?.let { selectCategory(it.id) }
                    }
                    if (note.isBlank()) r.note?.let { note = it }
                    // "Paid by UPI" goes to a bank account, "cash" to cash, as the bill says.
                    com.leftovers.app.ai.ReceiptReader.pickAccount(r, accounts.value.map { Triple(it.id, it.name, it.icon) }, accountId)?.let { accountId = it }
                    receiptMessage = app.getString(R.string.ed_receipt_filled)
                }
            }.onFailure {
                // One short line: the service's full error text is long and would push the screen around.
                val short = when {
                    (it as? com.leftovers.app.ai.AiException)?.status == 429 -> app.getString(R.string.ed_receipt_ai_limit)
                    else -> (it.message ?: app.getString(R.string.ed_receipt_read_failed)).substringBefore(':').substringBefore(". ").take(80)
                }
                receiptMessage = app.getString(R.string.ed_receipt_retry, short)
                receiptFailed = true
            }
            readingReceipt = false
        }
    }

    private val id: Long = savedState.get<Long>("id") ?: -1L
    private val smsId: Long = savedState.get<Long>("sms") ?: -1L
    val isEditing = id > 0

    var amountText by mutableStateOf(savedState.get<Long>("amount")?.takeIf { it > 0 }?.let(AmountInput::fromMinor).orEmpty())
        private set
    var type by mutableStateOf(if (savedState.get<Boolean>("income") == true) TxType.INCOME else TxType.EXPENSE)
        private set
    var categoryId by mutableStateOf<Long?>(null)
        private set
    /**
     * A category the app chose (remembered for this payee, read from a message or speech, or the entry's own): shown
     * first in the row, so it's in view. Tapping a chip doesn't move anything.
     */
    var pinnedCategory by mutableStateOf<Long?>(null)
        private set
    private fun pick(id: Long?) {
        categoryId = id
        pinnedCategory = id
    }

    /** Opened from Speak it, on the add button's long press (#98): listens once, as the screen opens. */
    val speakFirst: Boolean = savedState.get<Boolean>("speak") == true

    /** Opened from the add button's Photo (#98): the camera first, for the receipt. */
    val photoFirst: Boolean = savedState.get<Boolean>("photo") == true

    /** What was said, as an entry to check: its amount, what it was, the day, and the category named or remembered. */
    fun fillFromSpeech(text: String) = viewModelScope.launch {
        val all = repository.categories.first().filter { !it.hidden }
        val heard = com.leftovers.app.util.VoiceEntry.read(text, all.map { it.name }, LocalDate.now())
        if (heard.amountMinor == null && heard.note.isBlank()) {
            messageHint = app.getString(R.string.ed_speech_didnt_catch)
            return@launch
        }
        val named = heard.category?.let { n -> all.filter { it.name == n }.let { same -> same.firstOrNull { (it.type == TxType.INCOME) == heard.isIncome } ?: same.firstOrNull() } }
        onTypeChange(named?.type ?: if (heard.isIncome) TxType.INCOME else TxType.EXPENSE)
        heard.amountMinor?.let {
            sumPrefix = ""
            sumSuffix = ""
            amountText = AmountInput.fromMinor(it)
            cursor = null
        }
        if (heard.note.isNotBlank()) note = heard.note
        heard.date?.let { date = it }
        if (named != null) pick(named.id)
        else if (note.isNotBlank()) {
            val hidden = repository.categories.first().filter { it.hidden }.map { it.id }.toSet()
            val past = repository.getAllTransactions().filter { it.categoryId !in hidden }
                .map { com.leftovers.app.util.MerchantMemory.Past(it.note, it.type, it.categoryId, it.epochDay, it.createdAt) }
            com.leftovers.app.util.MerchantMemory.categoryFor(note, type, past)?.let { pick(it) }
        }
        messageHint = if (heard.amountMinor == null) app.getString(R.string.ed_speech_no_amount) else null
    }

    /** Speech closed without words: nothing to fill in. */
    fun heardNothing() {
        messageHint = app.getString(R.string.ed_speech_nothing)
    }

    /** No speech input on this phone. */
    fun noSpeech() {
        messageHint = app.getString(R.string.ed_speech_unavailable)
    }
    /** New entries can start on a specific day, e.g. when adding from the calendar. */
    var date by mutableStateOf(savedState.get<Long>("day")?.takeIf { it >= 0 }?.let(LocalDate::ofEpochDay) ?: LocalDate.now())
    var note by mutableStateOf(savedState.get<String>("note").orEmpty())
    /** More about it than its name (#62), kept out of lists. */
    var details by mutableStateOf("")
    var accountId by mutableStateOf<Long?>(null)

    /** What a shared or pasted message (#76) couldn't be read as, said under the note; null when it read fine. */
    var messageHint by mutableStateOf<String?>(null)
    private val sharedText: String = savedState.get<String>("text").orEmpty()

    /**
     * Fills the entry from a bank message shared or pasted in (#76), read like an SMS: the amount, who was paid (or
     * who paid), spending or income, the account it names, and the category used for them before. Nothing is saved:
     * it's there to check, then Add. Returns why it couldn't be read, or null.
     */
    suspend fun fillFromMessage(text: String): String? {
        val s = settings.settings.first()
        val check = com.leftovers.app.util.SmsParser.check(text, s.detectionKeywords)
        val parsed = check.parsed ?: return check.reason
        onTypeChange(if (parsed.isIncome) TxType.INCOME else TxType.EXPENSE)
        sumPrefix = ""
        sumSuffix = ""
        amountText = AmountInput.fromMinor(parsed.amountMinor)
        cursor = null
        if (parsed.merchant.isNotBlank()) note = parsed.merchant
        accountRepository.accounts.first().matchFor(text)?.let { accountId = it.id }
        if (note.isNotBlank() && categoryId == null) {
            val hidden = repository.categories.first().filter { it.hidden }.map { it.id }.toSet()
            val past = repository.getAllTransactions().filter { it.categoryId !in hidden }
                .map { com.leftovers.app.util.MerchantMemory.Past(it.note, it.type, it.categoryId, it.epochDay, it.createdAt) }
            com.leftovers.app.util.MerchantMemory.categoryFor(note, type, past)?.let { pick(it) }
        }
        return null
    }

    /**
     * Pasted onto the amount: a plain number ("1,299.50", "₹450") becomes the amount; anything else is read as a bank
     * message (#76) and fills the entry in.
     */
    fun paste(text: String) = viewModelScope.launch {
        val number = text.trim().filterNot { it == ',' || it.isWhitespace() }.trimStart { !it.isDigit() && it != '.' }
        val amount = AmountInput.sanitize(number)?.takeIf { it.isNotEmpty() && it != "." }
        if (amount != null) {
            sumPrefix = ""
            sumSuffix = ""
            amountText = AmountInput.fromMinor(AmountInput.toMinor(amount) ?: return@launch)
            cursor = null
            messageHint = null
            return@launch
        }
        messageHint = fillFromMessage(text)?.let { app.getString(R.string.ed_message_read_error, it) }
    }
    var receiptPath by mutableStateOf<String?>(null)
        private set
    /** The bag it goes in (#102): kept when it's changed, or picked here. */
    var bag by mutableStateOf<String?>(null)
    /** How many days it's bought to last (#106): Safe to spend takes a share of it each day. 1 for just today. */
    var lastsDays by mutableStateOf(1)
    /** The budget plan, for the month an entry's days can't run past (#106). */
    val plan: StateFlow<com.leftovers.app.data.BudgetPlan?> = settings.settings.map { it.plan as com.leftovers.app.data.BudgetPlan? }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    /** The bags entries are in, the fullest first, to pick from. */
    val bags: StateFlow<List<String>> = repository.allTransactions.map { it.allBags() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    /** When on, saving also creates a subscription that repeats on this day every month. */
    var repeatMonthly by mutableStateOf(false)
    /** Other categories that take part of the amount; saved as separate entries. */
    val splits = mutableStateListOf<SplitPart>()
    /** Editing a split bill: its parts as they were saved, to update or remove them. */
    private var savedParts: List<Transaction> = emptyList()
    /** Editing a bill split with people: what each of them owes for it, as saved. */
    private var savedShares: List<Debt> = emptyList()

    /**
     * Not paid yet (spending) or not received yet (income): it counts today, but no account changes until it's paid.
     * Who it's owed to, or by, is in Accounts meanwhile, and settling it there picks the account.
     */
    var later by mutableStateOf(false)
        private set
    /**
     * With [later], for spending: someone paid it for you, like a friend buying you lunch. No account changes; it
     * comes off what they owe you, or you owe it to them.
     */
    var paidBy by mutableStateOf(false)
        private set
    var laterParty by mutableStateOf("")
    var needParty by mutableStateOf(false)
        private set
    /** Editing an entry not paid yet: what's owed for it, as saved. */
    private var savedUnpaid: Debt? = null

    fun leaveLater() {
        later = false
        paidBy = false
        needParty = false
    }

    /** [byThem]: paid for you by someone, rather than a bill still to pay. */
    fun chooseLater(byThem: Boolean = false) {
        later = true
        paidBy = byThem
        // A bill to pay later isn't also split with people, or repeated every month.
        repeatMonthly = false
        clearPeople()
    }

    fun typeParty(text: String) {
        laterParty = text.take(30)
        needParty = false
    }

    /** The entry being edited is a split bill: it has parts or shares that a transfer couldn't keep. */
    val isSplitBill: Boolean get() = savedParts.isNotEmpty() || savedShares.isNotEmpty()
    val splitTotal: Long get() = splits.sumOf { it.amountMinor }
    /** People sharing this expense; each one's share is saved to Money owed. */
    val people = mutableStateListOf<String>()
    /** What each other person owes when it's split equally. You keep any odd paisa, so the shares always add up to the total. */
    val personShare: Long get() = if (people.isEmpty()) 0 else totalMinor / (people.size + 1)
    /** Off when each person's amount is typed in [customShares] instead of split equally. */
    var equalSplit by mutableStateOf(true)
    /** Typed amounts by person, as text, for an unequal split. */
    val customShares = mutableStateMapOf<String, String>()

    fun shareOf(person: String): Long = if (equalSplit) personShare else AmountInput.toMinor(customShares[person].orEmpty()) ?: 0L

    fun clearPeople() {
        people.clear()
        customShares.clear()
        equalSplit = true
    }

    /** Travel mode: the amount is typed in this currency and saved converted at [rateText]; null is the app's currency. */
    var foreignCurrency by mutableStateOf<String?>(null)
        private set
    /** How much one unit of [foreignCurrency] is in the app's currency, as typed ("22.7"). */
    var rateText by mutableStateOf("")
        private set
    private val rate: java.math.BigDecimal? get() = rateText.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }

    /** The amount in the app's currency: what's saved and counted. */
    val totalMinor: Long get() {
        val code = foreignCurrency ?: return amountMinor
        val r = rate ?: return 0
        return java.math.BigDecimal.valueOf(amountMinor).multiply(r).setScale(0, java.math.RoundingMode.HALF_UP).toLong()
    }

    fun useForeign(code: String?, rate: String) {
        foreignCurrency = code
        rateText = if (code == null) "" else rate
    }

    /**
     * Picks the account this goes to. Moving to an account in its own currency switches the amount to that
     * currency, at its rate; moving away from one switches back, unless another currency was picked by hand.
     */
    fun chooseAccount(id: Long?) {
        later = false
        needParty = false
        val before = accounts.value.firstOrNull { it.id == accountId }?.currency
        accountId = id
        val code = accounts.value.firstOrNull { it.id == id }?.currency
        viewModelScope.launch {
            when {
                code != null && foreignCurrency != code -> useForeign(code, lastRate(code))
                code == null && before != null && foreignCurrency == before -> useForeign(null, "")
            }
        }
    }

    /** The rate last used for [code], to start the rate box with. */
    suspend fun lastRate(code: String): String = settings.settings.first().foreignRates[code].orEmpty()
    val othersOwe: Long get() = people.sumOf { shareOf(it) }
    var needCategory by mutableStateOf(false)
        private set
    var loaded by mutableStateOf(!isEditing)
        private set

    private var createdAt = System.currentTimeMillis()
    private var originalReceipt: String? = null

    /** The entry being edited, as saved: already in its account's balance, which a preview takes out first. */
    var editedEntry: Transaction? = null
        private set

    val categories: StateFlow<List<Category>> =
        repository.categories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val accounts: StateFlow<List<AccountWithBalance>> =
        accountRepository.accounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val history: StateFlow<List<TransactionItem>> =
        repository.allTransactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Notes from recent transfers ("Card bill", "ATM"), most used first, to pick again with a tap. */
    val transferNotes: StateFlow<List<String>> = accountRepository.transfers
        .map { list ->
            list.sortedByDescending { it.epochDay }.take(50).map { it.note.trim() }.filter { it.isNotEmpty() }
                .groupingBy { it.lowercase() }.eachCount().entries.sortedByDescending { it.value }
                .mapNotNull { e -> list.firstOrNull { it.note.trim().lowercase() == e.key }?.note?.trim() }.take(4)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The last few transfers, one per pair of accounts, newest first, for doing one again with a tap. */
    val recentTransfers: StateFlow<List<com.leftovers.app.data.Transfer>> = accountRepository.transfers
        .map { list -> list.sortedWith(compareByDescending<com.leftovers.app.data.Transfer> { it.epochDay }.thenByDescending { it.createdAt }).distinctBy { it.fromAccountId to it.toAccountId }.take(3) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** [t] again: its accounts, amount and note; the day stays today. */
    fun useAgain(t: com.leftovers.app.data.Transfer) {
        chooseAccount(t.fromAccountId)
        transferTo = t.toAccountId
        setAmount(t.amountMinor)
        note = t.note
        // What arrived in an account in its own currency last time, as a start for this time.
        arrivesText = t.toNativeMinor?.let(AmountInput::fromMinor).orEmpty()
    }

    /** The amount set in one go ("Pay off" on a transfer): replaces what's typed, and any sum. */
    fun setAmount(minor: Long) {
        sumPrefix = ""
        sumSuffix = ""
        amountText = if (minor > 0) AmountInput.fromMinor(minor) else ""
    }

    /** What was typed before Pay off or All of it filled the amount in, to put back when it's turned off. */
    private var beforeQuick: Triple<String, String, String>? = null

    /** Pay off or All of it: on, it fills in [minor], keeping what was typed; off again, that comes back. */
    fun toggleQuickAmount(minor: Long, on: Boolean) {
        if (on) {
            val (text, prefix, suffix) = beforeQuick ?: Triple("", "", "")
            amountText = text
            sumPrefix = prefix
            sumSuffix = suffix
            beforeQuick = null
        } else {
            // Switching from one to the other keeps what was typed before the first.
            if (beforeQuick == null) beforeQuick = Triple(amountText, sumPrefix, sumSuffix)
            setAmount(minor)
        }
    }

    /**
     * Opens on the Transfer page from an account's Transfer button. Most money moves out of an account; a card or
     * account below zero is usually being paid off, so it's where the money goes instead. 0: no account in particular.
     */
    private suspend fun startTransfer(account: Long) {
        val list = accountRepository.accounts.first()
        if (list.size < 2) return
        val tapped = list.firstOrNull { it.id == account }
        selectKind(EntryKind.TRANSFER)
        when {
            tapped == null -> Unit
            tapped.balanceMinor < 0 -> {
                transferTo = tapped.id
                if (accountId == tapped.id) chooseAccount(list.first { it.id != tapped.id }.id)
            }
            else -> {
                chooseAccount(tapped.id)
                if (transferTo == tapped.id || transferTo == null) transferTo = list.first { it.id != tapped.id }.id
            }
        }
    }

    /** A saved transfer being changed on the Transfer page; null for a new one. */
    var editingTransfer by mutableStateOf<com.leftovers.app.data.Transfer?>(null)
        private set

    private suspend fun loadTransfer(id: Long) {
        val t = accountRepository.transfers.first().firstOrNull { it.id == id } ?: return
        val list = accountRepository.accounts.first()
        transfer = true
        owed = false
        accountId = t.fromAccountId
        transferTo = t.toAccountId
        // Out of an account in its own currency, it opens in that currency, as it left.
        val fromCode = list.firstOrNull { it.id == t.fromAccountId }?.currency
        val fromNative = t.fromNativeMinor
        if (fromCode != null && fromNative != null) {
            useForeign(fromCode, lastRate(fromCode))
            amountText = AmountInput.fromMinor(fromNative)
        } else {
            useForeign(null, "")
            amountText = AmountInput.fromMinor(t.amountMinor)
        }
        arrivesText = t.toNativeMinor?.let(AmountInput::fromMinor).orEmpty()
        date = LocalDate.ofEpochDay(t.epochDay)
        note = t.note
        editingTransfer = t
    }

    /** The saved transfer gone: both balances back as they were. */
    fun deleteTransfer(onDone: () -> Unit) {
        val t = editingTransfer ?: return
        viewModelScope.launch {
            accountRepository.deleteTransfer(t)
            onDone()
        }
    }

    /** From and To change places. */
    fun swapTransfer() {
        val from = accountId ?: return
        val to = transferTo ?: return
        chooseAccount(to)
        transferTo = from
    }
    /** Names from Money owed, most recent first, to pick from when splitting. */
    val knownPeople: StateFlow<List<String>> = planning.debts
        .map { debts -> debts.sortedByDescending { it.createdAt }.map { it.person.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Everything typed and picked on this screen, to put back if Android closes the app in the background. */
    private fun draft(): String = org.json.JSONObject()
        .put("kind", kind.name)
        .put("amount", amountText)
        .put("sum", sumPrefix)
        .put("sumAfter", sumSuffix)
        .put("note", note)
        .put("day", date.toEpochDay())
        .put("account", accountId ?: -1L)
        .put("to", transferTo ?: -1L)
        .put("category", categoryId ?: -1L)
        .put("repeat", repeatMonthly)
        .put("repeatTransfer", repeatTransfer)
        .put("transferEvery", transferEvery)
        .put("transferEndsOn", transferEndsOn ?: "")
        .put("arrives", arrivesText)
        .put("currency", foreignCurrency ?: "")
        .put("rate", rateText)
        .put("lent", lent)
        .put("people", org.json.JSONArray(owedPeople.toList()))
        .put("receipt", receiptPath ?: "")
        .put("bag", bag ?: "")
        .put("lasts", lastsDays)
        .toString()

    private fun restoreDraft(raw: String) {
        val d = runCatching { org.json.JSONObject(raw) }.getOrNull() ?: return
        val known = accounts.value.map { it.id }.ifEmpty { null }
        fun id(key: String) = d.optLong(key, -1L).takeIf { it > 0 }
        val k = runCatching { EntryKind.valueOf(d.optString("kind")) }.getOrNull() ?: return
        // The page first, as it resets what doesn't belong on it; then what was on it.
        if (k != kind) selectKind(k)
        accountId = id("account")?.takeIf { known == null || it in known } ?: accountId
        transferTo = id("to")?.takeIf { known == null || it in known } ?: transferTo
        d.optString("currency").takeIf { it.isNotEmpty() }.let { code -> useForeign(code, d.optString("rate")) }
        amountText = d.optString("amount")
        sumPrefix = d.optString("sum")
        sumSuffix = d.optString("sumAfter")
        note = d.optString("note")
        date = LocalDate.ofEpochDay(d.optLong("day", date.toEpochDay()))
        (id("category") ?: categoryId)?.let { pick(it) }
        repeatMonthly = d.optBoolean("repeat")
        repeatTransfer = d.optBoolean("repeatTransfer")
        transferEvery = d.optInt("transferEvery", 1).takeIf { it in listOf(1, 3, 6, 12) } ?: 1
        transferEndsOn = d.optString("transferEndsOn").takeIf { it.isNotEmpty() }
        arrivesText = d.optString("arrives")
        lent = d.optBoolean("lent", true)
        d.optJSONArray("people")?.let { a -> owedPeople.clear(); for (i in 0 until a.length()) owedPeople += a.getString(i) }
        d.optString("receipt").takeIf { it.isNotEmpty() && java.io.File(it).exists() }?.let { receiptPath = it }
        bag = d.optString("bag").takeIf { it.isNotEmpty() }
        lastsDays = d.optInt("lasts", 1).coerceIn(1, MAX_LASTS_DAYS)
    }

    /**
     * A sum being typed on the keypad, up to the number being typed now ("120+45+"), or empty. The amount is then
     * its total; = or saving settles it.
     */
    var sumPrefix by mutableStateOf("")
        private set

    /** What comes after the number being typed, when one part way along the sum is being changed ("×3+40"), or empty. */
    var sumSuffix by mutableStateOf("")
        private set

    /** Whether a sum is on the keypad. */
    val inSum: Boolean get() = sumPrefix.isNotEmpty() || sumSuffix.isNotEmpty()

    /** The sum split around the number being typed. */
    val sumParts: com.leftovers.app.util.AmountSum.Parts get() = com.leftovers.app.util.AmountSum.Parts(sumPrefix, amountText, sumSuffix)

    val amountMinor: Long get() =
        if (!inSum) AmountInput.toMinor(amountText) ?: 0L
        else com.leftovers.app.util.AmountSum.evaluate(sumParts.whole) ?: 0L

    /** A number part way along the sum, tapped: it becomes the one the keypad types, and the total follows it. */
    fun editSumNumber(index: Int) {
        val p = com.leftovers.app.util.AmountSum.select(sumParts, index)
        sumPrefix = p.before
        amountText = p.current
        sumSuffix = p.after
        cursor = null
    }

    /** An operator in the sum, tapped: + − × ÷ in turn. */
    fun turnSumOperator(index: Int) {
        val p = com.leftovers.app.util.AmountSum.turnOperator(sumParts, index)
        sumPrefix = p.before
        sumSuffix = p.after
    }

    /**
     * + − × ÷: what's typed joins the sum and the next number starts, after it (part way along, before what follows);
     * pressed with nothing typed, the operator just before changes.
     */
    fun onOperator(op: Char) {
        if (amountText.isEmpty()) {
            if (sumPrefix.isNotEmpty()) sumPrefix = sumPrefix.dropLast(1) + op
            else if (sumSuffix.isNotEmpty()) sumSuffix = op + sumSuffix.drop(1)
            return
        }
        if (sumParts.whole.length > 120) return
        sumPrefix += amountText + op
        amountText = ""
        cursor = null
    }

    /** Counts each = that settled a sum, for the amount's little settle as the total lands in it. */
    var settles by mutableIntStateOf(0)
        private set

    /** =: the sum becomes the amount. */
    fun onEquals() {
        if (!inSum) return
        val total = com.leftovers.app.util.AmountSum.evaluate(sumParts.whole) ?: return
        settles++
        sumPrefix = ""
        sumSuffix = ""
        amountText = if (total > 0) AmountInput.fromMinor(total) else ""
        cursor = null
    }

    /** Where the keypad types; null means the end, with no visible caret. */
    var cursor by mutableStateOf<Int?>(null)
        private set

    fun placeCursor(position: Int?) {
        cursor = position?.coerceIn(0, amountText.length)
    }

    fun onKey(key: KeypadKey) {
        // Typing takes over from Pay off or All of it: turning one off later doesn't bring back an older amount.
        beforeQuick = null
        // Erasing past the start of a number goes back into the sum: the operator goes, the number before comes back.
        if (key == KeypadKey.Erase && amountText.isEmpty() && sumPrefix.isNotEmpty()) {
            val before = sumPrefix.dropLast(1)
            val start = before.indexOfLast { it in com.leftovers.app.util.AmountSum.OPERATORS } + 1
            amountText = before.substring(start)
            sumPrefix = before.substring(0, start)
            cursor = null
            return
        }
        // Erasing an empty first number: the operator after it goes, and the number after that is the one typed.
        if (key == KeypadKey.Erase && amountText.isEmpty() && sumSuffix.isNotEmpty()) {
            val rest = sumSuffix.drop(1)
            val end = rest.indexOfFirst { it in com.leftovers.app.util.AmountSum.OPERATORS }.let { if (it < 0) rest.length else it }
            amountText = rest.substring(0, end)
            sumSuffix = rest.substring(end)
            cursor = null
            return
        }
        val placed = cursor
        val result = applyKey(AmountEdit(amountText, placed ?: amountText.length), key) ?: return
        amountText = result.text
        cursor = if (placed == null) null else result.cursor
    }

    fun clearAmount() {
        sumPrefix = ""
        sumSuffix = ""
        amountText = ""
        cursor = null
    }

    /** Money lent to or borrowed from someone instead of spending or income: saved to Money owed, kept out of the budget. */
    var owed by mutableStateOf(false)
        private set
    /** For [owed]: true when you lent it, false when you borrowed it. */
    var lent by mutableStateOf(true)
    /** For [owed]: everyone it's with. A name still being typed in [owedName] counts too. */
    val owedPeople = mutableStateListOf<String>()
    var owedName by mutableStateOf("")
        private set
    /** With more than one person: how the amount goes to each of them. */
    var owedSplit by mutableStateOf(OwedSplit.EACH)
    /** Typed amounts by person, as text, for [OwedSplit.BY_AMOUNT]. */
    val owedAmounts = mutableStateMapOf<String, String>()
    var needPerson by mutableStateOf(false)
        private set
    /** Set when amounts typed per person don't add up to the total. */
    var needAmounts by mutableStateOf(false)
        private set

    fun chooseOwedSplit(next: OwedSplit) {
        // Typing amounts starts from an even split.
        if (next == OwedSplit.BY_AMOUNT && owedSplit != OwedSplit.BY_AMOUNT) {
            val even = owedSplitEvenly()
            even.forEach { (name, amount) -> owedAmounts[name] = AmountInput.fromMinor(amount) }
        }
        owedSplit = next
        needAmounts = false
    }

    fun typeOwedAmount(person: String, text: String) {
        owedAmounts[person] = text
        needAmounts = false
    }

    private fun owedSplitEvenly(): List<Pair<String, Long>> {
        val people = owedWith
        if (people.isEmpty()) return emptyList()
        val base = totalMinor / people.size
        val left = totalMinor - base * people.size
        return people.mapIndexed { i, name -> name to base + if (i < left) 1 else 0 }
    }

    /** Who it's with, including a name typed but not added yet. */
    val owedWith: List<String> get() {
        val typed = owedName.trim()
        return if (typed.isEmpty() || owedPeople.any { it.equals(typed, ignoreCase = true) }) owedPeople.toList() else owedPeople + typed
    }

    /** Each person's amount. Split, the odd paisa go to the first ones, so it adds up to the total. */
    fun owedShares(): List<Pair<String, Long>> {
        val people = owedWith
        if (people.isEmpty()) return emptyList()
        if (people.size == 1) return people.map { it to totalMinor }
        return when (owedSplit) {
            OwedSplit.EACH -> people.map { it to totalMinor }
            OwedSplit.SPLIT -> owedSplitEvenly()
            OwedSplit.BY_AMOUNT -> people.map { it to (AmountInput.toMinor(owedAmounts[it].orEmpty()) ?: 0L) }
        }
    }

    /** Leaves lent or borrowed for whichever of expense or income it was on before. */
    fun leaveOwed() = selectKind(if (type == TxType.INCOME) EntryKind.INCOME else EntryKind.EXPENSE)

    val kind: EntryKind get() = when {
        transfer -> EntryKind.TRANSFER
        owed -> EntryKind.OWED
        type == TxType.INCOME -> EntryKind.INCOME
        else -> EntryKind.EXPENSE
    }

    /**
     * Money moved between two of the user's own accounts, from the add screen (#52, #83): saved as a transfer,
     * the same as the ⇄ button makes, so it isn't spending or income.
     */
    var transfer by mutableStateOf(false)
        private set
    /** Where a transfer goes; [accountId] is where it comes from. */
    var transferTo by mutableStateOf<Long?>(null)

    /** The transfer happens again every month on its day, like savings on payday. */
    var repeatTransfer by mutableStateOf(false)

    /** How often a repeating transfer goes, in months (#83): 1, 3, 6 or 12. */
    var transferEvery by mutableStateOf(1)

    /** A repeating transfer's last day (#97), as "yyyy-MM-dd"; null for no end. */
    var transferEndsOn by mutableStateOf<String?>(null)
    /** What arrives in a To account that has its own currency ("119.50"), as the bank did it; empty = today's rate. */
    var arrivesText by mutableStateOf("")
    val rates: StateFlow<Map<String, String>> = settings.settings.map { it.foreignRates }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** [appMinor] in [code] at the rate set for it ("1 USD = 84"), or null without one. */
    fun inCurrency(appMinor: Long, code: String): Long? {
        // The rate set for [code], or the one last used for it on this screen.
        val r = (rates.value[code] ?: rateText.takeIf { foreignCurrency == code })?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: return null
        return java.math.BigDecimal.valueOf(appMinor).divide(r, 0, java.math.RoundingMode.HALF_UP).toLong()
    }

    /** Whether the amount is All of it: everything in account [from], in the app's currency. */
    fun allOfIt(from: Long?): Boolean {
        val a = accounts.value.firstOrNull { it.id == from } ?: return false
        return a.currency == null && foreignCurrency == null && a.balanceMinor > 0 && totalMinor == a.balanceMinor
    }

    /** A transfer needs two different accounts and an amount. */
    val transferReady: Boolean get() = accountId != null && transferTo != null && accountId != transferTo && totalMinor > 0

    private fun saveTransfer(onDone: (String) -> Unit, describe: (Long) -> String): Boolean {
        val from = accountId ?: return false
        val to = transferTo ?: return false
        // Transfers are kept in the app's currency: typed in another one, it's the converted amount (≈ shown).
        val amount = totalMinor
        if (from == to || amount <= 0) return false
        // An account in its own currency keeps what really left or reached it, so its balance doesn't drift with
        // the rate later: typed in the From account's currency, that's the typed amount; for the To account, what
        // the user says arrived, or the amount at today's rate.
        val fromCode = accounts.value.firstOrNull { it.id == from }?.currency
        val toCode = accounts.value.firstOrNull { it.id == to }?.currency
        val fromNative = if (fromCode != null && foreignCurrency == fromCode) amountMinor else null
        val toNative = when {
            toCode == null -> null
            foreignCurrency == toCode -> amountMinor
            else -> AmountInput.toMinor(arrivesText)?.takeIf { it > 0 } ?: inCurrency(amount, toCode)
        }
        val day = date
        val editing = editingTransfer
        // An entry made into a transfer is one that happened: it doesn't start repeating.
        val repeat = repeatTransfer && editing == null && !isEditing
        // A new one on a later day (an FD maturing) is set to go once, on that day (#97). A saved transfer
        // already happened, so it can't move to a later day.
        val later = !repeat && editing == null && !isEditing && day > LocalDate.now()
        if (!repeat && !later && day > LocalDate.now()) {
            messageHint = app.getString(R.string.ed_transfer_no_future_edit)
            return false
        }
        // All of it, for one that waits: everything the From account holds on the day, interest and all.
        val whole = (repeat || later) && allOfIt(from)
        val text = note.trim()
        viewModelScope.launch {
            val names = accounts.value.associate { it.id to it.name }
            val moved = app.getString(R.string.ed_transfer_moved, describe(amount), names[from].orEmpty(), names[to].orEmpty())
            if (repeat || later) {
                // Every month on its day from this one (this month's goes now if its day has come), or once on it.
                accountRepository.saveRepeating(
                    com.leftovers.app.data.RepeatingTransfer(
                        fromAccountId = from, toAccountId = to, amountMinor = amount, dayOfMonth = day.dayOfMonth,
                        startMonth = java.time.YearMonth.from(day).toString(), note = text, once = later, whole = whole,
                        everyMonths = if (repeat) transferEvery else 1, endsOn = if (repeat) transferEndsOn else null,
                    ),
                )
                accountRepository.postDueTransfers()
                val what = if (whole) app.getString(R.string.ed_transfer_all_of, names[from].orEmpty(), names[to].orEmpty()) else moved
                val untilDate = transferEndsOn?.takeIf { repeat }?.let { untilText(LocalDate.parse(it)) }
                onDone(
                    when {
                        later -> app.getString(R.string.ed_transfer_scheduled_done, what, day.friendlyLabel())
                        untilDate != null -> app.getString(R.string.ed_transfer_repeat_done_until, what, editorEveryText(app, transferEvery), dayOfMonthText(app, day.dayOfMonth), untilDate)
                        else -> app.getString(R.string.ed_transfer_repeat_done, what, editorEveryText(app, transferEvery), dayOfMonthText(app, day.dayOfMonth))
                    },
                )
            } else if (editing != null) {
                accountRepository.saveTransfer(
                    editing.copy(
                        fromAccountId = from, toAccountId = to, amountMinor = amount, epochDay = day.toEpochDay(), note = text,
                        fromNativeMinor = fromNative, toNativeMinor = toNative,
                    ),
                )
                onDone(app.getString(R.string.ed_transfer_saved))
            } else {
                accountRepository.saveTransfer(
                    com.leftovers.app.data.Transfer(
                        fromAccountId = from, toAccountId = to, amountMinor = amount, epochDay = day.toEpochDay(), note = text,
                        fromNativeMinor = fromNative, toNativeMinor = toNative,
                    ),
                )
                // An entry edited into a transfer: it was money moved, not spent or earned, so the entry goes.
                if (isEditing) {
                    repository.getTransaction(id)?.let { repository.removeTransaction(it) }
                    onDone(app.getString(R.string.ed_now_transfer, moved))
                } else onDone(moved)
            }
        }
        return true
    }

    fun selectKind(next: EntryKind) {
        transfer = next == EntryKind.TRANSFER
        if (transfer) {
            // Money between your own accounts: not spending or income, so nothing repeats, splits or is owed.
            owed = false
            repeatMonthly = false
            splits.clear()
            clearPeople()
            val ids = accounts.value.map { it.id }
            if (accountId !in ids) accountId = ids.firstOrNull()
            if (transferTo == null || transferTo == accountId || transferTo !in ids) transferTo = ids.firstOrNull { it != accountId }
            return
        }
        owed = next == EntryKind.OWED
        if (owed) {
            // Lending isn't spending, so nothing repeats or splits.
            repeatMonthly = false
            splits.clear()
            clearPeople()
        } else {
            onTypeChange(if (next == EntryKind.INCOME) TxType.INCOME else TxType.EXPENSE)
        }
    }

    /** Adds [name], or takes it off if it's already there. */
    fun togglePerson(name: String) {
        val at = owedPeople.indexOfFirst { it.equals(name, ignoreCase = true) }
        if (at >= 0) owedPeople.removeAt(at) else owedPeople += name.trim().take(30)
        needPerson = false
    }

    fun typeName(text: String) {
        owedName = text.take(30)
        needPerson = false
    }

    fun addTypedName() {
        val typed = owedName.trim()
        if (typed.isNotEmpty() && owedPeople.none { it.equals(typed, ignoreCase = true) }) owedPeople += typed
        owedName = ""
    }

    /**
     * The account an entry is saved to (#67): the one picked, if it still exists; else the one the account button
     * shows. Saved before the screen had chosen one, or with a default account that's been deleted, an entry went in
     * with no account, so Spent counted it but no balance changed until it was saved again.
     */
    private suspend fun settledAccount(): Long? {
        val s = settings.settings.first()
        return settleAccount(accountId, accountRepository.accounts.first().map { it.id }, s.homeAccountId, s.defaultAccountId).also { accountId = it }
    }

    private fun saveOwed(onDone: (String) -> Unit, describe: (Long) -> String): Boolean {
        // No amount yet: a reminder for each person, filled in once it's known (#36).
        if (amountMinor <= 0) {
            if (owedWith.isEmpty()) {
                needPerson = true
                return false
            }
            val way = if (lent) 1 else -1
            val people = owedWith.toList()
            val text = note.trim()
            val day = date.toEpochDay()
            viewModelScope.launch {
                val account = settledAccount()
                people.forEach { planning.saveDebt(Debt(person = it, amountMinor = 0, note = text, epochDay = day, receiptPath = receiptPath, accountId = account, pending = way)) }
                if (isEditing) repository.getTransaction(id)?.let { repository.removeTransaction(it) }
                onDone(app.getString(R.string.ed_owed_pending_saved, joinWithAnd(app, people)))
            }
            return true
        }
        if (totalMinor <= 0) return false
        val shares = owedShares()
        if (shares.isEmpty()) {
            needPerson = true
            return false
        }
        if (shares.size > 1 && owedSplit == OwedSplit.BY_AMOUNT && (shares.any { it.second <= 0 } || shares.sumOf { it.second } != totalMinor)) {
            needAmounts = true
            return false
        }
        val wasLent = lent
        val day = date.toEpochDay()
        val text = note.trim()
        val photo = receiptPath
        viewModelScope.launch {
            val account = settledAccount()
            shares.forEach { (person, amount) ->
                planning.saveDebt(Debt(person = person, amountMinor = if (wasLent) amount else -amount, note = text, epochDay = day, receiptPath = photo, accountId = account))
            }
            // An entry edited into lent or borrowed is now in Money owed, so the expense or income goes.
            if (isEditing) repository.getTransaction(id)?.let { repository.removeTransaction(it) }
            if (smsId > 0) sms.dismiss(smsId)
            val names = joinWithAnd(app, shares.map { it.first })
            val same = shares.map { it.second }.distinct().size == 1
            val amount = if (same) {
                if (shares.size > 1) app.getString(R.string.ed_amount_each, describe(shares[0].second)) else describe(shares[0].second)
            } else describe(shares.sumOf { it.second })
            onDone(app.getString(if (wasLent) R.string.ed_owed_lent_saved else R.string.ed_owed_borrowed_saved, amount, names))
        }
        return true
    }

    fun onTypeChange(newType: TxType) {
        if (newType != type) {
            type = newType
            categoryId = null
        }
    }

    fun selectCategory(id: Long) {
        categoryId = id
        needCategory = false
    }

    /** Just a need, a want or savings, with no narrower category (#92): its own category, made the first time. */
    fun selectBucket(bucket: com.leftovers.app.data.Bucket) {
        val found = com.leftovers.app.data.Bucket.general(bucket, categories.value)
        if (found != null) { selectCategory(found.id); return }
        viewModelScope.launch { selectCategory(repository.addCategory(com.leftovers.app.data.Bucket.newGeneral(bucket))) }
    }

    fun attachReceipt(uri: Uri, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val path = ReceiptStore.import(app, uri)
            if (path != null) {
                if (receiptPath != originalReceipt) ReceiptStore.delete(receiptPath)
                receiptPath = path
                receiptMessage = null
            }
            onDone()
        }
    }

    fun removeReceipt() {
        if (receiptPath != originalReceipt) ReceiptStore.delete(receiptPath)
        receiptPath = null
        receiptMessage = null
    }

    /** Categories of the current type: favourites first in the user's order (#93), then the most used. */
    fun sortedCategories(all: List<Category>, items: List<TransactionItem>): List<Category> =
        com.leftovers.app.data.CategoryOrder.forAdding(all, items, type, categoryId, LocalDate.now(), first = pinnedCategory)

    /**
     * Saves and reports a short confirmation message. Returns false (and flags the category row)
     * when the entry isn't complete yet.
     */
    /**
     * A new entry on a later day (#68) isn't spending yet: it's scheduled, added by itself on that day and set aside
     * from the budget until then. Not for a split bill, a repeating entry, or lent and borrowed money.
     */
    val scheduled: Boolean get() = !isEditing && !owed && !repeatMonthly && date > LocalDate.now() && people.isEmpty() && splits.isEmpty()

    /** Whether [day] can be picked: a later day only when it can be scheduled, or the entry repeats. */
    fun canPick(day: LocalDate): Boolean = day <= LocalDate.now() || repeatMonthly || (!isEditing && !owed && people.isEmpty() && splits.isEmpty())

    private fun saveScheduled(onDone: (String) -> Unit, describe: (Long) -> String): Boolean {
        val category = categoryId ?: run { needCategory = true; return false }
        val amount = totalMinor.takeIf { it > 0 } ?: return false
        val savedDate = date
        val savedType = type
        viewModelScope.launch {
            val account = settledAccount()
            val name = note.trim().ifBlank { categories.value.find { it.id == category }?.name.orEmpty() }
            planning.saveRecurring(
                Recurring(
                    name = name, amountMinor = amount, type = savedType, categoryId = category, dayOfMonth = savedDate.dayOfMonth,
                    startMonth = YearMonth.from(savedDate).toString(), everyMonths = 0, accountId = account,
                ),
            )
            onDone(app.getString(R.string.ed_scheduled_saved, describe(amount), savedDate.friendlyLabel()))
        }
        return true
    }

    fun save(onDone: (String) -> Unit, describe: (Long) -> String): Boolean {
        if (transfer) return saveTransfer(onDone, describe)
        if (owed) return saveOwed(onDone, describe)
        if (scheduled) return saveScheduled(onDone, describe)
        if (amountMinor <= 0 || totalMinor <= 0) return false
        val category = categoryId
        if (category == null) {
            needCategory = true
            return false
        }
        val party = laterParty.trim().takeIf { later }
        if (later && party.isNullOrEmpty()) {
            needParty = true
            return false
        }
        val parts = if (repeatMonthly) emptyList() else splits.toList()
        // Others' shares go to Money owed; only your own share is your expense.
        val sharers = if (repeatMonthly || type != TxType.EXPENSE || later) emptyList()
        else people.map { it to shareOf(it) }.filter { it.second > 0 }
        val yours = totalMinor - sharers.sumOf { it.second }
        // The original amount abroad is kept only when this entry is the whole bill.
        val abroad = foreignCurrency?.takeIf { parts.isEmpty() && sharers.isEmpty() }
        val abroadMinor = amountMinor
        val abroadRate = rateText
        // The main category keeps whatever the split parts don't take.
        if (yours - parts.sumOf { it.amountMinor } <= 0) return false
        val savedType = type
        val savedAmount = yours - parts.sumOf { it.amountMinor }
        val savedDate = date
        viewModelScope.launch {
            // Not paid yet: no account until it's settled.
            val account = if (party != null) null else settledAccount()
            val mainId = repository.saveTransaction(
                Transaction(
                    id = if (isEditing) id else 0,
                    amountMinor = savedAmount,
                    type = savedType,
                    categoryId = category,
                    epochDay = savedDate.toEpochDay(),
                    note = note.trim(),
                    details = details.trim(),
                    createdAt = createdAt,
                    accountId = account,
                    receiptPath = receiptPath,
                    foreignMinor = if (abroad != null) abroadMinor else null,
                    foreignCurrency = abroad,
                    bag = bag,
                    lastsDays = if (savedType == TxType.EXPENSE) lastsDays else 1,
                ),
            )
            val kept = parts.map { it.id }.toSet()
            savedParts.filter { it.id !in kept }.forEach { repository.deleteTransaction(it) }
            parts.forEach { part ->
                repository.saveTransaction(
                    Transaction(
                        id = part.id,
                        amountMinor = part.amountMinor,
                        type = savedType,
                        categoryId = part.categoryId,
                        epochDay = savedDate.toEpochDay(),
                        note = part.note.trim().ifBlank { note.trim() },
                        createdAt = createdAt,
                        accountId = account,
                        // Shown under the entry it was split from (#36).
                        splitOf = mainId,
                        bag = bag,
                        lastsDays = if (savedType == TxType.EXPENSE) lastsDays else 1,
                    ),
                )
                if (savedType == TxType.EXPENSE) budgetAlerts.checkAfterExpense(savedDate, part.categoryId)
            }
            foreignCurrency?.let { settings.setForeignRate(it, abroadRate) }
            if (originalReceipt != null && originalReceipt != receiptPath) ReceiptStore.delete(originalReceipt)
            val owedNote = note.trim().ifBlank { categories.value.find { it.id == category }?.name.orEmpty() }
            // Each person's share, linked to this entry so it can be shown and changed with it. Changing the split
            // updates what they owe; anyone taken off it no longer owes for it.
            sharers.forEach { (person, share) ->
                val was = savedShares.firstOrNull { it.person.equals(person, ignoreCase = true) }
                planning.saveDebt(
                    was?.copy(amountMinor = share, note = owedNote, epochDay = savedDate.toEpochDay(), accountId = account)
                        ?: Debt(person = person, amountMinor = share, note = owedNote, epochDay = savedDate.toEpochDay(), accountId = account, splitOf = mainId),
                )
            }
            savedShares.filter { s -> sharers.none { it.first.equals(s.person, ignoreCase = true) } }.forEach { planning.deleteDebt(it) }
            // The whole bill is owed to them (or by them, for income), linked to this entry so it changes and goes with it.
            val whole = savedAmount + parts.sumOf { it.amountMinor }
            if (party != null) {
                planning.saveDebt(com.leftovers.app.data.unpaidFor(savedType, whole, party, owedNote, savedDate.toEpochDay(), mainId, savedUnpaid, paidFor = paidBy))
            } else {
                // Paid from an account after all.
                savedUnpaid?.let { planning.deleteDebt(it) }
            }
            if (smsId > 0) sms.dismiss(smsId)
            val repeats = repeatMonthly && !isEditing
            if (repeats) {
                val month = YearMonth.from(savedDate).toString()
                planning.saveRecurring(
                    Recurring(
                        name = note.trim().ifBlank { categories.value.find { it.id == category }?.name.orEmpty() },
                        amountMinor = savedAmount,
                        type = savedType,
                        categoryId = category,
                        dayOfMonth = savedDate.dayOfMonth,
                        startMonth = month,
                        // The entry just saved is this month's charge.
                        lastPostedMonth = month,
                        accountId = account,
                    ),
                )
            }
            if (savedType == TxType.EXPENSE) budgetAlerts.checkAfterExpense(savedDate, category)
            val name = categories.value.find { it.id == category }?.name.orEmpty()
            onDone(
                when {
                    isEditing && sharers.isEmpty() -> app.getString(R.string.ed_changes_saved)
                    party != null && savedType == TxType.EXPENSE && paidBy -> app.getString(R.string.ed_added_paid_by, describe(whole), party)
                    party != null && savedType == TxType.EXPENSE -> app.getString(R.string.ed_added_to_pay_later, describe(whole), party)
                    party != null -> app.getString(R.string.ed_added_still_to_pay_you, describe(whole), party)
                    sharers.isNotEmpty() && sharers.map { it.second }.distinct().size == 1 -> app.resources.getQuantityString(
                        R.plurals.ed_added_split_equal,
                        sharers.size,
                        describe(savedAmount + parts.sumOf { it.amountMinor }),
                        joinWithAnd(app, sharers.map { it.first }),
                        describe(sharers[0].second),
                    )
                    sharers.isNotEmpty() -> app.getString(
                        R.string.ed_added_split_custom,
                        describe(savedAmount + parts.sumOf { it.amountMinor }),
                        sharers.joinToString(", ") { "${it.first} ${describe(it.second)}" },
                    )
                    parts.isNotEmpty() -> app.resources.getQuantityString(
                        R.plurals.ed_added_split_categories,
                        parts.size + 1,
                        describe(savedAmount + parts.sumOf { it.amountMinor }),
                        parts.size + 1,
                    )
                    repeats -> app.getString(R.string.ed_added_repeats, describe(savedAmount), dayOfMonthText(app, savedDate.dayOfMonth))
                    savedDate == LocalDate.now() -> app.getString(R.string.ed_added_to_category, describe(savedAmount), name)
                    else -> app.getString(R.string.ed_added_to_category_date, describe(savedAmount), name, savedDate.friendlyLabel())
                },
            )
        }
        return true
    }

    /** The subscription or recurring income that logged this entry, if any. */
    suspend fun linkedSubscription(): RecurringItem? {
        val tx = repository.getTransaction(id) ?: return null
        val categoryName = repository.categories.first().firstOrNull { it.id == tx.categoryId }?.name.orEmpty()
        return planning.recurring.first().firstOrNull { it.logged(tx.type, tx.categoryId, tx.note, categoryName) }
    }

    /** Deletes the entry; with [stopRepeating], also removes the subscription that logged it (past entries stay). */
    fun delete(stopRepeating: RecurringItem? = null, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.getTransaction(id)?.let {
                // The photo stays with the entry in Deleted entries until it's removed for good.
                repository.deleteTransaction(it)
            }
            // A split bill goes as a whole: its parts, and what people owe for it.
            savedParts.forEach { repository.deleteTransaction(it) }
            savedShares.forEach { planning.deleteDebt(it) }
            savedUnpaid?.let { planning.deleteDebt(it) }
            stopRepeating?.let { planning.deleteRecurring(it.toRecurring()) }
            onDone()
        }
    }

    // Last in the class, so every field below is set up before it runs: with nothing to wait for it runs at once,
    // inside the constructor, and reading a field declared after it crashed the editor (1.11.0).
    init {
        viewModelScope.launch {
            if (isEditing) {
                repository.getTransaction(id)?.let { tx ->
                    editedEntry = tx
                    amountText = AmountInput.fromMinor(tx.amountMinor)
                    val foreign = tx.foreignMinor
                    if (tx.foreignCurrency != null && foreign != null && foreign > 0) {
                        foreignCurrency = tx.foreignCurrency
                        amountText = AmountInput.fromMinor(foreign)
                        rateText = java.math.BigDecimal.valueOf(tx.amountMinor)
                            .divide(java.math.BigDecimal.valueOf(foreign), 4, java.math.RoundingMode.HALF_UP)
                            .stripTrailingZeros().toPlainString()
                    }
                    type = tx.type
                    pick(tx.categoryId)
                    date = LocalDate.ofEpochDay(tx.epochDay)
                    note = tx.note
                    details = tx.details
                    createdAt = tx.createdAt
                    accountId = tx.accountId
                    receiptPath = tx.receiptPath
                    originalReceipt = tx.receiptPath
                    bag = tx.bag
                    lastsDays = tx.lastsDays
                    val parts = repository.getAllTransactions().filter { it.splitOf == tx.id }.map { it.toTransaction() }
                    val linked = planning.debts.first().filter { it.splitOf == tx.id && !it.repayment }
                    val shares = linked.filterNot { it.unpaid }
                    linked.firstOrNull { it.unpaid }?.let { d ->
                        savedUnpaid = d
                        later = true
                        paidBy = d.paidFor
                        laterParty = d.person
                    }
                    if (parts.isNotEmpty() || shares.isNotEmpty()) {
                        savedParts = parts
                        savedShares = shares
                        // The whole bill: your share, the parts and everyone else's share.
                        amountText = AmountInput.fromMinor(tx.amountMinor + parts.sumOf { it.amountMinor } + shares.sumOf { it.amountMinor })
                        // A part that only repeats the bill's note shows none of its own.
                        parts.forEach { p -> splits += SplitPart(p.categoryId, p.amountMinor, if (p.note == tx.note) "" else p.note, p.id) }
                        // The people it was split with, as they were: evenly, or each with their own amount.
                        shares.forEach { people += it.person }
                        if (shares.isNotEmpty() && shares.any { it.amountMinor != personShare }) {
                            equalSplit = false
                            shares.forEach { customShares[it.person] = AmountInput.fromMinor(it.amountMinor) }
                        }
                    }
                }
                loaded = true
            }
            if (accountId == null) {
                // The account Home is showing, if one is picked there; otherwise the default account.
                val s = settings.settings.first()
                val known = accountRepository.accounts.first().map { it.id }
                // A payment from a bank SMS goes to the account whose last digits it names.
                val fromSms = if (smsId > 0) sms.digitsFor(smsId) else null
                // Money coming in ("credited", "received") opens as income.
                if (smsId > 0 && sms.isIncome(smsId)) onTypeChange(TxType.INCOME)
                // The account the message matched when it arrived (digits or name); older ones by digits only.
                val matched = (if (smsId > 0) sms.accountIdFor(smsId)?.takeIf { it in known } else null)
                    ?: fromSms?.let { d -> accountRepository.accounts.first().firstOrNull { it.matchesDigits(d) }?.id }
                accountId = matched ?: s.homeAccountId?.takeIf { it in known } ?: s.defaultAccountId.takeIf { it in known } ?: known.firstOrNull()
                // An account in its own currency opens the amount in that currency, at its rate (#30).
                accountRepository.accounts.first().firstOrNull { it.id == accountId }?.currency?.let { code ->
                    if (foreignCurrency == null) useForeign(code, lastRate(code))
                }
            }
            // A payment detected in another currency ("USD 12.99 spent") opens in it, at the rate last used for it.
            if (smsId > 0 && !isEditing) sms.currencyFor(smsId)?.let { code -> useForeign(code, lastRate(code)) }
            // From an account's Transfer button: the Transfer page, with that account filled in.
            savedState.get<Long>("transfer")?.takeIf { it >= 0 && !isEditing }?.let { startTransfer(it) }
            // From Money owed: something they bought you, taken off what they owe.
            savedState.get<String>("paidBy")?.trim()?.takeIf { it.isNotEmpty() && !isEditing }?.let { chooseLater(byThem = true); laterParty = it.take(30) }
            // A saved transfer, to change or delete.
            savedState.get<Long>("editTransfer")?.takeIf { it > 0 && !isEditing }?.let { loadTransfer(it) }
            // A detected payment to somewhere filed before opens under the same category again.
            if (smsId > 0 && categoryId == null && note.isNotBlank()) {
                val hidden = repository.categories.first().filter { it.hidden }.map { it.id }.toSet()
                val past = repository.getAllTransactions().filter { it.categoryId !in hidden }
                    .map { com.leftovers.app.util.MerchantMemory.Past(it.note, it.type, it.categoryId, it.epochDay, it.createdAt) }
                com.leftovers.app.util.MerchantMemory.categoryFor(note, type, past)?.let { remembered ->
                    if (categoryId == null) pick(remembered)
                }
                // Somewhere new: the phone's own AI, where there is one, picks from the categories.
                if (categoryId == null) {
                    val options = repository.categories.first().filter { it.type == type && !it.hidden }
                    com.leftovers.app.ai.OnDevice.pickCategory(note, options.map { it.name })?.let { name ->
                        if (categoryId == null) options.firstOrNull { it.name == name }?.id?.let { pick(it) }
                    }
                }
            }
            // Opened with a message shared from another app (#76): read it now the account and the rest are set.
            if (sharedText.isNotBlank() && !isEditing) {
                messageHint = fillFromMessage(sharedText)?.let { app.getString(R.string.ed_message_read_error, it) }
            }
            // Back after Android closed the app in the background: the screen as it was left, not a fresh one.
            savedState.get<String>(DRAFT)?.let { restoreDraft(it) }
            // From now on, what's on the screen is kept as it changes, for that.
            androidx.compose.runtime.snapshotFlow { draft() }.collect { savedState[DRAFT] = it }
        }
    }
}

/** With several people: each owes the whole amount, it's split evenly, or each has their own amount. */
enum class OwedSplit(val label: String, @StringRes val labelRes: Int) {
    EACH("Each", R.string.ed_owed_split_each),
    SPLIT("Split", R.string.ed_owed_split_even),
    BY_AMOUNT("By amount", R.string.ed_owed_split_by_amount),
}

/** What the add screen is logging. Swiping across the amount moves between expense and income; the lent or borrowed button sets owed. */
enum class EntryKind(val label: String, @StringRes val labelRes: Int) {
    EXPENSE("Spending", R.string.ed_tab_expense),
    INCOME("Income", R.string.ed_tab_income),
    TRANSFER("Transfer", R.string.ed_tab_transfer),
    OWED("Lent or borrowed", R.string.ed_tab_owed),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    onClose: () -> Unit,
    onSaved: (String) -> Unit,
    onManageCategories: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditorViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val view = LocalView.current
    val context = LocalContext.current
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    var showNote by rememberSaveable { mutableStateOf(false) }
    var showSplit by rememberSaveable { mutableStateOf(false) }
    var showForeign by rememberSaveable { mutableStateOf(false) }
    var showOwedAmounts by rememberSaveable { mutableStateOf(false) }
    // Back leaves lent or borrowed before it closes the screen.
    BackHandler(enabled = viewModel.owed) { viewModel.leaveOwed() }
    val knownPeople by viewModel.knownPeople.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var receiptMenu by rememberSaveable { mutableStateOf(false) }
    var pickingCycle by rememberSaveable { mutableStateOf(false) }
    var pickingTransferEnd by rememberSaveable { mutableStateOf(false) }
    var pickingEndDay by rememberSaveable { mutableStateOf(false) }
    var viewReceipt by rememberSaveable { mutableStateOf(false) }
    var cameraFile by remember { mutableStateOf<File?>(null) }

    // Swiping across the amount moves between Expense and Income; the new one slides in from its side.
    // Transfer, its own page (#52, #83): with two accounts to move money between. An entry already logged can become
    // one too, when it was really money moved between accounts; not a split bill, whose parts and shares it couldn't keep.
    val kinds = if (viewModel.editingTransfer != null) listOf(EntryKind.TRANSFER)
    else listOf(EntryKind.EXPENSE, EntryKind.INCOME) + (if (accounts.size >= 2 && !(viewModel.isEditing && viewModel.isSplitBill)) listOf(EntryKind.TRANSFER) else emptyList())
    val density = LocalDensity.current
    val swipeIn = with(density) { 56.dp.toPx() }
    val swipeAt = with(density) { 44.dp.toPx() }
    val swipe = remember { Animatable(0f) }
    val swipeScope = rememberCoroutineScope()
    var shownKind by remember { mutableStateOf(viewModel.kind) }
    LaunchedEffect(viewModel.kind) {
        val now = viewModel.kind
        if (now != shownKind) {
            val fromRight = now.ordinal > shownKind.ordinal
            shownKind = now
            swipe.snapTo(if (fromRight) swipeIn else -swipeIn)
            swipe.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 380f))
        }
    }
    val swipeable = Modifier.pointerInput(kinds) {
        detectHorizontalDragGestures(
            onDragEnd = {
                val at = kinds.indexOf(viewModel.kind).takeIf { it >= 0 } ?: -9
                val next = when {
                    swipe.value < -swipeAt -> kinds.getOrNull(at + 1)
                    swipe.value > swipeAt -> kinds.getOrNull(at - 1)
                    else -> null
                }
                if (next != null) {
                    Haptics.feel(view, HapticFeedbackConstants.CLOCK_TICK)
                    viewModel.selectKind(next)
                } else {
                    swipeScope.launch { swipe.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 500f)) }
                }
            },
            onDragCancel = { swipeScope.launch { swipe.animateTo(0f) } },
        ) { change, dx ->
            change.consume()
            val at = kinds.indexOf(viewModel.kind)
            // There's nothing past the first and last, so it only gives a little there.
            val edge = (dx > 0 && at == 0) || (dx < 0 && at == kinds.lastIndex)
            swipeScope.launch { swipe.snapTo(swipe.value + dx * (if (edge) 0.15f else 0.6f)) }
        }
    }
    val sliding = Modifier.graphicsLayer {
        translationX = swipe.value
        alpha = (1f - abs(swipe.value) / (swipeIn * 4)).coerceIn(0.4f, 1f)
    }

    // Speak it (#98), once, as the screen opens: heard by the app on its own sheet (it asks for the mic the first
    // time), or by the phone's speech pop-up when the mic isn't allowed or the app can't listen on this phone.
    // What's said fills the entry in to check.
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val said = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (said.isNullOrBlank()) viewModel.heardNothing() else viewModel.fillFromSpeech(said)
    }
    val speechPrompt = stringResource(R.string.ed_speech_prompt)
    val locale = LocalConfiguration.current.locales[0] ?: java.util.Locale.ROOT
    fun popUp() {
        val ask = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, speechPrompt)
        runCatching { listen.launch(ask) }.onFailure { viewModel.noSpeech() }
    }
    var listening by rememberSaveable { mutableStateOf(false) }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) listening = true else popUp() }
    var listened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (viewModel.speakFirst && !listened) {
            listened = true
            when {
                !canListenHere(context) -> popUp()
                androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED -> listening = true
                else -> runCatching { mic.launch(android.Manifest.permission.RECORD_AUDIO) }.onFailure { popUp() }
            }
        }
    }
    if (listening) {
        ListeningSheet(
            onHeard = { listening = false; viewModel.fillFromSpeech(it) },
            onFallback = { listening = false; popUp() },
            onDismiss = { listening = false },
        )
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.attachReceipt(uri)
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = cameraFile
        if (ok && file != null) viewModel.attachReceipt(Uri.fromFile(file)) { file.delete() } else file?.delete()
    }
    // From the add button's Photo: straight to the camera, once; the photo is attached as the receipt.
    var snapped by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (viewModel.photoFirst && !snapped) {
            snapped = true
            val (uri, file) = ReceiptStore.newCameraUri(context)
            cameraFile = file
            runCatching { takePhoto.launch(uri) }.onFailure { file.delete() }
        }
    }

    val keypad: @Composable (Modifier) -> Unit = { keypadModifier ->
        Glass(keypadModifier, shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)) {
            Keypad(
                onKey = viewModel::onKey,
                onClear = viewModel::clearAmount,
                onConfirm = {
                    val ok = viewModel.save(onDone = onSaved, describe = money::format)
                    if (!ok) Haptics.feel(view, HapticFeedbackConstants.REJECT)
                },
                confirmEnabled = viewModel.amountMinor > 0,
                confirmLabel = if (viewModel.isEditing || viewModel.editingTransfer != null) stringResource(R.string.editor_save) else if (viewModel.transfer && viewModel.repeatTransfer) stringResource(R.string.editor_repeat) else if (viewModel.scheduled) stringResource(R.string.editor_schedule) else stringResource(R.string.editor_add),
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(16.dp),
                onOperator = viewModel::onOperator,
                onEquals = viewModel::onEquals,
            )
        }
    }

    // In landscape there's no room for everything above the keypad, so the keypad goes on the right
    // and the rest scrolls on the left.
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
    val wide = maxWidth > maxHeight
    Row(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .then(if (wide) Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding() else Modifier),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // In lent or borrowed, this goes back to the expense or income it came from.
            if (viewModel.owed) RoundButton(Lucide.ChevronLeft, stringResource(R.string.common_back), viewModel::leaveOwed) else RoundButton(Lucide.X, stringResource(R.string.common_close), onClose)
            Spacer(if (kinds.size > 2 && !viewModel.owed) Modifier.width(10.dp) else Modifier.weight(1f))
            val kindLabels = kinds.associateWith { stringResource(it.labelRes) }
            if (viewModel.owed) {
                Text(stringResource(R.string.ed_tab_owed), style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            } else if (viewModel.editingTransfer != null) {
                Text(stringResource(R.string.ed_edit_transfer), style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            } else if (kinds.size > 2) {
                // Three take all the room between the buttons, so a small phone isn't squeezed; a big one keeps
                // them a sensible width, in the middle.
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    SegmentedToggle(
                        options = kinds,
                        selected = viewModel.kind,
                        label = { kindLabels[it].orEmpty() },
                        onSelect = viewModel::selectKind,
                        modifier = Modifier.widthIn(max = 330.dp).fillMaxWidth(),
                    )
                }
            } else {
                SegmentedToggle(
                    options = kinds,
                    selected = viewModel.kind,
                    label = { kindLabels[it].orEmpty() },
                    onSelect = viewModel::selectKind,
                    modifier = Modifier.width(210.dp),
                )
            }
            Spacer(if (kinds.size > 2 && !viewModel.owed) Modifier.width(10.dp) else Modifier.weight(1f))
            if (viewModel.isEditing || viewModel.editingTransfer != null) {
                RoundButton(Lucide.Trash2, stringResource(R.string.common_delete), { confirmDelete = true }, tint = c.negative)
            } else {
                // Balances the button on the left, so a title or two-way toggle sits in the middle.
                if (kinds.size <= 2 || viewModel.owed) Spacer(Modifier.size(44.dp))
            }
        }

        if (!viewModel.loaded) return@Column

        // On a short screen this part scrolls rather than squashing its rows; with room to spare it sits centred.
        Box(
            Modifier
                .then(if (wide) Modifier.padding(vertical = 16.dp) else Modifier.weight(1f))
                .fillMaxWidth()
                .then(swipeable),
            contentAlignment = Alignment.Center,
        ) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(sliding)
                .verticalScroll(androidx.compose.foundation.rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val display = money.groupInput(viewModel.amountText)
            // A little smaller during a sum, so the sum above has room and nothing below is crowded.
            val targetSize = when (display.length) {
                in 0..5 -> 64f
                in 6..7 -> 54f
                in 8..9 -> 44f
                else -> 36f
            } * if (viewModel.inSum) 0.8f else 1f
            // Ease between sizes as digits are added instead of jumping.
            val size by animateFloatAsState(targetSize, spring(dampingRatio = 0.9f, stiffness = 500f), label = "amountSize")
            // A sum on the keypad: what's been added so far, and what it comes to.
            // While it leaves (= pressed, or erased back to one number) it keeps showing the sum it had.
            val inSum = viewModel.inSum
            val lastSum = remember { arrayOfNulls<Any>(3) }
            if (inSum) {
                lastSum[0] = viewModel.sumParts
                lastSum[1] = com.leftovers.app.util.AmountSum.signed(viewModel.sumParts.whole)
                lastSum[2] = com.leftovers.app.util.AmountSum.problem(viewModel.sumParts.whole)
            }
            AnimatedVisibility(
                inSum,
                enter = fadeIn(tween(160)) + expandVertically(spring(dampingRatio = 0.85f, stiffness = 500f), expandFrom = Alignment.Bottom),
                // Drops down into the amount below and melts away as the total lands there.
                exit = fadeOut(tween(200)) + slideOutVertically(tween(260)) { it } + scaleOut(tween(260), targetScale = 0.9f) +
                    shrinkVertically(tween(280, delayMillis = 60), shrinkTowards = Alignment.Bottom),
            ) {
                com.leftovers.app.ui.components.SumTape(
                    parts = lastSum[0] as? com.leftovers.app.util.AmountSum.Parts ?: com.leftovers.app.util.AmountSum.Parts("", "", ""),
                    total = lastSum[1] as Long?,
                    problem = lastSum[2] as com.leftovers.app.util.AmountSum.Problem?,
                    number = money::groupInput,
                    money = money::format,
                    onNumber = { i ->
                        Haptics.detent(view)
                        viewModel.editSumNumber(i)
                    },
                    onOperator = { i ->
                        Haptics.detent(view)
                        viewModel.turnSumOperator(i)
                    },
                    modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 10.dp),
                )
            }
            // The total landing in the amount: a brief swell that settles back.
            val settle = remember { androidx.compose.animation.core.Animatable(1f) }
            LaunchedEffect(viewModel.settles) {
                if (viewModel.settles > 0) {
                    settle.snapTo(1f)
                    settle.animateTo(1.07f, tween(120))
                    settle.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 380f))
                }
            }
            // Long-press the amount to paste: a number becomes the amount, a bank message fills the entry in (#76).
            // The clipboard is only read when Paste is tapped.
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            var pasteOpen by remember { mutableStateOf(false) }
            Box {
            if (pasteOpen) {
                androidx.compose.ui.window.Popup(
                    alignment = Alignment.TopCenter,
                    offset = androidx.compose.ui.unit.IntOffset(0, with(LocalDensity.current) { -52.dp.roundToPx() }),
                    onDismissRequest = { pasteOpen = false },
                ) {
                    val has = clipboard.hasText()
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(if (c.isDark) androidx.compose.ui.graphics.Color(0xFF2A2A33) else androidx.compose.ui.graphics.Color.White)
                            .border(1.dp, c.borderTop, CircleShape)
                            .pressable({
                                pasteOpen = false
                                clipboard.getText()?.text?.takeIf { it.isNotBlank() }?.let(viewModel::paste)
                            }, pressedScale = 0.94f)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Lucide.ClipboardPaste, contentDescription = null, tint = if (has) c.textPrimary else c.textTertiary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(if (has) R.string.ed_paste else R.string.ed_nothing_to_paste), style = MaterialTheme.typography.labelLarge, color = if (has) c.textPrimary else c.textTertiary)
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer { scaleX = settle.value; scaleY = settle.value }.then(if (viewModel.isEditing) Modifier else Modifier.pointerInput(Unit) {
                    detectTapGestures(onLongPress = {
                        Haptics.feel(view, HapticFeedbackConstants.LONG_PRESS)
                        pasteOpen = true
                    })
                }),
            ) {
                // Tapping the symbol switches currency, for spending abroad.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.pressable({ showForeign = true }, pressedScale = 0.9f),
                ) {
                    Text(
                        viewModel.foreignCurrency?.let { com.leftovers.app.util.Money(it).symbol } ?: money.symbol,
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (viewModel.foreignCurrency != null) c.accent else c.textTertiary,
                    )
                    Icon(Lucide.ChevronDown, contentDescription = stringResource(R.string.ed_change_currency_cd), tint = c.textTertiary, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                val raw = viewModel.amountText
                val placed = viewModel.cursor
                RollingText(
                    text = display,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = size.sp, lineHeight = (size * 1.1).sp),
                    color = when {
                        raw.isEmpty() -> c.textTertiary
                        viewModel.type == TxType.INCOME && !viewModel.owed -> c.positive
                        else -> c.textPrimary
                    },
                    caretAfter = if (placed != null && raw.isNotEmpty()) AmountCursor.displayAfter(display, raw, placed) else null,
                    caretColor = c.accent,
                    onCharTap = if (raw.isEmpty()) null else { i ->
                        val pos = AmountCursor.rawAfter(display, raw, i)
                        // Tapping where the caret already is hides it again.
                        viewModel.placeCursor(if (pos == placed) null else pos)
                    },
                )
            }
            }
            Spacer(Modifier.height(16.dp))
            // A long note is cut short here rather than pushing the buttons below off screen.
            NotePill(viewModel.note, onClick = { showNote = true }, modifier = Modifier.padding(horizontal = 32.dp).widthIn(max = 320.dp))
            // Someone paying you back, typed as income (or you paying them, as spending): one tap records it in
            // Money owed instead, so it isn't counted twice. Only for a new entry, by the note's name or the amount.
            val owedNow by viewModel.openOwed.collectAsStateWithLifecycle()
            val payback = if (viewModel.isEditing || viewModel.owed || viewModel.transfer || viewModel.amountMinor <= 0) null
            else remember(owedNow, viewModel.note, viewModel.amountMinor, viewModel.type) {
                com.leftovers.app.util.Payback.find(com.leftovers.app.data.noteText(viewModel.note), viewModel.amountMinor, viewModel.type == TxType.INCOME, owedNow)
            }
            viewModel.messageHint?.let { hint ->
                Text(hint, style = MaterialTheme.typography.bodySmall, color = c.warning, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp))
            }
            // Not while it's paid by someone or still to pay: then no money is being handed back.
            if (payback != null && !viewModel.later) {
                val undo = LocalUndo.current
                Spacer(Modifier.height(10.dp))
                Chip(
                    stringResource(if (viewModel.type == TxType.INCOME) R.string.ed_payback_suggest_income else R.string.ed_payback_suggest_expense, payback.person),
                    onClick = {
                        viewModel.recordPayback(payback) { said, restore ->
                            undo.show(said, restore)
                            onClose()
                        }
                    },
                    icon = Lucide.HandCoins,
                    iconTint = c.textSecondary,
                )
            }
            // An envelope budget by #tag: one tap counts this entry in it, instead of typing the tag (#57).
            val envelope by viewModel.envelope.collectAsStateWithLifecycle()
            val envelopeTag = envelope?.envelopeTag
            if (envelopeTag != null && envelope?.envelopeCovers(viewModel.date) == true && viewModel.type == TxType.EXPENSE && !viewModel.owed && !viewModel.transfer) {
                val on = viewModel.inEnvelope(envelopeTag)
                Spacer(Modifier.height(10.dp))
                Chip(
                    stringResource(if (on) R.string.ed_envelope_in else R.string.ed_envelope_add, envelopeTag),
                    onClick = { viewModel.setInEnvelope(envelopeTag, !on) },
                    icon = if (on) Lucide.Check else Lucide.PiggyBank,
                    iconTint = if (on) null else c.textSecondary,
                    selected = on,
                )
            }
            // Its bag (#102): a trip or a party it belongs to, picked here as it's added. Beside it, for spending, how
            // long it's bought to last (#106), so a week's shopping doesn't take all of today's Safe to spend.
            if (!viewModel.owed && !viewModel.transfer) {
                var pickingBag by remember { mutableStateOf(false) }
                var pickingLasts by remember { mutableStateOf(false) }
                val (lastsTip, lastsTipSeen) = com.leftovers.app.ui.components.rememberOnceTip(com.leftovers.app.data.Tips.LASTS)
                val bagList by viewModel.bags.collectAsStateWithLifecycle()
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(
                        viewModel.bag?.let { stringResource(R.string.ed_in_group, it) } ?: stringResource(R.string.ed_group),
                        onClick = { pickingBag = true },
                        icon = Lucide.Layers,
                        iconTint = if (viewModel.bag != null) null else c.textSecondary,
                        selected = viewModel.bag != null,
                    )
                    if (viewModel.type == TxType.EXPENSE) {
                        val lasts = viewModel.lastsDays
                        Chip(
                            if (lasts > 1) stringResource(R.string.ed_lasts_value, localizedLastsLabel(lasts).lowercase(locale)) else stringResource(R.string.ed_lasts),
                            onClick = { pickingLasts = true; lastsTipSeen() },
                            icon = Lucide.CalendarClock,
                            iconTint = if (lasts > 1) null else c.textSecondary,
                            selected = lasts > 1,
                        )
                    }
                }
                // Once, after the update: what Lasts is for. Gone for good once closed or once Lasts is opened.
                if (lastsTip && viewModel.type == TxType.EXPENSE && !viewModel.isEditing) {
                    Spacer(Modifier.height(10.dp))
                    com.leftovers.app.ui.components.OnceTipBubble(stringResource(R.string.ed_tip_lasts_title), stringResource(R.string.ed_tip_lasts_body), lastsTipSeen)
                }
                // Then, once: a friend can have paid it. Gone once closed or once it's picked.
                val (paidByTip, paidByTipSeen) = com.leftovers.app.ui.components.rememberOnceTip(com.leftovers.app.data.Tips.PAID_BY)
                if (!lastsTip && paidByTip && viewModel.type == TxType.EXPENSE && !viewModel.isEditing && !viewModel.paidBy) {
                    Spacer(Modifier.height(10.dp))
                    com.leftovers.app.ui.components.OnceTipBubble(stringResource(R.string.ed_tip_paid_by_title), stringResource(R.string.ed_tip_paid_by_body), paidByTipSeen)
                }
                if (viewModel.paidBy && paidByTip) androidx.compose.runtime.LaunchedEffect(Unit) { paidByTipSeen() }
                if (pickingBag) {
                    BagPicker(viewModel.bag, bagList, onPick = { viewModel.bag = it; pickingBag = false }, onDismiss = { pickingBag = false })
                }
                if (pickingLasts) {
                    val plan by viewModel.plan.collectAsStateWithLifecycle()
                    // Its days stop at the budget month's end, as in Safe to spend, so the month counts all of it.
                    val monthDays = plan?.cycleOf(viewModel.date)?.let { (it.end.toEpochDay() - viewModel.date.toEpochDay() + 1).toInt() } ?: MAX_LASTS_DAYS
                    LastsPicker(viewModel.lastsDays, viewModel.amountMinor, monthDays, onPick = { viewModel.lastsDays = it; pickingLasts = false }, onDismiss = { pickingLasts = false })
                }
            }
            Spacer(Modifier.height(10.dp))
            val buttonsScroll = rememberScrollState()
            if (viewModel.transfer) {
                // A transfer: the account it comes from and the one it goes to, in place of the buttons, with a
                // swap between them (as in most money apps).
                // The swap button stays in the middle, whatever the accounts are called: From fills the left half from
                // the middle out, To the right half.
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        AccountPicker(accounts, viewModel.accountId) { id ->
                            // Picking where it goes as where it comes from swaps them round.
                            if (id == viewModel.transferTo) viewModel.swapTransfer() else viewModel.chooseAccount(id)
                        }
                    }
                    // The same flat glass as the account pills beside it, so the row reads as one piece.
                    Box(
                        Modifier
                            .size(40.dp)
                            .pressable(viewModel::swapTransfer, pressedScale = 0.9f)
                            .clip(CircleShape)
                            .background(c.glass)
                            .border(1.dp, c.borderBottom, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Lucide.ArrowRightLeft, contentDescription = stringResource(R.string.ed_swap_accounts_cd), tint = c.textSecondary, modifier = Modifier.size(18.dp))
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        AccountPicker(accounts, viewModel.transferTo) { id ->
                            if (id == viewModel.accountId) viewModel.swapTransfer() else viewModel.transferTo = id
                        }
                    }
                }
                // Each account now, and after this: what you'd see on its card once it's moved.
                val from = accounts.firstOrNull { it.id == viewModel.accountId }
                val to = accounts.firstOrNull { it.id == viewModel.transferTo }
                val moving = viewModel.totalMinor.coerceAtLeast(0)
                // Kept live while this page is open: the estimates below, and the save, read today's rates.
                val rates by viewModel.rates.collectAsStateWithLifecycle()
                if (from != null && to != null) {
                    // An account in its own currency shows in it ($100.00 → $219.50), with what really leaves or
                    // arrives there: typed in that currency, what's typed in "Arrives as", or today's rate.
                    fun nativeChange(a: AccountWithBalance, incoming: Boolean): Long? {
                        val code = a.currency ?: return null
                        if (viewModel.foreignCurrency == code) return viewModel.amountMinor
                        if (incoming) com.leftovers.app.util.AmountInput.toMinor(viewModel.arrivesText)?.takeIf { it > 0 }?.let { return it }
                        return viewModel.inCurrency(moving, code)
                    }
                    // A saved transfer being changed is already in both balances: take it out first, so the "after"
                    // is with the changed one instead of on top of it. So is an entry being made into a transfer,
                    // which goes when it's saved.
                    fun savedEffect(a: AccountWithBalance): Long {
                        val native = a.currency != null
                        viewModel.editingTransfer?.let { t ->
                            var effect = 0L
                            if (t.toAccountId == a.id) effect += if (native) t.toNativeMinor ?: viewModel.inCurrency(t.amountMinor, a.currency!!) ?: 0 else t.amountMinor
                            if (t.fromAccountId == a.id) effect -= if (native) t.fromNativeMinor ?: viewModel.inCurrency(t.amountMinor, a.currency!!) ?: 0 else t.amountMinor
                            return effect
                        }
                        val e = viewModel.editedEntry?.takeIf { viewModel.isEditing && it.accountId == a.id } ?: return 0
                        val amount = if (native) e.foreignMinor?.takeIf { e.foreignCurrency == a.currency } ?: viewModel.inCurrency(e.amountMinor, a.currency!!) ?: 0 else e.amountMinor
                        return if (e.type == TxType.INCOME) amount else -amount
                    }
                    @Composable
                    fun line(a: AccountWithBalance, incoming: Boolean) {
                        val code = a.currency
                        val m = if (code != null) com.leftovers.app.util.Money(code) else money
                        val now = if (code != null) a.nativeMinor ?: 0L else a.balanceMinor
                        val change = (if (code != null) nativeChange(a, incoming) else moving)?.let { if (incoming) it else -it }
                        val after = change?.let { now - savedEffect(a) + it }
                        Text(
                            if (moving > 0 && after != null) "${a.name}  ${m.format(now)} → ${m.format(after)}" else "${a.name}  ${m.format(now)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (moving > 0 && after != null && after < 0) c.negative else c.textSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).privateAmount(),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    line(from, incoming = false)
                    line(to, incoming = true)
                }
                // Into an account in its own currency: what arrived there, as the bank did it (filled in at today's rate).
                val toCode = to?.currency
                if (toCode != null && viewModel.foreignCurrency != toCode && moving > 0) {
                    val estimate = viewModel.inCurrency(moving, toCode)
                    Spacer(Modifier.height(10.dp))
                    MoneyField(
                        viewModel.arrivesText,
                        { viewModel.arrivesText = it },
                        modifier = Modifier.padding(horizontal = 24.dp),
                        label = if (estimate != null) {
                            stringResource(R.string.ed_transfer_arrives_as_est, to.name, com.leftovers.app.util.Money(toCode).format(estimate))
                        } else {
                            stringResource(R.string.ed_transfer_arrives_as, to.name)
                        },
                        symbol = com.leftovers.app.util.Money(toCode).symbol,
                    )
                }
                // Buttons like the Spending page's: Repeat every month; Pay off a card (or an account below zero) in
                // full; or move All of what's in the From account.
                val payOff = to?.balanceMinor?.takeIf { it < 0 && viewModel.foreignCurrency == null }?.let { -it }
                val all = from?.balanceMinor?.takeIf { it > 0 && from.currency == null && viewModel.foreignCurrency == null }
                // Again: a recent transfer in one tap (its accounts, amount and note), or a note used before. In the
                // same row as the buttons, so the page fits above the dates on any phone.
                val recent by viewModel.recentTransfers.collectAsStateWithLifecycle()
                val notes by viewModel.transferNotes.collectAsStateWithLifecycle()
                val again = if (viewModel.amountMinor <= 0 && viewModel.editingTransfer == null) recent.filter { r -> accounts.any { it.id == r.fromAccountId } && accounts.any { it.id == r.toAccountId } } else emptyList()
                val noteChips = if (viewModel.note.isBlank() && again.isEmpty()) notes else emptyList()
                Spacer(Modifier.height(10.dp))
                val quickScroll = rememberScrollState()
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(quickScroll, enabled = quickScroll.maxValue > 0).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Top,
                ) {
                    if (viewModel.editingTransfer == null && !viewModel.isEditing) NamedRound(
                        Lucide.Repeat,
                        stringResource(R.string.editor_repeat),
                        stringResource(if (viewModel.repeatTransfer) R.string.ed_dont_repeat_cd else R.string.ed_repeat_monthly_cd),
                        { viewModel.repeatTransfer = !viewModel.repeatTransfer },
                        tint = if (viewModel.repeatTransfer) c.onAccent else c.textSecondary,
                        container = if (viewModel.repeatTransfer) c.accent else null,
                    )
                    if (payOff != null) {
                        val on = viewModel.totalMinor == payOff
                        NamedRound(
                            // Tapped again, it's off: the amount clears.
                            Lucide.CreditCard,
                            stringResource(R.string.ed_pay_off),
                            if (on) stringResource(R.string.ed_clear_amount_cd) else stringResource(R.string.ed_pay_off_amount_cd, money.format(payOff)),
                            { viewModel.toggleQuickAmount(payOff, on) },
                            tint = if (on) c.onAccent else c.textSecondary,
                            container = if (on) c.accent else null,
                        )
                    }
                    if (all != null) {
                        val on = viewModel.totalMinor == all
                        NamedRound(
                            Lucide.Wallet,
                            stringResource(R.string.ed_all_of_it),
                            if (on) stringResource(R.string.ed_clear_amount_cd) else stringResource(R.string.ed_move_all_cd, money.format(all)),
                            { viewModel.toggleQuickAmount(all, on) },
                            tint = if (on) c.onAccent else c.textSecondary,
                            container = if (on) c.accent else null,
                        )
                    }
                    // Just the latest, so nothing hangs off the edge of the screen.
                    again.take(1).forEach { r ->
                        val f = accounts.first { it.id == r.fromAccountId }.name
                        val t = accounts.first { it.id == r.toAccountId }.name
                        Chip("$f → $t  ${money.format(r.amountMinor)}", onClick = { viewModel.useAgain(r) }, icon = Lucide.History)
                    }
                    noteChips.take(if (payOff != null || all != null) 1 else 2).forEach { n -> Chip(n, onClick = { viewModel.note = n }) }
                }
                // When it goes, for one that waits; with All of it, what's in the account then, not now.
                val waits = viewModel.editingTransfer == null && !viewModel.isEditing && viewModel.date > LocalDate.now()
                if (viewModel.repeatTransfer || waits) {
                    val everyTitle = editorEveryText(viewModel.transferEvery).replaceFirstChar { it.titlecase(locale) }
                    val base = if (viewModel.repeatTransfer) {
                        val monthName = viewModel.date.month.getDisplayName(java.time.format.TextStyle.FULL, locale)
                        stringResource(R.string.ed_transfer_repeat_summary, everyTitle, dayOfMonthText(viewModel.date.dayOfMonth), monthName)
                    } else {
                        stringResource(R.string.ed_transfer_once_summary, viewModel.date.friendlyLabel())
                    }
                    val withWhole = if (viewModel.allOfIt(viewModel.accountId)) {
                        stringResource(R.string.ed_transfer_whole_suffix, base, from?.name.orEmpty())
                    } else base
                    val fullSummary = if (viewModel.repeatTransfer && viewModel.transferEndsOn != null) {
                        stringResource(R.string.ed_transfer_until_part, withWhole, untilText(LocalDate.parse(viewModel.transferEndsOn!!)))
                    } else withWhole
                    Text(
                        fullSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                    // How often (#83) and until when (#97): an RD's instalments stop on their own.
                    if (viewModel.repeatTransfer) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        ) {
                            Chip(everyTitle, onClick = { pickingCycle = true }, icon = Lucide.Repeat)
                            Chip(
                                viewModel.transferEndsOn?.let { stringResource(R.string.ed_until_date, untilText(LocalDate.parse(it))) } ?: stringResource(R.string.ed_no_end),
                                onClick = { pickingTransferEnd = true },
                                icon = Lucide.Calendar,
                                selected = viewModel.transferEndsOn != null,
                            )
                        }
                    }
                }
            } else
            // Top-aligned outside lent or borrowed, so the account chip lines up with the buttons, their names below.
            // Slides sideways on a narrow phone, where the account and every button don't fit across.
            Row(
                // Scrolls only when it doesn't fit, so on most phones a swipe across it changes page.
                Modifier.horizontalScroll(buttonsScroll, enabled = buttonsScroll.maxValue > 0).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = if (viewModel.owed) Alignment.CenterVertically else Alignment.Top,
            ) {
                if (viewModel.owed) {
                    RoundButton(
                        Lucide.HandCoins,
                        stringResource(R.string.ed_not_owed_cd),
                        viewModel::leaveOwed,
                        size = 40.dp,
                        tint = c.onAccent,
                        container = c.accent,
                    )
                    val lentLabel = stringResource(R.string.ed_i_lent)
                    val borrowedLabel = stringResource(R.string.ed_i_borrowed)
                    SegmentedToggle(
                        options = listOf(true, false),
                        selected = viewModel.lent,
                        label = { if (it) lentLabel else borrowedLabel },
                        onSelect = { viewModel.lent = it },
                        modifier = Modifier.width(200.dp),
                    )
                } else {
                if (accounts.isNotEmpty()) {
                    val expense = viewModel.type == TxType.EXPENSE
                    AccountPicker(
                        accounts, viewModel.accountId,
                        later = stringResource(if (expense) R.string.ed_not_paid_yet else R.string.ed_not_received_yet),
                        laterSelected = viewModel.later && !(expense && viewModel.paidBy),
                        onLater = { viewModel.chooseLater() },
                        // A friend paid it for you: no account, and off what they owe you.
                        paidBy = if (expense) {
                            viewModel.laterParty.trim().takeIf { viewModel.paidBy && it.isNotEmpty() }
                                ?.let { stringResource(R.string.ed_paid_by_person, it) }
                                ?: stringResource(R.string.ed_paid_by_someone)
                        } else null,
                        paidBySelected = expense && viewModel.later && viewModel.paidBy,
                        onPaidBy = { viewModel.chooseLater(byThem = true) },
                    ) { viewModel.chooseAccount(it) }
                }
                run {
                    val repeating = viewModel.repeatMonthly
                    if (!viewModel.isEditing) NamedRound(
                        Lucide.Repeat,
                        stringResource(R.string.editor_repeat),
                        stringResource(if (repeating) R.string.ed_dont_repeat_cd else R.string.ed_repeat_monthly_cd),
                        {
                            viewModel.repeatMonthly = !repeating
                            if (!repeating) {
                                viewModel.leaveLater()
                                viewModel.splits.clear()
                                viewModel.clearPeople()
                            }
                            if (repeating && viewModel.date > LocalDate.now()) viewModel.date = LocalDate.now()
                        },
                        tint = if (repeating) c.onAccent else c.textSecondary,
                        container = if (repeating) c.accent else null,
                    )
                    if (!repeating) {
                        // One button for both kinds of split: with people, or across your own categories.
                        val split = viewModel.splits.isNotEmpty() || (viewModel.people.isNotEmpty() && viewModel.type == TxType.EXPENSE)
                        NamedRound(
                            Lucide.Split,
                            stringResource(R.string.ed_split),
                            stringResource(R.string.ed_split_cd),
                            { showSplit = true },
                            tint = if (split) c.onAccent else c.textSecondary,
                            container = if (split) c.accent else null,
                        )
                    }
                    NamedRound(Lucide.HandCoins, stringResource(R.string.ed_lent_short), stringResource(R.string.ed_tab_owed), { viewModel.selectKind(EntryKind.OWED) }, tint = c.textSecondary)
                }
                }
                val path = viewModel.receiptPath
                if (path == null) {
                    if (viewModel.owed) RoundButton(Lucide.Camera, stringResource(R.string.ed_attach_receipt_cd), { receiptMenu = true }, size = 40.dp, tint = c.textSecondary)
                    else NamedRound(Lucide.Camera, stringResource(R.string.ed_photo), stringResource(R.string.ed_attach_receipt_cd), { receiptMenu = true }, tint = c.textSecondary)
                } else {
                    ReceiptThumb(path, onOpen = { viewReceipt = true })
                }
            }
            // Not paid yet: who it's owed to (or who owes it), picked from people and shops already in Money owed.
            AnimatedVisibility(viewModel.later && !viewModel.owed && !viewModel.transfer, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                val knownPeople by viewModel.knownPeople.collectAsStateWithLifecycle()
                val expense = viewModel.type == TxType.EXPENSE
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val byThem = expense && viewModel.paidBy
                    if (viewModel.needParty) {
                        Text(
                            stringResource(if (byThem) R.string.ed_need_who_paid else if (expense) R.string.ed_need_who_to_pay else R.string.ed_need_who_pays_you),
                            color = c.warning,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 20.dp),
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item {
                            GlassTextField(
                                viewModel.laterParty,
                                viewModel::typeParty,
                                placeholder = stringResource(if (byThem) R.string.ed_placeholder_who_paid else if (expense) R.string.ed_placeholder_to_pay else R.string.ed_placeholder_who_pays),
                                modifier = Modifier.width(210.dp),
                            )
                        }
                        val typed = viewModel.laterParty.trim()
                        items(knownPeople.filter { typed.isEmpty() || (it.contains(typed, ignoreCase = true) && !it.equals(typed, ignoreCase = true)) }.take(8), key = { it.lowercase() }) { name ->
                            Chip(name, onClick = { viewModel.typeParty(name) })
                        }
                    }
                }
            }
            // Lent or borrowed money still comes out of, or goes into, an account.
            if (viewModel.owed && accounts.size > 1) {
                Spacer(Modifier.height(10.dp))
                AccountPicker(accounts, viewModel.accountId) { viewModel.accountId = it }
            }
            viewModel.foreignCurrency?.let { code ->
                Text(
                    if (viewModel.totalMinor > 0) stringResource(R.string.ed_foreign_preview, money.format(viewModel.totalMinor), code, money.symbol, viewModel.rateText)
                    else stringResource(R.string.ed_set_rate_for, code),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary,
                    modifier = Modifier.padding(bottom = 6.dp).pressable({ showForeign = true }, pressedScale = 0.96f),
                )
            }
            val aiConfig by viewModel.aiConfig.collectAsStateWithLifecycle()
            if (aiConfig != null && viewModel.receiptPath != null && !viewModel.owed && !viewModel.transfer) {
                val message = viewModel.receiptMessage
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .then(if (!viewModel.readingReceipt && (message == null || viewModel.receiptFailed)) Modifier.pressable(viewModel::fillFromReceipt, pressedScale = 0.96f) else Modifier),
                ) {
                    Icon(Lucide.Sparkles, contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            viewModel.readingReceipt -> stringResource(R.string.ed_reading_photo)
                            message != null -> message
                            else -> stringResource(R.string.ed_fill_from_photo)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = c.accent,
                    )
                }
            }
            val splitting = viewModel.people.isNotEmpty() && viewModel.type == TxType.EXPENSE && !viewModel.repeatMonthly
            AnimatedVisibility(splitting, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                val share = viewModel.personShare
                Text(
                    if (viewModel.equalSplit) {
                        pluralStringResource(
                            R.plurals.ed_split_people_equal,
                            viewModel.people.size,
                            money.format(viewModel.totalMinor - viewModel.othersOwe),
                            viewModel.people.joinToString(", "),
                            money.format(share),
                        )
                    } else {
                        stringResource(
                            R.string.ed_split_people_custom,
                            money.format(viewModel.totalMinor - viewModel.othersOwe),
                            viewModel.people.joinToString(", ") { "$it ${money.format(viewModel.shareOf(it))}" },
                        )
                    },
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.accent,
                    modifier = Modifier.padding(top = 10.dp, start = 24.dp, end = 24.dp),
                )
            }
            AnimatedVisibility(viewModel.owed, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                val people = viewModel.owedWith
                val shares = viewModel.owedShares()
                val many = people.size > 1
                val names = people.joinToString(", ")
                val byAmount = many && viewModel.owedSplit == OwedSplit.BY_AMOUNT
                val singleAmount = money.format(shares.maxOfOrNull { it.second } ?: viewModel.totalMinor)
                val baseSummary = when {
                    people.isEmpty() || viewModel.totalMinor <= 0 -> stringResource(R.string.ed_owed_summary_empty)
                    byAmount -> shares.joinToString(", ") { "${it.first} ${money.format(it.second)}" }
                    viewModel.lent -> pluralStringResource(R.plurals.ed_owed_summary_lent, people.size, names, singleAmount)
                    else -> pluralStringResource(R.plurals.ed_owed_summary_borrowed, people.size, names, singleAmount)
                }
                Text(
                    if (many && viewModel.totalMinor > 0) stringResource(R.string.ed_tap_to_change_suffix, baseSummary) else baseSummary,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (viewModel.needAmounts) c.warning else c.accent,
                    modifier = Modifier
                        .padding(top = 10.dp, start = 24.dp, end = 24.dp)
                        .then(if (many && viewModel.totalMinor > 0) Modifier.pressable({ showOwedAmounts = true }, pressedScale = 0.96f) else Modifier),
                )
            }
            AnimatedVisibility(viewModel.repeatMonthly, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Text(
                    if (viewModel.date > LocalDate.now()) {
                        stringResource(R.string.ed_repeat_monthly_future, viewModel.date.friendlyLabel(), dayOfMonthText(viewModel.date.dayOfMonth))
                    } else {
                        stringResource(R.string.ed_repeat_monthly_now, dayOfMonthText(viewModel.date.dayOfMonth))
                    },
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.accent,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
        }

        DateStrip(
            selected = viewModel.date,
            onSelect = { viewModel.date = it },
            onOpenCalendar = { showCalendar = true },
        )
        Spacer(Modifier.height(12.dp))

        if (viewModel.transfer) {
            // No category: a transfer isn't spending or income.
        } else if (viewModel.owed) {
            AnimatedVisibility(viewModel.needPerson, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Text(
                    stringResource(if (viewModel.lent) R.string.ed_need_lent_to else R.string.ed_need_borrowed_from),
                    color = c.warning,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
                )
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = sliding,
            ) {
                item {
                    GlassTextField(
                        viewModel.owedName,
                        viewModel::typeName,
                        placeholder = stringResource(if (viewModel.lent) R.string.ed_placeholder_lent_to else R.string.ed_placeholder_borrowed_from),
                        modifier = Modifier.width(170.dp),
                    )
                }
                if (viewModel.owedName.isNotBlank()) {
                    item(key = "add") { Chip(stringResource(R.string.common_add), onClick = viewModel::addTypedName, icon = Lucide.Plus, selected = true) }
                }
                val choices = (viewModel.owedPeople + knownPeople).distinctBy { it.lowercase() }
                items(choices, key = { it.lowercase() }) { name ->
                    val picked = viewModel.owedPeople.any { it.equals(name, ignoreCase = true) }
                    Chip(name, onClick = { viewModel.togglePerson(name) }, icon = if (picked) Lucide.Check else null, selected = picked)
                }
            }
        } else {
        AnimatedVisibility(viewModel.needCategory, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Text(
                stringResource(R.string.ed_need_category),
                color = c.warning,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
            )
        }
        val sorted = remember(categories, history, viewModel.type, viewModel.pinnedCategory) { viewModel.sortedCategories(categories, history) }
        // 50/30/20, when chosen: Needs, Wants or Savings first, then only that group's categories (#39).
        val byBucket by viewModel.pickByBucket.collectAsStateWithLifecycle()
        val grouped = byBucket && viewModel.type == TxType.EXPENSE
        var group by rememberSaveable(viewModel.type) { mutableStateOf<String?>(null) }
        // An entry being changed opens on its category's group.
        LaunchedEffect(grouped, viewModel.categoryId) {
            if (grouped && group == null) sorted.find { it.id == viewModel.categoryId }?.let { group = com.leftovers.app.data.Bucket.of(it).name }
        }
        // In a group, the group's own category ("Needs") is its chip at the start, so it isn't listed again.
        val general = if (grouped && group != null) com.leftovers.app.data.Bucket.general(com.leftovers.app.data.Bucket.valueOf(group!!), categories) else null
        val shown = if (grouped && group != null) sorted.filter { com.leftovers.app.data.Bucket.of(it).name == group && it.id != general?.id } else sorted
        var showAll by rememberSaveable { mutableStateOf(false) }
        if (showAll) {
            AllCategoriesSheet(sorted, viewModel.categoryId, onDismiss = { showAll = false }) {
                viewModel.selectCategory(it)
                showAll = false
            }
        }
        // A category the app chose goes first: brought into view, not left off the edge where the row was.
        val categoryRow = androidx.compose.foundation.lazy.rememberLazyListState()
        LaunchedEffect(viewModel.pinnedCategory) { if (viewModel.pinnedCategory != null) categoryRow.scrollToItem(0) }
        LazyRow(
            state = categoryRow,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = sliding,
        ) {
            if (grouped && group == null) {
                items(com.leftovers.app.data.Bucket.entries, key = { "bucket-${it.name}" }) { b ->
                    // Choosing the group is enough to save: Needs, Wants or Savings on its own. A narrower category is optional.
                    Chip(
                        text = stringResource(bucketLabelRes(b)),
                        onClick = { group = b.name; viewModel.selectBucket(b) },
                        icon = when (b) {
                            com.leftovers.app.data.Bucket.NEED -> Lucide.House
                            com.leftovers.app.data.Bucket.WANT -> Lucide.ShoppingBag
                            com.leftovers.app.data.Bucket.SAVE -> Lucide.PiggyBank
                        },
                        iconTint = c.textSecondary,
                    )
                }
            } else {
                if (grouped) {
                    // The group itself, chosen while no narrower category is; tapped, back to the three groups.
                    item(key = "bucket-back") {
                        Chip(
                            stringResource(bucketLabelRes(com.leftovers.app.data.Bucket.entries.first { it.name == group })),
                            onClick = { group = null },
                            icon = Lucide.ChevronLeft,
                            iconTint = c.textSecondary,
                            selected = general != null && viewModel.categoryId == general.id,
                        )
                    }
                }
            items(shown, key = { it.id }) { cat ->
                Chip(
                    text = cat.name,
                    onClick = { viewModel.selectCategory(cat.id) },
                    icon = CategoryIcons[cat.emoji],
                    iconTint = Color(cat.color),
                    selected = viewModel.categoryId == cat.id,
                )
            }
            }
            // Many categories: all of them at once, in a grid with a search, instead of a long way sideways.
            if (sorted.size > 6) item(key = "all") { Chip(stringResource(R.string.common_all), onClick = { showAll = true }, icon = Lucide.LayoutGrid, iconTint = c.textSecondary) }
            item { Chip(stringResource(R.string.common_edit), onClick = onManageCategories, icon = Lucide.SlidersHorizontal, iconTint = c.textSecondary) }
        }
        }
        Spacer(Modifier.height(14.dp))

        if (!wide) keypad(Modifier.fillMaxWidth())
    }
    if (wide && viewModel.loaded) {
        Box(Modifier.weight(0.85f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
            keypad(Modifier.fillMaxWidth())
        }
    }
    }
    }

    if (showOwedAmounts) {
        GlassSheet(onDismiss = { showOwedAmounts = false }) {
            OwedAmountsBody(viewModel, onDone = { showOwedAmounts = false })
        }
    }

    if (showSplit) {
        val expense = viewModel.type == TxType.EXPENSE
        // Opens on whichever split is already set; with neither, on people, the more common one.
        var withPeople by rememberSaveable { mutableStateOf(expense && (viewModel.people.isNotEmpty() || viewModel.splits.isEmpty())) }
        val header: @Composable () -> Unit = {
            if (expense) {
                val withPeopleLabel = stringResource(R.string.ed_split_with_people)
                val acrossCategoriesLabel = stringResource(R.string.ed_split_across_categories)
                SegmentedToggle(
                    options = listOf(true, false),
                    selected = withPeople,
                    label = { if (it) withPeopleLabel else acrossCategoriesLabel },
                    onSelect = { withPeople = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        GlassSheet(onDismiss = { showSplit = false }) {
            if (withPeople && expense) {
                PeopleBody(
                    total = viewModel.totalMinor,
                    known = knownPeople,
                    viewModel = viewModel,
                    onDismiss = { showSplit = false },
                    header = header,
                )
            } else {
                SplitBody(
                    total = viewModel.totalMinor,
                    mainCategory = categories.find { it.id == viewModel.categoryId },
                    categories = categories.filter { it.type == viewModel.type && !it.hidden },
                    parts = viewModel.splits,
                    onDismiss = { showSplit = false },
                    header = header,
                )
            }
        }
    }

    if (showForeign) {
        ForeignSheet(
            homeCode = money.currency.currencyCode,
            current = viewModel.foreignCurrency,
            currentRate = viewModel.rateText,
            lastRate = viewModel::lastRate,
            onDone = { code, rate ->
                viewModel.useForeign(code, rate)
                showForeign = false
            },
            onDismiss = { showForeign = false },
        )
    }

    if (pickingCycle) {
        GlassSheet(onDismiss = { pickingCycle = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.editor_repeat), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                listOf(1, 3, 6, 12).forEach { months ->
                    val on = viewModel.transferEvery == months
                    Glass(Modifier.fillMaxWidth(), onClick = { viewModel.transferEvery = months; pickingCycle = false }) {
                        com.leftovers.app.ui.components.ListRow(
                            editorEveryText(months).replaceFirstChar { it.titlecase(locale) },
                            subtitle = when (months) {
                                1 -> null
                                12 -> stringResource(R.string.ed_once_a_year)
                                else -> pluralStringResource(R.plurals.ed_times_a_year, 12 / months, 12 / months)
                            },
                            trailing = { if (on) Icon(Lucide.Check, null, tint = c.accent) },
                        )
                    }
                }
            }
        }
    }

    if (pickingTransferEnd) {
        GlassSheet(onDismiss = { pickingTransferEnd = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.ed_ends_title), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                Text(
                    stringResource(R.string.ed_ends_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                Glass(Modifier.fillMaxWidth(), onClick = { viewModel.transferEndsOn = null; pickingTransferEnd = false }) {
                    com.leftovers.app.ui.components.ListRow(stringResource(R.string.ed_no_end), trailing = { if (viewModel.transferEndsOn == null) Icon(Lucide.Check, null, tint = c.accent) })
                }
                Glass(Modifier.fillMaxWidth(), onClick = { pickingEndDay = true }) {
                    com.leftovers.app.ui.components.ListRow(
                        stringResource(R.string.ed_on_a_day),
                        subtitle = viewModel.transferEndsOn?.let { untilText(LocalDate.parse(it)) },
                        leading = { Icon(Lucide.Calendar, null, tint = c.textPrimary) },
                        trailing = { if (viewModel.transferEndsOn != null) Icon(Lucide.Check, null, tint = c.accent) },
                    )
                }
            }
        }
    }
    if (pickingEndDay) {
        DayPickerDialog(
            viewModel.transferEndsOn?.let { LocalDate.parse(it) } ?: viewModel.date.plusYears(1),
            stringResource(R.string.ed_last_day),
            onPick = { d -> viewModel.transferEndsOn = maxOf(d, viewModel.date).toString(); pickingTransferEnd = false },
            onDismiss = { pickingEndDay = false },
            latest = null,
        )
    }

    if (receiptMenu) {
        GlassSheet(onDismiss = { receiptMenu = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.ed_attach_receipt_title), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                Glass(Modifier.fillMaxWidth(), onClick = {
                    receiptMenu = false
                    val (uri, file) = ReceiptStore.newCameraUri(context)
                    cameraFile = file
                    takePhoto.launch(uri)
                }) { com.leftovers.app.ui.components.ListRow(stringResource(R.string.ed_take_photo), leading = { Icon(Lucide.Camera, null, tint = c.textPrimary) }) }
                Glass(Modifier.fillMaxWidth(), onClick = {
                    receiptMenu = false
                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { com.leftovers.app.ui.components.ListRow(stringResource(R.string.ed_choose_from_gallery), leading = { Icon(Lucide.ReceiptText, null, tint = c.textPrimary) }) }
            }
        }
    }

    if (viewReceipt) {
        viewModel.receiptPath?.let { path -> ReceiptViewer(path, onDismiss = { viewReceipt = false }, onRemove = viewModel::removeReceipt) }
    }

    if (showCalendar) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = viewModel.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                // Every day can be tapped; a later day is accepted to schedule the entry, or for a repeating one.
                override fun isSelectableDate(utcTimeMillis: Long) = true
            },
        )
        GlassDatePickerDialog(
            onDismissRequest = { showCalendar = false },
            confirmButton = {
                val picked = pickerState.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                val laterDay = picked != null && !viewModel.canPick(picked)
                TextButton(enabled = !laterDay, onClick = {
                    pickerState.selectedDateMillis?.let { viewModel.date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    showCalendar = false
                }) { Text(stringResource(R.string.common_done), color = if (laterDay) c.textTertiary else c.textPrimary) }
            },
            dismissButton = { TextButton(onClick = { showCalendar = false }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
        ) {
            DatePicker(
                pickerState,
                title = {
                    val picked = pickerState.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    val laterDay = picked != null && !viewModel.canPick(picked)
                    val schedules = picked != null && picked > LocalDate.now() && !viewModel.repeatMonthly && !laterDay
                    if (schedules) {
                        Text(
                            stringResource(R.string.ed_calendar_scheduled_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary,
                            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp),
                        )
                    } else if (laterDay) {
                        Text(
                            stringResource(if (viewModel.isEditing) R.string.ed_calendar_no_future_edit else R.string.ed_calendar_no_future_split_owed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.warning,
                            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp),
                        )
                    } else {
                        Text(stringResource(if (viewModel.repeatMonthly) R.string.ed_calendar_repeat_from else R.string.ed_calendar_which_day), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 24.dp, top = 20.dp))
                    }
                },
                // The dialog's own colour, not see-through: the year list is drawn over the days in this colour.
                colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            )
        }
    }

    if (showNote) {
        // The note's words, and its tags apart from them (#31). They're saved together, as "Dinner #goa".
        val startText = remember { com.leftovers.app.data.noteText(viewModel.note) }
        var draft by rememberSaveable(stateSaver = androidx.compose.ui.text.input.TextFieldValue.Saver) {
            mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(startText, androidx.compose.ui.text.TextRange(startText.length)))
        }
        var tags by rememberSaveable { mutableStateOf(com.leftovers.app.data.hashtags(viewModel.note)) }
        var detailsDraft by rememberSaveable { mutableStateOf(viewModel.details) }
        var tagDraft by rememberSaveable { mutableStateOf("") }
        fun addTag(raw: String) {
            val tag = raw.trim().trimStart('#').lowercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            if (tag.any { it.isLetter() } && tag !in tags) tags = tags + tag
            tagDraft = ""
        }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        GlassAlertDialog(
            onDismissRequest = { showNote = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(30.dp),
            title = { Text(stringResource(R.string.common_note), style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassTextField(
                        draft,
                        { next -> if (next.text.length <= 120) draft = next },
                        placeholder = stringResource(R.string.ed_note_placeholder),
                        focusRequester = focus,
                    )
                    // Anything more (#62): who it was with, an import's purpose line. Shown when the entry is opened, not in lists.
                    GlassTextField(
                        detailsDraft,
                        { detailsDraft = it.take(500) },
                        placeholder = stringResource(R.string.ed_details_placeholder),
                        singleLine = false,
                    )
                    Text(stringResource(R.string.ed_tags_label), style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 6.dp, top = 4.dp))
                    if (tags.isNotEmpty()) {
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            tags.forEach { tag -> Chip("#$tag", { tags = tags - tag }, icon = Lucide.X, selected = true) }
                        }
                    }
                    GlassTextField(
                        tagDraft,
                        { next ->
                            // A space or comma at the end finishes what's typed (one tag, or several typed quickly).
                            if (next.endsWith(' ') || next.endsWith(',')) next.split(' ', ',').forEach { if (it.isNotBlank()) addTag(it) }
                            else tagDraft = next.take(60)
                        },
                        placeholder = stringResource(R.string.ed_tag_placeholder),
                        prefix = "#",
                    )
                    // Tags used before: the ones starting like what's typed, or the most used.
                    val usedTags = remember(history) { history.allTags() }
                    val typed = tagDraft.trim().trimStart('#').lowercase()
                    val matches = usedTags.filter { it !in tags && it.startsWith(typed) && it != typed }.take(6)
                    if (matches.isNotEmpty()) {
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            matches.forEach { tag -> Chip("#$tag", { addTag(tag) }, icon = Lucide.Plus) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    // A #tag typed in the note itself still counts as a tag.
                    val words = com.leftovers.app.data.noteText(draft.text)
                    val all = tags + com.leftovers.app.data.hashtags(draft.text) + listOfNotNull(tagDraft.trim().trimStart('#').lowercase().takeIf { t -> t.any { it.isLetter() } })
                    viewModel.note = com.leftovers.app.data.withTags(words, all).take(160)
                    viewModel.details = detailsDraft.trim()
                    showNote = false
                }) { Text(stringResource(R.string.common_done), color = c.textPrimary) }
            },
            dismissButton = { TextButton(onClick = { showNote = false }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
        )
    }

    if (confirmDelete && viewModel.editingTransfer != null) {
        val transferDeletedMsg = stringResource(R.string.ed_transfer_deleted)
        GlassAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.ed_delete_transfer_title)) },
            text = { Text(stringResource(R.string.ed_delete_transfer_body), color = c.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    Haptics.delete(view)
                    viewModel.deleteTransfer { onSaved(transferDeletedMsg) }
                }) { Text(stringResource(R.string.common_delete), color = c.negative) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
        )
    } else if (confirmDelete) {
        val linked by produceState<RecurringItem?>(null) { value = viewModel.linkedSubscription() }
        var stopRepeating by remember { mutableStateOf(true) }
        GlassAlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(30.dp),
            title = { Text(stringResource(R.string.ed_delete_entry_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.ed_delete_entry_body), color = c.textSecondary)
                    linked?.let { r ->
                        Row(
                            Modifier.fillMaxWidth().pressable({ stopRepeating = !stopRepeating }, pressedScale = 0.98f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(if (r.type == TxType.INCOME) R.string.ed_stop_recurring_income else R.string.ed_stop_subscription, r.name),
                                color = c.textPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = stopRepeating,
                                onCheckedChange = toggleHaptic({ stopRepeating = it }),
                                colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    Haptics.delete(view)
                    viewModel.delete(linked?.takeIf { stopRepeating }, onClose)
                }) { Text(stringResource(R.string.common_delete), color = c.negative) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.common_cancel), color = c.textSecondary) } },
        )
    }
}

/** The note on one line, cut short with "…" when it's long. */
@Composable
private fun NotePill(note: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Row(
        modifier
            .height(40.dp)
            .pressable(onClick, pressedScale = 0.97f)
            .clip(RoundedCornerShape(50))
            .background(c.glass)
            .border(1.dp, c.borderBottom, RoundedCornerShape(50))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The envelope budget's tag has its own chip below, so it isn't repeated here (#57).
        val envelopeTag = LocalEnvelopeTag.current
        val shown = if (envelopeTag == null) note
        else com.leftovers.app.data.withTags(com.leftovers.app.data.noteText(note), com.leftovers.app.data.hashtags(note).filter { it != envelopeTag })
        Icon(Lucide.PenLine, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            shown.ifBlank { stringResource(R.string.ed_add_note) },
            style = MaterialTheme.typography.labelLarge,
            color = if (shown.isBlank()) c.textTertiary else c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The account this entry goes to; tap to pick another. */
@Composable
private fun AccountPicker(
    accounts: List<AccountWithBalance>,
    selectedId: Long?,
    /** With a name, the list ends with a choice for not paid yet: no account until it's settled. */
    later: String? = null,
    laterSelected: Boolean = false,
    onLater: () -> Unit = {},
    /** With a name, also a choice for someone else having paid it: shown on the button when [paidBySelected]. */
    paidBy: String? = null,
    paidBySelected: Boolean = false,
    onPaidBy: () -> Unit = {},
    onSelect: (Long) -> Unit,
) {
    val c = LocalAppColors.current
    var open by remember { mutableStateOf(false) }
    val current = accounts.firstOrNull { it.id == selectedId } ?: accounts.first()
    val showPaidBy = paidBy != null && paidBySelected
    val showLater = later != null && laterSelected && !showPaidBy
    Box {
        Row(
            Modifier
                .height(40.dp)
                .pressable({ open = true }, pressedScale = 0.95f)
                .clip(RoundedCornerShape(50))
                .background(c.glass)
                .border(1.dp, c.borderBottom, RoundedCornerShape(50))
                .padding(start = 12.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showPaidBy) Icon(Lucide.HandCoins, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
            else if (showLater) Icon(Lucide.CalendarClock, contentDescription = null, tint = c.warning, modifier = Modifier.size(16.dp))
            else Icon(CategoryIcons[current.icon], contentDescription = null, tint = Color(current.color), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                if (showPaidBy) paidBy!! else if (showLater) later!! else current.name,
                style = MaterialTheme.typography.labelLarge,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 110.dp),
            )
            Spacer(Modifier.width(4.dp))
            Icon(Lucide.ChevronDown, contentDescription = stringResource(R.string.ed_change_account_cd), tint = c.textTertiary, modifier = Modifier.size(14.dp))
        }
        // A long list (more than six) opens as a sheet with a search, rather than a menu to scroll through.
        if (open && accounts.size > ACCOUNTS_IN_MENU) {
            val paidBySomeone = stringResource(R.string.ed_paid_by_someone)
            AccountSheet(
                accounts, current.id.takeUnless { showLater || showPaidBy }, later = later, laterSelected = showLater, onLater = { onLater(); open = false },
                paidBy = paidBy?.let { paidBySomeone }, paidBySelected = showPaidBy, onPaidBy = { onPaidBy(); open = false },
                onDismiss = { open = false },
            ) {
                onSelect(it)
                open = false
            }
        }
        DropdownMenu(
            expanded = open && accounts.size <= ACCOUNTS_IN_MENU,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            val selectedCd = stringResource(R.string.ed_selected_cd)
            accounts.forEach { a ->
                DropdownMenuItem(
                    // Each with its balance, to see where money can come from.
                    text = {
                        Column {
                            Text(a.name, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                a.shownBalance(LocalMoney.current),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (a.shownNegative) c.negative else c.textSecondary,
                                maxLines = 1,
                                modifier = Modifier.privateAmount(),
                            )
                        }
                    },
                    leadingIcon = { Icon(CategoryIcons[a.icon], contentDescription = null, tint = Color(a.color), modifier = Modifier.size(18.dp)) },
                    trailingIcon = if (a.id == current.id && !showLater && !showPaidBy) {
                        { Icon(Lucide.Check, contentDescription = selectedCd, tint = c.accent, modifier = Modifier.size(18.dp)) }
                    } else {
                        null
                    },
                    onClick = {
                        onSelect(a.id)
                        open = false
                    },
                )
            }
            if (later != null) {
                androidx.compose.material3.HorizontalDivider(color = c.borderBottom)
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(later, color = c.textPrimary, maxLines = 1)
                            Text(stringResource(R.string.ed_settle_later_subtitle), style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 1)
                        }
                    },
                    leadingIcon = { Icon(Lucide.CalendarClock, contentDescription = null, tint = c.warning, modifier = Modifier.size(18.dp)) },
                    trailingIcon = if (showLater) {
                        { Icon(Lucide.Check, contentDescription = selectedCd, tint = c.accent, modifier = Modifier.size(18.dp)) }
                    } else {
                        null
                    },
                    onClick = {
                        onLater()
                        open = false
                    },
                )
            }
            if (paidBy != null) {
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(stringResource(R.string.ed_paid_by_someone), color = c.textPrimary, maxLines = 1)
                            Text(stringResource(R.string.ed_paid_by_subtitle), style = MaterialTheme.typography.labelSmall, color = c.textSecondary, maxLines = 1)
                        }
                    },
                    leadingIcon = { Icon(Lucide.HandCoins, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp)) },
                    trailingIcon = if (showPaidBy) {
                        { Icon(Lucide.Check, contentDescription = selectedCd, tint = c.accent, modifier = Modifier.size(18.dp)) }
                    } else {
                        null
                    },
                    onClick = {
                        onPaidBy()
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun rememberReceiptBitmap(path: String, maxSide: Int): Bitmap? {
    val bitmap by produceState<Bitmap?>(null, path) { value = ReceiptStore.loadPreview(path, maxSide) }
    return bitmap
}

@Composable
/** A photo's thumbnail. Tapping opens it full size, where it can be removed; there's no cross here to hit by mistake. */
internal fun ReceiptThumb(path: String, onOpen: () -> Unit, size: androidx.compose.ui.unit.Dp = 44.dp) {
    val c = LocalAppColors.current
    val bitmap = rememberReceiptBitmap(path, 300)
    Box(
        Modifier
            .size(size)
            .pressable(onOpen)
            .clip(RoundedCornerShape(12.dp))
            .background(c.glass)
            .border(1.dp, glassBorder(c), RoundedCornerShape(12.dp)),
    ) {
        bitmap?.let { Image(it.asImageBitmap(), contentDescription = stringResource(R.string.ed_receipt_thumb_cd), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}

@Composable
/** A photo full screen: pinch to zoom, and with [onRemove], a button to take it off the entry. */
internal fun ReceiptViewer(path: String, onDismiss: () -> Unit, onRemove: (() -> Unit)? = null) {
    val bitmap = rememberReceiptBitmap(path, 2000)
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val zoom = androidx.compose.foundation.gestures.rememberTransformableState { change, pan, _ ->
        scale = (scale * change).coerceIn(1f, 5f)
        offset = if (scale == 1f) androidx.compose.ui.geometry.Offset.Zero else offset + pan
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.94f))) {
            bitmap?.let {
                Image(
                    it.asImageBitmap(),
                    contentDescription = stringResource(R.string.ed_receipt_photo_cd),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 72.dp)
                        .transformable(zoom)
                        .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
                )
            }
            RoundButton(Lucide.X, stringResource(R.string.common_close), onDismiss, modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp), tint = Color.White)
            if (onRemove != null) {
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 20.dp)
                        .pressable({ onRemove(); onDismiss() }, pressedScale = 0.95f)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Lucide.Trash2, contentDescription = null, tint = Color(0xFFF58A8A), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.ed_remove_photo), style = MaterialTheme.typography.labelLarge, color = Color(0xFFF58A8A))
                }
            }
        }
    }
}

/**
 * Horizontal strip of the last few weeks so a forgotten spend can be logged in one tap,
 * plus a button for the full calendar.
 */
@Composable
private fun DateStrip(selected: LocalDate, onSelect: (LocalDate) -> Unit, onOpenCalendar: () -> Unit) {
    val c = LocalAppColors.current
    val today = LocalDate.now()
    val locale = LocalConfiguration.current.locales[0] ?: java.util.Locale.ROOT
    val stripDayFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEE", locale) }
    val todayLabel = stringResource(R.string.common_today)
    // The last few weeks; a day picked from the calendar outside them (a later one, to schedule it) is shown too.
    val days = remember(today, selected) {
        ((0L until 45L).map { today.minusDays(it) } + listOf(selected).filter { it > today || it < today.minusDays(44) }).sortedDescending()
    }
    val listState = rememberLazyListState()
    LaunchedEffect(selected) {
        val index = days.indexOf(selected)
        if (index >= 0) listState.animateScrollToItem((index - 2).coerceAtLeast(0))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        LazyRow(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            reverseLayout = true,
        ) {
            items(days, key = { it.toEpochDay() }) { day ->
                val isSelected = day == selected
                val bg by animateColorAsState(if (isSelected) c.accent else c.glass, label = "dayBg")
                val fg by animateColorAsState(if (isSelected) c.onAccent else c.textPrimary, label = "dayFg")
                Column(
                    Modifier
                        .width(52.dp)
                        .pressable({ onSelect(day) }, pressedScale = 0.93f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(bg)
                        .border(1.dp, glassBorder(c), RoundedCornerShape(18.dp))
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (day == today) todayLabel else day.format(stripDayFormatter),
                        style = MaterialTheme.typography.labelSmall,
                        color = fg.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                    Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, color = fg)
                }
            }
        }
        RoundButton(Lucide.Calendar, stringResource(R.string.ed_pick_date_cd), onOpenCalendar, size = 52.dp, modifier = Modifier.padding(end = 16.dp))
    }
}

/** With several people lent to or borrowed from: the whole amount each, an even split, or each person's own amount. */
@Composable
private fun OwedAmountsBody(viewModel: EditorViewModel, onDone: () -> Unit) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val total = viewModel.totalMinor
    val shares = viewModel.owedShares()
    val byAmount = viewModel.owedSplit == OwedSplit.BY_AMOUNT
    val typed = shares.sumOf { it.second }
    val splitLabels = OwedSplit.entries.associateWith { stringResource(it.labelRes) }
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(if (viewModel.lent) R.string.ed_owed_how_much_each_owes else R.string.ed_owed_how_much_you_owe_each), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
        SegmentedToggle(
            options = OwedSplit.entries,
            selected = viewModel.owedSplit,
            label = { splitLabels[it].orEmpty() },
            onSelect = viewModel::chooseOwedSplit,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            when (viewModel.owedSplit) {
                OwedSplit.EACH -> stringResource(if (viewModel.lent) R.string.ed_owed_each_lent_desc else R.string.ed_owed_each_borrowed_desc, money.format(total))
                OwedSplit.SPLIT -> stringResource(R.string.ed_owed_split_desc, money.format(total))
                OwedSplit.BY_AMOUNT -> stringResource(R.string.ed_owed_by_amount_desc, money.format(total))
            },
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary,
        )
        Glass(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 6.dp)) {
                shares.forEachIndexed { i, (name, amount) ->
                    if (i > 0) com.leftovers.app.ui.components.RowDivider()
                    com.leftovers.app.ui.components.ListRow(
                        name,
                        trailing = {
                            if (byAmount) {
                                MoneyField(viewModel.owedAmounts[name].orEmpty(), { viewModel.typeOwedAmount(name, it) }, Modifier.width(132.dp))
                            } else {
                                Text(money.format(amount), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            }
                        },
                    )
                }
            }
        }
        if (byAmount && typed != total) {
            Text(
                if (typed < total) stringResource(R.string.ed_owed_remaining, money.format(total - typed))
                else stringResource(R.string.ed_owed_over, money.format(typed - total), money.format(total)),
                style = MaterialTheme.typography.bodySmall,
                color = c.negative,
            )
        }
        PrimaryButton(stringResource(R.string.common_done), onDone, Modifier.fillMaxWidth())
    }
}

/** Moves parts of the amount into other categories; the main category keeps the rest. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SplitBody(
    total: Long,
    mainCategory: Category?,
    categories: List<Category>,
    parts: MutableList<SplitPart>,
    onDismiss: () -> Unit,
    header: @Composable () -> Unit,
) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    var pick by rememberSaveable { mutableStateOf<Long?>(null) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var partNote by rememberSaveable { mutableStateOf("") }
    // A part taken back into the fields to change it: the saved entry it is, so saving updates it.
    var changingId by rememberSaveable { mutableStateOf(0L) }
    val amountFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val rest = total - parts.sumOf { it.amountMinor }
    val partMinor = AmountInput.toMinor(amountText) ?: 0L
    // After Add part: the keyboard closes and the list scrolls into view, with the new part in it,
    // instead of the form jumping down under the keyboard as the list grows.
    val scroll = rememberScrollState()
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    run {
        Column(
            Modifier.verticalScroll(scroll).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            header()
            Text(
                if (total > 0) stringResource(R.string.ed_split_amount_categories, money.format(total)) else stringResource(R.string.ed_split_categories_title),
                style = MaterialTheme.typography.headlineSmall,
                color = c.textPrimary,
            )
            if (total <= 0) {
                Text(stringResource(R.string.ed_split_type_first), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                return@Column
            }
            Text(
                stringResource(R.string.ed_split_categories_desc),
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            Glass(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    com.leftovers.app.ui.components.ListRow(
                        mainCategory?.name ?: stringResource(R.string.ed_main_category),
                        subtitle = stringResource(if (mainCategory == null) R.string.ed_pick_on_add_screen else R.string.ed_keeps_the_rest),
                        leading = { if (mainCategory != null) CategoryIcon(mainCategory.emoji, mainCategory.color, size = 38.dp) },
                        trailing = { Text(money.format(rest), style = MaterialTheme.typography.titleSmall, color = if (rest > 0) c.textPrimary else c.negative) },
                    )
                    parts.forEachIndexed { i, part ->
                        val cat = categories.find { it.id == part.categoryId }
                        com.leftovers.app.ui.components.RowDivider()
                        com.leftovers.app.ui.components.ListRow(
                            cat?.name ?: stringResource(R.string.common_category),
                            onClick = {
                                pick = part.categoryId
                                amountText = AmountInput.fromMinor(part.amountMinor)
                                partNote = part.note
                                changingId = part.id
                                parts.removeAt(i)
                            },
                            subtitle = part.note.ifBlank { null },
                            leading = { if (cat != null) CategoryIcon(cat.emoji, cat.color, size = 38.dp) },
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(money.format(part.amountMinor), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    RoundButton(Lucide.X, stringResource(R.string.ed_remove_part_cd), { parts.removeAt(i) }, size = 32.dp, tint = c.textTertiary)
                                }
                            },
                        )
                    }
                }
            }
            com.leftovers.app.ui.components.CategoryWheel(categoryChoices(categories.filter { it.id != mainCategory?.id }), pick, { pick = it }, label = stringResource(R.string.ed_add_a_part))
            val canAdd = pick != null && partMinor > 0 && partMinor < rest
            fun addPart() {
                // Read now, not when this was made: the keyboard's ✓ can hold on to an older copy of it.
                val id = pick ?: return
                val amount = AmountInput.toMinor(amountText) ?: 0L
                if (amount <= 0 || amount >= total - parts.sumOf { it.amountMinor }) return
                val text = partNote.trim()
                // The same category and note again adds to that part; another note is a part of its own.
                val existing = parts.indexOfFirst { it.categoryId == id && it.note == text }
                if (existing >= 0) parts[existing] = parts[existing].copy(amountMinor = parts[existing].amountMinor + amount)
                else parts += SplitPart(id, amount, text, changingId)
                amountText = ""
                partNote = ""
                changingId = 0L
                pick = null
                focus.clearFocus()
                keyboard?.hide()
                scope.launch { scroll.animateScrollTo(0) }
            }
            // The keyboard's ✓ adds the part too, so Add part can stay under the field even while the keyboard covers it.
            GlassTextField(
                partNote, { partNote = it.take(80) }, placeholder = stringResource(R.string.ed_part_note_placeholder), modifier = Modifier.fillMaxWidth(),
                onDone = { runCatching { amountFocus.requestFocus() } },
            )
            MoneyField(amountText, { amountText = it }, label = stringResource(R.string.ed_part_amount_label), focusRequester = amountFocus, onDone = ::addPart)
            PrimaryButton(stringResource(if (changingId != 0L) R.string.ed_save_part else R.string.ed_add_part), ::addPart, Modifier.fillMaxWidth(), enabled = canAdd)
            if (rest <= 0) {
                Text(
                    stringResource(R.string.ed_parts_exceed, mainCategory?.name ?: stringResource(R.string.ed_the_main_category)),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.negative,
                )
            }
            SecondaryButton(stringResource(R.string.common_done), onDismiss, Modifier.fillMaxWidth())
        }
    }
}

/** Who shares this expense. It's split equally; your share stays your expense and theirs goes to Money owed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeopleBody(total: Long, known: List<String>, viewModel: EditorViewModel, onDismiss: () -> Unit, header: @Composable () -> Unit) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val people = viewModel.people
    var newName by rememberSaveable { mutableStateOf("") }
    fun toggle(name: String) {
        val at = people.indexOfFirst { it.equals(name, ignoreCase = true) }
        if (at >= 0) people.removeAt(at) else people += name
    }
    fun addTyped() {
        val name = newName.trim().take(30)
        if (name.isNotEmpty() && people.none { it.equals(name, ignoreCase = true) }) people += name
        newName = ""
    }

    run {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            header()
            Text(
                if (total > 0) stringResource(R.string.ed_split_amount_with, money.format(total)) else stringResource(R.string.ed_split_with_title),
                style = MaterialTheme.typography.headlineSmall,
                color = c.textPrimary,
            )
            Text(
                stringResource(R.string.ed_split_people_desc),
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            val choices = (known + people).distinctBy { it.lowercase() }
            if (choices.isNotEmpty()) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.forEach { name ->
                        val picked = people.any { it.equals(name, ignoreCase = true) }
                        Chip(name, onClick = { toggle(name) }, icon = if (picked) Lucide.Check else null, selected = picked)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassTextField(newName, { newName = it.take(30) }, placeholder = stringResource(R.string.ed_add_name_placeholder), modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Chip(stringResource(R.string.common_add), ::addTyped, icon = Lucide.Plus, selected = newName.isNotBlank())
            }
            if (people.isNotEmpty() && total > 0) {
                val equallyLabel = stringResource(R.string.ed_equally)
                val byAmountLabel = stringResource(R.string.ed_owed_split_by_amount)
                SegmentedToggle(
                    options = listOf(true, false),
                    selected = viewModel.equalSplit,
                    label = { if (it) equallyLabel else byAmountLabel },
                    onSelect = { equal ->
                        // Typing amounts starts from the equal shares.
                        if (!equal && viewModel.equalSplit) people.forEach { viewModel.customShares[it] = AmountInput.fromMinor(viewModel.personShare) }
                        viewModel.equalSplit = equal
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                val yours = total - viewModel.othersOwe
                Glass(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        com.leftovers.app.ui.components.ListRow(
                            stringResource(R.string.ed_you),
                            subtitle = stringResource(if (viewModel.equalSplit) R.string.ed_your_expense else R.string.ed_keeps_the_rest),
                            trailing = { Text(money.format(yours), style = MaterialTheme.typography.titleSmall, color = if (yours > 0) c.textPrimary else c.negative) },
                        )
                        val owesYouLabel = stringResource(R.string.ed_owes_you)
                        people.forEach { name ->
                            com.leftovers.app.ui.components.RowDivider()
                            com.leftovers.app.ui.components.ListRow(
                                name,
                                subtitle = owesYouLabel,
                                trailing = {
                                    if (viewModel.equalSplit) {
                                        Text(money.format(viewModel.personShare), style = MaterialTheme.typography.titleSmall, color = c.positive)
                                    } else {
                                        MoneyField(viewModel.customShares[name].orEmpty(), { viewModel.customShares[name] = it }, Modifier.width(132.dp))
                                    }
                                },
                            )
                        }
                    }
                }
                if (yours <= 0) {
                    Text(stringResource(R.string.ed_split_people_over), style = MaterialTheme.typography.bodySmall, color = c.negative)
                }
            } else if (total <= 0) {
                Text(stringResource(R.string.ed_split_people_type_first), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (people.isNotEmpty()) {
                    SecondaryButton(stringResource(R.string.ed_dont_split), {
                        viewModel.clearPeople()
                        onDismiss()
                    }, Modifier.weight(1f))
                }
                PrimaryButton(stringResource(R.string.common_done), onDismiss, Modifier.weight(1f))
            }
        }
    }
}

/**
 * Travel mode: type the amount in another currency, at a rate you set ("1 AED = ₹22.70"). It's saved in your
 * own currency, with the original amount kept alongside. Nothing is looked up online.
 */
@Composable
private fun ForeignSheet(
    homeCode: String,
    current: String?,
    currentRate: String,
    lastRate: suspend (String) -> String,
    onDone: (code: String?, rate: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalAppColors.current
    val home = LocalMoney.current
    var code by rememberSaveable { mutableStateOf(current) }
    var rate by rememberSaveable { mutableStateOf(currentRate) }
    var picking by rememberSaveable { mutableStateOf(current == null) }
    val scope = rememberCoroutineScope()
    val valid = rate.toBigDecimalOrNull()?.let { it.signum() > 0 } == true

    GlassSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.ed_foreign_title), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            val chosen = code
            if (picking || chosen == null) {
                Text(
                    stringResource(R.string.ed_foreign_pick_desc, homeCode),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                CurrencyList(chosen ?: "", { option ->
                    if (option.code == homeCode) {
                        onDone(null, "")
                    } else {
                        code = option.code
                        picking = false
                        scope.launch { rate = lastRate(option.code) }
                    }
                }, Modifier.heightIn(max = 420.dp))
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ed_foreign_rate_prefix, chosen), style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Spacer(Modifier.width(10.dp))
                    GlassTextField(
                        rate,
                        { raw -> if (raw.length <= 12 && raw.all { it.isDigit() || it == '.' } && raw.count { it == '.' } <= 1) rate = raw },
                        placeholder = "0",
                        prefix = home.symbol,
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    stringResource(R.string.ed_foreign_rate_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                PrimaryButton(stringResource(R.string.ed_use_currency, chosen), { onDone(chosen, rate.trim()) }, Modifier.fillMaxWidth(), enabled = valid)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton(stringResource(R.string.ed_other_currency), { picking = true }, Modifier.weight(1f))
                    SecondaryButton(stringResource(R.string.ed_back_to_currency, homeCode), { onDone(null, "") }, Modifier.weight(1f))
                }
            }
        }
    }
}

/** Every category at once, most used first, in a grid with a search: for when there are too many to scroll through. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AllCategoriesSheet(categories: List<Category>, selected: Long?, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val c = LocalAppColors.current
    var query by rememberSaveable { mutableStateOf("") }
    val found = categories.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.ed_categories_title), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            GlassTextField(query, { query = it.take(24) }, placeholder = stringResource(R.string.common_search))
            if (found.isEmpty()) {
                Text(stringResource(R.string.ed_no_category_found), style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(start = 6.dp))
            }
            // Turning the wheel only marks one; the button takes it, so passing a category doesn't close the sheet.
            var pick by rememberSaveable { mutableStateOf(selected) }
            com.leftovers.app.ui.components.CategoryWheel(categoryChoices(found), pick, { pick = it })
            val picked = found.firstOrNull { it.id == pick }
            PrimaryButton(picked?.let { stringResource(R.string.ed_use_category, it.name) } ?: stringResource(R.string.ed_choose_category), { picked?.let { onPick(it.id) } }, Modifier.fillMaxWidth(), enabled = picked != null)
        }
    }
}

/** More accounts than this, and choosing one opens [AccountSheet] instead of a menu. */
private const val ACCOUNTS_IN_MENU = 6

/** Every account, with its balance and a search, for someone with many of them. */
@Composable
private fun AccountSheet(
    accounts: List<AccountWithBalance>,
    selected: Long?,
    later: String? = null,
    laterSelected: Boolean = false,
    onLater: () -> Unit = {},
    paidBy: String? = null,
    paidBySelected: Boolean = false,
    onPaidBy: () -> Unit = {},
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    var query by rememberSaveable { mutableStateOf("") }
    val found = accounts.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
    val selectedCd = stringResource(R.string.ed_selected_cd)
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.ed_accounts_title), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            GlassTextField(query, { query = it.take(30) }, placeholder = stringResource(R.string.common_search))
            if (found.isEmpty()) {
                Text(stringResource(R.string.ed_no_account_found), style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(start = 6.dp))
            }
            Glass(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    found.forEachIndexed { i, a ->
                        if (i > 0) com.leftovers.app.ui.components.RowDivider(inset = 16.dp)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .pressable({ onPick(a.id) }, pressedScale = 0.985f)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(CategoryIcons[a.icon], contentDescription = null, tint = Color(a.color), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(a.name, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(
                                a.shownBalance(money),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (a.shownNegative) c.negative else c.textSecondary,
                                maxLines = 1,
                                modifier = Modifier.padding(start = 8.dp).privateAmount(),
                            )
                            if (a.id == selected) {
                                Spacer(Modifier.width(8.dp))
                                Icon(Lucide.Check, contentDescription = selectedCd, tint = c.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            if (later != null) {
                Glass(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().pressable(onLater, pressedScale = 0.985f).padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Lucide.CalendarClock, contentDescription = null, tint = c.warning, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(later, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                            Text(stringResource(R.string.ed_settle_later_subtitle), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                        if (laterSelected) Icon(Lucide.Check, contentDescription = selectedCd, tint = c.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (paidBy != null) {
                Glass(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().pressable(onPaidBy, pressedScale = 0.985f).padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Lucide.HandCoins, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(paidBy, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                            Text(stringResource(R.string.ed_paid_by_subtitle), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                        if (paidBySelected) Icon(Lucide.Check, contentDescription = selectedCd, tint = c.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

/** A round button with its name under it, so what the add screen's buttons do doesn't have to be guessed. */
@Composable
private fun NamedRound(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    name: String,
    description: String,
    onClick: () -> Unit,
    tint: Color,
    container: Color? = null,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        RoundButton(icon, description, onClick, size = 40.dp, tint = tint, container = container)
        Text(name, style = MaterialTheme.typography.labelSmall, color = LocalAppColors.current.textSecondary, maxLines = 1)
    }
}

/**
 * Which account an entry is saved to (#67), from the accounts in the order the account button lists them: the one
 * [picked], if it still exists; one picked that's gone, the first (as the button then shows); none picked yet, the
 * account Home shows, else the default one, else the first.
 */
internal fun settleAccount(picked: Long?, known: List<Long>, home: Long?, default: Long): Long? = when {
    picked != null && picked in known -> picked
    picked != null -> known.firstOrNull()
    else -> home?.takeIf { it in known } ?: default.takeIf { it in known } ?: known.firstOrNull()
}

/** 1st, 2nd, 3rd, 11th, 21st... */
internal fun Int.ordinalText(): String = toString() + when {
    this % 100 in 11..13 -> "th"
    this % 10 == 1 -> "st"
    this % 10 == 2 -> "nd"
    this % 10 == 3 -> "rd"
    else -> "th"
}

/** The longest an entry can be spread over (#106): a budget month. */
internal const val MAX_LASTS_DAYS = 31

/** How long it lasts, said as people say it: "A week", "2 weeks", "10 days". */
internal fun lastsLabel(days: Int): String = when (days) {
    1 -> "Just today"
    7 -> "A week"
    14 -> "2 weeks"
    30 -> "A month"
    else -> "$days days"
}

@StringRes
private fun bucketLabelRes(bucket: com.leftovers.app.data.Bucket): Int = when (bucket) {
    com.leftovers.app.data.Bucket.NEED -> R.string.ed_bucket_need
    com.leftovers.app.data.Bucket.WANT -> R.string.ed_bucket_want
    com.leftovers.app.data.Bucket.SAVE -> R.string.ed_bucket_save
}

@StringRes
private fun ordinalRes(day: Int): Int = when {
    day % 100 in 11..13 -> R.string.ed_ordinal_th
    day % 10 == 1 -> R.string.ed_ordinal_st
    day % 10 == 2 -> R.string.ed_ordinal_nd
    day % 10 == 3 -> R.string.ed_ordinal_rd
    else -> R.string.ed_ordinal_th
}

private fun dayOfMonthText(context: Context, day: Int): String = context.getString(ordinalRes(day), day)

@Composable
private fun dayOfMonthText(day: Int): String = stringResource(ordinalRes(day), day)

private fun joinWithAnd(context: Context, items: List<String>): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    else -> context.getString(R.string.ed_and_join, items.dropLast(1).joinToString(", "), items.last())
}

private fun editorEveryText(context: Context, months: Int): String = when {
    months <= 1 -> context.getString(R.string.ed_every_month)
    months == 12 -> context.getString(R.string.ed_every_year)
    months % 12 == 0 -> context.resources.getQuantityString(R.plurals.ed_every_n_years, months / 12, months / 12)
    else -> context.resources.getQuantityString(R.plurals.ed_every_n_months, months, months)
}

@Composable
private fun editorEveryText(months: Int): String = when {
    months <= 1 -> stringResource(R.string.ed_every_month)
    months == 12 -> stringResource(R.string.ed_every_year)
    months % 12 == 0 -> pluralStringResource(R.plurals.ed_every_n_years, months / 12, months / 12)
    else -> pluralStringResource(R.plurals.ed_every_n_months, months, months)
}

@Composable
private fun localizedLastsLabel(days: Int): String = when (days) {
    1 -> stringResource(R.string.ed_lasts_just_today)
    7 -> stringResource(R.string.ed_lasts_a_week)
    14 -> stringResource(R.string.ed_lasts_two_weeks)
    30 -> stringResource(R.string.ed_lasts_a_month)
    else -> pluralStringResource(R.plurals.ed_lasts_n_days, days, days)
}

/**
 * How long an entry is bought to last (#106), like a week of groceries: Safe to spend takes an even share of it on
 * each of those days. The strip shows those days, filling as more are picked, with what each one takes.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun LastsPicker(current: Int, amountMinor: Long, monthDays: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    val money = LocalMoney.current
    val locale = LocalConfiguration.current.locales[0] ?: java.util.Locale.ROOT
    var days by remember { mutableStateOf(current) }
    var custom by remember { mutableStateOf(if (current in listOf(1, 3, 7, 14, 30)) "" else current.toString()) }
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(c.accent), contentAlignment = Alignment.Center) {
                    Icon(Lucide.CalendarClock, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.ed_lasts_title), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                    Text(stringResource(R.string.ed_lasts_desc), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
            }
            val spread = days.coerceAtMost(monthDays.coerceAtLeast(1))
            LastsStrip(days, spread)
            val share = if (amountMinor > 0) amountMinor / spread else 0L
            Text(
                when {
                    spread <= 1 && days > 1 -> stringResource(R.string.ed_lasts_month_ends_today)
                    days <= 1 -> stringResource(R.string.ed_lasts_all_today)
                    share > 0 && spread < days -> pluralStringResource(R.plurals.ed_lasts_share_left, spread, money.format(share), spread)
                    share > 0 -> pluralStringResource(R.plurals.ed_lasts_share_days, days, money.format(share), days)
                    spread < days -> pluralStringResource(R.plurals.ed_lasts_part_left, spread, spread)
                    else -> pluralStringResource(R.plurals.ed_lasts_part_days, days, days)
                },
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
            )
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 3, 7, 14, 30).forEach { d ->
                    Chip(localizedLastsLabel(d), { days = d; custom = "" }, icon = if (d == days) Lucide.Check else null, selected = d == days)
                }
            }
            GlassTextField(
                custom,
                { t ->
                    // More than a month is held at a month, so the box and the button always say the same.
                    val n = t.filter { it.isDigit() }.take(2).toIntOrNull()
                    custom = n?.coerceAtMost(MAX_LASTS_DAYS)?.toString() ?: ""
                    if (n != null && n >= 1) days = n.coerceAtMost(MAX_LASTS_DAYS)
                },
                placeholder = stringResource(R.string.ed_lasts_custom_placeholder, MAX_LASTS_DAYS),
                keyboardType = KeyboardType.Number,
                onDone = { onPick(days) },
            )
            PrimaryButton(
                if (days > 1) stringResource(R.string.ed_lasts_value, localizedLastsLabel(days).lowercase(locale)) else stringResource(R.string.ed_lasts_just_today),
                { onPick(days) },
                Modifier.fillMaxWidth(),
                icon = Lucide.Check,
            )
        }
    }
}

/**
 * The days it's spread over, one bar each. The days that take a share fill one after another from today; days
 * picked past the budget month's end stay empty and faint, after a mark where the month ends, as they take nothing.
 */
@Composable
private fun LastsStrip(days: Int, spread: Int) {
    val c = LocalAppColors.current
    val shown = maxOf(days, 7).coerceAtMost(MAX_LASTS_DAYS)
    val gap = if (shown > 14) 2.dp else 4.dp
    Row(Modifier.fillMaxWidth().height(34.dp), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
        repeat(shown) { i ->
            val on = i < spread
            val past = i in spread until days
            if (past && i == spread) {
                // Where the budget month ends.
                Box(Modifier.width(2.dp).fillMaxHeight().clip(RoundedCornerShape(1.dp)).background(c.textSecondary))
            }
            // Each lit day follows the one before it, so a longer pick runs out from today.
            val fill by androidx.compose.animation.core.animateFloatAsState(
                if (on) 1f else 0f,
                androidx.compose.animation.core.tween(durationMillis = 220, delayMillis = if (on) i * 18 else 0),
                label = "lastsDay",
            )
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(if (past) c.glass.copy(alpha = c.glass.alpha * 0.45f) else c.glass))
                if (fill > 0f) {
                    Box(Modifier.fillMaxWidth().fillMaxHeight(fill).clip(RoundedCornerShape(6.dp)).background(c.accent))
                }
            }
        }
    }
}

/** Which bag an entry goes in (#102): one already there, a new one by name, or none. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun BagPicker(current: String?, bags: List<String>, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    var name by remember { mutableStateOf("") }
    val chosen = com.leftovers.app.data.bagName(name, bags)
    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(c.accent), contentAlignment = Alignment.Center) {
                    Icon(Lucide.Layers, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.ed_group_title), style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                    Text(stringResource(R.string.ed_group_desc), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
            }
            if (bags.isNotEmpty()) {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    bags.forEach { b ->
                        Chip(b, { onPick(b) }, icon = if (b == current) Lucide.Check else Lucide.Layers, selected = b == current)
                    }
                }
            }
            GlassTextField(name, { name = it }, placeholder = stringResource(if (bags.isEmpty()) R.string.ed_group_placeholder_empty else R.string.ed_group_placeholder_new), onDone = { chosen?.let(onPick) })
            PrimaryButton(chosen?.let { stringResource(R.string.ed_add_to_group_named, it) } ?: stringResource(R.string.ed_add_to_group), { chosen?.let(onPick) }, Modifier.fillMaxWidth(), icon = Lucide.Layers, enabled = chosen != null)
            if (current != null) SecondaryButton(stringResource(R.string.ed_not_in_group), { onPick(null) }, Modifier.fillMaxWidth())
        }
    }
}
