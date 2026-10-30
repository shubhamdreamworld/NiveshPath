package com.biofield.investplanner.ui.portfolio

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biofield.investplanner.R
import com.biofield.investplanner.data.db.HoldingEntity
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.MoneyField
import com.biofield.investplanner.ui.common.NumberField
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.SubScreen
import com.biofield.investplanner.ui.nav.LessonRoute
import java.time.LocalDate

data class KindSpec(val kind: String, val label: Int, val assetClass: String, val unitised: Boolean, val liability: Boolean = false)

val kindSpecs = listOf(
    KindSpec("MF", R.string.kind_mf, "EQUITY", true),
    KindSpec("STOCK", R.string.kind_stock, "EQUITY", true),
    KindSpec("ETF", R.string.kind_etf, "EQUITY", true),
    KindSpec("FD_RD", R.string.kind_fd, "DEBT", false),
    KindSpec("PPF", R.string.kind_ppf, "RETIREMENT", false),
    KindSpec("EPF", R.string.kind_epf, "RETIREMENT", false),
    KindSpec("NPS", R.string.kind_nps, "RETIREMENT", false),
    KindSpec("GOLD", R.string.kind_gold, "GOLD", true),
    KindSpec("REAL_ESTATE", R.string.kind_property, "REAL_ESTATE", false),
    KindSpec("CASH", R.string.kind_cash, "CASH", false),
    KindSpec("LIABILITY", R.string.kind_liability, "OTHER", false, liability = true),
    KindSpec("OTHER", R.string.kind_other, "OTHER", false),
)

@Composable
fun HoldingEditScreen(nav: AppNav, holdingId: Long, vm: HoldingEditViewModel = hiltViewModel()) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf("MF") }
    var name by rememberSaveable { mutableStateOf("") }
    var assetClass by rememberSaveable { mutableStateOf("EQUITY") }
    var categoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var units by rememberSaveable { mutableStateOf("") }
    var cost by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var value by rememberSaveable { mutableStateOf("") }
    var ter by rememberSaveable { mutableStateOf("") }
    var dateStr by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var folio by rememberSaveable { mutableStateOf("") }
    var isin by rememberSaveable { mutableStateOf("") }
    var loaded by rememberSaveable { mutableStateOf(false) }
    var existing by rememberSaveable { mutableStateOf<Long>(0L) }
    LaunchedEffect(holdingId) {
        if (loaded) return@LaunchedEffect
        if (holdingId != 0L) vm.load(holdingId)?.let { h ->
            existing = h.id; kind = h.kind; name = h.name; assetClass = h.assetClass; categoryId = h.categoryId
            price = h.latestPrice?.toString() ?: ""; value = h.manualValue?.let { com.biofield.investplanner.calc.Money.roundRupee(it).toString() } ?: ""
            ter = h.terPct?.toString() ?: ""; folio = h.folio ?: ""; isin = h.isin ?: ""
        }
        loaded = true
    }
    val spec = kindSpecs.first { it.kind == kind }
    val isNew = holdingId == 0L
    val date = runCatching { LocalDate.parse(dateStr) }.getOrNull()

    SubScreen(title = stringResource(if (isNew) R.string.holding_new else R.string.holding_edit), nav = nav) {
        if (isNew) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            kindSpecs.forEach { k -> FilterChip(selected = kind == k.kind, onClick = { kind = k.kind; assetClass = k.assetClass; categoryId = null }, label = { Text(stringResource(k.label)) }, modifier = Modifier.heightIn(min = 48.dp)) }
        }
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.holding_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), supportingText = { Text(stringResource(R.string.holding_name_hint)) })
        if (kind == "MF") {
            SectionCard(title = stringResource(R.string.holding_category)) {
                Text(stringResource(R.string.holding_category_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf("EQUITY", "DEBT", "HYBRID", "SOLUTION", "OTHER").forEach { grp ->
                    val cats = categories.filter { it.group == grp }
                    if (cats.isNotEmpty()) {
                        Text(grp.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            cats.forEach { c ->
                                FilterChip(selected = categoryId == c.id, onClick = {
                                    categoryId = c.id
                                    assetClass = when (c.group) { "EQUITY" -> "EQUITY"; "DEBT" -> "DEBT"; "HYBRID" -> if (c.taxTreatment == "EQUITY") "EQUITY" else "DEBT"; else -> "EQUITY" }
                                }, label = { Text(c.name) }, modifier = Modifier.heightIn(min = 40.dp))
                            }
                        }
                    }
                }
            }
        }
        if (spec.unitised) {
            SectionCard(title = stringResource(R.string.holding_units_section)) {
                if (isNew) {
                    NumberField(stringResource(if (kind == "GOLD") R.string.holding_grams else R.string.holding_units), units, { units = it })
                    MoneyField(stringResource(if (kind == "GOLD") R.string.holding_cost_per_gram else R.string.holding_cost_per_unit), cost, { cost = it })
                    OutlinedTextField(value = dateStr, onValueChange = { dateStr = it }, label = { Text(stringResource(R.string.holding_bought_on)) }, singleLine = true, isError = date == null, modifier = Modifier.fillMaxWidth(), supportingText = { Text("YYYY-MM-DD") })
                }
                MoneyField(stringResource(if (kind == "GOLD") R.string.holding_price_per_gram else R.string.holding_latest_nav), price, { price = it }, supporting = stringResource(R.string.holding_nav_hint))
                if (kind in setOf("MF", "ETF")) NumberField(stringResource(R.string.holding_ter), ter, { ter = it }, suffix = "%", supporting = stringResource(R.string.holding_ter_hint))
                if (kind == "MF") {
                    OutlinedTextField(value = folio, onValueChange = { folio = it }, label = { Text(stringResource(R.string.holding_folio)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = isin, onValueChange = { isin = it }, label = { Text("ISIN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        } else {
            SectionCard(title = stringResource(if (spec.liability) R.string.holding_outstanding else R.string.holding_balance)) {
                MoneyField(stringResource(if (spec.liability) R.string.holding_outstanding else R.string.holding_balance), value, { value = it })
                OutlinedTextField(value = dateStr, onValueChange = { dateStr = it }, label = { Text(stringResource(R.string.holding_as_of)) }, singleLine = true, isError = date == null, modifier = Modifier.fillMaxWidth(), supportingText = { Text("YYYY-MM-DD") })
                if (kind == "EPF") Text(stringResource(R.string.holding_epf_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (kind == "PPF") Text(stringResource(R.string.holding_ppf_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val valid = name.isNotBlank() && date != null && (if (spec.unitised) (price.toDoubleOrNull() ?: 0.0) > 0 else (value.toDoubleOrNull() ?: 0.0) >= 0)
        Button(
            onClick = {
                val h = HoldingEntity(
                    id = existing, name = name.trim(), kind = kind, assetClass = assetClass, categoryId = categoryId, isUnitised = spec.unitised,
                    latestPrice = price.toDoubleOrNull(), priceAsOfEpochDay = if (spec.unitised) (date ?: LocalDate.now()).toEpochDay() else null,
                    manualValue = if (!spec.unitised) value.toDoubleOrNull() else null, valueAsOfEpochDay = if (!spec.unitised) (date ?: LocalDate.now()).toEpochDay() else null,
                    terPct = ter.toDoubleOrNull(), isLiability = spec.liability, folio = folio.ifBlank { null }, isin = isin.ifBlank { null },
                )
                vm.save(h, units.toDoubleOrNull(), cost.toDoubleOrNull(), date) { nav.back() }
            },
            enabled = valid, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text(stringResource(R.string.save)) }
        if (isNew) TextButton(onClick = { nav.to(LessonRoute("L2M2L3")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.holding_checklist_lesson)) }
    }
}
