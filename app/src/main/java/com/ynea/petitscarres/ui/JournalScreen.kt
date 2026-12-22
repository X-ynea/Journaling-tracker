package com.ynea.petitscarres.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

    Box(Modifier.fillMaxSize().background(Desk)) {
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
            Box(Modifier.zIndex(-index.toFloat()).pageTurn(pager, index).padding(10.dp)) {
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
        rotationY = -90f * offset().coerceIn(0f, 1f)
    }
}

@Composable
private fun BottomBar(
    trackers: List<Tracker>,
    current: Int,
    onSelect: (Int) -> Unit,
    onToday: (Tracker) -> Unit,
) = Column(
    Modifier.fillMaxWidth().padding(bottom = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    val list = rememberLazyListState()
    LaunchedEffect(current) { list.animateScrollToItem((current - 3).coerceAtLeast(0)) }
    LazyRow(state = list, horizontalArrangement = Arrangement.Center) {
        items(trackers.size + 1) { i ->
            val tracker = trackers.getOrNull(i)
            Box(
                Modifier.size(44.dp)
                    .selectable(i == current, role = Role.Tab) { onSelect(i) }
                    .semantics { contentDescription = tracker?.title ?: "Nouvelle page" },
                contentAlignment = Alignment.Center,
            ) {
                val size = if (i == current) 24.dp else 15.dp
                if (tracker != null) {
                    Swatch(tracker.levels.first().color, size)
                } else {
                    Icon(Icons.Default.Add, null, Modifier.size(size + 4.dp), tint = Paper)
                }
            }
        }
    }
    trackers.getOrNull(current)?.let { tracker ->
        InkButton("Colorier aujourd'hui") { onToday(tracker) }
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
fun PaperSheet(content: @Composable () -> Unit) = Box(
    Modifier.fillMaxSize()
        .graphicsLayer { shadowElevation = 8.dp.toPx(); shape = RoundedCornerShape(6.dp, 18.dp, 18.dp, 6.dp); clip = true }
        .background(Paper)
        .binderHoles()
        .padding(start = 24.dp),
) { CompositionLocalProvider(LocalContentColor provides Ink, content = content) }
