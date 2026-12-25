package app.moneygoesbrr.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneygoesbrr.data.ThemeChoice
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.ui.Message
import app.moneygoesbrr.ui.Route
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.CategoryDot
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.LineIcon
import app.moneygoesbrr.ui.parts.PageTitle
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.Pressable
import app.moneygoesbrr.ui.parts.QuestionDialog
import app.moneygoesbrr.ui.parts.RoundButton
import app.moneygoesbrr.ui.parts.Segments
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.parts.cardShadow
import app.moneygoesbrr.ui.theme.palette
import app.moneygoesbrr.ui.update.VersionCard
import app.moneygoesbrr.widget.SpendingWidget
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.InputStream

private const val KEY_PAGE = "https://aistudio.google.com/apikey"

private sealed interface Open {
    data object NewCategory : Open
    data class Edit(val category: Category) : Open
    data object Key : Open
    data object Model : Open
    data class Restore(val question: String) : Open
    data class Reset(val question: String) : Open
}

@Composable
fun SettingsScreen(model: SettingsViewModel, openPage: (Route) -> Unit, back: () -> Unit, show: (Message) -> Unit) {
    val theme by model.theme.collectAsStateWithLifecycle()
    val categories by model.categories.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf<Open?>(null) }
    LaunchedEffect(model.message) {
        model.message?.let {
            show(Message(it))
            model.messageShown()
        }
    }

    val dialog = model.restoreQuestion?.let(Open::Restore) ?: model.resetQuestion?.let(Open::Reset) ?: open
    // Screen readers shouldn't reach the page behind a dialog.
    val behind = if (dialog == null) Modifier else Modifier.clearAndSetSemantics { }
    Column(behind.fillMaxSize().safeDrawingPadding()) {
        PageTitle("Settings", back)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            Card(padding = PaddingValues(14.dp)) {
                Heading("Theme", Modifier.padding(bottom = 10.dp))
                Segments(
                    listOf(ThemeChoice.AUTO to "Auto", ThemeChoice.LIGHT to "Light", ThemeChoice.DARK to "Dark"),
                    theme, model::chooseTheme,
                )
            }
            RepeatsCard { openPage(Route.Repeats) }
            WidgetCard()
            CategoriesCard(categories, { open = Open.NewCategory }) { open = Open.Edit(it) }
            KeyCard(model, { open = Open.Key }) { open = Open.Model }
            BackupCard(model)
            ResetCard(model)
            VersionCard(model.version, model.updater)
        }
    }
    AnimatedContent(
        dialog, label = "dialog",
        transitionSpec = {
            (fadeIn(tween(200)) + scaleIn(tween(250), 0.94f)) togetherWith
                (fadeOut(tween(150)) + scaleOut(tween(150), 0.97f))
        },
    ) { shown -> if (shown != null) SettingsDialog(shown, model) { open = null } }
}

@Composable
private fun SettingsDialog(dialog: Open, model: SettingsViewModel, close: () -> Unit) = when (dialog) {
    Open.NewCategory -> CategoryDialog(null, model, close)
    is Open.Edit -> CategoryDialog(dialog.category, model, close)
    Open.Key -> TextDialog(
        "Gemini key", "Gemini key", "", "Paste your key",
        "Google gives you a free key at aistudio.google.com/apikey.", secret = true,
        onSave = model::saveKey, onClose = close,
        onRemove = if (model.hasKey == true) ({ model.saveKey(null) }) else null,
    )
    Open.Model -> TextDialog(
        "Gemini model", "Model name", model.modelName, "",
        "Leave this as it is, unless Google retires the model. Clear it to go back to the usual one.",
        onSave = model::saveModel, onClose = close,
    )
    is Open.Restore ->
        QuestionDialog("Restore backup", dialog.question, "Replace", model::restore, model::cancelRestore)
    is Open.Reset ->
        QuestionDialog("Delete all records?", dialog.question, "Delete all", model::reset, model::cancelReset)
}

/** Only on phones whose home screen can take a widget from here. On others, it is in the widget list. */
@Composable
private fun WidgetCard() {
    val context = LocalContext.current
    if (!remember { SpendingWidget.canAdd(context) }) return
    Card(padding = PaddingValues(14.dp)) {
        Heading("Home screen widget")
        Text(
            "Shows the ring and how much of your money is spent. It never shows amounts.",
            Modifier.padding(top = 2.dp, bottom = 10.dp), color = palette.muted, fontSize = 15.sp,
        )
        PillButton("Add widget", { SpendingWidget.add(context) }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun RepeatsCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Pressable(onClick, Modifier.cardShadow(shape), background = palette.card, shape = shape) {
        Row(Modifier.fillMaxWidth().padding(18.dp, 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Heading("Repeating money")
                Text("Salary, rent and other things that come every month.", color = palette.muted, fontSize = 15.sp)
            }
            LineIcon(Icons.Right, tint = palette.muted, size = 18.dp)
        }
    }
}

@Composable
private fun CategoriesCard(categories: List<Category>, onAdd: () -> Unit, onEdit: (Category) -> Unit) = Card(
    Modifier.animateContentSize(), PaddingValues(start = 18.dp, top = 4.dp, end = 18.dp, bottom = 8.dp),
) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Heading("Categories")
        RoundButton(Icons.Plus, "Add category", onAdd)
    }
    listOf(Direction.OUT to "Money out", Direction.IN to "Money in").forEach { (direction, title) ->
        Text(title, Modifier.padding(top = 4.dp, bottom = 2.dp), color = palette.muted, fontSize = 14.sp)
        categories.filter { it.direction == direction }.forEach { category ->
            if (category.isOther) CategoryLine(category)
            else Pressable({ onEdit(category) }, shape = RoundedCornerShape(12.dp)) { CategoryLine(category) }
        }
    }
}

@Composable
private fun CategoryLine(category: Category) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    CategoryDot(category, 32.dp)
    Text(category.name, Modifier.weight(1f))
    if (!category.isOther) LineIcon(Icons.Right, tint = palette.muted, size = 18.dp)
}

@Composable
private fun KeyCard(model: SettingsViewModel, onKey: () -> Unit, onModel: () -> Unit) = Card(
    Modifier.animateContentSize(), PaddingValues(start = 18.dp, top = 4.dp, end = 10.dp, bottom = 6.dp),
) {
    var advanced by remember { mutableStateOf(false) }
    val links = LocalUriHandler.current
    val hasKey = model.hasKey ?: return@Card
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Heading("Gemini key")
        TextAction(if (hasKey) "Change" else "Add", onKey)
    }
    Text(
        (if (hasKey) "Key saved." else "The AI needs a free key from Google.") +
            " On the free plan, Google uses what you send it to improve its products.",
        Modifier.padding(end = 8.dp), color = palette.muted, fontSize = 15.sp,
    )
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        // This only fails on a phone without a browser. The address is also in the key dialog.
        TextAction("Get a free key", {
            try { links.openUri(KEY_PAGE) } catch (_: IllegalArgumentException) { }
        })
        TextAction("Advanced", { advanced = !advanced })
    }
    AnimatedVisibility(advanced) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Model: ${model.modelName}", Modifier.weight(1f), color = palette.muted, fontSize = 15.sp)
            TextAction("Edit", onModel)
        }
    }
}

@Composable
private fun BackupCard(model: SettingsViewModel) {
    val files = LocalContext.current.contentResolver
    val saver = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) model.saveBackup { text ->
            val out = files.openOutputStream(uri, "wt") ?: throw FileNotFoundException()
            out.bufferedWriter().use { it.write(text) }
        }
    }
    val opener = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) model.openBackup {
            val input = files.openInputStream(uri) ?: throw FileNotFoundException()
            input.use { it.readAtMost(MAX_BACKUP_BYTES) }.decodeToString()
        }
    }
    Card(padding = PaddingValues(14.dp)) {
        Heading("Backup")
        Text(
            "Saves your total, every entry, your goals and the advice chat to a file. Choose Google Drive to keep it off this phone.",
            Modifier.padding(top = 2.dp, bottom = 10.dp), color = palette.muted, fontSize = 15.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Save backup", { saver.launch("money-goes-brr-${model.today}.json") }, Modifier.weight(1f))
            // Drive and some file apps don't label JSON files as JSON.
            PillButton("Restore", { opener.launch(arrayOf("*/*")) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ResetCard(model: SettingsViewModel) = Card(padding = PaddingValues(14.dp)) {
    Heading("Reset")
    Text(
        "Deletes every entry, your total, your saving goals, your repeating money and the advice chat. Categories, theme " +
            "and Gemini key stay.",
        Modifier.padding(top = 2.dp, bottom = 10.dp), color = palette.muted, fontSize = 15.sp,
    )
    PillButton("Delete all records", model::askReset, Modifier.fillMaxWidth())
}

private const val MAX_BACKUP_BYTES = 50_000_000

/** Stops early on a huge file picked by mistake. The cut text is then refused as a backup. */
private fun InputStream.readAtMost(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (out.size() < limit) {
        val count = read(buffer)
        if (count < 0) break
        out.write(buffer, 0, count)
    }
    return out.toByteArray()
}
