package com.personal.finance.consultant

import com.personal.finance.data.ApiUsageEntity
import com.personal.finance.data.ChatMessageEntity
import com.personal.finance.data.ChatSectionEntity
import com.personal.finance.data.ConversationEntity
import com.personal.finance.data.ChatRole
import com.personal.finance.data.ConsultantNoteEntity
import com.personal.finance.data.FinanceRepository
import com.personal.finance.data.SecretStore
import com.personal.finance.data.SettingEntity
import com.personal.finance.domain.MoneyBrief
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

/**
 * The Consultant: answers questions about the user's money, only when asked.
 *
 * Lives as long as the app, so a question keeps going if the user switches tabs while Claude thinks.
 * Each question goes out with the latest money summary from [MoneyBrief]; the summary is only added
 * again when the data changed. The conversation is stored exactly as sent and only ever appended to.
 */
class Consultant(
    private val repository: FinanceRepository,
    private val secrets: SecretStore,
    private val api: ClaudeApi,
    private val clock: Clock = Clock.System,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val chatDao = repository.db.chatDao()
    private val noteDao = repository.db.noteDao()
    private val settingDao = repository.db.settingDao()
    private val conversationDao = repository.db.conversationDao()
    private val usageDao = repository.db.usageDao()
    private val lock = Mutex()

    data class State(
        /** The question being answered right now, if any. */
        val sending: String? = null,
        /** The last question that failed, with why. It is put back in the input box. */
        val failure: Failure? = null,
    )

    data class Failure(val problem: Problem, val question: String)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** The chat on screen. A new chat has an id but no row in the chat list until its first answer. */
    val conversationId: Flow<Long?> =
        settingDao.observe(KEY_CONVERSATION).map { it?.toLongOrNull() }

    /** Every saved chat, most recent first. */
    val conversations: Flow<List<ConversationEntity>> = conversationDao.observeAll()

    val sections: Flow<List<ChatSectionEntity>> = conversationDao.observeSections()

    /** Tokens used by every answer, oldest first, for the usage estimate in Settings. */
    val usage: Flow<List<ApiUsageEntity>> = usageDao.observeAll()

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentConversation: Flow<ConversationEntity?> =
        conversationId.flatMapLatest { id -> if (id == null) flowOf(null) else conversationDao.observe(id) }

    /** The current chat, oldest first, money summaries included (the screen hides those). */
    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: Flow<List<ChatMessageEntity>> =
        conversationId.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else chatDao.observeConversation(id) }

    val notes: Flow<List<ConsultantNoteEntity>> = noteDao.observeAll()

    /** Notes saved by replies in the current chat, shown as "Remembered" under the reply that saved them. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val rememberedHere: Flow<List<ConsultantNoteEntity>> =
        conversationId.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else noteDao.observeForConversation(id) }

    init {
        // A question cut off by the app closing has no answer; drop it so the chat stays valid.
        scope.launch {
            lock.withLock {
                conversationId.first()?.let { dropUnanswered(it) }
                addMissingConversations()
            }
        }
    }

    fun send(question: String) {
        val q = question.trim()
        if (q.isEmpty() || _state.value.sending != null) return
        _state.value = State(sending = q)
        scope.launch {
            val problem = try {
                lock.withLock { exchange(q) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Problem.BAD_REQUEST
            }
            _state.value = State(failure = problem?.let { Failure(it, q) })
        }
    }

    fun dismissFailure() {
        if (_state.value.sending == null) _state.value = State()
    }

    /** Starts a fresh chat. The old one stays in the database. */
    fun newChat() {
        if (_state.value.sending != null) return
        _state.value = State()
        scope.launch {
            lock.withLock { settingDao.put(SettingEntity(KEY_CONVERSATION, clock.now().toEpochMilliseconds().toString())) }
        }
    }

    /** Opens a chat from the list. */
    fun openChat(id: Long) {
        if (_state.value.sending != null) return
        _state.value = State()
        scope.launch { lock.withLock { settingDao.put(SettingEntity(KEY_CONVERSATION, id.toString())) } }
    }

    fun renameChat(id: Long, title: String) {
        val clean = title.trim().take(TITLE_MAX)
        if (clean.isEmpty()) return
        scope.launch { conversationDao.get(id)?.let { conversationDao.update(it.copy(title = clean)) } }
    }

    /** Files a chat under a section, or under none when [sectionId] is null. */
    fun moveChat(id: Long, sectionId: Long?) {
        scope.launch { conversationDao.get(id)?.let { conversationDao.update(it.copy(sectionId = sectionId)) } }
    }

    /** Deletes a chat and its messages for good. Its usage stays counted, since it was paid for. */
    fun deleteChat(id: Long) {
        scope.launch {
            lock.withLock {
                if (_state.value.sending != null && conversationId.first() == id) return@withLock
                conversationDao.deleteMessages(id)
                conversationDao.delete(id)
                if (conversationId.first() == id) {
                    settingDao.put(SettingEntity(KEY_CONVERSATION, clock.now().toEpochMilliseconds().toString()))
                }
            }
        }
    }

    fun addSection(name: String) {
        val clean = name.trim().take(SECTION_MAX)
        if (clean.isEmpty()) return
        scope.launch { conversationDao.insertSection(ChatSectionEntity(name = clean, sortOrder = conversationDao.nextSectionOrder())) }
    }

    fun renameSection(id: Long, name: String) {
        val clean = name.trim().take(SECTION_MAX)
        if (clean.isEmpty()) return
        scope.launch { conversationDao.section(id)?.let { conversationDao.updateSection(it.copy(name = clean)) } }
    }

    /** Deletes a section. Its chats stay, filed under no section. */
    fun deleteSection(id: Long) {
        scope.launch {
            conversationDao.unfile(id)
            conversationDao.deleteSection(id)
        }
    }

    /** "Use this plan": marks it agreed and remembers it, so later chats can check on it. */
    fun acceptPlan(messageId: Long) {
        scope.launch {
            lock.withLock {
                val message = chatDao.get(messageId) ?: return@withLock
                if (message.planAccepted) return@withLock
                val plan = ConsultantReply.parse(message.text)?.plan ?: return@withLock
                chatDao.update(message.copy(planAccepted = true))
                val today = clock.todayIn(TimeZone.currentSystemDefault())
                val changes = plan.items.joinToString("; ") { "${it.category}: ${it.detail} (${it.saves.formatWhole()})" }
                addNote("On $today the user agreed to this plan, saving ${plan.total.formatWhole()} ${plan.by}: $changes")
            }
        }
    }

    fun deleteNote(id: Long) {
        scope.launch { noteDao.delete(id) }
    }

    fun forgetEverything() {
        scope.launch { noteDao.deleteAll() }
    }

    /** One question and its answer. Returns why it failed, or null. */
    private suspend fun exchange(question: String): Problem? {
        val key = secrets.get(SecretStore.CLAUDE_API_KEY) ?: return Problem.NO_KEY
        val conversation = conversationId.first() ?: clock.now().toEpochMilliseconds().also {
            settingDao.put(SettingEntity(KEY_CONVERSATION, it.toString()))
        }
        dropUnanswered(conversation)

        val history = chatDao.conversation(conversation)
        val brief = currentBrief()
        val now = clock.now().toEpochMilliseconds()
        val added = mutableListOf<Long>()
        added += chatDao.insert(ChatMessageEntity(conversationId = conversation, role = ChatRole.USER, text = question, createdAt = now))
        if (history.lastOrNull { it.role == ChatRole.CONTEXT }?.text != brief) {
            added += chatDao.insert(ChatMessageEntity(conversationId = conversation, role = ChatRole.CONTEXT, text = brief, createdAt = now))
        }

        val turns = chatDao.conversation(conversation).map { it.toTurn() }
        val result = api.ask(key, turns, repository.claudeModel.first(), repository.claudeEffort.first())
        result.usage.forEach { u ->
            usageDao.insert(
                ApiUsageEntity(
                    conversationId = conversation,
                    model = u.model,
                    inputTokens = u.inputTokens,
                    outputTokens = u.outputTokens,
                    cacheReadTokens = u.cacheReadTokens,
                    cacheWriteTokens = u.cacheWriteTokens,
                    createdAt = clock.now().toEpochMilliseconds(),
                ),
            )
        }
        return when (result) {
            is ClaudeResult.Answer -> {
                val replyId = chatDao.insert(
                    ChatMessageEntity(
                        conversationId = conversation,
                        role = ChatRole.ASSISTANT,
                        text = result.text,
                        contentJson = result.contentJson,
                        createdAt = clock.now().toEpochMilliseconds(),
                    ),
                )
                ConsultantReply.parse(result.text)?.remember?.forEach { addNote(it, messageId = replyId) }
                val existing = conversationDao.get(conversation)
                if (existing == null) {
                    conversationDao.insert(ConversationEntity(conversation, titleFrom(question), createdAt = now, updatedAt = now))
                } else {
                    conversationDao.update(existing.copy(updatedAt = now))
                }
                null
            }
            is ClaudeResult.Failed -> {
                chatDao.delete(added)
                result.problem
            }
        }
    }

    /** Removes trailing messages that never got an answer (the API needs every turn answered). */
    private suspend fun dropUnanswered(conversation: Long) {
        val dangling = chatDao.conversation(conversation).takeLastWhile { it.role != ChatRole.ASSISTANT }
        if (dangling.isNotEmpty()) chatDao.delete(dangling.map { it.id })
    }

    /** Gives chats made before the chat list existed a row, titled with their first question. */
    private suspend fun addMissingConversations() {
        for (id in conversationDao.missingIds()) {
            val first = conversationDao.firstQuestion(id) ?: continue
            conversationDao.insert(
                ConversationEntity(
                    id = id,
                    title = titleFrom(first.text),
                    createdAt = first.createdAt,
                    updatedAt = conversationDao.lastActivity(id) ?: first.createdAt,
                ),
            )
        }
    }

    private suspend fun currentBrief(): String {
        val tz = TimeZone.currentSystemDefault()
        return MoneyBrief.build(
            entries = repository.allEntries.first(),
            accounts = repository.allAccounts.first(),
            categories = repository.allCategories.first(),
            budget = repository.monthlyBudget.first(),
            monthStartDay = repository.monthStartDay.first(),
            today = clock.now().toLocalDateTime(tz).date,
            timeZone = tz,
            notes = noteDao.all().map { it.text },
            fx = repository.fx(tz).first(),
        )
    }

    private suspend fun addNote(text: String, messageId: Long? = null) {
        noteDao.insert(ConsultantNoteEntity(text = text.take(500), createdAt = clock.now().toEpochMilliseconds(), messageId = messageId))
    }

    private fun ChatMessageEntity.toTurn(): Turn = when (role) {
        ChatRole.USER -> Turn.User(text)
        ChatRole.CONTEXT -> Turn.Context(text)
        ChatRole.ASSISTANT -> Turn.Assistant(contentJson ?: "[]")
    }

    companion object {
        const val KEY_CONVERSATION = "consultant_conversation"
        const val TITLE_MAX = 60
        const val SECTION_MAX = 30

        /** A chat's first title: its first question, cut at a word near 40 characters. */
        fun titleFrom(question: String): String {
            val q = question.trim().replace(Regex("\\s+"), " ")
            if (q.length <= 40) return q
            val cut = q.take(40).substringBeforeLast(' ').takeIf { it.length >= 20 } ?: q.take(40)
            return cut.trimEnd(',', '.', ';', ':') + "…"
        }
    }
}
