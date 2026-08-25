package com.ap.pautaa.main.ui.presenca

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.presenca.PresencaHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// Quantos dias de cada lado do dia de hoje entram no buffer do grid.
private const val DIAS_PASSADO = 120
private const val DIAS_FUTURO = 60

private val LARGURA_COL_NOME = 120.dp
private val LARGURA_COL_DIA = 44.dp
private val ALTURA_LINHA = 48.dp

private data class PresencaUiState(
    val alunos: List<Aluno> = emptyList(),
    val presencas: Map<String, Boolean> = emptyMap(), // chave: "alunoId_dataMillis"
    val carregando: Boolean = true
)

/**
 * Grid de presença de uma turma: alunos nas linhas, dias nas colunas.
 * A coluna de dias tem scroll horizontal — arrasta para trás para ver dias
 * passados, para a frente para ver dias futuros. Toca numa célula para
 * alternar Presente → Falta → (vazio).
 */
@Composable
fun PresencaScreen(turmaId: String) {
    val context = LocalContext.current
    val turmaIdLong = turmaId.toLongOrNull() ?: -1L
    val scope = rememberCoroutineScope()

    val alunoHelper = remember { AlunoHelper(context) }
    val presencaHelper = remember { PresencaHelper(context) }
    val collator = remember {
        Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY }
    }

    var uiState by remember { mutableStateOf(PresencaUiState()) }

    suspend fun recarregar() {
        val (alunos, presencas) = withContext(Dispatchers.IO) {
            val listaAlunos = alunoHelper.getAlunosByTurma(turmaIdLong)
                .sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }
            val mapaPresencas = presencaHelper.getPresencaTurma(turmaIdLong)
            listaAlunos to mapaPresencas
        }
        uiState = uiState.copy(alunos = alunos, presencas = presencas, carregando = false)
    }

    LaunchedEffect(turmaIdLong) { recarregar() }

    val dias = remember {
        val hoje = diaBase()
        (-DIAS_PASSADO..DIAS_FUTURO).map { offset ->
            (hoje.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
        }
    }
    val indiceHoje = DIAS_PASSADO
    val listaEstadoDias = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(indiceHoje - 2, 0))

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Presença",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(16.dp)
        )

        when {
            uiState.carregando -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

            uiState.alunos.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(
                    text = "Nenhum aluno encontrado nesta turma.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            else -> {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.width(LARGURA_COL_NOME).height(56.dp))
                    LazyRow(state = listaEstadoDias, modifier = Modifier.weight(1f)) {
                        items(dias.size) { index -> DiaCabecalho(dias[index], ehHoje = index == indiceHoje) }
                    }
                }
                HorizontalDivider()

                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(uiState.alunos, key = { it.id }) { aluno ->
                        LinhaAluno(
                            aluno = aluno,
                            dias = dias,
                            presencas = uiState.presencas,
                            listaEstadoDias = listaEstadoDias,
                            onCelulaClicada = { dia, novoEstado ->
                                val chave = "${aluno.id}_${dia.timeInMillis}"
                                uiState = uiState.copy(
                                    presencas = if (novoEstado == null) {
                                        uiState.presencas - chave
                                    } else {
                                        uiState.presencas + (chave to novoEstado)
                                    }
                                )
                                scope.launch(Dispatchers.IO) {
                                    if (novoEstado == null) {
                                        presencaHelper.apagarPresenca(aluno.id, turmaIdLong, dia.timeInMillis)
                                    } else {
                                        presencaHelper.marcarPresenca(aluno.id, turmaIdLong, dia.timeInMillis, novoEstado)
                                    }
                                }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaCabecalho(dia: Calendar, ehHoje: Boolean) {
    val sdfDiaSemana = remember { SimpleDateFormat("EEE", Locale("pt", "BR")) }
    val diaSemana = sdfDiaSemana.format(dia.time).take(1).uppercase()
    val ehFimDeSemana = dia.get(Calendar.DAY_OF_WEEK).let { it == Calendar.SATURDAY || it == Calendar.SUNDAY }

    Column(
        modifier = Modifier
            .width(LARGURA_COL_DIA)
            .height(56.dp)
            .background(if (ehHoje) MaterialTheme.colorScheme.primaryContainer else Color.Transparent),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = diaSemana,
            fontSize = 10.sp,
            color = if (ehFimDeSemana) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = dia.get(Calendar.DAY_OF_MONTH).toString(),
            fontSize = 14.sp,
            fontWeight = if (ehHoje) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun LinhaAluno(
    aluno: Aluno,
    dias: List<Calendar>,
    presencas: Map<String, Boolean>,
    listaEstadoDias: LazyListState,
    onCelulaClicada: (dia: Calendar, novoEstado: Boolean?) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth().height(ALTURA_LINHA), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = aluno.nome,
            modifier = Modifier.width(LARGURA_COL_NOME).padding(start = 12.dp, end = 4.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            fontSize = 13.sp
        )

        LazyRow(
            state = listaEstadoDias,
            modifier = Modifier.weight(1f),
            userScrollEnabled = false // o scroll acontece pelo cabeçalho; as linhas seguem-no
        ) {
            items(dias.size) { index ->
                val dia = dias[index]
                val estado = presencas["${aluno.id}_${dia.timeInMillis}"]

                CelulaPresenca(
                    estado = estado,
                    onClick = {
                        val novoEstado = when (estado) {
                            null -> true
                            true -> false
                            false -> null
                        }
                        onCelulaClicada(dia, novoEstado)
                    }
                )
            }
        }
    }
}

@Composable
private fun RowScope.CelulaPresenca(estado: Boolean?, onClick: () -> Unit) {
    val corFundo = when (estado) {
        true -> Color(0xFF81C784)
        false -> Color(0xFFE57373)
        null -> MaterialTheme.colorScheme.surfaceVariant
    }
    val texto = when (estado) {
        true -> "P"
        false -> "F"
        null -> ""
    }

    Box(
        modifier = Modifier
            .width(LARGURA_COL_DIA)
            .height(ALTURA_LINHA)
            .padding(4.dp)
            .background(corFundo, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = texto, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

private fun diaBase(): Calendar = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}
