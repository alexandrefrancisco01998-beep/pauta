package com.ap.pautaa.main.ui.notas

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.R

/**
 * Curvas de movimento consistentes com o "motion" das apps Google (Calendar,
 * Gmail…): entrada rápida e saída suave (FastOutSlowIn), com uma mola suave
 * para elementos que reagem a toque/valor.
 */
object GoogleMotion {
    val entrada = tween<Float>(durationMillis = 260, easing = FastOutSlowInEasing)
    val suave = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 300f)
}

/** Substitui a antiga CircularProgressView por um anel Compose animado. */
@Composable
fun AnelProgresso(
    preenchidos: Int,
    total: Int,
    modifier: Modifier = Modifier,
    diametro: Dp = 32.dp,
    espessura: Dp = 3.dp,
    corTrilha: Color = MaterialTheme.colorScheme.surfaceVariant,
    corProgresso: Color = colorResource(R.color.color_primary)
) {
    val alvo = if (total > 0) preenchidos.toFloat() / total.toFloat() else 0f
    val progresso by animateFloatAsState(
        targetValue = alvo,
        animationSpec = GoogleMotion.suave,
        label = "progresso"
    )
    Canvas(modifier = modifier.size(diametro)) {
        val larguraTraco = espessura.toPx()
        drawArc(
            color = corTrilha,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = larguraTraco),
            size = Size(size.width - larguraTraco, size.height - larguraTraco),
            topLeft = Offset(larguraTraco / 2f, larguraTraco / 2f)
        )
        drawArc(
            color = corProgresso,
            startAngle = -90f,
            sweepAngle = 360f * progresso,
            useCenter = false,
            style = Stroke(width = larguraTraco, cap = StrokeCap.Round),
            size = Size(size.width - larguraTraco, size.height - larguraTraco),
            topLeft = Offset(larguraTraco / 2f, larguraTraco / 2f)
        )
    }
}

/**
 * Traça uma borda fina à direita e em baixo da célula — a "grelha" no estilo
 * Google Sheets. É desenhada na fase de draw (drawBehind), sem criar nenhum
 * Composable extra por célula, por isso não pesa mesmo com milhares de
 * células visíveis simultaneamente (e como a tabela é lazy, só as células
 * realmente visíveis no ecrã chegam a ser desenhadas, mesmo com mil milhões
 * de linhas na base de dados).
 */
fun Modifier.grelhaCelula(cor: Color, direita: Boolean = true, baixo: Boolean = false): Modifier =
    this.drawBehind {
        val traco = 1.dp.toPx()
        if (direita) {
            drawLine(cor, Offset(size.width, 0f), Offset(size.width, size.height), traco)
        }
        if (baixo) {
            drawLine(cor, Offset(0f, size.height), Offset(size.width, size.height), traco)
        }
    }

/**
 * Célula de nota editável. Tem uma borda fina à direita (ver [grelhaCelula]),
 * que junta com o HorizontalDivider de cada linha para formar a grelha
 * completa estilo Google Sheets — sem cantos arredondados. Células
 * calculadas (MACS/MT) mantêm o destaque de cor de fundo para se
 * distinguirem das digitadas manualmente.
 */
@Composable
fun NotaCell(
    valor: String,
    onValorChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    editavel: Boolean = true,
    destaqueCalculado: Boolean = false,
    largura: Dp = 72.dp,
    altura: Dp = 52.dp
) {
    val corTexto = colorResource(R.color.color_text)
    val corGrelha = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)

    Box(
        modifier = modifier
            .size(width = largura, height = altura)
            .let {
                if (destaqueCalculado)
                    it.background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f))
                else it
            }
            .grelhaCelula(corGrelha),
        contentAlignment = Alignment.Center
    ) {
        if (editavel) {
            BasicTextField(
                value = valor,
                onValueChange = { novo ->
                    val filtrado = novo.filter { it.isDigit() || it == ',' || it == '.' }.take(4)
                    onValorChange(filtrado)
                },
                singleLine = true,
                textStyle = TextStyle(
                    color = corTexto,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions.Default,
                cursorBrush = SolidColor(corTexto),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        } else {
            Text(
                text = valor.ifEmpty { "—" },
                style = TextStyle(
                    color = if (valor.isEmpty()) corTexto.copy(alpha = 0.4f) else corTexto,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            )
        }
    }
}
