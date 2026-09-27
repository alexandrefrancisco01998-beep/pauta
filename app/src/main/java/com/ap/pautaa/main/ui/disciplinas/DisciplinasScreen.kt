package com.ap.pautaa.main.ui.disciplinas

import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.R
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
        DisciplinasViewModel(repo, turmaId, context)
    }

    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.mensagensErro.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    DisciplinasContent(
        uiState = uiState,
        emptyTitulo = stringResource(R.string.disciplinas_empty_local_titulo),
        emptySubtitulo = stringResource(R.string.disciplinas_empty_local_subtitulo),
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