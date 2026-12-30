package com.ynea.petitscarres.reminder

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.ynea.petitscarres.MainActivity
import com.ynea.petitscarres.R
import com.ynea.petitscarres.journal
import com.ynea.petitscarres.widget.openApp
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Rappel quotidien : ses réglages, sa programmation et sa notification.
 * Le journal et les habitudes ([habits]) ont chacun le leur, indépendants.
 */
class Reminder(private val context: Context, private val habits: Boolean = false) {
    data class Settings(val on: Boolean, val time: LocalTime)

    private val prefs = context.getSharedPreferences(if (habits) "reminder_habits" else "reminder", Context.MODE_PRIVATE)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    val settings: Settings
        get() = Settings(
            on = prefs.getBoolean("on", false),
            time = LocalTime.ofSecondOfDay(prefs.getInt("minute", (if (habits) 20 else 21) * 60) * 60L),
        )

    /** Vrai si l'utilisateur a bloqué les notifications de l'app dans Android. */
    val blocked: Boolean get() = !notifications.areNotificationsEnabled()

    fun update(settings: Settings) {
        prefs.edit()
            .putBoolean("on", settings.on)
            .putInt("minute", settings.time.toSecondOfDay() / 60)
            .apply()
        schedule()
    }

    /** Programme le prochain rappel, ou annule celui en attente. Sans effet si on le rappelle. */
    fun schedule(now: ZonedDateTime = ZonedDateTime.now()) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val ring = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java).setAction(if (habits) ACTION_RING_HABITS else ACTION_RING),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val settings = settings
        if (!settings.on) return alarms.cancel(ring)
        val today = now.with(settings.time)
        val next = (if (today.isAfter(now)) today else today.plusDays(1)).toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, ring)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, ring)
        }
    }

    private fun missing(): List<String> {
        val today = LocalDate.now()
        return context.journal.trackers.value.filter { it.habit == habits && it.levelOn(today) == null }.map { it.title }
    }

    /** Affiche le rappel, sauf si la journée est déjà remplie. */
    fun ring() {
        val missing = missing()
        if (!settings.on || missing.isEmpty()) return
        notifications.createNotificationChannel(
            NotificationChannel(
                channel, if (habits) "Rappel des habitudes" else "Rappel du jour",
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        fun builder() = Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor((if (habits) 0xFF7B66C4 else 0xFF3F9BD8).toInt())
            .setContentTitle(if (habits) "Un petit moment pour toi ?" else "Et ta journée ?")
            .setContentIntent(openApp(context, if (habits) MainActivity.HABITS else MainActivity.JOURNAL))
            .setAutoCancel(true)
        val text = (if (habits) "Si tu en as envie : " else "À colorier : ") + missing.joinToString(", ")
        notifications.notify(
            id,
            builder()
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                // Les noms des thèmes sont personnels : masqués si l'écran verrouillé cache le contenu.
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(builder().setContentText(if (habits) "Tes habitudes, si tu en as envie." else "Ton journal t'attend.").build())
                .build(),
        )
    }

    /** Retire le rappel affiché une fois que tout est rempli. */
    fun dismissIfDone() {
        if (missing().isEmpty()) notifications.cancel(id)
    }

    private val channel = if (habits) "reminder_habits" else "reminder"
    private val id = if (habits) 2 else 1

    companion object {
        const val ACTION_RING = "com.ynea.petitscarres.RING"
        const val ACTION_RING_HABITS = "com.ynea.petitscarres.RING_HABITS"

        /** Les deux rappels : journal, puis habitudes. */
        fun all(context: Context) = listOf(Reminder(context), Reminder(context, habits = true))
    }
}

/** Reçoit l'alarme, et reprogramme après un redémarrage, une mise à jour ou un changement d'heure. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        when (intent.action) {
            Reminder.ACTION_RING -> Reminder(app).ring()
            Reminder.ACTION_RING_HABITS -> Reminder(app, habits = true).ring()
        }
        Reminder.all(app).forEach { it.schedule() }
    }
}
