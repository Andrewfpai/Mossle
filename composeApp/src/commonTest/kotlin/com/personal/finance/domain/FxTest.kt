package com.personal.finance.domain

import com.personal.finance.data.AccountEntity
import com.personal.finance.data.AccountKind
import com.personal.finance.data.EntryEntity
import com.personal.finance.data.EntryType
import com.personal.finance.data.FxRateEntity
import com.personal.finance.money.Currencies
import com.personal.finance.money.Money
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class FxTest {
    private val idr = Currencies.of("IDR")
    private val cny = Currencies.CNY
    private val mon = LocalDate(2026, 12, 28)
    private val tue = LocalDate(2026, 12, 29)

    // 1 EUR = 7 CNY = 20,000 IDR on Monday; 7 CNY = 21,000 IDR on Tuesday.
    private val rates = RateBook(
        listOf(
            FxRateEntity("CNY", mon.toEpochDays(), 7.0), FxRateEntity("IDR", mon.toEpochDays(), 20_000.0),
            FxRateEntity("CNY", tue.toEpochDays(), 7.0), FxRateEntity("IDR", tue.toEpochDays(), 21_000.0),
        ),
    )
    private val byDay = mapOf(1L to mon, 2L to tue, 3L to LocalDate(2027, 1, 2), 4L to mon)
    private val fx = Fx(cny, mapOf(10L to cny, 20L to idr), rates) { byDay.getValue(it.id) }

    private fun expense(id: Long, fen: Long, account: Long) = EntryEntity(
        id = id, type = EntryType.EXPENSE, amountFen = fen, categoryId = 1, accountId = account, toAccountId = null,
        note = "", occurredAt = 0, createdAt = 0, updatedAt = 0,
    )

    @Test
    fun eachEntryUsesItsOwnDaysRate() {
        // Rp200,000 on Monday is ¥70; on Tuesday ¥66.67; a later weekend keeps Tuesday's rate.
        val list = fx.inMain(listOf(expense(1, 20_000_000, 20), expense(2, 20_000_000, 20), expense(3, 21_000_000, 20), expense(4, 1650, 10)))
        assertEquals(listOf(7000L, 6667L, 7000L, 1650L), list.map { it.amountFen })
        assertEquals(Money(7000 + 6667 + 7000 + 1650), Ledger.spent(list))
    }

    @Test
    fun totalsBalancesAtTheLatestRateAndLeavesOneCurrencyAlone() {
        val wallet = AccountEntity(id = 10, name = "WeChat", kind = AccountKind.WECHAT)
        val bca = AccountEntity(id = 20, name = "BCA", kind = AccountKind.BANK, currency = "IDR")
        assertEquals(Money(100_00 + 10_000), fx.total(listOf(wallet to Money(100_00), bca to Money(30_000_000)), tue))
        assertTrue(fx.missing.isEmpty())

        val single = Fx(cny, mapOf(10L to cny), RateBook.EMPTY) { mon }
        val entries = listOf(expense(1, 500, 10))
        assertSame(entries, single.inMain(entries))
        assertTrue(single.missing.isEmpty())
    }

    @Test
    fun aMissingRateIsReportedNotGuessed() {
        val noRates = Fx(cny, mapOf(20L to idr), RateBook.EMPTY) { mon }
        assertNull(noRates.convert(20_000_000, idr, cny, mon))
        assertEquals(setOf(idr, cny), noRates.missing)
        assertEquals(0L, noRates.inMain(listOf(expense(1, 20_000_000, 20))).single().amountFen)
    }

    @Test
    fun transfersBetweenCurrenciesMoveWhatArrived() {
        val bca = AccountEntity(id = 20, name = "BCA", kind = AccountKind.BANK, currency = "IDR", openingBalanceFen = 100_000_000)
        val wallet = AccountEntity(id = 10, name = "WeChat", kind = AccountKind.WECHAT)
        val transfer = EntryEntity(
            id = 9, type = EntryType.TRANSFER, amountFen = 100_000_000, categoryId = null, accountId = 20, toAccountId = 10,
            note = "", occurredAt = 0, createdAt = 0, updatedAt = 0, toAmountFen = 450_00,
        )
        assertEquals(Money(0), Ledger.balance(bca, listOf(transfer)))
        assertEquals(Money(450_00), Ledger.balance(wallet, listOf(transfer)))
        assertEquals(Money.ZERO, Ledger.spent(listOf(transfer)))
    }

    @Test
    fun rupiahShowsWithoutDecimals() {
        assertEquals("Rp150,000", Money(15_000_000).format(idr))
        assertEquals("−Rp1,250", Money(-125_000).format(idr))
        assertEquals("$16.50", Money(1650).format(Currencies.of("USD")))
        assertEquals("¥16.50", Money(1650).format())
        assertEquals("Rp150,000" to "", AmountKeypad.display("150000", idr).let { it.typed to it.hint })
        assertEquals("15", AmountKeypad.press("15", '.', idr))
        assertEquals("1234567890123".take(12), "1234567890123".fold("") { acc, ch -> AmountKeypad.press(acc, ch, idr) })
    }
}
