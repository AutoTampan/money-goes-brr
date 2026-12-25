package app.moneygoesbrr.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** There is one advice chat, so a message needs no chat id. */
@Entity(tableName = "chat")
data class ChatRow(@PrimaryKey(autoGenerate = true) val id: Long, val mine: Boolean, val text: String, val day: LocalDate)

/** The one row holds the AI's notes about messages that are too old to send in full. */
@Entity(tableName = "chat_notes")
data class ChatNotesRow(@PrimaryKey val id: Long, val text: String, val upTo: Long)

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat ORDER BY id")
    fun messages(): Flow<List<ChatRow>>

    @Query("SELECT * FROM chat WHERE id > :id ORDER BY id")
    suspend fun messagesAfter(id: Long): List<ChatRow>

    @Query("SELECT * FROM chat_notes")
    suspend fun notes(): ChatNotesRow?

    @Insert suspend fun insert(messages: List<ChatRow>): List<Long>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun setNotes(notes: ChatNotesRow)

    @Query("DELETE FROM chat")
    suspend fun deleteMessages()

    @Query("DELETE FROM chat_notes")
    suspend fun deleteNotes()
}
