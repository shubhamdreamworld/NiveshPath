package com.biofield.investplanner.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biofield.investplanner.LanguageStore
import com.biofield.investplanner.calc.Assumptions
import com.biofield.investplanner.data.bundled.BundledData
import com.biofield.investplanner.data.bundled.DataManifest
import com.biofield.investplanner.data.db.AppDatabase
import com.biofield.investplanner.data.db.ReminderDao
import com.biofield.investplanner.data.db.ReminderEntity
import com.biofield.investplanner.data.prefs.Settings
import com.biofield.investplanner.data.prefs.ThemeMode
import com.biofield.investplanner.data.prefs.UserPrefs
import com.biofield.investplanner.export.PlanExporter
import com.biofield.investplanner.work.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: UserPrefs,
    private val db: AppDatabase,
    private val bundled: BundledData,
    private val reminderDao: ReminderDao,
    private val exporter: PlanExporter,
) : ViewModel() {
    val settings: StateFlow<Settings?> = prefs.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val manifest = MutableStateFlow<DataManifest?>(null)
    val reminders = reminderDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val exportMessage = MutableStateFlow<String?>(null)
    init { viewModelScope.launch { manifest.value = runCatching { bundled.manifest() }.getOrNull() } }

    fun setTheme(t: ThemeMode) = viewModelScope.launch { prefs.setTheme(t) }
    fun setDynamic(v: Boolean) = viewModelScope.launch { prefs.setDynamicColor(v) }
    fun setLock(v: Boolean) = viewModelScope.launch { prefs.setAppLock(v) }
    fun setIndian(v: Boolean) = viewModelScope.launch { prefs.setIndianGrouping(v) }
    fun setHide(v: Boolean) = viewModelScope.launch { prefs.setHideBalances(v) }
    fun setLanguage(v: String) = viewModelScope.launch { prefs.setLanguage(v) }
    fun setAssumptions(a: Assumptions) = viewModelScope.launch { prefs.setAssumptions(a) }
    fun setRemindersEnabled(v: Boolean) = viewModelScope.launch {
        prefs.setRemindersEnabled(v)
        if (v) ReminderScheduler.schedule(context) else ReminderScheduler.cancel(context)
    }
    fun toggleReminder(r: ReminderEntity, enabled: Boolean) = viewModelScope.launch { reminderDao.update(r.copy(enabled = enabled, nextFireAtEpochDay = if (enabled && r.nextFireAtEpochDay < LocalDate.now().toEpochDay()) LocalDate.now().toEpochDay() + r.intervalDays else r.nextFireAtEpochDay)) }
    fun setReminderInterval(r: ReminderEntity, days: Int) = viewModelScope.launch { reminderDao.update(r.copy(intervalDays = days, nextFireAtEpochDay = LocalDate.now().toEpochDay() + days)) }
    fun addReminder(title: String, days: Int) = viewModelScope.launch { reminderDao.insert(ReminderEntity(type = "CUSTOM", title = title, intervalDays = days, nextFireAtEpochDay = LocalDate.now().toEpochDay() + days, enabled = true)) }
    fun deleteReminder(r: ReminderEntity) = viewModelScope.launch { reminderDao.delete(r) }

    fun wipeAll(onDone: () -> Unit) = viewModelScope.launch {
        db.wipeAllUserData()
        ReminderScheduler.cancel(context)
        prefs.clearAll()
        // attachBaseContext reads its own SharedPreferences; keep DataStore's language in step so lesson bodies match the UI.
        prefs.setLanguage(LanguageStore.get(context))
        onDone()
    }

    fun exportPdf(uri: Uri) = viewModelScope.launch {
        val indian = settings.value?.indianGrouping ?: true
        exportMessage.value = exporter.writePdf(uri, indian).fold({ "PDF_OK" }, { it.message ?: "PDF_FAIL" })
    }
    fun exportCsv(uri: Uri) = viewModelScope.launch { exportMessage.value = exporter.writeCsv(uri).fold({ "CSV_OK" }, { it.message ?: "CSV_FAIL" }) }
}
