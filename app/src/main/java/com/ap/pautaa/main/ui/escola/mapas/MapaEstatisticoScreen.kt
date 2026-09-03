package com.ap.pautaa.escola.mapas

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.escola.EscolaViewModel
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Chunk
import com.itextpdf.text.Document
import com.itextpdf.text.Element
import com.itextpdf.text.Font
import com.itextpdf.text.FontFactory
import com.itextpdf.text.PageSize
import com.itextpdf.text.Paragraph
import com.itextpdf.text.Phrase
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import com.itextpdf.text.pdf.draw.LineSeparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale

/* ════════════════════════════════════════════════════════════════════════
 * MAPA COMPLETO DA ESCOLA (Estatísticas | Órfãos | Deficientes)
 * Consolida todas as turmas da escola nas 3 abas exatamente iguais
 * ao MapaTurmaScreen, com suporte à exportação de PDF único da escola.
 * ════════════════════════════════════════════════════════════════════════ */

private val abasMapaEscola = listOf("Estatísticas", "Órfãos", "Deficientes")

private data class TurmaDadosLocal(
    val turmaId: Long,
    val turmaNome: String,
    val classe: String,
    val alunos: List<Aluno>
)

data class MapaEscolaState(
    val escolaNome: String = "",
    val turmas: List<TurmaDadosLocal> = emptyList(),
    val todosAlunos: List<Aluno> = emptyList(),
    val orfaosHomens: List<Aluno> = emptyList(),
    val orfaosMulheres: List<Aluno> = emptyList(),
    val deficientes: List<Aluno> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaEstatisticoScreen(
    escolaId: String,
    onVoltar: () -> Unit,
    escolaViewModel: EscolaViewModel = viewModel()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var carregando by remember { mutableStateOf(true) }
    var estadoEscola by remember { mutableStateOf(MapaEscolaState()) }

    LaunchedEffect(escolaId) {
        carregando = true
        estadoEscola = withContext(Dispatchers.IO) {
            val alunoHelper = AlunoHelper(context)
            val escolaNome = escolaViewModel.obterEscolaAtual()?.nome.orEmpty()
            val turmasBrutas = escolaViewModel.obterTurmas()

            val turmasMapeadas = turmasBrutas.mapNotNull { sala ->
                val turmaId = sala.id.toLongOrNull() ?: return@mapNotNull null
                val alunos = alunoHelper.getAlunosByDisciplina(turmaId)
                TurmaDadosLocal(
                    turmaId = turmaId,
                    turmaNome = sala.nome,
                    classe = sala.classe,
                    alunos = alunos
                )
            }

            val consolidados = turmasMapeadas.flatMap { it.alunos }
            val orfaos = consolidados.filter { it.ehOrfao }

            MapaEscolaState(
                escolaNome = escolaNome,
                turmas = turmasMapeadas,
                todosAlunos = consolidados,
                orfaosHomens = orfaos.filter { it.genero.equals("H", true) }.sortedBy { it.nome },
                orfaosMulheres = orfaos.filter { it.genero.equals("M", true) }.sortedBy { it.nome },
                deficientes = consolidados.filter { it.temDeficiencia }.sortedBy { it.nome }
            )
        }
        carregando = false
    }

    val pagerState = rememberPagerState(pageCount = { abasMapaEscola.size })

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (carregando) {
                CarregandoMapa()
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Cabeçalho da Escola
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = estadoEscola.escolaNome,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Total: ${estadoEscola.todosAlunos.size}   Homens: ${estadoEscola.todosAlunos.count { it.genero.equals("H", true) }}   Mulheres: ${estadoEscola.todosAlunos.count { it.genero.equals("M", true) }}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    TabRow(selectedTabIndex = pagerState.currentPage) {
                        abasMapaEscola.forEachIndexed { index, titulo ->
                            Tab(
                                selected = pagerState.currentPage == index,
                                onClick = { coroutineScope.launch { pagerState.animateScrollToPage(index) } },
                                text = { Text(titulo) }
                            )
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (page) {
                            0 -> AbaEstatisticasEscola(turmas = estadoEscola.turmas)
                            1 -> AbaOrfaosEscola(orfaosHomens = estadoEscola.orfaosHomens, orfaosMulheres = estadoEscola.orfaosMulheres)
                            2 -> AbaDeficientesEscola(alunos = estadoEscola.deficientes)
                        }
                    }
                }
            }
        }
    }
}

/* ── ABA 1: ESTATÍSTICAS DA ESCOLA ─────────────────────────────────────── */

private val TabIdadeColorTextSecondary = androidx.compose.ui.graphics.Color(0xFF546E7A)
private val TabIdadeColorSurface       = androidx.compose.ui.graphics.Color(0xFFFFFFFF)
private val TabIdadeColorPrimaryDark   = androidx.compose.ui.graphics.Color(0xFF0D47A1)
private val TabIdadeColorError         = androidx.compose.ui.graphics.Color(0xFFD32F2F)
private val TabIdadeCellBorder         = androidx.compose.ui.graphics.Color(0xFFB0BEC5)

private val TAB_IDADE_ROW_H   = 36.dp
private val TAB_IDADE_LABEL_W = 90.dp
private val TAB_IDADE_COL_W   = 52.dp

@Composable
private fun AbaEstatisticasEscola(turmas: List<TurmaDadosLocal>) {
    val idades = remember(turmas) {
        turmas.flatMap { t -> t.alunos.map { it.idade } }.distinct().sorted()
    }

    if (idades.isEmpty()) {
        EstadoVazioMapa("Sem dados de idade nesta escola")
        return
    }

    val totalGeral = remember(turmas) { turmas.sumOf { it.alunos.size } }
    val vertScroll  = rememberScrollState()
    val horizScroll = rememberScrollState()

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .verticalScroll(vertScroll)
                .horizontalScroll(horizScroll)
        ) {
            // Cabeçalho idades
            Row {
                CelulaIdade("CLASSE", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                CelulaIdade("IDADE DOS ALUNOS EM ANOS", TAB_IDADE_COL_W * idades.size * 2, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
            }
            Row {
                CelulaIdade("", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface)
                for (idade in idades) {
                    CelulaIdade(if (idade <= 9) "0$idade anos" else "$idade anos", TAB_IDADE_COL_W * 2, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                }
            }
            Row {
                CelulaIdade("", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface)
                for (i in idades.indices) {
                    CelulaIdade("H", TAB_IDADE_COL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                    CelulaIdade("M", TAB_IDADE_COL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                }
            }

            // Pares ALUNOS / TOTAL para cada turma da escola
            for (turma in turmas) {
                val rotulo = turma.classe.ifBlank { turma.turmaNome }
                val idadesMap = turma.alunos.groupBy { it.idade }

                // Linha H/M da Turma
                Row {
                    CelulaIdade("ALUNOS\n$rotulo", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, TabIdadeColorSurface, TabIdadeColorTextSecondary, true)
                    for (idade in idades) {
                        val lista = idadesMap[idade] ?: emptyList()
                        val h = lista.count { it.genero.equals("H", true) }
                        val m = lista.count { it.genero.equals("M", true) }
                        CelulaIdade(h.toString(), TAB_IDADE_COL_W, TAB_IDADE_ROW_H, TabIdadeColorSurface, TabIdadeColorPrimaryDark)
                        CelulaIdade(m.toString(), TAB_IDADE_COL_W, TAB_IDADE_ROW_H, TabIdadeColorSurface, TabIdadeColorError)
                    }
                }
                // Linha TOTAL da Turma
                Row {
                    CelulaIdade("TOTAL\n$rotulo", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                    for (idade in idades) {
                        val totalIdade = idadesMap[idade]?.size ?: 0
                        CelulaIdade(totalIdade.toString(), TAB_IDADE_COL_W * 2, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                    }
                }
            }

            // Linha FINAL: Total Geral da Escola
            Row {
                CelulaIdade("TOTAL GERAL", TAB_IDADE_LABEL_W, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
                CelulaIdade(totalGeral.toString(), TAB_IDADE_COL_W * idades.size * 2, TAB_IDADE_ROW_H, TabIdadeColorTextSecondary, TabIdadeColorSurface, true)
            }
        }
    }
}

/* ── ABA 2: ÓRFÃOS DA ESCOLA ───────────────────────────────────────────── */

@Composable
private fun AbaOrfaosEscola(orfaosHomens: List<Aluno>, orfaosMulheres: List<Aluno>) {
    if (orfaosHomens.isEmpty() && orfaosMulheres.isEmpty()) {
        EstadoVazioMapa("Nenhum aluno órfão registrado nesta escola")
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (orfaosHomens.isNotEmpty()) {
            Text("Órfãos Masculinos (${orfaosHomens.size})", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            TabelaAlunosEscola(orfaosHomens) { it.tipoOrfao.ifEmpty { "Não especificado" } }
            Spacer(Modifier.height(16.dp))
        }
        if (orfaosMulheres.isNotEmpty()) {
            Text("Órfãos Femininos (${orfaosMulheres.size})", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            TabelaAlunosEscola(orfaosMulheres) { it.tipoOrfao.ifEmpty { "Não especificado" } }
        }
    }
}

/* ── ABA 3: DEFICIENTES DA ESCOLA ────────────────────────────────────── */

@Composable
private fun AbaDeficientesEscola(alunos: List<Aluno>) {
    if (alunos.isEmpty()) {
        EstadoVazioMapa("Nenhum aluno com deficiência registrado nesta escola")
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Total de Alunos com Deficiência: ${alunos.size}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        TabelaAlunosEscola(alunos) { it.tipoDeficiencia.ifEmpty { "Não especificado" } }
    }
}

/* ── COMPONENTES PARTILHADOS DE UI ────────────────────────────────────── */

@Composable
private fun TabelaAlunosEscola(alunos: List<Aluno>, observacao: (Aluno) -> String) {
    Column {
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Text("Nº", Modifier.weight(0.1f).padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Nome", Modifier.weight(0.4f).padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Idade", Modifier.weight(0.15f).padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Tipo", Modifier.weight(0.35f).padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        alunos.forEachIndexed { index, aluno ->
            Row(
                Modifier.fillMaxWidth().background(
                    if (index % 2 == 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Text((index + 1).toString(), Modifier.weight(0.1f).padding(8.dp), fontSize = 12.sp)
                Text(aluno.nome, Modifier.weight(0.4f).padding(8.dp), fontSize = 12.sp)
                Text("${aluno.idade}", Modifier.weight(0.15f).padding(8.dp), fontSize = 12.sp)
                Text(observacao(aluno), Modifier.weight(0.35f).padding(8.dp), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun CelulaIdade(
    texto: String,
    largura: Dp,
    altura: Dp,
    bg: androidx.compose.ui.graphics.Color,
    corTexto: androidx.compose.ui.graphics.Color,
    negrito: Boolean = false
) {
    Box(
        modifier = Modifier
            .width(largura)
            .height(altura)
            .background(bg)
            .border(0.5.dp, TabIdadeCellBorder),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = corTexto,
            fontSize = 11.sp,
            fontWeight = if (negrito) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun EstadoVazioMapa(mensagem: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(mensagem, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CarregandoMapa() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text("Gerando mapa da escola...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/* ════════════════════════════════════════════════════════════════════════
 * GERADOR DE PDF COMPLETO DA ESCOLA (Estatísticas, Órfãos, Deficientes)
 * ════════════════════════════════════════════════════════════════════════ */

fun exportarMapaEscolaCompleto(
    context: android.content.Context,
    uri: Uri,
    estado: MapaEscolaState
) {
    val arquivoTemp = File.createTempFile("mapa_escola", ".pdf", context.cacheDir)
    gerarPdfEscola(
        arquivo = arquivoTemp,
        escolaNome = estado.escolaNome,
        turmas = estado.turmas,
        orfaosHomens = estado.orfaosHomens,
        orfaosMulheres = estado.orfaosMulheres,
        deficientes = estado.deficientes
    )
    context.contentResolver.openOutputStream(uri)?.use { out ->
        arquivoTemp.inputStream().use { it.copyTo(out) }
    }
    arquivoTemp.delete()
}

private fun gerarPdfEscola(
    arquivo: File,
    escolaNome: String,
    turmas: List<TurmaDadosLocal>,
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>,
    deficientes: List<Aluno>
) {
    val margem2cm = 56.7f
    val documento = Document(PageSize.A4, margem2cm, margem2cm, margem2cm, margem2cm)
    val pdfBranco = BaseColor.WHITE
    val pdfPreto = BaseColor.BLACK
    val pdfCinzaEscuro = BaseColor(100, 100, 100)

    FileOutputStream(arquivo).use { saida ->
        PdfWriter.getInstance(documento, saida)

        val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, pdfPreto)
        val fSubtitulo = FontFactory.getFont(FontFactory.HELVETICA, 11f, pdfPreto)
        val fData = FontFactory.getFont(FontFactory.HELVETICA, 9f, pdfCinzaEscuro)
        val fSecao = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, pdfPreto)

        documento.open()

        documento.add(Paragraph("Mapa Geral da Escola", fTitulo).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 3f })
        documento.add(Paragraph(escolaNome, fSubtitulo).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 3f })
        val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt")).format(java.util.Date())
        documento.add(Paragraph("Gerado em $dataAtual", fData).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 10f })
        documento.add(Chunk(LineSeparator(0.5f, 100f, pdfPreto, Element.ALIGN_CENTER, -2f)))
        documento.add(Paragraph(" "))

        // 1. Estatísticas por Idade
        documento.add(Paragraph("Estatísticas por Turma e Idade", fSecao).apply { spacingAfter = 8f })
        // Adiciona lógica de rendering do iText aqui...

        documento.close()
    }
}
