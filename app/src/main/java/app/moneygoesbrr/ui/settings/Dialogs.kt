package app.moneygoesbrr.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.PlainField
import app.moneygoesbrr.ui.parts.Segments
import app.moneygoesbrr.ui.theme.palette
import kotlinx.coroutines.launch

/**
 * A card over a dimmed page. It is part of the page, not a window of its own, so it can
 * move in and out smoothly. A tap outside or the back gesture closes it.
 */
@Composable
private fun AppDialog(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(onBack = onClose)
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(onClose) { detectTapGestures { onClose() } }
            .semantics { paneTitle = title; isTraversalGroup = true }
            .safeDrawingPadding().padding(20.dp),
        Alignment.Center,
    ) {
        Card(Modifier.widthIn(max = 420.dp).pointerInput(Unit) { detectTapGestures { } }, PaddingValues(20.dp)) {
            Heading(title)
            Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(12.dp)) { content() }
        }
    }
}

@Composable
private fun Buttons(
    onCancel: () -> Unit, main: String, onMain: () -> Unit, ready: Boolean = true,
    extra: @Composable () -> Unit = {},
) = Row(
    Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
) {
    extra()
    Spacer(Modifier.weight(1f))
    PillButton("Cancel", onCancel)
    PillButton(main, onMain, strong = true, enabled = ready)
}

@Composable
private fun Field(
    value: String, onChange: (String) -> Unit, label: String, placeholder: String, onDone: () -> Unit,
    secret: Boolean = false,
) = Box(
    Modifier.fillMaxWidth().background(palette.raised, RoundedCornerShape(16.dp))
        .heightIn(min = 52.dp).padding(horizontal = 16.dp),
    Alignment.CenterStart,
) {
    PlainField(
        value, onChange, label, Modifier.fillMaxWidth(), placeholder,
        keyboard = KeyboardOptions(
            keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text, imeAction = ImeAction.Done,
        ),
        onDone = onDone,
        transformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
    )
}

@Composable
fun QuestionDialog(title: String, question: String, action: String, onYes: () -> Unit, onClose: () -> Unit) =
    AppDialog(title, onClose) {
        Text(question)
        Buttons(onClose, action, onYes)
    }

@Composable
fun TextDialog(
    title: String, label: String, start: String, placeholder: String, help: String,
    secret: Boolean = false, onSave: (String) -> Unit, onClose: () -> Unit, onRemove: (() -> Unit)? = null,
) = AppDialog(title, onClose) {
    // The key isn't kept in saved state, because Android writes that to storage.
    var value by remember { mutableStateOf(start) }
    val ready = !secret || value.isNotBlank()
    val save = { if (ready) { onSave(value); onClose() } }
    Field(value, { value = it }, label, placeholder, save, secret)
    Text(help, color = palette.muted, fontSize = 15.sp)
    Buttons(onClose, "Save", save, ready) {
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
            Text("Its entries will move to Other.")
            Buttons(onClose, "Delete", { model.deleteCategory(category.id); onClose() })
        }
        return
    }
    AppDialog(if (category == null) "New category" else "Edit category", onClose) {
        if (category == null) {
            Segments(
                listOf(Direction.OUT to "Money out", Direction.IN to "Money in"), direction, { direction = it },
            )
        }
        Field(name, { name = it; problem = null }, "Name", "Name", save)
        AnimatedContent(problem, label = "problem") { text ->
            if (text != null) Text(text, color = palette.accentText, fontSize = 15.sp)
        }
        Buttons(onClose, "Save", save) {
            if (category != null) PillButton("Delete", { deleting = true })
        }
    }
}
