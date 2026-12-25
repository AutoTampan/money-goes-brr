package app.moneygoesbrr.model

import java.time.LocalDate

/** One message of the advice chat. [mine] ones are the person's, the others the AI's. */
data class ChatMessage(val id: Long, val mine: Boolean, val text: String, val day: LocalDate)

/** What the AI should remember of the messages up to and including [upTo]. */
data class ChatNotes(val text: String, val upTo: Long)

/** The whole advice chat, oldest message first. */
data class Chat(val messages: List<ChatMessage>, val notes: ChatNotes? = null)
