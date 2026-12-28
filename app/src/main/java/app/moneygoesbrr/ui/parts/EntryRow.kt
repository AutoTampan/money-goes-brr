package app.moneygoesbrr.ui.parts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.ui.theme.palette

/** One entry. Tapping it opens the form. */
@Composable
fun EntryRow(
    entry: Entry,
    category: Category,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    note: String = if (entry.fromGoal > 0) "${category.name}, from savings" else category.name,
    showEdit: Boolean = false,
) = Pressable(onClick, modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(vertical = 6.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        // Large text needs the whole width for the words, so the amount goes under them.
        val below = largeText()
        val received = entry.direction == Direction.IN
        val amount = @Composable {
            MoneyText(
                (if (received) "+" else "-") + formatRupiah(entry.amount),
                color = if (received) palette.good else palette.ink, fontWeight = FontWeight.Medium,
            )
        }
        CategoryDot(category)
        Column(Modifier.weight(1f)) {
            Text(entry.description, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(note, color = palette.muted, fontSize = 14.sp)
            if (below) amount()
        }
        if (!below) amount()
        if (showEdit) Text("Edit", color = palette.accentText, fontWeight = FontWeight.Medium)
    }
}
