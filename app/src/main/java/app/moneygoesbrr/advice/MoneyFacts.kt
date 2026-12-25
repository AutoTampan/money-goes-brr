package app.moneygoesbrr.advice

import app.moneygoesbrr.model.MonthSummary
import app.moneygoesbrr.text.findAmounts
import app.moneygoesbrr.text.formatRupiah
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Everything the AI may use to answer [question], worked out here so it never has to calculate.
 * It holds totals only, never single entries.
 */
fun moneyFacts(
    question: String, today: LocalDate, summary: MonthSummary, money: Long?, usualPerDay: Long?,
): JsonObject = buildJsonObject {
    put("today", "$today")
    put("days_left_in_month", today.lengthOfMonth() - today.dayOfMonth)
    put("spent_this_month", formatRupiah(summary.spent))
    put("received_this_month", formatRupiah(summary.received))
    if (money != null) {
        put("money_now", formatRupiah(money))
        spentShare(summary.spent, money)?.let { put("share_of_money_spent_this_month", percent(it)) }
    }
    putJsonArray("spending_by_category") {
        summary.spending.forEach {
            addJsonObject {
                put("category", it.category.name)
                put("spent", formatRupiah(it.total))
                put("share_of_spending", percent(it.total.toDouble() / summary.spent))
            }
        }
    }
    summary.spending.firstOrNull()?.let {
        put("saved_by_cutting_biggest_category_by_a_fifth", formatRupiah(it.total / 5))
    }
    if (usualPerDay != null && usualPerDay > 0) put("usual_spending_per_day", formatRupiah(usualPerDay))

    val asked = findAmounts(question).sumOf { it.value }
    if (asked > 0) {
        put("amount_in_question", formatRupiah(asked))
        if (money != null) put("money_left_if_spent", formatRupiah(money - asked))
        if (usualPerDay != null && usualPerDay > 0) {
            put("amount_in_days_of_usual_spending", (asked.toDouble() / usualPerDay).let {
                if (it < 1) "less than 1" else "about ${it.roundToInt()}"
            })
        }
    }
}

private val SENTENCE_END = Regex("""(?<=[.!?])\s+|\s*\n\s*""")
private val MARKDOWN = Regex("""\*\*|__|^#+\s*|^[*-]\s+""", RegexOption.MULTILINE)

/** Removes every sentence with an amount that is not in [facts] or the [question]. The AI can't make one up. */
fun checkAdvice(answer: String, question: String, facts: JsonObject): String {
    val known = amounts(question) + amounts(facts.toString())
    return answer.replace(MARKDOWN, "").trim().split(SENTENCE_END)
        .filter { it.isNotBlank() && known.containsAll(amounts(it)) }.joinToString(" ")
}

/** Without the minus, because "you'd be Rp5.000 short" is a fair way to say -Rp5.000. */
private fun amounts(text: String): Set<Long> = findAmounts(text.replace("-Rp", " Rp")).map { it.value }.toSet()
