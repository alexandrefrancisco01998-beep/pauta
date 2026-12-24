package com.ap.pautaa.main.ui.notas

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ap.pautaa.Aluno
import kotlinx.coroutines.delay

private val ITENS_TRIMESTRE = listOf("1º Trimestre", "2º Trimestre", "3º Trimestre")
private val ITENS_CAMPO = listOf("1ºACS", "2ºACS", "3ºACS", "AT")
private val CAMPO_OFFSETS = listOf(0, 1, 2, 4)

private const val ATRASO_MAX_ENTRADA_MS = 180L
private const val ATRASO_POR_LINHA_MS = 15L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LancamentoRapidoScreen(
    alunos: List<Aluno>,
    store: INotasStore,
    onMTAtualizada: suspend (Long, String, Int, Float?) -> Unit,
    modifier: Modifier = Modifier
) {
    var trimestre by remember { mutableStateOf(1) }
    var campoIndex by remember { mutableStateOf(0) }
    var alunoResumo by remember { mutableStateOf<Aluno?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        SeletorChips(
            itens = ITENS_TRIMESTRE,
            selecionado = trimestre - 1,
            onSelecionar = { trimestre = it + 1 }
        )
        SeletorChips(
            itens = ITENS_CAMPO,
            selecionado = campoIndex,
            onSelecionar = { campoIndex = it }
        )

        AnimatedContent(
            targetState = trimestre to campoIndex,
            transitionSpec = {
                val entrarDaDireita = targetState.second >= initialState.second &&
                    targetState.first >= initialState.first
                val direcao = if (entrarDaDireita) 1 else -1
                (slideInHorizontally(tween(220)) { largura -> direcao * largura / 4 } + fadeIn(tween(180)))
                    .togetherWith(
                        slideOutHorizontally(tween(180)) { largura -> -direcao * largura / 4 } + fadeOut(tween(140))
                    )
            },
            label = "trocaCampo"
        ) { (tri, campoIdx) ->
            val base = (tri - 1) * 6
            val campoReal = base + CAMPO_OFFSETS[campoIdx]

            if (!store.pronto) {
                EstadoCarregando()
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    itemsIndexed(items = alunos, key = { _, aluno -> aluno.id }) { index, aluno ->
                        LinhaLancamentoRapido(
                            index = index,
                            aluno = aluno,
                            store = store,
                            campoReal = campoReal,
                            trimestre = tri,
                            onResumoClick = { alunoResumo = it },
                            onMTAtualizada = onMTAtualizada,
                            modifier = Modifier.animateItem()
                        )
                    }
                    item {
                        Text(
                            text = "Toque na nota para digitar (0 a 20)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }

        alunoResumo?.let { aluno ->
            ResumoAlunoSheet(aluno = aluno, store = store, onDismiss = { alunoResumo = null })
        }
    }
}

@Composable
private fun EstadoCarregando() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Text(
                text = "Estou a organizar as notas…",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}

@Composable
private fun SeletorChips(
    itens: List<String>,
    selecionado: Int,
    onSelecionar: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itens.forEachIndexed { i, texto ->
            FilterChip(
                selected = i == selecionado,
                onClick = { onSelecionar(i) },
                label = {
                    Text(
                        text = texto,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                modifier = Modifier.weight(1f),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    }
}

@Composable
private fun LinhaLancamentoRapido(
    index: Int,
    aluno: Aluno,
    store: INotasStore,
    campoReal: Int,
    trimestre: Int,
    onResumoClick: (Aluno) -> Unit,
    onMTAtualizada: suspend (Long, String, Int, Float?) -> Unit,
    modifier: Modifier = Modifier
) {
    var visivel by remember(aluno.id) { mutableStateOf(false) }
    LaunchedEffect(aluno.id) {
        delay((index * ATRASO_POR_LINHA_MS).coerceAtMost(ATRASO_MAX_ENTRADA_MS))
        visivel = true
    }

    val (preenchidos, total) = store.progresso(aluno.id)

    AnimatedVisibility(
        visible = visivel,
        enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 4 }
    ) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = false),
                        onClick = { onResumoClick(aluno) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                AnelProgresso(preenchidos = preenchidos, total = total, modifier = Modifier.size(44.dp))
                Text(
                    text = "${index + 1}",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Text(
                text = abreviarNome(aluno.nome ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .size(width = 84.dp, height = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                NotaCell(
                    valor = store.valor(aluno.id, campoReal),
                    largura = 84.dp,
                    altura = 48.dp,
                    onValorChange = { novo ->
                        store.editar(aluno.id, aluno.nome ?: "", campoReal, novo)
                        store.recalcularTrimestre(aluno.id, aluno.nome ?: "", trimestre, onMTAtualizada)
                    }
                )
            }
        }
    }
}
