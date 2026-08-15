package com.ap.pautaa.main.ui.alunos

import android.content.Context
import android.net.Uri
import com.ap.pautaa.Aluno
import com.itextpdf.text.*
import com.itextpdf.text.pdf.PdfPCell
import com.itextpdf.text.pdf.PdfPTable
import com.itextpdf.text.pdf.PdfWriter
import com.itextpdf.text.pdf.draw.LineSeparator
import java.text.SimpleDateFormat
import java.util.*

fun exportarListaPdf(
    context: Context,
    uri: Uri,
    alunos: List<Aluno>,
    nomeClasse: String,
    nomeTurma: String,
    filtro: FiltroExportacao
) {
    try {
        val filtrados = when (filtro) {
            FiltroExportacao.TODOS      -> alunos
            FiltroExportacao.MASCULINO  -> alunos.filter { it.genero == "H" }
            FiltroExportacao.FEMININO   -> alunos.filter { it.genero != "H" }
        }
        val document = Document(PageSize.A4, 36f, 36f, 40f, 36f)
        val out = context.contentResolver.openOutputStream(uri) ?: return
        PdfWriter.getInstance(document, out)
        document.open()

        val primary = BaseColor(0x8E, 0x4D, 0x31)
        val gray    = BaseColor(245, 245, 245)
        val border  = BaseColor(200, 200, 200)

        val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16f, primary)
        val fSub    = FontFactory.getFont(FontFactory.HELVETICA, 10f, BaseColor.DARK_GRAY)
        val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, BaseColor.WHITE)
        val fCell   = FontFactory.getFont(FontFactory.HELVETICA, 9f, BaseColor.BLACK)

        document.add(Paragraph("Lista de Alunos", fTitulo).apply { spacingAfter = 3f })
        document.add(Paragraph("$nomeClasse — $nomeTurma", fSub).apply { spacingAfter = 12f })

        val table = PdfPTable(4).apply {
            widthPercentage = 100f
            setWidths(floatArrayOf(0.6f, 3f, 0.8f, 0.8f))
        }
        listOf("Nº", "Nome", "Idade", "Género").forEach {
            table.addCell(PdfPCell(Phrase(it, fHeader)).apply {
                backgroundColor = primary; horizontalAlignment = Element.ALIGN_CENTER
                verticalAlignment = Element.ALIGN_MIDDLE; setPadding(6f)
            })
        }
        filtrados.forEachIndexed { i, aluno ->
            val bg = if (i % 2 == 0) BaseColor.WHITE else gray
            listOf(
                (i + 1).toString(), aluno.nome, aluno.idade.toString(),
                if (aluno.genero == "H") "M" else "F"
            ).forEach { text ->
                table.addCell(PdfPCell(Phrase(text, fCell)).apply {
                    backgroundColor = bg; borderColor = border
                    horizontalAlignment = Element.ALIGN_CENTER; verticalAlignment = Element.ALIGN_MIDDLE
                    setPadding(5f)
                })
            }
        }
        document.add(table)
        document.close()
        out.close()
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

fun exportarRelatorioCompletoPdf(
    context: Context,
    uri: Uri,
    nomeClasse: String,
    nomeTurma: String,
    alunos: List<Aluno>,
    totalHomens: Int,
    totalMulheres: Int,
    totalAlunos: Int,
    idadesMap: Map<Int, Int>,
    idadesGeneroMap: Pair<Map<Int, Int>, Map<Int, Int>>,
    orfaosHomens: List<Aluno>,
    orfaosMulheres: List<Aluno>,
    comDeficiencia: List<Aluno>
) {
    try {
        val document = Document(PageSize.A4.rotate(), 18f, 18f, 16f, 16f)
        val out = context.contentResolver.openOutputStream(uri) ?: return
        PdfWriter.getInstance(document, out)

        val primary   = BaseColor(0x8E, 0x4D, 0x31)
        val secondary = BaseColor(0x33, 0x69, 0x40)
        val tertiary  = BaseColor(0x78, 0x5A, 0x0B)
        val border    = BaseColor(225, 225, 225)
        val white     = BaseColor.WHITE
        val black     = BaseColor.BLACK
        val grayText  = BaseColor(90, 90, 90)
        val lightGray = BaseColor(248, 248, 248)

        val fInstitucional = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9f, black)
        val fTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14f, primary)
        val fSub = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, grayText)
        val fSecao = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, black)
        val fHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 6f, white)
        val fCell = FontFactory.getFont(FontFactory.HELVETICA, 5.5f, black)
        val fCellBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 5.5f, black)

        fun cell(text: String, font: Font = fCell, bg: BaseColor = white, align: Int = Element.ALIGN_CENTER) = PdfPCell(Phrase(text, font)).apply {
            backgroundColor = bg
            borderColor = border
            horizontalAlignment = align
            verticalAlignment = Element.ALIGN_MIDDLE
            setPadding(2.2f)
        }

        fun header(text: String, color: BaseColor) = PdfPCell(Phrase(text, fHeader)).apply {
            backgroundColor = color
            borderColor = color
            horizontalAlignment = Element.ALIGN_CENTER
            verticalAlignment = Element.ALIGN_MIDDLE
            setPadding(3f)
        }

        document.open()

        val inst = Paragraph().apply {
            alignment = Element.ALIGN_CENTER
            add(Chunk("REPÚBLICA DE MOÇAMBIQUE\n", fInstitucional))
            add(Chunk("DOCUMENTO INSTITUCIONAL DE GESTÃO ESCOLAR\n", fInstitucional))
            add(Chunk("RELATÓRIO DA TURMA", fTitulo))
            spacingAfter = 2f
        }
        document.add(inst)

        document.add(Paragraph("$nomeClasse — $nomeTurma   |   Emitido em ${SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "MZ")).format(Date())}", fSub).apply {
            alignment = Element.ALIGN_CENTER
            spacingAfter = 5f
        })

        val resumo = PdfPTable(4).apply {
            widthPercentage = 100f
            spacingAfter = 4f
        }
        listOf(
            "HOMENS" to totalHomens,
            "MULHERES" to totalMulheres,
            "TOTAL DE ALUNOS" to totalAlunos,
            "NECESSIDADES ESPECIAIS" to comDeficiencia.size
        ).forEach { (label, value) ->
            resumo.addCell(PdfPCell().apply {
                backgroundColor = lightGray
                borderColor = border
                setPadding(4f)
                horizontalAlignment = Element.ALIGN_CENTER
                addElement(Paragraph(value.toString(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10f, primary)).apply { alignment = Element.ALIGN_CENTER; spacingAfter = 1f })
                addElement(Paragraph(label, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 5.5f, grayText)).apply { alignment = Element.ALIGN_CENTER })
            })
        }
        document.add(resumo)

        document.add(Paragraph("LISTA NOMINAL DOS ALUNOS", fSecao).apply { spacingBefore = 1f; spacingAfter = 2f })

        val alunosOrdenados = alunos.sortedBy { it.numero }
        if (alunosOrdenados.isEmpty()) {
            document.add(Paragraph("Nenhum aluno registado.", fSub).apply { spacingAfter = 3f })
        } else {
            val colunas = 5
            val lista = PdfPTable(colunas).apply {
                widthPercentage = 100f
                spacingAfter = 4f
                setWidths(FloatArray(colunas) { 1f })
            }
            alunosOrdenados.forEach { aluno ->
                val genero = if (aluno.genero == "H") "M" else "F"
                lista.addCell(cell("${aluno.numero}. ${aluno.nome}  •  ${aluno.idade} anos  •  $genero", fCell, white, Element.ALIGN_LEFT).apply { setPadding(2f) })
            }
            repeat((colunas - (alunosOrdenados.size % colunas)) % colunas) { lista.addCell(cell("")) }
            document.add(lista)
        }

        val (homensPorIdade, mulheresPorIdade) = idadesGeneroMap
        val idades = idadesMap.filterValues { it > 0 }.keys.sorted()

        val estat = PdfPTable((idades.size.coerceAtMost(12) * 2) + 4).apply { widthPercentage = 100f; spacingAfter = 4f }
        estat.addCell(header("IDADE", primary))
        idades.take(12).forEach { idade -> estat.addCell(header("$idade H", primary)); estat.addCell(header("$idade M", primary)) }
        estat.addCell(header("H", primary)); estat.addCell(header("M", primary)); estat.addCell(header("HM", primary)); estat.addCell(header("ÓRFÃOS", secondary))

        estat.addCell(cell("ALUNOS", fCellBold, lightGray))
        idades.take(12).forEach { idade -> estat.addCell(cell((homensPorIdade[idade] ?: 0).toString())); estat.addCell(cell((mulheresPorIdade[idade] ?: 0).toString())) }
        estat.addCell(cell(totalHomens.toString(), fCellBold, lightGray)); estat.addCell(cell(totalMulheres.toString(), fCellBold, lightGray))
        estat.addCell(cell(totalAlunos.toString(), fCellBold, lightGray)); estat.addCell(cell((orfaosHomens.size + orfaosMulheres.size).toString(), fCellBold, lightGray))
        document.add(estat)

        document.add(Paragraph("ALUNOS ÓRFÃOS", fSecao).apply { spacingBefore = 1f; spacingAfter = 2f })
        val orfaoResumo = PdfPTable(7).apply { widthPercentage = 100f; spacingAfter = 4f }
        listOf(
            "HOMENS" to orfaosHomens.size,
            "MULHERES" to orfaosMulheres.size,
            "TOTAL" to (orfaosHomens.size + orfaosMulheres.size),
            "PAI" to (orfaosHomens + orfaosMulheres).count { it.tipoOrfao == "Pai" },
            "MÃE" to (orfaosHomens + orfaosMulheres).count { it.tipoOrfao == "Mãe" },
            "AMBOS" to (orfaosHomens + orfaosMulheres).count { it.tipoOrfao == "Ambos" },
            "NÃO ESPEC." to (orfaosHomens + orfaosMulheres).count { it.tipoOrfao.isBlank() || it.tipoOrfao !in setOf("Pai", "Mãe", "Ambos") }
        ).forEach { (label, value) -> orfaoResumo.addCell(cell("$label\n$value", fCellBold, white)) }
        document.add(orfaoResumo)

        document.add(Paragraph("NECESSIDADES EDUCATIVAS ESPECIAIS", fSecao).apply { spacingBefore = 1f; spacingAfter = 2f })
        if (comDeficiencia.isEmpty()) {
            document.add(Paragraph("Nenhum aluno com necessidades educativas especiais registado.", fSub).apply { spacingAfter = 4f })
        } else {
            val porTipo = comDeficiencia.groupBy { it.tipoDeficiencia.ifEmpty { "Não especificado" } }.entries.sortedByDescending { it.value.size }
            val def = PdfPTable((porTipo.size.coerceAtMost(8) * 2).coerceAtLeast(2)).apply { widthPercentage = 100f; spacingAfter = 4f }
            porTipo.take(8).forEach { (tipo, lista) ->
                def.addCell(cell(tipo, fCellBold, white, Element.ALIGN_LEFT))
                def.addCell(cell(lista.size.toString(), fCellBold, lightGray))
            }
            document.add(def)
        }

        document.add(Chunk(LineSeparator(0.5f, 100f, border, Element.ALIGN_CENTER, -1f)))
        document.add(Paragraph("Documento gerado automaticamente para fins de gestão e acompanhamento escolar.", FontFactory.getFont(FontFactory.HELVETICA, 5.5f, grayText)).apply { alignment = Element.ALIGN_CENTER; spacingBefore = 2f })

        document.close()
        out.close()
    } catch (e: Exception) {
        e.printStackTrace()
    }
}
