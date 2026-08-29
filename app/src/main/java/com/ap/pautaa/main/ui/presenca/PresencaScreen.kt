package com.ap.pautaa.main.ui.presenca

import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.presenca.PresencaHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private val LARGURA_COL_NOME = 120.dp
private val LARGURA_COL_DIA = 44.dp
private val ALTURA_LINHA = 48.dp
private val COR_GRADE = Color(0x1F000000) // preto a ~12% — linha leve, tipo caderno
private const val ESPESSURA_GRADE_PX = 1f

data class PresencaTopBarActions(
    val ativo: Boolean = false,
    val tituloMes: String = "",
    val exportando: Boolean = false,
    val onEscolherDia: () -> Unit = {},
    val onBaixarPdf: () -> Unit = {}
)

private data class PresencaUiState(
    val alunos: List<Aluno> = emptyList(),
    val presencas: Map<String, Boolean> = emptyMap(), // chave: "alunoId_dataMillis"
    val carregando: Boolean = true
)

/**
 * Grid de presença de uma turma: alunos nas linhas, dias do mês selecionado
 * nas colunas (dia 1 até o último dia do mês). O cabeçalho mostra o mês/ano
 * atual, um botão para escolher outro dia (que também troca o mês exibido,
 * se necessário) e um botão para baixar as presenças do mês em PDF.
 * Toca numa célula para alternar Presente → Falta → (vazio).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresencaScreen(
    turmaId: String,
    onTopBarActionsChange: (PresencaTopBarActions) -> Unit = {}
) {
    val context = LocalContext.current
    val turmaIdLong = turmaId.toLongOrNull() ?: -1L
    val scope = rememberCoroutineScope()

    val alunoHelper = remember { AlunoHelper(context) }
    val presencaHelper = remember { PresencaHelper(context) }
    val collator = remember {
        Collator.getInstance(Locale("pt", "MZ")).apply { strength = Collator.PRIMARY }
    }

    var uiState by remember { mutableStateOf(PresencaUiState()) }

    // Dia/mês atualmente em foco no grid. Começa no dia de hoje, e passa a ser
    // o dia escolhido no DatePicker sempre que o usuário troca de dia.
    var mesReferencia by remember { mutableStateOf(diaBase()) }
    var mostrarDatePicker by remember { mutableStateOf(false) }
    var exportando by remember { mutableStateOf(false) }

    // Scroll horizontal partilhado entre cabeçalho de dias e todas as linhas
    val scrollHorizontal = rememberScrollState()
    val density = LocalDensity.current

    // Formata o título do mês para a TopBar
    val sdfMesAnoTopBar = remember { SimpleDateFormat("MMMM yyyy", Locale("pt", "BR")) }

    fun tituloMesFormatado(): String =
        sdfMesAnoTopBar.format(mesReferencia.time)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("pt", "BR")) else it.toString() }

    suspend fun recarregar() {
        val (alunos, presencas) = withContext(Dispatchers.IO) {
            val listaAlunos = alunoHelper.getAlunosByTurma(turmaIdLong)
                .sortedWith { a, b -> collator.compare(a.nome.trim(), b.nome.trim()) }
            val mapaPresencas = presencaHelper.getPresencaTurma(turmaIdLong)
            listaAlunos to mapaPresencas
        }
        uiState = uiState.copy(alunos = alunos, presencas = presencas, carregando = false)
    }

    // Publica ações para a TopBar sempre que o estado relevante mudar
    LaunchedEffect(mesReferencia, exportando) {
        onTopBarActionsChange(
            PresencaTopBarActions(
                ativo = true,
                tituloMes = tituloMesFormatado(),
                exportando = exportando,
                onEscolherDia = { mostrarDatePicker = true },
                onBaixarPdf = {
                    if (uiState.alunos.isEmpty()) {
                        // Toast não é possível aqui sem context — será tratado abaixo
                    } else {
                        exportando = true
                        scope.launch(Dispatchers.IO) {
                            val sucesso = runCatching {
                                exportarPresencasMesPdf(
                                    context = context,
                                    mesReferencia = mesReferencia,
                                    alunos = uiState.alunos,
                                    presencas = uiState.presencas
                                )
                            }
                            withContext(Dispatchers.Main) {
                                exportando = false
                                if (sucesso.isSuccess) {
                                    Toast.makeText(context, "PDF de presença gerado com sucesso.", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Erro ao gerar o PDF. Tente novamente.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
            )
        )
    }

    LaunchedEffect(turmaIdLong) { recarregar() }

    // Dias do mês selecionado: do dia 1 ao último dia, sem transbordar para outros meses.
    val diasDoMes = remember(mesReferencia) {
        val inicio = (mesReferencia.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val totalDias = inicio.getActualMaximum(Calendar.DAY_OF_MONTH)
        (0 until totalDias).map { offset ->
            (inicio.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
        }
    }
    val hoje = remember { diaBase() }

    // Rola a grade horizontalmente até o dia de referência (hoje, ao abrir a
    // tela; ou o dia escolhido no DatePicker, depois que o usuário troca).
    LaunchedEffect(mesReferencia, uiState.carregando, uiState.alunos.isNotEmpty()) {
        if (uiState.carregando || uiState.alunos.isEmpty()) return@LaunchedEffect
        val indiceAlvo = diasDoMes.indexOfFirst { mesmoDia(it, mesReferencia) }
        if (indiceAlvo < 0) return@LaunchedEffect

        // Espera o layout medir a largura scrollável antes de rolar
        snapshotFlow { scrollHorizontal.maxValue }.filter { it > 0 }.first()

        val larguraDiaPx = with(density) { LARGURA_COL_DIA.toPx() }
        // Deixa 2 dias visíveis antes do dia alvo, em vez de colar na borda
        val alvoPx = (larguraDiaPx * (indiceAlvo - 2)).roundToInt()
        scrollHorizontal.scrollTo(alvoPx.coerceIn(0, scrollHorizontal.maxValue))
    }

    Column(modifier = Modifier.fillMaxSize()) {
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
                // Cabeçalho dos dias — usa o mesmo scrollHorizontal de todas as linhas
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .width(LARGURA_COL_NOME)
                            .height(56.dp)
                            .drawBehind {
                                drawLine(
                                    color = COR_GRADE,
                                    start = Offset(size.width, 0f),
                                    end = Offset(size.width, size.height),
                                    strokeWidth = ESPESSURA_GRADE_PX
                                )
                            }
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(scrollHorizontal, enabled = false)
                    ) {
                        diasDoMes.forEach { dia ->
                            DiaCabecalho(dia, ehHoje = mesmoDia(dia, hoje))
                        }
                    }
                }
                HorizontalDivider()

                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(uiState.alunos, key = { it.id }) { aluno ->
                        LinhaAluno(
                            aluno = aluno,
                            dias = diasDoMes,
                            presencas = uiState.presencas,
                            scrollHorizontal = scrollHorizontal,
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

    if (mostrarDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = mesReferencia.timeInMillis)
        DatePickerDialog(
            onDismissRequest = { mostrarDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val novoDia = Calendar.getInstance().apply {
                            timeInMillis = millis
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        mesReferencia = novoDia
                    }
                    mostrarDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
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
            .background(if (ehHoje) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .drawBehind {
                drawLine(
                    color = COR_GRADE,
                    start = Offset(size.width, 0f),
                    end = Offset(size.width, size.height),
                    strokeWidth = ESPESSURA_GRADE_PX
                )
            },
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
    scrollHorizontal: androidx.compose.foundation.ScrollState,
    onCelulaClicada: (dia: Calendar, novoEstado: Boolean?) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth().height(ALTURA_LINHA), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = aluno.nome,
            modifier = Modifier
                .width(LARGURA_COL_NOME)
                .drawBehind {
                    drawLine(
                        color = COR_GRADE,
                        start = Offset(size.width, 0f),
                        end = Offset(size.width, size.height),
                        strokeWidth = ESPESSURA_GRADE_PX
                    )
                }
                .padding(start = 12.dp, end = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 13.sp
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollHorizontal)
        ) {
            dias.forEach { dia ->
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
    val corTexto = when (estado) {
        true -> Color(0xFF2E7D32)
        false -> Color(0xFFC62828)
        null -> Color.Transparent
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
            .drawBehind {
                // Linhas leves à direita e embaixo, como as células de um caderno.
                // drawBehind desenha direto no Canvas da própria célula — não cria
                // Composable nem View extra, então não pesa a LazyColumn.
                drawLine(
                    color = COR_GRADE,
                    start = Offset(size.width, 0f),
                    end = Offset(size.width, size.height),
                    strokeWidth = ESPESSURA_GRADE_PX
                )
                drawLine(
                    color = COR_GRADE,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = ESPESSURA_GRADE_PX
                )
            }
            .padding(4.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = texto, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = corTexto)
    }
}

private fun diaBase(): Calendar = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}

private fun mesmoDia(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

/**
 * Gera um PDF com a presença do mês selecionado (alunos x dias) e o salva
 * na pasta de Downloads pública do dispositivo.
 *
 * NOTA: usa iText, já presente no stack do projeto. Ajuste o nome do
 * ficheiro/turma conforme os campos reais disponíveis em [Aluno] se
 * precisar incluir o nome da turma/escola no cabeçalho do PDF.
 */
private fun exportarPresencasMesPdf(
    context: Context,
    mesReferencia: Calendar,
    alunos: List<Aluno>,
    presencas: Map<String, Boolean>
) {
    val inicio = (mesReferencia.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
    val totalDias = inicio.getActualMaximum(Calendar.DAY_OF_MONTH)
    val dias = (0 until totalDias).map { offset ->
        (inicio.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
    }

    val sdfMesAno = SimpleDateFormat("MMMM_yyyy", Locale("pt", "BR"))
    val nomeMes = sdfMesAno.format(inicio.time)
    val nomeArquivo = "presenca_${nomeMes}.pdf"

    val document = com.itextpdf.text.Document(com.itextpdf.text.PageSize.A4.rotate(), 24f, 24f, 24f, 24f)
    val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
    if (!downloadsDir.exists()) downloadsDir.mkdirs()
    val arquivo = java.io.File(downloadsDir, nomeArquivo)

    com.itextpdf.text.pdf.PdfWriter.getInstance(document, java.io.FileOutputStream(arquivo))
    document.open()

    val sdfTitulo = SimpleDateFormat("MMMM 'de' yyyy", Locale("pt", "BR"))
    val titulo = com.itextpdf.text.Paragraph(
        "Presença — ${sdfTitulo.format(inicio.time).replaceFirstChar { it.uppercase() }}",
        com.itextpdf.text.Font(com.itextpdf.text.Font.FontFamily.HELVETICA, 16f, com.itextpdf.text.Font.BOLD)
    )
    document.add(titulo)
    document.add(com.itextpdf.text.Paragraph(" "))

    val tabela = com.itextpdf.text.pdf.PdfPTable(totalDias + 1)
    tabela.widthPercentage = 100f
    val larguras = FloatArray(totalDias + 1)
    larguras[0] = 3f
    for (i in 1..totalDias) larguras[i] = 1f
    tabela.setWidths(larguras)

    val fonteCabecalho = com.itextpdf.text.Font(com.itextpdf.text.Font.FontFamily.HELVETICA, 8f, com.itextpdf.text.Font.BOLD)
    val fonteCelula = com.itextpdf.text.Font(com.itextpdf.text.Font.FontFamily.HELVETICA, 8f)

    tabela.addCell(com.itextpdf.text.pdf.PdfPCell(com.itextpdf.text.Phrase("Aluno", fonteCabecalho)))
    dias.forEach { dia ->
        tabela.addCell(
            com.itextpdf.text.pdf.PdfPCell(
                com.itextpdf.text.Phrase(dia.get(Calendar.DAY_OF_MONTH).toString(), fonteCabecalho)
            ).apply { horizontalAlignment = com.itextpdf.text.Element.ALIGN_CENTER }
        )
    }

    alunos.forEach { aluno ->
        tabela.addCell(com.itextpdf.text.pdf.PdfPCell(com.itextpdf.text.Phrase(aluno.nome, fonteCelula)))
        dias.forEach { dia ->
            val estado = presencas["${aluno.id}_${dia.timeInMillis}"]
            val texto = when (estado) {
                true -> "P"
                false -> "F"
                null -> "-"
            }
            tabela.addCell(
                com.itextpdf.text.pdf.PdfPCell(com.itextpdf.text.Phrase(texto, fonteCelula)).apply {
                    horizontalAlignment = com.itextpdf.text.Element.ALIGN_CENTER
                }
            )
        }
    }

    document.add(tabela)
    document.close()
}
