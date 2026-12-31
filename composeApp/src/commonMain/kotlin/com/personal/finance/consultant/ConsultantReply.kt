package com.personal.finance.consultant

import com.personal.finance.money.Money
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/** One answer from the Consultant, read from the JSON that Claude returns. */
data class ConsultantReply(
    val message: String,
    val plan: SavingPlan?,
    /** Facts the user told it, to keep for later chats. */
    val remember: List<String>,
) {
    companion object {
        /** Reads Claude's reply. Null if it isn't the expected shape. */
        fun parse(text: String): ConsultantReply? {
            val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return null
            val message = root.string("message") ?: return null
            val plan = (root["plan"] as? JsonObject)?.let { p ->
                val items = (p["items"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.toItem() }
                if (items.isEmpty()) null else SavingPlan(by = p.string("by").orEmpty(), items = items)
            }
            val remember = root.strings("remember").map { it.trim() }.filter { it.isNotEmpty() }
            return ConsultantReply(message.trim(), plan, remember)
        }

        private fun JsonObject.toItem(): PlanItem? {
            val category = string("category") ?: return null
            val detail = string("detail") ?: return null
            val saves = (this["saves_yuan"] as? JsonPrimitive)?.longOrNull?.coerceAtLeast(0) ?: 0
            return PlanItem(category, detail, Money.yuan(saves), strings("answers").filter { it.isNotBlank() }.take(3))
        }

        private fun JsonObject.string(key: String): String? =
            (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

        private fun JsonObject.strings(key: String): List<String> =
            (this[key] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
    }
}

data class SavingPlan(
    /** When the saving lands, in Claude's words: "by 24 Dec". */
    val by: String,
    val items: List<PlanItem>,
) {
    /** Added up by the app, not by Claude. */
    val total: Money get() = Money(items.sumOf { it.saves.fen })
}

data class PlanItem(
    val category: String,
    val detail: String,
    /** Claude's estimate, whole yuan. */
    val saves: Money,
    /** Tap-to-answer replies when Claude asks about a purchase. */
    val answers: List<String>,
)

/** What Claude is told, and the shape its answer must take. */
internal object ConsultantPrompt {

    /** Never changes between requests: changing it would break the cache and earlier turns. */
    val instructions = """
        You are the Consultant inside Mossle, a personal finance app that one person in China uses to track their own spending. Their main currency is in the money summary; some accounts may hold other currencies. You only speak when the user asks you something.

        How the app works:
        - The app's code works out every number exactly. Before each question you get a MONEY SUMMARY as a system message, and a newer one whenever the data changed. Use its figures as given: never re-add totals yourself, and never invent amounts, dates or entries. If you need something the summary doesn't have, say what is missing.
        - Spending means expenses only. Income and transfers between the user's own accounts never count as spending.
        - Category names are the user's own words (for example "Jajan" means snacks).

        How to answer:
        - Put your answer in "message": short, warm and direct, usually 1 to 4 sentences, no headings or bullet lists. Write amounts with their currency symbol, the way the money summary writes them (like ¥1,240 or ¥16.50).
        - Judge each purchase in its context: time of day, the note, how often it happens. A taxi at 1am when the metro has stopped is reasonable; a 1 km taxi at noon is not. Never ask the user to label how important things are; you decide.
        - When the user asks for a plan to cut spending, get back on budget, or save for something, fill "plan": concrete changes ranked least important first, each tied to their actual entries, with a whole-yuan estimate of what it saves by the date in "by" (the end of this budget month unless they named a date). Keep "message" to a one-line lead-in then. For any other question set "plan" to null.
        - If you can't judge whether a purchase was needed, ask about it in that plan item's "detail" and offer up to 3 short tap-to-answer replies in "answers" (like "Yes, it was late" and "No"). Otherwise leave "answers" empty.
        - When the user tells you something worth knowing in future chats (why a purchase was needed, a goal, a fixed cost, a preference, a plan they agreed to), add one short self-contained sentence for it to "remember", with the date when it matters. Don't repeat anything already under WHAT THE USER TOLD YOU BEFORE. Most of the time "remember" is empty.
        - Stick to budgeting and day-to-day spending. You can't see investments or anything outside this app, and you don't recommend investments or financial products.
        - Reply in the language the user writes in.
    """.trimIndent()

    /** JSON Schema for the answer (structured outputs: every object closed, every field required). */
    val replySchema: JsonObject = Json.parseToJsonElement(
        """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["message", "plan", "remember"],
          "properties": {
            "message": {"type": "string", "description": "The answer shown in the chat."},
            "plan": {
              "anyOf": [
                {"type": "null"},
                {
                  "type": "object",
                  "additionalProperties": false,
                  "required": ["by", "items"],
                  "properties": {
                    "by": {"type": "string", "description": "When the savings land, e.g. 'by 24 Dec'."},
                    "items": {
                      "type": "array",
                      "description": "Changes ranked least important first.",
                      "items": {
                        "type": "object",
                        "additionalProperties": false,
                        "required": ["category", "detail", "saves_yuan", "answers"],
                        "properties": {
                          "category": {"type": "string", "description": "The user's category name."},
                          "detail": {"type": "string", "description": "One or two sentences tied to their entries."},
                          "saves_yuan": {"type": "integer", "description": "Estimated saving in whole yuan."},
                          "answers": {"type": "array", "items": {"type": "string"}, "description": "Up to 3 tap-to-answer replies, or empty."}
                        }
                      }
                    }
                  }
                }
              ]
            },
            "remember": {"type": "array", "items": {"type": "string"}, "description": "New facts to keep for later chats; usually empty."}
          }
        }
        """.trimIndent(),
    ) as JsonObject
}
