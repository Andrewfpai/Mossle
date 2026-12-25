package com.personal.finance.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ApiKeyTest {
    // Made-up key of the right shape; not a real key.
    private val fake = "sk-ant-api03-" + "x".repeat(40) + "Ab12"

    @Test
    fun cleansPastedWhitespace() {
        assertEquals(fake, ApiKey.clean("  ${fake.take(20)}\n${fake.drop(20)} "))
    }

    @Test
    fun catchesWrongPastes() {
        assertNull(ApiKey.problem(fake))
        assertNotNull(ApiKey.problem(""))
        assertNotNull(ApiKey.problem("sk-proj-" + "x".repeat(40)))
        assertNotNull(ApiKey.problem("sk-ant-short"))
    }

    @Test
    fun masksAllButTheEnd() {
        assertEquals("sk-ant-…Ab12", ApiKey.masked(fake))
    }
}
