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
    var salvando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    val tituloSheet = if (registoParaEditar != null)
        stringResource(R.string.zip_editar_titulo)
    else
        stringResource(R.string.zip_nova_titulo)

    FormBottomSheet(
        titulo = tituloSheet,
        onDismiss = onDismiss,
        onSalvar = {
            salvando = true
            val aoTerminar: (Boolean) -> Unit = { sucesso ->
                salvando = false
                if (sucesso) onSalvo() else erro = "Erro ao salvar"
            }
            if (registoParaEditar != null) {
                viewModel.editarZipRegisto(
                    userId, registoParaEditar.id, nomeZip, nomeEscola, ano, duracao,
                    false, aoTerminar
                )
            } else {
                viewModel.adicionarZipRegisto(userId, nomeZip, nomeEscola, ano, duracao, false, aoTerminar)
            }
        },
        podeSalvar = listOf(nomeZip, nomeEscola, ano, duracao).none { it.isBlank() },
        salvando = salvando,
        erro = erro
    ) {
        Campo(nomeZip, stringResource(R.string.campo_nome_zip)) { nomeZip = it }
        Campo(nomeEscola, stringResource(R.string.campo_escola)) { nomeEscola = it }
        Campo(ano, stringResource(R.string.campo_ano), numero = true) { ano = it.take(4) }
        Campo(duracao, stringResource(R.string.campo_duracao)) { duracao = it }
    }
}
