package com.biofield.investplanner.calc

import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/** Seeded xorshift64* generator: fast, allocation-free, reproducible across devices. */
class XorShiftRandom(seed: Long) {
    private var state: Long = if (seed == 0L) 0x9E3779B97F4A7C15uL.toLong() else seed
    fun nextLong(): Long {
        var x = state
        x = x xor (x shl 13)
        x = x xor (x ushr 7)
        x = x xor (x shl 17)
        state = x
        return x * 0x2545F4914F6CDD1DL
    }
    /** Uniform in (0, 1). */
    fun nextDouble(): Double = ((nextLong() ushr 11) + 1).toDouble() / (1L shl 53).toDouble().plus(1.0)

    private var spare = 0.0
    private var hasSpare = false
    /** Standard normal via Box–Muller (uses both outputs). */
    fun nextGaussian(): Double {
        if (hasSpare) { hasSpare = false; return spare }
        val u1 = nextDouble()
        val u2 = nextDouble()
        val r = sqrt(-2.0 * ln(u1))
        val theta = 2.0 * Math.PI * u2
        spare = r * sin(theta); hasSpare = true
        return r * cos(theta)
    }
}

data class McAssumptions(
    val equityMeanPct: Double = 10.0,
    val equityVolPct: Double = 18.0,
    val debtMeanPct: Double = 7.5,
    val debtVolPct: Double = 3.0,
    val correlation: Double = -0.2,
    val equityWeight: Double = 0.5,
)

data class FanChart(
    val years: Int,
    /** Row = year index 1..years, columns p10, p25, p50, p75, p90 (nominal rupees). */
    val p10: DoubleArray, val p25: DoubleArray, val p50: DoubleArray, val p75: DoubleArray, val p90: DoubleArray,
    val finalValues: DoubleArray,
    val seed: Long, val paths: Int,
)

data class SwrResult(val swrPct: Double, val survivalPct: Double, val medianEndCorpus: Double, val seed: Long, val paths: Int)

/**
 * On-device Monte Carlo. Accumulation runs monthly with lognormal asset returns, monthly rebalancing to the
 * target weight and optional annual step-up of the contribution. Withdrawal (SWR) runs annually with
 * inflation-indexed withdrawals taken at year-end; this convention reproduces the practitioner study in the notes.
 * Deterministic for a given seed. Uses primitive arrays only; 10,000 × 360 months runs well under 2 s.
 */
object MonteCarlo {

    fun accumulate(
        initial: Double,
        monthlyContribution: Double,
        stepUpPct: Double,
        years: Int,
        a: McAssumptions,
        paths: Int = 10_000,
        seed: Long = 42L,
    ): FanChart {
        val yrs = maxOf(1, years)
        val months = yrs * 12
        val rng = XorShiftRandom(seed)
        val eqSigma = a.equityVolPct / 100.0 / sqrt(12.0)
        val dbSigma = a.debtVolPct / 100.0 / sqrt(12.0)
        val eqMu = ln(1.0 + a.equityMeanPct / 100.0) / 12.0 - eqSigma * eqSigma / 2.0
        val dbMu = ln(1.0 + a.debtMeanPct / 100.0) / 12.0 - dbSigma * dbSigma / 2.0
        val rho = a.correlation.coerceIn(-0.999, 0.999)
        val rhoC = sqrt(1.0 - rho * rho)
        val w = a.equityWeight.coerceIn(0.0, 1.0)
        val yearly = Array(yrs) { DoubleArray(paths) }
        val stepUp = 1.0 + stepUpPct / 100.0
        for (p in 0 until paths) {
            var balance = initial
            var contrib = monthlyContribution
            for (m in 0 until months) {
                if (m > 0 && m % 12 == 0) contrib *= stepUp
                balance += contrib
                val z1 = rng.nextGaussian()
                val z2 = rho * z1 + rhoC * rng.nextGaussian()
                val eqR = Math.exp(eqMu + eqSigma * z1) - 1.0
                val dbR = Math.exp(dbMu + dbSigma * z2) - 1.0
                balance *= (1.0 + w * eqR + (1 - w) * dbR)
                if (balance < 0) balance = 0.0
                if (m % 12 == 11) yearly[m / 12][p] = balance
            }
        }
        val p10 = DoubleArray(yrs); val p25 = DoubleArray(yrs); val p50 = DoubleArray(yrs); val p75 = DoubleArray(yrs); val p90 = DoubleArray(yrs)
        for (y in 0 until yrs) {
            val arr = yearly[y]
            arr.sort()
            p10[y] = pct(arr, 0.10); p25[y] = pct(arr, 0.25); p50[y] = pct(arr, 0.50); p75[y] = pct(arr, 0.75); p90[y] = pct(arr, 0.90)
        }
        return FanChart(yrs, p10, p25, p50, p75, p90, yearly[yrs - 1], seed, paths)
    }

    /** Survival of an inflation-indexed withdrawal plan; annual steps, withdrawal at start of year. */
    fun swrSurvival(
        corpus: Double,
        swrPct: Double,
        inflationPct: Double,
        years: Int,
        a: McAssumptions,
        paths: Int = 10_000,
        seed: Long = 42L,
    ): SwrResult {
        val rng = XorShiftRandom(seed)
        val eqMu = a.equityMeanPct / 100.0; val eqSd = a.equityVolPct / 100.0
        val dbMu = a.debtMeanPct / 100.0; val dbSd = a.debtVolPct / 100.0
        val rho = a.correlation.coerceIn(-0.999, 0.999)
        val rhoC = sqrt(1.0 - rho * rho)
        val w = a.equityWeight.coerceIn(0.0, 1.0)
        val infl = 1.0 + inflationPct / 100.0
        val ends = DoubleArray(paths)
        var survived = 0
        for (p in 0 until paths) {
            var bal = corpus
            var wd = corpus * swrPct / 100.0
            var alive = true
            for (y in 0 until years) {
                val z1 = rng.nextGaussian()
                val z2 = rho * z1 + rhoC * rng.nextGaussian()
                val r = w * (eqMu + eqSd * z1) + (1 - w) * (dbMu + dbSd * z2)
                bal *= (1.0 + r)
                bal -= wd
                if (bal <= 0) { alive = false; bal = 0.0; break }
                wd *= infl
            }
            if (alive) survived++
            ends[p] = bal
        }
        ends.sort()
        return SwrResult(swrPct, survived * 100.0 / paths, pct(ends, 0.5), seed, paths)
    }

    private fun pct(sorted: DoubleArray, q: Double): Double {
        if (sorted.isEmpty()) return 0.0
        val pos = q * (sorted.size - 1)
        val lo = pos.toInt()
        val hi = minOf(lo + 1, sorted.size - 1)
        val frac = pos - lo
        return sorted[lo] + (sorted[hi] - sorted[lo]) * frac
    }
}
