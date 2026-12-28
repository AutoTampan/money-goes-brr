package app.moneygoesbrr.ui.parts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import app.moneygoesbrr.ui.theme.palette

/**
 * A card over a dimmed page. It is part of the page, not a window of its own, so it can
 * move in and out smoothly. A tap outside or the back gesture closes it. It stays above the
 * keyboard, so everything but the buttons belongs in a [DialogBody], which scrolls when there is little room.
 */
@Composable
fun AppDialog(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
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
            Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(12.dp), content = content)
        }
    }
}

/** The part of an [AppDialog] that scrolls, so that the buttons under it always fit. */
@Composable
fun ColumnScope.DialogBody(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp), content = content,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogButtons(
    onCancel: () -> Unit, main: String, onMain: () -> Unit, ready: Boolean = true,
    extra: @Composable () -> Unit = {},
) = FlowRow(
    // With large text, the extra button gets a line of its own.
    Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp),
) {
    Box { extra() }
    Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp, Alignment.End)) {
        PillButton("Cancel", onCancel)
        PillButton(main, onMain, strong = true, enabled = ready)
    }
}

@Composable
fun DialogField(
    value: String, onChange: (String) -> Unit, label: String, placeholder: String, onDone: () -> Unit,
    secret: Boolean = false, number: Boolean = false,
    transformation: VisualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
) = Box(
    Modifier.fillMaxWidth().background(palette.raised, RoundedCornerShape(16.dp))
        .heightIn(min = 52.dp).padding(horizontal = 16.dp),
    Alignment.CenterStart,
) {
    PlainField(
        value, onChange, label, Modifier.fillMaxWidth(), placeholder,
        keyboard = KeyboardOptions(
            keyboardType = when {
                secret -> KeyboardType.Password
                number -> KeyboardType.Number
                else -> KeyboardType.Text
            },
            imeAction = ImeAction.Done,
        ),
        onDone = onDone,
        transformation = transformation,
    )
}

@Composable
fun QuestionDialog(title: String, question: String, action: String, onYes: () -> Unit, onClose: () -> Unit) =
    AppDialog(title, onClose) {
        DialogBody { Text(question) }
        DialogButtons(onClose, action, onYes)
    }
