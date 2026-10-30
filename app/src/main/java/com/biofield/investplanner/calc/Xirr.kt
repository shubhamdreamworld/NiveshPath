package com.biofield.investplanner.calc

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.pow

data class CashFlow(val date: LocalDate, val amount: Double)

/**
 * XIRR: annualised internal rate of return for dated cash flows (investments negative, redemptions and
 * the current value positive). Newton–Raphson with a bisection fallback; returns null when the problem
 * is ill-posed (fewer than two flows, all flows of one sign, or no root in (−99.99%, 10,000%)).
 */
object Xirr {
    private const val DAYS_IN_YEAR = 365.0

    fun compute(flows: List<CashFlow>, guess: Double = 0.1): Double? {
        val fs = flows.filter { it.amount != 0.0 }.sortedBy { it.date }
        if (fs.size < 2) return null
        if (fs.all { it.amount > 0 } || fs.all { it.amount < 0 }) return null
        val t0 = fs.first().date
        val years = DoubleArray(fs.size) { ChronoUnit.DAYS.between(t0, fs[it].date) / DAYS_IN_YEAR }
        val amounts = DoubleArray(fs.size) { fs[it].amount }
        if (years.all { it == 0.0 }) return null

        fun npv(r: Double): Double {
            var s = 0.0
            for (k in amounts.indices) s += amounts[k] / (1.0 + r).pow(years[k])
            return s
        }
        fun dnpv(r: Double): Double {
            var s = 0.0
            for (k in amounts.indices) s += -years[k] * amounts[k] / (1.0 + r).pow(years[k] + 1.0)
            return s
        }

        // Newton
        var r = guess
        repeat(100) {
            val f = npv(r)
            val d = dnpv(r)
            if (abs(f) < 1e-7) return r
            if (d == 0.0 || d.isNaN()) return@repeat
            val next = r - f / d
            if (next.isNaN() || next <= -0.9999 || next > 100.0) return@repeat
            if (abs(next - r) < 1e-10) return next
            r = next
        }
        // Bisection fallback
        var lo = -0.9999
        var hi = 100.0
        var flo = npv(lo)
        val fhi = npv(hi)
        if (flo.isNaN() || fhi.isNaN() || flo * fhi > 0) {
            // scan for a sign change on a coarse grid
            var prev = lo
            var prevF = flo
            var found = false
            var x = -0.99
            while (x <= 100.0) {
                val fx = npv(x)
                if (!fx.isNaN() && prevF * fx <= 0) { lo = prev; hi = x; flo = prevF; found = true; break }
                prev = x; prevF = fx
                x += if (x < 1.0) 0.01 else 0.5
            }
            if (!found) return null
        }
        repeat(300) {
            val mid = (lo + hi) / 2
            val fm = npv(mid)
            if (abs(fm) < 1e-7 || (hi - lo) < 1e-10) return mid
            if (flo * fm <= 0) hi = mid else { lo = mid; flo = fm }
        }
        return (lo + hi) / 2
    }
}
