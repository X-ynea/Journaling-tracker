@file:OptIn(ExperimentalMaterial3Api::class)

package com.ynea.petitscarres.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ynea.petitscarres.data.EXEMPT
import com.ynea.petitscarres.data.Tracker
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)

fun dayName(day: LocalDate): String = day.format(DAY).replaceFirstChar { it.uppercase() }

@Composable
fun DaySheet(
    tracker: Tracker,
    day: LocalDate,
    today: LocalDate,
    onDay: (LocalDate) -> Unit,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun pick(levelId: String?) {
        onPick(levelId)
        scope.launch { sheet.hide() }.invokeOnCompletion { if (!sheet.isVisible) onDismiss() }
    }
    ModalBottomSheet(onDismiss, sheetState = sheet) {
        DayChoices(tracker, day, today, onDay, ::pick)
    }
}

@Composable
fun DayChoices(
    tracker: Tracker,
    day: LocalDate,
    today: LocalDate,
    onDay: (LocalDate) -> Unit,
    onPick: (String?) -> Unit,
) = Column(
    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 20.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    // Les flèches rattrapent un doigt tombé une case à côté.
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton({ onDay(day.minusDays(1)) }) {
            Icon(Icons.AutoMirrored.Default.KeyboardArrowLeft, "Jour précédent")
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                dayName(day),
                style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
            )
            Text(if (day == today) "Aujourd'hui" else "${day.year}", color = InkSoft)
        }
        IconButton({ onDay(day.plusDays(1)) }) {
            Icon(Icons.AutoMirrored.Default.KeyboardArrowRight, "Jour suivant")
        }
    }
    val current = tracker.levelOn(day)?.id
    tracker.levels.forEach { level ->
        val chosen = level.id == current
        Surface(
            onClick = { onPick(level.id) },
            modifier = Modifier.fillMaxWidth().semantics { selected = chosen },
            shape = RoundedCornerShape(14.dp),
            color = if (chosen) PaperShade else Paper,
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Swatch(level.color, 36.dp)
                Text(level.label, Modifier.weight(1f))
                if (chosen) Icon(Icons.Default.Check, null)
            }
        }
    }
    if (current != null) {
        TextButton({ onPick(null) }, Modifier.align(Alignment.CenterHorizontally)) { Text(if (current == EXEMPT) "Finalement, c'est prévu" else "Effacer cette case") }
    }
}
