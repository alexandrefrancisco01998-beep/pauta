package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EspecialidadeBottomSheet(
    userId: String,
    especialidadeAtual: String,
    ehDono: Boolean,
    onDismiss: () -> Unit
) {
    val viewModel: PerfilInteracaoViewModel = viewModel()
    var instituicao by remember { mutableStateOf(especialidadeAtual) }
    var salvando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    FormBottomSheet(
        titulo = "Formação",
        onDismiss = onDismiss,
        onSalvar = if (ehDono) {
            {
                salvando = true
                viewModel.salvarEspecialidade(userId, instituicao.trim(), false) { ok ->
                    salvando = false
                    if (ok) onDismiss() else erro = "Erro ao salvar"
                }
            }
        } else null,
        podeSalvar = instituicao.isNotBlank(),
        salvando = salvando,
        erro = erro
    ) {
        if (ehDono) Campo(instituicao, "Instituição de formação") { instituicao = it }
        else Text(especialidadeAtual.ifBlank { "Ainda sem dados." })
    }
}
