package com.ynea.petitscarres.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ynea.petitscarres.data.JournalStore
import com.ynea.petitscarres.data.Tracker
import com.ynea.petitscarres.data.blankTracker
import com.ynea.petitscarres.data.templates
import com.ynea.petitscarres.widget.TrackerWidget
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate

@Composable
fun JournalRoot(store: JournalStore, requested: String?, onRequestHandled: () -> Unit) {
    val trackers by store.trackers.collectAsState()
    val pager = rememberPagerState { trackers.size + 1 }
    // Le brouillon est gardé en JSON pour survivre à une rotation.
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    var goTo by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(requested) {
        if (requested != null) {
            draft = null
            goTo = requested
            onRequestHandled()
        }
    }
    LaunchedEffect(goTo, trackers, draft) {
        if (goTo != null && draft == null) {
            val index = trackers.indexOfFirst { it.id == goTo }
            if (index >= 0) pager.scrollToPage(index)
            goTo = null
        }
    }

    Box(Modifier.fillMaxSize().background(Linen)) {
        val editing = draft
        if (editing == null) {
            JournalScreen(store, trackers, pager, onEdit = { draft = it.toJson().toString() }, onGoTo = { goTo = it })
        } else {
            val original = remember { Tracker.fromJson(JSONObject(editing)) }
            BackHandler { draft = null }
            EditorScreen(
                original,
                isNew = store.find(original.id) == null,
                onClose = { draft = null },
                onSave = {
                    // Les cases ont pu changer depuis le widget pendant l'édition.
                    store.save(it.copy(entries = store.find(it.id)?.entries ?: it.entries))
                    goTo = it.id
                    draft = null
                },
            )
        }
    }
}

@Composable
private fun JournalScreen(
    store: JournalStore,
    trackers: List<Tracker>,
    pager: PagerState,
    onEdit: (Tracker) -> Unit,
    onGoTo: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose { }
    }
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    var openTracker by rememberSaveable { mutableStateOf<String?>(null) }
    var openDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        HorizontalPager(
            pager,
            Modifier.weight(1f),
            key = { trackers.getOrNull(it)?.id ?: "nouvelle" },
        ) { index ->
            Box(Modifier.zIndex(-index.toFloat()).pageTurn(pager, index)) {
                PaperSheet {
                    val tracker = trackers.getOrNull(index)
                    if (tracker == null) {
                        NewPage(first = trackers.isEmpty(), onPick = onEdit)
                    } else {
                        TrackerPage(
                            tracker, year, today,
                            canMoveLeft = index > 0,
                            canMoveRight = index < trackers.lastIndex,
                            onYear = { year = it },
                            onDay = { openTracker = tracker.id; openDay = it },
                            onEdit = { onEdit(tracker) },
                            onMove = { store.move(tracker.id, it); onGoTo(tracker.id) },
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
                }
            }
        }
        BottomBar(trackers, pager.currentPage, onSelect = { scope.launch { pager.animateScrollToPage(it) } }) {
            openTracker = it.id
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
            title = { Text("Arracher cette page ?") },
            text = {
                Text("« ${tracker.title} » et ses ${tracker.entries.size} cases coloriées seront supprimées pour de bon.")
            },
            confirmButton = {
                TextButton({ store.delete(tracker.id); deleting = null }) {
                    Text("Supprimer la page", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Garder") } },
        )
    }
}

/** La page sortante pivote autour de la reliure et découvre la suivante, restée à plat dessous. */
private fun Modifier.pageTurn(pager: PagerState, index: Int): Modifier {
    fun offset() = (pager.currentPage - index) + pager.currentPageOffsetFraction
    // Deux calques : réunies dans un seul, la rotation s'appliquerait aussi au glissement.
    return graphicsLayer {
        val offset = offset()
        translationX = if (offset > -1f && offset < 1f) offset * size.width else 0f
    }.graphicsLayer {
        transformOrigin = TransformOrigin(0f, 0.5f)
        cameraDistance = 14f * density
        val turned = offset().coerceIn(0f, 1f)
        rotationY = -90f * turned
        // L'ombre ne sert qu'à détacher la page qui se soulève.
        shadowElevation = if (turned > 0f && turned < 1f) 16.dp.toPx() else 0f
    }
}

@Composable
private fun BottomBar(
    trackers: List<Tracker>,
    current: Int,
    onSelect: (Int) -> Unit,
    onToday: (Tracker) -> Unit,
) {
    val tracker = trackers.getOrNull(current)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 84.dp).padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tracker == null) {
            if (trackers.isNotEmpty()) {
                TextButton({ onSelect(trackers.lastIndex) }) { Text("Revenir au journal") }
            }
        } else {
            DoodleIcon(tracker.doodle, Modifier.size(48.dp), InkSoft)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                InkButton("Colorier aujourd'hui") { onToday(tracker) }
                Text(
                    "page ${current + 1} sur ${trackers.size}",
                    color = InkSoft, fontStyle = FontStyle.Italic, style = MaterialTheme.typography.bodySmall,
                )
            }
            FilledIconButton(
                { onSelect(trackers.size) }, Modifier.size(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = IconButtonDefaults.filledIconButtonColors(PaperShade, Ink),
            ) { Icon(Icons.Default.Add, "Nouvelle page") }
        }
    }
}

@Composable
private fun NewPage(first: Boolean, onPick: (Tracker) -> Unit) {
    val ideas = remember { templates() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            if (first) "Ton journal commence ici" else "Nouvelle page",
            style = MaterialTheme.typography.headlineLarge,
        )
        Text(
            "Choisis un sujet, une couleur par réponse, et colorie une case par jour.",
            color = InkSoft,
        )
        InkButton("Partir d'une page vierge", Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            onPick(blankTracker())
        }
        Text("Ou d'une idée, à modifier comme tu veux", style = MaterialTheme.typography.titleMedium)
        ideas.forEach { idea -> TrackerRow(idea) { onPick(templates().first { it.title == idea.title }) } }
    }
}

@Composable
private fun PaperSheet(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize().background(Linen)) {
    CompositionLocalProvider(LocalContentColor provides Ink, content = content)
}
