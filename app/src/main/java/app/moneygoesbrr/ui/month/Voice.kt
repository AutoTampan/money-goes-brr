package app.moneygoesbrr.ui.month

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.moneygoesbrr.data.ChoiceStorage
import app.moneygoesbrr.data.VoiceLanguage
import app.moneygoesbrr.text.spokenAmounts
import app.moneygoesbrr.ui.Message
import app.moneygoesbrr.ui.parts.AppDialog
import app.moneygoesbrr.ui.parts.DialogBody
import app.moneygoesbrr.ui.parts.MOST_TYPED
import app.moneygoesbrr.ui.parts.PillButton

/** [listen] opens the phone's own listening screen, so this app needs no access to the microphone. */
internal class Voice(val asking: Boolean, val listen: () -> Unit, val choose: (VoiceLanguage) -> Unit, val close: () -> Unit)

/** [onHeard] gets what was said, with amounts as digits. */
@Composable
internal fun rememberVoice(choices: ChoiceStorage, show: (Message) -> Unit, onHeard: (String) -> Unit): Voice {
    var asking by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && !heard.isNullOrBlank()) onHeard(spokenAmounts(heard.trim()).take(MOST_TYPED))
    }
    fun listen(language: VoiceLanguage) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.tag)
            .putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (language == VoiceLanguage.INDONESIAN) "Contoh: “kopi lima belas ribu”" else "Such as “coffee fifteen thousand”",
            )
        try { launcher.launch(intent) } catch (_: ActivityNotFoundException) {
            show(Message("This phone can’t listen here. Try the microphone on your keyboard."))
        }
    }
    return Voice(
        asking,
        { choices.voice.value?.let(::listen) ?: run { asking = true } },
        { asking = false; choices.setVoice(it); listen(it) },
        { asking = false },
    )
}

/** Asked once. A phone that listens for the wrong language writes down nonsense. */
@Composable
internal fun VoiceDialog(voice: Voice) = AppDialog("Which language will you speak?", voice.close) {
    DialogBody { Text("You can change this later in Settings, under AI.") }
    VoiceLanguage.entries.forEach { language ->
        PillButton(language.label, { voice.choose(language) }, Modifier.fillMaxWidth(), strong = true)
    }
    PillButton("Cancel", voice.close, Modifier.fillMaxWidth())
}
