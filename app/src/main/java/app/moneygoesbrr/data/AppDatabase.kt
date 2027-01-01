package app.moneygoesbrr.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.PlanPart
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json

@Entity(tableName = "categories")
data class CategoryRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val direction: Direction,
    val isOther: Boolean,
    val builtInKey: String?,
)

@Entity(
    tableName = "entries",
    foreignKeys = [ForeignKey(CategoryRow::class, ["id"], ["categoryId"])],
)
data class EntryRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val amount: Long,
    val direction: Direction,
    val description: String,
    @ColumnInfo(index = true) val categoryId: Long,
    @ColumnInfo(index = true) val date: LocalDate,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "0") val fromGoal: Long = 0,
)

/** The one row holds what the person had when they last set it. There is none until they do. */
@Entity(tableName = "money")
data class MoneyRow(@PrimaryKey val id: Long, val amount: Long, val day: LocalDate, val setAt: Long)

data class TotalRow(val categoryId: Long, val total: Long, val fromGoals: Long)
data class UsedCategory(val description: String, val categoryId: Long)

/** Dates are stored as ISO text, which sorts in date order. */
class Converters {
    @TypeConverter fun toText(date: LocalDate): String = date.toString()
    @TypeConverter fun toDate(text: String): LocalDate = LocalDate.parse(text)
    @TypeConverter fun monthToText(month: YearMonth): String = month.toString()
    @TypeConverter fun toMonth(text: String): YearMonth = YearMonth.parse(text)
    @TypeConverter fun partsToText(parts: List<PlanPart>): String = Json.encodeToString(parts)
    @TypeConverter fun toParts(text: String): List<PlanPart> = Json.decodeFromString(text)
}

@Dao
interface MoneyDao {
    @Query("SELECT * FROM categories ORDER BY direction = 'IN', isOther, id")
    fun categories(): Flow<List<CategoryRow>>

    @Query("SELECT * FROM categories ORDER BY direction = 'IN', isOther, id")
    suspend fun categoriesNow(): List<CategoryRow>

    @Query(
        """SELECT categoryId, SUM(amount) AS total, SUM(fromGoal) AS fromGoals FROM entries
           WHERE date BETWEEN :from AND :to GROUP BY categoryId ORDER BY total DESC, categoryId""",
    )
    fun totals(from: LocalDate, to: LocalDate): Flow<List<TotalRow>>

    @Query(
        """SELECT * FROM entries WHERE date BETWEEN :from AND :to
           AND (:categoryId IS NULL OR categoryId = :categoryId)
           ORDER BY date DESC, createdAt DESC, id DESC""",
    )
    fun entries(from: LocalDate, to: LocalDate, categoryId: Long?): Flow<List<EntryRow>>

    @Query("SELECT * FROM entries WHERE id IN (:ids) ORDER BY id")
    fun entriesById(ids: List<Long>): Flow<List<EntryRow>>

    @Query("SELECT * FROM entries ORDER BY id")
    suspend fun allEntries(): List<EntryRow>

    @Query("SELECT * FROM entries ORDER BY id")
    fun everyEntry(): Flow<List<EntryRow>>

    @Query("SELECT * FROM entries ORDER BY date DESC, createdAt DESC, id DESC")
    fun newestEntries(): Flow<List<EntryRow>>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun entry(id: Long): EntryRow?

    @Query("SELECT description, categoryId FROM entries ORDER BY createdAt, id")
    suspend fun usedCategories(): List<UsedCategory>

    @Query("SELECT * FROM entries WHERE date BETWEEN :from AND :to AND direction = 'OUT'")
    suspend fun spendingBetween(from: LocalDate, to: LocalDate): List<EntryRow>

    @Query("SELECT MIN(date) FROM entries")
    suspend fun firstDay(): LocalDate?

    @Query("SELECT MIN(date) FROM entries WHERE direction = 'OUT'")
    fun firstSpending(): Flow<LocalDate?>

    /**
     * What is left now. It starts from the total the person set, and leaves out the entries and saving
     * moves that total already counted. Without one it starts from zero and counts everything, or is null
     * while no money came in, because spending alone doesn't say what is left.
     */
    @Query(
        """SELECT start.amount + COALESCE((
             SELECT SUM(CASE direction WHEN 'IN' THEN entries.amount ELSE -entries.amount END) FROM entries
             WHERE entries.createdAt > start.setAt AND entries.date >= start.day
           ), 0) - COALESCE((
             SELECT SUM(moves.amount) FROM moves WHERE moves.at > start.setAt AND moves.day >= start.day
           ), 0) FROM (
             SELECT amount, day, setAt FROM money
             UNION ALL SELECT 0, '', -1 WHERE NOT EXISTS (SELECT * FROM money)
               AND EXISTS (SELECT * FROM entries WHERE direction = 'IN')
           ) AS start""",
    )
    fun moneyLeft(): Flow<Long?>

    @Query("SELECT EXISTS(SELECT * FROM money)")
    fun hasMoney(): Flow<Boolean>

    @Query("SELECT * FROM money")
    suspend fun moneyNow(): MoneyRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun setMoney(row: MoneyRow)

    @Query("DELETE FROM money")
    suspend fun deleteMoney()

    @Insert suspend fun insertEntries(entries: List<EntryRow>): List<Long>
    @Update suspend fun updateEntry(entry: EntryRow)

    @Query("DELETE FROM entries WHERE id IN (:ids)")
    suspend fun deleteEntries(ids: List<Long>)

    @Query("DELETE FROM entries")
    suspend fun deleteAllEntries()

    @Insert suspend fun insertCategories(categories: List<CategoryRow>)
    @Update suspend fun updateCategory(category: CategoryRow)

    @Query("UPDATE entries SET categoryId = :to WHERE categoryId = :from")
    suspend fun moveEntries(from: Long, to: Long)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategory(id: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()
}

@Database(
    entities = [CategoryRow::class, EntryRow::class, MoneyRow::class, GoalRow::class, MoveRow::class, RepeatRow::class,
        ChatRow::class, ChatNotesRow::class, PlanRow::class],
    version = 7,
    autoMigrations = [AutoMigration(1, 2), AutoMigration(2, 3), AutoMigration(3, 4), AutoMigration(4, 5),
        AutoMigration(5, 6), AutoMigration(6, 7)],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun money(): MoneyDao
    abstract fun goals(): GoalDao
    abstract fun repeats(): RepeatDao
    abstract fun chat(): ChatDao
    abstract fun plans(): PlanDao

    companion object {
        /** [onDamaged] is called when the file can't be read any more. Android then deletes it, and the app starts empty. */
        fun open(context: Context, name: String = "money.db", onDamaged: () -> Unit = {}): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, name)
                .openHelperFactory { FrameworkSQLiteOpenHelperFactory().create(it.telling(onDamaged)) }
                .addCallback(FirstCategories).build()

        fun inMemory(context: Context): AppDatabase =
            Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .addCallback(FirstCategories).allowMainThreadQueries().build()
    }
}

private fun SupportSQLiteOpenHelper.Configuration.telling(onDamaged: () -> Unit): SupportSQLiteOpenHelper.Configuration {
    val room = callback
    val telling = object : SupportSQLiteOpenHelper.Callback(room.version) {
        override fun onConfigure(db: SupportSQLiteDatabase) = room.onConfigure(db)
        override fun onCreate(db: SupportSQLiteDatabase) = room.onCreate(db)
        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = room.onUpgrade(db, oldVersion, newVersion)
        override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = room.onDowngrade(db, oldVersion, newVersion)
        override fun onOpen(db: SupportSQLiteDatabase) = room.onOpen(db)
        override fun onCorruption(db: SupportSQLiteDatabase) {
            onDamaged()
            room.onCorruption(db)
        }
    }
    return SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(telling)
        .noBackupDirectory(useNoBackupDirectory).allowDataLossOnRecovery(allowDataLossOnRecovery).build()
}

private object FirstCategories : RoomDatabase.Callback() {
    private val rows = listOf(
        listOf("Food & drink", "OUT", 0, "food"),
        listOf("Transport", "OUT", 0, "transport"),
        listOf("Bills", "OUT", 0, "bills"),
        listOf("Shopping", "OUT", 0, "shopping"),
        listOf("Health", "OUT", 0, "health"),
        listOf("Fun", "OUT", 0, "fun"),
        listOf("Other", "OUT", 1, "other_out"),
        listOf("Salary", "IN", 0, "salary"),
        listOf("Other", "IN", 1, "other_in"),
    )

    override fun onCreate(db: SupportSQLiteDatabase) = rows.forEach { row ->
        db.execSQL(
            "INSERT INTO categories (name, direction, isOther, builtInKey) VALUES (?, ?, ?, ?)",
            row.toTypedArray(),
        )
    }
}
