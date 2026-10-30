package com.biofield.investplanner.ui.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import com.biofield.investplanner.calc.Money
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.BarRows
import com.biofield.investplanner.ui.common.ConventionTag
import com.biofield.investplanner.ui.common.DataExpiryBanner
import com.biofield.investplanner.ui.common.DataStamp
import com.biofield.investplanner.ui.common.DisclaimerFooter
import com.biofield.investplanner.ui.common.InfoRow
import com.biofield.investplanner.ui.common.LazySubScreen
import com.biofield.investplanner.ui.common.LockedHint
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.SubScreen
import com.biofield.investplanner.ui.common.formatIsoDate
import com.biofield.investplanner.ui.learn.toolName
import com.biofield.investplanner.ui.nav.Checklist
import com.biofield.investplanner.ui.nav.Instruments
import com.biofield.investplanner.ui.nav.LessonRoute
import com.biofield.investplanner.ui.nav.MarketContext
import com.biofield.investplanner.ui.nav.ScamCheck
import com.biofield.investplanner.ui.nav.Screener
import com.biofield.investplanner.ui.nav.Templates

/** Soft tool gate: one-screen summary + acknowledgement; logged as a skipped gate. */
@Composable
fun ToolGate(tool: String, s: ExploreState, vm: ExploreViewModel, nav: AppNav, content: @Composable () -> Unit) {
    if (s.levels.isEmpty() || s.unlocked(tool)) { content(); return }
    val level = s.toolLevel(tool) ?: 0
    var ack by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard(title = stringResource(R.string.gate_title, toolName(tool))) {
            LockedHint(stringResource(R.string.gate_body, level))
            Text(stringResource(R.string.gate_summary), style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) { Checkbox(checked = ack, onCheckedChange = { ack = it }); Text(stringResource(R.string.gate_ack)) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.skipToolGate(tool) }, enabled = ack, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.gate_continue)) }
                TextButton(onClick = { nav.toTab(com.biofield.investplanner.ui.nav.Learn) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.gate_go_learn)) }
            }
        }
    }
}

@Composable
fun ExploreScreen(nav: AppNav, vm: ExploreViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    LazySubScreen(title = stringResource(R.string.tab_explore), nav = null, footer = { DisclaimerFooter() }) {
        item(key = "intro") {
            Text(stringResource(R.string.explore_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val tiles = listOf(
            Triple(R.string.market_title, R.string.market_sub, MarketContext to "EXPLORE"),
            Triple(R.string.templates_title, R.string.templates_sub, Templates to "TEMPLATES"),
            Triple(R.string.instruments_title, R.string.instruments_sub, Instruments to "EXPLORE"),
            Triple(R.string.screener_title, R.string.screener_sub, Screener to "SCREENER"),
            Triple(R.string.checklist_title, R.string.checklist_sub, Checklist to ""),
            Triple(R.string.scam_title, R.string.scam_sub, ScamCheck to ""),
        )
        items(tiles.size, key = { tiles[it].first }) { i ->
            val (t, sub, pair) = tiles[i]
            val (route, tool) = pair
            val locked = tool.isNotEmpty() && s.levels.isNotEmpty() && !s.unlocked(tool)
            SectionCard(title = stringResource(t), onClick = { nav.to(route) }, trailing = { if (locked) Icon(Icons.Outlined.Lock, contentDescription = stringResource(R.string.locked), tint = MaterialTheme.colorScheme.onSurfaceVariant) }) {
                Text(stringResource(sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item(key = "expiry") { DataExpiryBanner(d.validUntil) }
        item(key = "stamp") { d.marketStamp?.let { DataStamp(it.asOf, it.stale) } }
    }
}

@Composable
fun MarketContextScreen(nav: AppNav, vm: ExploreViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    SubScreen(title = stringResource(R.string.market_title), nav = nav, footer = { DisclaimerFooter(extra = stringResource(R.string.context_not_signal)) }) {
        ToolGate("EXPLORE", s, vm, nav) {
            val m = d.market
            if (m == null) { Text(stringResource(R.string.loading)); return@ToolGate }
            Text(stringResource(R.string.market_intro), style = MaterialTheme.typography.bodyMedium)
            d.marketStamp?.let { DataStamp(it.asOf, it.stale) }
            m.tiles.forEach { t ->
                if (t.id == "FO_LOSSES") LaunchedEffect(Unit) { vm.markFoView() }
                SectionCard(title = t.title) {
                    if (t.value == null) Text(stringResource(R.string.not_in_bundled_data), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary)
                    else Text(t.value, style = MaterialTheme.typography.headlineSmall)
                    Text(t.detail, style = MaterialTheme.typography.bodySmall)
                    if (t.history.size >= 2) {
                        val pct = vm.percentile(t.history.last(), t.history)
                        if (pct != null) Text(stringResource(R.string.market_percentile, "%.0f".format(pct), t.history.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        BarRows(t.history.mapIndexed { i, v -> Triple("#${i + 1}", v, MaterialTheme.colorScheme.primary) }, valueLabel = { "%.2f".format(it) }, description = stringResource(R.string.market_history_desc, t.title))
                    }
                    Text(stringResource(R.string.market_what_it_meant), style = MaterialTheme.typography.titleSmall)
                    Text(t.context, style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.market_as_of, t.asOf?.let { formatIsoDate(it) } ?: "—", t.sourceName), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(t.sourceUrl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            m.household?.let { h ->
                SectionCard(title = stringResource(R.string.market_household)) {
                    InfoRow(stringResource(R.string.market_gross_fin_assets), "₹${"%.1f".format(h.grossFinancialAssetsCrore / 100_000)} lakh crore")
                    InfoRow(stringResource(R.string.market_mf_flow), "₹${"%.2f".format(h.mutualFundsCrore / 100_000)} lakh crore")
                    InfoRow(stringResource(R.string.market_deposits), "₹${"%.2f".format(h.bankDepositsCrore / 100_000)} lakh crore")
                    InfoRow(stringResource(R.string.market_pf), "₹${"%.2f".format(h.providentPensionCrore / 100_000)} lakh crore")
                    Text(h.physicalAssetsNote, style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.market_as_of, h.asOf, h.sourceUrl), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TextButton(onClick = { nav.to(LessonRoute("L1M3L2")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.market_lesson)) }
        }
    }
}

@Composable
fun TemplatesScreen(nav: AppNav, vm: ExploreViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    var band by rememberSaveable { mutableStateOf(-1) }
    var horizonId by rememberSaveable { mutableStateOf("") }
    SubScreen(title = stringResource(R.string.templates_title), nav = nav, footer = { DisclaimerFooter(extra = stringResource(R.string.templates_footer)) }) {
        ToolGate("TEMPLATES", s, vm, nav) {
            val t = d.templates
            if (t == null) { Text(stringResource(R.string.loading)); return@ToolGate }
            val b = if (band < 0) s.riskBand else band
            val h = t.horizons.firstOrNull { it.id == horizonId } ?: t.horizons.firstOrNull { s.horizonYears >= it.minYears && s.horizonYears < it.maxYears } ?: t.horizons.first()
            Text(t.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
            d.templatesStamp?.let { DataStamp(it.asOf, it.stale) }
            Text(stringResource(R.string.templates_horizon), style = MaterialTheme.typography.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                t.horizons.forEach { hz -> FilterChip(selected = h.id == hz.id, onClick = { horizonId = hz.id }, label = { Text(hz.label) }, modifier = Modifier.heightIn(min = 48.dp)) }
            }
            Text(stringResource(R.string.templates_band), style = MaterialTheme.typography.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..5).forEach { k -> FilterChip(selected = b == k, onClick = { band = k }, label = { Text(k.toString()) }, modifier = Modifier.heightIn(min = 48.dp)) }
            }
            val ranges = h.bands[b.toString()] ?: emptyMap()
            SectionCard(title = "${h.label} · ${stringResource(R.string.templates_band)} $b (${com.biofield.investplanner.calc.RiskScore.bandLabel(b)})") {
                Text(h.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                BarRows(
                    rows = ranges.map { (k, r) -> Triple(k.replaceFirstChar { it.uppercase() } + "  ${r[0]}–${r[1]}%", (r[0] + r[1]) / 2.0, MaterialTheme.colorScheme.primary) },
                    valueLabel = { "%.0f%%".format(it) }, description = stringResource(R.string.templates_desc, ranges.entries.joinToString { "${it.key} ${it.value[0]}–${it.value[1]}%" }),
                )
                ConventionTag(stringResource(R.string.templates_convention))
            }
            SectionCard(title = stringResource(R.string.templates_buckets)) {
                t.retirementBuckets.forEach { InfoRow("Bucket ${it.bucket} (${it.years} yrs)", it.allocation) }
                Text(stringResource(R.string.source_label, t.retirementBuckets.first().source), style = MaterialTheme.typography.labelSmall)
            }
            SectionCard(title = t.staggerVsLumpSum.title) {
                t.staggerVsLumpSum.points.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                Text(t.staggerVsLumpSum.sourceUrl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { nav.to(LessonRoute("L3M3L1")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.templates_lesson)) }
        }
    }
}

@Composable
fun InstrumentsScreen(nav: AppNav, vm: ExploreViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    var cls by rememberSaveable { mutableStateOf("ALL") }
    var query by rememberSaveable { mutableStateOf("") }
    LazySubScreen(title = stringResource(R.string.instruments_title), nav = nav, footer = { DisclaimerFooter() }) {
        val f = d.instruments
        if (f == null) { item { Text(stringResource(R.string.loading)) }; return@LazySubScreen }
        item(key = "expiry") { DataExpiryBanner(d.validUntil) }
        item(key = "stamp") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DataStamp(f.asOf, d.instrumentsStamp?.stale ?: false)
                f.nextExpectedReset?.let { Text(stringResource(R.string.instruments_next_reset, formatIsoDate(it)), style = MaterialTheme.typography.labelSmall) }
                Text(stringResource(R.string.instruments_quarterly_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item(key = "filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text(stringResource(R.string.search)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL", "LOCKED_DEBT", "DEBT", "EQUITY", "RETIREMENT", "GOLD", "REAL_ESTATE", "OTHER").forEach { c -> FilterChip(selected = cls == c, onClick = { cls = c }, label = { Text(c.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }) }, modifier = Modifier.heightIn(min = 40.dp)) }
                }
            }
        }
        val list = f.items.filter { (cls == "ALL" || it.assetClass == cls) && (query.isBlank() || it.displayName.contains(query, true) || it.taxTreatment.contains(query, true)) }
        items(list.size, key = { list[it].code }) { i ->
            val x = list[i]
            SectionCard(title = x.displayName) {
                InfoRow(stringResource(R.string.instr_rate), x.ratePct?.let { Money.pct(it, 2) + (x.ratePeriod?.let { p -> " ($p)" } ?: "") } ?: (x.rateBasis ?: stringResource(R.string.not_in_bundled_data)))
                if (x.ratePct != null && x.rateBasis != null) Text(x.rateBasis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                InfoRow(stringResource(R.string.instr_lock_in), x.lockInMonths?.let { if (it == 0) stringResource(R.string.none) else "$it ${stringResource(R.string.months)}" } ?: "—")
                InfoRow(stringResource(R.string.instr_limits), listOfNotNull(x.minAmount?.let { "min ₹${Money.groupIndian(Money.roundRupee(it).toString())}" }, x.maxAmountPerFy?.let { "max ₹${Money.groupIndian(Money.roundRupee(it).toString())}/yr" }).joinToString(" · ").ifBlank { "—" })
                x.payout?.let { InfoRow(stringResource(R.string.instr_payout), it) }
                Text(stringResource(R.string.instr_tax) + ": " + x.taxTreatment, style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.instr_suits) + ": " + x.whoItSuits, style = MaterialTheme.typography.bodySmall)
                x.flags.forEach { Text("⚠ $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary) }
                Text(stringResource(R.string.source_label, x.sourceUrl) + " · " + x.confidence, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
