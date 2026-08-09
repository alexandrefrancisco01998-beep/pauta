package com.ap.pautaa.perfil.bottomsheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
            color = colorResource(R.color.color_text)
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth()) {

            CardItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.QueryStats,
                titulo = data.ultimaAvaliacaoNota.ifBlank { placeholder },
                legenda = stringResource(R.string.perfil_card_ultima_avaliacao),
                onClick = {
                    onAbrirCard(CardInteracao.ULTIMA_AVALIACAO, data)
                }
            )

            Spacer(modifier = Modifier.width(12.dp))

            CardItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.School,
                titulo = data.totalCertificados.toString(),
                legenda = stringResource(R.string.perfil_card_certificados),
                onClick = {
                    onAbrirCard(CardInteracao.CERTIFICADOS, data)
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth()) {

            CardItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Groups,
                titulo = data.nomeZip.ifBlank { placeholder },
                legenda = stringResource(R.string.perfil_card_minha_zip),
                onClick = {
                    onAbrirCard(CardInteracao.ZIP, data)
                }
            )

            Spacer(modifier = Modifier.width(12.dp))

            CardItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.EmojiEvents,
                titulo = data.escalaoAtual.ifBlank { placeholder },
                legenda = stringResource(R.string.perfil_card_categoria),
                onClick = {
                    onAbrirCard(CardInteracao.ESCALAO, data)
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth()) {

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

            Spacer(modifier = Modifier.width(12.dp))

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


@Composable
private fun CardItem(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    titulo: String,
    legenda: String,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier,
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),

        colors = CardDefaults.cardColors(
            containerColor = colorResource(R.color.color_surface)
        ),

        border = BorderStroke(
            width = 2.dp,
            color = colorResource(R.color.color_divider)
        ),

        elevation = CardDefaults.cardElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 0.dp,
            draggedElevation = 0.dp
        )
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Icon(
                imageVector = icon,
                contentDescription = legenda,
                tint = colorResource(R.color.color_text),
                modifier = Modifier.size(28.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = titulo,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colorResource(R.color.color_text),
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = legenda,
                fontSize = 12.sp,
                color = colorResource(R.color.color_text_secondary),
                maxLines = 1
            )
        }
    }
}

