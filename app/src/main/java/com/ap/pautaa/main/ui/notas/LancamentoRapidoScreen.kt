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
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ap.pautaa.Aluno
import com.ap.pautaa.R
import kotlinx.coroutines.delay

private val ITENS_TRIMESTRE = listOf("1º Trimestre", "2º Trimestre", "3º Trimestre")
private val ITENS_CAMPO = listOf("1ºACS", "2ºACS", "3ºACS", "AT")
private val CAMPO_OFFSETS = listOf(0, 1, 2, 4)

/** Atraso máximo entre a entrada escalonada de cada linha visível. */
private const val ATRASO_MAX_ENTRADA_MS = 300L
private const val ATRASO_POR_LINHA_MS = 25L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LancamentoRapidoScreen(
    alunos: List<Aluno>,
    store: NotasStore,
    onMTAtualizada: suspend (Long, String, Int, Float?) -> Unit,
    modifier: Modifier = Modifier
) {
    var trimestre by remember { mutableStateOf(1) }
    var campoIndex by remember { mutableStateOf(0) }
    var alunoResumo by remember { mutableStateOf<Aluno?>(null) }

    Column(modifier = modifier.fillMaxSize()) {

        // ── Seletor de trimestre — chips animados, como o alternador de
        //    "Dia / Semana / Mês" do Google Agenda ─────────────────────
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

        // ── Conteúdo — troca com slide+fade ao mudar trimestre/campo,
        //    igual à transição entre dias no Google Agenda ─────────────
        AnimatedContent(
            targetState = trimestre to campoIndex,
            transitionSpec = {
                val entrarDaDireita = targetState.second >= initialState.second &&
                        targetState.first >= initialState.first
                val direcao = if (entrarDaDireita) 1 else -1
                (slideInHorizontally(tween(280)) { largura -> direcao * largura / 4 } + fadeIn(tween(220)))
                    .togetherWith(
                        slideOutHorizontally(tween(220)) { largura -> -direcao * largura / 4 } + fadeOut(tween(160))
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
                        color = colorResource(R.color.color_text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                modifier = Modifier.weight(1f),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = colorResource(R.color.cardes),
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
    store: NotasStore,
    campoReal: Int,
    trimestre: Int,
    onResumoClick: (Aluno) -> Unit,
    onMTAtualizada: suspend (Long, String, Int, Float?) -> Unit,
    modifier: Modifier = Modifier
) {
    // Entrada escalonada — cada linha aparece um pouco depois da anterior,
    // como as listas de eventos do Google Agenda ao abrir um dia.
    var visivel by remember(aluno.id) { mutableStateOf(false) }
    LaunchedEffect(aluno.id) {
        delay((index * ATRASO_POR_LINHA_MS).coerceAtMost(ATRASO_MAX_ENTRADA_MS))
        visivel = true
    }

    val (preenchidos, total) = store.progresso(aluno.id)

    AnimatedVisibility(
        visible = visivel,
        enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 4 }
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
                    color = colorResource(R.color.color_text),
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Text(
                text = abreviarNome(aluno.nome ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                color = colorResource(R.color.color_text),
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )

            NotaCell(
                valor = store.valor(aluno.id, campoReal),
                onValorChange = { novo ->
                    store.editar(aluno.id, aluno.nome ?: "", campoReal, novo)
                    store.recalcularTrimestre(aluno.id, aluno.nome ?: "", trimestre, onMTAtualizada)
                }
            )
        }
    }
}
