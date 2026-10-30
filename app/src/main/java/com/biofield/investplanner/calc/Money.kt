package com.biofield.investplanner.calc

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.pow

/**
 * Rupee formatting with Indian digit grouping (₹12,34,567) and lakh/crore short forms.
 * Pure Kotlin so it is unit-testable; the UI reads the user's grouping preference from settings.
 */
object Money {
    const val LAKH = 100_000.0
    const val CRORE = 10_000_000.0
    private const val RUPEE = "₹"

    /** Round a rupee amount half-even to the nearest rupee. */
    fun roundRupee(value: Double): Long {
        if (value.isNaN() || value.isInfinite()) return 0L
        return BigDecimal(value).setScale(0, RoundingMode.HALF_EVEN).toLong()
    }

    /** Round to paise (2 dp) half-even. */
    fun roundPaise(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        return BigDecimal(value).setScale(2, RoundingMode.HALF_EVEN).toDouble()
    }

    /** Group integer digits the Indian way: last three, then pairs. */
    fun groupIndian(digits: String): String {
        if (digits.length <= 3) return digits
        val head = digits.substring(0, digits.length - 3)
        val tail = digits.substring(digits.length - 3)
        val sb = StringBuilder()
        var i = head.length
        while (i > 0) {
            val start = maxOf(0, i - 2)
            sb.insert(0, head.substring(start, i))
            if (start > 0) sb.insert(0, ',')
            i = start
        }
        return "$sb,$tail"
    }

    /** Group integer digits in threes (international style). */
    fun groupInternational(digits: String): String {
        if (digits.length <= 3) return digits
        val sb = StringBuilder()
        var i = digits.length
        while (i > 0) {
            val start = maxOf(0, i - 3)
            sb.insert(0, digits.substring(start, i))
            if (start > 0) sb.insert(0, ',')
            i = start
        }
        return sb.toString()
    }

    /** Full rupee string, e.g. ₹12,34,567 or -₹1,200. */
    fun full(value: Double, indian: Boolean = true, decimals: Int = 0): String {
        if (value.isNaN() || value.isInfinite()) return "$RUPEE—"
        val negative = value < 0
        val scaled = BigDecimal(abs(value)).setScale(decimals, RoundingMode.HALF_EVEN)
        val plain = scaled.toPlainString()
        val intPart = plain.substringBefore('.')
        val frac = if (decimals > 0) "." + plain.substringAfter('.', "").padEnd(decimals, '0') else ""
        val grouped = if (indian) groupIndian(intPart) else groupInternational(intPart)
        return (if (negative) "-" else "") + RUPEE + grouped + frac
    }

    /** Compact form: ₹1.23 Cr, ₹12.3 L (Indian) or ₹1.23M, ₹123K (international). */
    fun compact(value: Double, indian: Boolean = true): String {
        if (value.isNaN() || value.isInfinite()) return "$RUPEE—"
        val v = abs(value)
        // Decide the band on the rounded rupee value so ₹99,999.7 reads "₹1 L", not "₹1,00,000", and −₹0.3 reads "₹0".
        val r = roundRupee(v).toDouble()
        val sign = if (value < 0 && r > 0) "-" else ""
        return if (indian) {
            when {
                r >= CRORE -> "$sign$RUPEE${trim(v / CRORE)} Cr"
                r >= LAKH -> "$sign$RUPEE${trim(v / LAKH)} L"
                r >= 1000 -> "$sign$RUPEE${groupIndian(roundRupee(v).toString())}"
                else -> "$sign$RUPEE${roundRupee(v)}"
            }
        } else {
            when {
                r >= 1_000_000_000 -> "$sign$RUPEE${trim(v / 1_000_000_000)}B"
                r >= 1_000_000 -> "$sign$RUPEE${trim(v / 1_000_000)}M"
                r >= 1000 -> "$sign$RUPEE${trim(v / 1000)}K"
                else -> "$sign$RUPEE${roundRupee(v)}"
            }
        }
    }

    private fun trim(x: Double): String {
        val s = when {
            x >= 100 -> BigDecimal(x).setScale(0, RoundingMode.HALF_EVEN).toPlainString()
            x >= 10 -> BigDecimal(x).setScale(1, RoundingMode.HALF_EVEN).toPlainString()
            else -> BigDecimal(x).setScale(2, RoundingMode.HALF_EVEN).toPlainString()
        }
        return if (s.contains('.')) s.trimEnd('0').trimEnd('.') else s
    }

    fun pct(value: Double, decimals: Int = 1): String {
        if (value.isNaN() || value.isInfinite()) return "—"
        return BigDecimal(value).setScale(decimals, RoundingMode.HALF_EVEN).toPlainString() + "%"
    }
}

/** Convert an annual rate (percent) into the equivalent monthly rate (fraction) by (1+r)^(1/12) − 1. */
fun annualPctToMonthlyRate(annualPct: Double): Double {
    val r = annualPct / 100.0
    if (r <= -1.0) return -1.0
    return (1.0 + r).pow(1.0 / 12.0) - 1.0
}
