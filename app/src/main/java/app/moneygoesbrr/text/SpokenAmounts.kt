package app.moneygoesbrr.text

import app.moneygoesbrr.model.MAX_AMOUNT
import java.math.BigDecimal

/** Small numbers in words, in Indonesian and English. */
private val UNITS: Map<String, Int> = mapOf(
    "satu" to 1, "dua" to 2, "tiga" to 3, "empat" to 4, "lima" to 5, "enam" to 6, "tujuh" to 7, "delapan" to 8, "sembilan" to 9,
    "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9,
)
private val TEENS: Map<String, Int> = mapOf(
    "sepuluh" to 10, "sebelas" to 11, "ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14,
    "fifteen" to 15, "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19,
)
private val TENS: Map<String, Int> = mapOf(
    "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90,
)
private val THOUSAND = setOf("ribu", "rb", "thousand", "k")
private val MILLION = setOf("juta", "jt", "million")

/** "aqua 5 ribu 600 ml" costs 5.000. */
private val MEASURES = setOf("ml", "cc", "l", "liter", "litre", "g", "gr", "gram", "grams", "kg", "km", "m")

private val WORD = Regex("""\d+(?:[.,]\d+)*|\p{L}+""")
private val WHOLE = Regex("""\d{1,3}""")
private val PART = Regex("""\d+[.,]\d{1,2}""")

/**
 * Writes amounts the way the rest of the app reads them. Speech can come back as "kopi lima belas ribu",
 * "coffee 15 thousand" or "rent 1 juta 200 ribu", and they become "kopi 15.000" and "rent 1.200.000". Numbers without
 * thousand or million stay as they are, because "dua kopi" is not an amount.
 */
fun spokenAmounts(text: String): String {
    val words = WORD.findAll(text).toList()
    val out = StringBuilder()
    var copied = 0
    var index = 0
    while (index < words.size) {
        val amount = Reader(text, words, index).amount()
        if (amount == null) {
            index++
            continue
        }
        out.append(text, copied, words[index].range.first).append(groupThousands(amount.first))
        copied = words[amount.second - 1].range.last + 1
        index = amount.second
    }
    return out.append(text, copied, text.length).toString()
}

/** Reads one amount from the word at [at] on. */
private class Reader(private val text: String, private val words: List<MatchResult>, private var at: Int) {
    private val start = at

    /** The next word, if only spaces or a dash are before it. A comma starts something else. */
    private fun word(ahead: Int = 0): String? {
        val match = words.getOrNull(at + ahead) ?: return null
        if (at + ahead > start) {
            val before = text.substring(words[at + ahead - 1].range.last + 1, match.range.first)
            if (before.any { it != ' ' && it != '-' }) return null
        }
        return match.value.lowercase()
    }

    /** The amount, and the place of the word after it. */
    fun amount(): Pair<Long, Int>? {
        var total = BigDecimal.ZERO
        val millions = group(MILLION, "sejuta", 1_000_000)
        if (millions != null) total += millions
        val thousands = group(THOUSAND, "seribu", 1_000)
        if (thousands != null) total += thousands
        if (millions == null && thousands == null) return null
        val end = at
        val rest = small()
        when {
            rest == null || rest.first.toInt() < 100 || rest.first.stripTrailingZeros().scale() > 0 || word() in THOUSAND + MILLION + MEASURES -> at = end
            thousands != null -> total += rest.first
            // In "1 juta 200" it most likely means 1.200.000, so the app has to ask.
            else -> return null
        }
        val value = total.toLong()
        return if (value in 1..MAX_AMOUNT) value to at else null
    }

    /** Something such as "lima belas ribu", or [one] for a single one of them. */
    private fun group(units: Set<String>, one: String, times: Long): BigDecimal? {
        val from = at
        if (word() == one) {
            at++
            return BigDecimal(times)
        }
        // "setengah juta" is half a million, and "satu setengah juta" one and a half.
        val number = if (word() == "setengah") BigDecimal.ZERO else small()?.first
        var half = false
        if (number != null && word() == "setengah") {
            half = true
            at++
        }
        if (number == null || word() !in units) {
            at = from
            return null
        }
        at++
        return (if (half) number + BigDecimal("0.5") else number) * BigDecimal(times)
    }

    /** A number below a thousand, in digits or in words. */
    private fun small(): Pair<BigDecimal, Int>? {
        val first = word() ?: return null
        if (WHOLE.matches(first) || PART.matches(first)) {
            at++
            return BigDecimal(first.replace(',', '.')) to at
        }
        var value = 0
        val from = at
        val hundreds = UNITS[first]
        if (first == "seratus") {
            value = 100
            at++
        } else if (first == "hundred" || (hundreds != null && word(1) in setOf("ratus", "hundred"))) {
            value = (hundreds ?: 1) * 100
            at += if (hundreds == null) 1 else 2
        }
        if (value > 0 && word() == "and" && word(1)?.let { it in UNITS || it in TEENS || it in TENS } == true) at++
        value += belowHundred()
        return if (at == from) null else BigDecimal(value) to at
    }

    private fun belowHundred(): Int {
        val word = word() ?: return 0
        TEENS[word]?.let { at++; return it }
        TENS[word]?.let { tens -> at++; return tens + (word()?.let(UNITS::get)?.also { at++ } ?: 0) }
        val unit = UNITS[word] ?: return 0
        return when (word(1)) {
            "belas" -> { at += 2; 10 + unit }
            "puluh" -> { at += 2; unit * 10 + (word()?.let(UNITS::get)?.also { at++ } ?: 0) }
            else -> { at++; unit }
        }
    }
}
