package app.moneygoesbrr.ui.intro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.ui.pageBackground
import app.moneygoesbrr.ui.theme.palette
import kotlinx.coroutines.delay

private const val LENGTH_MS = 2_600L

/** The logo and the name, for a moment, each time the app opens. A tap skips it. */
@Composable
fun Intro(onEnd: () -> Unit) {
    val end by rememberUpdatedState(onEnd)
    LaunchedEffect(Unit) {
        delay(LENGTH_MS)
        end()
    }
    val pop = remember { Animatable(0.2f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 300f)) }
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
            .padding(bottom = 60.dp),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Banknote(palette.ink, { beat }, Modifier.widthIn(max = 420.dp).fillMaxWidth().graphicsLayer {
            scaleX = pop.value
            scaleY = pop.value
            transformOrigin = TransformOrigin(0.5f, 0.92f)
        })
        Row(Modifier.padding(top = 26.dp), Arrangement.spacedBy(11.dp)) {
            Word("money", 350, palette.ink)
            Word("goes", 500, palette.ink)
            Word("brr", 650, palette.accentText, Modifier.graphicsLayer {
                translationX = shake * 3.dp.toPx()
                rotationZ = shake * 2f
            })
        }
    }
}

@Composable
private fun Word(text: String, delayMs: Int, color: Color, modifier: Modifier = Modifier) {
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(350, delayMs)) }
    Text(
        text,
        Modifier.graphicsLayer {
            alpha = rise.value
            translationY = (1 - rise.value) * 36.dp.toPx()
        }.then(modifier),
        color = color, fontSize = 42.sp, fontWeight = FontWeight.Medium, maxLines = 1,
    )
}
