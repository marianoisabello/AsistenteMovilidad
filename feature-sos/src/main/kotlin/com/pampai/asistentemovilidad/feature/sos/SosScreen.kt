package com.pampai.asistentemovilidad.feature.sos

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pampai.asistentemovilidad.core.audio.SystemTtsAnnouncer

/**
 * MVP de "5. Comunicación entre componentes" / "SOS y guía remota" de
 * arquitectura.md sin backend: en vez de WebSocket + push al familiar, abre un
 * SMS prellenado con la ubicación al contacto configurado en Ajustes. El
 * usuario todavía tiene que tocar "Enviar" en su app de mensajes — no se manda
 * nada en silencio ni requiere el permiso SEND_SMS.
 */
@Composable
fun SosScreen(modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val appContext = remember { context.applicationContext }
    val viewModel: SosViewModel = viewModel(factory = remember { SosViewModelFactory(appContext) })
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasLocationPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission) permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    var statusMessage by remember { mutableStateOf<String?>(null) }

    val announcer = remember { SystemTtsAnnouncer(appContext) }
    DisposableEffect(Unit) { onDispose { announcer.shutdown() } }
    LaunchedEffect(settings.emergencyContactPhone) {
        announcer.announce(
            if (settings.emergencyContactPhone.isBlank()) {
                "Pantalla de S O S. Todavía no configuraste un contacto de emergencia en Ajustes."
            } else {
                "Pantalla de S O S. Tocá el botón grande del centro para enviar tu ubicación a " +
                    settings.emergencyContactName.ifBlank { "tu contacto de emergencia" } + "."
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (onBack != null) {
            TextButton(
                onClick = {
                    announcer.announce("Volviendo a inicio")
                    onBack()
                },
                modifier = Modifier.align(Alignment.Start),
            ) {
                Text("← Volver", fontSize = 20.sp)
            }
        }

        Text("SOS", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (settings.emergencyContactPhone.isBlank()) {
                "Configurá un contacto de emergencia en Ajustes antes de usar el SOS."
            } else {
                "Envía tu ubicación por SMS a " +
                    settings.emergencyContactName.ifBlank { settings.emergencyContactPhone } + "."
            },
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))

        Button(
            onClick = {
                val phone = settings.emergencyContactPhone
                if (phone.isBlank()) {
                    statusMessage = "Falta configurar el contacto de emergencia."
                    announcer.announce(statusMessage!!)
                    return@Button
                }
                val location = lastKnownLocation(context)
                val body = buildString {
                    append("Necesito ayuda. ")
                    append(
                        if (location != null) {
                            "Mi ubicación: https://maps.google.com/?q=${location.latitude},${location.longitude}"
                        } else {
                            "No pude obtener mi ubicación."
                        },
                    )
                }
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
                    putExtra("sms_body", body)
                }
                runCatching { context.startActivity(intent) }
                    .onFailure {
                        statusMessage = "No se encontró una app de mensajes para enviar el SOS."
                        announcer.announce(statusMessage!!)
                    }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB00020)),
            shape = CircleShape,
            modifier = Modifier.size(220.dp),
        ) {
            Text(
                "Enviar\nSOS",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = Color.White,
            )
        }

        statusMessage?.let { message ->
            Spacer(Modifier.height(16.dp))
            Text(message, color = Color(0xFFB00020), textAlign = TextAlign.Center)
        }
    }
}
