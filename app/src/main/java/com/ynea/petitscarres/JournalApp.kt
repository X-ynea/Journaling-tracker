package com.ynea.petitscarres

import android.app.Application
import android.content.Context
import com.ynea.petitscarres.data.JournalStore
import com.ynea.petitscarres.reminder.HabitReminders
import com.ynea.petitscarres.reminder.Reminder
import com.ynea.petitscarres.widget.refreshWidgets
import java.io.File

class JournalApp : Application() {
    val store by lazy {
        JournalStore(File(filesDir, "journal.json")) {
            refreshWidgets(this)
            Reminder.all(this).forEach { it.dismissIfDone() }
            HabitReminders(this).run {
                schedule()
                dismissDone()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Android oublie les alarmes d'une app arrêtée de force : on la remet à chaque lancement.
        Reminder.all(this).forEach { it.schedule() }
        HabitReminders(this).schedule()
    }
}

val Context.journal: JournalStore get() = (applicationContext as JournalApp).store
