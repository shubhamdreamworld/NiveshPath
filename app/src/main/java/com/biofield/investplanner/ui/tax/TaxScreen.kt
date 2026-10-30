package com.biofield.investplanner.ui.tax

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biofield.investplanner.R
import com.biofield.investplanner.calc.Money
import com.biofield.investplanner.calc.tax.Regime
import com.biofield.investplanner.calc.tax.RegimeResult
import com.biofield.investplanner.data.db.TaxProfileEntity
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.DataStamp
import com.biofield.investplanner.ui.common.DisclaimerFooter
import com.biofield.investplanner.ui.common.InfoRow
import com.biofield.investplanner.ui.common.MoneyField
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.SubScreen
import com.biofield.investplanner.ui.common.formatIsoDate
import com.biofield.investplanner.ui.common.rupees
import com.biofield.investplanner.ui.nav.CapitalGains
import com.biofield.investplanner.ui.nav.LessonRoute
import com.biofield.investplanner.ui.nav.Tds

@Composable
fun TaxScreen(nav: AppNav, vm: TaxViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    var form by rememberSaveable(stateSaver = TaxFormSaver) { mutableStateOf(TaxForm()) }
    var loadedFy by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(s.fy, s.profile) {
        if (loadedFy != s.fy) { loadedFy = s.fy; form = TaxForm.from(vm.current()) }
    }
    SubScreen(title = stringResource(R.string.tax_title), nav = nav, footer = { DisclaimerFooter(extra = stringResource(R.string.tax_footer)) }) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            FISCAL_YEARS.forEachIndexed { i, y ->
                SegmentedButton(selected = s.fy == y, onClick = { vm.setFy(y) }, shape = SegmentedButtonDefaults.itemShape(i, FISCAL_YEARS.size)) { Text("FY $y") }
            }
        }
        val pack = s.pack
        if (pack != null) {
            Text(stringResource(R.string.tax_rules_reviewed, formatIsoDate(pack.rulesLastReviewed), pack.fiscalYear, if (pack.numberingScheme == "ITA2025") stringResource(R.string.ita_2025) else stringResource(R.string.ita_1961)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            s.stamp?.let { DataStamp(it.asOf, it.stale, source = pack.confidence) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { nav.to(CapitalGains) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.cg_title)) }
            TextButton(onClick = { nav.to(Tds) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.tds_title)) }
        }
        SectionCard(title = stringResource(R.string.tax_income)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.tax_salaried), modifier = Modifier.weight(1f)); Switch(checked = form.isSalaried, onCheckedChange = { form = form.copy(isSalaried = it) })
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("BELOW_60" to R.string.age_below_60, "SENIOR_60_80" to R.string.age_senior, "SUPER_SENIOR_80_PLUS" to R.string.age_super_senior).forEach { (v, l) ->
                    FilterChip(selected = form.ageBand == v, onClick = { form = form.copy(ageBand = v) }, label = { Text(stringResource(l)) }, modifier = Modifier.heightIn(min = 40.dp))
                }
            }
            MoneyField(stringResource(R.string.tax_gross_salary), form.grossSalary, { form = form.copy(grossSalary = it) }, supporting = stringResource(R.string.tax_gross_salary_hint))
            MoneyField(stringResource(R.string.tax_basic_da), form.basicDa, { form = form.copy(basicDa = it) }, supporting = stringResource(R.string.tax_basic_da_hint))
            MoneyField(stringResource(R.string.tax_other_income), form.otherIncome, { form = form.copy(otherIncome = it) })
        }
        SectionCard(title = stringResource(R.string.tax_deductions_old)) {
            MoneyField("80C", form.d80c, { form = form.copy(d80c = it) }, supporting = stringResource(R.string.tax_80c_hint))
            MoneyField("80CCD(1B) NPS", form.d80ccd1b, { form = form.copy(d80ccd1b = it) })
            MoneyField(stringResource(R.string.tax_80d_self), form.d80dSelf, { form = form.copy(d80dSelf = it) })
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) { Text(stringResource(R.string.tax_self_senior), modifier = Modifier.weight(1f)); Switch(checked = form.selfSenior, onCheckedChange = { form = form.copy(selfSenior = it) }) }
            MoneyField(stringResource(R.string.tax_80d_parents), form.d80dParents, { form = form.copy(d80dParents = it) })
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) { Text(stringResource(R.string.tax_parents_senior), modifier = Modifier.weight(1f)); Switch(checked = form.parentsSenior, onCheckedChange = { form = form.copy(parentsSenior = it) }) }
            MoneyField(stringResource(R.string.tax_hra_received), form.hra, { form = form.copy(hra = it) })
            MoneyField(stringResource(R.string.tax_rent_paid), form.rent, { form = form.copy(rent = it) })
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) { Text(stringResource(R.string.tax_metro), modifier = Modifier.weight(1f)); Switch(checked = form.metro, onCheckedChange = { form = form.copy(metro = it) }) }
            MoneyField(stringResource(R.string.tax_24b_self), form.homeSelf, { form = form.copy(homeSelf = it) })
            MoneyField(stringResource(R.string.tax_80tta), form.d80tta, { form = form.copy(d80tta = it) }, supporting = stringResource(R.string.tax_80tta_hint))
            MoneyField(stringResource(R.string.tax_other_deductions), form.other, { form = form.copy(other = it) })
        }
        SectionCard(title = stringResource(R.string.tax_deductions_both)) {
            MoneyField(stringResource(R.string.tax_80ccd2), form.employerNps, { form = form.copy(employerNps = it) }, supporting = stringResource(R.string.tax_80ccd2_hint))
            MoneyField(stringResource(R.string.tax_24b_letout), form.homeLetOut, { form = form.copy(homeLetOut = it) })
        }
        SectionCard(title = stringResource(R.string.tax_special_income)) {
            MoneyField(stringResource(R.string.tax_stcg), form.stcg, { form = form.copy(stcg = it) })
            MoneyField(stringResource(R.string.tax_ltcg), form.ltcg, { form = form.copy(ltcg = it) }, supporting = stringResource(R.string.tax_ltcg_hint))
            MoneyField(stringResource(R.string.tax_ltcg_other), form.ltcgOther, { form = form.copy(ltcgOther = it) })
        }
        Button(onClick = { vm.save(form.toEntity(s.fy)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.tax_compute)) }

        val c = s.comparison
        if (c != null && s.engine != null) {
            SectionCard(title = stringResource(R.string.tax_result_title)) {
                Text(stringResource(if (c.better == Regime.NEW) R.string.tax_new_better else R.string.tax_old_better, rupees(c.saving)), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RegimeColumn(stringResource(R.string.regime_new), c.newRegime, Modifier.weight(1f))
                    RegimeColumn(stringResource(R.string.regime_old), c.oldRegime, Modifier.weight(1f))
                }
                if (c.newRegime.droppedDeductions.isNotEmpty()) {
                    Text(stringResource(R.string.tax_dropped_in_new), style = MaterialTheme.typography.titleSmall)
                    c.newRegime.droppedDeductions.forEach { d -> InfoRow(d.label, rupees(d.allowed)) }
                }
                Text(stringResource(R.string.tax_result_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { nav.to(LessonRoute("L4M3L3")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.tax_lesson)) }
            }
            if (pack != null) SectionCard(title = stringResource(R.string.tax_section_map)) {
                Text(stringResource(R.string.tax_section_map_intro), style = MaterialTheme.typography.bodySmall)
                pack.sectionMap.forEach { (k, v) -> InfoRow("1961 Act: $k", "2025 Act: $v") }
                pack.notes.forEach { Text("• $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun RegimeColumn(title: String, r: RegimeResult, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(rupees(r.totalTax), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.tax_effective_rate, Money.pct(r.effectiveRatePct, 1)), style = MaterialTheme.typography.labelSmall)
        Text(stringResource(R.string.tax_taxable, rupees(r.taxableNormalIncome, compact = true)), style = MaterialTheme.typography.labelSmall)
        Text(stringResource(R.string.tax_slab_tax, rupees(r.slabTax, compact = true)), style = MaterialTheme.typography.labelSmall)
        if (r.rebate87A > 0) Text(stringResource(R.string.tax_rebate, rupees(r.rebate87A, compact = true)), style = MaterialTheme.typography.labelSmall)
        if (r.marginalRelief > 0) Text(stringResource(R.string.tax_marginal_relief, rupees(r.marginalRelief, compact = true)), style = MaterialTheme.typography.labelSmall)
        if (r.specialRateTax > 0) Text(stringResource(R.string.tax_special_tax, rupees(r.specialRateTax, compact = true)), style = MaterialTheme.typography.labelSmall)
        if (r.surcharge > 0) Text(stringResource(R.string.tax_surcharge, rupees(r.surcharge, compact = true)), style = MaterialTheme.typography.labelSmall)
        Text(stringResource(R.string.tax_cess, rupees(r.cess, compact = true)), style = MaterialTheme.typography.labelSmall)
        Text(stringResource(R.string.tax_deductions_used), style = MaterialTheme.typography.labelMedium, modifier = Modifier.heightIn(min = 24.dp))
        r.deductions.forEach { d -> Text("${d.label}: ${rupees(d.allowed, compact = true)}", style = MaterialTheme.typography.labelSmall) }
    }
}

data class TaxForm(
    val isSalaried: Boolean = true, val ageBand: String = "BELOW_60", val grossSalary: String = "", val basicDa: String = "", val otherIncome: String = "",
    val d80c: String = "", val d80ccd1b: String = "", val d80dSelf: String = "", val selfSenior: Boolean = false, val d80dParents: String = "", val parentsSenior: Boolean = false,
    val hra: String = "", val rent: String = "", val metro: Boolean = false, val homeSelf: String = "", val homeLetOut: String = "", val employerNps: String = "", val d80tta: String = "", val other: String = "",
    val stcg: String = "", val ltcg: String = "", val ltcgOther: String = "",
) {
    fun toEntity(fy: String): TaxProfileEntity = TaxProfileEntity(
        fiscalYear = fy, ageBand = ageBand, isSalaried = isSalaried, grossSalary = grossSalary.d(), basicDaAnnual = basicDa.d(), hraReceivedAnnual = hra.d(), rentPaidAnnual = rent.d(), livesInMetro = metro,
        otherIncome = otherIncome.d(), deduction80C = d80c.d(), deduction80CCD1B = d80ccd1b.d(), deduction80DSelf = d80dSelf.d(), selfOrSpouseSenior = selfSenior, deduction80DParents = d80dParents.d(), parentsSenior = parentsSenior,
        homeLoanInterestSelfOccupied = homeSelf.d(), homeLoanInterestLetOut = homeLetOut.d(), employerNps80CCD2 = employerNps.d(), deduction80TTA = d80tta.d(), otherOldRegimeDeductions = other.d(),
        stcg111A = stcg.d(), ltcg112A = ltcg.d(), ltcgOther125 = ltcgOther.d(),
    )
    companion object {
        private fun String.d() = toDoubleOrNull() ?: 0.0
        private fun Double.s() = if (this == 0.0) "" else Money.roundRupee(this).toString()
        fun from(e: TaxProfileEntity) = TaxForm(
            e.isSalaried, e.ageBand, e.grossSalary.s(), e.basicDaAnnual.s(), e.otherIncome.s(), e.deduction80C.s(), e.deduction80CCD1B.s(), e.deduction80DSelf.s(), e.selfOrSpouseSenior, e.deduction80DParents.s(), e.parentsSenior,
            e.hraReceivedAnnual.s(), e.rentPaidAnnual.s(), e.livesInMetro, e.homeLoanInterestSelfOccupied.s(), e.homeLoanInterestLetOut.s(), e.employerNps80CCD2.s(), e.deduction80TTA.s(), e.otherOldRegimeDeductions.s(),
            e.stcg111A.s(), e.ltcg112A.s(), e.ltcgOther125.s(),
        )
    }
}

val TaxFormSaver = androidx.compose.runtime.saveable.listSaver<TaxForm, Any>(
    save = { listOf(it.isSalaried, it.ageBand, it.grossSalary, it.basicDa, it.otherIncome, it.d80c, it.d80ccd1b, it.d80dSelf, it.selfSenior, it.d80dParents, it.parentsSenior, it.hra, it.rent, it.metro, it.homeSelf, it.homeLetOut, it.employerNps, it.d80tta, it.other, it.stcg, it.ltcg, it.ltcgOther) },
    restore = { l -> TaxForm(l[0] as Boolean, l[1] as String, l[2] as String, l[3] as String, l[4] as String, l[5] as String, l[6] as String, l[7] as String, l[8] as Boolean, l[9] as String, l[10] as Boolean, l[11] as String, l[12] as String, l[13] as Boolean, l[14] as String, l[15] as String, l[16] as String, l[17] as String, l[18] as String, l[19] as String, l[20] as String, l[21] as String) },
)
