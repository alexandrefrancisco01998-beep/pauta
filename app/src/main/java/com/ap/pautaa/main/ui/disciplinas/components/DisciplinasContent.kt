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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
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

    val context = LocalContext.current
    var posEcra by remember { mutableStateOf(Offset.Zero) }
    // antes do primeiro desenho, para o cartão não piscar
    remember { CartaoMapasEstado.carregar(context); true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { posEcra = it.positionInWindow() }
    ) {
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
                    if (onMapas != null) {
                        DisposableEffect(Unit) {
                            CartaoMapasEstado.disponivel = true
                            onDispose {
                                CartaoMapasEstado.terminar()
                                CartaoMapasEstado.disponivel = false
                            }
                        }
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                    // Fora da lista: não sai do ecrã ao deslizar, só com o X
                    if (onMapas != null) {
                        CardMapasTopo(
                            onCriarAgora = onMapas,
                            modifier = Modifier.padding(start = 13.dp, end = 13.dp, top = 16.dp)
                        )
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 13.dp),
                        contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Duas colunas; os dois cartões de cada linha ficam com a mesma altura
                        items(
                            items = uiState.disciplinas.chunked(2),
                            key = { linha -> linha.first().id }
                        ) { linha ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                linha.forEach { disciplina ->
                                    key(disciplina.id) {
                                        DisciplinaCard(
                                            disciplina = disciplina,
                                            onClick = { onAbrirDisciplina(disciplina) },
                                            onEditar = { disciplinaParaEditar = disciplina },
                                            onApagar = { disciplinaParaApagar = disciplina },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        )
                                    }
                                }
                                if (linha.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    }
                }
            }
        }

        VooCartaoMapas(posEcra)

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