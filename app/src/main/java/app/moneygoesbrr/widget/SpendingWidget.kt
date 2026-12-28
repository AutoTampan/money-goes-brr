package app.moneygoesbrr.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteException
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.core.os.BundleCompat
import app.moneygoesbrr.AppGraph
import app.moneygoesbrr.MainActivity
import app.moneygoesbrr.MoneyApp
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The home screen widget: the ring, the part of the money that is spent, the largest categories, and the total. */
class SpendingWidget : AppWidgetProvider() {
    /**
     * A new widget, a new size, a new day or a changed clock: all of them just draw it again.
     * The eye also changes whether the total shows.
     */
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_DELETED) return
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_DISABLED) {
            context.getSystemService(AlarmManager::class.java).cancel(nextDay(context))
            return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val graph = (context.applicationContext as MoneyApp).graph
                when (intent.action) {
                    SHOW_MONEY -> graph.choices.setWidgetMoney(true)
                    HIDE_MONEY -> graph.choices.setWidgetMoney(false)
                }
                refresh(context, graph)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val SHOW_MONEY = "app.moneygoesbrr.SHOW_MONEY"
        const val HIDE_MONEY = "app.moneygoesbrr.HIDE_MONEY"

        /** Without this, a slow redraw could put older figures, or a hidden total, back on the screen. */
        private val oneAtATime = Mutex()

        private fun name(context: Context) = ComponentName(context, SpendingWidget::class.java)

        /** Draws every placed widget again. Does nothing when there is none. */
        suspend fun refresh(context: Context, graph: AppGraph) = oneAtATime.withLock {
            // Null on a device without widgets.
            val manager: AppWidgetManager = AppWidgetManager.getInstance(context) ?: return@withLock
            val ids = manager.getAppWidgetIds(name(context))
            if (ids.isEmpty()) return@withLock
            // On a full phone, it still shows what there is.
            try { graph.recordDue() } catch (_: SQLiteException) { }
            val views = WidgetViews(context, graph.widgetState().first())
            ids.forEach { manager.updateAppWidget(it, draw(context, views, manager.getAppWidgetOptions(it))) }
            // A new month starts empty, even when nobody opens the app. This doesn't wake the phone.
            val midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, midnight, nextDay(context))
        }

        fun canAdd(context: Context): Boolean =
            AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true

        /** Android then asks the person where to put it. */
        fun add(context: Context) {
            AppWidgetManager.getInstance(context)?.requestPinAppWidget(name(context), null, null)
        }

        private fun nextDay(context: Context) = send(context, "app.moneygoesbrr.NEW_DAY")

        /** Has the widget receive [action]. */
        fun send(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, SpendingWidget::class.java).setAction(action).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
            PendingIntent.FLAG_IMMUTABLE,
        )

        private fun draw(context: Context, views: WidgetViews, options: Bundle): RemoteViews {
            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE,
            )
            fun at(size: SizeF) =
                views.at(size).apply { setOnClickPendingIntent(android.R.id.background, open) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val sizes = BundleCompat.getParcelableArrayList(
                    options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java,
                ).orEmpty().distinct()
                // Android picks the one that fits when the phone is turned. It takes at most 16.
                if (sizes.isNotEmpty()) return RemoteViews(sizes.take(16).associateWith(::at))
            }
            // Upright, a widget has its smallest width and its largest height.
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            return at(if (width > 0 && height > 0) SizeF(width.toFloat(), height.toFloat()) else SizeF(250f, 110f))
        }
    }
}
