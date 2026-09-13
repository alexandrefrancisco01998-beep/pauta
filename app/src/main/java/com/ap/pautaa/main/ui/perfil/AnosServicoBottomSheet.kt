package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ap.pautaa.R

/**
 * Bottom sheet "Tempo de Serviço" — usa [FullScreenBottomSheet] com botão
 * "Salvar" fixo no rodapé, no mesmo padrão dos restantes formulários do
 * Perfil (Escalão, Especialidade, ZIP).
 */
@Composable
fun AnosServicoBottomSheet(
    anosAtuais: Int,
    onGuardar: (Int) -> Unit,
    fechar: () -> Unit
) {
    var textoAnos by remember { mutableStateOf(anosAtuais.toString()) }
    var salvando by remember { mutableStateOf(false) }

    val executarSalvar = {
        val novosAnos = textoAnos.toIntOrNull() ?: anosAtuais
        salvando = true
        onGuardar(novosAnos)
    }

    FullScreenBottomSheet(
        titulo = stringResource(R.string.perfil_card_anos_servico),
        onDismiss = fechar,
        footer = {
            Button(
                onClick = { executarSalvar() },
                enabled = !salvando && textoAnos.isNotBlank(),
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
        }
    ) {
        OutlinedTextField(
            value = textoAnos,
            onValueChange = { textoAnos = it },
            label = { Text(stringResource(R.string.perfil_card_anos_servico)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        )
    }
}
