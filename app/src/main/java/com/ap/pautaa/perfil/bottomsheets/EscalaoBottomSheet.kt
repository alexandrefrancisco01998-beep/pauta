package com.ap.pautaa.perfil.bottomsheets

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import com.ap.pautaa.perfil.ui.theme.CapulanaGreen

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

    FullScreenBottomSheet(
        titulo = stringResource(R.string.perfil_card_categoria),
        onDismiss = onDismiss
    ) {
        Text(
            text = escalaoAtual,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            color = CapulanaGreen,
            modifier = Modifier.padding(top = 12.dp, bottom = 16.dp)
        )

        HorizontalDivider()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.escalao_trajetoria_titulo),
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f)
            )
            if (ehDono) {
                TextButton(onClick = { mostrarAdicionar = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.escalao_registar_mudanca))
                }
            }
        }

        if (trajetoria.isEmpty()) {
            Text(
                stringResource(R.string.escalao_sem_registos),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
                modifier = Modifier.padding(vertical = 20.dp)
            )
        } else {
            Column(modifier = Modifier.padding(bottom = 16.dp)) {
                trajetoria.forEach { mudanca ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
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

    FullScreenBottomSheet(
        titulo = stringResource(R.string.escalao_registar_mudanca),
        onDismiss = onDismiss,
        footer = {
            Button(
                onClick = {
                    if (categoria.isBlank() || data.isBlank()) return@Button
                    salvando = true
                    viewModel.adicionarMudancaEscalao(
                        userId, categoria, data, observacao, tipoPrivacidade.privado
                    ) { sucesso ->
                        salvando = false
                        if (sucesso) onSalvo()
                    }
                },
                enabled = !salvando,
                colors = ButtonDefaults.buttonColors(containerColor = CapulanaGreen),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (salvando) stringResource(R.string.estado_a_salvar)
                    else stringResource(R.string.acao_salvar)
                )
            }
        }
    ) {
        OutlinedTextField(
            value = categoria, onValueChange = { categoria = it },
            label = { Text(stringResource(R.string.campo_nova_categoria)) },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
        OutlinedTextField(
            value = data, onValueChange = { data = it },
            label = { Text(stringResource(R.string.campo_data_exemplo)) },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        )
        OutlinedTextField(
            value = observacao, onValueChange = { observacao = it },
            label = { Text(stringResource(R.string.campo_observacao_opcional)) },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

        SeletorPrivacidade(
            tipo = tipoPrivacidade,
            onTipoChange = { tipoPrivacidade = it },
            modifier = Modifier.padding(bottom = 8.dp)
        )
    }
}