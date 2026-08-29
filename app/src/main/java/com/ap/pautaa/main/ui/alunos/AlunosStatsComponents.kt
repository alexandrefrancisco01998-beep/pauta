package com.ap.pautaa.main.ui.alunos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ROW_H: Dp = 40.dp
private val LABEL_W: Dp = 92.dp
private val COL_W: Dp = 46.dp

@Composable
fun EstatisticasContent(
    totalHomens: Int,
    totalMulheres: Int,
    totalAlunos: Int,
    idadesMap: Map<Int, Int>,
    idadesGeneroMap: Pair<Map<Int, Int>, Map<Int, Int>>,
    onExportPdf: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MiniStatCard(Modifier.weight(1f), "HOMENS", totalHomens.toString(), MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
            MiniStatCard(Modifier.weight(1f), "MULHERES", totalMulheres.toString(), MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.errorContainer)
            MiniStatCard(Modifier.weight(1f), "TOTAL", totalAlunos.toString(), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 1.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            val idadesComAlunos = remember(idadesMap) { idadesMap.entries.filter { it.value > 0 }.map { it.key }.sorted() }
            if (idadesComAlunos.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Sem dados de idade ainda", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                TabelaIdadesModerna(idadesComAlunos, idadesGeneroMap, totalAlunos)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            ExtendedFloatingActionButton(
                onClick = onExportPdf,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor   = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                text = { Text("Baixar relatório completo") }
            )
        }
    }
}

@Composable
fun TabelaIdadesModerna(
    idades: List<Int>,
    idadesGeneroMap: Pair<Map<Int, Int>, Map<Int, Int>>,
    totalAlunos: Int
) {
    val (homens, mulheres) = idadesGeneroMap
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val secondary = MaterialTheme.colorScheme.secondary
    val error = MaterialTheme.colorScheme.error

    Column(
        Modifier
            .verticalScroll(vScroll)
            .horizontalScroll(hScroll)
    ) {
        Row {
            TabelaCelula("Idade", LABEL_W, ROW_H, primary, onPrimary, negrito = true)
            for (idade in idades) {
                TabelaCelula(
                    if (idade <= 9) "0$idade" else "$idade",
                    COL_W * 2, ROW_H, primary, onPrimary, negrito = true
                )
            }
        }
        Row {
            TabelaCelula("Género", LABEL_W, ROW_H * 0.7f, primary.copy(alpha = 0.85f), onPrimary)
            for (idade in idades) {
                TabelaCelula("H", COL_W, ROW_H * 0.7f, primary.copy(alpha = 0.85f), onPrimary, negrito = true)
                TabelaCelula("M", COL_W, ROW_H * 0.7f, primary.copy(alpha = 0.85f), onPrimary, negrito = true)
            }
        }
        Row {
            TabelaCelula("Alunos", LABEL_W, ROW_H, surface, onSurface, negrito = true)
            for (idade in idades) {
                TabelaCelula((homens[idade] ?: 0).toString(), COL_W, ROW_H, surface, secondary)
                TabelaCelula((mulheres[idade] ?: 0).toString(), COL_W, ROW_H, surface, error)
            }
        }
        Row {
            TabelaCelula("Total", LABEL_W, ROW_H, primary.copy(alpha = 0.9f), onPrimary, negrito = true)
            for (idade in idades) {
                val soma = (homens[idade] ?: 0) + (mulheres[idade] ?: 0)
                TabelaCelula(soma.toString(), COL_W * 2, ROW_H, primary.copy(alpha = 0.9f), onPrimary, negrito = true)
            }
        }
        Row {
            TabelaCelula("Total Geral", LABEL_W, ROW_H, primary, onPrimary, negrito = true)
            TabelaCelula(totalAlunos.toString(), COL_W * idades.size * 2, ROW_H, primary, onPrimary, negrito = true)
        }
    }
}

@Composable
fun TabelaCelula(
    texto: String, largura: Dp, altura: Dp,
    bg: Color, corTexto: Color, negrito: Boolean = false
) {
    Box(
        modifier = Modifier
            .width(largura)
            .height(altura)
            .background(bg)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            texto,
            color = corTexto,
            fontSize = 12.sp,
            fontWeight = if (negrito) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
