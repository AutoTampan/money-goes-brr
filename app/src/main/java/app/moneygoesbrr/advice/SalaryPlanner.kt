package app.moneygoesbrr.advice

import app.moneygoesbrr.ai.AI_SAVE
import app.moneygoesbrr.ai.AI_SPEND
import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiPlan
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.ai.AiReader
import app.moneygoesbrr.data.MoneyRepository
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.Gone
import app.moneygoesbrr.model.GoalProgress
import app.moneygoesbrr.model.MAX_AMOUNT
import app.moneygoesbrr.model.Pay
import app.moneygoesbrr.model.PlanPart
import app.moneygoesbrr.model.PlanProgress
import app.moneygoesbrr.model.Repeat
import app.moneygoesbrr.model.neededPerMonth
import app.moneygoesbrr.model.total
import app.moneygoesbrr.text.formatRupiah
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** What the person wants different in [parts]. [earlier] are the changes they already asked for. */
data class PlanChange(val text: String, val parts: List<PlanPart>, val earlier: List<String> = emptyList())

data class SuggestedPlan(val parts: List<PlanPart>, val message: String)

/** Lets Gemini divide a salary, without what is [Gone] from it. It saves nothing, and the parts it gives always fit. */
class SalaryPlanner(private val repo: MoneyRepository, private val ai: AiReader, private val today: () -> LocalDate) {

    /** Throws [AiException] when there is no usable plan. */
    suspend fun plan(pay: Pay, last: PlanProgress?, change: PlanChange? = null, gone: Gone = Gone()): SuggestedPlan {
        val day = today()
        val left = pay.copy(amount = pay.amount - gone.total)
        val snapshot = repo.snapshot()
        val categories = snapshot.categories.filter { it.direction == Direction.OUT }
        val goals = repo.goals().first()
        var facts = planFacts(day, left, gone, last, change, categories, goals, snapshot.repeats, snapshot.entries)
        repeat(TRIES) {
            val answer = ai.divide(facts)
            val parts = checkParts(answer, categories, goals)
            val over = parts.total - left.amount
            if (parts.isNotEmpty() && over <= 0) return checked(answer, parts, left, change, facts)
            facts = JsonObject(facts + ("problem" to JsonPrimitive(
                if (parts.isEmpty()) "There was no part with an amount and a known category."
                else "The parts were ${formatRupiah(over)} more than the salary.",
            )))
        }
        throw AiException(AiProblem.NO_ANSWER)
    }

    private fun checked(answer: AiPlan, parts: List<PlanPart>, pay: Pay, change: PlanChange?, facts: JsonObject): SuggestedPlan {
        val free = pay.amount - parts.total
        val known = amounts(facts.toString()) + parts.map { it.amount } + free + change?.let { old ->
            val before = old.parts.associate { it.name to it.amount }
            // How much a part went up or down is known too.
            parts.map { abs(it.amount - (before[it.name] ?: 0)) } + abs(free - (pay.amount - old.parts.total))
        }.orEmpty()
        return SuggestedPlan(
            parts.map { it.copy(why = checkAdvice(it.why, known).replace("\n", " ").trimEnd('.')) },
            checkAdvice(answer.message, known),
        )
    }

    private companion object { const val TRIES = 2 }
}

/** Keeps only what the app can count: known categories, each in one part, and goals that are open. */
fun checkParts(answer: AiPlan, categories: List<Category>, goals: List<GoalProgress>): List<PlanPart> {
    val used = mutableSetOf<Long>()
    return answer.parts.mapNotNull { part ->
        val name = part.name.trim().take(MOST_LETTERS)
        if (name.isEmpty() || part.amount !in 1..MAX_AMOUNT) return@mapNotNull null
        when (part.kind.trim().uppercase()) {
            AI_SAVE -> {
                val goal = goals.find { it.goal.name.equals(part.goal.trim(), ignoreCase = true) }?.goal?.id
                PlanPart(name, part.amount, saving = true, goalId = goal, why = part.why)
            }
            AI_SPEND -> {
                val ids = part.categories.mapNotNull { wanted ->
                    categories.find { it.name.equals(wanted.trim(), ignoreCase = true) }?.id
                }.filter(used::add).toSet()
                if (ids.isEmpty()) null else PlanPart(name, part.amount, ids, why = part.why)
            }
            else -> null
        }
    }
}

private const val MOST_LETTERS = 40

private fun planFacts(
    today: LocalDate, pay: Pay, gone: Gone, last: PlanProgress?, change: PlanChange?, categories: List<Category>,
    goals: List<GoalProgress>, repeats: List<Repeat>, entries: List<Entry>,
): JsonObject = buildJsonObject {
    put("today", "$today")
    put("salary", formatRupiah(pay.amount))
    put("from", "${pay.from}")
    put("next_salary", "${pay.until}")
    putJsonArray("categories") { categories.forEach { add(it.name) } }
    fun name(id: Long) = categories.find { it.id == id }?.name
    if (gone.total > 0) {
        put("days_left", ChronoUnit.DAYS.between(today, pay.until))
        putJsonObject("already_spent") {
            gone.spent.forEach { (id, amount) -> name(id)?.let { put(it, formatRupiah(amount)) } }
            if (gone.saved > 0) put("put into goals", formatRupiah(gone.saved))
        }
    }
    putJsonArray("bills_every_month") {
        repeats.filter { it.direction == Direction.OUT }.forEach {
            addJsonObject {
                put("description", it.description)
                put("amount", formatRupiah(it.amount))
                put("category", name(it.categoryId))
            }
        }
    }
    val usual = usualPerMonth(entries, today)
    if (usual.isNotEmpty()) putJsonObject("usual_spending_per_month") {
        usual.forEach { (id, amount) -> name(id)?.let { put(it, formatRupiah(amount)) } }
    }
    putJsonArray("goals") {
        goals.filter { it.missing > 0 }.forEach {
            addJsonObject {
                put("name", it.goal.name)
                put("still_needed", formatRupiah(it.missing))
                it.goal.month?.let { month -> put("wanted_by", "$month") }
                neededPerMonth(it, today)?.let { needed -> put("needed_per_month", formatRupiah(needed)) }
            }
        }
    }
    if (last != null) putJsonObject("last_plan") {
        put("salary", formatRupiah(last.plan.salary))
        putJsonArray("parts") {
            last.parts.forEach { (part, used, _) ->
                addJsonObject {
                    part(part, ::name, goals)
                    put(if (part.saving) "saved" else "spent", formatRupiah(used))
                    val left = part.amount - used
                    if (left != 0L) put(if (left < 0) "over" else "under", formatRupiah(abs(left)))
                }
            }
        }
        put("kept_free", formatRupiah(last.free))
        put("spent_from_kept_free", formatRupiah(last.freeUsed))
    }
    if (change != null) {
        putJsonArray("plan_now") { change.parts.forEach { addJsonObject { part(it, ::name, goals); put("why", it.why) } } }
        put("kept_free_now", formatRupiah(pay.amount - change.parts.total))
        if (change.earlier.isNotEmpty()) putJsonArray("earlier_changes") { change.earlier.forEach { add(it) } }
        put("change", change.text)
    }
}

private fun JsonObjectBuilder.part(part: PlanPart, name: (Long) -> String?, goals: List<GoalProgress>) {
    put("name", part.name)
    put("amount", formatRupiah(part.amount))
    put("kind", if (part.saving) AI_SAVE else AI_SPEND)
    if (part.saving) put("goal", goals.find { it.goal.id == part.goalId }?.goal?.name.orEmpty())
    else putJsonArray("categories") { part.categoryIds.mapNotNull(name).forEach { add(it) } }
}

private const val LOOK_BACK = 90L
private const val ENOUGH_DAYS = 14

/** Spending in 30 days by category over the last three months, rounded to Rp1.000. Empty in the first two weeks. */
fun usualPerMonth(entries: List<Entry>, today: LocalDate): Map<Long, Long> {
    val first = entries.minOfOrNull { it.date } ?: return emptyMap()
    val from = maxOf(first, today.minusDays(LOOK_BACK - 1))
    val days = ChronoUnit.DAYS.between(from, today) + 1
    if (days < ENOUGH_DAYS) return emptyMap()
    return entries.filter { it.direction == Direction.OUT && it.date in from..today }.groupBy { it.categoryId }
        // Less than a month isn't scaled up, because one rent would count double.
        .mapValues { (_, all) -> all.sumOf { it.amount - it.fromGoal } * 30 / maxOf(days, 30) / 1000 * 1000 }
        .filterValues { it > 0 }
}
