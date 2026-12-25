package app.moneygoesbrr.ui.parts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.moneygoesbrr.model.Category

private val OnCategory = Color(0xFF15171A)

/** Colours for categories the person adds, picked by id so they stay the same. */
private val extraColors = listOf(
    Color(0xFFE58FB1), Color(0xFFC9A26B), Color(0xFF9CCB5A), Color(0xFFF2885B), Color(0xFFB9A7F2), Color(0xFF5FC7A1),
)

val Category.color: Color
    get() = when (builtInKey) {
        "food" -> Color(0xFFF9B52B)
        "bills" -> Color(0xFF8574E0)
        "transport" -> Color(0xFF4C7DF5)
        "shopping", "salary" -> Color(0xFF6BA676)
        "health" -> Color(0xFFF4615C)
        "fun" -> Color(0xFF3DB4C2)
        "other_out", "other_in" -> Color(0xFF8E959C)
        else -> extraColors[(id % extraColors.size).toInt()]
    }

val Category.icon: ImageVector
    get() = when (builtInKey) {
        "food" -> Icons.Cup
        "bills" -> Icons.Bolt
        "transport" -> Icons.Car
        "shopping" -> Icons.Bag
        "health" -> Icons.Heart
        "fun" -> Icons.Ticket
        "salary" -> Icons.Received
        "other_out", "other_in" -> Icons.Dots
        else -> Icons.Tag
    }

@Composable
fun CategoryDot(category: Category, size: Dp = 40.dp) = Box(
    Modifier.size(size).background(category.color, CircleShape), Alignment.Center,
) { LineIcon(category.icon, tint = OnCategory, size = size * 0.52f) }
