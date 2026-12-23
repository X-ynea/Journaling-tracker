package com.ynea.petitscarres.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ynea.petitscarres.data.JournalStore
import com.ynea.petitscarres.data.Tracker
import com.ynea.petitscarres.data.blankTracker
import com.ynea.petitscarres.data.templates
import com.ynea.petitscarres.widget.TrackerWidget
import org.json.JSONObject
import java.time.LocalDate

/** Tours complets possibles de chaque côté : en pratique, une boucle sans fin. */
private const val LAPS = 10_000

@Composable
fun JournalRoot(store: JournalStore, requested: String?, onRequestHandled: () -> Unit) {
    val trackers by store.trackers.collectAsState()
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose { }
    }
    // Le brouillon est gardé en JSON pour survivre à une rotation.
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    // Thème affiché ; null pour l'accueil. [visit] change à chaque ouverture demandée.
    var current by rememberSaveable { mutableStateOf<String?>(null) }
    var visit by rememberSaveable { mutableIntStateOf(0) }

    fun open(id: String?) {
        draft = null
        adding = false
        current = id
        visit++
    }
    LaunchedEffect(requested) {
        if (requested != null) {
            open(requested)
            onRequestHandled()
        }
    }

    Box(Modifier.fillMaxSize().background(Linen)) {
        CompositionLocalProvider(LocalContentColor provides Ink) {
            val editing = draft
            val shown = trackers.find { it.id == current }
            when {
                editing != null -> {
                    val original = remember { Tracker.fromJson(JSONObject(editing)) }
                    BackHandler { draft = null }
                    EditorScreen(
                        original,
                        isNew = store.find(original.id) == null,
                        onClose = { draft = null },
                        onSave = {
                            // Les cases ont pu changer depuis le widget pendant l'édition.
                            store.save(it.copy(entries = store.find(it.id)?.entries ?: it.entries))
                            open(it.id)
                        },
                    )
                }

                adding || trackers.isEmpty() -> {
                    BackHandler(enabled = trackers.isNotEmpty()) { adding = false }
                    NewTheme(
                        first = trackers.isEmpty(),
                        onBack = { adding = false },
                        onPick = { draft = it.toJson().toString() },
                    )
                }

                shown != null -> {
                    BackHandler { open(null) }
                    // Nouveau défilement si la liste change ou si un thème est ouvert d'ailleurs.
                    key(trackers.map { it.id }, visit) {
                        ThemeScreen(
                            store, trackers, trackers.indexOf(shown), today,
                            onCurrent = { current = it },
                            onHome = { open(null) },
                            onEdit = { draft = it.toJson().toString() },
                        )
                    }
                }

                else -> HomeScreen(trackers, today, onOpen = { open(it.id) }, onAdd = { adding = true })
            }
        }
    }
}

@Composable
private fun HomeScreen(trackers: List<Tracker>, today: LocalDate, onOpen: (Tracker) -> Unit, onAdd: () -> Unit) =
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.padding(top = 20.dp, bottom = 8.dp)) {
                Text("Mon journal", style = MaterialTheme.typography.headlineLarge)
                Text(dayName(today), color = InkSoft)
            }
            trackers.forEach { tracker ->
                TrackerRow(tracker, end = { TodaySquare(tracker, today) }) { onOpen(tracker) }
            }
        }
        InkButton("Ajouter un thème", Modifier.fillMaxWidth().padding(16.dp), onClick = onAdd)
    }

/** La case du jour d'un thème, vide tant qu'elle n'est pas coloriée. */
@Composable
private fun TodaySquare(tracker: Tracker, today: LocalDate) {
    val level = tracker.levelOn(today)
    val label = "Aujourd'hui : ${level?.label ?: "pas encore colorié"}"
    val modifier = Modifier.semantics { contentDescription = label }
    if (level != null) {
        Swatch(level.color, 32.dp, modifier)
    } else {
        Box(modifier.size(32.dp).border(1.5.dp, InkSoft.copy(alpha = 0.6f), RoundedCornerShape(8.dp)))
    }
}

@Composable
private fun ThemeScreen(
    store: JournalStore,
    trackers: List<Tracker>,
    start: Int,
    today: LocalDate,
    onCurrent: (String) -> Unit,
    onHome: () -> Unit,
    onEdit: (Tracker) -> Unit,
) {
    val context = LocalContext.current
    val count = trackers.size
    // Le défilement part du milieu d'une très longue bande où les thèmes se répètent.
    val loops = count > 1
    val pager = rememberPagerState(if (loops) count * LAPS + start else 0) { if (loops) count * LAPS * 2 else 1 }
    val current = pager.currentPage % count
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.collect { onCurrent(trackers[it % count].id) }
    }
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    var openTracker by rememberSaveable { mutableStateOf<String?>(null) }
    var openDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            val index = page % count
            val tracker = trackers[index]
            TrackerPage(
                tracker, year, today,
                canMoveLeft = index > 0,
                canMoveRight = index < trackers.lastIndex,
                onHome = onHome,
                onYear = { year = it },
                onDay = { openTracker = tracker.id; openDay = it },
                onToday = {
                    store.color(tracker.id, today, it)
                    year = today.year
                },
                onEdit = { onEdit(tracker) },
                onMove = { store.move(tracker.id, it) },
                onDelete = { deleting = tracker.id },
                onWidget = {
                    if (!TrackerWidget.requestPin(context, tracker.id)) {
                        Toast.makeText(
                            context,
                            "Appuie longuement sur ton écran d'accueil, puis Widgets, pour l'ajouter.",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                },
            )
        }
        BottomBar(trackers[current], current, count) {
            openTracker = trackers[current].id
            openDay = today
            year = today.year
        }
    }

    val sheetTracker = trackers.find { it.id == openTracker }
    val sheetDay = openDay
    if (sheetTracker != null && sheetDay != null) {
        DaySheet(
            sheetTracker, sheetDay, today,
            onDay = { openDay = it; year = it.year },
            onPick = { store.color(sheetTracker.id, sheetDay, it) },
            onDismiss = { openDay = null },
        )
    }

    trackers.find { it.id == deleting }?.let { tracker ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Supprimer ce thème ?") },
            text = {
                Text("« ${tracker.title} » et ses ${tracker.entries.size} cases coloriées seront supprimés pour de bon.")
            },
            confirmButton = {
                TextButton({ onHome(); store.delete(tracker.id) }) {
                    Text("Supprimer le thème", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Garder") } },
        )
    }
}

@Composable
private fun BottomBar(tracker: Tracker, index: Int, count: Int, onToday: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
) {
    DoodleIcon(tracker.doodle, Modifier.size(48.dp), InkSoft)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        InkButton("Colorier aujourd'hui", onClick = onToday)
        Text(
            "${index + 1} sur $count",
            color = InkSoft, fontStyle = FontStyle.Italic, style = MaterialTheme.typography.bodySmall,
        )
    }
    // Équilibre le dessin pour garder le bouton centré.
    Spacer(Modifier.size(48.dp))
}

@Composable
private fun NewTheme(first: Boolean, onBack: () -> Unit, onPick: (Tracker) -> Unit) {
    val ideas = remember { templates() }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!first) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Default.ArrowBack, "Retour à l'accueil") }
            }
            Text(
                if (first) "Ton journal commence ici" else "Nouveau thème",
                style = MaterialTheme.typography.headlineLarge,
            )
        }
        Text("Choisis un sujet, une couleur par réponse, et colorie une case par jour.", color = InkSoft)
        InkButton("Partir d'une page vierge", Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            onPick(blankTracker())
        }
        Text("Ou d'une idée, à modifier comme tu veux", style = MaterialTheme.typography.titleMedium)
        ideas.forEach { idea -> TrackerRow(idea) { onPick(templates().first { it.title == idea.title }) } }
    }
}
