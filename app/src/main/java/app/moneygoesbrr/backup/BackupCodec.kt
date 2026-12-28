package app.moneygoesbrr.backup

import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Chat
import app.moneygoesbrr.model.ChatMessage
import app.moneygoesbrr.model.ChatNotes
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.Goal
import app.moneygoesbrr.model.GoalMove
import app.moneygoesbrr.model.MAX_AMOUNT
import app.moneygoesbrr.model.PlanPart
import app.moneygoesbrr.model.Repeat
import app.moneygoesbrr.model.SalaryPlan
import app.moneygoesbrr.model.Snapshot
import app.moneygoesbrr.model.Total
import app.moneygoesbrr.model.total
import java.time.DateTimeException
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class BadBackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** The backup file: JSON with every category, entry, goal, repeat and salary plan, the total and the advice chat, and never the Gemini key. */
object BackupCodec {
    private const val APP = "money goes brr"
    private const val VERSION = 7

    /** Ending a goal takes out everything it holds at once, which may be more than one entry can be. */
    private const val MOST_OUT = MAX_AMOUNT * 1_000

    /** Android can't read a record of more than about 2 MB back, and then the app couldn't open. */
    private const val MOST_LETTERS = 100_000

    /** A new record gets the number after the highest one, so there has to be one. */
    private const val HIGHEST_ID = Long.MAX_VALUE / 2
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    // `app` and `version` have no defaults, so they are always written and always required.
    @Serializable private data class File(
        val app: String, val version: Int, val categories: List<SavedCategory>, val entries: List<SavedEntry>,
        val total: SavedTotal? = null, // New in version 2.
        val goals: List<SavedGoal> = emptyList(), // New in version 3, with moves and fromGoal.
        val moves: List<SavedMove> = emptyList(),
        val repeats: List<SavedRepeat> = emptyList(), // New in version 4.
        val chat: SavedChat? = null, // New in version 5.
        val plans: List<SavedPlan> = emptyList(), // New in version 6.
    )
    @Serializable private data class SavedPlan(
        val from: String, val until: String, val salary: Long, val parts: List<PlanPart>, val startedAt: Long = 0, // New in version 7.
    )
    /** [notes] cover the messages up to and including [notesUpTo]. */
    @Serializable private data class SavedChat(
        val messages: List<SavedMessage>, val notes: String? = null, val notesUpTo: Long = 0,
    )
    @Serializable private data class SavedMessage(val id: Long, val mine: Boolean, val text: String, val day: String)
    @Serializable private data class SavedTotal(val amount: Long, val day: String, val setAt: Long)
    @Serializable private data class SavedCategory(
        val id: Long, val name: String, val direction: Direction, val isOther: Boolean, val builtInKey: String?,
    )
    @Serializable private data class SavedEntry(
        val id: Long, val amount: Long, val direction: Direction, val description: String,
        val categoryId: Long, val date: String, val createdAt: Long, val fromGoal: Long = 0,
    )
    @Serializable private data class SavedGoal(
        val id: Long, val name: String, val target: Long, val month: String? = null, val closed: Boolean = false,
    )
    @Serializable private data class SavedMove(
        val id: Long, val goalId: Long, val amount: Long, val day: String, val at: Long, val bought: Boolean = false,
    )
    @Serializable private data class SavedRepeat(
        val id: Long, val amount: Long, val direction: Direction, val description: String,
        val categoryId: Long, val day: Int, val next: String,
    )

    fun encode(snapshot: Snapshot): String = json.encodeToString(File(
        APP, VERSION,
        snapshot.categories.map { SavedCategory(it.id, it.name, it.direction, it.isOther, it.builtInKey) },
        snapshot.entries.map {
            SavedEntry(it.id, it.amount, it.direction, it.description, it.categoryId, "${it.date}", it.createdAt, it.fromGoal)
        },
        snapshot.total?.let { SavedTotal(it.amount, "${it.day}", it.setAt) },
        snapshot.goals.map { SavedGoal(it.id, it.name, it.target, it.month?.toString(), it.closed) },
        snapshot.moves.map { SavedMove(it.id, it.goalId, it.amount, "${it.day}", it.at, it.bought) },
        snapshot.repeats.map {
            SavedRepeat(it.id, it.amount, it.direction, it.description, it.categoryId, it.day, "${it.next}")
        },
        snapshot.chat?.let { chat ->
            SavedChat(
                chat.messages.map { SavedMessage(it.id, it.mine, it.text, "${it.day}") },
                chat.notes?.text, chat.notes?.upTo ?: 0,
            )
        },
        snapshot.plans.map { SavedPlan("${it.from}", "${it.until}", it.salary, it.parts, it.startedAt) },
    ))

    /** Throws [BadBackupException] unless every record can be restored. */
    fun decode(text: String): Snapshot = try {
        val file = json.decodeFromString<File>(text)
        require(file.app == APP) { "Made by another app" }
        require(file.version in 1..VERSION) { "Made by a newer version" }
        Snapshot(
            file.categories.map { Category(it.id, it.name, it.direction, it.isOther, it.builtInKey) },
            file.entries.map {
                Entry(it.id, it.amount, it.direction, it.description, it.categoryId,
                    LocalDate.parse(it.date), it.createdAt, it.fromGoal)
            },
            file.total?.let { Total(it.amount, LocalDate.parse(it.day), it.setAt) },
            file.goals.map { Goal(it.id, it.name, it.target, it.month?.let(YearMonth::parse), it.closed) },
            file.moves.map { GoalMove(it.id, it.goalId, it.amount, LocalDate.parse(it.day), it.at, it.bought) },
            file.repeats.map {
                Repeat(it.id, it.amount, it.direction, it.description, it.categoryId, it.day, LocalDate.parse(it.next))
            },
            file.chat?.let { chat ->
                Chat(
                    chat.messages.map { ChatMessage(it.id, it.mine, it.text, LocalDate.parse(it.day)) },
                    chat.notes?.let { ChatNotes(it, chat.notesUpTo) },
                )
            },
            file.plans.map { SalaryPlan(LocalDate.parse(it.from), LocalDate.parse(it.until), it.salary, it.parts, it.startedAt) },
        ).also(::check)
    } catch (e: IllegalArgumentException) { // Includes broken JSON.
        throw BadBackupException(e.message.orEmpty(), e)
    } catch (e: DateTimeException) {
        throw BadBackupException("Unreadable date", e)
    }

    private fun check(snapshot: Snapshot) {
        val (categories, entries, total) = snapshot
        require(total == null || total.amount in 0..MAX_AMOUNT) { "Total out of range" }
        val byId = categories.associateBy { it.id }
        require(byId.size == categories.size && categories.all { it.id > 0 }) { "Repeated category" }
        require(categories.distinctBy { it.direction to it.name.lowercase() }.size == categories.size) {
            "Repeated category name"
        }
        require(categories.none { it.name.isBlank() }) { "Category without a name" }
        Direction.entries.forEach { direction ->
            require(categories.count { it.isOther && it.direction == direction } == 1) { "Missing Other" }
        }
        require(entries.distinctBy { it.id }.size == entries.size && entries.all { it.id > 0 }) { "Repeated entry" }
        entries.forEach {
            require(byId[it.categoryId]?.direction == it.direction) { "Entry without its category" }
            require(it.amount in 1..MAX_AMOUNT) { "Amount out of range" }
            require(it.fromGoal in 0..(if (it.direction == Direction.OUT) it.amount else 0)) { "Savings out of range" }
        }
        snapshot.repeats.forEach {
            require(byId[it.categoryId]?.direction == it.direction) { "Repeat without its category" }
            require(it.amount in 1..MAX_AMOUNT) { "Amount out of range" }
            // Every month since then is recorded, so a day long ago would fill the app.
            require(it.day in 1..31 && it.next.year in 2000..9999) { "Repeat on an impossible day" }
        }
        checkIds(snapshot)
        checkTexts(snapshot)
        checkGoals(snapshot.goals, snapshot.moves)
        checkPlans(snapshot.plans, snapshot.goals)
        val messages = snapshot.chat?.messages.orEmpty()
        require(messages.distinctBy { it.id }.size == messages.size && messages.all { it.id > 0 }) { "Repeated message" }
    }

    private fun checkIds(snapshot: Snapshot) {
        // Entries, moves and repeats get new ids.
        val ids = snapshot.categories.map { it.id } + snapshot.goals.map { it.id } + snapshot.chat?.messages.orEmpty().map { it.id }
        require(ids.all { it <= HIGHEST_ID }) { "Impossible id" }
    }

    private fun checkTexts(snapshot: Snapshot) {
        val texts = snapshot.categories.asSequence().flatMap { listOf(it.name, it.builtInKey.orEmpty()) } +
            snapshot.entries.asSequence().map { it.description } + snapshot.repeats.map { it.description } +
            snapshot.goals.map { it.name } + snapshot.chat?.messages.orEmpty().map { it.text } +
            snapshot.chat?.notes?.text.orEmpty() + snapshot.plans.map { json.encodeToString(it.parts) }
        require(texts.all { it.length <= MOST_LETTERS }) { "Text too long" }
    }

    private fun checkPlans(plans: List<SalaryPlan>, goals: List<Goal>) {
        require(plans.distinctBy { it.from }.size == plans.size && plans.all { it.from < it.until }) { "Plan with wrong days" }
        plans.forEach { plan ->
            require(plan.salary in 1..MAX_AMOUNT && plan.parts.all { it.amount in 1..MAX_AMOUNT } && plan.parts.total <= plan.salary) {
                "Plan out of range"
            }
            require(plan.parts.all { it.name.isNotBlank() }) { "Part without a name" }
            require(plan.parts.all { part -> part.goalId == null || goals.any { it.id == part.goalId } }) { "Part without its goal" }
        }
    }

    private fun checkGoals(goals: List<Goal>, moves: List<GoalMove>) {
        require(goals.distinctBy { it.id }.size == goals.size && goals.all { it.id > 0 }) { "Repeated goal" }
        require(goals.all { it.name.isNotBlank() && it.target in 1..MAX_AMOUNT }) { "Goal without a name or target" }
        val open = goals.filter { !it.closed }
        require(open.distinctBy { it.name.lowercase() }.size == open.size) { "Repeated goal name" }
        require(moves.all { it.amount != 0L && it.amount in -MOST_OUT..MAX_AMOUNT }) { "Move out of range" }
        // More than the database can add up.
        require(moves.sumOf { abs(it.amount).toDouble() } < Long.MAX_VALUE / 2) { "Moves out of range" }
        val saved = moves.groupBy { it.goalId }.mapValues { (_, all) -> all.sumOf { it.amount } }
        require(goals.map { it.id }.containsAll(saved.keys)) { "Move without its goal" }
        goals.forEach {
            val left = saved[it.id] ?: 0
            require(if (it.closed) left == 0L else left >= 0) { "Goal with a wrong amount" }
        }
    }
}
