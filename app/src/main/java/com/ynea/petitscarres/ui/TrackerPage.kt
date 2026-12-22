@file:OptIn(ExperimentalLayoutApi::class)

package com.ynea.petitscarres.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ynea.petitscarres.R
import com.ynea.petitscarres.data.Tracker
import com.ynea.petitscarres.render.GridLayout
import com.ynea.petitscarres.render.GridPainter
import java.time.LocalDate

/** Les trous de classeur, dans la marge de gauche. */
fun Modifier.binderHoles() = drawBehind {
    for (y in listOf(0.12f, 0.38f, 0.62f, 0.88f)) {
        val center = Offset(13.dp.toPx(), size.height * y)
        drawCircle(Ink.copy(alpha = 0.18f), 6.5.dp.toPx(), center)
        drawCircle(Desk, 5.5.dp.toPx(), center.copy(y = center.y + 1.dp.toPx()))
    }
}

@Composable
fun TrackerPage(
    tracker: Tracker,
    year: Int,
    today: LocalDate,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onYear: (Int) -> Unit,
    onDay: (LocalDate) -> Unit,
    onEdit: () -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
    onWidget: () -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    // La grille prend la place restante, sans que les cases deviennent trop petites à toucher.
    // Estimation : une réponse longue occupe sa propre ligne, les courtes vont par deux.
    val (long, short) = tracker.levels.partition { it.label.length > 13 }
    val legendRows = long.size + (short.size + 1) / 2
    val gridHeight = (maxHeight - 118.dp - maxOf(legendRows * 30, 56).dp).coerceIn(480.dp, 860.dp)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(end = 10.dp, bottom = 12.dp)) {
        Row(Modifier.padding(start = 10.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                tracker.title,
                Modifier.weight(1f),
                style = MaterialTheme.typography.headlineLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            PageMenu(canMoveLeft, canMoveRight, onEdit, onMove, onDelete, onWidget)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ onYear(year - 1) }) {
                Icon(Icons.AutoMirrored.Default.KeyboardArrowLeft, "Année précédente")
            }
            Text("$year", style = MaterialTheme.typography.titleMedium)
            IconButton({ onYear(year + 1) }) {
                Icon(Icons.AutoMirrored.Default.KeyboardArrowRight, "Année suivante")
            }
        }
        YearGrid(tracker, year, today, onDay, Modifier.fillMaxWidth().height(gridHeight))
        Row(Modifier.padding(start = 10.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            FlowRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                tracker.levels.forEach { level ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Swatch(level.color, 18.dp)
                        Text(level.label, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium)
                        val days = tracker.countOf(level.id, year)
                        if (days > 0) {
                            Text(
                                "$days j", Modifier.padding(start = 6.dp),
                                color = InkSoft, style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            DoodleIcon(tracker.doodle, Modifier.padding(start = 8.dp).size(56.dp))
        }
    }
}

@Composable
private fun YearGrid(
    tracker: Tracker,
    year: Int,
    today: LocalDate,
    onDay: (LocalDate) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val label = with(density) { 9.5.sp.toPx() }
    val painter = remember(label, density) {
        GridPainter(context.resources.getFont(R.font.jakarta), label, density.density)
    }
    val colors = remember(tracker) { tracker.colors() }
    val tap by rememberUpdatedState(onDay)

    // La dernière case coloriée se remplit de gauche à droite.
    var previous by remember { mutableStateOf(tracker.entries) }
    var fresh by remember { mutableStateOf<LocalDate?>(null) }
    val stroke = remember { Animatable(1f) }
    LaunchedEffect(tracker.entries) {
        val changed = tracker.entries.entries.singleOrNull { previous[it.key] != it.value }?.key
        previous = tracker.entries
        if (changed != null) {
            stroke.snapTo(0f)
            fresh = changed
            stroke.animateTo(1f, tween(380))
        }
    }

    val filled = tracker.entries.keys.count { it.year == year }
    Canvas(
        modifier
            .semantics { contentDescription = "Grille $year, $filled jours coloriés" }
            .pointerInput(year, label) {
                detectTapGestures { p ->
                    GridLayout.fit(size.width.toFloat(), size.height.toFloat(), label, landscape = false)
                        .dateAt(p.x, p.y, year)?.let(tap)
                }
            },
    ) {
        val grid = GridLayout.fit(size.width, size.height, label, landscape = false)
        drawIntoCanvas { painter.draw(it.nativeCanvas, grid, year, colors, today, fresh, stroke.value) }
    }
}

@Composable
private fun PageMenu(
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onEdit: () -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
    onWidget: () -> Unit,
) = Box {
    var open by remember { mutableStateOf(false) }
    IconButton({ open = true }) { Icon(Icons.Default.MoreVert, "Options de la page") }
    DropdownMenu(open, { open = false }) {
        @Composable
        fun item(text: String, enabled: Boolean = true, action: () -> Unit) =
            DropdownMenuItem({ Text(text) }, { open = false; action() }, enabled = enabled)
        item("Modifier la page", action = onEdit)
        item("Mettre en widget", action = onWidget)
        item("Déplacer avant", canMoveLeft) { onMove(-1) }
        item("Déplacer après", canMoveRight) { onMove(1) }
        item("Supprimer la page", action = onDelete)
    }
}
