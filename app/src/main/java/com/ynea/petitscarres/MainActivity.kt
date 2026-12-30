package com.ynea.petitscarres

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ynea.petitscarres.ui.JournalRoot
import com.ynea.petitscarres.ui.JournalTheme

class MainActivity : ComponentActivity() {
    /** Page ou onglet demandé par un widget ou un rappel ; remise à null une fois affichée. */
    private var requested by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (savedInstanceState == null) requested = intent.getStringExtra(EXTRA_TRACKER)
        setContent {
            JournalTheme {
                JournalRoot(journal, requested, onRequestHandled = { requested = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requested = intent.getStringExtra(EXTRA_TRACKER)
    }

    companion object {
        private const val EXTRA_TRACKER = "tracker"

        /** À la place d'un identifiant de page : ouvre un onglet de l'accueil. */
        const val JOURNAL = "@journal"
        const val HABITS = "@habitudes"

        fun intent(context: Context, trackerId: String?): Intent =
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_TRACKER, trackerId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
