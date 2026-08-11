package com.ap.pautaa.main.ui.disciplinas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Placeholder: em produção viria de um ViewModel/repositório (Room, Firestore, etc.)
data class DisciplinaItem(val id: String, val nome: String)

private val disciplinasFake = listOf(
    DisciplinaItem("mat", "Matemática"),
    DisciplinaItem("port", "Português")
)

@Composable
fun DisciplinasScreen(
    turmaId: String,
    onAdicionarDisciplina: () -> Unit,
    onAbrirDisciplina: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Tela: Disciplinas (turma $turmaId)")

        Button(
            onClick = onAdicionarDisciplina,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Adicionar Disciplina")
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(disciplinasFake) { disciplina ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Button(
                        onClick = { onAbrirDisciplina(disciplina.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(disciplina.nome)
                    }
                }
            }
        }
    }
}
