package app.moneygoesbrr.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.animation.AnimatedContent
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
import app.moneygoesbrr.data.VoiceLanguage
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.ui.Message
import app.moneygoesbrr.ui.fullTitle
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.CategoryDot
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.LineIcon
import app.moneygoesbrr.ui.parts.PageTitle
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.Pressable
import app.moneygoesbrr.ui.parts.QuestionDialog
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.theme.palette
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val KEY_PAGE = "https://aistudio.google.com/apikey"

/** What every settings page shares: its title, its messages, and one [dialog] at a time over it. */
@Composable
internal fun <T : Any> SettingsPage(
    title: String, model: SettingsViewModel, back: () -> Unit, show: (Message) -> Unit,
    dialog: T?, dialogContent: @Composable (T) -> Unit, content: @Composable () -> Unit,
) {
    LaunchedEffect(model.message) {
        model.message?.let {
            show(Message(it))
            model.messageShown()
        }
    }
    // Screen readers shouldn't reach the page behind a dialog.
    val behind = if (dialog == null) Modifier else Modifier.clearAndSetSemantics { }
    Column(behind.fillMaxSize().safeDrawingPadding()) {
        PageTitle(title, back)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            Arrangement.spacedBy(8.dp),
        ) { content() }
    }
    AnimatedContent(
        dialog, label = "dialog",
        transitionSpec = {
            (fadeIn(tween(200)) + scaleIn(tween(250), 0.94f)) togetherWith
                (fadeOut(tween(150)) + scaleOut(tween(150), 0.97f))
        },
    ) { shown -> if (shown != null) dialogContent(shown) }
}

@Composable
internal fun SettingsPage(
    title: String, model: SettingsViewModel, back: () -> Unit, show: (Message) -> Unit, content: @Composable () -> Unit,
) = SettingsPage<Unit>(title, model, back, show, null, {}, content)

/** [category] is null for a new one. */
private data class CategoryQuestion(val category: Category?)

@Composable
fun CategoriesScreen(model: SettingsViewModel, back: () -> Unit, show: (Message) -> Unit) {
    val categories by model.categories.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf<CategoryQuestion?>(null) }
    SettingsPage("Categories", model, back, show, open, { CategoryDialog(it.category, model) { open = null } }) {
        listOf(Direction.OUT to "Money out", Direction.IN to "Money in").forEach { (direction, title) ->
            Card(Modifier.animateContentSize(), PaddingValues(horizontal = 18.dp, vertical = 12.dp)) {
                Heading(title, Modifier.padding(bottom = 4.dp))
                categories.filter { it.direction == direction }.forEach { category ->
                    if (category.isOther) CategoryLine(category)
                    else Pressable({ open = CategoryQuestion(category) }, shape = RoundedCornerShape(12.dp)) { CategoryLine(category) }
                }
            }
        }
        PillButton("Add category", { open = CategoryQuestion(null) }, Modifier.fillMaxWidth())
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

private enum class KeyDialog { KEY, MODEL }

@Composable
fun GeminiKeyScreen(model: SettingsViewModel, back: () -> Unit, show: (Message) -> Unit) {
    var open by remember { mutableStateOf<KeyDialog?>(null) }
    val links = LocalUriHandler.current
    val close = { open = null }
    SettingsPage("AI", model, back, show, open, { dialog ->
        when (dialog) {
            KeyDialog.KEY -> TextDialog(
                "Gemini key", "Gemini key", "", "Paste your key",
                "Google gives you a free key at aistudio.google.com/apikey.", secret = true,
                onSave = model::saveKey, onClose = close,
                onRemove = if (model.hasKey == true) ({ model.saveKey(null) }) else null,
            )
            KeyDialog.MODEL -> TextDialog(
                "Gemini model", "Model name", model.modelName, "",
                "Leave this as it is, unless Google retires the model. Clear it to go back to the usual one.",
                onSave = model::saveModel, onClose = close,
            )
        }
    }) {
        val hasKey = model.hasKey ?: return@SettingsPage
        Card(Modifier.animateContentSize(), PaddingValues(18.dp, 14.dp)) {
            Text(
                if (hasKey) "The app uses Gemini, with your own key. On the free plan, Google uses what you send it to " +
                    "improve its products. Without the key, the app uses the free AI, which has a daily limit."
                else "The app uses the free AI, which has a daily limit. With your own free key from Google, it uses " +
                    "Gemini instead, and that limit doesn’t count.",
                color = palette.muted, fontSize = 15.sp,
            )
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.spacedBy(8.dp)) {
                // This only fails on a phone without a browser. The address is also in the key dialog.
                if (!hasKey) PillButton("Get a free key", {
                    try { links.openUri(KEY_PAGE) } catch (_: IllegalArgumentException) { }
                }, Modifier.weight(1f))
                PillButton(if (hasKey) "Change key" else "Add key", { open = KeyDialog.KEY }, Modifier.weight(1f), strong = !hasKey)
            }
        }
        if (hasKey) Card(padding = PaddingValues(start = 18.dp, top = 4.dp, end = 10.dp, bottom = 4.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Model: ${model.modelName}", Modifier.weight(1f), color = palette.muted, fontSize = 15.sp)
                TextAction("Edit", { open = KeyDialog.MODEL })
            }
        }
        val voice by model.voice.collectAsStateWithLifecycle()
        Card(padding = PaddingValues(14.dp)) {
            Heading("Voice button", Modifier.padding(start = 4.dp))
            Text(
                "The language you speak. Your phone’s own voice typing listens, and Google’s usually sends the sound to Google.",
                Modifier.padding(start = 4.dp, top = 2.dp, bottom = 10.dp), color = palette.muted, fontSize = 15.sp,
            )
            // Until the first time, neither is chosen.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VoiceLanguage.entries.forEach {
                    PillButton(it.label, { model.chooseVoice(it) }, Modifier.weight(1f), strong = it == voice)
                }
            }
        }
    }
}

private sealed interface RecordsDialog {
    data class Restore(val question: String) : RecordsDialog
    data class Reset(val question: String) : RecordsDialog
}

/** Backup, restore and reset. */
@Composable
fun RecordsScreen(model: SettingsViewModel, back: () -> Unit, show: (Message) -> Unit) {
    val dialog = model.restoreQuestion?.let(RecordsDialog::Restore) ?: model.resetQuestion?.let(RecordsDialog::Reset)
    SettingsPage("Backup and reset", model, back, show, dialog, {
        when (it) {
            is RecordsDialog.Restore ->
                QuestionDialog("Restore backup", it.question, "Replace", model::restore, model::cancelRestore)
            is RecordsDialog.Reset ->
                QuestionDialog("Delete all records?", it.question, "Delete all", model::reset, model::cancelReset)
        }
    }) {
        AutoBackupCard(model)
        BackupCard(model)
        ResetCard(model)
    }
}

@Composable
private fun AutoBackupCard(model: SettingsViewModel) {
    val state by model.autoBackup.collectAsStateWithLifecycle()
    val chooser = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) model.turnOnAutoBackup("$uri")
    }
    // The person picks the place, and Android remembers that this app may write there.
    val choose = { chooser.launch("money-goes-brr-automatic.json") }
    Card(Modifier.animateContentSize(), PaddingValues(14.dp)) {
        Heading("Automatic backup")
        val savedAt = state.savedAt
        Text(
            if (savedAt == null) "Choose a place once, and the app keeps a fresh copy there by itself. With Google Drive, your " +
                "records are safe even if you lose this phone."
            else "Last copy: ${timeOf(savedAt, model.today)}. The app saves a new one when you leave it, if something changed.",
            Modifier.padding(top = 2.dp), color = palette.muted, fontSize = 15.sp,
        )
        if (state.failing) Note("The last try didn’t work. The app tries again by itself. If it keeps failing, choose a new place.")
        if (state.onThisPhone) Note("This copy is on this phone, so it’s lost if the phone is. Google Drive is safer.")
        Row(Modifier.padding(top = 10.dp), Arrangement.spacedBy(8.dp)) {
            if (state.on) {
                PillButton("Change place", choose, Modifier.weight(1f))
                PillButton("Turn off", model::turnOffAutoBackup, Modifier.weight(1f))
            } else PillButton("Choose a place", choose, Modifier.fillMaxWidth(), strong = true)
        }
    }
}

@Composable
private fun Note(text: String) = Text(text, Modifier.padding(top = 8.dp), color = palette.accentText, fontSize = 15.sp)

/** "Today, 27 December, 18:05". */
private fun timeOf(millis: Long, today: LocalDate): String {
    val time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    return "${time.toLocalDate().fullTitle(today)}, ${DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH).format(time)}"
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
        Heading("Backup by hand")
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
