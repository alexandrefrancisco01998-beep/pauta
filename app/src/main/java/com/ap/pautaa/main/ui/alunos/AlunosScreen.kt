package com.ap.pautaa.main.ui.alunos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class AlunoItem(val id: String, val nome: String, val numero: Int)

private val alunosPlaceholder = listOf(
    AlunoItem("1", "Abacar", 1), AlunoItem("2", "Abdul", 2), AlunoItem("3", "Abel", 3),
    AlunoItem("4", "Adely", 4), AlunoItem("5", "Admiro", 5), AlunoItem("6", "Alberto", 6),
    AlunoItem("7", "Alexandre", 7), AlunoItem("8", "Amélia", 8)
)

/** Paleta de cores para os avatares, na mesma linha da app de Contactos. */
private val coresAvatar = listOf(
    0xFF9C7BFF, 0xFF4FC3F7, 0xFF66BB6A, 0xFFEC7FA9, 0xFFFFB74D
).map { Color(it) }

@Composable
fun AlunosScreen(
    turmaId: String? = null,
    buscaTexto: String = "",
    onAdicionarAluno: () -> Unit = {},
    onUsarFoto: () -> Unit = {},
    onAbrirMenuAluno: (AlunoItem) -> Unit = {}
) {
    val alunosFiltrados = if (buscaTexto.isBlank()) {
        alunosPlaceholder
    } else {
        alunosPlaceholder.filter { it.nome.contains(buscaTexto, ignoreCase = true) }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
        ) {
            items(alunosFiltrados, key = { it.id }) { aluno ->
                LinhaAluno(
                    aluno = aluno,
                    onAbrirMenu = { onAbrirMenuAluno(aluno) }
                )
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

/**
 * Linha de aluno no padrão da app de Contactos: avatar circular colorido
 * com a inicial do nome, nome à frente, e um menu de 3 pontinhos à direita
 * — sem card, sem fundo próprio, linhas separadas só pelo espaçamento.
 */
@Composable
private fun LinhaAluno(
    aluno: AlunoItem,
    onAbrirMenu: () -> Unit
) {
    val cor = coresAvatar[aluno.nome.hashCode().mod(coresAvatar.size)]

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(cor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = aluno.nome.take(1).uppercase(),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            text = aluno.nome,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp)
        )

        IconButton(onClick = onAbrirMenu) {
            Icon(Icons.Default.MoreVert, contentDescription = "Mais opções de ${aluno.nome}")
        }
    }
}
