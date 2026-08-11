package com.ap.pautaa.main.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Dados temporários. Depois podem vir do ViewModel/Room. */
data class TurmaResumo(
    val id: String,
    val nome: String,
    val alunos: Int
)

private val turmasExemplo = listOf(
    TurmaResumo("5a-a", "5ª Classe A", 38),
    TurmaResumo("5a-b", "5ª Classe B", 41),
    TurmaResumo("6a-a", "6ª Classe A", 35),
    TurmaResumo("6a-b", "6ª Classe B", 39),
    TurmaResumo("7a-a", "7ª Classe A", 37),
    TurmaResumo("7a-b", "7ª Classe B", 42)
)

@Composable
fun HomeScreen(
    onCriarTurma: () -> Unit,
    onAbrirTurma: (TurmaResumo) -> Unit,
    onMenuTurma: (TurmaResumo) -> Unit = {}
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Bem-vindo", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        Text("Acompanhe as suas turmas e atividades.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(22.dp))

        turmasExemplo.take(3).forEach { turma ->
            CardTurma(turma, onClick = { onAbrirTurma(turma) })
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun CardTurma(turma: TurmaResumo, onClick: () -> Unit) {
    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(turma.nome, style = MaterialTheme.typography.titleLarge)
                Text("${turma.alunos} alunos", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.Class, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}
