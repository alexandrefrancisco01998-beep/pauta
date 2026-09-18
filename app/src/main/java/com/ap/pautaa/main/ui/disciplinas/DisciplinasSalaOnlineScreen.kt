package com.ap.pautaa.main.ui.disciplinas

import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ap.pautaa.R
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
        DisciplinasViewModel(repo, salaId, context)
    }

    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.mensagensErro.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    DisciplinasContent(
        uiState = uiState,
        emptyTitulo = stringResource(R.string.disciplinas_empty_online_titulo),
        emptySubtitulo = stringResource(R.string.disciplinas_empty_online_subtitulo),
        onAbrirDisciplina = { item -> onAbrirDisciplina(item.id, item.nome, item.id) },
        onAdicionar = { data -> viewModel.adicionarDisciplina(data.nome, data.professor, data.cargaHoraria, data.detalhes) },
        onEditar = { id, data -> viewModel.atualizarDisciplina(id, data.nome, data.professor, data.cargaHoraria, data.detalhes) },
        onApagar = { item -> viewModel.deletarDisciplina(item) }
    )
}