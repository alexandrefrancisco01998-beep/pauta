package com.ap.pautaa.main.ui.disciplinas.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ap.pautaa.R
import com.ap.pautaa.domain.model.DisciplinaModel
import com.ap.pautaa.main.ui.disciplinas.DisciplinasUiState

@Composable
fun DisciplinasContent(
    uiState: DisciplinasUiState,
    emptyTitulo: String,
    emptySubtitulo: String,
    onAbrirDisciplina: (DisciplinaModel) -> Unit,
    onAdicionar: (FormularioDisciplinaData) -> Unit,
    onEditar: (id: String, FormularioDisciplinaData) -> Unit,
    onApagar: (DisciplinaModel) -> Unit,
    onMapas: (() -> Unit)? = null
) {
    var sheetAberto by remember { mutableStateOf(false) }
    var disciplinaParaEditar by remember { mutableStateOf<DisciplinaModel?>(null) }
    var disciplinaParaApagar by remember { mutableStateOf<DisciplinaModel?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        when (uiState) {
            is DisciplinasUiState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            is DisciplinasUiState.Error -> {
                EmptyDisciplinasState(
                    titulo = stringResource(R.string.disciplinas_erro_carregar_titulo),
                    subtitulo = uiState.mensagem,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            is DisciplinasUiState.Success -> {
                if (uiState.disciplinas.isEmpty()) {
                    EmptyDisciplinasState(
                        titulo = emptyTitulo,
                        subtitulo = emptySubtitulo,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (onMapas != null) {
                            item(key = "card_mapas_topo") {
                                CardMapasTopo(onCriarAgora = onMapas)
                            }
                        }
                        items(
                            items = uiState.disciplinas,
                            key = { it.id }
                        ) { disciplina ->
                            DisciplinaCard(
                                disciplina = disciplina,
                                onClick = { onAbrirDisciplina(disciplina) },
                                onEditar = { disciplinaParaEditar = disciplina },
                                onApagar = { disciplinaParaApagar = disciplina }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { sheetAberto = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.disciplinas_cd_adicionar)
            )
        }
    }

    if (sheetAberto) {
        DisciplinaFormSheet(
            titulo = stringResource(R.string.disciplinas_adicionar_titulo),
            textoBotao = stringResource(R.string.disciplinas_btn_adicionar),
            onDismiss = { sheetAberto = false },
            onConfirmar = { nova ->
                sheetAberto = false
                onAdicionar(nova)
            }
        )
    }

    disciplinaParaEditar?.let { item ->
        DisciplinaFormSheet(
            titulo = stringResource(R.string.disciplinas_editar_titulo),
            textoBotao = stringResource(R.string.disciplinas_btn_salvar),
            dadosIniciais = FormularioDisciplinaData(
                nome = item.nome,
                professor = item.professor,
                cargaHoraria = item.cargaHoraria,
                detalhes = item.detalhes
            ),
            onDismiss = { disciplinaParaEditar = null },
            onConfirmar = { editada ->
                disciplinaParaEditar = null
                onEditar(item.id, editada)
            }
        )
    }

    disciplinaParaApagar?.let { item ->
        AlertDialog(
            onDismissRequest = { disciplinaParaApagar = null },
            title = { Text(stringResource(R.string.disciplinas_apagar_titulo)) },
            text = { Text(stringResource(R.string.disciplinas_apagar_confirmacao, item.nome)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        disciplinaParaApagar = null
                        onApagar(item)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.disciplinas_btn_apagar),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { disciplinaParaApagar = null }) {
                    Text(stringResource(R.string.disciplinas_btn_cancelar))
                }
            }
        )
    }
}