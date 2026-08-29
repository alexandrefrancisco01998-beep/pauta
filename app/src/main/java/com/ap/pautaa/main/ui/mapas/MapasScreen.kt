package com.ap.pautaa.main.ui.mapas

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.mapas.mapas.AproveitamentoPedagogico
import com.ap.pautaa.mapas.mapas.ClasseData
import com.ap.pautaa.mapas.mapas.CriterioAprovacao
import com.ap.pautaa.mapas.mapas.CriterioAvaliado
import com.ap.pautaa.mapas.mapas.DisciplinaResultado
import com.ap.pautaa.mapas.mapas.ApAd
import com.ap.pautaa.mapas.mapas.LinhaNivelCumprimento
import com.ap.pautaa.mapas.mapas.NivelCumprimento
import com.ap.pautaa.mapas.mapas.NivelCumprimentoRepository
import com.ap.pautaa.mapas.mapas.extrairClasseDoNomeDaTurma
import com.ap.pautaa.mapas.mapas.RegrasAvaliacaoRepository
import com.ap.pautaa.mapas.mapas.RegrasAvaliacaoTurma
import com.ap.pautaa.mapas.mapas.ResultadoAvaliacao
import com.ap.pautaa.repositorio.NotaRepository
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Tela "Mapas do trimestre" — 100% Compose, sem Activity/Fragment/XML próprios.
 * Chamada a partir do NavHost com o turmaId da rota. As cores vêm do MaterialTheme
 * herdado do AppTheme aplicado mais acima na árvore (App.kt) — esta tela não define
 * tema próprio, só consome MaterialTheme.colorScheme / typography.
 *
 * Usa `AppDatabase.getDatabase(context).turmaDao()` (com.ap.pautaa.AppDatabase),
 * confirmado no AppDatabase.kt real do projeto.
 */
@Composable
fun MapasScreen(
    turmaId: String? = null,
    trimestre: Int = 1,
    abrirRegras: Boolean = false,
    onRegrasAbertas: () -> Unit = {},
    onTopBarActionsChange: (MapasTopBarActions) -> Unit = {}
) {
    val context = LocalContext.current
    val turmaIdLong = turmaId?.toLongOrNull() ?: -1L
    val scope = rememberCoroutineScope()

    var turmaNome by remember(turmaIdLong) { mutableStateOf<String?>(null) }
    var turmaNaoEncontrada by remember(turmaIdLong) { mutableStateOf(false) }

    val estados = remember(turmaIdLong) {
        mapOf(1 to TrimestreState(), 2 to TrimestreState(), 3 to TrimestreState())
    }
    var regras by remember(turmaIdLong) { mutableStateOf(RegrasAvaliacaoTurma()) }
    var trimestreParaExportar by remember { mutableStateOf(1) }

    val criarPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { destino ->
            gerarPdf(
                context = context,
                trimestre = trimestreParaExportar,
                uri = destino,
                turmaNome = turmaNome.orEmpty(),
                estado = estados[trimestreParaExportar]
            )
        }
    }

    fun carregarDados(trimestre: Int, nomeTurma: String) {
        val estado = estados[trimestre] ?: return
        scope.launch(Dispatchers.IO) {
            val alunoHelper = AlunoHelper(context)
            val disciplinaHelper = DisciplinaHelper(context)
            val notaRepository = NotaRepository(context)

            val disciplinas = ResultadoAvaliacao.calcular(
                turmaIdLong, trimestre, alunoHelper, notaRepository, disciplinaHelper, regras
            )
            val classe = AproveitamentoPedagogico.calcular(
                turmaIdLong, trimestre, nomeTurma, alunoHelper, disciplinas, regras
            )
            val nomesDisciplinas = disciplinas.map { it.nome }
            val nivelCumprimento = NivelCumprimentoRepository.buscar(
                context, turmaIdLong, trimestre, nomesDisciplinas
            )

            withContext(Dispatchers.Main) {
                estado.classe.value = classe
                estado.disciplinas.value = disciplinas
                estado.nivelCumprimento.value = nivelCumprimento
                estado.carregando.value = false
            }
        }
    }

    /**
     * Chamada pela UI a cada edição de AP/AD numa célula (disciplina x classe).
     * Atualiza o estado em memória na hora (a UI responde já) e grava só essa
     * célula no SQLite local, por trimestre.
     */
    fun salvarCelulaNivelCumprimento(
        trimestre: Int,
        dados: NivelCumprimento,
        disciplina: String,
        classeIndex: Int,
        ap: Int,
        ad: Int
    ) {
        val estado = estados[trimestre] ?: return
        estado.nivelCumprimento.value = dados
        scope.launch(Dispatchers.IO) {
            NivelCumprimentoRepository.salvarCelula(
                context, turmaIdLong, trimestre, disciplina, classeIndex, ap, ad
            )
        }
    }

    // Carrega a turma (nome), depois as regras e os dados dos 3 trimestres.
    LaunchedEffect(turmaIdLong) {
        if (turmaIdLong <= 0L) {
            turmaNaoEncontrada = true
            return@LaunchedEffect
        }

        RegrasAvaliacaoRepository.configurarPersistenciaFirebase()
        RegrasAvaliacaoRepository.manterSincronizado(turmaIdLong)

        val turma = withContext(Dispatchers.IO) {
            runCatching {
                AppDatabase.getDatabase(context).turmaDao().getTurmaById(turmaIdLong)
            }.getOrNull()
        }

        if (turma == null) {
            turmaNaoEncontrada = true
            return@LaunchedEffect
        }
        turmaNome = turma.nome

        val local = withContext(Dispatchers.IO) {
            RegrasAvaliacaoRepository.buscarLocal(context, turmaIdLong)
        }
        regras = local
        for (t in 1..3) carregarDados(t, turma.nome)

        val sincronizadas = withContext(Dispatchers.IO) {
            RegrasAvaliacaoRepository.sincronizar(context, turmaIdLong)
        }
        regras = sincronizadas
        for (t in 1..3) carregarDados(t, turma.nome)
    }

    // Publica o nome da turma e o controlo de trimestre assim que a turma
    // carrega — é isso que a AppTopBar usa para montar o título e o dropdown
    // de trimestre, já que esta tela não desenha mais o próprio cabeçalho.
    LaunchedEffect(turmaNome, trimestre) {
        if (turmaNome != null) {
            onTopBarActionsChange(
                MapasTopBarActions(
                    ativo = true,
                    turmaNome = turmaNome.orEmpty(),
                    trimestreAtual = trimestre,
                    onTrimestreChange = {}, // ligado de fora via App.kt (rota já sabe o trimestre)
                    onAbrirRegras = {}
                )
            )
        }
    }
    DisposableEffect(Unit) {
        onDispose { onTopBarActionsChange(MapasTopBarActions(ativo = false)) }
    }

    when {
        turmaNaoEncontrada -> MapasEstadoVazio()
        turmaNome == null -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        }
        else -> {
            MapaConteudoComFab(
                estado = estados[trimestre] ?: TrimestreState(),
                trimestre = trimestre,
                turmaNome = turmaNome.orEmpty(),
                abrirRegras = abrirRegras,
                onRegrasAbertas = onRegrasAbertas,
                regras = regras,
                onExportarPdf = {
                    trimestreParaExportar = trimestre
                    val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    val nomeTrim = when (trimestre) { 1 -> "T1"; 2 -> "T2"; else -> "T3" }
                    criarPdfLauncher.launch(
                        "MapaCompleto_${turmaNome.orEmpty().replace(" ", "_")}_${nomeTrim}_$ts.pdf"
                    )
                },
                onSalvarRegras = { novasRegras ->
                    regras = novasRegras
                    scope.launch(Dispatchers.IO) {
                        RegrasAvaliacaoRepository.salvar(context, turmaIdLong, novasRegras)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "Regras guardadas.", Toast.LENGTH_SHORT).show()
                        }
                        val nome = turmaNome.orEmpty()
                        for (t in 1..3) carregarDados(t, nome)
                    }
                },
                onSalvarNivelCumprimento = { novoNivel, disciplina, classeIndex, ap, ad ->
                    salvarCelulaNivelCumprimento(trimestre, novoNivel, disciplina, classeIndex, ap, ad)
                }
            )
        }
    }
}

@Composable
private fun MapasEstadoVazio() {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                Icons.Filled.Map,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(8.dp)
            )
            Text("Mapas", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Selecione uma turma para ver os mapas pedagógicos.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ─── geração de PDF ─────────────────────────────────────────────────────────
private fun gerarPdf(
    context: android.content.Context,
    trimestre: Int,
    uri: Uri,
    turmaNome: String,
    estado: TrimestreState?
) {
    val c = estado?.classe?.value ?: return
    val discs = estado.disciplinas.value
    val nivel = estado.nivelCumprimento.value

    CoroutineScope(Dispatchers.IO).launch {
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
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

                if (nivel != null && nivel.linhas.isNotEmpty()) {
                    document.add(Paragraph("\n"))

                    Paragraph("NÍVEL DE CUMPRIMENTO DE PROGRAMAS DE ENSINO", fTitulo).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 4f
                        document.add(this)
                    }
                    Paragraph("Turma: $turmaNome   |   Ano Lectivo $anoAtual   |   $nomeTrimestre", fSub).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 10f
                        document.add(this)
                    }

                    val numCols3 = 1 + 7 * 3 // rótulo + (6 classes + Total) × (AP, AD, %)
                    val tbl3 = PdfPTable(numCols3).apply {
                        widthPercentage = 100f
                        val w = FloatArray(numCols3)
                        w[0] = 8f
                        for (i in 1 until numCols3) w[i] = 4f
                        setWidths(w)
                    }
                    adicionarCabecalhoNivelCumprimentoPDF(tbl3)
                    nivel.linhas.forEach { linha -> adicionarLinhaNivelCumprimentoPDF(tbl3, linha, false) }
                    adicionarLinhaTotalNivelCumprimentoPDF(tbl3, nivel)
                    document.add(tbl3)

                    Paragraph("AP - Aulas Planificadas;  AD - Aulas Dadas;  % - Percentagem Positiva.", fSub).apply {
                        spacingBefore = 6f
                        document.add(this)
                    }
                }

                document.close()
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "PDF gerado com sucesso.", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Erro: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}

private fun adicionarCabecalhoAproveitamentoPDF(table: PdfPTable) {
    val fH = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.BLACK)
    val fM = Font(Font.FontFamily.HELVETICA, 6.5f, Font.BOLD, BaseColor.BLACK)
    val fS = Font(Font.FontFamily.HELVETICA, 6f, Font.BOLD, BaseColor.BLACK)

    // ── Linha 1: grupos principais ──
    table.addCell(celulaPdf("CLASSE", fH, colspan = 1, rowspan = 3))
    table.addCell(celulaPdf("ALUNOS\nMATRICULADOS\nAté 03/03", fH, colspan = 2, rowspan = 2))
    table.addCell(celulaPdf("ENTRADAS\ndepois de 3/3", fH, colspan = 2, rowspan = 2))
    table.addCell(celulaPdf("TOTAL", fH, colspan = 2, rowspan = 2))
    table.addCell(celulaPdf("SAÍDAS depois de 03/03", fH, colspan = 10))
    table.addCell(celulaPdf("POSITIVOS", fH, colspan = 2, rowspan = 2))
    table.addCell(celulaPdf("PERCENTAGEM", fH, colspan = 4))

    // ── Linha 2: subgrupos nomeados (Saídas e Percentagem) ──
    table.addCell(celulaPdf("Desistentes", fM, colspan = 2))
    table.addCell(celulaPdf("Transferidos", fM, colspan = 2))
    table.addCell(celulaPdf("Outros casos", fM, colspan = 2))
    table.addCell(celulaPdf("Total", fM, colspan = 2))
    table.addCell(celulaPdf("Avaliados no fim", fM, colspan = 2))
    table.addCell(celulaPdf("Em Rel. 3/3", fM, colspan = 2))
    table.addCell(celulaPdf("Em Relec ao fim", fM, colspan = 2))

    // ── Linha 3: única linha corrida de M/HM por baixo de TODOS os grupos ──
    listOf(
        "M", "HM", "M", "HM", "M", "HM",
        "M", "HM", "M", "HM", "M", "HM", "M", "HM", "M", "HM",
        "M", "HM",
        "M", "HM", "M", "HM"
    ).forEach { table.addCell(celulaPdf(it, fS)) }
}

private fun adicionarLinhaAproveitamentoPDF(table: PdfPTable, c: ClasseData, bold: Boolean) {
    val estilo = if (bold) Font.BOLD else Font.NORMAL
    val f = Font(Font.FontFamily.HELVETICA, 7f, estilo, BaseColor.BLACK)
    table.addCell(celulaPdf(c.nome, f, alinhamento = Element.ALIGN_LEFT))
    listOf(
        c.matM, c.matHM, c.entM, c.entHM, c.totalM, c.totalHM,
        c.desM, c.desHM, c.transM, c.transHM, c.outrosM, c.outrosHM,
        c.totalSaidasM, c.totalSaidasHM, c.avalM, c.avalHM,
        c.posM, c.posHM
    ).forEach { table.addCell(celulaPdf(it.toString(), f)) }
    listOf(
        "${c.percRelM}%", "${c.percRelHM}%",
        "${c.percFimM}%", "${c.percFimHM}%"
    ).forEach { table.addCell(celulaPdf(it, f)) }
}

private fun adicionarCabecalhoResultadoPDF(table: PdfPTable, discs: List<DisciplinaResultado>) {
    val fH = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.BLACK)
    val fS = Font(Font.FontFamily.HELVETICA, 6f, Font.BOLD, BaseColor.BLACK)

    table.addCell(celulaPdf("TURMA", fH, rowspan = 3))
    discs.forEach { d -> table.addCell(celulaPdf(d.nome.uppercase(), fH, colspan = 4)) }
    table.addCell(celulaPdf("GERAL", fH, colspan = 4))

    repeat(discs.size + 1) {
        table.addCell(celulaPdf("Avaliados", fH, colspan = 2))
        table.addCell(celulaPdf("N° de Positivas", fH, colspan = 2))
    }
    repeat(discs.size + 1) {
        listOf("M", "HM", "M", "HM").forEach { table.addCell(celulaPdf(it, fS)) }
    }
}

private fun adicionarLinhaResultadoPDF(
    table: PdfPTable, nome: String,
    discs: List<DisciplinaResultado>, bold: Boolean
) {
    val estilo = if (bold) Font.BOLD else Font.NORMAL
    val f = Font(Font.FontFamily.HELVETICA, 7f, estilo, BaseColor.BLACK)
    table.addCell(celulaPdf(nome, f, alinhamento = Element.ALIGN_LEFT))
    discs.forEach { d ->
        table.addCell(celulaPdf(d.avalM.toString(), f))
        table.addCell(celulaPdf(d.avalHM.toString(), f))
        table.addCell(celulaPdf(d.posM.toString(), f))
        table.addCell(celulaPdf(d.posHM.toString(), f))
    }
    table.addCell(celulaPdf(discs.sumOf { it.avalM }.toString(), f))
    table.addCell(celulaPdf(discs.sumOf { it.avalHM }.toString(), f))
    table.addCell(celulaPdf(discs.sumOf { it.posM }.toString(), f))
    table.addCell(celulaPdf(discs.sumOf { it.posHM }.toString(), f))
}

// ── Tabela 3: Nível de Cumprimento de programas de Ensino ──────────────────

private fun adicionarCabecalhoNivelCumprimentoPDF(table: PdfPTable) {
    val fH = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.BLACK)
    val fS = Font(Font.FontFamily.HELVETICA, 6f, Font.BOLD, BaseColor.BLACK)

    table.addCell(celulaPdf("CLASSES", fH, colspan = 1, rowspan = 2))
    NOMES_CLASSES.forEach { nome -> table.addCell(celulaPdf(nome.uppercase(), fH, colspan = 3)) }
    table.addCell(celulaPdf("TOTAL", fH, colspan = 3))

    repeat(7) {
        listOf("AP", "AD", "%").forEach { sub -> table.addCell(celulaPdf(sub, fS)) }
    }
}

private fun adicionarLinhaNivelCumprimentoPDF(table: PdfPTable, linha: LinhaNivelCumprimento, bold: Boolean) {
    val estilo = if (bold) Font.BOLD else Font.NORMAL
    val f = Font(Font.FontFamily.HELVETICA, 7f, estilo, BaseColor.BLACK)
    table.addCell(celulaPdf(linha.disciplina, f, alinhamento = Element.ALIGN_LEFT))
    linha.porClasse.forEach { par ->
        table.addCell(celulaPdf(par.ap.toString(), f))
        table.addCell(celulaPdf(par.ad.toString(), f))
        table.addCell(celulaPdf("${par.percentual()}%", f))
    }
    table.addCell(celulaPdf(linha.totalAp().toString(), f))
    table.addCell(celulaPdf(linha.totalAd().toString(), f))
    table.addCell(celulaPdf("${linha.totalPercentual()}%", f))
}

private fun adicionarLinhaTotalNivelCumprimentoPDF(table: PdfPTable, nivel: NivelCumprimento) {
    val f = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.BLACK)
    table.addCell(celulaPdf("Total", f, alinhamento = Element.ALIGN_LEFT))
    for (classeIndex in 0 until 6) {
        table.addCell(celulaPdf(nivel.totalColunaAp(classeIndex).toString(), f))
        table.addCell(celulaPdf(nivel.totalColunaAd(classeIndex).toString(), f))
        table.addCell(celulaPdf("${nivel.totalColunaPercentual(classeIndex)}%", f))
    }
    table.addCell(celulaPdf(nivel.totalGeralAp().toString(), f))
    table.addCell(celulaPdf(nivel.totalGeralAd().toString(), f))
    table.addCell(celulaPdf("${nivel.totalGeralPercentual()}%", f))
}

private fun celulaPdf(
    texto: String,
    font: Font,
    colspan: Int = 1,
    rowspan: Int = 1,
    alinhamento: Int = Element.ALIGN_CENTER
) = PdfPCell(Phrase(texto, font)).apply {
    horizontalAlignment = alinhamento
    verticalAlignment = Element.ALIGN_MIDDLE
    this.colspan = colspan
    this.rowspan = rowspan
    setPadding(3f)
    backgroundColor = BaseColor.WHITE
    borderWidth = 0.5f
    borderColor = BaseColor.BLACK
}

/** Estado observável (por trimestre) usado pela UI Compose. */
private class TrimestreState {
    val classe = mutableStateOf<ClasseData?>(null)
    val disciplinas = mutableStateOf<List<DisciplinaResultado>>(emptyList())
    val nivelCumprimento = mutableStateOf<NivelCumprimento?>(null)
    val carregando = mutableStateOf(true)
}

/**
 * Publicado pelo MapasScreen para a AppTopBar montar o título
 * "Mapas · {trimestre} — {turma}" e o dropdown de troca de trimestre.
 * Segue o mesmo padrão de NotasTopBarActions/PautaTopBarActions.
 */
data class MapasTopBarActions(
    val ativo: Boolean = false,
    val turmaNome: String = "",
    val trimestreAtual: Int = 1,
    val onTrimestreChange: (Int) -> Unit = {},
    val onAbrirRegras: () -> Unit = {}
)

// ─────────────────────────────────────────────────────────────────────────────
// UI principal — cores vêm do MaterialTheme herdado do AppTheme (App.kt),
// respeitando dark mode e a cor de destaque escolhida no Perfil.
// ─────────────────────────────────────────────────────────────────────────────

private val trimestreTitulos = listOf("1º Trimestre", "2º Trimestre", "3º Trimestre")

/**
 * Conteúdo puro da tela de mapas: só as tabelas do trimestre atual + o FAB
 * de exportar PDF. Sem Scaffold, sem título, sem tabs — tudo isso agora
 * vive na AppTopBar (App.kt / TopBar.kt).
 */
/** (novoEstado, disciplina, classeIndex, ap, ad) da célula que acabou de ser editada. */
private typealias OnSalvarCelulaNivel = (NivelCumprimento, String, Int, Int, Int) -> Unit

@Composable
private fun MapaConteudoComFab(
    estado: TrimestreState,
    trimestre: Int,
    turmaNome: String,
    regras: RegrasAvaliacaoTurma,
    abrirRegras: Boolean,
    onRegrasAbertas: () -> Unit,
    onExportarPdf: () -> Unit,
    onSalvarRegras: (RegrasAvaliacaoTurma) -> Unit,
    onSalvarNivelCumprimento: OnSalvarCelulaNivel
) {
    var mostrarConfiguracoes by remember { mutableStateOf(false) }
    val corTexto = MaterialTheme.colorScheme.onSurface

    // A engrenagem que abre este dialog vive na AppTopBar. Quando ela é
    // tocada, o App.kt liga `abrirRegras = true`; aqui só reagimos.
    LaunchedEffect(abrirRegras) {
        if (abrirRegras) {
            mostrarConfiguracoes = true
            onRegrasAbertas()
        }
    }

    Box(Modifier.fillMaxSize()) {
        val pronto = !estado.carregando.value
        TrimestreConteudo(estado, turmaNome, onSalvarNivelCumprimento)

        ExtendedFloatingActionButton(
            onClick = { if (pronto) onExportarPdf() },
            icon = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
            text = { Text("Exportar PDF") },
            containerColor = if (pronto) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (pronto) MaterialTheme.colorScheme.onPrimary
            else corTexto.copy(alpha = 0.4f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }

    if (mostrarConfiguracoes) {
        DialogRegrasAvaliacao(
            regrasAtuais = regras,
            onDismiss = { mostrarConfiguracoes = false },
            onSalvar = { novasRegras ->
                onSalvarRegras(novasRegras)
                mostrarConfiguracoes = false
            }
        )
    }
}

@Composable
private fun TrimestreConteudo(
    estado: TrimestreState,
    turmaNome: String,
    onSalvarNivelCumprimento: OnSalvarCelulaNivel
) {
    val carregando by estado.carregando
    val classe by estado.classe
    val disciplinas by estado.disciplinas
    val nivelCumprimento by estado.nivelCumprimento
    val corTexto = MaterialTheme.colorScheme.onSurface

    if (carregando) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(strokeWidth = 2.dp, color = corTexto)
        }
        return
    }

    if (classe == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Sem dados para este trimestre", color = corTexto.copy(alpha = 0.6f), fontSize = 14.sp)
        }
        return
    }

    val classeIndexDaTurma = remember(turmaNome) { extrairClasseDoNomeDaTurma(turmaNome) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 4.dp)
    ) {
        SecaoTitulo("Aproveitamento pedagógico")
        TabelaAproveitamento(classe!!)

        Spacer(Modifier.height(28.dp))

        SecaoTitulo("Resultado de avaliação")
        TabelaResultado(classe!!.nome, disciplinas)

        Spacer(Modifier.height(28.dp))

        SecaoTitulo("Nível de cumprimento de programas")
        if (nivelCumprimento != null) {
            TabelaNivelCumprimento(
                dados = nivelCumprimento!!,
                classeEditavelIndex = classeIndexDaTurma,
                onCelulaChange = onSalvarNivelCumprimento
            )
        }

        Spacer(Modifier.height(100.dp))
    }
}

@Composable
private fun SecaoTitulo(texto: String) {
    Text(
        text = texto,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Grade profissional: bordas finas em todas as células
// ─────────────────────────────────────────────────────────────────────────────

/** Célula base com borda fina em todos os lados — usada em TODAS as células da grade. */
@Composable
private fun CelulaGrade(
    texto: String,
    largura: Int,
    altura: Int,
    negrito: Boolean = false,
    fundo: Color = Color.Transparent,
    tamanhoFonte: Int = 12,
    maxLinhas: Int = 2
) {
    val corTexto = MaterialTheme.colorScheme.onSurface
    val corBorda = corTexto.copy(alpha = 0.15f)
    Box(
        modifier = Modifier
            .width(largura.dp)
            .height(altura.dp)
            .background(fundo)
            .border(0.75.dp, corBorda),
        contentAlignment = Alignment.Center
    ) {
        Text(
            texto,
            fontSize = tamanhoFonte.sp,
            fontWeight = if (negrito) FontWeight.SemiBold else FontWeight.Normal,
            color = corTexto,
            maxLines = maxLinhas,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = (tamanhoFonte + 1).sp,
            modifier = Modifier.padding(horizontal = 3.dp)
        )
    }
}

// ── Tabela 1: Aproveitamento Pedagógico ─────────────────────────────────────

private const val LARGURA_ROTULO = 92
private const val LARGURA_COL = 46
private const val ALTURA_HEADER_GRUPO = 32
private const val ALTURA_HEADER_SUB = 30
private const val ALTURA_DADOS = 42

private data class SubGrupo(val titulo: String?, val colunas: List<String>)
private data class GrupoColunas(val titulo: String, val subGrupos: List<SubGrupo>) {
    val totalColunas: Int get() = subGrupos.sumOf { it.colunas.size }
}

private fun grupoSimples(titulo: String, colunas: List<String>) =
    GrupoColunas(titulo, listOf(SubGrupo(null, colunas)))

private fun gruposAproveitamento(): List<GrupoColunas> = listOf(
    grupoSimples("Alunos Matriculados Até 03/03", listOf("M", "HM")),
    grupoSimples("Entradas depois de 3/3", listOf("M", "HM")),
    grupoSimples("Total", listOf("M", "HM")),
    GrupoColunas(
        "Saídas depois de 03/03",
        listOf(
            SubGrupo("Desistentes", listOf("M", "HM")),
            SubGrupo("Transferidos", listOf("M", "HM")),
            SubGrupo("Outros casos", listOf("M", "HM")),
            SubGrupo("Total", listOf("M", "HM")),
            SubGrupo("Avaliados no fim", listOf("M", "HM"))
        )
    ),
    grupoSimples("Positivos", listOf("M", "HM")),
    GrupoColunas(
        "Percentagem",
        listOf(
            SubGrupo("Em Rel. 3/3", listOf("M", "HM")),
            SubGrupo("Em Relec ao fim", listOf("M", "HM"))
        )
    )
)

/** Cabeçalhos fixos — nunca mudam ao trocar de trimestre. */
private val GRUPOS_APROVEITAMENTO = gruposAproveitamento()

private fun valoresAproveitamento(c: ClasseData): List<String> = listOf(
    c.matM, c.matHM, c.entM, c.entHM, c.totalM, c.totalHM,
    c.desM, c.desHM, c.transM, c.transHM, c.outrosM, c.outrosHM, c.totalSaidasM, c.totalSaidasHM,
    c.avalM, c.avalHM, c.posM, c.posHM
).map { it.toString() } + listOf(
    "${c.percRelM}%", "${c.percRelHM}%",
    "${c.percFimM}%", "${c.percFimHM}%"
)

@Composable
private fun TabelaAproveitamento(c: ClasseData) {
    val valores = remember(c) { valoresAproveitamento(c) }
    val scrollState = rememberScrollState()
    val alturaTotalHeader = ALTURA_HEADER_GRUPO + ALTURA_HEADER_SUB + ALTURA_HEADER_SUB

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .zIndex(2f)
        ) {
            // "Classe" ocupa a altura total das 3 linhas do header.
            // Cada grupo (simples ou com subgrupo nomeado) desenha sempre 3 blocos da mesma altura,
            // para que a linha final de M/HM caia no mesmo "andar" em toda a tabela.
            CelulaGrade("Classe", largura = LARGURA_ROTULO, altura = alturaTotalHeader, negrito = true, tamanhoFonte = 11, maxLinhas = 1)

            GRUPOS_APROVEITAMENTO.forEach { grupo ->
                if (grupo.subGrupos.size == 1 && grupo.subGrupos[0].titulo == null) {
                    // Grupo simples: título, e logo abaixo M/HM já esticado para cobrir
                    // as duas linhas restantes (sem célula vazia no meio).
                    Column {
                        CelulaGrade(
                            texto = grupo.titulo,
                            largura = grupo.totalColunas * LARGURA_COL,
                            altura = ALTURA_HEADER_GRUPO,
                            negrito = true,
                            fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            tamanhoFonte = 10,
                            maxLinhas = 2
                        )
                        Row {
                            grupo.subGrupos[0].colunas.forEach { col ->
                                CelulaGrade(
                                    texto = col,
                                    largura = LARGURA_COL,
                                    altura = ALTURA_HEADER_SUB * 2,
                                    negrito = true,
                                    fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                                    tamanhoFonte = 10,
                                    maxLinhas = 1
                                )
                            }
                        }
                    }
                } else {
                    // Grupo com subgrupos nomeados (Saídas, Percentagem): título + subtítulo + M/HM, 3 linhas.
                    Column {
                        CelulaGrade(
                            texto = grupo.titulo,
                            largura = grupo.totalColunas * LARGURA_COL,
                            altura = ALTURA_HEADER_GRUPO,
                            negrito = true,
                            fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            tamanhoFonte = 10,
                            maxLinhas = 2
                        )
                        Row {
                            grupo.subGrupos.forEach { sub ->
                                CelulaGrade(
                                    texto = sub.titulo ?: "",
                                    largura = sub.colunas.size * LARGURA_COL,
                                    altura = ALTURA_HEADER_SUB,
                                    negrito = true,
                                    fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                    tamanhoFonte = 10,
                                    maxLinhas = 1
                                )
                            }
                        }
                        Row {
                            grupo.subGrupos.forEach { sub ->
                                sub.colunas.forEach { col ->
                                    CelulaGrade(
                                        texto = col,
                                        largura = LARGURA_COL,
                                        altura = ALTURA_HEADER_SUB,
                                        negrito = true,
                                        fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                                        tamanhoFonte = 10,
                                        maxLinhas = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        LinhaAproveitamentoGrade(c.nome, valores, negrito = false)
        LinhaAproveitamentoGrade("Totais", valores, negrito = true)
    }
}

@Composable
private fun LinhaAproveitamentoGrade(nome: String, valores: List<String>, negrito: Boolean) {
    val fundo = if (negrito) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f) else Color.Transparent
    Row {
        CelulaGrade(nome, largura = LARGURA_ROTULO, altura = ALTURA_DADOS, negrito = negrito, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
        valores.forEach { valor ->
            CelulaGrade(valor, largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = negrito, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
        }
    }
}

// ── Tabela 2: Resultado de Avaliação ────────────────────────────────────────

private const val LARGURA_ROTULO_TURMA = 100
private const val LARGURA_SUBCOL = 46

@Composable
private fun TabelaResultado(turmaNome: String, disciplinas: List<DisciplinaResultado>) {
    if (disciplinas.isEmpty()) {
        Text(
            "Sem disciplinas para mostrar",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        return
    }

    val totalAvalM = disciplinas.sumOf { it.avalM }
    val totalAvalHM = disciplinas.sumOf { it.avalHM }
    val totalPosM = disciplinas.sumOf { it.posM }
    val totalPosHM = disciplinas.sumOf { it.posHM }

    val scrollState = rememberScrollState()
    val alturaTotalHeaderResultado = ALTURA_HEADER_GRUPO + ALTURA_HEADER_SUB + ALTURA_HEADER_SUB

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .zIndex(2f)
        ) {
            CelulaGrade("Turma", largura = LARGURA_ROTULO_TURMA, altura = alturaTotalHeaderResultado, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
            disciplinas.forEach { d -> GrupoCabecalhoResultado(d.nome) }
            GrupoCabecalhoResultado("Geral")
        }

        val valoresLinha = disciplinas.flatMap { listOf(it.avalM, it.avalHM, it.posM, it.posHM) } +
                listOf(totalAvalM, totalAvalHM, totalPosM, totalPosHM)
        val valoresTexto = valoresLinha.map { it.toString() }

        LinhaResultadoGrade(turmaNome, valoresTexto, negrito = false)
        LinhaResultadoGrade("Totais", valoresTexto, negrito = true)
    }
}

@Composable
private fun GrupoCabecalhoResultado(titulo: String) {
    Column {
        // ── Linha 1: nome da disciplina (ou "Geral") ──
        CelulaGrade(
            texto = titulo,
            largura = 4 * LARGURA_SUBCOL,
            altura = ALTURA_HEADER_GRUPO,
            negrito = true,
            fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            tamanhoFonte = 10,
            maxLinhas = 1
        )
        // ── Linha 2: "Avaliados" / "N° de Positivas" ──
        Row {
            CelulaGrade(
                texto = "Avaliados",
                largura = 2 * LARGURA_SUBCOL,
                altura = ALTURA_HEADER_SUB,
                negrito = true,
                fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                tamanhoFonte = 10,
                maxLinhas = 1
            )
            CelulaGrade(
                texto = "N° de Positivas",
                largura = 2 * LARGURA_SUBCOL,
                altura = ALTURA_HEADER_SUB,
                negrito = true,
                fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                tamanhoFonte = 10,
                maxLinhas = 1
            )
        }
        // ── Linha 3: M / HM / M / HM ──
        Row {
            listOf("M", "HM", "M", "HM").forEach { sub ->
                CelulaGrade(
                    texto = sub,
                    largura = LARGURA_SUBCOL,
                    altura = ALTURA_HEADER_SUB,
                    negrito = true,
                    fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                    tamanhoFonte = 10,
                    maxLinhas = 1
                )
            }
        }
    }
}

@Composable
private fun LinhaResultadoGrade(nome: String, valores: List<String>, negrito: Boolean) {
    val fundo = if (negrito) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f) else Color.Transparent
    Row {
        CelulaGrade(nome, largura = LARGURA_ROTULO_TURMA, altura = ALTURA_DADOS, negrito = negrito, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
        valores.forEach { valor ->
            CelulaGrade(valor, largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = negrito, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
        }
    }
}

// ── Tabela 3: Nível de Cumprimento de programas de Ensino ──────────────────
// AP/AD são digitados manualmente pelo professor — só a coluna da classe da
// turma atual fica editável; as demais (outras classes) ficam somente leitura,
// já que esta tela só tem os dados desta turma (ver TrimestreState).

private const val LARGURA_ROTULO_DISCIPLINA = 110
private const val LARGURA_SUBCOL_NIVEL = 40
private val NOMES_CLASSES = listOf("1ª Classe", "2ª Classe", "3ª Classe", "4ª Classe", "5ª Classe", "6ª Classe")

@Composable
private fun TabelaNivelCumprimento(
    dados: NivelCumprimento,
    classeEditavelIndex: Int?,
    onCelulaChange: OnSalvarCelulaNivel
) {
    if (dados.linhas.isEmpty()) {
        Text(
            "Sem disciplinas para mostrar",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        return
    }

    val scrollState = rememberScrollState()
    val alturaTotalHeaderNivel = ALTURA_HEADER_GRUPO + ALTURA_HEADER_SUB

    fun editarCelula(linhaIndex: Int, classeIndex: Int, novoAp: Int? = null, novoAd: Int? = null) {
        val novasLinhas = dados.linhas.map { it.copy(porClasse = it.porClasse.toMutableList()) }.toMutableList()
        val linha = novasLinhas[linhaIndex]
        val atual = linha.porClasse[classeIndex]
        val novoPar = ApAd(ap = novoAp ?: atual.ap, ad = novoAd ?: atual.ad)
        linha.porClasse[classeIndex] = novoPar
        onCelulaChange(NivelCumprimento(novasLinhas), linha.disciplina, classeIndex, novoPar.ap, novoPar.ad)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        if (classeEditavelIndex == null) {
            Text(
                "Não foi possível identificar a classe desta turma pelo nome — todas as colunas ficaram editáveis.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(bottom = 6.dp, end = 8.dp)
            )
        }

        // ── Cabeçalho: "Classes" + 1ª..6ª Classe + Total, cada um com AP | AD | % ──
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .zIndex(2f)
        ) {
            CelulaGrade("Classes", largura = LARGURA_ROTULO_DISCIPLINA, altura = alturaTotalHeaderNivel, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
            NOMES_CLASSES.forEach { nomeClasse ->
                Column {
                    CelulaGrade(
                        texto = nomeClasse,
                        largura = 3 * LARGURA_SUBCOL_NIVEL,
                        altura = ALTURA_HEADER_GRUPO,
                        negrito = true,
                        fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        tamanhoFonte = 10,
                        maxLinhas = 1
                    )
                    Row {
                        listOf("AP", "AD", "%").forEach { sub ->
                            CelulaGrade(
                                texto = sub,
                                largura = LARGURA_SUBCOL_NIVEL,
                                altura = ALTURA_HEADER_SUB,
                                negrito = true,
                                fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                                tamanhoFonte = 10,
                                maxLinhas = 1
                            )
                        }
                    }
                }
            }
            Column {
                CelulaGrade(
                    texto = "Total",
                    largura = 3 * LARGURA_SUBCOL_NIVEL,
                    altura = ALTURA_HEADER_GRUPO,
                    negrito = true,
                    fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    tamanhoFonte = 10,
                    maxLinhas = 1
                )
                Row {
                    listOf("AP", "AD", "%").forEach { sub ->
                        CelulaGrade(
                            texto = sub,
                            largura = LARGURA_SUBCOL_NIVEL,
                            altura = ALTURA_HEADER_SUB,
                            negrito = true,
                            fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                            tamanhoFonte = 10,
                            maxLinhas = 1
                        )
                    }
                }
            }
        }

        // ── Uma linha por disciplina ──
        dados.linhas.forEachIndexed { linhaIndex, linha ->
            Row {
                CelulaGrade(linha.disciplina, largura = LARGURA_ROTULO_DISCIPLINA, altura = ALTURA_DADOS, negrito = false, tamanhoFonte = 12, maxLinhas = 2)
                linha.porClasse.forEachIndexed { classeIndex, par ->
                    val editavel = classeEditavelIndex == null || classeEditavelIndex == classeIndex
                    CelulaNumeroEditavel(par.ap, editavel) { novo -> editarCelula(linhaIndex, classeIndex, novoAp = novo) }
                    CelulaNumeroEditavel(par.ad, editavel) { novo -> editarCelula(linhaIndex, classeIndex, novoAd = novo) }
                    CelulaGrade("${par.percentual()}%", largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, tamanhoFonte = 11, maxLinhas = 1)
                }
                CelulaGrade(linha.totalAp().toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade(linha.totalAd().toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade("${linha.totalPercentual()}%", largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
            }
        }

        // ── Linha "Total" (soma de todas as disciplinas, só leitura) ──
        Row {
            CelulaGrade("Total", largura = LARGURA_ROTULO_DISCIPLINA, altura = ALTURA_DADOS, negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), tamanhoFonte = 12, maxLinhas = 1)
            for (classeIndex in 0 until 6) {
                val fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                CelulaGrade(dados.totalColunaAp(classeIndex).toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade(dados.totalColunaAd(classeIndex).toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade("${dados.totalColunaPercentual(classeIndex)}%", largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundo, tamanhoFonte = 11, maxLinhas = 1)
            }
            val fundoGeral = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            CelulaGrade(dados.totalGeralAp().toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundoGeral, tamanhoFonte = 12, maxLinhas = 1)
            CelulaGrade(dados.totalGeralAd().toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundoGeral, tamanhoFonte = 12, maxLinhas = 1)
            CelulaGrade("${dados.totalGeralPercentual()}%", largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundoGeral, tamanhoFonte = 11, maxLinhas = 1)
        }

        Text(
            "AP – Aulas Planificadas · AD – Aulas Dadas · % – Percentagem Positiva",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

/** Célula numérica da tabela de Nível de Cumprimento: campo editável (turma atual) ou só leitura. */
@Composable
private fun CelulaNumeroEditavel(valor: Int, editavel: Boolean, onValorChange: (Int) -> Unit) {
    val corTexto = MaterialTheme.colorScheme.onSurface
    val corBorda = corTexto.copy(alpha = 0.15f)

    if (!editavel) {
        CelulaGrade(valor.toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, tamanhoFonte = 12, maxLinhas = 1)
        return
    }

    var texto by remember(valor) { mutableStateOf(if (valor == 0) "" else valor.toString()) }

    BasicTextField(
        value = texto,
        onValueChange = { novo ->
            val filtrado = novo.filter { it.isDigit() }.take(3)
            texto = filtrado
            onValorChange(filtrado.toIntOrNull() ?: 0)
        },
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(
            fontSize = 12.sp,
            color = corTexto,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .width(LARGURA_SUBCOL_NIVEL.dp)
            .height(ALTURA_DADOS.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.06f))
            .border(0.75.dp, corBorda),
        decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                if (texto.isEmpty()) {
                    Text("0", fontSize = 12.sp, color = corTexto.copy(alpha = 0.3f))
                }
                innerTextField()
            }
        }
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Dialog de configuração de regras (por turma)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun DialogRegrasAvaliacao(
    regrasAtuais: RegrasAvaliacaoTurma,
    onDismiss: () -> Unit,
    onSalvar: (RegrasAvaliacaoTurma) -> Unit
) {
    var criterioAvaliado by remember { mutableStateOf(regrasAtuais.criterioAvaliado) }
    var notaMinimaPositiva by remember { mutableStateOf(regrasAtuais.notaMinimaPositiva.toString()) }
    var criterioAprovacao by remember { mutableStateOf(regrasAtuais.criterioAprovacao) }
    var mediaMinimaAprovacao by remember { mutableStateOf(regrasAtuais.mediaMinimaAprovacao.toString()) }
    var maxDisciplinasNegativas by remember { mutableStateOf(regrasAtuais.maxDisciplinasNegativas.toString()) }
    val corTexto = MaterialTheme.colorScheme.onSurface

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Regras de avaliação da turma",
                color = corTexto,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {

                RotuloSecao("Quando o aluno está avaliado")

                SeletorOpcao(
                    opcoes = listOf(
                        CriterioAvaliado.APENAS_AT to "Só com nota AT lançada",
                        CriterioAvaliado.QUALQUER_NOTA_LANCADA to "Qualquer nota lançada no trimestre"
                    ),
                    selecionado = criterioAvaliado,
                    onSelecionar = { criterioAvaliado = it }
                )

                Spacer(Modifier.height(16.dp))

                RotuloSecao("Nota mínima para positiva")

                CampoNumero(valor = notaMinimaPositiva, onValor = { notaMinimaPositiva = it })

                Spacer(Modifier.height(16.dp))

                RotuloSecao("Critério de aprovação")

                SeletorOpcao(
                    opcoes = listOf(
                        CriterioAprovacao.MEDIA_GERAL to "Média geral mínima",
                        CriterioAprovacao.MAX_DISCIPLINAS_NEGATIVAS to "Nº máximo de disciplinas negativas",
                        CriterioAprovacao.TODAS_POSITIVAS to "Todas as disciplinas positivas"
                    ),
                    selecionado = criterioAprovacao,
                    onSelecionar = { criterioAprovacao = it }
                )

                Spacer(Modifier.height(12.dp))

                when (criterioAprovacao) {
                    CriterioAprovacao.MEDIA_GERAL -> {
                        RotuloSecao("Média geral mínima")
                        CampoNumero(valor = mediaMinimaAprovacao, onValor = { mediaMinimaAprovacao = it })
                    }
                    CriterioAprovacao.MAX_DISCIPLINAS_NEGATIVAS -> {
                        RotuloSecao("Nº máximo de disciplinas negativas")
                        CampoNumero(valor = maxDisciplinasNegativas, onValor = { maxDisciplinasNegativas = it })
                    }
                    CriterioAprovacao.TODAS_POSITIVAS -> {
                        Text(
                            text = "Usa a nota mínima para positiva definida acima.",
                            color = corTexto.copy(alpha = 0.6f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val regras = RegrasAvaliacaoTurma(
                        criterioAvaliado = criterioAvaliado,
                        notaMinimaPositiva = notaMinimaPositiva.toFloatOrNull() ?: 7f,
                        criterioAprovacao = criterioAprovacao,
                        mediaMinimaAprovacao = mediaMinimaAprovacao.toFloatOrNull() ?: 7f,
                        maxDisciplinasNegativas = maxDisciplinasNegativas.toIntOrNull() ?: 0
                    )
                    onSalvar(regras)
                }
            ) {
                Text(text = "Guardar", color = corTexto, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancelar", color = corTexto.copy(alpha = 0.6f))
            }
        }
    )
}

@Composable
private fun RotuloSecao(texto: String) {
    Text(
        texto,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun <T> SeletorOpcao(
    opcoes: List<Pair<T, String>>,
    selecionado: T,
    onSelecionar: (T) -> Unit
) {
    Column {
        opcoes.forEach { (valor, rotulo) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
            ) {
                RadioButton(selected = selecionado == valor, onClick = { onSelecionar(valor) })
                Text(rotulo, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun CampoNumero(valor: String, onValor: (String) -> Unit) {
    val corTexto = MaterialTheme.colorScheme.onSurface
    OutlinedTextField(
        value = valor,
        onValueChange = { novo -> if (novo.all { it.isDigit() || it == '.' }) onValor(novo) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(color = corTexto, fontSize = 14.sp),
        modifier = Modifier.fillMaxWidth(0.5f)




    )
}
