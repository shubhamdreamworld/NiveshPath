package com.biofield.investplanner.calc

import com.biofield.investplanner.calc.tax.AgeBand
import com.biofield.investplanner.calc.tax.Regime
import com.biofield.investplanner.calc.tax.RulePack
import com.biofield.investplanner.calc.tax.TaxEngine
import com.biofield.investplanner.calc.tax.TaxInput
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class TaxEngineTest {
    private val json = Json { ignoreUnknownKeys = true }
    private fun load(name: String): RulePack {
        val candidates = listOf(
            File("src/main/assets/data/rulepacks/$name.json"),
            File("app/src/main/assets/data/rulepacks/$name.json"),
        )
        val f = candidates.first { it.exists() }
        return json.decodeFromString(RulePack.serializer(), f.readText())
    }
    private val fy27 = TaxEngine(load("FY2026-27"))
    private val fy26 = TaxEngine(load("FY2025-26"))

    @Test fun `rule packs load with both numbering schemes`() {
        assertEquals("ITA2025", fy27.pack.numberingScheme)
        assertEquals("ITA1961", fy26.pack.numberingScheme)
        assertEquals("123", fy27.pack.sectionMap["80C"])
        assertTrue(fy27.sectionLabel("80C").contains("s.123"))
        assertFalse(fy26.sectionLabel("80C").contains("s.123"))
    }

    @Test fun `14 lakh worked example 1,09,408 old vs 73,008 new`() {
        // Business Standard example (post Budget 2025). Deduction mix reconstructed to match the published totals:
        // old: std 50k + 80C 1.5L + 80CCD(1B) 50k + 80D 25k + 80CCD(2) 57k + HRA 1,04,500 → taxable 9,63,500
        // new: std 75k + 80CCD(2) 57k → taxable 12,68,000
        val input = TaxInput(
            grossSalary = 14_00_000.0, basicDaAnnual = 7_00_000.0,
            hraReceivedAnnual = 1_04_500.0, rentPaidAnnual = 1_74_500.0, livesInMetro = false,
            deduction80C = 1_50_000.0, deduction80CCD1B = 50_000.0, deduction80DSelf = 25_000.0,
            employerNps80CCD2 = 57_000.0,
        )
        val c = fy27.compare(input)
        assertEquals(1_09_408.0, c.oldRegime.totalTax, 0.5)
        // The published new-regime figure (₹73,008 = ₹70,200 + 4% cess) omits the 87A marginal relief that caps tax at the
        // income above ₹12 lakh (₹68,000 → ₹70,720 with cess). With relief switched off the engine reproduces the article exactly.
        assertEquals(70_720.0, c.newRegime.totalTax, 0.5)
        val noRelief = fy27.pack.copy(regimes = fy27.pack.regimes.copy(newRegime = fy27.pack.regimes.newRegime.copy(rebate87A = fy27.pack.regimes.newRegime.rebate87A.copy(marginalRelief = false))))
        assertEquals(73_008.0, TaxEngine(noRelief).compute(input, Regime.NEW).totalTax, 0.5)
        assertEquals(Regime.NEW, c.better)
        assertTrue(c.newRegime.droppedDeductions.any { it.code == "80C" })
        assertTrue(c.newRegime.droppedDeductions.any { it.code == "HRA" })
        assertTrue(c.newRegime.deductions.any { it.code == "80CCD2" })
    }

    @Test fun `12 lakh new regime zero tax via 87A`() {
        val r = fy27.compute(TaxInput(grossSalary = 12_00_000.0, isSalaried = false), Regime.NEW)
        assertEquals(0.0, r.totalTax, 0.0)
        assertEquals(60_000.0, r.rebate87A, 0.0)
    }

    @Test fun `12,75,000 salaried new regime zero tax`() {
        val r = fy27.compute(TaxInput(grossSalary = 12_75_000.0), Regime.NEW)
        assertEquals(0.0, r.totalTax, 0.0)
    }

    @Test fun `marginal relief just above 12 lakh`() {
        val r = fy27.compute(TaxInput(grossSalary = 12_10_000.0, isSalaried = false), Regime.NEW)
        // slab tax 61,500; relief caps payable at 10,000 (excess income) + 4% cess
        assertEquals(10_400.0, r.totalTax, 0.0)
        assertTrue(r.marginalRelief > 0)
        val r2 = fy27.compute(TaxInput(grossSalary = 13_00_000.0, isSalaried = false), Regime.NEW)
        assertEquals(78_000.0, r2.totalTax, 0.0) // 75,000 + cess, no relief
    }

    @Test fun `87A not applied to 112A gains and eligibility uses total income`() {
        // ₹12 lakh normal income + ₹3 lakh LTCG: total income ₹15 lakh > ₹12 lakh, so s.87A gives no rebate at all.
        val r = fy27.compute(TaxInput(grossSalary = 12_00_000.0, isSalaried = false, ltcg112A = 3_00_000.0), Regime.NEW)
        assertEquals(0.0, r.rebate87A, 0.0)
        assertEquals(0.0, r.marginalRelief, 0.0)
        assertEquals(60_000.0, r.slabTax, 0.0)
        assertEquals(21_875.0, r.specialRateTax, 0.0)
        assertEquals(Math.rint((60_000.0 + 21_875.0) * 1.04), r.totalTax, 0.0)
        // ₹10 lakh normal + ₹1 lakh LTCG (inside the exemption): total ₹11 lakh ≤ ₹12 lakh → full rebate, zero tax.
        val ok = fy27.compute(TaxInput(grossSalary = 10_00_000.0, isSalaried = false, ltcg112A = 1_00_000.0), Regime.NEW)
        assertEquals(40_000.0, ok.rebate87A, 0.0)
        assertEquals(0.0, ok.totalTax, 0.0)
        // ₹10 lakh normal + ₹3 lakh LTCG: total ₹13 lakh → rebate lost; the rebate never offsets the gains themselves.
        val lost = fy27.compute(TaxInput(grossSalary = 10_00_000.0, isSalaried = false, ltcg112A = 3_00_000.0), Regime.NEW)
        assertEquals(0.0, lost.rebate87A, 0.0)
        assertEquals(Math.rint((40_000.0 + 21_875.0) * 1.04), lost.totalTax, 0.0)
    }

    @Test fun `marginal relief with special-rate income is computed on normal-rate tax only`() {
        // ₹11.5 lakh normal + ₹1 lakh LTCG (exempt): total ₹12.5 lakh; slab tax 55,000; excess 50,000 → relief 5,000 → 50,000 + 4% cess.
        val r = fy27.compute(TaxInput(grossSalary = 11_50_000.0, isSalaried = false, ltcg112A = 1_00_000.0), Regime.NEW)
        assertEquals(55_000.0, r.slabTax, 0.0)
        assertEquals(5_000.0, r.marginalRelief, 0.0)
        assertEquals(52_000.0, r.totalTax, 0.0)
    }

    @Test fun `old regime has no 87A marginal relief`() {
        assertFalse(fy27.pack.regimes.oldRegime.rebate87A.marginalRelief)
        assertFalse(fy26.pack.regimes.oldRegime.rebate87A.marginalRelief)
        // ₹5.1 lakh: slab tax 12,500 + 2,000; income above ₹5 lakh → no rebate, no relief → 14,500 + 4% cess.
        val r = fy27.compute(TaxInput(grossSalary = 5_10_000.0, isSalaried = false), Regime.OLD)
        assertEquals(0.0, r.rebate87A, 0.0)
        assertEquals(0.0, r.marginalRelief, 0.0)
        assertEquals(15_080.0, r.totalTax, 0.0)
    }

    @Test fun `surcharge cap of 15 percent also applies to 111A short-term gains`() {
        val r = fy27.compute(TaxInput(stcg111A = 2_50_00_000.0, isSalaried = false), Regime.NEW)
        val stTax = 2_50_00_000.0 * 0.20
        assertEquals(stTax, r.specialRateTax, 0.01)
        assertEquals(stTax * 0.15, r.surcharge, 1.0) // 25% band, capped at 15% on capital-gains tax
    }

    @Test fun `old regime 5 lakh rebate and senior thresholds`() {
        val below = fy27.compute(TaxInput(grossSalary = 5_00_000.0, isSalaried = false), Regime.OLD)
        assertEquals(0.0, below.totalTax, 0.0)
        val senior = fy27.compute(TaxInput(grossSalary = 3_00_000.0, isSalaried = false, ageBand = AgeBand.SENIOR_60_80), Regime.OLD)
        assertEquals(0.0, senior.slabTax, 0.0)
        val superSenior = fy27.compute(TaxInput(grossSalary = 7_00_000.0, isSalaried = false, ageBand = AgeBand.SUPER_SENIOR_80_PLUS), Regime.OLD)
        assertEquals(40_000.0, superSenior.slabTax, 0.0) // 20% of 2 lakh above 5 lakh
        val young = fy27.compute(TaxInput(grossSalary = 7_00_000.0, isSalaried = false), Regime.OLD)
        assertEquals(12_500.0 + 40_000.0, young.slabTax, 0.0)
    }

    @Test fun `surcharge bands and 15 percent cap on LTCG`() {
        val r = fy27.compute(TaxInput(grossSalary = 60_00_000.0, isSalaried = false), Regime.NEW)
        assertTrue(r.surcharge > 0)
        // 60 lakh: slab tax = 20,000+40,000+60,000+80,000+1,00,000+30%×36L=10,80,000 → 13,80,000; surcharge 10% = 1,38,000
        assertEquals(13_80_000.0, r.slabTax, 0.0)
        assertEquals(1_38_000.0, r.surcharge, 0.5)
        // 2.5 crore LTCG only: surcharge rate would be 25% but capped at 15% on LTCG
        val cg = fy27.compute(TaxInput(ltcg112A = 2_50_00_000.0, isSalaried = false), Regime.NEW)
        val ltTax = (2_50_00_000.0 - 1_25_000) * 0.125
        assertEquals(ltTax, cg.specialRateTax, 0.01)
        assertEquals(ltTax * 0.15, cg.surcharge, 1.0)
        // Old vs new above 5 crore differ (37 vs 25)
        val oldHigh = fy27.compute(TaxInput(grossSalary = 6_00_00_000.0, isSalaried = false), Regime.OLD)
        val newHigh = fy27.compute(TaxInput(grossSalary = 6_00_00_000.0, isSalaried = false), Regime.NEW)
        assertTrue(oldHigh.surcharge > newHigh.surcharge)
    }

    @Test fun `tax is monotonic non-decreasing in income (property)`() {
        var prev = 0.0
        var inc = 1_00_000.0
        while (inc <= 60_00_000.0) {
            val t = fy27.compute(TaxInput(grossSalary = inc, isSalaried = false), Regime.NEW).totalTax
            assertTrue("income $inc tax $t < $prev", t >= prev - 0.5)
            prev = t; inc += 10_000.0
        }
    }

    @Test fun `same income different FY packs give same economics`() {
        val input = TaxInput(grossSalary = 18_00_000.0, deduction80C = 1_50_000.0)
        assertEquals(fy26.compare(input).newRegime.totalTax, fy27.compare(input).newRegime.totalTax, 0.0)
        assertEquals(fy26.compare(input).oldRegime.totalTax, fy27.compare(input).oldRegime.totalTax, 0.0)
        assertEquals("2025-26", TaxEngine.fiscalYearOf(LocalDate.of(2026, 3, 31)))
        assertEquals("2026-27", TaxEngine.fiscalYearOf(LocalDate.of(2026, 4, 1)))
    }

    @Test fun `80D caps and 80CCD2 cap`() {
        val r = fy27.compute(TaxInput(grossSalary = 20_00_000.0, deduction80DSelf = 60_000.0, deduction80DParents = 80_000.0, parentsSenior = true, selfOrSpouseSenior = true), Regime.OLD)
        assertEquals(1_00_000.0, r.deductions.first { it.code == "80D" }.allowed, 0.0)
        val n = fy27.compute(TaxInput(grossSalary = 20_00_000.0, basicDaAnnual = 10_00_000.0, employerNps80CCD2 = 2_00_000.0), Regime.NEW)
        assertEquals(1_40_000.0, n.deductions.first { it.code == "80CCD2" }.allowed, 0.0)
        val o = fy27.compute(TaxInput(grossSalary = 20_00_000.0, basicDaAnnual = 10_00_000.0, employerNps80CCD2 = 2_00_000.0), Regime.OLD)
        assertEquals(1_00_000.0, o.deductions.first { it.code == "80CCD2" }.allowed, 0.0)
    }

    // ---------- Capital gains ----------

    @Test fun `3 lakh equity LTCG gives 21,875 before cess`() {
        val lots = listOf(TaxEngine.Lot(1, 1000.0, 100.0, LocalDate.of(2024, 1, 10)))
        val r = fy27.capitalGains("LISTED_EQUITY", lots, 1000.0, 400.0, LocalDate.of(2026, 6, 1), slabRatePct = 30.0)
        assertEquals(3_00_000.0, r.longTermGain, 0.0)
        assertEquals(1_25_000.0, r.ltcgExemptionUsed, 0.0)
        assertEquals(21_875.0, r.totalTaxBeforeCess, 0.0)
        assertEquals(Math.rint(21_875 * 1.04), r.totalTax, 0.0)
    }

    @Test fun `11 vs 12 vs 13 months equity holding`() {
        val buy = LocalDate.of(2025, 3, 15)
        val lots = listOf(TaxEngine.Lot(1, 100.0, 1000.0, buy))
        val m11 = fy27.capitalGains("LISTED_EQUITY", lots, 100.0, 1500.0, buy.plusMonths(11), 30.0)
        val m12 = fy27.capitalGains("LISTED_EQUITY", lots, 100.0, 1500.0, buy.plusMonths(12), 30.0)
        val m13 = fy27.capitalGains("LISTED_EQUITY", lots, 100.0, 1500.0, buy.plusMonths(13), 30.0)
        assertEquals(50_000.0, m11.shortTermGain, 0.0); assertEquals(10_000.0, m11.taxOnShortTerm, 0.0)
        // exactly 12 months is NOT "more than 12 months" → still short-term
        assertEquals(50_000.0, m12.shortTermGain, 0.0)
        assertEquals(50_000.0, m13.longTermGain, 0.0); assertEquals(0.0, m13.taxOnLongTerm, 0.0) // within exemption
        val dayAfter = fy27.capitalGains("LISTED_EQUITY", lots, 100.0, 1500.0, buy.plusMonths(12).plusDays(1), 30.0)
        assertTrue(dayAfter.lots.first().isLongTerm)
    }

    @Test fun `FIFO across two lots splits ST and LT`() {
        val lots = listOf(
            TaxEngine.Lot(1, 100.0, 100.0, LocalDate.of(2024, 1, 1)),
            TaxEngine.Lot(2, 100.0, 150.0, LocalDate.of(2026, 1, 1)),
        )
        val r = fy27.capitalGains("LISTED_EQUITY", lots, 150.0, 200.0, LocalDate.of(2026, 6, 1), 30.0)
        assertEquals(2, r.lots.size)
        assertEquals(100.0, r.lots[0].unitsSold, 0.0); assertTrue(r.lots[0].isLongTerm)
        assertEquals(50.0, r.lots[1].unitsSold, 0.0); assertFalse(r.lots[1].isLongTerm)
        assertEquals(10_000.0, r.longTermGain, 0.0)
        assertEquals(2_500.0, r.shortTermGain, 0.0)
    }

    @Test fun `gold 24 months and debt MF date rule`() {
        val lots = listOf(TaxEngine.Lot(1, 10.0, 5000.0, LocalDate.of(2024, 5, 1)))
        val gold23 = fy27.capitalGains("GOLD", lots, 10.0, 7000.0, LocalDate.of(2026, 4, 30), 30.0)
        assertFalse(gold23.lots.first().isLongTerm); assertEquals(6_000.0, gold23.taxOnShortTerm, 0.0)
        val gold24 = fy27.capitalGains("GOLD", lots, 10.0, 7000.0, LocalDate.of(2026, 5, 2), 30.0)
        assertTrue(gold24.lots.first().isLongTerm); assertEquals(2_500.0, gold24.taxOnLongTerm, 0.0)
        val debtPost = fy27.capitalGains("DEBT_MF_POST_20230401", listOf(TaxEngine.Lot(1, 100.0, 10.0, LocalDate.of(2023, 4, 1))), 100.0, 15.0, LocalDate.of(2026, 6, 1), 30.0)
        assertEquals(0.0, debtPost.longTermGain, 0.0); assertEquals(150.0, debtPost.taxOnShortTerm, 0.0)
        val debtPre = fy27.capitalGains("GOLD", listOf(TaxEngine.Lot(1, 100.0, 10.0, LocalDate.of(2023, 3, 31))), 100.0, 15.0, LocalDate.of(2026, 6, 1), 30.0)
        assertEquals(500.0, debtPre.longTermGain, 0.0); assertEquals(62.5, debtPre.taxOnLongTerm, 0.0)
    }

    @Test fun `grandfathering 31 Jan 2018 and leap day holding`() {
        val lots = listOf(TaxEngine.Lot(1, 100.0, 100.0, LocalDate.of(2017, 6, 1), fmv31Jan2018 = 180.0))
        val r = fy27.capitalGains("LISTED_EQUITY", lots, 100.0, 200.0, LocalDate.of(2026, 6, 1), 30.0)
        assertEquals(2_000.0, r.longTermGain, 0.0) // cost stepped up to 180
        val leap = listOf(TaxEngine.Lot(1, 1.0, 1.0, LocalDate.of(2024, 2, 29)))
        val l = fy27.capitalGains("LISTED_EQUITY", leap, 1.0, 2.0, LocalDate.of(2025, 2, 28), 30.0)
        assertFalse(l.lots.first().isLongTerm)
        val l2 = fy27.capitalGains("LISTED_EQUITY", leap, 1.0, 2.0, LocalDate.of(2025, 3, 1), 30.0)
        assertTrue(l2.lots.first().isLongTerm)
        assertEquals(366L, fy27.capitalGains("LISTED_EQUITY", leap, 1.0, 2.0, LocalDate.of(2025, 3, 1), 30.0).lots.first().holdingDays)
    }

    @Test fun `land indexation option`() {
        val lots = listOf(TaxEngine.Lot(1, 1.0, 50_00_000.0, LocalDate.of(2015, 1, 1)))
        val plain = fy27.capitalGains("LAND_BUILDING", lots, 1.0, 1_20_00_000.0, LocalDate.of(2026, 6, 1), 30.0)
        assertEquals(70_00_000.0 * 0.125, plain.taxOnLongTerm, 0.0)
        val indexed = fy27.capitalGains("LAND_BUILDING", lots, 1.0, 1_20_00_000.0, LocalDate.of(2026, 6, 1), 30.0, indexedCostOverride = 95_00_000.0, useIndexation = true)
        assertEquals(25_00_000.0 * 0.20, indexed.taxOnLongTerm, 0.0)
        val recent = fy27.capitalGains("LAND_BUILDING", listOf(TaxEngine.Lot(1, 1.0, 50_00_000.0, LocalDate.of(2024, 8, 1))), 1.0, 60_00_000.0, LocalDate.of(2026, 9, 1), 30.0, indexedCostOverride = 55_00_000.0, useIndexation = true)
        assertEquals(10_00_000.0 * 0.125, recent.taxOnLongTerm, 0.0)
    }

    // ---------- TDS ----------

    @Test fun `tds thresholds`() {
        assertFalse(fy27.tds("194A", 49_999.0).applies)
        assertTrue(fy27.tds("194A", 50_000.0).applies)
        assertEquals(5_000.0, fy27.tds("194A", 50_000.0).tds, 0.0)
        assertFalse(fy27.tds("194A", 90_000.0, isSenior = true).applies)
        assertTrue(fy27.tds("194A", 1_00_000.0, isSenior = true).applies)
        assertTrue(fy27.tds("194K", 10_000.0).applies)
        assertEquals(20.0, fy27.tds("194A", 60_000.0, hasPan = false).ratePct, 0.0)
        assertEquals(2.0, fy27.tds("194DA", 2_00_000.0).ratePct, 0.0)
    }
}
