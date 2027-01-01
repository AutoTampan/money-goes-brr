package app.moneygoesbrr.ui.parts

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.moneygoesbrr.ui.theme.palette

/** The line icons of the approved screens. */
object Icons {
    val Sliders = icon("M4 7h10M18 7h2M4 17h2M10 17h10M14 7a2 2 0 1 0 4 0a2 2 0 1 0-4 0M6 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0")
    val Left = icon("M15 5l-7 7 7 7")
    val Right = icon("M9 5l7 7-7 7")
    val Up = icon("M12 19V5M6 11l6-6 6 6")
    val Plus = icon("M12 5v14M5 12h14")
    val Eye = icon("M2 12s3.600-7 10-7 10 7 10 7-3.600 7-10 7S2 12 2 12zM9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0")
    val EyeOff = icon("M2 12s3.600-7 10-7 10 7 10 7-3.600 7-10 7S2 12 2 12zM9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0M4 3l16 18")
    val Home = icon("M4 11l8-7 8 7v8a1 1 0 0 1-1 1h-4v-6H9v6H5a1 1 0 0 1-1-1z")
    val Pie = icon("M12 3a9 9 0 1 0 9 9h-9zM16 3.900A9 9 0 0 1 20.100 8H16z")
    val List = icon("M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01")
    val Target = icon("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8M12 12h.01")
    val Chat = icon("M6 4h12a3 3 0 0 1 3 3v7a3 3 0 0 1-3 3h-6l-5 4v-4H6a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3zM8 9h8M8 12.500h5")
    val Close = icon("M6 6l12 12M18 6L6 18")
    val Calendar = icon("M6 5h12a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2zM4 10h16M8 3v4M16 3v4")

    val Cup = icon("M5 9h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5zM16 10h2a2 2 0 0 1 0 5h-2M8 3v3M12 3v3")
    val Bolt = icon("M13 3L5 14h6l-1 7 8-11h-6z")
    val Car = icon("M4 16v-4l2-5h12l2 5v4zM4 12h16M6 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0M14 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0")
    val Bag = icon("M5 8h14l-1 12H6zM9 8a3 3 0 0 1 6 0")
    val Heart = icon("M12 20s-7-4.500-7-10a4 4 0 0 1 7-2.500A4 4 0 0 1 19 10c0 5.500-7 10-7 10z")
    val Ticket = icon("M4 8h16v3a2 2 0 0 0 0 4v3H4v-3a2 2 0 0 0 0-4zM14 8v10")
    val Dots = icon("M6 12h.01M12 12h.01M18 12h.01")
    val Repeat = icon("M17 3l3 3-3 3M4 11V9a3 3 0 0 1 3-3h13M7 21l-3-3 3-3M20 13v2a3 3 0 0 1-3 3H4")
    val Key = icon("M4 15.500a4 4 0 1 0 8 0a4 4 0 1 0-8 0M11 12.500L19 4.500M15.500 8l3 3")
    val Widget = icon("M4 4h7v7H4zM15 4h5v7h-5zM4 15h7v5H4zM15 15h5v5h-5z")
    val Received = icon("M12 4v13M6 11l6 6 6-6M5 20h14")
    val Camera = icon("M4 8h3.500l1.500-2.500h6L16.500 8H20a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1zM8.500 13a3.500 3.500 0 1 0 7 0a3.500 3.500 0 1 0-7 0")
    val Mic = icon("M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3zM5.500 11a6.500 6.500 0 0 0 13 0M12 17.500V21M9 21h6")
    val Search = icon("M4 11a7 7 0 1 0 14 0a7 7 0 1 0-14 0M16 16l4.500 4.500")
    val Check = icon("M5 12.500l4.500 4.500L19 7.500")
    val Sheet = icon("M6 3h12a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM5 9h14M5 15h14M11 9v12")
    val Tag = icon("M4 4h8l8 8-8 8-8-8zM8 8h.01")

    private fun icon(path: String): ImageVector = ImageVector.Builder(
        defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).addPath(
        addPathNodes(path), stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
    ).build()
}

@Composable
fun LineIcon(
    icon: ImageVector,
    description: String? = null,
    tint: Color = palette.ink,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier,
) = Icon(icon, description, modifier.size(size), tint)
