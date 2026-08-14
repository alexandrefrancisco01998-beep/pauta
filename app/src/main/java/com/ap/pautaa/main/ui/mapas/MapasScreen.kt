package com.ap.pautaa.main.ui.mapas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun MapasScreen(turmaId: String? = null) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.padding(8.dp))
            Text("Mapas", style = MaterialTheme.typography.headlineSmall)
            val subtitulo = if (turmaId != null) {
                "Mapas pedagógicos desta turma"
            } else {
                "Mapa da escola e das salas"
            }
            Text(subtitulo, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
