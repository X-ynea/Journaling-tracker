package com.ynea.petitscarres.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.ynea.petitscarres.data.EXEMPT_COLOR
import com.ynea.petitscarres.data.Every
import com.ynea.petitscarres.data.Level
import com.ynea.petitscarres.data.MARKERS
import com.ynea.petitscarres.data.PLANNED
import com.ynea.petitscarres.data.Tracker
import com.ynea.petitscarres.reminder.Reminder
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import org.json.JSONObject

private val TrackerSaver = Saver<Tracker, String>(
    save = { it.toJson().toString() },
    restore = { Tracker.fromJson(JSONObject(it)) },
)

@Composable
fun EditorScreen(original: Tracker, isNew: Boolean, onClose: () -> Unit, onDelete: () -> Unit, onSave: (Tracker) -> Unit) {
    var page by rememberSaveable(stateSaver = TrackerSaver) { mutableStateOf(original) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    val deleteLabel = if (original.habit) "Supprimer l'habitude" else "Supprimer le thème"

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
                    val today = LocalDate.now()
                    val rule = page.daysOff.lastOrNull()
                    val every = rule?.every
                    Heading("Fréquence")
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
                        Choice("Toutes les semaines", every == null, Modifier.weight(1f)) {
                            if (every != null) page = page.withDaysOff(emptySet(), today)
                        }
                        Choice("De temps en temps", every != null, Modifier.weight(1f)) {
                            if (every == null) page = page.withDaysOff(emptySet(), today, Every(3, ChronoUnit.WEEKS))
                        }
                    }
                    if (every == null) {
                        Hint("Touche les jours jamais prévus : leurs cases seront beiges d'avance, sans « ! » ni rappel.")
                        WeekDays(rule?.days.orEmpty()) { page = page.withDaysOff(it, today) }
                    } else {
                        EveryPicker(every) { page = page.withDaysOff(emptySet(), today, it) }
                    }
                    if (!isNew) Hint("Un changement compte à partir d'aujourd'hui, le passé ne bouge pas.")
                }
                if (page.habit) {
                    val context = LocalContext.current
                    val general = remember { Reminder(context.applicationContext, habits = true) }
                    Box(Modifier.height(4.dp))
                    ReminderFields(
                        "Rappel à part", "Une notification rien que pour elle, à son heure.",
                        Reminder.Settings(page.reminder != null, page.reminder ?: general.settings.time), general,
                    ) { page = page.copy(reminder = it.time.takeIf { _ -> it.on }) }
                }
                Heading("Petit dessin")
                DoodlePicker(page.doodle) { page = page.copy(doodle = it) }
                if (!isNew) {
                    TextButton({ deleting = true }, Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp)) {
                        Text(deleteLabel, color = MaterialTheme.colorScheme.error)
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

    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(if (page.habit) "Supprimer cette habitude ?" else "Supprimer ce thème ?") },
            text = {
                val squares = original.entries.values.count { it != PLANNED }
                Text(
                    if (original.notes.isEmpty()) "« ${original.title} » et ses $squares cases coloriées seront supprimés pour de bon."
                    else "« ${original.title} », ses $squares cases coloriées et ses notes seront supprimés pour de bon.",
                )
            },
            confirmButton = {
                TextButton(onDelete) { Text(deleteLabel, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton({ deleting = false }) { Text("Garder") } },
        )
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

@Composable
private fun Hint(text: String) = Text(text, color = InkSoft, style = MaterialTheme.typography.bodyMedium)

/** Un choix parmi plusieurs, dans le même style que les jours. */
@Composable
private fun Choice(text: String, chosen: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.heightIn(min = 48.dp).clip(shape)
            .background(if (chosen) PaperShade else Paper)
            .border(if (chosen) 2.dp else 1.dp, if (chosen) Espresso else MaterialTheme.colorScheme.outlineVariant, shape)
            .selectable(chosen, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge) }
}

private val UNITS = listOf(ChronoUnit.DAYS to "jours", ChronoUnit.WEEKS to "semaines", ChronoUnit.MONTHS to "mois")

/** « toutes les 3 semaines », « chaque mois »… */
fun everyText(every: Every): String {
    val week = every.unit == ChronoUnit.WEEKS
    val unit = UNITS.first { it.first == every.unit }.second
    return if (every.count == 1) "Chaque " + (if (every.unit == ChronoUnit.MONTHS) unit else unit.removeSuffix("s"))
    else (if (week) "Toutes les " else "Tous les ") + "${every.count} $unit"
}

@Composable
private fun EveryPicker(every: Every, onChange: (Every) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(everyText(every), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        IconButton({ onChange(every.copy(count = every.count - 1)) }, enabled = every.count > 1) {
            Icon(Icons.AutoMirrored.Default.KeyboardArrowLeft, "Diminuer")
        }
        IconButton({ onChange(every.copy(count = every.count + 1)) }, enabled = every.count < 99) {
            Icon(Icons.AutoMirrored.Default.KeyboardArrowRight, "Augmenter")
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        UNITS.forEach { (unit, label) ->
            Choice(label, unit == every.unit, Modifier.weight(1f)) { onChange(every.copy(unit = unit)) }
        }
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

private fun hexCode(color: Int) = "%06X".format(color and 0xFFFFFF)

@Composable
fun ColorDialog(initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var hue by rememberSaveable { mutableStateOf(start[0]) }
    var saturation by rememberSaveable { mutableStateOf(start[1]) }
    var value by rememberSaveable { mutableStateOf(start[2]) }
    // Gardée telle quelle : repasser par teinte/intensité/clarté décalerait un code tapé.
    var color by rememberSaveable { mutableStateOf(initial) }
    var code by rememberSaveable { mutableStateOf(hexCode(initial)) }
    fun mix() {
        color = android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value))
        code = hexCode(color)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = 24.dp),
        // Avec la largeur par défaut, un champ de texte ici fait tourner la mise en page en boucle sous Robolectric.
        properties = DialogProperties(usePlatformDefaultWidth = false),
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
                Mixer("Teinte", hue, 0f..360f) { hue = it; mix() }
                Mixer("Intensité", saturation, 0f..1f) { saturation = it; mix() }
                Mixer("Clarté", value, 0f..1f) { value = it; mix() }
                OutlinedTextField(
                    code,
                    { typed ->
                        code = typed.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                        if (code.length == 6) {
                            color = code.toInt(16) or 0xFF000000.toInt()
                            val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) }
                            hue = hsv[0]
                            saturation = hsv[1]
                            value = hsv[2]
                        }
                    },
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    label = { Text("Code hexa") },
                    prefix = { Text("#") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Characters, autoCorrectEnabled = false),
                )
            }
        },
        confirmButton = { TextButton({ onPick(color) }, enabled = code.length == 6) { Text("Utiliser cette couleur") } },
        dismissButton = { TextButton(onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun Mixer(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(0.3f), style = MaterialTheme.typography.bodyMedium)
        Slider(value, onChange, Modifier.weight(0.7f).semantics { contentDescription = label }, valueRange = range)
    }

/** Les dessins, en colonnes égales sur toute la largeur : au moins 6, davantage sur grand écran. */
@Composable
private fun DoodlePicker(selected: String, onPick: (String) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val columns = (maxWidth / 72.dp).toInt().coerceAtLeast(6)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DOODLES.chunked(columns).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                line.forEach { doodle ->
                    val chosen = doodle.key == selected
                    Box(
                        Modifier.weight(1f).aspectRatio(1f)
                            .border(
                                if (chosen) 2.dp else 1.dp,
                                if (chosen) Espresso else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(14.dp),
                            )
                            .selectable(chosen, role = Role.RadioButton) { onPick(doodle.key) }
                            .semantics { contentDescription = doodle.label },
                        contentAlignment = Alignment.Center,
                    ) { DoodleIcon(doodle.key, Modifier.fillMaxSize(0.66f)) }
                }
                repeat(columns - line.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}
