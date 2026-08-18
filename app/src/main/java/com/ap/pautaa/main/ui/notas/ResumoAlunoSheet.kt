package com.ap.pautaa.main.ui.notas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import kotlinx.coroutines.delay
import java.text.DecimalFormat
import kotlin.math.absoluteValue

/**
 * Resumo individual do aluno — substitui o NotaResumoDialog (Dialog + TableLayout).
 *
 * Desenho sem grelha de caixas: cada trimestre é uma "faixa de estatísticas"
 * (label pequeno em cima, valor por baixo, tudo alinhado numa Row), com os
 * dois campos calculados (MACS/MT) destacados como pill colorida — o mesmo
 * vocabulário visual do Google Fit/Calendar para resumos de dados, mais leve
 * do que uma tabela com bordas em cada célula.
 *
 * Texto normal usa @color/color_text (respeita dark mode); as pills usam as
 * cores tonais do Material3 (precisam de contraste garantido, não fazem
 * sentido com color_text por cima de um fundo colorido).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResumoAlunoSheet(
    aluno: Aluno,
    store: NotasStore,
    onDismiss: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
) {
    val fmt = remember { DecimalFormat("#0.0") }
    val corTexto = MaterialTheme.colorScheme.onSurface

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            CabecalhoAluno(aluno, corTexto)
            Spacer(Modifier.height(24.dp))

            for (tri in 1..3) {
                FaixaTrimestre(
                    trimestre = tri,
                    store = store,
                    alunoId = aluno.id,
                    corTexto = corTexto,
                    atraso = (tri - 1) * 70L
                )
                if (tri < 3) HorizontalDivider(
                    modifier = Modifier.padding(vertical = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Spacer(Modifier.height(20.dp))
            MediaFinalAnimada(media = store.mediaFinal(aluno.id), fmt = fmt, corTexto = corTexto)
        }
    }
}

@Composable
private fun CabecalhoAluno(aluno: Aluno, corTexto: Color) {
    val nome = aluno.nome ?: ""
    val iniciais = nome.trim().split("\\s+".toRegex())
        .let { p -> listOfNotNull(p.firstOrNull()?.firstOrNull(), p.lastOrNull()?.firstOrNull()) }
        .joinToString("") { it.uppercase() }

    // Paleta de avatar derivada do tema (em vez de cores fixas), para variar
    // por aluno mas continuar a acompanhar a cor de destaque do Perfil e o
    // modo claro/escuro.
    val coresAvatar = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.primaryContainer,
        MaterialTheme.colorScheme.secondaryContainer,
        MaterialTheme.colorScheme.tertiaryContainer
    )
    val cor = coresAvatar[nome.hashCode().absoluteValue % coresAvatar.size]
    val corIniciais = if (cor == MaterialTheme.colorScheme.primaryContainer ||
        cor == MaterialTheme.colorScheme.secondaryContainer ||
        cor == MaterialTheme.colorScheme.tertiaryContainer
    ) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(52.dp).background(cor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(iniciais, color = corIniciais, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Spacer(Modifier.width(16.dp))
        Column {
            Text(
                text = nome,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = corTexto
            )
            Text(
                text = "Resumo de notas",
                style = MaterialTheme.typography.bodySmall,
                color = corTexto.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun FaixaTrimestre(
    trimestre: Int,
    store: NotasStore,
    alunoId: Long,
    corTexto: Color,
    atraso: Long
) {
    var visivel by remember(trimestre) { mutableStateOf(false) }
    LaunchedEffect(trimestre) {
        delay(atraso)
        visivel = true
    }

    AnimatedVisibility(
        visible = visivel,
        enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 3 }
    ) {
        val base = (trimestre - 1) * 6
        Column {
            Text(
                text = "${trimestre}º Trimestre",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = corTexto
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Estatistica("1ºACS", store.valor(alunoId, base + 0), corTexto)
                Estatistica("2ºACS", store.valor(alunoId, base + 1), corTexto)
                Estatistica("3ºACS", store.valor(alunoId, base + 2), corTexto)
                EstatisticaPill("MACS", store.valor(alunoId, base + 3), corTexto)
                Estatistica("AT", store.valor(alunoId, base + 4), corTexto)
                EstatisticaPill("MT", store.valor(alunoId, base + 5), corTexto)
            }
        }
    }
}

@Composable
private fun Estatistica(rotulo: String, valor: String, corTexto: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = rotulo,
            style = MaterialTheme.typography.labelSmall,
            color = corTexto.copy(alpha = 0.55f)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = valor.ifEmpty { "—" },
            style = MaterialTheme.typography.bodyMedium,
            color = corTexto,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun EstatisticaPill(rotulo: String, valor: String, corTexto: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = rotulo,
            style = MaterialTheme.typography.labelSmall,
            color = corTexto.copy(alpha = 0.55f)
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = valor.ifEmpty { "—" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun MediaFinalAnimada(media: Float?, fmt: DecimalFormat, corTexto: Color) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(media) {
        anim.animateTo(media ?: 0f, animationSpec = tween(700, easing = FastOutSlowInEasing))
    }
    val cor = when {
        media == null -> corTexto.copy(alpha = 0.5f)
        media < 10f -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.tertiary
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Média Final", style = MaterialTheme.typography.titleMedium, color = corTexto)
        Text(
            text = media?.let { fmt.format(anim.value) } ?: "—",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = cor
        )
    }
}
