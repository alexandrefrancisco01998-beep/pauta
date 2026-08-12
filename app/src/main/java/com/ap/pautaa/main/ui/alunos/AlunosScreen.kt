package com.ap.pautaa.main.ui.alunos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

data class AlunoItem(val id: String, val nome: String, val numero: Int)

private val alunosPlaceholder = listOf(
    AlunoItem("1", "Abacar", 1), AlunoItem("2", "Abdul", 2), AlunoItem("3", "Abel", 3),
    AlunoItem("4", "Adely", 4), AlunoItem("5", "Admiro", 5), AlunoItem("6", "Alberto", 6),
    AlunoItem("7", "Alexandre", 7), AlunoItem("8", "Amélia", 8)
)

@Composable
fun AlunosScreen(
    turmaId: String? = null,
    onAdicionarAluno: () -> Unit = {},
    onUsarFoto: () -> Unit = {}
) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(vertical = 16.dp)) {
                Text(if (turmaId == null) "Todos os alunos" else "Alunos da turma", style = MaterialTheme.typography.headlineSmall)
                Text("${alunosPlaceholder.size} alunos", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                items(alunosPlaceholder, key = { it.id }) { aluno ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.padding(start = 14.dp)) {
                                Text(aluno.nome, style = MaterialTheme.typography.titleMedium)
                                Text("Nº ${aluno.numero}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Dois botões de ação empilhados: o extended "usar foto" (importar
        // a turma toda via reconhecimento de imagem) fica acima do FAB
        // normal de adicionar um único aluno manualmente.
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ExtendedFloatingActionButton(
                onClick = onUsarFoto,
                icon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                text = { Text("Usar foto") }
            )
            FloatingActionButton(onClick = onAdicionarAluno) {
                Icon(Icons.Default.Add, contentDescription = "Adicionar aluno")
            }
        }
    }
}
