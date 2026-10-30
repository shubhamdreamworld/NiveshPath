package com.biofield.investplanner.calc

import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/**
 * Bundled-data expiry. Small-savings rates (PPF, SSY, SCSS, NSC, KVP, POMIS, post-office deposits) are notified by
 * the Government of India each quarter, so the dataset carries a `validUntil` date; after it the app must say so
 * rather than keep quoting the numbers as current. Pure Kotlin so it is unit-tested.
 */
object DataValidity {
    data class Status(val validUntil: LocalDate?, val expired: Boolean, val daysPast: Long) {
        val daysLeft: Long get() = -daysPast
    }

    fun check(validUntil: String?, today: LocalDate = LocalDate.now()): Status {
        val until = parse(validUntil) ?: return Status(null, expired = false, daysPast = 0)
        val past = ChronoUnit.DAYS.between(until, today)
        return Status(until, expired = past > 0, daysPast = past)
    }

    fun isExpired(validUntil: String?, today: LocalDate = LocalDate.now()): Boolean = check(validUntil, today).expired

    private fun parse(s: String?): LocalDate? = s?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?: s?.let { try { LocalDate.parse(it.trim()) } catch (_: DateTimeParseException) { null } }
}
