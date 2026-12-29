package com.ap.pautaa.main.ui.mapas

import android.content.Context
import android.net.Uri
import android.widget.Toast

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.R
import com.ap.pautaa.mapas.mapas.*
import com.ap.pautaa.pro.ProStatusChecker
import com.ap.pautaa.repositorio.NotaRepository
import com.google.firebase.auth.FirebaseAuth
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Tela "Mapbas do trimestre" — 100% Compos
 */
@Composable
fun MapasScreen(
    turmaId: String? = null,
    trimestre: Int = 1,
    abrirRegras: Boolean = false,
    onRegrasAbertas: () -> Unit = {},
    onTopBarActionsChange: (MapasTopBarActions) -> Unit = {},
    onAbrirPagamento: () -> Unit = {}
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

    // Gerenciador de Debounce para gravação no SQLite
    var salvarDebounceJob by remember { mutableStateOf<Job?>(null) }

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

    suspend fun carregarTrimestreInternal(
        trimestreAlvo: Int,
        nomeTurma: String,
        regrasAtuais: RegrasAvaliacaoTurma
    ) {
        val estado = estados[trimestreAlvo] ?: return
        withContext(Dispatchers.IO) {
            val alunoHelper = AlunoHelper(context)
            val disciplinaHelper = DisciplinaHelper(context)
            val notaRepository = NotaRepository(context)

            val disciplinas = ResultadoAvaliacao.calcular(
                turmaIdLong, trimestreAlvo, alunoHelper, notaRepository, disciplinaHelper, regrasAtuais
            )
            val classe = AproveitamentoPedagogico.calcular(
                turmaIdLong, trimestreAlvo, nomeTurma, alunoHelper, disciplinas, regrasAtuais
            )
            val nomesDisciplinas = disciplinas.map { it.nome }
            val nivelCumprimento = NivelCumprimentoRepository.buscar(
                context, turmaIdLong, trimestreAlvo, nomesDisciplinas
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
     * Atualização otimizada:
     * Altera o estado local reativamente na hora e programa a escrita em banco após 500ms
     */
    fun salvarCelulaNivelCumprimento(
        trimestreAlvo: Int,
        dados: NivelCumprimento,
        disciplina: String,
        classeIndex: Int,
        ap: Int,
        ad: Int
    ) {
        val estado = estados[trimestreAlvo] ?: return
        estado.nivelCumprimento.value = dados

        salvarDebounceJob?.cancel()
        salvarDebounceJob = scope.launch(Dispatchers.IO) {
            delay(500)
            NivelCumprimentoRepository.salvarCelula(
                context, turmaIdLong, trimestreAlvo, disciplina, classeIndex, ap, ad
            )
        }
    }

    // Fluxo de Carregamento Inteligente
    LaunchedEffect(turmaIdLong, trimestre) {
        if (turmaIdLong <= 0L) {
            turmaNaoEncontrada = true
            return@LaunchedEffect
        }

        if (turmaNome == null) {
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

            regras = withContext(Dispatchers.IO) {
                RegrasAvaliacaoRepository.buscarLocal(context, turmaIdLong)
            }
        }

        val nome = turmaNome.orEmpty()

        // 1. Carrega imediatamente o trimestre visível na UI
        carregarTrimestreInternal(trimestre, nome, regras)

        // 2. Tenta obter regras sincronizadas e atualiza os trimestres em segundo plano
        scope.launch(Dispatchers.IO) {
            val sincronizadas = RegrasAvaliacaoRepository.sincronizar(context, turmaIdLong)
            withContext(Dispatchers.Main) { regras = sincronizadas }
            carregarTrimestreInternal(trimestre, nome, sincronizadas)

            for (t in 1..3) {
                if (t != trimestre) {
                    carregarTrimestreInternal(t, nome, sincronizadas)
                }
            }
        }
    }

    LaunchedEffect(turmaNome, trimestre) {
        if (turmaNome != null) {
            onTopBarActionsChange(
                MapasTopBarActions(
                    ativo = true,
                    turmaNome = turmaNome.orEmpty(),
                    trimestreAtual = trimestre,
                    onTrimestreChange = {},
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
                            Toast.makeText(context, context.getString(R.string.mapas_toast_regras_guardadas), Toast.LENGTH_SHORT).show()
                        }
                        val nome = turmaNome.orEmpty()
                        for (t in 1..3) carregarTrimestreInternal(t, nome, novasRegras)
                    }
                },
                onSalvarNivelCumprimento = { novoNivel, disciplina, classeIndex, ap, ad ->
                    salvarCelulaNivelCumprimento(trimestre, novoNivel, disciplina, classeIndex, ap, ad)
                },
                onAbrirPagamento = onAbrirPagamento
            )
        }
    }
}

@Composable
fun MapasEstadoVazio() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Filled.Map,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(8.dp)
            )
            Text(stringResource(R.string.mapas_titulo), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.mapas_vazio_instrucao),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ─── Geração de PDF ─────────────────────────────────────────────────────────
fun gerarPdf(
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
                val nomeTrimestre = context.getString(R.string.mapa_trimestre_ordinal, trimestre)
                val fTitulo = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, BaseColor.BLACK)
                val fSub = Font(Font.FontFamily.HELVETICA, 10f, Font.NORMAL, BaseColor.BLACK)

                Paragraph(context.getString(R.string.pdf_mapa_titulo_aproveitamento), fTitulo).apply {
                    alignment = Element.ALIGN_CENTER; spacingAfter = 4f
                    document.add(this)
                }
                Paragraph(context.getString(R.string.pdf_mapa_subtitulo, turmaNome, anoAtual, nomeTrimestre), fSub).apply {
                    alignment = Element.ALIGN_CENTER; spacingAfter = 10f
                    document.add(this)
                }

                val tbl1 = PdfPTable(23).apply {
                    widthPercentage = 100f
                    setWidths(
                        floatArrayOf(
                            8f,
                            3f, 3f, 3f, 3f, 3f, 3f,
                            3f, 3f, 3f, 3f, 3f, 3f, 3f, 3f,
                            3f, 3f, 3f, 3f,
                            4f, 4f, 4f, 4f
                        )
                    )
                }
                adicionarCabecalhoAproveitamentoPDF(context, tbl1)
                adicionarLinhaAproveitamentoPDF(tbl1, c, false)
                adicionarLinhaAproveitamentoPDF(tbl1, c.copy(nome = context.getString(R.string.pdf_totais_caps)), true)
                document.add(tbl1)

                document.add(Paragraph("\n"))

                Paragraph(context.getString(R.string.pdf_mapa_titulo_resultado), fTitulo).apply {
                    alignment = Element.ALIGN_CENTER; spacingAfter = 4f
                    document.add(this)
                }
                Paragraph(context.getString(R.string.pdf_mapa_subtitulo, turmaNome, anoAtual, nomeTrimestre), fSub).apply {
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
                adicionarCabecalhoResultadoPDF(context, tbl2, discs)
                adicionarLinhaResultadoPDF(tbl2, turmaNome, discs, false)
                adicionarLinhaResultadoPDF(tbl2, context.getString(R.string.pdf_totais_caps), discs, true)
                document.add(tbl2)

                if (nivel != null && nivel.linhas.isNotEmpty()) {
                    document.add(Paragraph("\n"))

                    Paragraph(context.getString(R.string.pdf_mapa_titulo_nivel), fTitulo).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 4f
                        document.add(this)
                    }
                    Paragraph(context.getString(R.string.pdf_mapa_subtitulo, turmaNome, anoAtual, nomeTrimestre), fSub).apply {
                        alignment = Element.ALIGN_CENTER; spacingAfter = 10f
                        document.add(this)
                    }

                    val classeIndexDaTurma = extrairClasseDoNomeDaTurma(turmaNome)
                    val numCols3 = 1 + 2 * 3
                    val tbl3 = PdfPTable(numCols3).apply {
                        widthPercentage = 100f
                        val w = FloatArray(numCols3)
                        w[0] = 8f
                        for (i in 1 until numCols3) w[i] = 4f
                        setWidths(w)
                    }
                    adicionarCabecalhoNivelCumprimentoPDF(context, tbl3, classeIndexDaTurma)
                    nivel.linhas.forEach { linha -> adicionarLinhaNivelCumprimentoPDF(tbl3, linha, classeIndexDaTurma, false) }
                    adicionarLinhaTotalNivelCumprimentoPDF(context, tbl3, nivel, classeIndexDaTurma)
                    document.add(tbl3)

                    Paragraph(context.getString(R.string.pdf_mapa_legenda_nivel), fSub).apply {
                        spacingBefore = 6f
                        document.add(this)
                    }
                }

                document.close()
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(context, context.getString(R.string.pdf_sucesso), Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, context.getString(R.string.pdf_erro_gerar, e.message ?: ""), Toast.LENGTH_LONG).show()
            }
        }
    }
}

fun adicionarCabecalhoAproveitamentoPDF(context: android.content.Context, table: PdfPTable) {
    val fH = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.BLACK)
    val fM = Font(Font.FontFamily.HELVETICA, 6.5f, Font.BOLD, BaseColor.BLACK)
    val fS = Font(Font.FontFamily.HELVETICA, 6f, Font.BOLD, BaseColor.BLACK)

    table.addCell(celulaPdf(context.getString(R.string.pdf_mapa_col_classe), fH, colspan = 1, rowspan = 3))
    table.addCell(celulaPdf(context.getString(R.string.pdf_mapa_col_matriculados), fH, colspan = 2, rowspan = 2))
    table.addCell(celulaPdf(context.getString(R.string.pdf_mapa_col_entradas), fH, colspan = 2, rowspan = 2))
    table.addCell(celulaPdf(context.getString(R.string.mapa_col_total).uppercase(), fH, colspan = 2, rowspan = 2))
    table.addCell(celulaPdf(context.getString(R.string.pdf_mapa_col_saidas), fH, colspan = 10))
    table.addCell(celulaPdf(context.getString(R.string.pdf_mapa_col_positivos), fH, colspan = 2, rowspan = 2))
    table.addCell(celulaPdf(context.getString(R.string.pdf_mapa_col_percentagem), fH, colspan = 4))

    table.addCell(celulaPdf(context.getString(R.string.mapa_sub_desistentes), fM, colspan = 2))
    table.addCell(celulaPdf(context.getString(R.string.mapa_sub_transferidos), fM, colspan = 2))
    table.addCell(celulaPdf(context.getString(R.string.mapas_sub_falecidos), fM, colspan = 2))
    table.addCell(celulaPdf(context.getString(R.string.mapa_col_total), fM, colspan = 2))
    table.addCell(celulaPdf(context.getString(R.string.mapa_sub_avaliados_fim), fM, colspan = 2))
    table.addCell(celulaPdf(context.getString(R.string.mapa_sub_perc_rel), fM, colspan = 2))
    table.addCell(celulaPdf(context.getString(R.string.mapa_sub_perc_fim), fM, colspan = 2))

    listOf(
        "M", "HM", "M", "HM", "M", "HM",
        "M", "HM", "M", "HM", "M", "HM", "M", "HM", "M", "HM",
        "M", "HM",
        "M", "HM", "M", "HM"
    ).forEach { table.addCell(celulaPdf(it, fS)) }
}

fun adicionarLinhaAproveitamentoPDF(table: PdfPTable, c: ClasseData, bold: Boolean) {
    val estilo = if (bold) Font.BOLD else Font.NORMAL
    val f = Font(Font.FontFamily.HELVETICA, 7f, estilo, BaseColor.BLACK)
    table.addCell(celulaPdf(c.nome, f, alinhamento = Element.ALIGN_LEFT))
    listOf(
        c.matM, c.matHM, c.entM, c.entHM, c.totalM, c.totalHM,
        c.desM, c.desHM, c.transM, c.transHM, c.falecidosM, c.falecidosHM,
        c.totalSaidasM, c.totalSaidasHM, c.avalM, c.avalHM,
        c.posM, c.posHM
    ).forEach { table.addCell(celulaPdf(it.toString(), f)) }
    listOf(
        "${c.percRelM}%", "${c.percRelHM}%",
        "${c.percFimM}%", "${c.percFimHM}%"
    ).forEach { table.addCell(celulaPdf(it, f)) }
}

fun adicionarCabecalhoResultadoPDF(context: android.content.Context, table: PdfPTable, discs: List<DisciplinaResultado>) {
    val fH = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.BLACK)
    val fS = Font(Font.FontFamily.HELVETICA, 6f, Font.BOLD, BaseColor.BLACK)

    table.addCell(celulaPdf(context.getString(R.string.pdf_mapa_col_turma), fH, rowspan = 3))
    discs.forEach { d -> table.addCell(celulaPdf(d.nome.uppercase(), fH, colspan = 4)) }
    table.addCell(celulaPdf(context.getString(R.string.pdf_mapa_col_geral), fH, colspan = 4))

    repeat(discs.size + 1) {
        table.addCell(celulaPdf(context.getString(R.string.mapa_sub_avaliados), fH, colspan = 2))
        table.addCell(celulaPdf(context.getString(R.string.mapa_sub_num_positivas), fH, colspan = 2))
    }
    repeat(discs.size + 1) {
        listOf("M", "HM", "M", "HM").forEach { table.addCell(celulaPdf(it, fS)) }
    }
}

fun adicionarLinhaResultadoPDF(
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

fun adicionarCabecalhoNivelCumprimentoPDF(context: Context, table: PdfPTable, classeIndex: Int?) {
    val fH = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.BLACK)
    val fS = Font(Font.FontFamily.HELVETICA, 6f, Font.BOLD, BaseColor.BLACK)

    val nomeClasse = classeIndex?.let { index ->
        String.format(context.getString(R.string.mapa_dialog_padrao_classe), index + 1)
    } ?: ""

    table.addCell(celulaPdf(context.getString(R.string.pdf_mapa_col_classes), fH, colspan = 1, rowspan = 2))
    table.addCell(celulaPdf(nomeClasse.uppercase(), fH, colspan = 3))
    table.addCell(celulaPdf(context.getString(R.string.pdf_mapa_col_total), fH, colspan = 3))

    repeat(2) {
        listOf("AP", "AD", "%").forEach { sub -> table.addCell(celulaPdf(sub, fS)) }
    }
}

fun adicionarLinhaNivelCumprimentoPDF(table: PdfPTable, linha: LinhaNivelCumprimento, classeIndex: Int?, bold: Boolean) {
    val estilo = if (bold) Font.BOLD else Font.NORMAL
    val f = Font(Font.FontFamily.HELVETICA, 7f, estilo, BaseColor.BLACK)
    table.addCell(celulaPdf(linha.disciplina, f, alinhamento = Element.ALIGN_LEFT))

    val ci = classeIndex ?: -1
    val par = if (ci < 0) linha.semClasseIdentificada else linha.porClasse.getOrElse(ci) { ApAd() }

    table.addCell(celulaPdf(par.ap.toString(), f))
    table.addCell(celulaPdf(par.ad.toString(), f))
    table.addCell(celulaPdf("${par.percentual()}%", f))

    table.addCell(celulaPdf(par.ap.toString(), f))
    table.addCell(celulaPdf(par.ad.toString(), f))
    table.addCell(celulaPdf("${par.percentual()}%", f))
}

fun adicionarLinhaTotalNivelCumprimentoPDF(context: Context, table: PdfPTable, nivel: NivelCumprimento, classeIndex: Int?) {
    val f = Font(Font.FontFamily.HELVETICA, 7f, Font.BOLD, BaseColor.BLACK)
    table.addCell(celulaPdf(context.getString(R.string.mapa_totais), f, alinhamento = Element.ALIGN_LEFT))

    val ci = classeIndex ?: -1
    val apCol = if (ci < 0) nivel.linhas.sumOf { it.semClasseIdentificada.ap } else nivel.totalColunaAp(ci)
    val adCol = if (ci < 0) nivel.linhas.sumOf { it.semClasseIdentificada.ad } else nivel.totalColunaAd(ci)
    val percCol = if (ci < 0) {
        val ap = apCol
        if (ap <= 0) "0.0" else {
            val valor = adCol * 100.0 / ap
            if (valor >= 99.95) "100" else String.format("%.1f", valor)
        }
    } else {
        nivel.totalColunaPercentual(ci)
    }

    table.addCell(celulaPdf(apCol.toString(), f))
    table.addCell(celulaPdf(adCol.toString(), f))
    table.addCell(celulaPdf("$percCol%", f))

    table.addCell(celulaPdf(apCol.toString(), f))
    table.addCell(celulaPdf(adCol.toString(), f))
    table.addCell(celulaPdf("$percCol%", f))
}

fun celulaPdf(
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

class TrimestreState {
    val classe = mutableStateOf<ClasseData?>(null)
    val disciplinas = mutableStateOf<List<DisciplinaResultado>>(emptyList())
    val nivelCumprimento = mutableStateOf<NivelCumprimento?>(null)
    val carregando = mutableStateOf(true)
}

data class MapasTopBarActions(
    val ativo: Boolean = false,
    val turmaNome: String = "",
    val trimestreAtual: Int = 1,
    val onTrimestreChange: (Int) -> Unit = {},
    val onAbrirRegras: () -> Unit = {}
)

typealias OnSalvarCelulaNivel = (NivelCumprimento, String, Int, Int, Int) -> Unit

@Composable
fun MapaConteudoComFab(
    estado: TrimestreState,
    trimestre: Int,
    turmaNome: String,
    regras: RegrasAvaliacaoTurma,
    abrirRegras: Boolean,
    onRegrasAbertas: () -> Unit,
    onExportarPdf: () -> Unit,
    onSalvarRegras: (RegrasAvaliacaoTurma) -> Unit,
    onSalvarNivelCumprimento: OnSalvarCelulaNivel,
    onAbrirPagamento: () -> Unit = {}
) {
    var mostrarConfiguracoes by remember { mutableStateOf(false) }
    var mostrarDialogoPro by remember { mutableStateOf(false) }
    val corTexto = MaterialTheme.colorScheme.onSurface
    val context = LocalContext.current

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
            onClick = {
                if (pronto) {
                    val user = FirebaseAuth.getInstance().currentUser
                    if (user == null) {
                        Toast.makeText(context, context.getString(R.string.erro_agente), Toast.LENGTH_SHORT).show()
                    } else {
                        ProStatusChecker.isPro(user.uid) { isPro ->
                            if (isPro) {
                                onExportarPdf()
                            } else {
                                mostrarDialogoPro = true
                            }
                        }
                    }
                }
            },
            icon = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
            text = { Text(stringResource(R.string.mapa_btn_exportar_pdf)) },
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

    if (mostrarDialogoPro) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoPro = false },
            icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(stringResource(R.string.dialogo_pro_titulo)) },
            text = { Text(stringResource(R.string.dialogo_pro_texto)) },
            confirmButton = {
                Button(onClick = {
                    mostrarDialogoPro = false
                    onAbrirPagamento()
                }) {
                    Text(stringResource(R.string.btn_obter_pro))
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoPro = false }) {
                    Text(stringResource(R.string.btn_cancelar))
                }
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
            Text(stringResource(R.string.mapas_vazio_trimestre), color = corTexto.copy(alpha = 0.6f), fontSize = 14.sp)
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
        SecaoTitulo(stringResource(R.string.mapa_secao_aproveitamento))
        TabelaAproveitamento(classe!!)

        Spacer(Modifier.height(28.dp))

        SecaoTitulo(stringResource(R.string.mapa_secao_resultado))
        TabelaResultado(classe!!.nome, disciplinas)

        Spacer(Modifier.height(28.dp))

        SecaoTitulo(stringResource(R.string.mapa_secao_nivel_cumprimento))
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
fun SecaoTitulo(texto: String) {
    Text(
        text = texto,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
    )
}

@Composable
fun CelulaGrade(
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

const val LARGURA_ROTULO = 92
const val LARGURA_COL = 46
const val ALTURA_HEADER_GRUPO = 32
const val ALTURA_HEADER_SUB = 30
const val ALTURA_DADOS = 42

data class SubGrupo(val titulo: String?, val colunas: List<String>)
data class GrupoColunas(val titulo: String, val subGrupos: List<SubGrupo>) {
    val totalColunas: Int get() = subGrupos.sumOf { it.colunas.size }
}

fun grupoSimples(titulo: String, colunas: List<String>) =
    GrupoColunas(titulo, listOf(SubGrupo(null, colunas)))

@Composable
fun gruposAproveitamento(): List<GrupoColunas> = listOf(
    grupoSimples(stringResource(R.string.mapas_grupo_matriculados), listOf("M", "HM")),
    grupoSimples(stringResource(R.string.mapas_grupo_entradas), listOf("M", "HM")),
    grupoSimples(stringResource(R.string.mapa_col_total), listOf("M", "HM")),
    GrupoColunas(
        stringResource(R.string.mapas_grupo_saidas),
        listOf(
            SubGrupo(stringResource(R.string.mapa_sub_desistentes), listOf("M", "HM")),
            SubGrupo(stringResource(R.string.mapa_sub_transferidos), listOf("M", "HM")),
            SubGrupo(stringResource(R.string.mapas_sub_falecidos), listOf("M", "HM")),
            SubGrupo(stringResource(R.string.mapa_col_total), listOf("M", "HM")),
            SubGrupo(stringResource(R.string.mapa_sub_avaliados_fim), listOf("M", "HM"))
        )
    ),
    grupoSimples(stringResource(R.string.mapa_col_positivos), listOf("M", "HM")),
    GrupoColunas(
        stringResource(R.string.mapa_col_percentagem),
        listOf(
            SubGrupo(stringResource(R.string.mapa_sub_perc_rel), listOf("M", "HM")),
            SubGrupo(stringResource(R.string.mapa_sub_perc_fim), listOf("M", "HM"))
        )
    )
)

fun valoresAproveitamento(c: ClasseData): List<String> = listOf(
    c.matM, c.matHM, c.entM, c.entHM, c.totalM, c.totalHM,
    c.desM, c.desHM, c.transM, c.transHM, c.falecidosM, c.falecidosHM, c.totalSaidasM, c.totalSaidasHM,
    c.avalM, c.avalHM, c.posM, c.posHM
).map { it.toString() } + listOf(
    "${c.percRelM}%", "${c.percRelHM}%",
    "${c.percFimM}%", "${c.percFimHM}%"
)

@Composable
fun TabelaAproveitamento(c: ClasseData) {
    val valores = remember(c) { valoresAproveitamento(c) }
    val gruposAprov = gruposAproveitamento()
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
            CelulaGrade(stringResource(R.string.mapa_col_classe), largura = LARGURA_ROTULO, altura = alturaTotalHeader, negrito = true, tamanhoFonte = 11, maxLinhas = 1)

            gruposAprov.forEach { grupo ->
                if (grupo.subGrupos.size == 1 && grupo.subGrupos[0].titulo == null) {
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
        LinhaAproveitamentoGrade(stringResource(R.string.mapa_totais), valores, negrito = true)
    }
}

@Composable
fun LinhaAproveitamentoGrade(nome: String, valores: List<String>, negrito: Boolean) {
    val fundo = if (negrito) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f) else Color.Transparent
    Row {
        CelulaGrade(nome, largura = LARGURA_ROTULO, altura = ALTURA_DADOS, negrito = negrito, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
        valores.forEach { valor ->
            CelulaGrade(valor, largura = LARGURA_COL, altura = ALTURA_DADOS, negrito = negrito, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
        }
    }
}

const val LARGURA_ROTULO_TURMA = 100
const val LARGURA_SUBCOL = 46

@Composable
fun TabelaResultado(turmaNome: String, disciplinas: List<DisciplinaResultado>) {
    if (disciplinas.isEmpty()) {
        Text(
            stringResource(R.string.mapas_sem_disciplinas),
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
            CelulaGrade(stringResource(R.string.mapa_col_turma), largura = LARGURA_ROTULO_TURMA, altura = alturaTotalHeaderResultado, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
            disciplinas.forEach { d -> GrupoCabecalhoResultado(d.nome) }
            GrupoCabecalhoResultado(stringResource(R.string.mapa_col_geral))
        }

        val valoresLinha = disciplinas.flatMap { listOf(it.avalM, it.avalHM, it.posM, it.posHM) } +
                listOf(totalAvalM, totalAvalHM, totalPosM, totalPosHM)
        val valoresTexto = valoresLinha.map { it.toString() }

        LinhaResultadoGrade(turmaNome, valoresTexto, negrito = false)
        LinhaResultadoGrade(stringResource(R.string.mapa_totais), valoresTexto, negrito = true)
    }
}

@Composable
fun GrupoCabecalhoResultado(titulo: String) {
    Column {
        CelulaGrade(
            texto = titulo,
            largura = 4 * LARGURA_SUBCOL,
            altura = ALTURA_HEADER_GRUPO,
            negrito = true,
            fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            tamanhoFonte = 10,
            maxLinhas = 1
        )
        Row {
            CelulaGrade(
                texto = stringResource(R.string.mapa_sub_avaliados),
                largura = 2 * LARGURA_SUBCOL,
                altura = ALTURA_HEADER_SUB,
                negrito = true,
                fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                tamanhoFonte = 10,
                maxLinhas = 1
            )
            CelulaGrade(
                texto = stringResource(R.string.mapa_sub_num_positivas),
                largura = 2 * LARGURA_SUBCOL,
                altura = ALTURA_HEADER_SUB,
                negrito = true,
                fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                tamanhoFonte = 10,
                maxLinhas = 1
            )
        }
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
fun LinhaResultadoGrade(nome: String, valores: List<String>, negrito: Boolean) {
    val fundo = if (negrito) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f) else Color.Transparent
    Row {
        CelulaGrade(nome, largura = LARGURA_ROTULO_TURMA, altura = ALTURA_DADOS, negrito = negrito, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
        valores.forEach { valor ->
            CelulaGrade(valor, largura = LARGURA_SUBCOL, altura = ALTURA_DADOS, negrito = negrito, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
        }
    }
}

const val LARGURA_ROTULO_DISCIPLINA = 110
const val LARGURA_SUBCOL_NIVEL = 40

@Composable
fun TabelaNivelCumprimento(
    dados: NivelCumprimento,
    classeEditavelIndex: Int?,
    onCelulaChange: OnSalvarCelulaNivel
) {
    if (dados.linhas.isEmpty()) {
        Text(
            stringResource(R.string.mapas_sem_disciplinas),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        return
    }

    val nomeClasse = classeEditavelIndex?.let { index ->
        stringResource(R.string.mapa_dialog_padrao_classe, index + 1)
    }

    val scrollState = rememberScrollState()
    val alturaTotalHeaderNivel = ALTURA_HEADER_GRUPO + ALTURA_HEADER_SUB

    fun editarCelula(linhaIndex: Int, classeIndex: Int, novoAp: Int? = null, novoAd: Int? = null) {
        val novasLinhas = dados.linhas.map { it.copy(porClasse = it.porClasse.toMutableList()) }.toMutableList()
        val linha = novasLinhas[linhaIndex]
        val atual = if (classeIndex < 0) linha.semClasseIdentificada else linha.porClasse[classeIndex]
        val novoPar = ApAd(ap = novoAp ?: atual.ap, ad = novoAd ?: atual.ad)
        if (classeIndex < 0) {
            novasLinhas[linhaIndex] = linha.copy(semClasseIdentificada = novoPar)
        } else {
            linha.porClasse[classeIndex] = novoPar
        }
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
                stringResource(R.string.mapas_aviso_classe_nao_identificada),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(bottom = 6.dp, end = 8.dp)
            )
        }

        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .zIndex(2f)
        ) {
            CelulaGrade(stringResource(R.string.pdf_mapa_col_classes), largura = LARGURA_ROTULO_DISCIPLINA, altura = alturaTotalHeaderNivel, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
            if (nomeClasse != null) {
                val nome = nomeClasse
                Column {
                    CelulaGrade(
                        texto = nome,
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
            } else {
                Column {
                    CelulaGrade("", largura = 3 * LARGURA_SUBCOL_NIVEL, altura = ALTURA_HEADER_GRUPO, negrito = true)
                    Row {
                        listOf("AP", "AD", "%").forEach { sub ->
                            CelulaGrade(sub, largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_HEADER_SUB, negrito = true, tamanhoFonte = 10)
                        }
                    }
                }
            }
            Column {
                CelulaGrade(
                    texto = stringResource(R.string.mapa_col_total),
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

        dados.linhas.forEachIndexed { linhaIndex, linha ->
            Row {
                CelulaGrade(linha.disciplina, largura = LARGURA_ROTULO_DISCIPLINA, altura = ALTURA_DADOS, negrito = false, tamanhoFonte = 12, maxLinhas = 2)
                val classeIndex = classeEditavelIndex ?: -1
                val parVisivel = if (classeIndex < 0) linha.semClasseIdentificada else linha.porClasse[classeIndex]
                CelulaNumeroEditavel(parVisivel.ap, true) { novo -> editarCelula(linhaIndex, classeIndex, novoAp = novo) }
                CelulaNumeroEditavel(parVisivel.ad, true) { novo -> editarCelula(linhaIndex, classeIndex, novoAd = novo) }
                CelulaGrade("${parVisivel.percentual()}%", largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, tamanhoFonte = 11, maxLinhas = 1)
                val parTotal = parVisivel
                CelulaGrade(parTotal?.ap?.toString().orEmpty(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade(parTotal?.ad?.toString().orEmpty(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade(parTotal?.let { "${it.percentual()}%" }.orEmpty(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, tamanhoFonte = 11, maxLinhas = 1)
            }
        }

        Row {
            CelulaGrade(stringResource(R.string.mapa_totais), largura = LARGURA_ROTULO_DISCIPLINA, altura = ALTURA_DADOS, negrito = true, fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), tamanhoFonte = 12, maxLinhas = 1)
            classeEditavelIndex?.let { classeIndex ->
                val fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                CelulaGrade(dados.totalColunaAp(classeIndex).toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade(dados.totalColunaAd(classeIndex).toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade("${dados.totalColunaPercentual(classeIndex)}%", largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundo, tamanhoFonte = 11, maxLinhas = 1)
            } ?: run {
                val apSemClasse = dados.linhas.sumOf { it.semClasseIdentificada.ap }
                val adSemClasse = dados.linhas.sumOf { it.semClasseIdentificada.ad }
                val percentualSemClasse = if (apSemClasse <= 0) "0.0" else {
                    val valor = adSemClasse * 100.0 / apSemClasse
                    if (valor >= 99.95) "100" else String.format("%.1f", valor)
                }
                val fundo = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                CelulaGrade(apSemClasse.toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade(adSemClasse.toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundo, tamanhoFonte = 12, maxLinhas = 1)
                CelulaGrade("${percentualSemClasse}%", largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundo, tamanhoFonte = 11, maxLinhas = 1)
            }
            val fundoGeral = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            val apGeral = classeEditavelIndex?.let { dados.totalColunaAp(it) }
                ?: dados.linhas.sumOf { it.semClasseIdentificada.ap }
            val adGeral = classeEditavelIndex?.let { dados.totalColunaAd(it) }
                ?: dados.linhas.sumOf { it.semClasseIdentificada.ad }
            val percentualGeral = if (apGeral <= 0) "0.0" else {
                val valor = adGeral * 100.0 / apGeral
                if (valor >= 99.95) "100" else String.format("%.1f", valor)
            }
            CelulaGrade(apGeral.toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundoGeral, tamanhoFonte = 12, maxLinhas = 1)
            CelulaGrade(adGeral.toString(), largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundoGeral, tamanhoFonte = 12, maxLinhas = 1)
            CelulaGrade("${percentualGeral}%", largura = LARGURA_SUBCOL_NIVEL, altura = ALTURA_DADOS, negrito = true, fundo = fundoGeral, tamanhoFonte = 11, maxLinhas = 1)
        }

        Text(
            stringResource(R.string.mapa_legenda_nivel),
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
fun CelulaNumeroEditavel(valor: Int, editavel: Boolean, onValorChange: (Int) -> Unit) {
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

@Composable
fun DialogRegrasAvaliacao(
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
                text = stringResource(R.string.regras_dialog_titulo),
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
                RotuloSecao(stringResource(R.string.regras_secao_quando_avaliado))

                SeletorOpcao(
                    opcoes = listOf(
                        CriterioAvaliado.APENAS_AT to stringResource(R.string.regras_opcao_so_at),
                        CriterioAvaliado.QUALQUER_NOTA_LANCADA to stringResource(R.string.regras_opcao_qualquer_nota)
                    ),
                    selecionado = criterioAvaliado,
                    onSelecionar = { criterioAvaliado = it }
                )

                Spacer(Modifier.height(16.dp))

                RotuloSecao(stringResource(R.string.regras_secao_nota_minima_positiva))

                CampoNumero(valor = notaMinimaPositiva, onValor = { notaMinimaPositiva = it })

                Spacer(Modifier.height(16.dp))

                RotuloSecao(stringResource(R.string.regras_secao_criterio_aprovacao))

                SeletorOpcao(
                    opcoes = listOf(
                        CriterioAprovacao.MEDIA_GERAL to stringResource(R.string.regras_opcao_media_geral),
                        CriterioAprovacao.MAX_DISCIPLINAS_NEGATIVAS to stringResource(R.string.regras_opcao_max_negativas),
                        CriterioAprovacao.TODAS_POSITIVAS to stringResource(R.string.regras_opcao_todas_positivas)
                    ),
                    selecionado = criterioAprovacao,
                    onSelecionar = { criterioAprovacao = it }
                )

                Spacer(Modifier.height(12.dp))

                when (criterioAprovacao) {
                    CriterioAprovacao.MEDIA_GERAL -> {
                        RotuloSecao(stringResource(R.string.regras_secao_media_geral_minima))
                        CampoNumero(valor = mediaMinimaAprovacao, onValor = { mediaMinimaAprovacao = it })
                    }
                    CriterioAprovacao.MAX_DISCIPLINAS_NEGATIVAS -> {
                        RotuloSecao(stringResource(R.string.regras_secao_max_negativas))
                        CampoNumero(valor = maxDisciplinasNegativas, onValor = { maxDisciplinasNegativas = it })
                    }
                    CriterioAprovacao.TODAS_POSITIVAS -> {
                        Text(
                            text = stringResource(R.string.regras_explicacao_todas_positivas),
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
                Text(text = stringResource(R.string.guardar), color = corTexto, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancelar), color = corTexto.copy(alpha = 0.6f))
            }
        }
    )
}

@Composable
fun RotuloSecao(texto: String) {
    Text(
        texto,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
fun <T> SeletorOpcao(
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
fun CampoNumero(valor: String, onValor: (String) -> Unit) {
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
