package app.moneygoesbrr.text

import app.moneygoesbrr.model.MAX_AMOUNT
import java.math.BigDecimal
import kotlin.math.abs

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
private val YEAR = Regex("20(?!00)\\d\\d")
private val UNCLEAR_UNIT =
    Regex("""\s*(?:m|mio|mn|million|miliar|milyar|thousand|ribuan|jutaan)(?![\p{L}\d])""", RegexOption.IGNORE_CASE)
private val DECIMAL = Regex("""\d+(?:[.,]\d{1,2})?""")

/** Finds the amounts in [text]. Numbers that could mean something else are left out. */
fun findAmounts(text: String): List<AmountMatch> = AMOUNT.findAll(text).mapNotNull { match ->
    val (prefix, number, unit) = match.destructured
    if (unit.isEmpty() && UNCLEAR_UNIT.matchesAt(text, match.range.last + 1)) return@mapNotNull null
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
        // A phone number, or a year.
        number.length > 1 && number.startsWith('0') -> return null
        !hasPrefix && YEAR.matches(number) -> return null
        PLAIN.matches(number) || THOUSANDS.matches(number) ->
            BigDecimal(number.filter(Char::isDigit))
        else -> return null
    }
    // "coffee 15" and "Rp 25" most likely mean thousands, so they are too unclear to record.
    val lowest = if (unit.isNotEmpty()) 1L else if (hasPrefix) 100L else 1_000L
    if (value < BigDecimal(lowest) || value > BigDecimal(MAX_AMOUNT)) return null
    return value.toLong()
}

/** The amount as people write it in Indonesia, such as `Rp15.000`. */
fun formatRupiah(amount: Long): String = (if (amount < 0) "-" else "") + "Rp" + groupThousands(abs(amount))

fun groupThousands(amount: Long): String =
    amount.toString().reversed().chunked(3).joinToString(".").reversed()

/** Reads a field that should hold one amount and nothing else, such as `5k`. */
fun readAmount(text: String): Long? {
    val clean = text.trim()
    return findAmounts(clean).singleOrNull()?.takeIf { it.range == clean.indices }?.value
}

/** Like [readAmount], but plain digits are rupiah too, so `500` is Rp500. */
fun readRupiahField(text: String): Long? {
    val clean = text.trim()
    if (PLAIN.matches(clean)) return clean.toLongOrNull()?.takeIf { it in 1..MAX_AMOUNT }
    return readAmount(clean)
}

/** Reads the total someone has, which may also be nothing at all. */
fun readTotal(text: String): Long? = if (text.trim() == "0") 0 else readRupiahField(text)

private val TRAILING_NUMBER = Regex("""(?:^|\s+)\d[\d.,]*\p{L}{0,4}$""")

/** Removes amounts, and the unclear number in "coffee 15", from a description. */
fun withoutAmounts(text: String): String =
    findAmounts(text).asReversed().fold(text) { rest, match -> rest.replaceRange(match.range, " ") }
        .trim().replace(TRAILING_NUMBER, "").replace(Regex("""\s+"""), " ").trim()
