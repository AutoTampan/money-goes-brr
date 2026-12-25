package app.moneygoesbrr.ui.form

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/** Shows plain digits as `Rp15.000` while they are typed. Other text, such as `15k`, stays as it is. */
object RupiahTransformation : VisualTransformation {
    private const val PREFIX = "Rp"

    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        if (digits.isEmpty() || !digits.all { it in '0'..'9' }) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        // A dot goes before every digit that starts a group of three, counted from the end.
        fun dotBefore(index: Int) = index > 0 && (digits.length - index) % 3 == 0
        val shown = buildString {
            append(PREFIX)
            digits.forEachIndexed { index, digit ->
                if (dotBefore(index)) append('.')
                append(digit)
            }
        }
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int) =
                PREFIX.length + offset + (0 until offset).count(::dotBefore)

            override fun transformedToOriginal(offset: Int) =
                (0..digits.length).lastOrNull { originalToTransformed(it) <= offset } ?: 0
        }
        return TransformedText(AnnotatedString(shown), mapping)
    }
}
