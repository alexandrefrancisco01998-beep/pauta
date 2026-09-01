package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
 * Vitrine Profissional — agora em 3 cards de seção independentes,
 * cada um no estilo "categoria" (ícone + título, dois indicadores
 * e um botão-pílula de ação), inspirado no padrão de cards de
 * módulo tipo Duolingo/apps de curso, em vez da grade genérica 2x3.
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Seção 1 — Desempenho
        SecaoInteracaoCard(
            titulo = "Desempenho",
            icone = Icons.Default.TrendingUp,
            corDestaque = Color(0xFF2E9BF7),
            itemPrimario = ItemSecao(
                icon = Icons.Default.QueryStats,
                valor = data.ultimaAvaliacaoNota.ifBlank { placeholder },
                legenda = stringResource(R.string.perfil_card_ultima_avaliacao)
            ),
            itemSecundario = ItemSecao(
                icon = Icons.Default.School,
                valor = data.totalCertificados.toString(),
                legenda = stringResource(R.string.perfil_card_certificados)
            ),
            textoBotao = "Ver avaliações",
            onBotaoClick = { onAbrirCard(CardInteracao.ULTIMA_AVALIACAO, data) },
            onItemPrimarioClick = { onAbrirCard(CardInteracao.ULTIMA_AVALIACAO, data) },
            onItemSecundarioClick = { onAbrirCard(CardInteracao.CERTIFICADOS, data) }
        )

        // Seção 2 — Comunidade
        SecaoInteracaoCard(
            titulo = "Comunidade",
            icone = Icons.Default.Diversity3,
            corDestaque = Color(0xFF3EAD6E),
            itemPrimario = ItemSecao(
                icon = Icons.Default.Groups,
                valor = data.nomeZip.ifBlank { placeholder },
                legenda = stringResource(R.string.perfil_card_minha_zip)
            ),
            itemSecundario = ItemSecao(
                icon = Icons.Default.EmojiEvents,
                valor = data.escalaoAtual.ifBlank { placeholder },
                legenda = stringResource(R.string.perfil_card_categoria)
            ),
            textoBotao = "Ver comunidade",
            onBotaoClick = { onAbrirCard(CardInteracao.ZIP, data) },
            onItemPrimarioClick = { onAbrirCard(CardInteracao.ZIP, data) },
            onItemSecundarioClick = { onAbrirCard(CardInteracao.ESCALAO, data) }
        )

        // Seção 3 — Trajetória
        SecaoInteracaoCard(
            titulo = "Trajetória",
            icone = Icons.Default.MilitaryTech,
            corDestaque = Color(0xFFD9862E),
            itemPrimario = ItemSecao(
                icon = Icons.Default.Schedule,
                valor = calcularAnosServico(data.anoInicioServico, placeholder),
                legenda = stringResource(R.string.perfil_card_anos_servico)
            ),
            itemSecundario = ItemSecao(
                icon = Icons.Default.Star,
                valor = data.especialidade.ifBlank { placeholder },
                legenda = stringResource(R.string.perfil_card_especialidade)
            ),
            textoBotao = "Ver trajetória",
            onBotaoClick = { onAbrirCard(CardInteracao.ANOS_SERVICO, data) },
            onItemPrimarioClick = { onAbrirCard(CardInteracao.ANOS_SERVICO, data) },
            onItemSecundarioClick = { onAbrirCard(CardInteracao.ESPECIALIDADE, data) }
        )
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

private data class ItemSecao(
    val icon: ImageVector,
    val valor: String,
    val legenda: String
)

/**
 * Card de uma seção da vitrine: ícone + título no topo, dois
 * indicadores lado a lado (clicáveis individualmente) e um
 * botão-pílula de ação na base, no espírito do botão "Join"
 * da referência visual.
 */
@Composable
private fun SecaoInteracaoCard(
    titulo: String,
    icone: ImageVector,
    corDestaque: Color,
    itemPrimario: ItemSecao,
    itemSecundario: ItemSecao,
    textoBotao: String,
    onBotaoClick: () -> Unit,
    onItemPrimarioClick: () -> Unit,
    onItemSecundarioClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {

            // Cabeçalho — ícone em bolha + título da seção
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(corDestaque.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icone,
                        contentDescription = null,
                        tint = corDestaque,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = titulo,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(Modifier.height(14.dp))

            // Indicadores lado a lado (estilo "9 exercícios · 441 alunos")
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IndicadorSecao(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onItemPrimarioClick),
                    item = itemPrimario
                )
                IndicadorSecao(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onItemSecundarioClick),
                    item = itemSecundario
                )
            }

            Spacer(Modifier.height(16.dp))

            // Botão-pílula de ação, no padrão do "Join" da referência
            Surface(
                onClick = onBotaoClick,
                shape = RoundedCornerShape(percent = 50),
                color = corDestaque.copy(alpha = 0.15f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text(
                        text = textoBotao,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = corDestaque
                    )
                }
            }
        }
    }
}

@Composable
private fun IndicadorSecao(
    modifier: Modifier = Modifier,
    item: ItemSecao
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.legenda,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Column {
            Text(
                text = item.valor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.legenda,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
