package app.moneygoesbrr.advice

import app.moneygoesbrr.model.GoalMove
import app.moneygoesbrr.model.GoalProgress
import app.moneygoesbrr.model.MonthSummary
import app.moneygoesbrr.model.Repeat
import app.moneygoesbrr.model.monthsLeft
import app.moneygoesbrr.model.neededPerMonth
import app.moneygoesbrr.text.findAmounts
import app.moneygoesbrr.text.formatRupiah
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * How things are now, sent along with every [question], and worked out here so the AI never has to
 * calculate. It holds totals and saving goals. For anything else the AI uses [lookUp].
 */
fun moneyFacts(
    question: String, today: LocalDate, summary: MonthSummary, money: Long?, usualPerDay: Long?,
    goals: List<GoalFigures> = emptyList(), repeats: List<Repeat> = emptyList(),
): JsonObject = buildJsonObject {
    put("today", "$today")
    put("days_left_in_month", today.lengthOfMonth() - today.dayOfMonth)
    put("spent_this_month", formatRupiah(summary.spent))
    if (summary.ownSpending != summary.spent) {
        put("part_of_spending_paid_with_savings", formatRupiah(summary.spent - summary.ownSpending))
    }
    put("received_this_month", formatRupiah(summary.received))
    if (money != null) {
        put("money_now", formatRupiah(money))
        summary.share(money)?.let { put("share_of_money_spent_this_month", percent(it)) }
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

    if (goals.isNotEmpty()) putJsonArray("saving_goals") {
        goals.forEach { (progress, perMonth) -> addJsonObject { goalFacts(progress, perMonth, today) } }
    }

    if (repeats.isNotEmpty()) putJsonArray("repeats_every_month") {
        repeats.forEach {
            addJsonObject {
                put("description", it.description)
                put("amount", formatRupiah(it.amount))
                put("direction", it.direction.name)
                put("next", "${it.next}")
            }
        }
    }

    val asked = findAmounts(question).sumOf { it.value }
    if (asked > 0) {
        put("amount_in_question", formatRupiah(asked))
        if (money != null) put("money_left_if_spent", formatRupiah(money - asked))
        if (usualPerDay != null && usualPerDay > 0) {
            put("amount_in_question_equals", (asked.toDouble() / usualPerDay).let {
                if (it < 1) "less than 1 day of usual spending" else "about ${it.roundToInt()} days of usual spending"
            })
        }
    }
}

/** [perMonth] is what the person saves in it a month, or null when it is too new to say. */
data class GoalFigures(val progress: GoalProgress, val perMonth: Long?)

private fun JsonObjectBuilder.goalFacts(progress: GoalProgress, perMonth: Long?, today: LocalDate) {
    put("name", progress.goal.name)
    put("target", formatRupiah(progress.goal.target))
    put("saved", formatRupiah(progress.saved))
    put("still_needed", formatRupiah(progress.missing))
    put("share_saved", percent(progress.share))
    if (perMonth != null) put("saves_per_month_now", formatRupiah(perMonth))
    val month = progress.goal.month ?: return
    put("wanted_by", "$month")
    val needed = neededPerMonth(progress, today)
    if (needed == null) {
        put("date_has_passed", true)
        return
    }
    put("months_left", monthsLeft(progress.goal, today))
    put("needed_per_month", formatRupiah(needed))
    if (perMonth != null) put("on_track", perMonth >= needed)
}

private const val ENOUGH_DAYS = 14

/** What goes into a goal in 30 days, on average since its first move. Null in its first two weeks. */
fun savedPerMonth(moves: List<GoalMove>, today: LocalDate): Long? {
    val first = moves.minOfOrNull { it.day } ?: return null
    val days = ChronoUnit.DAYS.between(first, today) + 1
    return if (days < ENOUGH_DAYS) null else (moves.sumOf { it.amount } * 30 / maxOf(days, 30)).coerceAtLeast(0)
}

private val SENTENCE_END = Regex("""(?<=[.!?])\s+""")
private val MARKDOWN = Regex("""\*\*|__|^#+\s*""", RegexOption.MULTILINE)
private val BULLET = Regex("""^\s*[*-]\s+""", RegexOption.MULTILINE)

/** Removes every sentence with an amount that is not [known]. The AI can't make one up. */
fun checkAdvice(answer: String, known: Set<Long>): String =
    answer.replace(MARKDOWN, "").replace(BULLET, "• ").lines().map { line ->
        line.trim().split(SENTENCE_END).filter { known.containsAll(amounts(it)) }.joinToString(" ")
    }.filter { it.isNotBlank() && it != "•" }.joinToString("\n")

/** Without the minus, because "you'd be Rp5.000 short" is a fair way to say -Rp5.000. */
fun amounts(text: String): Set<Long> = findAmounts(text.replace("-Rp", " Rp")).map { it.value }.toSet()
