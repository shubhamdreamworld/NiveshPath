package com.biofield.investplanner.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.biofield.investplanner.calc.Assumptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_prefs")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val language: String = "en",
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val appLock: Boolean = false,
    val indianGrouping: Boolean = true,
    val hideBalances: Boolean = false,
    val disclaimerAccepted: Boolean = false,
    val onboardingDone: Boolean = false,
    val remindersEnabled: Boolean = false,
    val assumptions: Assumptions = Assumptions(),
    val skippedGates: Set<String> = emptySet(),
    val seenTriggers: Set<String> = emptySet(),
    val diagnosticLevel: Int = -1,
    val lastSnapshotMonth: String = "",
    val installedAt: Long = 0L,
)

@Singleton
class UserPrefs @Inject constructor(@ApplicationContext private val context: Context) {
    private object K {
        val language = stringPreferencesKey("language")
        val theme = stringPreferencesKey("theme")
        val dynamic = booleanPreferencesKey("dynamic")
        val lock = booleanPreferencesKey("lock")
        val indian = booleanPreferencesKey("indian_grouping")
        val hide = booleanPreferencesKey("hide_balances")
        val disclaimer = booleanPreferencesKey("disclaimer_accepted")
        val onboarding = booleanPreferencesKey("onboarding_done")
        val reminders = booleanPreferencesKey("reminders_enabled")
        val eq = doublePreferencesKey("a_equity"); val locked = doublePreferencesKey("a_locked"); val liquid = doublePreferencesKey("a_liquid")
        val gold = doublePreferencesKey("a_gold"); val infl = doublePreferencesKey("a_infl"); val stepUp = doublePreferencesKey("a_stepup")
        val swr = doublePreferencesKey("a_swr"); val down = doublePreferencesKey("a_down"); val up = doublePreferencesKey("a_up")
        val gates = stringSetPreferencesKey("skipped_gates")
        val triggers = stringSetPreferencesKey("seen_triggers")
        val diag = intPreferencesKey("diagnostic_level")
        val snapshot = stringPreferencesKey("last_snapshot_month")
        val installed = longPreferencesKey("installed_at")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        val d = Assumptions()
        Settings(
            language = p[K.language] ?: "en",
            theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            dynamicColor = p[K.dynamic] ?: true,
            appLock = p[K.lock] ?: false,
            indianGrouping = p[K.indian] ?: true,
            hideBalances = p[K.hide] ?: false,
            disclaimerAccepted = p[K.disclaimer] ?: false,
            onboardingDone = p[K.onboarding] ?: false,
            remindersEnabled = p[K.reminders] ?: false,
            assumptions = Assumptions(
                equityPct = p[K.eq] ?: d.equityPct, lockedDebtPct = p[K.locked] ?: d.lockedDebtPct, liquidPct = p[K.liquid] ?: d.liquidPct,
                goldPct = p[K.gold] ?: d.goldPct, inflationPct = p[K.infl] ?: d.inflationPct, stepUpPct = p[K.stepUp] ?: d.stepUpPct,
                swrPct = p[K.swr] ?: d.swrPct, spreadDownPp = p[K.down] ?: d.spreadDownPp, spreadUpPp = p[K.up] ?: d.spreadUpPp,
            ),
            skippedGates = p[K.gates] ?: emptySet(),
            seenTriggers = p[K.triggers] ?: emptySet(),
            diagnosticLevel = p[K.diag] ?: -1,
            lastSnapshotMonth = p[K.snapshot] ?: "",
            installedAt = p[K.installed] ?: 0L,
        )
    }

    suspend fun setLanguage(v: String) = context.dataStore.edit { it[K.language] = v }
    suspend fun setTheme(v: ThemeMode) = context.dataStore.edit { it[K.theme] = v.name }
    suspend fun setDynamicColor(v: Boolean) = context.dataStore.edit { it[K.dynamic] = v }
    suspend fun setAppLock(v: Boolean) = context.dataStore.edit { it[K.lock] = v }
    suspend fun setIndianGrouping(v: Boolean) = context.dataStore.edit { it[K.indian] = v }
    suspend fun setHideBalances(v: Boolean) = context.dataStore.edit { it[K.hide] = v }
    suspend fun setDisclaimerAccepted(v: Boolean) = context.dataStore.edit { it[K.disclaimer] = v }
    suspend fun setOnboardingDone(v: Boolean) = context.dataStore.edit { it[K.onboarding] = v; if (it[K.installed] == null) it[K.installed] = System.currentTimeMillis() }
    suspend fun setRemindersEnabled(v: Boolean) = context.dataStore.edit { it[K.reminders] = v }
    suspend fun setDiagnosticLevel(v: Int) = context.dataStore.edit { it[K.diag] = v }
    suspend fun setLastSnapshotMonth(v: String) = context.dataStore.edit { it[K.snapshot] = v }
    suspend fun skipGate(gate: String) = context.dataStore.edit { it[K.gates] = (it[K.gates] ?: emptySet()) + gate }
    suspend fun markTriggerSeen(t: String) = context.dataStore.edit { it[K.triggers] = (it[K.triggers] ?: emptySet()) + t }
    suspend fun setAssumptions(a: Assumptions) = context.dataStore.edit {
        it[K.eq] = a.equityPct; it[K.locked] = a.lockedDebtPct; it[K.liquid] = a.liquidPct; it[K.gold] = a.goldPct
        it[K.infl] = a.inflationPct; it[K.stepUp] = a.stepUpPct; it[K.swr] = a.swrPct; it[K.down] = a.spreadDownPp; it[K.up] = a.spreadUpPp
    }
    suspend fun clearAll() = context.dataStore.edit { it.clear() }
}
