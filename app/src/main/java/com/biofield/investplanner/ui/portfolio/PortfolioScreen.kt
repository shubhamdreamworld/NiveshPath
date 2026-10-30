package com.biofield.investplanner.ui.portfolio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biofield.investplanner.R
import com.biofield.investplanner.calc.Money
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.BarRows
import com.biofield.investplanner.ui.common.DisclaimerFooter
import com.biofield.investplanner.ui.common.DonutChart
import com.biofield.investplanner.ui.common.DonutSlice
import com.biofield.investplanner.ui.common.EmptyState
import com.biofield.investplanner.ui.common.InfoRow
import com.biofield.investplanner.ui.common.LazySubScreen
import com.biofield.investplanner.ui.common.LineChart
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.assetColor
import com.biofield.investplanner.ui.common.formatDate
import com.biofield.investplanner.ui.common.rupees
import com.biofield.investplanner.ui.nav.HoldingDetail
import com.biofield.investplanner.ui.nav.HoldingEdit
import com.biofield.investplanner.ui.nav.ImportCsv
import com.biofield.investplanner.ui.nav.LessonRoute
import com.biofield.investplanner.ui.theme.LocalFormat

@Composable
fun PortfolioScreen(nav: AppNav, vm: PortfolioViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val p = s.summary
    val fmt = LocalFormat.current
    LazySubScreen(
        title = stringResource(R.string.portfolio_title), nav = nav,
        actions = { IconButton(onClick = { nav.to(ImportCsv) }) { Icon(Icons.Default.FileUpload, contentDescription = stringResource(R.string.import_title)) } },
        floating = { ExtendedFloatingActionButton(onClick = { nav.to(HoldingEdit()) }, icon = { Icon(Icons.Default.Add, contentDescription = null) }, text = { Text(stringResource(R.string.portfolio_add_holding)) }) },
        footer = { DisclaimerFooter(extra = stringResource(R.string.portfolio_footer)) },
    ) {
        if (p == null || p.valuations.isEmpty()) {
            item(key = "empty") { EmptyState(stringResource(R.string.portfolio_empty_title), stringResource(R.string.portfolio_empty_body), stringResource(R.string.portfolio_add_holding)) { nav.to(HoldingEdit()) } }
            item(key = "import_hint") { SectionCard(title = stringResource(R.string.import_title), onClick = { nav.to(ImportCsv) }) { Text(stringResource(R.string.import_hint), style = MaterialTheme.typography.bodyMedium) } }
            return@LazySubScreen
        }
        item(key = "networth") {
            SectionCard(title = stringResource(R.string.net_worth)) {
                Text(rupees(p.netWorth), style = MaterialTheme.typography.displaySmall)
                InfoRow(stringResource(R.string.portfolio_assets), rupees(p.totalAssets))
                InfoRow(stringResource(R.string.portfolio_liabilities), rupees(p.totalLiabilities))
                InfoRow(stringResource(R.string.portfolio_xirr), p.portfolioXirr?.let { Money.pct(it * 100, 2) } ?: stringResource(R.string.not_enough_data))
                if (p.costDragAnnual > 0) InfoRow(stringResource(R.string.portfolio_cost_drag), rupees(p.costDragAnnual) + "/yr")
                if (s.snapshots.size >= 2) {
                    LineChart(series = listOf(s.snapshots.map { it.assets - it.liabilities }.toDoubleArray() to MaterialTheme.colorScheme.primary),
                        description = stringResource(R.string.portfolio_timeline_desc, s.snapshots.first().month, s.snapshots.last().month),
                        yLabel = { v -> if (fmt.hideBalances) "₹••" else Money.compact(v, fmt.indianGrouping) }, xLabels = s.snapshots.first().month to s.snapshots.last().month)
                } else Text(stringResource(R.string.portfolio_timeline_pending), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item(key = "allocation") {
            SectionCard(title = stringResource(R.string.home_allocation)) {
                DonutChart(p.allocation.map { DonutSlice(it.assetClass.displayName, it.value, assetColor(it.assetClass)) }, description = stringResource(R.string.home_allocation_desc, p.allocation.joinToString { "${it.assetClass.displayName} ${"%.0f".format(it.pct)}%" }))
            }
        }
        item(key = "drift") {
            SectionCard(title = stringResource(R.string.portfolio_drift_title)) {
                Text(stringResource(R.string.portfolio_drift_intro, s.riskBand), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                BarRows(
                    rows = s.drift.map { Triple("${it.assetClass.displayName}: ${"%.0f".format(it.currentPct)}% vs ${"%.0f".format(it.targetPct)}%", it.driftPp, if (it.driftPp >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary) },
                    valueLabel = { v -> (if (v >= 0) "+" else "") + "%.0f pp".format(v) },
                    description = stringResource(R.string.portfolio_drift_desc, "%.0f".format(com.biofield.investplanner.calc.AllocationCalculator.maxDrift(s.drift))),
                )
                Text(stringResource(R.string.portfolio_drift_education), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { nav.to(LessonRoute("L3M3L1")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.portfolio_drift_lesson)) }
            }
        }
        val groups = p.valuations.groupBy { it.assetClass }
        groups.forEach { (cls, list) ->
            item(key = "hdr_$cls") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.biofield.investplanner.ui.common.ColorDot(assetColor(cls)); Text("  " + cls.displayName, style = MaterialTheme.typography.titleMedium)
                    Text("  " + rupees(list.sumOf { it.value }, compact = true), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(list.size, key = { "h_" + list[it].holding.id }) { i ->
                val v = list[i]
                SectionCard(onClick = { nav.to(HoldingDetail(v.holding.id)) }) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(v.holding.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                            Text(
                                if (v.holding.isUnitised) stringResource(R.string.holding_units_line, "%.3f".format(v.units), rupees(v.holding.latestPrice ?: 0.0, decimals = 2), formatDate(v.asOfEpochDay))
                                else stringResource(R.string.holding_value_asof, formatDate(v.asOfEpochDay)),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text((if (v.holding.isLiability) "-" else "") + rupees(v.value), style = MaterialTheme.typography.titleSmall)
                            if (!v.holding.isLiability && v.invested > 0) Text(stringResource(R.string.holding_xirr_line, v.xirr?.let { Money.pct(it * 100, 1) } ?: "—"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item(key = "spacer") { androidx.compose.foundation.layout.Spacer(Modifier.heightIn(min = 72.dp)) }
    }
}
