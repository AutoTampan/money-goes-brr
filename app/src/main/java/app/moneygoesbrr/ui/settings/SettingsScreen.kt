package app.moneygoesbrr.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneygoesbrr.data.ThemeChoice
import app.moneygoesbrr.ui.Message
import app.moneygoesbrr.ui.Route
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.LineIcon
import app.moneygoesbrr.ui.parts.Pressable
import app.moneygoesbrr.ui.parts.Segments
import app.moneygoesbrr.ui.parts.largeText
import app.moneygoesbrr.ui.theme.palette
import app.moneygoesbrr.ui.update.VersionCard
import app.moneygoesbrr.widget.SpendingWidget

/** A short list. Everything that takes more than one tap has a page of its own. */
@Composable
fun SettingsScreen(model: SettingsViewModel, open: (Route) -> Unit, back: () -> Unit, show: (Message) -> Unit) {
    val theme by model.theme.collectAsStateWithLifecycle()
    val categories by model.categories.collectAsStateWithLifecycle()
    val autoBackup by model.autoBackup.collectAsStateWithLifecycle()
    val repeats by model.repeats.collectAsStateWithLifecycle()
    // The key page may have changed it.
    LaunchedEffect(Unit) { model.loadKey() }
    SettingsPage("Settings", model, back, show) {
        Rows {
            SettingsRow(Icons.Repeat, "Repeating money", repeats?.let { if (it == 0) "None" else "$it" }) { open(Route.Repeats) }
            SettingsRow(Icons.Tag, "Categories", categories.size.takeIf { it > 0 }?.toString()) { open(Route.Categories) }
        }
        Rows {
            SettingsRow(Icons.Key, "AI", model.hasKey?.let { if (it) "Gemini" else "Free" }) { open(Route.GeminiKey) }
            SettingsRow(
                Icons.Up, "Backup and reset",
                if (autoBackup.failing) "Not working" else if (autoBackup.on) "Automatic" else null,
            ) { open(Route.Records) }
            SettingsRow(Icons.Sheet, "Export to Excel or CSV") { open(Route.Export) }
            // Only where the home screen can take a widget from here. On other phones, it is in the widget list.
            val context = LocalContext.current
            if (remember { SpendingWidget.canAdd(context) }) {
                SettingsRow(Icons.Widget, "Add home screen widget", end = Icons.Plus) { SpendingWidget.add(context) }
            }
        }
        Card(padding = PaddingValues(14.dp)) {
            Heading("Theme", Modifier.padding(start = 4.dp, bottom = 10.dp))
            Segments(
                listOf(ThemeChoice.AUTO to "Auto", ThemeChoice.LIGHT to "Light", ThemeChoice.DARK to "Dark"),
                theme, model::chooseTheme,
            )
        }
        VersionCard(model.version, model.updater)
    }
}

@Composable
private fun Rows(content: @Composable () -> Unit) =
    Card(padding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) { content() }

/** [value] says how it is set now. */
@Composable
private fun SettingsRow(
    icon: ImageVector, title: String, value: String? = null, end: ImageVector = Icons.Right, onClick: () -> Unit,
) = Pressable(onClick, shape = RoundedCornerShape(14.dp)) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 10.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        LineIcon(icon, tint = palette.muted, size = 22.dp)
        val below = largeText()
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp)
            if (value != null && below) Text(value, color = palette.muted, fontSize = 15.sp)
        }
        if (value != null && !below) Text(value, color = palette.muted, fontSize = 15.sp)
        LineIcon(end, tint = palette.muted, size = 18.dp)
    }
}
