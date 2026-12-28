package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.layout.*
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

    ListBottomSheet(
        titulo = stringResource(R.string.perfil_card_categoria),
        onDismiss = onDismiss
    ) {
        Text(
            text = escalaoAtual,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        HorizontalDivider()

        if (ehDono) {
            SecaoComAcao(
                subtitulo = stringResource(R.string.escalao_trajetoria_titulo),
                acaoTexto = stringResource(R.string.escalao_registar_mudanca),
                onAcaoClick = { mostrarAdicionar = true },
                modifier = Modifier.padding(top = 16.dp)
            )
        } else {
            Text(
                text = stringResource(R.string.escalao_trajetoria_titulo),
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
            )
        }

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RegistarMudancaEscalaoSheet(
    userId: String,
    onDismiss: () -> Unit,
    onSalvo: () -> Unit
) {
    val viewModel: PerfilInteracaoViewModel = viewModel()
    var categoria by remember { mutableStateOf("DN4") }
    var data by remember { mutableStateOf("") }
    var observacao by remember { mutableStateOf("") }
    var salvando by remember { mutableStateOf(false) }

    val opcoesCategoria = listOf("DN4", "DN3", "DN2", "DN1")

    val executarSalvar = {
        if (categoria.isNotBlank() && data.isNotBlank()) {
            salvando = true
            viewModel.adicionarMudancaEscalao(
                userId, categoria, data, observacao, false
            ) { sucesso ->
                salvando = false
                if (sucesso) onSalvo()
            }
        }
    }

    FormBottomSheet(
        titulo = stringResource(R.string.escalao_registar_mudanca),
        onDismiss = onDismiss,
        onSalvar = { executarSalvar() },
        podeSalvar = categoria.isNotBlank() && data.isNotBlank(),
        salvando = salvando
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Categoria Profissional (Docente)", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                opcoesCategoria.forEach { item ->
                    FilterChip(
                        selected = categoria == item,
                        onClick = { categoria = item },
                        label = { Text(item, fontWeight = FontWeight.Bold) }
                    )
                }
            }
            Campo(categoria, stringResource(R.string.campo_nova_categoria)) { categoria = it }
        }
        Campo(data, stringResource(R.string.campo_data_exemplo)) { data = it }
        Campo(observacao, stringResource(R.string.campo_observacao_opcional)) { observacao = it }
    }
}
