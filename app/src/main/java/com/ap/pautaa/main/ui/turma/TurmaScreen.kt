package com.ap.pautaa.main.ui.turma

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Tela: Turma ($turmaId)")

        Button(onClick = onDisciplinas, modifier = Modifier.padding(top = 16.dp)) {
            Text("Disciplinas")
        }
        Button(onClick = onAlunos) {
            Text("Alunos")
        }
        Button(onClick = onHorario) {
            Text("Horário")
        }
        Button(onClick = onNotas) {
            Text("Notas")
        }
        Button(onClick = onFaltas) {
            Text("Faltas")
        }
        Button(onClick = onComunicados) {
            Text("Comunicados")
        }
    }
}
