package com.ap.pautaa.main.ui.alunos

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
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
 *  MAPA DA TURMA — Estatísticas | Órfãos | Deficientes
 *  Substitui as antigas TotalsFragment/OrfaosFragment/DeficienciaFragment.
 *  É conteúdo puro (sem Scaffold/TopBar/FAB próprios) — desenhado dentro
 *  do mesmo container/Scaffold de AlunosScreen quando a pílula "Idade"
 *  está selecionada, para que o cabeçalho (busca + pílulas) permaneça
 *  fixo e nenhuma navegação para outra tela aconteça.
 *
 *  O PDF ("Baixar Mapa Completo") é ÚNICO: junta as três seções num só
 *  arquivo, em vez de gerar um PDF por aba como faziam os fragments
 *  antigos. Cada seção reproduz FIELMENTE a tabela que o fragment
 *  correspondente já gerava (mesmas colunas, mesmos cálculos, mesma
 *  paleta discreta em preto/branco/cinza — sem cor berrante).
 * ════════════════════════════════════════════════════════════════════════ */

private val abasMapaTurma = listOf("Estatísticas", "Órfãos", "Deficientes")

/**
 * Estado do Mapa da Turma, elevado para AlunosScreen poder controlar o
 * FAB "Baixar Mapa Completo" a partir de fora (o FAB fica no Scaffold de
 * AlunosScreen, não aqui, já que o container/cabeçalho é o mesmo).
 */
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

/** Gera e salva o PDF único do mapa completo — chamado pelo FAB em AlunosScreen. */
fun exportarMapaCompleto(
    context: android.content.Context,
    uri: Uri,
    nomeTurma: String,
    nomeClasse: String,
    estado: MapaTurmaState
) {
    val arquivoTemp = File.createTempFile("mapa_turma", ".pdf", context.cacheDir)
    mopaestatisco(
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

/* ════════════════════════════════════════════════════════════════════════
 *  PDF — MAPA COMPLETO DA TURMA (documento único, A4, retrato)
 *
 *  Cada seção usa exatamente a paleta que o fragment original já usava:
 *   • Estatísticas  → fundo branco, bordas pretas finas   (igual TotalsFragment)
 *   • Órfãos        → fundo branco, cabeçalho cinza-claro, bordas cinza  (igual OrfaosFragment)
 *   • Deficientes   → fundo branco, cabeçalho cinza-claro, bordas cinza  (igual DeficienciaFragment)
 *  Nenhuma cor viva é usada — tudo em preto/branco/cinza, como no original.
 * ════════════════════════════════════════════════════════════════════════ */

private val PdfBranco      = BaseColor.WHITE
private val PdfPreto       = BaseColor.BLACK
private val PdfBordaCinza  = BaseColor(200, 200, 200)
private val PdfFundoCinza  = BaseColor(245, 245, 245)
private val PdfCinzaEscuro = BaseColor(100, 100, 100)

private fun mopaestatisco(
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
        documento.addTitle("Mapa da Turma")
        documento.addSubject("Estatísticas, órfãos e deficientes da turma")
        documento.open()

        // ── Cabeçalho ─────────────────────────────────────────────────
        documento.add(Paragraph("Mapa da Turma", fTitulo).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 3f
        })
        documento.add(Paragraph("$nomeClasse - $nomeTurma", fSubtitulo).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 3f
        })
        val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt")).format(java.util.Date())
        documento.add(Paragraph("Gerado em $dataAtual", fData).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 10f
        })
        documento.add(Chunk(LineSeparator(0.5f, 100f, PdfPreto, Element.ALIGN_CENTER, -2f)))
        documento.add(Paragraph(" "))

        // ── Seção 1: Estatísticas (igual TotalsFragment) ───────────────
        documento.add(Paragraph("Estatísticas", fSecao).apply { spacingAfter = 8f })
        adicionarTabelaEstatisticas(documento, todosAlunos)
        documento.add(Paragraph(" "))

        // ── Seção 2: Órfãos (igual OrfaosFragment) ──────────────────────
        documento.add(Paragraph("Órfãos", fSecao).apply { spacingAfter = 8f })
        adicionarSecaoOrfaos(documento, orfaosHomens, orfaosMulheres, nomeClasse)
        documento.add(Paragraph(" "))

        // ── Seção 3: Deficientes (igual DeficienciaFragment) ────────────
        documento.add(Paragraph("Deficientes", fSecao).apply { spacingAfter = 8f })
        adicionarSecaoDeficientes(documento, deficientes)

        // ── Rodapé ────────────────────────────────────────────────────
        documento.add(Paragraph(" "))
        documento.add(Chunk(LineSeparator(0.5f, 100f, PdfPreto, Element.ALIGN_CENTER, -2f)))
        documento.add(Paragraph("APPauta  •  Documento gerado automaticamente", fRodape).apply {
            alignment = Element.ALIGN_CENTER; spacingBefore = 4f
        })

        documento.close()
    }
}

/* ── SEÇÃO 1: ESTATÍSTICAS ───────────────────────────────────────────────
 * Grade completa de idades (H/M por idade), reproduzindo exatamente a
 * tabela `criarConteudoDocumento` do TotalsFragment (bordas pretas). */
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

private fun adicionarTabelaEstatisticas(documento: Document, alunos: List<Aluno>) {
    val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, PdfPreto)
    val fDado   = FontFactory.getFont(FontFactory.HELVETICA, 8f, PdfPreto)

    val idadesGenero = alunos.groupBy { it.idade }
        .mapValues { (_, lista) ->
            lista.count { it.genero.equals("H", ignoreCase = true) } to
                lista.count { it.genero.equals("M", ignoreCase = true) }
        }
    val idades = idadesGenero.keys.sorted()

    if (idades.isEmpty()) {
        documento.add(Paragraph("Sem dados de idade para esta turma.", fDado))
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

    // Linha 1: CLASSE | IDADE DOS ALUNOS EM ANOS | TOTAL
    tabela.addCell(celulaPdf("CLASSE", fHeader, negrito = true, rowspan = 3))
    tabela.addCell(celulaPdf("IDADE DOS ALUNOS EM ANOS", fHeader, negrito = true, colspan = numIdades * 2))
    tabela.addCell(celulaPdf("TOTAL", fHeader, negrito = true, colspan = 3))

    // Linha 2: XX anos (colspan 2) por idade
    for (idade in idades) {
        val rotulo = if (idade <= 9) "0$idade anos" else "$idade anos"
        tabela.addCell(celulaPdf(rotulo, fHeader, negrito = true, colspan = 2))
    }
    tabela.addCell(celulaPdf("H", fHeader, negrito = true))
    tabela.addCell(celulaPdf("M", fHeader, negrito = true))
    tabela.addCell(celulaPdf("HM", fHeader, negrito = true))

    // Linha 3: H | M por idade
    for (i in idades.indices) {
        tabela.addCell(celulaPdf("H", fHeader, negrito = true))
        tabela.addCell(celulaPdf("M", fHeader, negrito = true))
    }
    repeat(3) { tabela.addCell(celulaPdf("", fHeader)) }

    // Linha 4: ALUNOS | valores H/M por idade | totais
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

    // Linha 5: TOTAL por idade (H+M, colspan 2) | total geral
    for (idade in idades) {
        val (h, m) = idadesGenero[idade] ?: (0 to 0)
        tabela.addCell(celulaPdf((h + m).toString(), fDado, negrito = true, colspan = 2))
    }
    tabela.addCell(celulaPdf(alunos.size.toString(), fDado, negrito = true, colspan = 3))

    documento.add(tabela)
}

/* ── SEÇÃO 2: ÓRFÃOS ─────────────────────────────────────────────────────
 * Reproduz exatamente addSummaryTable + addDetailedTables do
 * OrfaosFragment: resumo estatístico (Pai/Mãe/Ambos × H/M/HM) seguido
 * das tabelas detalhadas por género (Nº, Nome, Idade, Tipo de Órfão). */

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
        documento.add(Paragraph("Nenhum aluno órfão nesta turma.", fDado))
        return
    }

    // Resumo Estatístico
    documento.add(Paragraph("Resumo Estatístico", fSecao).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 8f
    })

    val tabelaResumo = PdfPTable(13).apply { widthPercentage = 100f; spacingAfter = 15f }

    // Cabeçalho linha 1
    celulaOrfaos(tabelaResumo, "Turma", fHeader, PdfFundoCinza, colspan = 1)
    celulaOrfaos(tabelaResumo, "Órfãos só de Pai", fHeader, PdfFundoCinza, colspan = 3)
    celulaOrfaos(tabelaResumo, "Órfãos só de Mãe", fHeader, PdfFundoCinza, colspan = 3)
    celulaOrfaos(tabelaResumo, "Órfãos de Ambos", fHeader, PdfFundoCinza, colspan = 3)
    celulaOrfaos(tabelaResumo, "Total", fHeader, PdfFundoCinza, colspan = 3)

    // Cabeçalho linha 2
    celulaOrfaos(tabelaResumo, "", fHeader, PdfFundoCinza)
    repeat(4) {
        celulaOrfaos(tabelaResumo, "H", fHeader, PdfFundoCinza)
        celulaOrfaos(tabelaResumo, "M", fHeader, PdfFundoCinza)
        celulaOrfaos(tabelaResumo, "HM", fHeader, PdfFundoCinza)
    }

    // Linha de dados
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

    // Tabelas detalhadas por género
    if (orfaosHomens.isNotEmpty()) {
        documento.add(Paragraph("Órfãos Masculinos (${orfaosHomens.size})", fTitulo).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 6f
        })
        documento.add(tabelaOrfaosDetalhe(orfaosHomens, fHeader, fDado))
        documento.add(Paragraph(" "))
    }
    if (orfaosMulheres.isNotEmpty()) {
        documento.add(Paragraph("Órfãos Femininos (${orfaosMulheres.size})", fTitulo).apply {
            alignment = Element.ALIGN_LEFT; spacingAfter = 6f
        })
        documento.add(tabelaOrfaosDetalhe(orfaosMulheres, fHeader, fDado))
    }
}

private fun tabelaOrfaosDetalhe(alunos: List<Aluno>, fHeader: Font, fDado: Font): PdfPTable {
    val tabela = PdfPTable(4).apply {
        widthPercentage = 100f
        setWidths(floatArrayOf(0.1f, 0.5f, 0.15f, 0.25f))
        spacingAfter = 12f
    }
    listOf("Nº", "Nome", "Idade", "Tipo de Órfão").forEach {
        celulaOrfaos(tabela, it, fHeader, PdfFundoCinza)
    }
    alunos.forEach { aluno ->
        celulaOrfaos(tabela, aluno.numero.toString(), fDado, PdfBranco)
        celulaOrfaos(tabela, aluno.nome, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
        celulaOrfaos(tabela, aluno.idade.toString(), fDado, PdfBranco)
        celulaOrfaos(tabela, aluno.tipoOrfao.ifEmpty { "Não especificado" }, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
    }
    return tabela
}

/* ── SEÇÃO 3: DEFICIENTES ────────────────────────────────────────────────
 * Reproduz exatamente addStudentDetailsTable + addDisabilityStatisticsTable
 * do DeficienciaFragment: quadro de alunos, seguido do quadro de
 * "Número de Alunos por Tipo de Deficiência". */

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

private fun adicionarSecaoDeficientes(documento: Document, deficientes: List<Aluno>) {
    val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, PdfPreto)
    val fDado   = FontFactory.getFont(FontFactory.HELVETICA, 8f, PdfPreto)
    val fBold   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, PdfPreto)
    val fSub    = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11f, PdfPreto)

    if (deficientes.isEmpty()) {
        documento.add(Paragraph("Nenhum aluno com deficiência nesta turma.", fDado))
        return
    }

    // Quadro de Alunos
    documento.add(Paragraph("Quadro de Alunos", fSub).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 8f
    })

    val tabelaAlunos = PdfPTable(5).apply { widthPercentage = 100f }
    try { tabelaAlunos.setWidths(floatArrayOf(0.8f, 3f, 0.8f, 1.2f, 2f)) } catch (_: Exception) { }

    listOf("Nº", "Nome", "Idade", "Gênero", "Tipo de Deficiência").forEach {
        celulaDeficiencia(tabelaAlunos, it, fHeader, PdfFundoCinza)
    }
    deficientes.forEachIndexed { index, aluno ->
        celulaDeficiencia(tabelaAlunos, (index + 1).toString(), fDado, PdfBranco)
        celulaDeficiencia(tabelaAlunos, aluno.nome, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
        celulaDeficiencia(tabelaAlunos, aluno.idade.toString(), fDado, PdfBranco)
        celulaDeficiencia(
            tabelaAlunos,
            if (aluno.genero.equals("H", ignoreCase = true)) "Masculino" else "Feminino",
            fDado, PdfBranco
        )
        celulaDeficiencia(tabelaAlunos, aluno.tipoDeficiencia, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
    }
    documento.add(tabelaAlunos)

    documento.add(Paragraph("Total de Alunos: ${deficientes.size}", fDado).apply {
        alignment = Element.ALIGN_RIGHT; spacingBefore = 8f
    })
    documento.add(Paragraph(" "))

    // Número de Alunos por Tipo de Deficiência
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

    // Linha de totais
    val totalFeminino = deficientes.count { it.genero.equals("M", ignoreCase = true) }
    val totalGeral     = deficientes.size
    celulaDeficiencia(tabelaTipos, "TOTAL", fBold, PdfFundoCinza)
    listOf(totalFeminino, totalGeral, totalFeminino, totalGeral).forEach {
        celulaDeficiencia(tabelaTipos, it.toString(), fBold, PdfFundoCinza)
    }

    documento.add(tabelaTipos)
}

/* ════════════════════════════════════════════════════════════════════════
 *  UI (Compose) — inalterada: 3 abas dentro do mesmo container/Scaffold
 *  de AlunosScreen. O FAB único de exportação vive em AlunosScreen e
 *  chama exportarMapaCompleto() acima.
 * ════════════════════════════════════════════════════════════════════════ */

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MapaTurmaConteudo(
    estado: MapaTurmaState,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { abasMapaTurma.size })

    Column(modifier = modifier.fillMaxSize()) {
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
}

/* ── ABA 1: ESTATÍSTICAS ─────────────────────────────────────────────── */
/* Tabela de idades reproduzida como no antigo TotalsFragment
 * (TabelaIdades/Celula), com dimensões fixas do original e cores
 * vindas do tema do app (MaterialTheme.colorScheme). */

private val TAB_IDADE_ROW_H   = 36.dp
private val TAB_IDADE_LABEL_W = 90.dp
private val TAB_IDADE_COL_W   = 52.dp

@Composable
private fun AbaEstatisticas(
    alunos: List<Aluno>
) {
    // Mesma paleta suave usada em MapasScreen: fundo neutro (surfaceVariant
    // com alpha crescente por nível de cabeçalho) e texto sempre onSurface,
    // sem cores fortes/saturadas (nem secondary, nem error como fundo).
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
        EstadoVazioMapa("Sem dados de idade para esta turma")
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
            // ── Cabeçalho: CLASSE (mesclado nas 3 linhas) | idade | H M | HM ──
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

            // ── Bloco de dados: ALUNOS (mesclado nas 2 linhas) | H/M | HM ───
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

            // ── Totais gerais, só no fim ────────────────────────────────
            Row {
                CelulaIdade(
                    texto = "TOTAL GERAL", largura = TAB_IDADE_LABEL_W, altura = TAB_IDADE_ROW_H,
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
    largura: androidx.compose.ui.unit.Dp,
    altura: androidx.compose.ui.unit.Dp,
    bg: androidx.compose.ui.graphics.Color,
    corTexto: androidx.compose.ui.graphics.Color,
    negrito: Boolean = false
) {
    // Borda fina translúcida sobre a cor do próprio texto — mesmo padrão de
    // CelulaGrade em MapasScreen.kt, para consistência visual entre as telas.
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

/* ── ABA 2: ÓRFÃOS ────────────────────────────────────────────────────── */

@Composable
private fun AbaOrfaos(orfaosHomens: List<Aluno>, orfaosMulheres: List<Aluno>) {
    if (orfaosHomens.isEmpty() && orfaosMulheres.isEmpty()) {
        EstadoVazioMapa("Nenhum aluno órfão nesta turma")
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (orfaosHomens.isNotEmpty()) {
            Text("Órfãos Masculinos (${orfaosHomens.size})", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            TabelaAlunosSimples(orfaosHomens) { it.tipoOrfao.ifEmpty { "Não especificado" } }
            Spacer(Modifier.height(16.dp))
        }
        if (orfaosMulheres.isNotEmpty()) {
            Text("Órfãos Femininos (${orfaosMulheres.size})", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            TabelaAlunosSimples(orfaosMulheres) { it.tipoOrfao.ifEmpty { "Não especificado" } }
        }
    }
}

/* ── ABA 3: DEFICIENTES ──────────────────────────────────────────────── */

@Composable
private fun AbaDeficientes(alunos: List<Aluno>) {
    if (alunos.isEmpty()) {
        EstadoVazioMapa("Nenhum aluno com deficiência nesta turma")
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Total: ${alunos.size}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        TabelaAlunosSimples(alunos) { it.tipoDeficiencia.ifEmpty { "Não especificado" } }
    }
}

/* ── COMPONENTES PARTILHADOS ─────────────────────────────────────────── */

@Composable
private fun TabelaAlunosSimples(alunos: List<Aluno>, observacao: (Aluno) -> String) {
    // Mesma paleta suave de MapasScreen: cabeçalho em surfaceVariant(0.4f),
    // zebra em surfaceVariant(0.15f)/transparente, texto sempre onSurface.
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
            Text("Nº", Modifier.weight(0.15f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text("Nome", Modifier.weight(0.45f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text("Idade", Modifier.weight(0.15f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text("Tipo", Modifier.weight(0.25f).padding(8.dp), color = corTexto, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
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
