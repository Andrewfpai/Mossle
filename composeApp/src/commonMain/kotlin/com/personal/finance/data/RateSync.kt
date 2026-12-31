package com.personal.finance.data

import com.personal.finance.money.Currencies
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Downloads daily exchange rates from Frankfurter (European Central Bank rates; free, no key, no
 * sign-up) and keeps them on the phone, so conversions keep working offline with the last known rate.
 * Nothing is downloaded while every account is in the main currency.
 */
class RateSync(
    private val http: HttpClient,
    private val repository: FinanceRepository,
    private val clock: Clock = Clock.System,
) {
    private val db = repository.db
    private val lock = Mutex()

    /**
     * Fetches what's missing: the whole history for a currency that was just added, then once every
     * few hours the newest day. Returns false if it tried and failed (offline, say).
     */
    suspend fun syncIfNeeded(tz: TimeZone): Boolean = lock.withLock {
        val main = repository.mainCurrencyCode()
        val inUse = (db.accountDao().all().map { it.currency } + main).toSet()
        if (inUse.size <= 1) return true
        val codes = inUse.filter { it != EUR && Currencies.all.any { c -> c.code == it } }.sorted()
        if (codes.isEmpty()) return true

        val today = clock.todayIn(tz)
        val oldest = db.entryDao().earliestOccurredAt()
            ?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(tz).date }
            ?.coerceAtMost(today) ?: today
        val wanted = oldest.minus(DatePeriod(days = 7)) // a weekend or holiday before the first entry

        var from = today
        var allCovered = true
        for (code in codes) {
            val have = db.rateDao().coverage(code)
            val start = if (have.firstDay == null || have.firstDay > wanted.toEpochDays()) {
                allCovered = false
                wanted
            } else {
                LocalDate.fromEpochDays(have.lastDay!! + 1)
            }
            if (start < from) from = start
        }
        val checkedAt = repository.setting(KEY_CHECKED_AT)?.toLongOrNull() ?: 0
        val now = clock.now().toEpochMilliseconds()
        if (allCovered && now - checkedAt < RECHECK_MILLIS) return true

        val ok = runCatching { download(from.coerceAtMost(today), codes) }.getOrDefault(false)
        if (ok) repository.putSetting(KEY_CHECKED_AT, now.toString())
        ok
    }

    private suspend fun download(from: LocalDate, codes: List<String>): Boolean {
        val response = http.get("$URL/$from..?base=$EUR&symbols=${codes.joinToString(",")}")
        if (!response.status.isSuccess()) return false
        val rates = Json.parseToJsonElement(response.bodyAsText()).jsonObject["rates"]?.jsonObject ?: return false
        val rows = rates.flatMap { (day, perCode) ->
            val epochDay = LocalDate.parse(day).toEpochDays()
            perCode.jsonObject.mapNotNull { (code, rate) ->
                rate.jsonPrimitive.doubleOrNull?.takeIf { it > 0 }?.let { FxRateEntity(code, epochDay, it) }
            }
        }
        if (rows.isNotEmpty()) db.rateDao().putAll(rows)
        return true
    }

    private companion object {
        const val URL = "https://api.frankfurter.dev/v1"
        const val EUR = "EUR"
        const val KEY_CHECKED_AT = "fx_checked_at"
        const val RECHECK_MILLIS = 6 * 60 * 60_000L
    }
}
