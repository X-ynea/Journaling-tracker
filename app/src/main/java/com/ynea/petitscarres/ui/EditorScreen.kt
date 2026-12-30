@file:OptIn(ExperimentalLayoutApi::class)

package com.ynea.petitscarres.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.ynea.petitscarres.data.EXEMPT_COLOR
import com.ynea.petitscarres.data.Level
import com.ynea.petitscarres.data.MARKERS
import com.ynea.petitscarres.data.Tracker
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import org.json.JSONObject

private val TrackerSaver = Saver<Tracker, String>(
    save = { it.toJson().toString() },
    restore = { Tracker.fromJson(JSONObject(it)) },
)

@Composable
fun EditorScreen(original: Tracker, isNew: Boolean, onClose: () -> Unit, onSave: (Tracker) -> Unit) {
    var page by rememberSaveable(stateSaver = TrackerSaver) { mutableStateOf(original) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }

    fun change(id: String, edit: (Level) -> Level) {
        page = page.copy(levels = page.levels.map { if (it.id == id) edit(it) else it })
    }
    fun remove(id: String) {
        page = page.copy(levels = page.levels.filterNot { it.id == id })
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClose) { Icon(Icons.Default.Close, "Fermer sans enregistrer") }
                Text(
                    when {
                        page.habit -> if (isNew) "Nouvelle habitude" else "Modifier l'habitude"
                        else -> if (isNew) "Nouveau thème" else "Modifier le thème"
                    },
                    Modifier.weight(1f).padding(start = 6.dp),
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                OutlinedTextField(
                    page.title, { page = page.copy(title = it) }, Modifier.fillMaxWidth(),
                    label = { Text(if (page.habit) "Nom de l'habitude" else "Nom du thème") }, singleLine = true, keyboardOptions = sentences,
                )
                Heading(if (page.habit) "Couleur" else "Couleurs")
                if (page.habit) {
                    val level = page.levels.first()
                    Box(
                        Modifier.size(56.dp).clickable(onClickLabel = "Changer la couleur") { picking = level.id }
                            .semantics { contentDescription = "Couleur de l'habitude" },
                        contentAlignment = Alignment.Center,
                    ) { Swatch(level.color, 46.dp) }
                } else page.levels.forEach { level ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp).clickable(onClickLabel = "Changer la couleur") { picking = level.id }
                                .semantics { contentDescription = "Couleur de ${level.label.ifBlank { "cette réponse" }}" },
                            contentAlignment = Alignment.Center,
                        ) { Swatch(level.color, 38.dp) }
                        OutlinedTextField(
                            level.label, { text -> change(level.id) { it.copy(label = text) } },
                            Modifier.weight(1f).padding(start = 8.dp),
                            placeholder = { Text("Ce que ça veut dire") }, singleLine = true, keyboardOptions = sentences,
                        )
                        IconButton(
                            { if (original.countOf(level.id) > 0) removing = level.id else remove(level.id) },
                            enabled = page.levels.size > 1,
                        ) { Icon(Icons.Default.Close, "Retirer ${level.label}") }
                    }
                }
                if (!page.habit) TextButton({
                    val used = page.levels.map { it.color }
                    val level = Level("", MARKERS.firstOrNull { it !in used } ?: MARKERS.first())
                    page = page.copy(levels = page.levels + level)
                }) {
                    Icon(Icons.Default.Add, null)
                    Text("Ajouter une couleur", Modifier.padding(start = 8.dp))
                }
                if (page.habit) {
                    Heading("Jours pas prévus")
                    Text(
                        "Leurs cases sont beiges d'avance, sans « ! » ni rappel. Tu peux toujours les changer le jour même." +
                            if (isNew) "" else " Un changement compte à partir d'aujourd'hui, le passé ne bouge pas.",
                        color = InkSoft, style = MaterialTheme.typography.bodyMedium,
                    )
                    val today = LocalDate.now()
                    WeekDays(page.daysOff.lastOrNull()?.days.orEmpty()) { page = page.withDaysOff(it, today) }
                }
                Heading("Petit dessin")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DOODLES.forEach { doodle ->
                        val chosen = doodle.key == page.doodle
                        Box(
                            Modifier.size(58.dp)
                                .border(
                                    if (chosen) 2.dp else 1.dp,
                                    if (chosen) Espresso else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(14.dp),
                                )
                                .selectable(chosen, role = Role.RadioButton) { page = page.copy(doodle = doodle.key) }
                                .semantics { contentDescription = doodle.label },
                            contentAlignment = Alignment.Center,
                        ) { DoodleIcon(doodle.key, Modifier.size(38.dp)) }
                    }
                }
                Box(Modifier.height(8.dp))
            }
            InkButton(
                if (!isNew) "Enregistrer" else if (page.habit) "Ajouter l'habitude" else "Ajouter au journal",
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                enabled = page.title.isNotBlank(),
            ) {
                val levels = page.levels.mapIndexed { i, l -> l.copy(label = l.label.trim().ifEmpty { "Couleur ${i + 1}" }) }
                onSave(page.copy(title = page.title.trim(), levels = levels))
            }
        }
    }

    page.levels.find { it.id == picking }?.let { level ->
        ColorDialog(level.color, onDismiss = { picking = null }) { color ->
            change(level.id) { it.copy(color = color) }
            picking = null
        }
    }
    page.levels.find { it.id == removing }?.let { level ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Retirer « ${level.label} » ?") },
            text = {
                Text("Les ${original.countOf(level.id)} jours coloriés avec cette couleur redeviendront vides quand tu enregistreras.")
            },
            confirmButton = { TextButton({ remove(level.id); removing = null }) { Text("Retirer la couleur") } },
            dismissButton = { TextButton({ removing = null }) { Text("Garder") } },
        )
    }
}

/** Les sept jours de la semaine, à choisir librement. */
@Composable
private fun WeekDays(chosen: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        DayOfWeek.entries.forEach { day ->
            val on = day in chosen
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier.weight(1f).height(48.dp).clip(shape)
                    .background(if (on) Color(EXEMPT_COLOR) else Paper)
                    .border(if (on) 2.dp else 1.dp, if (on) Espresso else MaterialTheme.colorScheme.outlineVariant, shape)
                    .toggleable(on, role = Role.Checkbox) { onChange(if (it) chosen + day else chosen - day) }
                    .semantics { contentDescription = day.getDisplayName(TextStyle.FULL, Locale.FRENCH) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    day.getDisplayName(TextStyle.NARROW, Locale.FRENCH), Modifier.clearAndSetSemantics { },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }

@Composable
private fun Heading(text: String) =
    Text(text, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.headlineSmall)

@Composable
fun ColorDialog(initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var hue by rememberSaveable { mutableStateOf(start[0]) }
    var saturation by rememberSaveable { mutableStateOf(start[1]) }
    var value by rememberSaveable { mutableStateOf(start[2]) }
    val color = android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Swatch(color, 40.dp)
                Text("Quelle couleur ?")
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                MARKERS.chunked(6).forEach { row ->
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        row.forEach { marker ->
                            Box(
                                Modifier.size(42.dp).clickable { onPick(marker) }
                                    .semantics { contentDescription = "Couleur #%06X".format(marker and 0xFFFFFF) },
                                contentAlignment = Alignment.Center,
                            ) { Swatch(marker, 34.dp) }
                        }
                    }
                }
                Text("Ou mélange la tienne", Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleMedium)
                Mixer("Teinte", hue, 0f..360f) { hue = it }
                Mixer("Intensité", saturation, 0f..1f) { saturation = it }
                Mixer("Clarté", value, 0f..1f) { value = it }
            }
        },
        confirmButton = { TextButton({ onPick(color) }) { Text("Utiliser ce mélange") } },
        dismissButton = { TextButton(onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun Mixer(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(0.3f), style = MaterialTheme.typography.bodyMedium)
        Slider(value, onChange, Modifier.weight(0.7f).semantics { contentDescription = label }, valueRange = range)
    }
