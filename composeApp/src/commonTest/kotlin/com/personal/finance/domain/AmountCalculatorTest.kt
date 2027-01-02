package com.personal.finance.domain

import com.personal.finance.money.Currencies
import com.personal.finance.money.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** The number pad as a calculator: 12 + 8.5 × 3. */
class AmountCalculatorTest {

    private val idr = Currencies.of("IDR")

    private fun type(keys: String, currency: com.personal.finance.money.Currency = Currencies.CNY): String =
        keys.fold("") { input, key -> AmountKeypad.press(input, key, currency) }

    private fun total(keys: String) = AmountKeypad.amount(type(keys))

    @Test
    fun timesAndDivideComeFirst() {
        assertEquals(Money(3600), total("12+8×3"))
        assertEquals(Money(3750), total("12+8.5×3"))
        assertEquals(Money(700), total("10−6÷2"))
        assertEquals(Money(1700), total("12+8−3"))
    }

    @Test
    fun roundsToTheFen() {
        assertEquals(Money(333), total("10÷3"))
        assertEquals(Money(625), total("2.5×2.5"))
        assertEquals(Money(667), total("20÷3"))
    }

    @Test
    fun operatorRules() {
        assertEquals("", type("+")) // nothing to add to yet
        assertEquals("12-", type("12+−")) // second operator replaces the first
        assertEquals("12+", type("12.+")) // a dangling dot is dropped
        assertEquals(Money(1200), total("12+")) // trailing operator ignored
        assertNull(AmountKeypad.problem(type("12+")))
    }

    @Test
    fun numberRulesApplyToEachNumber() {
        assertEquals("1.25+3.5", type("1.259+3.5"))
        assertEquals("1+5", type("1+05")) // no leading zero in the second number
        assertEquals("1+0.5", type("1+.5"))
        assertEquals("1.5+2.25", type("1.5+2.2.5"))
        assertEquals("999999999+9", type("9999999999+9"))
    }

    @Test
    fun problems() {
        assertEquals("Can't divide by zero", AmountKeypad.problem(type("5÷0")))
        assertEquals(Money.ZERO, total("5÷0"))
        assertEquals("The total is below zero", AmountKeypad.problem(type("5−8")))
        assertEquals(Money.ZERO, total("5−8"))
        assertEquals("Too large", AmountKeypad.problem(type("999999999+1")))
        assertEquals("Too large", AmountKeypad.problem(type("999999999×999999999×999999999")))
        assertNull(AmountKeypad.problem(type("25")))
        assertNull(AmountKeypad.problem(""))
    }

    @Test
    fun rupiah() {
        val input = type("150000+25000", idr)
        assertEquals(Money(17_500_000), AmountKeypad.amount(input, idr))
        assertEquals("Rp175,000", AmountKeypad.display(input, idr).typed)
        assertEquals("15+2", type("15.+2", idr)) // no dot key for rupiah
        assertEquals(Money(333_300), AmountKeypad.amount(type("10000÷3", idr), idr)) // whole rupiah
    }

    @Test
    fun dropsDecimalsEverywhere() {
        assertEquals("12+8*3", AmountKeypad.dropDecimals("12.5+8.05*3."))
    }

    @Test
    fun showsTheSumAndTheTotal() {
        assertNull(AmountKeypad.expression("1250.5"))
        assertFalse(AmountKeypad.hasOperator("1250.5"))
        assertEquals("12 + 1,250.5 × 3", AmountKeypad.expression("12+1250.5*3"))
        assertEquals("12 −", AmountKeypad.expression("12-"))
        assertEquals(AmountDisplay("¥37.50", ""), AmountKeypad.display(type("12+8.5×3")))
        assertEquals(AmountDisplay("", "¥0.00"), AmountKeypad.display(type("5÷0")))
    }
}
