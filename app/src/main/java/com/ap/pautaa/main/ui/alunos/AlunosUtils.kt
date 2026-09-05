package com.ap.pautaa.main.ui.alunos

import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.itextpdf.text.BaseColor
import com.itextpdf.text.Document
import com.itextpdf.text.Element
import com.itextpdf.text.Font
import com.itextpdf.text.PageSize
import com.itextpdf.text.Paragraph
import com.itextpdf.text.Phrase
import com.itextpdf.text.pdf.ColumnText
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import com.itextpdf.text.pdf.draw.LineSeparator
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun timestamp(): String =
    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())

fun nomeExportacao(nomeClasse: String, nomeTurma: String, filtro: FiltroExportacao): String {
    val sufixo = when (filtro) {
        FiltroExportacao.TODOS      -> "todos"
        FiltroExportacao.MASCULINO  -> "masculino"
        FiltroExportacao.FEMININO   -> "feminino"
    }
    val base = nomeClasse.ifBlank { nomeTurma }.ifBlank { "turma" }.replace(" ", "")
    return "lista_${base}_${sufixo}_${timestamp()}.pdf"
}

/**
 * Filtra a lista de alunos de acordo com o filtro de exportação escolhido
 * no menu do ícone de PDF na TopBar (Todos/Homens/Mulheres).
 */
fun filtrarAlunosParaExportacao(alunos: List<Aluno>, filtro: FiltroExportacao): List<Aluno> =
    when (filtro) {
        FiltroExportacao.TODOS      -> alunos
        FiltroExportacao.MASCULINO  -> alunos.filter { it.genero.equals("H", ignoreCase = true) }
        FiltroExportacao.FEMININO   -> alunos.filter { it.genero.equals("M", ignoreCase = true) }
    }

// ─────────────────────────────────────────────────────────────────────────────
//  GERAÇÃO DO PDF (portado de PdfExportActivity — já não usamos Activity;
//  a AlunosScreen chama isto direto após o usuário escolher o filtro e o
//  destino do ficheiro via SAF/ActivityResultContracts.CreateDocument).
// ─────────────────────────────────────────────────────────────────────────────

private val pdfCorPrincipal  = BaseColor(66, 133, 244)
private val pdfCorSecundaria = BaseColor(219, 235, 255)
private val pdfCorHeader     = BaseColor(33, 33, 33)
private val pdfCorZebra      = BaseColor(245, 245, 245)

/**
 * Gera o PDF da lista de alunos (já filtrada) no [arquivo] indicado.
 * [filtro] é usado só para o título ("Todos"/"Masculino"/"Feminino").
 */
fun gerarPdfListaAlunos(arquivo: File, alunos: List<Aluno>, filtro: FiltroExportacao) {
    val documento = Document(PageSize.A4)
    documento.setMargins(36f, 36f, 50f, 50f)

    val writer = PdfWriter.getInstance(documento, FileOutputStream(arquivo))
    writer.setPageEvent(object : com.itextpdf.text.pdf.PdfPageEventHelper() {
        override fun onEndPage(writer: PdfWriter, document: Document) {
            val font   = Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC, BaseColor.GRAY)
            val phrase = Phrase("Pagina ${writer.pageNumber}", font)
            val cb     = writer.directContent
            ColumnText.showTextAligned(
                cb, Element.ALIGN_CENTER, phrase,
                (document.right() - document.left()) / 2 + document.leftMargin(),
                document.bottom() - 10, 0f
            )
        }
    })

    documento.open()

    val tipoFiltro = when (filtro) {
        FiltroExportacao.MASCULINO -> "Masculino"
        FiltroExportacao.FEMININO  -> "Feminino"
        FiltroExportacao.TODOS     -> "Todos"
    }
    pdfAdicionarCabecalho(documento, tipoFiltro)
    pdfAdicionarEstatisticas(documento, alunos)
    pdfAdicionarLegendas(documento)
    pdfAdicionarTabela(documento, alunos)
    pdfAdicionarRodape(documento)

    documento.close()
}

private fun pdfAdicionarCabecalho(documento: Document, filtro: String) {
    documento.add(Paragraph("LISTA DE ALUNOS: $filtro",
        Font(Font.FontFamily.HELVETICA, 24f, Font.BOLD, pdfCorPrincipal)).apply {
        alignment    = Element.ALIGN_CENTER
        spacingAfter = 10f
    })
    val dataFormatada = SimpleDateFormat("dd/MM/yyyy 'as' HH:mm", Locale.getDefault()).format(Date())
    documento.add(Paragraph("Relatorio gerado em: $dataFormatada",
        Font(Font.FontFamily.HELVETICA, 10f, Font.ITALIC, BaseColor.GRAY)).apply {
        alignment    = Element.ALIGN_RIGHT
        spacingAfter = 15f
    })
}

private fun pdfAdicionarEstatisticas(documento: Document, alunos: List<Aluno>) {
    documento.add(Paragraph("ESTATISTICAS",
        Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, pdfCorHeader)).apply {
        spacingBefore = 10f; spacingAfter = 10f
    })

    val tabela = PdfPTable(5).apply {
        widthPercentage = 100f
        setWidths(floatArrayOf(1f, 1f, 1f, 1f, 1f))
        spacingAfter = 15f
    }

    val fonteH = Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, BaseColor.WHITE)
    val fonteV = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, pdfCorHeader)

    listOf("Total", "Homens", "Mulheres", "Orfaos", "Deficiencia").forEach { titulo ->
        tabela.addCell(PdfPCell(Paragraph(titulo, fonteH)).apply {
            backgroundColor     = pdfCorPrincipal
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment   = Element.ALIGN_MIDDLE
            setPadding(8f); borderWidth = 0f
        })
    }

    listOf(
        alunos.size,
        alunos.count { it.genero.equals("H", ignoreCase = true) },
        alunos.count { it.genero.equals("M", ignoreCase = true) },
        alunos.count { it.ehOrfao },
        alunos.count { it.temDeficiencia }
    ).forEach { valor ->
        tabela.addCell(PdfPCell(Paragraph(valor.toString(), fonteV)).apply {
            backgroundColor     = pdfCorSecundaria
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment   = Element.ALIGN_MIDDLE
            setPadding(10f); borderWidth = 0f
        })
    }
    documento.add(tabela)
}

private fun pdfAdicionarLegendas(documento: Document) {
    documento.add(Paragraph("LEGENDAS",
        Font(Font.FontFamily.HELVETICA, 12f, Font.BOLD, pdfCorHeader)).apply {
        spacingBefore = 10f; spacingAfter = 8f
    })
    val fonte  = Font(Font.FontFamily.HELVETICA, 10f)
    val tabela = PdfPTable(2).apply {
        widthPercentage     = 60f
        setWidths(floatArrayOf(1f, 4f))
        horizontalAlignment = Element.ALIGN_LEFT
        spacingAfter        = 15f
    }
    pdfAddCellLegenda(tabela, "H", "Masculino/Homem", fonte)
    pdfAddCellLegenda(tabela, "M", "Feminino/Mulher", fonte)
    documento.add(tabela)
}

private fun pdfAddCellLegenda(tabela: PdfPTable, codigo: String, descricao: String, fonte: Font) {
    tabela.addCell(PdfPCell(Paragraph(codigo,
        Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD))).apply {
        horizontalAlignment = Element.ALIGN_CENTER
        backgroundColor     = pdfCorSecundaria
        setPadding(5f); borderWidth = 0.5f; borderColor = BaseColor.LIGHT_GRAY
    })
    tabela.addCell(PdfPCell(Paragraph(descricao, fonte)).apply {
        setPadding(5f); borderWidth = 0.5f; borderColor = BaseColor.LIGHT_GRAY
    })
}

private fun pdfAdicionarTabela(documento: Document, alunos: List<Aluno>) {
    documento.add(Paragraph("LISTA DETALHADA DE ALUNOS",
        Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, pdfCorHeader)).apply {
        spacingBefore = 10f; spacingAfter = 10f
    })

    val tabela = PdfPTable(5).apply {
        widthPercentage = 100f
        setWidths(floatArrayOf(0.8f, 3.5f, 1f, 1f, 3f))
        spacingBefore = 5f
    }

    val fonteHeader  = Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD, BaseColor.WHITE)
    val fonteNormal  = Font(Font.FontFamily.HELVETICA, 9f)
    val fonteNegrito = Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD)

    listOf("No", "Nome Completo", "Genero", "Idade", "Observacoes").forEach {
        pdfAddCellHeader(tabela, it, fonteHeader)
    }

    alunos.forEachIndexed { index, aluno ->
        val corFundo = if (index % 2 == 0) pdfCorZebra else BaseColor.WHITE
        pdfAddCell(tabela, (index + 1).toString(), fonteNegrito, corFundo, Element.ALIGN_CENTER)
        pdfAddCell(tabela, aluno.nome, fonteNormal, corFundo, Element.ALIGN_LEFT)
        pdfAddCell(tabela, if (aluno.genero.equals("H", true)) "M" else "F", fonteNegrito, corFundo, Element.ALIGN_CENTER)
        pdfAddCell(tabela, "${aluno.idade} anos", fonteNormal, corFundo, Element.ALIGN_CENTER)
        val obs = StringBuilder()
        if (aluno.temDeficiencia) obs.append("Deficiencia: ${aluno.tipoDeficiencia}")
        if (aluno.ehOrfao) { if (obs.isNotEmpty()) obs.append("\n"); obs.append("Orfao: ${aluno.tipoOrfao}") }
        pdfAddCell(tabela, obs.toString(), fonteNormal, corFundo, Element.ALIGN_LEFT)
    }
    documento.add(tabela)
}

private fun pdfAdicionarRodape(documento: Document) {
    documento.add(Paragraph(" ", Font(Font.FontFamily.HELVETICA, 10f)))
    documento.add(LineSeparator(1f, 100f, BaseColor.LIGHT_GRAY, Element.ALIGN_CENTER, -5f))
    documento.add(Paragraph(
        "Este documento foi gerado automaticamente pelo aplicativo PAUTA.\n${Calendar.getInstance().get(Calendar.YEAR)}.",
        Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC, BaseColor.GRAY)
    ).apply { alignment = Element.ALIGN_CENTER; spacingBefore = 8f })
}

private fun pdfAddCellHeader(tabela: PdfPTable, texto: String, fonte: Font) {
    tabela.addCell(PdfPCell(Paragraph(texto, fonte)).apply {
        horizontalAlignment = Element.ALIGN_CENTER
        verticalAlignment   = Element.ALIGN_MIDDLE
        setPadding(8f)
        backgroundColor = pdfCorPrincipal
        borderColor     = BaseColor.WHITE
        borderWidth     = 1f
    })
}

private fun pdfAddCell(tabela: PdfPTable, texto: String, fonte: Font, corFundo: BaseColor, alinhamento: Int) {
    tabela.addCell(PdfPCell(Paragraph(texto, fonte)).apply {
        setPadding(6f)
        backgroundColor     = corFundo
        horizontalAlignment = alinhamento
        verticalAlignment   = Element.ALIGN_MIDDLE
        borderColor         = BaseColor.LIGHT_GRAY
        borderWidth         = 0.5f
    })
}

// ─────────────────────────────────────────────────────────────────────────────
//  MAPA COMPLETO (Estatísticas + Órfãos + Deficientes num único PDF) —
//  portado de TotalsFragment/OrfaosFragment/DeficienciaFragment, chamado
//  pelo ExtendedFloatingActionButton "Baixar Mapa Completo" em
//  MapaTurmaScreen.kt.
// ─────────────────────────────────────────────────────────────────────────────

fun nomeMapaCompletoExportacao(nomeClasse: String, nomeTurma: String): String {
    val base = nomeClasse.ifBlank { nomeTurma }.ifBlank { "turma" }.replace(" ", "")
    return "mapa_completo_${base}_${timestamp()}.pdf"
}

fun gerarPdfMapaCompleto(
    arquivo: File,
    nomeTurma: String,
    nomeClasse: String,
    todosAlunos: List<Aluno>,
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>,
    deficientes: List<Aluno>
) {
    val documento = Document(PageSize.A4)
    documento.setMargins(36f, 36f, 50f, 50f)

    val writer = PdfWriter.getInstance(documento, FileOutputStream(arquivo))
    writer.setPageEvent(object : com.itextpdf.text.pdf.PdfPageEventHelper() {
        override fun onEndPage(writer: PdfWriter, document: Document) {
            val font   = Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC, BaseColor.GRAY)
            val phrase = Phrase("Pagina ${writer.pageNumber}", font)
            val cb     = writer.directContent
            ColumnText.showTextAligned(
                cb, Element.ALIGN_CENTER, phrase,
                (document.right() - document.left()) / 2 + document.leftMargin(),
                document.bottom() - 10, 0f
            )
        }
    })

    documento.open()

    val titleFont    = Font(Font.FontFamily.HELVETICA, 22f, Font.BOLD, pdfCorPrincipal)
    val subtitleFont = Font(Font.FontFamily.HELVETICA, 12f, Font.NORMAL, BaseColor.GRAY)
    val sectionFont  = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, pdfCorHeader)

    documento.add(Paragraph("MAPA DA TURMA", titleFont).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 6f
    })
    documento.add(Paragraph("$nomeClasse - $nomeTurma", subtitleFont).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 4f
    })
    val dataFormatada = SimpleDateFormat("dd/MM/yyyy 'as' HH:mm", Locale.getDefault()).format(Date())
    documento.add(Paragraph("Relatorio gerado em: $dataFormatada",
        Font(Font.FontFamily.HELVETICA, 10f, Font.ITALIC, BaseColor.GRAY)).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 18f
    })

    // ── Secção 1: Estatísticas ──────────────────────────────────────────
    documento.add(Paragraph("ESTATISTICAS", sectionFont).apply { spacingAfter = 10f })
    val homens   = todosAlunos.count { it.genero.equals("H", true) }
    val mulheres = todosAlunos.count { it.genero.equals("M", true) }
    val tabelaTotais = PdfPTable(3).apply { widthPercentage = 60f; spacingAfter = 12f }
    listOf("Total", "Homens", "Mulheres").forEach {
        tabelaTotais.addCell(PdfPCell(Paragraph(it, Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, BaseColor.WHITE))).apply {
            backgroundColor = pdfCorPrincipal; horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment = Element.ALIGN_MIDDLE; setPadding(8f); borderWidth = 0f
        })
    }
    listOf(todosAlunos.size, homens, mulheres).forEach {
        tabelaTotais.addCell(PdfPCell(Paragraph(it.toString(), Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, pdfCorHeader))).apply {
            backgroundColor = pdfCorSecundaria; horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment = Element.ALIGN_MIDDLE; setPadding(10f); borderWidth = 0f
        })
    }
    documento.add(tabelaTotais)

    val idadesGenero = todosAlunos.groupBy { it.idade }.toSortedMap()
    if (idadesGenero.isNotEmpty()) {
        val tabelaIdades = PdfPTable(idadesGenero.size + 1).apply { widthPercentage = 100f; spacingAfter = 18f }
        val fonteHeaderIdade = Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD, BaseColor.WHITE)
        val fonteValorIdade  = Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL, pdfCorHeader)
        pdfAddCellHeader(tabelaIdades, "Idade", fonteHeaderIdade)
        idadesGenero.keys.forEach { pdfAddCellHeader(tabelaIdades, "$it anos", fonteHeaderIdade) }
        pdfAddCell(tabelaIdades, "H", fonteValorIdade, pdfCorZebra, Element.ALIGN_CENTER)
        idadesGenero.values.forEach { lista ->
            pdfAddCell(tabelaIdades, lista.count { it.genero.equals("H", true) }.toString(), fonteValorIdade, pdfCorZebra, Element.ALIGN_CENTER)
        }
        pdfAddCell(tabelaIdades, "M", fonteValorIdade, BaseColor.WHITE, Element.ALIGN_CENTER)
        idadesGenero.values.forEach { lista ->
            pdfAddCell(tabelaIdades, lista.count { it.genero.equals("M", true) }.toString(), fonteValorIdade, BaseColor.WHITE, Element.ALIGN_CENTER)
        }
        documento.add(tabelaIdades)
    }

    // ── Secção 2: Órfãos ─────────────────────────────────────────────────
    documento.add(Paragraph("ORFAOS", sectionFont).apply { spacingBefore = 10f; spacingAfter = 10f })
    if (orfaosHomens.isEmpty() && orfaosMulheres.isEmpty()) {
        documento.add(Paragraph("Nenhum aluno orfao nesta turma.",
            Font(Font.FontFamily.HELVETICA, 10f, Font.ITALIC, BaseColor.GRAY)).apply { spacingAfter = 14f })
    } else {
        if (orfaosHomens.isNotEmpty()) {
            documento.add(Paragraph("Orfaos Masculinos (${orfaosHomens.size})",
                Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD, pdfCorHeader)).apply { spacingAfter = 6f })
            documento.add(pdfTabelaComObservacao(orfaosHomens) { it.tipoOrfao.ifEmpty { "Nao especificado" } })
            documento.add(Paragraph(" "))
        }
        if (orfaosMulheres.isNotEmpty()) {
            documento.add(Paragraph("Orfaos Femininos (${orfaosMulheres.size})",
                Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD, pdfCorHeader)).apply { spacingAfter = 6f })
            documento.add(pdfTabelaComObservacao(orfaosMulheres) { it.tipoOrfao.ifEmpty { "Nao especificado" } })
        }
    }

    // ── Secção 3: Deficientes ────────────────────────────────────────────
    documento.add(Paragraph("DEFICIENTES", sectionFont).apply { spacingBefore = 10f; spacingAfter = 10f })
    if (deficientes.isEmpty()) {
        documento.add(Paragraph("Nenhum aluno com deficiencia nesta turma.",
            Font(Font.FontFamily.HELVETICA, 10f, Font.ITALIC, BaseColor.GRAY)))
    } else {
        documento.add(Paragraph("Total: ${deficientes.size}",
            Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD, pdfCorHeader)).apply { spacingAfter = 6f })
        documento.add(pdfTabelaComObservacao(deficientes) { it.tipoDeficiencia.ifEmpty { "Nao especificado" } })
    }

    documento.add(Paragraph(" ", Font(Font.FontFamily.HELVETICA, 10f)))
    documento.add(LineSeparator(1f, 100f, BaseColor.LIGHT_GRAY, Element.ALIGN_CENTER, -5f))
    documento.add(Paragraph(
        "Este documento foi gerado automaticamente pelo aplicativo PAUTA.\n${Calendar.getInstance().get(Calendar.YEAR)}.",
        Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC, BaseColor.GRAY)
    ).apply { alignment = Element.ALIGN_CENTER; spacingBefore = 8f })

    documento.close()
}

/** Tabela Nº/Nome/Idade/Observação usada nas secções de Órfãos e Deficientes do mapa completo. */
private fun pdfTabelaComObservacao(alunos: List<Aluno>, observacao: (Aluno) -> String): PdfPTable {
    val tabela = PdfPTable(4).apply {
        widthPercentage = 100f
        setWidths(floatArrayOf(0.6f, 3f, 0.8f, 2f))
        spacingAfter = 12f
    }
    val fonteHeader = Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD, BaseColor.WHITE)
    val fonteNormal = Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL, pdfCorHeader)
    listOf("No", "Nome", "Idade", "Observacoes").forEach { pdfAddCellHeader(tabela, it, fonteHeader) }
    alunos.forEachIndexed { index, aluno ->
        val corFundo = if (index % 2 == 0) pdfCorZebra else BaseColor.WHITE
        pdfAddCell(tabela, aluno.numero.toString(), fonteNormal, corFundo, Element.ALIGN_CENTER)
        pdfAddCell(tabela, aluno.nome, fonteNormal, corFundo, Element.ALIGN_LEFT)
        pdfAddCell(tabela, "${aluno.idade}", fonteNormal, corFundo, Element.ALIGN_CENTER)
        pdfAddCell(tabela, observacao(aluno), fonteNormal, corFundo, Element.ALIGN_LEFT)
    }
    return tabela
}

fun handleMassAdd(
    alunoHelper: AlunoHelper,
    turmaId: Long,
    nomeClasse: String,
    nomes: List<Pair<String, String>>,
    onDone: () -> Unit
) {
    val numClasse = Regex("\\d+").find(nomeClasse)?.value?.toIntOrNull() ?: 0
    fun gerarIdade(classe: Int): Int = when (classe) {
        in 1..2  -> (6..8).random()
        in 3..5  -> (9..11).random()
        in 6..7  -> (12..14).random()
        in 8..12 -> (15..19).random()
        else     -> (10..14).random()
    }
    val existentes = alunoHelper.getAlunosByDisciplina(turmaId).map { it.nome.trim().lowercase() }.toSet()
    val jaAdicionados = mutableSetOf<String>()
    nomes.forEach { (nomeRaw, genero) ->
        val nome = nomeRaw.trim()
        val lower = nome.lowercase()
        if (lower.isNotEmpty() && lower !in existentes && lower !in jaAdicionados) {
            jaAdicionados += lower
            alunoHelper.addAluno(
                Aluno(
                    id = 0, nome = nome, idade = gerarIdade(numClasse), genero = genero,
                    disciplinaId = turmaId
                )
            )
        }
    }
    onDone()
}
