package app.moneygoesbrr.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import app.moneygoesbrr.model.Direction
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "repeats",
    foreignKeys = [ForeignKey(CategoryRow::class, ["id"], ["categoryId"])],
)
data class RepeatRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val amount: Long,
    val direction: Direction,
    val description: String,
    @ColumnInfo(index = true) val categoryId: Long,
    val day: Int,
    val next: LocalDate,
)

@Dao
interface RepeatDao {
    @Query("SELECT * FROM repeats ORDER BY next, id")
    fun repeats(): Flow<List<RepeatRow>>

    @Query("SELECT * FROM repeats ORDER BY id")
    suspend fun allRepeats(): List<RepeatRow>

    @Query("SELECT * FROM repeats WHERE id = :id")
    suspend fun repeat(id: Long): RepeatRow?

    @Query("SELECT * FROM repeats WHERE next <= :today ORDER BY next, id")
    suspend fun due(today: LocalDate): List<RepeatRow>

    @Insert suspend fun insertRepeats(repeats: List<RepeatRow>)
    @Update suspend fun updateRepeat(repeat: RepeatRow)

    @Query("UPDATE repeats SET categoryId = :to WHERE categoryId = :from")
    suspend fun moveRepeats(from: Long, to: Long)

    @Query("DELETE FROM repeats WHERE id = :id")
    suspend fun deleteRepeat(id: Long)

    @Query("DELETE FROM repeats")
    suspend fun deleteAllRepeats()
}
