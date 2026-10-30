package com.biofield.investplanner.ui.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.DataStamp
import com.biofield.investplanner.ui.common.DisclaimerFooter
import com.biofield.investplanner.ui.common.InfoRow
import com.biofield.investplanner.ui.common.LazySubScreen
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.SubScreen
import com.biofield.investplanner.ui.nav.LessonRoute

@Composable
fun ScreenerScreen(nav: AppNav, vm: ExploreViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    var group by rememberSaveable { mutableStateOf("ALL") }
    var risk by rememberSaveable { mutableStateOf("ALL") }
    var style by rememberSaveable { mutableStateOf("ALL") }
    var tax by rememberSaveable { mutableStateOf("ALL") }
    var maxHorizon by rememberSaveable { mutableStateOf(99) }
    var showChecklist by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.markScreenerUsed() }
    LazySubScreen(title = stringResource(R.string.screener_title), nav = nav, footer = { DisclaimerFooter(extra = stringResource(R.string.screener_footer)) }) {
        if (s.levels.isNotEmpty() && !s.unlocked("SCREENER")) { item { ToolGate("SCREENER", s, vm, nav) {} }; return@LazySubScreen }
        val c = d.categories
        if (c == null) { item { Text(stringResource(R.string.loading)) }; return@LazySubScreen }
        item(key = "intro") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.screener_intro), style = MaterialTheme.typography.bodyMedium)
                DataStamp(c.asOf, d.categoriesStamp?.stale ?: false, source = c.sourceName)
                Text(c.capBands, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item(key = "filters") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterRow(stringResource(R.string.screener_asset_class), listOf("ALL", "EQUITY", "DEBT", "HYBRID", "SOLUTION", "OTHER"), group) { group = it }
                FilterRow(stringResource(R.string.screener_risk), listOf("ALL", "LOW", "LOW_TO_MODERATE", "MODERATE", "MODERATELY_HIGH", "HIGH", "VERY_HIGH"), risk) { risk = it }
                FilterRow(stringResource(R.string.screener_style), listOf("ALL", "PASSIVE", "ACTIVE"), style) { style = it }
                FilterRow(stringResource(R.string.screener_tax), listOf("ALL", "EQUITY", "DEBT_POST_2023", "AS_UNDERLYING", "NOT_IN_BUNDLED_DATA"), tax) { tax = it }
                FilterRow(stringResource(R.string.screener_horizon), listOf("99", "0", "1", "3", "5", "7"), maxHorizon.toString(), labelOf = { if (it == "99") stringResource(R.string.any) else "≤ $it yr" }) { maxHorizon = it.toInt() }
            }
        }
        val list = c.categories.filter { (group == "ALL" || it.group == group) && (risk == "ALL" || it.indicativeRisk == risk) && (style == "ALL" || it.style == style) && (tax == "ALL" || it.taxTreatment == tax) && it.minHorizonYears <= maxHorizon }.sortedBy { it.name }
        item(key = "count") {
            val none = group == "ALL" && risk == "ALL" && style == "ALL" && tax == "ALL" && maxHorizon == 99
            Text(if (none) stringResource(R.string.screener_no_filters, list.size) else stringResource(R.string.screener_matching, list.size), style = MaterialTheme.typography.titleSmall)
        }
        items(list.size, key = { list[it].id }) { i ->
            val x = list[i]
            SectionCard(title = x.name, trailing = { Text(x.group.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium) }) {
                Text(x.definition, style = MaterialTheme.typography.bodySmall)
                InfoRow(stringResource(R.string.screener_indicative_risk), x.indicativeRisk.lowercase().replace('_', ' '))
                InfoRow(stringResource(R.string.screener_style), x.style.lowercase().replaceFirstChar { it.uppercase() })
                InfoRow(stringResource(R.string.screener_min_horizon), if (x.minHorizonYears == 0) stringResource(R.string.any) else "${x.minHorizonYears}+ yr")
                InfoRow(stringResource(R.string.screener_tax), taxLabel(x.taxTreatment))
                if (x.lockInMonths > 0) InfoRow(stringResource(R.string.instr_lock_in), "${x.lockInMonths} ${stringResource(R.string.months)}")
                InfoRow(stringResource(R.string.screener_ter_band), stringResource(R.string.not_in_bundled_data_sid))
                InfoRow(stringResource(R.string.screener_a1), stringResource(R.string.not_available_offline))
                Text(stringResource(R.string.screener_why_appears, listOfNotNull(group.takeIf { it != "ALL" }, risk.takeIf { it != "ALL" }, style.takeIf { it != "ALL" }, tax.takeIf { it != "ALL" }, maxHorizon.takeIf { it != 99 }?.let { "≤$it yr" }).joinToString().ifBlank { stringResource(R.string.none) }, c.asOf), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item(key = "checklist") {
            SectionCard(title = stringResource(R.string.screener_pick_title), trailing = { TextButton(onClick = { showChecklist = !showChecklist }) { Text(if (showChecklist) stringResource(R.string.hide) else stringResource(R.string.show)) } }) {
                if (showChecklist) c.pickChecklist.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                Text(c.terNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(c.riskOMeterNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { nav.to(LessonRoute("L2M1L2")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.screener_lesson)) }
            }
        }
    }
}

@Composable
private fun taxLabel(code: String): String = when (code) {
    "EQUITY" -> stringResource(R.string.taxtreat_equity)
    "DEBT_POST_2023" -> stringResource(R.string.taxtreat_debt)
    "AS_UNDERLYING" -> stringResource(R.string.taxtreat_underlying)
    else -> stringResource(R.string.not_in_bundled_data)
}

@Composable
private fun FilterRow(label: String, options: List<String>, selected: String, labelOf: @Composable (String) -> String = { it.lowercase().replace('_', ' ').replaceFirstChar { c -> c.uppercase() } }, onSelect: (String) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o -> FilterChip(selected = selected == o, onClick = { onSelect(o) }, label = { Text(labelOf(o)) }, modifier = Modifier.heightIn(min = 40.dp)) }
    }
}

@Composable
fun ChecklistScreen(nav: AppNav, vm: ExploreViewModel = hiltViewModel()) {
    val d by vm.data.collectAsStateWithLifecycle()
    val state by vm.checklist.collectAsStateWithLifecycle()
    SubScreen(title = stringResource(R.string.checklist_title), nav = nav, footer = { DisclaimerFooter() }) {
        val c = d.checklists
        if (c == null) { Text(stringResource(R.string.loading)); return@SubScreen }
        Text(stringResource(R.string.checklist_intro), style = MaterialTheme.typography.bodyMedium)
        d.checklistsStamp?.let { DataStamp(it.asOf, it.stale) }
        val total = c.preInvestment.sumOf { it.items.size }
        val done = c.preInvestment.sumOf { g -> g.items.count { state[it.id] == true } }
        Text(stringResource(R.string.checklist_progress, done, total), style = MaterialTheme.typography.titleSmall)
        c.preInvestment.forEach { g ->
            SectionCard(title = g.group) {
                g.items.forEach { item ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = state[item.id] == true, onCheckedChange = { vm.setChecklist(item.id, it) })
                        Column(Modifier.weight(1f)) {
                            Text(item.text, style = MaterialTheme.typography.bodyMedium)
                            Text(item.sourceUrl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        TextButton(onClick = { nav.to(LessonRoute("L2M2L3")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.checklist_lesson)) }
    }
}

@Composable
fun ScamCheckScreen(nav: AppNav, vm: ExploreViewModel = hiltViewModel()) {
    val d by vm.data.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }
    SubScreen(title = stringResource(R.string.scam_title), nav = nav, footer = { DisclaimerFooter() }) {
        val c = d.checklists
        if (c == null) { Text(stringResource(R.string.loading)); return@SubScreen }
        Text(stringResource(R.string.scam_intro), style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(stringResource(R.string.scam_paste)) }, minLines = 4, modifier = Modifier.fillMaxWidth())
        val hits = if (text.isBlank()) emptyList() else c.scamSignals.filter { sig -> sig.pattern.split('|').any { p -> text.contains(p.trim(), ignoreCase = true) } }
        if (text.isNotBlank()) {
            SectionCard(title = if (hits.isEmpty()) stringResource(R.string.scam_no_hits) else stringResource(R.string.scam_hits, hits.size)) {
                if (hits.isEmpty()) Text(stringResource(R.string.scam_no_hits_body), style = MaterialTheme.typography.bodySmall)
                hits.forEach { h ->
                    Text("⚠ ${h.label}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
                    Text(h.why, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        SectionCard(title = stringResource(R.string.scam_signals_title)) { c.scamSignals.forEach { Text("• ${it.label}: ${it.why}", style = MaterialTheme.typography.bodySmall) } }
        SectionCard(title = stringResource(R.string.scam_lookup_title)) { c.registrationLookup.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) } }
        Text(stringResource(R.string.scam_offline_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { nav.to(LessonRoute("L0M3L2")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.scam_lesson)) }
    }
}
