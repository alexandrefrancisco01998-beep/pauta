package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.MudancaEscalao

/**
 * Bottom sheet "Escalão" estruturado com ModalBottomSheet nativo e skipPartiallyExpanded = false.
 * Inclui TopAppBar no Header com título, botão fechar e ação de registar mudança.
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // --- HEADER FIXO NO TOPO ---
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.perfil_card_categoria),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.acao_fechar)
                        )
                    }
                },
                actions = {
                    if (ehDono) {
                        IconButton(onClick = { mostrarAdicionar = true }) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.escalao_registar_mudanca),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
            HorizontalDivider()

            // --- CORPO ROLÁVEL ---
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Text(
                    text = escalaoAtual,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                HorizontalDivider()

                Text(
                    text = stringResource(R.string.escalao_trajetoria_titulo),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                )

                if (trajetoria.isEmpty()) {
                    Text(
                        text = stringResource(R.string.escalao_sem_registos),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    Column(modifier = Modifier.padding(bottom = 16.dp)) {
                        trajetoria.forEach { mudanca ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mudanca.categoria, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(mudanca.data, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (mudanca.observacao.isNotBlank()) {
                                        Text(mudanca.observacao, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                                    }
                                }
                                if (ehDono) {
                                    ItemMenuMaisOpcoes(onApagar = { mudancaParaApagar = mudanca })
                                }
                            }
                            HorizontalDivider()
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
 * Sub-sheet para registar a mudança de escalão, também padronizada com Header fixo e ModalBottomSheet nativo.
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
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.escalao_registar_mudanca),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.acao_fechar)
                        )
                    }
                },
                actions = {
                    if (salvando) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(24.dp)
                                .padding(end = 12.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        TextButton(
                            onClick = { executarSalvar() },
                            enabled = categoria.isNotBlank() && data.isNotBlank()
                        ) {
                            Text(
                                text = stringResource(R.string.acao_salvar),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
            HorizontalDivider()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                OutlinedTextField(
                    value = categoria,
                    onValueChange = { categoria = it },
                    label = { Text(stringResource(R.string.campo_nova_categoria)) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = data,
                    onValueChange = { data = it },
                    label = { Text(stringResource(R.string.campo_data_exemplo)) },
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

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

                SeletorPrivacidade(
                    tipo = tipoPrivacidade,
                    onTipoChange = { tipoPrivacidade = it },
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
        }
    }
}
