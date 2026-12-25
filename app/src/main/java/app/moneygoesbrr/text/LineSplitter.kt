package app.moneygoesbrr.text

/** A line break, or a comma that isn't inside a number. */
private val BREAK = Regex("""\R|(?<!\d),|,(?!\d)""")
private val AND = Regex("""\s+(?:and|dan)\s+""", RegexOption.IGNORE_CASE)

/** Splits one typed line into the parts that each describe one entry. */
fun splitLine(line: String): List<String> =
    line.split(BREAK).flatMap(::splitAtAnd).map(String::trim).filter { it.any(Char::isLetterOrDigit) }

/** Splits at "and" only when both sides have an amount, so "bread and butter 20k" stays whole. */
private fun splitAtAnd(part: String): List<String> {
    val pieces = mutableListOf<String>()
    var start = 0
    for (match in AND.findAll(part)) {
        val left = part.substring(start, match.range.first)
        val right = part.substring(match.range.last + 1)
        if (findAmounts(left).isNotEmpty() && findAmounts(right).isNotEmpty()) {
            pieces += left
            start = match.range.last + 1
        }
    }
    return pieces + part.substring(start)
}
