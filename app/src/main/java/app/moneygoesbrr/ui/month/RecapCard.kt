package app.moneygoesbrr.ui.month

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.advice.Recap
import app.moneygoesbrr.model.Category
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.ui.name
import app.moneygoesbrr.ui.parts.Card
import app.moneygoesbrr.ui.parts.CategoryDot
import app.moneygoesbrr.ui.parts.Heading
import app.moneygoesbrr.ui.parts.Icons
import app.moneygoesbrr.ui.parts.MoneyText
import app.moneygoesbrr.ui.parts.RoundButton
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.theme.palette

/** How a month went. [onSee] and [onClose] are null when that month itself is on screen. */
@Composable
fun RecapCard(recap: Recap, onSee: (() -> Unit)?, onClose: (() -> Unit)?) = Card(
    Modifier.padding(outside), PaddingValues(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 12.dp),
) {
    val before = recap.month.minusMonths(1).name()
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Heading("${recap.month.name()} recap", Modifier.weight(1f))
        if (onSee != null) TextAction("See month", onSee)
        if (onClose != null) RoundButton(Icons.Close, "Close recap", onClose, tint = palette.muted)
    }
    Column(Modifier.padding(end = 12.dp)) {
        MoneyText("You spent ${formatRupiah(recap.spent)}", fontWeight = FontWeight.Medium)
        val difference = recap.comparison?.difference
        val compared = when {
            recap.beforeIsPartial -> "You started during $before, so there’s no whole month to compare with yet."
            difference == null -> null
            difference == 0L -> "The same as in $before"
            else -> "${formatRupiah(kotlin.math.abs(difference))} ${if (difference > 0) "more" else "less"} than in $before"
        }
        if (compared != null) MoneyText(compared, color = palette.muted, fontSize = 15.sp)
        Column(Modifier.padding(top = 10.dp), Arrangement.spacedBy(8.dp)) {
            Line("Biggest", recap.biggest.category, formatRupiah(recap.biggest.total))
            recap.comparison?.up?.let { Line("Went up most", it.category, "+${formatRupiah(it.amount)}") }
            recap.comparison?.down?.let { Line("Went down most", it.category, "-${formatRupiah(-it.amount)}") }
        }
    }
}

@Composable
private fun Line(what: String, category: Category, amount: String) = Row(
    Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    CategoryDot(category, 32.dp)
    Column(Modifier.weight(1f)) {
        Text(what, color = palette.muted, fontSize = 14.sp)
        Text(category.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    MoneyText(amount, fontWeight = FontWeight.Medium)
}
