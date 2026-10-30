package com.biofield.investplanner.data.repo

import com.biofield.investplanner.calc.AllocationCalculator
import com.biofield.investplanner.calc.AllocationSlice
import com.biofield.investplanner.calc.AssetClass
import com.biofield.investplanner.calc.CashFlow
import com.biofield.investplanner.calc.Xirr
import com.biofield.investplanner.data.db.HoldingDao
import com.biofield.investplanner.data.db.HoldingEntity
import com.biofield.investplanner.data.db.LoanDao
import com.biofield.investplanner.data.db.LoanEntity
import com.biofield.investplanner.data.db.NetWorthSnapshotEntity
import com.biofield.investplanner.data.db.TransactionEntity
import com.biofield.investplanner.calc.EmiCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

data class HoldingValuation(
    val holding: HoldingEntity,
    val units: Double,
    val invested: Double,
    val value: Double,
    val gain: Double,
    val xirr: Double?,
    val asOfEpochDay: Long?,
    val assetClass: AssetClass,
)

data class PortfolioSummary(
    val valuations: List<HoldingValuation>,
    val totalAssets: Double,
    val totalLiabilities: Double,
    val netWorth: Double,
    val allocation: List<AllocationSlice>,
    val portfolioXirr: Double?,
    val costDragAnnual: Double,
)

@Singleton
class PortfolioRepository @Inject constructor(
    private val holdingDao: HoldingDao,
    private val loanDao: LoanDao,
) {
    fun observeSummary(): Flow<PortfolioSummary> =
        combine(holdingDao.observeAll(), holdingDao.observeAllTransactions(), loanDao.observeAll()) { holdings, txns, loans ->
            summarise(holdings, txns, loans)
        }

    suspend fun summaryNow(): PortfolioSummary = summarise(holdingDao.all(), holdingDao.allTransactions(), loanDao.all())

    fun summarise(holdings: List<HoldingEntity>, txns: List<TransactionEntity>, loans: List<LoanEntity>): PortfolioSummary {
        val byHolding = txns.groupBy { it.holdingId }
        val today = LocalDate.now()
        val valuations = holdings.map { h -> value(h, byHolding[h.id] ?: emptyList(), today) }
        val loanOutstanding = loans.sumOf { l ->
            val paid = ChronoUnit.MONTHS.between(LocalDate.ofEpochDay(l.startEpochDay), today).toInt().coerceIn(0, l.tenureMonths)
            EmiCalculator.outstandingAfter(l.principal, l.ratePct, l.tenureMonths, paid)
        }
        val assets = valuations.filter { !it.holding.isLiability }.sumOf { it.value }
        val liabilities = valuations.filter { it.holding.isLiability }.sumOf { it.value } + loanOutstanding
        val byClass = valuations.filter { !it.holding.isLiability }.groupBy { it.assetClass }.mapValues { e -> e.value.sumOf { it.value } }
        val allocation = AllocationCalculator.allocation(byClass)
        // Portfolio XIRR over all unitised and balance-based flows + current value
        val flows = mutableListOf<CashFlow>()
        for (v in valuations.filter { !it.holding.isLiability }) {
            val hTx = byHolding[v.holding.id] ?: emptyList()
            for (t in hTx) {
                val sign = if (t.type == "BUY" || t.type == "CONTRIBUTION") -1.0 else 1.0
                flows += CashFlow(LocalDate.ofEpochDay(t.epochDay), sign * t.amount)
            }
        }
        if (assets > 0) flows += CashFlow(today, assets)
        val pxirr = if (flows.size >= 2) Xirr.compute(flows) else null
        val drag = valuations.filter { !it.holding.isLiability }.sumOf { (it.holding.terPct ?: 0.0) / 100.0 * it.value }
        return PortfolioSummary(valuations, assets, liabilities, assets - liabilities, allocation, pxirr, drag)
    }

    private fun value(h: HoldingEntity, txns: List<TransactionEntity>, today: LocalDate): HoldingValuation {
        val cls = runCatching { AssetClass.valueOf(h.assetClass) }.getOrDefault(AssetClass.OTHER)
        val buys = txns.filter { it.type == "BUY" || it.type == "CONTRIBUTION" }
        val sells = txns.filter { it.type == "SELL" || it.type == "WITHDRAWAL" }
        val units = if (h.isUnitised) buys.sumOf { it.units } - sells.sumOf { it.units } else 0.0
        val invested = buys.sumOf { it.amount } - sells.sumOf { it.amount }
        val value = when {
            h.isUnitised -> units * (h.latestPrice ?: 0.0)
            else -> h.manualValue ?: 0.0
        }.coerceAtLeast(0.0)
        val flows = txns.map { t ->
            val sign = if (t.type == "BUY" || t.type == "CONTRIBUTION") -1.0 else 1.0
            CashFlow(LocalDate.ofEpochDay(t.epochDay), sign * t.amount)
        } + if (value > 0) listOf(CashFlow(today, value)) else emptyList()
        val xirr = if (!h.isLiability && flows.size >= 2 && flows.any { it.amount < 0 }) Xirr.compute(flows) else null
        val asOf = if (h.isUnitised) h.priceAsOfEpochDay else h.valueAsOfEpochDay
        return HoldingValuation(h, units, invested, value, value - invested, xirr, asOf, cls)
    }

    /** Store (or refresh) this month's net-worth snapshot. */
    suspend fun snapshotNow() {
        val s = summaryNow()
        val byClass = s.allocation.associate { it.assetClass to it.value }
        holdingDao.upsertSnapshot(
            NetWorthSnapshotEntity(
                month = YearMonth.now().toString(),
                assets = s.totalAssets, liabilities = s.totalLiabilities,
                equity = byClass[AssetClass.EQUITY] ?: 0.0, debt = byClass[AssetClass.DEBT] ?: 0.0, cash = byClass[AssetClass.CASH] ?: 0.0,
                gold = byClass[AssetClass.GOLD] ?: 0.0, realEstate = byClass[AssetClass.REAL_ESTATE] ?: 0.0,
                retirement = byClass[AssetClass.RETIREMENT] ?: 0.0, other = byClass[AssetClass.OTHER] ?: 0.0,
            ),
        )
    }
}
