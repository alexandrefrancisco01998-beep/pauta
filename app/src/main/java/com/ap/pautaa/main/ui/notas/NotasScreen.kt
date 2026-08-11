package com.ap.pautaa.main.ui.notas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Placeholder: em produção viria de um ViewModel/repositório (Room, Firestore, etc.)
data class AlunoItem(val id: String, val nome: String)

private val alunosFake = listOf(
    AlunoItem("a1", "João Macuácua"),
    AlunoItem("a2", "Ana Sitoe"),
    AlunoItem("a3", "Carlos Nhantumbo")
)

@Composable
fun NotasScreen(
    turmaId: String,
    disciplinaId: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Tela: Notas (turma $turmaId · disciplina $disciplinaId)")

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(alunosFake) { aluno ->
                LinhaNotaAluno(nomeAluno = aluno.nome)
            }
        }
    }
}

@Composable
private fun LinhaNotaAluno(nomeAluno: String) {
    var nota by remember { mutableStateOf("") }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(nomeAluno, modifier = Modifier.weight(1f))

            OutlinedTextField(
                value = nota,
                onValueChange = { nota = it },
                modifier = Modifier.width(72.dp),
                singleLine = true,
                label = { Text("Nota") }
            )
        }
    }
}
