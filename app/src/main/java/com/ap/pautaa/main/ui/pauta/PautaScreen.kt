package com.ap.pautaa.main.ui.pauta

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

data class PautaItem(val id: String, val nome: String, val tipo: String, val icon: ImageVector)

private val pautas = listOf(
    PautaItem("mat", "Matemática", "Pauta de notas", Icons.Default.Calculate),
    PautaItem("port", "Português", "Pauta de notas", Icons.Default.MenuBook),
    PautaItem("ing", "Inglês", "Pauta de notas", Icons.Default.Language),
    PautaItem("cien", "Ciências Naturais", "Pauta de notas", Icons.Default.Science),
    PautaItem("freq", "Frequência", "Pauta de frequência", Icons.Default.Assignment),
    PautaItem("exam", "Exames", "Pauta de exames", Icons.Default.Assignment)
)

@Composable
fun PautaScreen(turmaId: String, onAbrirDisciplina: (String, String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
            Column {
                Text("Pauta", style = MaterialTheme.typography.headlineSmall)
                Text("Organizada por tipo • ${nomeTurma(turmaId)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(pautas, key = { it.id }) { pauta ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onAbrirDisciplina(pauta.id, pauta.nome) },
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Icon(pauta.icon, null, tint = MaterialTheme.colorScheme.primary)
                        Text(pauta.nome, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 14.dp))
                        Text(pauta.tipo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}

private fun nomeTurma(id: String) = when (id) {
    "5a-a" -> "5ª Classe A"; "5a-b" -> "5ª Classe B"; "6a-a" -> "6ª Classe A";
    "6a-b" -> "6ª Classe B"; "7a-a" -> "7ª Classe A"; "7a-b" -> "7ª Classe B";
    else -> id
}
