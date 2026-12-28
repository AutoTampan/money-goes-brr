package app.moneygoesbrr.text

import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.PartResult
import java.time.LocalDate

private val TODAY = wholeWords("today|hari ini")
private val YESTERDAY = wholeWords("yesterday|kemarin|kemaren")
private val CURRENCY = wholeWords("rp|rupiah|idr")
private val GOT_PAID = wholeWords("got paid")
private val AND = wholeWords("and|dan")
/** Dates such as "25/12", "on 24", "the 24th" and "the day before yesterday". */
private val DATE = Regex(
    """\d{1,4}[/-]\d{1,2}|(?<!\p{L})on\s+(?:the\s+)?\d|\d(?:st|nd|rd|th)(?!\p{L})|day before|tadi malam""",
    RegexOption.IGNORE_CASE,
)
/** "rent 1jt 200", and not "rent 1jt 200rb", which has two amounts. */
private val MILLION_AND_MORE = Regex("""\d\s*(?:jt|juta)\s+\d{3}(?![\p{L}\d.,/]|\s*(?:k|rb|ribu)(?!\p{L}))""", RegexOption.IGNORE_CASE)
private val LEFTOVER_FOR = Regex("""\s+(?:for|seharga)$""", RegexOption.IGNORE_CASE)
private val WORD = Regex("""[\p{L}\d]+""")
private val EDGES = charArrayOf(' ', ',', '.', ';', ':', '-', '=', '@')

private fun wholeWords(options: String) =
    Regex("""(?<![\p{L}\d])(?:$options)(?![\p{L}\d])""", RegexOption.IGNORE_CASE)

/** Whether [part] says today or yesterday. */
fun namesADay(part: String): Boolean = TODAY.containsMatchIn(part) || YESTERDAY.containsMatchIn(part)

/**
 * Reads simple parts without the AI. It only answers when it is sure.
 *
 * [history] maps a lower-case description to the category it last had.
 */
class LocalParser(private val categories: List<Category>, private val history: Map<String, Long>) {

    fun parse(part: String, today: LocalDate): PartResult {
        val amounts = findAmounts(part)
        // Most likely 1.200.000 is meant, so don't record 1.000.000.
        if (amounts.isEmpty() || MILLION_AND_MORE.containsMatchIn(part)) return PartResult.AskAmount(part)
        val amount = amounts.singleOrNull() ?: return PartResult.NeedsAi(part)

        val withoutAmount = part.replaceRange(amount.range, " ")
        val saysToday = TODAY.containsMatchIn(withoutAmount)
        val saysYesterday = YESTERDAY.containsMatchIn(withoutAmount)
        val description = listOf(TODAY, YESTERDAY, CURRENCY)
            .fold(withoutAmount) { text, word -> text.replace(word, " ") }
            .replace(Regex("""\s+"""), " ").trim(*EDGES)
            .replace(LEFTOVER_FOR, "")
        val words = WORD.findAll(description.lowercase()).map { it.value }.toList()

        val hardToRead = description.isEmpty() ||
            (saysToday && saysYesterday) ||
            DATE.containsMatchIn(part) ||
            words.any { it in AI_WORDS } ||
            // "kopi 15 dan roti 5k" may be two entries.
            (AND.containsMatchIn(description) && words.any { it.all(Char::isDigit) })
        if (hardToRead) return PartResult.NeedsAi(part)

        val category = category(description, words) ?: return PartResult.NeedsAi(part)
        val date = if (saysYesterday) today.minusDays(1) else today
        return PartResult.Ready(
            Draft(amount.value, category.direction, description, category.id, date),
        )
    }

    private fun category(description: String, words: List<String>): Category? {
        history[description.lowercase()]?.let { id ->
            categories.find { it.id == id }?.let { return it }
        }
        if (words.any { it in COMING_IN_WORDS } && words.all { it in COMING_IN_WORDS || it in MONEY_WORDS }) {
            return categories.find { it.isOther && it.direction == Direction.IN }
        }
        val keys = words.mapNotNull { WORDS[it] ?: WORDS[it.removeSuffix("s")] }.toMutableSet()
        val gotPaid = GOT_PAID.containsMatchIn(description)
        if (gotPaid) keys += "salary"
        if ("salary" in keys && !gotPaid && words.any { it in PAYING_WORDS }) return null
        val key = keys.singleOrNull() ?: return null
        val direction = if (key == "salary") Direction.IN else Direction.OUT
        return categories.find { it.builtInKey == key }
            ?: categories.find { it.isOther && it.direction == direction }
    }
}
