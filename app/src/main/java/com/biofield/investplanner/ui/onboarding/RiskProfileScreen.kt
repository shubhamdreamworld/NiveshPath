package com.biofield.investplanner.ui.onboarding

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.biofield.investplanner.R
import com.biofield.investplanner.calc.RiskScore
import com.biofield.investplanner.data.db.ProfileDao
import com.biofield.investplanner.data.db.ProfileEntity
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.NumberField
import com.biofield.investplanner.ui.common.SectionCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RiskProfileViewModel @Inject constructor(private val dao: ProfileDao) : ViewModel() {
    val profile = dao.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun save(answers: List<Int>, horizon: Int, stability: Int) {
        viewModelScope.launch {
            val p = dao.get() ?: ProfileEntity()
            dao.upsert(p.copy(riskBand = RiskScore.finalBand(answers, horizon, stability), riskAnswersJson = answers.joinToString(",", "[", "]"), horizonYears = horizon, incomeStability = stability, riskTakenAt = System.currentTimeMillis()))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiskProfileScreen(nav: AppNav, vm: RiskProfileViewModel = hiltViewModel()) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    var answers by rememberSaveable { mutableStateOf(List(8) { 0 }) }
    var horizon by rememberSaveable { mutableStateOf("10") }
    var stability by rememberSaveable { mutableStateOf(2) }
    var loaded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(profile) {
        val p = profile
        if (p != null && !loaded) {
            loaded = true
            val parsed = p.riskAnswersJson.trim('[', ']').split(',').mapNotNull { it.trim().toIntOrNull() }
            if (parsed.size == 8) answers = parsed
            horizon = p.horizonYears.toString(); stability = p.incomeStability
        }
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.risk_title)) }, navigationIcon = { IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) } })
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.risk_intro), style = MaterialTheme.typography.bodyMedium)
            NumberField(stringResource(R.string.field_horizon), horizon, { horizon = it }, suffix = stringResource(R.string.years), decimal = false)
            Text(stringResource(R.string.field_income_stability), style = MaterialTheme.typography.titleSmall)
            androidx.compose.foundation.layout.Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to R.string.stability_low, 2 to R.string.stability_medium, 3 to R.string.stability_high).forEach { (v, label) ->
                    androidx.compose.material3.FilterChip(selected = stability == v, onClick = { stability = v }, label = { Text(stringResource(label)) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            RiskQuestionnaire(answers) { qi, v -> answers = answers.toMutableList().also { it[qi] = v } }
            if (answers.all { it > 0 }) {
                val band = RiskScore.finalBand(answers, horizon.toIntOrNull() ?: 10, stability)
                SectionCard(title = stringResource(R.string.risk_result_title)) {
                    Text(stringResource(R.string.risk_result_band, band, RiskScore.bandLabel(band)), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.risk_tolerance_vs_capacity, RiskScore.toleranceBand(RiskScore.toleranceScore(answers)), RiskScore.capacityBand(horizon.toIntOrNull() ?: 10, stability)), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.risk_limitations), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = { vm.save(answers, horizon.toIntOrNull() ?: 10, stability); nav.back() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.save)) }
            }
        }
    }
}
