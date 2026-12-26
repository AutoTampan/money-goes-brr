package app.moneygoesbrr.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

/**
 * A goal that ends is closed, never deleted. Its moves still count in the money left, because the
 * person may have set their total at any time in between.
 */
@Entity(tableName = "goals")
data class GoalRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val target: Long,
    val month: YearMonth?,
    val closed: Boolean,
)

@Entity(
    tableName = "moves",
    foreignKeys = [ForeignKey(GoalRow::class, ["id"], ["goalId"])],
)
data class MoveRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    @ColumnInfo(index = true) val goalId: Long,
    val amount: Long,
    val day: LocalDate,
    val at: Long,
    val bought: Boolean,
)

data class GoalWithSaved(@Embedded val goal: GoalRow, val saved: Long)

@Dao
interface GoalDao {
    @Query(
        """SELECT goals.*, COALESCE((SELECT SUM(amount) FROM moves WHERE goalId = goals.id), 0) AS saved
           FROM goals WHERE NOT closed ORDER BY id""",
    )
    fun openGoals(): Flow<List<GoalWithSaved>>

    @Query("SELECT * FROM goals ORDER BY id")
    suspend fun allGoals(): List<GoalRow>

    @Query("SELECT * FROM goals ORDER BY id")
    fun everyGoal(): Flow<List<GoalRow>>

    @Query("SELECT * FROM moves ORDER BY id")
    fun everyMove(): Flow<List<MoveRow>>

    @Query("SELECT * FROM goals WHERE id = :id")
    suspend fun goal(id: Long): GoalRow?

    @Query("SELECT COALESCE(SUM(amount), 0) FROM moves WHERE goalId = :id")
    suspend fun saved(id: Long): Long

    @Query("SELECT * FROM moves WHERE goalId = :id ORDER BY day DESC, at DESC, id DESC")
    fun movesOf(id: Long): Flow<List<MoveRow>>

    @Query("SELECT * FROM moves WHERE id IN (:ids) ORDER BY id")
    fun movesById(ids: List<Long>): Flow<List<MoveRow>>

    @Query("SELECT * FROM moves ORDER BY id")
    suspend fun allMoves(): List<MoveRow>

    /** What went into goals, less what came out again without being spent on them. */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM moves WHERE NOT bought AND day BETWEEN :from AND :to")
    fun moved(from: LocalDate, to: LocalDate): Flow<Long>

    @Insert suspend fun insertGoal(goal: GoalRow): Long
    @Insert suspend fun insertGoals(goals: List<GoalRow>)
    @Update suspend fun updateGoal(goal: GoalRow)
    @Insert suspend fun insertMoves(moves: List<MoveRow>): List<Long>

    @Query("DELETE FROM moves WHERE id IN (:ids)")
    suspend fun deleteMoves(ids: List<Long>)

    @Query("DELETE FROM moves")
    suspend fun deleteAllMoves()

    @Query("DELETE FROM goals")
    suspend fun deleteAllGoals()
}
