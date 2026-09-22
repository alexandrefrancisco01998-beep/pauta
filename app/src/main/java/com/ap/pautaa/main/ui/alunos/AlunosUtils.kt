package com.ap.pautaa.main.ui.alunos

import java.text.Collator
import java.util.Locale
import android.content.Context
import com.ap.pautaa.Aluno
import com.ap.pautaa.R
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
import com.ap.pautaa.AlunoHelper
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

fun ordenarAlunosAlfabeticamente(alunos: List<Aluno>): List<Aluno> {
    val collator = Collator.getInstance(Locale("pt", "PT")).apply {
        // Ignora maiúsculas/minúsculas e acentos para a ordenação.
        // Ex.: Ângela, Angela e ângela ficam no mesmo grupo alfabético.
        strength = Collator.PRIMARY
        decomposition = Collator.CANONICAL_DECOMPOSITION
    }

    return alunos.sortedWith { alunoA, alunoB ->
        val nomeA = alunoA.nome.trim()
        val nomeB = alunoB.nome.trim()

        val resultado = collator.compare(nomeA, nomeB)

        // Se os nomes forem equivalentes pela ordenação portuguesa,
        // usa uma segunda comparação estável para desempatar.
        if (resultado != 0) {
            resultado
        } else {
            nomeA.lowercase(Locale.ROOT).compareTo(nomeB.lowercase(Locale.ROOT))
        }
    }
}

fun filtrarAlunosParaExportacao(alunos: List<Aluno>, filtro: FiltroExportacao): List<Aluno> =
    ordenarAlunosAlfabeticamente(
        when (filtro) {
            FiltroExportacao.TODOS      -> alunos
            FiltroExportacao.MASCULINO  -> alunos.filter { it.genero.equals("H", ignoreCase = true) }
            FiltroExportacao.FEMININO   -> alunos.filter { it.genero.equals("M", ignoreCase = true) }
        }
    )

private val pdfCorPrincipal  = BaseColor.BLACK
private val pdfCorSecundaria = BaseColor.WHITE
private val pdfCorHeader      = BaseColor.BLACK
private val pdfCorZebra       = BaseColor.WHITE

fun gerarPdfListaAlunos(context: Context, arquivo: File, alunos: List<Aluno>, filtro: FiltroExportacao) {
    val alunosOrdenados = ordenarAlunosAlfabeticamente(alunos)
    val documento = Document(PageSize.A4)
    documento.setMargins(36f, 36f, 50f, 50f)

    val writer = PdfWriter.getInstance(documento, FileOutputStream(arquivo))
    writer.setPageEvent(object : com.itextpdf.text.pdf.PdfPageEventHelper() {
        override fun onEndPage(writer: PdfWriter, document: Document) {
            val font   = Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC, BaseColor.GRAY)
            val phrase = Phrase(context.getString(R.string.pdf_pagina, writer.pageNumber), font)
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
        FiltroExportacao.MASCULINO -> context.getString(R.string.pdf_homens)
        FiltroExportacao.FEMININO  -> context.getString(R.string.pdf_mulheres)
        FiltroExportacao.TODOS     -> context.getString(R.string.pdf_total)
    }
    pdfAdicionarCabecalho(context, documento, tipoFiltro)
    pdfAdicionarEstatisticas(context, documento, alunosOrdenados)
    pdfAdicionarLegendas(context, documento)
    pdfAdicionarTabela(context, documento, alunosOrdenados)
    pdfAdicionarRodape(context, documento)

    documento.close()
}

private fun pdfAdicionarCabecalho(context: Context, documento: Document, filtro: String) {
    documento.add(Paragraph(context.getString(R.string.pdf_lista_alunos, filtro),
        Font(Font.FontFamily.HELVETICA, 18f, Font.BOLD, BaseColor.BLACK)).apply {
        alignment    = Element.ALIGN_CENTER
        spacingAfter = 10f
    })
    val dataFormatada = SimpleDateFormat("dd/MM/yyyy 'as' HH:mm", Locale.getDefault()).format(Date())
    documento.add(Paragraph(context.getString(R.string.pdf_relatorio_gerado_em, dataFormatada),
        Font(Font.FontFamily.HELVETICA, 10f, Font.ITALIC, BaseColor.GRAY)).apply {
        alignment    = Element.ALIGN_RIGHT
        spacingAfter = 15f
    })
}

private fun pdfAdicionarEstatisticas(context: Context, documento: Document, alunos: List<Aluno>) {
    documento.add(Paragraph(context.getString(R.string.pdf_estatisticas),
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

    listOf(
        context.getString(R.string.pdf_total),
        context.getString(R.string.pdf_homens),
        context.getString(R.string.pdf_mulheres),
        context.getString(R.string.pdf_orfaos),
        context.getString(R.string.pdf_deficiencia)
    ).forEach { titulo ->
        tabela.addCell(PdfPCell(Paragraph(titulo, fonteH)).apply {
            backgroundColor     = BaseColor.WHITE
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment   = Element.ALIGN_MIDDLE
            setPadding(8f)
            borderColor         = BaseColor.BLACK
            borderWidth         = 0.75f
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
            backgroundColor     = BaseColor.WHITE
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment   = Element.ALIGN_MIDDLE
            setPadding(10f)
            borderColor         = BaseColor.BLACK
            borderWidth         = 0.75f
        })
    }
    documento.add(tabela)
}

private fun pdfAdicionarLegendas(context: Context, documento: Document) {
    documento.add(Paragraph(context.getString(R.string.pdf_legendas),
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
    pdfAddCellLegenda(tabela, "H", context.getString(R.string.pdf_legenda_h), fonte)
    pdfAddCellLegenda(tabela, "M", context.getString(R.string.pdf_legenda_m), fonte)
    documento.add(tabela)
}

private fun pdfAddCellLegenda(tabela: PdfPTable, codigo: String, descricao: String, fonte: Font) {
    tabela.addCell(PdfPCell(Paragraph(codigo,
        Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD))).apply {
        horizontalAlignment = Element.ALIGN_CENTER
        backgroundColor     = pdfCorSecundaria
        setPadding(5f); borderWidth = 0.5f; borderColor = BaseColor.BLACK
    })
    tabela.addCell(PdfPCell(Paragraph(descricao, fonte)).apply {
        setPadding(5f); borderWidth = 0.5f; borderColor = BaseColor.BLACK
    })
}

private fun pdfAdicionarTabela(context: Context, documento: Document, alunos: List<Aluno>) {
    documento.add(Paragraph(context.getString(R.string.pdf_lista_detalhada),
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

    listOf(
        context.getString(R.string.pdf_col_no),
        context.getString(R.string.pdf_col_nome),
        context.getString(R.string.pdf_col_genero),
        context.getString(R.string.pdf_col_idade),
        context.getString(R.string.pdf_col_obs)
    ).forEach {
        pdfAddCellHeader(tabela, it, fonteHeader)
    }

    alunos.forEachIndexed { index, aluno ->
        val corFundo = BaseColor.WHITE
        pdfAddCell(tabela, (index + 1).toString(), fonteNegrito, corFundo, Element.ALIGN_CENTER)
        pdfAddCell(tabela, aluno.nome, fonteNormal, corFundo, Element.ALIGN_LEFT)
        pdfAddCell(tabela, if (aluno.genero.equals("H", true)) "M" else "F", fonteNegrito, corFundo, Element.ALIGN_CENTER)
        pdfAddCell(tabela, context.getString(R.string.pdf_anos, aluno.idade), fonteNormal, corFundo, Element.ALIGN_CENTER)
        val obs = StringBuilder()
        if (aluno.temDeficiencia) obs.append(context.getString(R.string.pdf_deficiencia_fmt, aluno.tipoDeficiencia))
        if (aluno.ehOrfao) {
            if (obs.isNotEmpty()) obs.append("\n")
            obs.append(context.getString(R.string.pdf_orfao_fmt, aluno.tipoOrfao))
        }
        pdfAddCell(tabela, obs.toString(), fonteNormal, corFundo, Element.ALIGN_LEFT)
    }
    documento.add(tabela)
}

private fun pdfAdicionarRodape(context: Context, documento: Document) {
    documento.add(Paragraph(" ", Font(Font.FontFamily.HELVETICA, 10f)))
    documento.add(LineSeparator(1f, 100f, BaseColor.BLACK, Element.ALIGN_CENTER, -5f))
    documento.add(Paragraph(
        context.getString(R.string.pdf_rodape_gerado, Calendar.getInstance().get(Calendar.YEAR)),
        Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC, BaseColor.GRAY)
    ).apply { alignment = Element.ALIGN_CENTER; spacingBefore = 8f })
}

private fun pdfAddCellHeader(tabela: PdfPTable, texto: String, fonte: Font) {
    val fontePreta = Font(
        Font.FontFamily.HELVETICA,
        fonte.size,
        Font.BOLD,
        BaseColor.BLACK
    )

    tabela.addCell(PdfPCell(Paragraph(texto, fontePreta)).apply {
        horizontalAlignment = Element.ALIGN_CENTER
        verticalAlignment   = Element.ALIGN_MIDDLE
        setPadding(8f)
        backgroundColor     = BaseColor.WHITE
        borderColor         = BaseColor.BLACK
        borderWidth         = 0.75f
    })
}

private fun pdfAddCell(tabela: PdfPTable, texto: String, fonte: Font, corFundo: BaseColor, alinhamento: Int) {
    tabela.addCell(PdfPCell(Paragraph(texto, fonte)).apply {
        setPadding(6f)
        backgroundColor     = corFundo
        horizontalAlignment = alinhamento
        verticalAlignment   = Element.ALIGN_MIDDLE
        borderColor         = BaseColor.BLACK
        borderWidth         = 0.75f
    })
}

fun nomeMapaCompletoExportacao(nomeClasse: String, nomeTurma: String): String {
    val base = nomeClasse.ifBlank { nomeTurma }.ifBlank { "turma" }.replace(" ", "")
    return "mapa_completo_${base}_${timestamp()}.pdf"
}

fun gerarPdfMapaCompleto(
    context: Context,
    arquivo: File,
    nomeTurma: String,
    nomeClasse: String,
    todosAlunos: List<Aluno>,
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>,
    deficientes: List<Aluno>
) {
    val alunosOrdenados = ordenarAlunosAlfabeticamente(todosAlunos)
    val orfaosHomensOrdenados = ordenarAlunosAlfabeticamente(orfaosHomens)
    val orfaosMulheresOrdenados = ordenarAlunosAlfabeticamente(orfaosMulheres)
    val deficientesOrdenados = ordenarAlunosAlfabeticamente(deficientes)

    val documento = Document(PageSize.A4)
    documento.setMargins(36f, 36f, 50f, 50f)

    val writer = PdfWriter.getInstance(documento, FileOutputStream(arquivo))
    writer.setPageEvent(object : com.itextpdf.text.pdf.PdfPageEventHelper() {
        override fun onEndPage(writer: PdfWriter, document: Document) {
            val font   = Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC, BaseColor.GRAY)
            val phrase = Phrase(context.getString(R.string.pdf_pagina, writer.pageNumber), font)
            val cb     = writer.directContent
            ColumnText.showTextAligned(
                cb, Element.ALIGN_CENTER, phrase,
                (document.right() - document.left()) / 2 + document.leftMargin(),
                document.bottom() - 10, 0f
            )
        }
    })

    documento.open()

    val titleFont    = Font(Font.FontFamily.HELVETICA, 18f, Font.BOLD, BaseColor.BLACK)
    val subtitleFont = Font(Font.FontFamily.HELVETICA, 12f, Font.NORMAL, BaseColor.GRAY)
    val sectionFont  = Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, pdfCorHeader)

    documento.add(Paragraph(context.getString(R.string.pdf_mapa_turma), titleFont).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 6f
    })
    documento.add(Paragraph("$nomeClasse - $nomeTurma", subtitleFont).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 4f
    })
    val dataFormatada = SimpleDateFormat("dd/MM/yyyy 'as' HH:mm", Locale.getDefault()).format(Date())
    documento.add(Paragraph(context.getString(R.string.pdf_relatorio_gerado_em, dataFormatada),
        Font(Font.FontFamily.HELVETICA, 10f, Font.ITALIC, BaseColor.GRAY)).apply {
        alignment = Element.ALIGN_CENTER; spacingAfter = 18f
    })

    //── Secção 1: Estatísticas ──────────────────────────────────────────
    documento.add(Paragraph(context.getString(R.string.pdf_estatisticas), sectionFont).apply { spacingAfter = 10f })
    val homens   = alunosOrdenados.count { it.genero.equals("H", true) }
    val mulheres = alunosOrdenados.count { it.genero.equals("M", true) }
    val tabelaTotais = PdfPTable(3).apply { widthPercentage = 60f; spacingAfter = 12f }
    listOf(context.getString(R.string.pdf_total), context.getString(R.string.pdf_homens), context.getString(R.string.pdf_mulheres)).forEach {
        tabelaTotais.addCell(PdfPCell(Paragraph(it, Font(Font.FontFamily.HELVETICA, 10f, Font.BOLD, BaseColor.WHITE))).apply {
            backgroundColor = BaseColor.WHITE
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment = Element.ALIGN_MIDDLE
            setPadding(8f)
            borderColor = BaseColor.BLACK
            borderWidth = 0.75f
        })
    }
    listOf(alunosOrdenados.size, homens, mulheres).forEach {
        tabelaTotais.addCell(PdfPCell(Paragraph(it.toString(), Font(Font.FontFamily.HELVETICA, 14f, Font.BOLD, pdfCorHeader))).apply {
            backgroundColor = BaseColor.WHITE
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment = Element.ALIGN_MIDDLE
            setPadding(10f)
            borderColor = BaseColor.BLACK
            borderWidth = 0.75f
        })
    }
    documento.add(tabelaTotais)

    val idadesGenero = alunosOrdenados.groupBy { it.idade }.toSortedMap()
    if (idadesGenero.isNotEmpty()) {
        val tabelaIdades = PdfPTable(idadesGenero.size + 1).apply { widthPercentage = 100f; spacingAfter = 18f }
        val fonteHeaderIdade = Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD, BaseColor.WHITE)
        val fonteValorIdade  = Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL, pdfCorHeader)
        pdfAddCellHeader(tabelaIdades, context.getString(R.string.pdf_col_idade), fonteHeaderIdade)
        idadesGenero.keys.forEach { pdfAddCellHeader(tabelaIdades, context.getString(R.string.pdf_anos, it), fonteHeaderIdade) }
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
    documento.add(Paragraph(context.getString(R.string.pdf_orfaos), sectionFont).apply { spacingBefore = 10f; spacingAfter = 10f })
    if (orfaosHomens.isEmpty() && orfaosMulheres.isEmpty()) {
        documento.add(Paragraph(context.getString(R.string.pdf_nenhum_orfao),
            Font(Font.FontFamily.HELVETICA, 10f, Font.ITALIC, BaseColor.GRAY)).apply { spacingAfter = 14f })
    } else {
        if (orfaosHomens.isNotEmpty()) {
            documento.add(Paragraph(context.getString(R.string.pdf_orfaos_masculinos, orfaosHomens.size),
                Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD, pdfCorHeader)).apply { spacingAfter = 6f })
            documento.add(pdfTabelaComObservacao(context, orfaosHomensOrdenados) { it.tipoOrfao.ifEmpty { context.getString(R.string.pdf_nao_especificado) } })
            documento.add(Paragraph(" "))
        }
        if (orfaosMulheres.isNotEmpty()) {
            documento.add(Paragraph(context.getString(R.string.pdf_orfaos_femininos, orfaosMulheres.size),
                Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD, pdfCorHeader)).apply { spacingAfter = 6f })
            documento.add(pdfTabelaComObservacao(context, orfaosMulheresOrdenados) { it.tipoOrfao.ifEmpty { context.getString(R.string.pdf_nao_especificado) } })
        }
    }

    // ── Secção 3: Deficientes ────────────────────────────────────────────
    documento.add(Paragraph(context.getString(R.string.pdf_deficiencia), sectionFont).apply { spacingBefore = 10f; spacingAfter = 10f })
    if (deficientes.isEmpty()) {
        documento.add(Paragraph(context.getString(R.string.pdf_nenhum_deficiente),
            Font(Font.FontFamily.HELVETICA, 10f, Font.ITALIC, BaseColor.GRAY)))
    } else {
        documento.add(Paragraph(context.getString(R.string.pdf_total_fmt, deficientes.size),
            Font(Font.FontFamily.HELVETICA, 11f, Font.BOLD, pdfCorHeader)).apply { spacingAfter = 6f })
        documento.add(pdfTabelaComObservacao(context, deficientesOrdenados) { it.tipoDeficiencia.ifEmpty { context.getString(R.string.pdf_nao_especificado) } })
    }

    documento.add(Paragraph(" ", Font(Font.FontFamily.HELVETICA, 10f)))
    documento.add(LineSeparator(1f, 100f, BaseColor.BLACK, Element.ALIGN_CENTER, -5f))
    documento.add(Paragraph(
        context.getString(R.string.pdf_rodape_gerado, Calendar.getInstance().get(Calendar.YEAR)),
        Font(Font.FontFamily.HELVETICA, 8f, Font.ITALIC, BaseColor.GRAY)
    ).apply { alignment = Element.ALIGN_CENTER; spacingBefore = 8f })

    documento.close()
}

private fun pdfTabelaComObservacao(context: Context, alunos: List<Aluno>, observacao: (Aluno) -> String): PdfPTable {
    val alunosOrdenados = ordenarAlunosAlfabeticamente(alunos)

    val tabela = PdfPTable(4).apply {
        widthPercentage = 100f
        setWidths(floatArrayOf(0.6f, 3f, 0.8f, 2f))
        spacingAfter = 12f
    }
    val fonteHeader = Font(Font.FontFamily.HELVETICA, 9f, Font.BOLD, BaseColor.WHITE)
    val fonteNormal = Font(Font.FontFamily.HELVETICA, 9f, Font.NORMAL, pdfCorHeader)
    listOf(
        context.getString(R.string.pdf_col_no),
        context.getString(R.string.pdf_col_nome),
        context.getString(R.string.pdf_col_idade),
        context.getString(R.string.pdf_col_obs)
    ).forEach { pdfAddCellHeader(tabela, it, fonteHeader) }
    alunosOrdenados.forEachIndexed { index, aluno ->
        val corFundo = BaseColor.WHITE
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