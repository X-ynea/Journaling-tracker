package com.ynea.petitscarres.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ynea.petitscarres.MainActivity
import com.ynea.petitscarres.journal
import com.ynea.petitscarres.ui.InkButton
import com.ynea.petitscarres.ui.JournalTheme
import com.ynea.petitscarres.ui.TrackerRow

/** Choix de la page à afficher, à la pose du widget ou en le reconfigurant. */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, result)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()

        fun done() {
            setResult(RESULT_OK, result)
            finish()
        }
        setContent {
            JournalTheme {
                val trackers by journal.trackers.collectAsState()
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Quelle page sur ton écran d'accueil ?", style = MaterialTheme.typography.headlineMedium)
                        trackers.forEach { tracker ->
                            TrackerRow(tracker) {
                                TrackerWidget.assign(this@WidgetConfigActivity, id, tracker.id)
                                done()
                            }
                        }
                        if (trackers.isEmpty()) {
                            Text("Ton journal est encore vide. Le widget affichera ta première page dès qu'elle existera.")
                            InkButton("Créer une page") {
                                startActivity(MainActivity.intent(this@WidgetConfigActivity, null))
                                done()
                            }
                        }
                    }
                }
            }
        }
    }
}
