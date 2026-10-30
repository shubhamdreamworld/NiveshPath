package com.biofield.investplanner.calc

import kotlin.math.pow

/** Inflation helpers: inflate a today-rupee target, deflate a nominal series to real terms. */
object Inflation {
    fun inflate(amountToday: Double, inflationPct: Double, years: Double): Double =
        amountToday * (1.0 + inflationPct / 100.0).pow(years)

    fun deflate(nominal: Double, inflationPct: Double, years: Double): Double {
        val f = (1.0 + inflationPct / 100.0).pow(years)
        return if (f == 0.0) nominal else nominal / f
    }

    /** Deflate a monthly series (index m = end of month m+1). */
    fun deflateMonthlySeries(nominal: DoubleArray, inflationPct: Double): DoubleArray =
        DoubleArray(nominal.size) { m -> deflate(nominal[m], inflationPct, (m + 1) / 12.0) }

    /** Nominal return → real return (Fisher), both in percent. */
    fun realReturnPct(nominalPct: Double, inflationPct: Double): Double =
        ((1.0 + nominalPct / 100.0) / (1.0 + inflationPct / 100.0) - 1.0) * 100.0
}

enum class Scenario { CONSERVATIVE, BASE, OPTIMISTIC }

/** A single editable assumption set; every projection screen renders all three scenarios from it. */
data class Assumptions(
    val equityPct: Double = 11.0,
    val lockedDebtPct: Double = 7.25,
    val liquidPct: Double = 5.75,
    val goldPct: Double = 7.0,
    val inflationPct: Double = 6.0,
    val stepUpPct: Double = 0.0,
    val swrPct: Double = 3.25,
    /** Percentage-point spread applied below (conservative) and above (optimistic) the base return. */
    val spreadDownPp: Double = 3.0,
    val spreadUpPp: Double = 2.0,
) {
    fun adjust(basePct: Double, scenario: Scenario): Double = when (scenario) {
        Scenario.CONSERVATIVE -> basePct - spreadDownPp
        Scenario.BASE -> basePct
        Scenario.OPTIMISTIC -> basePct + spreadUpPp
    }
}

data class GoalPlan(
    val scenario: Scenario,
    val expectedReturnPct: Double,
    val inflatedTarget: Double,
    val requiredMonthly: Double,
    val projectedWithCurrentPlan: Double,
    val percentFunded: Double,
    val series: DoubleArray,
)

object GoalMath {
    /** Blend of equity and debt return for a horizon/risk band; the rule pack supplies the equity share. */
    fun blendedReturnPct(equityShare: Double, a: Assumptions, scenario: Scenario): Double {
        val eq = a.adjust(a.equityPct, scenario)
        val debt = a.adjust(a.lockedDebtPct, scenario) // debt spread narrower in practice; shared spread keeps it simple and transparent
        val e = equityShare.coerceIn(0.0, 1.0)
        return e * eq + (1 - e) * debt
    }

    fun plan(
        targetToday: Double,
        years: Double,
        inflationPct: Double,
        existingSavings: Double,
        plannedMonthly: Double,
        returnPct: Double,
        stepUpPct: Double,
        scenario: Scenario,
        timing: ContributionTiming = ContributionTiming.START_OF_MONTH,
    ): GoalPlan {
        val months = maxOf(1, Math.round(years * 12).toInt())
        val inflated = Inflation.inflate(targetToday, inflationPct, years)
        val required = SipCalculator.requiredMonthly(inflated, returnPct, months, existingSavings, timing, stepUpPct)
        val projected = SipCalculator.futureValue(plannedMonthly, returnPct, months, timing, stepUpPct, existingSavings)
        val funded = if (inflated <= 0) 100.0 else (projected.futureValue / inflated * 100.0).coerceIn(0.0, 999.0)
        return GoalPlan(scenario, returnPct, inflated, required, projected.futureValue, funded, projected.monthlySeries)
    }

    /** Percent of target already funded by contributions to date (today's rupees vs inflated target at today). */
    fun percentFundedNow(currentSaved: Double, targetToday: Double): Double =
        if (targetToday <= 0) 100.0 else (currentSaved / targetToday * 100.0).coerceIn(0.0, 999.0)
}

/** Retirement corpus from annual expenses and a safe-withdrawal rate; SWR 3–3.5% ⇒ 28–33× expenses. */
object Retirement {
    fun corpusForSwr(firstYearExpenses: Double, swrPct: Double): Double =
        if (swrPct <= 0) Double.POSITIVE_INFINITY else firstYearExpenses / (swrPct / 100.0)

    fun corpusMultiple(swrPct: Double): Double = if (swrPct <= 0) Double.POSITIVE_INFINITY else 100.0 / swrPct

    fun expensesAtRetirement(expensesTodayMonthly: Double, inflationPct: Double, yearsToRetire: Double): Double =
        Inflation.inflate(expensesTodayMonthly * 12.0, inflationPct, yearsToRetire)
}
