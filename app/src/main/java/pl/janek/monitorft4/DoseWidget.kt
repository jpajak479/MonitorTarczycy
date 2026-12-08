package pl.janek.monitorft4

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private const val ACTION_TAKE = "pl.janek.monitorft4.TAKE"
private const val ACTION_UNDO = "pl.janek.monitorft4.UNDO"
private const val ACTION_REFRESH = "pl.janek.monitorft4.REFRESH"
private const val UNDO_MILLIS = 10_000L

class DoseWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TAKE -> take(context)
            ACTION_UNDO -> undo(context)
            ACTION_REFRESH,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    private fun take(context: Context) {
        val store = Store(context)
        val prefs = Prefs(context)
        val today = LocalDate.now()
        if (store.entry(today) == null) {
            store.put(Entry(today, LocalTime.now(), prefs.drug, prefs.doseMcg))
            prefs.undoUntil = System.currentTimeMillis() + UNDO_MILLIS
            schedule(context, 2, prefs.undoUntil)
        }
        refresh(context)
    }

    private fun undo(context: Context) {
        Store(context).delete(LocalDate.now())
        Prefs(context).undoUntil = 0
        refresh(context)
    }

    companion object {
        /** Rysuje wszystkie widżety od nowa i ustawia alarm na najbliższą północ. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, DoseWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, render(context))
            val midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault())
            schedule(context, 1, midnight.toInstant().toEpochMilli() + 1_000)
        }

        private fun render(context: Context): RemoteViews {
            val prefs = Prefs(context)
            val entry = Store(context).entry(LocalDate.now())
            val undoVisible = entry != null && System.currentTimeMillis() < prefs.undoUntil

            return RemoteViews(context.packageName, R.layout.widget_dose).apply {
                setImageViewResource(R.id.ring, if (entry != null) R.drawable.ring_taken else R.drawable.ring_not_taken)
                setImageViewResource(
                    R.id.icon,
                    when {
                        undoVisible -> R.drawable.ic_undo_widget
                        entry != null -> R.drawable.ic_check_widget
                        else -> R.drawable.ic_pill_widget
                    },
                )
                // Widżet ma jedno pole, więc Cofnij nie mieści się osobno: przez 10 sekund po wpisie zastępuje godzinę.
                setTextViewText(
                    R.id.label,
                    when {
                        undoVisible -> context.getString(R.string.undo)
                        entry != null -> entry.time.hhmm()
                        else -> prefs.drug.ifEmpty { context.getString(R.string.widget_setup) }
                    },
                )
                // Start aktywności z odbiornika jest blokowany, więc po wpisie widżet dostaje od razu PendingIntent do kalendarza.
                setOnClickPendingIntent(
                    R.id.ring_box,
                    when {
                        undoVisible -> broadcast(context, ACTION_UNDO)
                        entry == null && prefs.configured -> broadcast(context, ACTION_TAKE)
                        else -> openApp(context)
                    },
                )
            }
        }

        private fun broadcast(context: Context, action: String): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                action.hashCode(),
                Intent(context, DoseWidget::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        private fun openApp(context: Context): PendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        private fun schedule(context: Context, requestCode: Int, atMillis: Long) {
            val alarms = context.getSystemService(AlarmManager::class.java)
            val operation = PendingIntent.getBroadcast(
                context,
                requestCode,
                Intent(context, DoseWidget::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
            if (exact) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
            }
        }
    }
}
