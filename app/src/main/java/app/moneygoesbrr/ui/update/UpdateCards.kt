package app.moneygoesbrr.ui.update

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.RoundButton
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.theme.palette
import app.moneygoesbrr.update.Step
import app.moneygoesbrr.update.UpdateState
import app.moneygoesbrr.update.Updater

private const val BY_HAND = "https://github.com/AutoTampan/money-goes-brr#install-or-update"

/** On the main screen, while a newer version is waiting. */
@Composable
fun UpdateCard(ready: UpdateState.Ready, updater: Updater) = Card(
    Modifier.padding(horizontal = 16.dp, vertical = 4.dp).animateContentSize(),
    PaddingValues(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 14.dp),
) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Heading("Version ${ready.update.versionName} is out", Modifier.weight(1f))
        RoundButton(Icons.Close, "Close update", updater::close, tint = palette.muted)
    }
    UpdateSteps(ready, updater)
}

/** In Settings, always. */
@Composable
fun VersionCard(version: String, updater: Updater) = Card(
    Modifier.animateContentSize(), PaddingValues(start = 18.dp, top = 14.dp, end = 10.dp, bottom = 14.dp),
) {
    val state by updater.state.collectAsStateWithLifecycle()
    val ready = state as? UpdateState.Ready
    val text = "You have $version." + when (state) {
        UpdateState.NotChecked -> ""
        UpdateState.Checking -> " Checking for a newer one…"
        UpdateState.UpToDate -> " That’s the newest."
        UpdateState.CheckFailed -> " Couldn’t check for a newer one."
        is UpdateState.Ready -> " Version ${ready?.update?.versionName} is out."
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Heading("App version")
            Text(
                text, Modifier.padding(top = 2.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = palette.muted, fontSize = 15.sp,
            )
        }
        if (ready == null) PillButton("Check", updater::check, enabled = state != UpdateState.Checking)
    }
    if (ready != null) UpdateSteps(ready, updater)
}

@Composable
private fun UpdateSteps(ready: UpdateState.Ready, updater: Updater) {
    val links = LocalUriHandler.current
    val text = when (ready.step) {
        Step.OFFERED -> ready.update.notes.ifEmpty { "Your entries stay." }
        Step.NEEDS_PERMISSION ->
            "Android needs your OK once. Turn on “Allow from this source”, then come back here."
        Step.DOWNLOADING -> "Downloading… ${(ready.progress * 100).toInt()}%"
        Step.INSTALLING -> "Installing… The app closes when it’s done. Open it again to use the new version."
        Step.DOWNLOAD_FAILED -> "The download didn’t work. Check your internet and try again."
        Step.INSTALL_FAILED -> "Android couldn’t install it. Try again, or get the file yourself. Don’t uninstall the app."
    }
    Text(text, Modifier.padding(end = 12.dp, bottom = 10.dp), color = palette.muted, fontSize = 15.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        when (ready.step) {
            Step.OFFERED -> PillButton("Update", updater::update, strong = true)
            Step.NEEDS_PERMISSION -> PillButton("Open settings", updater::askPermission, strong = true)
            Step.DOWNLOADING, Step.INSTALLING -> PillButton("Update", {}, strong = true, enabled = false)
            Step.DOWNLOAD_FAILED, Step.INSTALL_FAILED -> PillButton("Try again", updater::update, strong = true)
        }
        if (ready.step == Step.INSTALL_FAILED) TextAction("Get the file", {
            // This only fails on a phone without a browser.
            try { links.openUri(BY_HAND) } catch (_: IllegalArgumentException) { }
        })
    }
}
