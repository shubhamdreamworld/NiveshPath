package com.biofield.investplanner.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MiscCalculatorsTest {

    @Test fun `indian grouping and compact forms`() {
        assertEquals("₹12,34,567", Money.full(1_234_567.0))
        assertEquals("₹1,00,000", Money.full(100_000.0))
        assertEquals("₹999", Money.full(999.0))
        assertEquals("₹1,000", Money.full(1000.0))
        assertEquals("-₹1,200", Money.full(-1200.0))
        assertEquals("₹1,234,567", Money.full(1_234_567.0, indian = false))
        assertEquals("₹1.23 Cr", Money.compact(1_23_00_000.0))
        assertEquals("₹12.3 L", Money.compact(12_34_567.0))
        assertEquals("₹1.5 L", Money.compact(1_50_000.0))
        assertEquals("₹2 Cr", Money.compact(2_00_00_000.0))
        assertEquals("₹1.23M", Money.compact(1_234_567.0, indian = false))
        assertEquals("₹45,000", Money.compact(45_000.0))
        assertEquals("₹12,34,567.50", Money.full(1_234_567.5, decimals = 2))
        assertEquals("₹—", Money.full(Double.NaN))
        assertEquals(100_000L, Money.roundRupee(100_000.5))
        assertEquals(100_002L, Money.roundRupee(100_001.5))
    }

    @Test fun `compact rounding at boundaries and negative zero`() {
        assertEquals("₹1 L", Money.compact(99_999.7))
        assertEquals("₹1,000", Money.compact(999.6))
        assertEquals("₹0", Money.compact(-0.3))
        assertEquals("-₹1.5 L", Money.compact(-1_50_000.0))
        assertEquals("₹1.5 L", Money.compact(1_49_999.6))
    }

    @Test fun `cas csv parser strips BOM and keeps statement date`() {
        val r = CasCsvParser.parse("\uFEFFStatement date: 30-Sep-2026\nScheme,Date,Units,Amount,NAV\nFund A,05-Jan-2026,10,1000,100\n")
        assertEquals(LocalDate.of(2026, 9, 30), r.statementDate)
        assertEquals(1, r.transactions.size)
        assertEquals(0, r.skippedRows)
    }

    @Test fun `emi and schedule`() {
        val emi = EmiCalculator.emi(10_00_000.0, 9.0, 120)
        assertEquals(12_668.0, emi, 1.0)
        val sched = EmiCalculator.schedule(10_00_000.0, 9.0, 120)
        assertEquals(120, sched.size)
        assertEquals(0.0, sched.last().outstanding, 0.01)
        assertEquals(10_00_000.0 / 12, EmiCalculator.emi(10_00_000.0, 0.0, 12), 1e-9)
        assertEquals(10_00_000.0, EmiCalculator.emi(10_00_000.0, 9.0, 0), 0.0)
    }

    @Test fun `cash flow surplus never NaN`() {
        val r = CashFlowCalculator.compute(80_000.0, 30_000.0, 15_000.0, 12_000.0)
        assertEquals(23_000.0, r.surplus, 0.0)
        assertEquals(28.75, r.savingsRatePct, 0.001)
        val z = CashFlowCalculator.compute(0.0, 0.0, 0.0, 0.0)
        assertEquals(0.0, z.savingsRatePct, 0.0)
        val n = CashFlowCalculator.compute(Double.NaN, 1.0, 1.0, 1.0)
        assertFalse(n.surplus.isNaN())
    }

    @Test fun `emergency fund sizing`() {
        val r = EmergencyFundSizer.size(40_000.0, 1_20_000.0, 6)
        assertEquals(2_40_000.0, r.target, 0.0)
        assertEquals(1_20_000.0, r.targetLow, 0.0)
        assertEquals(4_80_000.0, r.targetHigh, 0.0)
        assertEquals(3.0, r.monthsCovered, 0.0)
        assertEquals(50.0, r.percentFunded, 0.0)
        val zero = EmergencyFundSizer.size(0.0, 0.0)
        assertEquals(100.0, zero.percentFunded, 0.0)
        val cover = TermCoverSizer.size(12_00_000.0)
        assertEquals(1_20_00_000.0, cover.low, 0.0); assertEquals(2_40_00_000.0, cover.high, 0.0)
    }

    @Test fun `epf ppf nps projections`() {
        val epf = EpfProjection.project(EpfProjection.Input(openingBalance = 0.0, monthlyBasicDa = 50_000.0, years = 1, ratePct = 8.25, rateProvisional = true))
        assertEquals(1, epf.size)
        assertEquals(1_44_000.0, epf[0].contributions, 0.0)
        assertTrue(epf[0].interest > 0 && epf[0].interest < 1_44_000 * 0.0825)
        val ppf = PpfProjection.project(0.0, 1_50_000.0, 7.1, 15)
        assertEquals(15, ppf.size)
        // 1.5 lakh/yr at 7.1% start-of-year for 15 years ≈ ₹40.68 lakh
        assertEquals(40_68_000.0, ppf.last().closing, 5_000.0)
        val capped = PpfProjection.project(0.0, 5_00_000.0, 7.1, 1)
        assertEquals(1_50_000.0, capped[0].contributions, 0.0)
        val nps = NpsProjection.project(0.0, 5_000.0, 25, 75.0, 11.0, 7.0, annuityRatePct = null)
        assertNull(nps.monthlyPensionEstimate)
        assertEquals(nps.corpus * 0.6, nps.lumpSum, 0.01)
        val withAnnuity = NpsProjection.project(0.0, 5_000.0, 25, 75.0, 11.0, 7.0, annuityRatePct = 6.0)
        assertNotNull(withAnnuity.monthlyPensionEstimate)
        assertTrue(nps.totalCharges > 0)
    }

    @Test fun `sm2 lite schedule`() {
        var c = Sm2Lite.Card()
        c = Sm2Lite.review(c, 5); assertEquals(7, c.intervalDays); assertEquals(1, c.repetitions)
        c = Sm2Lite.review(c, 4); assertEquals(28, c.intervalDays)
        c = Sm2Lite.review(c, 4); assertTrue(c.intervalDays in 60..90) // ≈ 12 weeks
        val failed = Sm2Lite.review(c, 1)
        assertEquals(0, failed.repetitions); assertEquals(1, failed.intervalDays)
        assertTrue(failed.ease >= Sm2Lite.MIN_EASE)
        assertEquals(5, Sm2Lite.qualityFromScore(1.0)); assertEquals(3, Sm2Lite.qualityFromScore(0.6)); assertEquals(0, Sm2Lite.qualityFromScore(0.0))
    }

    @Test fun `risk score bands`() {
        assertEquals(1, RiskScore.toleranceBand(RiskScore.toleranceScore(List(8) { 1 })))
        assertEquals(5, RiskScore.toleranceBand(RiskScore.toleranceScore(List(8) { 4 })))
        assertEquals(3, RiskScore.toleranceBand(20))
        // capacity caps tolerance
        assertEquals(1, RiskScore.finalBand(List(8) { 4 }, horizonYears = 1, incomeStability = 3))
        assertEquals(5, RiskScore.finalBand(List(8) { 4 }, horizonYears = 20, incomeStability = 3))
        assertEquals(3, RiskScore.finalBand(List(8) { 4 }, horizonYears = 20, incomeStability = 1))
    }

    @Test fun `allocation and drift`() {
        val alloc = AllocationCalculator.allocation(mapOf(AssetClass.EQUITY to 60.0, AssetClass.DEBT to 40.0, AssetClass.CASH to 0.0))
        assertEquals(2, alloc.size)
        assertEquals(60.0, alloc[0].pct, 1e-9)
        val drift = AllocationCalculator.drift(alloc, mapOf(AssetClass.EQUITY to 50.0, AssetClass.DEBT to 40.0, AssetClass.GOLD to 10.0))
        assertEquals(10.0, drift.first { it.assetClass == AssetClass.EQUITY }.driftPp, 1e-9)
        assertEquals(-10.0, drift.first { it.assetClass == AssetClass.GOLD }.driftPp, 1e-9)
        assertEquals(10.0, AllocationCalculator.maxDrift(drift), 1e-9)
        assertTrue(AllocationCalculator.allocation(emptyMap()).isEmpty())
        assertEquals(0.0, NetWorth.compute(Double.NaN, 5.0) + 5.0, 0.0)
        assertNull(PercentileCalculator.percentile(5.0, emptyList()))
        assertEquals(50.0, PercentileCalculator.percentile(2.0, listOf(1.0, 2.0, 3.0))!!, 1e-9)
    }

    @Test fun `cas csv parser simple layout`() {
        val csv = """
            Statement date: 30-Sep-2026
            Scheme,Folio,ISIN,Date,Type,Amount,Units,NAV
            "Example Index Fund - Direct - Growth",12345/67,INF000000001,05-Jan-2026,SIP Purchase,"5,000.00",25.1234,199.0200
            "Example Index Fund - Direct - Growth",12345/67,INF000000001,05/02/2026,Purchase,5000,24.5,204.08
            "Example Liquid Fund",99999,INF000000002,2026-03-10,Redemption,10000,3.9,2564.10
            bad,row
            "Example Liquid Fund",99999,INF000000002,notadate,Purchase,1,1,1
        """.trimIndent()
        val r = CasCsvParser.parse(csv)
        assertEquals(3, r.transactions.size)
        assertEquals(2, r.skippedRows)
        assertEquals(LocalDate.of(2026, 9, 30), r.statementDate)
        assertEquals(CasCsvParser.TxnType.BUY, r.transactions[0].type)
        assertEquals(5000.0, r.transactions[0].amount, 0.0)
        assertEquals(25.1234, r.transactions[0].units, 1e-9)
        assertEquals(CasCsvParser.TxnType.SELL, r.transactions[2].type)
        assertEquals(LocalDate.of(2026, 2, 5), r.transactions[1].date)
    }

    @Test fun `cas csv parser rta style and derived fields`() {
        val csv = """
            Scheme Name;Folio No;Transaction Date;Transaction Type;Amount;Units;Price;Unit Balance
            Some Flexi Cap Fund Regular Growth;111;12-Jan-24;Systematic Investment;2000;;45.5;120.3
            Some Flexi Cap Fund Regular Growth;111;12-Feb-24;Switch Out;;10;50;110.3
        """.trimIndent()
        val r = CasCsvParser.parse(csv)
        assertEquals("rta-style", r.layout)
        assertEquals(2, r.transactions.size)
        assertEquals(2000.0 / 45.5, r.transactions[0].units, 1e-9)
        assertEquals(500.0, r.transactions[1].amount, 1e-9)
        assertEquals(CasCsvParser.TxnType.SELL, r.transactions[1].type)
        assertEquals(LocalDate.of(2024, 1, 12), r.transactions[0].date)
        val empty = CasCsvParser.parse("")
        assertTrue(empty.transactions.isEmpty())
        val noHeader = CasCsvParser.parse("a,b,c\n1,2,3")
        assertTrue(noHeader.errors.isNotEmpty())
    }
}
