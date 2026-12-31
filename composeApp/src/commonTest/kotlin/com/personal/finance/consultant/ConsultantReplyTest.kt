package com.personal.finance.consultant

import com.personal.finance.money.Money
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ConsultantReplyTest {

    @Test
    fun readsAPlanAndAddsUpTheSavingsItself() {
        val reply = ConsultantReply.parse(
            """
            {"message":"You're ¥97 over pace. Here's a plan, least important first.",
             "plan":{"by":"by 31 Dec","items":[
               {"category":"Jajan","detail":"9 milk teas this month. Keep 1 a week.","saves_yuan":50,"answers":[]},
               {"category":"Transport","detail":"Was the Didi on Dec 23 needed?","saves_yuan":45,"answers":["Yes, it was late","No"]},
               {"category":"Subscriptions","detail":"Music app unused since Nov.","saves_yuan":15,"answers":[]}]},
             "remember":[]}
            """.trimIndent(),
        )!!
        val plan = reply.plan!!
        assertEquals(3, plan.items.size)
        assertEquals(Money.yuan(110), plan.total)
        assertEquals(listOf("Yes, it was late", "No"), plan.items[1].answers)
        assertEquals("by 31 Dec", plan.by)
    }

    @Test
    fun plainAnswersHaveNoPlan() {
        val reply = ConsultantReply.parse("""{"message":"You're on track.","plan":null,"remember":["Saving for a jacket."]}""")!!
        assertNull(reply.plan)
        assertEquals(listOf("Saving for a jacket."), reply.remember)
    }

    @Test
    fun rejectsAnythingElse() {
        assertNull(ConsultantReply.parse("Sure! Here's the plan"))
        assertNull(ConsultantReply.parse("""{"plan":null}"""))
    }

    @Test
    fun requestKeepsTheConversationInOrder() {
        val body = buildRequestBody(
            listOf(
                Turn.User("How am I doing?"),
                Turn.Context("MONEY SUMMARY ..."),
                Turn.Assistant("""[{"type":"thinking","thinking":"","signature":"abc"},{"type":"text","text":"{}"}]"""),
                Turn.User("And now?"),
            ),
        )
        assertEquals("claude-opus-5-6", body["model"]!!.jsonPrimitive.content)
        val messages = body["messages"] as JsonArray
        assertEquals(listOf("user", "system", "assistant", "user"), messages.map { it.jsonObject["role"]!!.jsonPrimitive.content })
        // Past replies are replayed whole, thinking block included.
        assertEquals("abc", ((messages[2].jsonObject["content"] as JsonArray)[0] as JsonObject)["signature"]!!.jsonPrimitive.content)
        val format = body["output_config"]!!.jsonObject["format"]!!.jsonObject
        assertEquals("json_schema", format["type"]!!.jsonPrimitive.content)
        assertEquals("default", body["fallbacks"]!!.jsonPrimitive.content)
        assertEquals("medium", body["output_config"]!!.jsonObject["effort"]!!.jsonPrimitive.content)
    }

    @Test
    fun requestUsesTheChosenModelAndEffort() {
        val body = buildRequestBody(listOf(Turn.User("Hi")), ClaudeModel.HAIKU, ClaudeEffort.XHIGH)
        assertEquals("claude-haiku-5-5", body["model"]!!.jsonPrimitive.content)
        assertEquals("xhigh", body["output_config"]!!.jsonObject["effort"]!!.jsonPrimitive.content)
        assertEquals(ClaudeModel.DEFAULT, ClaudeModel.fromId("claude-something-old"))
        assertEquals(ClaudeEffort.MEDIUM, ClaudeEffort.fromKey(null))
    }
}
