package com.ap.pautaa.main.ui.disciplinas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private data class DisciplinaItem(
    val id: String,
    val nome: String,
    val descricao: String,
    val icon: ImageVector
)

/**
 * Dados de demonstração realistas para o placeholder da tela.
 * São substituídos posteriormente pelos dados reais da turma/Firestore.
 */
private val disciplinasPlaceholder = listOf(
    DisciplinaItem("mat", "Matemática", "Pauta e notas", Icons.Default.Calculate),
    DisciplinaItem("port", "Português", "Pauta e notas", Icons.Default.MenuBook),
    DisciplinaItem("ing", "Inglês", "Pauta e notas", Icons.Default.Language),
    DisciplinaItem("cien", "Ciências Naturais", "Pauta e notas", Icons.Default.Science),
    DisciplinaItem("hist", "História", "Pauta e notas", Icons.Default.Public),
    DisciplinaItem("geo", "Geografia", "Pauta e notas", Icons.Default.Public),
    DisciplinaItem("tic", "TIC", "Pauta e notas", Icons.Default.Functions),
    DisciplinaItem("edf", "Educação Física", "Pauta e notas", Icons.Default.SportsSoccer)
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
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = nomeTurma(turmaId),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${disciplinasPlaceholder.size} disciplinas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onAdicionarDisciplina) {
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = "Adicionar disciplina"
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = disciplinasPlaceholder,
                key = { it.id }
            ) { disciplina ->
                DisciplinaCard(
                    disciplina = disciplina,
                    onClick = { onAbrirDisciplina(disciplina.id) }
                )
            }
        }
    }
}

@Composable
private fun DisciplinaCard(
    disciplina: DisciplinaItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.12f)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = disciplina.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = disciplina.nome,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = disciplina.descricao,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Abrir ${disciplina.nome}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun nomeTurma(id: String): String = when (id) {
    "5a-a" -> "5ª Classe A"
    "5a-b" -> "5ª Classe B"
    "6a-a" -> "6ª Classe A"
    "6a-b" -> "6ª Classe B"
    "7a-a" -> "7ª Classe A"
    "7a-b" -> "7ª Classe B"
    else -> id
}
