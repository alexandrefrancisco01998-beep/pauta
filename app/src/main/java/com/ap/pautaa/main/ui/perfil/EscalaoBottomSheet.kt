package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.MudancaEscalao

/**
 * Bottom sheet "Escalão": ModalBottomSheet nativo com [SheetTopBar] padrão
 * (título + fechar + "+" para registar mudança), valor atual em destaque
 * e histórico com [SheetListItemRow] — mesmo padrão de Certificados e
 * Especialidade.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EscalaoBottomSheet(
    userId: String,
    escalaoAtual: String,
    ehDono: Boolean,
    onDismiss: () -> Unit
) {
    val viewModel: PerfilInteracaoViewModel = viewModel()
    var mostrarAdicionar by remember { mutableStateOf(false) }
    var mudancaParaApagar by remember { mutableStateOf<MudancaEscalao?>(null) }

    LaunchedEffect(userId) { viewModel.carregarTrajetoriaEscalao(userId) }
    val trajetoria by viewModel.trajetoriaEscalao

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val descRegistarMudanca = stringResource(R.string.escalao_registar_mudanca)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SheetTopBar(
                titulo = stringResource(R.string.perfil_card_categoria),
                onFechar = onDismiss,
                acao = if (ehDono) {
                    { SheetTopBarAddAction(onClick = { mostrarAdicionar = true }, contentDescription = descRegistarMudanca) }
                } else null
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Text(
                    text = escalaoAtual,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 20.dp, bottom = 20.dp)
                )

                HorizontalDivider()

                Text(
                    text = stringResource(R.string.escalao_trajetoria_titulo),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(top = 20.dp, bottom = 4.dp)
                )

                if (trajetoria.isEmpty()) {
                    SheetEstadoVazio(
                        icon = Icons.Default.MilitaryTech,
                        mensagem = stringResource(R.string.escalao_sem_registos)
                    )
                } else {
                    Column(modifier = Modifier.padding(bottom = 16.dp)) {
                        trajetoria.forEachIndexed { index, mudanca ->
                            SheetListItemRow(
                                icon = Icons.Default.MilitaryTech,
                                titulo = mudanca.categoria,
                                subtitulo = mudanca.data,
                                subtituloSecundario = mudanca.observacao.ifBlank { null },
                                menu = if (ehDono) {
                                    { ItemMenuMaisOpcoes(onApagar = { mudancaParaApagar = mudanca }) }
                                } else null
                            )
                            if (index < trajetoria.lastIndex) HorizontalDivider()
                        }
                    }
                }
            }
        }
    }

    if (mostrarAdicionar) {
        RegistarMudancaEscalaoSheet(
            userId = userId,
            onDismiss = { mostrarAdicionar = false },
            onSalvo = { mostrarAdicionar = false }
        )
    }

    mudancaParaApagar?.let { mudanca ->
        ConfirmarApagarDialog(
            onConfirmar = {
                viewModel.apagarMudancaEscalao(userId, mudanca.id) {}
                mudancaParaApagar = null
            },
            onCancelar = { mudancaParaApagar = null }
        )
    }
}

/**
 * Sub-sheet para registar a mudança de escalão — mesmo [SheetTopBar] com
 * ação "Salvar", campos com espaçamento consistente.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RegistarMudancaEscalaoSheet(
    userId: String,
    onDismiss: () -> Unit,
    onSalvo: () -> Unit
) {
    val viewModel: PerfilInteracaoViewModel = viewModel()
    var categoria by remember { mutableStateOf("") }
    var data by remember { mutableStateOf("") }
    var observacao by remember { mutableStateOf("") }
    var tipoPrivacidade by remember { mutableStateOf(TipoPrivacidade.PARTICULAR) }
    var salvando by remember { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    val executarSalvar = {
        if (categoria.isNotBlank() && data.isNotBlank()) {
            salvando = true
            viewModel.adicionarMudancaEscalao(
                userId, categoria, data, observacao, tipoPrivacidade.privado
            ) { sucesso ->
                salvando = false
                if (sucesso) onSalvo()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SheetTopBar(
                titulo = stringResource(R.string.escalao_registar_mudanca),
                onFechar = onDismiss,
                acao = {
                    SheetTopBarSalvarAction(
                        salvando = salvando,
                        habilitado = categoria.isNotBlank() && data.isNotBlank(),
                        onSalvar = executarSalvar
                    )
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                OutlinedTextField(
                    value = categoria,
                    onValueChange = { categoria = it },
                    label = { Text(stringResource(R.string.campo_nova_categoria)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = data,
                    onValueChange = { data = it },
                    label = { Text(stringResource(R.string.campo_data_exemplo)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                )
                OutlinedTextField(
                    value = observacao,
                    onValueChange = { observacao = it },
                    label = { Text(stringResource(R.string.campo_observacao_opcional)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 20.dp))

                SeletorPrivacidade(
                    tipo = tipoPrivacidade,
                    onTipoChange = { tipoPrivacidade = it }
                )
            }
        }
    }
}
