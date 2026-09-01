package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.layout.*

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            CardItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.QueryStats,
                titulo = data.ultimaAvaliacaoNota.ifBlank { placeholder },
                legenda = stringResource(R.string.perfil_card_ultima_avaliacao),
                onClick = {
                    onAbrirCard(CardInteracao.ULTIMA_AVALIACAO, data)
                }
            )

            CardItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.School,
                titulo = data.totalCertificados.toString(),
                legenda = stringResource(R.string.perfil_card_certificados),
                onClick = {
                    onAbrirCard(CardInteracao.CERTIFICADOS, data)
                }
            )

            CardItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Groups,
                titulo = data.nomeZip.ifBlank { placeholder },
                legenda = stringResource(R.string.perfil_card_minha_zip),
                onClick = {
                    onAbrirCard(CardInteracao.ZIP, data)
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            CardItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.EmojiEvents,
                titulo = data.escalaoAtual.ifBlank { placeholder },
                legenda = stringResource(R.string.perfil_card_categoria),
                onClick = {
                    onAbrirCard(CardInteracao.ESCALAO, data)
                }
            )

            CardItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Schedule,
                titulo = calcularAnosServico(
                    data.anoInicioServico,
                    placeholder
                ),
                legenda = stringResource(R.string.perfil_card_anos_servico),
                onClick = {
                    onAbrirCard(CardInteracao.ANOS_SERVICO, data)
                }
            )

            CardItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Star,
                titulo = data.especialidade.ifBlank { placeholder },
                legenda = stringResource(R.string.perfil_card_especialidade),
                onClick = {
                    onAbrirCard(CardInteracao.ESPECIALIDADE, data)
                }
            )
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
 * Item de interação em formato de pílula (estilo Google Keep):
 * um círculo tonal com ícone, seguido do título e da legenda por baixo.
 * O próprio círculo é o alvo de toque, com ripple contido na sua forma.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardItem(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    titulo: String,
    legenda: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        CompositionLocalProvider(
            LocalRippleConfiguration provides RippleConfiguration(
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        ) {
            Surface(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .aspectRatio(1f),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                interactionSource = interactionSource
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = legenda,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = titulo,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = legenda,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

