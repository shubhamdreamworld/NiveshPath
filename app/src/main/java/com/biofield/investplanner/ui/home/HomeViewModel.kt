package com.biofield.investplanner.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biofield.investplanner.calc.Assumptions
import com.biofield.investplanner.calc.CashFlowCalculator
import com.biofield.investplanner.calc.EmergencyFundSizer
import com.biofield.investplanner.calc.EmiCalculator
import com.biofield.investplanner.calc.GoalMath
import com.biofield.investplanner.calc.Inflation
import com.biofield.investplanner.calc.Scenario
import com.biofield.investplanner.calc.SipCalculator
import com.biofield.investplanner.data.bundled.BundledData
import com.biofield.investplanner.data.db.CashFlowDao
import com.biofield.investplanner.data.db.CashFlowEntity
import com.biofield.investplanner.data.db.ContributionEntity
import com.biofield.investplanner.data.db.GoalDao
import com.biofield.investplanner.data.db.GoalEntity
import com.biofield.investplanner.data.db.LearnDao
import com.biofield.investplanner.data.db.LoanDao
import com.biofield.investplanner.data.db.LoanEntity
import com.biofield.investplanner.data.db.NetWorthSnapshotEntity
import com.biofield.investplanner.data.db.ProfileDao
import com.biofield.investplanner.data.db.ProfileEntity
import com.biofield.investplanner.data.db.TaxDao
import com.biofield.investplanner.data.prefs.UserPrefs
import com.biofield.investplanner.data.repo.PortfolioRepository
import com.biofield.investplanner.data.repo.PortfolioSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** "Next useful action" card, chosen by rules in priority order (no urgency, one card). */
data class NextAction(val kind: String, val lessonId: String? = null)

data class GoalCard(val goal: GoalEntity, val contributed: Double, val percentFundedNow: Double, val requiredMonthly: Double, val percentOfMonthlyMet: Double)

data class HomeState(
    val profile: ProfileEntity? = null,
    val cashFlow: CashFlowEntity? = null,
    val loans: List<LoanEntity> = emptyList(),
    val emiTotal: Double = 0.0,
    val surplus: Double = 0.0,
    val savingsRatePct: Double = 0.0,
    val emergency: EmergencyFundSizer.Result? = null,
    val goals: List<GoalCard> = emptyList(),
    val portfolio: PortfolioSummary? = null,
    val netWorthChangeSinceLastQuarter: Double? = null,
    val lessonsCompleted: Int = 0,
    val lessonsTotal: Int = 0,
    val reviewsDue: Int = 0,
    val nextAction: NextAction = NextAction("START_LEARNING", "L0M1L1"),
    val loaded: Boolean = false,
    /** manifest.json `validUntil` for the data-expiry banner. */
    val dataValidUntil: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    profileDao: ProfileDao,
    private val cashFlowDao: CashFlowDao,
    loanDao: LoanDao,
    goalDao: GoalDao,
    learnDao: LearnDao,
    taxDao: TaxDao,
    private val portfolioRepo: PortfolioRepository,
    private val prefs: UserPrefs,
    private val bundled: BundledData,
    holdingDaoForSnapshots: com.biofield.investplanner.data.db.HoldingDao,
) : ViewModel() {

    private val core = combine(profileDao.observe(), cashFlowDao.observe(), loanDao.observeAll(), goalDao.observeAll(), portfolioRepo.observeSummary()) { p, c, loans, goals, port ->
        Core(p, c, loans, goals, port)
    }
    private data class Core(val p: ProfileEntity?, val c: CashFlowEntity?, val loans: List<LoanEntity>, val goals: List<GoalEntity>, val port: PortfolioSummary)

    private val learn = combine(learnDao.observeProgress(), learnDao.observeDueReviews(System.currentTimeMillis()), holdingDaoForSnapshots.observeSnapshots(), prefs.settings) { prog, due, snaps, settings ->
        LearnPart(prog.count { it.status == "COMPLETED" }, due.size, snaps, settings.assumptions, settings.seenTriggers)
    }
    private data class LearnPart(val completed: Int, val due: Int, val snaps: List<NetWorthSnapshotEntity>, val assumptions: Assumptions, val seenTriggers: Set<String>)

    val state: StateFlow<HomeState> = combine(core, learn, goalDao.observeAllContributions()) { c, l, contribs ->
        build(c, l, contribs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    private var lessonsTotal = 0
    private var hasTaxProfile = false
    private var dataValidUntil: String? = null

    init {
        viewModelScope.launch {
            lessonsTotal = runCatching { bundled.allLessons().size }.getOrDefault(0)
            dataValidUntil = runCatching { bundled.manifest().validUntil }.getOrNull()
            hasTaxProfile = runCatching { taxDao.all().isNotEmpty() }.getOrDefault(false)
            // Monthly net-worth snapshot (one per calendar month, refreshed on open).
            runCatching { portfolioRepo.snapshotNow(); prefs.setLastSnapshotMonth(YearMonth.now().toString()) }
        }
    }

    private fun build(c: Core, l: LearnPart, contribs: List<ContributionEntity>): HomeState {
        val today = LocalDate.now()
        val emiTotal = c.loans.sumOf { it.emi }
        val cf = c.c
        val cfRes = CashFlowCalculator.compute(cf?.takeHome ?: c.p?.monthlyTakeHome ?: 0.0, cf?.fixedOutgoings ?: 0.0, cf?.variableEstimate ?: 0.0, emiTotal)
        val emergency = cf?.let { EmergencyFundSizer.size(if (it.essentialExpenses > 0) it.essentialExpenses else it.fixedOutgoings + emiTotal, it.emergencyFundBalance, it.emergencyMonths) }
        val goals = c.goals.filter { it.status != "ACHIEVED" }.map { g ->
            val contributed = contribs.filter { it.goalId == g.id }.sumOf { it.amount } + g.existingSavings
            val years = (g.targetEpochDay - today.toEpochDay()) / 365.25
            val months = maxOf(1, Math.round(years * 12).toInt())
            val inflated = Inflation.inflate(g.targetAmountToday, g.inflationPct, maxOf(0.0, years))
            // Same assumption set as the Goals tab and goal detail, so "% of required monthly met" agrees across screens.
            val ret = GoalMath.blendedReturnPct(g.equityShare, l.assumptions, Scenario.BASE)
            val required = SipCalculator.requiredMonthly(inflated, ret, months, contributed, stepUpPct = g.stepUpPct)
            val met = if (required <= 0) 100.0 else (g.plannedMonthly / required * 100.0).coerceIn(0.0, 999.0)
            GoalCard(g, contributed, GoalMath.percentFundedNow(contributed, g.targetAmountToday), required, met)
        }
        val quarterAgo = YearMonth.now().minusMonths(3).toString()
        val past = l.snaps.lastOrNull { it.month <= quarterAgo }
        val change = past?.let { c.port.netWorth - (it.assets - it.liabilities) }
        val next = chooseNext(c, emergency, goals, l)
        fireTeachableMoments(c, emergency, emiTotal, cfRes.takeHome, l.seenTriggers)
        return HomeState(c.p, cf, c.loans, emiTotal, cfRes.surplus, cfRes.savingsRatePct, emergency, goals, c.port, change, l.completed, lessonsTotal, l.due, next, loaded = true, dataValidUntil = dataValidUntil)
    }

    private fun chooseNext(c: Core, em: EmergencyFundSizer.Result?, goals: List<GoalCard>, l: LearnPart): NextAction {
        val month = LocalDate.now().monthValue
        return when {
            c.c == null -> NextAction("ENTER_CASHFLOW")
            em != null && em.percentFunded < 100 && goals.none { it.goal.type == "EMERGENCY" } -> NextAction("BUILD_EMERGENCY", "L0M2L3")
            c.p?.hasTermCover == false && (c.p.dependants > 0) -> NextAction("TERM_COVER", "L0M3L2")
            goals.isEmpty() -> NextAction("CREATE_GOAL", "L0M1L1")
            month in 1..3 && !hasTaxProfile -> NextAction("TAX_SEASON")
            l.due > 0 -> NextAction("REVIEW_DUE")
            goals.any { it.percentOfMonthlyMet < 50 } -> NextAction("UNDERFUNDED_GOAL")
            c.port.valuations.isEmpty() -> NextAction("ADD_HOLDING", "L0M2L2")
            else -> NextAction("CONTINUE_LEARNING")
        }
    }

    /**
     * Teachable-moment tags the curriculum references but that no single user action fires; derived from Home state and
     * written once each. The 40% EMI-to-take-home line is a labelled convention used only to surface a lesson.
     */
    private fun fireTeachableMoments(c: Core, em: EmergencyFundSizer.Result?, emiTotal: Double, takeHome: Double, seen: Set<String>) {
        val tags = buildList {
            if (c.c != null && em != null && em.percentFunded < 100) add("NO_EMERGENCY_FUND")
            if (c.p?.hasTermCover == false && c.p.dependants > 0) add("NO_TERM_COVER")
            if (takeHome > 0 && emiTotal / takeHome > 0.4) add("HIGH_EMI")
        }.filter { it !in seen }
        if (tags.isNotEmpty()) viewModelScope.launch { tags.forEach { prefs.markTriggerSeen(it) } }
    }

    fun saveCashFlow(e: CashFlowEntity) { viewModelScope.launch { cashFlowDao.upsert(e.copy(id = 1, updatedAt = System.currentTimeMillis())) } }
}
