@file:OptIn(ExperimentalMaterial3Api::class)

package com.ynea.petitscarres.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ynea.petitscarres.reminder.Reminder
import java.time.LocalTime

/** Cloche de l'accueil : affiche l'heure du rappel s'il est actif, et ouvre son réglage. */
@Composable
fun ReminderButton(habits: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val reminder = remember { Reminder(context.applicationContext, habits) }
    var settings by remember { mutableStateOf(reminder.settings) }
    var open by rememberSaveable { mutableStateOf(false) }

    TextButton({ open = true }, modifier.semantics { contentDescription = "Régler le rappel" }) {
        Icon(Icons.Default.Notifications, null, tint = if (settings.on) Ink else InkSoft)
        Text(if (settings.on) "${settings.time}" else "Rappel", Modifier.padding(start = 6.dp))
    }
    if (open) {
        ReminderSheet(
            habits, settings, reminder,
            onChange = {
                reminder.update(it)
                settings = it
            },
            onDismiss = { open = false },
        )
    }
}

@Composable
private fun ReminderSheet(
    habits: Boolean,
    settings: Reminder.Settings,
    reminder: Reminder,
    onChange: (Reminder.Settings) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var blocked by remember { mutableStateOf(reminder.blocked) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        blocked = reminder.blocked
    }
    LifecycleResumeEffect(Unit) {
        blocked = reminder.blocked
        onPauseOrDispose { }
    }

    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().toggleable(settings.on, role = Role.Switch) { on ->
                    onChange(settings.copy(on = on))
                    if (on && reminder.blocked && Build.VERSION.SDK_INT >= 33) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(if (habits) "Rappel des habitudes" else "Rappel du jour", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        if (habits) "Une notification s'il reste une habitude à colorier."
                        else "Une notification s'il te reste un thème à colorier.",
                        color = InkSoft, style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Switch(settings.on, null)
            }
            if (settings.on) {
                Surface(
                    onClick = { pickingTime = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = PaperShade,
                ) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Heure", Modifier.weight(1f))
                        Text("${settings.time}", style = MaterialTheme.typography.headlineMedium)
                    }
                }
                if (blocked) {
                    Text(
                        "Android bloque les notifications de l'app : le rappel ne s'affichera pas.",
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                    )
                    InkButton("Autoriser dans les réglages", Modifier.fillMaxWidth()) {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                        )
                    }
                }
            }
        }
    }
    if (pickingTime) {
        val picker = rememberTimePickerState(settings.time.hour, settings.time.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text("À quelle heure ?") },
            text = { TimePicker(picker) },
            confirmButton = {
                TextButton({
                    onChange(settings.copy(time = LocalTime.of(picker.hour, picker.minute)))
                    pickingTime = false
                }) { Text("Choisir") }
            },
            dismissButton = { TextButton({ pickingTime = false }) { Text("Annuler") } },
        )
    }
}
