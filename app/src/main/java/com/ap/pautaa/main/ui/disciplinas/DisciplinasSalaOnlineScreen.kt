package com.ap.pautaa.main.ui.disciplinas

import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.ap.pautaa.data.repository.RemoteDisciplinaRepository
import com.ap.pautaa.main.ui.disciplinas.components.*

@Composable
fun DisciplinasSalaOnlineScreen(
    salaId: String,
    onAbrirDisciplina: (id: String, nome: String, firestoreId: String) -> Unit
) {
    val context = LocalContext.current
    val viewModel = remember(salaId) {
        val repo = RemoteDisciplinaRepository()
        DisciplinasViewModel(repo, salaId)
    }

    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.mensagensErro.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    DisciplinasContent(
        uiState = uiState,
        emptyTitulo = "Nenhuma disciplina nesta sala",
        emptySubtitulo = "Toque no botão '+' para adicionar uma disciplina online.",
        onAbrirDisciplina = { item -> onAbrirDisciplina(item.id, item.nome, item.id) },
        onAdicionar = { data -> viewModel.adicionarDisciplina(data.nome, data.professor, data.cargaHoraria, data.detalhes) },
        onEditar = { id, data -> viewModel.atualizarDisciplina(id, data.nome, data.professor, data.cargaHoraria, data.detalhes) },
        onApagar = { item -> viewModel.deletarDisciplina(item) }
    )
}