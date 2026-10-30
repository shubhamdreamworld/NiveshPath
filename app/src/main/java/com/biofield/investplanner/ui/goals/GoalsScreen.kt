package com.biofield.investplanner.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biofield.investplanner.R
import com.biofield.investplanner.calc.GoalMath
import com.biofield.investplanner.calc.Inflation
import com.biofield.investplanner.calc.Money
import com.biofield.investplanner.calc.Scenario
import com.biofield.investplanner.calc.SipCalculator
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.EmptyState
import com.biofield.investplanner.ui.common.GoalProgressBar
import com.biofield.investplanner.ui.common.LazySubScreen
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.formatDate
import com.biofield.investplanner.ui.common.rupees
import com.biofield.investplanner.ui.nav.GoalDetail
import com.biofield.investplanner.ui.nav.GoalEdit
import java.time.LocalDate

@Composable
fun goalTypeLabel(type: String): String = when (type) {
    "EMERGENCY" -> stringResource(R.string.goal_type_emergency)
    "EDUCATION" -> stringResource(R.string.goal_type_education)
    "HOME" -> stringResource(R.string.goal_type_home)
    "RETIREMENT" -> stringResource(R.string.goal_type_retirement)
    "TRAVEL" -> stringResource(R.string.goal_type_travel)
    else -> stringResource(R.string.goal_type_custom)
}

@Composable
fun GoalsScreen(nav: AppNav, vm: GoalsViewModel = hiltViewModel()) {
    val goals by vm.goals.collectAsStateWithLifecycle()
    val contribs by vm.contributions.collectAsStateWithLifecycle()
    val a by vm.assumptions.collectAsStateWithLifecycle()
    val active = goals.count { it.status == "ACTIVE" }
    LazySubScreen(
        title = stringResource(R.string.tab_goals), nav = null,
        floating = {
            ExtendedFloatingActionButton(onClick = { nav.to(GoalEdit()) }, icon = { Icon(Icons.Default.Add, contentDescription = null) }, text = { Text(stringResource(R.string.goals_add)) })
        },
    ) {
        if (goals.isEmpty()) item(key = "empty") { EmptyState(stringResource(R.string.goals_empty_title), stringResource(R.string.goals_empty_body), stringResource(R.string.goals_add)) { nav.to(GoalEdit()) } }
        else item(key = "count") {
            Text(stringResource(R.string.goals_active_count, active, MAX_ACTIVE_GOALS), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(goals.size, key = { goals[it].id }) { i ->
            val g = goals[i]
            val today = LocalDate.now().toEpochDay()
            val years = maxOf(0.1, (g.targetEpochDay - today) / 365.25)
            val contributed = contribs.filter { it.goalId == g.id }.sumOf { it.amount } + g.existingSavings
            val inflated = Inflation.inflate(g.targetAmountToday, g.inflationPct, years)
            val req = SipCalculator.requiredMonthly(inflated, GoalMath.blendedReturnPct(g.equityShare, a, Scenario.BASE), maxOf(1, Math.round(years * 12).toInt()), contributed, stepUpPct = g.stepUpPct)
            val funded = GoalMath.percentFundedNow(contributed, g.targetAmountToday)
            SectionCard(title = g.name, onClick = { nav.to(GoalDetail(g.id)) }, trailing = {
                Text(goalTypeLabel(g.type) + if (g.status != "ACTIVE") " · ${g.status.lowercase()}" else "", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }) {
                GoalProgressBar(funded / 100.0, stringResource(R.string.goal_percent_funded, Money.pct(funded, 0)))
                Text(stringResource(R.string.goal_target_line, rupees(g.targetAmountToday, compact = true), formatDate(g.targetEpochDay), rupees(inflated, compact = true)), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.goal_required_vs_planned, rupees(req), rupees(g.plannedMonthly)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (g.status == "ACTIVE") TextButton(onClick = { vm.setStatus(g, "PAUSED") }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.goal_pause)) }
                    else if (g.status == "PAUSED") TextButton(onClick = { vm.setStatus(g, "ACTIVE") }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.goal_resume)) }
                }
            }
        }
    }
}
