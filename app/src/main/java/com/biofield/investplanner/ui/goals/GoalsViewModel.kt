package com.biofield.investplanner.ui.goals

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biofield.investplanner.calc.Assumptions
import com.biofield.investplanner.calc.ContributionTiming
import com.biofield.investplanner.calc.FanChart
import com.biofield.investplanner.calc.GoalMath
import com.biofield.investplanner.calc.GoalPlan
import com.biofield.investplanner.calc.Inflation
import com.biofield.investplanner.calc.McAssumptions
import com.biofield.investplanner.calc.MonteCarlo
import com.biofield.investplanner.calc.Retirement
import com.biofield.investplanner.calc.Scenario
import com.biofield.investplanner.calc.SwrResult
import com.biofield.investplanner.data.db.ContributionEntity
import com.biofield.investplanner.data.db.GoalDao
import com.biofield.investplanner.data.db.GoalEntity
import com.biofield.investplanner.data.db.ProfileDao
import com.biofield.investplanner.data.prefs.UserPrefs
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

const val MAX_ACTIVE_GOALS = 5

/** Default equity share by horizon and risk band (rule pack convention; editable per goal). */
fun defaultEquityShare(years: Double, band: Int): Double {
    val base = when {
        years < 3 -> 0.0
        years < 7 -> 0.25
        years < 15 -> 0.45
        else -> 0.60
    }
    val adj = (band - 3) * 0.08
    return (base + adj).coerceIn(0.0, 0.85)
}

@HiltViewModel
class GoalsViewModel @Inject constructor(private val goalDao: GoalDao, prefs: UserPrefs, profileDao: ProfileDao) : ViewModel() {
    val goals: StateFlow<List<GoalEntity>> = goalDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val contributions = goalDao.observeAllContributions().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val assumptions = prefs.settings.map { it.assumptions }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Assumptions())
    val profile = profileDao.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setStatus(g: GoalEntity, status: String) { viewModelScope.launch { goalDao.upsert(g.copy(status = status)) } }
    fun delete(g: GoalEntity) { viewModelScope.launch { goalDao.deleteContributions(g.id); goalDao.delete(g) } }
}

@HiltViewModel
class GoalEditViewModel @Inject constructor(private val goalDao: GoalDao, profileDao: ProfileDao, private val prefs: UserPrefs) : ViewModel() {
    val profile = profileDao.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val assumptions = prefs.settings.map { it.assumptions }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Assumptions())
    suspend fun load(id: Long): GoalEntity? = goalDao.get(id)
    suspend fun activeCount(): Int = goalDao.activeCount()
    fun save(g: GoalEntity, onSaved: (Long) -> Unit) {
        viewModelScope.launch {
            val id = goalDao.upsert(g)
            if (g.id == 0L) { prefs.markTriggerSeen("FIRST_GOAL_CREATED"); if (g.type == "RETIREMENT") prefs.markTriggerSeen("RETIREMENT_GOAL_CREATED") }
            onSaved(if (g.id == 0L) id else g.id)
        }
    }
}

data class GoalDetailState(
    val goal: GoalEntity? = null,
    val contributions: List<ContributionEntity> = emptyList(),
    val contributed: Double = 0.0,
    val years: Double = 0.0,
    val plans: Map<Scenario, GoalPlan> = emptyMap(),
    val inflatedTarget: Double = 0.0,
    val fan: FanChart? = null,
    val swr: List<SwrResult> = emptyList(),
    val assumptions: Assumptions = Assumptions(),
    val whatIfMonthly: Double? = null,
    val whatIfStepUp: Double? = null,
    val whatIfYears: Double? = null,
    val computing: Boolean = false,
    /** From the household profile; seeds the EPF projection card on retirement goals. */
    val basicDaMonthly: Double = 0.0,
)

@OptIn(FlowPreview::class)
@HiltViewModel
class GoalDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val goalDao: GoalDao,
    private val prefs: UserPrefs,
    profileDao: ProfileDao,
) : ViewModel() {
    private val goalId: Long = savedStateHandle.get<Long>("goalId") ?: 0L
    private val whatIf = MutableStateFlow(Triple<Double?, Double?, Double?>(null, null, null))
    private val fanState = MutableStateFlow<FanChart?>(null)
    private val swrState = MutableStateFlow<List<SwrResult>>(emptyList())
    private val computing = MutableStateFlow(false)

    private val base = combine(goalDao.observe(goalId), goalDao.observeContributions(goalId), prefs.settings, whatIf) { g, c, s, w ->
        if (g == null) return@combine GoalDetailState()
        val today = LocalDate.now()
        val years = w.third ?: maxOf(0.1, (g.targetEpochDay - today.toEpochDay()) / 365.25)
        val contributed = c.sumOf { it.amount } + g.existingSavings
        val monthly = w.first ?: g.plannedMonthly
        val stepUp = w.second ?: g.stepUpPct
        val plans = Scenario.entries.associateWith { sc ->
            GoalMath.plan(g.targetAmountToday, years, g.inflationPct, contributed, monthly, GoalMath.blendedReturnPct(g.equityShare, s.assumptions, sc), stepUp, sc, ContributionTiming.START_OF_MONTH)
        }
        GoalDetailState(g, c, contributed, years, plans, Inflation.inflate(g.targetAmountToday, g.inflationPct, years), null, emptyList(), s.assumptions, w.first, w.second, w.third)
    }

    val state: StateFlow<GoalDetailState> = combine(base, fanState, swrState, computing, profileDao.observe()) { b, fan, swr, comp, p -> b.copy(fan = fan, swr = swr, computing = comp, basicDaMonthly = p?.basicDaMonthly ?: 0.0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalDetailState())

    init {
        viewModelScope.launch { base.debounce(250).collect { runSimulation(it) } }
    }

    private var simJob: kotlinx.coroutines.Job? = null
    private fun runSimulation(st: GoalDetailState) {
        val g = st.goal ?: return
        simJob?.cancel()
        simJob = viewModelScope.launch {
            computing.value = true
            val a = st.assumptions
            val mc = McAssumptions(equityMeanPct = a.equityPct, equityVolPct = 18.0, debtMeanPct = a.lockedDebtPct, debtVolPct = 3.0, correlation = -0.2, equityWeight = g.equityShare)
            val years = maxOf(1, Math.round(st.years).toInt())
            val monthly = st.whatIfMonthly ?: g.plannedMonthly
            val stepUp = st.whatIfStepUp ?: g.stepUpPct
            val seed = g.id * 7919 + 17
            val result = withContext(Dispatchers.Default) { MonteCarlo.accumulate(st.contributed, monthly, stepUp, years, mc, paths = 10_000, seed = seed) }
            fanState.value = result
            if (g.type == "RETIREMENT") {
                val corpus = result.p50.last()
                val swrs = withContext(Dispatchers.Default) {
                    listOf(3.0, 3.5, 4.0).map { MonteCarlo.swrSurvival(corpus, it, g.inflationPct, 30, mc.copy(equityWeight = 0.5), paths = 10_000, seed = seed + 1) }
                }
                swrState.value = swrs
            }
            computing.value = false
        }
    }

    fun setWhatIf(monthly: Double?, stepUp: Double?, years: Double?) { whatIf.value = Triple(monthly, stepUp, years) }
    fun applyWhatIf() {
        val st = state.value; val g = st.goal ?: return
        viewModelScope.launch {
            val newTarget = st.whatIfYears?.let { LocalDate.now().plusDays(Math.round(it * 365.25)).toEpochDay() } ?: g.targetEpochDay
            goalDao.upsert(g.copy(plannedMonthly = st.whatIfMonthly ?: g.plannedMonthly, stepUpPct = st.whatIfStepUp ?: g.stepUpPct, targetEpochDay = newTarget))
            whatIf.value = Triple(null, null, null)
        }
    }
    fun addContribution(amount: Double, date: LocalDate, note: String) {
        viewModelScope.launch { goalDao.insertContribution(ContributionEntity(goalId = goalId, amount = amount, epochDay = date.toEpochDay(), note = note)); prefs.markTriggerSeen("FIRST_SIP_LOGGED") }
    }
    fun deleteContribution(c: ContributionEntity) { viewModelScope.launch { goalDao.deleteContribution(c) } }
    fun retirementCorpusNeeded(g: GoalEntity, years: Double): Double =
        Retirement.corpusForSwr(Retirement.expensesAtRetirement(g.monthlyExpensesToday, g.inflationPct, years), g.swrPct)
}
