package com.ap.pautaa.main.ui.turmas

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
data class TurmaItem(val id: String, val nome: String)

private val turmasFake = listOf(
    TurmaItem("10a", "10ª A"),
    TurmaItem("11b", "11ª B")
)

@Composable
fun TurmasScreen(
    onCriarTurma: () -> Unit,
    onAbrirTurma: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Tela: Turmas")

        Button(
            onClick = onCriarTurma,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Criar Turma")
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(turmasFake) { turma ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Button(
                        onClick = { onAbrirTurma(turma.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(turma.nome)
                    }
                }
            }
        }
    }
}
