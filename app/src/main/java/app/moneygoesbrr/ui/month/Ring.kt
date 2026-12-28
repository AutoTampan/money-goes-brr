package app.moneygoesbrr.ui.month

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.advice.percent
import app.moneygoesbrr.advice.share
import app.moneygoesbrr.model.MonthSummary
import app.moneygoesbrr.text.formatRupiah
import app.moneygoesbrr.ui.parts.MoneyText
import app.moneygoesbrr.ui.parts.Pressable
import app.moneygoesbrr.ui.parts.TextAction
import app.moneygoesbrr.ui.parts.color
import app.moneygoesbrr.ui.theme.palette
import kotlin.math.PI

/** [share] is the part of the ring, and [presence] is 0 while a category comes or goes. */
private data class Slice(val color: Color, val share: Float, val presence: Float)

private data class Shown(val spent: Long, val received: Long, val money: Long, val slices: Map<Long, Slice>)

private fun MonthSummary.shown(money: Long?) = Shown(
    spent, received, money ?: 0,
    spending.associate { it.category.id to Slice(it.category.color, it.total.toFloat() / spent, 1f) },
)

/** Halfway between two months or two totals. Exact at both ends. */
private fun between(from: Shown, to: Shown, part: Float): Shown {
    if (part >= 1f) return to
    fun mix(a: Float, b: Float) = a + (b - a) * part
    fun mix(a: Long, b: Long) = a + ((b - a) * part.toDouble()).toLong()
    val slices = (to.slices.keys + from.slices.keys).associateWith { id ->
        val old = from.slices[id]
        val new = to.slices[id]
        Slice(
            (new ?: old)!!.color,
            mix(old?.share ?: 0f, new?.share ?: 0f),
            mix(old?.presence ?: 0f, new?.presence ?: 0f),
        )
    }
    return Shown(mix(from.spent, to.spent), mix(from.received, to.received), mix(from.money, to.money), slices)
}

/**
 * The month's spending as a ring. Changes flow into it instead of jumping. With [money], what is left
 * is the big number. [onSetMoney] is null for a month where the total can't be set.
 */
@Composable
fun SpendingRing(
    summary: MonthSummary, money: Long?, onSetMoney: (() -> Unit)?, modifier: Modifier = Modifier,
) {
    val target = remember(summary, money) { summary.shown(money) }
    var from by remember { mutableStateOf(Shown(0, 0, 0, emptyMap())) }
    var to by remember { mutableStateOf(from) }
    val part = remember { Animatable(1f) }
    LaunchedEffect(target) {
        from = between(from, to, part.value)
        part.snapTo(0f)
        to = target
        part.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    val track = palette.raised
    Box(modifier.size(290.dp), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val shown = between(from, to, part.value)
            val stroke = 17.dp.toPx()
            val radius = 128.dp.toPx()
            val corner = Offset(center.x - radius, center.y - radius)
            val box = Size(radius * 2, radius * 2)
            val slices = shown.slices.values
            drawCircle(track, radius, style = Stroke(stroke), alpha = 1f - (slices.maxOfOrNull { it.presence } ?: 0f))

            fun degrees(px: Float) = (px / radius * 180 / PI).toFloat()
            val gap = degrees(stroke + 9.dp.toPx())
            val free = (360f - gap * slices.sumOf { it.presence.toDouble() }.toFloat()).coerceAtLeast(0f)
            var angle = -84f
            slices.forEach {
                val sweep = free * it.share
                // Never quite zero, so the smallest category still shows as a dot.
                drawArc(
                    it.color, angle, sweep.coerceAtLeast(0.1f), false, corner, box, it.presence,
                    Stroke(stroke, cap = StrokeCap.Round),
                )
                angle += sweep + gap * it.presence
            }
        }
        val shown = between(from, to, part.value)
        // The ring keeps its size, so its text can only grow a little with the phone's text size.
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f))) {
        Column(Modifier.widthIn(max = 222.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            @Composable fun big(amount: String, tag: String) = MoneyText(
                amount, Modifier.testTag(tag), fontSize = 33.sp, maxLines = 1,
            )
            @Composable fun received() =
                MoneyText("+${formatRupiah(shown.received)} in", color = palette.good, fontSize = 15.sp, maxLines = 1)
            if (money == null) {
                Text("Spent this month", color = palette.muted, fontSize = 15.sp)
                big(formatRupiah(shown.spent), "spent")
                received()
                onSetMoney?.let { TextAction("Set your money", it) }
            } else {
                Pressable(
                    onSetMoney ?: {}, enabled = onSetMoney != null, shape = RoundedCornerShape(24.dp),
                    clickLabel = "Change your money",
                ) {
                    Column(
                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Your money", color = palette.muted, fontSize = 15.sp)
                        big(formatRupiah(shown.money), "money")
                        MoneyText("-${formatRupiah(shown.spent)} spent", fontSize = 15.sp, maxLines = 1)
                        received()
                        summary.share(money)?.let {
                            Text(
                                "${percent(it)} spent",
                                Modifier.padding(top = 6.dp).background(palette.raised, CircleShape)
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                                fontSize = 14.sp, fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
        }
    }
}
