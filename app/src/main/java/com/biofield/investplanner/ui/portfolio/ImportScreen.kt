package com.biofield.investplanner.ui.portfolio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biofield.investplanner.R
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.InfoRow
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.SubScreen
import com.biofield.investplanner.ui.common.rupees

@Composable
fun ImportScreen(nav: AppNav, vm: ImportViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.parse(uri) }
    SubScreen(title = stringResource(R.string.import_title), nav = nav) {
        SectionCard(title = stringResource(R.string.import_how_title)) {
            Text(stringResource(R.string.import_how_body), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.import_format), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.import_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        val noPicker = stringResource(R.string.import_no_picker)
        OutlinedButton(onClick = {
            // ACTION_OPEN_DOCUMENT needs a documents provider; report instead of crashing when none is installed.
            runCatching { picker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/vnd.ms-excel", "*/*")) }
                .onFailure { vm.reportError(noPicker) }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.import_pick_file)) }
        s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val p = s.parsed
        if (p != null && !s.done) {
            SectionCard(title = stringResource(R.string.import_preview, s.fileName)) {
                InfoRow(stringResource(R.string.import_layout), p.layout)
                InfoRow(stringResource(R.string.import_rows), p.transactions.size.toString())
                InfoRow(stringResource(R.string.import_skipped), p.skippedRows.toString())
                InfoRow(stringResource(R.string.import_statement_date), p.statementDate?.toString() ?: "—")
                InfoRow(stringResource(R.string.import_schemes), p.transactions.map { it.schemeName }.distinct().size.toString())
                p.transactions.take(5).forEach { t -> Text("${t.date} · ${t.schemeName.take(40)} · ${t.rawType} · ${rupees(t.amount)} · ${"%.3f".format(t.units)} u", style = MaterialTheme.typography.labelSmall) }
                p.errors.take(3).forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary) }
                Button(onClick = { vm.commit() }, enabled = p.transactions.isNotEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.import_commit)) }
            }
        }
        if (s.done) {
            SectionCard(title = stringResource(R.string.import_done_title)) {
                InfoRow(stringResource(R.string.import_imported), s.imported.toString())
                InfoRow(stringResource(R.string.import_duplicates), s.duplicates.toString())
                Button(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.done)) }
            }
        }
    }
}
