package com.biofield.investplanner.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class SipAndGoalTest {

    @Test fun `plain SIP start of month matches closed form`() {
        val loop = SipCalculator.futureValue(10_000.0, 12.0, 120, ContributionTiming.START_OF_MONTH)
        val closed = SipCalculator.closedForm(10_000.0, 12.0, 120, ContributionTiming.START_OF_MONTH)
        assertEquals(closed, loop.futureValue, 0.01)
        assertEquals(12_00_000.0, loop.totalContributed, 0.001)
        // Independent arithmetic: i = 1.12^(1/12) − 1, annuity-due.
        val i = 1.12.pow(1.0 / 12) - 1
        val expected = 10_000 * ((1 + i).pow(120) - 1) / i * (1 + i)
        assertEquals(expected, loop.futureValue, 0.01)
    }

    @Test fun `end of month is lower than start of month by one month of growth`() {
        val start = SipCalculator.futureValue(10_000.0, 12.0, 120, ContributionTiming.START_OF_MONTH).futureValue
        val end = SipCalculator.futureValue(10_000.0, 12.0, 120, ContributionTiming.END_OF_MONTH).futureValue
        val i = annualPctToMonthlyRate(12.0)
        assertEquals(start / (1 + i), end, 0.01)
        assertTrue(end < start)
    }

    @Test fun `zero return returns sum of contributions`() {
        val r = SipCalculator.futureValue(5_000.0, 0.0, 36)
        assertEquals(180_000.0, r.futureValue, 1e-6)
        assertEquals(r.totalContributed, r.futureValue, 1e-6)
    }

    @Test fun `negative return is below contributions and finite`() {
        val r = SipCalculator.futureValue(5_000.0, -5.0, 60)
        assertTrue(r.futureValue < r.totalContributed)
        assertFalse(r.futureValue.isNaN())
        assertTrue(r.futureValue > 0)
    }

    @Test fun `step-up zero reduces to plain SIP`() {
        val plain = SipCalculator.futureValue(10_000.0, 10.0, 120).futureValue
        val step = SipCalculator.futureValue(10_000.0, 10.0, 120, stepUpPct = 0.0).futureValue
        assertEquals(plain, step, 1e-9)
    }

    @Test fun `step-up SIP matches closed-form sum of yearly annuities`() {
        val p = 10_000.0; val r = 12.0; val g = 15.0; val years = 10
        val loop = SipCalculator.futureValue(p, r, years * 12, ContributionTiming.START_OF_MONTH, g).futureValue
        val i = annualPctToMonthlyRate(r)
        var sum = 0.0
        for (k in 1..years) {
            val inst = p * (1 + g / 100).pow(k - 1)
            val yearFv = inst * ((1 + i).pow(12) - 1) / i * (1 + i)      // FV at end of year k
            sum += yearFv * (1 + i).pow(12 * (years - k))               // grow to end of horizon
        }
        assertEquals(sum, loop, 1.0)
        assertTrue(loop > SipCalculator.futureValue(p, r, years * 12).futureValue)
    }

    @Test fun `required monthly reproduces target`() {
        val target = 50_00_000.0
        val req = SipCalculator.requiredMonthly(target, 11.0, 180, existingLumpSum = 2_00_000.0)
        val fv = SipCalculator.futureValue(req, 11.0, 180, initialLumpSum = 2_00_000.0).futureValue
        assertEquals(target, fv, 1.0)
        val reqStep = SipCalculator.requiredMonthly(target, 11.0, 180, 2_00_000.0, stepUpPct = 10.0)
        assertTrue(reqStep < req)
        val fv2 = SipCalculator.futureValue(reqStep, 11.0, 180, ContributionTiming.START_OF_MONTH, 10.0, 2_00_000.0).futureValue
        assertEquals(target, fv2, 1.0)
    }

    @Test fun `goal corpus inflation`() {
        val inflated = Inflation.inflate(25_00_000.0, 6.0, 15.0)
        assertEquals(25_00_000.0 * 1.06.pow(15), inflated, 0.01)
        assertEquals(59_91_000.0, inflated, 5_000.0) // ≈ ₹59.9 lakh
        assertEquals(25_00_000.0, Inflation.inflate(25_00_000.0, 0.0, 15.0), 1e-9)
        val edu = Inflation.inflate(25_00_000.0, 8.0, 15.0)
        assertTrue(edu > inflated)
    }

    @Test fun `nominal to real round trip`() {
        val nominal = DoubleArray(24) { 1000.0 * (it + 1) }
        val real = Inflation.deflateMonthlySeries(nominal, 6.0)
        for (m in nominal.indices) {
            val back = real[m] * 1.06.pow((m + 1) / 12.0)
            assertEquals(nominal[m], back, 1e-6)
            assertTrue(real[m] <= nominal[m])
        }
        assertEquals(3.77, Inflation.realReturnPct(10.0, 6.0), 0.01)
    }

    @Test fun `scenario ordering conservative le base le optimistic`() {
        val a = Assumptions()
        val cons = GoalMath.plan(10_00_000.0, 10.0, 6.0, 0.0, 5_000.0, GoalMath.blendedReturnPct(0.6, a, Scenario.CONSERVATIVE), 0.0, Scenario.CONSERVATIVE)
        val base = GoalMath.plan(10_00_000.0, 10.0, 6.0, 0.0, 5_000.0, GoalMath.blendedReturnPct(0.6, a, Scenario.BASE), 0.0, Scenario.BASE)
        val opt = GoalMath.plan(10_00_000.0, 10.0, 6.0, 0.0, 5_000.0, GoalMath.blendedReturnPct(0.6, a, Scenario.OPTIMISTIC), 0.0, Scenario.OPTIMISTIC)
        assertTrue(cons.projectedWithCurrentPlan <= base.projectedWithCurrentPlan)
        assertTrue(base.projectedWithCurrentPlan <= opt.projectedWithCurrentPlan)
        assertTrue(cons.requiredMonthly >= base.requiredMonthly)
        assertTrue(base.requiredMonthly >= opt.requiredMonthly)
    }

    @Test fun `retirement corpus multiples`() {
        assertEquals(33.33, Retirement.corpusMultiple(3.0), 0.01)
        assertEquals(28.57, Retirement.corpusMultiple(3.5), 0.01)
        assertEquals(1_00_00_000.0 / 0.03, Retirement.corpusForSwr(1_00_00_000.0, 3.0), 0.01)
        assertTrue(Retirement.corpusForSwr(1.0, 0.0).isInfinite())
    }

    @Test fun `more contribution never lowers FV (property)`() {
        var prev = 0.0
        for (p in 1..20) {
            val fv = SipCalculator.futureValue(p * 1000.0, 9.0, 60).futureValue
            assertTrue(fv >= prev); prev = fv
        }
    }
}
