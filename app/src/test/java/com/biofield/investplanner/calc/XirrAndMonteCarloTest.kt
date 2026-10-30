package com.biofield.investplanner.calc

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class XirrAndMonteCarloTest {

    @Test fun `xirr textbook fixture`() {
        // Microsoft XIRR documentation example ≈ 37.34%
        val flows = listOf(
            CashFlow(LocalDate.of(2008, 1, 1), -10_000.0),
            CashFlow(LocalDate.of(2008, 3, 1), 2_750.0),
            CashFlow(LocalDate.of(2008, 10, 30), 4_250.0),
            CashFlow(LocalDate.of(2009, 2, 15), 3_250.0),
            CashFlow(LocalDate.of(2009, 4, 1), 2_750.0),
        )
        val r = Xirr.compute(flows)
        assertNotNull(r)
        assertEquals(0.3734, r!!, 0.0005)
    }

    @Test fun `xirr one-year doubling is 100 percent and spans leap year`() {
        val r = Xirr.compute(listOf(CashFlow(LocalDate.of(2023, 6, 1), -1000.0), CashFlow(LocalDate.of(2024, 5, 31), 2000.0)))
        assertEquals(1.0, r!!, 0.01)
    }

    @Test fun `xirr degenerate inputs return null`() {
        assertNull(Xirr.compute(listOf(CashFlow(LocalDate.of(2024, 1, 1), -1000.0))))
        assertNull(Xirr.compute(listOf(CashFlow(LocalDate.of(2024, 1, 1), -1000.0), CashFlow(LocalDate.of(2024, 6, 1), -500.0))))
        assertNull(Xirr.compute(emptyList()))
    }

    @Test fun `xirr negative return case`() {
        val r = Xirr.compute(listOf(CashFlow(LocalDate.of(2022, 1, 1), -1000.0), CashFlow(LocalDate.of(2024, 1, 1), 810.0)))
        assertEquals(-0.10, r!!, 0.002)
    }

    @Test fun `xirr monthly SIP series is plausible`() {
        val flows = (0 until 24).map { CashFlow(LocalDate.of(2023, 1, 1).plusMonths(it.toLong()), -5000.0) } +
            CashFlow(LocalDate.of(2025, 1, 1), 24 * 5000.0 * 1.15)
        val r = Xirr.compute(flows)!!
        assertTrue(r > 0.10 && r < 0.20)
    }

    @Test fun `monte carlo is deterministic for a seed and percentiles ordered`() {
        val a = McAssumptions()
        val r1 = MonteCarlo.accumulate(1_00_000.0, 10_000.0, 5.0, 15, a, paths = 2_000, seed = 7)
        val r2 = MonteCarlo.accumulate(1_00_000.0, 10_000.0, 5.0, 15, a, paths = 2_000, seed = 7)
        assertArrayEquals(r1.p50, r2.p50, 0.0)
        assertArrayEquals(r1.finalValues, r2.finalValues, 0.0)
        for (y in 0 until r1.years) {
            assertTrue(r1.p10[y] <= r1.p25[y]); assertTrue(r1.p25[y] <= r1.p50[y])
            assertTrue(r1.p50[y] <= r1.p75[y]); assertTrue(r1.p75[y] <= r1.p90[y])
        }
        val r3 = MonteCarlo.accumulate(1_00_000.0, 10_000.0, 5.0, 15, a, paths = 2_000, seed = 8)
        assertTrue(r3.p50.last() != r1.p50.last())
    }

    @Test fun `zero volatility equals deterministic FV`() {
        val a = McAssumptions(equityMeanPct = 10.0, equityVolPct = 0.0, debtMeanPct = 10.0, debtVolPct = 0.0, correlation = 0.0, equityWeight = 0.5)
        val mc = MonteCarlo.accumulate(0.0, 10_000.0, 0.0, 10, a, paths = 50, seed = 1)
        val det = SipCalculator.futureValue(10_000.0, 10.0, 120).futureValue
        assertEquals(det, mc.p50.last(), det * 0.0001)
        assertEquals(mc.p10.last(), mc.p90.last(), 1e-6)
    }

    @Test fun `monte carlo 10000 paths x 360 months runs under 2 seconds`() {
        val t0 = System.nanoTime()
        val r = MonteCarlo.accumulate(5_00_000.0, 20_000.0, 10.0, 30, McAssumptions(), paths = 10_000, seed = 99)
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertEquals(30, r.years)
        assertTrue("took $ms ms", ms < 2000)
    }

    @Test fun `swr survival reproduces practitioner study ordering and magnitude`() {
        val a = McAssumptions(10.0, 18.0, 7.5, 3.0, -0.2, 0.5)
        val s30 = MonteCarlo.swrSurvival(1_00_00_000.0, 3.0, 6.0, 30, a, paths = 10_000, seed = 2026)
        val s35 = MonteCarlo.swrSurvival(1_00_00_000.0, 3.5, 6.0, 30, a, paths = 10_000, seed = 2026)
        val s40 = MonteCarlo.swrSurvival(1_00_00_000.0, 4.0, 6.0, 30, a, paths = 10_000, seed = 2026)
        assertTrue(s30.survivalPct > s35.survivalPct)
        assertTrue(s35.survivalPct > s40.survivalPct)
        // BasuNivesh: 96.5 / 89.9 / 77.7 (10,000 paths). Assert within ±2.5 pp.
        assertEquals(96.5, s30.survivalPct, 2.5)
        assertEquals(89.9, s35.survivalPct, 2.5)
        assertEquals(77.7, s40.survivalPct, 2.5)
        assertTrue(s30.medianEndCorpus > s35.medianEndCorpus)
    }

    @Test fun `xorshift uniform in open interval and gaussian has unit variance`() {
        val rng = XorShiftRandom(123)
        var sum = 0.0; var sq = 0.0; val n = 200_000
        for (i in 0 until n) { val u = rng.nextDouble(); assertTrue(u > 0.0 && u < 1.0) }
        for (i in 0 until n) { val g = rng.nextGaussian(); sum += g; sq += g * g }
        assertEquals(0.0, sum / n, 0.01)
        assertEquals(1.0, sq / n, 0.02)
    }
}
