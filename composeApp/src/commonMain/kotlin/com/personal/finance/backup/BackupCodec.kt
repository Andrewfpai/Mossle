package com.personal.finance.backup

import com.personal.finance.data.AccountEntity
import com.personal.finance.data.AccountKind
import com.personal.finance.data.ApiUsageEntity
import com.personal.finance.data.CategoryEntity
import com.personal.finance.domain.CategoryTree
import com.personal.finance.data.ChatMessageEntity
import com.personal.finance.data.ChatRole
import com.personal.finance.data.ChatSectionEntity
import com.personal.finance.data.ConsultantNoteEntity
import com.personal.finance.data.ConversationEntity
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.data.Repeat
import com.personal.finance.data.RepeatingEntity
import com.personal.finance.data.SettingEntity
import com.personal.finance.domain.localDateTime
import com.personal.finance.money.Money
import com.personal.finance.ui.hhmm
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** Everything a backup holds: every table, except the backup's own settings. Secrets are never in it. */
data class BackupData(
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val entries: List<EntryEntity>,
    val settings: List<SettingEntity>,
    val messages: List<ChatMessageEntity>,
    val notes: List<ConsultantNoteEntity>,
    val conversations: List<ConversationEntity>,
    val sections: List<ChatSectionEntity>,
    val usage: List<ApiUsageEntity>,
    /** Missing from backups made before repeating entries existed. */
    val repeating: List<RepeatingEntity> = emptyList(),
    /** When the backup was made (epoch ms); 0 while building it. */
    val exportedAt: Long = 0,
)

/**
 * The backup file: plain JSON, readable in any text editor, so the data is never locked in the app.
 * Format 1. Field names match the database columns.
 */
object BackupCodec {
    const val APP = "mossle"

    /** Backups made before the app was renamed. */
    private const val OLD_APP = "personal-finance"
    const val FORMAT = 1

    private val json = Json { prettyPrint = false }

    fun encode(data: BackupData): String = json.encodeToString(JsonElement.serializer(), toJson(data))

    /** A fingerprint of the contents (not the time it was made), to skip uploading what's already there. */
    fun contentHash(data: BackupData): String {
        val text = encode(data.copy(exportedAt = 0))
        // 64-bit FNV-1a: plenty to notice a change, and the same on every platform.
        var h = -0x340d631b7bdddcdbL
        for (ch in text) {
            h = h xor ch.code.toLong()
            h *= 0x100000001b3L
        }
        return h.toULong().toString(16)
    }

    fun decode(text: String): BackupData {
        val root = try {
            json.parseToJsonElement(text).jsonObject
        } catch (e: Exception) {
            throw BackupException("This isn't a backup file from this app.")
        }
        if (root.str("app") != APP && root.str("app") != OLD_APP) throw BackupException("This isn't a backup file from this app.")
        val format = root.long("format")
        if (format > FORMAT) throw BackupException("This backup was made by a newer version of the app. Update the app first.")
        return try {
            BackupData(
                accounts = root.list("accounts").map { o ->
                    AccountEntity(
                        id = o.long("id"), name = o.str("name"), kind = AccountKind.valueOf(o.str("kind")),
                        openingBalanceFen = o.long("openingBalanceFen"), sortOrder = o.long("sortOrder").toInt(), archived = o.bool("archived"),
                        currency = o.strOrNull("currency") ?: "CNY", // backups from before currencies were all yuan
                    )
                },
                categories = root.list("categories").map { o ->
                    CategoryEntity(
                        id = o.long("id"), name = o.str("name"), iconKey = o.str("iconKey"), kind = EntryType.valueOf(o.str("kind")),
                        sortOrder = o.long("sortOrder").toInt(), archived = o.bool("archived"),
                        parentId = o.longOrNull("parentId"),
                    )
                },
                entries = root.list("entries").map { o ->
                    EntryEntity(
                        id = o.long("id"), type = EntryType.valueOf(o.str("type")), amountFen = o.long("amountFen"),
                        categoryId = o.longOrNull("categoryId"), accountId = o.long("accountId"), toAccountId = o.longOrNull("toAccountId"),
                        note = o.str("note"), occurredAt = o.long("occurredAt"), createdAt = o.long("createdAt"), updatedAt = o.long("updatedAt"),
                        toAmountFen = o.longOrNull("toAmountFen"),
                    )
                },
                settings = root.list("settings").map { o -> SettingEntity(o.str("key"), o.str("value")) },
                messages = root.list("messages").map { o ->
                    ChatMessageEntity(
                        id = o.long("id"), conversationId = o.long("conversationId"), role = ChatRole.valueOf(o.str("role")),
                        text = o.str("text"), contentJson = o.strOrNull("contentJson"), planAccepted = o.bool("planAccepted"), createdAt = o.long("createdAt"),
                    )
                },
                notes = root.list("notes").map { o -> ConsultantNoteEntity(o.long("id"), o.str("text"), o.long("createdAt"), o.longOrNull("messageId")) },
                conversations = root.list("conversations").map { o ->
                    ConversationEntity(o.long("id"), o.str("title"), o.longOrNull("sectionId"), o.long("createdAt"), o.long("updatedAt"))
                },
                sections = root.list("sections").map { o -> ChatSectionEntity(o.long("id"), o.str("name"), o.long("sortOrder").toInt()) },
                usage = root.list("usage").map { o ->
                    ApiUsageEntity(
                        id = o.long("id"), conversationId = o.long("conversationId"), model = o.str("model"),
                        inputTokens = o.long("inputTokens"), outputTokens = o.long("outputTokens"),
                        cacheReadTokens = o.long("cacheReadTokens"), cacheWriteTokens = o.long("cacheWriteTokens"), createdAt = o.long("createdAt"),
                    )
                },
                repeating = root.list("repeating").map { o ->
                    RepeatingEntity(
                        id = o.long("id"), type = EntryType.valueOf(o.str("type")), amountFen = o.long("amountFen"),
                        categoryId = o.longOrNull("categoryId"), accountId = o.long("accountId"), toAccountId = o.longOrNull("toAccountId"),
                        note = o.str("note"), repeat = Repeat.valueOf(o.str("repeat")), startDate = o.str("startDate"),
                        nextDate = o.str("nextDate"), minuteOfDay = o.long("minuteOfDay").toInt(), createdAt = o.long("createdAt"),
                        toAmountFen = o.longOrNull("toAmountFen"),
                    )
                },
                exportedAt = root.long("exportedAt"),
            ).also(::check)
        } catch (e: BackupException) {
            throw e
        } catch (e: Exception) {
            throw BackupException("This backup file is damaged and can't be read.")
        }
    }

    /** Every entry must point at an account and category that are in the file, or restoring would fail halfway. */
    private fun check(data: BackupData) {
        val accountIds = data.accounts.map { it.id }.toSet()
        val categoryIds = data.categories.map { it.id }.toSet()
        if (data.accounts.isEmpty()) throw BackupException("This backup has no accounts in it.")
        val broken = data.entries.any { e ->
            e.accountId !in accountIds || (e.toAccountId != null && e.toAccountId !in accountIds) ||
                (e.categoryId != null && e.categoryId !in categoryIds)
        } || data.repeating.any { r ->
            r.accountId !in accountIds || (r.toAccountId != null && r.toAccountId !in accountIds) ||
                (r.categoryId != null && r.categoryId !in categoryIds)
        }
        val byId = data.categories.associateBy { it.id }
        val badParent = data.categories.any { c ->
            val parent = c.parentId?.let(byId::get)
            c.parentId != null && (parent == null || parent.parentId != null || parent.kind != c.kind)
        }
        if (broken || badParent) throw BackupException("This backup file is damaged and can't be read.")
    }

    private fun toJson(d: BackupData): JsonObject = buildJsonObject {
        put("app", APP)
        put("format", FORMAT)
        put("exportedAt", d.exportedAt)
        put("accounts", array(d.accounts) {
            put("id", it.id); put("name", it.name); put("kind", it.kind.name)
            put("openingBalanceFen", it.openingBalanceFen); put("sortOrder", it.sortOrder); put("archived", it.archived)
            put("currency", it.currency)
        })
        put("categories", array(d.categories) {
            put("id", it.id); put("name", it.name); put("iconKey", it.iconKey); put("kind", it.kind.name)
            put("sortOrder", it.sortOrder); put("archived", it.archived); put("parentId", it.parentId)
        })
        put("entries", array(d.entries) {
            put("id", it.id); put("type", it.type.name); put("amountFen", it.amountFen); put("categoryId", it.categoryId)
            put("accountId", it.accountId); put("toAccountId", it.toAccountId); put("note", it.note)
            put("occurredAt", it.occurredAt); put("createdAt", it.createdAt); put("updatedAt", it.updatedAt)
            put("toAmountFen", it.toAmountFen)
        })
        put("settings", array(d.settings) { put("key", it.key); put("value", it.value) })
        put("messages", array(d.messages) {
            put("id", it.id); put("conversationId", it.conversationId); put("role", it.role.name); put("text", it.text)
            put("contentJson", it.contentJson); put("planAccepted", it.planAccepted); put("createdAt", it.createdAt)
        })
        put("notes", array(d.notes) { put("id", it.id); put("text", it.text); put("createdAt", it.createdAt); put("messageId", it.messageId) })
        put("conversations", array(d.conversations) {
            put("id", it.id); put("title", it.title); put("sectionId", it.sectionId); put("createdAt", it.createdAt); put("updatedAt", it.updatedAt)
        })
        put("sections", array(d.sections) { put("id", it.id); put("name", it.name); put("sortOrder", it.sortOrder) })
        put("usage", array(d.usage) {
            put("id", it.id); put("conversationId", it.conversationId); put("model", it.model)
            put("inputTokens", it.inputTokens); put("outputTokens", it.outputTokens)
            put("cacheReadTokens", it.cacheReadTokens); put("cacheWriteTokens", it.cacheWriteTokens); put("createdAt", it.createdAt)
        })
        put("repeating", array(d.repeating) {
            put("id", it.id); put("type", it.type.name); put("amountFen", it.amountFen); put("categoryId", it.categoryId)
            put("accountId", it.accountId); put("toAccountId", it.toAccountId); put("note", it.note); put("repeat", it.repeat.name)
            put("startDate", it.startDate); put("nextDate", it.nextDate); put("minuteOfDay", it.minuteOfDay); put("createdAt", it.createdAt)
            put("toAmountFen", it.toAmountFen)
        })
    }

    /**
     * Entries as CSV for Excel or Numbers: one row each, newest first. Starts with a byte-order mark
     * so Excel reads Chinese notes correctly.
     */
    fun csv(entries: List<EntryEntity>, categories: List<CategoryEntity>, accounts: List<AccountEntity>, tz: TimeZone): String {
        val cat = categories.associateBy { it.id }
        val acc = accounts.associateBy { it.id }
        val sb = StringBuilder("\uFEFF")
        sb.append("Date,Time,Type,Amount,Currency,Category,Account,To account,Note\r\n")
        entries.sortedByDescending { it.occurredAt }.forEach { e ->
            val at = e.localDateTime(tz)
            val amount = Money(e.amountFen).let { (if (e.type == EntryType.EXPENSE) "-" else "") + Money.editText(it) }
            listOf(
                at.date.toString(),
                at.time.hhmm(),
                e.type.name.lowercase().replaceFirstChar { it.uppercase() },
                amount,
                acc[e.accountId]?.currency ?: "CNY",
                e.categoryId?.let { CategoryTree.label(it, cat) }.orEmpty(),
                acc[e.accountId]?.name.orEmpty(),
                e.toAccountId?.let { acc[it]?.name }.orEmpty(),
                e.note,
            ).joinTo(sb, ",") { cell(it) }
            sb.append("\r\n")
        }
        return sb.toString()
    }

    private fun cell(text: String): String =
        if (text.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + text.replace("\"", "\"\"") + "\"" else text

    private fun <T> array(items: List<T>, fill: kotlinx.serialization.json.JsonObjectBuilder.(T) -> Unit): JsonArray =
        buildJsonArray { items.forEach { add(buildJsonObject { fill(it) }) } }

    private fun JsonObject.list(name: String): List<JsonObject> = (this[name] as? JsonArray)?.map { it.jsonObject } ?: emptyList()
    private fun JsonObject.str(name: String): String = this[name]?.jsonPrimitive?.content ?: throw BackupException("This backup file is damaged and can't be read.")
    private fun JsonObject.strOrNull(name: String): String? = this[name]?.takeUnless { it is JsonNull }?.jsonPrimitive?.content
    private fun JsonObject.long(name: String): Long = this[name]?.jsonPrimitive?.longOrNull ?: throw BackupException("This backup file is damaged and can't be read.")
    private fun JsonObject.longOrNull(name: String): Long? = this[name]?.takeUnless { it is JsonNull }?.jsonPrimitive?.longOrNull
    private fun JsonObject.bool(name: String): Boolean = this[name]?.jsonPrimitive?.booleanOrNull ?: false
}

/** A backup couldn't be read or written; the message is for the user. */
class BackupException(message: String) : Exception(message)
