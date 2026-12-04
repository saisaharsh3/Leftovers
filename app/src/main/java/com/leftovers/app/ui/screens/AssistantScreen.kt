package com.leftovers.app.ui.screens

import com.leftovers.app.ui.components.toggleHaptic
import androidx.activity.compose.LocalActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.leftovers.app.ui.components.appear
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.luminance
import com.leftovers.app.ui.components.glassSurface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leftovers.app.AppContainer
import com.leftovers.app.ai.AiException
import com.leftovers.app.ai.AiProvider
import com.leftovers.app.ai.AssistantConfig
import com.leftovers.app.ai.AssistantPrivacy
import com.leftovers.app.ai.AssistantSettings
import com.leftovers.app.ai.AssistantTools
import com.leftovers.app.ai.ChangeKind
import com.leftovers.app.ai.ChatSession
import com.leftovers.app.ai.ModelTurn
import com.leftovers.app.ai.Prepared
import com.leftovers.app.ai.ProposedChange
import com.leftovers.app.ai.ToolCall
import com.leftovers.app.ai.ToolOutcome
import com.leftovers.app.ai.chatSession
import com.leftovers.app.ai.listModels
import com.leftovers.app.ai.requireHttps
import com.leftovers.app.ai.testConnection
import com.leftovers.app.ui.AppViewModelProvider
import com.leftovers.app.ui.components.Chip
import com.leftovers.app.ui.components.Glass
import com.leftovers.app.ui.components.GlassScreen
import com.leftovers.app.ui.components.IconTile
import com.leftovers.app.ui.components.PrimaryButton
import com.leftovers.app.ui.components.RoundButton
import com.leftovers.app.ui.components.SecondaryButton
import com.leftovers.app.util.friendlyLabel
import com.leftovers.app.ui.components.SegmentedToggle
import com.leftovers.app.ui.components.frosted
import com.leftovers.app.ui.components.pressable
import com.leftovers.app.ui.icons.Lucide
import com.leftovers.app.ui.theme.LocalAppColors
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.sync.withLock

sealed interface ChatItem {
    val key: Long

    /** [photo]: a photo went with it (kept for a saved chat, where the picture itself isn't); [file]: an attached file's name. */
    data class User(override val key: Long, val text: String, val image: android.graphics.Bitmap? = null, val file: String? = null, val photo: Boolean = image != null) : ChatItem
    data class Bot(override val key: Long, val text: String) : ChatItem
    /** [warning]: what looks off about it, said on its card while it waits. */
    data class Change(override val key: Long, val kind: ChangeKind, val summary: String, val state: ChangeState, val warning: String? = null) : ChatItem

    /** What the AI looked at to answer, e.g. "Looked at totals for 1–31 Oct". */
    data class Seen(override val key: Long, val text: String) : ChatItem

    /** A chart the AI asked for, drawn from the user's entries. */
    data class Chart(override val key: Long, val chart: com.leftovers.app.ai.ChartData) : ChatItem

    /** A file the AI made, waiting in the app's cache for the user to Save or Share it. */
    data class File(override val key: Long, val file: com.leftovers.app.ai.Attachment.File) : ChatItem

    /** Small grey line, e.g. what the AI looked at; [error] lines are red. */
    data class Note(override val key: Long, val text: String, val error: Boolean = false) : ChatItem
}

enum class ChangeState { PENDING, APPLIED, CANCELLED, FAILED }

/**
 * Runs the conversation: sends the user's message, answers the AI's lookups, and holds every
 * change it proposes until the user taps Apply or Cancel. Nothing is stored after the screen closes.
 */
class AssistantViewModel(private val container: AppContainer, private val assistant: AssistantSettings) : ViewModel() {
    val config = assistant.config
    val privacy = assistant.privacy
    val items = mutableStateListOf<ChatItem>()
    var busy by mutableStateOf(false)
        private set
    /** Changes waiting for Apply/Cancel; the chat input is locked until they're decided. */
    var waiting by mutableIntStateOf(0)
    /** Of those waiting, how many "Confirm all" takes: every one but deletes, which are confirmed one at a time. */
    var confirmable by mutableIntStateOf(0)
        private set
    /** A page the chat asked to open ("open subscriptions"), for the screen to go to; cleared once it has. */
    var openRequest by mutableStateOf<com.leftovers.app.ai.OpenTarget?>(null)

    private var nextKey = 0L
    private val decisions = kotlinx.coroutines.sync.Mutex()
    private var session: ChatSession? = null
    private var tools: AssistantTools? = null
    private val results = mutableListOf<ToolOutcome>()
    private val pending = mutableMapOf<Long, Pair<ToolCall, ProposedChange>>()
    private var rounds = 0
    private var changesThisMessage = 0
    /** A page was opened for this message: only the first, so a later one can't pull the user away again. */
    private var openedThisMessage = false
    private var deletesThisMessage = 0

    private fun counted() {
        waiting = pending.size
        confirmable = pending.values.count { it.second.kind != com.leftovers.app.ai.ChangeKind.DELETE }
    }
    /** The request being answered, so Stop can cancel it. */
    private var job: Job? = null

    /** Chats kept on this phone to come back to. */
    val store = com.leftovers.app.ai.ChatStore(container.appContext)
    /** This chat's id in [store]; a new one for each new chat. */
    private var chatId = System.currentTimeMillis()
    /** Which saved chat is open, to mark it in the list of chats. */
    val openChatId: Long get() = chatId
    /**
     * The chat so far, for an AI that hasn't seen it: after switching AI, or opening a saved chat. It becomes that AI's
     * own earlier messages when it starts.
     */
    private var carry: List<com.leftovers.app.ai.PastTurn>? = null
    private var lastPrivacy = privacy.value
    /** Messages up to this key were there already (a saved chat opened): they don't animate in. */
    var settledKey by androidx.compose.runtime.mutableLongStateOf(-1L)
        private set

    init {
        // The phone's own AI takes a few seconds to start after the app opens: begin now, so it's ready by the
        // first question.
        viewModelScope.launch {
            config.collect { if (it?.provider == AiProvider.ON_DEVICE) com.leftovers.app.ai.OnDevice.warmUp() }
        }
        // Another AI (or model, or key): the chat stays, and the new one gets a short recap of it with the next message.
        // A privacy setting changed: the chat stays on screen, but nothing from it is sent under the old rules.
        viewModelScope.launch {
            combine(config, privacy) { c, p -> c to p }.drop(1).collect { (c, p) ->
                val privacyChanged = p != lastPrivacy
                lastPrivacy = p
                if (busy) { job?.cancel(); job = null; busy = false }
                dropSession()
                if (c == null || items.none { it is ChatItem.User }) return@collect
                if (privacyChanged) {
                    carry = null
                    items += ChatItem.Note(nextKey++, "Privacy settings changed. The chat stays here, and the AI starts afresh from your next message.")
                } else {
                    carry = history()
                    items += ChatItem.Note(nextKey++, if (c.provider == AiProvider.ON_DEVICE) "Now with ${c.provider.label}. The chat stays: it sees the latest part of it, as much as it can hold."
                        else "Now with ${c.provider.label}. The chat stays, and it sees all of it.")
                }
            }
        }
    }

    /**
     * Sends a message, optionally with a photo of a bill. The photo is resized and re-encoded on the
     * phone first, and [cleanup] runs once it's been read (e.g. to delete a camera capture).
     */
    fun send(text: String, photo: android.net.Uri? = null, context: android.content.Context? = null, cleanup: () -> Unit = {}, file: android.net.Uri? = null) {
        val message = text.trim().ifEmpty {
            if (photo != null) "Here's a bill. Add it as entries, grouped by category." else if (file != null) "What's in this file?" else ""
        }
        if (message.isEmpty() || busy || waiting > 0 || config.value == null) return
        rounds = 0
        changesThisMessage = 0
        deletesThisMessage = 0
        openedThisMessage = false
        if (file != null && context != null) {
            // Read on the phone, hidden and capped, then sent as text with the message.
            busy = true
            job = viewModelScope.launch {
                val limit = if (config.value?.provider == AiProvider.ON_DEVICE) 3_000 else 20_000
                val read = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.leftovers.app.ai.AttachedFile.read(context, file, limit) } }
                read.onSuccess { f ->
                    items += ChatItem.User(nextKey++, message, file = f.name)
                    runTurn { ensureSession().sendUser(message + "\n\n" + f.block) }
                }.onFailure {
                    busy = false
                    items += ChatItem.Note(nextKey++, it.message ?: "Couldn't read that file", error = true)
                }
            }
            return
        }
        if (photo == null || context == null) {
            items += ChatItem.User(nextKey++, message)
            runTurn { ensureSession().sendUser(message) }
            return
        }
        busy = true
        job = viewModelScope.launch {
            val image = runCatching { com.leftovers.app.ai.ImagePrep.prepare(context, photo) }
            cleanup()
            image.onSuccess { img ->
                val bytes = android.util.Base64.decode(img.base64, android.util.Base64.NO_WRAP)
                val preview = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = 4 })
                items += ChatItem.User(nextKey++, message, preview)
                runTurn { ensureSession().sendUser(message, img) }
            }.onFailure {
                busy = false
                items += ChatItem.Note(nextKey++, it.message ?: "Couldn't read that image", error = true)
            }
        }
    }

    fun decide(key: Long, apply: Boolean) {
        viewModelScope.launch {
            // One decision at a time, so "Apply all" sends the results back exactly once.
            decisions.withLock { decideLocked(key, apply) }
        }
    }

    private suspend fun decideLocked(key: Long, apply: Boolean) {
        val (call, change) = pending.remove(key) ?: return
        val outcome = if (apply) {
            runCatching { change.apply() }.fold(
                { mark(key, ChangeState.APPLIED); ToolOutcome(call, "Applied: $it") },
                { mark(key, ChangeState.FAILED); ToolOutcome(call, "Failed: ${it.message}", isError = true) },
            )
        } else {
            mark(key, ChangeState.CANCELLED)
            ToolOutcome(call, "The user cancelled this change. Don't retry it.")
        }
        results += outcome
        counted()
        if (pending.isEmpty()) runTurn { session!!.sendToolResults(takeResults()) } else persist()
    }

    /** Skips them all, or confirms all but the deletes: each of those takes its own tap. */
    fun decideAll(apply: Boolean) = pending.filterValues { !apply || it.second.kind != com.leftovers.app.ai.ChangeKind.DELETE }.keys.toList().forEach { decide(it, apply) }

    /**
     * Stops the answer being worked on. The provider's history may be half-finished at that point, so the
     * next message starts a fresh conversation (what's on screen stays).
     */
    fun stop() {
        if (!busy) return
        job?.cancel()
        job = null
        busy = false
        dropSession()
        // The provider's own history may be half-finished, but the chat itself isn't lost: it goes to the next session.
        carry = history()
        items += ChatItem.Note(nextKey++, "Stopped.")
        persist()
    }

    /** A new chat; the one before stays among the saved chats. */
    /** A small line in the chat from the app itself, like "Saved Report.docx." */
    fun note(text: String, error: Boolean = false) {
        items += ChatItem.Note(nextKey++, text, error)
    }

    fun reset(note: String? = null) {
        persist()
        dropSession()
        carry = null
        items.clear()
        chatId = System.currentTimeMillis()
        note?.let { items += ChatItem.Note(nextKey++, it) }
    }

    /** Opens a saved chat to carry on with: as it was, and the AI gets a recap of it with the next message. */
    fun open(saved: com.leftovers.app.ai.ChatStore.Saved) {
        if (busy) return
        persist()
        dropSession()
        items.clear()
        chatId = saved.id
        saved.lines.forEach { l ->
            items += when (l.type) {
                'u' -> ChatItem.User(nextKey++, l.text, file = l.kind.ifEmpty { null }, photo = l.state == "photo")
                'b' -> ChatItem.Bot(nextKey++, l.text)
                'c' -> ChatItem.Change(
                    nextKey++,
                    runCatching { com.leftovers.app.ai.ChangeKind.valueOf(l.kind) }.getOrDefault(com.leftovers.app.ai.ChangeKind.ADD),
                    l.text,
                    // A change still waiting when the chat was left can't be applied now.
                    runCatching { ChangeState.valueOf(l.state) }.getOrDefault(ChangeState.CANCELLED).let { if (it == ChangeState.PENDING) ChangeState.CANCELLED else it },
                )
                's' -> ChatItem.Seen(nextKey++, l.text)
                else -> ChatItem.Note(nextKey++, l.text, l.error)
            }
        }
        carry = history()
        items += ChatItem.Note(nextKey++, "Carry on where you left off: the AI sees this chat. Files and photos from it aren't kept, so attach one again to ask about it.")
        settledKey = nextKey
    }

    /** Whether the last question can simply be asked again: it failed, and had no photo or file to send with it. */
    val canRetry: Boolean
        get() {
            if (busy || waiting > 0) return false
            val last = items.lastOrNull() as? ChatItem.Note ?: return false
            val asked = items.lastOrNull { it is ChatItem.User } as? ChatItem.User ?: return false
            return last.error && asked.file == null && !asked.photo && items.indexOf(asked) >= items.indexOfLast { it is ChatItem.Bot }
        }

    /** Asks the last question again after it failed, without a second copy of it in the chat. */
    fun retry() {
        if (!canRetry) return
        val asked = items.last { it is ChatItem.User } as ChatItem.User
        while (items.lastOrNull().let { it is ChatItem.Note && it.error }) items.removeAt(items.lastIndex)
        rounds = 0
        changesThisMessage = 0
        deletesThisMessage = 0
        openedThisMessage = false
        dropSession()
        // The chat before that question; the question itself is what's sent now.
        carry = history(upTo = asked.key)
        runTurn { ensureSession().sendUser(asked.text) }
    }

    fun deleteSaved(id: Long) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { store.delete(id) }
        if (id == chatId) chatId = System.currentTimeMillis()
    }

    /** Saves this chat among the saved ones, as it is now. */
    private fun persist() {
        if (!store.enabled || items.none { it is ChatItem.User }) return
        val lines = items.map { i ->
            when (i) {
                is ChatItem.User -> com.leftovers.app.ai.ChatStore.Line('u', i.text, kind = i.file.orEmpty(), state = if (i.photo) "photo" else "")
                is ChatItem.Bot -> com.leftovers.app.ai.ChatStore.Line('b', i.text)
                is ChatItem.Change -> com.leftovers.app.ai.ChatStore.Line('c', i.summary, i.kind.name, i.state.name)
                is ChatItem.Seen -> com.leftovers.app.ai.ChatStore.Line('s', i.text)
                is ChatItem.Chart -> com.leftovers.app.ai.ChatStore.Line('n', "Chart: ${i.chart.title}, ${i.chart.subtitle}. Ask for it again to see it.")
                is ChatItem.File -> com.leftovers.app.ai.ChatStore.Line('n', "File: ${i.file.name}. Ask for it again to save or share it.")
                is ChatItem.Note -> com.leftovers.app.ai.ChatStore.Line('n', i.text, error = i.error)
            }
        }
        val title = (items.firstOrNull { it is ChatItem.User } as? ChatItem.User)?.text?.lineSequence()?.firstOrNull().orEmpty().take(60)
        val chat = com.leftovers.app.ai.ChatStore.Saved(chatId, title, System.currentTimeMillis(), lines)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { store.save(chat) }
    }

    /**
     * The chat so far as messages, for an AI that hasn't seen it: what was asked and answered, with what was changed.
     * Personal numbers are hidden, as another company's AI may get it. The newest [MAX_HISTORY] messages, up to about
     * [MAX_HISTORY_CHARS], so a very long chat doesn't get slow or costly; the phone's own AI keeps what fits.
     */
    private fun history(upTo: Long = Long.MAX_VALUE): List<com.leftovers.app.ai.PastTurn>? {
        val turns = mutableListOf<com.leftovers.app.ai.PastTurn>()
        items.filter { it.key < upTo }.forEach { i ->
            when (i) {
                is ChatItem.User -> turns += com.leftovers.app.ai.PastTurn(true, i.text +
                    (i.file?.let { "\n(Attached the file \"$it\"; its contents aren't available now.)" } ?: "") +
                    (if (i.photo) "\n(Attached a photo; it isn't available now.)" else ""))
                is ChatItem.Bot -> turns += com.leftovers.app.ai.PastTurn(false, i.text)
                // A change belongs to the AI's turn that proposed it.
                is ChatItem.Change -> turns += com.leftovers.app.ai.PastTurn(false, "(Change ${i.state.name.lowercase()}: ${i.summary})")
                is ChatItem.Chart -> turns += com.leftovers.app.ai.PastTurn(false, "(Showed a chart: ${i.chart.title}, ${i.chart.subtitle})")
                is ChatItem.File -> turns += com.leftovers.app.ai.PastTurn(false, "(Made a file: ${i.file.name})")
                else -> Unit
            }
        }
        if (turns.isEmpty()) return null
        val kept = ArrayDeque<com.leftovers.app.ai.PastTurn>()
        var size = 0
        for (t in turns.asReversed()) {
            val clean = t.copy(text = com.leftovers.app.ai.AssistantTools.scrub(t.text))
            if (kept.size >= MAX_HISTORY || size + clean.text.length > MAX_HISTORY_CHARS) break
            kept.addFirst(clean)
            size += clean.text.length
        }
        return kept.toList()
    }

    private fun dropSession() {
        session = null
        tools = null
        results.clear()
        pending.clear()
        waiting = 0
        confirmable = 0
    }

    private suspend fun ensureSession(): ChatSession {
        session?.let { return it }
        val cfg: AssistantConfig = config.value ?: throw AiException("Connect an AI first")
        val t = AssistantTools(container, privacy.value)
        val currency = container.settings.settings.first().currencyCode
        tools = t
        return chatSession(cfg, t.systemPrompt(currency), t.specs).also { s ->
            // A chat it hasn't seen (another AI's, or a saved one): its own earlier messages, before the next one.
            carry?.let { s.seed(it) }
            carry = null
            session = s
        }
    }

    /** Runs one exchange with the model; named so it can never resolve to Kotlin's scope function `run`. */
    private fun runTurn(step: suspend () -> ModelTurn) {
        busy = true
        // Started only once it's the current job: an answer can come back at once (the phone's own AI), and its
        // finally below must see itself as the job to clear "busy", or the dots stay forever.
        val turn = viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            try {
                var reply = step()
                while (!handle(reply)) reply = session!!.sendToolResults(takeResults())
            } catch (e: CancellationException) {
                throw e // Stopped by the user; stop() already tidied up.
            } catch (e: AiException) {
                // A failed request can leave the provider's history half-finished: a new session next time, given
                // the chat so far, so nothing said is forgotten.
                dropSession()
                carry = history()
                items += ChatItem.Note(nextKey++, e.message ?: "Something went wrong", error = true)
            } catch (e: Exception) {
                dropSession()
                carry = history()
                items += ChatItem.Note(nextKey++, "Something went wrong: ${e.message}", error = true)
            } finally {
                if (job == coroutineContext[Job]) {
                    busy = false
                    job = null
                }
                persist()
            }
        }
        job = turn
        turn.start()
    }

    /** Shows the reply and answers its lookups. Returns true when the turn is over or waiting on the user. */
    private suspend fun handle(turn: ModelTurn): Boolean {
        if (turn.text.isNotBlank()) {
            items += ChatItem.Bot(nextKey++, turn.text)
        } else if (turn.calls.isEmpty() && items.lastOrNull() is ChatItem.Change) {
            // Some models end silently after a change was applied; close the loop for the user.
            items += ChatItem.Bot(nextKey++, "Done.")
        }
        if (turn.truncated) items += ChatItem.Note(nextKey++, "The reply was cut short.")
        if (turn.calls.isEmpty()) return true

        rounds++
        if (rounds > HARD_ROUNDS) {
            // The model keeps calling tools; start over rather than loop.
            reset("That took too many steps, so the conversation was reset. Try a simpler request.")
            return true
        }
        val shared = mutableListOf<String>()
        val t = tools!!
        // A page asked for: opened once the turn's calls are all looked at, and only if no change is left waiting.
        var open: Pair<Int, com.leftovers.app.ai.OpenTarget>? = null
        for (call in turn.calls) {
            if (rounds > SOFT_ROUNDS) {
                results += ToolOutcome(call, "Step limit reached. Don't call more tools; answer with what you have.", isError = true)
                continue
            }
            when (val p = t.prepare(call)) {
                is Prepared.Answer -> {
                    results += ToolOutcome(call, p.content, p.isError)
                    p.shared?.let(shared::add)
                    when (val made = p.attachment) {
                        is com.leftovers.app.ai.Attachment.Chart -> items += ChatItem.Chart(nextKey++, made.chart)
                        is com.leftovers.app.ai.Attachment.File -> items += ChatItem.File(nextKey++, made)
                        is com.leftovers.app.ai.Attachment.Open ->
                            if (openedThisMessage || open != null) results[results.lastIndex] = ToolOutcome(call, "Not opened: a page was already opened for this message.", isError = true)
                            else open = results.lastIndex to made.target
                        null -> {}
                    }
                }
                is Prepared.Change -> {
                    val delete = p.change.kind == com.leftovers.app.ai.ChangeKind.DELETE
                    if (changesThisMessage >= MAX_CHANGES) {
                        results += ToolOutcome(call, "Too many changes in one message. Ask the user to continue in a new message.", isError = true)
                    } else if (delete && deletesThisMessage >= MAX_DELETES) {
                        results += ToolOutcome(call, "At most $MAX_DELETES deletes in one message, so this one wasn't proposed. Tell the user to ask for the rest in another message.", isError = true)
                    } else {
                        changesThisMessage++
                        if (delete) deletesThisMessage++
                        val key = nextKey++
                        items += ChatItem.Change(key, p.change.kind, p.change.summary, ChangeState.PENDING, p.change.warning)
                        pending[key] = call to p.change
                    }
                }
            }
        }
        open?.let { (index, target) ->
            // Leaving the chat with changes to confirm would leave them behind, unseen.
            if (pending.isNotEmpty()) results[index] = ToolOutcome(results[index].call, "Not opened: there are changes waiting for the user to confirm here first. Say they can ask again after.", isError = true)
            else { openedThisMessage = true; openRequest = target }
        }
        if (shared.isNotEmpty()) items += ChatItem.Seen(nextKey++, "Looked at ${shared.joinToString(", ")}")
        counted()
        return pending.isNotEmpty()
    }

    private fun takeResults(): List<ToolOutcome> = results.toList().also { results.clear() }

    private fun mark(key: Long, state: ChangeState) {
        val i = items.indexOfFirst { it.key == key }
        if (i >= 0) items[i] = (items[i] as ChatItem.Change).copy(state = state)
    }

    private companion object {
        const val SOFT_ROUNDS = 8
        const val HARD_ROUNDS = 10
        const val MAX_CHANGES = 15
        // Said on the Guardrails card at the start of a chat: change both together.
        const val MAX_DELETES = 5
        /** Earlier messages given to an AI that hasn't seen the chat. */
        const val MAX_HISTORY = 50
        const val MAX_HISTORY_CHARS = 60_000
    }
}

private val suggestions = listOf(
    "How much did I spend on food this month?",
    "Am I on track with my budget?",
    "Add 250 for coffee today",
    "Who owes me money?",
    "Which subscriptions renew this week?",
)

@Composable
fun AssistantScreen(
    onBack: () -> Unit,
    /** A question to send straight away, e.g. from Insights; sent once, only when an AI is connected. */
    ask: String = "",
    /** Goes to a page of the app the chat was asked to open. */
    onOpen: (com.leftovers.app.ai.OpenTarget) -> Unit = {},
    // Kept by the activity, not this screen: going back doesn't stop an answer, and the chat is still here
    // on return. Chats are also saved on the phone (unless that's turned off), to open again from History.
    viewModel: AssistantViewModel = viewModel(
        viewModelStoreOwner = LocalActivity.current as androidx.activity.ComponentActivity,
        factory = AppViewModelProvider.Factory,
    ),
) {
    val c = LocalAppColors.current
    // "Open subscriptions": straight there. The chat carries on underneath and is here on coming back.
    LaunchedEffect(viewModel.openRequest) {
        viewModel.openRequest?.let { place ->
            viewModel.openRequest = null
            onOpen(place)
        }
    }
    val config by viewModel.config.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(ask, config) {
        if (ask.isNotBlank() && config != null && !asked) {
            asked = true
            viewModel.send(ask)
        }
    }
    val listState = rememberLazyListState()
    val context = androidx.compose.ui.platform.LocalContext.current
    // Which messages were already here when the screen opened, and which have finished arriving since.
    val born = remember { viewModel.items.maxOfOrNull { it.key } ?: -1L }
    val arrived = remember { mutableSetOf<Long>() }
    var attached by rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
    // A made file on its way to where the user picks; nothing is written outside the app until they do.
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf<android.net.Uri?>(null) }
    var savingName by remember { mutableStateOf("") }
    val saveAs = androidx.activity.compose.rememberLauncherForActivityResult(com.leftovers.app.util.SaveAs()) { to ->
        val from = saving
        saving = null
        if (to != null && from != null) scope.launch {
            val done = runCatching { com.leftovers.app.util.Exports.copy(context, from, to) }
            viewModel.note(if (done.isSuccess) "Saved $savingName." else "Couldn't save it: ${done.exceptionOrNull()?.message}", error = done.isFailure)
        }
    }
    val money = com.leftovers.app.util.LocalMoney.current
    fun save(uri: android.net.Uri, name: String, kind: com.leftovers.app.util.Exports.Kind) {
        saving = uri
        savingName = name
        saveAs.launch(name to kind.mime)
    }
    fun share(uri: android.net.Uri, kind: com.leftovers.app.util.Exports.Kind, title: String) {
        runCatching { context.startActivity(com.leftovers.app.util.Exports.shareIntent(uri, kind, title)) }
    }
    /** A chart becomes a picture only when it's saved or shared. */
    fun chartImage(chart: com.leftovers.app.ai.ChartData, then: (android.net.Uri, String) -> Unit) = scope.launch {
        val name = com.leftovers.app.util.Exports.fileName(chart.title + ", " + chart.subtitle, com.leftovers.app.util.Exports.Kind.PNG)
        val made = runCatching {
            val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { com.leftovers.app.util.ChartImage.png(chart, money) }
            com.leftovers.app.util.Exports.write(context, name, bytes)
        }
        made.onSuccess { then(it, name) }.onFailure { viewModel.note("Couldn't make the picture: ${it.message}", error = true) }
    }
    var cameraFile by remember { mutableStateOf<java.io.File?>(null) }
    var photoMenu by remember { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    // A CSV, Excel, PDF or text file to send with the next message.
    var attachedFile by rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
    val pickFile = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { attachedFile = uri; attached = null }
    }
    val pickImage = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) attached = uri
    }
    val takePhoto = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicture()) { ok ->
        val file = cameraFile
        if (ok && file != null) {
            attached = android.net.Uri.fromFile(file)
        } else {
            file?.delete()
            cameraFile = null
        }
    }
    LaunchedEffect(viewModel.items.size, viewModel.busy) {
        if (viewModel.items.isNotEmpty()) listState.animateScrollToItem(viewModel.items.size)
    }
    val cfg = config

    GlassScreen(
        title = "Assistant",
        subtitle = cfg?.let { "${it.provider.label} · ${it.model}" } ?: "Not connected",
        onBack = onBack,
        actions = {
            if (cfg != null) RoundButton(Lucide.History, "Chats", { showHistory = true })
            if (cfg != null && viewModel.items.isNotEmpty()) RoundButton(Lucide.PenLine, "New chat", { viewModel.reset() })
            RoundButton(Lucide.Settings, "AI settings", { showSetup = true })
        },
        bottomBar = {
            if (cfg != null) {
                val locked = viewModel.busy || viewModel.waiting > 0
                Column(Modifier.frosted().navigationBarsPadding().imePadding().padding(12.dp)) {
                attached?.let { uri ->
                    Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val thumb by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, uri) {
                            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                runCatching {
                                    context.contentResolver.openInputStream(uri)?.use {
                                        android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = 8 })
                                    }
                                }.getOrNull()
                            }
                        }
                        Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(c.glassStrong)) {
                            thumb?.let {
                                androidx.compose.foundation.Image(it.asImageBitmap(), contentDescription = "Photo to send", contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("Photo attached. Only this image is sent, without location data.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.weight(1f))
                        RoundButton(Lucide.X, "Remove photo", {
                            cameraFile?.delete()
                            cameraFile = null
                            attached = null
                        }, size = 36.dp, tint = c.textSecondary)
                    }
                }
                attachedFile?.let { uri ->
                    val fileName = remember(uri) { com.leftovers.app.ai.AttachedFile.name(context, uri) }
                    Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Lucide.ReceiptText, c.accent, size = 44.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(fileName, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text("Only its text is sent, with card and account numbers hidden.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                        RoundButton(Lucide.X, "Remove file", { attachedFile = null }, size = 36.dp, tint = c.textSecondary)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundButton(Lucide.Plus, "Attach a photo or a file", { photoMenu = true }, size = 52.dp, tint = c.textSecondary, enabled = !locked)
                    Spacer(Modifier.width(8.dp))
                    GlassTextField(
                        input,
                        { input = it.take(1000) },
                        placeholder = if (viewModel.waiting > 0) "Confirm or skip the change above" else "Message",
                        modifier = Modifier.weight(1f),
                        singleLine = false,
                    )
                    Spacer(Modifier.width(8.dp))
                    // While it's answering, the send button becomes Stop: one shrinks away as the other grows in.
                    androidx.compose.animation.AnimatedContent(
                        viewModel.busy,
                        transitionSpec = {
                            (androidx.compose.animation.scaleIn(androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 500f), initialScale = 0.6f) + fadeIn(androidx.compose.animation.core.tween(120))) togetherWith
                                (androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(120), targetScale = 0.6f) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(100)))
                        },
                        label = "sendOrStop",
                    ) { answering ->
                    if (answering) {
                        RoundButton(Lucide.Square, "Stop", viewModel::stop, size = 52.dp, tint = c.textPrimary, container = c.glassStrong)
                    } else {
                        RoundButton(
                            Lucide.ArrowUp, "Send",
                            {
                                val file = cameraFile
                                viewModel.send(input, attached, context.applicationContext, { file?.delete() }, attachedFile)
                                input = ""
                                attached = null
                                attachedFile = null
                                cameraFile = null
                            },
                            size = 52.dp,
                            tint = c.onAccent,
                            container = c.accent,
                            enabled = !locked && (input.isNotBlank() || attached != null || attachedFile != null),
                        )
                    }
                    }
                }
                }
            }
        },
    ) { padding ->
        if (cfg == null) {
            val privacy by viewModel.privacy.collectAsStateWithLifecycle()
            ConnectPrompt(Modifier.padding(top = padding.calculateTopPadding()), !privacy.allowChanges, privacy.shareNotes) { showSetup = true }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 12.dp, bottom = padding.calculateBottomPadding() + 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (viewModel.items.isEmpty()) item(key = "suggestions") {
                    val privacy by viewModel.privacy.collectAsStateWithLifecycle()
                    Suggestions(
                        readOnly = !privacy.allowChanges,
                        notesShared = privacy.shareNotes,
                        onDevice = cfg.provider.style == com.leftovers.app.ai.ApiStyle.ON_DEVICE,
                    ) { viewModel.send(it) }
                }
                items(viewModel.items, key = { it.key }) { item ->
                    // New since the screen opened (or the saved chat was): it arrives; what was there is just there.
                    val fresh = item.key > born && item.key >= viewModel.settledKey && item.key !in arrived
                    Box(Modifier.fillMaxWidth().animateItem(fadeInSpec = null, fadeOutSpec = null).arrive(fresh, mine = item is ChatItem.User) { arrived += item.key }) {
                    when (item) {
                        is ChatItem.User -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                            item.image?.let { bmp ->
                                androidx.compose.foundation.Image(
                                    bmp.asImageBitmap(),
                                    contentDescription = "Attached photo",
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier.padding(bottom = 6.dp).size(width = 160.dp, height = 200.dp).clip(RoundedCornerShape(16.dp)),
                                )
                            }
                            if (item.file != null) {
                                Row(Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(14.dp)).background(c.glassStrong).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Lucide.ReceiptText, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(item.file, style = MaterialTheme.typography.bodySmall, color = c.textPrimary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                }
                            } else if (item.photo && item.image == null) {
                                Text("Photo", style = MaterialTheme.typography.bodySmall, color = c.textTertiary, modifier = Modifier.padding(bottom = 4.dp))
                            }
                            Bubble(item.text, mine = true)
                        }
                        is ChatItem.Bot -> Bubble(item.text, mine = false)
                        is ChatItem.Seen -> SeenLine(item.text)
                        is ChatItem.Chart -> ChartCard(
                            item.chart,
                            onSave = { chartImage(item.chart) { uri, name -> save(uri, name, com.leftovers.app.util.Exports.Kind.PNG) } },
                            onShare = { chartImage(item.chart) { uri, _ -> share(uri, com.leftovers.app.util.Exports.Kind.PNG, item.chart.title) } },
                        )
                        is ChatItem.File -> FileCard(
                            item.file,
                            onSave = { save(item.file.uri, item.file.name, item.file.kind) },
                            onShare = { share(item.file.uri, item.file.kind, item.file.title) },
                        )
                        is ChatItem.Note -> Text(
                            item.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (item.error) c.negative else c.textTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                        )
                        // "Confirm all" sits once, under the last card still waiting.
                        is ChatItem.Change -> ChangeCard(
                            item,
                            waiting = if (item.key == viewModel.items.lastOrNull { it is ChatItem.Change && it.state == ChangeState.PENDING }?.key) viewModel.waiting else 0,
                            confirmable = viewModel.confirmable,
                            onDecide = { apply -> viewModel.decide(item.key, apply) },
                            onDecideAll = viewModel::decideAll,
                        )
                    }
                    }
                }
                if (viewModel.busy) item(key = "typing") {
                    Box(Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null).arrive(true, mine = false) {}) { TypingBubble() }
                }
                // The last question failed: ask it again with one tap.
                if (viewModel.canRetry) item(key = "retry") {
                    Box(Modifier.fillMaxWidth().animateItem(), contentAlignment = Alignment.Center) {
                        com.leftovers.app.ui.components.Chip("Try again", onClick = viewModel::retry, icon = Lucide.RotateCcw)
                    }
                }
            }
        }
    }

    if (showSetup) AssistantSetupSheet(onDismiss = { showSetup = false })
    if (showHistory) ChatsDrawer(viewModel, onDismiss = { showHistory = false })

    if (photoMenu) {
        GlassSheet(onDismiss = { photoMenu = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Attach", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                Text(
                    "A bill, a receipt or a statement: the AI reads it, answers about it, and suggests entries. Nothing is added until you confirm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                Glass(Modifier.fillMaxWidth(), onClick = {
                    photoMenu = false
                    val (uri, file) = com.leftovers.app.util.ReceiptStore.newCameraUri(context)
                    cameraFile = file
                    takePhoto.launch(uri)
                }) { com.leftovers.app.ui.components.ListRow("Take a photo", leading = { Icon(Lucide.Camera, null, tint = c.textPrimary) }) }
                Glass(Modifier.fillMaxWidth(), onClick = {
                    photoMenu = false
                    pickImage.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { com.leftovers.app.ui.components.ListRow("Choose a photo or screenshot", leading = { Icon(Lucide.Camera, null, tint = c.textPrimary) }) }
                Glass(Modifier.fillMaxWidth(), onClick = {
                    photoMenu = false
                    pickFile.launch(arrayOf("text/*", "application/pdf", "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/json", "application/octet-stream"))
                }) { com.leftovers.app.ui.components.ListRow("A file", subtitle = "CSV, Excel, PDF or text", leading = { Icon(Lucide.ReceiptText, null, tint = c.textPrimary) }) }
            }
        }
    }
}

@Composable
private fun ConnectPrompt(modifier: Modifier, readOnly: Boolean, notesShared: Boolean, onConnect: () -> Unit) {
    val c = LocalAppColors.current
    Column(
        modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconTile(Lucide.BotMessageSquare, c.accent, size = 64.dp)
        Spacer(Modifier.height(16.dp))
        Text("Ask about your money, or tell it what to log", style = MaterialTheme.typography.titleLarge, color = c.textPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Connect Claude, ChatGPT or Gemini with your own API key.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        // Before connecting anything: what it can and can't do with the user's money.
        Guardrails(readOnly, notesShared, onDevice = false, open = true)
        Spacer(Modifier.height(20.dp))
        PrimaryButton("Connect an AI", onConnect, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Suggestions(readOnly: Boolean, notesShared: Boolean, onDevice: Boolean, onPick: (String) -> Unit) {
    val c = LocalAppColors.current
    Column(Modifier.padding(top = 4.dp)) {
        Guardrails(readOnly, notesShared, onDevice)
        Spacer(Modifier.height(22.dp))
        Text("Ask about your money, or tell it what to log.", style = MaterialTheme.typography.titleMedium, color = c.textPrimary, modifier = Modifier.padding(start = 6.dp, bottom = 12.dp))
        Glass(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 4.dp)) {
                suggestions.forEachIndexed { i, text ->
                    if (i > 0) com.leftovers.app.ui.components.RowDivider(inset = 16.dp)
                    Row(
                        Modifier.fillMaxWidth().appear(i + 1).pressable({ onPick(text) }, pressedScale = 0.98f).padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, modifier = Modifier.weight(1f))
                        Icon(Lucide.ChevronRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

/**
 * What keeps the assistant in bounds, so it can be trusted with the user's money. One line with the promise that
 * matters most; a tap opens the rest. Each line is enforced by the app itself, not just asked of the AI, and follows
 * the user's own settings. [open]: shown in full from the start, before an AI is connected.
 */
@Composable
private fun Guardrails(readOnly: Boolean, notesShared: Boolean, onDevice: Boolean, open: Boolean = false) {
    val c = LocalAppColors.current
    var expanded by rememberSaveable { mutableStateOf(open) }
    val turn by androidx.compose.animation.core.animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.background.copy(alpha = 0.82f)).background(c.positive.copy(alpha = 0.07f))
            .border(1.dp, c.positive.copy(alpha = 0.25f), shape)
            .pressable({ expanded = !expanded }, pressedScale = 0.99f)
            .animateContentSize()
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.positive.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(Lucide.ShieldCheck, contentDescription = null, tint = c.positive, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Guardrails on", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                Text(
                    when {
                        readOnly -> "Read-only: it can look, not change"
                        onDevice -> "Changes wait for you · nothing leaves the phone"
                        else -> "Nothing changes until you confirm"
                    },
                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                )
            }
            Icon(
                Lucide.ChevronDown, contentDescription = if (expanded) "Show less" else "Show the guardrails", tint = c.textTertiary,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = turn },
            )
        }
        if (expanded) {
            Column(Modifier.padding(top = 14.dp, start = 2.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!readOnly) {
                    GuardLine(Lucide.Check, "Every change is shown first, and waits for your Confirm")
                    GuardLine(Lucide.Trash2, "Deletes take a tap each, at most 5 a message, and can be restored")
                    GuardLine(Lucide.TriangleAlert, "Unusually big amounts and future dates are flagged")
                }
                GuardLine(Lucide.Lock, "No access to settings, accounts, backups, app lock or your AI key")
                GuardLine(
                    if (onDevice) Lucide.Smartphone else Lucide.EyeOff,
                    when {
                        onDevice -> "Runs on this phone: nothing you ask leaves it"
                        notesShared -> "Sent only what each question needs, notes as you allowed"
                        else -> "Sent only what each question needs; notes stay private"
                    },
                )
                GuardLine(Lucide.FileText, "Files stay in the app until you Save or Share")
                Text("Checked by Leftovers itself, not just asked of the AI.", style = MaterialTheme.typography.labelSmall, color = c.textTertiary, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

@Composable
private fun GuardLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    val c = LocalAppColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = c.positive.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
    }
}

@Composable
private fun Bubble(text: String, mine: Boolean) {
    val c = LocalAppColors.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current
    // Small "tail" corner on the speaker's side, like a messaging app.
    val shape = if (mine) RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(
            Modifier
                .widthIn(max = 300.dp)
                .then(if (mine) Modifier.background(c.accent, shape) else Modifier.replyGlass(shape))
                // Held: copied, to paste into a note or a message.
                .pointerInput(text) {
                    detectTapGestures(onLongPress = {
                        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        clipboard.setText(AnnotatedString(text))
                        android.widget.Toast.makeText(context, "Copied", android.widget.Toast.LENGTH_SHORT).show()
                    })
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                if (mine) AnnotatedString(text) else simpleMarkdown(text),
                style = MaterialTheme.typography.bodyMedium,
                color = if (mine) c.onAccent else c.textPrimary,
            )
        }
    }
}

/**
 * The AI's side of the chat: glass like the cards, with a deeper tint than theirs, since a reply is paragraphs of
 * text that must read over any photo.
 */
@Composable
private fun Modifier.replyGlass(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val c = LocalAppColors.current
    val darkText = c.textPrimary.luminance() < 0.5f
    // Over a photo the reply needs a darker body to stay readable; over the app's own backgrounds that much black
    // made the bubble look solid, not glass (#41), so there it's only lightly tinted.
    val dark = if (c.photo != null) 0.42f else 0.14f
    return glassSurface(shape, strong = true, tint = if (darkText) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.55f) else androidx.compose.ui.graphics.Color.Black.copy(alpha = dark))
        .then(androidx.compose.foundation.BorderStroke(1.dp, com.leftovers.app.ui.components.glassBorder(c)).let { Modifier.border(it, shape) })
}

@Composable
private fun SeenLine(text: String) {
    val c = LocalAppColors.current
    Row(Modifier.padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Lucide.Search, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
    }
}

/** Three softly pulsing dots while waiting for a reply. */
@Composable
private fun TypingBubble() {
    val c = LocalAppColors.current
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "typing")
    Box(
        Modifier
            .replyGlass(RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp))
            .semantics { contentDescription = "Thinking" }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) { i ->
                val alpha by pulse.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 1f,
                    animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                        androidx.compose.animation.core.tween(500, delayMillis = i * 160),
                        androidx.compose.animation.core.RepeatMode.Reverse,
                    ),
                    label = "dot$i",
                )
                Box(Modifier.size(7.dp).graphicsLayer { this.alpha = alpha; translationY = -(alpha - 0.25f) * 4.dp.toPx() }.background(c.textSecondary, CircleShape))
            }
        }
    }
}

/** Renders the bits of Markdown chat models like to use: **bold**, *italic*, `code` and "* " / "- " bullets. */
private fun simpleMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    text.lines().forEachIndexed { i, raw ->
        if (i > 0) append('\n')
        val bullet = Regex("""^\s*[*-]\s+""").find(raw)
        val line = if (bullet != null) {
            append("•  ")
            raw.substring(bullet.range.last + 1)
        } else {
            raw.trimStart('#', ' ').let { if (raw.startsWith("#")) it else raw }
        }
        var rest = line
        val token = Regex("""\*\*(.+?)\*\*|`(.+?)`|(?<![*\w])\*(?!\s)(.+?)(?<!\s)\*(?![*\w])""")
        while (true) {
            val m = token.find(rest) ?: break
            append(rest.substring(0, m.range.first))
            when {
                m.groups[1] != null -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(m.groupValues[1]) }
                m.groups[2] != null -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(m.groupValues[2]) }
                else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(m.groupValues[3]) }
            }
            rest = rest.substring(m.range.last + 1)
        }
        append(rest)
    }
}

@Composable
private fun ChartCard(chart: com.leftovers.app.ai.ChartData, onSave: () -> Unit, onShare: () -> Unit) {
    val c = LocalAppColors.current
    val money = com.leftovers.app.util.LocalMoney.current
    Glass(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp)) {
            Text(chart.title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            Text(
                chart.subtitle + (chart.total?.let { " · Total ${money.format(it)}" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            Spacer(Modifier.height(10.dp))
            com.leftovers.app.ui.components.ChatChart(chart)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DecisionButton("Save image", primary = false, Modifier.weight(1f), onClick = onSave)
                DecisionButton("Share", primary = false, Modifier.weight(1f), onClick = onShare)
            }
        }
    }
}

/** A file the AI made: what it is, then Save (choose where) or Share. It stays in the app until one is tapped. */
@Composable
private fun FileCard(file: com.leftovers.app.ai.Attachment.File, onSave: () -> Unit, onShare: () -> Unit) {
    val c = LocalAppColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val size = remember(file.uri) { com.leftovers.app.util.Exports.size(context, file.uri) }
    val icon = when (file.kind) {
        com.leftovers.app.util.Exports.Kind.XLSX, com.leftovers.app.util.Exports.Kind.CSV -> Lucide.FileSpreadsheet
        com.leftovers.app.util.Exports.Kind.PNG -> Lucide.Image
        else -> Lucide.FileText
    }
    Glass(Modifier.fillMaxWidth(), strong = true, shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(icon, c.accent, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(file.name, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(listOfNotNull(file.detail, size).joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DecisionButton("Save", primary = true, Modifier.weight(1f), onClick = onSave)
                DecisionButton("Share", primary = false, Modifier.weight(1f), onClick = onShare)
            }
            Text(
                "Kept in the app until you save or share it.",
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
                modifier = Modifier.padding(top = 8.dp, start = 2.dp),
            )
        }
    }
}

@Composable
private fun ChangeCard(item: ChatItem.Change, waiting: Int, confirmable: Int, onDecide: (Boolean) -> Unit, onDecideAll: (Boolean) -> Unit) {
    val c = LocalAppColors.current
    val icon = when (item.kind) {
        ChangeKind.ADD -> Lucide.Plus
        ChangeKind.EDIT -> Lucide.Pencil
        ChangeKind.DELETE -> Lucide.Trash2
        ChangeKind.BUDGET, ChangeKind.LIMIT -> Lucide.Target
        ChangeKind.SUBSCRIPTION -> Lucide.Repeat
        ChangeKind.TRANSFER -> Lucide.Wallet
        ChangeKind.GOAL -> Lucide.PiggyBank
        ChangeKind.OWED -> Lucide.HandCoins
        ChangeKind.SHOPPING -> Lucide.ShoppingBasket
    }
    val tint = if (item.kind == ChangeKind.DELETE) c.negative else c.accent
    val pending = item.state == ChangeState.PENDING
    Glass(Modifier.fillMaxWidth().alpha(if (pending) 1f else 0.75f), strong = pending, shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(icon, tint, size = 36.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.kind.title, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    Text(item.summary, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                }
            }
            when (item.state) {
                ChangeState.PENDING -> {
                    // What looks off, checked by the app (not the AI): said before it's confirmed.
                    item.warning?.let { w ->
                        Row(
                            Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.warning.copy(alpha = 0.12f)).padding(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(Lucide.TriangleAlert, contentDescription = null, tint = c.warning, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(w, style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        DecisionButton("Not now", primary = false, Modifier.weight(1f)) { onDecide(false) }
                        DecisionButton(if (item.kind == ChangeKind.DELETE) "Delete" else "Confirm", primary = true, Modifier.weight(1f), danger = item.kind == ChangeKind.DELETE) { onDecide(true) }
                    }
                    if (waiting > 1) {
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Skip all $waiting", style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.pressable({ onDecideAll(false) }, pressedScale = 0.95f).padding(6.dp))
                            // Deletes are left out: each takes its own tap.
                            if (confirmable > 1) Text(
                                if (confirmable < waiting) "Confirm all $confirmable but deletes" else "Confirm all $confirmable",
                                style = MaterialTheme.typography.labelMedium, color = c.accent,
                                modifier = Modifier.pressable({ onDecideAll(true) }, pressedScale = 0.95f).padding(6.dp),
                            )
                        }
                    }
                }
                ChangeState.APPLIED -> Status(Lucide.CircleCheck, item.kind.done, c.positive)
                ChangeState.CANCELLED -> Status(Lucide.X, "Skipped", c.textTertiary)
                ChangeState.FAILED -> Status(Lucide.Info, "Couldn't make this change", c.negative)
            }
        }
    }
}

@Composable
private fun DecisionButton(text: String, primary: Boolean, modifier: Modifier, danger: Boolean = false, onClick: () -> Unit) {
    val c = LocalAppColors.current
    val bg = when {
        !primary -> c.glass
        danger -> c.negative
        else -> c.accent
    }
    Box(
        modifier.height(42.dp).pressable(onClick, pressedScale = 0.96f).background(bg, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (primary) c.onAccent else c.textPrimary)
    }
}

@Composable
private fun Status(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.padding(start = 48.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

/** Connect, change or disconnect the AI, and choose what it may see and do. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantSetupSheet(onDismiss: () -> Unit, viewModel: AssistantSetupViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val c = LocalAppColors.current
    val config by viewModel.settings.config.collectAsStateWithLifecycle()
    val privacy by viewModel.settings.privacy.collectAsStateWithLifecycle()
    var provider by rememberSaveable { mutableStateOf(config?.provider ?: viewModel.settings.lastProvider) }
    var model by rememberSaveable { mutableStateOf(config?.model ?: viewModel.settings.lastModel(provider)) }
    var key by rememberSaveable { mutableStateOf("") }
    var agreed by rememberSaveable { mutableStateOf(false) }
    var customUrl by rememberSaveable { mutableStateOf(config?.takeIf { it.provider == AiProvider.CUSTOM }?.baseUrl ?: viewModel.settings.lastCustomUrl) }
    var thorough by rememberSaveable { mutableStateOf(viewModel.settings.thorough) }
    var loaded by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    // The last test's outcome: whether it worked, and what to say.
    var tested by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current

    GlassSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("AI assistant", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
            val current = config
            if (current != null) {
                Glass(Modifier.fillMaxWidth(), tint = c.positive.copy(alpha = 0.12f)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Who's connected, with a quick check beside it: the one thing to know, then the one thing to do.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(c.positive))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(current.provider.label, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                Text(current.model, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            }
                            // Sends one short message, so the key, the model and the network are checked together.
                            Text(
                                if (testing) "Testing…" else "Test",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.accent,
                                modifier = Modifier.pressable({
                                    if (!testing) {
                                        testing = true
                                        tested = null
                                        scope.launch {
                                            tested = try {
                                                val ms = testConnection(current)
                                                true to "Working. ${current.model} answered in ${String.format(java.util.Locale.ROOT, "%.1f", ms / 1000.0)} s."
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                // Already in that setting, so not "check it in Settings".
                                                false to (e.message?.removeSuffix(" Check it in Settings → AI assistant.") ?: "The test failed.")
                                            } finally {
                                                testing = false
                                            }
                                        }
                                    }
                                }, pressedScale = 0.95f).padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        }
                        tested?.let { (ok, text) ->
                            Text(text, style = MaterialTheme.typography.bodySmall, color = if (ok) c.positive else c.negative)
                        }
                        // One tap between the AIs with a key already saved, and the phone's own: nothing to type again.
                        val others = viewModel.settings.ready().filter { it != current.provider }
                        if (others.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Switch to", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    others.forEach { p ->
                                        Chip(
                                            if (p == AiProvider.ON_DEVICE) "This phone" else p.label,
                                            {
                                                viewModel.settings.switchTo(p)
                                                provider = p
                                                model = viewModel.settings.lastModel(p)
                                                tested = null
                                            },
                                            icon = if (p == AiProvider.ON_DEVICE) Lucide.Smartphone else Lucide.Sparkles,
                                        )
                                    }
                                }
                            }
                        }
                        // Destructive, so quiet: red text at the end, not a button as big as Test.
                        Text(
                            if (current.provider == AiProvider.ON_DEVICE) "Disconnect" else "Disconnect and delete key",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.negative,
                            modifier = Modifier.pressable({
                                viewModel.settings.disconnect()
                                key = ""
                                agreed = false
                                tested = null
                            }, pressedScale = 0.97f).padding(vertical = 4.dp),
                        )
                    }
                }
            }

            Text(if (current == null) "Connect" else "Set up another AI", style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // The phone's own AI is offered in every build; one without it says where to get the version that has it.
                AiProvider.entries.forEach { p ->
                    Chip(p.label, {
                        if (p != provider) {
                            provider = p
                            model = if (current?.provider == p) current.model else p.defaultModel
                            loaded = emptyList()
                            loadError = null
                        }
                    }, selected = provider == p)
                }
            }
            provider.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.warning, modifier = Modifier.padding(start = 6.dp)) }
            val local = provider == AiProvider.ON_DEVICE
            // This build doesn't have it (F-Droid's, or the plain APK): the GitHub one with it installs over this one.
            val missing = local && !com.leftovers.app.ai.OnDevice.inBuild
            if (missing) OnDeviceElsewhere() else if (local) LocalModelStatus()

            if (provider.baseUrl == null) {
                GlassTextField(
                    customUrl, { customUrl = it.trim().take(200) },
                    placeholder = "https://my-server.example/v1",
                    label = "Server address (OpenAI-compatible)",
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                )
            }

            val savedKey = viewModel.settings.savedKey(provider)
            // No key, model list or answer style for the phone's own AI.
            if (!local) {
                GlassTextField(
                    key, { key = it.trim().take(300) },
                    placeholder = if (savedKey != null) "Saved · leave empty to keep it" else provider.keyHint,
                    label = "${provider.label} API key",
                    password = true,
                )
                provider.keyUrl?.let { url ->
                    Text(
                        "Get a ${provider.label} key ↗",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.accent,
                        modifier = Modifier.padding(start = 6.dp).pressable({ uriHandler.openUri(url) }, pressedScale = 0.97f),
                    )
                }

                Text("Model", style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 6.dp))
                val modelChoices = (provider.suggestedModels + loaded).distinct()
                if (modelChoices.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        modelChoices.take(40).forEach { m -> Chip(m, { model = m }, selected = model == m) }
                    }
                }
                GlassTextField(model, { model = it.trim().take(100) }, placeholder = provider.defaultModel.ifEmpty { "model name" }, keyboardType = androidx.compose.ui.text.input.KeyboardType.Ascii)
                val keyForLoad = key.ifEmpty { savedKey.orEmpty() }
                Text(
                    when {
                        loading -> "Loading models…"
                        loadError != null -> loadError!!
                        loaded.isNotEmpty() -> "${loaded.size} models available to your key"
                        else -> "Load models your key can use"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (loadError != null) c.negative else c.accent,
                    modifier = Modifier.padding(start = 6.dp).pressable({
                        if (!loading) {
                            val base = provider.baseUrl ?: runCatching { requireHttps(customUrl) }.getOrNull()
                            when {
                                base == null -> loadError = "The server address must start with https://"
                                keyForLoad.isEmpty() && provider != AiProvider.CUSTOM -> loadError = "Enter your API key first"
                                else -> {
                                    loading = true
                                    loadError = null
                                    scope.launch {
                                        runCatching { listModels(provider, base, keyForLoad) }
                                            .onSuccess {
                                                loaded = it
                                                if (it.isEmpty()) loadError = "No chat models found for this key"
                                            }
                                            .onFailure { loadError = it.message ?: "Couldn't load models" }
                                        loading = false
                                    }
                                }
                            }
                        }
                    }, pressedScale = 0.97f),
                )

                Text("Answer style", style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 6.dp))
                SegmentedToggle(listOf(false, true), thorough, { if (it) "Thorough" else "Quick" }, {
                    thorough = it
                    if (current != null) viewModel.settings.setThorough(it)
                }, Modifier.fillMaxWidth())
                Text(
                    if (thorough) "The AI thinks longer before answering. Slower, and uses more of your credit." else "Fast replies for everyday questions and logging.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }

            // Nothing to agree to or connect when this build can't run it: only the card above, pointing to GitHub.
            if (!missing) Text(
                if (local) "It runs on this phone: your questions and data never leave it, and no key is needed. Changes still wait for your Apply." else
                "Your key is encrypted on this phone and is only ever sent to ${provider.label}. " +
                    "When you ask something, your question and only the data needed to answer it are sent to ${provider.label} and handled under its privacy policy. " +
                    "Card numbers, UPI IDs, phone numbers and emails are hidden first. Saved receipt photos and SMS are never sent; a photo goes only when you attach it to a message. Chats aren't saved on the phone.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            if (!missing) Chip(
                "I understand",
                { agreed = !agreed },
                icon = if (agreed) Lucide.CircleCheck else Lucide.Plus,
                selected = agreed,
            )
            // Changing only the model or style of the connected provider keeps the saved key.
            val urlOk = provider.baseUrl != null || runCatching { requireHttps(customUrl) }.isSuccess
            val sameServer = provider.baseUrl != null || runCatching { requireHttps(customUrl) }.getOrNull() == current?.baseUrl
            val keepKey = savedKey != null && key.isEmpty() && sameServer
            // Custom servers may not need a key at all.
            val keyOk = keepKey || key.length >= 10 || provider == AiProvider.CUSTOM || local
            if (!missing) PrimaryButton(
                when {
                    current == null -> "Connect"
                    keepKey -> "Save"
                    else -> "Save and reconnect"
                },
                {
                    viewModel.settings.setThorough(thorough)
                    viewModel.settings.connect(provider, model, if (keepKey) savedKey!! else key, customUrl)
                    onDismiss()
                },
                Modifier.fillMaxWidth(),
                enabled = !missing && model.isNotBlank() && urlOk && keyOk && (keepKey || agreed),
            )
            if (provider.baseUrl == null && customUrl.isNotBlank() && !urlOk) {
                Text("The address must start with https://", style = MaterialTheme.typography.bodySmall, color = c.negative, modifier = Modifier.padding(start = 6.dp))
            }

            Text("Privacy", style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 6.dp, top = 6.dp))
            Glass(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    PrivacyToggle(
                        "Share entry notes",
                        "Off: the AI sees amounts, dates and categories, but not what you wrote in notes.",
                        privacy.shareNotes,
                    ) { viewModel.settings.setPrivacy(privacy.copy(shareNotes = it)) }
                    PrivacyToggle(
                        "Let it propose changes",
                        "Off: read-only. On: every add, edit or delete still waits for your Apply.",
                        privacy.allowChanges,
                    ) { viewModel.settings.setPrivacy(privacy.copy(allowChanges = it)) }
                }
            }
        }
    }
}

/** Whether this phone has its own AI ready, with a way to get it when Android can download it. */
@Composable
private fun OnDeviceElsewhere() {
    val c = LocalAppColors.current
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(c.glass)
            .border(1.dp, c.glassStrong, RoundedCornerShape(22.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Not in this version of Leftovers", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
        Text(
            "The phone's own AI (Gemini Nano, on phones like the Pixel 9 and OnePlus 15R) uses a Google library that " +
                "isn't open source, so F-Droid can't include it. The same app with it built in is on GitHub: download " +
                "the file ending in \"-ai.apk\" from the latest release. It installs over this one and keeps your data.",
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary,
        )
        Text(
            "F-Droid's updates are the version without it, so update that one from GitHub (Obtainium can do it for you).",
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary,
        )
        PrimaryButton(
            "Get it from GitHub",
            { uri.openUri("https://github.com/saisaharsh3/Leftovers/releases/latest") },
            Modifier.fillMaxWidth(),
            icon = Lucide.ArrowUpRight,
        )
    }
}

@Composable
private fun LocalModelStatus() {
    val c = LocalAppColors.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var status by remember { mutableStateOf<com.leftovers.app.ai.LocalStatus?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    // Android can take a few seconds to start its AI after the app opens: say so while waiting, not "not ready".
    var starting by remember { mutableStateOf(false) }
    val appContext = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        // Without Android AICore there's nothing to wait for: say why at once.
        val hasAiCore = runCatching { appContext.packageManager.getApplicationInfo("com.google.android.aicore", 0).enabled }.getOrDefault(false)
        status = if (hasAiCore) com.leftovers.app.ai.OnDevice.awaitReady { starting = true } else com.leftovers.app.ai.OnDevice.status()
        starting = false
    }
    val text = when (status) {
        null -> if (starting) "Starting the phone's AI… this can take a few seconds the first time." else "Checking this phone…"
        com.leftovers.app.ai.LocalStatus.READY -> "Ready on this phone."
        com.leftovers.app.ai.LocalStatus.DOWNLOADING -> "Android is getting the AI ready. Try again in a few minutes."
        com.leftovers.app.ai.LocalStatus.DOWNLOADABLE -> "This phone supports it; Android needs to fetch it first."
        com.leftovers.app.ai.LocalStatus.UNAVAILABLE -> "This phone doesn't have its own AI, or Android hasn't set it up yet."
    }
    // Gemini Nano reaches apps through Google's Android AICore app: say so when it's missing or switched off.
    val context = androidx.compose.ui.platform.LocalContext.current
    val aiCore = remember {
        runCatching { context.packageManager.getApplicationInfo("com.google.android.aicore", 0).enabled }.getOrNull()
    }
    val reason = com.leftovers.app.ai.OnDevice.problem.takeIf { status == com.leftovers.app.ai.LocalStatus.UNAVAILABLE }
    val shown = error ?: when {
        status == com.leftovers.app.ai.LocalStatus.READY || status == null -> text
        aiCore == null -> "Apps reach it through Google's \"Android AICore\", which isn't on this phone. The AI in the phone's own settings, or in other apps, can't be shared with apps."
        aiCore == false -> "\"Android AICore\" is turned off on this phone. Turn it on in Settings → Apps."
        reason != null -> "Not ready: $reason"
        else -> text
    }
    Text(shown, style = MaterialTheme.typography.bodySmall, color = if (status == com.leftovers.app.ai.LocalStatus.READY && error == null) c.positive else c.textSecondary, modifier = Modifier.padding(start = 6.dp))
    if (status != null && status != com.leftovers.app.ai.LocalStatus.READY && aiCore != true) {
        Text(
            "Get Android AICore ↗",
            style = MaterialTheme.typography.labelLarge,
            color = c.accent,
            modifier = Modifier.padding(start = 6.dp).pressable({
                runCatching {
                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.aicore")))
                }
            }, pressedScale = 0.97f),
        )
    }
    // Every phone Google lists, so people can check theirs before connecting.
    var showPhones by rememberSaveable { mutableStateOf(false) }
    Text(
        if (showPhones) "Hide the list" else "Phones it works on (${com.leftovers.app.ai.onDevicePhones.sumOf { it.second.size }}) ›",
        style = MaterialTheme.typography.labelLarge,
        color = c.accent,
        modifier = Modifier.padding(start = 6.dp).pressable({ showPhones = !showPhones }, pressedScale = 0.97f),
    )
    if (showPhones) {
        Column(Modifier.padding(start = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            com.leftovers.app.ai.onDevicePhones.forEach { (brand, models) ->
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = c.textPrimary)) { append(brand) }
                        append("  " + models.joinToString(", "))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }
            Text("Google's list for apps, November 2026. More phones may get it with Android updates.", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
        }
    }
    // How to check a phone, step by step, for anyone unsure why it isn't ready.
    var showHow by rememberSaveable { mutableStateOf(false) }
    Text(
        if (showHow) "Hide the steps" else "How to check your phone ›",
        style = MaterialTheme.typography.labelLarge,
        color = c.accent,
        modifier = Modifier.padding(start = 6.dp).pressable({ showHow = !showHow }, pressedScale = 0.97f),
    )
    if (showHow) {
        Column(Modifier.padding(start = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            com.leftovers.app.ai.onDeviceSteps.forEachIndexed { i, (title, detail) ->
                Row {
                    Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = c.accent, modifier = Modifier.width(20.dp))
                    Column {
                        Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
            }
        }
    }
    if (status == com.leftovers.app.ai.LocalStatus.DOWNLOADABLE) {
        SecondaryButton("Get it", {
            status = com.leftovers.app.ai.LocalStatus.DOWNLOADING
            scope.launch {
                runCatching { com.leftovers.app.ai.OnDevice.model?.download() }.onFailure { error = it.message ?: "Android couldn't fetch it." }
                status = com.leftovers.app.ai.OnDevice.status()
            }
        }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun PrivacyToggle(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalAppColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = toggleHaptic(onChange),
            colors = SwitchDefaults.colors(
                checkedTrackColor = c.accent,
                checkedThumbColor = c.onAccent,
                uncheckedTrackColor = c.glass,
                uncheckedBorderColor = c.borderTop,
                uncheckedThumbColor = c.textSecondary,
            ),
        )
    }
}

class AssistantSetupViewModel(val settings: AssistantSettings) : ViewModel()

/**
 * The list of chats, as a panel from the left like other AI apps: search, a new chat, the chats grouped by when they
 * were last used (the open one marked), and at the foot whether chats are kept at all. Long-press a chat to delete it.
 * Tap outside, swipe it away to the left, or go back to close it.
 */
@Composable
private fun ChatsDrawer(viewModel: AssistantViewModel, onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    val scope = rememberCoroutineScope()
    var keep by remember { mutableStateOf(viewModel.store.enabled) }
    var chats by remember { mutableStateOf<List<com.leftovers.app.ai.ChatStore.Saved>?>(null) }
    var query by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<Long?>(null) }
    var confirmAll by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { chats = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { viewModel.store.list() } }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val width = with(density) { 320.dp.toPx() }
    // 0 is closed (off to the left), 1 open; dragging moves it with the finger.
    val shown = remember { androidx.compose.animation.core.Animatable(0f) }
    val spring = androidx.compose.animation.core.spring<Float>(dampingRatio = 1f, stiffness = 420f)
    LaunchedEffect(Unit) { shown.animateTo(1f, spring) }
    fun close(then: () -> Unit = {}) = scope.launch { shown.animateTo(0f, spring); onDismiss(); then() }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = { close() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.setDimAmount(0f)
        Box(Modifier.fillMaxSize()) {
            // The chat behind, dimmed as the panel comes in; a tap closes it.
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = shown.value }
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f))
                    .pointerInput(Unit) { detectTapGestures { close() } },
            )
            Column(
                Modifier
                    .fillMaxHeight()
                    .width(320.dp)
                    .graphicsLayer { translationX = -width * (1f - shown.value) }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = { scope.launch { if (shown.value < 0.7f) close() else shown.animateTo(1f, spring) } },
                        ) { change, drag ->
                            change.consume()
                            scope.launch { shown.snapTo((shown.value + drag / width).coerceIn(0f, 1f)) }
                        }
                    }
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.Companion.safeDrawing)
                    .padding(horizontal = 12.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Chats", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary, modifier = Modifier.weight(1f))
                    RoundButton(Lucide.X, "Close", { close() }, size = 40.dp, tint = c.textSecondary)
                }
                // Search, as you type.
                Row(
                    Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp)).background(c.glass).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Lucide.Search, contentDescription = null, tint = c.textTertiary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("Search chats", style = MaterialTheme.typography.bodyMedium, color = c.textTertiary)
                        androidx.compose.foundation.text.BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.textPrimary),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) Icon(Lucide.X, contentDescription = "Clear the search", tint = c.textTertiary, modifier = Modifier.size(16.dp).clip(CircleShape).pressable({ query = "" }))
                }
                Spacer(Modifier.height(8.dp))
                DrawerRow(Lucide.PenLine, "New chat", selected = false) { close { viewModel.reset() } }
                Spacer(Modifier.height(6.dp))

                val list = chats.orEmpty().filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) || it.lines.any { l -> l.text.contains(query.trim(), ignoreCase = true) } }
                val today = java.time.LocalDate.now()
                fun day(chat: com.leftovers.app.ai.ChatStore.Saved) = java.time.Instant.ofEpochMilli(chat.updated).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                val groups = list.sortedByDescending { it.updated }.groupBy { chat ->
                    val d = day(chat)
                    when {
                        d == today -> "Today"
                        d == today.minusDays(1) -> "Yesterday"
                        d.isAfter(today.minusDays(7)) -> "Previous 7 days"
                        d.year == today.year -> d.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
                        else -> "${d.year}"
                    }
                }
                androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f)) {
                    if (chats != null && list.isEmpty()) item {
                        Text(
                            when {
                                query.isNotBlank() -> "No chat mentions \u201c${query.trim()}\u201d."
                                keep -> "Your chats will be listed here."
                                else -> "Chats aren't kept on this phone. Turn it on below to come back to them."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textTertiary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                        )
                    }
                    groups.forEach { (label, items) ->
                        item(key = "h-$label") {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = c.textTertiary, modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 4.dp))
                        }
                        items.forEach { chat ->
                            item(key = chat.id) {
                                Box {
                                    DrawerRow(
                                        null,
                                        chat.title.ifBlank { "Chat" },
                                        selected = chat.id == viewModel.openChatId,
                                        onLongPress = { menuFor = chat.id },
                                    ) { close { viewModel.open(chat) } }
                                    androidx.compose.material3.DropdownMenu(
                                        expanded = menuFor == chat.id,
                                        onDismissRequest = { menuFor = null },
                                        shape = RoundedCornerShape(16.dp),
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text("Delete", color = c.negative) },
                                            leadingIcon = { Icon(Lucide.Trash2, contentDescription = null, tint = c.negative, modifier = Modifier.size(18.dp)) },
                                            onClick = {
                                                menuFor = null
                                                viewModel.deleteSaved(chat.id)
                                                chats = chats?.filter { it.id != chat.id }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                // Whether chats are kept, and clearing them, at the foot like an app's own settings.
                com.leftovers.app.ui.components.RowDivider(inset = 0.dp)
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Keep chats on this phone", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                        Text("Never in backups or sent anywhere", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                    }
                    androidx.compose.material3.Switch(
                        checked = keep,
                        onCheckedChange = { on -> viewModel.store.enabled = on; keep = on; if (!on) chats = emptyList() },
                        colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent),
                    )
                }
                if (!chats.isNullOrEmpty()) {
                    Text(
                        if (confirmAll) "Tap again to delete every chat" else "Delete all chats",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.negative,
                        modifier = Modifier.padding(start = 8.dp, bottom = 12.dp).clip(RoundedCornerShape(10.dp)).pressable({
                            if (confirmAll) { viewModel.store.deleteAll(); chats = emptyList(); confirmAll = false } else confirmAll = true
                        }).padding(vertical = 8.dp),
                    )
                }
            }
        }
    }
}

/** One line in the list of chats: a title, raised when it's the open one. */
@Composable
private fun DrawerRow(icon: androidx.compose.ui.graphics.vector.ImageVector?, text: String, selected: Boolean, onLongPress: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = LocalAppColors.current
    val view = androidx.compose.ui.platform.LocalView.current
    Row(
        Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(14.dp))
            .background(if (selected) c.glassStrong else androidx.compose.ui.graphics.Color.Transparent)
            .pointerInput(onLongPress) {
                detectTapGestures(
                    onLongPress = onLongPress?.let { { _: androidx.compose.ui.geometry.Offset -> com.leftovers.app.ui.components.Haptics.select(view); it() } },
                    onTap = { onClick() },
                )
            }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = c.textPrimary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

/**
 * A message arriving: it grows out of its speaker's corner (yours from the right, the AI's from the left) and settles
 * on a spring, with no bounce to speak of. [fresh] is false for messages that were already there, which don't move.
 */
@Composable
private fun Modifier.arrive(fresh: Boolean, mine: Boolean, onArrived: () -> Unit): Modifier {
    if (!fresh) return this
    val p = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        p.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.86f, stiffness = 380f))
        onArrived()
    }
    return graphicsLayer {
        val k = p.value
        alpha = (k * 1.8f).coerceIn(0f, 1f)
        scaleX = 0.88f + 0.12f * k
        scaleY = 0.88f + 0.12f * k
        translationY = (1f - k) * 16.dp.toPx()
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (mine) 1f else 0f, 1f)
    }
}
