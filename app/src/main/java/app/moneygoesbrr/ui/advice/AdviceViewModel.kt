package app.moneygoesbrr.ui.advice

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.Consent
import app.moneygoesbrr.ai.AiException
import app.moneygoesbrr.ai.AiProblem
import app.moneygoesbrr.model.ChatMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The one ongoing chat about the person's money. */
class AdviceViewModel(private val graph: AppGraph, private val saved: SavedStateHandle) : ViewModel() {
    /** Null until they are read from the phone. */
    val messages: StateFlow<List<ChatMessage>?> =
        graph.chat.messages().stateIn(viewModelScope, WhileSubscribed(5_000), null)

    var text by mutableStateOf(saved.get<String>(TEXT).orEmpty())
        private set

    /** The question that is being answered. */
    var pending by mutableStateOf<String?>(null)
        private set
    var problem by mutableStateOf<AiProblem?>(null)
        private set

    /** What to ask first, before the chat may send the records. The question waits in the box. */
    var needsConsent by mutableStateOf<Consent?>(null)
        private set

    private var asking: Job? = null
    private var shortening: Job? = null

    init {
        viewModelScope.launch(graph.saving) {
            graph.resets.drop(1).collect {
                // An answer about the old records must not land in the emptied chat.
                asking?.cancel()
                shortening?.cancel()
                type("")
                problem = null
            }
        }
    }

    fun type(value: String) {
        text = value
        saved[TEXT] = value
    }

    /** Asks [question], such as one typed on another page. It waits in the box if it can't be asked now. */
    fun ask(question: String) {
        type(question)
        send()
    }

    fun send() {
        val question = text.trim()
        if (question.isEmpty() || pending != null || asking?.isActive == true) return
        asking = viewModelScope.launch(graph.saving) {
            needsConsent = graph.missingConsent()
            if (needsConsent != null) return@launch
            problem = null
            pending = question
            text = "" // The saved copy stays until there is an answer, in case Android closes the app.
            try {
                val answer = graph.advisor.ask(question)
                // Until the list has it, or the question would blink.
                messages.first { all -> all.orEmpty().any { it.id == answer } }
                saved[TEXT] = text
            } catch (e: AiException) {
                problem = e.problem
                type(text.ifBlank { question })
            } finally {
                pending = null
            }
            if (shortening?.isActive != true) shortening = viewModelScope.launch(graph.saving) { graph.advisor.shorten() }
        }
    }

    fun agree() {
        needsConsent?.let(graph::agree)
        needsConsent = null
        send()
    }

    fun refuse() { needsConsent = null }

    private companion object { const val TEXT = "question" }
}
