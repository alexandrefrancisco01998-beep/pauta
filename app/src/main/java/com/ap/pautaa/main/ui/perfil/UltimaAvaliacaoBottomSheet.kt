
package com.ap.pautaa.main.ui.perfil

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.ArquivoAvaliacao

/**
 * Bottom sheet "Última Avaliação" — usa [ListBottomSheet], o mesmo
 * componente partilhado por Certificados e Escalão, para header idêntico
 * (título e "X" para fechar, sempre no mesmo sítio). O botão de nova
 * avaliação fica dentro do conteúdo, via [SecaoComAcao], igual ao
 * "+ Nova lista" do Google Maps. Lista as avaliações pedagógicas
 * cadastradas (mais recente primeiro); cada item tem menu de 3 pontinhos
 * para editar/apagar.
 */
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

    ListBottomSheet(
        titulo = stringResource(R.string.perfil_card_ultima_avaliacao),
        onDismiss = onDismiss
    ) {
        if (ehDono) {
            SecaoComAcao(
                subtitulo = stringResource(R.string.perfil_card_ultima_avaliacao),
                acaoTexto = stringResource(R.string.avaliacao_nova_titulo),
                onAcaoClick = { mostrarNovaAvaliacao = true }
            )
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
            tint = MaterialTheme.colorScheme.error,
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