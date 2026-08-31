package com.ap.pautaa.main.ui.disciplinas

import androidx.compose.foundation.Image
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFloatingActionButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.DisciplinaViewModel
import com.ap.pautaa.R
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
    val descricao: String
)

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
            descricao = entidade.prof.ifBlank { "Pauta e notas" }
        )
    }

    var sheetAberto by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 16.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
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

        LargeFloatingActionButton(
            onClick = { sheetAberto = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Adicionar disciplina"
            )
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
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.95f)
            .clickable(onClick = onClick)
    ) {
        // Imagem da pasta guardada em res/drawable, ocupando o card
        Image(
            painter = painterResource(id = R.drawable.ic_pasta_disciplina),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )

        // Nome da disciplina escrito por cima da pasta, centrado
        Text(
            text = disciplina.nome.uppercase(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF3A2A1A), // castanho escuro, legível sobre o dourado
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.8f)
                // Desce ligeiramente para ficar no "corpo" da pasta,
                // abaixo da aba, tal como no mockup
                .padding(top = 18.dp)
        )
    }
}
