package com.ap.pautaa.main.ui.turmas

import com.ap.pautaa.main.motion.pautaaClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private data class TurmaItem(val id: String, val nome: String, val alunos: Int)

private val turmasLocais = listOf(
    TurmaItem("5a-a", "5ª Classe A", 38), TurmaItem("5a-b", "5ª Classe B", 41),
    TurmaItem("6a-a", "6ª Classe A", 35), TurmaItem("6a-b", "6ª Classe B", 39),
    TurmaItem("7a-a", "7ª Classe A", 37), TurmaItem("7a-b", "7ª Classe B", 42)
)

private val turmasEscola = listOf(
    TurmaItem("2a-a", "2ª Classe A", 31), TurmaItem("3a-a", "3ª Classe A", 34),
    TurmaItem("4a-a", "4ª Classe A", 36)
)

@Composable
fun TurmasScreen(
    onCriarTurma: () -> Unit,
    onAbrirTurma: (String) -> Unit,
    onAbrirAlunos: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val turmas = if (selectedTab == 0) turmasLocais else turmasEscola

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Turmas locais") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("da minha Escola") })
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Minhas turmas", style = MaterialTheme.typography.titleLarge)
                    Text("${turmas.size} turmas", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onAbrirAlunos) {
                    Icon(Icons.Default.School, contentDescription = "Alunos da escola")
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(turmas, key = { it.id }) { turma ->
                    Card(
                        modifier = Modifier.fillMaxWidth().pautaaClickable { onAbrirTurma(turma.id) },
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Class, null, modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.weight(1f))
                                IconButton(onClick = { }) { Icon(Icons.Default.MoreVert, "Opções") }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(turma.nome, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            Text("${turma.alunos} alunos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onCriarTurma,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) { Icon(Icons.Default.Add, "Adicionar turma") }
    }
}
