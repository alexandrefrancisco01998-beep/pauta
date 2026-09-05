package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.SecureFlagPolicy
import com.ap.pautaa.R

/**
 * Bottom sheet "Tempo de Serviço" — alinhado ao mesmo [SheetTopBar] dos
 * restantes cards do Perfil (Escalão, Especialidade): título + fechar +
 * "Salvar" no header, corpo com o campo abaixo do divisor.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnosServicoBottomSheet(
    anosAtuais: Int,
    onGuardar: (Int) -> Unit,
    fechar: () -> Unit
) {
    var textoAnos by remember { mutableStateOf(anosAtuais.toString()) }
    var salvando by remember { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    val executarSalvar = {
        val novosAnos = textoAnos.toIntOrNull() ?: anosAtuais
        salvando = true
        onGuardar(novosAnos)
    }

    ModalBottomSheet(
        onDismissRequest = fechar,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        properties = ModalBottomSheetDefaults.properties(
            securePolicy = SecureFlagPolicy.Inherit,
            shouldDismissOnBackPress = true
        )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SheetTopBar(
                titulo = stringResource(R.string.perfil_card_anos_servico),
                onFechar = fechar,
                acao = {
                    SheetTopBarSalvarAction(
                        salvando = salvando,
                        habilitado = textoAnos.isNotBlank(),
                        onSalvar = executarSalvar
                    )
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                OutlinedTextField(
                    value = textoAnos,
                    onValueChange = { textoAnos = it },
                    label = { Text(stringResource(R.string.campo_anos_servico)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
