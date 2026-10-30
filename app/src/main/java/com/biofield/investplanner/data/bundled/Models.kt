package com.biofield.investplanner.data.bundled

import kotlinx.serialization.Serializable

/** Localised text: language code → string. */
typealias LText = Map<String, String>

fun LText?.pick(lang: String): String = this?.get(lang)?.takeIf { it.isNotBlank() } ?: this?.get("en") ?: this?.values?.firstOrNull() ?: ""

@Serializable
data class DataManifest(
    val datasetVersion: String,
    val appVersionMin: String,
    val asOfDate: String,
    /** ISO date after which the bundled figures should no longer be used silently (a banner is shown). */
    val validUntil: String? = null,
    val assets: List<ManifestAsset>,
)

@Serializable
data class ManifestAsset(val name: String, val asOf: String, val cadenceDays: Int, val sources: List<String> = emptyList())

@Serializable
data class InstrumentsFile(val asOf: String, val nextExpectedReset: String? = null, val items: List<Instrument>)

@Serializable
data class Instrument(
    val code: String,
    val displayName: String,
    val assetClass: String,
    val ratePct: Double? = null,
    val rateBasis: String? = null,
    val ratePeriod: String? = null,
    val lockInMonths: Int? = null,
    val minAmount: Double? = null,
    val maxAmountPerFy: Double? = null,
    val payout: String? = null,
    val taxTreatment: String,
    val whoItSuits: String,
    val sourceUrl: String,
    val confidence: String,
    val flags: List<String> = emptyList(),
)

@Serializable
data class MarketContextFile(val asOf: String, val tiles: List<MarketTile>, val household: HouseholdStats? = null)

@Serializable
data class MarketTile(
    val id: String,
    val title: String,
    val value: String? = null,
    val asOf: String? = null,
    val detail: String,
    val history: List<Double> = emptyList(),
    val percentile: Double? = null,
    val sourceUrl: String,
    val sourceName: String,
    val context: String,
)

@Serializable
data class HouseholdStats(
    val asOf: String,
    val grossFinancialAssetsCrore: Double,
    val netFinancialSavingsPctGdp: Double,
    val mutualFundsCrore: Double,
    val bankDepositsCrore: Double,
    val lifeInsuranceCrore: Double,
    val providentPensionCrore: Double,
    val sourceUrl: String,
    val physicalAssetsNote: String,
)

@Serializable
data class MfCategoriesFile(
    val asOf: String,
    val sourceUrl: String,
    val sourceName: String,
    val capBands: String,
    val riskOMeterNote: String,
    val terNote: String,
    val pickChecklist: List<String>,
    val categories: List<MfCategory>,
)

@Serializable
data class MfCategory(
    val id: String,
    val group: String,
    val name: String,
    val definition: String,
    val indicativeRisk: String,
    val style: String,
    val minHorizonYears: Int,
    val taxTreatment: String,
    val lockInMonths: Int,
)

@Serializable
data class TemplatesFile(
    val asOf: String,
    val label: String,
    val sources: List<String>,
    val horizons: List<HorizonTemplate>,
    val retirementBuckets: List<RetirementBucket>,
    val staggerVsLumpSum: StaggerExplainer,
)

@Serializable
data class HorizonTemplate(val id: String, val label: String, val minYears: Int, val maxYears: Int, val note: String, val bands: Map<String, Map<String, List<Int>>>)

@Serializable
data class RetirementBucket(val bucket: Int, val years: String, val allocation: String, val source: String)

@Serializable
data class StaggerExplainer(val title: String, val points: List<String>, val sourceUrl: String)

@Serializable
data class ChecklistsFile(
    val asOf: String,
    val preInvestment: List<ChecklistGroup>,
    val scamSignals: List<ScamSignal>,
    val registrationLookup: List<String>,
    val reminderSeeds: List<ReminderSeed>,
)

@Serializable data class ChecklistGroup(val group: String, val items: List<ChecklistItem>)
@Serializable data class ChecklistItem(val id: String, val text: String, val sourceUrl: String)
@Serializable data class ScamSignal(val id: String, val pattern: String, val label: String, val why: String)
@Serializable data class ReminderSeed(val type: String, val title: String, val ruleDays: Int, val defaultEnabled: Boolean)

@Serializable data class DisclaimersFile(val asOf: String, val items: List<Disclaimer>)
@Serializable data class Disclaimer(val id: String, val text: String, val screens: List<String>)

// ---- Curriculum ----

@Serializable
data class CurriculumManifest(val contentVersion: String, val languages: List<String>, val levelFiles: List<String>, val diagnostic: Diagnostic)

@Serializable
data class Diagnostic(val items: List<DiagnosticItem>, val routing: Map<String, Int>)

@Serializable
data class DiagnosticItem(val id: String, val q: LText, val options: List<LText>, val answer: Int, val skill: String)

@Serializable
data class Level(
    val id: Int,
    val title: LText,
    val description: LText = emptyMap(),
    val unlocks: List<String> = emptyList(),
    val modules: List<Module>,
    val glossary: List<GlossaryEntry> = emptyList(),
)

@Serializable data class Module(val id: String, val title: LText, val lessons: List<Lesson>)

@Serializable
data class Lesson(
    val id: String,
    val title: LText,
    val minutes: Int = 5,
    val body: String,
    val bodyHi: String? = null,
    val sources: List<String> = emptyList(),
    val reviewedOn: String = "",
    val triggers: List<String> = emptyList(),
    val pairedAction: PairedAction? = null,
    val quiz: List<QuizItem> = emptyList(),
)

@Serializable data class PairedAction(val type: String, val label: LText = emptyMap())
@Serializable data class QuizItem(val q: LText, val options: List<LText>, val answer: Int, val explanation: LText = emptyMap())
@Serializable data class GlossaryEntry(val term: LText, val definition: LText, val lessonId: String? = null)
