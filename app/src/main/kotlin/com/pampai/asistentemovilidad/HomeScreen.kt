package com.pampai.asistentemovilidad

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampai.asistentemovilidad.core.audio.SystemTtsAnnouncer

/**
 * Pantalla "Inicio" del wireframe original (arquitectura.md §4.2). Pensada
 * para usarse sin ver la pantalla: botones grandes de ancho completo, y cada
 * apertura/selección se anuncia por voz en vez de depender solo de TalkBack.
 */
@Composable
fun HomeScreen(
    onStartDetection: () -> Unit,
    onOpenSos: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val announcer = remember { SystemTtsAnnouncer(context.applicationContext) }
    DisposableEffect(Unit) {
        onDispose { announcer.shutdown() }
    }

    LaunchedEffect(Unit) {
        announcer.announce(
            "Pantalla de inicio. Tres opciones: Detectar obstáculos, S O S, y Ajustes. " +
                "Tocá el botón que quieras usar.",
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Asistente de Movilidad",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(40.dp))

        BigMenuButton(
            label = "Detectar\nobstáculos",
            onClick = {
                announcer.announce("Abriendo detección de obstáculos")
                onStartDetection()
            },
        )
        Spacer(Modifier.height(20.dp))
        BigMenuButton(
            label = "SOS",
            onClick = {
                announcer.announce("Abriendo S O S")
                onOpenSos()
            },
            containerColor = MaterialTheme.colorScheme.errorContainer,
        )
        Spacer(Modifier.height(20.dp))
        BigMenuButton(
            label = "Ajustes",
            onClick = {
                announcer.announce("Abriendo ajustes")
                onOpenSettings()
            },
        )
    }
}

@Composable
private fun BigMenuButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor),
    ) {
        Text(
            text = label,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}
