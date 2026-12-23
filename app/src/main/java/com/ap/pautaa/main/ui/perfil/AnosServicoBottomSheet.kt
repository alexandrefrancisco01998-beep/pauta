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

    FormBottomSheet(
        titulo = stringResource(R.string.perfil_card_anos_servico),
        onDismiss = fechar,
        onSalvar = { executarSalvar() },
        podeSalvar = textoAnos.isNotBlank(),
        salvando = salvando
    ) {
        Campo(textoAnos, stringResource(R.string.perfil_card_anos_servico), numero = true) { textoAnos = it }
    }
}
