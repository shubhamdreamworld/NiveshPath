package com.biofield.investplanner.ui.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.biofield.investplanner.R
import com.biofield.investplanner.calc.CashFlowCalculator
import com.biofield.investplanner.calc.EmergencyFundSizer
import com.biofield.investplanner.calc.EmiCalculator
import com.biofield.investplanner.calc.Money
import com.biofield.investplanner.data.db.CashFlowDao
import com.biofield.investplanner.data.db.CashFlowEntity
import com.biofield.investplanner.data.db.LoanDao
import com.biofield.investplanner.data.db.LoanEntity
import com.biofield.investplanner.data.db.ProfileDao
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.ConventionTag
import com.biofield.investplanner.ui.common.InfoRow
import com.biofield.investplanner.ui.common.LabeledSlider
import com.biofield.investplanner.ui.common.MoneyField
import com.biofield.investplanner.ui.common.NumberField
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.SubScreen
import com.biofield.investplanner.ui.common.rupees
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class CashFlowViewModel @Inject constructor(
    private val cashFlowDao: CashFlowDao,
    private val loanDao: LoanDao,
    profileDao: ProfileDao,
) : ViewModel() {
    val cashFlow = cashFlowDao.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val loans = loanDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val profile = profileDao.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun save(e: CashFlowEntity) { viewModelScope.launch { cashFlowDao.upsert(e.copy(id = 1, updatedAt = System.currentTimeMillis())) } }
    fun addLoan(name: String, type: String, principal: Double, rate: Double, months: Int, selfOccupied: Boolean) {
        viewModelScope.launch {
            loanDao.upsert(LoanEntity(name = name, type = type, principal = principal, ratePct = rate, tenureMonths = months, startEpochDay = LocalDate.now().toEpochDay(), emi = EmiCalculator.emi(principal, rate, months), isSelfOccupiedHome = selfOccupied))
        }
    }
    fun deleteLoan(l: LoanEntity) { viewModelScope.launch { loanDao.delete(l) } }
}

@Composable
fun CashFlowScreen(nav: AppNav, vm: CashFlowViewModel = hiltViewModel()) {
    val cf by vm.cashFlow.collectAsStateWithLifecycle()
    val loans by vm.loans.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    var takeHome by rememberSaveable { mutableStateOf("") }
    var fixed by rememberSaveable { mutableStateOf("") }
    var variable by rememberSaveable { mutableStateOf("") }
    var essential by rememberSaveable { mutableStateOf("") }
    var efBalance by rememberSaveable { mutableStateOf("") }
    var efMonths by rememberSaveable { mutableStateOf(6f) }
    var loaded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(cf, profile) {
        if (!loaded && (cf != null || profile != null)) {
            loaded = true
            val c = cf
            takeHome = (c?.takeHome ?: profile?.monthlyTakeHome ?: 0.0).takeIf { it > 0 }?.let { Money.roundRupee(it).toString() } ?: ""
            fixed = c?.fixedOutgoings?.takeIf { it > 0 }?.let { Money.roundRupee(it).toString() } ?: ""
            variable = c?.variableEstimate?.takeIf { it > 0 }?.let { Money.roundRupee(it).toString() } ?: ""
            essential = c?.essentialExpenses?.takeIf { it > 0 }?.let { Money.roundRupee(it).toString() } ?: ""
            efBalance = c?.emergencyFundBalance?.takeIf { it > 0 }?.let { Money.roundRupee(it).toString() } ?: ""
            efMonths = (c?.emergencyMonths ?: 6).toFloat()
        }
    }
    val emiTotal = loans.sumOf { it.emi }
    val res = CashFlowCalculator.compute(takeHome.toDoubleOrNull() ?: 0.0, fixed.toDoubleOrNull() ?: 0.0, variable.toDoubleOrNull() ?: 0.0, emiTotal)
    val essentialVal = essential.toDoubleOrNull() ?: ((fixed.toDoubleOrNull() ?: 0.0) + emiTotal)
    val ef = EmergencyFundSizer.size(essentialVal, efBalance.toDoubleOrNull() ?: 0.0, efMonths.toInt())

    var showLoan by rememberSaveable { mutableStateOf(false) }
    var lName by rememberSaveable { mutableStateOf("") }
    var lType by rememberSaveable { mutableStateOf("HOME") }
    var lPrincipal by rememberSaveable { mutableStateOf("") }
    var lRate by rememberSaveable { mutableStateOf("") }
    var lMonths by rememberSaveable { mutableStateOf("") }

    SubScreen(title = stringResource(R.string.cashflow_title), nav = nav) {
        SectionCard(title = stringResource(R.string.cf_income_outgoings)) {
            MoneyField(stringResource(R.string.cf_take_home), takeHome, { takeHome = it })
            MoneyField(stringResource(R.string.cf_fixed), fixed, { fixed = it }, supporting = stringResource(R.string.cf_fixed_hint))
            MoneyField(stringResource(R.string.cf_variable), variable, { variable = it }, supporting = stringResource(R.string.cf_variable_hint))
            InfoRow(stringResource(R.string.cf_emis), rupees(emiTotal))
            InfoRow(stringResource(R.string.home_surplus), rupees(res.surplus), emphasis = true)
            Text(stringResource(R.string.home_savings_rate, Money.pct(res.savingsRatePct)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SectionCard(title = stringResource(R.string.home_emergency_fund)) {
            MoneyField(stringResource(R.string.cf_essential), essential, { essential = it }, supporting = stringResource(R.string.cf_essential_hint))
            MoneyField(stringResource(R.string.cf_ef_balance), efBalance, { efBalance = it })
            LabeledSlider(stringResource(R.string.cf_ef_months), efMonths, { efMonths = it }, 3f..12f, steps = 8, valueText = "${efMonths.toInt()}")
            InfoRow(stringResource(R.string.home_emergency_target), rupees(ef.target))
            Text(stringResource(R.string.cf_ef_range, rupees(ef.targetLow, compact = true), rupees(ef.targetHigh, compact = true)), style = MaterialTheme.typography.bodySmall)
            ConventionTag(stringResource(R.string.cf_ef_convention))
        }
        SectionCard(title = stringResource(R.string.cf_loans), trailing = { TextButton(onClick = { showLoan = !showLoan }) { Text(stringResource(R.string.add)) } }) {
            if (loans.isEmpty()) Text(stringResource(R.string.cf_no_loans), style = MaterialTheme.typography.bodyMedium)
            loans.forEach { l ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${l.name} · ${Money.pct(l.ratePct)} · ${l.tenureMonths} m", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.cf_emi_value, rupees(l.emi)), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { vm.deleteLoan(l) }) { Text(stringResource(R.string.remove)) }
                }
            }
            if (showLoan) {
                androidx.compose.material3.OutlinedTextField(value = lName, onValueChange = { lName = it }, label = { Text(stringResource(R.string.cf_loan_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("HOME", "CAR", "PERSONAL", "EDUCATION", "CARD").forEach { t ->
                        androidx.compose.material3.FilterChip(selected = lType == t, onClick = { lType = t }, label = { Text(t.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }
                MoneyField(stringResource(R.string.cf_loan_principal), lPrincipal, { lPrincipal = it })
                NumberField(stringResource(R.string.cf_loan_rate), lRate, { lRate = it }, suffix = "%")
                NumberField(stringResource(R.string.cf_loan_tenure), lMonths, { lMonths = it }, suffix = stringResource(R.string.months), decimal = false)
                val p = lPrincipal.toDoubleOrNull() ?: 0.0; val r = lRate.toDoubleOrNull() ?: 0.0; val m = lMonths.toIntOrNull() ?: 0
                if (p > 0 && m > 0) InfoRow(stringResource(R.string.cf_emi), rupees(EmiCalculator.emi(p, r, m)))
                Button(onClick = { if (p > 0 && m > 0) { vm.addLoan(lName.ifBlank { lType }, lType, p, r, m, lType == "HOME"); showLoan = false; lName = ""; lPrincipal = ""; lRate = ""; lMonths = "" } }, enabled = p > 0 && m > 0, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.cf_add_loan)) }
            }
        }
        Button(
            onClick = {
                vm.save(CashFlowEntity(takeHome = takeHome.toDoubleOrNull() ?: 0.0, fixedOutgoings = fixed.toDoubleOrNull() ?: 0.0, variableEstimate = variable.toDoubleOrNull() ?: 0.0, essentialExpenses = essential.toDoubleOrNull() ?: 0.0, emergencyFundBalance = efBalance.toDoubleOrNull() ?: 0.0, emergencyMonths = efMonths.toInt()))
                nav.back()
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text(stringResource(R.string.save)) }
    }
}
