package com.personal.finance.money

import kotlin.test.Test
import kotlin.test.assertEquals

class DigitGroupingTest {

    @Test
    fun addsCommasToTheWholePartOnly() {
        assertEquals("120,000,000", DigitGrouping.group("120000000"))
        assertEquals("1,200,000.5", DigitGrouping.group("1200000.5"))
        assertEquals("999", DigitGrouping.group("999"))
        assertEquals("1,000.", DigitGrouping.group("1000."))
        assertEquals("-12,500.00", DigitGrouping.group("-12500.00"))
        assertEquals("", DigitGrouping.group(""))
        assertEquals(".5", DigitGrouping.group(".5"))
    }

    @Test
    fun cursorStaysOnTheSameDigit() {
        val m = DigitGrouping.map("1234567") // 1,234,567
        assertEquals(0, m.toGrouped[0])
        assertEquals(2, m.toGrouped[1]) // after "1" → after "1,"
        assertEquals(9, m.toGrouped[7]) // the end stays the end
        assertEquals(1, m.toRaw[1]) // just before the comma → after "1"
        assertEquals(1, m.toRaw[2]) // just after the comma → after "1"
        assertEquals(7, m.toRaw[9])
        assertEquals(m.text.length + 1, m.toRaw.size)
    }
}
