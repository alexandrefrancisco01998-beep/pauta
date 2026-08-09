
package com.ap.pautaa.perfil.bottomsheets

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.ArquivoAvaliacao
import com.ap.pautaa.perfil.ui.theme.CapulanaGreen
import com.ap.pautaa.perfil.ui.theme.CapulanaRed

/**
 * Bottom sheet "Última Avaliação", ao estilo "Salvos" do Google Maps:
 * sobe só até onde o conteúdo precisa (não chega ao topo/status bar),
 * com drag handle visível. Lista as avaliações pedagógicas cadastradas
 * (mais recente primeiro), com botão "Nova avaliação" e, em cada item,
 * menu de 3 pontinhos para editar/apagar.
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        properties = ModalBottomSheetDefaults.properties(
            securePolicy = SecureFlagPolicy.Inherit,
            shouldDismissOnBackPress = true
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.perfil_card_ultima_avaliacao),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                if (ehDono) {
                    FilledTonalButton(
                        onClick = { mostrarNovaAvaliacao = true },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = CapulanaGreen.copy(alpha = 0.12f),
                            contentColor = CapulanaGreen
                        ),
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.avaliacao_nova_titulo))
                    }
                }

                when {
                    carregando -> {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    lista.isEmpty() -> {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.lista_vazia_avaliacoes),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        }
                    }
                    else -> {
                        Column(modifier = Modifier.padding(bottom = 16.dp)) {
                            lista.forEach { avaliacao ->
                                AvaliacaoItemRow(
                                    avaliacao = avaliacao,
                                    ehDono = ehDono,
                                    onClick = {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(avaliacao.documentUrl)))
                                    },
                                    onApagar = { avaliacaoParaApagar = avaliacao }
                                )
                                HorizontalDivider()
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

@Composable
private fun AvaliacaoItemRow(
    avaliacao: ArquivoAvaliacao,
    ehDono: Boolean,
    onClick: () -> Unit,
    onApagar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.PictureAsPdf,
            contentDescription = null,
            tint = CapulanaRed,
            modifier = Modifier.size(24.dp)
        )
        Column(
            modifier = Modifier
                .padding(start = 16.dp)
                .weight(1f)
        ) {
            Text(
                text = stringResource(R.string.campo_nota) + ": " + avaliacao.nota,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = avaliacao.ano,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (ehDono) {
            ItemMenuMaisOpcoes(onApagar = onApagar)
        }
    }
}