package com.ap.pautaa.escola.mapas

import android.net.Uri
import com.ap.pautaa.Aluno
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
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale

/* ════════════════════════════════════════════════════════════════════════
 * GERADOR DE PDF — CORES (mesmas de MapaTurmaScreen)
 * ════════════════════════════════════════════════════════════════════════ */

private val PdfBranco      = BaseColor.WHITE
private val PdfPreto       = BaseColor.BLACK
private val PdfBordaCinza  = BaseColor(200, 200, 200)
private val PdfFundoCinza  = BaseColor(245, 245, 245)
private val PdfCinzaEscuro = BaseColor(100, 100, 100)

/* ════════════════════════════════════════════════════════════════════════
 * EXPORTAÇÃO PÚBLICA (chamada pelo FAB em MapaEstatisticoScreen.kt)
 * ════════════════════════════════════════════════════════════════════════ */

fun exportarMapaEscolaCompleto(
    context: android.content.Context,
    uri: Uri,
    estado: MapaEscolaState
): Boolean {
    val arquivoTemp = File.createTempFile("mapa_escola", ".pdf", context.cacheDir)
    return try {
        gerarPdfEscola(
            arquivo        = arquivoTemp,
            escolaNome     = estado.escolaNome,
            turmas         = estado.turmas,
            orfaosHomens   = estado.orfaosHomens,
            orfaosMulheres = estado.orfaosMulheres,
            deficientes    = estado.deficientes
        )
        val destino = context.contentResolver.openOutputStream(uri) ?: return false
        destino.use { out -> arquivoTemp.inputStream().use { it.copyTo(out) } }
        true
    } catch (e: Exception) {
        false
    } finally {
        arquivoTemp.delete()
    }
}

/* ════════════════════════════════════════════════════════════════════════
 * GERAÇÃO DO PDF — DOCUMENTO COMPLETO
 * ════════════════════════════════════════════════════════════════════════ */

private fun gerarPdfEscola(
    arquivo: File,
    escolaNome: String,
    turmas: List<TurmaDadosLocal>,
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>,
    deficientes: List<Aluno>
) {
    val margem2cm = 56.7f
    val documento = Document(PageSize.A4.rotate(), margem2cm, margem2cm, margem2cm, margem2cm)

    FileOutputStream(arquivo).use { saida ->
        PdfWriter.getInstance(documento, saida)

        val fTitulo    = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, PdfPreto)
        val fSubtitulo = FontFactory.getFont(FontFactory.HELVETICA, 11f, PdfPreto)
        val fData      = FontFactory.getFont(FontFactory.HELVETICA, 9f, PdfCinzaEscuro)
        val fSecao     = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12f, PdfPreto)
        val fRodape    = FontFactory.getFont(FontFactory.HELVETICA, 7f, PdfCinzaEscuro)

        documento.addAuthor("APPauta")
        documento.addCreator("APPauta")
        documento.addTitle("Mapa Geral da Escola")
        documento.open()

        // ── Cabeçalho ──────────────────────────────────────────────────────
        documento.add(Paragraph("Mapa Geral da Escola", fTitulo).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 3f })
        documento.add(Paragraph(escolaNome, fSubtitulo).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 3f })
        val dataAtual = SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale("pt", "MZ")).format(java.util.Date())
        documento.add(Paragraph("Gerado em $dataAtual", fData).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 10f })
        documento.add(Chunk(LineSeparator(0.5f, 100f, PdfPreto, Element.ALIGN_CENTER, -2f)))
        documento.add(Paragraph(" "))

        // ── Secção 1: Estatísticas por turma e idade ───────────────────────
        documento.add(Paragraph("Estatísticas por Turma e Idade", fSecao).apply { spacingAfter = 8f })
        adicionarTabelaEstatisticasEscola(documento, turmas)
        documento.add(Paragraph(" "))

        // ── Secção 2: Órfãos ───────────────────────────────────────────────
        documento.add(Paragraph("Órfãos", fSecao).apply { spacingAfter = 8f })
        adicionarSecaoOrfaosEscola(documento, turmas, orfaosHomens, orfaosMulheres)
        documento.add(Paragraph(" "))

        // ── Secção 3: Deficientes ──────────────────────────────────────────
        documento.add(Paragraph("Deficientes", fSecao).apply { spacingAfter = 8f })
        adicionarSecaoDeficientesEscola(documento, deficientes)

        // ── Rodapé ─────────────────────────────────────────────────────────
        documento.add(Paragraph(" "))
        documento.add(Chunk(LineSeparator(0.5f, 100f, PdfPreto, Element.ALIGN_CENTER, -2f)))
        documento.add(Paragraph("APPauta  •  Documento gerado automaticamente", fRodape).apply {
            alignment = Element.ALIGN_CENTER; spacingBefore = 4f
        })

        documento.close()
    }
}

/* ════════════════════════════════════════════════════════════════════════
 * SECÇÃO 1 — ESTATÍSTICAS
 * Tabela: linhas = turmas; colunas = idades (H/M/HM) + totais H/M/HM gerais
 * ════════════════════════════════════════════════════════════════════════ */

private fun celulaPdfEscola(
    texto: String,
    fonte: Font,
    negrito: Boolean = false,
    alinhamento: Int = Element.ALIGN_CENTER,
    colspan: Int = 1,
    rowspan: Int = 1
): PdfPCell {
    val f = if (negrito) FontFactory.getFont(FontFactory.HELVETICA_BOLD, fonte.size, PdfPreto) else fonte
    return PdfPCell(Phrase(texto, f)).apply {
        backgroundColor    = PdfBranco
        horizontalAlignment = alinhamento
        verticalAlignment   = Element.ALIGN_MIDDLE
        borderColor         = PdfPreto
        borderWidth         = 0.5f
        setPadding(4f)
        if (colspan > 1) this.colspan = colspan
        if (rowspan > 1) this.rowspan = rowspan
    }
}

private fun adicionarTabelaEstatisticasEscola(documento: Document, turmas: List<TurmaDadosLocal>) {
    val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7f, PdfPreto)
    val fDado   = FontFactory.getFont(FontFactory.HELVETICA, 7f, PdfPreto)

    // Recolhe todas as idades distintas na escola
    val idades = turmas.flatMap { t -> t.alunos.map { it.idade } }.distinct().sorted()

    if (idades.isEmpty()) {
        documento.add(Paragraph("Sem dados de idade para esta escola.", fDado))
        return
    }

    val numIdades  = idades.size
    // colunas: CLASSE | (H + M por idade) | Total H | Total M | Total HM
    val numColunas = 1 + numIdades * 2 + 3

    val tabela = PdfPTable(numColunas).apply { widthPercentage = 100f; spacingAfter = 10f }
    val larguras = FloatArray(numColunas)
    larguras[0] = 2.2f                                  // coluna CLASSE
    for (i in 1..(numIdades * 2)) larguras[i] = 0.7f   // colunas H/M por idade
    larguras[numColunas - 3] = 1.0f                     // total H
    larguras[numColunas - 2] = 1.0f                     // total M
    larguras[numColunas - 1] = 1.1f                     // total HM
    tabela.setWidths(larguras)

    // Linha 1: CLASSE (rowspan 3) | IDADE DOS ALUNOS EM ANOS | TOTAL
    tabela.addCell(celulaPdfEscola("CLASSE", fHeader, negrito = true, rowspan = 3))
    tabela.addCell(celulaPdfEscola("IDADE DOS ALUNOS EM ANOS", fHeader, negrito = true, colspan = numIdades * 2))
    tabela.addCell(celulaPdfEscola("TOTAL", fHeader, negrito = true, colspan = 3))

    // Linha 2: XX anos (colspan 2) por cada idade
    for (idade in idades) {
        val rotulo = if (idade <= 9) "0$idade anos" else "$idade anos"
        tabela.addCell(celulaPdfEscola(rotulo, fHeader, negrito = true, colspan = 2))
    }
    tabela.addCell(celulaPdfEscola("H",  fHeader, negrito = true))
    tabela.addCell(celulaPdfEscola("M",  fHeader, negrito = true))
    tabela.addCell(celulaPdfEscola("HM", fHeader, negrito = true))

    // Linha 3: H | M por cada idade + células vazias nos totais
    for (i in idades.indices) {
        tabela.addCell(celulaPdfEscola("H", fHeader, negrito = true))
        tabela.addCell(celulaPdfEscola("M", fHeader, negrito = true))
    }
    repeat(3) { tabela.addCell(celulaPdfEscola("", fHeader)) }

    // Linhas de dados — uma por turma (rowspan 2: linha H/M + linha HM)
    var somaEscolaH = 0; var somaEscolaM = 0
    for (turma in turmas) {
        val rotulo    = turma.classe.ifBlank { turma.turmaNome }
        val idadesMap = turma.alunos.groupBy { it.idade }
            .mapValues { (_, lista) ->
                lista.count { it.genero.equals("H", true) } to lista.count { it.genero.equals("M", true) }
            }

        var turmaH = 0; var turmaM = 0

        // Linha A da turma: rótulo (rowspan 2) | H por idade | totais H/M/HM
        tabela.addCell(celulaPdfEscola(rotulo, fDado, negrito = true, rowspan = 2))
        for (idade in idades) {
            val (h, m) = idadesMap[idade] ?: (0 to 0)
            turmaH += h; turmaM += m
            tabela.addCell(celulaPdfEscola(h.toString(), fDado))
            tabela.addCell(celulaPdfEscola(m.toString(), fDado))
        }
        tabela.addCell(celulaPdfEscola(turmaH.toString(), fDado, negrito = true))
        tabela.addCell(celulaPdfEscola(turmaM.toString(), fDado, negrito = true))
        tabela.addCell(celulaPdfEscola((turmaH + turmaM).toString(), fDado, negrito = true))

        somaEscolaH += turmaH; somaEscolaM += turmaM

        // Linha B da turma: HM por idade + total HM da turma (colspan 3)
        for (idade in idades) {
            val (h, m) = idadesMap[idade] ?: (0 to 0)
            tabela.addCell(celulaPdfEscola((h + m).toString(), fDado, negrito = true, colspan = 2))
        }
        tabela.addCell(celulaPdfEscola((turmaH + turmaM).toString(), fDado, negrito = true, colspan = 3))
    }

    // Linha de totais gerais da escola
    tabela.addCell(celulaPdfEscola("TOTAL GERAL", fHeader, negrito = true, rowspan = 2))
    for (idade in idades) {
        val h = turmas.sumOf { t -> t.alunos.count { it.idade == idade && it.genero.equals("H", true) } }
        val m = turmas.sumOf { t -> t.alunos.count { it.idade == idade && it.genero.equals("M", true) } }
        tabela.addCell(celulaPdfEscola(h.toString(), fHeader, negrito = true))
        tabela.addCell(celulaPdfEscola(m.toString(), fHeader, negrito = true))
    }
    tabela.addCell(celulaPdfEscola(somaEscolaH.toString(), fHeader, negrito = true))
    tabela.addCell(celulaPdfEscola(somaEscolaM.toString(), fHeader, negrito = true))
    tabela.addCell(celulaPdfEscola((somaEscolaH + somaEscolaM).toString(), fHeader, negrito = true))

    for (idade in idades) {
        val hm = turmas.sumOf { t -> t.alunos.count { it.idade == idade } }
        tabela.addCell(celulaPdfEscola(hm.toString(), fHeader, negrito = true, colspan = 2))
    }
    tabela.addCell(celulaPdfEscola((somaEscolaH + somaEscolaM).toString(), fHeader, negrito = true, colspan = 3))

    documento.add(tabela)
}

/* ════════════════════════════════════════════════════════════════════════
 * SECÇÃO 2 — ÓRFÃOS
 * Tabela única no mesmo padrão da tabela de idade:
 * cabeçalho fixo (Turma | Pai H/M/HM | Mãe H/M/HM | Ambos H/M/HM | Total H/M/HM)
 * e UMA linha de dados por turma (sem repetir o cabeçalho a cada turma).
 * Depois: tabelas detalhadas por género (lista nominal), como antes.
 * ════════════════════════════════════════════════════════════════════════ */

private val TIPOS_ORFAO_PDF = listOf("Pai", "Mãe", "Ambos")

private fun tipoOrfaoNormalizadoPdf(aluno: Aluno): String =
    when (aluno.tipoOrfao.trim().lowercase()) {
        "pai" -> "Pai"
        "mãe", "mae" -> "Mãe"
        "ambos" -> "Ambos"
        else -> "Ambos"
    }

private fun adicionarSecaoOrfaosEscola(
    documento: Document,
    turmas: List<TurmaDadosLocal>,
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>
) {
    val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7f, PdfPreto)
    val fDado   = FontFactory.getFont(FontFactory.HELVETICA, 7f, PdfPreto)
    val fDado8  = FontFactory.getFont(FontFactory.HELVETICA, 8f, PdfPreto)
    val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11f, PdfPreto)

    if (orfaosHomens.isEmpty() && orfaosMulheres.isEmpty()) {
        documento.add(Paragraph("Nenhum aluno órfão nesta escola.", fDado8))
        return
    }

    val turmasComOrfaos = turmas.filter { t -> t.alunos.any { it.ehOrfao } }

    // ── Tabela por turma (mesmo padrão da tabela de idade) ─────────────────
    if (turmasComOrfaos.isNotEmpty()) {
        val numTipos   = TIPOS_ORFAO_PDF.size
        // colunas: TURMA | (H,M,HM por tipo) | Total H | Total M | Total HM
        val numColunas = 1 + numTipos * 3 + 3

        val tabela = PdfPTable(numColunas).apply { widthPercentage = 100f; spacingAfter = 10f }
        val larguras = FloatArray(numColunas)
        larguras[0] = 2.2f
        for (i in 1..(numTipos * 3)) larguras[i] = 0.75f
        larguras[numColunas - 3] = 0.85f
        larguras[numColunas - 2] = 0.85f
        larguras[numColunas - 1] = 0.9f
        tabela.setWidths(larguras)

        // Linha 1: TURMA (rowspan 2) | Pai | Mãe | Ambos | TOTAL
        tabela.addCell(celulaPdfEscola("TURMA", fHeader, negrito = true, rowspan = 2))
        for (tipo in TIPOS_ORFAO_PDF) tabela.addCell(celulaPdfEscola(tipo, fHeader, negrito = true, colspan = 3))
        tabela.addCell(celulaPdfEscola("TOTAL", fHeader, negrito = true, colspan = 3))

        // Linha 2: H | M | HM repetido para cada grupo
        repeat(numTipos + 1) {
            tabela.addCell(celulaPdfEscola("H",  fHeader, negrito = true))
            tabela.addCell(celulaPdfEscola("M",  fHeader, negrito = true))
            tabela.addCell(celulaPdfEscola("HM", fHeader, negrito = true))
        }

        // Uma linha por turma
        var totalGeralH = 0; var totalGeralM = 0
        for (turma in turmasComOrfaos) {
            val rotulo = turma.classe.ifBlank { turma.turmaNome }
            val orfaosDaTurma = turma.alunos.filter { it.ehOrfao }
            val porTipo = TIPOS_ORFAO_PDF.associateWith { tipo ->
                val lista = orfaosDaTurma.filter { tipoOrfaoNormalizadoPdf(it) == tipo }
                lista.count { it.genero.equals("H", true) } to lista.count { it.genero.equals("M", true) }
            }
            var turmaH = 0; var turmaM = 0
            tabela.addCell(celulaPdfEscola(rotulo, fDado, negrito = true, alinhamento = Element.ALIGN_LEFT))
            for (tipo in TIPOS_ORFAO_PDF) {
                val (h, m) = porTipo[tipo] ?: (0 to 0)
                turmaH += h; turmaM += m
                tabela.addCell(celulaPdfEscola(h.toString(), fDado))
                tabela.addCell(celulaPdfEscola(m.toString(), fDado))
                tabela.addCell(celulaPdfEscola((h + m).toString(), fDado, negrito = true))
            }
            tabela.addCell(celulaPdfEscola(turmaH.toString(), fDado, negrito = true))
            tabela.addCell(celulaPdfEscola(turmaM.toString(), fDado, negrito = true))
            tabela.addCell(celulaPdfEscola((turmaH + turmaM).toString(), fDado, negrito = true))
            totalGeralH += turmaH; totalGeralM += turmaM
        }

        // Linha de totais gerais
        tabela.addCell(celulaPdfEscola("TOTAL GERAL", fHeader, negrito = true, alinhamento = Element.ALIGN_LEFT))
        for (tipo in TIPOS_ORFAO_PDF) {
            val h = turmasComOrfaos.sumOf { t -> t.alunos.count { it.ehOrfao && tipoOrfaoNormalizadoPdf(it) == tipo && it.genero.equals("H", true) } }
            val m = turmasComOrfaos.sumOf { t -> t.alunos.count { it.ehOrfao && tipoOrfaoNormalizadoPdf(it) == tipo && it.genero.equals("M", true) } }
            tabela.addCell(celulaPdfEscola(h.toString(), fHeader, negrito = true))
            tabela.addCell(celulaPdfEscola(m.toString(), fHeader, negrito = true))
            tabela.addCell(celulaPdfEscola((h + m).toString(), fHeader, negrito = true))
        }
        tabela.addCell(celulaPdfEscola(totalGeralH.toString(), fHeader, negrito = true))
        tabela.addCell(celulaPdfEscola(totalGeralM.toString(), fHeader, negrito = true))
        tabela.addCell(celulaPdfEscola((totalGeralH + totalGeralM).toString(), fHeader, negrito = true))

        documento.add(tabela)
    }

    // ── Tabelas detalhadas (lista nominal, como antes) ──────────────────────
    if (orfaosHomens.isNotEmpty()) {
        documento.add(Paragraph("Órfãos Masculinos (${orfaosHomens.size})", fTitulo).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 6f })
        documento.add(tabelaOrfaosDetalheEscola(orfaosHomens, fHeader, fDado8))
        documento.add(Paragraph(" "))
    }
    if (orfaosMulheres.isNotEmpty()) {
        documento.add(Paragraph("Órfãos Femininos (${orfaosMulheres.size})", fTitulo).apply { alignment = Element.ALIGN_LEFT; spacingAfter = 6f })
        documento.add(tabelaOrfaosDetalheEscola(orfaosMulheres, fHeader, fDado8))
    }
}

private fun tabelaOrfaosDetalheEscola(alunos: List<Aluno>, fHeader: Font, fDado: Font): PdfPTable {
    val tabela = PdfPTable(4).apply {
        widthPercentage = 100f
        setWidths(floatArrayOf(0.1f, 0.5f, 0.15f, 0.25f))
        spacingAfter = 12f
    }
    listOf("Nº", "Nome", "Idade", "Tipo de Órfão").forEach { titulo ->
        tabela.addCell(PdfPCell(Phrase(titulo, fHeader)).apply {
            backgroundColor     = PdfFundoCinza
            borderColor         = PdfBordaCinza
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment   = Element.ALIGN_MIDDLE
            setPadding(4f)
        })
    }
    alunos.forEachIndexed { index, aluno ->
        fun cel(texto: String, alin: Int = Element.ALIGN_CENTER) = PdfPCell(Phrase(texto, fDado)).apply {
            backgroundColor     = PdfBranco
            borderColor         = PdfBordaCinza
            horizontalAlignment = alin
            verticalAlignment   = Element.ALIGN_MIDDLE
            setPadding(4f)
        }
        tabela.addCell(cel((index + 1).toString()))
        tabela.addCell(cel(aluno.nome, Element.ALIGN_LEFT))
        tabela.addCell(cel(aluno.idade.toString()))
        tabela.addCell(cel(aluno.tipoOrfao.ifEmpty { "Não especificado" }, Element.ALIGN_LEFT))
    }
    return tabela
}

/* ════════════════════════════════════════════════════════════════════════
 * SECÇÃO 3 — DEFICIENTES
 * Quadro de alunos + quadro "Número de Alunos por Tipo de Deficiência"
 * ════════════════════════════════════════════════════════════════════════ */

private fun celulaDeficienciaEscola(
    tabela: PdfPTable,
    texto: String,
    fonte: Font,
    fundo: BaseColor,
    alinhamento: Int = Element.ALIGN_CENTER,
    colspan: Int = 1,
    rowspan: Int = 1
) {
    tabela.addCell(PdfPCell(Phrase(texto, fonte)).apply {
        this.colspan        = colspan
        this.rowspan        = rowspan
        backgroundColor     = fundo
        borderColor         = PdfBordaCinza
        horizontalAlignment = alinhamento
        verticalAlignment   = Element.ALIGN_MIDDLE
        setPadding(4f)
    })
}

private fun adicionarSecaoDeficientesEscola(documento: Document, deficientes: List<Aluno>) {
    val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, PdfPreto)
    val fDado   = FontFactory.getFont(FontFactory.HELVETICA, 8f, PdfPreto)
    val fBold   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, PdfPreto)
    val fSub    = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11f, PdfPreto)

    if (deficientes.isEmpty()) {
        documento.add(Paragraph("Nenhum aluno com deficiência nesta escola.", fDado))
        return
    }

    // Quadro de alunos
    documento.add(Paragraph("Quadro de Alunos", fSub).apply { alignment = Element.ALIGN_CENTER; spacingAfter = 8f })

    val tabelaAlunos = PdfPTable(5).apply { widthPercentage = 100f }
    try { tabelaAlunos.setWidths(floatArrayOf(0.8f, 3f, 0.8f, 1.2f, 2f)) } catch (_: Exception) { }

    listOf("Nº", "Nome", "Idade", "Gênero", "Tipo de Deficiência").forEach {
        celulaDeficienciaEscola(tabelaAlunos, it, fHeader, PdfFundoCinza)
    }
    deficientes.forEachIndexed { index, aluno ->
        celulaDeficienciaEscola(tabelaAlunos, (index + 1).toString(), fDado, PdfBranco)
        celulaDeficienciaEscola(tabelaAlunos, aluno.nome, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
        celulaDeficienciaEscola(tabelaAlunos, aluno.idade.toString(), fDado, PdfBranco)
        celulaDeficienciaEscola(tabelaAlunos, if (aluno.genero.equals("H", true)) "Masculino" else "Feminino", fDado, PdfBranco)
        celulaDeficienciaEscola(tabelaAlunos, aluno.tipoDeficiencia.ifEmpty { "Não especificado" }, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
    }
    documento.add(tabelaAlunos)
    documento.add(Paragraph("Total de Alunos: ${deficientes.size}", fDado).apply { alignment = Element.ALIGN_RIGHT; spacingBefore = 8f })
    documento.add(Paragraph(" "))

    // Quadro por tipo de deficiência
    documento.add(Paragraph("Número de Alunos por Tipo de Deficiência", fSub).apply { alignment = Element.ALIGN_CENTER; spacingAfter = 8f })

    val tabelaTipos = PdfPTable(5).apply { widthPercentage = 100f }

    celulaDeficienciaEscola(tabelaTipos, "Tipo de Deficiência", fHeader, PdfFundoCinza, rowspan = 2)
    celulaDeficienciaEscola(tabelaTipos, "Escola", fHeader, PdfFundoCinza, colspan = 2)
    celulaDeficienciaEscola(tabelaTipos, "Total", fHeader, PdfFundoCinza, colspan = 2)
    listOf("M", "HM", "M", "HM").forEach { celulaDeficienciaEscola(tabelaTipos, it, fHeader, PdfFundoCinza) }

    val tiposPredefinidos = listOf(
        "Defic. Visual (Cegueira)", "Defic. Auditiva (Surdez)",
        "Defic. Físico-Motora", "Deficiências Intelectuais",
        "Transtornos de Fala", "Hiperatividade",
        "Autismo", "Mais do que uma Deficiência"
    )
    val tiposReais  = deficientes.map { it.tipoDeficiencia }.distinct()
    val todosTipos  = (tiposPredefinidos + tiposReais).distinct()

    todosTipos.forEach { tipo ->
        val feminino = deficientes.count { it.tipoDeficiencia == tipo && it.genero.equals("M", true) }
        val total    = deficientes.count { it.tipoDeficiencia == tipo }
        if (total > 0 || tipo in tiposPredefinidos) {
            celulaDeficienciaEscola(tabelaTipos, tipo, fDado, PdfBranco, alinhamento = Element.ALIGN_LEFT)
            celulaDeficienciaEscola(tabelaTipos, feminino.toString(), fDado, PdfBranco)
            celulaDeficienciaEscola(tabelaTipos, total.toString(), fDado, PdfBranco)
            celulaDeficienciaEscola(tabelaTipos, feminino.toString(), fDado, PdfBranco)
            celulaDeficienciaEscola(tabelaTipos, total.toString(), fDado, PdfBranco)
        }
    }

    val totalFeminino = deficientes.count { it.genero.equals("M", true) }
    val totalGeral    = deficientes.size
    celulaDeficienciaEscola(tabelaTipos, "TOTAL", fBold, PdfFundoCinza)
    listOf(totalFeminino, totalGeral, totalFeminino, totalGeral).forEach {
        celulaDeficienciaEscola(tabelaTipos, it.toString(), fBold, PdfFundoCinza)
    }

    documento.add(tabelaTipos)
}
