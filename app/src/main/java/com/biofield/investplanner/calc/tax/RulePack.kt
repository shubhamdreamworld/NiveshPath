package com.biofield.investplanner.calc.tax

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Bundled, versioned tax rules for one financial year. Loaded from the assets/data/rulepacks folder (one JSON file per FY). */
@Serializable
data class RulePack(
    val fiscalYear: String,
    /** "ITA1961" or "ITA2025" — labels on screen switch with it; economics identical. */
    val numberingScheme: String,
    val effectiveFrom: String,
    val effectiveTo: String,
    val rulesLastReviewed: String,
    val confidence: String,
    val sources: List<String>,
    val regimes: Regimes,
    val surcharge: List<SurchargeBand>,
    val surchargeCapOnLtcgPct: Double,
    val cessPct: Double,
    val capitalGains: List<CapitalGainsRule>,
    val tds: List<TdsRule>,
    val sectionMap: Map<String, String>,
    val notes: List<String> = emptyList(),
)

@Serializable
data class Regimes(@SerialName("new") val newRegime: RegimeRules, @SerialName("old") val oldRegime: RegimeRules)

@Serializable
data class Slab(val from: Long, val to: Long? = null, val ratePct: Double)

@Serializable
data class Rebate87A(
    val maxIncome: Long,
    val maxRebate: Long,
    val marginalRelief: Boolean = false,
    val excludesSpecialRate: Boolean = true,
)

@Serializable
data class RegimeRules(
    val slabs: List<Slab>,
    val seniorExempt: Long? = null,
    val superSeniorExempt: Long? = null,
    val standardDeduction: Long,
    val rebate87A: Rebate87A,
    val allowedDeductions: List<String>,
    val deductionCaps: Map<String, Long> = emptyMap(),
    /** Employer NPS 80CCD(2) cap as % of basic + DA. */
    val employerNpsCapPct: Double,
)

@Serializable
data class SurchargeBand(val from: Long, val to: Long? = null, val ratePctNew: Double, val ratePctOld: Double)

@Serializable
data class CapitalGainsRule(
    val asset: String,
    val label: String,
    val ltMonths: Int? = null,
    val ltcgPct: Double? = null,
    val ltcgExemption: Long = 0,
    val stcgPct: Double? = null,
    val stcgAtSlab: Boolean = false,
    val taxAtSlab: Boolean = false,
    val indexationOptionIfAcquiredOnOrBefore: String? = null,
    val indexedRatePct: Double? = null,
    val grandfatheringDate: String? = null,
    val section1961: String? = null,
    val section2025: String? = null,
    val note: String? = null,
)

@Serializable
data class TdsRule(
    val section: String,
    val label: String,
    val threshold: Long,
    val thresholdSenior: Long? = null,
    val ratePct: Double,
    val noPanRatePct: Double = 20.0,
    val conflictNote: String? = null,
)
