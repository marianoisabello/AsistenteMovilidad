package com.pampai.asistentemovilidad.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pampai.asistentemovilidad.core.audio.SystemTtsAnnouncer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val appContext = remember { context.applicationContext }
    val viewModel: SettingsViewModel = viewModel(factory = remember { SettingsViewModelFactory(appContext) })
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val recentAlerts by viewModel.recentAlerts.collectAsStateWithLifecycle()

    var contactName by remember(settings.emergencyContactName) { mutableStateOf(settings.emergencyContactName) }
    var contactPhone by remember(settings.emergencyContactPhone) { mutableStateOf(settings.emergencyContactPhone) }

    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    val announcer = remember { SystemTtsAnnouncer(appContext) }
    DisposableEffect(Unit) { onDispose { announcer.shutdown() } }
    LaunchedEffect(Unit) {
        announcer.announce(
            "Ajustes. Podés cambiar la velocidad de voz, si se anuncia el lado del obstáculo, " +
                "el contacto de emergencia para el S O S, y escuchar el historial de alertas.",
        )
    }

    LazyColumn(modifier = modifier.fillMaxSize().padding(16.dp)) {
        item {
            if (onBack != null) {
                TextButton(
                    onClick = {
                        announcer.announce("Volviendo a inicio")
                        onBack()
                    },
                ) {
                    Text("← Volver", fontSize = 20.sp)
                }
            }
            Text("Ajustes", style = MaterialTheme.typography.headlineSmall)
        }

        item {
            Column(Modifier.padding(top = 24.dp)) {
                Text("Velocidad de voz: ${"%.1f".format(settings.speechRate)}x")
                Slider(
                    value = settings.speechRate,
                    onValueChange = viewModel::setSpeechRate,
                    valueRange = 0.5f..2.0f,
                )
            }
        }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Anunciar de qué lado está el obstáculo")
                Switch(checked = settings.verboseFeedback, onCheckedChange = viewModel::setVerboseFeedback)
            }
        }

        item {
            Column(Modifier.padding(top = 24.dp)) {
                Text("Contacto de emergencia (para el botón SOS)")
                OutlinedTextField(
                    value = contactName,
                    onValueChange = { contactName = it },
                    label = { Text("Nombre") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                )
                OutlinedTextField(
                    value = contactPhone,
                    onValueChange = { contactPhone = it },
                    label = { Text("Teléfono") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                )
                Button(
                    onClick = { viewModel.saveEmergencyContact(contactName, contactPhone) },
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Text("Guardar contacto")
                }
            }
        }

        item {
            HorizontalDivider(Modifier.padding(vertical = 24.dp))
            Text("Últimas alertas", style = MaterialTheme.typography.titleMedium)
        }

        if (recentAlerts.isEmpty()) {
            item { Text("Todavía no se registró ninguna alerta.", modifier = Modifier.padding(top = 8.dp)) }
        } else {
            items(recentAlerts) { alert ->
                Text(
                    text = "${timeFormat.format(Date(alert.timestampMs))} · ${alert.label} · ${alert.side} · ${(alert.confidence * 100).toInt()}%",
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
