package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.ZipRegisto

/**
 * Formulário "Nova ZIP" (Zona de Influência Pedagógica): pede nome da ZIP,
 * escola, ano e duração. Quando usado para editar um registo existente
 * (registoParaEditar != null), o formulário vem preenchido com os valores
 * atuais.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaZipBottomSheet(
    userId: String,
    registoParaEditar: ZipRegisto? = null,
    onDismiss: () -> Unit,
    onSalvo: () -> Unit
) {
    val viewModel: PerfilInteracaoViewModel = viewModel()
    var nomeZip by remember { mutableStateOf(registoParaEditar?.nomeZip ?: "") }
    var nomeEscola by remember { mutableStateOf(registoParaEditar?.nomeEscola ?: "") }
    var ano by remember { mutableStateOf(registoParaEditar?.ano ?: "") }
    var duracao by remember { mutableStateOf(registoParaEditar?.duracao ?: "") }
    var tipoPrivacidade by remember {
        mutableStateOf(TipoPrivacidade.fromPrivado(registoParaEditar?.privado ?: true))
    }
    var expandedAno by remember { mutableStateOf(false) }
    var salvando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    val anos = (2020..2026).reversed().map { it.toString() }

    val msgErroCampos = stringResource(R.string.erro_preencher_campos)
    val tituloSheet = if (registoParaEditar != null)
        stringResource(R.string.zip_editar_titulo)
    else
        stringResource(R.string.zip_nova_titulo)

    FullScreenBottomSheet(
        titulo = tituloSheet,
        onDismiss = onDismiss,
        footer = {
            Button(
                onClick = {
                    if (nomeZip.isBlank() || nomeEscola.isBlank() || ano.isBlank() || duracao.isBlank()) {
                        erro = msgErroCampos
                        return@Button
                    }
                    salvando = true
                    val aoTerminar: (Boolean) -> Unit = { sucesso ->
                        salvando = false
                        if (sucesso) onSalvo() else erro = "Erro ao salvar"
                    }
                    if (registoParaEditar != null) {
                        viewModel.editarZipRegisto(
                            userId, registoParaEditar.id, nomeZip, nomeEscola, ano, duracao,
                            tipoPrivacidade.privado, aoTerminar
                        )
                    } else {
                        viewModel.adicionarZipRegisto(
                            userId, nomeZip, nomeEscola, ano, duracao,
                            tipoPrivacidade.privado, aoTerminar
                        )
                    }
                },
                enabled = !salvando,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (salvando) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(stringResource(R.string.acao_salvar))
                }
            }
            erro?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    ) {
        Box(
            modifier = Modifier
                .padding(top = 16.dp)
                .align(Alignment.CenterHorizontally)
                .size(88.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Groups,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
        }

        OutlinedTextField(
            value = nomeZip,
            onValueChange = { nomeZip = it },
            label = { Text(stringResource(R.string.campo_nome_zip)) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp)
        )

        OutlinedTextField(
            value = nomeEscola,
            onValueChange = { nomeEscola = it },
            label = { Text(stringResource(R.string.campo_escola)) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        )

        ExposedDropdownMenuBox(
            expanded = expandedAno,
            onExpandedChange = { expandedAno = it },
            modifier = Modifier.padding(top = 12.dp)
        ) {
            OutlinedTextField(
                value = ano,
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.campo_ano)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedAno) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = expandedAno,
                onDismissRequest = { expandedAno = false }
            ) {
                anos.forEach { opcao ->
                    DropdownMenuItem(
                        text = { Text(opcao) },
                        onClick = { ano = opcao; expandedAno = false }
                    )
                }
            }
        }

        OutlinedTextField(
            value = duracao,
            onValueChange = { duracao = it },
            label = { Text(stringResource(R.string.campo_duracao)) },
            placeholder = { Text(stringResource(R.string.campo_duracao_exemplo)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 20.dp))

        SeletorPrivacidade(
            tipo = tipoPrivacidade,
            onTipoChange = { tipoPrivacidade = it },
            modifier = Modifier.padding(bottom = 16.dp)
        )
    }
}