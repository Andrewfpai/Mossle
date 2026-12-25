package com.personal.finance.domain

import com.personal.finance.data.EntryType
import com.personal.finance.money.Money
import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AmountKeypadTest {

    private fun type(keys: String): String = keys.fold("") { input, key -> AmountKeypad.press(input, key) }

    @Test
    fun typesNormalAmounts() {
        assertEquals("25", type("25"))
        assertEquals("25.5", type("25.5"))
        assertEquals("25.05", type("25.05"))
        assertEquals(Money(2505), AmountKeypad.amount(type("25.05")))
    }

    @Test
    fun ignoresKeysThatWouldMakeABadAmount() {
        assertEquals("25.05", type("25.059")) // 2 decimals max
        assertEquals("25.5", type("25..5")) // one dot
        assertEquals("0.5", type(".5")) // leading dot becomes 0.
        assertEquals("5", type("05")) // no leading zero
        assertEquals("0", type("00"))
        assertEquals("999999999", type("9999999999")) // 9 whole digits max
    }

    @Test
    fun backspace() {
        assertEquals("25.", AmountKeypad.backspace("25.5"))
        assertEquals("", AmountKeypad.backspace("2"))
        assertEquals("", AmountKeypad.backspace(""))
    }

    @Test
    fun displayShowsTypedPartAndDimmedHint() {
        assertEquals(AmountDisplay("", "¥0.00"), AmountKeypad.display(""))
        assertEquals(AmountDisplay("¥25", ".00"), AmountKeypad.display("25"))
        assertEquals(AmountDisplay("¥25.", "00"), AmountKeypad.display("25."))
        assertEquals(AmountDisplay("¥25.5", "0"), AmountKeypad.display("25.5"))
        assertEquals(AmountDisplay("¥2,500", ".00"), AmountKeypad.display("2500"))
    }

    @Test
    fun draftValidation() {
        val ok = EntryDraft(EntryType.EXPENSE, Money(2500), categoryId = 1, accountId = 1, toAccountId = null, note = "", occurredAt = Instant.DISTANT_PAST)
        assertNull(ok.problem())
        assertEquals("Enter an amount", ok.copy(amount = Money.ZERO).problem())
        assertEquals("Pick a category", ok.copy(categoryId = null).problem())

        val transfer = ok.copy(type = EntryType.TRANSFER, categoryId = null, toAccountId = 2)
        assertNull(transfer.problem())
        assertEquals("Pick two different accounts", transfer.copy(toAccountId = 1).problem())
        assertEquals("Pick where the money goes", transfer.copy(toAccountId = null).problem())
    }
}
