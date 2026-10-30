package com.biofield.investplanner.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biofield.investplanner.R
import com.biofield.investplanner.calc.DataValidity
import com.biofield.investplanner.calc.Money
import com.biofield.investplanner.calc.TermCoverSizer
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.ConventionTag
import com.biofield.investplanner.ui.common.DataExpiryBanner
import com.biofield.investplanner.ui.common.MoneyField
import com.biofield.investplanner.ui.common.DonutChart
import com.biofield.investplanner.ui.common.DonutSlice
import com.biofield.investplanner.ui.common.EmptyState
import com.biofield.investplanner.ui.common.GoalProgressBar
import com.biofield.investplanner.ui.common.InfoRow
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.assetColor
import com.biofield.investplanner.ui.common.rupees
import com.biofield.investplanner.ui.nav.CashFlow
import com.biofield.investplanner.ui.nav.GoalDetail
import com.biofield.investplanner.ui.nav.GoalEdit
import com.biofield.investplanner.ui.nav.HoldingEdit
import com.biofield.investplanner.ui.nav.Learn
import com.biofield.investplanner.ui.nav.LessonRoute
import com.biofield.investplanner.ui.nav.Portfolio
import com.biofield.investplanner.ui.nav.ReviewQueue
import com.biofield.investplanner.ui.nav.Settings
import com.biofield.investplanner.ui.nav.Tax

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(nav: AppNav, vm: HomeViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Scaffold(contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0.dp), topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.app_name)) },
            actions = {
                IconButton(onClick = { nav.to(Portfolio) }) { Icon(Icons.Default.AccountBalanceWallet, contentDescription = stringResource(R.string.portfolio_title)) }
                IconButton(onClick = { nav.to(Tax) }) { Icon(Icons.Default.ReceiptLong, contentDescription = stringResource(R.string.tax_title)) }
                IconButton(onClick = { nav.to(Settings) }) { Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings_title)) }
            },
        )
    }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (s.dataValidUntil != null && DataValidity.isExpired(s.dataValidUntil)) item(key = "expiry") { DataExpiryBanner(s.dataValidUntil) }
            // 1. Monthly surplus
            item(key = "surplus") {
                SectionCard(title = stringResource(R.string.home_surplus), trailing = {
                    IconButton(onClick = { nav.to(CashFlow) }) { Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit)) }
                }) {
                    if (s.cashFlow == null) {
                        Text(stringResource(R.string.home_surplus_empty), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { nav.to(CashFlow) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.home_enter_cashflow)) }
                    } else {
                        Text(rupees(s.surplus), style = MaterialTheme.typography.displaySmall)
                        Text(stringResource(R.string.home_savings_rate, Money.pct(s.savingsRatePct)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        InfoRow(stringResource(R.string.cf_take_home), rupees(s.cashFlow!!.takeHome))
                        InfoRow(stringResource(R.string.cf_fixed), rupees(s.cashFlow!!.fixedOutgoings))
                        InfoRow(stringResource(R.string.cf_variable), rupees(s.cashFlow!!.variableEstimate))
                        InfoRow(stringResource(R.string.cf_emis), rupees(s.emiTotal))
                    }
                }
            }
            // Emergency fund gauge
            item(key = "emergency") {
                val em = s.emergency
                SectionCard(title = stringResource(R.string.home_emergency_fund), onClick = { nav.to(CashFlow) }) {
                    if (em == null || em.target <= 0) Text(stringResource(R.string.home_emergency_empty), style = MaterialTheme.typography.bodyMedium)
                    else {
                        GoalProgressBar(em.percentFunded / 100.0, stringResource(R.string.home_emergency_progress, Money.pct(em.percentFunded, 0), "%.1f".format(em.monthsCovered), s.cashFlow?.emergencyMonths ?: 6))
                        InfoRow(stringResource(R.string.home_emergency_target), rupees(em.target))
                        ConventionTag()
                    }
                }
            }
            // Term cover sizing (TermCoverSizer; review v1.0.1 noted it had no screen)
            if (s.profile != null) item(key = "term_cover") { TermCoverCard(s, nav) }
            // 2. Goal progress
            item(key = "goals_header") { Text(stringResource(R.string.home_goal_progress), style = MaterialTheme.typography.titleMedium) }
            if (s.goals.isEmpty()) item(key = "goals_empty") {
                SectionCard { EmptyState(stringResource(R.string.goals_empty_title), stringResource(R.string.goals_empty_body), stringResource(R.string.goals_add)) { nav.to(GoalEdit()) } }
            }
            items(s.goals.size, key = { "goal_" + s.goals[it].goal.id }) { i ->
                val g = s.goals[i]
                SectionCard(title = g.goal.name, onClick = { nav.to(GoalDetail(g.goal.id)) }) {
                    GoalProgressBar(g.percentFundedNow / 100.0, stringResource(R.string.goal_percent_funded, Money.pct(g.percentFundedNow, 0)))
                    Text(stringResource(R.string.goal_monthly_met, Money.pct(g.percentOfMonthlyMet, 0), rupees(g.requiredMonthly)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // 3. Allocation + net worth
            item(key = "allocation") {
                val p = s.portfolio
                SectionCard(title = stringResource(R.string.home_allocation), onClick = { nav.to(Portfolio) }) {
                    if (p == null || p.allocation.isEmpty()) {
                        Text(stringResource(R.string.home_allocation_empty), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { nav.to(HoldingEdit()) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.portfolio_add_holding)) }
                    } else {
                        DonutChart(
                            slices = p.allocation.map { DonutSlice(it.assetClass.displayName, it.value, assetColor(it.assetClass)) },
                            centerText = rupees(p.netWorth, compact = true),
                            description = stringResource(R.string.home_allocation_desc, p.allocation.joinToString { "${it.assetClass.displayName} ${"%.0f".format(it.pct)}%" }),
                        )
                        InfoRow(stringResource(R.string.net_worth), rupees(p.netWorth), emphasis = true)
                        val ch = s.netWorthChangeSinceLastQuarter
                        Text(
                            if (ch == null) stringResource(R.string.home_networth_no_history) else stringResource(R.string.home_networth_change, (if (ch >= 0) "+" else "") + rupees(ch, compact = true)),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            // 4. Next useful action
            item(key = "next") { NextActionCard(s, nav) }
            // Learning progress chip + trust line
            item(key = "learn") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AssistChip(onClick = { nav.toTab(Learn) }, label = { Text(stringResource(R.string.home_learning_chip, s.lessonsCompleted, s.lessonsTotal)) }, modifier = Modifier.heightIn(min = 48.dp))
                    if (s.reviewsDue > 0) AssistChip(onClick = { nav.to(ReviewQueue) }, label = { Text(stringResource(R.string.home_reviews_due, s.reviewsDue)) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            item(key = "trust") {
                Column {
                    Text(stringResource(R.string.trust_line), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** 10–20× annual income convention, editable, with the "illustrative only" footer. Never a recommendation. */
@Composable
private fun TermCoverCard(s: HomeState, nav: AppNav) {
    val p = s.profile ?: return
    val defaultIncome = ((s.cashFlow?.takeHome ?: p.monthlyTakeHome) * 12).takeIf { it > 0 }?.let { "%.0f".format(it) } ?: ""
    var income by rememberSaveable(p.monthlyTakeHome) { mutableStateOf(defaultIncome) }
    val annual = income.replace(",", "").toDoubleOrNull() ?: 0.0
    val cover = TermCoverSizer.size(annual)
    SectionCard(title = stringResource(R.string.term_cover_title)) {
        Text(stringResource(R.string.term_cover_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MoneyField(stringResource(R.string.term_cover_income), income, { income = it }, modifier = Modifier.fillMaxWidth())
        if (annual > 0) {
            InfoRow(stringResource(R.string.term_cover_low), rupees(cover.low, compact = true))
            InfoRow(stringResource(R.string.term_cover_high), rupees(cover.high, compact = true), emphasis = true)
        }
        if (p.hasTermCover) Text(stringResource(R.string.term_cover_recorded), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.illustrative_only), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { nav.to(LessonRoute("L0M3L2")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.term_cover_lesson)) }
    }
}

@Composable
private fun NextActionCard(s: HomeState, nav: AppNav) {
    val a = s.nextAction
    val (title, body, action) = when (a.kind) {
        "ENTER_CASHFLOW" -> Triple(stringResource(R.string.na_cashflow_t), stringResource(R.string.na_cashflow_b), { nav.to(CashFlow) })
        "BUILD_EMERGENCY" -> Triple(stringResource(R.string.na_emergency_t), stringResource(R.string.na_emergency_b), { nav.to(GoalEdit(type = "EMERGENCY")) })
        "TERM_COVER" -> Triple(stringResource(R.string.na_cover_t), stringResource(R.string.na_cover_b), { nav.to(LessonRoute(a.lessonId ?: "L0M3L2")) })
        "CREATE_GOAL" -> Triple(stringResource(R.string.na_goal_t), stringResource(R.string.na_goal_b), { nav.to(GoalEdit()) })
        "TAX_SEASON" -> Triple(stringResource(R.string.na_tax_t), stringResource(R.string.na_tax_b), { nav.to(Tax) })
        "REVIEW_DUE" -> Triple(stringResource(R.string.na_review_t), stringResource(R.string.na_review_b), { nav.to(ReviewQueue) })
        "UNDERFUNDED_GOAL" -> Triple(stringResource(R.string.na_underfunded_t), stringResource(R.string.na_underfunded_b), { nav.toTab(com.biofield.investplanner.ui.nav.Goals) })
        "ADD_HOLDING" -> Triple(stringResource(R.string.na_holding_t), stringResource(R.string.na_holding_b), { nav.to(HoldingEdit()) })
        "START_LEARNING" -> Triple(stringResource(R.string.na_learn_t), stringResource(R.string.na_learn_b), { nav.to(LessonRoute(a.lessonId ?: "L0M1L1")) })
        else -> Triple(stringResource(R.string.na_continue_t), stringResource(R.string.na_continue_b), { nav.toTab(Learn) })
    }
    SectionCard(title = stringResource(R.string.home_next_action), onClick = action) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text(body, style = MaterialTheme.typography.bodyMedium)
        if (a.lessonId != null && a.kind != "TERM_COVER" && a.kind != "START_LEARNING") {
            TextButton(onClick = { nav.to(LessonRoute(a.lessonId)) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.na_read_lesson)) }
        }
    }
}
