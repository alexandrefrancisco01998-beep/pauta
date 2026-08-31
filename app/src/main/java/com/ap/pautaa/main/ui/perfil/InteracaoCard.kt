package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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

/**
 * Vitrine Profissional — layout em "moldura única" (padrão gamificado
 * tipo Duolingo/estatísticas): um Card externo com título + ícone de
 * cabeçalho, e dentro uma grade 2x3 de itens com ícone colorido em bolha,
 * valor em destaque e legenda. Substitui os 6 Cards soltos anteriores.
 */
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

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {

            // Cabeçalho da seção
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.perfil_resumo_profissional_titulo),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.QueryStats,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            androidx.compose.material3.HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Grade 2 colunas x 3 linhas — cada item é uma "sub-célula",
            // não um Card próprio, para reforçar a moldura única.
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EstatisticaItem(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.QueryStats,
                        iconTint = Color(0xFF2E9BF7),
                        valor = data.ultimaAvaliacaoNota.ifBlank { placeholder },
                        legenda = stringResource(R.string.perfil_card_ultima_avaliacao),
                        onClick = { onAbrirCard(CardInteracao.ULTIMA_AVALIACAO, data) }
                    )
                    EstatisticaItem(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.School,
                        iconTint = Color(0xFFE0A82E),
                        valor = data.totalCertificados.toString(),
                        legenda = stringResource(R.string.perfil_card_certificados),
                        onClick = { onAbrirCard(CardInteracao.CERTIFICADOS, data) }
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EstatisticaItem(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Groups,
                        iconTint = Color(0xFF3EAD6E),
                        valor = data.nomeZip.ifBlank { placeholder },
                        legenda = stringResource(R.string.perfil_card_minha_zip),
                        onClick = { onAbrirCard(CardInteracao.ZIP, data) }
                    )
                    EstatisticaItem(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.EmojiEvents,
                        iconTint = Color(0xFFD9862E),
                        valor = data.escalaoAtual.ifBlank { placeholder },
                        legenda = stringResource(R.string.perfil_card_categoria),
                        onClick = { onAbrirCard(CardInteracao.ESCALAO, data) }
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EstatisticaItem(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Schedule,
                        iconTint = Color(0xFF8E5AC9),
                        valor = calcularAnosServico(data.anoInicioServico, placeholder),
                        legenda = stringResource(R.string.perfil_card_anos_servico),
                        onClick = { onAbrirCard(CardInteracao.ANOS_SERVICO, data) }
                    )
                    EstatisticaItem(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Star,
                        iconTint = Color(0xFFD64550),
                        valor = data.especialidade.ifBlank { placeholder },
                        legenda = stringResource(R.string.perfil_card_especialidade),
                        onClick = { onAbrirCard(CardInteracao.ESPECIALIDADE, data) }
                    )
                }
            }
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
 * Item de estatística no padrão "bolha de ícone colorida + valor + legenda",
 * como usado em telas de progresso/gamificação (ex: Duolingo).
 */
@Composable
private fun EstatisticaItem(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    iconTint: Color,
    valor: String,
    legenda: String,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = legenda,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column {
            Text(
                text = valor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = legenda,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

