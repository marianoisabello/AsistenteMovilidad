package com.pampai.asistentemovilidad

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Pantalla "Inicio" del wireframe original (arquitectura.md §4.2): punto de
 * entrada a las otras dos pantallas del wireframe (Navegación activa, Ajustes)
 * más el acceso a SOS.
 */
@Composable
fun HomeScreen(
    onStartDetection: () -> Unit,
    onOpenSos: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
        Spacer(Modifier.height(48.dp))

        Button(onClick = onStartDetection, modifier = Modifier.fillMaxWidth()) {
            Text("Detectar obstáculos")
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onOpenSos, modifier = Modifier.fillMaxWidth()) {
            Text("SOS")
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
            Text("Ajustes")
        }
    }
}
