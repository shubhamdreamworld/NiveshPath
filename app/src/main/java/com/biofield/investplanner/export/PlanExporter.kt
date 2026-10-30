package com.biofield.investplanner.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.biofield.investplanner.BuildConfig
import com.biofield.investplanner.calc.Assumptions
import com.biofield.investplanner.calc.GoalMath
import com.biofield.investplanner.calc.Inflation
import com.biofield.investplanner.calc.Money
import com.biofield.investplanner.calc.Scenario
import com.biofield.investplanner.calc.SipCalculator
import com.biofield.investplanner.data.bundled.BundledData
import com.biofield.investplanner.data.db.CashFlowDao
import com.biofield.investplanner.data.db.GoalDao
import com.biofield.investplanner.data.db.LoanDao
import com.biofield.investplanner.data.db.ProfileDao
import com.biofield.investplanner.data.prefs.UserPrefs
import com.biofield.investplanner.data.repo.PortfolioRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/** Renders the plan summary as a PDF (android.graphics.pdf) or CSV into a user-chosen ACTION_CREATE_DOCUMENT URI. Nothing leaves the device otherwise. */
@Singleton
class PlanExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val profileDao: ProfileDao,
    private val cashFlowDao: CashFlowDao,
    private val loanDao: LoanDao,
    private val goalDao: GoalDao,
    private val portfolio: PortfolioRepository,
    private val prefs: UserPrefs,
    private val bundled: BundledData,
) {
    private val label = "Illustrative only — not investment advice. NiveshPath is not a SEBI-registered investment adviser."

    suspend fun writePdf(uri: Uri, indian: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val lines = buildLines(indian)
            val doc = PdfDocument()
            try {
                val pageW = 595; val pageH = 842; val margin = 40f
                val title = Paint().apply { textSize = 16f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
                val body = Paint().apply { textSize = 10.5f; isAntiAlias = true }
                val small = Paint().apply { textSize = 8.5f; isAntiAlias = true; color = 0xFF555555.toInt() }
                var page = 1
                var y = margin
                var pdfPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, page).create())
                var canvas: Canvas = pdfPage.canvas
                fun header() {
                    canvas.drawText("NiveshPath — Plan summary", margin, y + 12, title); y += 22
                    canvas.drawText(label, margin, y + 10, small); y += 18
                }
                fun footer() { canvas.drawText("$label  ·  page $page", margin, pageH - 20f, small) }
                fun newPageIfNeeded() {
                    if (y > pageH - 60) {
                        footer(); doc.finishPage(pdfPage); page++
                        pdfPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, page).create()); canvas = pdfPage.canvas; y = margin; header()
                    }
                }
                header()
                for (l in lines) {
                    val isHeading = l.startsWith("## ")
                    val p = if (isHeading) title else body
                    val text = l.removePrefix("## ")
                    if (isHeading) y += 8
                    // Page-break check per wrapped chunk, so a long paragraph can never run into the footer.
                    for (chunk in wrap(text, if (isHeading) 60 else 95)) { newPageIfNeeded(); canvas.drawText(chunk, margin, y + 10, p); y += if (isHeading) 18f else 14f }
                }
                footer(); doc.finishPage(pdfPage)
                context.contentResolver.openOutputStream(uri)?.use { doc.writeTo(it) } ?: error("Cannot open destination")
            } finally {
                doc.close()
            }
        }
    }

    suspend fun writeCsv(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val sb = StringBuilder()
            sb.appendLine("# NiveshPath export · ${LocalDateTime.now()} · $label")
            val manifest = runCatching { bundled.manifest() }.getOrNull()
            sb.appendLine("# Data as of ${manifest?.asOfDate ?: "—"} · dataset ${manifest?.datasetVersion ?: "—"} · app v${BuildConfig.VERSION_NAME}")
            val a = prefs.settings.first().assumptions
            sb.appendLine("# Assumptions: equity ${a.equityPct}%, locked debt ${a.lockedDebtPct}%, liquid ${a.liquidPct}%, gold ${a.goldPct}%, inflation ${a.inflationPct}%, SWR ${a.swrPct}%")
            sb.appendLine()
            sb.appendLine("section,id,name,type,asset_class,date,units,price,amount,value,note")
            goalDao.all().forEach { g -> sb.appendLine(csv("goal", g.id, g.name, g.type, "", LocalDate.ofEpochDay(g.targetEpochDay).toString(), "", "", g.targetAmountToday, g.plannedMonthly, "inflation ${g.inflationPct}%; existing ${g.existingSavings}; step-up ${g.stepUpPct}%")) }
            goalDao.allContributions().forEach { c -> sb.appendLine(csv("contribution", c.id, "", "goal ${c.goalId}", "", LocalDate.ofEpochDay(c.epochDay).toString(), "", "", c.amount, "", c.note)) }
            val summary = portfolio.summaryNow()
            summary.valuations.forEach { v -> sb.appendLine(csv("holding", v.holding.id, v.holding.name, v.holding.kind, v.holding.assetClass, v.asOfEpochDay?.let { LocalDate.ofEpochDay(it).toString() } ?: "", v.units, v.holding.latestPrice ?: "", v.invested, v.value, "xirr ${v.xirr?.let { "%.2f%%".format(it * 100) } ?: "n/a"}")) }
            loanDao.all().forEach { l -> sb.appendLine(csv("loan", l.id, l.name, l.type, "LIABILITY", LocalDate.ofEpochDay(l.startEpochDay).toString(), l.tenureMonths, l.ratePct, l.principal, l.emi, "emi")) }
            context.contentResolver.openOutputStream(uri)?.use { it.write(sb.toString().toByteArray(Charsets.UTF_8)) } ?: error("Cannot open destination")
        }
    }

    private fun csv(vararg cells: Any?): String = cells.joinToString(",") { c -> val s = c?.toString() ?: ""; if (s.contains(',') || s.contains('"') || s.contains('\n')) "\"" + s.replace("\"", "\"\"") + "\"" else s }

    private suspend fun buildLines(indian: Boolean): List<String> {
        fun r(v: Double) = Money.full(v, indian)
        val out = mutableListOf<String>()
        val now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm"))
        val manifest = runCatching { bundled.manifest() }.getOrNull()
        val settings = prefs.settings.first()
        val a: Assumptions = settings.assumptions
        out += "Generated $now · app v${BuildConfig.VERSION_NAME} · dataset ${manifest?.datasetVersion ?: "—"} (data as of ${manifest?.asOfDate ?: "—"})"
        val reviewed = runCatching { bundled.rulePack("2026-27").rulesLastReviewed }.getOrNull() ?: "—"
        out += "Rule packs: FY2025-26 (ITA 1961 numbering), FY2026-27 (ITA 2025 numbering); rules last reviewed $reviewed."
        out += "## Assumptions"
        out += "Equity ${a.equityPct}% · locked debt ${a.lockedDebtPct}% · liquid ${a.liquidPct}% · gold ${a.goldPct}% · inflation ${a.inflationPct}% · step-up ${a.stepUpPct}% · SWR ${a.swrPct}% · scenario spread −${a.spreadDownPp}/+${a.spreadUpPp} pp"
        out += "Monte Carlo: equity vol 18%, debt vol 3%, correlation −0.2 (practitioner conventions; see sources in app)."
        val p = profileDao.get(); val cf = cashFlowDao.get(); val loans = loanDao.all()
        out += "## Cash flow"
        if (cf != null) {
            val emi = loans.sumOf { it.emi }
            out += "Take-home ${r(cf.takeHome)} · fixed ${r(cf.fixedOutgoings)} · variable ${r(cf.variableEstimate)} · EMIs ${r(emi)} · surplus ${r(cf.takeHome - cf.fixedOutgoings - cf.variableEstimate - emi)}"
            out += "Emergency fund ${r(cf.emergencyFundBalance)} vs target ${r((if (cf.essentialExpenses > 0) cf.essentialExpenses else cf.fixedOutgoings + emi) * cf.emergencyMonths)} (${cf.emergencyMonths} months, convention)"
        } else out += "Not entered."
        p?.let { out += "Profile: age ${it.age}, dependants ${it.dependants}, risk band ${it.riskBand} (educational, not a suitability assessment)." }
        out += "## Goals"
        val goals = goalDao.all(); val contribs = goalDao.allContributions()
        if (goals.isEmpty()) out += "No goals yet."
        for (g in goals) {
            val years = maxOf(0.1, (g.targetEpochDay - LocalDate.now().toEpochDay()) / 365.25)
            val saved = contribs.filter { it.goalId == g.id }.sumOf { it.amount } + g.existingSavings
            val inflated = Inflation.inflate(g.targetAmountToday, g.inflationPct, years)
            out += "${g.name} (${g.type.lowercase()}, ${g.status.lowercase()}): target today ${r(g.targetAmountToday)} → ${r(inflated)} in ${"%.1f".format(years)} yrs at ${g.inflationPct}% inflation; saved ${r(saved)}; planned ${r(g.plannedMonthly)}/month, step-up ${g.stepUpPct}%; equity share ${(g.equityShare * 100).toInt()}%"
            for (sc in Scenario.entries) {
                val ret = GoalMath.blendedReturnPct(g.equityShare, a, sc)
                val months = maxOf(1, Math.round(years * 12).toInt())
                val req = SipCalculator.requiredMonthly(inflated, ret, months, saved, stepUpPct = g.stepUpPct)
                val proj = SipCalculator.futureValue(g.plannedMonthly, ret, months, stepUpPct = g.stepUpPct, initialLumpSum = saved).futureValue
                out += "   ${sc.name.lowercase()} (${"%.1f".format(ret)}%): required ${r(req)}/month; projected ${r(proj)} nominal (${r(Inflation.deflate(proj, g.inflationPct, years))} in today's rupees)"
            }
        }
        out += "## Portfolio"
        val s = portfolio.summaryNow()
        out += "Net worth ${r(s.netWorth)} = assets ${r(s.totalAssets)} − liabilities ${r(s.totalLiabilities)}; portfolio XIRR ${s.portfolioXirr?.let { "%.2f%%".format(it * 100) } ?: "n/a"}"
        s.allocation.forEach { out += "   ${it.assetClass.displayName}: ${r(it.value)} (${"%.0f".format(it.pct)}%)" }
        s.valuations.forEach { v -> out += "   ${v.holding.name} [${v.holding.kind}]: ${r(v.value)} as of ${v.asOfEpochDay?.let { LocalDate.ofEpochDay(it) } ?: "—"}${if (!v.holding.isLiability) "; invested ${r(v.invested)}; XIRR ${v.xirr?.let { "%.1f%%".format(it * 100) } ?: "n/a"}" else ""}" }
        out += "## Disclaimers"
        out += label
        out += "Projections are illustrations from editable assumptions, not forecasts. Mutual Fund investments are subject to market risks. Past performance is not indicative of future returns."
        out += "All data stays on your device; this app has no internet permission. Reference data refreshes only via app updates."
        return out
    }

    private fun wrap(text: String, width: Int): List<String> {
        if (text.length <= width) return listOf(text)
        val words = text.split(' ')
        val lines = mutableListOf<String>(); val cur = StringBuilder()
        for (w in words) {
            if (cur.length + w.length + 1 > width && cur.isNotEmpty()) { lines += cur.toString(); cur.setLength(0) }
            if (cur.isNotEmpty()) cur.append(' ')
            cur.append(w)
        }
        if (cur.isNotEmpty()) lines += cur.toString()
        return lines
    }
}
