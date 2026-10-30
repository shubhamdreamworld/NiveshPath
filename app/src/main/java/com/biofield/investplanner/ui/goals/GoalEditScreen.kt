package com.biofield.investplanner.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biofield.investplanner.R
import com.biofield.investplanner.calc.Inflation
import com.biofield.investplanner.calc.Money
import com.biofield.investplanner.calc.Retirement
import com.biofield.investplanner.data.db.GoalEntity
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.ConventionTag
import com.biofield.investplanner.ui.common.InfoRow
import com.biofield.investplanner.ui.common.LabeledSlider
import com.biofield.investplanner.ui.common.MoneyField
import com.biofield.investplanner.ui.common.NumberField
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.SubScreen
import com.biofield.investplanner.ui.common.rupees
import com.biofield.investplanner.ui.nav.GoalDetail
import java.time.LocalDate

@Composable
fun GoalEditScreen(nav: AppNav, goalId: Long, initialType: String, vm: GoalEditViewModel = hiltViewModel()) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val a by vm.assumptions.collectAsStateWithLifecycle()
    var type by rememberSaveable { mutableStateOf(initialType) }
    var name by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("") }
    var years by rememberSaveable { mutableStateOf("10") }
    var inflation by rememberSaveable { mutableStateOf(a.inflationPct.toFloat()) }
    var existing by rememberSaveable { mutableStateOf("") }
    var monthly by rememberSaveable { mutableStateOf("") }
    var stepUp by rememberSaveable { mutableStateOf(0f) }
    var equity by rememberSaveable { mutableStateOf(-1f) }
    var expenses by rememberSaveable { mutableStateOf("") }
    var swr by rememberSaveable { mutableStateOf(3.25f) }
    var retireAge by rememberSaveable { mutableStateOf("60") }
    var loaded by rememberSaveable { mutableStateOf(false) }
    var limitHit by rememberSaveable { mutableStateOf(false) }
    val defaultNames = mapOf("EMERGENCY" to stringResource(R.string.goal_type_emergency), "EDUCATION" to stringResource(R.string.goal_type_education), "HOME" to stringResource(R.string.goal_type_home), "RETIREMENT" to stringResource(R.string.goal_type_retirement), "TRAVEL" to stringResource(R.string.goal_type_travel), "CUSTOM" to stringResource(R.string.goal_type_custom))

    LaunchedEffect(goalId, a) {
        if (loaded) return@LaunchedEffect
        if (goalId != 0L) {
            vm.load(goalId)?.let { g ->
                type = g.type; name = g.name; target = Money.roundRupee(g.targetAmountToday).toString()
                years = "%.1f".format((g.targetEpochDay - LocalDate.now().toEpochDay()) / 365.25).trimEnd('0').trimEnd('.')
                inflation = g.inflationPct.toFloat(); existing = Money.roundRupee(g.existingSavings).toString(); monthly = Money.roundRupee(g.plannedMonthly).toString()
                stepUp = g.stepUpPct.toFloat(); equity = (g.equityShare * 100).toFloat(); expenses = Money.roundRupee(g.monthlyExpensesToday).toString(); swr = g.swrPct.toFloat()
                // Restore the retirement age from the saved target date so editing does not silently move the goal to age 60.
                val yearsLeft = Math.round((g.targetEpochDay - LocalDate.now().toEpochDay()) / 365.25).toInt()
                if (g.type == "RETIREMENT") retireAge = ((vm.profile.value?.age ?: 30) + yearsLeft).toString()
            }
        } else {
            inflation = when (type) { "EDUCATION" -> maxOf(a.inflationPct.toFloat(), 8f); else -> a.inflationPct.toFloat() }
        }
        loaded = true
    }
    val yrs = years.toDoubleOrNull()?.coerceIn(0.1, 60.0) ?: 10.0
    val band = profile?.riskBand ?: 3
    val eqShare = if (equity < 0) defaultEquityShare(yrs, band) else equity / 100.0
    val isRetirement = type == "RETIREMENT"
    val retireYears = if (isRetirement) maxOf(0.5, ((retireAge.toIntOrNull() ?: 60) - (profile?.age ?: 30)).toDouble()) else yrs
    val retirementCorpusToday = if (isRetirement) Retirement.corpusForSwr((expenses.toDoubleOrNull() ?: 0.0) * 12, swr.toDouble()) else 0.0
    val effectiveTarget = if (isRetirement) retirementCorpusToday else (target.toDoubleOrNull() ?: 0.0)
    val effectiveYears = if (isRetirement) retireYears else yrs

    SubScreen(title = stringResource(if (goalId == 0L) R.string.goal_new else R.string.goal_edit), nav = nav) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("EMERGENCY", "EDUCATION", "HOME", "RETIREMENT", "TRAVEL", "CUSTOM").forEach { t ->
                FilterChip(selected = type == t, onClick = { type = t; if (t == "EDUCATION" && inflation < 8f) inflation = 8f }, label = { Text(defaultNames[t] ?: t) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.goal_name)) }, placeholder = { Text(defaultNames[type] ?: "") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (isRetirement) {
            SectionCard(title = stringResource(R.string.goal_retirement_inputs)) {
                MoneyField(stringResource(R.string.goal_monthly_expenses_today), expenses, { expenses = it })
                NumberField(stringResource(R.string.goal_retire_age), retireAge, { retireAge = it }, decimal = false, supporting = stringResource(R.string.goal_current_age, profile?.age ?: 30))
                LabeledSlider(stringResource(R.string.a_swr), swr, { swr = it }, 2.5f..4.5f, steps = 7, valueText = Money.pct(swr.toDouble(), 2))
                InfoRow(stringResource(R.string.goal_corpus_multiple), "%.0f×".format(Retirement.corpusMultiple(swr.toDouble())))
                InfoRow(stringResource(R.string.goal_corpus_today), rupees(retirementCorpusToday, compact = true))
                InfoRow(stringResource(R.string.goal_corpus_at_retirement), rupees(Inflation.inflate(retirementCorpusToday, inflation.toDouble(), retireYears), compact = true))
                Text(stringResource(R.string.goal_swr_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            MoneyField(stringResource(R.string.goal_target_today), target, { target = it }, supporting = stringResource(R.string.goal_target_today_hint))
            NumberField(stringResource(R.string.goal_years), years, { years = it }, suffix = stringResource(R.string.years))
        }
        SectionCard(title = stringResource(R.string.goal_assumptions_section)) {
            LabeledSlider(stringResource(R.string.a_inflation), inflation, { inflation = it }, 2f..12f, steps = 19, valueText = Money.pct(inflation.toDouble(), 1))
            Text(stringResource(R.string.goal_inflation_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LabeledSlider(stringResource(R.string.goal_equity_share), if (equity < 0) (eqShare * 100).toFloat() else equity, { equity = it }, 0f..90f, steps = 17, valueText = "${(eqShare * 100).toInt()}%")
            Text(stringResource(R.string.goal_equity_hint, band), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ConventionTag()
        }
        SectionCard(title = stringResource(R.string.goal_savings_section)) {
            MoneyField(stringResource(R.string.goal_existing), existing, { existing = it })
            MoneyField(stringResource(R.string.goal_planned_monthly), monthly, { monthly = it })
            LabeledSlider(stringResource(R.string.a_step_up), stepUp, { stepUp = it }, 0f..20f, steps = 19, valueText = Money.pct(stepUp.toDouble(), 0))
        }
        if (effectiveTarget > 0) {
            val inflated = Inflation.inflate(effectiveTarget, inflation.toDouble(), effectiveYears)
            SectionCard(title = stringResource(R.string.goal_preview)) {
                InfoRow(stringResource(R.string.goal_inflated_target), rupees(inflated, compact = true))
                Text(stringResource(R.string.goal_preview_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (limitHit) Text(stringResource(R.string.goal_limit_hit, MAX_ACTIVE_GOALS), color = MaterialTheme.colorScheme.error)
        Button(
            onClick = {
                val g = GoalEntity(
                    id = goalId, type = type, name = name.ifBlank { defaultNames[type] ?: type },
                    targetAmountToday = effectiveTarget, targetEpochDay = LocalDate.now().plusDays(Math.round(effectiveYears * 365.25)).toEpochDay(),
                    inflationPct = inflation.toDouble(), existingSavings = existing.toDoubleOrNull() ?: 0.0, plannedMonthly = monthly.toDoubleOrNull() ?: 0.0,
                    stepUpPct = stepUp.toDouble(), equityShare = eqShare, monthlyExpensesToday = expenses.toDoubleOrNull() ?: 0.0, swrPct = swr.toDouble(),
                )
                vm.save(g) { id ->
                    nav.back()
                    if (goalId == 0L) nav.to(GoalDetail(id))
                }
            },
            enabled = effectiveTarget > 0 && !(goalId == 0L && limitHit),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text(stringResource(R.string.save)) }
        LaunchedEffect(Unit) { if (goalId == 0L) limitHit = vm.activeCount() >= MAX_ACTIVE_GOALS }
    }
}
