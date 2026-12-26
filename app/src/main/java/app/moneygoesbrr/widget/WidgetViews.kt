package app.moneygoesbrr.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import app.moneygoesbrr.R
import app.moneygoesbrr.advice.percent
import app.moneygoesbrr.data.ThemeChoice
import app.moneygoesbrr.text.formatRupiah
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val RING_PIXELS = 480
private const val PADDING_DP = 14f
private const val WIDE_DP = 200f
private const val LINE_DP = 22f
private const val TITLE_DP = 24f
private const val MONEY_DP = 48f
private const val HIDDEN_AMOUNT = "Rp••••••"
private const val MOST_LINES = 4

private fun YearMonth.name(pattern: String) = format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))

/** The colours for a theme the person picked in the app. With [ThemeChoice.AUTO] the layouts follow the phone. */
private class Look(val card: Int, val track: Int, val ink: Int?, val muted: Int?)

private fun look(theme: ThemeChoice) = when (theme) {
    ThemeChoice.AUTO -> Look(R.drawable.widget_card, R.drawable.widget_track, null, null)
    ThemeChoice.LIGHT -> Look(
        R.drawable.widget_card_light, R.drawable.widget_track_light, R.color.widget_ink_light, R.color.widget_muted_light,
    )
    ThemeChoice.DARK -> Look(
        R.drawable.widget_card_dark, R.drawable.widget_track_dark, R.color.widget_ink_dark, R.color.widget_muted_dark,
    )
}

/** Draws the widget. */
class WidgetViews(private val context: Context, private val state: WidgetState) {
    private val look = look(state.theme)
    /** Null when nothing was spent. */
    private val ring = state.slices.takeIf { it.isNotEmpty() }?.let(::drawRing)

    /** [size] is in dp. */
    fun at(size: SizeF): RemoteViews {
        val width = size.width - 2 * PADDING_DP
        val height = size.height - 2 * PADDING_DP
        val wide = size.width >= WIDE_DP && width > height * 1.3f
        val card = views(R.layout.widget)
        card.setInt(android.R.id.background, "setBackgroundResource", look.card)
        card.setContentDescription(android.R.id.background, describe())
        card.removeAllViews(android.R.id.background)
        card.addView(android.R.id.background, if (wide) wide(width, height) else small(minOf(width, height)))
        return card
    }

    private fun wide(width: Float, height: Float) = views(R.layout.widget_wide).apply {
        // The ring gets 1 part of the width and the list 1.25, next to a gap. See widget_wide.xml.
        val part = (width - PADDING_DP) / 2.25f
        addView(R.id.ring_side, ring(minOf(part, height)))
        val hasMoney = state.money != WidgetMoney.Unknown
        if (hasMoney) addView(R.id.list_side, money(part * 1.25f)) else addView(R.id.list_side, title())
        val room = ((height - if (hasMoney) MONEY_DP else TITLE_DP) / LINE_DP).toInt().coerceIn(1, MOST_LINES)
        state.slices.take(room).forEach { addView(R.id.list_side, line(it)) }
        if (state.slices.isEmpty()) addView(R.id.list_side, emptyLine())
    }

    private fun title() = views(R.layout.widget_title).apply {
        setTextViewText(R.id.month, state.month.name("MMMM"))
        ink(R.id.month)
    }

    /** The total over the categories. All of it is the button, so it is easy to hit. */
    private fun money(width: Float) = views(R.layout.widget_money).apply {
        val text = amount() ?: HIDDEN_AMOUNT
        setTextViewText(R.id.amount, text)
        setTextViewTextSize(R.id.amount, TypedValue.COMPLEX_UNIT_DIP, fitting(text, width, 22f))
        muted(R.id.label)
        ink(R.id.amount)
        eye(R.id.money)
    }

    /** Only the ring, with the eye in the corner. A shown total takes the middle of the ring. */
    private fun small(diameter: Float) = views(R.layout.widget_small).apply {
        addView(R.id.ring_side, ring(diameter, amount()))
        if (state.money == WidgetMoney.Unknown) setViewVisibility(R.id.eye_corner, View.GONE) else eye(R.id.eye_corner)
    }

    private fun amount() = (state.money as? WidgetMoney.Shown)?.let { formatRupiah(it.amount) }

    /** The largest text size up to [most] at which [text] fits [width], in dp. A digit is over half as wide as high. */
    private fun fitting(text: String, width: Float, most: Float) = minOf(most, width / (text.length * 0.56f))

    /** Draws the eye, and makes [button] show or hide the total. */
    private fun RemoteViews.eye(button: Int) {
        val shown = amount()
        setImageViewResource(R.id.eye, if (shown != null) R.drawable.widget_eye else R.drawable.widget_eye_off)
        look.muted?.let { setInt(R.id.eye, "setColorFilter", context.getColor(it)) }
        setContentDescription(button, if (shown != null) "Your money: $shown. Tap to hide" else "Show your money")
        val action = if (shown != null) SpendingWidget.HIDE_MONEY else SpendingWidget.SHOW_MONEY
        setOnClickPendingIntent(button, SpendingWidget.send(context, action))
    }

    private fun ring(diameter: Float, amount: String? = null) = views(R.layout.widget_ring).apply {
        if (ring != null) setImageViewBitmap(R.id.ring, ring) else setImageViewResource(R.id.ring, look.track)
        val spent = state.spent?.let(::percent)
        setTextViewText(R.id.middle, amount ?: spent ?: state.month.name("MMM"))
        setTextViewText(R.id.caption, when {
            amount != null -> if (spent != null) "$spent spent" else "your money"
            else -> if (spent != null) "spent" else "spending"
        })
        // In dp, because the text has to fit the ring whatever text size the phone uses.
        val big = diameter * 0.24f
        setTextViewTextSize(
            R.id.middle, TypedValue.COMPLEX_UNIT_DIP,
            if (amount != null) fitting(amount, diameter * 0.74f, big) else big,
        )
        setTextViewTextSize(R.id.caption, TypedValue.COMPLEX_UNIT_DIP, diameter * 0.115f)
        ink(R.id.middle)
        muted(R.id.caption)
    }

    private fun line(slice: WidgetSlice) = views(R.layout.widget_line).apply {
        setInt(R.id.dot, "setColorFilter", slice.color)
        setTextViewText(R.id.name, slice.name)
        setTextViewText(R.id.share, percent(slice.share))
        muted(R.id.name)
        ink(R.id.share)
    }

    private fun emptyLine() = views(R.layout.widget_line).apply {
        setViewVisibility(R.id.dot, View.GONE)
        setTextViewText(R.id.name, "Nothing spent yet")
        muted(R.id.name)
    }

    /** What a screen reader says instead of the parts. */
    private fun describe(): String {
        val month = state.month.name("MMMM")
        val total = state.spent?.let { "${percent(it)} of your money spent in $month" } ?: "Spending in $month"
        val parts = state.slices.joinToString { "${it.name} ${percent(it.share)}" }.ifEmpty { "Nothing spent yet" }
        return "$total. $parts."
    }

    private fun views(layout: Int) = RemoteViews(context.packageName, layout)
    private fun RemoteViews.ink(id: Int) { look.ink?.let { setTextColor(id, context.getColor(it)) } }
    private fun RemoteViews.muted(id: Int) { look.muted?.let { setTextColor(id, context.getColor(it)) } }
}

/** The ring of the main screen, a little thicker because it is smaller here. */
private fun drawRing(slices: List<WidgetSlice>): Bitmap {
    val bitmap = createBitmap(RING_PIXELS, RING_PIXELS)
    val canvas = Canvas(bitmap)
    val stroke = RING_PIXELS * 0.09f
    val radius = RING_PIXELS / 2f - stroke / 2 - RING_PIXELS * 0.01f
    val middle = RING_PIXELS / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }
    val gap = Math.toDegrees(stroke * 1.4 / radius).toFloat()
    val free = (360f - gap * slices.size).coerceAtLeast(0f)
    var angle = -84f
    slices.forEach {
        val sweep = free * it.share.toFloat()
        paint.color = it.color
        // Never quite zero, so the smallest category still shows as a dot.
        canvas.drawArc(
            middle - radius, middle - radius, middle + radius, middle + radius,
            angle, sweep.coerceAtLeast(0.1f), false, paint,
        )
        angle += sweep + gap
    }
    return bitmap
}
