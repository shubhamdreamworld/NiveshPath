package com.biofield.investplanner.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.biofield.investplanner.calc.EpfProjection
import com.biofield.investplanner.calc.Inflation
import com.biofield.investplanner.calc.Money
import com.biofield.investplanner.calc.Scenario
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.AssumptionsChip
import com.biofield.investplanner.ui.common.DisclaimerFooter
import com.biofield.investplanner.ui.common.FanChart
import com.biofield.investplanner.ui.common.GoalProgressBar
import com.biofield.investplanner.ui.common.InfoRow
import com.biofield.investplanner.ui.common.LabeledSlider
import com.biofield.investplanner.ui.common.LineChart
import com.biofield.investplanner.ui.common.MoneyField
import com.biofield.investplanner.ui.common.NumberField
import com.biofield.investplanner.ui.common.NominalRealToggle
import com.biofield.investplanner.ui.common.ScenarioChips
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.SubScreen
import com.biofield.investplanner.ui.common.formatDate
import com.biofield.investplanner.ui.common.rupees
import com.biofield.investplanner.ui.nav.Assumptions
import com.biofield.investplanner.ui.nav.GoalEdit
import com.biofield.investplanner.ui.nav.LessonRoute
import com.biofield.investplanner.ui.theme.LocalFormat
import java.time.LocalDate

@Composable
fun GoalDetailScreen(nav: AppNav, goalId: Long, vm: GoalDetailViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val g = s.goal
    var real by rememberSaveable { mutableStateOf(false) }
    var scenario by rememberSaveable { mutableStateOf(Scenario.BASE) }
    var showWhatIf by rememberSaveable { mutableStateOf(false) }
    var wMonthly by rememberSaveable { mutableStateOf(-1f) }
    var wStep by rememberSaveable { mutableStateOf(-1f) }
    var wYears by rememberSaveable { mutableStateOf(-1f) }
    var contribAmount by rememberSaveable { mutableStateOf("") }
    var contribNote by rememberSaveable { mutableStateOf("") }
    val fmt = LocalFormat.current

    SubScreen(
        title = g?.name ?: stringResource(R.string.goal_detail),
        nav = nav,
        actions = { if (g != null) IconButton(onClick = { nav.to(GoalEdit(goalId)) }) { Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit)) } },
        footer = { DisclaimerFooter(extra = stringResource(R.string.illustrative_only)) },
    ) {
        if (g == null) { Text(stringResource(R.string.loading)); return@SubScreen }
        val plan = s.plans[scenario]
        val years = s.years
        fun disp(v: Double, yrs: Double = years): Double = if (real) Inflation.deflate(v, g.inflationPct, yrs) else v
        val compactLabel: (Double) -> String = { v -> if (fmt.hideBalances) "₹••" else Money.compact(v, fmt.indianGrouping) }

        SectionCard(title = goalTypeLabel(g.type)) {
            GoalProgressBar(com.biofield.investplanner.calc.GoalMath.percentFundedNow(s.contributed, g.targetAmountToday) / 100.0, stringResource(R.string.goal_percent_funded, Money.pct(com.biofield.investplanner.calc.GoalMath.percentFundedNow(s.contributed, g.targetAmountToday), 0)))
            InfoRow(stringResource(R.string.goal_target_today), rupees(g.targetAmountToday))
            InfoRow(stringResource(R.string.goal_target_date), formatDate(g.targetEpochDay) + " (" + "%.1f".format(years) + " " + stringResource(R.string.years) + ")")
            InfoRow(stringResource(R.string.goal_inflated_target), rupees(s.inflatedTarget) + " @ " + Money.pct(g.inflationPct))
            InfoRow(stringResource(R.string.goal_saved_so_far), rupees(s.contributed))
            if (plan != null) {
                InfoRow(stringResource(R.string.goal_required_monthly), rupees(plan.requiredMonthly), emphasis = true)
                InfoRow(stringResource(R.string.goal_planned_monthly), rupees(s.whatIfMonthly ?: g.plannedMonthly))
                if (g.stepUpPct > 0 || (s.whatIfStepUp ?: 0.0) > 0) InfoRow(stringResource(R.string.a_step_up), Money.pct(s.whatIfStepUp ?: g.stepUpPct, 0))
            }
            TextButton(onClick = { nav.to(LessonRoute(if (g.type == "RETIREMENT") "L4M2L3" else if (g.type == "EMERGENCY") "L0M2L3" else "L0M1L1")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.goal_related_lesson)) }
        }

        // Scenario band chart
        SectionCard(title = stringResource(R.string.goal_projection)) {
            NominalRealToggle(real, { real = it })
            ScenarioChips(scenario, { scenario = it })
            val cons = s.plans[Scenario.CONSERVATIVE]; val base = s.plans[Scenario.BASE]; val opt = s.plans[Scenario.OPTIMISTIC]
            if (cons != null && base != null && opt != null) {
                fun yearly(arr: DoubleArray): DoubleArray {
                    val n = arr.size / 12
                    return if (n < 1) DoubleArray(1) { disp(arr.lastOrNull() ?: 0.0) } else DoubleArray(n) { y -> disp(arr[(y + 1) * 12 - 1], (y + 1).toDouble()) }
                }
                val target = if (real) g.targetAmountToday else s.inflatedTarget
                LineChart(
                    series = listOf(yearly(cons.series) to MaterialTheme.colorScheme.outline, yearly(base.series) to MaterialTheme.colorScheme.primary, yearly(opt.series) to MaterialTheme.colorScheme.secondary),
                    target = target,
                    description = stringResource(R.string.goal_chart_desc, compactLabel(disp(cons.projectedWithCurrentPlan)), compactLabel(disp(base.projectedWithCurrentPlan)), compactLabel(disp(opt.projectedWithCurrentPlan)), compactLabel(target)),
                    yLabel = compactLabel,
                    xLabels = stringResource(R.string.today) to "%.0f ".format(years) + stringResource(R.string.years),
                )
                InfoRow(stringResource(R.string.scenario_conservative) + " (" + Money.pct(cons.expectedReturnPct) + ")", rupees(disp(cons.projectedWithCurrentPlan), compact = true))
                InfoRow(stringResource(R.string.scenario_base) + " (" + Money.pct(base.expectedReturnPct) + ")", rupees(disp(base.projectedWithCurrentPlan), compact = true))
                InfoRow(stringResource(R.string.scenario_optimistic) + " (" + Money.pct(opt.expectedReturnPct) + ")", rupees(disp(opt.projectedWithCurrentPlan), compact = true))
                Text(stringResource(R.string.goal_funded_at_target, Money.pct(base.percentFunded, 0)), style = MaterialTheme.typography.bodyMedium)
            }
            AssumptionsChip(s.assumptions, extraRows = listOf(stringResource(R.string.goal_equity_share) to "${(g.equityShare * 100).toInt()}%", stringResource(R.string.a_inflation) + " (" + stringResource(R.string.goal_this_goal) + ")" to Money.pct(g.inflationPct)), onEdit = { nav.to(Assumptions) })
        }

        // Monte Carlo fan chart
        SectionCard(title = stringResource(R.string.goal_fan_title)) {
            val fan = s.fan
            if (fan == null || s.computing) { Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { CircularProgressIndicator(Modifier.heightIn(max = 24.dp)); Text(stringResource(R.string.goal_simulating)) } }
            else {
                fun d(arr: DoubleArray) = DoubleArray(arr.size) { y -> disp(arr[y], (y + 1).toDouble()) }
                val target = if (real) g.targetAmountToday else s.inflatedTarget
                FanChart(d(fan.p10), d(fan.p25), d(fan.p50), d(fan.p75), d(fan.p90), target = target,
                    description = stringResource(R.string.goal_fan_desc, compactLabel(disp(fan.p10.last())), compactLabel(disp(fan.p50.last())), compactLabel(disp(fan.p90.last()))), yLabel = compactLabel)
                Text(stringResource(R.string.goal_fan_sentence, compactLabel(disp(fan.p10.last())), compactLabel(disp(fan.p90.last()))), style = MaterialTheme.typography.bodyMedium)
                val reached = fan.finalValues.count { it >= s.inflatedTarget } * 100.0 / fan.paths
                Text(stringResource(R.string.goal_fan_reached, "%.0f".format(reached)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.goal_fan_params, fan.paths, fan.seed, Money.pct(s.assumptions.equityPct), "18%", Money.pct(s.assumptions.lockedDebtPct, 2), "3%"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (g.type == "RETIREMENT") {
            SectionCard(title = stringResource(R.string.goal_swr_title)) {
                val needed = vm.retirementCorpusNeeded(g, years)
                InfoRow(stringResource(R.string.goal_corpus_at_retirement), rupees(disp(needed), compact = true))
                InfoRow(stringResource(R.string.goal_corpus_multiple), "%.0f× (SWR %s)".format(com.biofield.investplanner.calc.Retirement.corpusMultiple(g.swrPct), Money.pct(g.swrPct, 2)))
                if (s.swr.isEmpty()) Text(stringResource(R.string.goal_simulating), style = MaterialTheme.typography.bodySmall)
                s.swr.forEach { r -> InfoRow(stringResource(R.string.goal_swr_row, Money.pct(r.swrPct, 1)), stringResource(R.string.goal_swr_survival, Money.pct(r.survivalPct, 1))) }
                Text(stringResource(R.string.goal_swr_explainer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.goal_buckets), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { nav.to(LessonRoute("L4M2L3")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.goal_swr_lesson)) }
            }
            EpfCard(s, years, needed = vm.retirementCorpusNeeded(g, years), display = ::disp)
        }

        // What-if
        SectionCard(title = stringResource(R.string.goal_what_if), trailing = { TextButton(onClick = { showWhatIf = !showWhatIf }) { Text(if (showWhatIf) stringResource(R.string.hide) else stringResource(R.string.show)) } }) {
            if (showWhatIf) {
                val m = if (wMonthly < 0) g.plannedMonthly.toFloat() else wMonthly
                val st = if (wStep < 0) g.stepUpPct.toFloat() else wStep
                val y = if (wYears < 0) years.toFloat() else wYears
                val maxMonthly = maxOf(1000f, (g.plannedMonthly * 3).toFloat(), (plan?.requiredMonthly?.toFloat() ?: 0f) * 1.5f)
                LabeledSlider(stringResource(R.string.goal_planned_monthly), m, { wMonthly = it; vm.setWhatIf(it.toDouble(), st.toDouble(), y.toDouble()) }, 0f..maxMonthly, valueText = rupees(m.toDouble()))
                LabeledSlider(stringResource(R.string.a_step_up), st, { wStep = it; vm.setWhatIf(m.toDouble(), it.toDouble(), y.toDouble()) }, 0f..20f, steps = 19, valueText = Money.pct(st.toDouble(), 0))
                LabeledSlider(stringResource(R.string.goal_years), y, { wYears = it; vm.setWhatIf(m.toDouble(), st.toDouble(), it.toDouble()) }, 1f..40f, steps = 38, valueText = "%.0f".format(y))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.applyWhatIf(); wMonthly = -1f; wStep = -1f; wYears = -1f }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.goal_apply_what_if)) }
                    TextButton(onClick = { vm.setWhatIf(null, null, null); wMonthly = -1f; wStep = -1f; wYears = -1f }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.reset)) }
                }
            } else Text(stringResource(R.string.goal_what_if_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Contributions
        SectionCard(title = stringResource(R.string.goal_contributions)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MoneyField(stringResource(R.string.amount), contribAmount, { contribAmount = it }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = contribNote, onValueChange = { contribNote = it }, label = { Text(stringResource(R.string.note)) }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Button(onClick = { contribAmount.toDoubleOrNull()?.takeIf { it > 0 }?.let { vm.addContribution(it, LocalDate.now(), contribNote); contribAmount = ""; contribNote = "" } }, enabled = (contribAmount.toDoubleOrNull() ?: 0.0) > 0, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.goal_log_contribution)) }
            if (s.contributions.isEmpty()) Text(stringResource(R.string.goal_no_contributions), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            s.contributions.take(12).forEach { c ->
                Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(formatDate(c.epochDay) + if (c.note.isNotBlank()) " · ${c.note}" else "", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text(rupees(c.amount), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { vm.deleteContribution(c) }) { Text(stringResource(R.string.remove)) }
                }
            }
        }
    }
}

/** EpfProjection (EPFO running-balance method) seeded from the profile; every input editable, nothing stored. */
@Composable
private fun EpfCard(s: GoalDetailState, years: Double, needed: Double, display: (Double, Double) -> Double) {
    var basic by rememberSaveable(s.basicDaMonthly) { mutableStateOf(if (s.basicDaMonthly > 0) "%.0f".format(s.basicDaMonthly) else "") }
    var opening by rememberSaveable { mutableStateOf("") }
    var rate by rememberSaveable { mutableStateOf("8.25") }
    var growth by rememberSaveable { mutableStateOf("5") }
    val yrs = years.toInt().coerceIn(1, 60)
    SectionCard(title = stringResource(R.string.epf_title)) {
        Text(stringResource(R.string.epf_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MoneyField(stringResource(R.string.epf_basic_da), basic, { basic = it }, modifier = Modifier.fillMaxWidth())
        MoneyField(stringResource(R.string.epf_opening), opening, { opening = it }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(stringResource(R.string.epf_rate), rate, { rate = it }, modifier = Modifier.weight(1f), suffix = "%", supporting = stringResource(R.string.epf_rate_note))
            NumberField(stringResource(R.string.epf_growth), growth, { growth = it }, modifier = Modifier.weight(1f), suffix = "%")
        }
        val b = basic.replace(",", "").toDoubleOrNull() ?: 0.0
        if (b > 0) {
            val rows = EpfProjection.project(
                EpfProjection.Input(
                    openingBalance = opening.replace(",", "").toDoubleOrNull() ?: 0.0, monthlyBasicDa = b, years = yrs,
                    ratePct = rate.toDoubleOrNull()?.coerceIn(0.0, 20.0) ?: 8.25, annualSalaryGrowthPct = growth.toDoubleOrNull()?.coerceIn(0.0, 30.0) ?: 0.0, rateProvisional = true,
                ),
            )
            val closing = rows.lastOrNull()?.closing ?: 0.0
            InfoRow(stringResource(R.string.epf_years), yrs.toString())
            InfoRow(stringResource(R.string.epf_contributions), rupees(rows.sumOf { it.contributions }, compact = true))
            InfoRow(stringResource(R.string.epf_interest), rupees(rows.sumOf { it.interest }, compact = true))
            InfoRow(stringResource(R.string.epf_closing), rupees(display(closing, years), compact = true), emphasis = true)
            if (needed > 0) Text(stringResource(R.string.epf_of_corpus, Money.pct((closing / needed * 100.0).coerceIn(0.0, 999.0), 0)), style = MaterialTheme.typography.bodySmall)
        }
        Text(stringResource(R.string.illustrative_only), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
