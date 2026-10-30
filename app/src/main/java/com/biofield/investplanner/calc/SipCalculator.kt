package com.biofield.investplanner.calc

import kotlin.math.pow

enum class ContributionTiming { START_OF_MONTH, END_OF_MONTH }

data class SipResult(
    val futureValue: Double,
    val totalContributed: Double,
    /** Balance at the end of each month, index 0 = after month 1. */
    val monthlySeries: DoubleArray,
) {
    val gain: Double get() = futureValue - totalContributed
}

/**
 * SIP and step-up SIP future value with the app-wide conventions:
 * annual rate → monthly by (1+r)^(1/12) − 1; contributions default to the start of each month.
 * Step-up is applied once every 12 instalments (year k instalment = P·(1+g)^(k−1)), computed as a
 * month-by-month loop (matches calculator behaviour, no closed form needed).
 */
object SipCalculator {

    fun futureValue(
        monthlyAmount: Double,
        annualReturnPct: Double,
        months: Int,
        timing: ContributionTiming = ContributionTiming.START_OF_MONTH,
        stepUpPct: Double = 0.0,
        initialLumpSum: Double = 0.0,
    ): SipResult {
        val n = maxOf(0, months)
        val i = annualPctToMonthlyRate(annualReturnPct)
        val series = DoubleArray(n)
        var balance = initialLumpSum
        var contributed = initialLumpSum
        var instalment = maxOf(0.0, monthlyAmount)
        for (m in 0 until n) {
            if (m > 0 && m % 12 == 0 && stepUpPct != 0.0) {
                instalment *= (1.0 + stepUpPct / 100.0)
                if (instalment < 0) instalment = 0.0
            }
            if (timing == ContributionTiming.START_OF_MONTH) {
                balance += instalment
                balance *= (1.0 + i)
            } else {
                balance *= (1.0 + i)
                balance += instalment
            }
            contributed += instalment
            series[m] = balance
        }
        return SipResult(balance, contributed, series)
    }

    /** Closed-form plain SIP FV (used for cross-checking the loop in tests). */
    fun closedForm(monthlyAmount: Double, annualReturnPct: Double, months: Int, timing: ContributionTiming): Double {
        val i = annualPctToMonthlyRate(annualReturnPct)
        if (months <= 0) return 0.0
        if (i == 0.0) return monthlyAmount * months
        val annuity = ((1.0 + i).pow(months) - 1.0) / i
        return if (timing == ContributionTiming.START_OF_MONTH) monthlyAmount * annuity * (1.0 + i) else monthlyAmount * annuity
    }

    /** Monthly instalment needed to reach [target] in [months] at [annualReturnPct], given [existingLumpSum] growing alongside. */
    fun requiredMonthly(
        target: Double,
        annualReturnPct: Double,
        months: Int,
        existingLumpSum: Double = 0.0,
        timing: ContributionTiming = ContributionTiming.START_OF_MONTH,
        stepUpPct: Double = 0.0,
    ): Double {
        if (months <= 0) return maxOf(0.0, target - existingLumpSum)
        val i = annualPctToMonthlyRate(annualReturnPct)
        val grownExisting = existingLumpSum * (1.0 + i).pow(months)
        val remaining = target - grownExisting
        if (remaining <= 0) return 0.0
        if (stepUpPct == 0.0) {
            val unit = closedForm(1.0, annualReturnPct, months, timing)
            return if (unit <= 0) remaining / months else remaining / unit
        }
        // Step-up: FV is linear in P, so compute FV for P = 1 and scale.
        val unit = futureValue(1.0, annualReturnPct, months, timing, stepUpPct).futureValue
        return if (unit <= 0) remaining / months else remaining / unit
    }

    /** Lump-sum growth. */
    fun lumpSum(amount: Double, annualReturnPct: Double, months: Int): Double {
        val i = annualPctToMonthlyRate(annualReturnPct)
        return amount * (1.0 + i).pow(maxOf(0, months))
    }
}
