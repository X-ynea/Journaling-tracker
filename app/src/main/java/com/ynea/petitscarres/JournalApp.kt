package com.ynea.petitscarres

import android.app.Application
import android.content.Context
import com.ynea.petitscarres.data.JournalStore
import com.ynea.petitscarres.widget.TrackerWidget
import java.io.File

class JournalApp : Application() {
    val store by lazy {
        JournalStore(File(filesDir, "journal.json")) { TrackerWidget.refreshAll(this) }
    }
}

val Context.journal: JournalStore get() = (applicationContext as JournalApp).store
