@file:OptIn(ExperimentalLayoutApi::class)

package com.ynea.petitscarres.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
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
import com.ynea.petitscarres.data.EXEMPT
import com.ynea.petitscarres.data.Tracker
import com.ynea.petitscarres.render.GridLayout
import com.ynea.petitscarres.render.GridPainter
import java.time.LocalDate

@Composable
fun TrackerPage(
    tracker: Tracker,
    year: Int,
    today: LocalDate,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onHome: () -> Unit,
    onYear: (Int) -> Unit,
    onDay: (LocalDate) -> Unit,
    onToday: (String?) -> Unit,
    onEdit: () -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
    onWidget: () -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    // Cases carrées aussi grandes que possible, en laissant la légende visible dessous.
    // Estimation : une réponse longue occupe sa propre ligne, les courtes vont par trois.
    val (long, short) = tracker.levels.partition { it.label.length > 13 }
    val legend = if (tracker.habit) 82.dp else ((long.size + (short.size + 2) / 3) * 35).dp
    val gutter = 18.dp
    val cell = minOf((maxHeight - 125.dp - legend) / 31, (maxWidth - gutter - 24.dp) / 12)
        .coerceIn(15.5.dp, 26.dp)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            IconButton(onHome, Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.AutoMirrored.Default.ArrowBack, "Retour à l'accueil")
            }
            Text(
                tracker.title,
                Modifier.align(Alignment.Center).padding(horizontal = 50.dp),
                style = MaterialTheme.typography.run {
                    if (tracker.title.length > 18) headlineMedium else headlineLarge
                },
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.align(Alignment.CenterEnd)) {
                PageMenu(if (tracker.habit) "l'habitude" else "le thème", canMoveLeft, canMoveRight, onEdit, onMove, onDelete, onWidget)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ onYear(year - 1) }) {
                Icon(Icons.AutoMirrored.Default.KeyboardArrowLeft, "Année précédente", tint = InkSoft)
            }
            Text("$year", color = InkSoft, style = MaterialTheme.typography.bodyLarge)
            IconButton({ onYear(year + 1) }) {
                Icon(Icons.AutoMirrored.Default.KeyboardArrowRight, "Année suivante", tint = InkSoft)
            }
        }
        // Décalée de la marge des numéros pour que les cases, elles, soient centrées.
        YearGrid(
            tracker, year, today, onDay,
            Modifier.offset(x = -gutter / 2).size(cell * 12 + gutter, cell * 31 + 17.dp),
        )
        if (tracker.habit) {
            HabitToday(tracker, year, today, onToday)
        } else FlowRow(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        ) {
            // Toucher une couleur colorie aujourd'hui ; la retoucher efface, comme sur le widget.
            val chosen = tracker.levelOn(today)?.id
            tracker.levels.forEach { level ->
                val selected = level.id == chosen
                Row(
                    Modifier.clip(RoundedCornerShape(10.dp))
                        .background(if (selected) PaperShade else Linen)
                        .selectable(selected) { onToday(if (selected) null else level.id) }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Swatch(level.color, 16.dp)
                    Text(level.label, Modifier.padding(start = 7.dp), style = MaterialTheme.typography.bodyMedium)
                    val days = tracker.countOf(level.id, year)
                    if (days > 0) {
                        Text(
                            "$days j", Modifier.padding(start = 5.dp),
                            color = InkSoft, style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

/** « Fait » ou « Pas prévu » pour aujourd'hui. Un simple total : ni série ni pourcentage à perdre. */
@Composable
private fun HabitToday(tracker: Tracker, year: Int, today: LocalDate, onToday: (String?) -> Unit) {
    val current = tracker.levelOn(today)?.id
    FlowRow(
        Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        tracker.levels.forEach { level ->
            val chosen = level.id == current
            Surface(
                checked = chosen,
                onCheckedChange = { onToday(if (it) level.id else null) },
                shape = RoundedCornerShape(14.dp),
                color = if (chosen) PaperShade else Paper,
                contentColor = Ink,
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DaySquare(level.color.takeIf { chosen }, 26.dp)
                    Text(
                        if (level.id == EXEMPT) level.label else "Fait aujourd'hui",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
    Text(
        habitTotal(tracker, year).orEmpty(), Modifier.padding(top = 4.dp),
        color = InkSoft, style = MaterialTheme.typography.bodySmall,
    )
}

/** « 12 fois en 2026 », ou null tant que rien n'est fait. */
fun habitTotal(tracker: Tracker, year: Int): String? =
    tracker.countOf(tracker.levels.first().id, year).takeIf { it > 0 }?.let { "$it fois en $year" }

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
        GridPainter(context.resources.getFont(R.font.lora), label, density.density)
    }
    val colors = remember(tracker) { tracker.colors() }
    val tap by rememberUpdatedState(onDay)

    // La dernière case coloriée apparaît en grandissant.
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
    page: String,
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
        item("Modifier $page", action = onEdit)
        item("Mettre en widget", action = onWidget)
        item("Déplacer avant", canMoveLeft) { onMove(-1) }
        item("Déplacer après", canMoveRight) { onMove(1) }
        item("Supprimer $page", action = onDelete)
    }
}
