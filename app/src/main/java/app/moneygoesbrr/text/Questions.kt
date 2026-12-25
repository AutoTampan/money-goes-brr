package app.moneygoesbrr.text

private const val START = """(?<![\p{L}\d])"""
private const val END = """(?![\p{L}\d])"""

private val ASKING = Regex(
    // "how much", "can i", "should we". "can of coke 10k" is not a question.
    """\?|^\s*(?:how|what|when|why|where|is it|will i|am i|do i|did i)$END""" +
        """|$START(?:can|could|should|may) (?:i|we)$END""" +
        """|$START(?:afford|worth it|good idea|bisa|boleh|bolehkah|bisakah|cukup|cukupkah|gimana|gmn|bagaimana""" +
        """|gmna|berapa|kenapa|apakah|sebaiknya|mending|saran|advice|tips|on track)$END""" +
        """|$START(?:ga|gak|gk|ngga|nggak|enggak|engga) (?:ya|sih)$END""",
    RegexOption.IGNORE_CASE,
)
private val ABOUT_THE_MONTH = Regex(
    """$START(?:my (?:month|spending|money|budget)|keuangan|pengeluaran|uangku|uang saya|check-?up)$END""",
    RegexOption.IGNORE_CASE,
)

/** Whether [line] may be a question, so it must not be saved before the AI has looked at it. */
fun looksLikeQuestion(line: String): Boolean =
    ASKING.containsMatchIn(line) || (ABOUT_THE_MONTH.containsMatchIn(line) && findAmounts(line).isEmpty())
