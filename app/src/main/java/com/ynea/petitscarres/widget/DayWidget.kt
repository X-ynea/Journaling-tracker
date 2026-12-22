package com.ynea.petitscarres.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.widget.RemoteViews
import com.ynea.petitscarres.MainActivity
import com.ynea.petitscarres.R
import com.ynea.petitscarres.journal
import java.time.LocalDate
import java.time.ZoneId

/** Case 1x1 : un point d'exclamation tant qu'aucun thème n'a sa couleur du jour. */
class DayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refreshWidgets(context)

    companion object {
        fun build(context: Context): RemoteViews {
            val today = LocalDate.now()
            val trackers = context.journal.trackers.value
            val todo = trackers.isNotEmpty() && trackers.none { it.levelOn(today) != null }
            return RemoteViews(context.packageName, R.layout.widget_day).apply {
                setImageViewResource(R.id.day, if (todo) R.drawable.day_todo else R.drawable.day_done)
                setContentDescription(
                    R.id.day,
                    if (todo) "Journée à enregistrer, ouvrir le journal" else "Ouvrir le journal",
                )
                setOnClickPendingIntent(R.id.day, openApp(context, null))
            }
        }
    }
}

/** Ouvre l'app, sur un thème précis si [trackerId] est donné. */
internal fun openApp(context: Context, trackerId: String?): PendingIntent {
    // Une Uri distincte par thème, sinon tous les widgets partageraient le même PendingIntent.
    val intent = MainActivity.intent(context, trackerId).setData(Uri.parse("carres:page/$trackerId"))
    return PendingIntent.getActivity(
        context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/** Redessine tous les widgets posés et prévoit le passage au jour suivant. */
fun refreshWidgets(context: Context) {
    val manager = AppWidgetManager.getInstance(context) ?: return
    val days = manager.getAppWidgetIds(ComponentName(context, DayWidget::class.java))
    val trackers = manager.getAppWidgetIds(ComponentName(context, TrackerWidget::class.java))
    if (days.isNotEmpty()) manager.updateAppWidget(days, DayWidget.build(context))
    trackers.forEach { TrackerWidget.refresh(context, manager, it) }
    if (days.isEmpty() && trackers.isEmpty()) return

    // RTC sans réveil : si le téléphone dort à minuit, l'alarme attend qu'il se rallume.
    val midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    context.getSystemService(AlarmManager::class.java).set(
        AlarmManager.RTC, midnight + 1000,
        PendingIntent.getBroadcast(
            context, 0, WidgetActionReceiver.newDay(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ),
    )
}
