package com.personal.finance.money

/**
 * Adds thousands commas to an amount as it's typed: "120000000" reads "120,000,000".
 * Only the screen shows the commas; the typed text (and what's saved) stays plain digits.
 */
object DigitGrouping {

    /** "1200000.5" → "1,200,000.5". A leading minus and anything after the point stay as typed. */
    fun group(raw: String): String = map(raw).text

    /** The grouped text, plus where each cursor position lands on either side. */
    class Mapped(val text: String, val toGrouped: IntArray, val toRaw: IntArray)

    fun map(raw: String): Mapped {
        val start = if (raw.startsWith('-') || raw.startsWith('−')) 1 else 0
        val point = raw.indexOf('.').let { if (it < 0) raw.length else it }
        val out = StringBuilder()
        val toGrouped = IntArray(raw.length + 1)
        val toRaw = ArrayList<Int>(raw.length + raw.length / 3 + 1)
        for (i in raw.indices) {
            if (i in (start + 1) until point && (point - i) % 3 == 0) {
                toRaw += i // the cursor just before a comma belongs before the next digit
                out.append(',')
            }
            toGrouped[i] = out.length
            toRaw += i
            out.append(raw[i])
        }
        toGrouped[raw.length] = out.length
        toRaw += raw.length
        return Mapped(out.toString(), toGrouped, toRaw.toIntArray())
    }
}
