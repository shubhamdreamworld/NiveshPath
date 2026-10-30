package com.biofield.investplanner.calc

import kotlin.math.pow

data class YearRow(val year: Int, val opening: Double, val contributions: Double, val interest: Double, val closing: Double)

/** EPF: monthly running-balance interest credited annually at the FY rate. Employer share modelled as a % of basic+DA. */
object EpfProjection {
    data class Input(
        val openingBalance: Double,
        val monthlyBasicDa: Double,
        val employeePct: Double = 12.0,
        val employerToEpfPct: Double = 12.0,
        val vpfPct: Double = 0.0,
        val annualSalaryGrowthPct: Double = 0.0,
        val ratePct: Double = 8.25,
        val years: Int,
        val rateProvisional: Boolean = false,
    )

    fun project(i: Input): List<YearRow> {
        val rows = mutableListOf<YearRow>()
        var balance = i.openingBalance
        var basic = i.monthlyBasicDa
        val monthlyRate = i.ratePct / 100.0 / 12.0
        for (y in 1..maxOf(0, i.years)) {
            val opening = balance
            var contributions = 0.0
            var interest = 0.0
            var running = balance
            for (m in 1..12) {
                val c = basic * (i.employeePct + i.employerToEpfPct + i.vpfPct) / 100.0
                running += c
                contributions += c
                interest += running * monthlyRate
            }
            balance = running + interest
            rows += YearRow(y, opening, contributions, interest, balance)
            basic *= (1.0 + i.annualSalaryGrowthPct / 100.0)
        }
        return rows
    }
}

/** PPF: annual deposit at the start of each year (full-year interest), 15-year default tenure, annual compounding. */
object PpfProjection {
    fun project(openingBalance: Double, annualDeposit: Double, ratePct: Double, years: Int = 15, maxPerYear: Double = 150_000.0): List<YearRow> {
        val rows = mutableListOf<YearRow>()
        var balance = openingBalance
        val dep = annualDeposit.coerceIn(0.0, maxPerYear)
        for (y in 1..maxOf(0, years)) {
            val opening = balance
            val interest = (balance + dep) * ratePct / 100.0
            balance = balance + dep + interest
            rows += YearRow(y, opening, dep, interest, balance)
        }
        return rows
    }
}

/** NPS: monthly contributions growing at a blended return; exit split and annuity rate are user inputs. */
object NpsProjection {
    data class Result(
        val corpus: Double,
        val lumpSum: Double,
        val annuityCorpus: Double,
        /** Null when annuity rate not supplied (not in bundled data). */
        val monthlyPensionEstimate: Double?,
        val series: DoubleArray,
        val totalCharges: Double,
    )

    fun project(
        openingBalance: Double,
        monthlyContribution: Double,
        yearsToExit: Int,
        equitySharePct: Double,
        equityReturnPct: Double,
        debtReturnPct: Double,
        chargesPctAum: Double = 0.30,
        lumpSumSharePct: Double = 60.0,
        annuityRatePct: Double? = null,
        stepUpPct: Double = 0.0,
    ): Result {
        val e = (equitySharePct / 100.0).coerceIn(0.0, 1.0)
        val gross = e * equityReturnPct + (1 - e) * debtReturnPct
        val net = gross - chargesPctAum
        val r = SipCalculator.futureValue(monthlyContribution, net, yearsToExit * 12, ContributionTiming.START_OF_MONTH, stepUpPct, openingBalance)
        val grossR = SipCalculator.futureValue(monthlyContribution, gross, yearsToExit * 12, ContributionTiming.START_OF_MONTH, stepUpPct, openingBalance)
        val lump = r.futureValue * lumpSumSharePct / 100.0
        val annuity = r.futureValue - lump
        val pension = annuityRatePct?.takeIf { it > 0 }?.let { annuity * it / 100.0 / 12.0 }
        return Result(r.futureValue, lump, annuity, pension, r.monthlySeries, grossR.futureValue - r.futureValue)
    }
}

/** Loan EMI and amortisation. */
object EmiCalculator {
    data class Row(val month: Int, val emi: Double, val interest: Double, val principal: Double, val outstanding: Double)

    fun emi(principal: Double, annualRatePct: Double, months: Int): Double {
        if (months <= 0) return principal
        val r = annualRatePct / 100.0 / 12.0
        if (r == 0.0) return principal / months
        val f = (1.0 + r).pow(months)
        return principal * r * f / (f - 1.0)
    }

    fun schedule(principal: Double, annualRatePct: Double, months: Int): List<Row> {
        val e = emi(principal, annualRatePct, months)
        val r = annualRatePct / 100.0 / 12.0
        var out = principal
        val rows = ArrayList<Row>(maxOf(0, months))
        for (m in 1..maxOf(0, months)) {
            val interest = out * r
            var princ = e - interest
            if (m == months || princ > out) princ = out
            out -= princ
            rows += Row(m, e, interest, princ, maxOf(0.0, out))
        }
        return rows
    }

    /** Outstanding principal after [monthsPaid] payments. */
    fun outstandingAfter(principal: Double, annualRatePct: Double, months: Int, monthsPaid: Int): Double {
        val sched = schedule(principal, annualRatePct, months)
        if (monthsPaid <= 0) return principal
        if (monthsPaid >= sched.size) return 0.0
        return sched[monthsPaid - 1].outstanding
    }
}

/** Household cash-flow: surplus = take-home − fixed − variable − EMIs. Never NaN. */
object CashFlowCalculator {
    data class Result(val takeHome: Double, val fixed: Double, val variable: Double, val emis: Double, val surplus: Double, val savingsRatePct: Double)

    fun compute(takeHome: Double, fixed: Double, variable: Double, emis: Double): Result {
        val t = takeHome.takeIf { it.isFinite() } ?: 0.0
        val s = t - (fixed.takeIf { it.isFinite() } ?: 0.0) - (variable.takeIf { it.isFinite() } ?: 0.0) - (emis.takeIf { it.isFinite() } ?: 0.0)
        val rate = if (t > 0) s / t * 100.0 else 0.0
        return Result(t, fixed, variable, emis, s, rate)
    }
}

/** Conventions, not regulation: emergency fund 3–12 months of essential expenses (default 6); term cover 10–20× income. */
object EmergencyFundSizer {
    data class Result(val targetLow: Double, val target: Double, val targetHigh: Double, val monthsCovered: Double, val percentFunded: Double)

    fun size(essentialMonthlyExpenses: Double, currentFund: Double, months: Int = 6): Result {
        val m = months.coerceIn(1, 24)
        val exp = maxOf(0.0, essentialMonthlyExpenses)
        val target = exp * m
        val covered = if (exp > 0) currentFund / exp else 0.0
        val pct = if (target > 0) (currentFund / target * 100.0).coerceIn(0.0, 999.0) else 100.0
        return Result(exp * 3, target, exp * 12, covered, pct)
    }
}

object TermCoverSizer {
    data class Result(val low: Double, val high: Double)
    fun size(annualIncome: Double, lowMultiple: Double = 10.0, highMultiple: Double = 20.0): Result =
        Result(maxOf(0.0, annualIncome) * lowMultiple, maxOf(0.0, annualIncome) * highMultiple)
}
