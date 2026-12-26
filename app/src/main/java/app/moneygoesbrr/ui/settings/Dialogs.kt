package app.moneygoesbrr.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.ui.parts.AppDialog
import app.moneygoesbrr.ui.parts.DialogBody
import app.moneygoesbrr.ui.parts.DialogButtons
import app.moneygoesbrr.ui.parts.DialogField
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.Segments
import app.moneygoesbrr.ui.theme.palette
import kotlinx.coroutines.launch

@Composable
fun TextDialog(
    title: String, label: String, start: String, placeholder: String, help: String,
    secret: Boolean = false, onSave: (String) -> Unit, onClose: () -> Unit, onRemove: (() -> Unit)? = null,
) = AppDialog(title, onClose) {
    // The key isn't kept in saved state, because Android writes that to storage.
    var value by remember { mutableStateOf(start) }
    val ready = !secret || value.isNotBlank()
    val save = { if (ready) { onSave(value); onClose() } }
    DialogBody {
        DialogField(value, { value = it }, label, placeholder, save, secret)
        Text(help, color = palette.muted, fontSize = 15.sp)
    }
    DialogButtons(onClose, "Save", save, ready) {
        if (onRemove != null) PillButton("Remove", { onRemove(); onClose() })
    }
}

/** Adds a category, or renames or deletes [category]. */
@Composable
fun CategoryDialog(category: Category?, model: SettingsViewModel, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(category?.name.orEmpty()) }
    var direction by rememberSaveable { mutableStateOf(category?.direction ?: Direction.OUT) }
    var problem by remember { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val save: () -> Unit = {
        scope.launch {
            problem = if (category == null) model.addCategory(name, direction)
                else model.renameCategory(category.id, name)
            if (problem == null) onClose()
        }
    }
    if (deleting && category != null) {
        AppDialog("Delete “${category.name}”?", onClose) {
            DialogBody { Text("Its entries will move to Other.") }
            DialogButtons(onClose, "Delete", { model.deleteCategory(category.id); onClose() })
        }
        return
    }
    AppDialog(if (category == null) "New category" else "Edit category", onClose) {
        DialogBody {
            if (category == null) {
                Segments(
                    listOf(Direction.OUT to "Money out", Direction.IN to "Money in"), direction, { direction = it },
                )
            }
            DialogField(name, { name = it; problem = null }, "Name", "Name", save)
            AnimatedContent(problem, label = "problem") { text ->
                if (text != null) Text(text, color = palette.accentText, fontSize = 15.sp)
            }
        }
        DialogButtons(onClose, "Save", save) {
            if (category != null) PillButton("Delete", { deleting = true })
        }
    }
}
