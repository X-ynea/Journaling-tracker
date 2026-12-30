package com.ynea.petitscarres.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ynea.petitscarres.MainActivity
import com.ynea.petitscarres.data.EXEMPT
import com.ynea.petitscarres.data.JournalStore
import com.ynea.petitscarres.data.PLANNED
import com.ynea.petitscarres.data.Tracker
import com.ynea.petitscarres.data.blankHabit
import com.ynea.petitscarres.data.blankTracker
import com.ynea.petitscarres.data.habitIdeas
import com.ynea.petitscarres.data.templates
import com.ynea.petitscarres.widget.TrackerWidget
import java.time.LocalDate
import org.json.JSONObject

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
    // Onglet de l'accueil : le journal ou les habitudes.
    var habits by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    // Thème affiché ; null pour l'accueil. [visit] change à chaque ouverture demandée.
    var current by rememberSaveable { mutableStateOf<String?>(null) }
    var visit by rememberSaveable { mutableIntStateOf(0) }

    fun open(id: String?) {
        draft = null
        adding = false
        current = id
        store.find(id)?.let { habits = it.habit }
        visit++
    }
    LaunchedEffect(requested) {
        if (requested == MainActivity.JOURNAL || requested == MainActivity.HABITS) {
            // Un simple onglet : on ne jette pas une page en cours d'écriture pour ça.
            if (draft == null) {
                open(null)
                habits = requested == MainActivity.HABITS
            }
            onRequestHandled()
        } else if (requested != null) {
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

                adding -> {
                    BackHandler { adding = false }
                    NewPage(
                        habits, first = false,
                        onBack = { adding = false },
                        onPick = { draft = it.toJson().toString() },
                    )
                }

                shown != null -> {
                    BackHandler { open(null) }
                    // On ne fait défiler que les pages du même onglet.
                    val siblings = trackers.filter { it.habit == shown.habit }
                    // Nouveau défilement si la liste change ou si un thème est ouvert d'ailleurs.
                    key(siblings.map { it.id }, visit) {
                        ThemeScreen(
                            store, siblings, siblings.indexOf(shown), today,
                            onCurrent = { current = it },
                            onHome = { open(null) },
                            onEdit = { draft = it.toJson().toString() },
                        )
                    }
                }

                else -> Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                    BackHandler(enabled = habits) { habits = false }
                    val pages = trackers.filter { it.habit == habits }
                    // Chaque onglet garde son propre défilement.
                    key(habits) {
                        Box(Modifier.weight(1f)) {
                            if (pages.isEmpty()) {
                                NewPage(habits, first = true, onBack = {}, onPick = { draft = it.toJson().toString() })
                            } else {
                                HomeScreen(
                                    habits, pages, today,
                                    onOpen = { open(it.id) },
                                    onCheck = { page, levelId -> store.color(page.id, today, levelId) },
                                    onAdd = { adding = true },
                                )
                            }
                        }
                    }
                    Tabs(habits) { habits = it }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    habits: Boolean,
    pages: List<Tracker>,
    today: LocalDate,
    onOpen: (Tracker) -> Unit,
    onCheck: (Tracker, String?) -> Unit,
    onAdd: () -> Unit,
) =
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.padding(top = 20.dp, bottom = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(if (habits) "Mes habitudes" else "Mon journal", style = MaterialTheme.typography.headlineLarge)
                    Text(dayName(today), color = InkSoft)
                }
                ReminderButton(habits)
            }
            pages.forEach { page ->
                if (habits) {
                    TrackerRow(
                        page, habitTotal(page, today.year),
                        end = { TodayCheck(page, today) { onCheck(page, it) } },
                    ) { onOpen(page) }
                } else {
                    TrackerRow(page, end = { TodaySquare(page, today) }) { onOpen(page) }
                }
            }
        }
        InkButton(
            if (habits) "Ajouter une habitude" else "Ajouter un thème",
            Modifier.fillMaxWidth().padding(16.dp), onClick = onAdd,
        )
    }

@Composable
private fun Tabs(habits: Boolean, onSelect: (Boolean) -> Unit) =
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp)
            .background(PaperShade, RoundedCornerShape(18.dp)).padding(4.dp).selectableGroup(),
    ) {
        @Composable
        fun tab(label: String, doodle: String, forHabits: Boolean) {
            val chosen = habits == forHabits
            Row(
            Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .background(if (chosen) Paper else Color.Transparent)
                    .selectable(chosen, role = Role.Tab) { onSelect(forHabits) }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DoodleIcon(doodle, Modifier.size(28.dp), if (chosen) Ink else InkSoft)
                Text(label, color = if (chosen) Ink else InkSoft, style = MaterialTheme.typography.titleMedium)
            }
        }
        tab("Journal", "livre", false)
        tab("Habitudes", "plante", true)
    }

/** Colorie ou efface aujourd'hui sans ouvrir la page. */
@Composable
private fun TodayCheck(habit: Tracker, today: LocalDate, onCheck: (String?) -> Unit) {
    val level = habit.levels.first()
    val done = habit.doneOn(today)
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
            .toggleable(done, role = Role.Checkbox) { onCheck(if (it) level.id else null) }
            .semantics {
                contentDescription = "${habit.title}, fait aujourd'hui"
                if (habit.levelOn(today)?.id == EXEMPT) stateDescription = "Pas prévu"
            },
        contentAlignment = Alignment.Center,
    ) { DaySquare(habit.levelOn(today)?.color, 34.dp) }
}

/** La case du jour d'un thème, vide tant qu'elle n'est pas coloriée. */
@Composable
private fun TodaySquare(tracker: Tracker, today: LocalDate) {
    val level = tracker.levelOn(today)
    val label = "Aujourd'hui : ${level?.label ?: "pas encore colorié"}"
    val modifier = Modifier.semantics { contentDescription = label }
    DaySquare(level?.color, 32.dp, modifier)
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
        BottomBar(trackers[current], current, count)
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
            title = { Text(if (tracker.habit) "Supprimer cette habitude ?" else "Supprimer ce thème ?") },
            text = {
                Text("« ${tracker.title} » et ses ${tracker.entries.values.count { it != PLANNED }} cases coloriées seront supprimés pour de bon.")
            },
            confirmButton = {
                TextButton({ onHome(); store.delete(tracker.id) }) {
                    Text(if (tracker.habit) "Supprimer l'habitude" else "Supprimer le thème", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Garder") } },
        )
    }
}

@Composable
private fun BottomBar(tracker: Tracker, index: Int, count: Int) =
    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 6.dp)) {
        DoodleIcon(tracker.doodle, Modifier.size(44.dp), InkSoft)
        Text(
            "${index + 1} sur $count",
            Modifier.align(Alignment.Center),
            color = InkSoft, fontStyle = FontStyle.Italic, style = MaterialTheme.typography.bodySmall,
        )
    }

@Composable
private fun NewPage(habits: Boolean, first: Boolean, onBack: () -> Unit, onPick: (Tracker) -> Unit) {
    val ideas = remember { if (habits) habitIdeas() else templates() }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!first) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Default.ArrowBack, "Retour à l'accueil") }
            }
            Text(
                when {
                    habits -> if (first) "Une petite habitude ?" else "Nouvelle habitude"
                    else -> if (first) "Ton journal commence ici" else "Nouveau thème"
                },
                style = MaterialTheme.typography.headlineLarge,
            )
        }
        Text(
            if (habits) "Fait, tu colories. Pas fait, la case reste vide et c'est tout. Commence par une seule, toute petite."
            else "Choisis un sujet, une couleur par réponse, et colorie une case par jour.",
            color = InkSoft,
        )
        InkButton(
            if (habits) "Inventer la mienne" else "Partir d'une page vierge",
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
        ) {
            onPick(if (habits) blankHabit() else blankTracker())
        }
        Text("Ou d'une idée, à modifier comme tu veux", style = MaterialTheme.typography.titleMedium)
        ideas.forEach { idea ->
            TrackerRow(idea) {
                // Une copie neuve : deux pages ne doivent jamais partager un identifiant.
                onPick((if (habits) habitIdeas() else templates()).first { it.title == idea.title })
            }
        }
    }
}
