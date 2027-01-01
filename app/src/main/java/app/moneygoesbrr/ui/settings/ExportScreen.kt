package app.moneygoesbrr.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.export.ExportFormat
import app.moneygoesbrr.export.ExportPeriod
import app.moneygoesbrr.ui.Message
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.Segments
import app.moneygoesbrr.ui.theme.palette
import java.io.FileNotFoundException
import java.time.LocalDate
import java.time.YearMonth

private fun fileName(period: ExportPeriod, format: ExportFormat, today: LocalDate) = "money-goes-brr-" + when (period) {
    ExportPeriod.MONTH -> "${YearMonth.from(today)}"
    ExportPeriod.YEAR -> "${today.year}"
    ExportPeriod.ALL -> "all"
} + ".${format.ending}"

/** Puts the entries in a file for a spreadsheet. */
@Composable
fun ExportScreen(model: SettingsViewModel, back: () -> Unit, show: (Message) -> Unit) {
    var period by rememberSaveable { mutableStateOf(ExportPeriod.MONTH) }
    var format by rememberSaveable { mutableStateOf(ExportFormat.EXCEL) }
    val files = LocalContext.current.contentResolver
    val saver = rememberLauncherForActivityResult(CreateDocument(format.type)) { uri ->
        if (uri != null) model.export(period, format) { bytes ->
            (files.openOutputStream(uri, "wt") ?: throw FileNotFoundException()).use { it.write(bytes) }
        }
    }
    SettingsPage("Export", model, back, show) {
        Card(padding = PaddingValues(14.dp)) {
            Heading("Which entries", Modifier.padding(start = 4.dp, bottom = 10.dp))
            Segments(
                listOf(ExportPeriod.MONTH to "This month", ExportPeriod.YEAR to "This year", ExportPeriod.ALL to "All"),
                period, { period = it },
            )
        }
        Card(padding = PaddingValues(14.dp)) {
            Heading("Which file", Modifier.padding(start = 4.dp, bottom = 10.dp))
            Segments(listOf(ExportFormat.EXCEL to "Excel", ExportFormat.CSV to "CSV"), format, { format = it })
            Text(
                if (format == ExportFormat.EXCEL) "A list of your entries, and the totals of each month. It opens in Excel and Google Sheets."
                else "One plain list that almost every program can read. For Excel, choose Excel.",
                Modifier.padding(start = 4.dp, top = 10.dp), color = palette.muted, fontSize = 15.sp,
            )
        }
        Card(padding = PaddingValues(14.dp)) {
            Text(
                "The file shows all your amounts to anyone who opens it. To move to a new phone, use a backup instead: this file can’t be read back in.",
                Modifier.padding(start = 4.dp, bottom = 10.dp), color = palette.muted, fontSize = 15.sp,
            )
            PillButton("Save file", { model.ifAny(period) { saver.launch(fileName(period, format, model.today)) } }, Modifier.fillMaxWidth(), strong = true)
        }
    }
}
