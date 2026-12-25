package app.moneygoesbrr.data

import androidx.room.withTransaction
import app.moneygoesbrr.model.Chat
import app.moneygoesbrr.model.ChatMessage
import app.moneygoesbrr.model.ChatNotes
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The one advice chat. It only leaves the phone when the person asks something, or saves a backup. */
class ChatRepository(private val db: AppDatabase) {
    private val dao = db.chat()

    fun messages(): Flow<List<ChatMessage>> = dao.messages().map { rows -> rows.map { it.toModel() } }

    /** Saves a question with its answer, and gives the id of the answer. */
    suspend fun add(question: String, answer: String, day: LocalDate): Long =
        dao.insert(listOf(ChatRow(0, true, question, day), ChatRow(0, false, answer, day))).last()

    /** What the AI gets of the chat: its notes, and only the messages those don't cover. */
    suspend fun memory(): Chat = db.withTransaction {
        val notes = dao.notes()
        Chat(dao.messagesAfter(notes?.upTo ?: 0).map { it.toModel() }, notes?.toModel())
    }

    suspend fun setNotes(notes: ChatNotes) = dao.setNotes(notes.toRow())
}

internal suspend fun ChatDao.everything() = Chat(messagesAfter(0).map { it.toModel() }, notes()?.toModel())

internal suspend fun ChatDao.replace(chat: Chat) {
    deleteMessages()
    deleteNotes()
    insert(chat.messages.map { ChatRow(it.id, it.mine, it.text, it.day) })
    chat.notes?.let { setNotes(it.toRow()) }
}

private fun ChatRow.toModel() = ChatMessage(id, mine, text, day)
private fun ChatNotesRow.toModel() = ChatNotes(text, upTo)
private fun ChatNotes.toRow() = ChatNotesRow(1, text, upTo)
