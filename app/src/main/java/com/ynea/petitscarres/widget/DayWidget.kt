package com.ynea.petitscarres.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.ynea.petitscarres.MainActivity
import com.ynea.petitscarres.R
import com.ynea.petitscarres.journal
import java.time.LocalDate
import java.time.ZoneId

/** Case 1x1 : un point d'exclamation tant qu'il manque la couleur du jour dans un thème du journal. */
class DayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refreshWidgets(context)

    companion object {
        fun build(context: Context): RemoteViews {
            val todo = todoToday(context, habits = false)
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

/** Deux cases côte à côte : le journal en bleu, les habitudes en violet, chacune avec son « ! ». */
class PairWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refreshWidgets(context)

    companion object {
        fun build(context: Context): RemoteViews {
            val journal = todoToday(context, habits = false)
            val habits = todoToday(context, habits = true)
            return RemoteViews(context.packageName, R.layout.widget_pair).apply {
                setImageViewResource(R.id.day, if (journal) R.drawable.day_todo else R.drawable.day_done)
                setImageViewResource(R.id.habits, if (habits) R.drawable.habits_todo else R.drawable.habits_done)
                setContentDescription(
                    R.id.day,
                    if (journal) "Journée à enregistrer, ouvrir le journal" else "Ouvrir le journal",
                )
                setContentDescription(
                    R.id.habits,
                    if (habits) "Habitudes à colorier, ouvrir les habitudes" else "Ouvrir les habitudes",
                )
                setOnClickPendingIntent(R.id.day, openApp(context, MainActivity.JOURNAL))
                setOnClickPendingIntent(R.id.habits, openApp(context, MainActivity.HABITS))
            }
        }
    }
}

/** Vrai s'il reste une page sans case aujourd'hui, côté journal ou côté habitudes. */
private fun todoToday(context: Context, habits: Boolean): Boolean {
    val today = LocalDate.now()
    return context.journal.trackers.value.any { it.habit == habits && it.levelOn(today) == null }
}

/** Ouvre l'app, sur un thème ou un onglet précis si [trackerId] est donné. */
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
    val pairs = manager.getAppWidgetIds(ComponentName(context, PairWidget::class.java))
    if (days.isNotEmpty()) manager.updateAppWidget(days, DayWidget.build(context))
    if (pairs.isNotEmpty()) manager.updateAppWidget(pairs, PairWidget.build(context))
    if (days.isEmpty() && pairs.isEmpty()) return

    // RTC sans réveil : si le téléphone dort à minuit, l'alarme attend qu'il se rallume.
    val midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    context.getSystemService(AlarmManager::class.java).set(
        AlarmManager.RTC, midnight + 1000,
        PendingIntent.getBroadcast(
            context, 0, Intent(context, NewDayReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ),
    )
}

/** Redessine les widgets quand le jour change. */
class NewDayReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = refreshWidgets(context)
}
