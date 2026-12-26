package app.moneygoesbrr.model

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable

/**
 * One part of a divided salary. A part for spending counts the entries in [categoryIds]. A [saving] part is
 * for the goal [goalId], or for none yet. [why] is the reason the AI gave.
 */
@Serializable
data class PlanPart(
    val name: String, val amount: Long, val categoryIds: Set<Long> = emptySet(),
    val saving: Boolean = false, val goalId: Long? = null, val why: String = "",
)

/** A salary, divided for the days from [from] up to the next payday, [until]. */
data class SalaryPlan(val from: LocalDate, val until: LocalDate, val salary: Long, val parts: List<PlanPart>) {
    /** What is in no part. It is worked out, so a plan always adds up to the salary. */
    val free: Long get() = salary - parts.total
}

val List<PlanPart>.total: Long get() = sumOf { it.amount }

/** The salary of now. [arrived] is false when it isn't recorded, and the amount is the usual one. */
data class Pay(val amount: Long, val from: LocalDate, val until: LocalDate, val arrived: Boolean)

/** [used] is what was spent, or put into the goal. [ended] means that the goal was bought or deleted. */
data class PartProgress(val part: PlanPart, val used: Long, val ended: Boolean = false) {
    val left: Long get() = part.amount - used
}

/** [freeUsed] is spending that fits no part. */
data class PlanProgress(val plan: SalaryPlan, val parts: List<PartProgress>, val freeUsed: Long) {
    val freeLeft: Long get() = plan.free - freeUsed
    /** What is left to spend. Money for goals isn't. */
    val left: Long get() = parts.filterNot { it.part.saving }.sumOf { it.left } + freeLeft
    fun daysToGo(today: LocalDate): Long = ChronoUnit.DAYS.between(today, plan.until)
}

/** [now] is the plan of today, and [last] the one before the salary that isn't divided yet. */
data class PlanState(val pay: Pay?, val now: PlanProgress?, val last: PlanProgress?)

private const val SALARY = "salary"

/** The salary that today's money comes from, by its repeat or else by its last entry. Null when there is none. */
fun payNow(today: LocalDate, repeats: List<Repeat>, entries: List<Entry>, categories: List<Category>): Pay? {
    val salaryId = categories.find { it.builtInKey == SALARY }?.id
    val repeat = repeats.filter { it.direction == Direction.IN }
        .maxWithOrNull(compareBy({ it.categoryId == salaryId }, { it.amount }))
    if (repeat == null) {
        val entry = entries.filter { it.categoryId == salaryId && it.date <= today && it.date.plusMonths(1) > today }
            .maxWithOrNull(compareBy({ it.date }, { it.amount })) ?: return null
        return Pay(entry.amount, entry.date, entry.date.plusMonths(1), arrived = true)
    }
    // The app can be open past midnight, before the repeat is recorded.
    val next = generateSequence(repeat) { it.copy(next = it.following()) }.first { it.next > today }.next
    fun payday(monthsBack: Long) = YearMonth.from(next).minusMonths(monthsBack).let { it.atDay(minOf(repeat.day, it.lengthOfMonth())) }
    fun arrived(from: LocalDate) =
        entries.filter { it.categoryId == repeat.categoryId && it.date in from..today }.maxByOrNull { it.amount }
    if (payday(1) <= today) {
        val entry = arrived(payday(1))
        return Pay(entry?.amount ?: repeat.amount, payday(1), next, arrived = entry != null)
    }
    // Payday was just changed, so the next one is more than a month after the last.
    val entry = arrived(payday(2))
    return Pay(entry?.amount ?: repeat.amount, entry?.date ?: payday(2), next, arrived = entry != null)
}

fun progressOf(plan: SalaryPlan, entries: List<Entry>, moves: List<GoalMove>, goals: List<Goal>): PlanProgress {
    val days = plan.from..plan.until.minusDays(1)
    val spent = entries.filter { it.direction == Direction.OUT && it.date in days }
        .groupBy { it.categoryId }.mapValues { (_, all) -> all.sumOf { it.amount - it.fromGoal } }
    val moved = moves.filter { it.day in days && !it.bought }
        .groupBy { it.goalId }.mapValues { (_, all) -> all.sumOf { it.amount } }
    val parts = plan.parts.map { part ->
        if (part.saving) {
            val ended = part.goalId != null && goals.none { it.id == part.goalId && !it.closed }
            PartProgress(part, moved[part.goalId]?.coerceAtLeast(0) ?: 0, ended)
        } else PartProgress(part, part.categoryIds.sumOf { spent[it] ?: 0 })
    }
    val planned = plan.parts.flatMap { it.categoryIds }.toSet()
    return PlanProgress(plan, parts, spent.filterKeys { it !in planned }.values.sum())
}

fun planState(
    today: LocalDate, plans: List<SalaryPlan>, repeats: List<Repeat>, entries: List<Entry>, categories: List<Category>,
    moves: List<GoalMove>, goals: List<Goal>,
): PlanState {
    val sorted = plans.sortedBy { it.from }
    val now = sorted.lastOrNull { today >= it.from && today < it.until }
    val last = if (now != null) null else sorted.lastOrNull { it.until <= today }
    val pay = payNow(today, repeats, entries, categories)?.let {
        // A day belongs to one plan, also after payday moved.
        if (last != null && it.from < last.until) it.copy(from = last.until) else it
    }
    fun progress(plan: SalaryPlan?) = plan?.let { progressOf(it, entries, moves, goals) }
    return PlanState(pay, progress(now), progress(last))
}

private const val LOW = 0.75

/** The part that is over, or that runs out before the next payday. Bills are paid at once, so those only count when over. */
fun runningLow(progress: PlanProgress, today: LocalDate, categories: List<Category>): PartProgress? {
    val bills = categories.find { it.builtInKey == "bills" }?.id
    val days = ChronoUnit.DAYS.between(progress.plan.from, progress.plan.until).coerceAtLeast(1)
    val passed = 1 - progress.daysToGo(today).toDouble() / days
    fun PartProgress.share() = used.toDouble() / part.amount
    return progress.parts.filter {
        !it.part.saving && (it.left < 0 || bills !in it.part.categoryIds && it.share() >= maxOf(LOW, passed))
    }.maxByOrNull { it.share() }
}

/** Half for needs, 30% for wants and 20% for saving. Every category for spending is in one of the two. */
fun simpleSplit(salary: Long, categories: List<Category>, goals: List<GoalProgress>): List<PlanPart> {
    val spending = categories.filter { it.direction == Direction.OUT }
    val needs = spending.filter { it.builtInKey in setOf("food", "transport", "bills", "health") }
    val goal = goals.filter { it.missing > 0 }.minWithOrNull(compareBy(nullsLast()) { it.goal.month })?.goal
    val wants = salary * 3 / 10
    val saving = salary / 5
    return listOf(
        PlanPart("Needs, 50%", salary - wants - saving, needs.map { it.id }.toSet()),
        PlanPart("Wants, 30%", wants, (spending - needs.toSet()).map { it.id }.toSet()),
        PlanPart("Saving, 20%", saving, saving = true, goalId = goal?.id),
    ).filter { it.amount > 0 && (it.saving || it.categoryIds.isNotEmpty()) }
}

/** The parts of the last plan, without goals that have ended. */
fun sameAsLast(last: PlanProgress): List<PlanPart> = last.parts.filterNot { it.ended }.map { it.part.copy(why = "") }

/** Puts [new] in the place of [old], or at the end. Its categories leave the other parts. */
fun List<PlanPart>.with(old: PlanPart?, new: PlanPart): List<PlanPart> {
    val at = if (old == null) -1 else indexOf(old)
    val others = mapIndexedNotNull { index, part ->
        when {
            index == at -> new
            part.saving -> part
            else -> part.copy(categoryIds = part.categoryIds - new.categoryIds)
                .takeIf { it.categoryIds.isNotEmpty() || part.categoryIds.isEmpty() }
        }
    }
    return if (at < 0) others + new else others
}
