package com.biofield.investplanner.ui.tax

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biofield.investplanner.calc.tax.AgeBand
import com.biofield.investplanner.calc.tax.RegimeComparison
import com.biofield.investplanner.calc.tax.RulePack
import com.biofield.investplanner.calc.tax.TaxEngine
import com.biofield.investplanner.calc.tax.TaxInput
import com.biofield.investplanner.data.bundled.BundledData
import com.biofield.investplanner.data.bundled.DataStamp
import com.biofield.investplanner.data.db.TaxDao
import com.biofield.investplanner.data.db.TaxProfileEntity
import com.biofield.investplanner.data.prefs.UserPrefs
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

val FISCAL_YEARS = listOf("2025-26", "2026-27")

data class TaxState(
    val fy: String = "2026-27",
    val pack: RulePack? = null,
    val stamp: DataStamp? = null,
    val profile: TaxProfileEntity? = null,
    val comparison: RegimeComparison? = null,
    val engine: TaxEngine? = null,
)

fun TaxProfileEntity.toInput(): TaxInput = TaxInput(
    ageBand = runCatching { AgeBand.valueOf(ageBand) }.getOrDefault(AgeBand.BELOW_60), isSalaried = isSalaried, grossSalary = grossSalary, basicDaAnnual = basicDaAnnual,
    hraReceivedAnnual = hraReceivedAnnual, rentPaidAnnual = rentPaidAnnual, livesInMetro = livesInMetro, otherIncome = otherIncome,
    deduction80C = deduction80C, deduction80CCD1B = deduction80CCD1B, deduction80DSelf = deduction80DSelf, selfOrSpouseSenior = selfOrSpouseSenior,
    deduction80DParents = deduction80DParents, parentsSenior = parentsSenior, homeLoanInterestSelfOccupied = homeLoanInterestSelfOccupied,
    homeLoanInterestLetOut = homeLoanInterestLetOut, employerNps80CCD2 = employerNps80CCD2, deduction80TTA = deduction80TTA,
    otherOldRegimeDeductions = otherOldRegimeDeductions, stcg111A = stcg111A, ltcg112A = ltcg112A, ltcgOther125 = ltcgOther125,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TaxViewModel @Inject constructor(
    private val taxDao: TaxDao,
    private val bundled: BundledData,
    private val prefs: UserPrefs,
) : ViewModel() {
    val fy = MutableStateFlow(TaxEngine.fiscalYearOf(LocalDate.now()).let { if (it in FISCAL_YEARS) it else FISCAL_YEARS.last() })
    private val packs = MutableStateFlow<Map<String, Pair<RulePack, DataStamp>>>(emptyMap())

    init {
        viewModelScope.launch {
            val m = FISCAL_YEARS.mapNotNull { y -> runCatching { y to (bundled.rulePack(y) to bundled.stamp("rulepacks/FY$y.json")) }.getOrNull() }.toMap()
            packs.value = m
            if (LocalDate.now().monthValue in 1..3) prefs.markTriggerSeen("TAX_SEASON")
        }
    }

    val state: StateFlow<TaxState> = combine(fy, packs, fy.flatMapLatest { taxDao.observe(it) }) { y, ps, profile ->
        val pk = ps[y]
        val engine = pk?.let { TaxEngine(it.first) }
        val comparison = if (engine != null && profile != null) withContext(Dispatchers.Default) { engine.compare(profile.toInput()) } else null
        TaxState(y, pk?.first, pk?.second, profile, comparison, engine)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaxState())

    fun setFy(y: String) { fy.value = y }
    fun save(p: TaxProfileEntity) { viewModelScope.launch { taxDao.upsert(p.copy(fiscalYear = fy.value, updatedAt = System.currentTimeMillis())) } }
    suspend fun current(): TaxProfileEntity = taxDao.get(fy.value) ?: TaxProfileEntity(fiscalYear = fy.value)
}
