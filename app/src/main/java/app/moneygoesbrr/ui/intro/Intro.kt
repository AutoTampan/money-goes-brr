package app.moneygoesbrr.ui.intro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.ui.pageBackground
import app.moneygoesbrr.ui.theme.palette
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay

private const val LENGTH_MS = 2_900

private val Swing = CubicBezierEasing(0.5f, 0f, 0.3f, 1f)
private val Overshoot = CubicBezierEasing(0.2f, 1.5f, 0.4f, 1f)

/** How far a step that starts at [start] and lasts [length] ms is, from 0 to 1. */
private fun Float.step(start: Int, length: Int, easing: Easing = LinearEasing): Float =
    easing.transform(((this - start) / length).coerceIn(0f, 1f))

/** 0 at both ends and 1 halfway. */
private fun arc(part: Float): Float = sin(part * PI).toFloat()

/**
 * Each time the app opens: the letters MBG swap into MGB, the app's initials, and then the logo
 * and the full name appear. A tap skips it.
 */
@Composable
fun Intro(onEnd: () -> Unit) {
    val end by rememberUpdatedState(onEnd)
    LaunchedEffect(Unit) {
        delay(LENGTH_MS.toLong())
        end()
    }
    // One clock for every step. With animations off on the phone, it jumps to the final picture.
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) { clock.animateTo(LENGTH_MS.toFloat(), tween(LENGTH_MS, easing = LinearEasing)) }
    val forever = rememberInfiniteTransition(label = "intro")
    val beat by forever.animateFloat(
        0f, 1f, infiniteRepeatable(tween(500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "6 7",
    )
    val shake by forever.animateFloat(
        -1f, 1f, infiniteRepeatable(tween(80, easing = LinearEasing), RepeatMode.Reverse), label = "brr",
    )
    Column(
        Modifier.fillMaxSize().pageBackground()
            .clickable(interactionSource = null, indication = null) { end() }
            .clearAndSetSemantics {
                testTag = "intro"
                contentDescription = "money goes brr"
                onClick("Skip") { end(); true }
            }
            .padding(bottom = 40.dp),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Banknote(palette.ink, { beat }, Modifier.widthIn(max = 420.dp).fillMaxWidth().graphicsLayer {
            val size = clock.value.step(1_350, 450, Overshoot)
            scaleX = size
            scaleY = size
            transformOrigin = TransformOrigin(0.5f, 0.92f)
        })
        Initials({ clock.value }, Modifier.padding(top = 10.dp))
        Row(Modifier.padding(top = 4.dp), Arrangement.spacedBy(8.dp)) {
            Word("money", 1_500, { clock.value }, palette.ink)
            Word("goes", 1_600, { clock.value }, palette.ink)
            Word("brr", 1_700, { clock.value }, palette.accentText, Modifier.graphicsLayer {
                translationX = shake * 2.dp.toPx()
                rotationZ = shake * 2f
            })
        }
    }
}

/** Starts as MBG in the middle of the screen. The B hops over the G, and MGB drops into place. */
@Composable
private fun Initials(time: () -> Float, modifier: Modifier) {
    // The letters differ in width, so each moves by the width of the other.
    var widthOfG by remember { mutableIntStateOf(0) }
    var widthOfB by remember { mutableIntStateOf(0) }
    Row(modifier.graphicsLayer {
        translationY = -190.dp.toPx() * (1 - time().step(1_250, 400, Swing))
        val land = time().step(1_150, 300)
        scaleX = 1 + 0.1f * arc(land) * (1 - land)
        scaleY = 1 - 0.13f * arc(land) * (1 - land)
    }, Arrangement.spacedBy(Gap)) {
        Letter("M", 20, time, palette.ink)
        Letter("G", 180, time, palette.ink, Modifier.onSizeChanged { widthOfG = it.width }) { swap, away ->
            translationX = (widthOfB + Gap.toPx()) * (1 - swap)
            translationY = size.height * 0.4f * away
            rotationZ = -10 * away
        }
        Letter("B", 100, time, palette.accentText, Modifier.onSizeChanged { widthOfB = it.width }) { swap, away ->
            translationX = -(widthOfG + Gap.toPx()) * (1 - swap)
            translationY = size.height * -0.57f * away
            rotationZ = 14 * away
        }
    }
}

private val Gap = 4.dp

/** [move] gets how far the swap is, and how far the letter is from the line it stands on. */
@Composable
private fun Letter(
    text: String, start: Int, time: () -> Float, color: Color, modifier: Modifier = Modifier,
    move: GraphicsLayerScope.(swap: Float, away: Float) -> Unit = { _, _ -> },
) = Text(
    text,
    modifier.graphicsLayer {
        val pop = time().step(start, 300, Overshoot)
        scaleX = 0.3f + 0.7f * pop
        scaleY = scaleX
        alpha = time().step(start, 150)
        move(time().step(650, 550, Swing), arc(time().step(650, 550)))
    },
    color = color, fontSize = 100.sp, lineHeight = 126.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
)

@Composable
private fun Word(text: String, start: Int, time: () -> Float, color: Color, modifier: Modifier = Modifier) = Text(
    text,
    Modifier.graphicsLayer {
        val rise = time().step(start, 350, LinearOutSlowInEasing)
        alpha = rise
        translationY = (1 - rise) * 36.dp.toPx()
    }.then(modifier),
    color = color, fontSize = 30.sp, fontWeight = FontWeight.Medium, maxLines = 1,
)
