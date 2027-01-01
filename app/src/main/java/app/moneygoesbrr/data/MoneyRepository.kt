package app.moneygoesbrr.data

import androidx.room.withTransaction
import app.moneygoesbrr.advice.Recap
import app.moneygoesbrr.advice.recapOf
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.CategoryTotal
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.Goal
import app.moneygoesbrr.model.GoalMove
import app.moneygoesbrr.model.GoalProgress
import app.moneygoesbrr.model.MAX_AMOUNT
import app.moneygoesbrr.model.MonthSummary
import app.moneygoesbrr.model.MoveDraft
import app.moneygoesbrr.model.PlanState
import app.moneygoesbrr.model.Repeat
import app.moneygoesbrr.model.RepeatDraft
import app.moneygoesbrr.model.SalaryPlan
import app.moneygoesbrr.model.Snapshot
import app.moneygoesbrr.model.Total
import app.moneygoesbrr.model.following
import app.moneygoesbrr.model.nextTime
import app.moneygoesbrr.model.planState
import app.moneygoesbrr.model.total
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** What one save made, so Undo can take all of it back. */
data class Saved(val entryIds: List<Long>, val moveIds: List<Long>)

/** An ended goal, with what ending it saved. */
data class Closed(val goalId: Long, val saved: Saved)

sealed class GoalException(message: String) : Exception(message)
class GoalGoneException : GoalException("This goal no longer exists")
/** [has] is what the goal holds. */
class NotEnoughException(val goal: String, val has: Long) : GoalException("$goal doesn't have that much")

class MoneyRepository(
    private val db: AppDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.money()
    private val goalDao = db.goals()
    private val repeatDao = db.repeats()
    private val chatDao = db.chat()
    private val planDao = db.plans()

    fun categories(): Flow<List<Category>> = dao.categories().map { rows -> rows.map { it.toModel() } }

    fun month(month: YearMonth): Flow<MonthSummary> = combine(
        categories(), dao.totals(month.atDay(1), month.atEndOfMonth()),
        goalDao.moved(month.atDay(1), month.atEndOfMonth()),
    ) { categories, rows, moved ->
        val byId = categories.associateBy { it.id }
        // The two queries can be a moment apart, so a total may name a category that just left.
        val totals = rows.mapNotNull { row -> byId[row.categoryId]?.let { CategoryTotal(it, row.total, row.fromGoals) } }
        val (spending, income) = totals.partition { it.category.direction == Direction.OUT }
        MonthSummary(spending.sumOf { it.total }, income.sumOf { it.total }, spending, moved)
    }

    /** How [month] went, compared with the one before. Null when nothing was spent. */
    fun recap(month: YearMonth): Flow<Recap?> =
        combine(month(month), month(month.minusMonths(1)), dao.firstSpending()) { summary, before, first ->
            recapOf(month, summary, before, first)
        }

    /** What the person has now, or null until money came in or they set a total. */
    fun money(): Flow<Long?> = dao.moneyLeft()

    suspend fun setTotal(amount: Long, day: LocalDate) = dao.setMoney(MoneyRow(ONLY, amount, day, clock()))

    /** Whether the person typed a total themselves. */
    fun hasTotal(): Flow<Boolean> = dao.hasMoney()

    /** Forgets the typed total, so the money is counted from the entries again. */
    suspend fun clearTotal() = dao.deleteMoney()

    /** Average spending a day over the last 30 days, without what savings paid for, or null before there is a week of entries. */
    suspend fun usualPerDay(today: LocalDate): Long? {
        val first = maxOf(dao.firstDay() ?: return null, today.minusDays(29))
        val days = ChronoUnit.DAYS.between(first, today) + 1
        return if (days < 7) null else dao.spendingBetween(first, today).sumOf { it.amount - it.fromGoal } / days
    }

    fun entries(month: YearMonth, categoryId: Long?): Flow<List<Entry>> =
        dao.entries(month.atDay(1), month.atEndOfMonth(), categoryId)
            .map { rows -> rows.map { it.toModel() } }

    /** Of every month, the newest first. */
    fun everyEntry(): Flow<List<Entry>> = dao.newestEntries().map { rows -> rows.map { it.toModel() } }

    fun entriesById(ids: List<Long>): Flow<List<Entry>> =
        dao.entriesById(ids).map { rows -> rows.map { it.toModel() } }

    suspend fun entry(id: Long): Entry? = dao.entry(id)?.toModel()

    /** The category each description last had, by lower-case description. */
    suspend fun history(): Map<String, Long> = withContext(Dispatchers.Default) {
        dao.usedCategories().associate { it.description.lowercase() to it.categoryId }
    }

    suspend fun add(drafts: List<Draft>): List<Long> = save(drafts, emptyList()).entryIds

    /** Saves all of it or, when a goal can't do its part, throws [GoalException] and saves nothing. */
    suspend fun save(drafts: List<Draft>, moves: List<MoveDraft>): Saved = db.withTransaction {
        val now = clock()
        val moveIds = goalDao.insertMoves(moves.map { move ->
            openGoal(move.goalId)
            MoveRow(0, move.goalId, move.amount, move.day, now, bought = false)
        })
        checkNotBelowZero(moves.map { it.goalId }) { goal, saved ->
            NotEnoughException(goal.name, saved - moves.filter { it.goalId == goal.id }.sumOf { it.amount })
        }
        val entryIds = dao.insertEntries(drafts.map {
            EntryRow(0, it.amount, it.direction, it.description, it.categoryId, it.date, now)
                .withExistingCategory()
        })
        Saved(entryIds, moveIds)
    }

    /** Throws [NotEnoughException] when a goal no longer holds the money it would give back. */
    suspend fun undo(saved: Saved) = db.withTransaction {
        val goals = goalDao.allMoves().filter { it.id in saved.moveIds }.map { it.goalId }
        goalDao.deleteMoves(saved.moveIds)
        checkNotBelowZero(goals) { goal, _ -> NotEnoughException(goal.name, 0) }
        dao.deleteEntries(saved.entryIds)
    }

    /** The goals that are still open, oldest first. */
    fun goals(): Flow<List<GoalProgress>> =
        goalDao.openGoals().map { rows -> rows.map { GoalProgress(it.goal.toModel(), it.saved) } }

    fun movesOf(goalId: Long): Flow<List<GoalMove>> = goalDao.movesOf(goalId).map { rows -> rows.map { it.toModel() } }

    fun movesById(ids: List<Long>): Flow<List<GoalMove>> = goalDao.movesById(ids).map { rows -> rows.map { it.toModel() } }

    /** Adds a goal, or changes one when [id] is not 0. Throws [IllegalArgumentException] for a name it can't have. */
    suspend fun saveGoal(id: Long, name: String, target: Long, month: YearMonth?): Long = db.withTransaction {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Type a name" }
        require(target in 1..MAX_AMOUNT) { "Type how much you need" }
        val taken = goalDao.allGoals().any { !it.closed && it.id != id && it.name.equals(clean, ignoreCase = true) }
        require(!taken) { "You already have $clean" }
        if (id == 0L) return@withTransaction goalDao.insertGoal(GoalRow(0, clean, target, month, closed = false))
        goalDao.updateGoal(openGoal(id).copy(name = clean, target = target, month = month))
        id
    }

    /** Ends a goal. What it held goes back to the person's money. */
    suspend fun closeGoal(id: Long, day: LocalDate): Closed = db.withTransaction {
        val goal = openGoal(id)
        Closed(id, Saved(emptyList(), close(goal, listOf(goalDao.saved(id) to false), day)))
    }

    /**
     * Ends a goal by buying it. Its savings pay first. A leftover goes back to the person's money, and
     * what is missing comes out of it.
     */
    suspend fun buyGoal(id: Long, price: Long, categoryId: Long, day: LocalDate): Closed = db.withTransaction {
        val goal = openGoal(id)
        val saved = goalDao.saved(id)
        val fromGoal = minOf(saved, price)
        val moves = close(goal, listOf(fromGoal to true, saved - fromGoal to false), day)
        val entry = EntryRow(0, price, Direction.OUT, goal.name, categoryId, day, clock(), fromGoal).withExistingCategory()
        Closed(id, Saved(dao.insertEntries(listOf(entry)), moves))
    }

    /** Takes back [closeGoal] or [buyGoal]. Does nothing if a new goal took the name meanwhile. */
    suspend fun reopen(closed: Closed) = db.withTransaction {
        val goal = goalDao.goal(closed.goalId) ?: return@withTransaction
        if (goalDao.allGoals().any { !it.closed && it.name.equals(goal.name, ignoreCase = true) }) return@withTransaction
        goalDao.deleteMoves(closed.saved.moveIds)
        dao.deleteEntries(closed.saved.entryIds)
        goalDao.updateGoal(goal.copy(closed = false))
    }

    private suspend fun close(goal: GoalRow, out: List<Pair<Long, Boolean>>, day: LocalDate): List<Long> {
        goalDao.updateGoal(goal.copy(closed = true))
        val now = clock()
        return goalDao.insertMoves(out.filter { it.first > 0 }.map { (amount, bought) ->
            MoveRow(0, goal.id, -amount, day, now, bought)
        })
    }

    private suspend fun openGoal(id: Long): GoalRow =
        goalDao.goal(id)?.takeIf { !it.closed } ?: throw GoalGoneException()

    private suspend fun checkNotBelowZero(goalIds: List<Long>, problem: (GoalRow, Long) -> GoalException) {
        goalIds.distinct().forEach { id ->
            val saved = goalDao.saved(id)
            if (saved < 0) throw problem(goalDao.goal(id)!!, saved)
        }
    }

    suspend fun update(entry: Entry) = db.withTransaction {
        // Savings can't have paid for more than it cost, or for money that came in.
        val fromGoal = if (entry.direction == Direction.OUT) minOf(entry.fromGoal, entry.amount) else 0
        dao.updateEntry(entry.copy(fromGoal = fromGoal).toRow().withExistingCategory())
    }

    suspend fun delete(ids: List<Long>) = dao.deleteEntries(ids)

    /** Puts back an entry that was deleted, with the same id. */
    suspend fun restore(entry: Entry) {
        db.withTransaction { dao.insertEntries(listOf(entry.toRow().withExistingCategory())) }
    }

    /** What is recorded every month, the soonest first. */
    fun repeats(): Flow<List<Repeat>> = repeatDao.repeats().map { rows -> rows.map { it.toModel() } }

    suspend fun repeat(id: Long): Repeat? = repeatDao.repeat(id)?.toModel()

    /** Adds a repeat, or changes one when [id] is not 0. Nothing is recorded before its next day. */
    suspend fun saveRepeat(id: Long, draft: RepeatDraft, today: LocalDate) = db.withTransaction {
        // Read again, because a change that was open for days must not bring back an old day.
        val old = repeatDao.repeat(id)
        val row = RepeatRow(
            old?.id ?: 0, draft.amount, draft.direction, draft.description, draft.categoryId, draft.day,
            nextTime(draft.day, today, old?.toModel()),
        ).withExistingCategory()
        if (old == null) repeatDao.insertRepeats(listOf(row)) else repeatDao.updateRepeat(row)
    }

    /** Saves an entry that also comes back every month, on the same day. */
    suspend fun addRepeating(draft: Draft, today: LocalDate) = db.withTransaction {
        add(listOf(draft))
        val day = draft.date.dayOfMonth
        saveRepeat(0, RepeatDraft(draft.amount, draft.direction, draft.description, draft.categoryId, day), today)
    }

    /** Stops a repeat. What it recorded stays. */
    suspend fun deleteRepeat(id: Long) = repeatDao.deleteRepeat(id)

    suspend fun restoreRepeat(repeat: Repeat) =
        db.withTransaction { repeatDao.insertRepeats(listOf(repeat.toRow().withExistingCategory())) }

    /** Records every repeat whose day has come, once for each month that was missed. */
    suspend fun recordDue(today: LocalDate): List<Entry> = db.withTransaction {
        val now = clock()
        val entries = repeatDao.due(today).flatMap { row ->
            var repeat = row.toModel()
            buildList {
                while (repeat.next <= today) {
                    add(EntryRow(0, repeat.amount, repeat.direction, repeat.description, repeat.categoryId, repeat.next, now))
                    repeat = repeat.copy(next = repeat.following())
                }
                repeatDao.updateRepeat(repeat.toRow())
            }
        }
        dao.insertEntries(entries).zip(entries) { id, entry -> entry.copy(id = id).toModel() }
    }

    /** How the salary is divided, and what is left of each part on [today]. */
    fun planState(today: LocalDate): Flow<PlanState> = combine(
        combine(planDao.plans(), repeats(), categories(), ::Triple),
        dao.everyEntry(), goalDao.everyMove(), goalDao.everyGoal(),
    ) { (plans, repeats, categories), entries, moves, goals ->
        planState(
            today, plans.map { it.toModel() }, repeats, entries.map { it.toModel() }, categories,
            moves.map { it.toModel() }, goals.map { it.toModel() },
        )
    }.flowOn(Dispatchers.Default) // It goes through every entry, which would stop the screen after years of them.

    /** The time to give a plan that leaves out everything recorded so far. */
    fun now(): Long = clock()

    /** Saves a plan, in place of one that starts on the same day. */
    suspend fun savePlan(plan: SalaryPlan) {
        require(plan.from < plan.until && plan.parts.total <= plan.salary) { "The parts don't fit" }
        planDao.setPlans(listOf(plan.toRow()))
    }

    /** Deletes only the plan. Entries, repeats and what is in goals stay. */
    suspend fun deletePlan(plan: SalaryPlan) = planDao.deletePlan(plan.from)

    suspend fun addCategory(name: String, direction: Direction) = db.withTransaction {
        val clean = checkName(name, direction, exceptId = null)
        dao.insertCategories(listOf(CategoryRow(0, clean, direction, false, null)))
    }

    suspend fun renameCategory(id: Long, name: String) = db.withTransaction {
        val category = category(id)
        dao.updateCategory(category.copy(name = checkName(name, category.direction, exceptId = id)))
    }

    /** Deletes the category and moves its entries and repeats to Other. */
    suspend fun deleteCategory(id: Long) = db.withTransaction {
        val category = category(id)
        require(!category.isOther) { "Other can't be deleted" }
        dao.moveEntries(from = id, to = other(category.direction).id)
        repeatDao.moveRepeats(from = id, to = other(category.direction).id)
        dao.deleteCategory(id)
    }

    suspend fun snapshot(): Snapshot = db.withTransaction {
        Snapshot(dao.categoriesNow().map { it.toModel() }, dao.allEntries().map { it.toModel() },
            dao.moneyNow()?.let { Total(it.amount, it.day, it.setAt) },
            goalDao.allGoals().map { it.toModel() }, goalDao.allMoves().map { it.toModel() },
            repeatDao.allRepeats().map { it.toModel() }, chatDao.everything(),
            planDao.allPlans().map { it.toModel() })
    }

    /**
     * Replaces every record. Entries and moves get new ids, so an Undo that still points at an old id
     * can't touch a restored one. The advice chat stays if the backup has none.
     */
    suspend fun replaceAll(snapshot: Snapshot) = db.withTransaction {
        goalDao.deleteAllMoves()
        goalDao.deleteAllGoals()
        goalDao.insertGoals(snapshot.goals.map { GoalRow(it.id, it.name, it.target, it.month, it.closed) })
        goalDao.insertMoves(snapshot.moves.map { MoveRow(0, it.goalId, it.amount, it.day, it.at, it.bought) })
        dao.deleteAllEntries()
        repeatDao.deleteAllRepeats()
        dao.deleteAllCategories()
        dao.insertCategories(snapshot.categories.map {
            CategoryRow(it.id, it.name, it.direction, it.isOther, it.builtInKey)
        })
        dao.insertEntries(snapshot.entries.map { it.copy(id = 0).toRow() })
        repeatDao.insertRepeats(snapshot.repeats.map { it.copy(id = 0).toRow() })
        planDao.deleteAllPlans()
        planDao.setPlans(snapshot.plans.map { it.toRow() })
        // Without one in the backup, the money is counted from the entries.
        dao.deleteMoney()
        snapshot.total?.let { dao.setMoney(MoneyRow(ONLY, it.amount, it.day, it.setAt)) }
        snapshot.chat?.let { chatDao.replace(it) }
        Unit
    }

    /** Deletes every entry, saving goal, repeat, salary plan, the typed total and the advice chat. Categories stay. */
    suspend fun deleteAll() = db.withTransaction {
        planDao.deleteAllPlans()
        chatDao.deleteMessages()
        chatDao.deleteNotes()
        goalDao.deleteAllMoves()
        goalDao.deleteAllGoals()
        dao.deleteAllEntries()
        repeatDao.deleteAllRepeats()
        dao.deleteMoney()
    }

    private suspend fun category(id: Long): CategoryRow =
        requireNotNull(dao.categoriesNow().find { it.id == id }) { "This category no longer exists" }

    private suspend fun other(direction: Direction): CategoryRow =
        dao.categoriesNow().first { it.isOther && it.direction == direction }

    private suspend fun checkName(name: String, direction: Direction, exceptId: Long?): String {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Type a name" }
        val taken = dao.categoriesNow().any {
            it.id != exceptId && it.direction == direction && it.name.equals(clean, ignoreCase = true)
        }
        require(!taken) { "You already have $clean" }
        return clean
    }

    /** A category can be deleted while an entry waits for the AI or for Undo. */
    private suspend fun EntryRow.withExistingCategory(): EntryRow {
        val exists = dao.categoriesNow().any { it.id == categoryId && it.direction == direction }
        return if (exists) this else copy(categoryId = other(direction).id)
    }

    private suspend fun RepeatRow.withExistingCategory(): RepeatRow {
        val exists = dao.categoriesNow().any { it.id == categoryId && it.direction == direction }
        return if (exists) this else copy(categoryId = other(direction).id)
    }

    private companion object { const val ONLY = 1L }
}

private fun CategoryRow.toModel() = Category(id, name, direction, isOther, builtInKey)
private fun EntryRow.toModel() = Entry(id, amount, direction, description, categoryId, date, createdAt, fromGoal)
private fun Entry.toRow() = EntryRow(id, amount, direction, description, categoryId, date, createdAt, fromGoal)
private fun RepeatRow.toModel() = Repeat(id, amount, direction, description, categoryId, day, next)
private fun Repeat.toRow() = RepeatRow(id, amount, direction, description, categoryId, day, next)
private fun GoalRow.toModel() = Goal(id, name, target, month, closed)
private fun MoveRow.toModel() = GoalMove(id, goalId, amount, day, at, bought)
private fun PlanRow.toModel() = SalaryPlan(fromDay, untilDay, salary, parts, startedAt)
private fun SalaryPlan.toRow() = PlanRow(from, until, salary, parts, startedAt)
