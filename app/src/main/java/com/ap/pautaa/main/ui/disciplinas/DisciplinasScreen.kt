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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.DisciplinaViewModel
import com.ap.pautaa.entity.Disciplina

/** Dados preenchidos no formulário de nova disciplina. */
data class NovaDisciplina(
    val nome: String,
    val professor: String,
    val cargaHoraria: String,
    val detalhes: String
)

/** Modelo de apresentação interno ao ecrã. */
private data class DisciplinaItem(
    val id: String,
    val nome: String,
    val descricao: String,
    val icon: ImageVector
)

/** Escolhe um ícone genérico com base no nome da disciplina. */
private fun iconePorNome(nome: String): ImageVector = when {
    nome.contains("mat", ignoreCase = true) -> Icons.Default.Calculate
    else -> Icons.Default.MenuBook
}

@Composable
fun DisciplinasScreen(
    turmaId: String,
    onAdicionarDisciplina: (NovaDisciplina) -> Unit = {},
    onAbrirDisciplina: (String, String) -> Unit
) {
    val context = LocalContext.current
    val viewModel: DisciplinaViewModel = viewModel(
        factory = androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory
            .getInstance(context.applicationContext as android.app.Application)
    )

    // Converte turmaId (String da nav) para Long para o Room
    val turmaIdLong = turmaId.toLongOrNull() ?: 0L

    // Observa a lista reactiva do Room para esta turma
    val disciplinasRoom by viewModel
        .buscarDisciplinasPorTurmaId(turmaIdLong)
        .observeAsState(emptyList())

    // Converte entidades Room → modelo de apresentação
    val disciplinas = disciplinasRoom.map { entidade ->
        DisciplinaItem(
            id = entidade.id.toString(),
            nome = entidade.nome,
            descricao = entidade.prof.ifBlank { "Pauta e notas" },
            icon = iconePorNome(entidade.nome)
        )
    }

    var sheetAberto by remember { mutableStateOf(false) }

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
                    text = "Disciplinas",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${disciplinas.size} disciplinas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = { sheetAberto = true }) {
                Icon(
                    imageVector = Icons.Default.Add,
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
                items = disciplinas,
                key = { it.id }
            ) { disciplina ->
                DisciplinaCard(
                    disciplina = disciplina,
                    onClick = { onAbrirDisciplina(disciplina.id, disciplina.nome) }
                )
            }
        }
    }

    if (sheetAberto) {
        AdicionarDisciplinaSheet(
            onDismiss = { sheetAberto = false },
            onConfirmar = { nova ->
                sheetAberto = false
                // Persiste no Room directamente
                viewModel.inserirDisciplina(
                    Disciplina(
                        nome = nova.nome,
                        prof = nova.professor,
                        nomecarga = nova.cargaHoraria,
                        descricao = nova.detalhes,
                        turmaId = turmaIdLong
                    )
                )
                onAdicionarDisciplina(nova)
            }
        )
    }
}

// ─────────────────────────────────────────────────────────
//  BOTTOM SHEET — Adicionar disciplina
// ─────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdicionarDisciplinaSheet(
    onDismiss: () -> Unit,
    onConfirmar: (NovaDisciplina) -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    var nome by remember { mutableStateOf("") }
    var professor by remember { mutableStateOf("") }
    var cargaHoraria by remember { mutableStateOf("") }
    var detalhes by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        ) {
            Text(
                text = "Adicionar disciplina",
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(modifier = Modifier.height(20.dp))

            OutlinedTextField(
                value = nome,
                onValueChange = { nome = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Nome da disciplina *") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = professor,
                onValueChange = { professor = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Professor") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = cargaHoraria,
                onValueChange = { cargaHoraria = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Carga horária") },
                placeholder = { Text("Ex.: 4 horas/semana") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = detalhes,
                onValueChange = { detalhes = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Detalhes") },
                minLines = 3
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    onConfirmar(
                        NovaDisciplina(
                            nome = nome.trim(),
                            professor = professor.trim(),
                            cargaHoraria = cargaHoraria.trim(),
                            detalhes = detalhes.trim()
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = nome.isNotBlank()
            ) {
                Text("Adicionar disciplina")
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

// ─────────────────────────────────────────────────────────
//  CARD DISCIPLINA
// ─────────────────────────────────────────────────────────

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
                modifier = Modifier.size(42.dp),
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
