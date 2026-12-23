package com.ap.pautaa.main.ui.perfil

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.MilitaryTech
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkHistory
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
import java.util.Calendar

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
    isDono: Boolean,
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = stringResource(R.string.perfil_resumo_profissional_titulo),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itens.chunked(3).forEach { linha ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    linha.forEach { item ->
                        GradeItem(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            icon = item.icon,
                            valor = item.valor,
                            rotulo = item.rotulo,
                            isClickable = isDono,
                            onClick = { onAbrirCard(item.tipo, data) }
                        )
                    }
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
    val anoAtual = Calendar.getInstance()
        .get(Calendar.YEAR)

    return (anoAtual - ano).coerceAtLeast(0).toString()
}

@Composable
private fun GradeItem(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    valor: String,
    rotulo: String,
    isClickable: Boolean,
    onClick: () -> Unit
) {
    val cardClickModifier = if (isClickable) Modifier.clickable(onClick = onClick) else Modifier

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(cardClickModifier),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = rotulo,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = valor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = rotulo,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
