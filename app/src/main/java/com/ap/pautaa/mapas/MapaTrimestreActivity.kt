package com.ap.pautaa.mapas

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.lifecycleScope
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.mapas.mapas.AproveitamentoPedagogico
import com.ap.pautaa.mapas.mapas.ClasseData
import com.ap.pautaa.mapas.mapas.CriterioAprovacao
import com.ap.pautaa.mapas.mapas.CriterioAvaliado
import com.ap.pautaa.mapas.mapas.DisciplinaResultado
import com.ap.pautaa.mapas.mapas.RegrasAvaliacaoRepository
import com.ap.pautaa.mapas.mapas.RegrasAvaliacaoTurma
import com.ap.pautaa.mapas.mapas.ResultadoAvaliacao
import com.ap.pautaa.notas.PautaaTheme
import com.ap.pautaa.repositorio.NotaRepository
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Cores para o PDF
private val CorPdfHeaderPrimaria = BaseColor(0x34, 0x98, 0xDB)
private val CorPdfHeaderSecundaria = BaseColor(0x0D, 0x17, 0x17)
private val CorPdfLinhaTotais = BaseColor(0xE8, 0xF5, 0xE9)

class MapaTrimestreActivity : ComponentActivity() {

    private lateinit var turmaNome: String
    private var turmaId: Long = -1L

    private val estados = mutableMapOf<Int, TrimestreState>()
    private val regrasState = mutableStateOf(RegrasAvaliacaoTurma())

    private var trimestreParaExportar = 1

    private val criarPdfLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { gerarPdf(trimestreParaExportar, it) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        RegrasAvaliacaoRepository.configurarPersistenciaFirebase()

        turmaId = intent.getLongExtra("TURMA_ID", -1L)
        turmaNome = intent.getStringExtra("TURMA_NOME") ?: ""
        RegrasAvaliacaoRepository.manterSincronizado(turmaId)
        for (t in 1..3) {
            estados[t] = TrimestreState()
        }

        setContent {
            PautaaTheme {
                MapaTrimestreScreen(
                    turmaNome = turmaNome,
                    estados = estados,
                    regras = regrasState.value,
                    onVoltar = { finish() },
                    onExportarPdf = { trimestre ->
                        trimestreParaExportar = trimestre
                        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                        val nomeTrim = when (trimestre) { 1 -> "T1"; 2 -> "T2"; else -> "T3" }
                        criarPdfLauncher.launch("MapaCompleto_${turmaNome.replace(" ", "_")}_${nomeTrim}_$ts.pdf")
                    },
                    onSalvarRegras = { novasRegras ->
                        regrasState.value = novasRegras
                        lifecycleScope.launch(Dispatchers.IO) {
                            RegrasAvaliacaoRepository.salvar(this@MapaTrimestreActivity, turmaId, novasRegras)
                            withContext(Dispatchers.Main) {
                                Toast.makeText(this@MapaTrimestreActivity, "Regras guardadas.", Toast.LENGTH_SHORT).show()
                            }
                            estados.keys.forEach { carregarDados(it) }
                        }
                    }
                )
            }
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val local = RegrasAvaliacaoRepository.buscarLocal(this@MapaTrimestreActivity, turmaId)
            withContext(Dispatchers.Main) { regrasState.value = local }
            val regras = RegrasAvaliacaoRepository.sincronizar(this@MapaTrimestreActivity, turmaId)
            withContext(Dispatchers.Main) { regrasState.value = regras }
            estados.keys.forEach { carregarDados(it) }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::turmaNome.isInitialized) {
            estados.keys.forEach { carregarDados(it) }
        }
    }

    private fun carregarDados(trimestre: Int) {
        val estado = estados[trimestre] ?: return
        lifecycleScope.launch(Dispatchers.IO) {
            val alunoHelper = AlunoHelper(this@MapaTrimestreActivity)
            val disciplinaHelper = DisciplinaHelper(this@MapaTrimestreActivity)
            val notaRepository = NotaRepository(this@MapaTrimestreActivity)
            val regras = regrasState.value

            val disciplinas = ResultadoAvaliacao.calcular(turmaId, trimestre, alunoHelper, notaRepository, disciplinaHelper, regras)
            val classe = AproveitamentoPedagogico.calcular(turmaId, trimestre, turmaNome, alunoHelper, disciplinas, regras)

            withContext(Dispatchers.Main) {
                estado.classe.value = classe
                estado.disciplinas.value = disciplinas
                estado.carregando.value = false
            }
        }
    }

    private fun gerarPdf(trimestre: Int, uri: Uri) {
        val estado = estados[trimestre] ?: return
        val c = estado.classe.value ?: return
        val discs = estado.disciplinas.value

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                contentResolver.openOutputStream(uri)?.use { out ->
                    val document = Document(PageSize.A4.rotate())
                    document.setMargins(36f, 36f, 36f, 36f)
                    PdfWriter.getInstance(document, out)
                    document.open()

                    val anoAtual = Calendar.getInstance().get(Calendar.YEAR)
                    val nomeTrimestre = when (trimestre) {
                        1 -> "1º Trimestre"; 2 -> "2º Trimestre"
                        3 -> "3º Trimestre"; else -> "Avaliação Final"
                    }
                    val fTitulo = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, BaseColor.BLACK)
                    val fSub = Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL, BaseColor.BLACK)

                    Paragraph("MAPA DE APROVEITAMENTO PEDAGÓGICO", fTitulo).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 4f
                        document.add(this)
                    }
                    Paragraph("Turma: $turmaNome   |   Ano Lectivo $anoAtual   |   $nomeTrimestre", fSub).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 10f
                        document.add(this)
                    }

                    val tbl1 = PdfPTable(23).apply {
                        widthPercentage = 100f
                        setWidths(floatArrayOf(
                            8f,
                            3f, 3f, 3f, 3f, 3f, 3f,
                            3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f,
                            3f, 3f, 3f, 3f,
                            4f, 4f, 4f, 4f
                        ))
                    }
                    adicionarCabecalhoAproveitamentoPDF(tbl1)
                    adicionarLinhaAproveitamentoPDF(tbl1, c, false)
                    adicionarLinhaAproveitamentoPDF(tbl1, c.copy(nome = "TOTAIS"), true)
                    document.add(tbl1)

                    document.add(Paragraph("\n"))

                    Paragraph("RESULTADO DE AVALIAÇÃO", fTitulo).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 4f
                        document.add(this)
                    }
                    Paragraph("Turma: $turmaNome   |   Ano Lectivo $anoAtual   |   $nomeTrimestre", fSub).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 10f
                        document.add(this)
                    }

                    val numCols2 = 1 + discs.size * 4 + 4
                    val tbl2 = PdfPTable(numCols2).apply {
                        widthPercentage = 100f
                        val w = FloatArray(numCols2)
                        w[0] = 6f
                        for (i in 1 until numCols2) w[i] = 2.5f
                        setWidths(w)
                    }
                    adicionarCabecalhoResultadoPDF(tbl2, discs)
                    adicionarLinhaResultadoPDF(tbl2, turmaNome, discs, false)
                    adicionarLinhaResultadoPDF(tbl2, "TOTAIS", discs, true)
                    document.add(tbl2)

                    document.close()
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MapaTrimestreActivity, "PDF gerado com sucesso.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MapaTrimestreActivity, "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun adicionarCabecalhoAproveitamentoPDF(table: PdfPTable) {
        val fH = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.WHITE)
        val fS = Font(Font.FontFamily.HELVETICA, 6f, Font.BOLD, BaseColor.WHITE)
        table.addCell(celulaPdf("CLASSE", fH, colspan = 1, rowspan = 2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celulaPdf("MATRÍCULAS", fH, colspan = 2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celulaPdf("ENTRADAS", fH, colspan = 2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celulaPdf("TOTAL", fH, colspan = 2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celulaPdf("SAÍDAS", fH, colspan = 8, fundo = CorPdfHeaderPrimaria))
        table.addCell(celulaPdf("AVALIADOS", fH, colspan = 2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celulaPdf("POSITIVOS", fH, colspan = 2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celulaPdf("% Rel.", fH, colspan = 2, fundo = CorPdfHeaderPrimaria))
        table.addCell(celulaPdf("% Fim", fH, colspan = 2, fundo = CorPdfHeaderPrimaria))

        listOf("M", "HM", "M", "HM", "M", "HM", "D M", "D HM", "T M", "T HM", "O M", "O HM", "T M", "T HM", "M", "HM", "M", "HM", "M", "HM", "M", "HM").forEach {
            table.addCell(celulaPdf(it, fS, fundo = CorPdfHeaderSecundaria))
        }
    }

    private fun adicionarLinhaAproveitamentoPDF(table: PdfPTable, c: ClasseData, bold: Boolean) {
        val estilo = if (bold) Font.BOLD else Font.NORMAL
        val f = Font(Font.FontFamily.HELVETICA, 7f, estilo, BaseColor.BLACK)
        val fundo = if (bold) CorPdfLinhaTotais else BaseColor.WHITE
        table.addCell(celulaPdf(c.nome, f, fundo = fundo))
        listOf(c.matM, c.matHM, c.entM, c.entHM, c.totalM, c.totalHM, c.desM, c.desHM, c.transM, c.transHM, c.outrosM, c.outrosHM, c.totalSaidasM, c.totalSaidasHM, c.avalM, c.avalHM, c.posM, c.posHM).forEach {
            table.addCell(celulaPdf(it.toString(), f, fundo = fundo))
        }
        listOf("${c.percRelM}%", "${c.percRelHM}%", "${c.percFimM}%", "${c.percFimHM}%").forEach {
            table.addCell(celulaPdf(it, f, fundo = fundo))
        }
    }

    private fun adicionarCabecalhoResultadoPDF(table: PdfPTable, discs: List<DisciplinaResultado>) {
        val fH = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.BLACK)
        val fS = Font(Font.FontFamily.HELVETICA, 6f, Font.BOLD, BaseColor.BLACK)
        table.addCell(celulaPdf("TURMA", fH, rowspan = 3))
        discs.forEach { d -> table.addCell(celulaPdf(d.nome.uppercase(), fH, colspan = 4)) }
        table.addCell(celulaPdf("GERAL", fH, colspan = 4))
        repeat(discs.size + 1) {
            table.addCell(celulaPdf("Avaliados", fH, colspan = 2))
            table.addCell(celulaPdf("Positivas", fH, colspan = 2))
        }
        repeat(discs.size + 1) {
            listOf("M", "HM", "M", "HM").forEach { table.addCell(celulaPdf(it, fS)) }
        }
    }

    private fun adicionarLinhaResultadoPDF(table: PdfPTable, nome: String, discs: List<DisciplinaResultado>, bold: Boolean) {
        val estilo = if (bold) Font.BOLD else Font.NORMAL
        val f = Font(Font.FontFamily.HELVETICA, 7f, estilo, BaseColor.BLACK)
        val fundo = if (bold) CorPdfLinhaTotais else BaseColor.WHITE
        table.addCell(celulaPdf(nome, f, fundo = fundo))
        discs.forEach { d ->
            table.addCell(celulaPdf(d.avalM.toString(), f, fundo = fundo))
            table.addCell(celulaPdf(d.avalHM.toString(), f, fundo = fundo))
            table.addCell(celulaPdf(d.posM.toString(), f, fundo = fundo))
            table.addCell(celulaPdf(d.posHM.toString(), f, fundo = fundo))
        }
        val totalAvalM = discs.sumOf { it.avalM }
        val totalAvalHM = discs.sumOf { it.avalHM }
        val totalPosM = discs.sumOf { it.posM }
        val totalPosHM = discs.sumOf { it.posHM }
        table.addCell(celulaPdf(totalAvalM.toString(), f, fundo = fundo))
        table.addCell(celulaPdf(totalAvalHM.toString(), f, fundo = fundo))
        table.addCell(celulaPdf(totalPosM.toString(), f, fundo = fundo))
        table.addCell(celulaPdf(totalPosHM.toString(), f, fundo = fundo))
    }

    private fun celulaPdf(texto: String, font: Font, colspan: Int = 1, rowspan: Int = 1, fundo: BaseColor = BaseColor.WHITE) = PdfPCell(Phrase(texto, font)).apply {
        horizontalAlignment = Element.ALIGN_CENTER
        verticalAlignment = Element.ALIGN_MIDDLE
        this.colspan = colspan
        this.rowspan = rowspan
        setPadding(3f)
        backgroundColor = fundo
        borderWidth = 0.5f
        borderColor = BaseColor.BLACK
    }
}

class TrimestreState {
    val classe = mutableStateOf<ClasseData?>(null)
    val disciplinas = mutableStateOf<List<DisciplinaResultado>>(emptyList())
    val carregando = mutableStateOf(true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaTrimestreScreen(
    turmaNome: String,
    estados: Map<Int, TrimestreState>,
    regras: RegrasAvaliacaoTurma,
    onVoltar: () -> Unit,
    onExportarPdf: (Int) -> Unit,
    onSalvarRegras: (RegrasAvaliacaoTurma) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    var mostrarConfiguracoes by remember { mutableStateOf(false) }
    val colorText = MaterialTheme.colorScheme.onSurface

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = onVoltar) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = colorText)
                        }
                    },
                    actions = {
                        IconButton(onClick = { mostrarConfiguracoes = true }) {
                            Icon(Icons.Filled.Settings, contentDescription = "Configurar regras", tint = colorText)
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )

                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
                    Text("Mapas do trimestre", fontSize = 24.sp, fontWeight = FontWeight.Medium, color = colorText)
                    if (turmaNome.isNotBlank()) {
                        Text(turmaNome, fontSize = 14.sp, color = colorText.copy(alpha = 0.6f), modifier = Modifier.padding(top = 2.dp))
                    }
                }

                TabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.primary,
                    divider = {}
                ) {
                    trimestreTitulos.forEachIndexed { index, titulo ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index, animationSpec = tween(250)) } },
                            text = { Text(titulo, fontSize = 13.sp, color = colorText, fontWeight = if (pagerState.currentPage == index) FontWeight.SemiBold else FontWeight.Normal) }
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
            }
        },
        floatingActionButton = {
            val trimestreAtual = pagerState.currentPage + 1
            val estado = estados[trimestreAtual]
            val pronto = estado?.carregando?.value == false
            ExtendedFloatingActionButton(
                onClick = { if (pronto) onExportarPdf(trimestreAtual) },
                icon = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
                text = { Text("Exportar PDF") },
                containerColor = if (pronto) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (pronto) MaterialTheme.colorScheme.onPrimary else colorText.copy(alpha = 0.4f)
            )
        }
    ) { padding ->
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize().padding(padding)) { page ->
            TrimestreConteudo(estados[page + 1] ?: return@HorizontalPager)
        }
    }

    if (mostrarConfiguracoes) {
        DialogRegrasAvaliacao(regrasAtuais = regras, onDismiss = { mostrarConfiguracoes = false }, onSalvar = { novasRegras -> onSalvarRegras(novasRegras); mostrarConfiguracoes = false })
    }
}

private val trimestreTitulos = listOf("1º Trimestre", "2º Trimestre", "3º Trimestre")

@Composable
private fun TrimestreConteudo(estado: TrimestreState) {
    val carregando by estado.carregando
    val classe by estado.classe
    val disciplinas by estado.disciplinas
    val colorText = MaterialTheme.colorScheme.onSurface

    if (carregando) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(strokeWidth = 2.dp, color = colorText) }
        return
    }

    if (classe == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Sem dados para este trimestre", color = colorText.copy(alpha = 0.6f), fontSize = 14.sp) }
        return
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 4.dp)) {
        SecaoTitulo("Aproveitamento pedagógico")
        TabelaAproveitamento(classe!!)
        Spacer(Modifier.height(28.dp))
        SecaoTitulo("Resultado de avaliação")
        TabelaResultado(classe!!.nome, disciplinas)
        Spacer(Modifier.height(100.dp))
    }
}

@Composable
private fun SecaoTitulo(texto: String) {
    Text(texto, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
}

@Composable
private fun CelulaGrade(
    texto: String, largura: Int, altura: Int, negrito: Boolean = false,
    fundo: Color = Color.Transparent, corTexto: Color = MaterialTheme.colorScheme.onSurface,
    tamanhoFonte: Int = 12, maxLinhas: Int = 2
) {
    Box(
        modifier = Modifier.width(largura.dp).height(altura.dp).background(fundo).border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center
    ) {
        Text(texto, fontSize = tamanhoFonte.sp, fontWeight = if (negrito) FontWeight.SemiBold else FontWeight.Normal, color = corTexto, maxLines = maxLinhas, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = (tamanhoFonte + 1).sp, modifier = Modifier.padding(horizontal = 3.dp))
    }
}

private const val LARGURA_ROTULO = 92
private const val LARGURA_COL = 46
private const val ALTURA_HEADER_GRUPO = 32
private const val ALTURA_HEADER_SUB = 30
private const val ALTURA_DADOS = 42

@Composable
private fun TabelaAproveitamento(c: ClasseData) {
    val scrollState = rememberScrollState()
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer

    Column(modifier = Modifier.fillMaxWidth().horizontalScroll(scrollState).padding(horizontal = 20.dp)) {
        Column(modifier = Modifier.background(MaterialTheme.colorScheme.background).zIndex(2f)) {
            Row {
                CelulaGrade("Classe", LARGURA_ROTULO, ALTURA_HEADER_GRUPO + ALTURA_HEADER_SUB, true, primary, onPrimary, 11, 1)
                gruposAproveitamento().forEach { grupo ->
                    Column {
                        CelulaGrade(grupo.titulo, grupo.subColunas.size * LARGURA_COL, ALTURA_HEADER_GRUPO, true, primary, onPrimary, 10, 2)
                        Row { grupo.subColunas.forEach { sub -> CelulaGrade(sub, LARGURA_COL, ALTURA_HEADER_SUB, true, primaryContainer, onPrimaryContainer, 10, 1) } }
                    }
                }
            }
        }
        val valores = valoresAproveitamento(c)
        LinhaAproveitamentoGrade(c.nome, valores, false)
        LinhaAproveitamentoGrade("Totais", valores, true)
    }
}

private data class GrupoColunas(val titulo: String, val subColunas: List<String>)
private fun gruposAproveitamento() = listOf(
    GrupoColunas("Matrículas até 03/03", listOf("M", "HM")),
    GrupoColunas("Entradas depois de 03/03", listOf("M", "HM")),
    GrupoColunas("Total", listOf("M", "HM")),
    GrupoColunas("Saídas depois de 03/03", listOf("Des. M", "Des. HM", "Trf. M", "Trf. HM", "Out. M", "Out. HM", "Tot. M", "Tot. HM")),
    GrupoColunas("Avaliados", listOf("M", "HM")),
    GrupoColunas("Positivos", listOf("M", "HM")),
    GrupoColunas("% Rel. 03/03", listOf("M", "HM")),
    GrupoColunas("% Fim", listOf("M", "HM"))
)

private fun valoresAproveitamento(c: ClasseData) = listOf(
    c.matM, c.matHM, c.entM, c.entHM, c.totalM, c.totalHM,
    c.desM, c.desHM, c.transM, c.transHM, c.outrosM, c.outrosHM, c.totalSaidasM, c.totalSaidasHM,
    c.avalM, c.avalHM, c.posM, c.posHM
).map { it.toString() } + listOf("${c.percRelM}%", "${c.percRelHM}%", "${c.percFimM}%", "${c.percFimHM}%")

@Composable
private fun LinhaAproveitamentoGrade(nome: String, valores: List<String>, negrito: Boolean) {
    val fundo = if (negrito) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f) else Color.Transparent
    Row {
        CelulaGrade(nome, LARGURA_ROTULO, ALTURA_DADOS, negrito, fundo)
        valores.forEach { CelulaGrade(it, LARGURA_COL, ALTURA_DADOS, negrito, fundo) }
    }
}

@Composable
private fun TabelaResultado(turmaNome: String, disciplinas: List<DisciplinaResultado>) {
    if (disciplinas.isEmpty()) return
    val scrollState = rememberScrollState()
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer

    Column(modifier = Modifier.fillMaxWidth().horizontalScroll(scrollState).padding(horizontal = 20.dp)) {
        Column(modifier = Modifier.background(MaterialTheme.colorScheme.background).zIndex(2f)) {
            Row {
                CelulaGrade("Turma", 100, ALTURA_HEADER_GRUPO + ALTURA_HEADER_SUB, true, primary, onPrimary, 11, 1)
                disciplinas.forEach { d -> GrupoCabecalhoResultado(d.nome, primary, onPrimary, primaryContainer, onPrimaryContainer) }
                GrupoCabecalhoResultado("Geral", primary, onPrimary, primaryContainer, onPrimaryContainer)
            }
        }
        val totalAvalM = disciplinas.sumOf { it.avalM }; val totalAvalHM = disciplinas.sumOf { it.avalHM }
        val totalPosM = disciplinas.sumOf { it.posM }; val totalPosHM = disciplinas.sumOf { it.posHM }
        val valoresTexto = disciplinas.flatMap { listOf(it.avalM, it.avalHM, it.posM, it.posHM) }.map { it.toString() } + listOf(totalAvalM, totalAvalHM, totalPosM, totalPosHM).map { it.toString() }

        LinhaAproveitamentoGrade(turmaNome, valoresTexto, false)
        LinhaAproveitamentoGrade("Totais", valoresTexto, true)
    }
}

@Composable
private fun GrupoCabecalhoResultado(titulo: String, p: Color, op: Color, pc: Color, opc: Color) {
    Column {
        CelulaGrade(titulo, 4 * 46, ALTURA_HEADER_GRUPO, true, p, op, 10, 1)
        Row { listOf("Aval. M", "Aval. HM", "Pos. M", "Pos. HM").forEach { CelulaGrade(it, 46, ALTURA_HEADER_SUB, true, pc, opc, 10, 1) } }
    }
}

@Composable
private fun DialogRegrasAvaliacao(regrasAtuais: RegrasAvaliacaoTurma, onDismiss: () -> Unit, onSalvar: (RegrasAvaliacaoTurma) -> Unit) {
    var cAvaliado by remember { mutableStateOf(regrasAtuais.criterioAvaliado) }
    var nMin by remember { mutableStateOf(regrasAtuais.notaMinimaPositiva.toString()) }
    var cAprov by remember { mutableStateOf(regrasAtuais.criterioAprovacao) }
    var mMin by remember { mutableStateOf(regrasAtuais.mediaMinimaAprovacao.toString()) }
    var maxNeg by remember { mutableStateOf(regrasAtuais.maxDisciplinasNegativas.toString()) }
    val colorText = MaterialTheme.colorScheme.onSurface

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Regras de avaliação", color = colorText, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text("Quando o aluno está avaliado", fontSize = 13.sp, color = colorText, modifier = Modifier.padding(vertical = 8.dp))
                listOf(CriterioAvaliado.APENAS_AT to "Só com AT", CriterioAvaliado.QUALQUER_NOTA_LANCADA to "Qualquer nota").forEach { (v, l) ->
                    Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(cAvaliado == v, { cAvaliado = v }); Text(l, fontSize = 13.sp, color = colorText) }
                }
                OutlinedTextField(nMin, { nMin = it }, label = { Text("Nota mínima positiva") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton({ onSalvar(RegrasAvaliacaoTurma(cAvaliado, nMin.toFloatOrNull() ?: 7f, cAprov, mMin.toFloatOrNull() ?: 7f, maxNeg.toIntOrNull() ?: 0)) }) { Text("Guardar") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } }
    )
}
