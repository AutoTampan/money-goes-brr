package app.moneygoesbrr.text

import app.moneygoesbrr.model.MAX_AMOUNT
import java.math.BigDecimal

data class AmountMatch(val value: Long, val range: IntRange)

private val AMOUNT = Regex(
    // Not inside a word, a longer number, a date or a negative number.
    """(?<![\p{L}\d/])(?<!\d[.,])(?<!(?:^|[\s\d])-)""" +
        """(rp\.?\s*)?(\d++(?:[.,]\d++)*+)(?:\s*(k|rb|ribu|jt|juta))?""" +
        """(?=rupiah|idr|(?![\p{L}\d/]|[.,]\d))""",
    RegexOption.IGNORE_CASE,
)
private val PLAIN = Regex("""\d+""")
private val THOUSANDS = Regex("""\d{1,3}(?:(?:\.\d{3})+|(?:,\d{3})+)""")
private val DECIMAL = Regex("""\d+(?:[.,]\d{1,2})?""")

/** Finds the amounts in [text]. Numbers that could mean something else are left out. */
fun findAmounts(text: String): List<AmountMatch> = AMOUNT.findAll(text).mapNotNull { match ->
    val (prefix, number, unit) = match.destructured
    amount(number, unit.lowercase(), hasPrefix = prefix.isNotEmpty())
        ?.let { AmountMatch(it, match.range) }
}.toList()

private fun amount(number: String, unit: String, hasPrefix: Boolean): Long? {
    val value = when {
        unit.isNotEmpty() -> {
            if (!DECIMAL.matches(number)) return null
            val times = if (unit == "jt" || unit == "juta") 1_000_000L else 1_000L
            BigDecimal(number.replace(',', '.')) * BigDecimal(times)
        }
        PLAIN.matches(number) || THOUSANDS.matches(number) ->
            BigDecimal(number.filter(Char::isDigit))
        else -> return null
    }
    val lowest = if (unit.isEmpty() && !hasPrefix) 1_000L else 1L
    if (value < BigDecimal(lowest) || value > BigDecimal(MAX_AMOUNT)) return null
    return value.toLong()
}

/** The amount as people write it in Indonesia, such as `Rp15.000`. */
fun formatRupiah(amount: Long): String = "Rp" + groupThousands(amount)

fun groupThousands(amount: Long): String =
    amount.toString().reversed().chunked(3).joinToString(".").reversed()
