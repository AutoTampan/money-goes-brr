package app.moneygoesbrr.model

import app.moneygoesbrr.model.Direction.IN
import app.moneygoesbrr.model.Direction.OUT
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlanTest {
    private val food = Category(1, "Food & drink", OUT, false, "food")
    private val bills = Category(2, "Bills", OUT, false, "bills")
    private val funny = Category(3, "Fun", OUT, false, "fun")
    private val other = Category(4, "Other", OUT, true, "other_out")
    private val salary = Category(8, "Salary", IN, false, "salary")
    private val otherIn = Category(9, "Other", IN, true, "other_in")
    private val categories = listOf(food, bills, funny, other, salary, otherIn)
    private fun day(text: String): LocalDate = LocalDate.parse(text)
    private var ids = 0L
    private fun entry(category: Category, amount: Long, on: String, fromGoal: Long = 0) =
        Entry(++ids, amount, category.direction, "x", category.id, day(on), ids, fromGoal)
    private fun repeat(next: String, on: Int = 25, amount: Long = 5_000_000, category: Category = salary) =
        Repeat(++ids, amount, category.direction, "gaji", category.id, on, day(next))
    private fun pay(today: String, repeats: List<Repeat>, vararg entries: Entry) =
        payNow(day(today), repeats, entries.toList(), categories)

    @Test fun payComesFromTheRepeat() {
        val expected = Pay(5_100_000, day("2026-12-25"), day("2027-01-25"), arrived = true)
        assertEquals(expected, pay("2027-01-08", listOf(repeat("2027-01-25")), entry(salary, 5_100_000, "2026-12-25")))
        assertEquals(expected.copy(amount = 5_000_000, arrived = false), pay("2027-01-08", listOf(repeat("2027-01-25"))))
        // Of several, the salary counts, and not a bill.
        val more = listOf(repeat("2027-01-01", 1, 9_000_000, otherIn), repeat("2027-01-25"), repeat("2027-01-03", 3, 99, bills))
        assertEquals(day("2027-01-25"), pay("2026-12-26", more)?.until)
        // Payday came, but the repeat isn't recorded yet.
        assertEquals(day("2027-01-25") to day("2027-02-25"), pay("2027-01-25", listOf(repeat("2027-01-25")))?.let { it.from to it.until })
    }

    @Test fun payOnTheLastDayOfAMonth() {
        val pay = pay("2027-02-28", listOf(repeat("2027-03-31", 31)))
        assertEquals(day("2027-02-28") to day("2027-03-31"), pay?.let { it.from to it.until })
    }

    @Test fun aChangedPaydayKeepsTheSalaryThatCame() {
        val pay = pay("2026-12-26", listOf(repeat("2027-01-28", 28)), entry(salary, 5_000_000, "2026-12-25"))
        assertEquals(Pay(5_000_000, day("2026-12-25"), day("2027-01-28"), true), pay)
    }

    @Test fun payWithoutARepeat() {
        val entry = entry(salary, 4_000_000, "2026-12-20")
        assertEquals(Pay(4_000_000, day("2026-12-20"), day("2027-01-20"), true), pay("2026-12-26", emptyList(), entry))
        assertNull(pay("2027-01-20", emptyList(), entry))
        assertNull(pay("2026-12-26", emptyList(), entry(otherIn, 4_000_000, "2026-12-20")))
    }

    private val laptop = Goal(5, "Laptop", 5_000_000, YearMonth.of(2027, 4))
    private val plan = SalaryPlan(day("2026-12-25"), day("2027-01-25"), 5_000_000, listOf(
        PlanPart("Bills", 1_500_000, setOf(bills.id)), PlanPart("Food", 1_500_000, setOf(food.id)),
        PlanPart("Laptop goal", 1_000_000, saving = true, goalId = 5), PlanPart("Fun", 300_000, setOf(funny.id)),
    ))

    @Test fun countsWhatIsLeft() {
        val entries = listOf(
            entry(bills, 1_200_000, "2027-01-01"), entry(food, 100_000, "2026-12-25"), entry(food, 50_000, "2027-01-24"),
            entry(food, 7, "2026-12-24"), entry(food, 7, "2027-01-25"), entry(funny, 500_000, "2027-01-02", fromGoal = 400_000),
            entry(other, 30_000, "2027-01-03"), entry(salary, 5_000_000, "2026-12-25"),
        )
        val moves = listOf(
            GoalMove(1, 5, 700_000, day("2026-12-26"), 1), GoalMove(2, 5, -100_000, day("2026-12-27"), 2),
            GoalMove(3, 5, 900_000, day("2026-12-01"), 3), GoalMove(4, 5, -50_000, day("2026-12-28"), 4, bought = true),
        )
        val progress = progressOf(plan, entries, moves, listOf(laptop))
        assertEquals(listOf(1_200_000L, 150_000L, 600_000L, 100_000L), progress.parts.map { it.used })
        assertEquals(700_000L to 30_000L, progress.free to progress.freeUsed)
        assertEquals(300_000L + 1_350_000 + 200_000 + 670_000, progress.left)
        assertEquals(17L, progress.daysToGo(day("2027-01-08")))
        assertEquals(listOf(false, false, true, false), progressOf(plan, entries, moves, listOf(laptop.copy(closed = true))).parts.map { it.ended })
    }

    @Test fun warnsOnlyWhenItRunsOut() {
        fun low(today: String, vararg entries: Entry) =
            runningLow(progressOf(plan, entries.toList(), emptyList(), listOf(laptop)), day(today), categories)?.part?.name
        // Bills are paid at once.
        assertNull(low("2027-01-08", entry(bills, 1_500_000, "2027-01-01"), entry(funny, 200_000, "2027-01-02")))
        assertEquals("Fun", low("2027-01-08", entry(funny, 234_000, "2027-01-02")))
        // Late in the month it is fine to have used most of it.
        assertNull(low("2027-01-24", entry(funny, 270_000, "2027-01-02")))
        assertEquals("Bills", low("2027-01-08", entry(bills, 1_600_000, "2027-01-01")))
    }

    @Test fun knowsTheLastPlanAndTheNextSalary() {
        fun state(today: String, repeat: Repeat) = planState(day(today), listOf(plan), listOf(repeat), emptyList(), categories, emptyList(), listOf(laptop))
        assertEquals(plan, state("2027-01-24", repeat("2027-01-25")).now?.plan)
        val next = state("2027-01-25", repeat("2027-02-25"))
        assertNull(next.now)
        assertEquals(plan, next.last?.plan)
        // Payday moved to the 20th, but those days are in the last plan.
        assertEquals(day("2027-01-25"), state("2027-01-26", repeat("2027-02-20", 20)).pay?.from)
    }

    @Test fun aRepeatMadeLaterFindsTheSalaryThatCame() {
        val came = entry(salary, 2_000_000, "2026-12-01")
        // Made on the 26th, so it is first recorded in January.
        val late = repeat("2027-01-26", 26, 2_000_000)
        assertEquals(Pay(2_000_000, day("2026-12-01"), day("2027-01-26"), true), pay("2026-12-26", listOf(late), came))
        // On payday itself, before the repeat is recorded, the old salary is over.
        assertEquals(day("2026-12-26"), pay("2026-12-26", listOf(late.copy(next = day("2026-12-26"))), came)?.from)
    }

    private fun state(entries: List<Entry>, plans: List<SalaryPlan> = emptyList(), repeats: List<Repeat> = emptyList(), moves: List<GoalMove> = emptyList()) =
        planState(day("2026-12-26"), plans, repeats, entries, categories, moves, listOf(laptop))

    @Test fun aPlanPartWayDividesOnlyWhatIsLeft() {
        val entries = listOf(entry(salary, 2_000_000, "2026-12-01"), entry(food, 1_300_000, "2026-12-10"), entry(food, 9, "2026-11-30"))
        val saved = GoalMove(1, 5, 100_000, day("2026-12-11"), 3)
        val new = state(entries, moves = listOf(saved))
        assertEquals(Gone(mapOf(food.id to 1_300_000L), 100_000), new.gone)
        assertEquals(600_000, new.toDivide)

        val started = SalaryPlan(day("2026-12-01"), day("2027-01-01"), 2_000_000, listOf(
            PlanPart("Food", 400_000, setOf(food.id)), PlanPart("Laptop", 100_000, saving = true, goalId = 5),
        ), startedAt = ids)
        val later = entries + entry(food, 50_000, "2026-12-26")
        val now = state(later, listOf(started), moves = listOf(saved)).now!!
        assertEquals(listOf(50_000L, 0L), now.parts.map { it.used })
        assertEquals(1_400_000L to 100_000L, now.gone.total to now.free)
        assertEquals(450_000L, now.left)
        // Correcting something from before changes what was kept free.
        assertEquals(400_000L, progressOf(started, later.map { if (it.amount == 1_300_000L) it.copy(amount = 1_000_000) else it }, listOf(saved), listOf(laptop)).free)
        // It isn't one to use again for a whole salary.
        assertNull(planState(day("2027-01-02"), listOf(started), emptyList(), later, categories, listOf(saved), listOf(laptop)).last)
    }

    @Test fun afterAWholePlanEverythingCounts() {
        val before = SalaryPlan(day("2026-11-25"), day("2026-12-25"), 5_000_000, listOf(PlanPart("Food", 9, setOf(food.id))))
        val state = state(listOf(entry(salary, 5_000_000, "2026-12-25"), entry(food, 15_000, "2026-12-25")), listOf(before))
        assertEquals(5_000_000, state.toDivide)
    }

    @Test fun asksWhichMoneyIsTheSalary() {
        val masuk = entry(otherIn, 2_000_000, "2026-12-01")
        val shoes = entry(otherIn, 250_000, "2026-12-14")
        val entries = listOf(shoes, masuk, entry(otherIn, 3_000_000, "2026-11-20"), entry(food, 5, "2026-12-15"))
        assertEquals(listOf(masuk, shoes), state(entries).maybeSalary)
        assertEquals(listOf(masuk), state(entries, repeats = listOf(repeat("2027-01-25", amount = 2_000_000))).maybeSalary)
        assertEquals(emptyList<Entry>(), state(entries + entry(salary, 100, "2026-12-02")).maybeSalary)
    }

    @Test fun theSimpleSplitAlwaysAddsUp() {
        val goals = listOf(GoalProgress(Goal(6, "Bali", 100, null), 0), GoalProgress(laptop, 0))
        val parts = simpleSplit(4_999_999, categories, goals)
        assertEquals(4_999_999, parts.total)
        assertEquals(categories.filter { it.direction == OUT }.map { it.id }.toSet(), parts.flatMap { it.categoryIds }.toSet())
        assertEquals(5L, parts.last().goalId)
        assertEquals(emptyList<PlanPart>(), simpleSplit(1, categories, goals).filter { it.amount <= 0 })
    }

    @Test fun aCategoryIsInOnePart() {
        val parts = listOf(PlanPart("Needs", 10, setOf(1, 2)), PlanPart("Fun", 5, setOf(3)))
        assertEquals(listOf(PlanPart("Needs", 10, setOf(1)), PlanPart("Bills", 5, setOf(2, 3))), parts.with(null, PlanPart("Bills", 5, setOf(2, 3))))
        assertEquals(listOf(PlanPart("All", 12, setOf(1, 2, 3))), parts.with(parts[0], PlanPart("All", 12, setOf(1, 2, 3))))
    }
}
