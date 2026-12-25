package com.personal.finance.money

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MoneyTest {

    @Test
    fun addsExactly() {
        // The classic floating-point trap: 0.1 + 0.2 must be exactly 0.30.
        assertEquals(Money.parse("0.30"), Money.parse("0.10")!! + Money.parse("0.20")!!)

        // A thousand ¥0.01 entries are exactly ¥10.00.
        assertEquals(Money.yuan(10), List(1000) { Money(1) }.sum())
    }

    @Test
    fun formats() {
        assertEquals("¥0.00", Money.ZERO.format())
        assertEquals("¥16.00", Money(1600).format())
        assertEquals("¥24.50", Money(2450).format())
        assertEquals("¥2,420.00", Money(242_000).format())
        assertEquals("¥1,234,567.89", Money(123_456_789).format())
        assertEquals("−¥97.00", Money(-9700).format())
        assertEquals("2,420", Money(242_000).yuanPart)
        assertEquals("05", Money(1205).fenPart)
    }

    @Test
    fun parsesKeypadInput() {
        assertEquals(Money(2500), Money.parse("25"))
        assertEquals(Money(2500), Money.parse("25."))
        assertEquals(Money(2550), Money.parse("25.5"))
        assertEquals(Money(2505), Money.parse("25.05"))
        assertEquals(Money(50), Money.parse(".5"))
    }

    @Test
    fun rejectsNonAmounts() {
        assertNull(Money.parse(""))
        assertNull(Money.parse("."))
        assertNull(Money.parse("1.234"))
        assertNull(Money.parse("1.2.3"))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("-5"))
    }

    @Test
    fun parsesSignedBalances() {
        assertEquals(Money(-500), Money.parseSigned("-5"))
        assertEquals(Money(-1250), Money.parseSigned("−12.50"))
        assertEquals(Money(124_050), Money.parseSigned(" 1240.5 "))
        assertNull(Money.parseSigned("-"))
        assertNull(Money.parseSigned("--5"))
        assertEquals("1240.50", Money.editText(Money(124_050)))
        assertEquals("-30.00", Money.editText(Money(-3_000)))
        assertEquals("", Money.editText(Money.ZERO))
        assertEquals(Money(124_050), Money.parseSigned(Money.editText(Money(124_050))))
    }
}
