package app.moneygoesbrr.ui.parts

import android.os.Build
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import app.moneygoesbrr.text.findAmounts

/** Whether the person has hidden their amounts with the eye button. */
val LocalAmountsHidden = compositionLocalOf { false }

private const val AMOUNT = "amount"
private val RUPIAH = Regex("""Rp\s?\d[\d.,]*(?<=\d)(?:\s?(?:juta|jt|ribu|rb|k)(?!\p{L}))?""", RegexOption.IGNORE_CASE)

private fun amountsIn(text: String): List<IntRange> =
    (RUPIAH.findAll(text).map { it.range } + findAmounts(text).map { it.range })
        .sortedWith(compareBy({ it.first }, { -it.last }))
        .fold(emptyList()) { kept, range -> if (kept.isEmpty() || range.first > kept.last().last) kept + listOf(range) else kept }

/**
 * Text that may hold amounts. When they are hidden, each one becomes the same blurred shape. The real
 * digits are never drawn, so neither the blur nor its length gives them away.
 */
@Composable
fun MoneyText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    hidden: Boolean = LocalAmountsHidden.current,
) {
    val amounts = if (hidden) amountsIn(text) else emptyList()
    if (amounts.isEmpty()) {
        // Never cut off an amount: "Rp1.380.000" without its end is another amount.
        val most = if (fontSize.isSpecified) fontSize else LocalTextStyle.current.fontSize
        Text(
            text, modifier, color, autoSize = if (maxLines == 1) shrinking(most) else null, fontSize = fontSize,
            fontWeight = fontWeight, textAlign = textAlign, maxLines = maxLines,
        )
        return
    }
    val shown = buildAnnotatedString {
        var next = 0
        amounts.forEach { range ->
            append(text, next, range.first)
            appendInlineContent(AMOUNT, "hidden amount")
            next = range.last + 1
        }
        append(text, next, text.length)
    }
    val style = LocalTextStyle.current.merge(color = color, fontSize = fontSize, fontWeight = fontWeight)
    val shape = InlineTextContent(Placeholder(5.2.em, 1.15.em, PlaceholderVerticalAlign.TextCenter)) {
        // Phones before Android 12 can't blur.
        val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val radius = with(LocalDensity.current) { (style.fontSize.toPx() * 0.42f).toDp() }
        Text(
            if (canBlur) "Rp888.888" else "••••••",
            Modifier.clearAndSetSemantics { }
                .then(if (canBlur) Modifier.blur(maxOf(radius, 4.dp), BlurredEdgeTreatment.Unbounded) else Modifier),
            style = style.copy(lineHeight = 1.15.em), maxLines = 1, softWrap = false,
        )
    }
    Text(
        shown, modifier, color, fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign,
        maxLines = maxLines, inlineContent = mapOf(AMOUNT to shape),
    )
}
