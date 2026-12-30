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
import com.ynea.petitscarres.R
import com.ynea.petitscarres.journal
import com.ynea.petitscarres.widget.openApp
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** Rappel quotidien : ses réglages, sa programmation et sa notification. */
class Reminder(private val context: Context) {
    data class Settings(val on: Boolean, val time: LocalTime)

    private val prefs = context.getSharedPreferences("reminder", Context.MODE_PRIVATE)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    val settings: Settings
        get() = Settings(
            on = prefs.getBoolean("on", false),
            time = LocalTime.ofSecondOfDay(prefs.getInt("minute", 21 * 60) * 60L),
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
            context, 0, Intent(context, ReminderReceiver::class.java).setAction(ACTION_RING),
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
        return context.journal.trackers.value.filter { it.levelOn(today) == null }.map { it.title }
    }

    /** Affiche le rappel, sauf si la journée est déjà remplie. */
    fun ring() {
        val missing = missing()
        if (!settings.on || missing.isEmpty()) return
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, "Rappel du jour", NotificationManager.IMPORTANCE_DEFAULT),
        )
        fun builder() = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF3F9BD8.toInt())
            .setContentTitle("Et ta journée ?")
            .setContentIntent(openApp(context, null))
            .setAutoCancel(true)
        val text = "À colorier : " + missing.joinToString(", ")
        notifications.notify(
            ID,
            builder()
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                // Les noms des thèmes sont personnels : masqués si l'écran verrouillé cache le contenu.
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(builder().setContentText("Ton journal t'attend.").build())
                .build(),
        )
    }

    /** Retire le rappel affiché une fois que tout est rempli. */
    fun dismissIfDone() {
        if (missing().isEmpty()) notifications.cancel(ID)
    }

    companion object {
        const val ACTION_RING = "com.ynea.petitscarres.RING"
        private const val CHANNEL = "reminder"
        private const val ID = 1
    }
}

/** Reçoit l'alarme, et reprogramme après un redémarrage, une mise à jour ou un changement d'heure. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminder = Reminder(context.applicationContext)
        if (intent.action == Reminder.ACTION_RING) reminder.ring()
        reminder.schedule()
    }
}
