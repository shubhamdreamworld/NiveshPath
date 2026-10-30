package com.biofield.investplanner.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biofield.investplanner.LanguageStore
import com.biofield.investplanner.R
import com.biofield.investplanner.calc.Assumptions
import com.biofield.investplanner.calc.Money
import com.biofield.investplanner.data.prefs.ThemeMode
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.APP_VERSION
import com.biofield.investplanner.ui.common.DataStamp
import com.biofield.investplanner.ui.common.InfoRow
import com.biofield.investplanner.ui.common.LabeledSlider
import com.biofield.investplanner.ui.common.NumberField
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.SubScreen
import com.biofield.investplanner.ui.common.formatDate
import com.biofield.investplanner.ui.common.formatIsoDate
import com.biofield.investplanner.ui.nav.About
import com.biofield.investplanner.ui.nav.Assumptions as AssumptionsRoute
import com.biofield.investplanner.ui.nav.Export
import com.biofield.investplanner.ui.nav.Privacy
import com.biofield.investplanner.ui.nav.Reminders
import com.biofield.investplanner.ui.nav.RiskProfile
import com.biofield.investplanner.work.NotificationChannels

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, supporting: String? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SettingsScreen(nav: AppNav, onRecreate: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val m by vm.manifest.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var confirmWipe by rememberSaveable { mutableStateOf(false) }
    SubScreen(title = stringResource(R.string.settings_title), nav = nav) {
        val st = s ?: return@SubScreen
        SectionCard(title = stringResource(R.string.settings_language)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("en" to "English", "hi" to "हिन्दी").forEach { (code, label) ->
                    FilterChip(selected = st.language == code, onClick = { if (st.language != code) { vm.setLanguage(code); LanguageStore.set(ctx, code); onRecreate() } }, label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
        }
        SectionCard(title = stringResource(R.string.settings_appearance)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ThemeMode.SYSTEM to R.string.theme_system, ThemeMode.LIGHT to R.string.theme_light, ThemeMode.DARK to R.string.theme_dark).forEach { (mode, label) ->
                    FilterChip(selected = st.theme == mode, onClick = { vm.setTheme(mode) }, label = { Text(stringResource(label)) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            if (Build.VERSION.SDK_INT >= 31) SwitchRow(stringResource(R.string.settings_dynamic), st.dynamicColor, { vm.setDynamic(it) })
            SwitchRow(stringResource(R.string.settings_indian_grouping), st.indianGrouping, { vm.setIndian(it) }, stringResource(R.string.settings_indian_grouping_hint))
            SwitchRow(stringResource(R.string.settings_hide_balances), st.hideBalances, { vm.setHide(it) }, stringResource(R.string.settings_hide_balances_hint))
        }
        SectionCard(title = stringResource(R.string.settings_security)) {
            SwitchRow(stringResource(R.string.settings_app_lock), st.appLock, { vm.setLock(it) }, stringResource(R.string.settings_app_lock_hint))
        }
        SectionCard(title = stringResource(R.string.settings_planning)) {
            TextButton(onClick = { nav.to(AssumptionsRoute) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.settings_assumptions), modifier = Modifier.fillMaxWidth()) }
            TextButton(onClick = { nav.to(RiskProfile) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.settings_risk_profile), modifier = Modifier.fillMaxWidth()) }
            TextButton(onClick = { nav.to(Reminders) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.reminders_title), modifier = Modifier.fillMaxWidth()) }
            TextButton(onClick = { nav.to(Export) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.export_title), modifier = Modifier.fillMaxWidth()) }
        }
        SectionCard(title = stringResource(R.string.settings_local_only)) {
            Text(stringResource(R.string.settings_local_only_body), style = MaterialTheme.typography.bodyMedium)
            InfoRow(stringResource(R.string.settings_dataset_version), m?.datasetVersion ?: "—")
            InfoRow(stringResource(R.string.settings_data_as_of), m?.asOfDate?.let { formatIsoDate(it) } ?: "—")
            InfoRow(stringResource(R.string.settings_app_version), APP_VERSION)
            m?.assets?.forEach { a -> Text("${a.name} · ${formatIsoDate(a.asOf)} · ${stringResource(R.string.cadence_days, a.cadenceDays)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            TextButton(onClick = { nav.to(Privacy) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.privacy_title)) }
            TextButton(onClick = { nav.to(About) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.about_title)) }
        }
        SectionCard(title = stringResource(R.string.settings_danger)) {
            Text(stringResource(R.string.settings_wipe_body), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { confirmWipe = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.settings_wipe)) }
        }
    }
    if (confirmWipe) AlertDialog(
        onDismissRequest = { confirmWipe = false },
        title = { Text(stringResource(R.string.settings_wipe)) },
        text = { Text(stringResource(R.string.settings_wipe_confirm)) },
        confirmButton = { TextButton(onClick = { confirmWipe = false; vm.wipeAll { onRecreate() } }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun AssumptionsScreen(nav: AppNav, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    var a by rememberSaveable(stateSaver = AssumptionsSaver) { mutableStateOf(Assumptions()) }
    var loaded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(s) { if (!loaded && s != null) { a = s!!.assumptions; loaded = true } }
    SubScreen(title = stringResource(R.string.assumptions_title), nav = nav) {
        Text(stringResource(R.string.assumptions_edit_intro), style = MaterialTheme.typography.bodyMedium)
        SectionCard(title = stringResource(R.string.assumptions_returns)) {
            LabeledSlider(stringResource(R.string.a_equity), a.equityPct.toFloat(), { a = a.copy(equityPct = it.toDouble()) }, 4f..16f, steps = 23, valueText = Money.pct(a.equityPct, 1))
            Text(stringResource(R.string.a_equity_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LabeledSlider(stringResource(R.string.a_locked_debt), a.lockedDebtPct.toFloat(), { a = a.copy(lockedDebtPct = it.toDouble()) }, 4f..10f, steps = 23, valueText = Money.pct(a.lockedDebtPct, 2))
            Text(stringResource(R.string.a_locked_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LabeledSlider(stringResource(R.string.a_liquid), a.liquidPct.toFloat(), { a = a.copy(liquidPct = it.toDouble()) }, 3f..8f, steps = 19, valueText = Money.pct(a.liquidPct, 2))
            Text(stringResource(R.string.a_liquid_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LabeledSlider(stringResource(R.string.a_gold), a.goldPct.toFloat(), { a = a.copy(goldPct = it.toDouble()) }, 0f..12f, steps = 23, valueText = Money.pct(a.goldPct, 1))
        }
        SectionCard(title = stringResource(R.string.assumptions_other)) {
            LabeledSlider(stringResource(R.string.a_inflation), a.inflationPct.toFloat(), { a = a.copy(inflationPct = it.toDouble()) }, 4f..8f, steps = 15, valueText = Money.pct(a.inflationPct, 2))
            Text(stringResource(R.string.a_inflation_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LabeledSlider(stringResource(R.string.a_swr), a.swrPct.toFloat(), { a = a.copy(swrPct = it.toDouble()) }, 2.5f..4.5f, steps = 7, valueText = Money.pct(a.swrPct, 2))
            Text(stringResource(R.string.a_swr_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LabeledSlider(stringResource(R.string.a_step_up), a.stepUpPct.toFloat(), { a = a.copy(stepUpPct = it.toDouble()) }, 0f..20f, steps = 19, valueText = Money.pct(a.stepUpPct, 0))
            LabeledSlider(stringResource(R.string.a_spread_down), a.spreadDownPp.toFloat(), { a = a.copy(spreadDownPp = it.toDouble()) }, 0f..6f, steps = 11, valueText = Money.pct(a.spreadDownPp, 1))
            LabeledSlider(stringResource(R.string.a_spread_up), a.spreadUpPp.toFloat(), { a = a.copy(spreadUpPp = it.toDouble()) }, 0f..6f, steps = 11, valueText = Money.pct(a.spreadUpPp, 1))
        }
        Text(stringResource(R.string.assumptions_sources), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.setAssumptions(a); nav.back() }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text(stringResource(R.string.save)) }
            OutlinedButton(onClick = { a = Assumptions() }, modifier = Modifier.heightIn(min = 52.dp)) { Text(stringResource(R.string.reset)) }
        }
    }
}

val AssumptionsSaver = androidx.compose.runtime.saveable.listSaver<Assumptions, Double>(
    save = { listOf(it.equityPct, it.lockedDebtPct, it.liquidPct, it.goldPct, it.inflationPct, it.stepUpPct, it.swrPct, it.spreadDownPp, it.spreadUpPp) },
    restore = { Assumptions(it[0], it[1], it[2], it[3], it[4], it[5], it[6], it[7], it[8]) },
)

@Composable
fun RemindersScreen(nav: AppNav, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val list by vm.reminders.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var title by rememberSaveable { mutableStateOf("") }
    var days by rememberSaveable { mutableStateOf("30") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) vm.setRemindersEnabled(true) }
    SubScreen(title = stringResource(R.string.reminders_title), nav = nav) {
        Text(stringResource(R.string.reminders_intro), style = MaterialTheme.typography.bodyMedium)
        SwitchRow(stringResource(R.string.reminders_enable), s?.remindersEnabled == true, { on ->
            if (on && Build.VERSION.SDK_INT >= 33 && !NotificationChannels.canPost(ctx)) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.setRemindersEnabled(on)
        }, stringResource(R.string.reminders_enable_hint))
        HorizontalDivider()
        list.forEach { r ->
            SectionCard(title = r.title, trailing = { Switch(checked = r.enabled, onCheckedChange = { vm.toggleReminder(r, it) }) }) {
                InfoRow(stringResource(R.string.reminder_every), stringResource(R.string.days_n, r.intervalDays))
                InfoRow(stringResource(R.string.reminder_next), if (r.enabled) formatDate(r.nextFireAtEpochDay) else "—")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7, 30, 91, 365).forEach { d -> FilterChip(selected = r.intervalDays == d, onClick = { vm.setReminderInterval(r, d) }, label = { Text(stringResource(R.string.days_n, d)) }, modifier = Modifier.heightIn(min = 48.dp)) }
                }
                if (r.type == "CUSTOM") TextButton(onClick = { vm.deleteReminder(r) }) { Text(stringResource(R.string.remove)) }
            }
        }
        SectionCard(title = stringResource(R.string.reminder_add_custom)) {
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.reminder_title)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            NumberField(stringResource(R.string.reminder_every), days, { days = it }, suffix = stringResource(R.string.days), decimal = false)
            Button(onClick = { if (title.isNotBlank()) { vm.addReminder(title.trim(), days.toIntOrNull()?.coerceIn(1, 730) ?: 30); title = "" } }, enabled = title.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.add)) }
        }
        Text(stringResource(R.string.reminders_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ExportScreen(nav: AppNav, vm: SettingsViewModel = hiltViewModel()) {
    val msg by vm.exportMessage.collectAsStateWithLifecycle()
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> if (uri != null) vm.exportPdf(uri) }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> if (uri != null) vm.exportCsv(uri) }
    SubScreen(title = stringResource(R.string.export_title), nav = nav) {
        Text(stringResource(R.string.export_intro), style = MaterialTheme.typography.bodyMedium)
        SectionCard(title = stringResource(R.string.export_pdf)) {
            Text(stringResource(R.string.export_pdf_body), style = MaterialTheme.typography.bodySmall)
            Button(onClick = { runCatching { pdf.launch("NiveshPath-plan-${java.time.LocalDate.now()}.pdf") }.onFailure { vm.exportMessage.value = "NO_PICKER" } }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.export_pdf)) }
        }
        SectionCard(title = stringResource(R.string.export_csv)) {
            Text(stringResource(R.string.export_csv_body), style = MaterialTheme.typography.bodySmall)
            Button(onClick = { runCatching { csv.launch("NiveshPath-data-${java.time.LocalDate.now()}.csv") }.onFailure { vm.exportMessage.value = "NO_PICKER" } }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.export_csv)) }
        }
        msg?.let {
            Text(when (it) { "PDF_OK" -> stringResource(R.string.export_done_pdf); "CSV_OK" -> stringResource(R.string.export_done_csv); else -> stringResource(R.string.export_failed, it) }, color = if (it.endsWith("OK")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        }
        Text(stringResource(R.string.illustrative_only), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PrivacyScreen(nav: AppNav) {
    SubScreen(title = stringResource(R.string.privacy_title), nav = nav) {
        Text(stringResource(R.string.privacy_body1), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.privacy_body2), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.privacy_body3), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.privacy_body4), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun AboutScreen(nav: AppNav, vm: SettingsViewModel = hiltViewModel()) {
    val m by vm.manifest.collectAsStateWithLifecycle()
    SubScreen(title = stringResource(R.string.about_title), nav = nav) {
        Text(stringResource(R.string.app_name) + " " + APP_VERSION, style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodyMedium)
        SectionCard(title = stringResource(R.string.about_compliance)) { Text(stringResource(R.string.about_compliance_body), style = MaterialTheme.typography.bodySmall) }
        SectionCard(title = stringResource(R.string.about_data)) {
            m?.let { DataStamp(it.asOfDate, false) }
            m?.assets?.forEach { a -> Text("${a.name}: ${a.sources.joinToString()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        SectionCard(title = stringResource(R.string.about_licences)) { Text(stringResource(R.string.about_licences_body), style = MaterialTheme.typography.bodySmall) }
    }
}
