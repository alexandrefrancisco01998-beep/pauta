package com.ap.pautaa.main.ui.disciplinas

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.data.repository.LocalDisciplinaRepository
import com.ap.pautaa.domain.model.DisciplinaModel
import com.ap.pautaa.main.ui.disciplinas.components.*

@Composable
fun DisciplinasScreen(
    turmaId: String,
    onAbrirDisciplina: (String, String) -> Unit
) {
    val context = LocalContext.current
    val viewModel = remember(turmaId) {
        val dao = AppDatabase.getDatabase(context).disciplinaDao()
        val repo = LocalDisciplinaRepository(dao)
        DisciplinasViewModel(repo, turmaId)
    }

    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.mensagensErro.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    DisciplinasContent(
        uiState = uiState,
        emptyTitulo = "Nenhuma disciplina cadastrada",
        emptySubtitulo = "Toque no botão '+' para adicionar a primeira disciplina desta turma.",
        onAbrirDisciplina = { item -> onAbrirDisciplina(item.id, item.nome) },
        onAdicionar = { data -> viewModel.adicionarDisciplina(data.nome, data.professor, data.cargaHoraria, data.detalhes) },
        onEditar = { id, data -> viewModel.atualizarDisciplina(id, data.nome, data.professor, data.cargaHoraria, data.detalhes) },
        onApagar = { item -> viewModel.deletarDisciplina(item) }
    )
}