package app.moneygoesbrr.ui.parts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.ui.theme.Red
import app.moneygoesbrr.ui.theme.palette

/** Anything that can be pressed: it shrinks a little under the finger and springs back. */
@Composable
fun Pressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    background: Color = Color.Transparent,
    shape: Shape = CircleShape,
    description: String? = null,
    selected: Boolean? = null,
    clickLabel: String? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.94f else 1f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow), label = "press",
    )
    val alpha by animateFloatAsState(if (enabled) 1f else 0.38f, tween(200), label = "enabled")
    val color by animateColorAsState(background, tween(200), label = "background")
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }
            .clip(shape)
            .background(color)
            .clickable(touches, ripple(), enabled, clickLabel, role = if (selected == null) Role.Button else Role.Tab, onClick = onClick)
            .semantics {
                description?.let { contentDescription = it }
                selected?.let { this.selected = it }
            },
        contentAlignment, content = content,
    )
}

@Composable
fun RoundButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 48.dp,
    background: Color = Color.Transparent,
    tint: Color = palette.ink,
) = Pressable(onClick, modifier.size(size), enabled, background, description = description) {
    LineIcon(icon, tint = tint)
}

/** Things that share a line at the normal text size need a line each with large text. */
@Composable
internal fun largeText(): Boolean = LocalDensity.current.fontScale > 1.25f

/** Makes one line of text smaller than [most] when it doesn't fit, such as with large text on a small phone. */
internal fun shrinking(most: TextUnit) = TextAutoSize.StepBased(minOf(8.sp, most, compareBy { it.value }), most, 0.5.sp)

/** [strong] buttons are red. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    enabled: Boolean = true,
    height: Dp = 48.dp,
) = Pressable(
    onClick, modifier.heightIn(min = height), enabled, if (strong) Red else palette.raised,
) {
    Text(
        text, Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        color = if (strong) Color.White else palette.ink, autoSize = shrinking(LocalTextStyle.current.fontSize),
        fontWeight = FontWeight.Medium, maxLines = 1,
    )
}

@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    Pressable(onClick, modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) {
        Text(text, Modifier.padding(horizontal = 8.dp), palette.accentText, fontWeight = FontWeight.Medium, softWrap = false)
    }

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, background: Color = palette.raised) {
    val color by animateColorAsState(if (selected) Color.White else palette.ink, tween(200), label = "chip")
    Pressable(
        onClick, Modifier.heightIn(min = 44.dp), background = if (selected) Red else background, selected = selected,
    ) { Text(text, Modifier.padding(horizontal = 16.dp), color, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** A row of choices with a red marker that slides to the chosen one. */
@Composable
fun <T> Segments(
    options: List<Pair<T, String>>,
    chosen: T,
    onChoose: (T) -> Unit,
    modifier: Modifier = Modifier,
    background: Color = palette.raised,
) {
    val index = options.indexOfFirst { it.first == chosen }.coerceAtLeast(0)
    val position by animateFloatAsState(
        index.toFloat(), spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow), label = "segment",
    )
    Box(modifier.fillMaxWidth().height(54.dp).background(background, CircleShape).padding(4.dp)) {
        Box(
            Modifier.fillMaxHeight().layout { measurable, constraints ->
                val width = constraints.maxWidth / options.size
                val marker = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    marker.placeRelative((width * position).toInt(), 0)
                }
            }.background(Red, CircleShape),
        )
        Row {
            options.forEach { (value, label) ->
                val color by animateColorAsState(
                    if (value == chosen) Color.White else palette.ink, tween(200), label = "segment text",
                )
                Pressable({ onChoose(value) }, Modifier.weight(1f).fillMaxHeight(), selected = value == chosen) {
                    Text(
                        label, Modifier.padding(horizontal = 6.dp), color, autoSize = shrinking(LocalTextStyle.current.fontSize),
                        fontWeight = FontWeight.Medium, maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun Card(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    color: Color = palette.card,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.fillMaxWidth().cardShadow(shape).background(color, shape).padding(padding),
        content = content,
    )
}

/** Light cards need a faint shadow to stand out. Dark ones don't. */
@Composable
fun Modifier.cardShadow(shape: Shape): Modifier = if (palette.dark) this else shadow(1.dp, shape)

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, fontSize = 18.sp, fontWeight = FontWeight.Medium)

@Composable
fun PageTitle(text: String, onBack: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, end = 16.dp, bottom = 10.dp),
    Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
) {
    RoundButton(Icons.Left, "Back", onBack)
    Text(text, Modifier.semantics { heading() }, fontSize = 22.sp, fontWeight = FontWeight.Medium)
}

/** Room for a few hundred entries at once. */
const val MOST_TYPED = 5_000

/** A text field without decoration. [label] is what screen readers say. */
@Composable
fun PlainField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    style: TextStyle = LocalTextStyle.current,
    readOnly: Boolean = false,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    onDone: (() -> Unit)? = null,
    transformation: VisualTransformation = VisualTransformation.None,
) = BasicTextField(
    // A huge text pasted by mistake would freeze the app. It is refused whole, because half an amount is a wrong one.
    value, { if (it.length <= MOST_TYPED || it.length < value.length) onChange(it) },
    modifier.widthIn(min = 48.dp).semantics { contentDescription = label },
    readOnly = readOnly,
    textStyle = style.copy(color = palette.ink),
    keyboardOptions = keyboard,
    keyboardActions = if (onDone == null) KeyboardActions.Default else KeyboardActions { onDone() },
    singleLine = true,
    visualTransformation = transformation,
    cursorBrush = SolidColor(palette.accentText),
    decorationBox = { field ->
        Box(contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    placeholder, color = palette.muted, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    autoSize = shrinking(if (style.fontSize.isSpecified) style.fontSize else LocalTextStyle.current.fontSize),
                )
            }
            field()
        }
    },
)
