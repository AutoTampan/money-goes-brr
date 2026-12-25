package app.moneygoesbrr.backup

import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.MAX_AMOUNT
import app.moneygoesbrr.model.Snapshot
import app.moneygoesbrr.model.Total
import java.time.DateTimeException
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class BadBackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** The backup file: JSON with every category and entry and the total, and never the Gemini key. */
object BackupCodec {
    private const val APP = "money goes brr"
    private const val VERSION = 2
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    // `app` and `version` have no defaults, so they are always written and always required.
    @Serializable private data class File(
        val app: String, val version: Int, val categories: List<SavedCategory>, val entries: List<SavedEntry>,
        val total: SavedTotal? = null, // New in version 2.
    )
    @Serializable private data class SavedTotal(val amount: Long, val day: String, val setAt: Long)
    @Serializable private data class SavedCategory(
        val id: Long, val name: String, val direction: Direction, val isOther: Boolean, val builtInKey: String?,
    )
    @Serializable private data class SavedEntry(
        val id: Long, val amount: Long, val direction: Direction, val description: String,
        val categoryId: Long, val date: String, val createdAt: Long,
    )

    fun encode(snapshot: Snapshot): String = json.encodeToString(File(
        APP, VERSION,
        snapshot.categories.map { SavedCategory(it.id, it.name, it.direction, it.isOther, it.builtInKey) },
        snapshot.entries.map {
            SavedEntry(it.id, it.amount, it.direction, it.description, it.categoryId, "${it.date}", it.createdAt)
        },
        snapshot.total?.let { SavedTotal(it.amount, "${it.day}", it.setAt) },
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
                    LocalDate.parse(it.date), it.createdAt)
            },
            file.total?.let { Total(it.amount, LocalDate.parse(it.day), it.setAt) },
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
        }
    }
}
