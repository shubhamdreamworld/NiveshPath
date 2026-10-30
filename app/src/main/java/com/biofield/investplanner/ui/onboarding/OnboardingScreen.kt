package com.biofield.investplanner.ui.onboarding

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biofield.investplanner.LanguageStore
import com.biofield.investplanner.R
import com.biofield.investplanner.calc.RiskScore
import com.biofield.investplanner.data.bundled.BundledData
import com.biofield.investplanner.data.db.ProfileDao
import com.biofield.investplanner.data.db.ProfileEntity
import com.biofield.investplanner.data.db.ReminderDao
import com.biofield.investplanner.data.db.ReminderEntity
import com.biofield.investplanner.data.prefs.UserPrefs
import com.biofield.investplanner.ui.common.MoneyField
import com.biofield.investplanner.ui.common.NumberField
import com.biofield.investplanner.ui.common.SectionCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val prefs: UserPrefs,
    private val profileDao: ProfileDao,
    private val reminderDao: ReminderDao,
    private val bundled: BundledData,
) : ViewModel() {
    fun setLanguage(lang: String) { viewModelScope.launch { prefs.setLanguage(lang) } }

    fun finish(appLock: Boolean, age: Int, takeHome: Double, dependants: Int, answers: List<Int>, horizon: Int, stability: Int, onDone: () -> Unit) {
        viewModelScope.launch {
            val band = RiskScore.finalBand(answers, horizon, stability)
            profileDao.upsert(
                ProfileEntity(
                    age = age, monthlyTakeHome = takeHome, dependants = dependants, riskBand = band,
                    riskAnswersJson = answers.joinToString(",", "[", "]"), horizonYears = horizon, incomeStability = stability,
                    riskTakenAt = System.currentTimeMillis(),
                ),
            )
            if (reminderDao.count() == 0) {
                val seeds = runCatching { bundled.checklists().reminderSeeds }.getOrDefault(emptyList())
                val today = LocalDate.now().toEpochDay()
                seeds.forEach { s -> reminderDao.insert(ReminderEntity(type = s.type, title = s.title, intervalDays = s.ruleDays, nextFireAtEpochDay = today + s.ruleDays, enabled = s.defaultEnabled)) }
            }
            prefs.setAppLock(appLock)
            prefs.setDisclaimerAccepted(true)
            prefs.setOnboardingDone(true)
            onDone()
        }
    }
}

/** Eight Grable–Lytton-style items; every option scored 1–4. Plain language, no double negatives. */
@Composable
fun riskItems(): List<Pair<String, List<String>>> = listOf(
    stringResource(R.string.rq1) to listOf(stringResource(R.string.rq1_a), stringResource(R.string.rq1_b), stringResource(R.string.rq1_c), stringResource(R.string.rq1_d)),
    stringResource(R.string.rq2) to listOf(stringResource(R.string.rq2_a), stringResource(R.string.rq2_b), stringResource(R.string.rq2_c), stringResource(R.string.rq2_d)),
    stringResource(R.string.rq3) to listOf(stringResource(R.string.rq3_a), stringResource(R.string.rq3_b), stringResource(R.string.rq3_c), stringResource(R.string.rq3_d)),
    stringResource(R.string.rq4) to listOf(stringResource(R.string.rq4_a), stringResource(R.string.rq4_b), stringResource(R.string.rq4_c), stringResource(R.string.rq4_d)),
    stringResource(R.string.rq5) to listOf(stringResource(R.string.rq5_a), stringResource(R.string.rq5_b), stringResource(R.string.rq5_c), stringResource(R.string.rq5_d)),
    stringResource(R.string.rq6) to listOf(stringResource(R.string.rq6_a), stringResource(R.string.rq6_b), stringResource(R.string.rq6_c), stringResource(R.string.rq6_d)),
    stringResource(R.string.rq7) to listOf(stringResource(R.string.rq7_a), stringResource(R.string.rq7_b), stringResource(R.string.rq7_c), stringResource(R.string.rq7_d)),
    stringResource(R.string.rq8) to listOf(stringResource(R.string.rq8_a), stringResource(R.string.rq8_b), stringResource(R.string.rq8_c), stringResource(R.string.rq8_d)),
)

@Composable
fun RiskQuestionnaire(answers: List<Int>, onAnswer: (Int, Int) -> Unit) {
    val items = riskItems()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        items.forEachIndexed { qi, (q, opts) ->
            SectionCard(title = "${qi + 1}. $q") {
                opts.forEachIndexed { oi, label ->
                    FilterChip(selected = answers[qi] == oi + 1, onClick = { onAnswer(qi, oi + 1) }, label = { Text(label) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp))
                }
            }
        }
    }
}

@Composable
fun OnboardingScreen(onRecreate: () -> Unit, vm: OnboardingViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    var step by rememberSaveable { mutableStateOf(0) }
    var lang by rememberSaveable { mutableStateOf(LanguageStore.get(ctx)) }
    var accepted by rememberSaveable { mutableStateOf(false) }
    var appLock by rememberSaveable { mutableStateOf(false) }
    var age by rememberSaveable { mutableStateOf("30") }
    var takeHome by rememberSaveable { mutableStateOf("") }
    var dependants by rememberSaveable { mutableStateOf("0") }
    var horizon by rememberSaveable { mutableStateOf("10") }
    var stability by rememberSaveable { mutableStateOf(2) }
    var answers by rememberSaveable { mutableStateOf(List(8) { 0 }) }
    val total = 5

    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LinearProgressIndicator(progress = { (step + 1) / total.toFloat() }, modifier = Modifier.fillMaxWidth())
        when (step) {
            0 -> {
                Text(stringResource(R.string.ob_welcome_title), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.ob_welcome_body), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.ob_choose_language), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilterChip(selected = lang == "en", onClick = { lang = "en" }, label = { Text("English") }, modifier = Modifier.heightIn(min = 48.dp))
                    FilterChip(selected = lang == "hi", onClick = { lang = "hi" }, label = { Text("हिन्दी") }, modifier = Modifier.heightIn(min = 48.dp))
                }
                Button(
                    onClick = {
                        val current = LanguageStore.get(ctx)
                        vm.setLanguage(lang)
                        if (current != lang) { LanguageStore.set(ctx, lang); onRecreate() }
                        step = 1
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(stringResource(R.string.continue_label)) }
            }
            1 -> {
                Text(stringResource(R.string.ob_disclaimer_title), style = MaterialTheme.typography.headlineSmall)
                SectionCard {
                    Text(stringResource(R.string.ob_local_only), style = MaterialTheme.typography.bodyLarge)
                }
                SectionCard {
                    Text(stringResource(R.string.ob_disclaimer_body), style = MaterialTheme.typography.bodyMedium)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
                    Checkbox(checked = accepted, onCheckedChange = { accepted = it })
                    Text(stringResource(R.string.ob_disclaimer_accept), modifier = Modifier.padding(start = 8.dp))
                }
                Button(onClick = { step = 2 }, enabled = accepted, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.continue_label)) }
            }
            2 -> {
                Text(stringResource(R.string.ob_lock_title), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.ob_lock_body), style = MaterialTheme.typography.bodyLarge)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.settings_app_lock), modifier = Modifier.weight(1f))
                    Switch(checked = appLock, onCheckedChange = { appLock = it })
                }
                Button(onClick = { step = 3 }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.continue_label)) }
            }
            3 -> {
                Text(stringResource(R.string.ob_profile_title), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.ob_profile_body), style = MaterialTheme.typography.bodyMedium)
                NumberField(stringResource(R.string.field_age), age, { age = it }, decimal = false)
                MoneyField(stringResource(R.string.field_take_home), takeHome, { takeHome = it }, supporting = stringResource(R.string.field_take_home_hint))
                NumberField(stringResource(R.string.field_dependants), dependants, { dependants = it }, decimal = false)
                NumberField(stringResource(R.string.field_horizon), horizon, { horizon = it }, suffix = stringResource(R.string.years), decimal = false)
                Text(stringResource(R.string.field_income_stability), style = MaterialTheme.typography.titleSmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to R.string.stability_low, 2 to R.string.stability_medium, 3 to R.string.stability_high).forEach { (v, label) ->
                        FilterChip(selected = stability == v, onClick = { stability = v }, label = { Text(stringResource(label)) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Button(onClick = { step = 4 }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.continue_label)) }
            }
            else -> {
                Text(stringResource(R.string.risk_title), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.risk_intro), style = MaterialTheme.typography.bodyMedium)
                RiskQuestionnaire(answers) { qi, v -> answers = answers.toMutableList().also { it[qi] = v } }
                val complete = answers.all { it > 0 }
                if (complete) {
                    val band = RiskScore.finalBand(answers, horizon.toIntOrNull() ?: 10, stability)
                    SectionCard(title = stringResource(R.string.risk_result_title)) {
                        Text(stringResource(R.string.risk_result_band, band, RiskScore.bandLabel(band)), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.risk_limitations), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { step = 3 }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text(stringResource(R.string.back)) }
                    Button(
                        onClick = {
                            vm.finish(appLock, age.toIntOrNull() ?: 30, takeHome.toDoubleOrNull() ?: 0.0, dependants.toIntOrNull() ?: 0,
                                answers.map { if (it == 0) 2 else it }, horizon.toIntOrNull() ?: 10, stability) { }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    ) { Text(stringResource(R.string.ob_finish)) }
                }
                if (!complete) TextButton(onClick = {
                    vm.finish(appLock, age.toIntOrNull() ?: 30, takeHome.toDoubleOrNull() ?: 0.0, dependants.toIntOrNull() ?: 0, List(8) { 2 }, horizon.toIntOrNull() ?: 10, stability) { }
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.ob_skip_risk)) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
