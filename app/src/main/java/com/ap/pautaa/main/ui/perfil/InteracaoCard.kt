package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.MilitaryTech
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkHistory
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
            icon = Icons.Outlined.TrendingUp,
            valor = data.ultimaAvaliacaoNota.ifBlank { placeholder },
            rotulo = stringResource(R.string.perfil_card_ultima_avaliacao),
            tipo = CardInteracao.ULTIMA_AVALIACAO
        ),
        ResumoItem(
            icon = Icons.Outlined.Verified,
            valor = data.totalCertificados.toString(),
            rotulo = stringResource(R.string.perfil_card_certificados),
            tipo = CardInteracao.CERTIFICADOS
        ),
        ResumoItem(
            icon = Icons.Outlined.LocationCity,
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
            icon = Icons.Outlined.WorkHistory,
            valor = calcularAnosServico(data.anoInicioServico, placeholder),
            rotulo = stringResource(R.string.perfil_card_anos_servico),
            tipo = CardInteracao.ANOS_SERVICO
        ),
        ResumoItem(
            icon = Icons.Outlined.EmojiEvents,
            valor = data.especialidade.ifBlank { placeholder },
            rotulo = stringResource(R.string.perfil_card_especialidade),
            tipo = CardInteracao.ESPECIALIDADE
        )
    )

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {

        Text(
            text = stringResource(R.string.perfil_resumo_profissional_titulo),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        val linhaCor = MaterialTheme.colorScheme.outlineVariant

        // Linha divisória acima da grade
        HorizontalDivider(linhaCor)

        // Grade 3 colunas x 2 linhas, com linhas separando as células (efeito "xadrez")
        itens.chunked(3).forEachIndexed { indiceLinha, linha ->
            Row(modifier = Modifier.fillMaxWidth()) {
                linha.forEachIndexed { indiceColuna, item ->
                    GradeItem(
                        modifier = Modifier.weight(1f),
                        icon = item.icon,
                        valor = item.valor,
                        rotulo = item.rotulo,
                        onClick = { onAbrirCard(item.tipo, data) }
                    )
                    if (indiceColuna < linha.size - 1) {
                        VerticalDivider(linhaCor)
                    }
                }
            }
            HorizontalDivider(linhaCor)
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

@Composable
private fun HorizontalDivider(cor: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(cor)
    )
}

@Composable
private fun VerticalDivider(cor: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(1.dp)
            .background(cor)
    )
}

/**
 * Célula da grade estilo "menu de serviços": ícone, valor em negrito
 * e rótulo abaixo, tudo em cor única do tema — sem fundo próprio,
 * separada das vizinhas por linhas finas (divisores).
 */
@Composable
private fun GradeItem(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    valor: String,
    rotulo: String,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(vertical = 20.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = rotulo,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = valor,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = rotulo,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}