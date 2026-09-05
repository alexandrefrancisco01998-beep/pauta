package com.ap.pautaa.main.ui.perfil

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.ArquivoAvaliacao

/**
 * Bottom sheet "Última Avaliação": ModalBottomSheet nativo com o mesmo
 * [SheetTopBar] (título + fechar + "+" para nova avaliação) e lista com
 * [SheetListItemRow] — mesmo padrão visual de Certificados e Escalão.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UltimaAvaliacaoBottomSheet(
    userId: String,
    ehDono: Boolean,
    onDismiss: () -> Unit
) {
    val viewModel: PerfilInteracaoViewModel = viewModel()
    val context = LocalContext.current
    var mostrarNovaAvaliacao by remember { mutableStateOf(false) }
    var avaliacaoParaApagar by remember { mutableStateOf<ArquivoAvaliacao?>(null) }

    LaunchedEffect(userId) { viewModel.carregarAvaliacoes(userId) }

    val lista by viewModel.avaliacoes
    val carregando by viewModel.carregando

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val descNovaAvaliacao = stringResource(R.string.avaliacao_nova_titulo)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        properties = ModalBottomSheetDefaults.properties(
            securePolicy = SecureFlagPolicy.Inherit,
            shouldDismissOnBackPress = true
        )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SheetTopBar(
                titulo = stringResource(R.string.perfil_card_ultima_avaliacao),
                onFechar = onDismiss,
                acao = if (ehDono) {
                    { SheetTopBarAddAction(onClick = { mostrarNovaAvaliacao = true }, contentDescription = descNovaAvaliacao) }
                } else null
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                when {
                    carregando -> SheetCarregando()
                    lista.isEmpty() -> SheetEstadoVazio(
                        icon = Icons.Default.PictureAsPdf,
                        mensagem = stringResource(R.string.lista_vazia_avaliacoes)
                    )
                    else -> {
                        Column(modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)) {
                            lista.forEachIndexed { index, avaliacao ->
                                SheetListItemRow(
                                    icon = Icons.Default.PictureAsPdf,
                                    iconTint = MaterialTheme.colorScheme.error,
                                    titulo = "${stringResource(R.string.campo_nota)}: ${avaliacao.nota}",
                                    subtitulo = avaliacao.ano,
                                    onClick = {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(avaliacao.documentUrl))
                                        )
                                    },
                                    menu = if (ehDono) {
                                        { ItemMenuMaisOpcoes(onApagar = { avaliacaoParaApagar = avaliacao }) }
                                    } else null
                                )
                                if (index < lista.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    if (mostrarNovaAvaliacao) {
        NovaAvaliacaoBottomSheet(
            userId = userId,
            onDismiss = { mostrarNovaAvaliacao = false },
            onSalvo = { mostrarNovaAvaliacao = false }
        )
    }

    avaliacaoParaApagar?.let { avaliacao ->
        ConfirmarApagarDialog(
            onConfirmar = {
                viewModel.apagarAvaliacao(userId, avaliacao.id) {}
                avaliacaoParaApagar = null
            },
            onCancelar = { avaliacaoParaApagar = null }
        )
    }
}
