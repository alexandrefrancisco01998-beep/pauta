package com.ap.pautaa.main.ui.disciplinas

import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.data.repository.LocalDisciplinaRepository
import com.ap.pautaa.main.ui.disciplinas.components.*

@Composable
fun DisciplinasScreen(
    turmaId: String,
    onAdicionarDisciplina: (FormularioDisciplinaData) -> Unit = {},
    onAbrirDisciplina: (String, String) -> Unit,
    onMapas: (() -> Unit)? = null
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
        onAdicionar = { data ->
            viewModel.adicionarDisciplina(data.nome, data.professor, data.cargaHoraria, data.detalhes)
            onAdicionarDisciplina(data)
        },
        onEditar = { id, data -> viewModel.atualizarDisciplina(id, data.nome, data.professor, data.cargaHoraria, data.detalhes) },
        onApagar = { item -> viewModel.deletarDisciplina(item) },
        onMapas = onMapas
    )
}