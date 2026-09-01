package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.layout.*

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.R
import com.ap.pautaa.perfil.repositorio.PerfilProfessorData

enum class CardInteracao {
    ULTIMA_AVALIACAO,
    CERTIFICADOS,
    ZIP,
    ESCALAO,
    ANOS_SERVICO,
    ESPECIALIDADE
}

/** Um item da grade de resumo profissional. */
private data class ResumoItem(
    val icon: ImageVector,
    val valor: String,
    val rotulo: String,
    val tipo: CardInteracao
)

@Composable
fun InteracaoCard(
    userId: String,
    onAbrirCard: (CardInteracao, PerfilProfessorData) -> Unit
) {
    val viewModel: PerfilInteracaoViewModel = viewModel()

    LaunchedEffect(userId) {
        viewModel.carregarPerfilData(userId)
    }

    val data by viewModel.perfilData
    val placeholder = stringResource(R.string.perfil_resumo_placeholder)

    val itens = listOf(
        ResumoItem(
            icon = Icons.Default.QueryStats,
            valor = data.ultimaAvaliacaoNota.ifBlank { placeholder },
            rotulo = stringResource(R.string.perfil_card_ultima_avaliacao),
            tipo = CardInteracao.ULTIMA_AVALIACAO
        ),
        ResumoItem(
            icon = Icons.Default.School,
            valor = data.totalCertificados.toString(),
            rotulo = stringResource(R.string.perfil_card_certificados),
            tipo = CardInteracao.CERTIFICADOS
        ),
        ResumoItem(
            icon = Icons.Default.Groups,
            valor = data.nomeZip.ifBlank { placeholder },
            rotulo = stringResource(R.string.perfil_card_minha_zip),
            tipo = CardInteracao.ZIP
        ),
        ResumoItem(
            icon = Icons.Default.EmojiEvents,
            valor = data.escalaoAtual.ifBlank { placeholder },
            rotulo = stringResource(R.string.perfil_card_categoria),
            tipo = CardInteracao.ESCALAO
        ),
        ResumoItem(
            icon = Icons.Default.Schedule,
            valor = calcularAnosServico(data.anoInicioServico, placeholder),
            rotulo = stringResource(R.string.perfil_card_anos_servico),
            tipo = CardInteracao.ANOS_SERVICO
        ),
        ResumoItem(
            icon = Icons.Default.Star,
            valor = data.especialidade.ifBlank { placeholder },
            rotulo = stringResource(R.string.perfil_card_especialidade),
            tipo = CardInteracao.ESPECIALIDADE
        )
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {

        Text(
            text = stringResource(R.string.perfil_resumo_profissional_titulo),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Grade 2 colunas x 3 linhas
        itens.chunked(2).forEach { linha ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                linha.forEach { item ->
                    ResumoCard(
                        modifier = Modifier.weight(1f),
                        icon = item.icon,
                        valor = item.valor,
                        rotulo = item.rotulo,
                        onClick = { onAbrirCard(item.tipo, data) }
                    )
                }
                // Preenche a célula vazia se a última linha tiver só 1 item
                if (linha.size < 2) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private fun calcularAnosServico(
    anoInicio: String,
    placeholder: String
): String {
    val ano = anoInicio.toIntOrNull() ?: return placeholder
    val anoAtual = java.util.Calendar.getInstance()
        .get(java.util.Calendar.YEAR)

    return (anoAtual - ano).coerceAtLeast(0).toString()
}


/**
 * Card retangular compacto do resumo profissional: valor em negrito no topo,
 * rótulo com menor contraste abaixo, sobre uma superfície surfaceVariant.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResumoCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    valor: String,
    rotulo: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    CompositionLocalProvider(
        LocalRippleConfiguration provides RippleConfiguration(
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            interactionSource = interactionSource
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = valor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = rotulo,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Start,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}