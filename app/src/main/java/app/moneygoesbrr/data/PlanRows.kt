package app.moneygoesbrr.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import app.moneygoesbrr.model.PlanPart
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** One divided salary. Dividing it again replaces the row. */
@Entity(tableName = "plans")
data class PlanRow(
    @PrimaryKey val fromDay: LocalDate, val untilDay: LocalDate, val salary: Long, val parts: List<PlanPart>,
    @ColumnInfo(defaultValue = "0") val startedAt: Long,
)

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans ORDER BY fromDay")
    fun plans(): Flow<List<PlanRow>>

    @Query("SELECT * FROM plans ORDER BY fromDay")
    suspend fun allPlans(): List<PlanRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun setPlans(plans: List<PlanRow>)

    @Query("DELETE FROM plans WHERE fromDay = :from")
    suspend fun deletePlan(from: LocalDate)

    @Query("DELETE FROM plans")
    suspend fun deleteAllPlans()
}
