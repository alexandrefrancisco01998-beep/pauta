package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Groups2
import androidx.compose.material.icons.outlined.MilitaryTech
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
            icon = Icons.AutoMirrored.Outlined.TrendingUp,
            valor = data.ultimaAvaliacaoNota.ifBlank { placeholder },
            rotulo = stringResource(R.string.perfil_card_ultima_avaliacao),
            tipo = CardInteracao.ULTIMA_AVALIACAO
        ),
        ResumoItem(
            icon = Icons.Outlined.School,
            valor = data.totalCertificados.toString(),
            rotulo = stringResource(R.string.perfil_card_certificados),
            tipo = CardInteracao.CERTIFICADOS
        ),
        ResumoItem(
            icon = Icons.Outlined.Groups2,
            valor = data.nomeZip.ifBlank { placeholder },
            rotulo = stringResource(R.string.perfil_card_minha_zip),
            tipo = CardInteracao.ZIP
        ),
        ResumoItem(
            icon = Icons.Outlined.MilitaryTech,
            valor = data.escalaoAtual.ifBlank { placeholder },
            rotulo = stringResource(R.string.perfil_card_categoria),
            tipo = CardInteracao.ESCALAO
        ),
        ResumoItem(
            icon = Icons.Outlined.CalendarMonth,
            valor = calcularAnosServico(data.anoInicioServico, placeholder),
            rotulo = stringResource(R.string.perfil_card_anos_servico),
            tipo = CardInteracao.ANOS_SERVICO
        ),
        ResumoItem(
            icon = Icons.Outlined.AccountBalance,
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
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // Grade 3 colunas x 2 linhas — estilo quadradinhos
        itens.chunked(3).forEach { linha ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                linha.forEach { item ->
                    QuadradoCard(
                        modifier = Modifier.weight(1f),
                        icon = item.icon,
                        valor = item.valor,
                        rotulo = item.rotulo,
                        onClick = { onAbrirCard(item.tipo, data) }
                    )
                }
                // Preenche células vazias na última linha incompleta
                repeat(3 - linha.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

private fun calcularAnosServico(anoInicio: String, placeholder: String): String {
    val ano = anoInicio.toIntOrNull() ?: return placeholder
    val anoAtual = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
    return (anoAtual - ano).coerceAtLeast(0).toString()
}

@Composable
private fun QuadradoCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    valor: String,
    rotulo: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .aspectRatio(1f)                          // célula quadrada
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = MaterialTheme.colorScheme.primary),
                onClick = onClick
            )
            .padding(12.dp)
    ) {
        // Ícone no canto superior esquerdo
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(26.dp)
                .align(Alignment.TopStart)
        )

        // Valor + rótulo fixados na parte inferior
        Column(
            modifier = Modifier.align(Alignment.BottomStart)
        ) {
            Text(
                text = valor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = rotulo,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}