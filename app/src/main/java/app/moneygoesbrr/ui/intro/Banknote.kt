package app.moneygoesbrr.ui.intro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import app.moneygoesbrr.ui.theme.Outfit

private val Line = Color(0xFF15171A)
private const val WIDTH = 460f
private const val HEIGHT = 320f

private fun path(data: String): Path = PathParser().parsePathString(data).toPath()

private val legs = path("M172 214c-2 24-4 42-2 66M230 214c2 24 4 42 2 66")
private val feet = path("M174 274c-18-2-34 6-36 22h42c4-8 2-18-6-22zM228 274c18-2 34 6 36 22h-42c-4-8-2-18 6-22z")
private val leftArm = path("M96 158c-14 32-40 34-52 6")
private val rightArm = path("M304 158c14 32 40 34 52 6")
private val thumb = path("M-10 1c-5-11-4-22 3-23 7 0 8 11 7 22")
private val palm = path("M-23 8c0-12 12-12 24-9 12 2 20 0 27-7 6-4 11 2 8 8-6 13-20 21-37 21-13 0-22-4-22-13z")
private val fingers = path("M13 5c6 0 11-2 15-5M10 12c7 0 13-2 18-6")
private val note = path("M84 88c40-16 76 12 116 0s76-16 116 0c5 44-5 88 0 132-40 14-76-10-116 0s-76 14-116 0c5-44-5-88 0-132z")
private val border = path("M100 103c34-12 66 10 100 0s66-12 100 0c3 34-3 68 0 102-34 10-66-9-100 0s-66 10-100 0c3-34-3-68 0-102z")
private val face = path("M170 134l22 5M230 134l-22 5M172 148h18M210 148h18M180 171c10 12 30 12 42-3")

/**
 * The logo: a banknote doing the "6 7", palms up, with one hand high while the other is low.
 * [beat] runs from 0 (left hand high) to 1 (right hand high).
 */
@Composable
fun Banknote(limbs: Color, beat: () -> Float, modifier: Modifier = Modifier) {
    val text = rememberTextMeasurer()
    Canvas(modifier.aspectRatio(WIDTH / HEIGHT)) {
        val rp = text.measure(
            "Rp", TextStyle(Color.White, (24f).toSp(), FontWeight.SemiBold, fontFamily = Outfit),
        )
        withTransform({
            scale(size.width / WIDTH, size.width / WIDTH, Offset.Zero)
            translate(30f, 0f)
        }) {
            drawOval(Color.Black, Offset(126f, 295f), Size(148f, 14f), alpha = 0.18f)
            line(legs, limbs, 8f)
            shape(feet, Color.White)
            val swing = -50f + 68f * beat()
            rotate(3f - 6f * beat(), Offset(200f, 260f)) {
                rotate(16f + swing, Offset(92f, 160f)) {
                    line(leftArm, limbs, 8f)
                    translate(30f, 150f) { scale(-1f, 1f, Offset.Zero) { hand() } }
                }
                rotate(16f + swing, Offset(308f, 160f)) {
                    line(rightArm, limbs, 8f)
                    translate(370f, 150f) { hand() }
                }
                shape(note, Color(0xFFE5383B))
                line(border, Color(0xFFFFD9D6), 3f)
                drawOval(Color(0xFFFFF3EA), Offset(148f, 107f), Size(104f, 92f))
                drawOval(Line, Offset(148f, 107f), Size(104f, 92f), style = Stroke(5f))
                drawText(rp, topLeft = Offset(108f, 130f - rp.firstBaseline))
                drawText(rp, topLeft = Offset(264f, 194f - rp.firstBaseline))
                line(face, Line, 5f)
                drawCircle(Line, 4f, Offset(183f, 152f))
                drawCircle(Line, 4f, Offset(221f, 152f))
            }
        }
    }
}

private fun DrawScope.hand() = rotate(-6f, Offset.Zero) {
    scale(1.3f, 1.3f, Offset.Zero) {
        shape(thumb, Color.White, 4.6f)
        shape(palm, Color.White, 4.6f)
        line(fingers, Line, 3f)
    }
}

private fun DrawScope.line(path: Path, color: Color, width: Float) =
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

private fun DrawScope.shape(path: Path, fill: Color, outline: Float = 6f) {
    drawPath(path, fill, style = Fill)
    line(path, Line, outline)
}
