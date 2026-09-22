package com.ap.pautaa.main.ui.alunos

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.firebase.auth.FirebaseAuth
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
import java.util.Date
import java.util.Locale

@Composable
fun rememberMapaTurmaState(
    turmaId: Long,
    alunoHelper: AlunoHelper,
    alunosIniciais: List<Aluno>
): MapaTurmaState {
    var alunos by remember { mutableStateOf(alunosIniciais) }
    var carregando by remember { mutableStateOf(alunosIniciais.isEmpty()) }

    LaunchedEffect(turmaId) {
        if (alunosIniciais.isEmpty()) {
            carregando = true
            alunos = withContext(Dispatchers.IO) { alunoHelper.getAlunosByDisciplina(turmaId) }
            carregando = false
        }
    }
    LaunchedEffect(alunosIniciais) {
        if (alunosIniciais.isNotEmpty()) alunos = alunosIniciais
    }

    val orfaos      = remember(alunos) { alunos.filter { it.ehOrfao } }
    val orfaosH     = remember(orfaos) { orfaos.filter { it.genero.equals("H", ignoreCase = true) }.sortedBy { it.numero } }
    val orfaosM     = remember(orfaos) { orfaos.filter { it.genero.equals("M", ignoreCase = true) }.sortedBy { it.numero } }
    val deficientes = remember(alunos) { alunos.filter { it.temDeficiencia } }

    return remember(alunos, carregando, orfaosH, orfaosM, deficientes) {
        MapaTurmaState(alunos, carregando, orfaosH, orfaosM, deficientes)
    }
}

data class MapaTurmaState(
    val alunos: List<Aluno>,
    val carregando: Boolean,
    val orfaosHomens: List<Aluno>,
    val orfaosMulheres: List<Aluno>,
    val deficientes: List<Aluno>
)

fun exportarMapaCompleto(
    context: Context,
    uri: Uri,
    nomeTurma: String,
    nomeClasse: String,
    estado: MapaTurmaState
) {
    val arquivoTemp = File.createTempFile("mapa_turma", ".pdf", context.cacheDir)
    mopaestatisco(
        context = context,
        arquivo = arquivoTemp,
        nomeTurma = nomeTurma,
        nomeClasse = nomeClasse,
        todosAlunos = estado.alunos,
        orfaosHomens = estado.orfaosHomens,
        orfaosMulheres = estado.orfaosMulheres,
        deficientes = estado.deficientes
    )
    context.contentResolver.openOutputStream(uri)?.use { out ->
        arquivoTemp.inputStream().use { it.copyTo(out) }
    }
    arquivoTemp.delete()
}

private val PdfBranco      = BaseColor.WHITE
private val PdfPreto       = BaseColor.BLACK
private val PdfBordaCinza  = BaseColor(200, 200, 200)
private val PdfFundoCinza  = BaseColor(245, 245, 245)
private val PdfCinzaEscuro = BaseColor(100, 100, 100)

private fun mopaestatisco(
    context: Context,
    arquivo: File,
    nomeTurma: String,
    nomeClasse: String,
    todosAlunos: List<Aluno>,
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>,
    deficientes: List<Aluno>
) {
    val margem2cm = 56.7f
    val documento = Document(PageSize.A4, margem2cm, margem2cm, margem2cm, margem2cm)
    FileOutputStream(arquivo).use { saida ->
        PdfWriter.getInstance(documento, saida)

        val fTitulo    = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, PdfPreto)
        val fSubtitulo = FontFactory.getFont(FontFactory.HELVETICA, 11f, PdfPreto)
        val fData      = FontFactory.getFont(FontFactory.HELVETICA, 9f, PdfCinzaEscuro)
        val fSecao     = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, PdfPreto)
        val fRodape    = FontFactory.getFont(FontFactory.HELVETICA, 7f, PdfCinzaEscuro)

        documento.addAuthor("Caderneta")
        documento.addCreator("Caderneta")
        documento.addTitle(context.getString(R.string.pdf_mapa_turma))
        documento.addSubject("Estatísticas, órfãos e deficientes da turma")
        documento.open()

        documento.add(Paragraph(context.getString(R.string.pdf_mapa_turma), fTitulo).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 3f
        })
        documento.add(Paragraph("$nomeClasse - $nomeTurma", fSubtitulo).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 3f
        })
        val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt")).format(Date())
        documento.add(Paragraph(context.getString(R.string.pdf_gerado_em_data, dataAtual), fData).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 10f
        })
        documento.add(Chunk(LineSeparator(0.5f, 100f, PdfPreto, Element.ALIGN_CENTER, -2f)))
        documento.add(Paragraph(" "))

        documento.add(Paragraph(context.getString(R.string.pdf_estatisticas), fSecao).apply { spacingAfter = 8f })
        adicionarTabelaEstatisticas(context, documento, todosAlunos)
        documento.add(Paragraph(" "))

        documento.add(Paragraph(context.getString(R.string.pdf_orfaos), fSecao).apply { spacingAfter = 8f })
        adicionarSecaoOrfaos(context, documento, orfaosHomens, orfaosMulheres, nomeClasse)
        documento.add(Paragraph(" "))

        documento.add(Paragraph(context.getString(R.string.pdf_deficiencia), fSecao).apply { spacingAfter = 8f })
        adicionarSecaoDeficientes(context, documento, deficientes)

        documento.add(Paragraph(" "))
        documento.add(Chunk(LineSeparator(0.5f, 100f, PdfPreto, Element.ALIGN_CENTER, -2f)))
        documento.add(Paragraph(context.getString(R.string.pdf_appauta_rodape), fRodape).apply {
            alignment = Element.ALIGN_CENTER; spacingBefore = 4f
        })

        documento.close()
    }
}

private fun celulaPdf(
    texto: String,
    fonte: Font,
    negrito: Boolean = false,
    alinhamento: Int = Element.ALIGN_CENTER,
    colspan: Int = 1,
    rowspan: Int = 1
): PdfPCell {
    val fonteFinal = if (negrito) FontFactory.getFont(FontFactory.HELVETICA_BOLD, fonte.size, PdfPreto) else fonte
    return PdfPCell(Phrase(texto, fonteFinal)).apply {
        backgroundColor = PdfBranco
        horizontalAlignment = alinhamento
        verticalAlignment = Element.ALIGN_MIDDLE
        borderColor = PdfPreto
        borderWidth = 0.5f
        setPadding(5f)
        if (colspan > 1) this.colspan = colspan
        if (rowspan > 1) this.rowspan = rowspan
    }
}

private fun adicionarTabelaEstatisticas(context: Context, documento: Document, alunos: List<Aluno>) {
    val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, PdfPreto)
    val fDado   = FontFactory.getFont(FontFactory.HELVETICA, 8f, PdfPreto)

    val idadesGenero = alunos.groupBy { it.idade }
        .mapValues { (_, lista) ->
            lista.count { it.genero.equals("H", ignoreCase = true) } to
                    lista.count { it.genero.equals("M", ignoreCase = true) }
        }
    val idades = idadesGenero.keys.sorted()

    if (idades.isEmpty()) {
        documento.add(Paragraph(context.getString(R.string.alunos_sem_dados_idade), fDado))
        return
    }

    val numIdades  = idades.size
    val numColunas = 1 + numIdades * 2 + 3

    val tabela = PdfPTable(numColunas).apply { widthPercentage = 100f }
    val larguras = FloatArray(numColunas)
    larguras[0] = 2.0f
    for (i in 1..(numIdades * 2)) larguras[i] = 0.85f
    larguras[numColunas - 3] = 1.1f
    larguras[numColunas - 2] = 1.1f
    larguras[numColunas - 1] = 1.2f
    tabela.setWidths(larguras)

    tabela.addCell(celulaPdf("CLASSE", fHeader, negrito = true, rowspan = 3))
    tabela.addCell(celulaPdf("IDADE DOS ALUNOS EM ANOS", fHeader, negrito = true, colspan = numIdades * 2))
    tabela.addCell(celulaPdf("TOTAL", fHeader, negrito = true, colspan = 3))

    for (idade in idades) {
        val rotulo = if (idade <= 9) "0$idade anos" else "$idade anos"
        tabela.addCell(celulaPdf(rotulo, fHeader, negrito = true, colspan = 2))
    }
    tabela.addCell(celulaPdf("H", fHeader, negrito = true))
    tabela.addCell(celulaPdf("M", fHeader, negrito = true))
    tabela.addCell(celulaPdf("HM", fHeader, negrito = true))

    for (i in idades.indices) {
        tabela.addCell(celulaPdf("H", fHeader, negrito = true))
        tabela.addCell(celulaPdf("M", fHeader, negrito = true))
    }
    repeat(3) { tabela.addCell(celulaPdf("", fHeader)) }

    tabela.addCell(celulaPdf("ALUNOS", fDado, negrito = true, rowspan = 2))
    var somaH = 0; var somaM = 0
    for (idade in idades) {
        val (h, m) = idadesGenero[idade] ?: (0 to 0)
        somaH += h; somaM += m
        tabela.addCell(celulaPdf(h.toString(), fDado))
        tabela.addCell(celulaPdf(m.toString(), fDado))
    }
    tabela.addCell(celulaPdf(somaH.toString(), fDado, negrito = true))
    tabela.addCell(celulaPdf(somaM.toString(), fDado, negrito = true))
    tabela.addCell(celulaPdf((somaH + somaM).toString(), fDado, negrito = true))

    for (idade in idades) {
        val (h, m) = idadesGenero[idade] ?: (0 to 0)
        tabela.addCell(celulaPdf((h + m).toString(), fDado, negrito = true, colspan = 2))
    }
    tabela.addCell(celulaPdf(alunos.size.toString(), fDado, negrito = true, colspan = 3))

    documento.add(tabela)
}

private fun celulaOrfaos(
    tabela: PdfPTable,
    texto: String,
    fonte: Font,
    fundo: BaseColor,
    alinhamento: Int = Element.ALIGN_CENTER,
    colspan: Int = 1
) {
    tabela.addCell(PdfPCell(Phrase(texto, fonte)).apply {
        this.colspan = colspan
        backgroundColor = fundo
        borderColor = PdfBordaCinza
        horizontalAlignment = alinhamento
        verticalAlignment = Element.ALIGN_MIDDLE
        setPadding(4f)
    })
}

private fun adicionarSecaoOrfaos(
    context: Context,
    documento: Document,
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>,
    nomeClasse: String
) {
    val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, PdfPreto)
    val fDado   = FontFactory.getFont(FontFactory.HELVETICA, 8f, PdfPreto)
    val fSecao  = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, PdfPreto)
    val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11f, PdfPreto)

    if (orfaosHomens.isEmpty() && orfaosMulheres.isEmpty()) {
        documento.add(Paragraph(context.getString(R.string.pdf_nenhum_orfao), fDado))
        return
    }

    documento.add(Paragraph("Resumo Estatístico", fSecao).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 8f
    })

    val tabelaResumo = PdfPTable(13).apply { widthPercentage = 100f; spacingAfter = 15f }

    celulaOrfaos(tabelaResumo, "Turma", fHeader, PdfFundoCinza, colspan = 1)
    celulaOrfaos(tabelaResumo, "Órfãos só de Pai", fHeader, PdfFundoCinza, colspan = 3)
    celulaOrfaos(tabelaResumo, "Órfãos só de Mãe", fHeader, PdfFundoCinza, colspan = 3)
    celulaOrfaos(tabelaResumo, "Órfãos de Ambos", fHeader, PdfFundoCinza, colspan = 3)
    celulaOrfaos(tabelaResumo, "Total", fHeader, PdfFundoCinza, colspan = 3)

    celulaOrfaos(tabelaResumo, "", fHeader, PdfFundoCinza)
    repeat(4) {
        celulaOrfaos(tabelaResumo, "H", fHeader, PdfFundoCinza)
        celulaOrfaos(tabelaResumo, "M", fHeader, PdfFundoCinza)
        celulaOrfaos(tabelaResumo, "HM", fHeader, PdfFundoCinza)
    }

    celulaOrfaos(tabelaResumo, nomeClasse, fDado, PdfBranco)

    val pai   = orfaosHomens.count { it.tipoOrfao == "Pai" }   to orfaosMulheres.count { it.tipoOrfao == "Pai" }
    val mae   = orfaosHomens.count { it.tipoOrfao == "Mãe" }   to orfaosMulheres.count { it.tipoOrfao == "Mãe" }
    val ambos = orfaosHomens.count { it.tipoOrfao == "Ambos" } to orfaosMulheres.count { it.tipoOrfao == "Ambos" }

    listOf(pai, mae, ambos).forEach { (h, m) ->
        celulaOrfaos(tabelaResumo, h.toString(), fDado, PdfBranco)
        celulaOrfaos(tabelaResumo, m.toString(), fDado, PdfBranco)
        celulaOrfaos(tabelaResumo, (h + m).toString(), fDado, PdfBranco)
    }

    val totalH = pai.first + mae.first + ambos.first
    val totalM = pai.second + mae.second + ambos.second
    celulaOrfaos(tabelaResumo, totalH.toString(), fDado, PdfBranco)
    celulaOrfaos(tabelaResumo, totalM.toString(), fDado, PdfBranco)
    celulaOrfaos(tabelaResumo, (totalH + totalM).toString(), fDado, PdfBranco)

    documento.add(tabelaResumo)

    if (orfaosHomens.isNotEmpty()) {
        documento.add(Paragraph(context.getString(R.string.pdf_orfaos_masculinos, orfaosHomens.size), fTitulo).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 6f
        })
        documento.add(tabelaOrfaosDetalhe(context, orfaosHomens, fHeader, fDado))
        documento.add(Paragraph(" "))
    }
    if (orfaosMulheres.isNotEmpty()) {
        documento.add(Paragraph(context.getString(R.string.pdf_orfaos_femininos, orfaosMulheres.size), fTitulo).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 6f
        })
        documento.add(tabelaOrfaosDetalhe(context, orfaosMulheres, fHeader, fDado))
    }
}

private fun tabelaOrfaosDetalhe(context: Context, alunos: List<Aluno>, fHeader: Font, fDado: Font): PdfPTable {
    val tabela = PdfPTable(4).apply {
        widthPercentage = 100f
        setWidths(floatArrayOf(0.1f, 0.5f, 0.15f, 0.25f))
        spacingAfter = 12f
    }
    listOf(
        context.getString(R.string.pdf_col_no),
        context.getString(R.string.pdf_col_nome),
        context.getString(R.string.pdf_col_idade),
        context.getString(R.string.alunos_tabela_tipo)
    ).forEach {
        celulaOrfaos(tabela, it, fHeader, PdfFundoCinza)
    }
    alunos.forEach { aluno ->
        celulaOrfaos(tabela, aluno.numero.toString(), fDado, PdfBranco)
        celulaOrfaos(tabela, aluno.nome, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
        celulaOrfaos(tabela, aluno.idade.toString(), fDado, PdfBranco)
        celulaOrfaos(tabela, aluno.tipoOrfao.ifEmpty { context.getString(R.string.pdf_nao_especificado) }, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
    }
    return tabela
}

private fun celulaDeficiencia(
    tabela: PdfPTable,
    texto: String,
    fonte: Font,
    fundo: BaseColor,
    alinhamento: Int = Element.ALIGN_CENTER,
    colspan: Int = 1,
    rowspan: Int = 1
) {
    tabela.addCell(PdfPCell(Phrase(texto, fonte)).apply {
        this.colspan = colspan
        this.rowspan = rowspan
        backgroundColor = fundo
        borderColor = PdfBordaCinza
        horizontalAlignment = alinhamento
        verticalAlignment = Element.ALIGN_MIDDLE
        setPadding(4f)
    })
}

private fun adicionarSecaoDeficientes(context: Context, documento: Document, deficientes: List<Aluno>) {
    val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, PdfPreto)
    val fDado   = FontFactory.getFont(FontFactory.HELVETICA, 8f, PdfPreto)
    val fBold   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, PdfPreto)
    val fSub    = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11f, PdfPreto)

    if (deficientes.isEmpty()) {
        documento.add(Paragraph(context.getString(R.string.pdf_nenhum_deficiente), fDado))
        return
    }

    documento.add(Paragraph("Quadro de Alunos", fSub).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 8f
    })

    val tabelaAlunos = PdfPTable(5).apply { widthPercentage = 100f }
    try { tabelaAlunos.setWidths(floatArrayOf(0.8f, 3f, 0.8f, 1.2f, 2f)) } catch (_: Exception) { }

    listOf(
        context.getString(R.string.pdf_col_no),
        context.getString(R.string.pdf_col_nome),
        context.getString(R.string.pdf_col_idade),
        context.getString(R.string.pdf_col_genero),
        context.getString(R.string.alunos_tabela_tipo)
    ).forEach {
        celulaDeficiencia(tabelaAlunos, it, fHeader, PdfFundoCinza)
    }
    deficientes.forEachIndexed { index, aluno ->
        celulaDeficiencia(tabelaAlunos, (index + 1).toString(), fDado, PdfBranco)
        celulaDeficiencia(tabelaAlunos, aluno.nome, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
        celulaDeficiencia(tabelaAlunos, aluno.idade.toString(), fDado, PdfBranco)
        celulaDeficiencia(
            tabelaAlunos,
            if (aluno.genero.equals("H", ignoreCase = true)) context.getString(R.string.pdf_homens) else context.getString(R.string.pdf_mulheres),
            fDado, PdfBranco
        )
        celulaDeficiencia(tabelaAlunos, aluno.tipoDeficiencia, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
    }
    documento.add(tabelaAlunos)

    documento.add(Paragraph(context.getString(R.string.pdf_total_fmt, deficientes.size), fDado).apply {
        alignment = Element.ALIGN_RIGHT; spacingBefore = 8f
    })
    documento.add(Paragraph(" "))

    documento.add(Paragraph("Número de Alunos por Tipo de Deficiência", fSub).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 8f
    })

    val tabelaTipos = PdfPTable(5).apply { widthPercentage = 100f }

    celulaDeficiencia(tabelaTipos, "Tipo de Deficiência", fHeader, PdfFundoCinza, rowspan = 2)
    celulaDeficiencia(tabelaTipos, "Classe", fHeader, PdfFundoCinza, colspan = 2)
    celulaDeficiencia(tabelaTipos, "Total", fHeader, PdfFundoCinza, colspan = 2)
    listOf("M", "HM", "M", "HM").forEach { celulaDeficiencia(tabelaTipos, it, fHeader, PdfFundoCinza) }

    val tiposPredefinidos = listOf(
        "Defic. Visual (Cegueira)", "Defic. Auditiva (Surdez)",
        "Defic. Físico-Motora", "Deficiências Intelectuais",
        "Transtornos de Fala", "Hiperatividade",
        "Autismo", "Mais do que uma Deficiência"
    )
    val tiposReais = deficientes.map { it.tipoDeficiencia }.distinct()
    val todosTipos = (tiposPredefinidos + tiposReais).distinct()

    todosTipos.forEach { tipo ->
        val feminino = deficientes.count { it.tipoDeficiencia == tipo && it.genero.equals("M", ignoreCase = true) }
        val total    = deficientes.count { it.tipoDeficiencia == tipo }
        if (total > 0 || tiposPredefinidos.contains(tipo)) {
            celulaDeficiencia(tabelaTipos, tipo, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
            celulaDeficiencia(tabelaTipos, feminino.toString(), fDado, PdfBranco)
            celulaDeficiencia(tabelaTipos, total.toString(), fDado, PdfBranco)
            celulaDeficiencia(tabelaTipos, feminino.toString(), fDado, PdfBranco)
            celulaDeficiencia(tabelaTipos, total.toString(), fDado, PdfBranco)
        }
    }

    val totalFeminino = deficientes.count { it.genero.equals("M", ignoreCase = true) }
    val totalGeral     = deficientes.size
    celulaDeficiencia(tabelaTipos, "TOTAL", fBold, PdfFundoCinza)
    listOf(totalFeminino, totalGeral, totalFeminino, totalGeral).forEach {
        celulaDeficiencia(tabelaTipos, it.toString(), fBold, PdfFundoCinza)
    }

    documento.add(tabelaTipos)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaTurmaConteudo(
    estado: MapaTurmaState,
    modifier: Modifier = Modifier,
    onAbrirPagamento: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var mostrarDialogoPro by remember { mutableStateOf(false) }

    val abasMapaTurma = listOf(
        stringResource(R.string.alunos_aba_estatisticas),
        stringResource(R.string.alunos_aba_orfaos),
        stringResource(R.string.alunos_aba_deficientes)
    )
    val pagerState = rememberPagerState(pageCount = { abasMapaTurma.size })

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = pagerState.currentPage) {
                abasMapaTurma.forEachIndexed { index, titulo ->
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = { coroutineScope.launch { pagerState.animateScrollToPage(index) } },
                        text = { Text(titulo) }
                    )
                }
            }

            if (estado.carregando) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    when (page) {
                        0 -> AbaEstatisticas(alunos = estado.alunos)
                        1 -> AbaOrfaos(orfaosHomens = estado.orfaosHomens, orfaosMulheres = estado.orfaosMulheres)
                        2 -> AbaDeficientes(alunos = estado.deficientes)
                    }
                }
            }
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
}

// Função auxiliar para envolver a exportação com verificação PRO (caso seja invocada externamente)
fun verificarProEExportarMapa(
    context: android.content.Context,
    onExportar: () -> Unit,
    onAbrirPagamento: () -> Unit
) {
    val user = FirebaseAuth.getInstance().currentUser
    if (user == null) {
        Toast.makeText(context, context.getString(R.string.erro_agente), Toast.LENGTH_SHORT).show()
    } else {
        ProStatusChecker.isPro(user.uid) { isPro ->
            if (isPro) {
                onExportar()
            } else {
                onAbrirPagamento()
            }
        }
    }
}

private val TAB_IDADE_ROW_H   = 36.dp
private val TAB_IDADE_LABEL_W = 90.dp
private val TAB_IDADE_COL_W   = 52.dp

@Composable
private fun AbaEstatisticas(
    alunos: List<Aluno>
) {
    val corTexto        = MaterialTheme.colorScheme.onSurface
    val fundoCabecalho1 = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    val fundoCabecalho2 = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
    val fundoCabecalho3 = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
    val fundoDados       = Color.Transparent

    val idadesGenero = remember(alunos) {
        alunos.groupBy { it.idade }
            .mapValues { (_, lista) ->
                lista.count { it.genero.equals("H", true) } to lista.count { it.genero.equals("M", true) }
            }
    }
    val idades = remember(idadesGenero) { idadesGenero.keys.sorted() }

    if (idades.isEmpty()) {
        EstadoVazioMapa(stringResource(R.string.alunos_sem_dados_idade))
        return
    }

    val vertScroll  = rememberScrollState()
    val horizScroll = rememberScrollState()
    val alturaBlocoDados = TAB_IDADE_ROW_H * 2
    val alturaCabecalho  = TAB_IDADE_ROW_H * 3

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .verticalScroll(vertScroll)
                .horizontalScroll(horizScroll)
        ) {
            Row {
                CelulaIdade(
                    texto = "CLASSE", largura = TAB_IDADE_LABEL_W, altura = alturaCabecalho,
                    bg = fundoCabecalho1, corTexto = corTexto, negrito = true
                )
                Column {
                    Row {
                        for (idade in idades) {
                            CelulaIdade(
                                texto = if (idade <= 9) "0$idade anos" else "$idade anos",
                                largura = TAB_IDADE_COL_W * 2, altura = TAB_IDADE_ROW_H,
                                bg = fundoCabecalho1, corTexto = corTexto, negrito = true
                            )
                        }
                    }
                    Row {
                        for (i in idades.indices) {
                            CelulaIdade(
                                texto = "H", largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                                bg = fundoCabecalho2, corTexto = corTexto, negrito = true
                            )
                            CelulaIdade(
                                texto = "M", largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                                bg = fundoCabecalho2, corTexto = corTexto, negrito = true
                            )
                        }
                    }
                    Row {
                        for (i in idades.indices) {
                            CelulaIdade(
                                texto = "HM", largura = TAB_IDADE_COL_W * 2, altura = TAB_IDADE_ROW_H,
                                bg = fundoCabecalho3, corTexto = corTexto, negrito = true
                            )
                        }
                    }
                }
            }

            Row {
                CelulaIdade(
                    texto = "ALUNOS", largura = TAB_IDADE_LABEL_W, altura = alturaBlocoDados,
                    bg = fundoDados, corTexto = corTexto, negrito = true
                )
                Column {
                    Row {
                        for (idade in idades) {
                            val (h, m) = idadesGenero[idade] ?: (0 to 0)
                            CelulaIdade(
                                texto = h.toString(), largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                                bg = fundoDados, corTexto = corTexto
                            )
                            CelulaIdade(
                                texto = m.toString(), largura = TAB_IDADE_COL_W, altura = TAB_IDADE_ROW_H,
                                bg = fundoDados, corTexto = corTexto
                            )
                        }
                    }
                    Row {
                        for (idade in idades) {
                            val (h, m) = idadesGenero[idade] ?: (0 to 0)
                            CelulaIdade(
                                texto = (h + m).toString(), largura = TAB_IDADE_COL_W * 2, altura = TAB_IDADE_ROW_H,
                                bg = fundoDados, corTexto = corTexto, negrito = true
                            )
                        }
                    }
                }
            }

            Row {
                CelulaIdade(
                    texto = stringResource(R.string.alunos_total_geral), largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
                    bg = fundoCabecalho1, corTexto = corTexto, negrito = true
                )
                CelulaIdade(
                    texto = alunos.size.toString(), largura = TAB_IDADE_COL_W * idades.size * 2, altura = TAB_IDADE_ROW_H,
                    bg = fundoCabecalho1, corTexto = corTexto, negrito = true
                )
            }
        }
    }
}

@Composable
private fun CelulaIdade(
    texto: String,
    largura: Dp,
    altura: Dp,
    bg: Color,
    corTexto: Color,
    negrito: Boolean = false
) {
    val corBorda = corTexto.copy(alpha = 0.15f)
    Box(
        modifier = Modifier
            .width(largura)
            .height(altura)
            .background(bg)
            .border(0.75.dp, corBorda),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = corTexto,
            fontSize = 11.sp,
            fontWeight = if (negrito) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun AbaOrfaos(orfaosHomens: List<Aluno>, orfaosMulheres: List<Aluno>) {
    if (orfaosHomens.isEmpty() && orfaosMulheres.isEmpty()) {
        EstadoVazioMapa(stringResource(R.string.alunos_sem_orfaos))
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (orfaosHomens.isNotEmpty()) {
            Text(stringResource(R.string.alunos_orfaos_masculinos, orfaosHomens.size), fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            TabelaAlunosSimples(orfaosHomens) { it.tipoOrfao.ifEmpty { stringResource(R.string.alunos_nao_especificado) } }
            Spacer(Modifier.height(16.dp))
        }
        if (orfaosMulheres.isNotEmpty()) {
            Text(stringResource(R.string.alunos_orfaos_femininos, orfaosMulheres.size), fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            TabelaAlunosSimples(orfaosMulheres) { it.tipoOrfao.ifEmpty { stringResource(R.string.alunos_nao_especificado) } }
        }
    }
}

@Composable
private fun AbaDeficientes(alunos: List<Aluno>) {
    if (alunos.isEmpty()) {
        EstadoVazioMapa(stringResource(R.string.alunos_sem_deficientes))
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.alunos_total_count, alunos.size), fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        TabelaAlunosSimples(alunos) { it.tipoDeficiencia.ifEmpty { stringResource(R.string.alunos_nao_especificado) } }
    }
}

@Composable
private fun TabelaAlunosSimples(alunos: List<Aluno>, observacao: @Composable (Aluno) -> String) {
    val corTexto = MaterialTheme.colorScheme.onSurface
    val fundoCabecalho = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    val fundoZebra = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)
    val corBorda = corTexto.copy(alpha = 0.15f)

    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .background(fundoCabecalho)
                .border(0.75.dp, corBorda)
        ) {
            Text(stringResource(R.string.alunos_tabela_no), Modifier.weight(0.15f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(stringResource(R.string.alunos_tabela_nome), Modifier.weight(0.45f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(stringResource(R.string.alunos_tabela_idade), Modifier.weight(0.15f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(stringResource(R.string.alunos_tabela_tipo), Modifier.weight(0.25f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
        alunos.forEachIndexed { index, aluno ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (index % 2 == 0) Color.Transparent else fundoZebra)
                    .border(0.75.dp, corBorda)
            ) {
                Text(aluno.numero.toString(), Modifier.weight(0.15f).padding(8.dp), color = corTexto, fontSize = 12.sp)
                Text(aluno.nome, Modifier.weight(0.45f).padding(8.dp), color = corTexto, fontSize = 12.sp)
                Text("${aluno.idade}", Modifier.weight(0.15f).padding(8.dp), color = corTexto, fontSize = 12.sp)
                Text(observacao(aluno), Modifier.weight(0.25f).padding(8.dp), color = corTexto, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun EstadoVazioMapa(mensagem: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(mensagem, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}