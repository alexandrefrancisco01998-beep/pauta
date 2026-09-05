package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R

/**
 * Bottom sheet "Especialidade": ModalBottomSheet nativo com [SheetTopBar]
 * padrão (título + fechar + "Salvar"), valor atual em destaque e seletor
 * de nova especialidade — mesmo padrão visual de Certificados e Escalão.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EspecialidadeBottomSheet(
    userId: String,
    especialidadeAtual: String,
    ehDono: Boolean,
    onDismiss: () -> Unit
) {
    val viewModel: PerfilInteracaoViewModel = viewModel()
    var especialidade by remember { mutableStateOf(especialidadeAtual) }
    var tipoPrivacidade by remember { mutableStateOf(TipoPrivacidade.PARTICULAR) }
    var salvando by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var mensagem by remember { mutableStateOf<String?>(null) }
    val opcoes = listOf(
        stringResource(R.string.especialidade_matematica),
        stringResource(R.string.especialidade_portugues),
        stringResource(R.string.especialidade_ciencias_naturais),
        stringResource(R.string.especialidade_fisica),
        stringResource(R.string.especialidade_quimica),
        stringResource(R.string.especialidade_biologia),
        stringResource(R.string.especialidade_historia),
        stringResource(R.string.especialidade_geografia),
        stringResource(R.string.especialidade_ingles),
        stringResource(R.string.especialidade_frances),
        stringResource(R.string.especialidade_educacao_fisica),
        stringResource(R.string.especialidade_outra)
    )
    val msgErroSalvar = stringResource(R.string.erro_salvar_especialidade)

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    val executarSalvarHeader = {
        if (especialidade.isNotBlank()) {
            salvando = true
            viewModel.salvarEspecialidade(userId, especialidade, tipoPrivacidade.privado) { sucesso ->
                salvando = false
                if (sucesso) onDismiss() else mensagem = msgErroSalvar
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
                titulo = stringResource(R.string.perfil_card_especialidade),
                onFechar = onDismiss,
                acao = if (ehDono) {
                    {
                        SheetTopBarSalvarAction(
                            salvando = salvando,
                            habilitado = especialidade.isNotBlank(),
                            onSalvar = executarSalvarHeader,
                            texto = stringResource(R.string.acao_salvar_especialidade)
                        )
                    }
                } else null
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Text(
                    text = especialidadeAtual,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 20.dp, bottom = 20.dp)
                )

                if (ehDono) {
                    HorizontalDivider()

                    Text(
                        text = stringResource(R.string.especialidade_mudar_titulo),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(top = 20.dp, bottom = 12.dp)
                    )

                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = it }
                    ) {
                        OutlinedTextField(
                            value = especialidade,
                            onValueChange = { especialidade = it },
                            label = { Text(stringResource(R.string.perfil_card_especialidade)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            opcoes.forEach { opcao ->
                                DropdownMenuItem(
                                    text = { Text(opcao) },
                                    onClick = { especialidade = opcao; expanded = false }
                                )
                            }
                        }
                    }

                    SeletorPrivacidade(
                        tipo = tipoPrivacidade,
                        onTipoChange = { tipoPrivacidade = it },
                        modifier = Modifier.padding(top = 20.dp)
                    )

                    mensagem?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}
