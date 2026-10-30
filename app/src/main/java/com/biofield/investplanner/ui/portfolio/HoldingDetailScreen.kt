package com.biofield.investplanner.ui.portfolio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biofield.investplanner.R
import com.biofield.investplanner.calc.Money
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.InfoRow
import com.biofield.investplanner.ui.common.LineChart
import com.biofield.investplanner.ui.common.MoneyField
import com.biofield.investplanner.ui.common.NumberField
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.SubScreen
import com.biofield.investplanner.ui.common.formatDate
import com.biofield.investplanner.ui.common.rupees
import com.biofield.investplanner.ui.nav.HoldingEdit
import com.biofield.investplanner.ui.theme.LocalFormat
import java.time.LocalDate

@Composable
fun HoldingDetailScreen(nav: AppNav, holdingId: Long, vm: HoldingDetailViewModel = hiltViewModel(), editVm: HoldingEditViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val v = s.valuation
    val fmt = LocalFormat.current
    var navStr by rememberSaveable { mutableStateOf("") }
    var navDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var txType by rememberSaveable { mutableStateOf("BUY") }
    var txUnits by rememberSaveable { mutableStateOf("") }
    var txPrice by rememberSaveable { mutableStateOf("") }
    var txAmount by rememberSaveable { mutableStateOf("") }
    var txDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    SubScreen(
        title = v?.holding?.name ?: stringResource(R.string.holding_detail), nav = nav,
        actions = {
            IconButton(onClick = { nav.to(HoldingEdit(holdingId)) }) { Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit)) }
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete)) }
        },
    ) {
        if (v == null) { Text(stringResource(R.string.loading)); return@SubScreen }
        val h = v.holding
        SectionCard(title = stringResource(R.string.holding_summary)) {
            Text((if (h.isLiability) "-" else "") + rupees(v.value), style = MaterialTheme.typography.displaySmall)
            if (h.isUnitised) {
                InfoRow(stringResource(R.string.holding_units), "%.4f".format(v.units))
                InfoRow(stringResource(R.string.holding_latest_nav), rupees(h.latestPrice ?: 0.0, decimals = 2) + " · " + formatDate(h.priceAsOfEpochDay))
            } else InfoRow(stringResource(R.string.holding_as_of), formatDate(h.valueAsOfEpochDay))
            if (!h.isLiability) {
                InfoRow(stringResource(R.string.holding_invested), rupees(v.invested))
                InfoRow(stringResource(R.string.holding_gain), (if (v.gain >= 0) "+" else "") + rupees(v.gain))
                InfoRow(stringResource(R.string.portfolio_xirr), v.xirr?.let { Money.pct(it * 100, 2) } ?: stringResource(R.string.not_enough_data))
            }
            if (h.terPct != null) InfoRow(stringResource(R.string.holding_ter), Money.pct(h.terPct, 2) + " (≈" + rupees(v.value * h.terPct / 100) + "/yr)")
            Text(stringResource(R.string.holding_value_basis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (h.isUnitised) {
            SectionCard(title = stringResource(R.string.holding_update_nav)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoneyField(stringResource(R.string.holding_latest_nav), navStr, { navStr = it }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = navDate, onValueChange = { navDate = it }, label = { Text(stringResource(R.string.date)) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Button(onClick = { val p = navStr.toDoubleOrNull(); val d = runCatching { LocalDate.parse(navDate) }.getOrNull(); if (p != null && p > 0 && d != null) { vm.addNav(p, d); navStr = "" } }, enabled = (navStr.toDoubleOrNull() ?: 0.0) > 0, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.save)) }
                if (s.navs.size >= 2) LineChart(series = listOf(s.navs.map { it.price }.toDoubleArray() to MaterialTheme.colorScheme.primary), description = stringResource(R.string.holding_nav_history_desc, s.navs.size), yLabel = { Money.full(it, fmt.indianGrouping, 2) }, xLabels = formatDate(s.navs.first().asOfEpochDay) to formatDate(s.navs.last().asOfEpochDay))
            }
            SectionCard(title = stringResource(R.string.holding_lots)) {
                Text(stringResource(R.string.holding_lots_intro), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (s.lots.isEmpty()) Text(stringResource(R.string.holding_no_lots), style = MaterialTheme.typography.bodySmall)
                s.lots.forEach { l ->
                    Column(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(formatDate(l.tx.epochDay) + " · " + "%.3f".format(l.remainingUnits) + " @ " + rupees(l.tx.pricePerUnit, decimals = 2), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text(if (l.isLongTerm) stringResource(R.string.long_term) else stringResource(R.string.short_term), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(stringResource(R.string.holding_lot_line, l.holdingDays, (if (l.gainIfSold >= 0) "+" else "") + rupees(l.gainIfSold), rupees(l.taxIfSold)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (s.lots.isNotEmpty()) InfoRow(stringResource(R.string.holding_tax_if_sold_total), rupees(s.taxIfSoldTotal), emphasis = true)
                s.taxNotes.forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        } else {
            SectionCard(title = stringResource(R.string.holding_update_value)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoneyField(stringResource(R.string.holding_balance), navStr, { navStr = it }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = navDate, onValueChange = { navDate = it }, label = { Text(stringResource(R.string.date)) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Button(onClick = { val p = navStr.toDoubleOrNull(); val d = runCatching { LocalDate.parse(navDate) }.getOrNull(); if (p != null && d != null) { vm.updateValue(p, d); navStr = "" } }, enabled = navStr.toDoubleOrNull() != null, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.save)) }
            }
        }
        SectionCard(title = stringResource(R.string.holding_transactions)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val types = if (h.isUnitised) listOf("BUY", "SELL") else listOf("CONTRIBUTION", "WITHDRAWAL")
                types.forEach { t -> FilterChip(selected = txType == t || (txType !in types && t == types.first()), onClick = { txType = t }, label = { Text(t.lowercase().replaceFirstChar { it.uppercase() }) }, modifier = Modifier.heightIn(min = 40.dp)) }
            }
            if (h.isUnitised) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(stringResource(R.string.holding_units), txUnits, { txUnits = it }, modifier = Modifier.weight(1f))
                    MoneyField(stringResource(R.string.price), txPrice, { txPrice = it }, modifier = Modifier.weight(1f))
                }
            } else MoneyField(stringResource(R.string.amount), txAmount, { txAmount = it })
            OutlinedTextField(value = txDate, onValueChange = { txDate = it }, label = { Text(stringResource(R.string.date)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), supportingText = { Text("YYYY-MM-DD") })
            val u = txUnits.toDoubleOrNull() ?: 0.0; val p = txPrice.toDoubleOrNull() ?: 0.0; val amt = if (h.isUnitised) u * p else (txAmount.toDoubleOrNull() ?: 0.0)
            val d = runCatching { LocalDate.parse(txDate) }.getOrNull()
            Button(onClick = {
                val t = if (h.isUnitised) (if (txType in setOf("BUY", "SELL")) txType else "BUY") else (if (txType in setOf("CONTRIBUTION", "WITHDRAWAL")) txType else "CONTRIBUTION")
                if (d != null && amt > 0) { vm.addTransaction(t, u, p, amt, d); txUnits = ""; txPrice = ""; txAmount = "" }
            }, enabled = d != null && amt > 0, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.holding_add_transaction)) }
            s.transactions.forEach { t ->
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${formatDate(t.epochDay)} · ${t.type.lowercase()}" + (if (t.units > 0) " · ${"%.3f".format(t.units)} @ ${rupees(t.pricePerUnit, decimals = 2)}" else "") + (if (t.source == "IMPORT") " · ${stringResource(R.string.imported)}" else ""), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text(rupees(t.amount), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { vm.deleteTransaction(t) }) { Text(stringResource(R.string.remove)) }
                }
            }
        }
    }
    if (confirmDelete && v != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.holding_delete_title)) },
        text = { Text(stringResource(R.string.holding_delete_body)) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; editVm.delete(v.holding); nav.back() }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
