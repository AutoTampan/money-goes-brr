package app.moneygoesbrr.ui.month

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import app.moneygoesbrr.Consent
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.record.Found
import app.moneygoesbrr.record.readPicture
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.ui.Message
import app.moneygoesbrr.ui.fullTitle
import app.moneygoesbrr.ui.parts.AppDialog
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.CategoryDot
import app.moneygoesbrr.ui.parts.DialogBody
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.LineIcon
import app.moneygoesbrr.ui.parts.MoneyText
import app.moneygoesbrr.ui.parts.PillButton
import app.moneygoesbrr.ui.parts.QuestionDialog
import app.moneygoesbrr.ui.parts.largeText
import app.moneygoesbrr.ui.theme.Red
import app.moneygoesbrr.ui.theme.palette
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.delay

/** One place for the photo, so the camera can answer even when Android closed this app meanwhile. */
private fun photoFile(context: Context) = File(context.cacheDir, "pictures/receipt.jpg")

/** Asks where the picture comes from, and gives it to [model]. Stays on the page, also while nothing is asked. */
@Composable
internal fun PictureDialogs(model: MonthViewModel, show: (Message) -> Unit) {
    val context = LocalContext.current
    fun read(uri: Uri, after: () -> Unit = {}) = model.scan {
        try { readPicture(context.contentResolver, uri) } finally { after() }
    }
    val camera = rememberLauncherForActivityResult(TakePicture()) { taken ->
        val photo = photoFile(context)
        // The photo is only needed until it is read.
        if (taken) read(Uri.fromFile(photo)) { photo.delete() } else photo.delete()
    }
    val gallery = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> if (uri != null) read(uri) }
    fun open(launch: () -> Unit, problem: String) {
        model.closePicking()
        try { launch() } catch (_: ActivityNotFoundException) { show(Message(problem)) } catch (_: SecurityException) { show(Message(problem)) }
    }
    model.scanConsent?.let { ScanConsentDialog(it, model::agreeToScan, model::refuseScan) }
    if (model.picking) AppDialog("Scan a receipt", model::closePicking) {
        DialogBody {
            Text("It also reads a payment or a list of transactions from your bank or e-wallet, if you take a screenshot of it.")
        }
        PillButton("Take a photo", {
            open({
                val photo = photoFile(context).apply { parentFile?.mkdirs() }
                camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.pictures", photo))
            }, "No camera app found")
        }, Modifier.fillMaxWidth(), strong = true)
        PillButton("Choose a picture", {
            open({ gallery.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }, "No app for pictures found")
        }, Modifier.fillMaxWidth())
        PillButton("Cancel", model::closePicking, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ScanConsentDialog(consent: Consent, onAgree: () -> Unit, onRefuse: () -> Unit) = QuestionDialog(
    "Let the AI read your pictures?",
    "To read a receipt or screenshot, the AI gets the whole picture and the names of your categories. A bank screenshot can " +
        "also show your name, account number and balance, so cut those off first if you don’t want to share them. " +
        when (consent) {
            Consent.GOOGLE -> "It’s read by Google’s Gemini. On the free plan, Google can use what it gets to improve its products."
            Consent.FREE_AI -> "It’s read by the free AI on Cloudflare, which says it doesn’t keep this or train AI with it. " +
                "Each picture counts as one of your questions for the day."
        } + " The app doesn’t keep the picture.",
    "OK, use it", onAgree, onRefuse,
)

/** What the AI read in a picture. Nothing is saved until the person looked at it. */
@Composable
internal fun FoundCard(
    found: List<Found>, categories: List<Category>, today: LocalDate, busy: Boolean,
    onToggle: (Int) -> Unit, onSave: () -> Unit, onDrop: () -> Unit,
) {
    val card = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) {
        delay(400) // Until the card has grown into place.
        card.bringIntoView()
    }
    Card(Modifier.padding(outside).bringIntoViewRequester(card), PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp)) {
        Heading("Found in your picture", Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Text(
            "The AI can misread, so check the amounts before you save.",
            Modifier.padding(top = 2.dp, bottom = 6.dp), color = palette.muted, fontSize = 15.sp,
        )
        found.forEachIndexed { index, one ->
            val category = categories.find { it.id == one.categoryId }
                ?: categories.find { it.isOther && it.direction == one.direction } ?: return@forEachIndexed
            FoundRow(one, category, today) { onToggle(index) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
            PillButton("Don’t save", onDrop, Modifier.weight(1f))
            val count = found.count { it.chosen }
            PillButton(
                if (count == 1) "Save 1 entry" else "Save $count entries", onSave, Modifier.weight(1f), strong = true,
                enabled = count > 0 && !busy,
            )
        }
    }
}

@Composable
private fun FoundRow(found: Found, category: Category, today: LocalDate, onToggle: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).toggleable(found.chosen, role = Role.Checkbox) { onToggle() }
        .heightIn(min = 58.dp).padding(vertical = 6.dp),
    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    val received = found.direction == Direction.IN
    val amount = @Composable {
        MoneyText(
            (if (received) "+" else "-") + formatRupiah(found.amount),
            color = if (received) palette.good else palette.ink, fontWeight = FontWeight.Medium,
        )
    }
    val mark = Modifier.size(26.dp)
    Box(
        if (found.chosen) mark.background(Red, CircleShape) else mark.border(1.5.dp, palette.muted, CircleShape), Alignment.Center,
    ) { if (found.chosen) LineIcon(Icons.Check, tint = Color.White, size = 16.dp) }
    val below = largeText()
    if (!below) CategoryDot(category)
    Column(Modifier.weight(1f)) {
        Text(found.description, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(category.name, color = palette.muted, fontSize = 14.sp)
        Text(LocalDate.parse(found.date).fullTitle(today), color = palette.muted, fontSize = 14.sp)
        if (found.known) Text("Already recorded?", color = palette.accentText, fontSize = 14.sp)
        if (below) amount()
    }
    if (!below) amount()
}
