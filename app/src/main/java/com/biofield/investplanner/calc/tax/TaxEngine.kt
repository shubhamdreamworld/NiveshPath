package com.biofield.investplanner.calc.tax

import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

enum class AgeBand { BELOW_60, SENIOR_60_80, SUPER_SENIOR_80_PLUS }
enum class Regime { NEW, OLD }

/** Declared income and deductions for one FY. Amounts in rupees. */
data class TaxInput(
    val ageBand: AgeBand = AgeBand.BELOW_60,
    val isSalaried: Boolean = true,
    val grossSalary: Double = 0.0,
    /** Basic + DA for the year (drives HRA and 80CCD(2) caps). */
    val basicDaAnnual: Double = 0.0,
    val hraReceivedAnnual: Double = 0.0,
    val rentPaidAnnual: Double = 0.0,
    val livesInMetro: Boolean = false,
    /** Interest, rental etc. taxed at slab. */
    val otherIncome: Double = 0.0,
    val deduction80C: Double = 0.0,
    val deduction80CCD1B: Double = 0.0,
    val deduction80DSelf: Double = 0.0,
    val selfOrSpouseSenior: Boolean = false,
    val deduction80DParents: Double = 0.0,
    val parentsSenior: Boolean = false,
    val homeLoanInterestSelfOccupied: Double = 0.0,
    val homeLoanInterestLetOut: Double = 0.0,
    val employerNps80CCD2: Double = 0.0,
    val deduction80TTA: Double = 0.0,
    val otherOldRegimeDeductions: Double = 0.0,
    /** Special-rate incomes (not eligible for 87A). */
    val stcg111A: Double = 0.0,
    val ltcg112A: Double = 0.0,
    val ltcgOther125: Double = 0.0,
)

data class DeductionLine(val code: String, val label: String, val claimed: Double, val allowed: Double)

data class RegimeResult(
    val regime: Regime,
    val grossTotalIncome: Double,
    val deductions: List<DeductionLine>,
    val droppedDeductions: List<DeductionLine>,
    val taxableNormalIncome: Double,
    val slabTax: Double,
    val rebate87A: Double,
    val marginalRelief: Double,
    val specialRateTax: Double,
    val taxBeforeSurcharge: Double,
    val surcharge: Double,
    val cess: Double,
    val totalTax: Double,
    val effectiveRatePct: Double,
)

data class RegimeComparison(val newRegime: RegimeResult, val oldRegime: RegimeResult) {
    val better: Regime get() = if (newRegime.totalTax <= oldRegime.totalTax) Regime.NEW else Regime.OLD
    val saving: Double get() = kotlin.math.abs(newRegime.totalTax - oldRegime.totalTax)
}

/**
 * Deterministic income-tax engine driven entirely by the bundled [RulePack].
 * Rules: 87A eligibility is tested on total income (normal + special-rate) and the rebate offsets only normal-rate tax;
 * marginal relief just above the rebate threshold when the pack says so (new regime only in the bundled packs);
 * surcharge on total income with the 15% cap on capital-gains tax (111A/112/112A); 4% cess always; rupee rounding at the end.
 */
class TaxEngine(val pack: RulePack) {

    fun compare(input: TaxInput): RegimeComparison =
        RegimeComparison(compute(input, Regime.NEW), compute(input, Regime.OLD))

    fun compute(input: TaxInput, regime: Regime): RegimeResult {
        val rules = if (regime == Regime.NEW) pack.regimes.newRegime else pack.regimes.oldRegime
        val allowed = mutableListOf<DeductionLine>()
        val dropped = mutableListOf<DeductionLine>()

        fun consider(code: String, label: String, claimed: Double, cap: Double?) {
            if (claimed <= 0) return
            val permitted = rules.allowedDeductions.contains(code)
            val amt = if (cap != null) min(claimed, cap) else claimed
            if (permitted) allowed += DeductionLine(code, label, claimed, amt) else dropped += DeductionLine(code, label, claimed, amt)
        }

        val salaryIncome = max(0.0, input.grossSalary)
        // Standard deduction (salaried only)
        if (input.isSalaried && salaryIncome > 0) {
            consider("STD", sectionLabel("STD"), min(salaryIncome, rules.standardDeduction.toDouble()), null)
        }
        // HRA exemption 10(13A): least of actual HRA, 50%/40% of salary, rent − 10% salary
        if (input.hraReceivedAnnual > 0 && input.rentPaidAnnual > 0) {
            val salary = if (input.basicDaAnnual > 0) input.basicDaAnnual else salaryIncome
            val pctSalary = (if (input.livesInMetro) 0.5 else 0.4) * salary
            val rentLess = max(0.0, input.rentPaidAnnual - 0.1 * salary)
            val hra = max(0.0, minOf(input.hraReceivedAnnual, pctSalary, rentLess))
            consider("HRA", sectionLabel("HRA"), hra, null)
        }
        consider("80C", sectionLabel("80C"), input.deduction80C, rules.deductionCaps["80C"]?.toDouble())
        consider("80CCD1B", sectionLabel("80CCD1B"), input.deduction80CCD1B, rules.deductionCaps["80CCD1B"]?.toDouble())
        // 80D
        val selfCap = if (input.selfOrSpouseSenior) rules.deductionCaps["80D_SELF_SENIOR"] else rules.deductionCaps["80D_SELF"]
        val parentCap = if (input.parentsSenior) rules.deductionCaps["80D_PARENTS_SENIOR"] else rules.deductionCaps["80D_PARENTS"]
        val d80 = min(input.deduction80DSelf, (selfCap ?: 0L).toDouble()) + min(input.deduction80DParents, (parentCap ?: 0L).toDouble())
        if (input.deduction80DSelf + input.deduction80DParents > 0) {
            consider("80D", sectionLabel("80D"), input.deduction80DSelf + input.deduction80DParents, if (rules.allowedDeductions.contains("80D")) d80 else d80)
        }
        consider("24B_SELF", sectionLabel("24B_SELF"), input.homeLoanInterestSelfOccupied, rules.deductionCaps["24B_SELF"]?.toDouble())
        consider("24B_LETOUT", sectionLabel("24B_LETOUT"), input.homeLoanInterestLetOut, null)
        // 80CCD(2): capped at % of basic+DA (14% new / 10% old)
        if (input.employerNps80CCD2 > 0) {
            val base = if (input.basicDaAnnual > 0) input.basicDaAnnual else salaryIncome
            consider("80CCD2", sectionLabel("80CCD2"), input.employerNps80CCD2, base * rules.employerNpsCapPct / 100.0)
        }
        consider("80TTA", sectionLabel("80TTA"), input.deduction80TTA, rules.deductionCaps["80TTA"]?.toDouble())
        consider("OTHER_OLD", "Other Chapter VI-A deductions", input.otherOldRegimeDeductions, null)

        val gross = salaryIncome + max(0.0, input.otherIncome)
        val totalDeductions = allowed.sumOf { it.allowed }
        val taxableNormal = max(0.0, gross - totalDeductions)
        val slabs = effectiveSlabs(rules, input.ageBand)
        val slabTax = slabTax(taxableNormal, slabs)

        // Special-rate incomes (112A LTCG above the exemption, 111A STCG, other LTCG at the 12.5% rate)
        val eqRule = pack.capitalGains.firstOrNull { it.asset == "LISTED_EQUITY" }
        val ltcgExempt = eqRule?.ltcgExemption?.toDouble() ?: 125_000.0
        val ltcgRate = (eqRule?.ltcgPct ?: 12.5) / 100.0
        val stcgRate = (eqRule?.stcgPct ?: 20.0) / 100.0
        val taxable112A = max(0.0, input.ltcg112A - ltcgExempt)
        val tax112A = taxable112A * ltcgRate
        val tax111A = max(0.0, input.stcg111A) * stcgRate
        val taxOtherLt = max(0.0, input.ltcgOther125) * ltcgRate
        val specialTax = tax112A + tax111A + taxOtherLt
        // Surcharge on tax on capital gains (111A STCG as well as 112/112A LTCG) is capped at 15%; dividends are not modelled separately.
        val cappedSurchargeTax = tax112A + taxOtherLt + tax111A
        val specialIncome = max(0.0, input.ltcg112A) + max(0.0, input.stcg111A) + max(0.0, input.ltcgOther125)
        val totalIncome = taxableNormal + specialIncome

        // 87A rebate. Eligibility is tested on TOTAL income (normal + special-rate): s.87A reads "where the total income
        // does not exceed ...", so a ₹10 lakh salary plus ₹3 lakh of LTCG loses the rebate entirely. The rebate itself never
        // offsets tax on special-rate income when the pack says so (FA 2025 proviso), so it is capped at the slab tax.
        // Marginal relief, where the pack allows it (new regime only in the bundled packs), caps the normal-rate tax at
        // the amount by which total income exceeds the threshold; it is computed on normal-rate tax only, which is the
        // conservative reading when special-rate income is present (a CA should confirm the exact interplay).
        var rebate = 0.0
        var marginal = 0.0
        val r = rules.rebate87A
        val rebateCeiling = if (r.excludesSpecialRate) slabTax else slabTax + specialTax
        if (totalIncome <= r.maxIncome) {
            rebate = min(rebateCeiling, r.maxRebate.toDouble())
        } else if (r.marginalRelief) {
            val excess = totalIncome - r.maxIncome
            if (slabTax > excess) marginal = slabTax - excess
        }
        val normalTaxAfterRebate = max(0.0, slabTax - rebate - marginal)
        // Only reachable when a pack allows the rebate against special-rate tax (none of the bundled packs do).
        val specialAfterRebate = max(0.0, specialTax - max(0.0, rebate - slabTax))

        val taxBefore = normalTaxAfterRebate + specialAfterRebate
        val surcharge = surcharge(totalIncome, taxBefore, min(cappedSurchargeTax, taxBefore), regime, input, rules)
        val cess = (taxBefore + surcharge) * pack.cessPct / 100.0
        val total = taxBefore + surcharge + cess
        val rounded = roundToRupee(total)
        return RegimeResult(
            regime = regime,
            grossTotalIncome = gross,
            deductions = allowed,
            droppedDeductions = dropped,
            taxableNormalIncome = taxableNormal,
            slabTax = slabTax,
            rebate87A = rebate,
            marginalRelief = marginal,
            specialRateTax = specialTax,
            taxBeforeSurcharge = taxBefore,
            surcharge = surcharge,
            cess = cess,
            totalTax = rounded,
            effectiveRatePct = if (totalIncome > 0) rounded / totalIncome * 100.0 else 0.0,
        )
    }

    /** [cgTax] is the tax on capital gains (111A/112/112A) whose surcharge is capped at [RulePack.surchargeCapOnLtcgPct]. */
    private fun surcharge(totalIncome: Double, taxBefore: Double, cgTax: Double, regime: Regime, input: TaxInput, rules: RegimeRules): Double {
        val band = pack.surcharge.firstOrNull { totalIncome > it.from && (it.to == null || totalIncome <= it.to) } ?: return 0.0
        val rate = if (regime == Regime.NEW) band.ratePctNew else band.ratePctOld
        val cappedCgRate = min(rate, pack.surchargeCapOnLtcgPct)
        val raw = (taxBefore - cgTax) * rate / 100.0 + cgTax * cappedCgRate / 100.0
        // Marginal relief on surcharge: tax + surcharge must not exceed tax at the threshold plus the income above it.
        val threshold = band.from.toDouble()
        val taxAtThresholdNormal = slabTax(min(threshold, totalIncome), effectiveSlabs(rules, input.ageBand))
        val lowerBand = pack.surcharge.firstOrNull { threshold > it.from && (it.to == null || threshold <= it.to) }
        val lowerRate = lowerBand?.let { if (regime == Regime.NEW) it.ratePctNew else it.ratePctOld } ?: 0.0
        val taxAtThreshold = taxAtThresholdNormal * (1 + lowerRate / 100.0)
        val cap = max(0.0, taxAtThreshold + (totalIncome - threshold) - taxBefore)
        return max(0.0, min(raw, cap))
    }

    private fun effectiveSlabs(rules: RegimeRules, age: AgeBand): List<Slab> {
        val exempt = when (age) {
            AgeBand.BELOW_60 -> null
            AgeBand.SENIOR_60_80 -> rules.seniorExempt
            AgeBand.SUPER_SENIOR_80_PLUS -> rules.superSeniorExempt
        } ?: return rules.slabs
        // Raise the nil band to the exemption limit; drop/clip lower slabs.
        val out = mutableListOf(Slab(0, exempt, 0.0))
        for (s in rules.slabs) {
            if (s.ratePct == 0.0) continue
            val to = s.to
            if (to != null && to <= exempt) continue
            val from = max(s.from, exempt)
            out += Slab(from, to, s.ratePct)
        }
        return out
    }

    fun slabTax(income: Double, slabs: List<Slab>): Double {
        var tax = 0.0
        for (s in slabs) {
            if (income <= s.from) break
            val upper = s.to?.toDouble() ?: Double.POSITIVE_INFINITY
            val portion = min(income, upper) - s.from
            if (portion > 0) tax += portion * s.ratePct / 100.0
        }
        return tax
    }

    fun sectionLabel(code: String): String {
        val is2025 = pack.numberingScheme == "ITA2025"
        val base = when (code) {
            "STD" -> "Standard deduction"
            "HRA" -> "HRA exemption 10(13A)"
            "80C" -> "80C"
            "80CCD1B" -> "80CCD(1B)"
            "80CCD2" -> "80CCD(2) employer NPS"
            "80D" -> "80D health insurance"
            "24B_SELF" -> "24(b) self-occupied interest"
            "24B_LETOUT" -> "24(b) let-out interest"
            "80TTA" -> "80TTA/80TTB savings interest"
            else -> code
        }
        if (!is2025) return base
        val mapped = pack.sectionMap[code] ?: pack.sectionMap[base.substringBefore(' ')]
        return if (mapped != null) "$base (s.$mapped of 2025 Act)" else base
    }

    // ---------------- Capital gains ----------------

    data class Lot(val id: Long, val units: Double, val costPerUnit: Double, val acquiredOn: LocalDate, val fmv31Jan2018: Double? = null)

    data class LotGain(
        val lotId: Long,
        val unitsSold: Double,
        val acquiredOn: LocalDate,
        val holdingDays: Long,
        val isLongTerm: Boolean,
        val cost: Double,
        val proceeds: Double,
        val gain: Double,
    )

    data class CapitalGainsResult(
        val assetRule: CapitalGainsRule,
        val lots: List<LotGain>,
        val shortTermGain: Double,
        val longTermGain: Double,
        val ltcgExemptionUsed: Double,
        val taxableLongTerm: Double,
        val taxOnLongTerm: Double,
        val taxOnShortTerm: Double,
        val totalTaxBeforeCess: Double,
        val cess: Double,
        val totalTax: Double,
        val notes: List<String>,
    )

    /**
     * FIFO sale across lots with per-lot actual-day holding periods. [slabRatePct] is the user's marginal slab
     * rate for gains taxed at slab. [exemptionAlreadyUsed] lets the caller track the ₹1.25 lakh 112A exemption
     * across several sales in the FY. [indexedCostOverride] (land/building only) is the user-entered indexed
     * cost when they opt for the 20%-with-indexation route; the CII table is not in the bundled data.
     */
    fun capitalGains(
        assetCode: String,
        lots: List<Lot>,
        unitsToSell: Double,
        salePricePerUnit: Double,
        saleDate: LocalDate,
        slabRatePct: Double,
        exemptionAlreadyUsed: Double = 0.0,
        indexedCostOverride: Double? = null,
        useIndexation: Boolean = false,
    ): CapitalGainsResult {
        val rule = pack.capitalGains.firstOrNull { it.asset == assetCode } ?: error("Unknown asset code $assetCode")
        val notes = mutableListOf<String>()
        var remaining = unitsToSell
        val out = mutableListOf<LotGain>()
        val grandfather = rule.grandfatheringDate?.let { LocalDate.parse(it) }
        for (lot in lots.sortedBy { it.acquiredOn }) {
            if (remaining <= 1e-9) break
            val take = min(lot.units, remaining)
            remaining -= take
            val days = java.time.temporal.ChronoUnit.DAYS.between(lot.acquiredOn, saleDate)
            val lt = when {
                rule.taxAtSlab -> false
                rule.ltMonths == null -> false
                else -> saleDate.isAfter(lot.acquiredOn.plusMonths(rule.ltMonths.toLong())) // 'more than N months'
            }
            var costPerUnit = lot.costPerUnit
            if (lt && grandfather != null && !lot.acquiredOn.isAfter(grandfather) && lot.fmv31Jan2018 != null) {
                // Grandfathering: cost = higher of actual cost and lower of (FMV on 31 Jan 2018, sale price)
                costPerUnit = max(lot.costPerUnit, min(lot.fmv31Jan2018, salePricePerUnit))
                notes += "Lot ${lot.id}: grandfathered cost applied (31 Jan 2018 FMV)."
            }
            val cost = take * costPerUnit
            val proceeds = take * salePricePerUnit
            out += LotGain(lot.id, take, lot.acquiredOn, days, lt, cost, proceeds, proceeds - cost)
        }
        if (remaining > 1e-9) notes += "Only ${"%.3f".format(unitsToSell - remaining)} units available across lots."
        var stGain = out.filter { !it.isLongTerm }.sumOf { it.gain }
        var ltGain = out.filter { it.isLongTerm }.sumOf { it.gain }

        var ltRate = (rule.ltcgPct ?: 0.0) / 100.0
        if (useIndexation && rule.indexationOptionIfAcquiredOnOrBefore != null && indexedCostOverride != null) {
            val cutoff = LocalDate.parse(rule.indexationOptionIfAcquiredOnOrBefore)
            val eligible = out.filter { it.isLongTerm }.all { !it.acquiredOn.isAfter(cutoff) }
            if (eligible && out.any { it.isLongTerm }) {
                val proceedsLt = out.filter { it.isLongTerm }.sumOf { it.proceeds }
                ltGain = proceedsLt - indexedCostOverride
                ltRate = (rule.indexedRatePct ?: 20.0) / 100.0
                notes += "Indexation option applied at ${rule.indexedRatePct}% with user-entered indexed cost."
            } else notes += "Indexation option not available: asset acquired after ${rule.indexationOptionIfAcquiredOnOrBefore}."
        }
        val exemptionRoom = max(0.0, rule.ltcgExemption - exemptionAlreadyUsed)
        val exemptionUsed = if (ltGain > 0) min(ltGain, exemptionRoom) else 0.0
        val taxableLt = max(0.0, ltGain - exemptionUsed)
        val taxLt = if (rule.taxAtSlab) 0.0 else taxableLt * ltRate
        val taxSt = when {
            rule.taxAtSlab -> max(0.0, stGain + ltGain) * slabRatePct / 100.0
            rule.stcgAtSlab -> max(0.0, stGain) * slabRatePct / 100.0
            else -> max(0.0, stGain) * (rule.stcgPct ?: 0.0) / 100.0
        }
        if (rule.taxAtSlab) { stGain += ltGain; ltGain = 0.0 }
        val before = taxLt + taxSt
        val cess = before * pack.cessPct / 100.0
        if (ltGain < 0 || stGain < 0) notes += "Losses: STCL can be set off against STCG or LTCG; LTCL only against LTCG; carry forward 8 years with an on-time return."
        rule.note?.let { notes += it }
        return CapitalGainsResult(rule, out, stGain, ltGain, exemptionUsed, taxableLt, taxLt, taxSt, before, cess, roundToRupee(before + cess), notes)
    }

    // ---------------- TDS ----------------

    data class TdsResult(val rule: TdsRule, val applies: Boolean, val ratePct: Double, val tds: Double, val threshold: Double)

    fun tds(section: String, amount: Double, isSenior: Boolean = false, hasPan: Boolean = true): TdsResult {
        val rule = pack.tds.firstOrNull { it.section == section } ?: error("Unknown TDS section $section")
        val threshold = (if (isSenior) rule.thresholdSenior ?: rule.threshold else rule.threshold).toDouble()
        val applies = amount >= threshold && amount > 0
        val rate = if (!hasPan) rule.noPanRatePct else rule.ratePct
        val tds = if (applies) amount * rate / 100.0 else 0.0
        return TdsResult(rule, applies, if (applies) rate else 0.0, tds, threshold)
    }

    companion object {
        fun roundToRupee(v: Double): Double = Math.rint(v)
        fun fiscalYearOf(date: LocalDate): String {
            val start = if (date.monthValue >= 4) date.year else date.year - 1
            return "$start-${(start + 1) % 100}".let { if ((start + 1) % 100 < 10) "$start-0${(start + 1) % 100}" else it }
        }
    }
}
