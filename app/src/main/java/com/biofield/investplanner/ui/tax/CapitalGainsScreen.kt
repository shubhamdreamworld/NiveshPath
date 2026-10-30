package com.biofield.investplanner.ui.tax

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.biofield.investplanner.calc.Money
import com.biofield.investplanner.calc.tax.TaxEngine
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.DataStamp
import com.biofield.investplanner.ui.common.DisclaimerFooter
import com.biofield.investplanner.ui.common.InfoRow
import com.biofield.investplanner.ui.common.MoneyField
import com.biofield.investplanner.ui.common.NumberField
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.SubScreen
import com.biofield.investplanner.ui.common.formatIsoDate
import com.biofield.investplanner.ui.common.rupees
import java.time.LocalDate

@Composable
fun CapitalGainsScreen(nav: AppNav, vm: TaxViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val engine = s.engine
    var asset by rememberSaveable { mutableStateOf("LISTED_EQUITY") }
    var units by rememberSaveable { mutableStateOf("100") }
    var buyPrice by rememberSaveable { mutableStateOf("") }
    var buyDate by rememberSaveable { mutableStateOf(LocalDate.now().minusYears(2).toString()) }
    var sellPrice by rememberSaveable { mutableStateOf("") }
    var sellDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var slab by rememberSaveable { mutableStateOf("30") }
    var exemptionUsed by rememberSaveable { mutableStateOf("") }
    var indexedCost by rememberSaveable { mutableStateOf("") }
    var useIndexation by rememberSaveable { mutableStateOf(false) }
    var fmv by rememberSaveable { mutableStateOf("") }

    SubScreen(title = stringResource(R.string.cg_title), nav = nav, footer = { DisclaimerFooter(extra = stringResource(R.string.tax_footer)) }) {
        s.stamp?.let { DataStamp(it.asOf, it.stale) }
        if (engine == null) { Text(stringResource(R.string.loading)); return@SubScreen }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            engine.pack.capitalGains.forEach { r -> FilterChip(selected = asset == r.asset, onClick = { asset = r.asset }, label = { Text(r.label) }, modifier = Modifier.heightIn(min = 48.dp)) }
        }
        val rule = engine.pack.capitalGains.first { it.asset == asset }
        SectionCard(title = rule.label) {
            Text(
                buildString {
                    if (rule.taxAtSlab) append(stringResource(R.string.cg_rule_slab))
                    else { append(stringResource(R.string.cg_rule_lt, rule.ltMonths ?: 0, Money.pct(rule.ltcgPct ?: 0.0, 1))); if (rule.ltcgExemption > 0) append(" ", stringResource(R.string.cg_rule_exemption, rupees(rule.ltcgExemption.toDouble()))) ; append(" ", if (rule.stcgAtSlab) stringResource(R.string.cg_rule_st_slab) else stringResource(R.string.cg_rule_st, Money.pct(rule.stcgPct ?: 0.0, 0))) }
                    rule.indexationOptionIfAcquiredOnOrBefore?.let { append(" ", stringResource(R.string.cg_rule_indexation, formatIsoDate(it), Money.pct(rule.indexedRatePct ?: 20.0, 0))) }
                },
                style = MaterialTheme.typography.bodySmall,
            )
            Text(stringResource(R.string.cg_sections, rule.section1961 ?: "—", rule.section2025 ?: "—"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            rule.note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        SectionCard(title = stringResource(R.string.cg_inputs)) {
            NumberField(stringResource(R.string.holding_units), units, { units = it })
            MoneyField(stringResource(R.string.cg_buy_price), buyPrice, { buyPrice = it })
            OutlinedTextField(value = buyDate, onValueChange = { buyDate = it }, label = { Text(stringResource(R.string.cg_buy_date)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), supportingText = { Text("YYYY-MM-DD") })
            MoneyField(stringResource(R.string.cg_sell_price), sellPrice, { sellPrice = it })
            OutlinedTextField(value = sellDate, onValueChange = { sellDate = it }, label = { Text(stringResource(R.string.cg_sell_date)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), supportingText = { Text("YYYY-MM-DD") })
            NumberField(stringResource(R.string.cg_slab_rate), slab, { slab = it }, suffix = "%", supporting = stringResource(R.string.cg_slab_hint))
            if (rule.ltcgExemption > 0) MoneyField(stringResource(R.string.cg_exemption_used), exemptionUsed, { exemptionUsed = it }, supporting = stringResource(R.string.cg_exemption_hint))
            if (rule.grandfatheringDate != null) MoneyField(stringResource(R.string.cg_fmv_2018), fmv, { fmv = it }, supporting = stringResource(R.string.cg_fmv_hint))
            if (rule.indexationOptionIfAcquiredOnOrBefore != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.cg_use_indexation), modifier = Modifier.weight(1f)); Switch(checked = useIndexation, onCheckedChange = { useIndexation = it }) }
                if (useIndexation) MoneyField(stringResource(R.string.cg_indexed_cost), indexedCost, { indexedCost = it }, supporting = stringResource(R.string.cg_indexed_hint))
            }
        }
        val u = units.toDoubleOrNull() ?: 0.0; val bp = buyPrice.toDoubleOrNull(); val sp = sellPrice.toDoubleOrNull()
        val bd = runCatching { LocalDate.parse(buyDate) }.getOrNull(); val sd = runCatching { LocalDate.parse(sellDate) }.getOrNull()
        if (u > 0 && bp != null && sp != null && bd != null && sd != null && !sd.isBefore(bd)) {
            val res = runCatching {
                engine.capitalGains(asset, listOf(TaxEngine.Lot(1, u, bp, bd, fmv.toDoubleOrNull())), u, sp, sd, slab.toDoubleOrNull() ?: 30.0, exemptionUsed.toDoubleOrNull() ?: 0.0, indexedCost.toDoubleOrNull(), useIndexation)
            }.getOrNull()
            if (res != null) SectionCard(title = stringResource(R.string.cg_result)) {
                val lot = res.lots.first()
                InfoRow(stringResource(R.string.cg_holding_days), lot.holdingDays.toString() + " · " + if (lot.isLongTerm) stringResource(R.string.long_term) else stringResource(R.string.short_term))
                InfoRow(stringResource(R.string.cg_gain), (if (lot.gain >= 0) "+" else "") + rupees(res.shortTermGain + res.longTermGain))
                if (res.ltcgExemptionUsed > 0) InfoRow(stringResource(R.string.cg_exemption_applied), rupees(res.ltcgExemptionUsed))
                if (res.taxOnLongTerm > 0) InfoRow(stringResource(R.string.cg_tax_lt), rupees(res.taxOnLongTerm))
                if (res.taxOnShortTerm > 0) InfoRow(stringResource(R.string.cg_tax_st), rupees(res.taxOnShortTerm))
                InfoRow(stringResource(R.string.tax_cess_label), rupees(res.cess))
                InfoRow(stringResource(R.string.cg_total_tax), rupees(res.totalTax), emphasis = true)
                res.notes.forEach { Text("• $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text(stringResource(R.string.cg_surcharge_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SectionCard(title = stringResource(R.string.cg_setoff_title)) {
            Text(stringResource(R.string.cg_setoff_body), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun TdsScreen(nav: AppNav, vm: TaxViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val engine = s.engine
    var amount by rememberSaveable { mutableStateOf("") }
    var senior by rememberSaveable { mutableStateOf(false) }
    var pan by rememberSaveable { mutableStateOf(true) }
    SubScreen(title = stringResource(R.string.tds_title), nav = nav, footer = { DisclaimerFooter(extra = stringResource(R.string.tax_footer)) }) {
        s.stamp?.let { DataStamp(it.asOf, it.stale) }
        if (engine == null) { Text(stringResource(R.string.loading)); return@SubScreen }
        SectionCard(title = stringResource(R.string.tds_check)) {
            MoneyField(stringResource(R.string.tds_amount), amount, { amount = it })
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) { Text(stringResource(R.string.tds_senior), modifier = Modifier.weight(1f)); Switch(checked = senior, onCheckedChange = { senior = it }) }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) { Text(stringResource(R.string.tds_pan), modifier = Modifier.weight(1f)); Switch(checked = pan, onCheckedChange = { pan = it }) }
        }
        val a = amount.toDoubleOrNull() ?: 0.0
        engine.pack.tds.forEach { r ->
            val res = engine.tds(r.section, a, senior, pan)
            SectionCard(title = "${r.section} · ${r.label}") {
                InfoRow(stringResource(R.string.tds_threshold), rupees(r.threshold.toDouble()) + (r.thresholdSenior?.let { " / " + rupees(it.toDouble()) + " " + stringResource(R.string.tds_seniors) } ?: ""))
                InfoRow(stringResource(R.string.tds_rate), Money.pct(r.ratePct, 1) + " (" + Money.pct(r.noPanRatePct, 0) + " " + stringResource(R.string.tds_no_pan) + ")")
                if (a > 0) InfoRow(stringResource(R.string.tds_on_amount), if (res.applies) rupees(res.tds) else stringResource(R.string.tds_below_threshold), emphasis = res.applies)
                r.conflictNote?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary) }
            }
        }
        Text(stringResource(R.string.tds_form121), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
