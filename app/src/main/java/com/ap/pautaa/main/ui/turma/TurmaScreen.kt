package com.ap.pautaa.main.ui.turma

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

private data class TurmaAction(val title: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
fun TurmaScreen(
    turmaId: String,
    onDisciplinas: () -> Unit = {},
    onAlunos: () -> Unit = {},
    onHorario: () -> Unit = {},
    onNotas: () -> Unit = {},
    onFaltas: () -> Unit = {},
    onComunicados: () -> Unit = {}
) {
    var fabOpen by remember { mutableStateOf(false) }
    val actions = listOf(
        TurmaAction("Adicionar aluno", Icons.Default.PersonAdd, onAlunos),
        TurmaAction("Adicionar disciplina", Icons.Default.MenuBook, onDisciplinas),
        TurmaAction("Criar pauta", Icons.Default.Assignment, onNotas)
    )
    val cards = listOf(
        "Disciplinas" to Icons.Default.MenuBook,
        "Alunos" to Icons.Default.People,
        "Pauta" to Icons.Default.Assignment,
        "Horário" to Icons.Default.Schedule,
        "Faltas" to Icons.Default.People,
        "Comunicados" to Icons.Default.Assignment
    )

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Text(nomeTurma(turmaId), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
            Text("Gestão da turma", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 18.dp, bottom = 110.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(cards) { (title, icon) ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            when (title) {
                                "Disciplinas" -> onDisciplinas()
                                "Alunos" -> onAlunos()
                                "Pauta" -> onNotas()
                                "Horário" -> onHorario()
                                "Faltas" -> onFaltas()
                                "Comunicados" -> onComunicados()
                            }
                        },
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(Modifier.padding(16.dp).size(140.dp)) {
                            Icon(icon, null, modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Bottom) {
                                Text(title, style = MaterialTheme.typography.titleMedium)
                                Text("Abrir", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        if (fabOpen) {
            Column(
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.End
            ) {
                actions.forEach { action ->
                    androidx.compose.material3.ExtendedFloatingActionButton(
                        onClick = { action.onClick(); fabOpen = false },
                        text = { Text(action.title) },
                        icon = { Icon(action.icon, null) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { fabOpen = !fabOpen },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) { Icon(if (fabOpen) Icons.Default.Close else Icons.Default.Add, "Ações") }
    }
}

private fun nomeTurma(id: String): String = when (id) {
    "5a-a" -> "5ª Classe A"; "5a-b" -> "5ª Classe B"; "6a-a" -> "6ª Classe A";
    "6a-b" -> "6ª Classe B"; "7a-a" -> "7ª Classe A"; "7a-b" -> "7ª Classe B";
    else -> id
}
